package org.opengamepad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.opengamepad.R
import org.opengamepad.macro.MacroConfig
import org.opengamepad.str
import org.opengamepad.ui.home.Txt
import org.opengamepad.ui.look.Fonts
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.color
import org.opengamepad.ui.look.look
import org.opengamepad.ui.look.round
import org.opengamepad.ui.look.shape
import kotlin.math.roundToInt

/** What the bar shows; [SAVE] also when leaving with changes to keep or discard. */
enum class EditStep { MAIN, ADD, SAVE }

private val barFont = Fonts.archivo

/** The dark bar at the top of the controller while a layout is edited. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PadEditBar(
    pad: PadState,
    step: EditStep,
    onStep: (EditStep) -> Unit,
    config: MacroConfig,
    initialName: String,
    /** Why a name cannot be used, or null. */
    problem: (String) -> String?,
    onSave: (String) -> Unit,
    onDiscard: () -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    val portrait = LocalConfiguration.current.run { screenHeightDp > screenWidthDp }
    Column(
        // Touches on the bar never reach the controls under it.
        Modifier.width(if (portrait) 358.dp else 384.dp).look(Look(bg = "#14181f", form = round(18f), sh = "0 8px 20px #0007")).pointerInput(Unit) { detectTapGestures { } }
            .padding(horizontal = 9.dp, vertical = if (portrait) 12.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(if (portrait) 10.dp else 4.dp),
    ) {
        when (step) {
            EditStep.MAIN -> {
                val id = pad.selected
                Row(Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val macro = pad.layout.macros.firstOrNull { it.id == id }
                    Txt(
                        when { id == null -> str(R.string.edit_tap); macro != null -> config.look(macro.target)?.label ?: str(R.string.pick_macro); else -> controlName(id) },
                        15f, Modifier.weight(1f), weight = 750, color = Color.White, font = barFont, lines = 1,
                    )
                    if (id != null) {
                        var sliding by remember { mutableStateOf(false) }
                        val label = str(R.string.edit_size)
                        Slider(
                            pad.scale(id), { if (!sliding) { sliding = true; pad.mark() }; pad.resize(id, it) }, Modifier.width(138.dp).semantics { contentDescription = label },
                            valueRange = PadCanvas.MIN_SCALE..PadCanvas.MAX_SCALE, onValueChangeFinished = { sliding = false; pad.settle() },
                            colors = SliderDefaults.colors(thumbColor = "#ffc62b".color, activeTrackColor = "#ffc62b".color, inactiveTrackColor = "#56617a".color),
                        )
                        Txt("${(pad.scale(id) * 100).roundToInt()}%", 14f, Modifier.width(42.dp), weight = 600, color = Color.White, font = barFont, align = androidx.compose.ui.text.style.TextAlign.End)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BarButton(str(if (id?.startsWith("macro-") == true) R.string.edit_remove else R.string.edit_hide), enabled = id != null) { pad.hide(id!!) }
                    BarButton(str(R.string.edit_add)) { onStep(EditStep.ADD) }
                    BarButton(str(R.string.edit_undo), enabled = pad.canUndo) { pad.undo() }
                    BarButton(str(R.string.save), strong = true) { onStep(EditStep.SAVE) }
                }
            }
            EditStep.ADD -> {
                BarTitle(str(R.string.edit_add)) { onStep(EditStep.MAIN) }
                FlowRow(
                    Modifier.fillMaxWidth().heightIn(max = if (portrait) 220.dp else 130.dp).verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    pad.layout.hidden.forEach { id -> BarChip(controlName(id)) { pad.show(id); onStep(EditStep.MAIN) } }
                    BarChip(str(R.string.edit_add_macro)) { picking = true }
                }
            }
            EditStep.SAVE -> {
                var name by remember { mutableStateOf(initialName) }
                val wrong = problem(name.trim())
                fun save() { if (name.isNotBlank() && wrong == null) onSave(name.trim()) }
                BarTitle(wrong ?: str(R.string.layout_name)) { onStep(EditStep.MAIN) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val label = str(R.string.layout_name)
                    BasicTextField(
                        name, { name = it.take(24) }, Modifier.weight(1f).semantics { contentDescription = label }, singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 16.sp, fontFamily = barFont, fontWeight = FontWeight.SemiBold), cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions { save() },
                        decorationBox = { inner ->
                            Box(Modifier.height(44.dp).look(Look(bg = "#0b0e13", sh = "inset 0 0 0 2px #56617a", form = round(11f))).padding(horizontal = 11.dp), contentAlignment = Alignment.CenterStart) { inner() }
                        },
                    )
                    BarChip(str(R.string.edit_discard), onClick = onDiscard)
                    BarChip(str(R.string.save), strong = true, enabled = name.isNotBlank() && wrong == null) { save() }
                }
            }
        }
    }
    if (picking) MacroPickerDialog(config, onPick = { pad.addMacro(it); picking = false; onStep(EditStep.MAIN) }, onDismiss = { picking = false })
}

@Composable
private fun BarTitle(text: String, onBack: () -> Unit) = Row(Modifier.fillMaxWidth().padding(start = 5.dp), verticalAlignment = Alignment.CenterVertically) {
    Txt(text, 15f, Modifier.weight(1f), weight = 750, color = Color.White, font = barFont, lines = 1)
    BarChip(str(R.string.back_plain), onClick = onBack)
}

@Composable
private fun RowScope.BarButton(text: String, enabled: Boolean = true, strong: Boolean = false, onClick: () -> Unit) =
    BarChip(text, Modifier.weight(1f), enabled, strong, 3, onClick)

@Composable
fun BarChip(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, strong: Boolean = false, side: Int = 10, onClick: () -> Unit) = Box(
    modifier.heightIn(min = 44.dp).alpha(if (enabled) 1f else .4f).clip(shape(11f)).background((if (strong) "#ffc62b" else "#2a313d").color)
        .clickable(enabled, role = Role.Button, onClick = onClick).padding(horizontal = side.dp),
    contentAlignment = Alignment.Center,
) { Txt(text, 14f, weight = 700, color = (if (strong) "#14181f" else "#ffffff").color, font = barFont, lines = 1) }
