package org.opengamepad.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.opengamepad.R
import org.opengamepad.macro.Action
import org.opengamepad.macro.Names
import org.opengamepad.macro.Stick
import org.opengamepad.str
import org.opengamepad.ui.home.Chip
import org.opengamepad.ui.home.Field
import org.opengamepad.ui.home.IconButton
import org.opengamepad.ui.home.LineButton
import org.opengamepad.ui.home.Note
import org.opengamepad.ui.home.Panel
import org.opengamepad.ui.home.Txt
import org.opengamepad.ui.look.Disc
import org.opengamepad.ui.look.Glyphs
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.SLICE_COLOURS
import org.opengamepad.ui.look.SymbolIcon
import org.opengamepad.ui.look.Symbols
import org.opengamepad.ui.look.box
import org.opengamepad.ui.look.color
import org.opengamepad.ui.look.look
import org.opengamepad.ui.look.round
import org.opengamepad.ui.look.sliceColour
import org.opengamepad.ui.look.tokens
import org.opengamepad.ui.padLabel
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Order in which controller buttons are offered. */
private val BUTTON_ORDER = listOf(
    "A", "B", "X", "Y", "LB", "RB", "LT", "RT", "L3", "R3",
    "BACK", "START", "GUIDE", "UP", "DOWN", "LEFT", "RIGHT",
)
private val BUTTON_LABELS = mapOf("UP" to "↑", "DOWN" to "↓", "LEFT" to "←", "RIGHT" to "→")

/** Name of a button as it is written on the controller. */
private fun buttonLabel(name: String) = BUTTON_LABELS[name] ?: padLabel(name, false)

fun describeButtons(mask: Int, lt: Boolean, rt: Boolean): String {
    val names = BUTTON_ORDER.filter { name ->
        when (name) {
            Names.LT -> lt
            Names.RT -> rt
            else -> mask and Names.BUTTONS.getValue(name) != 0
        }
    }
    return if (names.isEmpty()) str(R.string.no_buttons) else names.joinToString(" + ") { buttonLabel(it) }
}

/** A combination as key caps. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeyCaps(text: String, modifier: Modifier = Modifier) {
    val t = tokens
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        text.split(" + ").forEach { key ->
            Box(Modifier.heightIn(min = 28.dp).widthIn(min = 32.dp).look(Look(bg = t.ink, form = round(minOf(t.radius, 8f)))).padding(horizontal = 9.dp), contentAlignment = Alignment.Center) {
                Txt(key, 14f, weight = 800, color = t.plain.color, lines = 1)
            }
        }
    }
}

/** Small choices that wrap. [many]: each one is on or off by itself. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Picks(options: List<Pair<String, Boolean>>, modifier: Modifier = Modifier, many: Boolean = false, icons: List<String> = emptyList(), end: @Composable () -> Unit = {}, onPick: (Int) -> Unit) =
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        options.forEachIndexed { i, (label, on) -> Chip(label, on, Modifier.widthIn(min = 48.dp), height = 44f, role = if (many) Role.Checkbox else Role.RadioButton, icon = icons.getOrElse(i) { "" }) { onPick(i) } }
        end()
    }

/** Controller buttons to switch on and off (LT/RT included). */
@Composable
fun ButtonChips(mask: Int, lt: Boolean, rt: Boolean, onChange: (Int, Boolean, Boolean) -> Unit) = Picks(
    BUTTON_ORDER.map { name ->
        buttonLabel(name) to when (name) {
            Names.LT -> lt
            Names.RT -> rt
            else -> mask and Names.BUTTONS.getValue(name) != 0
        }
    }, many = true,
) {
    when (val name = BUTTON_ORDER[it]) {
        Names.LT -> onChange(mask, !lt, rt)
        Names.RT -> onChange(mask, lt, !rt)
        else -> onChange(mask xor Names.BUTTONS.getValue(name), lt, rt)
    }
}

private val MODIFIERS = listOf("CTRL" to 0x01, "SHIFT" to 0x02, "ALT" to 0x04, "WIN" to 0x08)

