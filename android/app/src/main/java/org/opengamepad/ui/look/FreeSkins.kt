package org.opengamepad.ui.look

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.setValue
import org.opengamepad.R
import org.opengamepad.ui.PadFit

internal fun flat(css: String) = Look(bg = css)

/** Skins of the open app. The values come from the approved drafts and read like their CSS. */
object FreeSkins {
    val posterColours = listOf(
        Variant(R.string.colour_sky, "#5fc9f3", "main" to "#5fc9f3", "on" to "#ffe45c"),
        Variant(R.string.colour_coral, "#ff7a5c", "main" to "#ff7a5c", "on" to "#ffffff"),
        Variant(R.string.colour_mint, "#7be0a4", "main" to "#7be0a4", "on" to "#ff9ed2"),
    )
    val classicColours = listOf(
        listOf("#131519", "#1b1e24", "#2f343e", "#eceef2", "#7c9cff", "#0b1230"),
        listOf("#000000", "#070708", "#2b2b30", "#f2f1ec", "#f2f1ec", "#000000"),
        listOf("#16171a", "#24262b", "#363a42", "#f2f2ee", "#ff5520", "#1a0d08"),
        listOf("#e9e7e1", "#faf9f6", "#cfcbc1", "#161616", "#ff4f17", "#1a0d08"),
    ).zip(listOf(R.string.colour_anthracite, R.string.theme_oled, R.string.colour_graphite, R.string.colour_stone)) { c, name ->
        Variant(name, c[0], "bg" to c[0], "card" to c[1], "line" to c[2], "ink" to c[3], "on" to c[4], "onInk" to c[5])
    }

    /** Hue of the phone's wallpaper, set by the activity. */
    var hue by mutableDoubleStateOf(200.0)

    val all = listOf(
        SkinSpec("M", R.string.theme_manifesto, posterColours) { Poster(it!!) },
        SkinSpec("C", R.string.theme_pocket) { Pocket() },
        SkinSpec("L", R.string.theme_classic, classicColours) { Classic(it!!) },
        SkinSpec("D", R.string.theme_matte) { Matte() },
        SkinSpec("O", R.string.theme_outline) { Outline() },
        SkinSpec("Y", R.string.theme_yours) { Yours(hue) },
        SkinSpec("F", R.string.theme_forms) { Forms() },
        SkinSpec("N", R.string.theme_lounge) { Lounge() },
    )
}

/** Thick outlines and hard shadows. */
private class Poster(private val v: Variant) : Skin("M") {
    override val font = Fonts.archivo
    override val weight = 900
    override val ink = "#111"
    override val select = "#fff"
    override fun back(portrait: Boolean) = flat(v["main"])
    private fun face(on: Boolean, form: Form, c: String = "#fff") =
        Look(bg = c, ink = ink, form = form, sh = if (on) "0 0 0 3px #111" else "0 0 0 3px #111,4px 5px 0 3px #111", dx = if (on) 4f else 0f, dy = if (on) 5f else 0f)
    override fun key(id: String, kind: Kind, on: Boolean) = face(on, if (kind == Kind.SHOULDER) round(0f) else Disc, if (id == "A") v["on"] else "#fff")
    override fun arm(dir: Int, on: Boolean) = face(on, round(0f))
    override fun base(id: String) = Look(bg = "#111", form = Disc)
    override fun knob(id: String) = Look(bg = v["on"], sh = "0 0 0 3px #111", form = Disc)
    override val status = Look(ink = ink)
    override val window = Look(bg = "#fff", sh = "0 0 0 3px #111,6px 6px 0 3px #111", ink = ink)
}

private const val GLASS = "linear-gradient(170deg,#c2cca4,#a5b186)"

private class Pocket : Skin("C") {
    override val font = Fonts.saira
    override val ink = "#f1e8d8"
    override fun back(portrait: Boolean) = flat("linear-gradient(#46322b,#2c1e1a)")
    override fun key(id: String, kind: Kind, on: Boolean): Look {
        val (face, side) = when (id) { "A" -> "#e3aa2f" to "#96690b"; "B" -> "#79bbd3" to "#3c7288"; else -> "#f1e8d8" to "#a5977f" }
        return Look(
            bg = face, ink = "#2a1c17", form = round(12f), dy = if (on) 4f else 0f,
            sh = if (on) "0 1px 0 #1d1311,0 0 0 4px #1d1311" else "0 5px 0 $side,inset 0 1px 0 #ffffff80,0 0 0 4px #1d1311",
        )
    }
    override fun arm(dir: Int, on: Boolean) = Look(bg = if (on) "#e3aa2f" else "#f1e8d8", sh = "0 4px 0 #a5977f,0 0 0 3px #1d1311", form = round(7f))
    override fun base(id: String) = Look(bg = "#1d1311", sh = "0 1px 0 #ffffff30", form = Disc)
    override fun knob(id: String) = Look(
        bg = "repeating-conic-gradient(#d9cfbc 0 6deg,#a5977f 6deg 12deg)", sh = "0 10px 12px #000b", form = Disc,
        gap = 9f, inside = Look(bg = "#f1e8d8", form = Disc),
    )
    override val status = Look(bg = GLASS, sh = "0 0 0 6px #1a1110,inset 0 2px 4px #0006", form = round(6f), ink = "#1f2716")
    override val window = Look(bg = "#1a1110", form = round(16f), ink = "#f1e8d8")
    override val display = Look(bg = GLASS, sh = "inset 0 3px 7px #0007", form = round(6f), ink = "#1f2716")
    override val segments = true
}

