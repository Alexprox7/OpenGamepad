package org.opengamepad.ui.look

import android.graphics.DashPathEffect
import android.graphics.DiscretePathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser

/** An element of the SVG subset used by the artwork. Attributes of a group are inherited. */
class SvgNode(val tag: String, val attributes: Map<String, String>, val children: MutableList<SvgNode> = mutableListOf())

private val TAG = Regex("""<(/?)([a-z]+)([^>]*?)(/?)>""")
private val ATTRIBUTE = Regex("""([\w-]+)="([^"]*)"""")
private val TRANSFORM = Regex("""(\w+)\(([^)]*)\)""")

/** Reads path, circle, ellipse, rect and g. */
fun parseSvg(source: String): SvgNode {
    val root = SvgNode("g", emptyMap())
    val open = ArrayDeque(listOf(root))
    for (m in TAG.findAll(source)) {
        val (end, tag, attributes, closed) = m.destructured
        if (end.isNotEmpty()) {
            require(open.size > 1 && open.last().tag == tag) { "unexpected </$tag>" }
            open.removeLast()
            continue
        }
        val node = SvgNode(tag, ATTRIBUTE.findAll(attributes).associate { it.groupValues[1] to it.groupValues[2] })
        open.last().children += node
        if (closed.isEmpty()) open.addLast(node)
    }
    require(open.size == 1) { "<${open.last().tag}> is not closed" }
    return root
}

/** Functions of a transform attribute with their numbers. */
fun parseTransform(s: String): List<Pair<String, List<Float>>> =
    TRANSFORM.findAll(s).map { it.groupValues[1] to it.groupValues[2].split(' ', ',').filter(String::isNotBlank).map(String::toFloat) }.toList()

/**
 * SVG artwork scaled to its box. "currentColor" is [tint]. Two extra attributes replace the
 * filters of the drafts: rough="3" shakes the outline, soft="16" blurs it.
 */
class Svg private constructor(private val tree: Lazy<SvgNode>, private val vw: Float, private val vh: Float, private val tint: String, private val line: Float?,
    private val paths: HashMap<SvgNode, Path> = HashMap()) : Art {
    constructor(source: String, vw: Float, vh: Float) : this(lazy { parseSvg(source) }, vw, vh, "#000", null)

    override fun draw(pen: Pen, w: Float, h: Float) {
        val c = pen.canvas
        val save = c.save()
        c.scale(w / vw, h / vh)
        node(pen, tree.value, emptyMap(), 1f)
        c.restoreToCount(save)
    }

    /** The same drawing with another current colour and, for line symbols, stroke width. */
    fun tinted(color: String, width: Float? = null) = Svg(tree, vw, vh, color, width, paths)

    private fun node(pen: Pen, n: SvgNode, inherited: Map<String, String>, alpha: Float) {
        val c = pen.canvas
        val a = inherited + n.attributes
        val opacity = alpha * (n.attributes["opacity"]?.toFloat() ?: 1f)
        val save = c.save()
        n.attributes["transform"]?.let { t ->
            for ((name, v) in parseTransform(t)) when (name) {
                "translate" -> c.translate(v[0], v.getOrElse(1) { 0f })
                "scale" -> c.scale(v[0], v.getOrElse(1) { v[0] })
                "rotate" -> if (v.size == 3) c.rotate(v[0], v[1], v[2]) else c.rotate(v[0])
            }
        }
        if (n.tag == "g") {
            n.children.forEach { node(pen, it, a - "opacity" - "transform", opacity) }
        } else {
            val path = synchronized(paths) { paths.getOrPut(n) { outline(n) } }
            paint(a, "fill", "#000", opacity)?.let { p ->
                a["rough"]?.toFloat()?.let { p.pathEffect = DiscretePathEffect(it * 2.4f, it) }
                a["soft"]?.toFloat()?.let { p.maskFilter = blur(it * 2) }
                c.drawPath(path, p)
            }
            paint(a, "stroke", "none", opacity)?.let { p ->
                p.style = Paint.Style.STROKE
                p.strokeWidth = line ?: a["stroke-width"]?.toFloat() ?: 1f
                if (a["stroke-linecap"] == "round") p.strokeCap = Paint.Cap.ROUND
                if (a["stroke-linejoin"] == "round") p.strokeJoin = Paint.Join.ROUND
                val rough = a["rough"]?.toFloat()?.let { DiscretePathEffect(it * 2.4f, it) }
                val dash = a["stroke-dasharray"]?.split(' ')?.map(String::toFloat)?.toFloatArray()?.let { DashPathEffect(it, 0f) }
                p.pathEffect = if (rough != null && dash != null) android.graphics.ComposePathEffect(rough, dash) else rough ?: dash
                c.drawPath(path, p)
            }
        }
        c.restoreToCount(save)
    }

    private fun paint(a: Map<String, String>, key: String, default: String, opacity: Float): Paint? {
        val value = a[key] ?: default
        if (value == "none") return null
        val color = argb(if (value == "currentColor") tint else value)
        val alpha = (color ushr 24) * opacity * (a["$key-opacity"]?.toFloat() ?: 1f)
        return Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = (color and 0xffffff) or (alpha.toInt().coerceIn(0, 255) shl 24) }
    }

    private fun outline(n: SvgNode): Path {
        fun v(key: String, default: Float = 0f) = n.attributes[key]?.toFloat() ?: default
        return when (n.tag) {
            "path" -> PathParser().parsePathString(n.attributes.getValue("d")).toPath().asAndroidPath().apply {
                if (n.attributes["fill-rule"] == "evenodd") fillType = Path.FillType.EVEN_ODD
            }
            "circle" -> Path().apply { addCircle(v("cx"), v("cy"), v("r"), Path.Direction.CW) }
            "ellipse" -> Path().apply { addOval(RectF(v("cx") - v("rx"), v("cy") - v("ry"), v("cx") + v("rx"), v("cy") + v("ry")), Path.Direction.CW) }
            "rect" -> Path().apply {
                val x = v("x"); val y = v("y"); val r = v("rx", v("ry"))
                addRoundRect(RectF(x, y, x + v("width"), y + v("height")), r, r, Path.Direction.CW)
            }
            else -> error("SVG element <${n.tag}>")
        }
    }
}
