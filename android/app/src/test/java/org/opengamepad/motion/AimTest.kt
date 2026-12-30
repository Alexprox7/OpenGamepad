package org.opengamepad.motion

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opengamepad.input.GamepadInput
import org.opengamepad.protocol.ControllerState
import org.opengamepad.protocol.Wire
import kotlin.math.abs

class AimTest {
    private val flat = floatArrayOf(0f, 0f, 9.81f)
    private val upright = floatArrayOf(0f, 9.81f, 0f)
    private fun aim(x: Float = 0f, y: Float = 0f, z: Float = 0f, gravity: FloatArray = flat, speed: Float = 1f) =
        Aim.vector(floatArrayOf(x, y, z), gravity, speed).toList()

    @Test
    fun `turning right looks right, however the phone is held`() {
        // Clockwise seen from above: around the axis that points up, backwards.
        val (a, _) = aim(z = -60f, gravity = flat)
        val (b, _) = aim(y = -60f, gravity = upright)
        assertEquals(60f / Aim.FULL_TURN, a, 1e-4f)
        assertEquals(a, b, 1e-4f)
        val tilted = floatArrayOf(0f, 6.94f, 6.94f)
        assertEquals(a, aim(y = -42.43f, z = -42.43f, gravity = tilted)[0], 1e-3f)
    }

    @Test
    fun `raising the top edge looks up`() = assertEquals(60f / Aim.FULL_TURN, aim(x = 60f)[1], 1e-4f)

    @Test
    fun `speed multiplies, the stick never goes past its end`() {
        assertEquals(2 * aim(x = 30f)[1], aim(x = 30f, speed = 2f)[1], 1e-4f)
        val (x, y) = aim(x = 900f, z = -900f)
        assertEquals(1f, x * x + y * y, 1e-3f)
        assertEquals(x, y, 1e-3f)
    }

    @Test
    fun `a still hand moves nothing`() = assertEquals(listOf(0f, 0f), aim(x = .3f, z = .3f))

    @Test
    fun `without gravity nothing breaks`() = assertTrue(aim(z = -60f, gravity = FloatArray(3)).all { it.isFinite() })

    @Test
    fun `the smallest movement gets past the game's dead zone, in the same direction`() {
        val (x, y) = Aim.over(0f, 0f, .03f, .04f, .2f).toList()
        assertEquals(.2f + .8f * .05f, kotlin.math.hypot(x, y), 1e-4f)
        assertEquals(.75f, x / y, 1e-3f)
        assertArrayEquals(floatArrayOf(0f, 0f), Aim.over(0f, 0f, 0f, 0f, .2f), 0f)
    }

    @Test
    fun `aim adds to a stick already moved, without a jump`() {
        val (x, y) = Aim.over(.6f, 0f, .05f, 0f, .2f).toList()
        assertEquals(.64f, x, 1e-4f)
        assertEquals(0f, y, 0f)
        assertArrayEquals(floatArrayOf(.6f, 0f), Aim.over(.6f, 0f, 0f, 0f, .2f), 0f)
    }

    @Test
    fun `it reaches the right stick next to what the fingers do`() {
        val input = GamepadInput()
        input.touch { it.copy(buttons = 1, leftX = 9000) }
        input.aim(.5f, 0f, .2f)
        assertEquals(ControllerState.axis(.6f).toFloat(), input.state.value.rightX.toFloat(), 2f)
        assertEquals(9000, input.state.value.leftX.toInt())
        input.aim(0f, 0f, .2f)
        assertEquals(0, input.state.value.rightX.toInt())
        // A stick nobody aims with keeps every value it had.
        input.touch { it.copy(rightX = 12345, rightY = -32768) }
        assertEquals(12345, input.state.value.rightX.toInt())
        assertTrue(abs(input.state.value.rightY.toInt()) == 32768)
    }

    @Test
    fun `one motion mode at a time`() {
        var s = MotionSettings().with(MotionMode.STEER)
        assertTrue(s.steering && !s.gyro && !s.aim)
        s = s.with(MotionMode.AIM)
        assertTrue(s.aim && !s.gyro && !s.steering)
        assertEquals(MotionMode.AIM, s.mode)
        s = s.with(MotionMode.SENSOR)
        assertTrue(s.gyro && !s.aim)
        assertEquals(MotionMode.OFF, s.with(MotionMode.OFF).mode)
    }

    @Test
    fun `aim settings are kept, wild ones are brought back in range`() {
        val s = MotionSettings(aim = true, aimHeld = false, aimSpeed = 2f, aimDeadZone = .1f)
        assertEquals(s, MotionSettings.parse(s.toJson()))
        assertFalse(MotionSettings.parse("{}").aim)
        val wild = MotionSettings.parse("""{"aimSpeed":900,"aimDeadZone":-3}""")
        assertTrue(wild.aimSpeed <= 4f && wild.aimDeadZone == 0f)
    }

    @Test
    fun `the hello asks for the PlayStation controller`() {
        assertArrayEquals(byteArrayOf(0, 0, 0, 0, 0, 0, 0, 7), Wire.hello(7, openGamepad = false, playStation = true))
        val ours = Wire.hello(7, openGamepad = true, playStation = true)
        assertEquals(listOf('O'.code, 'G'.code, 'P'.code, 1, 1), ours.drop(8).map { it.toInt() })
        assertEquals(0, Wire.hello(7, openGamepad = true, playStation = false).last().toInt())
    }
}
