package org.opengamepad.ui

import org.opengamepad.str
import org.opengamepad.R
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import org.opengamepad.macro.RadialMenu
import org.opengamepad.macro.RadialView
import org.opengamepad.macro.radialSliceAt
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.platform.LocalContext
import org.opengamepad.macro.RadialSlice
import org.opengamepad.ui.look.Form
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.Pen
import org.opengamepad.ui.look.Tokens
import org.opengamepad.ui.look.argb
import org.opengamepad.ui.look.isLight
import org.opengamepad.ui.look.pen
import org.opengamepad.ui.look.sliceColour
import org.opengamepad.ui.look.symbol
import org.opengamepad.ui.look.tokens
import org.opengamepad.ui.look.twoLines

// Geometry shared by the drawing and the tap test: keep them together.
internal const val OUTER = 0.436f // of the shorter side
internal const val INNER = 0.387f // of the outer radius

/**
 * Radial menu shown while its combo is held, or until confirmed when sticky. The hub shows the
 * folder being browsed. A sticky wheel also takes taps: a slice confirms it, the hub goes back.
 * Hold wheels take no touches, so the on-screen combo and stick keep working underneath.
 */
@Composable
fun RadialMenuOverlay(
    view: RadialView,
    modifier: Modifier = Modifier.fillMaxSize(),
    nintendoLayout: Boolean = false,
    onTap: ((Int) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    val p = LocalPalette.current
    // Quick zoom-in when the wheel opens (drawing only: input is unaffected).
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(130, easing = FastOutSlowInEasing)) }
    BoxWithConstraints(modifier) {
        val nested = view.trail.size > 1
        RadialWheel(
            view.menu,
            view.highlighted,
            Modifier.fillMaxSize().graphicsLayer {
                alpha = appear.value
                scaleX = 0.94f + 0.06f * appear.value
                scaleY = scaleX
            },
            hub = view.trail.lastOrNull()?.takeIf { nested },
            dark = true,
        )
        if (nested) {
            Text(
                view.trail.joinToString("  ›  "),
                color = p.text,
                fontSize = 14.sp,
                modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
            )
        }
        if (view.sticky) {
            // Face buttons by position: the south one is labelled B on a Nintendo layout.
            val confirm = padLabel("A", nintendoLayout)
            val cancel = padLabel("B", nintendoLayout)
            Text(
                str(R.string.radial_hint, confirm, cancel, str(if (nested) R.string.radial_back else R.string.radial_close)),
                color = p.muted,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
            )
            if (onTap != null) {
                val side = min(maxWidth, maxHeight) * (OUTER * 2)
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .size(side)
                        .pointerInput(view.menu, onTap, onBack) {
                            detectTapGestures { at ->
                                val outer = size.width / 2f
                                val x = at.x - outer
                                val y = outer - at.y
                                val distance = hypot(x, y)
                                val count = view.menu.slices.size
                                when {
                                    distance < outer * INNER -> onBack?.invoke()
                                    distance <= outer && count > 0 -> onTap(radialSliceAt(x, y, count))
                                }
                            }
                        },
                )
            }
        }
    }
}

/** Side of the square the wheel is designed on; it is scaled to the room it gets. */
private const val SIDE = 344f
private const val RING = SIDE * OUTER
private const val HUB = 52f
/** Above this many slices the names no longer fit in the ring: only the hub writes them. */
private const val NAMED = 8

/**
 * Weapon-wheel style menu: each slice is filled with its own colour and carries a drawn icon and
 * its name; the selected one swaps the two and is pushed out. Edges, corners and shadow are those
 * of the theme. The hub shows the selection, or [hub], the folder being browsed. [dark]: what is
 * behind the wheel.
 */
@Composable
fun RadialWheel(
    menu: RadialMenu,
    highlighted: Int?,
    modifier: Modifier = Modifier,
    hub: String? = null,
    dark: Boolean = !tokens.light,
) {
    val t = tokens
    val faces = Faces.of(LocalContext.current)
    // Selection "pop": restarts on each new highlighted slice.
    val pop = remember { Animatable(1f) }
    LaunchedEffect(highlighted) {
        if (highlighted != null) {
            pop.snapTo(0f)
            pop.animateTo(1f, tween(140, easing = FastOutSlowInEasing))
        }
    }
    val looks = remember(menu, highlighted, t, dark) { menu.slices.mapIndexed { i, s -> SliceLook(s, i, menu.slices.size, i == highlighted, t, dark) } }
    Canvas(modifier) {
        val count = looks.size
        if (count == 0) return@Canvas
        val scale = min(size.width, size.height) / density / SIDE
        pen(faces) {
            canvas.translate(size.width / density / 2, size.height / density / 2)
            canvas.scale(scale, scale)
            // Shadows first, so none falls on a neighbour; the selected slice covers everything.
            looks.forEachIndexed { i, look -> if (i != highlighted) art(look.shadow, -SIDE / 2, -SIDE / 2, SIDE, SIDE) }
            looks.forEachIndexed { i, look -> if (i != highlighted) slice(look, count, 0f, t) }
            val chosen = highlighted?.let { looks.getOrNull(it) }
            hub(menu, highlighted, chosen, hub, t, dark)
            if (chosen != null) slice(chosen, count, pop.value, t)
        }
    }
}

