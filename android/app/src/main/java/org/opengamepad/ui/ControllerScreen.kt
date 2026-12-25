package org.opengamepad.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.opengamepad.R
import org.opengamepad.input.GamepadInput
import org.opengamepad.macro.RadialView
import org.opengamepad.motion.AxisPreset
import org.opengamepad.protocol.Buttons
import org.opengamepad.protocol.ControllerState
import org.opengamepad.str
import org.opengamepad.ui.home.Icon
import org.opengamepad.ui.home.SegmentText
import org.opengamepad.ui.home.Txt
import org.opengamepad.ui.look.Disc
import org.opengamepad.ui.look.Fonts
import org.opengamepad.ui.look.Glyphs
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.Skin
import org.opengamepad.ui.look.Svg
import org.opengamepad.ui.look.argb
import org.opengamepad.ui.look.color
import org.opengamepad.ui.look.look
import org.opengamepad.ui.look.round
import org.opengamepad.ui.look.shape
import kotlin.math.hypot
import kotlin.math.roundToInt

private val DPAD_MASK = Buttons.DPAD_UP or Buttons.DPAD_DOWN or Buttons.DPAD_LEFT or Buttons.DPAD_RIGHT

/** A function of the controller screen: motion, rumble, amiibo, screen saver, disconnect. */
class PadFunction(val title: String, val icon: Svg, val on: Boolean? = null, val onClick: () -> Unit)

private fun buttonMask(id: String) = when (id) {
    "A" -> Buttons.A; "B" -> Buttons.B; "X" -> Buttons.X; "Y" -> Buttons.Y
    "LB" -> Buttons.LEFT_SHOULDER; "RB" -> Buttons.RIGHT_SHOULDER
    "L3" -> Buttons.LEFT_THUMB; "R3" -> Buttons.RIGHT_THUMB
    "BACK" -> Buttons.BACK; "GUIDE" -> Buttons.GUIDE; "START" -> Buttons.START
    else -> 0
}

/** Name of a control for the editor and screen readers. */
fun controlName(id: String, nintendo: Boolean = false) = when (id) {
    "LS" -> str(R.string.stick_left)
    "RS" -> str(R.string.stick_right)
    "DPAD" -> str(R.string.control_dpad)
    PadCanvas.FACE -> "A B X Y"
    "BACK" -> if (nintendo) "−" else str(R.string.back_plain)
    "GUIDE" -> str(R.string.control_guide)
    "START" -> if (nintendo) "+" else "Start"
    else -> if (!playStation) padLabel(id, nintendo) else when (id) {
        "A" -> str(R.string.shape_cross); "B" -> str(R.string.shape_circle); "X" -> str(R.string.shape_square); "Y" -> str(R.string.shape_triangle)
        else -> padLabel(id, nintendo)
    }
}

/**
 * The on-screen controller, in the look of [skin]. Landscape or portrait follows the screen.
 * [blackout] draws a black layer while the controls stay active.
 */
