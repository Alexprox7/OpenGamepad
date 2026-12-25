package org.opengamepad

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.opengamepad.macro.DYNAMIC_RADIAL_PREFIX
import org.opengamepad.macro.MacroConfig
import org.opengamepad.ui.PadLayout
import java.io.InputStream

/**
 * Macros, wheels and layouts as a file, to move them to another phone or another edition of the app.
 * The file can come from anyone: [read] takes only these fields, so nothing in it can touch purchases,
 * themes or saved devices, and refuses the whole file when a part is wrong.
 */
data class Backup(val macros: MacroConfig, val layouts: List<PadLayout>) {
    fun toJson(): String = JSONObject()
        .put("app", APP)
        .put("version", VERSION)
        .put("macros", JSONObject(macros.toJson()))
        .put("layouts", JSONArray(layouts.map { it.toJson() }))
        .toString(2)

    /** [mine] with this added: what has the same name is replaced, the rest stays. */
    fun addedTo(mine: Backup): Backup {
        val names = macros.macros.map { it.name }.toSet()
        val pads = layouts.map { it.portrait to it.name }.toSet()
        return Backup(
            macros.copy(
                macros = mine.macros.macros.filter { it.name !in names } + macros.macros,
                radials = mine.macros.radials + macros.radials,
            ),
            mine.layouts.filter { (it.portrait to it.name) !in pads } + layouts,
        ).also { it.check() }
    }

    private fun check() {
        val wheels = macros.radials.values
        val slices = wheels.flatMap { it.slices }
        val steps = macros.macros.map { it.actions } + slices.map { it.actions }
        val pads = layouts.flatMap { it.macros }
        val counts = listOf(macros.macros, wheels, layouts) + steps
        val texts = macros.macros.flatMap { listOf(it.name, it.radial.orEmpty()) } + wheels.map { it.id } +
            slices.flatMap { listOf(it.label, it.icon, it.key, it.submenu.orEmpty()) } +
            layouts.flatMap { listOf(it.name) + it.offsets.keys + it.hidden + it.scales.keys } + pads.flatMap { listOf(it.id, it.target) }
        if (counts.any { it.size > MAX_ITEMS } || wheels.any { it.slices.size > MAX_SLICES } ||
            layouts.any { maxOf(it.offsets.size, it.hidden.size, it.macros.size, it.scales.size) > MAX_ITEMS } || texts.any { it.length > MAX_TEXT }
        ) throw IllegalArgumentException(str(R.string.backup_too_big))
        // "@" starts the names the app keeps for itself; a macro button must not pass for another control.
        if ((wheels.map { it.id } + layouts.map { it.name }).any { it.isBlank() || it.startsWith(DYNAMIC_RADIAL_PREFIX) } ||
            layouts.any { l -> l.macros.any { !it.id.startsWith("macro-") } || l.macros.distinctBy { it.id }.size < l.macros.size }
        ) throw IllegalArgumentException(str(R.string.backup_not_ours))
    }

    companion object {
        private const val APP = "OpenGamepad"
        private const val VERSION = 1
        private const val MAX_BYTES = 1 shl 20
        private const val MAX_ITEMS = 300
        private const val MAX_SLICES = 36
        private const val MAX_TEXT = 500

        /** Never reads more than the limit, whatever the size the file claims. */
        fun read(input: InputStream): Backup {
            val buffer = ByteArray(MAX_BYTES + 1)
            var total = 0
            while (total < buffer.size) {
                val n = input.read(buffer, total, buffer.size - total)
                if (n < 0) break
                total += n
            }
            if (total > MAX_BYTES) throw IllegalArgumentException(str(R.string.backup_too_big))
            return read(String(buffer, 0, total))
        }

        /** Throws IllegalArgumentException with a readable message. */
        fun read(text: String): Backup = try {
            val root = JSONObject(text)
            if (root.optString("app") != APP) throw IllegalArgumentException(str(R.string.backup_not_ours))
            if (root.getInt("version") > VERSION) throw IllegalArgumentException(str(R.string.backup_newer))
            val pads = root.getJSONArray("layouts")
            Backup(
                MacroConfig.parse(root.getJSONObject("macros").toString()),
                List(pads.length()) { PadLayout.fromJson(pads.getJSONObject(it)) },
            ).also { it.check() }
        } catch (e: JSONException) {
            throw IllegalArgumentException(str(R.string.backup_not_ours))
        } catch (e: StackOverflowError) {
            // Thousands of nested brackets: the parser goes down one call for each.
            throw IllegalArgumentException(str(R.string.backup_not_ours))
        }
    }
}
