package org.opengamepad.ui.look

import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The themes are written with a small part of CSS: colours, gradients and box shadows. This file
 * reads them into plain values (no Android classes, so it is unit tested); Look.kt paints them.
 */

/** "#rgb", "#rgba", "#rrggbb" or "#rrggbbaa" as ARGB. */
fun argb(hex: String): Int {
    val d = hex.trim().removePrefix("#").let { if (it.length <= 4) it.map { c -> "$c$c" }.joinToString("") else it }
    require(d.length == 6 || d.length == 8) { "colour $hex" }
    return (d.take(6).toLong(16) or ((if (d.length == 8) d.drop(6).toLong(16) else 255L) shl 24)).toInt()
}

private fun hex(r: Double, g: Double, b: Double, a: Double = 1.0) =
    "#" + listOf(r, g, b, a).joinToString("") { "%02x".format((it.coerceIn(0.0, 1.0) * 255).roundToInt()) }

private fun toLinear(v: Double) = if (v <= .04045) v / 12.92 else ((v + .055) / 1.055).pow(2.4)
private fun toGamma(v: Double) = if (v <= .0031308) v * 12.92 else 1.055 * v.coerceAtLeast(0.0).pow(1 / 2.4) - .055

private fun oklab(c: Int): DoubleArray {
    val (r, g, b) = listOf(c shr 16, c shr 8, c).map { toLinear((it and 255) / 255.0) }
    val l = cbrt(.4122214708 * r + .5363325363 * g + .0514459929 * b)
    val m = cbrt(.2119034982 * r + .6806995451 * g + .1073969566 * b)
    val s = cbrt(.0883024619 * r + .2817188376 * g + .6299787005 * b)
    return doubleArrayOf(
        .2104542553 * l + .7936177850 * m - .0040720468 * s,
        1.9779984951 * l - 2.4285922050 * m + .4505937099 * s,
        .0259040371 * l + .7827717662 * m - .8086757660 * s,
    )
}

private fun fromOklab(l: Double, a: Double, b: Double, alpha: Double = 1.0): String {
    val x = (l + .3963377774 * a + .2158037573 * b).pow(3)
    val y = (l - .1055613458 * a - .0638541728 * b).pow(3)
    val z = (l - .0894841775 * a - 1.2914855480 * b).pow(3)
    return hex(
        toGamma(4.0767416621 * x - 3.3077115913 * y + .2309699292 * z),
        toGamma(-1.2684380046 * x + 2.6097574011 * y - .3413193965 * z),
        toGamma(-.0041960863 * x - .7034186147 * y + 1.7076147010 * z),
        alpha,
    )
}

/** CSS color-mix(in oklab, [a] [part], [b]) for opaque colours. */
fun mix(a: String, part: Double, b: String): String {
    val x = oklab(argb(a)); val y = oklab(argb(b))
    fun at(i: Int) = x[i] * part + y[i] * (1 - part)
    return fromOklab(at(0), at(1), at(2))
}

/** The same colour with an alpha of 0..1. */
fun fade(c: String, alpha: Double): String {
    val v = argb(c)
    return hex((v shr 16 and 255) / 255.0, (v shr 8 and 255) / 255.0, (v and 255) / 255.0, alpha)
}

fun oklch(l: Double, c: Double, hue: Double): String =
    fromOklab(l, c * cos(Math.toRadians(hue)), c * sin(Math.toRadians(hue)))

/** Hue (0..360) of a colour, as used by [oklch]. */
fun hueOf(c: Int): Double = oklab(c).let { (Math.toDegrees(atan2(it[2], it[1])) + 360) % 360 }

/** A length: a share of the box plus a fixed part. */
data class Len(val share: Float, val px: Float) {
    fun on(size: Float) = share * size + px
}

private fun len(s: String): Len = when {
    s.endsWith("%") -> Len(s.dropLast(1).toFloat() / 100, 0f)
    s.endsWith("px") -> Len(0f, s.dropLast(2).toFloat())
    s.endsWith("deg") -> Len(s.dropLast(3).toFloat() / 360, 0f)
    s == "center" -> Len(.5f, 0f)
    s == "left" || s == "top" -> Len(0f, 0f)
    s == "right" || s == "bottom" -> Len(1f, 0f)
    else -> Len(0f, s.toFloat())
}

/** A colour of a gradient; [at] is null when the position is left to be spread evenly. */
data class Stop(val color: Int, val at: Len?)

/** One background layer: a flat colour ([stops] of one) or a gradient, optionally sized and tiled. */
data class Layer(
    val type: Type,
    val stops: List<Stop>,
    /** Linear: direction; conic: starting angle. Degrees. */
    val angle: Float = 180f,
    val cx: Len = Len(.5f, 0f),
    val cy: Len = Len(.5f, 0f),
    val circle: Boolean = false,
    /** Radial with explicit radii, as shares of the box. */
    val rx: Len? = null,
    val ry: Len? = null,
    val repeating: Boolean = false,
    val x: Len = Len(0f, 0f),
    val y: Len = Len(0f, 0f),
    val w: Len? = null,
    val h: Len? = null,
    val tiled: Boolean = false,
) {
    enum class Type { FLAT, LINEAR, RADIAL, CONIC }
}

