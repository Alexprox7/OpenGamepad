package org.opengamepad.ui.home

import android.view.HapticFeedbackConstants
import androidx.annotation.StringRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.opengamepad.R
import org.opengamepad.str
import org.opengamepad.ui.look.Disc
import org.opengamepad.ui.look.Fonts
import org.opengamepad.ui.look.FreeSkins
import org.opengamepad.ui.look.Glyphs
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.Svg
import org.opengamepad.ui.look.YoursColours
import org.opengamepad.ui.look.color
import org.opengamepad.ui.look.box
import org.opengamepad.ui.look.look
import org.opengamepad.ui.look.round
import org.opengamepad.ui.look.tokens
import kotlin.math.abs
import kotlin.math.atan2

enum class Way(val label: String) { WIFI("Wi‑Fi"), USB("USB"), BLUETOOTH("Bluetooth") }

/** What the phone can be a controller for, with the connections the app really has. */
enum class Device(@StringRes val title: Int, val icon: Svg, vararg val ways: Way) {
    PC(R.string.device_pc, Glyphs.pc, Way.WIFI, Way.USB, Way.BLUETOOTH),
    SWITCH(R.string.device_switch, Glyphs.switch, Way.WIFI, Way.BLUETOOTH),
    TV(R.string.device_tv, Glyphs.tv, Way.WIFI, Way.BLUETOOTH),
    OTHER(R.string.device_other, Glyphs.other, Way.BLUETOOTH),
}

/** State and actions of the first page, drawn differently by every theme. */
class Play(
    val device: Device,
    val way: Way,
    val title: String,
    val detail: String,
    val live: Boolean,
    val busy: Boolean,
    val onDevice: (Device) -> Unit = {},
    val onWay: (Way) -> Unit = {},
    val onChange: () -> Unit = {},
    val onGo: () -> Unit = {},
) {
    val goText get() = str(if (busy) R.string.go_wait else R.string.go)

    companion object {
        /** For thumbnails and trials of a theme. */
        fun sample() = Play(Device.PC, Way.WIFI, "PC-STUDIO", "192.168.1.24", live = false, busy = false)
    }
}

/** Makes something the choice of a device. */
fun Modifier.device(play: Play, d: Device) = selectable(d == play.device, role = Role.RadioButton) { play.onDevice(d) }

@Composable
fun Ways(play: Play, modifier: Modifier = Modifier, size: Float = 15f, gap: Int = 8, height: Float = 44f) =
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
        play.device.ways.forEach { Chip(it.label, it == play.way, Modifier.weight(1f), size, height) { play.onWay(it) } }
    }

/** Name of the target, its state, the connections and the button. */
@Composable
fun ColumnScope.Now(play: Play, size: Float = 29f, weight: Int = 800, waySize: Float = 15f, gap: Int = 8, spacing: Float = 0f) {
    val t = tokens
    Txt(play.title, size, weight = weight, line = 1.05f, lines = 2, spacing = spacing)
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Txt(play.detail, 15f, Modifier.weight(1f), weight = 600, font = t.noteFont, lines = 2, line = 1.15f)
        Link(str(R.string.change), onClick = play.onChange)
    }
    Ways(play, size = waySize, gap = gap)
    BigButton(play.goText, Modifier.padding(top = 14.dp), enabled = !play.busy, onClick = play.onGo)
}

@Composable
fun Question(size: Float = tokens.titleSize, weight: Int = tokens.titleWeight, modifier: Modifier = Modifier, line: Float = 1.02f, spacing: Float = 0f, color: String = tokens.ink) =
    Txt(str(R.string.where_play), size, modifier, weight = weight, font = tokens.titleFont, line = line, spacing = spacing, color = color.color)

// ---------------------------------------------------------------- Manifesto

@Composable
fun PosterPlay(play: Play) = Column(Modifier.fillMaxSize().padding(start = 23.dp, end = 29.dp)) {
    Question(46f, 900, Modifier.padding(top = 4.dp, bottom = 20.dp), line = .94f, spacing = -.035f)
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Device.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                pair.forEach { d ->
                    val on = d == play.device
                    Column(
                        Modifier.weight(1f).height(98.dp).offset(if (on) 6.dp else 0.dp, if (on) 6.dp else 0.dp).device(play, d)
                            .look(Look(bg = if (on) tokens.on else "#ffffff", sh = if (on) "0 0 0 3px #111" else "0 0 0 3px #111,6px 6px 0 3px #111")),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    ) {
                        Icon(d.icon, size = 28f)
                        Txt(str(d.title), 20f, weight = 850, lines = 1)
                    }
                }
            }
        }
    }
    Spacer(Modifier.weight(1f))
    Now(play, 31f, 900, gap = 12, spacing = -.02f)
    Spacer(Modifier.height(24.dp))
}

