package org.opengamepad

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opengamepad.macro.Action
import org.opengamepad.macro.MacroConfig
import org.opengamepad.ui.MacroPad
import org.opengamepad.ui.PadLayout

/** The file may come from anyone: whatever it holds, it is read whole and valid, or refused whole. */
class BackupTest {
    private val example = MacroConfig.parse(
        """{"comboWindowMs": 80, "macros": [
            {"name": "Turbo", "trigger": {"buttons": ["LB", "A"]}, "repeat": true, "actions": [{"press": ["A"], "ms": 40}, {"wait": 40}]},
            {"name": "Open", "trigger": {"buttons": ["L3", "R3"]}, "radial": "Quick"}],
           "radials": [{"id": "Quick", "mode": "STICKY", "slices": [{"label": "Map", "icon": "🗺️", "color": "#2E7D4F", "actions": [{"keys": ["CTRL", "M"]}]}]}]}""",
    )
    private val sofa = PadLayout("Sofa", false, mapOf("A" to (12f to -4f), "macro-1" to (0f to 80f)), setOf("L3"), listOf(MacroPad("macro-1", "macro:Turbo")), mapOf("A" to 1.4f))
    private val mine = Backup(example, listOf(sofa))

    /** The user's own file, changed by [edit]. */
    private fun changed(edit: JSONObject.() -> Unit) = JSONObject(mine.toJson()).apply(edit).toString()
    private fun refused(text: String) { assertThrows(IllegalArgumentException::class.java) { Backup.read(text) } }

    @Test
    fun `what is saved comes back the same`() = assertEquals(mine, Backup.read(mine.toJson()))

    @Test
    fun `only macros, wheels and layouts are read`() {
        val text = changed {
            put("bought", "pack:all").put("pad_skin", "C").put("home_theme", "B").put("adb_host", "10.0.0.1").put("device_id", 7)
            getJSONArray("layouts").getJSONObject(0).put("skin", "C")
            getJSONObject("macros").put("bought", "pack:all")
        }
        assertEquals(mine, Backup.read(text))
        assertEquals(setOf("app", "version", "macros", "layouts"), JSONObject(Backup.read(text).toJson()).keys().asSequence().toSet())
    }

    @Test
    fun `files that are not ours are refused`() {
        for (text in listOf("", "null", "[]", "{}", "<html>", "\u0000\u0001", """{"app": "Other", "version": 1}""", mine.toJson().dropLast(20))) refused(text)
        refused(changed { put("version", 2) })
    }

    @Test
    fun `a broken part refuses the whole file`() {
        refused(changed { getJSONArray("layouts").put(42) })
        refused(changed { getJSONArray("layouts").getJSONObject(0).remove("name") })
        refused(changed { getJSONObject("macros").getJSONArray("macros").put(JSONObject()) })
        refused(changed { put("macros", "x") })
        refused(changed { put("layouts", "x") })
    }

    @Test
    fun `names the app keeps for itself are refused`() {
        for (name in listOf("", " ", "@fight")) refused(changed { getJSONArray("layouts").getJSONObject(0).put("name", name) })
        for (id in listOf("", "@amiibo")) refused(changed { getJSONObject("macros").getJSONArray("radials").put(JSONObject().put("id", id).put("slices", JSONArray())) })
        // A macro button called like a control would take its place.
        refused(changed { getJSONArray("layouts").getJSONObject(0).getJSONArray("macros").getJSONObject(0).put("id", "A") })
    }

    @Test
    fun `sizes are limited`() {
        refused(changed { getJSONArray("layouts").getJSONObject(0).put("name", "x".repeat(5000)) })
        refused(changed { getJSONObject("macros").getJSONArray("macros").getJSONObject(0).put("name", "x".repeat(5000)) })
        refused(changed { val all = getJSONArray("layouts"); repeat(2000) { all.put(JSONObject(sofa.copy(name = "n$it").toJson().toString())) } })
        refused(changed { val all = getJSONObject("macros").getJSONArray("macros"); repeat(2000) { all.put(JSONObject(all.getJSONObject(0).toString())) } })
        refused(changed { val all = getJSONObject("macros").getJSONArray("macros").getJSONObject(0).getJSONArray("actions"); repeat(2000) { all.put(JSONObject().put("wait", 1)) } })
    }

    @Test
    fun `deep nesting is refused`() {
        refused("[".repeat(500_000))
        refused("""{"app": "OpenGamepad", "version": 1, "macros": """ + """{"a":""".repeat(200_000))
    }

    @Test
    fun `positions outside the screen come back near it`() {
        val text = changed { getJSONArray("layouts").getJSONObject(0).getJSONObject("offsets").put("A", JSONArray("[1e999, \"NaN\"]")); getJSONArray("layouts").getJSONObject(0).getJSONObject("scales").put("A", "NaN") }
        val pad = Backup.read(text).layouts.single()
        assertTrue(pad.offsets.getValue("A").toList().all { it.isFinite() && it in -2000f..2000f })
        assertTrue(pad.scales.getValue("A") in .6f..1.8f)
    }

    @Test
    fun `adding keeps what has another name`() {
        val other = MacroConfig.parse("""{"macros": [{"name": "Turbo", "trigger": {"buttons": ["X"]}}, {"name": "Mine", "trigger": {"buttons": ["Y"]}}], "radials": [{"id": "Old", "slices": []}]}""")
        val here = Backup(other, listOf(PadLayout("Sofa", false), PadLayout("Sofa", true)))
        val all = mine.addedTo(here)
        assertEquals(listOf("Mine", "Turbo", "Open"), all.macros.macros.map { it.name })
        assertEquals(example.macros[0], all.macros.macros[1])
        assertEquals(setOf("Old", "Quick"), all.macros.radials.keys)
        assertEquals(listOf(PadLayout("Sofa", true), sofa), all.layouts)
        // The same file twice changes nothing more.
        assertEquals(all, mine.addedTo(all))
    }

    @Test
    fun `times and stick positions stay possible`() {
        val m = MacroConfig.parse("""{"macros": [{"name": "m", "trigger": {"buttons": ["A"], "holdMs": -5}, "actions": [{"wait": 99999999999}, {"press": ["A"], "ms": -1}, {"stick": "LEFT", "x": "NaN", "y": 1e999}]}]}""").macros.single()
        assertEquals(0L, m.trigger.holdMs)
        assertEquals(Action.Wait(600_000), m.actions[0])
        assertEquals(0L, (m.actions[1] as Action.Press).ms)
        assertEquals(0f to 1f, (m.actions[2] as Action.Move).let { it.x to it.y })
    }

    @Test
    fun `a missing field is a readable error`() {
        for (json in listOf("""{"radials": [{}]}""", """{"macros": [{"name": "x"}]}""", """{"macros": [3]}""", "[".repeat(500_000))) {
            assertThrows(IllegalArgumentException::class.java) { MacroConfig.parse(json) }
        }
    }
}
