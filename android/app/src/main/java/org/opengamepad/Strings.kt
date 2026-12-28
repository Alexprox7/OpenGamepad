package org.opengamepad

import androidx.annotation.StringRes

/** The build for Google Play: no tips and no amiibo, which its rules make risky. Debug builds keep everything. */
val STORE get() = BuildConfig.FLAVOR == "play" && !BuildConfig.DEBUG

/**
 * Text in the system language (values/ is English, the fallback; also it, es, fr, pt, zh-Hans, zh-Hant, ja).
 * Works outside the UI too, through the application context.
 */
fun str(@StringRes id: Int, vararg args: Any): String =
    // shortcut: plain JVM unit tests have no Android resources, so they get a placeholder.
    OpenGamepadApp.instance?.localized?.getString(id, *args) ?: "#$id"
