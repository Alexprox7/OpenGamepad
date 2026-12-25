package org.opengamepad.ui.look

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CssTest {
    @Test
    fun colours() {
        assertEquals(0xFF112233.toInt(), argb("#123"))
        assertEquals(0x88000000.toInt(), argb("#0008"))
        assertEquals(0xFF0C3A2D.toInt(), argb("#0c3a2d"))
        assertEquals(0x40FF0000, argb("#ff000040"))
        assertThrows(IllegalArgumentException::class.java) { argb("#12") }
    }

    @Test
    fun mixesLikeOklab() {
        assertEquals("#ffffffff", mix("#fff", .3, "#fff"))
        assertEquals("#000000ff", mix("#fff", .0, "#000"))
        // Reference: CSS color-mix(in oklab, white 50%, black) is rgb(99, 99, 99).
        assertEquals(0xFF636363.toInt(), argb(mix("#fff", .5, "#000")))
        assertEquals(0x80000000.toInt(), argb(fade("#000", .5)))
        assertEquals(200.0, hueOf(argb(oklch(.6, .08, 200.0))), 1.5)
    }

    @Test
    fun shadowList() {
        val s = shadows("0 5px 0 #a5977f,inset 0 1px 2px #fff,0 0 0 4px #1d1311")
        assertEquals(3, s.size)
        assertEquals(Shadow(0f, 5f, 0f, 0f, 0xFFA5977F.toInt(), false), s[0])
        assertEquals(Shadow(0f, 1f, 2f, 0f, -1, true), s[1])
        assertEquals(4f, s[2].spread)
    }

    @Test
    fun gradients() {
        val g = layers("radial-gradient(circle at 40% 26%,#f0c486,#c28b47 48%,#8a5a26),#000")
        assertEquals(2, g.size)
        assertEquals(true, g[0].circle)
        assertEquals(.4f, g[0].cx.share)
        assertEquals(listOf(0f, .48f, 1f), g[0].stops.placed(10f).map { it.first })
        val bar = layers("linear-gradient(#ffb224,#ffb224) center 7px/20px 4px no-repeat").single()
        assertEquals(.5f, bar.x.share); assertEquals(7f, bar.y.px); assertEquals(20f, bar.w!!.px); assertEquals(false, bar.tiled)
        assertEquals(true, layers("radial-gradient(circle,#fff 1px,#0000 1.3px) 0 0/16px 16px").single().tiled)
        val hard = layers("repeating-linear-gradient(118deg,#0000 0 11px,#9b9a8c 11px 16px)").single()
        assertEquals(118f, hard.angle); assertEquals(true, hard.repeating); assertEquals(4, hard.stops.size)
    }

    @Test
    fun stopsAreSpreadEvenly() {
        val at = layers("linear-gradient(#fff,#000,#fff,#000)").single().stops.placed(100f).map { it.first }
        assertEquals(listOf(0f, 1 / 3f, 2 / 3f, 1f), at)
    }

    @Test
    fun svgTree() {
        val svg = parseSvg("""<g fill="#fff" transform="translate(3 -4) rotate(20 5 6)"><circle cx="1" cy="2" r="3"/><path d="M0 0h4"/></g><rect width="2" height="2"/>""")
        assertEquals(listOf("g", "rect"), svg.children.map { it.tag })
        assertEquals(2, svg.children[0].children.size)
        assertEquals(listOf("translate" to listOf(3f, -4f), "rotate" to listOf(20f, 5f, 6f)), parseTransform(svg.children[0].attributes.getValue("transform")))
        assertThrows(IllegalArgumentException::class.java) { parseSvg("<g><path d=\"\"/>") }
    }
}
