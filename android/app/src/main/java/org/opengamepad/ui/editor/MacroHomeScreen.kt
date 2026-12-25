package org.opengamepad.ui.editor

import org.opengamepad.str
import org.opengamepad.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.StateFlow
import org.opengamepad.macro.Action
import org.opengamepad.macro.Macro
import org.opengamepad.macro.MacroConfig
import org.opengamepad.macro.DYNAMIC_RADIAL_PREFIX
import org.opengamepad.macro.RadialMenu
import org.opengamepad.macro.RadialMode
import org.opengamepad.protocol.ControllerState
import org.opengamepad.ui.RadialWheel
import org.opengamepad.ui.home.Chip
import org.opengamepad.ui.home.FullPage
import org.opengamepad.ui.home.GoRow
import org.opengamepad.ui.home.Heading
import org.opengamepad.ui.home.Icon
import org.opengamepad.ui.home.LineButton
import org.opengamepad.ui.home.Note
import org.opengamepad.ui.home.Rows
import org.opengamepad.ui.home.Txt
import org.opengamepad.ui.look.Glyphs
import org.opengamepad.ui.look.IconStyle
import org.opengamepad.ui.look.iconStyle
import org.opengamepad.ui.look.tokens
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.semantics.Role

private sealed interface Editing {
    data class MacroAt(val index: Int) : Editing // -1 = new
    data class Radial(val id: String?) : Editing // null = new
}

/**
 * Entry point of the visual editor: lists macros and radial menus.
 * [dynamicRadials]: menus built at runtime, offered as wheels to open and as folder targets.
 */
@Composable
fun MacroHomeScreen(
    config: MacroConfig,
    rawInput: StateFlow<ControllerState>,
    onConfig: (MacroConfig) -> Unit,
    onAdvanced: () -> Unit,
    onClose: () -> Unit,
    dynamicRadials: Set<String> = emptySet(),
    onIconStyle: (IconStyle) -> Unit = {},
) {
    // Screens opened on top of the list; a sub-wheel is edited on top of its parent.
    var stack by remember { mutableStateOf(listOf<Editing>()) }
    fun pop() { stack = stack.dropLast(1) }
    BackHandler(enabled = stack.isEmpty(), onBack = onClose)
    val radialIds = config.radials.keys.toList() + dynamicRadials.sorted()

    when (val e = stack.lastOrNull()) {
        is Editing.MacroAt -> {
            MacroEditScreen(
                initial = config.macros.getOrNull(e.index) ?: newMacro(),
                radialIds = radialIds,
                rawInput = rawInput,
                onSave = { macro ->
                    val list = config.macros.toMutableList()
                    if (e.index in list.indices) list[e.index] = macro else list += macro
                    onConfig(config.copy(macros = list))
                    pop()
                },
                onDelete = if (e.index >= 0) {
                    { onConfig(config.copy(macros = config.macros.filterIndexed { i, _ -> i != e.index })); pop() }
                } else null,
                onCancel = ::pop,
            )
            return
        }
        is Editing.Radial -> key(stack.size, e.id) {
            val existing = e.id?.let { config.radials[it] }
            RadialEditScreen(
                initial = existing ?: newRadial(uniqueId(config)),
                takenIds = config.radials.keys,
                folderTargets = radialIds,
                trail = stack.filterIsInstance<Editing.Radial>().map { it.id ?: str(R.string.new_trail) },
                onSave = { menu -> onConfig(saveRadial(config, e.id, menu)); pop() },
                onDelete = if (existing != null) {
                    { onConfig(deleteRadial(config, existing.id)); pop() }
                } else null,
                onCancel = ::pop,
                onOpenSubmenu = { menu, index, target ->
                    var updated = saveRadial(config, e.id, menu)
                    val child = target ?: uniqueId(updated, menu.slices[index].label)
                    if (target == null) {
                        updated = saveRadial(updated, null, newRadial(child).copy(stick = menu.stick, mode = menu.mode))
                        val slices = menu.slices.toMutableList().also { it[index] = it[index].copy(submenu = child) }
                        updated = saveRadial(updated, menu.id, menu.copy(slices = slices))
                    }
                    onConfig(updated)
                    // A new parent now has its id: come back to it by name.
                    stack = stack.dropLast(1) + Editing.Radial(menu.id) + Editing.Radial(child)
                },
            )
            return
        }
        null -> Unit
    }

    val t = tokens
    FullPage(str(R.string.nav_macros), onClose) {
        Section(str(R.string.nav_macros_short), str(R.string.macros_sub))
        if (config.macros.isEmpty()) Note(str(R.string.no_macros))
        else Rows(Modifier, *config.macros.mapIndexed { index, macro -> @Composable {
            Entry({ stack = listOf(Editing.MacroAt(index)) }) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Txt(macro.name, 17f)
                    KeyCaps(macro.trigger.run { describeButtons(buttons, leftTrigger, rightTrigger) })
                    Txt(describeOutput(macro), 14f, weight = 500, font = t.noteFont, lines = 2)
                }
            }
        } }.toTypedArray())
        LineButton(str(R.string.new_macro), Modifier.padding(top = 10.dp).fillMaxWidth()) { stack = listOf(Editing.MacroAt(-1)) }

        Section(str(R.string.wheels), str(R.string.wheels_sub))
        if (config.radials.isEmpty()) Note(str(R.string.no_wheels))
        else Rows(Modifier, *config.radials.values.map { menu -> @Composable {
            val opener = config.macros.firstOrNull { it.radial == menu.id }
            val parent = config.radials.values.firstOrNull { r -> r.slices.any { it.submenu == menu.id } }
            Entry({ stack = listOf(Editing.Radial(menu.id)) }) {
                RadialWheel(menu, null, Modifier.size(88.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Txt(menu.id, 17f)
                    Txt(str(R.string.wheel_info, menu.slices.size, str(if (menu.mode == RadialMode.STICKY) R.string.mode_sticky else R.string.mode_hold)), 14f, weight = 500, font = t.noteFont)
                    if (opener != null) KeyCaps(opener.trigger.run { describeButtons(buttons, leftTrigger, rightTrigger) })
                    else Txt(if (parent != null) str(R.string.sub_wheel_of, parent.id) else str(R.string.no_combo), 14f, weight = 500, font = t.noteFont)
                }
            }
        } }.toTypedArray())
        LineButton(str(R.string.new_wheel), Modifier.padding(top = 10.dp).fillMaxWidth()) { stack = listOf(Editing.Radial(null)) }

        Section(str(R.string.icon_style), str(R.string.icon_style_sub))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconStyle.entries.forEach { Chip(str(it.title), it == iconStyle, icon = "🗡️", style = it) { onIconStyle(it) } }
        }

        Section(str(R.string.combo_window), str(R.string.combo_window_sub))
        val times = listOf(0L, 30L, 50L, 80L, 120L)
        Picks(times.map { (if (it == 0L) str(R.string.off) else "$it ms") to (config.comboWindowMs == it) }) { onConfig(config.copy(comboWindowMs = times[it])) }
        Note(str(R.string.combo_window_note))
        Rows(Modifier.padding(top = 12.dp), { GoRow(str(R.string.advanced), onClick = onAdvanced) })
    }
}

