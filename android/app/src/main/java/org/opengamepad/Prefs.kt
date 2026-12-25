package org.opengamepad

import android.content.Context
import android.provider.Settings
import org.opengamepad.screen.SaverMode
import org.opengamepad.ui.TriggerTravel
import java.security.SecureRandom

class Prefs(context: Context) {
    private val prefs = context.getSharedPreferences("opengamepad", Context.MODE_PRIVATE)
    @Suppress("DEPRECATION") // Its replacement only applies the setting, it does not read it.
    private val touchFeedback = Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0

    /** Random identifier sent in the handshake, stable across launches like the original. */
    val deviceId: Long
        get() {
            if (!prefs.contains(KEY_DEVICE_ID)) {
                prefs.edit().putLong(KEY_DEVICE_ID, SecureRandom().nextLong()).apply()
            }
            return prefs.getLong(KEY_DEVICE_ID, 0L)
        }

    /** TV address for the ADB mode (Fire TV). */
    var adbHost: String
        get() = prefs.getString(KEY_ADB_HOST, "") ?: ""
        set(value) = prefs.edit().putString(KEY_ADB_HOST, value).apply()

    /** Saved TVs for the ADB mode: address to name (the address when unnamed), in insertion order. */
    var adbSaved: List<Pair<String, String>>
        get() = runCatching {
            val array = org.json.JSONArray(prefs.getString(KEY_ADB_SAVED, "[]"))
            List(array.length()) { array.getJSONObject(it).let { o -> o.getString("host") to o.getString("name") } }
        }.getOrDefault(emptyList())
        set(value) = prefs.edit().putString(
            KEY_ADB_SAVED,
            org.json.JSONArray(value.map { (host, name) -> org.json.JSONObject().put("host", host).put("name", name) }).toString(),
        ).apply()

    var lastTarget: String
        get() = prefs.getString(KEY_LAST_TARGET, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_TARGET, value).apply()

    var saverMode: SaverMode
        get() = runCatching { SaverMode.valueOf(prefs.getString(KEY_SAVER_MODE, null) ?: "") }
            .getOrDefault(SaverMode.BLACK)
        set(value) = prefs.edit().putString(KEY_SAVER_MODE, value.name).apply()

    var macroJson: String
        get() = prefs.getString(KEY_MACROS, null) ?: org.opengamepad.macro.MacroConfig.EXAMPLE
        set(value) = prefs.edit().putString(KEY_MACROS, value).apply()

    /** False while the macros are still the examples of the first start. */
    val hasMacros get() = prefs.contains(KEY_MACROS)

    /** Bluetooth gamepad mode stays on across launches once enabled. */
    var bluetoothEnabled: Boolean
        get() = prefs.getBoolean(KEY_BLUETOOTH, false)
        set(value) = prefs.edit().putBoolean(KEY_BLUETOOTH, value).apply()

    /** Bluetooth profile id: GenericGamepadProfile.ID or SwitchProProfile.ID. */
    var bluetoothProfile: String
        get() = prefs.getString(KEY_BLUETOOTH_PROFILE, null) ?: org.opengamepad.bt.GenericGamepadProfile.ID
        set(value) = prefs.edit().putString(KEY_BLUETOOTH_PROFILE, value).apply()

    /** Class of device the phone had before Switch mode changed it, or -1. */
    var originalDeviceClass: Int
        get() = prefs.getInt(KEY_ORIGINAL_CLASS, -1)
        set(value) = prefs.edit().putInt(KEY_ORIGINAL_CLASS, value).apply()

    /** Motion options as JSON (MotionSettings); missing means everything off. */
    var motionJson: String?
        get() = prefs.getString(KEY_MOTION, null)
        set(value) = prefs.edit().putString(KEY_MOTION, value).apply()

    /** Phone vibration for the game's rumble (companions, Bluetooth Pro Controller). */
    var rumble: Boolean
        get() = prefs.getBoolean(KEY_RUMBLE, true)
        set(value) = prefs.edit().putBoolean(KEY_RUMBLE, value).apply()

    var orientation: ScreenOrientation
        get() = runCatching { ScreenOrientation.valueOf(prefs.getString(KEY_ORIENTATION, null)!!) }
            .getOrDefault(ScreenOrientation.LANDSCAPE)
        set(value) = prefs.edit().putString(KEY_ORIENTATION, value.name).apply()

    /** Used before this version: no guide at the first start. */
    val returning = prefs.contains(KEY_DEVICE_ID)
    /** Colour theme of the versions up to 1.4: DARK or OLED. */
    val wasOled: Boolean get() = prefs.getString("theme", null) == "OLED"

    fun text(key: String, default: String = ""): String = prefs.getString(key, null) ?: default
    fun setText(key: String, value: String) = prefs.edit().putString(key, value).apply()
    fun flag(key: String, default: Boolean = false) = prefs.getBoolean(key, default)
    fun setFlag(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()

    /** App language: "" follows the system, otherwise a tag from OpenGamepadApp.LANGUAGES. */
    var language: String
        get() = prefs.getString(KEY_LANGUAGE, null) ?: ""
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value).apply()

