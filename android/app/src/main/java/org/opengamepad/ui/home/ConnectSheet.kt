package org.opengamepad.ui.home

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.opengamepad.R
import org.opengamepad.str
import org.opengamepad.ui.look.Glyphs
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.color
import org.opengamepad.ui.look.box
import org.opengamepad.ui.look.look
import org.opengamepad.ui.look.round
import org.opengamepad.ui.look.shape
import org.opengamepad.ui.look.tokens

/** What the chosen connection needs: an address, a paired device, a cable. */
@Composable
fun BoxScope.ConnectSheet(m: HomeModel, host: Host) {
    val t = tokens
    var shown by remember { mutableStateOf(false) }
    val rise by animateFloatAsState(if (shown) 0f else 60f, spring(dampingRatio = .85f, stiffness = 500f), label = "sheet")
    LaunchedEffect(Unit) { shown = true }
    val close = str(R.string.close)
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(remember { MutableInteractionSource() }, null, onClickLabel = close) { m.sheet = false })
    Column(
        Modifier.align(Alignment.BottomCenter).imePadding().padding(top = 60.dp).width(390.dp).graphicsLayer { translationY = rise * density }
            .look(Look(bg = t.sheet, form = round(26f, 26f, 0f, 0f))).pointerInput(Unit) { detectTapGestures { } }
            .verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 22.dp),
    ) {
        val device = str(m.device.title)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(str(if (m.way == Way.USB) R.string.sheet_cable else R.string.sheet_title, device, m.way.label), 25f, Modifier.weight(1f).semantics { heading() }, weight = 800, line = 1.1f)
            IconButton(Glyphs.close, close) { m.sheet = false }
        }
        var tvName by remember { mutableStateOf("") }
        var remember by remember { mutableStateOf(true) }
        val busy = m.busy
        val go = { m.connect(if (remember) tvName else null) }
        when {
            m.way == Way.USB -> {
                Note(str(R.string.usb_page))
                UsbHelp()
                PadKind(m)
                GetCompanion()
            }
            m.way == Way.BLUETOOTH -> BluetoothPart(m, host)
            m.device == Device.TV -> TvPart(m, tvName, { tvName = it }, remember, { remember = it }, go)
            else -> NetworkPart(m, host, go)
        }
        when {
            // A pending connection can be stopped: a TV may wait a long time for its prompt.
            busy || m.live -> BigButton(str(if (busy) R.string.stop_connecting else R.string.adb_disconnect), Modifier.padding(top = 14.dp)) { host.disconnect() }
            else -> BigButton(str(R.string.connect), Modifier.padding(top = 14.dp), onClick = go)
        }
    }
}

/** A target that can be picked; [end] holds its own small actions. */
@Composable
private fun TargetRow(title: String, note: String, on: Boolean, onPick: () -> Unit, end: @Composable () -> Unit = {}) {
    val t = tokens
    Row(Modifier.fillMaxWidth().box(Look(bg = t.card, form = org.opengamepad.ui.look.round(t.radius))), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(1f).heightIn(min = 52.dp).selectable(on, role = Role.RadioButton, onClick = onPick).look(if (on) Look(bg = t.on) else Look()).padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            val ink = (if (on) t.onInk else t.ink).color
            Txt(title, 16f, color = ink, lines = 1)
            Txt(note, 13.5f, weight = 500, color = ink, font = t.noteFont, lines = 1)
        }
        end()
    }
}

@Composable
private fun NetworkPart(m: HomeModel, host: Host, go: () -> Unit) {
    val at = m.place()
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LineButton(str(if (m.searching) R.string.searching else R.string.search_network), Modifier.weight(1f), enabled = !m.searching, onClick = host::search)
        if (m.device == Device.PC) LineButton(str(R.string.qr_code), Modifier.weight(1f), onClick = host::scan)
    }
    m.found?.let { list ->
        if (list.isEmpty()) {
            Problem(str(R.string.none_found))
            // Most of the time the PC has nothing to answer with.
            if (m.device == Device.PC) GetCompanion()
        }
        else Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            list.forEach { h ->
                val address = "${h.host}:${h.port}"
                TargetRow(h.name, h.host, at?.address == address, { m.setPlace(h.name, address) })
            }
        }
    }
    Field(str(R.string.type_address), at?.address.orEmpty(), { text -> m.setPlace(m.found?.firstOrNull { "${it.host}:${it.port}" == text }?.name.orEmpty(), text.trim()) }, onDone = go)
    m.problem?.let { Problem(it) }
    if (m.device == Device.PC) PadKind(m)
    Note(str(if (m.device == Device.PC) R.string.pc_wifi_note else R.string.switch_wifi_note))
    if (m.device == Device.PC && m.found?.isEmpty() != true) GetCompanion()
}

/** What the companion shows to the games. */
@Composable
private fun PadKind(m: HomeModel) {
    Rows(Modifier.padding(top = 8.dp), { ChoiceRow(str(R.string.pad_kind), listOf("Xbox" to !m.asPlayStation, "PlayStation" to m.asPlayStation)) { m.asPlayStation = it == 1 } })
    if (m.asPlayStation) Note(str(R.string.pad_kind_note))
}

