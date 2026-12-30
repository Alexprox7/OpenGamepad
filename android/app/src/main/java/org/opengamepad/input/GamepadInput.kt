package org.opengamepad.input

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.opengamepad.motion.Aim
import org.opengamepad.protocol.ControllerState

/**
 * Collects input from on-screen controls, a physical controller and motion (tilt steering,
 * shake), and merges them. Motion updates come from the sensor thread.
 */
class GamepadInput {
    private val touch = MutableStateFlow(ControllerState.NEUTRAL)
    private val physical = MutableStateFlow(ControllerState.NEUTRAL)
    private val motion = MutableStateFlow(ControllerState.NEUTRAL)
    /** Aim with the phone: x, y and the dead zone to skip. Added to the right stick instead of taking its place. */
    @Volatile private var aim = floatArrayOf(0f, 0f, 0f)
    private val _merged = MutableStateFlow(ControllerState.NEUTRAL)
    val state: StateFlow<ControllerState> = _merged.asStateFlow()

    /** Physical-controller state only, used for gestures such as waking the screen. */
    val physicalState: StateFlow<ControllerState> = physical.asStateFlow()

    fun touch(transform: (ControllerState) -> ControllerState) {
        touch.update(transform)
        publish()
    }

    fun physical(transform: (ControllerState) -> ControllerState) {
        physical.update(transform)
        publish()
    }

    fun motion(transform: (ControllerState) -> ControllerState) {
        motion.update(transform)
        publish()
    }

    fun aim(x: Float, y: Float, deadZone: Float) {
        val old = aim
        if (x == 0f && y == 0f && old[0] == 0f && old[1] == 0f) return
        aim = floatArrayOf(x, y, deadZone)
        publish()
    }

    fun resetTouch() {
        touch.value = ControllerState.NEUTRAL
        publish()
    }

    @Synchronized
    private fun publish() {
        val all = ControllerState.merge(ControllerState.merge(touch.value, physical.value), motion.value)
        val (x, y, deadZone) = aim
        _merged.value = if (x == 0f && y == 0f) all else {
            val (rightX, rightY) = Aim.over(all.rightX / 32767f, all.rightY / 32767f, x, y, deadZone)
            all.copy(rightX = ControllerState.axis(rightX), rightY = ControllerState.axis(rightY))
        }
    }
}
