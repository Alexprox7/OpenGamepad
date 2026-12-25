package org.opengamepad.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.opengamepad.protocol.Buttons
import org.opengamepad.ui.look.Kind
import org.opengamepad.ui.look.Pen
import org.opengamepad.ui.look.Skin
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

// The on-screen controls: touch handling here, looks from the skin (PadDraw).

/** Paints with [units] design units across the width. */
private fun DrawScope.pad(faces: Faces, units: Float, block: Pen.() -> Unit) = drawIntoCanvas {
    val c = it.nativeCanvas
    val k = size.width / units
    val save = c.save()
    c.scale(k, k)
    Pen(c, k, faces).block()
    c.restoreToCount(save)
}

/**
 * Momentary button: [onChange] receives true on press and false on release. With [onPull] it is a
 * gradual trigger: pressed means full, then [onPull] receives 0..1 while the finger slides, and
 * [onEnd] is called when the travel reaches one of its ends.
 */
@Composable
fun KeyControl(
    skin: Skin, c: Control, label: String, nintendo: Boolean, enabled: Boolean, modifier: Modifier, name: String = label,
    onPull: ((Float) -> Unit)? = null, travel: TriggerTravel = TriggerTravel.MEDIUM, onEnd: () -> Unit = {}, onChange: (Boolean) -> Unit,
) {
    val view = LocalView.current
    val faces = Faces.of(LocalContext.current)
    val callback by rememberUpdatedState(onChange)
    val pullTo by rememberUpdatedState(onPull)
    val end by rememberUpdatedState(onEnd)
    var pressed by remember { mutableStateOf(false) }
    /** How far a gradual trigger is pressed; null until the finger slides. */
    var pulled by remember { mutableStateOf<Float?>(null) }
    Canvas(
        modifier
            .semantics {
                contentDescription = name
                role = Role.Button
                if (enabled) onClick { callback(true); callback(false); true }
            }
            .then(if (!enabled) Modifier else Modifier.pointerInput(onPull != null, travel) {
                val pull = TriggerPull(travel.dp.dp.toPx(), 8.dp.toPx())
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    callback(true)
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    try {
                        if (pullTo == null) waitForUpOrCancellation() else {
                            pull.down(down.position.y)
                            // The finger may leave the button: only lifting it lets go.
                            drag(down.id) {
                                val ended = pull.move(it.position.y)
                                if (pull.value < 1f || pulled != null) {
                                    pulled = pull.value
                                    pullTo?.invoke(pull.value)
                                }
                                if (ended) end()
                            }
                        }
                    } finally {
                        pressed = false
                        pulled = null
                        callback(false)
                    }
                }
            }),
    ) {
        pad(faces, c.w) {
            val part = pulled
            if (part == null) key(skin, c.id, c.kind, label, pressed, c.w, c.h, nintendo)
            else pulledKey(skin, c.id, c.kind, label, part, c.w, c.h, nintendo)
        }
    }
}

/** Base and knob of a stick; only the knob's layer moves, the drawings are not repeated. */
@Composable
private fun StickArt(skin: Skin, id: String, units: Float, push: () -> Offset) {
    val faces = Faces.of(LocalContext.current)
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) { pad(faces, units) { stickBase(skin, id, units) } }
        if (skin.dial) {
            // The dial follows the push and goes the short way round to upright when released.
            val turn = remember { Animatable(0f) }
            val p = push()
            val length = hypot(p.x, p.y).coerceAtMost(1f)
            val target = if (length > .12f) Math.toDegrees(atan2(p.x, -p.y).toDouble()).toFloat() else if (length == 0f) 0f else null
            LaunchedEffect(target) {
                if (target == null) return@LaunchedEffect
                val now = turn.value
                val to = now + ((target - now) % 360 + 540) % 360 - 180
                // Straight to the finger: an animation restarted at every move would never get going.
                if (length > 0) turn.snapTo(to) else turn.animateTo(to, spring(dampingRatio = .55f, stiffness = 500f))
            }
            Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn.value }) { pad(faces, units) { stickKnob(skin, id, units, length) } }
        } else {
            Canvas(Modifier.fillMaxSize().graphicsLayer {
                val p = push()
                translationX = p.x * size.width * .3f
                translationY = p.y * size.height * .3f
            }) { pad(faces, units) { stickKnob(skin, id, units, 0f) } }
        }
    }
}

/** Analog stick: [onMove] receives x/y in -1..1 with up positive. The whole radius is used. */
@Composable
fun StickControl(skin: Skin, c: Control, label: String, enabled: Boolean, modifier: Modifier, onMove: (Float, Float) -> Unit) {
    val callback by rememberUpdatedState(onMove)
    var push by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier.semantics { contentDescription = label }.then(if (!enabled) Modifier else Modifier.pointerInput(Unit) {
            val radius = min(size.width, size.height) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            fun update(position: Offset) {
                var d = position - center
                val length = d.getDistance()
                if (length > radius) d = d * (radius / length)
                push = d / radius
                callback(push.x, -push.y)
            }
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                update(down.position)
                try {
                    drag(down.id) { change -> update(change.position) }
                } finally {
                    push = Offset.Zero
                    callback(0f, 0f)
                }
            }
        }),
    ) { StickArt(skin, c.id, c.w) { push } }
}