// ---------------------------------------------------------------- Tascabile

private val angles = listOf(-72f, -26f, 26f, 72f)

/** Text of the segment display: capital letters and digits, "!" is an empty cell of the font. */
fun segments(text: String, cells: Int = 10) =
    text.uppercase().map { if (it in 'A'..'Z' || it in '0'..'9' || it == '-') it else '!' }.joinToString("").take(cells)

/** Two digit-and-letter layers: every segment, faint, and the lit ones. */
@Composable
fun SegmentText(text: String, size: Float, modifier: Modifier = Modifier) = Box(modifier.semantics { contentDescription = text }) {
    // Longer names get smaller characters, up to sixteen.
    val cells = text.length.coerceIn(10, 16)
    val real = size * 10 / cells
    val shown = segments(text, cells)
    if (shown.any { it != '!' }) {
        Txt("~".repeat(cells), real, Modifier.clearAndSetSemantics {}, weight = 700, color = "#1f271617".color, font = Fonts.segments, line = 1.1f, lines = 1)
        Txt(shown, real, Modifier.clearAndSetSemantics {}, weight = 700, color = "#1f2716".color, font = Fonts.segments, line = 1.1f, lines = 1)
    } else Txt(text, size * .9f, Modifier.clearAndSetSemantics {}, color = "#1f2716".color, line = 1.1f, lines = 1)
}

/** A pocket recorder: display on top, a dial for the device, two rows of keys. */
@Composable
fun PocketPlay(play: Play) = Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
    val dark = "#1f2716".color
    Box(Modifier.fillMaxWidth().height(182.dp).look(Look(bg = "#1a1110", form = round(16f), sh = "inset 0 2px 5px #000,0 1px 0 #ffffff2b")).padding(14.dp)) {
        Column(
            Modifier.fillMaxSize().look(Look(bg = "linear-gradient(170deg,#c2cca4,#a5b186)", form = round(6f), sh = "inset 0 3px 7px #0007")).padding(14.dp, 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Txt(play.way.label, 15f, weight = 600, color = dark)
                Txt(str(if (play.live) R.string.state_live else if (play.busy) R.string.state_busy else R.string.state_ready), 15f, weight = 600, color = dark)
            }
            SegmentText(play.title, 32f)
            Row(Modifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(play.detail, 15f, Modifier.weight(1f), weight = 600, color = dark, lines = 1)
                Link(str(R.string.change), color = dark, onClick = play.onChange)
            }
        }
    }
    Dial(play, Modifier.align(Alignment.CenterHorizontally).weight(1f))
    Ways(play)
    BigButton(play.goText, Modifier.padding(top = 18.dp, bottom = 18.dp), enabled = !play.busy, size = 24f, height = 74f, onClick = play.onGo)
}

/** The dial can be turned with a drag, tapped to go to the next device, or set from its labels. */
@Composable
private fun Dial(play: Play, modifier: Modifier) {
    val view = LocalView.current
    val current by rememberUpdatedState(play)
    var dragged by remember { mutableStateOf<Float?>(null) }
    val angle by animateFloatAsState(dragged ?: angles[play.device.ordinal], if (dragged != null) tween(0) else spring(dampingRatio = .5f, stiffness = 380f), label = "dial")
    fun choose(d: Device) {
        if (d == current.device) return
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        current.onDevice(d)
    }
    Box(modifier.width(354.dp).heightIn(max = 290.dp)) {
        listOf(4 to 112, 70 to 22, 208 to 22, 274 to 112).forEachIndexed { i, (x, y) ->
            val d = Device.entries[i]
            val on = d == play.device
            Box(
                Modifier.offset(x.dp, y.dp).size(76.dp, 44.dp).selectable(on, role = Role.RadioButton) { choose(d) },
                contentAlignment = Alignment.Center,
            ) { Txt(str(d.title), 17f, color = (if (on) "#e3aa2f" else tokens.ink).color, lines = 1) }
        }
        val label = str(R.string.device)
        Box(
            Modifier.offset(97.dp, 78.dp).size(160.dp).semantics { contentDescription = label }
                .look(Look(bg = "repeating-conic-gradient(#1d1412 0 5deg,#3a2a25 5deg 10deg)", form = Disc, sh = "0 16px 20px -6px #000b,0 0 0 7px #241815"))
                .pointerInput(Unit) { detectTapGestures { choose(Device.entries[(current.device.ordinal + 1) % 4]) } }
                .pointerInput(Unit) {
                    var last = 0f
                    fun at(p: androidx.compose.ui.geometry.Offset) = Math.toDegrees(atan2(p.x - size.width / 2.0, size.height / 2.0 - p.y)).toFloat()
                    detectDragGestures(
                        onDragStart = { last = at(it); dragged = angles[current.device.ordinal] },
                        onDragEnd = { dragged = null }, onDragCancel = { dragged = null },
                    ) { change, _ ->
                        val now = at(change.position)
                        val delta = (now - last + 540) % 360 - 180
                        last = now
                        val turned = ((dragged ?: 0f) + delta).coerceIn(-92f, 92f)
                        dragged = turned
                        choose(Device.entries[angles.indices.minBy { abs(angles[it] - turned) }])
                        change.consume()
                    }
                },
        ) {
            Box(Modifier.offset(13.dp, 13.dp).size(134.dp).graphicsLayer { rotationZ = angle }.look(cap))
        }
    }
}

