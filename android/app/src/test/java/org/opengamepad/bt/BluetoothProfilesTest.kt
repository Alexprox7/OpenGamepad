package org.opengamepad.bt

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opengamepad.protocol.Buttons
import org.opengamepad.protocol.ControllerState
import org.opengamepad.protocol.Feedback
import java.util.concurrent.CopyOnWriteArrayList

class BluetoothProfilesTest {

    private fun buttons(report: ByteArray) =
        (report[0].toInt() and 0xFF) or ((report[1].toInt() and 0xFF) shl 8)

    @Test
    fun `generic gamepad uses the Android and Linux button slots`() {
        val a = HidDescriptor.gamepadReport(ControllerState(buttons = Buttons.A))
        val x = HidDescriptor.gamepadReport(ControllerState(buttons = Buttons.X))
        val y = HidDescriptor.gamepadReport(ControllerState(buttons = Buttons.Y))
        val start = HidDescriptor.gamepadReport(ControllerState(buttons = Buttons.START))
        val l2 = HidDescriptor.gamepadReport(ControllerState(leftTrigger = 255))
        assertEquals(1 shl 0, buttons(a))   // BTN_A
        assertEquals(1 shl 3, buttons(x))   // BTN_X
        assertEquals(1 shl 4, buttons(y))   // BTN_Y
        assertEquals(1 shl 11, buttons(start)) // BTN_START
        assertEquals(1 shl 8, buttons(l2))  // BTN_TL2
    }

    /** Windows, macOS and browsers count the buttons in a row (W3C "standard" order), issue 6. */
    @Test
    fun `computers get the buttons in the standard order`() {
        val order = listOf(
            Buttons.A, Buttons.B, Buttons.X, Buttons.Y, Buttons.LEFT_SHOULDER, Buttons.RIGHT_SHOULDER, null, null,
            Buttons.BACK, Buttons.START, Buttons.LEFT_THUMB, Buttons.RIGHT_THUMB,
            Buttons.DPAD_UP, Buttons.DPAD_DOWN, Buttons.DPAD_LEFT, Buttons.DPAD_RIGHT, Buttons.GUIDE,
        )
        fun pressed(state: ControllerState): Int {
            val r = HidDescriptor.gamepadReport(state, standardOrder = true)
            assertEquals(13, r.size)
            return buttons(r) or ((r[2].toInt() and 0xF0) shl 12)
        }
        order.forEachIndexed { i, b -> if (b != null) assertEquals("button $i", 1 shl i, pressed(ControllerState(buttons = b))) }
        assertEquals(1 shl 6, pressed(ControllerState(leftTrigger = 255)))
        assertEquals(1 shl 7, pressed(ControllerState(rightTrigger = 255)))
        // The d-pad stays on the hat too.
        assertEquals(0, HidDescriptor.gamepadReport(ControllerState(buttons = Buttons.DPAD_UP), standardOrder = true)[2].toInt() and 0x0F)
    }

    @Test
    fun `the profile changes order with the host it is linked to`() {
        val out = CopyOnWriteArrayList<ByteArray>()
        val pad = GenericGamepadProfile().also { it.attach { _, data -> out += data; true } }
        pad.onState(ControllerState(buttons = Buttons.X))
        pad.standardOrder = true
        pad.onState(ControllerState(buttons = Buttons.X))
        assertEquals(listOf(1 shl 3, 1 shl 2), out.map(::buttons))
    }

