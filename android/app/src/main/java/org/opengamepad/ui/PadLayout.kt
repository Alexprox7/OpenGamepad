package org.opengamepad.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import org.opengamepad.R
import org.opengamepad.macro.MacroConfig
import org.opengamepad.macro.PadTarget
import org.opengamepad.macro.macroFor
import org.opengamepad.macro.sliceFor
import org.opengamepad.protocol.Buttons
import org.opengamepad.str
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** An on-screen button that runs a macro or a wheel slice ([PadTarget]); [id] keys its position. */
data class MacroPad(val id: String, val target: String)

/**
 * A user's controller layout for one orientation. Built on the default layout: [offsets] moves
 * controls (dp, by control id), [hidden] hides them, [macros] adds buttons that start at the
 * centre of the screen. The default layouts themselves never change.
 */
data class PadLayout(
    val name: String,
    val portrait: Boolean,
    val offsets: Map<String, Pair<Float, Float>> = emptyMap(),
    val hidden: Set<String> = emptySet(),
    val macros: List<MacroPad> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("name", name)
        .put("portrait", portrait)
        .put("offsets", JSONObject().apply { offsets.forEach { (id, xy) -> put(id, JSONArray().put(xy.first.toDouble()).put(xy.second.toDouble())) } })
        .put("hidden", JSONArray(hidden.toList()))
        .put("macros", JSONArray(macros.map { JSONObject().put("id", it.id).put("target", it.target) }))

    companion object {
        fun fromJson(o: JSONObject): PadLayout {
            val offsets = o.optJSONObject("offsets") ?: JSONObject()
            val hidden = o.optJSONArray("hidden") ?: JSONArray()
            val macros = o.optJSONArray("macros") ?: JSONArray()
            return PadLayout(
                name = o.getString("name"),
                portrait = o.optBoolean("portrait"),
                offsets = offsets.keys().asSequence().associateWith { id ->
                    offsets.getJSONArray(id).let { it.getDouble(0).toFloat() to it.getDouble(1).toFloat() }
                },
                hidden = List(hidden.length()) { hidden.getString(it) }.toSet(),
                macros = List(macros.length()) { macros.getJSONObject(it).let { m -> MacroPad(m.getString("id"), m.getString("target")) } },
            )
        }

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
    var selected by mutableStateOf<String?>(null)

    fun offset(id: String) = layout.offsets[id] ?: (0f to 0f)
    fun hidden(id: String) = id in layout.hidden

    fun move(id: String, dx: Float, dy: Float) {
        val (x, y) = offset(id)
        layout = layout.copy(offsets = layout.offsets + (id to (x + dx to y + dy)))
    }

    fun toggleHidden(id: String) {
        layout = layout.copy(hidden = if (hidden(id)) layout.hidden - id else layout.hidden + id)
    }

    fun resetPosition(id: String) {
        layout = layout.copy(offsets = layout.offsets - id)
    }

    fun addMacro(target: String) {
        val id = "macro-" + System.currentTimeMillis().toString(36)
        layout = layout.copy(macros = layout.macros + MacroPad(id, target))
        selected = id
    }

    fun removeMacro(id: String) {
        layout = layout.copy(macros = layout.macros.filter { it.id != id }, offsets = layout.offsets - id)
        selected = null
    }
}

/** Set by the controller screen to the layout of its current orientation. */
val LocalPad = compositionLocalOf<PadState?> { null }

/** A control hidden by the layout while playing: callers draw an empty space of the same size. */
@Composable
fun hiddenInPlay(id: String?): Boolean {
    val pad = LocalPad.current
    return pad != null && id != null && !pad.editing && pad.hidden(id)
}

/** False while editing a layout: controls are moved, not pressed. */
@Composable
fun padInputEnabled(): Boolean = LocalPad.current?.editing != true

/** Applies the layout to a control: its offset, and while editing the drag/select gesture. */
@Composable
fun Modifier.placed(id: String?): Modifier {
    val pad = LocalPad.current
    if (pad == null || id == null) return this
    val (x, y) = pad.offset(id)
    var m = this.offset(x.dp, y.dp)
    if (pad.editing) {
        val density = LocalDensity.current
        if (pad.hidden(id)) m = m.alpha(0.3f)
        if (pad.selected == id) m = m.border(2.dp, Accent, RoundedCornerShape(12.dp))
        m = m.editGesture(
            onTap = { pad.selected = id },
            onDrag = { d ->
                pad.selected = id
                with(density) { pad.move(id, d.x.toDp().value, d.y.toDp().value) }
            },
        )
    }
    return m
}

/**
 * Drag to move, tap to select. Runs before the control's own input (initial pass) and consumes
 * the moves, so sticks and pads do not react while edited.
 */
private fun Modifier.editGesture(onTap: () -> Unit, onDrag: (Offset) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var moved = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            val delta = change.positionChange()
            if (delta != Offset.Zero) {
                moved = true
                onDrag(delta)
                change.consume()
            }
        }
        if (!moved) onTap()
    }
}

private val FACE_MASK = Buttons.A or Buttons.B or Buttons.X or Buttons.Y

