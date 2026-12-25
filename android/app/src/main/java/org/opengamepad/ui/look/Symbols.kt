package org.opengamepad.ui.look

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import org.opengamepad.R
import org.opengamepad.ui.Faces
import kotlin.math.abs

/** The free sets of icons for wheels and macro buttons, with the side of their drawings. */
enum class IconStyle(@StringRes val title: Int, val side: Float) {
    FILL(R.string.icons_fill, 256f),
    PIXEL(R.string.icons_pixel, 24f),
}

/** The style in use, whatever the theme; set by the options. */
var iconStyle by mutableStateOf(IconStyle.FILL)

class Symbol(val icon: String, val fill: String?, val pixel: String)
class SymbolGroup(@StringRes val title: Int, vararg val signs: Symbol) {
    val symbols = signs.map { it.icon }
}

/**
 * Drawn icons. A slice still stores an emoji, so wheels move between versions and styles as they
 * are; here it becomes a drawing. Any other text is written as it is.
 */
object Symbols {
    val groups get() = SYMBOL_GROUPS

    private fun key(icon: String) = icon.replace("\uFE0F", "")
    private val byIcon by lazy { groups.flatMap { it.signs.toList() }.associateBy { key(it.icon) } }
    private val drawn = HashMap<Triple<String, IconStyle, String>, Svg>()

    fun known(icon: String) = key(icon) in byIcon

    /** SVG of [icon], or null when it is written with a font: free text, and the digits of the filled style. */
    fun source(icon: String, style: IconStyle): String? {
        val sign = byIcon[key(icon)] ?: return null
        val s = (if (style == IconStyle.FILL) sign.fill else sign.pixel) ?: return null
        return if (s.startsWith("<")) s else """<path fill="currentColor" d="$s"/>"""
    }

    /** What to write for an icon that is not drawn: the digit of a keycap emoji, or the text itself. */
    fun text(icon: String) = if (icon.endsWith('\u20E3')) icon.take(1) else icon

    fun art(icon: String, style: IconStyle, color: String): Svg? = synchronized(drawn) {
        drawn[Triple(icon, style, color)] ?: source(icon, style)?.let { Svg(it, style.side, style.side).tinted(color) }?.also { drawn[Triple(icon, style, color)] = it }
    }
}

/** [icon] centred on ([x], [y]) in a square of side [size]. */
fun Pen.symbol(icon: String, x: Float, y: Float, size: Float, color: String, font: FontFamily, style: IconStyle = iconStyle) {
    val art = Symbols.art(icon, style, color)
    if (art != null) art(art, x - size / 2, y - size / 2, size, size)
    else text(Symbols.text(icon), x, y, size * .94f, font, 900, argb(color), max = size * 1.5f)
}

/** The icon of a slice or of a macro button. It has no description: the text next to it names it. */
@Composable
fun SymbolIcon(icon: String, size: Float, color: String = tokens.ink, style: IconStyle = iconStyle) {
    val faces = Faces.of(LocalContext.current)
    val font = tokens.font
    Canvas(Modifier.size(size.dp)) { pen(faces) { symbol(icon, size / 2, size / 2, size, color, font, style) } }
}

/** Colours of the slices up to 1.5, made for a dark wheel, and what they became. */
private val BRIGHT = mapOf(
    0xFFC2373D to 0xFFFF7A5C, 0xFFB7652A to 0xFFFFB347, 0xFFB89B2A to 0xFFFFE45C, 0xFF2E7D4F to 0xFF7BE0A4,
    0xFF1F7A7A to 0xFF6FDCDC, 0xFF2F5FA8 to 0xFF8FB8FF, 0xFF6B4BB8 to 0xFFC9A7FF, 0xFFA8407F to 0xFFFF9ED2,
    0xFF55595F to 0xFFB8BCC6, 0xFF3A3F4A to 0xFFD9D9D9, 0xFF1A1C20 to 0xFFFFFFFF,
)
val SLICE_COLOURS = BRIGHT.values.toList()

/** The colour to show for a stored one. */
fun sliceColour(stored: Long) = BRIGHT[stored] ?: stored

/** A name on one line, or on two when it is long, as even as its spaces allow. */
fun twoLines(name: String): List<String> {
    val cut = name.indices.filter { name[it] == ' ' }.minByOrNull { abs(name.length - 1 - 2 * it) }
    return if (name.length <= 10 || cut == null) listOf(name) else listOf(name.take(cut), name.drop(cut + 1))
}
