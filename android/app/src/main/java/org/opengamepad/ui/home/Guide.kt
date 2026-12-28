package org.opengamepad.ui.home

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.opengamepad.R
import org.opengamepad.str
import org.opengamepad.ui.look.Disc
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.color
import org.opengamepad.ui.look.box
import org.opengamepad.ui.look.look
import org.opengamepad.ui.look.round
import org.opengamepad.ui.look.tokens
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** How to prepare a connection: one line to choose it, then what to do in order. */
private class How(val note: Int, vararg val steps: Int)

private fun how(d: Device, w: Way) = when (d) {
    Device.PC -> when (w) {
        Way.WIFI -> How(R.string.how_pc_wifi, R.string.how_pc_wifi_1, R.string.how_pc_wifi_2, R.string.how_pc_wifi_3)
        Way.USB -> How(R.string.how_pc_usb, R.string.how_pc_usb_1, R.string.how_pc_usb_2, R.string.how_pc_usb_3)
        Way.BLUETOOTH -> How(R.string.how_pc_bt, R.string.how_pc_bt_1, R.string.how_bt_visible, R.string.how_pc_bt_3)
    }
    Device.SWITCH -> if (w == Way.WIFI) How(R.string.how_switch_wifi, R.string.how_switch_wifi_1, R.string.how_switch_wifi_2, R.string.how_switch_wifi_3)
        else How(R.string.how_switch_bt, R.string.how_switch_bt_1, R.string.how_switch_bt_2, R.string.how_switch_bt_3)
    Device.TV -> if (w == Way.WIFI) How(R.string.how_tv_wifi, R.string.how_tv_wifi_1, R.string.how_tv_wifi_2, R.string.how_tv_wifi_3)
        else How(R.string.how_tv_bt, R.string.how_bt_visible, R.string.how_tv_bt_2)
    Device.OTHER -> How(R.string.bt_nothing, R.string.how_other_1, R.string.how_other_2, R.string.bt_nothing)
}