/**
 * A B X Y as the four slices of one circle (Y up, B right, A down, X left). Every finger on it
 * counts, so two slices can be held and a thumb can slide from one to the next.
 */
@Composable
fun FaceWheel(
    onChange: (Int) -> Unit,
    nintendoLayout: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    id: String? = null,
) {
    if (hiddenInPlay(id)) {
        androidx.compose.foundation.layout.Spacer(modifier.size(size))
        return
    }
    val view = LocalView.current
    val p = LocalPalette.current
    val enabled by rememberUpdatedState(padInputEnabled())
    val callback by rememberUpdatedState(onChange)
    var current by remember { mutableStateOf(0) }
    val measurer = rememberTextMeasurer()
    // Clockwise from the top, as drawn: the button, its colour, its label.
    val slices = listOf(
        Triple(Buttons.Y, Color(0xFFF2C94C), if (nintendoLayout) "X" else "Y"),
        Triple(Buttons.B, Color(0xFFEB5757), if (nintendoLayout) "A" else "B"),
        Triple(Buttons.A, Color(0xFF6FCF97), if (nintendoLayout) "B" else "A"),
        Triple(Buttons.X, Color(0xFF56A8F5), if (nintendoLayout) "Y" else "X"),
    )
    Canvas(
        modifier
            .size(size)
            .placed(id)
            .pointerInput(Unit) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val hub = min(this.size.width, this.size.height) * 0.09f
                fun sliceAt(position: Offset): Int {
                    val d = position - center
                    if (hypot(d.x, d.y) < hub) return 0
                    // 0 = up, clockwise; each slice spans 90° around its direction.
                    val angle = (atan2(d.x, -d.y) + 2 * PI) % (2 * PI)
                    return slices[((angle + PI / 4) / (PI / 2)).toInt() % 4].first
                }
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val mask = event.changes.filter { it.pressed }.fold(0) { acc, c -> acc or sliceAt(c.position) }
                        if (mask != current && enabled) {
                            if (mask and current.inv() != 0) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            current = mask
                            callback(mask)
                        }
                    }
                }
            },
    ) {
        val radius = min(this.size.width, this.size.height) / 2f
        val gap = 3.dp.toPx()
        slices.forEachIndexed { i, (mask, color, label) ->
            val on = current and mask != 0
            // Slice i is centred on i × 90° from the top: Canvas angles start at 3 o'clock.
            val start = -135f + i * 90f
            drawArc(if (on) color.copy(alpha = 0.55f) else p.surface, start + 1.5f, 87f, true)
            drawArc(if (on) color else p.outline, start + 1.5f, 87f, true, style = Stroke(gap / 1.5f))
            val mid = Math.toRadians(start + 45.0)
            val at = center + Offset(cos(mid).toFloat(), sin(mid).toFloat()) * (radius * 0.62f)
            val text = measurer.measure(label, TextStyle(color = color, fontSize = (size.value * 0.13f).sp, fontWeight = FontWeight.Bold))
            drawText(text, topLeft = at - Offset(text.size.width / 2f, text.size.height / 2f))
        }
        drawCircle(p.background, radius * 0.16f)
        drawCircle(p.outline, radius * 0.16f, style = Stroke(1.5f))
    }
}

/** Mask helper for [FaceWheel]: replaces A, B, X and Y, keeps the other buttons. */
fun withFace(buttons: Int, mask: Int) = (buttons and FACE_MASK.inv()) or mask

/** Base, rest ring and knob of a stick centred at [center]. */
fun DrawScope.drawStick(center: Offset, radius: Float, knob: Offset, palette: Palette) {
    drawCircle(palette.surface, radius - 1f, center)
    drawCircle(palette.outline, radius - 1f, center, style = Stroke(2f))
    drawCircle(palette.outline.copy(alpha = 0.6f), radius * 0.38f, center, style = Stroke(1.5f))
    drawCircle(if (knob == Offset.Zero) palette.knob else Accent.copy(alpha = 0.85f), radius * 0.36f, center + knob)
}

/**
 * Area where the left stick follows the thumb: it appears centred where the finger lands.
 * Draw it under the other controls, which keep their touches. [onActive] reports when it shows.
 */
@Composable
fun FloatingStickZone(
    onMove: (Float, Float) -> Unit,
    onActive: (Boolean) -> Unit,
    modifier: Modifier,
    size: Dp,
) {
    val callback by rememberUpdatedState(onMove)
    val active by rememberUpdatedState(onActive)
    val p = LocalPalette.current
    var center by remember { mutableStateOf<Offset?>(null) }
    var knob by remember { mutableStateOf(Offset.Zero) }
    Canvas(
        modifier.pointerInput(Unit) {
            val radius = size.toPx() / 2f
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val origin = down.position
                center = origin
                knob = Offset.Zero
                active(true)
                drag(down.id) { change ->
                    var d = change.position - origin
                    val length = d.getDistance()
                    if (length > radius) d = d * (radius / length)
                    knob = d
                    callback(d.x / radius, -d.y / radius)
                }
                center = null
                knob = Offset.Zero
                active(false)
                callback(0f, 0f)
            }
        },
    ) {
        center?.let { drawStick(it, size.toPx() / 2f, knob, p) }
    }
}