@Composable
fun ControllerScreen(
    skin: Skin,
    input: GamepadInput,
    title: String,
    status: String,
    blackout: Boolean,
    radial: RadialView?,
    functions: List<PadFunction>,
    nintendoLayout: Boolean = false,
    onRadialTap: (Int) -> Unit = {},
    onRadialBack: () -> Unit = {},
    /** A B X Y as one round button split in four slices. */
    faceWheel: Boolean = false,
    /** The sticks appear where the thumb lands on their half of the screen. */
    floatingLeft: Boolean = false,
    floatingRight: Boolean = false,
    /** LT and RT ease when the finger slides down; [onTriggerEnd] is called at the ends of their travel. */
    gradualTriggers: Boolean = false,
    triggerTravel: TriggerTravel = TriggerTravel.MEDIUM,
    onTriggerEnd: () -> Unit = {},
    /** User layouts for each orientation (null = default layout). */
    landscapePad: PadState? = null,
    portraitPad: PadState? = null,
    macroLook: (String) -> MacroLook? = { null },
    onMacroPad: (String, Boolean) -> Unit = { _, _ -> },
    /** Shown at the top instead of the status: the editor's bar, or the bar of a trial. */
    bar: (@Composable () -> Unit)? = null,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(if (blackout) Color.Black else argb(skin.ink).let { if (org.opengamepad.ui.look.isLight(it)) Color.Black else Color.White })) {
        rememberBackdrop(skin, screenOf(constraints.maxWidth, constraints.maxHeight))?.let {
            Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        }
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout)) {
            val fit = PadFit(maxWidth.value, maxHeight.value)
            val pad = if (fit.portrait) portraitPad else landscapePad
            val editing = pad?.editing == true
            val controls = remember(fit.portrait, faceWheel, pad?.layout?.macros) { PadCanvas.controls(fit.portrait, faceWheel, pad?.layout?.macros.orEmpty()) }
            var leftShown by remember { mutableStateOf(false) }
            var rightShown by remember { mutableStateOf(false) }
            val left: (Float, Float) -> Unit = { x, y -> input.touch { it.copy(leftX = ControllerState.axis(x), leftY = ControllerState.axis(y)) } }
            val right: (Float, Float) -> Unit = { x, y -> input.touch { it.copy(rightX = ControllerState.axis(x), rightY = ControllerState.axis(y)) } }

            // Under everything: the zones where a floating stick can appear.
            if (!editing) for ((on, id, move) in listOf(Triple(floatingLeft, "LS", left), Triple(floatingRight, "RS", right))) {
                if (!on || pad?.hidden(id) == true) continue
                val c = controls.first { it.id == id }
                val side = if (id == "LS") Alignment.BottomStart else Alignment.BottomEnd
                FloatingStickZone(
                    skin, c, (c.w * fit.scale * (pad?.scale(id) ?: 1f)).dp, move, { if (id == "LS") leftShown = it else rightShown = it },
                    Modifier.align(side).fillMaxWidth(.5f).then(if (fit.portrait) Modifier.fillMaxHeight(.6f) else Modifier.fillMaxHeight().padding(top = 76.dp)),
                )
            }

            for (c in controls) {
                if (pad?.hidden(c.id) == true) continue
                key(c.id) {
                    val s = pad?.scale(c.id) ?: 1f
                    val (dx, dy) = pad?.offset(c.id) ?: (0f to 0f)
                    val w = c.w * fit.scale * s
                    val h = c.h * fit.scale * s
                    // A floating stick rests faded; its zone takes the touches.
                    val floats = !editing && (c.id == "LS" && floatingLeft || c.id == "RS" && floatingRight)
                    val shown = if (c.id == "LS") leftShown else rightShown
                    val m = Modifier
                        .offset((fit.x(c, dx) - w / 2).dp, (fit.y(c, dy) - h / 2).dp)
                        .requiredSize(w.dp, h.dp)
                        .then(if (floats) Modifier.graphicsLayer { alpha = if (shown) 0f else .3f; compositingStrategy = CompositingStrategy.ModulateAlpha } else Modifier)
                    val live = !editing && !floats
                    val name = controlName(c.id, nintendoLayout)
                    when (c.shape) {
                        Shape.STICK -> StickControl(skin, c, name, live, m, if (c.id == "LS") left else right)
                        Shape.DPAD -> DPadControl(skin, c, name, live, m) { mask -> input.touch { it.copy(buttons = (it.buttons and DPAD_MASK.inv()) or mask) } }
                        Shape.WHEEL -> WheelControl(skin, c, nintendoLayout, live, m) { mask -> input.touch { it.copy(buttons = withFace(it.buttons, mask)) } }
                        Shape.KEY -> {
                            val macro = pad?.layout?.macros?.firstOrNull { it.id == c.id }
                            val look = macro?.let { macroLook(it.target) }
                            val label = if (macro != null) look?.let { it.icon.ifEmpty { it.label.take(6) } } ?: "?" else padLabel(c.id, nintendoLayout)
                            val pull: ((Float) -> Unit)? = if (!gradualTriggers) null else when (c.id) {
                                "LT" -> { v -> input.touch { it.copy(leftTrigger = (v * 255).roundToInt()) } }
                                "RT" -> { v -> input.touch { it.copy(rightTrigger = (v * 255).roundToInt()) } }
                                else -> null
                            }
                            KeyControl(skin, c, label, nintendoLayout, live, m, name = look?.label ?: label, onPull = pull, travel = triggerTravel, onEnd = onTriggerEnd) { down ->
                                when {
                                    macro != null -> onMacroPad(macro.target, down)
                                    c.id == "LT" -> input.touch { it.copy(leftTrigger = if (down) 255 else 0) }
                                    c.id == "RT" -> input.touch { it.copy(rightTrigger = if (down) 255 else 0) }
                                    else -> input.touch { it.with(buttonMask(c.id), down) }
                                }
                            }
                        }
                    }
                }
            }
            if (editing) EditLayer(pad!!, controls, fit, skin.select.color)

            when {
                bar != null -> Box(Modifier.align(Alignment.TopCenter).padding(top = if (fit.portrait) 24.dp else 7.dp)) { bar() }
                fit.portrait -> PadWindow(skin, title, status, functions, fit.scale)
                else -> PadStatus(skin, title, status, functions)
            }
        }

        // Drawn last, without pointer input: touches still reach the controls underneath.
        if (blackout) Box(Modifier.fillMaxSize().background(Color.Black))
        // Above the black layer: the wheel must stay visible in OLED mode.
        radial?.let {
            CompositionLocalProvider(LocalPalette provides DarkPalette) {
                Box(Modifier.fillMaxSize().background((if (blackout) Color.Black else DarkPalette.background).copy(alpha = 0.86f)))
                RadialMenuOverlay(it, nintendoLayout = nintendoLayout, onTap = onRadialTap, onBack = onRadialBack)
            }
        }
    }
}

