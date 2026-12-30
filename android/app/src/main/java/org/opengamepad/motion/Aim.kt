package org.opengamepad.motion

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sign

/** Turns of the phone to a right stick, for games that do not read a gyroscope. Pure functions, unit tested. */
object Aim {
    /** Degrees per second that push the stick to its end at speed 1. */
    const val FULL_TURN = 160f
    /** Slower than this it is the hand that shakes. */
    private const val STILL = 0.7f

    /**
     * Where the view goes, -1..1 for each axis (right and up are positive), from the turns in degrees per second.
     * Left and right come from the turn around the vertical of the room, so that the phone can be held flat or
     * upright; some leaning is allowed for, as nobody turns exactly around that line.
     */
    fun vector(gyro: FloatArray, gravity: FloatArray, speed: Float): FloatArray {
        val g = hypot(hypot(gravity[0], gravity[1]), gravity[2])
        val around = if (g > 0f) (gyro[1] * gravity[1] + gyro[2] * gravity[2]) / g else 0f
        val turn = -sign(around) * min(abs(around) * 1.41f, hypot(gyro[1], gyro[2]))
        val size = hypot(turn, gyro[0])
        if (size < STILL) return floatArrayOf(0f, 0f)
        val scale = min(size * speed / FULL_TURN, 1f) / size
        return floatArrayOf(turn * scale, gyro[0] * scale)
    }

    /**
     * Adds the aim [x], [y] to the stick [stickX], [stickY]. Games ignore the first [deadZone] of a stick: when the
     * finger has not left it yet, the aim starts from its edge and even the smallest movement counts.
     */
    fun over(stickX: Float, stickY: Float, x: Float, y: Float, deadZone: Float): FloatArray {
        val size = hypot(x, y)
        if (size == 0f) return floatArrayOf(stickX, stickY)
        if (hypot(stickX, stickY) > deadZone) {
            return floatArrayOf((stickX + x * (1 - deadZone)).coerceIn(-1f, 1f), (stickY + y * (1 - deadZone)).coerceIn(-1f, 1f))
        }
        val scale = (deadZone + (1 - deadZone) * size) / size
        return floatArrayOf(x * scale, y * scale)
    }
}
