package org.opengamepad.ui

import androidx.annotation.StringRes
import org.opengamepad.R
import org.opengamepad.ui.look.Kind
import kotlin.math.min

enum class Shape { KEY, STICK, DPAD, WHEEL }

/** A control at its place on the design canvas (centre and size). */
class Control(val id: String, val shape: Shape, val kind: Kind, val x: Float, val y: Float, val w: Float, val h: Float)

/** The controller's canvas: 844 x 390 in landscape, 390 x 800 in portrait. */
object PadCanvas {
    const val LONG = 844f
    const val SHORT = 390f
    const val TALL = 800f
    const val FACE = "FACE"
    const val MIN_SCALE = .6f
    const val MAX_SCALE = 1.8f

    private fun c(id: String, shape: Shape, kind: Kind, x: Int, y: Int, w: Int, h: Int = w) =
        Control(id, shape, kind, x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat())

    private val landscape = listOf(
        c("LT", Shape.KEY, Kind.SHOULDER, 78, 42, 96, 46), c("LB", Shape.KEY, Kind.SHOULDER, 186, 42, 96, 46),
        c("RB", Shape.KEY, Kind.SHOULDER, 658, 42, 96, 46), c("RT", Shape.KEY, Kind.SHOULDER, 766, 42, 96, 46),
        c("LS", Shape.STICK, Kind.THUMB, 142, 178, 158), c("DPAD", Shape.DPAD, Kind.THUMB, 292, 300, 126), c("RS", Shape.STICK, Kind.THUMB, 552, 300, 130),
        c("Y", Shape.KEY, Kind.FACE, 712, 124, 58), c("X", Shape.KEY, Kind.FACE, 652, 184, 58), c("B", Shape.KEY, Kind.FACE, 772, 184, 58), c("A", Shape.KEY, Kind.FACE, 712, 244, 58),
        c("BACK", Shape.KEY, Kind.SYSTEM, 366, 118, 42), c("GUIDE", Shape.KEY, Kind.SYSTEM, 422, 118, 50), c("START", Shape.KEY, Kind.SYSTEM, 478, 118, 42),
        c("L3", Shape.KEY, Kind.THUMB, 62, 326, 46), c("R3", Shape.KEY, Kind.THUMB, 782, 326, 46),
    )
    private val portrait = listOf(
        c("LT", Shape.KEY, Kind.SHOULDER, 56, 318, 72, 48), c("LB", Shape.KEY, Kind.SHOULDER, 138, 318, 72, 48),
        c("RB", Shape.KEY, Kind.SHOULDER, 252, 318, 72, 48), c("RT", Shape.KEY, Kind.SHOULDER, 334, 318, 72, 48),
        c("LS", Shape.STICK, Kind.THUMB, 98, 438, 148), c("RS", Shape.STICK, Kind.THUMB, 304, 438, 126), c("DPAD", Shape.DPAD, Kind.THUMB, 92, 612, 136),
        c("Y", Shape.KEY, Kind.FACE, 292, 554, 58), c("X", Shape.KEY, Kind.FACE, 234, 612, 58), c("B", Shape.KEY, Kind.FACE, 350, 612, 58), c("A", Shape.KEY, Kind.FACE, 292, 670, 58),
        c("L3", Shape.KEY, Kind.THUMB, 46, 748, 46), c("BACK", Shape.KEY, Kind.SYSTEM, 122, 748, 44), c("GUIDE", Shape.KEY, Kind.SYSTEM, 195, 748, 52),
        c("START", Shape.KEY, Kind.SYSTEM, 268, 748, 44), c("R3", Shape.KEY, Kind.THUMB, 344, 748, 46),
    )

    /** Controls of an orientation. With [wheel], A B X Y are one round control; macros start at the centre. */
    fun controls(portrait: Boolean, wheel: Boolean = false, macros: List<MacroPad> = emptyList()): List<Control> {
        val all = if (portrait) this.portrait else landscape
        val y = all.first { it.id == "Y" }
        val a = all.first { it.id == "A" }
        return all.filter { !(wheel && it.kind == Kind.FACE) } +
            (if (wheel) listOf(Control(FACE, Shape.WHEEL, Kind.FACE, y.x, (y.y + a.y) / 2, 178f, 178f)) else emptyList()) +
            macros.map { Control(it.id, Shape.KEY, Kind.MACRO, if (portrait) SHORT / 2 else LONG / 2, if (portrait) 520f else 200f, 54f, 54f) }
    }

    /** A layout given as id to (x, y, size) of the controls it moves, plus the ones it hides. */
    private fun ready(name: String, portrait: Boolean, hidden: Set<String>, vararg at: Pair<String, Triple<Float, Float, Float>>): PadLayout {
        val base = controls(portrait).associateBy { it.id }
        return PadLayout(
            name, portrait, hidden = hidden,
            offsets = at.associate { (id, p) -> id to (p.first - base.getValue(id).x to p.second - base.getValue(id).y) },
            scales = at.associate { (id, p) -> id to p.third },
        )
    }

    const val FIGHT = "@fight"
    const val TWO = "@two"

    /** Ready layouts, next to the full one (no name). Their names start with "@": users cannot pick one. */
    val ready = listOf(
        ready(FIGHT, false, setOf("LS", "RS", "L3", "R3", "LT"), "LB" to Triple(60f, 42f, 1f), "DPAD" to Triple(170f, 226f, 1.62f),
            "X" to Triple(560f, 170f, 1.34f), "Y" to Triple(656f, 146f, 1.34f), "RB" to Triple(762f, 150f, .92f),
            "A" to Triple(560f, 270f, 1.34f), "B" to Triple(656f, 246f, 1.34f), "RT" to Triple(762f, 250f, .92f)),
        ready(TWO, true, setOf("LS", "RS", "L3", "R3", "X", "Y", "LT", "RT", "GUIDE"), "LB" to Triple(60f, 380f, 1.1f), "RB" to Triple(330f, 380f, 1.1f),
            "DPAD" to Triple(104f, 536f, 1.22f), "B" to Triple(250f, 566f, 1.32f), "A" to Triple(334f, 510f, 1.32f),
            "BACK" to Triple(150f, 706f, 1.1f), "START" to Triple(240f, 706f, 1.1f)),
    )

    @StringRes
    fun readyTitle(name: String): Int? = when (name) { "" -> R.string.layout_full; FIGHT -> R.string.layout_fight; TWO -> R.string.layout_two; else -> null }
}

/**
 * Puts the design canvas on a screen of [w] x [h] dp: one scale for everything, then the left part
 * stays at the left edge, the right part at the right edge, and the lower part at the bottom.
 */
class PadFit(val w: Float, val h: Float) {
    val portrait = h > w
    private val cw = if (portrait) PadCanvas.SHORT else PadCanvas.LONG
    private val ch = if (portrait) PadCanvas.TALL else PadCanvas.SHORT
    val scale = min(w / cw, h / ch)

    fun x(c: Control, dx: Float) = x(c.x) + dx * scale
    fun y(c: Control, dy: Float) = y(c.y) + dy * scale

    /** Where a point of the canvas falls, for artwork that must stay with the controls. */
    fun x(at: Float) = when {
        at < cw * .42f -> at * scale
        at > cw * .58f -> w - (cw - at) * scale
        else -> w / 2 + (at - cw / 2) * scale
    }

    fun y(at: Float) = if (!portrait && at < 60) at * scale else h - (ch - at) * scale
}
