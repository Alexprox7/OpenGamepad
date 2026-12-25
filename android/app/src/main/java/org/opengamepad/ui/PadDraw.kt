package org.opengamepad.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.opengamepad.ui.look.Glyphs
import org.opengamepad.ui.look.Kind
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.Pen
import org.opengamepad.ui.look.Skin
import org.opengamepad.ui.look.Svg
import org.opengamepad.ui.look.Symbols
import org.opengamepad.ui.look.argb
import org.opengamepad.ui.look.fade
import org.opengamepad.ui.look.iconStyle
import org.opengamepad.ui.look.isLight
import org.opengamepad.ui.look.round

/** Android typefaces of the bundled fonts, for text drawn on a canvas. */
class Faces(context: android.content.Context) : (FontFamily, Int) -> Typeface {
    private val resolver = createFontFamilyResolver(context.applicationContext)
    private val known = java.util.concurrent.ConcurrentHashMap<Pair<FontFamily, Int>, Typeface>()
    override fun invoke(family: FontFamily, weight: Int): Typeface =
        known.getOrPut(family to weight) { resolver.resolve(family, FontWeight(weight)).value as Typeface }

    companion object {
        @Volatile private var shared: Faces? = null
        fun of(context: android.content.Context) = shared ?: Faces(context).also { shared = it }
    }
}

/** Buttons marked like a PlayStation controller, whatever the theme and the console; set by the options. */
var playStation by mutableStateOf(false)

/** What is written on a control: letters follow the console, by position. */
fun padLabel(id: String, nintendo: Boolean): String = if (playStation) when (id) {
    "A" -> "✕"; "B" -> "○"; "X" -> "□"; "Y" -> "△"
    "LB" -> "L1"; "RB" -> "R1"; "LT" -> "L2"; "RT" -> "R2"
    else -> id
} else if (!nintendo) id else when (id) {
    "A" -> "B"; "B" -> "A"; "X" -> "Y"; "Y" -> "X"
    "LB" -> "L"; "RB" -> "R"; "LT" -> "ZL"; "RT" -> "ZR"
    else -> id
}

private fun Skin.sign(id: String) = (if (playStation) Glyphs.shapes[id] else null) ?: symbol(id)

private fun glyph(id: String, nintendo: Boolean): Svg? = when (id) {
    "BACK" -> if (nintendo) Glyphs.minus else Glyphs.back
    "GUIDE" -> if (nintendo) Glyphs.home else Glyphs.guide
    "START" -> if (nintendo) Glyphs.plus else Glyphs.start
    else -> null
}

fun Pen.key(skin: Skin, id: String, kind: Kind, label: String, on: Boolean, w: Float, h: Float, nintendo: Boolean = false) {
    val look = skin.keyLook(id, kind, on)
    look.draw(this, w, h) { sign(skin, id, kind, label, look, look.ink, w, h, nintendo) }
}

/** The letter or symbol of a key, in [ink]. */
private fun Pen.sign(skin: Skin, id: String, kind: Kind, label: String, look: Look, ink: String, w: Float, h: Float, nintendo: Boolean) {
    val symbol = skin.sign(id)
    val glyph = symbol ?: glyph(id, nintendo) ?: if (kind == Kind.MACRO) Symbols.art(label, iconStyle, ink) else null
    if (glyph != null) {
        val s = minOf(w, h) * if (symbol != null) .46f else .52f
        art(glyph.tinted(ink), (w - s) / 2, (h - s) / 2, s, s)
    } else {
        val size = if (look.size > 0) look.size else when (kind) { Kind.FACE -> 23f; Kind.THUMB -> 14f; Kind.MACRO -> if (Symbols.known(label)) 26f else 13f; else -> 17f }
        text(Symbols.text(label), w / 2, h / 2, size, skin.font, if (look.weight > 0) look.weight else skin.weight, argb(ink), max = w - 10, shadow = look.glow)
    }
}

