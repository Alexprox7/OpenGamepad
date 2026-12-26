package org.opengamepad.bt

import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.opengamepad.protocol.ControllerState
import org.opengamepad.protocol.Feedback
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * Standard HID gamepad + keyboard: PCs, Macs, Linux, Android phones/tablets and
 * Android/Google TV use it without extra software. [computer]: Windows or Mac, see
 * [HidDescriptor.COMPUTER_DESCRIPTOR].
 *
 * If the companion is open there, it shows the phone to games as an Xbox controller: for as long as it
 * says so, the gamepad stays still, or programs would get every press twice. Nothing else changes, and
 * without the companion this is plain Bluetooth.
 */
class GenericGamepadProfile(private val computer: Boolean = false) : HidProfile {
    override val id = if (computer) "$ID-computer" else ID

    override val sdp = BluetoothHidDeviceAppSdpSettings(
        "OpenGamepad",
        "Gamepad Android",
        "OpenGamepad",
        (BluetoothHidDevice.SUBCLASS1_KEYBOARD.toInt() or BluetoothHidDevice.SUBCLASS2_GAMEPAD.toInt()).toByte(),
        if (computer) HidDescriptor.COMPUTER_DESCRIPTOR else HidDescriptor.DESCRIPTOR,
    )

    @Volatile private var link: HidLink? = null
    @Volatile private var lastReport: ByteArray? = null
    private var lastRightY = NO_RIGHT_Y
    private var state = ControllerState.NEUTRAL
    /** Until when (nanoTime) the companion's last word counts; null: no companion. */
    private var companionUntil: Long? = null
    private var repeater: ScheduledExecutorService? = null

    /** Order of the buttons: the one computers expect, or the Android and Linux one. */
    @Volatile var standardOrder = false

    private val _feedback = MutableStateFlow(NO_FEEDBACK)
    /** Vibration and player of the companion's controller. */
    val feedback: StateFlow<Feedback> = _feedback

    @Synchronized
    override fun attach(link: HidLink) {
        detach()
        this.link = link
        state = ControllerState.NEUTRAL
        lastReport = null
        lastRightY = NO_RIGHT_Y
        if (computer) repeater = Executors.newSingleThreadScheduledExecutor().also {
            it.scheduleWithFixedDelay(::repeat, 0, REPEAT_MS, TimeUnit.MILLISECONDS)
        }
    }

    @Synchronized
    override fun detach() {
        repeater?.shutdownNow()
        repeater = null
        link = null
        companionUntil = null
        _feedback.value = NO_FEEDBACK
    }

    /** DirectInput takes a slider as half pressed until a report comes, so a game that starts now needs one. */
    @Synchronized
    private fun repeat() {
        val link = link ?: return
        companionUntil?.let { if (System.nanoTime() - it > 0) companionLeft() }
        lastRightY = HidDescriptor.rightYReport(shown())
        link.send(HidDescriptor.GAMEPAD_REPORT_ID, onGetReport(HidDescriptor.GAMEPAD_REPORT_ID))
        link.send(HidDescriptor.RIGHT_Y_REPORT_ID, lastRightY)
        link.send(HidDescriptor.COMPANION_REPORT_ID, state.encode()) // also tells the companion that the phone is here
    }

    /** What the gamepad says. */
    private fun shown() = if (companionUntil == null) state else ControllerState.NEUTRAL

    private fun companionLeft() {
        companionUntil = null
        _feedback.value = NO_FEEDBACK
    }

    @Synchronized
    override fun onOutputReport(reportId: Int, data: ByteArray) {
        if (!computer || reportId != HidDescriptor.COMPANION_REPORT_ID || data.size < 4) return
        val before = companionUntil != null
        if (data[0].toInt() == 0) companionLeft() else {
            companionUntil = System.nanoTime() + COMPANION_TIMEOUT_NS
            _feedback.value = Feedback(data[1].toInt() and 0xFF, data[2].toInt() and 0xFF, data[3].toInt() and 0xFF)
        }
        if (before != (companionUntil != null)) repeat()
    }

    /** Synchronized with [repeat], which could otherwise send the old state after the new one. */
    @Synchronized
    override fun onState(state: ControllerState) {
        val link = link ?: return
        val report = HidDescriptor.gamepadReport(state, standardOrder)
        if (report.contentEquals(lastReport)) return
        lastReport = report
        this.state = state
        if (companionUntil != null) {
            link.send(HidDescriptor.COMPANION_REPORT_ID, state.encode())
            return
        }
        link.send(HidDescriptor.GAMEPAD_REPORT_ID, report)
        if (!computer) return
        val rightY = HidDescriptor.rightYReport(state)
        if (rightY.contentEquals(lastRightY)) return
        lastRightY = rightY
        link.send(HidDescriptor.RIGHT_Y_REPORT_ID, rightY)
    }

    override fun onKeys(modifiers: Int, keys: List<Int>) {
        link?.send(HidDescriptor.KEYBOARD_REPORT_ID, HidDescriptor.keyboardReport(modifiers, keys))
    }

    @Synchronized
    override fun onGetReport(reportId: Int): ByteArray = when (reportId) {
        HidDescriptor.KEYBOARD_REPORT_ID -> HidDescriptor.keyboardReport(0, emptyList())
        HidDescriptor.RIGHT_Y_REPORT_ID -> lastRightY
        HidDescriptor.COMPANION_REPORT_ID -> state.encode()
        else -> HidDescriptor.gamepadReport(shown(), standardOrder)
    }

    companion object {
        const val ID = "generic"
        private const val REPEAT_MS = 500L
        private const val COMPANION_TIMEOUT_NS = 1_500_000_000L // the companion speaks every 500 ms
        private val NO_FEEDBACK = Feedback(0, 0, 255)
        private val NO_RIGHT_Y = HidDescriptor.rightYReport(ControllerState.NEUTRAL)
    }
}
