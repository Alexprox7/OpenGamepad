package org.opengamepad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.opengamepad.input.GamepadInput
import org.opengamepad.macro.RadialView
import org.opengamepad.protocol.Buttons
import org.opengamepad.protocol.ControllerState

private val DPAD_MASK = Buttons.DPAD_UP or Buttons.DPAD_DOWN or Buttons.DPAD_LEFT or Buttons.DPAD_RIGHT

/**
 * Xbox-style layout in landscape, Game Boy-style ([PortraitLayout]) when the screen is taller than
 * wide. [blackout] draws a black layer while controls stay active.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControllerScreen(
    input: GamepadInput,
    status: String,
    blackout: Boolean,
    radial: RadialView?,
    nintendoLayout: Boolean = false,
    onScreenSaver: () -> Unit,
    onDisconnect: () -> Unit,
    onRadialTap: (Int) -> Unit = {},
    onRadialBack: () -> Unit = {},
    steering: Boolean = false,
    onSteering: (() -> Unit)? = null,
    onRecenter: () -> Unit = {},
    /** Joy-Con-style motion sensor on/off; null hides the button (no gyroscope). */
    motionSensor: Boolean = false,
    onMotionSensor: (() -> Unit)? = null,
    /** Motion axis preset while the sensor is on (null hides the switch). */
    axisPreset: org.opengamepad.motion.AxisPreset? = null,
    onAxisPreset: (org.opengamepad.motion.AxisPreset) -> Unit = {},
    /** Phone vibration for the game's rumble. */
    rumble: Boolean = true,
    onRumble: (() -> Unit)? = null,
    /** Opens the amiibo wheel; null hides the button (not connected to a Switch). */
    onAmiibo: (() -> Unit)? = null,
    /** A B X Y as one round button split in four slices. */
    faceWheel: Boolean = false,
    /** The left stick appears where the thumb lands on the left half. */
    floatingStick: Boolean = false,
    /** Same for the right stick, on the right half. */
    floatingRight: Boolean = false,
    /** User layouts for each orientation (null = default layout). */
    landscapePad: PadState? = null,
    portraitPad: PadState? = null,
    macroLook: (String) -> MacroLook? = { null },
    onMacroPad: (String, Boolean) -> Unit = { _, _ -> },
    /** Shown instead of the function buttons while a layout is edited. */
    editBar: (@Composable () -> Unit)? = null,
) {
    fun button(mask: Int): (Boolean) -> Unit = { down -> input.touch { it.with(mask, down) } }
    // Screen saver, disconnect and the on/off functions, shared by both layouts.
    val systemButtons: @Composable () -> Unit = {
        PadButton("☾", { if (it) onScreenSaver() }, Modifier.size(44.dp), fontSize = 20)
        PadButton("✕", { if (it) onDisconnect() }, Modifier.size(44.dp), fontSize = 16)
        // Tilt steering on/off, and re-centre while it is on.
        if (onSteering != null) {
            PadButton("⎈", { if (it) onSteering() }, Modifier.size(44.dp), fontSize = 20,
                color = if (steering) Accent else Color.Unspecified, selected = steering)
        }
        if (onMotionSensor != null) {
            PadButton("⟲", { if (it) onMotionSensor() }, Modifier.size(44.dp), fontSize = 20,
                color = if (motionSensor) Accent else Color.Unspecified, selected = motionSensor)
        }
        // Motion axes per game: kart for Mario Kart, top hat (Cappy) for Super Mario Odyssey.
        if (axisPreset != null) {
            for ((preset, icon) in listOf(org.opengamepad.motion.AxisPreset.KART to "🏎",
                org.opengamepad.motion.AxisPreset.CAPPY to "🎩")) {
                PadButton(icon, { if (it) onAxisPreset(preset) }, Modifier.size(44.dp), fontSize = 18,
                    selected = axisPreset == preset)
            }
        }
        if (onRumble != null) {
            PadButton("📳", { if (it) onRumble() }, Modifier.size(44.dp), fontSize = 16, selected = rumble)
        }
        // Centre: the current position becomes neutral (tilt steering or motion sensor).
        if (steering || motionSensor) PadButton("◎", { if (it) onRecenter() }, Modifier.size(44.dp), fontSize = 18, color = Accent)
        if (onAmiibo != null) PadButton("NFC", { if (it) onAmiibo() }, Modifier.size(44.dp), fontSize = 12)
    }

    val p = LocalPalette.current
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            // Pure black under the saver layer, the cutout strip included.
            .background(if (blackout) Color.Black else p.background)
            .windowInsetsPadding(WindowInsets.displayCutout),
    ) {
        val portrait = maxHeight > maxWidth
        val pad = if (portrait) portraitPad else landscapePad
        val floatOn = floatingStick && pad?.editing != true
        val floatRight = floatingRight && pad?.editing != true
        var floating by remember { mutableStateOf(false) }
        var floatingR by remember { mutableStateOf(false) }
        val leftMove: (Float, Float) -> Unit = { x, y -> input.touch { it.copy(leftX = ControllerState.axis(x), leftY = ControllerState.axis(y)) } }
        val rightMove: (Float, Float) -> Unit = { x, y -> input.touch { it.copy(rightX = ControllerState.axis(x), rightY = ControllerState.axis(y)) } }
        val faceMove: (Int) -> Unit = { mask -> input.touch { it.copy(buttons = withFace(it.buttons, mask)) } }
        CompositionLocalProvider(LocalPad provides pad) {
        if (portrait) {
            if (floatOn) {
                FloatingStickZone(leftMove, { floating = it },
                    Modifier.align(Alignment.BottomStart).fillMaxWidth(0.5f).fillMaxHeight(0.6f), (maxWidth * 0.40f).coerceAtMost(170.dp))
            }
            if (floatRight) {
                FloatingStickZone(rightMove, { floatingR = it },
                    Modifier.align(Alignment.BottomEnd).fillMaxWidth(0.5f).fillMaxHeight(0.6f), (maxWidth * 0.34f).coerceAtMost(145.dp))
            }
            PortraitLayout(input, status, nintendoLayout, maxWidth, editBar ?: systemButtons, editBar != null, ::button,
                faceWheel, faceMove, if (floating) 0.25f else 1f, if (floatingR) 0.25f else 1f)
        } else {
        val stick = (maxHeight * 0.42f).coerceAtMost(190.dp)
        if (floatOn) {
            FloatingStickZone(leftMove, { floating = it },
                Modifier.align(Alignment.TopStart).fillMaxWidth(0.5f).fillMaxHeight().padding(top = 76.dp), stick)
        }
        if (floatRight) {
            FloatingStickZone(rightMove, { floatingR = it },
                Modifier.align(Alignment.TopEnd).fillMaxWidth(0.5f).fillMaxHeight().padding(top = 76.dp), stick * 0.85f)
        }
        val face = (maxHeight * 0.14f).coerceIn(48.dp, 72.dp)

        // Shoulders and triggers
        Row(Modifier.align(Alignment.TopStart).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PadButton(if (nintendoLayout) "ZL" else "LT", { d -> input.touch { it.copy(leftTrigger = if (d) 255 else 0) } },
                Modifier.width(96.dp).height(52.dp), TriggerShape, id = "LT")
            PadButton(if (nintendoLayout) "L" else "LB", button(Buttons.LEFT_SHOULDER), Modifier.width(96.dp).height(52.dp), PillShape, id = "LB")
        }
        Row(Modifier.align(Alignment.TopEnd).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PadButton(if (nintendoLayout) "R" else "RB", button(Buttons.RIGHT_SHOULDER), Modifier.width(96.dp).height(52.dp), PillShape, id = "RB")
            PadButton(if (nintendoLayout) "ZR" else "RT", { d -> input.touch { it.copy(rightTrigger = if (d) 255 else 0) } },
                Modifier.width(96.dp).height(52.dp), TriggerShape, id = "RT")
        }

        // Center: system buttons, screen saver, status
        Column(
            // Between the shoulder groups (2 × 96 dp + gap + margin on each side): never under LB/RB.
            Modifier.align(Alignment.TopCenter).padding(top = 14.dp, start = 222.dp, end = 222.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (editBar != null) {
                editBar()
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    systemButtons()
                }
                Text(status, color = Muted, fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                PadButton(if (nintendoLayout) "−" else "⧉", button(Buttons.BACK), Modifier.size(46.dp), id = "BACK")
                PadButton("⊙", button(Buttons.GUIDE), Modifier.size(56.dp), fontSize = 22, id = "GUIDE")
                PadButton(if (nintendoLayout) "+" else "☰", button(Buttons.START), Modifier.size(46.dp), id = "START")
            }
        }

        // Left side: stick + D-pad + L3
        Stick(
            onMove = leftMove,
            modifier = Modifier.align(Alignment.CenterStart).offset(x = 36.dp, y = (-6).dp).alpha(if (floating) 0.25f else 1f),
            size = stick,
            id = "LS",
        )
        DPad(
            onChange = { mask -> input.touch { it.copy(buttons = (it.buttons and DPAD_MASK.inv()) or mask) } },
            modifier = Modifier.align(Alignment.BottomStart).offset(x = stick + 40.dp, y = (-16).dp),
            size = (stick * 0.8f),
            id = "DPAD",
        )
        PadButton("L3", button(Buttons.LEFT_THUMB),
            Modifier.align(Alignment.BottomStart).offset(x = 20.dp, y = (-18).dp).size(48.dp), fontSize = 13, id = "L3")

        // Right side: ABXY + stick + R3
        if (faceWheel) {
            FaceWheel(faceMove, nintendoLayout, Modifier.align(Alignment.CenterEnd).offset(x = (-36).dp, y = (-20).dp), face * 3, id = "FACE")
        } else {
            Box(Modifier.align(Alignment.CenterEnd).offset(x = (-36).dp, y = (-20).dp).size(face * 3)) {
                FaceButtons(nintendoLayout, face, ::button)
            }
        }
        Stick(
            onMove = { x, y -> input.touch { it.copy(rightX = ControllerState.axis(x), rightY = ControllerState.axis(y)) } },
            modifier = Modifier.align(Alignment.BottomEnd).offset(x = -(face * 3 + 56.dp), y = (-12).dp).alpha(if (floatingR) 0.25f else 1f),
            size = stick * 0.85f,
            id = "RS",
        )
        PadButton("R3", button(Buttons.RIGHT_THUMB),
            Modifier.align(Alignment.BottomEnd).offset(x = (-20).dp, y = (-18).dp).size(48.dp), fontSize = 13, id = "R3")
        }

        // Macro buttons of the layout: they start at the centre and are dragged into place.
        pad?.layout?.macros?.forEach { macro ->
            androidx.compose.runtime.key(macro.id) {
                val look = macroLook(macro.target)
                PadButton(look?.icon ?: "?", { down -> onMacroPad(macro.target, down) },
                    Modifier.align(Alignment.Center).size(64.dp), fill = look?.color ?: Color.Unspecified, fontSize = 24, id = macro.id)
            }
        }
        }

        // Drawn last, without pointer input: touches still reach the controls underneath.
        if (blackout) Box(Modifier.fillMaxSize().background(Color.Black))
        // Above the black layer: the wheel must stay visible in OLED mode.
        radial?.let {
            Box(Modifier.fillMaxSize().background((if (blackout) Color.Black else p.background).copy(alpha = 0.86f)))
            RadialMenuOverlay(it, nintendoLayout = nintendoLayout, onTap = onRadialTap, onBack = onRadialBack)
        }
    }
}

