package org.opengamepad.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.opengamepad.BuildConfig
import org.opengamepad.OpenGamepadApp
import org.opengamepad.R
import org.opengamepad.STORE
import org.opengamepad.net.UPDATE_PAGE
import org.opengamepad.ScreenOrientation
import org.opengamepad.motion.AxisPreset
import org.opengamepad.motion.GyroMode
import org.opengamepad.motion.MotionController
import org.opengamepad.motion.MotionMode
import org.opengamepad.motion.MotionSettings
import org.opengamepad.screen.SaverMode
import org.opengamepad.screen.ShizukuScreen
import org.opengamepad.str
import org.opengamepad.ui.TriggerTravel
import org.opengamepad.ui.PadCanvas
import org.opengamepad.ui.ShakeButtons
import org.opengamepad.ui.play
import org.opengamepad.ui.look.Catalog
import org.opengamepad.ui.look.Glyphs
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.box
import org.opengamepad.ui.look.look
import org.opengamepad.ui.look.shape
import org.opengamepad.ui.look.color
import org.opengamepad.ui.look.tokens
import kotlin.math.roundToInt

internal const val SOURCE = "https://github.com/Alexprox7/OpenGamepad"
private const val PRIVACY = "https://alexprox7.github.io/opengamepad/"
internal const val KOFI = "https://ko-fi.com/alexprox7"
private const val COFFEE = "https://buymeacoffee.com/alex_prox7"

/** Everything about the controller: buttons, layout, rotation, sticks, extras. */
@Composable
fun PadPage(m: HomeModel, host: Host, parts: Parts) = Page(str(R.string.nav_controller)) {
    val o = parts.options
    val spec = Catalog.skin(m.skinId)
    // "Like the phone" is upright on a phone held upright, but the layouts shown are the ones for playing sideways.
    val portrait = o.orientation == ScreenOrientation.PORTRAIT
    Rows(
        Modifier,
        { GoRow(str(R.string.pad_buttons), str(spec.title)) { m.open(Sub.THEMES) } },
        if (spec.variants.isEmpty() || m.skinId == m.themeId) null else ({ ColourRow(str(R.string.pad_colour), spec.variants, m.colour(spec.id)) { m.setColour(spec.id, it) } }),
        { GoRow(str(R.string.edit_layout), str(R.string.edit_layout_note)) { m.edit(portrait) } },
        { GoRow(str(R.string.open_pad), str(R.string.open_pad_note)) { host.openPad() } },
    )
    Heading(str(if (portrait) R.string.layouts_tall else R.string.layouts_wide))
    val ready = listOf("") + PadCanvas.ready.filter { it.portrait == portrait }.map { it.name }
    val mine = m.layouts.filter { it.portrait == portrait }
    val names = ready + mine.map { it.name }
    val active = m.active(portrait).takeIf { it in names } ?: ""
    Chips(names.map { (PadCanvas.readyTitle(it)?.let { id -> str(id) } ?: it) to (it == active) }) { m.activate(portrait, names[it]) }
    mine.firstOrNull { it.name == active }?.let { layout ->
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LineButton(str(R.string.layouts_rename), Modifier.weight(1f)) { m.edit(portrait, rename = true) }
            LineButton(str(R.string.delete), Modifier.weight(1f)) { m.deleteLayout(layout) }
        }
    }
    Heading(str(R.string.rotation))
    val t = tokens
    listOf(
        listOf(Triple(ScreenOrientation.LANDSCAPE, Glyphs.landscape, R.string.rot_wide), Triple(ScreenOrientation.PORTRAIT, Glyphs.portrait, R.string.rot_tall)),
        listOf(Triple(ScreenOrientation.REVERSE, Glyphs.flipped, R.string.rot_flipped), Triple(ScreenOrientation.SYSTEM, Glyphs.follow, R.string.rot_phone)),
    ).forEach { line ->
        Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            line.forEach { (value, icon, title) ->
                val on = o.orientation == value
                val look = if (on) Look(bg = t.on, ink = t.onInk, form = t.cardLook.form) else t.cardLook
                Column(
                    Modifier.weight(1f).box(look).selectable(on, role = Role.RadioButton) { o.onOrientation(value) }.padding(top = 12.dp, bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(icon, size = 34f, color = look.ink)
                    Txt(str(title), 14f, color = look.ink.color)
                }
            }
        }
    }
    Heading(str(R.string.commands))
    Rows(
        Modifier,
        { SwitchRow(str(R.string.ps_buttons), str(R.string.ps_buttons_note), m.shapes) { m.shapes = it } },
        { SwitchRow(str(R.string.opt_wheel), str(R.string.opt_wheel_note), o.faceWheel, o.onFaceWheel) },
        { SwitchRow(str(R.string.pad_floating), str(R.string.opt_floating_note), o.floatingLeft, o.onFloatingLeft) },
        { SwitchRow(str(R.string.pad_floating_right), str(R.string.opt_floating_note), o.floatingRight, o.onFloatingRight) },
        { SwitchRow(str(R.string.opt_gradual), str(R.string.opt_gradual_note), o.gradual, o.onGradual) },
        if (o.gradual) ({ ChoiceRow(str(R.string.opt_travel), TriggerTravel.entries.map { str(it.title) to (it == o.travel) }) { o.onTravel(TriggerTravel.entries[it]) } }) else null,
        if (o.gradual) ({ SwitchRow(str(R.string.opt_trigger_tap), str(R.string.opt_trigger_tap_note), o.triggerTap, o.onTriggerTap) }) else null,
        { SwitchRow(str(R.string.opt_rumble), null, o.rumble, o.onRumble) },
    )
    Heading(str(R.string.extras))
    val motion by parts.motion.settings.collectAsState()
    val amiibo by parts.amiibo.entries.collectAsState()
    val (macros, wheels) = parts.macros()
    Rows(
        Modifier,
        { GoRow(str(R.string.nav_motion), str(when { motion.gyro -> R.string.motion_gyro; motion.steering -> R.string.motion_steer; motion.aim -> R.string.motion_aim; motion.shake -> R.string.motion_shake; else -> R.string.motion_off })) { m.open(Sub.MOTION) } },
        { GoRow(str(R.string.nav_macros), str(R.string.macros_count, macros, wheels)) { host.openMacros() } },
        if (STORE) null else ({ GoRow(str(R.string.nav_amiibo), str(R.string.amiibo_row, amiibo.size)) { m.open(Sub.AMIIBO) } }),
    )
}

