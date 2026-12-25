package org.opengamepad.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PadLayoutTest {
    private val layout = PadLayout(
        name = "Soggiorno",
        portrait = true,
        offsets = mapOf("LS" to (12.5f to -40f), "macro-1" to (0f to 80f)),
        hidden = setOf("GUIDE", "R3"),
        macros = listOf(MacroPad("macro-1", "slice:w\nJump")),
    )

    @Test
    fun roundTrip() {
        assertEquals(listOf(layout), PadLayout.listFromJson(PadLayout.listToJson(listOf(layout))))
    }

    @Test
    fun badEntriesAreSkipped() {
        val json = "[" + layout.toJson() + ", {\"portrait\": true}, 42]"
        assertEquals(listOf(layout), PadLayout.listFromJson(json))
        assertEquals(emptyList<PadLayout>(), PadLayout.listFromJson("not json"))
    }

    @Test
    fun editorStateMovesHidesAndRemoves() {
        val state = PadState(PadLayout("x", false), editing = true)
        state.mark(); state.place("A", 10f, 5f)
        state.mark(); state.place("A", 11f, 6f)
        assertEquals(11f to 6f, state.offset("A"))
        state.undo()
        assertEquals(10f to 5f, state.offset("A"))
        state.resize("A", 9f)
        assertEquals(1.8f, state.scale("A"))
        state.hide("A"); assertEquals(true, state.hidden("A"))
        state.show("A"); assertEquals(false, state.hidden("A"))
        state.addMacro("macro:Turbo")
        val id = state.layout.macros.single().id
        state.place(id, 3f, 3f)
        // A macro button has no hidden state: hiding it removes it, with its position.
        state.hide(id)
        assertEquals(emptyList<MacroPad>(), state.layout.macros)
        assertEquals(setOf("A"), state.layout.offsets.keys)
    }

    /** The panel of Salotto '85 must frame the controls on any screen: phones, foldables, tablets, both ways up. */
    @Test
    fun loungePanelHoldsItsControls() {
        for ((a, b) in listOf(568f to 320f, 640f to 360f, 873f to 393f, 915f to 412f, 960f to 400f, 1100f to 420f, 841f to 673f, 1280f to 800f)) for (fit in listOf(PadFit(a, b), PadFit(b, a))) {
            val (left, top, right, bottom) = org.opengamepad.ui.look.loungePanel(fit)
            for (c in PadCanvas.controls(fit.portrait)) {
                val x = fit.x(c, 0f); val y = fit.y(c, 0f)
                val ring = (if (c.kind == org.opengamepad.ui.look.Kind.FACE || c.shape == Shape.DPAD) 8 else 3) * fit.scale
                val w = c.w * fit.scale / 2 + ring; val h = c.h * fit.scale / 2 + ring
                val inside = x - w >= left && x + w <= right && y - h >= top && y + h <= bottom
                val outside = y + h <= top || y - h >= bottom
                val out = c.y < 60 || fit.portrait && (c.y == 318f || c.y == 748f)
                assertEquals("${c.id} on ${fit.w} x ${fit.h}", out, outside)
                assertEquals("${c.id} on ${fit.w} x ${fit.h}", !out, inside)
            }
        }
    }
}