/** The first start: device, connection, what to prepare, a try. It can be left at any time. */
@Composable
fun Guide(m: HomeModel, step: Int) {
    val t = tokens
    var chosen by remember { mutableStateOf<Way?>(null) }
    LaunchedEffect(step) { if (step < 2) chosen = null else if (m.device.ways.size == 1) chosen = m.device.ways[0] }
    // Connected from the guide: on to the last step.
    LaunchedEffect(m.link.live, step) { if (step == 2 && m.link.live) { m.sheet = false; m.guide = 3 } }
    // Every step forward has its notes, unless the phone is silenced.
    val scope = rememberCoroutineScope()
    val audio = LocalContext.current.getSystemService(AudioManager::class.java)
    val stage = when { step == 3 -> 5; step < 2 -> step; m.sheet -> 4; chosen != null -> 3; else -> 2 }
    var heard by remember { mutableIntStateOf(stage) }
    LaunchedEffect(stage) {
        if (stage > heard && audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) play(scope, chime(stage))
        heard = stage
    }
    Box(Modifier.fillMaxSize().look(Look(bg = t.sheet)).pointerInput(Unit) { detectTapGestures { } }.windowInsetsPadding(WindowInsets.displayCutout), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.width(390.dp).fillMaxHeight().padding(horizontal = 24.dp, vertical = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Txt(if (step in 1..3) str(R.string.guide_step, step) else "", 15.5f, Modifier.weight(1f))
                Link(str(if (step == 3) R.string.close else R.string.skip), onClick = m::endGuide)
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                @Composable fun nub(mood: Mood, size: Int = 150, follows: Boolean = false, hits: Int = 0) { if (m.showNub) Nub(mood, Modifier.width(size.dp), follows, hits = hits) }
                @Composable fun title(text: String) = Txt(text, 34f, Modifier.semantics { heading() }, weight = 850, line = 1.05f, align = TextAlign.Center)
                when {
                    step == 0 -> {
                        nub(Mood.HAPPY, 220)
                        title(str(if (m.showNub) R.string.guide_hello else R.string.guide_welcome))
                        Txt(str(R.string.guide_intro), 18f, Modifier.width(290.dp), weight = 500, font = t.noteFont, align = TextAlign.Center)
                        BigButton(str(R.string.guide_start), Modifier.padding(top = 8.dp)) { m.guide = 1 }
                    }
                    step == 1 -> {
                        nub(Mood.OK, follows = true, hits = stage)
                        title(str(R.string.guide_where))
                        Device.entries.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { d ->
                                    Column(
                                        Modifier.weight(1f).heightIn(min = 92.dp).box(t.cardLook).clickable(role = Role.Button) { m.choose(d); m.guide = 2 },
                                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                                    ) {
                                        Icon(d.icon, size = 32f)
                                        Txt(str(d.title), 18f, weight = 800)
                                    }
                                }
                            }
                        }
                    }
                    step == 2 && chosen == null -> {
                        nub(Mood.OK, follows = true, hits = stage)
                        title(str(R.string.guide_how))
                        m.device.ways.forEach { w ->
                            Column(Modifier.fillMaxWidth().heightIn(min = 72.dp).box(t.cardLook).clickable(role = Role.Button) { chosen = w; m.choose(m.device, w) }.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.Center) {
                                Txt(w.label, 19f, weight = 800)
                                Txt(str(how(m.device, w).note), 14.5f, weight = 500, font = t.noteFont)
                            }
                        }
                    }
                    step == 2 -> {
                        nub(if (m.busy) Mood.OK else Mood.HAPPY, hits = stage)
                        title(str(if (chosen == Way.USB) R.string.sheet_cable else R.string.sheet_title, str(m.device.title), chosen!!.label))
                        Steps(how(m.device, chosen!!).steps.toList(), 17f)
                        if (m.device == Device.PC && chosen != Way.BLUETOOTH) GetCompanion()
                        if (m.device.ways.size > 1) Link(str(R.string.guide_other_way)) { chosen = null }
                        BigButton(str(if (m.busy) R.string.stop_connecting else R.string.connect)) { if (m.busy) m.stop() else { m.problem = null; m.sheet = true } }
                    }
                    else -> {
                        var hits by remember { mutableIntStateOf(0) }
                        nub(if (hits == 0) Mood.HAPPY else Mood.OK, 220, hits = hits + 1)
                        title(str(R.string.guide_done))
                        Txt(str(R.string.guide_try), 18f, weight = 500, font = t.noteFont, align = TextAlign.Center)
                        Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            listOf("Y", "X", "B", "A").forEach { key ->
                                val source = remember { MutableInteractionSource() }
                                val down by source.collectIsPressedAsState()
                                Box(
                                    Modifier.size(70.dp).clickable(source, null, role = Role.Button) { hits++ }.look(Look(bg = if (down) t.on else t.card, form = Disc, sh = t.cardShadow)),
                                    contentAlignment = Alignment.Center,
                                ) { Txt(key, 24f, weight = 800, color = (if (down) t.onInk else t.ink).color) }
                            }
                        }
                        BigButton(str(R.string.go)) { m.endGuide(); m.play() }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Il coro di Nub

private val notes = listOf(261.6, 293.7, 329.6, 392.0, 440.0)
private val coats = listOf("#ff7a3d", "#ffc62b", "#5fd08a", "#6fa8ff", "#f58ac0")

/** A note of [hz], starting [at] seconds in and dying away at the speed of [fade]. */
internal class Voice(val hz: Double, val at: Double = 0.0, val fade: Double = 7.5)

/**
 * What the guide plays when a step is reached. The top notes climb E, G, A, B: the B, on the chord that
 * asks to go home, waits until the phone is connected, and the high C answers it.
 */
internal fun chime(step: Int): List<Voice> = when (step) {
    1 -> listOf(Voice(261.63), Voice(329.63, .12))
    2 -> listOf(Voice(329.63), Voice(392.0, .12))
    3 -> listOf(Voice(349.23), Voice(440.0, .12))
    4 -> listOf(Voice(392.0), Voice(493.88, .12))
    5 -> listOf(Voice(261.63), Voice(329.63, .11), Voice(392.0, .22), Voice(523.25, .36, 2.6))
    else -> emptyList()
}

private const val RATE = 44100

/** The notes with two soft overtones each. */
internal fun samples(voices: List<Voice>): ShortArray {
    val mix = DoubleArray(voices.maxOf { ((it.at + 4.65 / it.fade) * RATE).toInt() })
    for (v in voices) {
        var phase = 0.0
        for (i in (v.at * RATE).toInt() until mix.size) {
            val s = i / RATE.toDouble() - v.at
            phase += 2 * PI * v.hz * (.96 + .04 * min(1.0, s / .05)) / RATE
            val level = if (s < .03) s.coerceAtLeast(0.0) / .03 else Math.exp(-(s - .03) * v.fade)
            mix[i] += (sin(phase) + .3 * sin(2 * phase) + .15 * sin(3 * phase)) * level * 5200
        }
    }
    return ShortArray(mix.size) { mix[it].toInt().toShort() }
}

/** The five notes of the choir sound well in any order. */
internal fun sing(scope: CoroutineScope, note: Int) = play(scope, listOf(Voice(notes[note])))

internal fun play(scope: CoroutineScope, voices: List<Voice>) = scope.launch(Dispatchers.Default) {
    val pcm = samples(voices)
    runCatching {
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size * 2).build()
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            delay(pcm.size * 1000L / RATE + 80)
        } finally { track.release() }
    }
}