/** 8-way D-pad: [onChange] receives the mask of pressed directions. */
@Composable
fun DPadControl(skin: Skin, c: Control, label: String, enabled: Boolean, modifier: Modifier, onChange: (Int) -> Unit) {
    val view = LocalView.current
    val faces = Faces.of(LocalContext.current)
    val callback by rememberUpdatedState(onChange)
    var current by remember { mutableStateOf(0) }
    Canvas(
        modifier.semantics { contentDescription = label }.then(if (!enabled) Modifier else Modifier.pointerInput(Unit) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val deadZone = min(size.width, size.height) * 0.12f
            fun update(position: Offset) {
                val d = position - center
                val mask = if (hypot(d.x, d.y) < deadZone) 0 else directionMask(atan2(-d.y, d.x))
                if (mask != current) {
                    current = mask
                    callback(mask)
                    if (mask != 0) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
            }
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                update(down.position)
                try {
                    drag(down.id) { change -> update(change.position) }
                } finally {
                    current = 0
                    callback(0)
                }
            }
        }),
    ) {
        val shown = listOf(Buttons.DPAD_UP, Buttons.DPAD_DOWN, Buttons.DPAD_LEFT, Buttons.DPAD_RIGHT)
            .foldIndexed(0) { i, acc, bit -> if (current and bit != 0) acc or (1 shl i) else acc }
        pad(faces, c.w) { dpad(skin, shown, c.w) }
    }
}

/** Splits the circle in 8 sectors of 45°; diagonals press two directions. */
private fun directionMask(angle: Float): Int {
    val sector = Math.floorMod(Math.round(angle / (Math.PI / 4)).toInt(), 8)
    return when (sector) {
        0 -> Buttons.DPAD_RIGHT
        1 -> Buttons.DPAD_RIGHT or Buttons.DPAD_UP
        2 -> Buttons.DPAD_UP
        3 -> Buttons.DPAD_UP or Buttons.DPAD_LEFT
        4 -> Buttons.DPAD_LEFT
        5 -> Buttons.DPAD_LEFT or Buttons.DPAD_DOWN
        6 -> Buttons.DPAD_DOWN
        else -> Buttons.DPAD_DOWN or Buttons.DPAD_RIGHT
    }
}

private val FACE_MASK = Buttons.A or Buttons.B or Buttons.X or Buttons.Y

/** Clockwise from the top. */
private val faceSlices = listOf(Buttons.Y, Buttons.B, Buttons.A, Buttons.X)

/** Mask helper for [WheelControl]: replaces A, B, X and Y, keeps the other buttons. */
fun withFace(buttons: Int, mask: Int) = (buttons and FACE_MASK.inv()) or mask

/**
 * A B X Y as the four slices of one circle (Y up, B right, A down, X left). Every finger on it
 * counts, so two slices can be held and a thumb can slide from one to the next.
 */
@Composable
fun WheelControl(skin: Skin, c: Control, nintendo: Boolean, enabled: Boolean, modifier: Modifier, onChange: (Int) -> Unit) {
    val view = LocalView.current
    val faces = Faces.of(LocalContext.current)
    val callback by rememberUpdatedState(onChange)
    var current by remember { mutableStateOf(0) }
    Canvas(
        modifier.semantics { contentDescription = "A B X Y" }.then(if (!enabled) Modifier else Modifier.pointerInput(Unit) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val hub = min(size.width, size.height) * 0.09f
            fun sliceAt(position: Offset): Int {
                val d = position - center
                if (hypot(d.x, d.y) < hub) return 0
                // 0 = up, clockwise; each slice spans 90° around its direction.
                val angle = (atan2(d.x, -d.y) + 2 * PI) % (2 * PI)
                return faceSlices[((angle + PI / 4) / (PI / 2)).toInt() % 4]
            }
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val mask = event.changes.filter { it.pressed }.fold(0) { acc, p -> acc or sliceAt(p.position) }
                    if (mask != current) {
                        if (mask and current.inv() != 0) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        current = mask
                        callback(mask)
                    }
                }
            }
        }),
    ) {
        val pressed = current
        pad(faces, c.w) {
            wheel(skin, { id -> pressed and (when (id) { "A" -> Buttons.A; "B" -> Buttons.B; "X" -> Buttons.X; else -> Buttons.Y }) != 0 }, c.w, nintendo)
        }
    }
}

/**
 * Area where a stick follows the thumb: it appears centred where the finger lands. Draw it under
 * the other controls, which keep their touches. [onActive] reports when it shows.
 */
@Composable
fun FloatingStickZone(skin: Skin, c: Control, size: Dp, onMove: (Float, Float) -> Unit, onActive: (Boolean) -> Unit, modifier: Modifier) {
    val callback by rememberUpdatedState(onMove)
    val active by rememberUpdatedState(onActive)
    var center by remember { mutableStateOf<Offset?>(null) }
    var push by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier.pointerInput(size) {
            val radius = size.toPx() / 2f
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val origin = down.position
                center = origin
                active(true)
                try {
                    drag(down.id) { change ->
                        var d = change.position - origin
                        val length = d.getDistance()
                        if (length > radius) d = d * (radius / length)
                        push = d / radius
                        callback(push.x, -push.y)
                    }
                } finally {
                    center = null
                    push = Offset.Zero
                    active(false)
                    callback(0f, 0f)
                }
            }
        },
    ) {
        center?.let { at ->
            Box(Modifier.offset { androidx.compose.ui.unit.IntOffset((at.x - size.toPx() / 2).toInt(), (at.y - size.toPx() / 2).toInt()) }.requiredSize(size)) {
                StickArt(skin, c.id, c.w) { push }
            }
        }
    }
}

/** Vibrates as a game does. Without a label Android takes it for touch feedback, and drops it on phones that have that off. */
@Suppress("DEPRECATION") // The newer call needs Android 13.
fun android.os.Vibrator.play(effect: android.os.VibrationEffect) =
    vibrate(effect, android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_GAME).build())