private class Classic(v: Variant) : Skin("L") {
    private val card = v["card"]; private val line = v["line"]; private val text = v["ink"]; private val bg = v["bg"]
    private val dark = v.name != R.string.colour_stone
    private val dots = v.name == R.string.theme_oled
    override val font = androidx.compose.ui.text.font.FontFamily.Default
    override val weight = 500
    override val ink = mix(text, .85, bg)
    override val select = v["on"]
    override fun back(portrait: Boolean) = flat(if (dots) "radial-gradient(circle,#ffffff24 1px,#ffffff00 1.300px) 0 0/16px 16px,#000" else bg)
    override fun key(id: String, kind: Kind, on: Boolean) = Look(
        bg = if (on) mix(card, .8, text) else card, sh = "inset 0 0 0 1px $line", form = round(29f),
        // The four colours are for dark surfaces: on stone they are deepened to stay readable.
        ink = abxy(id, "#6fcf97", "#eb5757", "#56a8f5", "#f2c94c")?.let { if (dark) it else mix(it, .55, "#000") } ?: ink,
    )
    override fun arm(dir: Int, on: Boolean) = Look(bg = if (on) mix(card, .8, text) else card, sh = "inset 0 0 0 1px $line", form = round(5f))
    override fun base(id: String) = Look(bg = card, sh = "inset 0 0 0 1px $line", form = Disc)
    override fun knob(id: String) = Look(bg = mix(text, .4, card), form = Disc)
    override val status = Look(ink = ink)
    override val window = Look(bg = mix(ink, .09, bg), form = round(26f), ink = ink)
}

/** Dark satin keys with an orange rim while pressed. */
private class Matte : Skin("D") {
    override val font = Fonts.archivo
    override val ink = "#f2f2ee"
    override fun back(portrait: Boolean) = flat("linear-gradient(#26282c,#1b1c1f)")
    private val rim = "0 0 0 5px #17181b"
    private fun face(on: Boolean, form: Form, text: String) = Look(
        bg = "linear-gradient(#24262a,#34373c)", ink = text, form = form,
        sh = if (on) "$rim,inset 0 0 0 3px #ff5520" else "$rim,0 1px 0 5px #ffffff1c,inset 0 1px 2px #0009",
    )
    override fun key(id: String, kind: Kind, on: Boolean) =
        face(on, if (kind == Kind.SHOULDER) round(15f) else Disc, abxy(id, "#7edca3", "#ff8076", "#7dbcff", "#f7d264") ?: ink)
    override fun arm(dir: Int, on: Boolean) = face(on, round(9f), ink)
    override fun base(id: String) = Look(bg = "#141518", sh = "0 1px 0 #ffffff24,inset 0 3px 8px #000", form = Disc)
    override fun knob(id: String) = Look(bg = "radial-gradient(circle,#2b2e33 55%,#43474e 58%)", sh = "0 8px 12px #000a", form = Disc)
    override val status = Look(ink = ink)
}

private class Outline : Skin("O") {
    override val font = Fonts.mplus
    override val weight = 500
    override val ink = "#dfe5e8"
    private val edge = "inset 0 0 0 2px #7d878c"
    override fun back(portrait: Boolean) = flat("#000")
    override fun key(id: String, kind: Kind, on: Boolean) = Look(
        bg = if (on) "#dfe5e8" else "", ink = if (on) "#000" else ink, sh = edge, form = if (kind == Kind.SHOULDER) round(14f) else Disc,
    )
    override fun arm(dir: Int, on: Boolean) = Look(bg = if (on) "#dfe5e8" else "", sh = edge, form = round(9f))
    override fun base(id: String) = Look(sh = edge, form = Disc)
    override fun knob(id: String) = Look(sh = "inset 0 0 0 2px #dfe5e8", form = Disc)
    override val status = Look(ink = ink)
    override val window = Look(sh = edge, form = round(26f), ink = ink)
}

/** Shapes instead of letters. */
private class Forms : Skin("F") {
    override val font = Fonts.mplus
    override val weight = 700
    override val ink = "#20252b"
    override fun back(portrait: Boolean) = flat("#e9ecf0")
    private fun face(on: Boolean, form: Form) = Look(
        bg = if (on) "#20252b" else "#fff", ink = if (on) "#fff" else ink, sh = "0 2px 0 #b8c0c9,0 0 0 1px #cfd6dd", form = form,
    )
    override fun key(id: String, kind: Kind, on: Boolean) = face(on, if (kind == Kind.SHOULDER) round(12f, 12f, 20f, 20f) else Disc)
    override fun arm(dir: Int, on: Boolean) = face(on, round(10f))
    override fun base(id: String) = Look(bg = "#d3d9e0", form = Disc)
    override fun knob(id: String) = Look(bg = "#20252b", sh = "inset 0 0 0 7px #39414a", form = Disc)
    override val status = Look(ink = ink)
    override val window = Look(bg = "#fff", form = round(26f), ink = ink)
    override fun symbol(id: String) = Glyphs.shapes[id]
}