    /** Bits of the gamepad report and its axes, as usage page to usage. */
    private fun gamepad(d: ByteArray, report: Int = HidDescriptor.GAMEPAD_REPORT_ID): Pair<Int, List<Pair<Int, Int>>> {
        var size = 0; var count = 0; var bits = 0; var i = 0; var id = 0; var page = 0
        val axes = mutableListOf<Pair<Int, Int>>()
        while (i < d.size) {
            val item = d[i].toInt() and 0xFF
            val n = listOf(0, 1, 2, 4)[item and 3]
            val value = (0 until n).sumOf { (d[i + 1 + it].toInt() and 0xFF) shl (8 * it) }
            when (item and 0xFC) {
                0x04 -> page = value
                0x08 -> if (id == report && value != 0x39) axes += page to value
                0x74 -> size = value
                0x94 -> count = value
                0x84 -> id = value
                0xC0 -> id = 0 // end of the gamepad
                0x80 -> if (id == report) bits += size * count
            }
            i += 1 + n
        }
        return bits to axes
    }

    private val sticks = listOf(1 to 0x30, 1 to 0x31, 1 to 0x32, 1 to 0x35)

    /** Hosts keep the descriptor they paired with: every one must describe the same 13 bytes. */
    @Test
    fun `Android and Linux get the triggers as brake and accelerator`() =
        assertEquals(13 * 8 to sticks + listOf(2 to 0xC5, 2 to 0xC4), gamepad(HidDescriptor.DESCRIPTOR))

    /** DirectInput calls brake and accelerator Rz and Y, like the sticks: games never got the values. */
    @Test
    fun `Windows and Mac get the triggers as two sliders and the sticks stay where they were`() =
        assertEquals(13 * 8 to sticks + listOf(1 to 0x36, 1 to 0x37), gamepad(HidDescriptor.COMPUTER_DESCRIPTOR))

    /** Sites read the right stick on axes 2 and 3, and browsers put Rz on 5: a copy for them, in a report of its own. */
    @Test
    fun `a computer also gets a copy of the right stick up and down`() {
        assertEquals(8 to listOf(5 to 0x22), gamepad(HidDescriptor.COMPUTER_DESCRIPTOR, HidDescriptor.RIGHT_Y_REPORT_ID))
        assertEquals(0 to emptyList<Pair<Int, Int>>(), gamepad(HidDescriptor.DESCRIPTOR, HidDescriptor.RIGHT_Y_REPORT_ID))
        fun copy(y: Int) = HidDescriptor.rightYReport(ControllerState(rightY = y.toShort())).single().toInt()
        assertEquals(listOf(0, -127, 127, 63), listOf(copy(0), copy(32767), copy(-32768), copy(-16384)))
    }

    @Test
    fun `the copy goes only to computers, after the gamepad and when it changes`() {
        fun sent(pad: GenericGamepadProfile): List<Int> {
            val ids = CopyOnWriteArrayList<Int>()
            pad.attach { id, _ -> ids += id; true }
            Thread.sleep(100)
            ids.clear()
            pad.onState(ControllerState(rightY = 20000))
            pad.onState(ControllerState(rightY = 20000, buttons = Buttons.A))
            pad.detach()
            return ids
        }
        assertEquals(listOf(1, 1), sent(GenericGamepadProfile()))
        assertEquals(listOf(1, 3, 1), sent(GenericGamepadProfile(computer = true)))
    }

    /** The phone registers again only when the id changes. */
    @Test
    fun `the profile for computers is another one`() {
        assertEquals("generic", GenericGamepadProfile().id)
        assertTrue(GenericGamepadProfile(computer = true).id != GenericGamepadProfile().id)
    }

    /** A game that starts later reads every slider as half pressed until a report comes. */
    @Test
    fun `a computer keeps getting the state even when nothing changes`() {
        val out = CopyOnWriteArrayList<ByteArray>()
        val pad = GenericGamepadProfile(computer = true).also { it.attach { id, data -> if (id == HidDescriptor.GAMEPAD_REPORT_ID) out += data; true } }
        fun waitFor(n: Int) { val end = System.nanoTime() + 3_000_000_000; while (out.size < n && System.nanoTime() < end) Thread.sleep(10) }
        waitFor(1)
        assertArrayEquals(HidDescriptor.gamepadReport(ControllerState.NEUTRAL), out.first())
        val held = ControllerState(rightTrigger = 200)
        pad.onState(held)
        waitFor(out.size + 2)
        assertArrayEquals(HidDescriptor.gamepadReport(held), out.last())
        pad.detach()
        Thread.sleep(50)
        val sentBefore = out.size
        Thread.sleep(700)
        assertEquals(sentBefore, out.size)
    }

