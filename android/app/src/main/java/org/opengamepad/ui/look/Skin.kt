package org.opengamepad.ui.look

import androidx.annotation.StringRes
import androidx.compose.ui.text.font.FontFamily
import org.opengamepad.ui.PadFit

enum class Kind { FACE, SHOULDER, SYSTEM, THUMB, MACRO }

/** Colours of a theme: a named variant with its values by role. */
class Variant(@StringRes val name: Int, val swatch: String, vararg roles: Pair<String, String>) {
    private val roles = roles.toMap()
    operator fun get(role: String) = roles.getValue(role)
}

/**
 * The look of the on-screen controller. Sizes are in design units: the canvas is 844 x 390 in
 * landscape, 390 x 800 in portrait. Directions of the D-pad: 0 up, 1 down, 2 left, 3 right.
 */
abstract class Skin(val id: String) {
    abstract val font: FontFamily
    open val weight = 800
    /** Text and symbols drawn straight on the background. */
    open val ink = "#fff"
    /** Outline of the selected control in the editor. */
    open val select = "#ff5b2e"

    abstract fun back(portrait: Boolean): Art
    /** Artwork that belongs to the controls: placed by [fit] like them, so it matches on every screen. */
    open fun board(fit: PadFit): Art? = null
    abstract fun key(id: String, kind: Kind, on: Boolean): Look
    abstract fun arm(dir: Int, on: Boolean): Look
    /** Box of an arm in shares of the D-pad: left, top, width, height. */
    open fun armBox(dir: Int) = when (dir) {
        0 -> floatArrayOf(.33f, 0f, .34f, .34f)
        1 -> floatArrayOf(.33f, .66f, .34f, .34f)
        2 -> floatArrayOf(0f, .33f, .34f, .34f)
        else -> floatArrayOf(.66f, .33f, .34f, .34f)
    }
    open val hub: Look? = null
    open val hubOnTop = false
    /** Plate under the D-pad, larger than it by this many units. */
    open val plate: Pair<Float, Look>? = null
    abstract fun base(id: String): Art
    abstract fun knob(id: String): Art
    /** The knob is a dial: it turns towards the push instead of sliding. */
    open val dial = false
    /** Mark of a dial, longer with the push (0..1). */
    open fun mark(push: Float): Art? = null
    /** A drawn symbol instead of the letter of a key, or null. */
    open fun symbol(id: String): Svg? = null

    /** Pill with the device's name, in landscape. */
    open val status = Look(ink = "")
    open val statusSize = 14f
    /** Panel with the name and the functions, in portrait: box as left, top, right margins and height. */
    // A getter: [ink] is overridden and not set yet while this class is built.
    open val window: Look get() = Look(bg = fade(ink, .09), form = round(26f), ink = ink)
    open val windowBox = floatArrayOf(16f, 20f, 16f, 252f)
    open val windowTitle = 31f
    /** The name sits on a small display of its own inside the window. */
    open val display: Look? = null
    /** Font of the name and its state; weight 400 for the pixel and display fonts. */
    open val windowFont: FontFamily get() = font
    open val statusWeight = 700
    /** The name is written with the segments of a pocket recorder. */
    open val segments = false
    /** A drawn sign instead of the name: title and state. */
    open val sign: (@androidx.compose.runtime.Composable (String, String) -> Unit)? = null

    private val keys = HashMap<Triple<String, Kind, Boolean>, Look>()
    fun keyLook(id: String, kind: Kind, on: Boolean) = synchronized(keys) { keys.getOrPut(Triple(id, kind, on)) { key(id, kind, on) } }
    private val arms = HashMap<Pair<Int, Boolean>, Look>()
    fun armLook(dir: Int, on: Boolean) = synchronized(arms) { arms.getOrPut(dir to on) { arm(dir, on) } }
    private val arts = HashMap<String, Art>()
    fun art(name: String, make: () -> Art) = synchronized(arts) { arts.getOrPut(name, make) }

    /** Corners of a D-pad arm: rounded only at its outer end. */
    protected fun armForm(dir: Int, r: Float) = when (dir) {
        0 -> round(r, r, 0f, 0f)
        1 -> round(0f, 0f, r, r)
        2 -> round(r, 0f, 0f, r)
        else -> round(0f, r, r, 0f)
    }

    /** Colour by position of the four face buttons, or null for the other controls. */
    protected fun abxy(id: String, a: String, b: String, x: String, y: String) = when (id) { "A" -> a; "B" -> b; "X" -> x; "Y" -> y; else -> null }
}

/** A skin in the list: how to build it for each colour of its theme. */
class SkinSpec(val id: String, @StringRes val title: Int, val variants: List<Variant> = emptyList(), private val make: (Variant?) -> Skin) {
    private val built = HashMap<Any?, Skin>()

    /** [key] tells apart variants that change at run time (the wallpaper's colour). */
    fun skin(variant: Int, key: Any? = null): Skin = synchronized(built) {
        built.getOrPut(variant to key) { make(variants.getOrNull(variant) ?: variants.firstOrNull()) }
    }
}