    /** A B X Y drawn as one round button in four slices. */
    var faceWheel: Boolean
        get() = prefs.getBoolean(KEY_FACE_WHEEL, false)
        set(value) = prefs.edit().putBoolean(KEY_FACE_WHEEL, value).apply()

    /** Left stick centred where the thumb lands. */
    var floatingStick: Boolean
        get() = prefs.getBoolean(KEY_FLOATING_STICK, false)
        set(value) = prefs.edit().putBoolean(KEY_FLOATING_STICK, value).apply()

    var floatingRight: Boolean
        get() = prefs.getBoolean(KEY_FLOATING_RIGHT, false)
        set(value) = prefs.edit().putBoolean(KEY_FLOATING_RIGHT, value).apply()

    /** LT and RT ease when the finger slides down. */
    var gradualTriggers: Boolean
        get() = prefs.getBoolean(KEY_GRADUAL_TRIGGERS, false)
        set(value) = prefs.edit().putBoolean(KEY_GRADUAL_TRIGGERS, value).apply()

    var triggerTravel: TriggerTravel
        get() = runCatching { TriggerTravel.valueOf(prefs.getString(KEY_TRIGGER_TRAVEL, null)!!) }.getOrDefault(TriggerTravel.MEDIUM)
        set(value) = prefs.edit().putString(KEY_TRIGGER_TRAVEL, value.name).apply()

    /** A tap of the vibrator at the ends of their travel; until chosen, like the phone's own touch feedback. */
    var triggerTap: Boolean
        get() = prefs.getBoolean(KEY_TRIGGER_TAP, touchFeedback)
        set(value) = prefs.edit().putBoolean(KEY_TRIGGER_TAP, value).apply()

    var padLayouts: List<org.opengamepad.ui.PadLayout>
        get() = org.opengamepad.ui.PadLayout.listFromJson(prefs.getString(KEY_PAD_LAYOUTS, "[]") ?: "[]")
        set(value) = prefs.edit().putString(KEY_PAD_LAYOUTS, org.opengamepad.ui.PadLayout.listToJson(value)).apply()

    /** Name of the active layout per orientation; empty = the default layout. */
    fun activeLayout(portrait: Boolean): String = prefs.getString(if (portrait) KEY_PAD_PORTRAIT else KEY_PAD_LANDSCAPE, "") ?: ""
    fun setActiveLayout(portrait: Boolean, name: String) =
        prefs.edit().putString(if (portrait) KEY_PAD_PORTRAIT else KEY_PAD_LANDSCAPE, name).apply()

    /** The sensor's centring hint was shown once. */
    var motionHintShown: Boolean
        get() = prefs.getBoolean(KEY_MOTION_HINT, false)
        set(value) = prefs.edit().putBoolean(KEY_MOTION_HINT, value).apply()

    private companion object {
        const val KEY_ORIENTATION = "orientation"
        const val KEY_LANGUAGE = "language"
        const val KEY_MOTION_HINT = "motion_hint"
        const val KEY_RUMBLE = "rumble"
        const val KEY_MOTION = "motion"
        const val KEY_ORIGINAL_CLASS = "original_device_class"
        const val KEY_BLUETOOTH_PROFILE = "bluetooth_profile"
        const val KEY_BLUETOOTH = "bluetooth_enabled"
        const val KEY_MACROS = "macros_v2"
        const val KEY_DEVICE_ID = "device_id"
        const val KEY_LAST_TARGET = "last_target"
        const val KEY_ADB_HOST = "adb_host"
        const val KEY_ADB_SAVED = "adb_saved"
        const val KEY_FACE_WHEEL = "face_wheel"
        const val KEY_FLOATING_STICK = "floating_stick"
        const val KEY_FLOATING_RIGHT = "floating_right"
        const val KEY_GRADUAL_TRIGGERS = "gradual_triggers"
        const val KEY_TRIGGER_TRAVEL = "trigger_travel"
        const val KEY_TRIGGER_TAP = "trigger_tap"
        const val KEY_PAD_LAYOUTS = "pad_layouts"
        const val KEY_PAD_LANDSCAPE = "pad_landscape"
        const val KEY_PAD_PORTRAIT = "pad_portrait"
        const val KEY_SAVER_MODE = "saver_mode"
    }
}

/** Screen orientation of the controller; the menus are always upright. [LANDSCAPE]: cameras on the left, USB-C on the right. */
enum class ScreenOrientation(val android: Int) {
    LANDSCAPE(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE),
    REVERSE(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE),
    /** Turns with the phone only when Android's auto-rotate is on. */
    SYSTEM(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_USER),
    /** Game Boy-style vertical layout. */
    PORTRAIT(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),
}
