package org.opengamepad.bt

import org.opengamepad.protocol.Buttons
import org.opengamepad.protocol.ControllerState
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Composite HID device: report 1 = gamepad, report 2 = keyboard (used by macros to
 * send PC keys). Hosts cache the descriptor when pairing, so changing it requires
 * forgetting and pairing the phone again.
 */
object HidDescriptor {
    const val GAMEPAD_REPORT_ID = 1
    const val KEYBOARD_REPORT_ID = 2
    const val RIGHT_Y_REPORT_ID = 3
    const val COMPANION_REPORT_ID = 4

    /** Android, TVs and Linux read the triggers as brake (LT) and accelerator (RT). */
    val DESCRIPTOR: ByteArray = descriptor(intArrayOf(0x05, 0x02, 0x09, 0xC5, 0x09, 0xC4))

    /**
     * Windows and Mac get them as slider (LT) and dial (RT). DirectInput calls brake and accelerator Rz
     * and Y, the names of two stick axes, so games never see them; browsers put them where the right
     * stick should be. Report 1 is the same, whichever descriptor a host learnt when it was paired.
     *
     * Sites read the right stick on axes 2 and 3, but browsers number the axes by name and Rz is 5. Its
     * name cannot change (games look for Z and Rz), so report 3 repeats it as Pitch: Chrome gives that
     * the first free number, 3, and DirectInput has no name for it.
     */
    val COMPUTER_DESCRIPTOR: ByteArray = descriptor(
        intArrayOf(0x05, 0x01, 0x09, 0x36, 0x09, 0x37),
        0x85, RIGHT_Y_REPORT_ID,
        0x05, 0x05, 0x09, 0x22, // Game Controls, Pitch forward/backward
        0x15, 0x81, 0x25, 0x7F, // -127..127
        0x75, 0x08, 0x95, 0x01,
        0x81, 0x02,
    ) + bytes(
        // ---- Reserved for the companion: programs do not take this collection for a controller ----
        0x06, 0x00, 0xFF,       // Usage Page (vendor)
        0x09, 0x01,
        0xA1, 0x01,
        0x85, COMPANION_REPORT_ID,
        0x15, 0x00, 0x26, 0xFF, 0x00,
        0x75, 0x08,
        0x09, 0x02, 0x95, 0x0C, 0x81, 0x02, // Input: the state, as in a type 1 packet
        0x09, 0x03, 0x95, 0x04, 0x91, 0x02, // Output: companion there, large motor, small motor, player
        0xC0,
    )

    private fun descriptor(triggers: IntArray, vararg more: Int): ByteArray = bytes(
        // ---- Gamepad ----
        0x05, 0x01,             // Usage Page (Generic Desktop)
        0x09, 0x05,             // Usage (Game Pad)
        0xA1, 0x01,             // Collection (Application)
        0x85, GAMEPAD_REPORT_ID,
        0x05, 0x09,             //   Usage Page (Button)
        0x19, 0x01, 0x29, 0x10, //   Buttons 1..16
        0x15, 0x00, 0x25, 0x01,
        0x75, 0x01, 0x95, 0x10,
        0x81, 0x02,             //   Input (Data, Var, Abs)
        0x05, 0x01,             //   Usage Page (Generic Desktop)
        0x09, 0x39,             //   Usage (Hat switch)
        0x15, 0x00, 0x25, 0x07,
        0x35, 0x00, 0x46, 0x3B, 0x01, // Physical 0..315
        0x65, 0x14,             //   Unit (degrees)
        0x75, 0x04, 0x95, 0x01,
        0x81, 0x42,             //   Input (Data, Var, Abs, Null state)
        0x65, 0x00, 0x45, 0x00, //   Unit none, physical max reset
        0x05, 0x09,             //   Usage Page (Button)
        0x19, 0x11, 0x29, 0x14, //   Buttons 17..20: padding for hosts paired before 1.6.0
        0x15, 0x00, 0x25, 0x01,
        0x75, 0x01, 0x95, 0x04,
        0x81, 0x02,
        0x05, 0x01,             //   Usage Page (Generic Desktop)
        0x09, 0x30, 0x09, 0x31, //   X, Y (left stick)
        0x09, 0x32, 0x09, 0x35, //   Z, Rz (right stick)
        0x16, 0x00, 0x80, 0x26, 0xFF, 0x7F, // -32768..32767
        0x75, 0x10, 0x95, 0x04,
        0x81, 0x02,
        *triggers,              //   Usage page and usages of LT and RT
        0x15, 0x00, 0x26, 0xFF, 0x00,
        0x75, 0x08, 0x95, 0x02,
        0x81, 0x02,
        *more,
        0xC0,                   // End Collection

        // ---- Keyboard ----
        0x05, 0x01,
        0x09, 0x06,             // Usage (Keyboard)
        0xA1, 0x01,
        0x85, KEYBOARD_REPORT_ID,
        0x05, 0x07,             //   Usage Page (Keyboard)
        0x19, 0xE0, 0x29, 0xE7, //   Modifiers (Ctrl, Shift, Alt, GUI)
        0x15, 0x00, 0x25, 0x01,
        0x75, 0x01, 0x95, 0x08,
        0x81, 0x02,
        0x75, 0x08, 0x95, 0x01,
        0x81, 0x03,             //   Reserved byte
        0x19, 0x00, 0x29, 0xE7, //   Keys 0..231 (F13-F24 included)
        0x15, 0x00, 0x26, 0xE7, 0x00, // 2-byte logical max: 0xE7 as one byte would be negative
        0x75, 0x08, 0x95, 0x06,
        0x81, 0x00,             //   Input (Data, Array)
        0xC0,
    )

