package org.opengamepad.ui.look

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontFamily
import android.graphics.Typeface
import androidx.compose.ui.unit.dp

val String.color: Color get() = Color(argb(this))

/** Colours, shapes and fonts of an app theme, shared by every page. */
class Tokens(
    val bg: String,
    val card: String,
    val ink: String,
    val on: String,
    val onInk: String,
    val radius: Float,
    val font: FontFamily,
    val titleFont: FontFamily = font,
    /** Notes and small text. */
    val noteFont: FontFamily = font,
    val titleSize: Float = 30f,
    val titleWeight: Int = 800,
    val weight: Int = 700,
    val cardShadow: String = "",
    val sheet: String = bg,
    val nav: Look = Look(bg = card),
    val navOn: Look = Look(bg = on, ink = onInk, form = round(18f)),
    val go: Look = Look(bg = on, ink = onInk, form = round(radius)),
    val goDown: Look = Look(bg = on, ink = onInk, form = round(radius), scale = .98f),
    val goHeight: Float = 60f,
    /** Chips for the connection and the choices: normal and selected. */
    val chip: Look = Look(sh = "inset 0 0 0 2px ${fade(ink, .32)}", ink = ink, form = round(radius)),
    val chipOn: Look = Look(bg = on, ink = onInk, form = round(radius)),
    /** Edge of the slices of a wheel, and the shadow they cast together. */
    val sliceEdge: String = "",
    val sliceShadow: String = "",
    /** Extra room for hard shadows on the right and below the cards. */
    val shadowRoom: Float = 0f,
    /** Enlarges the small text of fonts that look smaller than the others. */
    val textScale: Float = 1f,
    /** Main colour of a theme that derives the others from it. */
    val tint: String = "",
) {
    val line = fade(ink, .14)
    val off = fade(ink, .34)
    val cardLook = Look(bg = card, sh = cardShadow, ink = ink, form = round(radius))
    val light = isLight(argb(card))
    /** First colour of the background, for screens that need a plain one. */
    val plain: String = Regex("#[0-9a-fA-F]+").findAll(bg).last().value
}

val LocalTokens = staticCompositionLocalOf { FreeThemes.all.first().tokens(null) }
val tokens: Tokens @Composable @ReadOnlyComposable get() = LocalTokens.current

/** A theme of the app: its pages use [tokens], its first screen is [play]. [skin] is the matching controller. */
class HomeTheme(
    val id: String,
    @StringRes val title: Int,
    val skin: String = id,
    val variants: List<Variant> = emptyList(),
    private val make: (Variant?) -> Tokens,
    val play: @Composable (org.opengamepad.ui.home.Play) -> Unit,
) {
    private val built = HashMap<Any?, Tokens>()
    fun tokens(variant: Variant?, key: Any? = null) = built.getOrPut(variant to key) { make(variant ?: variants.firstOrNull()) }
}

/** Paints with design units equal to the current dp. Text needs a [face] resolver. */
fun DrawScope.pen(face: (FontFamily, Int) -> Typeface = { _, _ -> Typeface.DEFAULT }, block: Pen.() -> Unit) = drawIntoCanvas {
    val c = it.nativeCanvas
    val save = c.save()
    c.scale(density, density)
    Pen(c, density, face).block()
    c.restoreToCount(save)
}

/** Paints a [look] behind the content. */
fun Modifier.look(look: Art): Modifier = drawBehind { pen { look.draw(this, size.width / density, size.height / density) } }

/** Paints a [look] and keeps the touch feedback inside its outline; shadows stay outside. */
fun Modifier.box(look: Look): Modifier = look(look).clip(object : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
        androidx.compose.ui.graphics.Outline.Generic(
            android.graphics.Path(look.form.path(size.width / density.density, size.height / density.density, 0f))
                .apply { transform(android.graphics.Matrix().apply { setScale(density.density, density.density) }) }.asComposePath(),
        )
})

/** Compose shape with the corners of [round], for clipping touch feedback. */
fun shape(radius: Float, extra: Float = 0f) = androidx.compose.foundation.shape.RoundedCornerShape((radius + extra).coerceAtLeast(0f).dp)