    /** Bytes the companion sends on the reserved channel: here, large and small motor, player. */
    private fun GenericGamepadProfile.companion(vararg bytes: Int) =
        onOutputReport(HidDescriptor.COMPANION_REPORT_ID, ByteArray(bytes.size) { bytes[it].toByte() })

    /** Reports as they leave, until [body] ends. */
    private fun sentBy(pad: GenericGamepadProfile, body: (MutableList<Pair<Int, List<Byte>>>) -> Unit) {
        val out = CopyOnWriteArrayList<Pair<Int, List<Byte>>>()
        pad.attach { id, data -> out += id to data.toList(); true }
        Thread.sleep(100)
        out.clear()
        try { body(out) } finally { pad.detach() }
    }

    private val held = ControllerState(buttons = Buttons.A, rightY = 20000, rightTrigger = 200)
    private val plain = HidDescriptor.GAMEPAD_REPORT_ID to HidDescriptor.gamepadReport(held).toList()
    private val still = HidDescriptor.GAMEPAD_REPORT_ID to HidDescriptor.gamepadReport(ControllerState.NEUTRAL).toList()
    private val reserved = HidDescriptor.COMPANION_REPORT_ID to held.encode().toList()

    /** Out of the box Bluetooth must not depend on the companion. */
    @Test
    fun `without the companion the gamepad always gets the state`() {
        val pad = GenericGamepadProfile(computer = true)
        sentBy(pad) { out ->
            pad.onState(held)
            Thread.sleep(1200)
            assertTrue(out.filter { it.first == HidDescriptor.GAMEPAD_REPORT_ID }.let { it.size >= 3 && it.all { r -> r == plain } })
        }
    }

    /** Programs would otherwise get every press twice: from the phone and from the companion's controller. */
    @Test
    fun `while the companion is there the gamepad stays still`() {
        val pad = GenericGamepadProfile(computer = true)
        sentBy(pad) { out ->
            pad.onState(held)
            out.clear()
            pad.companion(1, 0, 0, 0)
            assertTrue(still in out && reserved in out)
            pad.onState(held.copy(leftTrigger = 9))
            Thread.sleep(700)
            assertTrue(plain !in out)
            assertTrue(out.filter { it.first == HidDescriptor.GAMEPAD_REPORT_ID }.all { it == still })
            assertArrayEquals(HidDescriptor.gamepadReport(ControllerState.NEUTRAL), pad.onGetReport(HidDescriptor.GAMEPAD_REPORT_ID))
        }
    }

    @Test
    fun `the gamepad is back when the companion says goodbye or goes quiet`() {
        val pad = GenericGamepadProfile(computer = true)
        sentBy(pad) { out ->
            pad.onState(held)
            pad.companion(1, 0, 0, 0)
            out.clear()
            pad.companion(0, 0, 0, 255)
            assertTrue(plain in out)
            pad.companion(1, 0, 0, 0)
            out.clear()
            val end = System.nanoTime() + 3_000_000_000
            while (plain !in out && System.nanoTime() < end) Thread.sleep(10)
            assertTrue(plain in out)
        }
    }

    @Test
    fun `the companion's vibration and player reach the phone and stop with it`() {
        val pad = GenericGamepadProfile(computer = true)
        sentBy(pad) {
            pad.companion(1, 200, 30, 2)
            assertEquals(Feedback(200, 30, 2), pad.feedback.value)
            pad.companion(1, 5) // cut short: ignored
            assertEquals(Feedback(200, 30, 2), pad.feedback.value)
            pad.companion(0, 200, 30, 2)
            assertEquals(Feedback(0, 0, 255), pad.feedback.value)
        }
    }