@Composable
fun OptionsPage(m: HomeModel, parts: Parts) = Page(str(R.string.nav_options)) {
    val o = parts.options
    val uri = LocalUriHandler.current
    val theme = Catalog.theme(m.themeId)
    m.update?.let { Rows(Modifier.padding(bottom = 14.dp), { GoRow(str(R.string.update_ready, it.version), it.news.ifEmpty { null }) { uri.openUri(UPDATE_PAGE) } }) }
    Rows(
        Modifier,
        { GoRow(str(R.string.themes), str(R.string.themes_row, str(theme.title), str(Catalog.skin(m.skinId).title))) { m.open(Sub.THEMES) } },
        if (theme.variants.isEmpty()) null else ({ ColourRow(str(R.string.colour), theme.variants, m.colour(theme.id)) { m.setColour(theme.id, it) } }),
        { GoRow(str(R.string.app_icon), str(Catalog.icon(m.iconId).title)) { m.open(Sub.ICON) } },
        { GoRow(str(R.string.language), OpenGamepadApp.LANGUAGES.firstOrNull { it.first == o.language }?.second ?: str(R.string.language_phone)) { m.open(Sub.LANGUAGE) } },
        { GoRow(str(R.string.saver), str(if (o.saver == SaverMode.BLACK) R.string.saver_short_black else R.string.saver_short_panel)) { m.open(Sub.SAVER) } },
    )
    Heading(str(R.string.classic_look))
    Rows(
        Modifier,
        { SwitchRow(str(R.string.classic_theme), str(R.string.classic_theme_note), m.themeId == "L") { on -> m.use(org.opengamepad.ui.look.Piece(org.opengamepad.ui.look.Part.THEME, if (on) "L" else "M")) } },
        { SwitchRow(str(R.string.classic_home), str(R.string.classic_home_note), m.oldHome) { m.oldHome = it } },
    )
    Heading(str(R.string.backup_title))
    Rows(
        Modifier,
        { GoRow(str(R.string.backup_save), str(R.string.backup_save_note), onClick = parts.onSaveFile) },
        { GoRow(str(R.string.backup_open), str(R.string.backup_open_note), onClick = parts.onOpenFile) },
    )
    Heading(str(R.string.help))
    var taps by remember { mutableIntStateOf(0) }
    Rows(
        Modifier,
        { GoRow(str(R.string.guide_again), str(R.string.guide_again_note)) { m.guide = 0 } },
        { SwitchRow(str(R.string.show_nub), str(R.string.show_nub_note), m.showNub) { m.showNub = it } },
        { GoRow(str(R.string.source), str(R.string.source_note)) { uri.openUri(SOURCE) } },
        { GoRow(str(R.string.privacy)) { uri.openUri(PRIVACY + "#" + str(R.string.language_tag)) } },
        { SwitchRow(str(R.string.update_check), str(R.string.update_check_note), m.checkUpdates) { on -> m.checkUpdates = on; if (!on) m.update = null } },
        { GoRow(str(R.string.version), value = BuildConfig.VERSION_NAME) { if (++taps % 5 == 0) m.choir = true } },
    )
    if (!STORE) {
        Heading(str(R.string.support))
        Rows(
            Modifier,
            { GoRow("Ko‑fi", str(R.string.support_free)) { uri.openUri(KOFI) } },
            { GoRow("Buy Me a Coffee", str(R.string.support_free)) { uri.openUri(COFFEE) } },
        )
        Note(str(R.string.support_note))
    }
    Note(str(R.string.about_note))
    if (m.showNub) {
        var hits by remember { mutableIntStateOf(0) }
        val view = androidx.compose.ui.platform.LocalView.current
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        Row(
            Modifier.padding(top = 12.dp).fillMaxWidth().clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {
                // Two soft beats. Here the vibration is the point, not a touch feedback.
                view.context.getSystemService(android.os.Vibrator::class.java)?.play(android.os.VibrationEffect.createWaveform(longArrayOf(0, 16, 70, 28), intArrayOf(0, 90, 0, 170), -1))
                // Up and down the five notes of the choir.
                sing(scope, 4 - kotlin.math.abs(4 - hits % 8))
                hits++
            },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Nub(if (m.link.live || hits > 0) Mood.OK else Mood.SLEEPS, Modifier.width(92.dp), follows = true, hits = hits)
            Txt(str(if (m.link.live || hits > 0) R.string.nub_awake else R.string.nub_asleep), 16f)
        }
    }
}

