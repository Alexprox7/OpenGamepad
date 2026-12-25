package org.opengamepad.ui.home

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.opengamepad.R
import org.opengamepad.str
import org.opengamepad.ui.Faces
import org.opengamepad.ui.backdrop
import org.opengamepad.ui.look.Catalog
import org.opengamepad.ui.look.Fonts
import org.opengamepad.ui.look.Glyphs
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.Pack
import org.opengamepad.ui.look.Skin
import org.opengamepad.ui.look.Svg
import org.opengamepad.ui.look.box
import org.opengamepad.ui.look.color
import org.opengamepad.ui.look.round
import org.opengamepad.ui.look.shape
import org.opengamepad.ui.screenOf
import org.opengamepad.ui.trimBackdrops
import kotlin.math.abs

private const val DARK = "#14181f"

/**
 * Change of buttons without leaving the controller: the pad steps back, the others slide in from
 * the sides. The user's own can be taken with a tap; the paid ones are only shown.
 * [pad] draws a controller that sends nothing. [onShop] is null where the collections cannot be opened.
 */
@Composable
fun PadPicker(m: HomeModel, onClose: () -> Unit, onShop: ((Pack) -> Unit)?, pad: @Composable (Skin) -> Unit) {
    // The order is the one found on opening: a new heart moves nothing under the finger.
    val all = remember { m.padChoices() }
    var at by remember { mutableIntStateOf(all.indexOfFirst(m::uses).coerceAtLeast(0)) }
    var side by remember { mutableIntStateOf(1) }
    var leaving by remember { mutableStateOf(false) }
    val away = remember { Animatable(0f) }
    val view = LocalView.current
    val faces = Faces.of(LocalContext.current)
    val piece = all[at]
    val own = piece.key in m.owned

    LaunchedEffect(leaving) {
        away.animateTo(if (leaving) 0f else 1f, spring(dampingRatio = .9f, stiffness = 420f))
        if (leaving) onClose()
    }
    DisposableEffect(Unit) { onDispose { trimBackdrops() } }
    val step by rememberUpdatedState { d: Int ->
        if (!leaving) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            side = d
            at = (at + d).mod(all.size)
        }
    }
    val take by rememberUpdatedState {
        if (own && !leaving) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            m.use(piece)
            m.hint = null
            leaving = true
        }
    }
    BackHandler { leaving = true }

    BoxWithConstraints(Modifier.fillMaxSize().background("#0b0d11".color)) {
        val screen = screenOf(constraints.maxWidth, constraints.maxHeight)
        val small = minOf(.82f, 1 - 98f / maxHeight.value)
        // The two next ones are painted ahead, so they slide in complete.
        LaunchedEffect(at, screen) {
            for (d in listOf(side, -side)) backdrop(faces, m.skin(all[(at + d).mod(all.size)].id), screen)
        }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val k = 1 - (1 - small) * away.value
                scaleX = k; scaleY = k
                transformOrigin = TransformOrigin(.5f, 0f)
                translationY = 12.dp.toPx() * away.value
                shape = androidx.compose.foundation.shape.RoundedCornerShape((30 * away.value).coerceAtLeast(0f).dp)
                clip = true
            },
        ) {
            AnimatedContent(
                at, Modifier.fillMaxSize().clearAndSetSemantics {},
                transitionSpec = { slideInHorizontally(tween(240)) { it * side } togetherWith slideOutHorizontally(tween(240)) { -it * side } }, label = "pad",
            ) { pad(m.skin(all[it].id)) }
            // Over the controls: a swipe changes, a tap takes, nothing reaches them.
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        var moved = 0f
                        detectHorizontalDragGestures(onDragStart = { moved = 0f }, onDragEnd = { if (abs(moved) > 48.dp.toPx()) step(if (moved < 0) 1 else -1) }) { change, d -> change.consume(); moved += d }
                    }
                    .pointerInput(Unit) { detectTapGestures { take() } },
            )
        }
        if (leaving) return@BoxWithConstraints
        Round(Glyphs.previous, str(R.string.picker_previous), Modifier.align(Alignment.CenterStart).padding(start = 8.dp)) { step(-1) }
        Round(Glyphs.next, str(R.string.picker_next), Modifier.align(Alignment.CenterEnd).padding(end = 8.dp)) { step(1) }
        Row(
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.displayCutout).widthIn(max = 620.dp).fillMaxWidth().height(78.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Heart(m, piece, "#ffffff")
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Txt(str(Catalog.title(piece)), 18f, weight = 750, color = Color.White, font = Fonts.archivo, lines = 1)
                Txt(
                    if (own) str(if (m.uses(piece)) R.string.in_use else R.string.picker_own) else str(R.string.picker_look),
                    14f, weight = 500, color = Color.White, font = Fonts.archivo, lines = 2, line = 1.15f,
                )
            }
            if (own) { if (!m.uses(piece)) Pill(str(R.string.use)) { take() } } else if (onShop != null) Pill(str(R.string.picker_see)) { onShop(Catalog.packOf(piece)) }
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = str(R.string.close)) { leaving = true }, contentAlignment = Alignment.Center) { Icon(Glyphs.close, color = "#ffffff") }
        }
    }
}

@Composable
private fun Pill(text: String, onClick: () -> Unit) =
    Box(Modifier.heightIn(min = 48.dp).box(Look(bg = "#ffffff", form = round(24f))).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
        Txt(text, 16f, weight = 750, color = DARK.color, font = Fonts.archivo, lines = 1)
    }

@Composable
private fun Round(icon: Svg, label: String, modifier: Modifier, onClick: () -> Unit) =
    Box(modifier.size(56.dp).box(Look(bg = "#ffffff", form = round(28f), sh = "0 3px 10px #0008")).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Icon(icon, size = 28f, color = DARK)
    }