/** Vertical, Game Boy-style layout: functions and status on top, controls in the lower part. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PortraitLayout(
    input: GamepadInput,
    status: String,
    nintendoLayout: Boolean,
    width: Dp,
    systemButtons: @Composable () -> Unit,
    editing: Boolean,
    button: (Int) -> (Boolean) -> Unit,
    faceWheel: Boolean,
    faceMove: (Int) -> Unit,
    leftStickAlpha: Float,
    rightStickAlpha: Float,
) {
    val stick = (width * 0.40f).coerceAtMost(170.dp)
    val face = (width * 0.15f).coerceIn(48.dp, 68.dp)
    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { systemButtons() }
        if (!editing) Text(status, color = Muted, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PadButton(if (nintendoLayout) "ZL" else "LT", { d -> input.touch { it.copy(leftTrigger = if (d) 255 else 0) } },
                    Modifier.width(72.dp).height(48.dp), TriggerShape, id = "LT")
                PadButton(if (nintendoLayout) "L" else "LB", button(Buttons.LEFT_SHOULDER), Modifier.width(72.dp).height(48.dp), PillShape, id = "LB")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PadButton(if (nintendoLayout) "R" else "RB", button(Buttons.RIGHT_SHOULDER), Modifier.width(72.dp).height(48.dp), PillShape, id = "RB")
                PadButton(if (nintendoLayout) "ZR" else "RT", { d -> input.touch { it.copy(rightTrigger = if (d) 255 else 0) } },
                    Modifier.width(72.dp).height(48.dp), TriggerShape, id = "RT")
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Stick(
                onMove = { x, y -> input.touch { it.copy(leftX = ControllerState.axis(x), leftY = ControllerState.axis(y)) } },
                modifier = Modifier.alpha(leftStickAlpha),
                size = stick,
                id = "LS",
            )
            Stick(
                onMove = { x, y -> input.touch { it.copy(rightX = ControllerState.axis(x), rightY = ControllerState.axis(y)) } },
                modifier = Modifier.alpha(rightStickAlpha),
                size = stick * 0.85f,
                id = "RS",
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            DPad(
                onChange = { mask -> input.touch { it.copy(buttons = (it.buttons and DPAD_MASK.inv()) or mask) } },
                size = stick * 0.9f,
                id = "DPAD",
            )
            if (faceWheel) {
                FaceWheel(faceMove, nintendoLayout, size = face * 3, id = "FACE")
            } else {
                Box(Modifier.size(face * 3)) { FaceButtons(nintendoLayout, face, button) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            PadButton("L3", button(Buttons.LEFT_THUMB), Modifier.size(48.dp), fontSize = 13, id = "L3")
            PadButton(if (nintendoLayout) "−" else "⧉", button(Buttons.BACK), Modifier.size(46.dp), id = "BACK")
            PadButton("⊙", button(Buttons.GUIDE), Modifier.size(52.dp), fontSize = 22, id = "GUIDE")
            PadButton(if (nintendoLayout) "+" else "☰", button(Buttons.START), Modifier.size(46.dp), id = "START")
            PadButton("R3", button(Buttons.RIGHT_THUMB), Modifier.size(48.dp), fontSize = 13, id = "R3")
        }
    }
}

/** A, B, X, Y in a diamond, inside a box of 3 × [face]; shared by both layouts. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.FaceButtons(nintendoLayout: Boolean, face: Dp, button: (Int) -> (Boolean) -> Unit) {
    PadButton(if (nintendoLayout) "X" else "Y", button(Buttons.Y), Modifier.align(Alignment.TopCenter).size(face), color = Color(0xFFF2C94C), id = "Y")
    PadButton(if (nintendoLayout) "Y" else "X", button(Buttons.X), Modifier.align(Alignment.CenterStart).size(face), color = Color(0xFF56A8F5), id = "X")
    PadButton(if (nintendoLayout) "A" else "B", button(Buttons.B), Modifier.align(Alignment.CenterEnd).size(face), color = Color(0xFFEB5757), id = "B")
    PadButton(if (nintendoLayout) "B" else "A", button(Buttons.A), Modifier.align(Alignment.BottomCenter).size(face), color = Color(0xFF6FCF97), id = "A")
}
