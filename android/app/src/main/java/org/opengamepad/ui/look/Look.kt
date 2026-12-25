package org.opengamepad.ui.look

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Something that can be painted in a box of w x h design units. */
interface Art {
    fun draw(pen: Pen, w: Float, h: Float)
}

fun art(draw: Pen.(Float, Float) -> Unit) = object : Art {
    override fun draw(pen: Pen, w: Float, h: Float) = pen.draw(w, h)
}

/** Where the artwork is painted. [k] is pixels per design unit, for textures. */
class Pen(val canvas: Canvas, val k: Float, private val faces: (FontFamily, Int) -> Typeface) {
    fun art(a: Art, x: Float, y: Float, w: Float, h: Float) {
        val save = canvas.save()
        canvas.translate(x, y)
        a.draw(this, w, h)
        canvas.restoreToCount(save)
    }

    /** One line of text centred on ([x], [y]), shrunk to fit [max] but not below [least]: then it is cut. */
    fun text(s: String, x: Float, y: Float, size: Float, family: FontFamily, weight: Int, color: Int, max: Float = Float.MAX_VALUE, shadow: Shadow? = null, least: Float = 0f) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
        p.typeface = faces(family, weight)
        p.textSize = size
        p.textAlign = Paint.Align.CENTER
        val width = p.measureText(s)
        if (width > max) p.textSize = (size * max / width).coerceAtLeast(minOf(least, size))
        val line = if (least > 0) TextUtils.ellipsize(s, TextPaint(p), max, TextUtils.TruncateAt.END).toString() else s
        val m = p.fontMetrics
        val base = y - (m.ascent + m.descent) / 2
        if (shadow != null) {
            p.color = shadow.color
            if (shadow.blur > 0) p.maskFilter = blur(shadow.blur)
            canvas.drawText(line, x + shadow.dx, base + shadow.dy, p)
            p.maskFilter = null
        }
        p.color = color
        canvas.drawText(line, x, base, p)
    }
}

/**
 * Outline of a box, grown by a spread on every side. The paths are shared by all the boxes with the
 * same [key] and size, so the graphics card also reuses their blurred shadows: never change one.
 */
class Form(private val key: Any, private val make: (Float, Float, Float) -> Path) {
    fun path(w: Float, h: Float, grow: Float): Path = kept(listOf(key, w, h, grow)) { make(w, h, grow) }

    /** All that is around the grown outline, up to [far] outside the box. */
    internal fun around(w: Float, h: Float, grow: Float, far: Float): Path = kept(listOf(key, w, h, grow, far)) {
        Path().apply {
            addRect(-far, -far, w + far, h + far, Path.Direction.CW)
            op(path(w, h, grow), Path.Op.DIFFERENCE)
        }
    }

    private companion object {
        val paths = android.util.LruCache<Any, Path>(500)
        fun kept(id: Any, make: () -> Path) = paths[id] ?: make().also { paths.put(id, it) }
    }
}

private fun rounded(w: Float, h: Float, grow: Float, radii: FloatArray) = Path().apply {
    addRoundRect(RectF(-grow, -grow, w + grow, h + grow), radii, Path.Direction.CW)
}

/** Corner radii: one for all, or top left, top right, bottom right, bottom left. */
fun round(vararg r: Float) = Form(r.toList()) { w, h, grow ->
    // An animated box can be smaller than the ring drawn inside it.
    val limit = (min(w, h) / 2 + grow).coerceAtLeast(0f)
    val c = if (r.size == 1) FloatArray(4) { r[0] } else r
    rounded(w, h, grow, FloatArray(8) { i -> c[i / 2].let { if (it <= 0f) 0f else (it + grow).coerceIn(0f, if (r.size == 1) limit else Float.MAX_VALUE) } })
}

val Disc = Form("disc") { w, h, grow -> Path().apply { addOval(RectF(-grow, -grow, w + grow, h + grow), Path.Direction.CW) } }