    /** Only computers learn the reserved channel, outside the gamepad: consoles and TVs see what they always saw. */
    @Test
    fun `the reserved channel is a collection of its own, for computers`() {
        fun has(d: ByteArray) = d.toList().windowed(5).any { it == listOf<Byte>(0x06, 0x00, 0xFF.toByte(), 0x09, 0x01) }
        assertTrue(has(HidDescriptor.COMPUTER_DESCRIPTOR))
        assertTrue(!has(HidDescriptor.DESCRIPTOR))
    }

    private val address = byteArrayOf(0x98.toByte(), 0xB6.toByte(), 0xE9.toByte(), 1, 2, 3)
    private val sent = CopyOnWriteArrayList<Pair<Int, ByteArray>>()
    private val profile = SwitchProProfile(address).also { p -> p.attach { id, data -> sent += id to data; true } }

    @After
    fun tearDown() = profile.detach()

    private fun subcommand(command: Int, vararg args: Int): ByteArray {
        sent.clear()
        val data = ByteArray(48)
        data[9] = command.toByte()
        args.forEachIndexed { i, v -> data[10 + i] = v.toByte() }
        profile.onOutputReport(0x01, data)
        return sent.last { it.first == 0x21 }.second
    }

    @Test
    fun `device info reply describes a Pro Controller`() {
        val reply = subcommand(0x02)
        assertEquals(0x82, reply[12].toInt() and 0xFF)
        assertEquals(0x02, reply[13].toInt())
        assertEquals(0x03, reply[16].toInt()) // controller type: Pro Controller
        assertArrayEquals(address, reply.copyOfRange(18, 24))
    }

    @Test
    fun `SPI read returns the stick calibration centred at 2048`() {
        val reply = subcommand(0x10, 0x3D, 0x60, 0x00, 0x00, 18)
        assertEquals(0x90, reply[12].toInt() and 0xFF)
        // echo of address and size, then the data
        assertEquals(0x3D, reply[14].toInt() and 0xFF)
        assertEquals(18, reply[18].toInt())
        val data = reply.copyOfRange(19, 19 + 18)
        val centerX = (data[3].toInt() and 0xFF) or ((data[4].toInt() and 0x0F) shl 8)
        val centerY = ((data[4].toInt() and 0xF0) shr 4) or ((data[5].toInt() and 0xFF) shl 4)
        assertEquals(2048, centerX)
        assertEquals(2048, centerY)
    }

    @Test
    fun `buttons follow the Xbox positions`() {
        profile.onState(ControllerState(buttons = Buttons.A or Buttons.START, leftX = 32767))
        val report = subcommand(0x30, 0x01) // any reply carries the input state
        assertEquals(0x04, report[2].toInt() and 0xFF) // bottom button = Switch B
        assertEquals(0x02, report[3].toInt() and 0xFF) // Start = +
        val x = (report[5].toInt() and 0xFF) or ((report[6].toInt() and 0x0F) shl 8)
        assertEquals(2048 + 1400, x)
    }

    @Test
    fun `player lights become a player number`() {
        subcommand(0x30, 0x02)
        assertEquals(2, profile.player.value)
    }

    @Test
    fun `rumble is detected and cleared`() {
        val data = ByteArray(10)
        byteArrayOf(0, 0x28, 0x88.toByte(), 0x60, 0x40, 0x28, 0x88.toByte(), 0x60, 0x40).copyInto(data, 0)
        profile.onOutputReport(0x10, data)
        assertTrue(profile.rumble.value)
        byteArrayOf(0, 0x00, 0x01, 0x40, 0x40, 0x00, 0x01, 0x40, 0x40).copyInto(data, 0)
        profile.onOutputReport(0x10, data)
        assertEquals(false, profile.rumble.value)
    }
}