/** Landscape: the device's name; a tap opens the functions. */
@Composable
private fun BoxScope.PadStatus(skin: Skin, title: String, status: String, functions: List<PadFunction>) {
    var open by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(open) { open = false }
    Column(Modifier.align(Alignment.TopCenter).padding(top = 10.dp).widthIn(max = 440.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val ink = skin.status.ink.ifEmpty { skin.ink }
        Box(Modifier.heightIn(min = 40.dp).widthIn(max = 300.dp).clickable(role = Role.Button, onClickLabel = str(R.string.pad_functions)) { open = !open }, contentAlignment = Alignment.Center) {
            Row(Modifier.look(skin.status).padding(horizontal = 14.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt("$title, ${status.replaceFirstChar { it.lowercase() }}", skin.statusSize, Modifier.weight(1f, fill = false), weight = skin.statusWeight, color = ink.color, font = skin.windowFont, lines = 1)
                Icon(Glyphs.down, size = 18f, color = ink)
            }
        }
        if (open) Functions(functions, "#ffffff", Modifier.look(Look(bg = "#14181f", form = round(18f), sh = "0 10px 24px #0009")).padding(8.dp), 66)
    }
}

/** Portrait: a panel with the device's name and the functions always in reach. */
@Composable
private fun BoxScope.PadWindow(skin: Skin, title: String, status: String, functions: List<PadFunction>, scale: Float) {
    val (left, top, right, height) = skin.windowBox
    val ink = skin.window.ink
    Column(
        Modifier.align(Alignment.TopCenter).padding(start = (left * scale).dp, top = (top * scale).dp, end = (right * scale).dp).fillMaxWidth().height((height * scale).dp)
            .look(skin.window).padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        val display = skin.display
        val face = display?.ink ?: ink
        Column(Modifier.fillMaxWidth().then(if (display != null) Modifier.look(display).padding(14.dp, 12.dp) else Modifier.padding(horizontal = 8.dp, vertical = 4.dp))) {
            if (skin.segments) SegmentText(title, 30f) else skin.sign?.invoke(title, status) ?: Txt(title, skin.windowTitle, weight = skin.statusWeight.coerceAtLeast(700).takeIf { skin.statusWeight > 400 } ?: 400, color = face.color, font = skin.windowFont, line = 1.05f, lines = 2)
            Txt(status, 16f, weight = minOf(skin.statusWeight, 600), color = face.color, font = skin.windowFont, lines = 1)
        }
        Functions(functions, ink, Modifier.fillMaxWidth(), 0)
    }
}

/** The functions as symbols with their name; the ones that are on are filled. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Functions(functions: List<PadFunction>, ink: String, modifier: Modifier, width: Int) = FlowRow(
    modifier, horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(3.dp), maxItemsInEachRow = if (width != 0) 6 else if (functions.size > 5) (functions.size + 1) / 2 else 5,
) {
    functions.forEach { f ->
        val on = f.on == true
        val color = if (!on) ink else if (org.opengamepad.ui.look.isLight(argb(ink))) "#14181f" else "#ffffff"
        Column(
            Modifier.then(if (width == 0) Modifier.weight(1f) else Modifier.width(width.dp)).heightIn(min = 54.dp).clip(shape(12f))
                .clickable(role = if (f.on == null) Role.Button else Role.Switch, onClick = f.onClick)
                .semantics { f.on?.let { toggleableState = ToggleableState(it) } }
                .look(if (on) Look(bg = ink, form = round(12f)) else Look()).padding(horizontal = 2.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(f.icon, size = 22f, color = color)
            Txt(f.title, 12f, weight = 650, color = color.color, font = Fonts.archivo, line = 1.05f, align = TextAlign.Center, lines = 2)
        }
    }
}

/** Frames, drag and resize handle over the controls while a layout is edited. */
@Composable
private fun BoxScope.EditLayer(pad: PadState, controls: List<Control>, fit: PadFit, color: Color) {
    for (c in controls) {
        if (pad.hidden(c.id)) continue
        key(c.id) {
            val s = pad.scale(c.id)
            val (dx, dy) = pad.offset(c.id)
            val chosen = pad.selected == c.id
            val w = c.w * fit.scale * s + 10
            val h = c.h * fit.scale * s + 10
            val place by rememberUpdatedState(fit)
            val name = controlName(c.id).takeIf { c.kind != org.opengamepad.ui.look.Kind.MACRO } ?: str(R.string.pick_macro)
            Box(
                Modifier.offset((fit.x(c, dx) - w / 2).dp, (fit.y(c, dy) - h / 2).dp).requiredSize(w.dp, h.dp)
                    .semantics { contentDescription = name; selected = chosen }
                    .look(Look(sh = if (chosen) "inset 0 0 0 3px ${hex(color)}" else "inset 0 0 0 1.5px #ffffff99,inset 0 0 0 2.5px #00000055", form = round(9f)))
                    .pointerInput(pad, c.id) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            pad.selected = c.id
                            pad.mark()
                            var (x, y) = pad.offset(c.id)
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val d = change.positionChange()
                                change.consume()
                                x += d.x / density / place.scale
                                y += d.y / density / place.scale
                                // The centre never leaves the screen.
                                val zeroX = place.x(c, 0f)
                                val zeroY = place.y(c, 0f)
                                pad.place(
                                    c.id, x.coerceIn((20 - zeroX) / place.scale, (place.w - 20 - zeroX) / place.scale),
                                    y.coerceIn((20 - zeroY) / place.scale, (place.h - 20 - zeroY) / place.scale),
                                )
                            }
                            pad.settle()
                        }
                    },
            )
        }
    }
    val c = controls.firstOrNull { it.id == pad.selected && !pad.hidden(it.id) } ?: return
    val s = pad.scale(c.id)
    val (dx, dy) = pad.offset(c.id)
    val x = fit.x(c, dx) + c.w * fit.scale * s / 2 + 4
    val y = fit.y(c, dy) + c.h * fit.scale * s / 2 + 4
    val label = str(R.string.edit_size)
    Box(
        Modifier.offset((x - 24).dp, (y - 24).dp).requiredSize(48.dp).semantics { contentDescription = label }
            .pointerInput(pad, c.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pad.mark()
                    // Distance from the control's centre, in dp: the size follows it.
                    val start = pad.scale(c.id)
                    val half = Offset(c.w, c.h) * (fit.scale * start / 2) + Offset(4f, 4f)
                    val from = hypot(half.x, half.y)
                    var at = half
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        at += change.positionChange() / density
                        change.consume()
                        pad.resize(c.id, start * hypot(at.x.coerceAtLeast(0f), at.y.coerceAtLeast(0f)) / from)
                    }
                    pad.settle()
                }
            },
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(30.dp).look(Look(bg = hex(color), sh = "inset 0 0 0 3px #fff,0 2px 5px #0008", form = Disc))) }
}

private fun hex(c: Color) = "#%02x%02x%02x".format((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
