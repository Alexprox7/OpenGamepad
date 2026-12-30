package org.opengamepad.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.opengamepad.R
import org.opengamepad.amiibo.AmiiboLibrary
import org.opengamepad.motion.MotionController
import org.opengamepad.str
import org.opengamepad.ui.BarChip
import org.opengamepad.ui.look.Catalog
import org.opengamepad.ui.look.Fonts
import org.opengamepad.ui.look.Glyphs
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.Part
import org.opengamepad.ui.look.Piece
import org.opengamepad.ui.look.color
import org.opengamepad.ui.look.box
import org.opengamepad.ui.look.look
import org.opengamepad.ui.look.round
import org.opengamepad.ui.look.shape
import org.opengamepad.ui.look.tokens

/** The parts of the app the pages work on directly. */
class Parts(
    val motion: MotionController,
    val amiibo: AmiiboLibrary,
    val onImportFiles: () -> Unit,
    val onImportFolder: () -> Unit,
    val onDeleteAmiibo: (AmiiboLibrary.Entry) -> Unit,
    val macros: () -> Pair<Int, Int>,
    val onSaveFile: () -> Unit,
    val onOpenFile: () -> Unit,
    val options: Options,
)

/** Options kept by the activity because they act on it at once. */
class Options(
    val orientation: org.opengamepad.ScreenOrientation,
    val onOrientation: (org.opengamepad.ScreenOrientation) -> Unit,
    val faceWheel: Boolean, val onFaceWheel: (Boolean) -> Unit,
    val floatingLeft: Boolean, val onFloatingLeft: (Boolean) -> Unit,
    val floatingRight: Boolean, val onFloatingRight: (Boolean) -> Unit,
    val gradual: Boolean, val onGradual: (Boolean) -> Unit,
    val travel: org.opengamepad.ui.TriggerTravel, val onTravel: (org.opengamepad.ui.TriggerTravel) -> Unit,
    val triggerTap: Boolean, val onTriggerTap: (Boolean) -> Unit,
    val rumble: Boolean, val onRumble: (Boolean) -> Unit,
    val saver: org.opengamepad.screen.SaverMode, val onSaver: (org.opengamepad.screen.SaverMode) -> Unit,
    val language: String, val onLanguage: (String) -> Unit,
)

/** The menus: three pages, always upright, with the pages, the sheet and the guide opened over them. */
@Composable
fun Home(m: HomeModel, host: Host, parts: Parts) {
    val t = tokens
    val finger = remember { mutableStateOf<Offset?>(null) }
    BoxWithConstraints(
        Modifier.fillMaxSize().look(Look(bg = t.bg)).pointerInput(Unit) {
            // Nub looks at the finger; nothing is consumed.
            awaitPointerEventScope {
                while (true) finger.value = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.pressed }?.position
            }
        },
    ) {
        // The pages are drawn for 390 x 700 or more: they grow or shrink as a whole.
        val d = LocalDensity.current
        val k = minOf(maxWidth.value / 390f, maxHeight.value / 700f)
        CompositionLocalProvider(LocalDensity provides Density(d.density * k, d.fontScale.coerceAtMost(1.25f)), LocalFinger provides finger) {
            // What an open sheet or guide covers is not read by screen readers either.
            val covered = m.guide != null || m.sheet || m.choir || m.news
            Column((if (covered) Modifier.clearAndSetSemantics {} else Modifier).fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).width(390.dp)) { Body(m, host, parts) }
                m.trial?.let { TrialBar(m, it, Modifier.width(366.dp).padding(vertical = 8.dp)) }
                Nav(m)
            }
            Box(Modifier.align(Alignment.BottomCenter).width(390.dp).padding(start = 12.dp, end = 12.dp, bottom = 96.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    m.hint?.let { HintBar(m, it) }
                }
            }
            m.guide?.let { Guide(m, it) }
            if (m.news) News(m)
            if (m.sheet) ConnectSheet(m, host)
            if (m.choir) Choir { m.choir = false }
        }
    }
    BackHandler(m.tab != Tab.PLAY || m.pages.isNotEmpty() || m.sheet || m.guide != null || m.choir || m.trial != null || m.news) {
        when {
            m.news -> m.endNews()
            m.choir -> m.choir = false
            m.sheet -> m.sheet = false
            m.guide != null -> if (m.guide == 0) m.endGuide() else m.guide = m.guide!! - 1
            m.trial != null -> m.trial = null
            m.pages.isNotEmpty() -> m.back()
            else -> m.go(Tab.PLAY)
        }
    }
}