/** Dark panel of the mid-eighties pad, around everything but the shoulders (and, in portrait, the last row): left, top, right, bottom. */
internal fun loungePanel(fit: PadFit) =
    if (fit.portrait) floatArrayOf(-8f, fit.y(351f), fit.w + 8, fit.y(711f)) else floatArrayOf(fit.x(18f), fit.y(78f), fit.x(826f), fit.y(381f))

/** Grey plastic and red buttons of the mid-eighties. */
private class Lounge : Skin("N") {
    override val font = Fonts.saira
    override val ink = "#2a2a2a"
    override val select = "#1d5fd0"
    private val panel = Look(bg = "#262626", sh = "0 0 0 4px #8c8b86,0 0 0 5px #6b6a66", form = round(14f))
    private val band = Look(bg = "#262626", sh = "0 0 0 4px #8c8b86,0 0 0 5px #6b6a66")
    private val tray = Look(bg = "#a3a29d", form = round(8f))
    private val groove = Look(bg = "#8c8b86", form = round(3f))
    override fun back(portrait: Boolean) = flat("#d4d2cc")
    override fun board(fit: PadFit) = art { w, _ ->
        val (left, top, right, bottom) = loungePanel(fit)
        art(if (fit.portrait) band else panel, left, top, right - left, bottom - top)
        if (!fit.portrait) {
            // Tray of the three middle buttons, and the grooves under it.
            val s = fit.scale
            art(tray, w / 2 - 88 * s, fit.y(86f), 176 * s, 64 * s)
            for (i in 0..2) art(groove, w / 2 - 88 * s, fit.y(162f + i * 18), 176 * s, 7 * s)
        }
    }
    override fun key(id: String, kind: Kind, on: Boolean) = when (kind) {
        Kind.FACE -> Look(
            bg = if (on) "#8d0f12" else "radial-gradient(circle at 38% 30%,#e8564c,#b4161a 60%)", form = Disc,
            sh = "0 0 0 6px #d4d2cc,0 0 0 8px #7d7c78,inset 0 -3px 4px #0005",
        )
        Kind.SHOULDER -> Look(bg = "#8f8e89", ink = ink, sh = if (on) "0 1px 0 #6b6a66" else "0 4px 0 #6b6a66", form = round(9f), dy = if (on) 3f else 0f, light = if (on) .85f else 1f)
        else -> Look(bg = if (on) "#6a6a6a" else "#4a4a4a", ink = "#e9e7e1", sh = "0 0 0 3px #8c8b86", form = Disc)
    }
    override val plate = 8f to Look(bg = "#d4d2cc", form = round(12f))
    override fun arm(dir: Int, on: Boolean) = Look(bg = if (on) "#4d4d4d" else "#181818", form = round(4f))
    override val hub = flat("#181818")
    override fun base(id: String) = Look(bg = "#d4d2cc", sh = "inset 0 0 0 5px #8c8b86", form = Disc)
    override fun knob(id: String) = Look(bg = "radial-gradient(circle at 40% 30%,#555,#161616 65%)", form = Disc)
    override val status = Look(ink = ink)
    override val window = Look(bg = "#8f8e89", form = round(8f), ink = ink)
}

/** Colours taken from the phone's wallpaper. */
class YoursColours(hue: Double) {
    val c1 = oklch(.93, .035, hue); val c2 = oklch(.87, .06, hue); val c3 = oklch(.45, .1, hue)
    val c4 = oklch(.25, .05, hue); val c5 = oklch(.8, .1, hue + 70); val c6 = oklch(.93, .07, hue + 55); val c7 = oklch(.68, .1, hue)
    val paper = oklch(.965, .016, hue); val card = oklch(.915, .035, hue)
}

private class Yours(hue: Double) : Skin("Y") {
    private val c = YoursColours(hue)
    override val font = Fonts.robotoFlex
    override val ink = c.c4
    override val select = c.c3
    override fun back(portrait: Boolean) = flat(c.c1)
    override fun key(id: String, kind: Kind, on: Boolean) = Look(
        bg = if (on) c.c5 else if (id == "A") c.c3 else c.c2, ink = if (!on && id == "A") "#fff" else c.c4,
        form = if (kind == Kind.SHOULDER) round(if (on) 10f else 23f) else if (on && kind == Kind.FACE) round(18.5f) else Disc,
    )
    override fun arm(dir: Int, on: Boolean) = Look(bg = if (on) c.c5 else c.c2, form = armForm(dir, 20f))
    override val hub = flat(c.c2)
    override fun base(id: String) = Look(bg = c.c2, form = Disc)
    override fun knob(id: String) = Look(bg = c.c3, form = Disc)
    override val status = Look(ink = ink)
    override val window = Look(bg = c.c2, form = round(26f), ink = ink)
}
