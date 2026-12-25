package org.opengamepad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import org.opengamepad.R
import org.opengamepad.macro.MacroConfig
import org.opengamepad.macro.PadTarget
import org.opengamepad.macro.macroFor
import org.opengamepad.macro.sliceFor
import org.opengamepad.str
import org.opengamepad.ui.look.SymbolIcon

/** An on-screen button that runs a macro or a wheel slice ([PadTarget]); [id] keys its position. */
data class MacroPad(val id: String, val target: String)

/**
 * A user's controller layout for one orientation. Built on the default layout: [offsets] moves
 * controls (design units of [PadCanvas], by control id), [hidden] hides them, [macros] adds buttons that start at the
 * centre of the screen. The default layouts themselves never change.
 */
data class PadLayout(
    val name: String,
    val portrait: Boolean,
    val offsets: Map<String, Pair<Float, Float>> = emptyMap(),
    val hidden: Set<String> = emptySet(),
    val macros: List<MacroPad> = emptyList(),
    /** Size of a control, 1 when missing. */
    val scales: Map<String, Float> = emptyMap(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("name", name)
        .put("portrait", portrait)
        .put("offsets", JSONObject().apply { offsets.forEach { (id, xy) -> put(id, JSONArray().put(xy.first.toDouble()).put(xy.second.toDouble())) } })
        .put("hidden", JSONArray(hidden.toList()))
        .put("macros", JSONArray(macros.map { JSONObject().put("id", it.id).put("target", it.target) }))
        .put("scales", JSONObject().apply { scales.forEach { (id, s) -> put(id, s.toDouble()) } })

    companion object {
        fun fromJson(o: JSONObject): PadLayout {
            val offsets = o.optJSONObject("offsets") ?: JSONObject()
            val hidden = o.optJSONArray("hidden") ?: JSONArray()
            val macros = o.optJSONArray("macros") ?: JSONArray()
            // Added in 1.5.0: older layouts keep every control at its normal size.
            val scales = o.optJSONObject("scales") ?: JSONObject()
            return PadLayout(
                name = o.getString("name"),
                portrait = o.optBoolean("portrait"),
                offsets = offsets.keys().asSequence().associateWith { id ->
                    offsets.getJSONArray(id).let { within(it.getDouble(0), -2000f, 2000f) to within(it.getDouble(1), -2000f, 2000f) }
                },
                hidden = List(hidden.length()) { hidden.getString(it) }.toSet(),
                macros = List(macros.length()) { macros.getJSONObject(it).let { m -> MacroPad(m.getString("id"), m.getString("target")) } },
                scales = scales.keys().asSequence().associateWith { within(scales.getDouble(it), PadCanvas.MIN_SCALE, PadCanvas.MAX_SCALE) },
            )
        }

        private fun within(value: Double, min: Float, max: Float) = if (value.isNaN()) min.coerceAtLeast(0f) else value.toFloat().coerceIn(min, max)

        fun listToJson(layouts: List<PadLayout>): String = JSONArray(layouts.map { it.toJson() }).toString()

        /** Unreadable entries are skipped, so one bad layout never loses the others. */
        fun listFromJson(json: String): List<PadLayout> = runCatching {
            val array = JSONArray(json)
            List(array.length()) { runCatching { fromJson(array.getJSONObject(it)) }.getOrNull() }.filterNotNull()
        }.getOrDefault(emptyList())
    }
}

/** The layout applied to the controller, and the editor's state while [editing]. */
class PadState(initial: PadLayout, val editing: Boolean = false) {
    var layout by mutableStateOf(initial)
        private set
    var selected by mutableStateOf<String?>(null)
    private val history = mutableStateListOf<PadLayout>()
    val canUndo get() = history.isNotEmpty()

    fun offset(id: String) = layout.offsets[id] ?: (0f to 0f)
    fun scale(id: String) = layout.scales[id] ?: 1f
    fun hidden(id: String) = id in layout.hidden

    /** Remembers the layout before a change, so [undo] can bring it back. */
    fun mark() {
        history += layout
        if (history.size > 40) history.removeAt(0)
    }

    /** Forgets the last [mark] when the gesture changed nothing. */
    fun settle() {
        if (history.lastOrNull() == layout) history.removeAt(history.lastIndex)
    }

    fun undo() {
        layout = history.removeLastOrNull() ?: return
        if (selected?.let { s -> hidden(s) || s.startsWith("macro-") && layout.macros.none { it.id == s } } == true) selected = null
    }

    fun place(id: String, x: Float, y: Float) {
        layout = layout.copy(offsets = layout.offsets + (id to (x to y)))
    }

    fun resize(id: String, scale: Float) {
        layout = layout.copy(scales = layout.scales + (id to scale.coerceIn(PadCanvas.MIN_SCALE, PadCanvas.MAX_SCALE)))
    }

    /** Hides a control; a macro button is removed. */
    fun hide(id: String) {
        mark()
        layout = if (layout.macros.any { it.id == id }) {
            layout.copy(macros = layout.macros.filter { it.id != id }, offsets = layout.offsets - id, scales = layout.scales - id)
        } else {
            layout.copy(hidden = layout.hidden + id)
        }
        selected = null
    }

    fun show(id: String) {
        mark()
        layout = layout.copy(hidden = layout.hidden - id)
        selected = id
    }

    fun addMacro(target: String) {
        mark()
        val id = "macro-" + System.currentTimeMillis().toString(36)
        layout = layout.copy(macros = layout.macros + MacroPad(id, target))
        selected = id
    }
}

/** How a macro button looks: [icon] on a circle of [color]. */
data class MacroLook(val icon: String, val label: String, val color: Color)

/** Look of a [PadTarget], or null when its macro or slice no longer exists. */
fun MacroConfig.look(target: String): MacroLook? {
    macroFor(target)?.let { return MacroLook("", it.name, Color(0xFF3A4A63)) }
    sliceFor(target)?.let { return MacroLook(it.icon.ifEmpty { it.label.take(2) }, it.label, Color(it.color)) }
    return null
}

/** Picks what a new macro button runs: a macro, or a slice of a wheel (shown with its icon). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MacroPickerDialog(config: MacroConfig, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(str(R.string.close)) } },
        title = { Text(str(R.string.pick_macro)) },
        text = {
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (config.macros.isEmpty() && config.radials.isEmpty()) Text(str(R.string.pick_macro_none), color = Muted)
                if (config.macros.isNotEmpty()) {
                    Text(str(R.string.pick_macro_macros), color = Muted, fontSize = 12.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        config.macros.forEach { macro ->
                            val target = PadTarget.macro(macro.name)
                            AssistChip(onClick = { onPick(target) }, label = { Text(macro.name) })
                        }
                    }
                }
                config.radials.values.forEach { wheel ->
                    Text(wheel.id, color = Muted, fontSize = 12.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        wheel.slices.filter { !it.isFolder }.forEach { slice ->
                            AssistChip(onClick = { onPick(PadTarget.slice(wheel.id, slice.label)) }, label = { Text(slice.label) }, leadingIcon = { SymbolIcon(slice.icon, 20f) })
                        }
                    }
                }
            }
        },
    )
}
