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
        state.move("A", 10f, 5f); state.move("A", 1f, 1f)
        assertEquals(11f to 6f, state.offset("A"))
        state.toggleHidden("A"); assertEquals(true, state.hidden("A"))
        state.addMacro("macro:Turbo")
        val id = state.layout.macros.single().id
        state.move(id, 3f, 3f)
        state.removeMacro(id)
        assertEquals(emptyList<MacroPad>(), state.layout.macros)
        assertEquals(setOf("A"), state.layout.offsets.keys)
    }
}