private val KEY_GROUPS: List<Pair<Int, List<String>>> = listOf(
    R.string.keys_letters to ('A'..'Z').map { it.toString() },
    R.string.keys_numbers to ('0'..'9').map { it.toString() },
    R.string.keys_function to (1..24).map { "F$it" },
    R.string.keys_special to listOf("ESC", "ENTER", "SPACE", "TAB", "BACKSPACE", "CAPSLOCK", "PRINTSCREEN", "PAUSE", "SCROLLLOCK"),
    R.string.keys_navigation to listOf("ARROWUP", "ARROWDOWN", "ARROWLEFT", "ARROWRIGHT", "INSERT", "DELETE", "HOME", "END", "PAGEUP", "PAGEDOWN"),
    R.string.keys_symbols to listOf("MINUS", "EQUAL", "LBRACKET", "RBRACKET", "BACKSLASH", "SEMICOLON", "QUOTE", "GRAVE", "COMMA", "PERIOD", "SLASH"),
)

private fun keyLabel(name: String) = when (name) {
    "ARROWUP" -> "↑"; "ARROWDOWN" -> "↓"; "ARROWLEFT" -> "←"; "ARROWRIGHT" -> "→"
    "MINUS" -> "-"; "EQUAL" -> "="; "LBRACKET" -> "["; "RBRACKET" -> "]"; "BACKSLASH" -> "\\"
    "SEMICOLON" -> ";"; "QUOTE" -> "'"; "GRAVE" -> "`"; "COMMA" -> ","; "PERIOD" -> "."; "SLASH" -> "/"
    "SPACE" -> str(R.string.key_space); "BACKSPACE" -> "⌫"; "PRINTSCREEN" -> str(R.string.key_print)
    else -> name
}

fun describeKeys(modifiers: Int, keys: List<Int>): String {
    val names = MODIFIERS.filter { modifiers and it.second != 0 }.map { it.first } +
        keys.mapNotNull { k -> Names.KEYS.entries.firstOrNull { it.value == k }?.key?.let(::keyLabel) }
    return if (names.isEmpty()) str(R.string.no_keys) else names.joinToString(" + ")
}

/** PC key combination: modifiers, chosen keys (a tap removes them), and the keys to add. */
@Composable
fun KeyChips(modifiers: Int, keys: List<Int>, onChange: (Int, List<Int>) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val names = keys.map { key -> Names.KEYS.entries.firstOrNull { it.value == key }?.key ?: "?" }
    Picks(
        MODIFIERS.map { (name, bit) -> name to (modifiers and bit != 0) } + names.map { "${keyLabel(it)}  ✕" to true }, many = true,
        end = { if (keys.size < 6 && !picking) LineButton(str(R.string.add_key)) { picking = true } },
    ) { if (it < MODIFIERS.size) onChange(modifiers xor MODIFIERS[it].second, keys) else onChange(modifiers, keys - keys[it - MODIFIERS.size]) }
    if (picking) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(str(R.string.pick_key), 16f, Modifier.weight(1f))
            IconButton(Glyphs.close, str(R.string.close)) { picking = false }
        }
        KEY_GROUPS.forEach { (group, list) ->
            Txt(str(group), 14f, weight = 500, font = tokens.noteFont)
            Picks(list.map { keyLabel(it) to false }) {
                val picked = Names.KEYS.getValue(list[it])
                if (picked !in keys) onChange(modifiers, keys + picked)
                picking = false
            }
        }
    }
}

/** Numeric field for durations in milliseconds. */
@Composable
fun MsField(value: Long, onChange: (Long) -> Unit, label: String = "ms") {
    var text by remember(value) { mutableStateOf(value.toString()) }
    Column(Modifier.width(140.dp)) {
        Field(label, text, { input ->
            text = input.filter(Char::isDigit)
            text.toLongOrNull()?.let(onChange)
        }, number = true, max = 5)
    }
}

private val DIRECTIONS = listOf("↑", "↗", "→", "↘", "↓", "↙", "←", "↖")