/** How to turn on USB debugging, with the page of the settings where it is done. */
@Composable
private fun UsbHelp() {
    val context = LocalContext.current
    fun debugging(name: String) = Settings.Global.getInt(context.contentResolver, name, 0) == 1
    var open by remember { mutableStateOf(!debugging(Settings.Global.ADB_ENABLED)) }
    Fold(str(R.string.usb_first), open) { open = !open }
    if (open) {
        Steps(listOf(R.string.usb_step1, R.string.usb_step2, R.string.usb_step3), 15f)
        LineButton(str(R.string.usb_settings), Modifier.padding(vertical = 10.dp).fillMaxWidth()) {
            val developer = debugging(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)
            runCatching { context.startActivity(Intent(if (developer) Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS else Settings.ACTION_DEVICE_INFO_SETTINGS)) }
        }
    }
}

/** Line that shows or hides what is under it. */
@Composable
private fun Fold(title: String, open: Boolean, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Txt(title, 15.5f, Modifier.weight(1f), weight = 750)
        Icon(if (open) Glyphs.down else Glyphs.next, size = 20f)
    }

private const val COMPANION = "alexprox7.github.io/opengamepad/pc"

/** Where to get the companion. It is needed on the PC, so the address can be typed there or sent. */
@Composable
internal fun GetCompanion() {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Txt(str(R.string.get_companion), 17f, weight = 800)
        Txt(str(R.string.get_companion_note), 14.5f, weight = 500, font = tokens.noteFont)
        Txt(COMPANION, 15.5f, weight = 800)
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LineButton(str(R.string.send_link), Modifier.weight(1f)) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "https://$COMPANION")
                context.startActivity(Intent.createChooser(send, null))
            }
            LineButton(str(R.string.open_here), Modifier.weight(1f)) { runCatching { uri.openUri("https://$COMPANION") } }
        }
    }
}

@Composable
private fun TvPart(m: HomeModel, name: String, onName: (String) -> Unit, remember: Boolean, onRemember: (Boolean) -> Unit, go: () -> Unit) {
    val at = m.place()
    val known = m.tvs.any { it.first == at?.address }
    Field(str(R.string.adb_tv_ip), at?.address.orEmpty(), { text -> m.setPlace(m.tvs.firstOrNull { it.first == text.trim() }?.second.orEmpty(), text.trim()) }, onDone = go)
    m.problem?.let { Problem(it) }
    var renaming by remember { mutableStateOf<String?>(null) }
    if (m.tvs.isNotEmpty()) Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        m.tvs.forEach { (address, title) ->
            if (renaming == address) {
                var new by remember { mutableStateOf(title) }
                val save = { if (new.isNotBlank()) m.renameTv(address, new.trim()); renaming = null }
                Field(str(R.string.tv_name), new, { new = it }, max = 24, onDone = save)
                LineButton(str(R.string.save), Modifier.fillMaxWidth(), onClick = save)
            } else TargetRow(title, address, at?.address == address, { m.setPlace(title, address) }) {
                IconButton(Glyphs.pen, str(R.string.rename_named, title)) { renaming = address }
                IconButton(Glyphs.close, str(R.string.forget_named, title)) { m.tvs = m.tvs.filter { it.first != address } }
            }
        }
    }
    if (!known) {
        Rows(Modifier.padding(top = 10.dp), { SwitchRow(str(R.string.remember_tv), str(R.string.remember_tv_note), remember, onRemember) })
        if (remember) Field(str(R.string.name_tv), name, onName, max = 24, onDone = go)
    }
    var help by remember { mutableStateOf(m.tvs.isEmpty()) }
    Fold(str(R.string.first_time), help) { help = !help }
    if (help) Steps(listOf(R.string.tv_step1, R.string.tv_step2, R.string.tv_step3), 15f)
}

@Composable
private fun BluetoothPart(m: HomeModel, host: Host) {
    val at = m.place()
    if (m.device == Device.SWITCH) {
        Note(str(R.string.switch_bt_note))
        Rows(Modifier, { ShizukuRow(m, host) })
        if (m.phoneFits == false) Problem(str(R.string.phone_unfit))
    }
    m.problem?.let { Problem(it) }
    if (m.link.bluetoothNote.isNotEmpty()) Note(m.link.bluetoothNote)
    if (!m.link.bluetoothOn) LineButton(str(R.string.bt_enable), Modifier.padding(top = 8.dp).fillMaxWidth()) { host.bluetooth(true, m.device) }
    else {
        Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            m.paired.forEach { (address, name) -> TargetRow(name, str(R.string.already_paired), at?.address == address, { m.setPlace(name, address) }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LineButton(str(R.string.pair_new), Modifier.weight(1f), onClick = host::makeVisible)
            LineButton(str(R.string.bt_disable), Modifier.weight(1f)) { host.bluetooth(false, m.device) }
        }
    }
    Note(str(when (m.device) { Device.SWITCH -> R.string.switch_bt_help; Device.TV -> R.string.tv_bt_note; else -> R.string.bt_nothing }))
    if (m.device == Device.PC) Rows(Modifier.padding(top = 6.dp), { SwitchRow(str(R.string.linux_pc), str(R.string.linux_pc_note), m.linuxPc) { m.linuxPc = it } })
    // A host keeps the keys it learnt at the first pairing: buttons read as letters are typed for real.
    if (m.device != Device.SWITCH) Note(str(R.string.bt_repair))
}

/** Numbered steps: these really are done in order. */
@Composable
fun Steps(steps: List<Int>, size: Float) = Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy((size * .6f).dp)) {
    steps.forEachIndexed { i, id ->
        Row {
            Txt("${i + 1}.", size, Modifier.width((size * 1.6f).dp), weight = 800)
            Txt(str(id), size, Modifier.weight(1f), weight = 550, font = tokens.noteFont, line = 1.35f)
        }
    }
}
