package org.opengamepad.motion

import org.json.JSONObject
import org.opengamepad.protocol.Buttons

/** What the controller's motion sensor reports to the Switch / Bluetooth Pro Controller. */
enum class GyroMode {
    /**
     * Like shaking a Joy-Con: the controller always reads still and level (no rotation, so no
     * camera or aiming), and only the phone's shakes come through as acceleration, scaled by
     * [MotionSettings.shakeGain] to Joy-Con strength.
     */
    SHAKE,

    /** The phone's full motion: rotation (gyro camera, aiming) and acceleration. */
    FULL,
}

/**
 * How the phone's axes reach the Switch sysmodule's virtual controller, chosen per game (verified
 * in play): [KART] sends them as they are, Mario Kart 8 Deluxe tilt steering is right; [CAPPY]
 * flips x and y of the acceleration (gravity in the console sensor's convention), Super Mario
 * Odyssey throws go where the phone points. Flipping the gyro too broke both.
 */
enum class AxisPreset { KART, CAPPY }

/** What turning the phone does: one thing at a time, or they would disturb each other. */
enum class MotionMode { OFF, STEER, AIM, SENSOR }

/** Motion options. Everything is off by default. Angles in degrees. */
data class MotionSettings(
    /** Tilt steering: rolling the phone drives the left stick X. */
    val steering: Boolean = false,
    val maxAngle: Float = 40f,
    val deadZone: Float = 3f,
    /** Response exponent: 1 linear, >1 finer control near the center. */
    val curve: Float = 1f,
    /** Also drive the left stick Y by leaning forward/back. */
    val pitchY: Boolean = false,
    val rollCenter: Float = 0f,
    val pitchCenter: Float = 0f,
    /** Shake: presses [shakeButton] for [SHAKE_PRESS_MS]. */
    val shake: Boolean = false,
    val shakeButton: Int = Buttons.RIGHT_SHOULDER,
    val shakeSensitivity: Float = 0.5f,
    /** Turning the phone moves the right stick, in every game. */
    val aim: Boolean = false,
    /** Only while the left trigger is held, as when aiming down sights. */
    val aimHeld: Boolean = true,
    val aimSpeed: Float = 1f,
    /** Part of the stick that games ignore, skipped so that small movements count. */
    val aimDeadZone: Float = .2f,
    /** Real gyro to the Switch sysmodule and the PlayStation controller of the companion (type 17), and to the Bluetooth Pro Controller. */
    val gyro: Boolean = false,
    val gyroMode: GyroMode = GyroMode.FULL,
    /** [GyroMode.SHAKE]: factor applied to the phone's linear acceleration. */
    val shakeGain: Float = 2.5f,
    val axes: AxisPreset = AxisPreset.KART,
    /** [AxisPreset.KART]: rotation multiplier, so a 45° turn of the phone steers like 90° (2×). */
    val kartGain: Float = 2f,
    /** DSU (cemuhook) server for PC emulators on UDP [DSU_PORT]. */
    val dsu: Boolean = false,
) {
    val needsTilt get() = steering || shake || aim
    val needsGyro get() = gyro || dsu || aim

    val mode get() = when { gyro -> MotionMode.SENSOR; aim -> MotionMode.AIM; steering -> MotionMode.STEER; else -> MotionMode.OFF }
    fun with(mode: MotionMode) = copy(steering = mode == MotionMode.STEER, aim = mode == MotionMode.AIM, gyro = mode == MotionMode.SENSOR)

    fun toJson(): String = JSONObject()
        .put("steering", steering)
        .put("maxAngle", maxAngle.toDouble())
        .put("deadZone", deadZone.toDouble())
        .put("curve", curve.toDouble())
        .put("pitchY", pitchY)
        .put("rollCenter", rollCenter.toDouble())
        .put("pitchCenter", pitchCenter.toDouble())
        .put("shake", shake)
        .put("shakeButton", shakeButton)
        .put("shakeSensitivity", shakeSensitivity.toDouble())
        .put("aim", aim)
        .put("aimHeld", aimHeld)
        .put("aimSpeed", aimSpeed.toDouble())
        .put("aimDeadZone", aimDeadZone.toDouble())
        .put("gyro", gyro)
        .put("gyroMode", gyroMode.name)
        .put("shakeGain", shakeGain.toDouble())
        .put("axes", axes.name)
        .put("kartGain", kartGain.toDouble())
        .put("dsu", dsu)
        .toString()

    companion object {
        const val SHAKE_PRESS_MS = 150L
        /** How far the left trigger is pulled when it counts as aiming, 0..255. */
        const val AIM_TRIGGER = 30
        const val DSU_PORT = 26760

        /** Unknown or broken JSON gives the defaults: motion stays off. */
        fun parse(json: String?): MotionSettings {
            if (json.isNullOrBlank()) return MotionSettings()
            return runCatching {
                val o = JSONObject(json)
                val d = MotionSettings()
                MotionSettings(
                    steering = o.optBoolean("steering", d.steering),
                    maxAngle = o.optDouble("maxAngle", d.maxAngle.toDouble()).toFloat().coerceIn(5f, 90f),
                    deadZone = o.optDouble("deadZone", d.deadZone.toDouble()).toFloat().coerceIn(0f, 30f),
                    curve = o.optDouble("curve", d.curve.toDouble()).toFloat().coerceIn(0.3f, 3f),
                    pitchY = o.optBoolean("pitchY", d.pitchY),
                    rollCenter = o.optDouble("rollCenter", 0.0).toFloat(),
                    pitchCenter = o.optDouble("pitchCenter", 0.0).toFloat(),
                    shake = o.optBoolean("shake", d.shake),
                    shakeButton = o.optInt("shakeButton", d.shakeButton),
                    shakeSensitivity = o.optDouble("shakeSensitivity", d.shakeSensitivity.toDouble()).toFloat().coerceIn(0f, 1f),
                    aim = o.optBoolean("aim", d.aim),
                    aimHeld = o.optBoolean("aimHeld", d.aimHeld),
                    aimSpeed = o.optDouble("aimSpeed", d.aimSpeed.toDouble()).toFloat().coerceIn(.25f, 4f),
                    aimDeadZone = o.optDouble("aimDeadZone", d.aimDeadZone.toDouble()).toFloat().coerceIn(0f, .4f),
                    gyro = o.optBoolean("gyro", d.gyro),
                    gyroMode = runCatching { GyroMode.valueOf(o.optString("gyroMode")) }.getOrDefault(d.gyroMode),
                    shakeGain = o.optDouble("shakeGain", d.shakeGain.toDouble()).toFloat().coerceIn(1f, 5f),
                    axes = runCatching { AxisPreset.valueOf(o.optString("axes")) }.getOrDefault(d.axes),
                    kartGain = o.optDouble("kartGain", d.kartGain.toDouble()).toFloat().coerceIn(1f, 4f),
                    dsu = o.optBoolean("dsu", d.dsu),
                )
            }.getOrDefault(MotionSettings())
        }
    }
}