    /**
     * HID button n becomes BTN_GAMEPAD + n-1 on Linux and Android (A, B, C, X, Y, Z, L1, R1,
     * L2, R2, Select, Start, Mode, ThumbL, ThumbR), so buttons use those slots: phones,
     * tablets, Android/Google TV and Linux see the right buttons.
     */
    private val ANDROID_SLOTS = mapOf(
        Buttons.A to 0, Buttons.B to 1, Buttons.X to 3, Buttons.Y to 4,
        Buttons.LEFT_SHOULDER to 6, Buttons.RIGHT_SHOULDER to 7,
        Buttons.BACK to 10, Buttons.START to 11, Buttons.GUIDE to 12,
        Buttons.LEFT_THUMB to 13, Buttons.RIGHT_THUMB to 14,
    )

    /**
     * Windows, macOS and their browsers count the buttons in a row, with no names: this is the W3C
     * "standard gamepad" order (https://w3c.github.io/gamepad/#remapping), d-pad included.
     */
    private val STANDARD_SLOTS = mapOf(
        Buttons.A to 0, Buttons.B to 1, Buttons.X to 2, Buttons.Y to 3,
        Buttons.LEFT_SHOULDER to 4, Buttons.RIGHT_SHOULDER to 5,
        Buttons.BACK to 8, Buttons.START to 9, Buttons.LEFT_THUMB to 10, Buttons.RIGHT_THUMB to 11,
        Buttons.DPAD_UP to 12, Buttons.DPAD_DOWN to 13, Buttons.DPAD_LEFT to 14, Buttons.DPAD_RIGHT to 15,
        Buttons.GUIDE to 16,
    )
    private const val DIGITAL_TRIGGER_THRESHOLD = 128

    /** 13-byte gamepad report (without the report id, which sendReport adds). */
    fun gamepadReport(state: ControllerState, standardOrder: Boolean = false): ByteArray {
        var hidButtons = 0
        for ((mask, slot) in if (standardOrder) STANDARD_SLOTS else ANDROID_SLOTS) if (state.isPressed(mask)) hidButtons = hidButtons or (1 shl slot)
        // Some games read L2/R2 as buttons instead of the analog triggers.
        val l2 = if (standardOrder) 6 else 8
        if (state.leftTrigger > DIGITAL_TRIGGER_THRESHOLD) hidButtons = hidButtons or (1 shl l2)
        if (state.rightTrigger > DIGITAL_TRIGGER_THRESHOLD) hidButtons = hidButtons or (1 shl (l2 + 1))
        return ByteBuffer.allocate(13).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(hidButtons.toShort())
            .put((hat(state) or (hidButtons shr 16 shl 4)).toByte())
            // HID Y axes grow downwards, XInput's grow upwards.
            .putShort(state.leftX)
            .putShort(invert(state.leftY))
            .putShort(state.rightX)
            .putShort(invert(state.rightY))
            .put(state.leftTrigger.toByte())
            .put(state.rightTrigger.toByte())
            .array()
    }

    /** Right stick up and down once more, -127..127, see [COMPUTER_DESCRIPTOR]. */
    fun rightYReport(state: ControllerState): ByteArray = byteArrayOf((invert(state.rightY) / 258).toByte())

    /** 8-byte keyboard report: modifiers, reserved, up to 6 key usages. */
    fun keyboardReport(modifiers: Int, keys: List<Int>): ByteArray {
        val report = ByteArray(8)
        report[0] = modifiers.toByte()
        keys.take(6).forEachIndexed { i, key -> report[2 + i] = key.toByte() }
        return report
    }

    private fun invert(value: Short): Short = (-(value.toInt()) - 1).coerceIn(-32768, 32767).toShort()

    /** 0 = up, clockwise to 7 = up-left; 8 (outside 0..7) = released. */
    private fun hat(state: ControllerState): Int {
        val up = state.isPressed(Buttons.DPAD_UP)
        val down = state.isPressed(Buttons.DPAD_DOWN)
        val left = state.isPressed(Buttons.DPAD_LEFT)
        val right = state.isPressed(Buttons.DPAD_RIGHT)
        return when {
            up && right -> 1
            right && down -> 3
            down && left -> 5
            left && up -> 7
            up -> 0
            right -> 2
            down -> 4
            left -> 6
            else -> 8
        }
    }

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }
}
