package org.opengamepad.ui.editor

import org.opengamepad.str
import org.opengamepad.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.opengamepad.macro.DYNAMIC_RADIAL_PREFIX
import org.opengamepad.macro.RadialMenu
import org.opengamepad.macro.RadialMode
import org.opengamepad.macro.RadialSlice
import org.opengamepad.macro.Stick
import org.opengamepad.macro.radialSliceAt
import org.opengamepad.ui.INNER
import org.opengamepad.ui.OUTER
import org.opengamepad.ui.RadialWheel
import org.opengamepad.ui.home.BigButton
import org.opengamepad.ui.home.Field
import org.opengamepad.ui.home.FullPage
import org.opengamepad.ui.home.Heading
import org.opengamepad.ui.home.IconButton
import org.opengamepad.ui.home.LineButton
import org.opengamepad.ui.home.Link
import org.opengamepad.ui.home.Note
import org.opengamepad.ui.home.Problem
import org.opengamepad.ui.home.Txt
import org.opengamepad.ui.look.Glyphs
import org.opengamepad.ui.look.SLICE_COLOURS
import org.opengamepad.ui.look.tokens
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import kotlin.math.hypot

private const val MAX_SLICES = 12

/**
 * Edits a radial menu: live preview above, the selected slice below.
 * A slice can be a folder that opens another wheel ([folderTargets]); [onOpenSubmenu] saves
 * this wheel and edits that one (`target` null = create a new one for the slice at `index`).
 * [trail] names the wheels opened to get here, this one last.
 */
