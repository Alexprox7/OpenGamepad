package org.opengamepad.ui.look

import org.junit.Assert.assertEquals
import org.junit.Test

class PackTest {
    private val theme = Piece(Part.THEME, "M", 199)
    private val skin = Piece(Part.SKIN, "M", 199)
    private val icon = Piece(Part.ICON, "M", 99)
    private val pack = Pack("poster", 0, 0, 349, listOf(theme, skin, icon))

    @Test
    fun whatWasSpentIsDeducted() {
        assertEquals(349, pack.rest(emptySet()))
        assertEquals(150, pack.rest(setOf(theme.key)))
        // The last pieces never cost more than what is left of the pack.
        assertEquals(150, pack.price(skin, setOf(theme.key)))
        assertEquals(99, pack.price(icon, setOf(theme.key)))
        assertEquals(298, pack.apart(setOf(theme.key)))
    }

    @Test
    fun payingTheRestGivesEverything() {
        assertEquals(setOf(theme.key), pack.bought(theme, emptySet()))
        assertEquals(setOf(skin.key, icon.key), pack.bought(skin, setOf(theme.key)))
        assertEquals(setOf(theme.key, skin.key, icon.key), pack.bought(null, emptySet()))
    }

    @Test
    fun aCompletePackCostsNothing() {
        val all = pack.pieces.map { it.key }.toSet()
        assertEquals(0, pack.rest(all))
        assertEquals(emptyList<Piece>(), pack.missing(all))
        // Bought one by one without the discount: still nothing left to pay.
        assertEquals(0, Pack("x", 0, 0, 599, pack.pieces).rest(all))
    }

    @Test
    fun noPathCostsMoreThanThePack() {
        for (order in listOf(listOf(theme, skin, icon), listOf(icon, theme, skin), listOf(skin, icon, theme))) {
            var owned = emptySet<String>()
            var paid = 0
            for (p in order) if (p.key !in owned) { paid += pack.price(p, owned); owned = owned + pack.bought(p, owned) }
            assertEquals(pack.pieces.size, owned.size)
            assertEquals(349, paid)
        }
    }
}