/** Uneven corners in percent: four widths, then four heights, clockwise from the top left. */
fun blob(vararg p: Float) = Form("blob" to p.toList()) { w, h, grow ->
    rounded(w, h, grow, FloatArray(8) { i -> if (i % 2 == 0) p[i / 2] / 100 * w + grow else p[4 + i / 2] / 100 * h + grow })
}

/** Polygon with points in percent of the box. */
fun poly(vararg p: Float) = Form("poly" to p.toList()) { w, h, grow ->
    Path().apply {
        for (i in p.indices step 2) {
            val x = -grow + p[i] / 100 * (w + grow * 2)
            val y = -grow + p[i + 1] / 100 * (h + grow * 2)
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

/**
 * A box painted like a CSS rule: [bg] layers, [sh] shadows, text colour and size, and how it moves
 * when pressed. [inside] is a second box, [gap] units smaller on each side.
 */
class Look(
    bg: String = "",
    sh: String = "",
    val form: Form = round(0f),
    val ink: String = "#fff",
    val size: Float = 0f,
    val weight: Int = 0,
    val dy: Float = 0f,
    val dx: Float = 0f,
    val scale: Float = 1f,
    /** CSS brightness() of the whole box. */
    val light: Float = 1f,
    val textShadow: String = "",
    val inside: Look? = null,
    val gap: Float = 0f,
    val over: Art? = null,
) : Art {
    internal val layers by lazy { if (bg.isEmpty()) emptyList() else layers(bg).asReversed() }
    internal val shadows by lazy { if (sh.isEmpty()) emptyList() else shadows(sh).asReversed() }
    val glow by lazy { textShadow.takeIf { it.isNotEmpty() }?.let { shadows(it).first() } }

    override fun draw(pen: Pen, w: Float, h: Float) = draw(pen, w, h) {}

    /** Paints the box, then [content] on it, both moved by the pressed state. */
    fun draw(pen: Pen, w: Float, h: Float, content: () -> Unit) {
        val c = pen.canvas
        val save = c.save()
        c.translate(dx, dy)
        if (scale != 1f) c.scale(scale, scale, w / 2, h / 2)
        if (light != 1f) {
            val filter = ColorMatrixColorFilter(ColorMatrix().apply { setScale(light, light, light, 1f) })
            c.saveLayer(RectF(-30f, -30f, w + 30, h + 30), Paint().apply { colorFilter = filter })
        }
        val path = form.path(w, h, 0f)
        shadows.forEach { if (!it.inset) outer(c, it, path, w, h) }
        if (layers.isNotEmpty()) layers.forEach { it.paint(pen, path, w, h) }
        shadows.forEach { if (it.inset) inner(c, it, path, w, h) }
        inside?.let { pen.art(it, gap, gap, w - gap * 2, h - gap * 2) }
        over?.draw(pen, w, h)
        content()
        c.restoreToCount(save)
    }

    /** Only the background, in another shape. */
    fun fill(pen: Pen, w: Float, h: Float, form: Form) = form.path(w, h, 0f).let { p -> layers.forEach { it.paint(pen, p, w, h) } }

    private fun outer(c: Canvas, s: Shadow, box: Path, w: Float, h: Float) {
        val save = c.save()
        c.clipOutPath(box)
        c.translate(s.dx, s.dy)
        c.drawPath(form.path(w, h, s.spread), shadowPaint(s))
        c.restoreToCount(save)
    }

    private fun inner(c: Canvas, s: Shadow, box: Path, w: Float, h: Float) {
        val save = c.save()
        c.clipPath(box)
        c.translate(s.dx, s.dy)
        val far = s.blur * 2 + abs(s.dx) + abs(s.dy) + 4
        // A mask filter needs a bounded shape: a big frame around the hole instead of its inverse.
        c.drawPath(form.around(w, h, -s.spread, far), shadowPaint(s))
        c.restoreToCount(save)
    }

    private fun shadowPaint(s: Shadow) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = s.color
        if (s.blur > 0) maskFilter = blur(s.blur)
    }
}

/** CSS blur radius (twice the deviation) as an Android mask filter. */
fun blur(css: Float) = BlurMaskFilter((css / 2 / .57735f).coerceAtLeast(.1f), BlurMaskFilter.Blur.NORMAL)

/** Paints one background layer inside [path]. */
fun Layer.paint(pen: Pen, path: Path, w: Float, h: Float) {
    val c = pen.canvas
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val lw = this.w?.on(w)
    val lh = this.h?.on(h)
    if (lw == null || lh == null) {
        shade(p, w, h)
        c.drawPath(path, p)
        return
    }
    // CSS places a sized layer by its own edge or centre: 50% means centred.
    val left = (w - lw) * x.share + x.px
    val top = (h - lh) * y.share + y.px
    val save = c.save()
    if (tiled) {
        val tw = ceil(lw * pen.k).toInt().coerceAtLeast(1)
        val th = ceil(lh * pen.k).toInt().coerceAtLeast(1)
        val tile = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        shade(p, lw, lh)
        Canvas(tile).apply { scale(tw / lw, th / lh) }.drawRect(0f, 0f, lw, lh, p)
        p.shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(Matrix().apply { setScale(lw / tw, lh / th); postTranslate(left, top) })
        }
        c.drawPath(path, p)
    } else {
        c.clipPath(path)
        c.translate(left, top)
        shade(p, lw, lh)
        c.drawRect(0f, 0f, lw, lh, p)
    }
    c.restoreToCount(save)
}

private fun Layer.shade(p: Paint, w: Float, h: Float) {
    if (type == Layer.Type.FLAT) {
        p.color = stops[0].color
        return
    }
    val x0 = cx.on(w)
    val y0 = cy.on(h)
    p.shader = when (type) {
        Layer.Type.LINEAR -> {
            val a = Math.toRadians(angle.toDouble())
            val dx = sin(a).toFloat()
            val dy = -cos(a).toFloat()
            val length = abs(w * dx) + abs(h * dy)
            val at = stops.placed(length)
            // Repeating: one period, from the first stop to the last, then tiled.
            val end = if (repeating) at.last().first else 1f
            val sx = w / 2 - dx * length / 2
            val sy = h / 2 - dy * length / 2
            LinearGradient(
                sx, sy, sx + dx * length * end, sy + dy * length * end,
                IntArray(at.size) { at[it].second }, FloatArray(at.size) { (at[it].first / end).coerceIn(0f, 1f) },
                if (repeating) Shader.TileMode.REPEAT else Shader.TileMode.CLAMP,
            )
        }
        Layer.Type.RADIAL -> {
            val fx = maxOf(x0, w - x0)
            val fy = maxOf(y0, h - y0)
            val rx: Float
            val ry: Float
            when {
                this.rx != null && this.ry != null -> { rx = this.rx.on(w); ry = this.ry.on(h) }
                circle -> { rx = hypot(fx, fy); ry = rx }
                else -> { rx = fx * sqrt(2f); ry = fy * sqrt(2f) }
            }
            val at = stops.placed(rx)
            RadialGradient(0f, 0f, 1f, IntArray(at.size) { at[it].second }, FloatArray(at.size) { at[it].first.coerceIn(0f, 1f) }, Shader.TileMode.CLAMP)
                .apply { setLocalMatrix(Matrix().apply { setScale(rx.coerceAtLeast(.01f), ry.coerceAtLeast(.01f)); postTranslate(x0, y0) }) }
        }
        else -> {
            var at = stops.placed(1f)
            if (repeating) {
                val period = at.last().first
                at = (0 until ceil(1 / period).toInt()).flatMap { n -> at.map { (it.first + n * period).coerceAtMost(1f) to it.second } }
            }
            SweepGradient(x0, y0, IntArray(at.size) { at[it].second }, FloatArray(at.size) { at[it].first })
                .apply { setLocalMatrix(Matrix().apply { setRotate(angle - 90, x0, y0) }) }
        }
    }
}