@Composable
private fun Amount(label: String, value: String, current: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) = Column(Modifier.padding(top = 8.dp)) {
    Row {
        Txt(label, 15.5f, Modifier.weight(1f))
        Txt(value, 15.5f, weight = 800)
    }
    Slider(current.coerceIn(range), onChange, Modifier.semantics { contentDescription = label }, valueRange = range)
}

/** Sensor, steering, shake and the server for emulators, each with its own settings under it. */
@Composable
fun MotionPage(m: HomeModel, motion: MotionController) = Page(str(R.string.nav_motion), m::back) {
    val s by motion.settings.collectAsState()
    val steer by motion.steer.collectAsState()
    val dsu by motion.dsu.status.collectAsState()
    val set = motion::update
    if (!motion.hasTilt) { Note(str(R.string.no_sensors)); return@Page }
    if (!motion.hasGyro) Note(str(R.string.no_gyro))
    // Off, one of the three ways, and only the settings of the chosen one.
    val modes = listOf(MotionMode.OFF to R.string.motion_off, MotionMode.STEER to R.string.fn_steer) +
        if (motion.hasGyro) listOf(MotionMode.AIM to R.string.fn_aim, MotionMode.SENSOR to R.string.fn_sensor) else emptyList()
    Heading(str(R.string.motion_mode))
    Chips(modes.map { (mode, name) -> str(name) to (s.mode == mode) }) { i -> set { it.with(modes[i].first) } }
    when (s.mode) {
        MotionMode.OFF -> {}
        MotionMode.STEER -> {
            Note(str(R.string.opt_steer_note))
            SteerMark(steer ?: 0f)
            Amount(str(R.string.max_angle), "${s.maxAngle.roundToInt()}°", s.maxAngle, 10f..90f) { v -> set { it.copy(maxAngle = v.roundToInt().toFloat()) } }
            Amount(str(R.string.dead_zone), "${s.deadZone.roundToInt()}°", s.deadZone, 0f..15f) { v -> set { it.copy(deadZone = v.roundToInt().toFloat()) } }
            val curve = str(when { s.curve < 0.9f -> R.string.curve_fast; s.curve > 1.1f -> R.string.curve_precise; else -> R.string.curve_linear })
            Amount(str(R.string.curve), curve, s.curve, 0.5f..2.5f) { v -> set { it.copy(curve = (v * 10).roundToInt() / 10f) } }
            Rows(Modifier.padding(top = 6.dp), { SwitchRow(str(R.string.pitch), null, s.pitchY) { on -> set { it.copy(pitchY = on) } } }, { GoRow(str(R.string.center), str(R.string.center_note_short)) { motion.recenter() } })
        }
        MotionMode.AIM -> {
            Note(str(R.string.opt_aim_note))
            Rows(Modifier, { SwitchRow(str(R.string.aim_held), str(R.string.aim_held_note), s.aimHeld) { on -> set { it.copy(aimHeld = on) } } })
            Amount(str(R.string.sensitivity), "×%.2f".format(s.aimSpeed), s.aimSpeed, .25f..4f) { v -> set { it.copy(aimSpeed = (v * 4).roundToInt() / 4f) } }
            Amount(str(R.string.aim_dead), "${(s.aimDeadZone * 100).roundToInt()}%", s.aimDeadZone, 0f..(.4f)) { v -> set { it.copy(aimDeadZone = (v * 50).roundToInt() / 50f) } }
            Note(str(R.string.aim_dead_note))
        }
        MotionMode.SENSOR -> {
            Note(str(R.string.opt_sensor_note))
            Heading(str(R.string.how_much_motion))
            Chips(listOf(str(R.string.shake_only) to (s.gyroMode == GyroMode.SHAKE), str(R.string.full) to (s.gyroMode == GyroMode.FULL))) { i -> set { it.copy(gyroMode = if (i == 0) GyroMode.SHAKE else GyroMode.FULL) } }
            Note(str(if (s.gyroMode == GyroMode.SHAKE) R.string.shake_note else R.string.full_note))
            if (s.gyroMode == GyroMode.SHAKE) Amount(str(R.string.shake_strength), "×%.1f".format(s.shakeGain), s.shakeGain, 1f..5f) { v -> set { it.copy(shakeGain = (v * 2).roundToInt() / 2f) } }
            // The axes by game are for the console alone.
            if (m.device == Device.SWITCH) {
                Heading(str(R.string.axes))
                Chips(listOf("Kart" to (s.axes == AxisPreset.KART), str(R.string.axes_throw) to (s.axes == AxisPreset.CAPPY))) { i -> set { it.copy(axes = if (i == 0) AxisPreset.KART else AxisPreset.CAPPY) } }
                if (s.axes == AxisPreset.KART) Amount(str(R.string.steer_sens), str(R.string.steer_sens_value, s.kartGain, (90 / s.kartGain).roundToInt()), s.kartGain, 1f..4f) { v -> set { it.copy(kartGain = (v * 4).roundToInt() / 4f) } }
                Note(str(R.string.center_where))
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Rows(Modifier.padding(top = 10.dp), { SwitchRow(str(R.string.shake_toggle), str(R.string.shake_toggle_note), s.shake) { on -> set { it.copy(shake = on) } } })
    if (s.shake) {
        Heading(str(R.string.shake_button))
        Chips(ShakeButtons.map { (label, mask) -> label to (s.shakeButton == mask) }) { i -> set { it.copy(shakeButton = ShakeButtons[i].second) } }
        Amount(str(R.string.sensitivity), "${(s.shakeSensitivity * 100).roundToInt()}%", s.shakeSensitivity, 0f..1f) { v -> set { it.copy(shakeSensitivity = (v * 20).roundToInt() / 20f) } }
    }
    if (motion.hasGyro) {
        Rows(Modifier.padding(top = 10.dp), { SwitchRow(str(R.string.opt_dsu), str(R.string.opt_dsu_note), s.dsu) { on -> set { it.copy(dsu = on) } } })
        if (s.dsu) {
            Note(str(R.string.dsu_where, motion.localAddresses().joinToString(" ").ifEmpty { str(R.string.no_network) }, MotionSettings.DSU_PORT))
            if (dsu.isNotEmpty()) Note(dsu)
        }
    }
}

/** Live steering: the mark moves to the side being steered. */
@Composable
private fun SteerMark(value: Float) {
    val t = tokens
    Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(14.dp).look(object : org.opengamepad.ui.look.Art {
        override fun draw(pen: org.opengamepad.ui.look.Pen, w: Float, h: Float) {
            Look(sh = "inset 0 0 0 2px ${t.off}", form = org.opengamepad.ui.look.round(7f)).draw(pen, w, h)
            pen.art(Look(bg = t.on, form = org.opengamepad.ui.look.round(7f)), (w - 22) / 2 * (1 + value.coerceIn(-1f, 1f)), 0f, 22f, h)
        }
    }))
}

@Composable
fun AmiiboPage(m: HomeModel, parts: Parts) = Page(str(R.string.nav_amiibo), m::back) {
    val entries by parts.amiibo.entries.collectAsState()
    var open by remember { mutableStateOf(false) }
    Rows(Modifier, { GoRow(if (entries.isEmpty()) str(R.string.amiibo_none) else str(R.string.amiibo_count, entries.size), if (entries.isEmpty()) null else str(R.string.amiibo_manage), onClick = if (entries.isEmpty()) null else ({ open = !open })) })
    Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LineButton(str(R.string.amiibo_import_files), Modifier.weight(1f), onClick = parts.onImportFiles)
        LineButton(str(R.string.amiibo_import_folder), Modifier.weight(1f), onClick = parts.onImportFolder)
    }
    if (open) entries.groupBy { it.group }.forEach { (group, list) ->
        if (group.isNotEmpty()) Heading(group)
        Rows(Modifier.padding(bottom = 8.dp), *list.map { e ->
            @Composable { DeleteRow(e.name, e.identity.idHex) { parts.onDeleteAmiibo(e) } }
        }.toTypedArray())
    }
    Note(str(R.string.amiibo_page_note))
}

@Composable
private fun DeleteRow(title: String, note: String, onDelete: () -> Unit) = Row(Modifier.heightIn(min = 54.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
        Txt(title, 15.5f)
        Txt(note, 13f, weight = 500, font = tokens.noteFont)
    }
    IconButton(Glyphs.close, str(R.string.delete_named, title), onDelete)
}

@Composable
fun IconButton(icon: org.opengamepad.ui.look.Svg, label: String, onClick: () -> Unit) = Box(
    Modifier.width(44.dp).height(48.dp).clip(shape(12f)).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
) { Icon(icon, size = 21f) }

@Composable
fun SaverPage(m: HomeModel, host: Host, o: Options) = Page(str(R.string.saver), m::back) {
    val panel = o.saver == SaverMode.PANEL_OFF
    Chips(listOf(str(R.string.saver_short_black) to !panel, str(R.string.saver_short_panel) to panel)) { o.onSaver(if (it == 0) SaverMode.BLACK else SaverMode.PANEL_OFF) }
    Note(str(if (panel) R.string.saver_panel_note else R.string.saver_black_note))
    if (panel) Rows(Modifier, { ShizukuRow(m, host) })
    Note(str(R.string.saver_keys))
    if (panel) Note(str(R.string.saver_safe))
}

/** State of Shizuku, with the way to grant the permission. */
@Composable
fun ShizukuRow(m: HomeModel, host: Host) = when (m.shizuku) {
    ShizukuScreen.Availability.READY -> GoRow("Shizuku", str(R.string.shizuku_ready), value = str(R.string.yes), onClick = null)
    ShizukuScreen.Availability.NO_PERMISSION -> GoRow("Shizuku", str(R.string.shizuku_perm), value = str(R.string.grant)) { host.grantShizuku() }
    ShizukuScreen.Availability.NOT_RUNNING -> GoRow("Shizuku", str(R.string.shizuku_down), value = str(R.string.no), onClick = null)
}

@Composable
fun LanguagePage(m: HomeModel, o: Options) = Page(str(R.string.language), m::back) {
    val all = listOf("" to str(R.string.language_phone)) + OpenGamepadApp.LANGUAGES
    Chips(all.map { it.second to (it.first == o.language) }) { o.onLanguage(all[it].first) }
}
