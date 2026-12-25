package org.opengamepad.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.delay
import org.opengamepad.ui.look.Svg
import org.opengamepad.ui.look.mix
import org.opengamepad.ui.look.pen
import org.opengamepad.ui.look.tokens

enum class Mood { OK, SLEEPS, HAPPY, SORRY }

/** Where the finger is on the menus, in root pixels; null when it is up. */
val LocalFinger = staticCompositionLocalOf<MutableState<Offset?>> { mutableStateOf(null) }

private class NubArt(cap: String, private val eyes: String, stem: String, base: String, seat: String) {
    val floor = Svg("""<ellipse cx="60" cy="106" rx="42" ry="14" fill="$base"/><ellipse cx="60" cy="103" rx="31" ry="9" fill="$seat"/>""", 120f, 124f)
    val head = Svg(
        """<path d="M51 60h18v36q0 7-9 7t-9-7z" fill="$stem"/><path d="M20 55c0-23 17-35 40-35s40 12 40 35c0 11-8 16-15 17H35c-7-1-15-6-15-17z" fill="$cap"/>""" +
            """<path d="M20 55c0 11 8 16 15 17h50c7-1 15-6 15-17 0 6-8 9-15 9H35c-7 0-15-3-15-9z" fill="${mix(cap, .82, "#5a0f00")}"/>""" +
            """<ellipse cx="60" cy="31" rx="23" ry="6.5" fill="${mix(cap, .72, "#fff")}"/>""", 120f, 124f)
    private fun line(d: String, w: Float = 4f) = """<path d="$d" fill="none" stroke="$eyes" stroke-width="$w" stroke-linecap="round"/>"""
    val open = Svg("""<circle cx="46" cy="52" r="5.5" fill="$eyes"/><circle cx="74" cy="52" r="5.5" fill="$eyes"/>""", 120f, 124f)
    val mouths = mapOf(
        Mood.OK to line("M53 63q7 6 14 0"),
        Mood.SLEEPS to line("M39 53q7 5 13 0M68 53q7 5 13 0M57 64h6"),
        Mood.HAPPY to line("M39 54q7-9 13 0M68 54q7-9 13 0") + """<path d="M52 61h16q-1 9-8 9t-8-9z" fill="$eyes"/>""",
        Mood.SORRY to line("m41 47 10 10M51 47 41 57M69 47l10 10M79 47 69 57M53 66q7-5 14 0"),
    ).mapValues { Svg(it.value, 120f, 124f) }
    /** The open mouth while singing. */
    val note = Svg("""<ellipse cx="60" cy="65" rx="7" ry="7.5" fill="$eyes"/>""", 120f, 124f)
}

/**
 * Nub, the analog stick that helps out. It leans by [lean] degrees, or towards the finger when
 * [follows]; every change of [hits] pushes it down like a pressed stick.
 */
@Composable
fun Nub(
    mood: Mood,
    modifier: Modifier = Modifier,
    follows: Boolean = false,
    lean: Float = 0f,
    hits: Int = 0,
    cap: String = "#ff7a3d",
    eyes: String = "#1d2b4f",
    stem: String? = null,
    base: String? = null,
    seat: String? = null,
) {
    val t = tokens
    val art = remember(cap, eyes, stem, base, seat, t) {
        NubArt(cap, eyes, stem ?: mix(t.ink, .45, t.plain), base ?: mix(t.ink, .3, t.plain), seat ?: mix(t.ink, .12, t.plain))
    }
    val finger = LocalFinger.current
    var box by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val tilt = remember { Animatable(0f) }
    val blink = remember { Animatable(1f) }
    val push = remember { Animatable(0f) }
    val rest = when (mood) { Mood.SLEEPS -> 9f; Mood.SORRY -> -13f; else -> lean }
    LaunchedEffect(rest) { tilt.animateTo(rest, spring(dampingRatio = .45f, stiffness = 180f)) }
    LaunchedEffect(mood) {
        while (mood == Mood.OK) {
            delay(4400)
            blink.animateTo(.1f, tween(90)); blink.animateTo(1f, tween(90))
        }
    }
    LaunchedEffect(hits) {
        if (hits > 0) { push.snapTo(0f); push.animateTo(1f, tween(110)); push.animateTo(0f, spring(dampingRatio = .4f, stiffness = 500f)) }
    }
    Canvas(modifier.aspectRatio(120f / 124f).onGloballyPositioned { box = it.boundsInRoot() }) {
        val at = finger.value?.takeIf { follows && box.width > 0 }?.let {
            Offset(((it.x - box.center.x) / (260 * density)).coerceIn(-1f, 1f), ((it.y - box.top - box.height * .4f) / (260 * density)).coerceIn(-1f, 1f))
        } ?: Offset.Zero
        val angle = tilt.value + at.x * 17
        val down = push.value
        pen {
            canvas.scale(size.width / density / 120f, size.height / density / 124f)
            art.floor.draw(this, 120f, 124f)
            canvas.rotate(angle, 60f, 100f)
            canvas.translate(0f, down * 17)
            canvas.scale(1f, 1 - down * .12f, 60f, 100f)
            art.head.draw(this, 120f, 124f)
            canvas.translate(at.x * 5, at.y * 5)
            if (mood == Mood.OK) {
                val save = canvas.save()
                canvas.scale(1f, blink.value, 60f, 52f)
                art.open.draw(this, 120f, 124f)
                canvas.restoreToCount(save)
                if (hits > 0 && down > .15f) { art.note.draw(this, 120f, 124f); return@pen }
            }
            art.mouths.getValue(mood).draw(this, 120f, 124f)
        }
    }
}
