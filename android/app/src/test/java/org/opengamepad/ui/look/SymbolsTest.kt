package org.opengamepad.ui.look

import androidx.compose.ui.graphics.vector.PathParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SymbolsTest {
    private val all = Symbols.groups.flatMap { it.symbols }
    private val digits = ('0'..'9').map { "$it\uFE0F\u20E3" }

    /** What the picker offered up to 1.5: wheels made with it must keep their icons. */
    private val before = listOf(
        "❤️", "🩹", "🧪", "💣", "🔫", "🗡️", "🏹", "🛡️", "🔄", "🎒", "🗺️", "🧭",
        "💾", "📷", "⏸️", "▶️", "🔦", "🔥", "❄️", "⚡", "💀", "🎯", "🏃", "🦘",
        "👊", "✋", "🚗", "🐎", "🔊", "🔇", "⚙️", "🏠", "💬", "👍", "⭐", "🔑",
        "🚪", "⛏️", "🪓", "🍖", "💰", "🎵", "1️⃣", "2️⃣", "3️⃣", "4️⃣", "5️⃣", "6️⃣",
    )

    @Test fun `the picker offers more than before, every digit included, nothing twice`() {
        assertTrue(all.size > 90)
        assertEquals(emptyList<String>(), before - all.toSet())
        assertEquals(digits, all.filter { it in digits })
        assertEquals(all.size, all.toSet().size)
    }

    @Test fun `every symbol is drawn in every style`() {
        for (icon in all) for (style in IconStyle.entries) {
            val source = Symbols.source(icon, style)
            // The digits of the filled style are written with the font of the theme.
            if (style == IconStyle.FILL && icon in digits) assertNull(icon, source) else assertNotNull("$icon $style", source)
        }
    }

    @Test fun `the drawings are valid`() {
        fun check(n: SvgNode) {
            n.attributes["d"]?.let { assertTrue(PathParser().parsePathString(it).toNodes().size >= 2) }
            n.children.forEach(::check)
        }
        for (icon in all) for (style in IconStyle.entries) Symbols.source(icon, style)?.let { check(parseSvg(it)) }
    }

    @Test fun `the icons of the Amiibo wheel are symbols too`() {
        for (icon in listOf("⏏", "📱", "🎮", "📁", "➕")) assertNotNull(icon, Symbols.source(icon, IconStyle.FILL))
    }

    @Test fun `an emoji is found with and without its variation selector`() {
        assertNotNull(Symbols.source("❤", IconStyle.FILL))
        assertNotNull(Symbols.source("⏏️", IconStyle.PIXEL))
    }

    @Test fun `anything else stays text`() {
        assertNull(Symbols.source("LB", IconStyle.FILL))
        assertFalse(Symbols.known("🦄"))
        assertTrue(Symbols.known("7️⃣"))
        assertEquals("LB", Symbols.text("LB"))
        assertEquals("7", Symbols.text("7️⃣"))
    }

    @Test fun `the dark colours of older wheels are shown bright, the others as chosen`() {
        assertEquals(0xFFFF7A5C, sliceColour(0xFFC2373D))
        assertEquals(0xFF123456, sliceColour(0xFF123456))
        for (c in SLICE_COLOURS) {
            assertTrue(isLight(c.toInt()))
            assertEquals(c, sliceColour(c))
        }
    }

    @Test fun `a long name in the hub takes two lines, cut where they are most even`() {
        assertEquals(listOf("Scudo"), twoLines("Scudo"))
        assertEquals(listOf("Pozione", "di cura"), twoLines("Pozione di cura"))
        assertEquals(listOf("Supercalifragilistico"), twoLines("Supercalifragilistico"))
    }
}