@Composable
fun RadialEditScreen(
    initial: RadialMenu,
    takenIds: Set<String>,
    folderTargets: List<String>,
    trail: List<String>,
    onSave: (RadialMenu) -> Unit,
    onDelete: (() -> Unit)?,
    onCancel: () -> Unit,
    onOpenSubmenu: (menu: RadialMenu, index: Int, target: String?) -> Unit,
) {
    BackHandler(onBack = onCancel)
    var menu by remember { mutableStateOf(initial) }
    var selected by remember { mutableIntStateOf(0) }
    val idError = when {
        menu.id.isBlank() -> str(R.string.need_name)
        menu.id != initial.id && menu.id in takenIds -> str(R.string.name_taken)
        else -> null
    }
    fun updateSlice(transform: (RadialSlice) -> RadialSlice) {
        menu = menu.copy(slices = menu.slices.toMutableList().also { it[selected] = transform(it[selected]) })
    }
    // A folder slice whose wheel is not chosen yet has submenu = "".
    val unchosen = menu.slices.indices.filter { menu.slices[it].submenu == "" }
    val canSave = idError == null && menu.slices.isNotEmpty() && unchosen.isEmpty()
    // Folders run no actions.
    fun cleaned() = menu.copy(slices = menu.slices.map { if (it.isFolder) it.copy(actions = emptyList()) else it })

    val t = tokens
    FullPage(
        str(R.string.wheel), onCancel,
        bottom = { BigButton(str(R.string.save), Modifier.weight(1f), enabled = canSave) { onSave(cleaned()) } },
    ) {
        if (trail.size > 1) Txt(trail.joinToString("  ›  "), 14.5f, Modifier.padding(bottom = 8.dp), weight = 500, font = t.noteFont)
        val count by rememberUpdatedState(menu.slices.size)
        RadialWheel(
            menu, highlighted = selected.takeIf { it in menu.slices.indices },
            // The slices are also the chips below, for who does not see the wheel.
            modifier = Modifier.size(310.dp).align(Alignment.CenterHorizontally).pointerInput(Unit) {
                detectTapGestures { at ->
                    val x = at.x - size.width / 2f
                    val y = size.height / 2f - at.y
                    val outer = size.width * OUTER
                    if (count > 0 && hypot(x, y) in outer * INNER..outer) selected = radialSliceAt(x, y, count)
                }
            },
        )
        Note(str(R.string.tap_slice))
        Picks(
            menu.slices.mapIndexed { i, slice -> slice.label.ifBlank { if (slice.icon.isEmpty()) "${i + 1}" else "" } to (i == selected) },
            icons = menu.slices.map { it.icon },
            end = {
                if (menu.slices.size < MAX_SLICES) LineButton(str(R.string.add_slice)) {
                    menu = menu.copy(slices = menu.slices + RadialSlice(str(R.string.new_slice_label), "⭐", SLICE_COLOURS[menu.slices.size % SLICE_COLOURS.size]))
                    selected = menu.slices.lastIndex
                }
            },
        ) { selected = it }
        if (unchosen.isNotEmpty()) Problem(str(R.string.choose_sub, unchosen.first() + 1))

        val slice = menu.slices.getOrNull(selected)
        if (slice == null) Note(str(R.string.add_slice_hint))
        else {
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(str(R.string.slice_n, selected + 1), 19f, Modifier.weight(1f).semantics { heading() }, weight = 800)
                if (selected > 0) IconButton(Glyphs.previous, str(R.string.move_left)) { menu = menu.copy(slices = menu.slices.swap(selected, selected - 1)); selected-- }
                if (selected < menu.slices.lastIndex) IconButton(Glyphs.next, str(R.string.move_right)) { menu = menu.copy(slices = menu.slices.swap(selected, selected + 1)); selected++ }
                IconButton(Glyphs.bin, str(R.string.delete_slice)) {
                    menu = menu.copy(slices = menu.slices.filterIndexed { i, _ -> i != selected })
                    selected = (selected - 1).coerceAtLeast(0)
                }
            }
            Field(str(R.string.label), slice.label, { v -> updateSlice { it.copy(label = v) } })
            Heading(str(R.string.icon))
            SymbolPicker(slice.icon) { v -> updateSlice { it.copy(icon = v) } }
            Heading(str(R.string.bg_color))
            ColorPalette(slice.color) { v -> updateSlice { it.copy(color = v) } }
            Heading(str(R.string.when_chosen))
            Picks(listOf(str(R.string.runs_actions) to !slice.isFolder, str(R.string.opens_sub) to slice.isFolder), Modifier.padding(bottom = 10.dp), icons = listOf("", "📁")) {
                if (it == 0) updateSlice { s -> s.copy(submenu = null) } else if (!slice.isFolder) updateSlice { s -> s.copy(submenu = "") }
            }
            if (slice.isFolder) {
                val targets = folderTargets.filter { it != menu.id && it != initial.id }
                if (targets.isNotEmpty()) Txt(str(R.string.wheel_to_open), 15f, Modifier.padding(bottom = 8.dp))
                Picks(
                    targets.map { it.removePrefix(DYNAMIC_RADIAL_PREFIX) to (slice.submenu == it) },
                    icons = targets.map { if (it.startsWith(DYNAMIC_RADIAL_PREFIX)) "⚡" else "" },
                    end = { LineButton(str(R.string.new_sub), enabled = idError == null && (unchosen - selected).isEmpty()) { onOpenSubmenu(cleaned(), selected, null) } },
                ) { updateSlice { s -> s.copy(submenu = targets[it]) } }
                val target = slice.submenu
                if (target != null && target in takenIds) LineButton(str(R.string.edit_target, target), Modifier.padding(top = 8.dp), enabled = canSave) { onOpenSubmenu(cleaned(), selected, target) }
                Note(str(R.string.sub_note))
            } else ActionListEditor(slice.actions) { v -> updateSlice { it.copy(actions = v) } }
        }

        Heading(str(R.string.wheel))
        Field(str(R.string.wheel_name), menu.id, { menu = menu.copy(id = it.trim()) })
        idError?.let { Problem(it) }
        Txt(str(R.string.pick_with), 15.5f, Modifier.padding(top = 14.dp, bottom = 6.dp))
        Picks(Stick.entries.map { str(if (it == Stick.LEFT) R.string.stick_left else R.string.stick_right) to (menu.stick == it) }) { menu = menu.copy(stick = Stick.entries[it]) }
        Txt(str(R.string.opening), 15.5f, Modifier.padding(top = 14.dp, bottom = 6.dp))
        Picks(listOf(str(R.string.mode_hold) to (menu.mode == RadialMode.HOLD), str(R.string.mode_sticky) to (menu.mode == RadialMode.STICKY))) { menu = menu.copy(mode = if (it == 0) RadialMode.HOLD else RadialMode.STICKY) }
        Note(str(if (menu.mode == RadialMode.HOLD) R.string.hold_help else R.string.sticky_help))
        onDelete?.let { Link(str(R.string.delete_wheel), onClick = it) }
    }
}

private fun <T> List<T>.swap(a: Int, b: Int) = toMutableList().also { java.util.Collections.swap(it, a, b) }

fun newRadial(id: String) = RadialMenu(
    id = id,
    stick = Stick.RIGHT,
    slices = listOf(
        RadialSlice(str(R.string.one), "1️⃣", SLICE_COLOURS[0]),
        RadialSlice(str(R.string.two), "2️⃣", SLICE_COLOURS[3]),
        RadialSlice(str(R.string.three), "3️⃣", SLICE_COLOURS[5]),
        RadialSlice(str(R.string.four), "4️⃣", SLICE_COLOURS[6]),
    ),
)