/** A slice ready to be painted: [back] is its colour or, when selected, the ink. */
private class SliceLook(val slice: RadialSlice, index: Int, count: Int, val on: Boolean, t: Tokens, dark: Boolean) {
    val colour = "#%06x".format(sliceColour(slice.color) and 0xFFFFFF)
    private val contrast = if (!isLight(argb(colour))) "#ffffff" else if (dark) "#111111" else t.ink
    val ink = if (on) colour else contrast
    val angle = (-90f + index * 360f / count) * PI.toFloat() / 180f
    private val form = ring(index, count, min(t.radius, 18f))
    // On a dark screen the inverted slice would be lost without an edge of its colour.
    val back = Look(bg = if (on) contrast else colour, sh = if (on && dark) "0 0 0 3px $colour" else t.sliceEdge, form = form)
    val shadow = Look(sh = t.sliceShadow, form = form)
}

/** Ring sector centred on its angle (slice 0 is at the top, clockwise) in a box of [SIDE], with straight cuts of even width. */
private fun ring(index: Int, count: Int, r: Float) = Form(listOf("ring", index, count, r)) { w, _, grow ->
    val centre = w / 2
    val inner = RING * INNER + 8 - (if (r > 0) -r / 2 else grow)
    val outer = RING - (if (r > 0) r / 2 else -grow)
    fun oval(radius: Float) = RectF(centre - radius, centre - radius, centre + radius, centre + radius)
    if (count == 1) return@Form android.graphics.Path().apply {
        addOval(oval(RING + grow), android.graphics.Path.Direction.CW)
        addOval(oval(RING * INNER + 8 - grow), android.graphics.Path.Direction.CCW)
    }
    val gap = if (r > 0) 6 + r else 5 - grow * 2
    val sweep = 360f / count
    val start = -90f + (index - .5f) * sweep
    fun inset(radius: Float) = asin((gap / 2 / radius).coerceIn(-1f, 1f)) * 180f / PI.toFloat()
    val o = inset(outer)
    // Many thin slices with wide corners: the inner arc shrinks to a point, never past it.
    val n = inset(inner).coerceAtMost(sweep / 2 - .05f)
    val core = android.graphics.Path().apply {
        arcTo(oval(outer), start + o, sweep - 2 * o, true)
        arcTo(oval(inner), start + sweep - n, -(sweep - 2 * n), false)
        close()
    }
    if (r == 0f) core else android.graphics.Path().also {
        Paint().apply { style = Paint.Style.FILL_AND_STROKE; strokeWidth = r + grow * 2; strokeJoin = Paint.Join.ROUND }.getFillPath(core, it)
        // One outline instead of fill plus stroke, or the edges drawn around it would show inside.
        it.op(it, core, android.graphics.Path.Op.UNION)
    }
}

/** [push] is how far the selected slice has moved out, 0..1. The origin is the centre of the wheel. */
private fun Pen.slice(look: SliceLook, count: Int, push: Float, t: Tokens) {
    val save = canvas.save()
    canvas.translate(cos(look.angle) * 9 * push, sin(look.angle) * 9 * push)
    if (look.on) art(look.shadow, -SIDE / 2, -SIDE / 2, SIDE, SIDE)
    art(look.back, -SIDE / 2, -SIDE / 2, SIDE, SIDE)
    val middle = (RING + RING * INNER + 8) / 2 + if (count > NAMED) 4 else 2
    val x = cos(look.angle) * middle
    val y = sin(look.angle) * middle
    val icon = (if (count > 6) 31f else 38f) * (1 + .12f * push)
    val name = look.slice.label.takeIf { count <= NAMED && it.isNotBlank() }
    val text = (if (count > 6) 12f else 13f) * t.textScale
    // Room for the name: the chord of the slice, or the ring itself at its sides.
    val room = if (count <= 2) 100f else min(92f, 2 * middle * sin(PI.toFloat() / count) * .84f)
    when {
        name == null -> symbol(look.slice.icon, x, y, icon, look.ink, t.font)
        look.slice.icon.isEmpty() -> text(name, x, y, text + 1, t.font, t.weight, argb(look.ink), max = room, least = 10f)
        else -> {
            symbol(look.slice.icon, x, y - text / 2 - 1, icon, look.ink, t.font)
            text(name, x, y + icon / 2 + 2, text, t.font, t.weight, argb(look.ink), max = room, least = 10f)
        }
    }
    canvas.restoreToCount(save)
}

/** The centre, where the stick rests, with a pointer to the selection. */
private fun Pen.hub(menu: RadialMenu, highlighted: Int?, chosen: SliceLook?, folder: String?, t: Tokens, dark: Boolean) {
    // The card or the ink of the theme, whichever stands out.
    val (back, ink) = if (dark) t.card to t.ink else t.ink to t.card
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    if (chosen != null && highlighted != null) {
        val save = canvas.save()
        canvas.rotate(highlighted * 360f / menu.slices.size)
        p.color = argb(if (dark) chosen.colour else back)
        canvas.drawPath(android.graphics.Path().apply { moveTo(-13f, -HUB + 4); lineTo(0f, -HUB - 12); lineTo(13f, -HUB + 4); close() }, p)
        canvas.restoreToCount(save)
    }
    p.color = argb(back)
    canvas.drawCircle(0f, 0f, HUB, p)
    val name = menu.slices.getOrNull(highlighted ?: -1)?.label?.takeIf { it.isNotBlank() }
    // A name that is missing or cut in its slice comes before the folder, which the trail names too.
    val written = name?.takeIf { menu.slices.size > NAMED || it.length > 10 } ?: folder?.let { "‹ $it" }
    if (written != null) {
        val lines = twoLines(written)
        lines.forEachIndexed { i, line -> text(line, 0f, (i - (lines.size - 1) / 2f) * 19, if (lines.size == 1) 18f else 16f, t.font, t.titleWeight.coerceAtMost(900), argb(ink), max = 88f, least = 11f) }
    } else if (chosen != null) symbol(chosen.slice.icon, 0f, 0f, 46f, ink, t.font)
}