/** Five Nubs, one note each. What is played can be heard again. */
@Composable
fun Choir(onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val hits = remember { mutableStateListOf(0, 0, 0, 0, 0) }
    val song = remember { mutableStateListOf<Pair<Int, Long>>() }
    var replay by remember { mutableStateOf<Job?>(null) }
    fun voice(i: Int) { hits[i]++; sing(scope, i) }
    Box(
        Modifier.fillMaxSize().look(Look(bg = "radial-gradient(circle at 50% 50%,#3a4ea0,#16204a 72%)")).pointerInput(Unit) { detectTapGestures { } }.windowInsetsPadding(WindowInsets.displayCutout),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.width(390.dp).fillMaxHeight().padding(horizontal = 22.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Link(str(R.string.close), Modifier.align(Alignment.End), Color.White, onClick = onClose)
            Txt(str(R.string.choir), 34f, Modifier.padding(top = 20.dp, bottom = 6.dp).semantics { heading() }, weight = 850, color = Color.White, line = 1.05f, align = TextAlign.Center)
            Txt(str(R.string.choir_note), 17f, weight = 500, color = Color.White, align = TextAlign.Center)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                listOf(0..2, 3..4).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        line.forEach { i ->
                            val name = str(R.string.choir_voice, i + 1)
                            Box(Modifier.width(112.dp).semantics { contentDescription = name }.pointerInput(Unit) {
                                detectTapGestures(onPress = {
                                    replay?.cancel()
                                    if (song.size == 24) song.removeAt(0)
                                    song += i to System.currentTimeMillis()
                                    view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                                    voice(i)
                                })
                            }) { Nub(Mood.OK, Modifier.fillMaxWidth(), hits = hits[i], cap = coats[i], stem = "#8d9ad0", base = "#0c1330", seat = "#070b1e") }
                        }
                    }
                }
            }
            Box(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(song.isNotEmpty(), role = Role.Button) {
                    replay?.cancel()
                    replay = scope.launch {
                        song.toList().zipWithNext { a, b -> a.first to min(700L, b.second - a.second) }.forEach { (i, wait) -> voice(i); delay(wait) }
                        voice(song.last().first)
                    }
                }.look(Look(bg = if (song.isEmpty()) "#56617a" else "#ffc62b", form = round(30f))),
                contentAlignment = Alignment.Center,
            ) { Txt(str(R.string.choir_again), 20f, weight = 800, color = (if (song.isEmpty()) "#ffffff" else "#16204a").color) }
        }
    }
}