/** How a macro button looks: [icon] on a circle of [color]. */
data class MacroLook(val icon: String, val label: String, val color: Color)

/** Look of a [PadTarget], or null when its macro or slice no longer exists. */
fun MacroConfig.look(target: String): MacroLook? {
    macroFor(target)?.let { return MacroLook(if (it.radial != null) "🎡" else "🎯", it.name, Color(0xFF3A4A63)) }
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
                            AssistChip(onClick = { onPick(target) }, label = { Text("${config.look(target)?.icon} ${macro.name}") })
                        }
                    }
                }
                config.radials.values.forEach { wheel ->
                    Text("🎡 ${wheel.id}", color = Muted, fontSize = 12.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        wheel.slices.filter { !it.isFolder }.forEach { slice ->
                            AssistChip(onClick = { onPick(PadTarget.slice(wheel.id, slice.label)) }, label = { Text("${slice.icon} ${slice.label}") })
                        }
                    }
                }
            }
        },
    )
}

/** Replaces the function buttons while a layout is edited. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PadEditBar(pad: PadState, config: MacroConfig, onSave: () -> Unit, onCancel: () -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val selected = pad.selected
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(pad.layout.name + " · " + str(R.string.edit_hint), color = Muted, fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            if (selected != null) {
                if (pad.layout.macros.any { it.id == selected }) {
                    OutlinedButton(onClick = { pad.removeMacro(selected) }) { Text(str(R.string.edit_remove)) }
                } else {
                    OutlinedButton(onClick = { pad.toggleHidden(selected) }) {
                        Text(str(if (pad.hidden(selected)) R.string.edit_show else R.string.edit_hide))
                    }
                }
                OutlinedButton(onClick = { pad.resetPosition(selected) }) { Text(str(R.string.edit_reset)) }
            }
            OutlinedButton(onClick = { picking = true }) { Text(str(R.string.edit_add_macro)) }
            Button(onClick = onSave) { Text(str(R.string.save)) }
            TextButton(onClick = onCancel) { Text(str(R.string.cancel)) }
        }
    }
    if (picking) {
        MacroPickerDialog(config, onPick = { pad.addMacro(it); picking = false }, onDismiss = { picking = false })
    }
}

/**
 * Settings → Customize controller: the default layout and the user's ones for each
 * orientation. Tapping one makes it the active layout of that orientation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PadLayoutsScreen(
    layouts: List<PadLayout>,
    activeLandscape: String,
    activePortrait: String,
    onActivate: (portrait: Boolean, name: String) -> Unit,
    onCreate: (portrait: Boolean, name: String) -> Unit,
    onEdit: (PadLayout) -> Unit,
    onRename: (PadLayout, String) -> Unit,
    onDelete: (PadLayout) -> Unit,
    onClose: () -> Unit,
) {
    androidx.activity.compose.BackHandler(onBack = onClose)
    var creating by remember { mutableStateOf<Boolean?>(null) }
    var renaming by remember { mutableStateOf<PadLayout?>(null) }
    val p = LocalPalette.current
    Column(
        Modifier
            .fillMaxSize()
            .background(p.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("←", fontSize = 20.sp) }
            Text(str(R.string.layouts_title), color = p.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Text(str(R.string.layouts_note), color = Faint, fontSize = 12.sp)
        for (portrait in listOf(false, true)) {
            val active = if (portrait) activePortrait else activeLandscape
            Card(
                if (portrait) "📱" else "🎮",
                str(if (portrait) R.string.layouts_portrait else R.string.layouts_landscape),
                "",
                Modifier.fillMaxWidth(),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = active.isEmpty(), onClick = { onActivate(portrait, "") }, label = { Text(str(R.string.layouts_default)) })
                    layouts.filter { it.portrait == portrait }.forEach { layout ->
                        FilterChip(selected = active == layout.name, onClick = { onActivate(portrait, layout.name) }, label = { Text(layout.name) })
                    }
                }
                layouts.filter { it.portrait == portrait }.forEach { layout ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(layout.name, color = p.text, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onEdit(layout) }) { Text(str(R.string.layouts_edit)) }
                        TextButton(onClick = { renaming = layout }) { Text(str(R.string.layouts_rename)) }
                        TextButton(onClick = { onDelete(layout) }) { Text(str(R.string.delete)) }
                    }
                }
                OutlinedButton(onClick = { creating = portrait }) { Text(str(R.string.layouts_new)) }
            }
        }
    }
    val taken = layouts.map { it.name }.toSet()
    creating?.let { portrait ->
        NameDialog(
            title = str(R.string.layouts_new),
            initial = "",
            onSave = { name -> if (name !in taken) { onCreate(portrait, name); creating = null } },
            onDismiss = { creating = null },
        )
    }
    renaming?.let { layout ->
        NameDialog(
            title = str(R.string.layouts_rename),
            initial = layout.name,
            onSave = { name -> if (name == layout.name || name !in taken) onRename(layout, name); renaming = null },
            onDismiss = { renaming = null },
        )
    }
}