/** Editable list of actions: each one can be changed, moved or removed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActionListEditor(actions: List<Action>, onChange: (List<Action>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (actions.isEmpty()) Note(str(R.string.no_actions))
        actions.forEachIndexed { index, action ->
            fun replace(new: Action) = onChange(actions.toMutableList().also { it[index] = new })
            fun move(delta: Int) = onChange(actions.toMutableList().also { java.util.Collections.swap(it, index, index + delta) })
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt(
                        "${index + 1}. " + when (action) {
                            is Action.Press -> str(R.string.act_press)
                            is Action.Keys -> str(R.string.act_keys)
                            is Action.Move -> str(R.string.act_stick)
                            is Action.Wait -> str(R.string.act_wait)
                        },
                        17f, Modifier.weight(1f), weight = 750,
                    )
                    if (index > 0) IconButton(Glyphs.up, str(R.string.move_up)) { move(-1) }
                    if (index < actions.lastIndex) IconButton(Glyphs.down, str(R.string.move_down)) { move(1) }
                    IconButton(Glyphs.bin, str(R.string.delete)) { onChange(actions.filterIndexed { i, _ -> i != index }) }
                }
                when (action) {
                    is Action.Press -> ButtonChips(action.buttons, action.leftTrigger, action.rightTrigger) { m, lt, rt ->
                        replace(action.copy(buttons = m, leftTrigger = lt, rightTrigger = rt))
                    }
                    is Action.Keys -> KeyChips(action.modifiers, action.keys) { mods, keys -> replace(action.copy(modifiers = mods, keys = keys)) }
                    is Action.Move -> {
                        Picks(Stick.entries.map { str(if (it == Stick.LEFT) R.string.stick_left else R.string.stick_right) to (action.stick == it) }) { replace(action.copy(stick = Stick.entries[it])) }
                        val ways = DIRECTIONS.indices.map { i -> Math.toRadians(i * 45.0).let { sin(it).toFloat().round2() to cos(it).toFloat().round2() } }
                        Picks(DIRECTIONS.mapIndexed { i, arrow -> arrow to (ways[i] == action.x to action.y) }) { replace(action.copy(x = ways[it].first, y = ways[it].second)) }
                    }
                    is Action.Wait -> Unit
                }
                MsField(
                    when (action) {
                        is Action.Press -> action.ms
                        is Action.Keys -> action.ms
                        is Action.Move -> action.ms
                        is Action.Wait -> action.ms
                    },
                    { v ->
                        replace(
                            when (action) {
                                is Action.Press -> action.copy(ms = v)
                                is Action.Keys -> action.copy(ms = v)
                                is Action.Move -> action.copy(ms = v)
                                is Action.Wait -> action.copy(ms = v)
                            },
                        )
                    }, label = str(if (action is Action.Wait) R.string.wait_ms else R.string.duration_ms),
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                R.string.act_press to Action.Press(0, false, false, 80), R.string.act_keys to Action.Keys(0, emptyList(), 80),
                R.string.act_stick to Action.Move(Stick.LEFT, 0f, 1f, 300), R.string.act_wait to Action.Wait(100),
            ).forEach { (name, new) -> LineButton("+ " + str(name)) { onChange(actions + new) } }
        }
    }
}

private fun Float.round2() = (this * 100).roundToInt() / 100f

/** Picks an icon, one group of [Symbols] at a time, or writes a short text instead. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SymbolPicker(selected: String, onPick: (String) -> Unit) {
    val t = tokens
    var group by remember { mutableIntStateOf(Symbols.groups.indexOfFirst { selected in it.symbols }.coerceAtLeast(0)) }
    Picks(Symbols.groups.mapIndexed { i, g -> str(g.title) to (i == group) }, Modifier.padding(bottom = 8.dp)) { group = it }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Symbols.groups[group].symbols.forEach { icon ->
            val on = icon == selected
            Box(
                Modifier.size(48.dp).box(Look(bg = if (on) t.on else "", form = round(minOf(t.radius, 12f)))).selectable(on, role = Role.RadioButton) { onPick(icon) }
                    // Screen readers name an emoji in the user's language.
                    .semantics { contentDescription = icon },
                contentAlignment = Alignment.Center,
            ) { SymbolIcon(icon, 30f, if (on) t.onInk else t.ink) }
        }
    }
    Field(str(R.string.icon_or_text), if (Symbols.known(selected)) "" else selected, onPick, max = 4)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPalette(selected: Long, onPick: (Long) -> Unit) {
    val t = tokens
    val now = sliceColour(selected)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        SLICE_COLOURS.forEach { color ->
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.RadioButton) { onPick(color) }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(32.dp).look(Look(bg = "#%06x".format(color and 0xFFFFFF), form = Disc, sh = if (color == now) "0 0 0 3px ${t.card},0 0 0 6px ${t.on}" else "0 0 0 2px ${t.off}")))
            }
        }
    }
}