data class Shadow(val dx: Float, val dy: Float, val blur: Float, val spread: Float, val color: Int, val inset: Boolean)

private fun splitTop(s: String, separator: Char): List<String> {
    val out = mutableListOf<String>()
    var depth = 0
    var from = 0
    s.forEachIndexed { i, c ->
        when {
            c == '(' -> depth++
            c == ')' -> depth--
            c == separator && depth == 0 -> { out += s.substring(from, i); from = i + 1 }
        }
    }
    out += s.substring(from)
    return out.map { it.trim() }.filter { it.isNotEmpty() }
}

/** "0 5px 0 #a5977f,inset 0 1px 0 #fff": the first one is painted on top, as in CSS. */
fun shadows(css: String): List<Shadow> = splitTop(css, ',').map { item ->
    val words = splitTop(item, ' ')
    val n = words.filter { it != "inset" && !it.startsWith("#") }.map { len(it).px }
    Shadow(n[0], n[1], n.getOrElse(2) { 0f }, n.getOrElse(3) { 0f }, argb(words.first { it.startsWith("#") }), "inset" in words)
}

/** CSS background layers, the first one painted on top. */
fun layers(css: String): List<Layer> = splitTop(css, ',').map(::layer)

private fun layer(css: String): Layer {
    if (css.startsWith("#")) return Layer(Layer.Type.FLAT, listOf(Stop(argb(css), null)))
    val open = css.indexOf('(')
    val close = css.lastIndexOf(')')
    val name = css.take(open)
    val args = splitTop(css.substring(open + 1, close), ',')
    val head = args[0].takeIf { !it.startsWith("#") }
    val stops = args.drop(if (head == null) 0 else 1).flatMap { arg ->
        val w = arg.split(' ')
        if (w.size == 1) listOf(Stop(argb(w[0]), null)) else w.drop(1).map { Stop(argb(w[0]), len(it)) }
    }
    val type = when (name.removePrefix("repeating-")) {
        "linear-gradient" -> Layer.Type.LINEAR
        "radial-gradient" -> Layer.Type.RADIAL
        "conic-gradient" -> Layer.Type.CONIC
        else -> error("background $css")
    }
    val before = head?.substringBefore("at ")?.trim()?.split(' ')?.filter { it.isNotEmpty() }.orEmpty()
    val at = head?.substringAfter("at ", "")?.trim()?.split(' ')?.filter { it.isNotEmpty() }?.map(::len).orEmpty()
    val radii = before.filter { it.endsWith("%") }.map(::len)
    var out = Layer(
        type, stops,
        angle = before.firstOrNull { it.endsWith("deg") }?.dropLast(3)?.toFloat() ?: if (type == Layer.Type.LINEAR) 180f else 0f,
        cx = at.getOrElse(0) { Len(.5f, 0f) }, cy = at.getOrElse(1) { Len(.5f, 0f) },
        circle = "circle" in before, rx = radii.getOrNull(0), ry = radii.getOrNull(1),
        repeating = name.startsWith("repeating-"),
    )
    val tail = css.substring(close + 1).trim()
    if (tail.isNotEmpty()) {
        val (pos, size) = tail.removeSuffix("no-repeat").split('/').map { it.trim().split(' ').map(::len) }
        out = out.copy(x = pos[0], y = pos.getOrElse(1) { Len(.5f, 0f) }, w = size[0], h = size.getOrElse(1) { size[0] }, tiled = !tail.endsWith("no-repeat"))
    }
    return out
}

/** Stops of a gradient as (position 0..1, colour) along a line of [length]; missing positions are spread evenly. */
fun List<Stop>.placed(length: Float): List<Pair<Float, Int>> {
    val at = map { it.at?.let { l -> l.share + l.px / length } }.toMutableList()
    if (at[0] == null) at[0] = 0f
    if (at.last() == null) at[at.lastIndex] = 1f
    var i = 1
    while (i < at.size) {
        if (at[i] == null) {
            val end = (i until at.size).first { at[it] != null }
            for (k in i until end) at[k] = at[i - 1]!! + (at[end]!! - at[i - 1]!!) * (k - i + 1) / (end - i + 1)
            i = end
        }
        at[i] = maxOf(at[i]!!, at[i - 1]!!)
        i++
    }
    return mapIndexed { k, s -> at[k]!! to s.color }
}

/** True when dark text reads better on this colour. */
fun isLight(color: Int) = ((color shr 16 and 255) * 299 + (color shr 8 and 255) * 587 + (color and 255) * 114) / 1000 > 140
