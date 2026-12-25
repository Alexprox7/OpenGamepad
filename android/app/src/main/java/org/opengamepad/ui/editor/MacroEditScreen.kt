package org.opengamepad.ui.editor

import org.opengamepad.str
import org.opengamepad.R
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withTimeoutOrNull
import org.opengamepad.macro.Macro
import org.opengamepad.macro.Trigger
import org.opengamepad.ui.home.BigButton
import org.opengamepad.ui.home.Field
import org.opengamepad.ui.home.FullPage
import org.opengamepad.ui.home.Heading
import org.opengamepad.ui.home.LineButton
import org.opengamepad.ui.home.Link
import org.opengamepad.ui.home.Note
import org.opengamepad.ui.home.Panel
import org.opengamepad.ui.home.Rows
import org.opengamepad.ui.home.SwitchRow
import org.opengamepad.ui.home.Txt
import org.opengamepad.protocol.ControllerState

// Labels follow the language: "0,3 s" in Italian, "0.3 s" in English.
private val HOLD_OPTIONS get() = listOf(0L, 300L, 500L, 1000L).map { ms ->
    ms to if (ms == 0L) str(R.string.hold_now) else java.text.NumberFormat.getInstance().format(ms / 1000.0) + " s"
}

/** Edits one macro: input combination and resulting output (actions or radial menu). */
@Composable
fun MacroEditScreen(
    initial: Macro,
    radialIds: List<String>,
    rawInput: StateFlow<ControllerState>,
    onSave: (Macro) -> Unit,
    onDelete: (() -> Unit)?,
    onCancel: () -> Unit,
) {
    BackHandler(onBack = onCancel)
    var macro by remember { mutableStateOf(initial) }
    var recording by remember { mutableStateOf(false) }
    val trigger = macro.trigger

    if (recording) {
        // Collects the combination pressed on the controller (or the on-screen pad):
        // everything held together, taken when all buttons are released again.
        LaunchedEffect(Unit) {
            var mask = 0
            var lt = false
            var rt = false
            withTimeoutOrNull(10_000) {
                rawInput.collect { s ->
                    mask = mask or s.buttons
                    lt = lt || s.leftTrigger > 128
                    rt = rt || s.rightTrigger > 128
                    val anyHeld = s.buttons != 0 || s.leftTrigger > 128 || s.rightTrigger > 128
                    if (!anyHeld && (mask != 0 || lt || rt)) {
                        macro = macro.copy(trigger = macro.trigger.copy(buttons = mask, leftTrigger = lt, rightTrigger = rt))
                        recording = false
                    }
                }
            }
            recording = false
        }
    }

    FullPage(
        str(R.string.edit_macro), onCancel,
        bottom = {
            BigButton(str(R.string.save), Modifier.weight(1f), enabled = trigger.size > 0 && (macro.radial != null || macro.actions.isNotEmpty())) { onSave(macro) }
        },
    ) {
        Field(str(R.string.name), macro.name, { macro = macro.copy(name = it) })

        Heading(str(R.string.combo))
        Panel {
            KeyCaps(describeButtons(trigger.buttons, trigger.leftTrigger, trigger.rightTrigger))
            LineButton(str(if (recording) R.string.recording else R.string.record), Modifier.fillMaxWidth(), enabled = !recording) { recording = true }
            ButtonChips(trigger.buttons, trigger.leftTrigger, trigger.rightTrigger) { m, lt, rt -> macro = macro.copy(trigger = trigger.copy(buttons = m, leftTrigger = lt, rightTrigger = rt)) }
            Txt(str(R.string.hold), 15f)
            Picks(HOLD_OPTIONS.map { (ms, label) -> label to (trigger.holdMs == ms) }) { macro = macro.copy(trigger = trigger.copy(holdMs = HOLD_OPTIONS[it].first)) }
        }
        Rows(Modifier.padding(top = 10.dp), { SwitchRow(str(R.string.consume), checked = trigger.consume) { macro = macro.copy(trigger = trigger.copy(consume = it)) } })

        Heading(str(R.string.action))
        Picks(listOfNotNull(str(R.string.action_sequence) to (macro.radial == null), (str(R.string.open_wheel) to (macro.radial != null)).takeIf { radialIds.isNotEmpty() }), Modifier.padding(bottom = 10.dp)) {
            macro = macro.copy(radial = if (it == 0) null else macro.radial ?: radialIds.first())
        }
        if (macro.radial != null) {
            Picks(radialIds.map { it to (macro.radial == it) }) { macro = macro.copy(radial = radialIds[it]) }
            Note(str(R.string.wheel_help))
        } else {
            ActionListEditor(macro.actions) { macro = macro.copy(actions = it) }
            Rows(Modifier.padding(top = 10.dp), { SwitchRow(str(R.string.turbo), checked = macro.repeat) { macro = macro.copy(repeat = it) } })
        }
        onDelete?.let { Link(str(R.string.delete_macro), Modifier.padding(top = 14.dp), onClick = it) }
    }
}

fun newMacro() = Macro(
    name = str(R.string.new_macro_name),
    trigger = Trigger(0, leftTrigger = false, rightTrigger = false, holdMs = 0, consume = true),
    actions = emptyList(),
    radial = null,
    repeat = false,
)