/** A gradual trigger pressed by [part] (0..1): it fills from the bottom, with a bar above it that the finger does not cover. */
fun Pen.pulledKey(skin: Skin, id: String, kind: Kind, label: String, part: Float, w: Float, h: Float, nintendo: Boolean) {
    val look = skin.keyLook(id, kind, true)
    look.draw(this, w, h) {
        sign(skin, id, kind, label, look, look.ink, w, h, nintendo)
        canvas.clipPath(look.form.path(w, h, 0f))
        canvas.clipRect(0f, h * (1 - part), w, h)
        art(Look(bg = look.ink), 0f, 0f, w, h)
        sign(skin, id, kind, label, look, if (isLight(argb(look.ink))) "#111" else "#fff", w, h, nintendo)
    }
    art(Look(bg = fade(skin.ink, .3), form = round(3f)), 0f, -13f, w, 6f)
    if (part > 0) art(Look(bg = skin.ink, form = round(3f)), 0f, -13f, w * part, 6f)
}

/** D-pad with the directions of [mask] pressed: bits 0 up, 1 down, 2 left, 3 right. */
fun Pen.dpad(skin: Skin, mask: Int, w: Float) {
    skin.plate?.let { (out, look) -> art(look, -out, -out, w + out * 2, w + out * 2) }
    val hub = { skin.hub?.let { art(it, w * .33f, w * .33f, w * .34f, w * .34f) } }
    if (!skin.hubOnTop) hub()
    for (dir in 0..3) {
        val (x, y, aw, ah) = skin.armBox(dir)
        art(skin.armLook(dir, mask shr dir and 1 != 0), x * w, y * w, aw * w, ah * w)
    }
    if (skin.hubOnTop) hub()
}

fun Pen.stickBase(skin: Skin, id: String, w: Float) = art(skin.art("base$id") { skin.base(id) }, 0f, 0f, w, w)

/** Knob at rest; [push] (0..1) only lengthens the mark of a dial. */
fun Pen.stickKnob(skin: Skin, id: String, w: Float, push: Float) {
    val k = w * .46f
    art(skin.art("knob$id") { skin.knob(id) }, w * .27f, w * .27f, k, k)
    skin.mark(push)?.let { art(it, w * .27f, w * .27f, k, k) }
}

private val slices = listOf(Triple("Y", 0f, 0f), Triple("B", 1f, 0f), Triple("X", 0f, 1f), Triple("A", 1f, 1f))

/** A B X Y as four slices of a disc. */
fun Pen.wheel(skin: Skin, on: (String) -> Boolean, w: Float, nintendo: Boolean) {
    val save = canvas.save()
    canvas.clipPath(Path().apply { addCircle(w / 2, w / 2, w / 2, Path.Direction.CW) })
    canvas.rotate(45f, w / 2, w / 2)
    val s = (w - 4) / 2
    for ((id, cx, cy) in slices) {
        val inner = canvas.save()
        canvas.translate(cx * (s + 4), cy * (s + 4))
        skin.keyLook(id, Kind.FACE, on(id)).fill(this, s, s, round(0f))
        canvas.restoreToCount(inner)
    }
    canvas.restoreToCount(save)
    for ((id, cx, cy) in slices) {
        val look = skin.keyLook(id, Kind.FACE, on(id))
        // The slices are turned by 45 degrees: Y is above, B right, X left, A below.
        val dx = when { cx == cy -> 0f; cx > cy -> .29f; else -> -.29f } * w
        val dy = when { cx != cy -> 0f; cx > 0 -> .29f; else -> -.29f } * w
        val symbol = skin.sign(id)
        if (symbol != null) art(symbol.tinted(look.ink), w / 2 + dx - 13, w / 2 + dy - 13, 26f, 26f)
        else text(padLabel(id, nintendo), w / 2 + dx, w / 2 + dy, if (look.size > 0) look.size else 25f, skin.font, if (look.weight > 0) look.weight else skin.weight, argb(look.ink), shadow = look.glow)
    }
}