@Composable
private fun Section(title: String, note: String) {
    Heading(title)
    Txt(note, 14.5f, Modifier.padding(bottom = 10.dp), weight = 500, font = tokens.noteFont)
}

/** A macro or a wheel in the list. */
@Composable
private fun Entry(onClick: () -> Unit, content: @Composable RowScope.() -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    content()
    Icon(Glyphs.next, size = 20f)
}

private fun describeOutput(macro: Macro): String {
    macro.radial?.let { return str(R.string.out_wheel, it) }
    val steps = macro.actions.joinToString(", ") { a ->
        when (a) {
            is Action.Press -> describeButtons(a.buttons, a.leftTrigger, a.rightTrigger)
            is Action.Keys -> describeKeys(a.modifiers, a.keys)
            is Action.Move -> str(if (a.stick.name == "LEFT") R.string.stick_left else R.string.stick_right)
            is Action.Wait -> str(R.string.out_wait, a.ms)
        }
    }
    val text = steps.ifEmpty { str(R.string.no_action) }
    return if (macro.repeat) str(R.string.out_turbo, text) else text
}

/** [base] when free (e.g. the label of the folder slice), otherwise "ruota N". */
private fun uniqueId(config: MacroConfig, base: String = ""): String =
    base.trim().takeIf { it.isNotEmpty() && it !in config.radials && !it.startsWith(DYNAMIC_RADIAL_PREFIX) }
        ?: generateSequence(1) { it + 1 }.map { str(R.string.wheel_n, it) }.first { it !in config.radials }

/** Saves a radial menu, renaming references when its name changed. */
private fun saveRadial(config: MacroConfig, oldId: String?, menu: RadialMenu): MacroConfig {
    val radials = LinkedHashMap<String, RadialMenu>()
    var placed = false
    for ((id, existing) in config.radials) {
        if (id == oldId) {
            radials[menu.id] = menu
            placed = true
        } else {
            radials[id] = existing
        }
    }
    if (!placed) radials[menu.id] = menu
    if (oldId == null || oldId == menu.id) return config.copy(radials = radials)
    return config.copy(
        macros = config.macros.map { if (it.radial == oldId) it.copy(radial = menu.id) else it },
        radials = retarget(radials, oldId, menu.id),
    )
}

/** Deletes a radial menu and the macros that only opened it; folders that opened it become empty slices. */
private fun deleteRadial(config: MacroConfig, id: String) =
    config.copy(macros = config.macros.filter { it.radial != id }, radials = retarget(config.radials - id, id, null))

/** Points the folders that open [from] at [to]. */
private fun retarget(radials: Map<String, RadialMenu>, from: String, to: String?): Map<String, RadialMenu> =
    radials.mapValuesTo(LinkedHashMap()) { (_, r) ->
        if (r.slices.none { it.submenu == from }) r
        else r.copy(slices = r.slices.map { if (it.submenu == from) it.copy(submenu = to) else it })
    }