private val cap = Look(
    bg = "linear-gradient(#d2452b,#d2452b) center 9px/8px 38px no-repeat,conic-gradient(from 210deg,#d9cfbc,#f7f0e1,#c9bda7,#f3ebda,#d9cfbc)",
    form = Disc, sh = "inset 0 0 0 1px #0004",
)

// ---------------------------------------------------------------- Classico

/** The plain list, in the colours of the first versions. */
@Composable
fun ClassicPlay(play: Play) = Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
    val t = tokens
    Question(29f, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Device.entries.forEach { d ->
            val on = d == play.device
            Row(
                Modifier.fillMaxWidth().height(72.dp).look(Look(bg = t.card, form = round(t.radius), sh = if (on) "inset 0 0 0 2px ${t.on}" else t.cardShadow))
                    .selectable(on, role = Role.RadioButton) { play.onDevice(d) }.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(d.icon, size = 27f)
                Txt(str(d.title), 18f, Modifier.weight(1f))
                Box(Modifier.size(11.dp).look(Look(bg = if (!on) t.line else if (t.plain == "#000000") "#ff4b3e" else t.on, form = Disc)))
            }
        }
    }
    Spacer(Modifier.weight(1f))
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp).look(t.cardLook).padding(18.dp, 16.dp)) { Now(play, 25f, 650) }
}

// ---------------------------------------------------------------- Su misura

/** Hills in the colours of the phone's wallpaper. */
@Composable
fun YoursPlay(play: Play) = Column(Modifier.fillMaxSize()) {
    val c = remember(FreeSkins.hue) { YoursColours(FreeSkins.hue) }
    val hills = remember(c) {
        Svg("""<circle cx="292" cy="112" r="58" fill="${c.c6}"/><path d="M0 214C70 150 130 160 196 204S330 262 390 176V330H0z" fill="${c.c7}"/><path d="M0 270C90 214 160 232 230 262S340 300 390 252V330H0z" fill="${c.c3}"/>""", 390f, 330f)
    }
    Box(Modifier.fillMaxWidth().height(394.dp)) {
        Canvas(Modifier.fillMaxWidth().height(330.dp)) {
            // The sky reaches the top of the screen, behind the camera.
            drawRect(c.c2.color, androidx.compose.ui.geometry.Offset(-size.width, -400f), androidx.compose.ui.geometry.Size(size.width * 3, size.height + 400f))
        }
        Box(Modifier.fillMaxWidth().height(330.dp).look(hills))
        Question(38f, 700, Modifier.padding(start = 24.dp, end = 120.dp, top = 6.dp), line = 1f, spacing = -.025f)
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 290.dp).fillMaxWidth().height(104.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Device.entries.forEachIndexed { i, d ->
                val on = d == play.device
                val share by animateFloatAsState(if (on) 1.7f else 1f, spring(dampingRatio = .55f, stiffness = 300f), label = "share")
                val soft by animateFloatAsState(if (on) 52f else 14f, tween(300, easing = FastOutSlowInEasing), label = "corner")
                val out = if (on) 52f else 34f
                val form = when (i) { 0 -> round(out, soft, soft, out); 3 -> round(soft, out, out, soft); else -> round(soft, soft, soft, soft) }
                Column(
                    Modifier.weight(share).height(104.dp).box(Look(bg = if (on) c.c4 else c.paper, form = form)).selectable(on, role = Role.RadioButton) { play.onDevice(d) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    Icon(d.icon, size = if (on) 36f else 28f, color = if (on) "#ffffff" else c.c4)
                    Txt(str(d.title), 15f, weight = 650, color = (if (on) "#ffffff" else c.c4).color, lines = 1)
                }
            }
        }
    }
    Column(Modifier.weight(1f).padding(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 18.dp)) {
        Txt(play.title, 36f, weight = 700, line = 1.05f, lines = 2, spacing = -.02f)
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Txt(play.detail, 15f, Modifier.weight(1f), weight = 600, lines = 2, line = 1.15f)
            Link(str(R.string.change), onClick = play.onChange)
        }
        Ways(play, gap = 4, height = 50f)
        BigButton(play.goText, Modifier.padding(top = 16.dp), enabled = !play.busy, onClick = play.onGo)
    }
}