@Composable
private fun Body(m: HomeModel, host: Host, parts: Parts) {
    if (m.trial?.part == Part.THEME) {
        // Trying a theme: everything moves, nothing connects.
        var device by remember { mutableStateOf(Device.PC) }
        var way by remember(device) { mutableStateOf(device.ways[0]) }
        m.theme.play(Play(device, way, str(device.title), str(R.string.never_linked), live = false, busy = false, onDevice = { device = it }, onWay = { way = it }))
        return
    }
    val (sub, arg) = m.pages.lastOrNull() ?: (null to "")
    key(m.tab, m.pages) {
        when {
            sub == Sub.THEMES -> ThemesPage(m)
            sub == null && m.tab == Tab.PLAY -> m.theme.play(m.shown())
            else -> Column(Modifier.fillMaxSize().verticalScroll(remember { ScrollState(0) }).padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = if (m.hint != null) 110.dp else 20.dp)) {
                when (sub) {
                    Sub.PACK -> PackPage(m, Catalog.pack(arg))
                    Sub.ICON -> IconPage(m)
                    Sub.MOTION -> MotionPage(m, parts.motion)
                    Sub.AMIIBO -> AmiiboPage(m, parts)
                    Sub.SAVER -> SaverPage(m, host, parts.options)
                    Sub.LANGUAGE -> LanguagePage(m, parts.options)
                    else -> if (m.tab == Tab.PAD) PadPage(m, host, parts) else OptionsPage(m, parts)
                }
            }
        }
    }
}

@Composable
private fun Nav(m: HomeModel) {
    val t = tokens
    Box(Modifier.fillMaxWidth().height(84.dp).look(t.nav), contentAlignment = Alignment.Center) {
        Row(Modifier.width(390.dp).fillMaxHeight().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 14.dp)) {
            Tab.entries.forEach { tab ->
                val on = m.tab == tab
                val ink = if (on) t.navOn.ink else t.ink
                Column(
                    Modifier.weight(1f).fillMaxHeight().box(if (on) t.navOn else Look(form = t.navOn.form)).selectable(on, role = Role.Tab) { m.trial = null; m.go(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                ) {
                    Icon(when (tab) { Tab.PLAY -> Glyphs.play; Tab.PAD -> Glyphs.pad; Tab.OPTIONS -> Glyphs.options }, size = 26f, color = ink)
                    Txt(str(tab.title), 14f, color = ink.color, lines = 1, line = 1.1f)
                }
            }
        }
    }
}

@Composable
private fun HintBar(m: HomeModel, hint: Hint) {
    LaunchedEffect(hint) { delay(if (hint.action == null) 5200 else 10_000); if (m.hint == hint) m.hint = null }
    Row(
        Modifier.fillMaxWidth().look(Look(bg = "#14181f", form = round(18f), sh = "0 8px 20px #0006")).heightIn(min = 50.dp).padding(horizontal = 16.dp, vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Txt(hint.text, 15f, Modifier.weight(1f).padding(vertical = 6.dp), weight = 650, color = Color.White, font = Fonts.archivo)
        hint.action?.let { BarChip(it) { m.hint = null; hint.run() } }
    }
}

/** White bar while a theme or a controller is tried: what it is, leave, take it. */
@Composable
fun TrialBar(m: HomeModel, piece: Piece, modifier: Modifier = Modifier) {
    val pack = Catalog.packOf(piece)
    val own = piece.key in m.owned
    Row(
        modifier.look(Look(bg = "#ffffff", form = round(18f), sh = "0 8px 20px #0006")).padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val ink = "#14181f".color
        Column(Modifier.weight(1f)) {
            Txt(str(R.string.trial_of, str(Catalog.title(piece))), 15f, weight = 700, color = ink, font = Fonts.archivo, lines = 2, line = 1.15f)
            Txt(str(if (piece.part == Part.SKIN) R.string.trial_pad else R.string.trial_home), 14f, weight = 500, color = ink, font = Fonts.archivo, lines = 1)
        }
        Box(Modifier.heightIn(min = 44.dp).clip(shape(11f)).clickable(role = Role.Button) { m.trial = null }.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            Txt(str(R.string.trial_leave), 15f, weight = 700, color = ink, font = Fonts.archivo)
        }
        Box(Modifier.heightIn(min = 44.dp).box(Look(bg = "#14181f", form = round(11f))).clickable(role = Role.Button) { if (own) m.use(piece) else m.buy(pack, piece) }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Txt(if (own) str(R.string.use) else euro(pack.price(piece, m.owned)), 15f, weight = 700, color = Color.White, font = Fonts.archivo, lines = 1)
        }
    }
}