/** The whole controller at rest, for the pictures in the shop. */
private fun Pen.wholePad(skin: Skin) {
    art(skin.back(false), 0f, 0f, PadCanvas.LONG, PadCanvas.SHORT)
    skin.board(PadFit(PadCanvas.LONG, PadCanvas.SHORT))?.let { art(it, 0f, 0f, PadCanvas.LONG, PadCanvas.SHORT) }
    for (c in PadCanvas.controls(false)) {
        val save = canvas.save()
        canvas.translate(c.x - c.w / 2, c.y - c.h / 2)
        when (c.shape) {
            Shape.STICK -> { stickBase(skin, c.id, c.w); stickKnob(skin, c.id, c.w, 0f) }
            Shape.DPAD -> dpad(skin, 0, c.w)
            else -> key(skin, c.id, c.kind, padLabel(c.id, false), false, c.w, c.h)
        }
        canvas.restoreToCount(save)
    }
}

private val pictures = android.util.LruCache<Triple<Skin, Int, Boolean>, Bitmap>(40)

/** Picture of a controller, drawn once in the background and kept. */
@Composable
fun PadPicture(skin: Skin, modifier: Modifier = Modifier) = BoxWithConstraints(modifier) {
    val width = constraints.maxWidth
    val faces = Faces.of(LocalContext.current)
    val id = Triple(skin, width, playStation)
    val picture by produceState(pictures[id], id) {
        if (value == null || pictures[id] !== value) value = withContext(Dispatchers.Default) {
            pictures[id] ?: Bitmap.createBitmap(width, (width * PadCanvas.SHORT / PadCanvas.LONG).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also {
                val k = width / PadCanvas.LONG
                val canvas = Canvas(it)
                canvas.scale(k, k)
                Pen(canvas, k, faces).wholePad(skin)
                pictures.put(id, it)
            }
        }
    }
    picture?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillWidth) }
}

/** Size of the screen in pixels and its part free of the camera, where the controls are. */
data class Screen(val width: Int, val height: Int, val density: Float, val safe: android.graphics.Rect)

@Composable
fun screenOf(width: Int, height: Int): Screen {
    val cut = WindowInsets.displayCutout
    val d = LocalDensity.current
    val ltr = LayoutDirection.Ltr
    return Screen(width, height, d.density, android.graphics.Rect(cut.getLeft(d, ltr), cut.getTop(d), width - cut.getRight(d, ltr), height - cut.getBottom(d)))
}

/** Backgrounds already painted: the one in use and, while choosing, the two next to it. About 13 MB each. */
private val backdrops = android.util.LruCache<Pair<Skin, Screen>, Bitmap>(3)

/** Keeps only the last background shown. */
fun trimBackdrops() = backdrops.trimToSize(1)

suspend fun backdrop(faces: Faces, skin: Skin, screen: Screen): Bitmap = withContext(Dispatchers.Default) {
    val id = skin to screen
    backdrops[id] ?: Bitmap.createBitmap(screen.width, screen.height, Bitmap.Config.ARGB_8888).let {
        val k = screen.density
        val canvas = Canvas(it)
        canvas.scale(k, k)
        val pen = Pen(canvas, k, faces)
        pen.art(skin.back(screen.height > screen.width), 0f, 0f, screen.width / k, screen.height / k)
        val safe = screen.safe
        val fit = PadFit(safe.width() / k, safe.height() / k)
        skin.board(fit)?.let { board -> pen.art(board, safe.left / k, safe.top / k, fit.w, fit.h) }
        // Only the graphics memory keeps it: the copy in the app's memory goes at once, not at the next collection.
        (it.copy(Bitmap.Config.HARDWARE, false)?.also { _ -> it.recycle() } ?: it).also { done -> backdrops.put(id, done) }
    }
}

/** Background of the controller as a bitmap: it is complex, and redrawn with every move of a stick. */
@Composable
fun rememberBackdrop(skin: Skin, screen: Screen): Bitmap? {
    val faces = Faces.of(LocalContext.current)
    val picture by produceState(backdrops[skin to screen], skin, screen) { value = backdrop(faces, skin, screen) }
    return picture
}
