package org.opengamepad.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.opengamepad.BuildConfig
import org.opengamepad.Prefs
import org.opengamepad.R
import android.os.SystemClock
import org.opengamepad.net.ConnectTarget
import org.opengamepad.net.Update
import org.opengamepad.net.FoundHost
import org.opengamepad.screen.ShizukuScreen
import org.opengamepad.str
import org.opengamepad.ui.PadCanvas
import org.opengamepad.ui.PadLayout
import org.opengamepad.ui.playStation
import org.opengamepad.ui.look.IconStyle
import org.opengamepad.ui.look.iconStyle
import org.opengamepad.ui.look.Catalog
import org.opengamepad.ui.look.FreeSkins
import org.opengamepad.ui.look.HomeTheme
import org.opengamepad.ui.look.Pack
import org.opengamepad.ui.look.Part
import org.opengamepad.ui.look.Piece
import org.opengamepad.ui.look.Skin
import org.opengamepad.ui.look.Tokens
import kotlin.reflect.KProperty

/** What the menus ask of the activity. */
interface Host {
    /** Starts the connection; the outcome arrives in [HomeModel.link]. */
    fun connect(device: Device, way: Way, place: Place?)
    fun disconnect()
    fun openPad()
    fun search()
    fun scan()
    fun bluetooth(on: Boolean, device: Device)
    fun makeVisible()
    fun grantShizuku()
    fun editLayout(layout: PadLayout, rename: Boolean)
    fun openMacros()
}

/** Where a device was reached last: [address] is an IP address or a Bluetooth address. */
data class Place(val name: String, val address: String)

/** State of the connection, whatever carries it. */
data class Link(
    val live: Boolean = false,
    val busy: Boolean = false,
    /** What the live connection reaches, and how. */
    val device: Device? = null,
    val way: Way? = null,
    /** One line about it, for the controller and the classic home. */
    val text: String = "",
    val bluetoothOn: Boolean = false,
    val bluetoothNote: String = "",
)

enum class Tab(val title: Int) { PLAY(R.string.nav_play), PAD(R.string.nav_controller), OPTIONS(R.string.nav_options) }

/** Pages opened from the main ones. */
enum class Sub { THEMES, PACK, ICON, MOTION, AMIIBO, SAVER, LANGUAGE }

data class Hint(val text: String, val action: String? = null, val run: () -> Unit = {})

/** A value kept in the preferences and observed by the screens. */
class Kept<T>(initial: T, private val write: (T) -> Unit) {
    private val state = mutableStateOf(initial)
    operator fun getValue(owner: Any?, property: KProperty<*>) = state.value
    operator fun setValue(owner: Any?, property: KProperty<*>, value: T) {
        state.value = value
        write(value)
    }
}

/** Everything the menus show and remember. The activity feeds [link] and the lists, and runs [host]. */
class HomeModel(private val prefs: Prefs, private val host: Host) {
    private fun flag(key: String, default: Boolean) = Kept(prefs.flag(key, default)) { prefs.setFlag(key, it) }
    private fun text(key: String, default: String) = Kept(prefs.text(key, default)) { prefs.setText(key, it) }

    // ---- where to play
    var device by Kept(Device.entries.firstOrNull { it.name == prefs.text("device") } ?: Device.PC) { prefs.setText("device", it.name) }
        private set
    var way by mutableStateOf(Way.WIFI)
        private set
    private val places = mutableStateMapOf<Pair<Device, Way>, Place>()
    /** Saved TVs: address to name. */
    var tvs by Kept(prefs.adbSaved) { prefs.adbSaved = it }
    var link by mutableStateOf(Link())
    var found by mutableStateOf<List<FoundHost>?>(null)
    var searching by mutableStateOf(false)
    /** Paired Bluetooth devices: address to name. */
    var paired by mutableStateOf(emptyList<Pair<String, String>>())
    var shizuku by mutableStateOf(ShizukuScreen.Availability.NOT_RUNNING)

    /** Whether the phone can present itself as a gamepad, once tried (Bluetooth to Switch). */
    var phoneFits by mutableStateOf<Boolean?>(null)

    // ---- where the user is
    var tab by mutableStateOf(Tab.PLAY)
    var pages by mutableStateOf(emptyList<Pair<Sub, String>>())
        private set
    var sheet by mutableStateOf(false)
    var problem by mutableStateOf<String?>(null)
    /** Step of the guide, or null. */
    var guide by mutableStateOf(if (prefs.flag("guide")) 0 else null)
    var hint by mutableStateOf<Hint?>(null)
    var choir by mutableStateOf(false)
    /** What the last update brings, until it has been read. */
    var news by mutableStateOf(prefs.returning && guide == null && prefs.text("news") != NEWS)
        private set
    fun endNews() { news = false; prefs.setText("news", NEWS) }
    /** A theme or a controller shown before buying or choosing it. */
    var trial by mutableStateOf<Piece?>(null)

    // ---- looks
    var themeId by text("home_theme", if (prefs.wasOled) "L" else "M")
        private set
    var skinId by text("pad_skin", "M")
        private set
    var iconId by text("app_icon", "M")
        private set
    var lockPad by flag("lock_pad", true)
    /** The PC reached over Bluetooth runs Linux, which numbers the buttons its own way. */
    var linuxPc by flag("linux_pc", false)
    var showNub by flag("nub", true)
    var oldHome by flag("old_home", false)
    private var shapesKept by flag("ps_buttons", false)
    var shapes: Boolean
        get() = shapesKept
        set(on) { shapesKept = on; playStation = on }
    /** Icons of the wheels and of the macro buttons. */
    fun setIcons(style: IconStyle) { iconStyle = style; prefs.setText("icon_style", style.name) }
    private val colours = mutableStateMapOf<String, Int>()
    private var bought by Kept(prefs.text("bought").split(' ').filter { it.isNotEmpty() }.toSet()) { prefs.setText("bought", it.joinToString(" ")) }
    val owned get() = Catalog.gifts + bought

    // ---- new versions
    var checkUpdates by flag("check_updates", true)
    /** A version newer than this one, once the site has told. */
    var update by mutableStateOf<Update?>(null)

    // ---- how the PC sees the phone
    private var playStationKept by flag("pad_playstation", false)
    /** The companion shows games a PlayStation controller instead of an Xbox one. The buttons drawn follow it. */
    var asPlayStation: Boolean
        get() = playStationKept
        set(on) { if (on != playStationKept) { playStationKept = on; shapes = on } }

    // ---- favourites
    /** Keys of the favourite themes and controllers, in the order they were added. */
    private var favourites by Kept(prefs.text("favourites").split(' ').filter { it.isNotEmpty() }) { prefs.setText("favourites", it.joinToString(" ")) }
    var rotateThemes by flag("rotate_themes", false)
    var rotateSkins by flag("rotate_skins", false)

    // ---- controller
    var layouts by Kept(prefs.padLayouts) { prefs.padLayouts = it }
    private var activeWide by Kept(prefs.activeLayout(false)) { prefs.setActiveLayout(false, it) }
    private var activeTall by Kept(prefs.activeLayout(true)) { prefs.setActiveLayout(true, it) }

    init {
        if (!news) prefs.setText("news", NEWS)
        playStation = shapesKept
        iconStyle = IconStyle.entries.firstOrNull { it.name == prefs.text("icon_style") } ?: IconStyle.FILL
        // What is in use must be the user's: Shapes was the first theme before it joined the paid ones.
        if (Piece(Part.THEME, themeId).key !in owned) themeId = "M"
        if (Piece(Part.SKIN, skinId).key !in owned) skinId = "M"
        if (Piece(Part.ICON, iconId).key !in owned) iconId = "M"
        // Up to 1.4 there was one Wi-Fi address, the PC's, and one TV.
        fun read(d: Device, w: Way): Place? = prefs.text("place_${d}_$w").split('\n').takeIf { it.size == 2 }?.let { Place(it[0], it[1]) }
        for (d in Device.entries) for (w in d.ways) read(d, w)?.let { places[d to w] = it }
        if (Device.PC to Way.WIFI !in places && prefs.lastTarget.isNotEmpty()) places[Device.PC to Way.WIFI] = Place("", prefs.lastTarget)
        if (Device.TV to Way.WIFI !in places && prefs.adbHost.isNotEmpty()) {
            places[Device.TV to Way.WIFI] = Place(tvs.firstOrNull { it.first == prefs.adbHost }?.second.orEmpty(), prefs.adbHost)
        }
        way = device.ways.firstOrNull { it.name == prefs.text("way") } ?: device.ways[0]
        if (prefs.wasOled && prefs.text("colours").isEmpty()) colours["L"] = FreeSkins.classicColours.indexOfFirst { it.name == R.string.theme_oled }
        prefs.text("colours").split(' ').forEach { e -> e.split(':').takeIf { it.size == 2 }?.let { colours[it[0]] = it[1].toIntOrNull() ?: 0 } }
    }

    // ---------------------------------------------------------------- looks

    val theme: HomeTheme get() = Catalog.theme(trial?.takeIf { it.part == Part.THEME }?.id ?: themeId)
    val skin: Skin get() = skin(trial?.takeIf { it.part == Part.SKIN }?.id ?: skinId)
    fun colour(id: String) = colours[id] ?: 0
    fun tokens(theme: HomeTheme): Tokens = theme.tokens(theme.variants.getOrNull(colour(theme.id)), FreeSkins.hue)
    fun skin(id: String): Skin = Catalog.skin(id).skin(colour(id), FreeSkins.hue)
    fun setColour(id: String, index: Int) {
        colours[id] = index
        prefs.setText("colours", colours.entries.joinToString(" ") { "${it.key}:${it.value}" })
    }

    fun likes(p: Piece) = p.key in favourites
    fun like(p: Piece) { favourites = if (likes(p)) favourites - p.key else favourites + p.key }

    /** Favourites that can be used, for the change at every start. */
    fun turns(part: Part) = favourites.mapNotNull { Catalog.pieces[it] }.filter { it.part == part && it.key in owned }

    /** The app starts: the next favourite takes its turn. */
    fun rotate() {
        if (rotateThemes) after(themeId, turns(Part.THEME).map { it.id })?.let {
            themeId = it
            if (!lockPad && !rotateSkins && Piece(Part.SKIN, theme.skin).key in owned) skinId = theme.skin
        }
        if (rotateSkins) after(skinId, turns(Part.SKIN).map { it.id })?.let { skinId = it }
    }

    /** Every controller: the favourites, then the others the user has, then the ones that can only be looked at. */
    fun padChoices(): List<Piece> = Catalog.skins.map { Catalog.pieces.getValue(Piece(Part.SKIN, it.id).key) }
        .sortedBy { p -> favourites.indexOf(p.key).takeIf { it >= 0 } ?: if (p.key in owned) favourites.size else favourites.size + 1 }

    fun uses(p: Piece) = p.id == when (p.part) { Part.THEME -> themeId; Part.SKIN -> skinId; Part.ICON -> iconId }

    fun use(p: Piece) {
        trial = null
        val name = str(Catalog.title(p))
        when (p.part) {
            Part.THEME -> {
                themeId = p.id
                val match = Piece(Part.SKIN, theme.skin)
                hint = when {
                    skinId == match.id || match.key !in owned -> Hint(str(R.string.theme_applied, name))
                    !lockPad -> { skinId = match.id; Hint(str(R.string.theme_applied, name)) }
                    else -> Hint(str(R.string.theme_applied_pad, name, str(Catalog.skin(skinId).title)), str(R.string.change_pad_too)) { use(match) }
                }
            }
            Part.SKIN -> { skinId = p.id; hint = Hint(str(R.string.skin_applied, name)) }
            Part.ICON -> { iconId = p.id; hint = Hint(str(R.string.icon_applied, name)) }
        }
    }

    /** Buys a piece, or the rest of the pack when [piece] is null. */
    fun buy(pack: Pack, piece: Piece?) {
        // shortcut: purchases only work in debug builds; wire Play Billing here before the release on the store.
        if (!BuildConfig.DEBUG) { hint = Hint(str(R.string.shop_closed)); return }
        val keys = pack.bought(piece, owned)
        bought = bought + keys
        val name = str(pack.title)
        hint = Hint(
            if (pack.missing(owned).isEmpty()) str(R.string.pack_complete, name)
            else str(R.string.piece_bought, str(Catalog.title(piece!!)), euro(pack.rest(owned))),
        )
    }

    // ---------------------------------------------------------------- pages

    fun open(sub: Sub, arg: String = "") { hint = null; pages = pages + (sub to arg) }
    fun back() { hint = null; pages = pages.dropLast(1) }
    fun go(tab: Tab) { hint = null; pages = emptyList(); this.tab = tab }
    fun endGuide() {
        guide = null
        sheet = false
        prefs.setFlag("guide", false)
        go(Tab.PLAY)
    }

    // ---------------------------------------------------------------- connection

    fun place(d: Device = device, w: Way = way) = places[d to w]
    val live get() = link.live && link.device == device && link.way == way
    val busy get() = link.busy && (link.way == null || link.way == way)

    fun choose(d: Device, w: Way = d.ways[0]) {
        device = d
        way = w
        prefs.setText("way", w.name)
        problem = null
        found = null
    }

    fun setPlace(name: String, address: String, d: Device = device, w: Way = way) {
        places[d to w] = Place(name, address)
        prefs.setText("place_${d}_$w", "${name.replace('\n', ' ')}\n${address.replace('\n', ' ')}")
        if (w == Way.WIFI && d == Device.TV) prefs.adbHost = address
        if (w == Way.WIFI && d == Device.PC) prefs.lastTarget = address
        problem = null
    }

    fun renameTv(address: String, name: String) {
        tvs = tvs.map { if (it.first == address) address to name else it }
        if (place(Device.TV, Way.WIFI)?.address == address) setPlace(name, address, Device.TV, Way.WIFI)
    }

    /** The big button: opens the controller, connecting first when needed; while connecting it gives up. */
    fun play() { if (live) host.openPad() else if (busy) stop() else connect() }

    /** Not in the first moment: a double tap on Play would undo itself. */
    fun stop() { if (SystemClock.elapsedRealtime() - asked > 800) host.disconnect() }
    private var asked = 0L

    /** Checks what the chosen way needs, asks for it in the sheet, then connects. [tvName]: name to save a new TV with, null = do not save. */
    fun connect(tvName: String? = "") {
        val at = place()
        problem = when {
            way == Way.USB -> null
            way == Way.BLUETOOTH && device == Device.SWITCH && shizuku != ShizukuScreen.Availability.READY -> str(R.string.need_shizuku)
            way == Way.BLUETOOTH -> if (at == null && !sheet) "" else null
            at == null || at.address.isBlank() -> str(R.string.need_address)
            !valid(at.address) -> str(R.string.bad_address)
            else -> null
        }
        if (problem != null) {
            problem = problem?.ifEmpty { null }
            sheet = true
            return
        }
        if (device == Device.TV && way == Way.WIFI && at != null) {
            val saved = tvs.firstOrNull { it.first == at.address }
            if (saved != null) setPlace(saved.second, at.address)
            else if (tvName != null) {
                val name = tvName.trim().ifEmpty { str(R.string.device_tv) }
                tvs = tvs + (at.address to name)
                setPlace(name, at.address)
                hint = Hint(str(R.string.tv_saved, name))
            }
        }
        if (device != Device.TV && way == Way.WIFI && at != null && ':' !in at.address) setPlace(at.name, "${at.address}:${ConnectTarget.COMPANION_PORT}")
        sheet = false
        asked = SystemClock.elapsedRealtime()
        host.connect(device, way, place())
    }

    private fun valid(address: String): Boolean {
        val a = address.trim()
        if (device != Device.TV) return ConnectTarget.parse(if (':' in a) a else "$a:${ConnectTarget.COMPANION_PORT}") != null
        // ADB also takes names such as firetv.local; anything made of digits must be a complete IPv4.
        return if (a.any { it.isLetter() }) ' ' !in a else ConnectTarget.parse("${a.substringBefore(':')}:5555") != null
    }

    /** The connection as shown on the first page. */
    fun shown(): Play {
        val at = place()
        return Play(
            device, way,
            title = when {
                way == Way.USB -> str(R.string.pc_cable)
                at == null -> str(device.title)
                else -> at.name.ifEmpty { at.address.removeSuffix(":${ConnectTarget.COMPANION_PORT}") }
            },
            detail = when {
                live -> str(R.string.state_live)
                busy -> str(if (device == Device.TV && way == Way.WIFI) R.string.confirm_tv else R.string.state_busy)
                way == Way.USB -> str(R.string.plug_cable)
                at == null -> str(R.string.never_linked)
                way == Way.BLUETOOTH -> str(if (device == Device.SWITCH) R.string.experimental else R.string.already_paired)
                else -> at.address.removeSuffix(":${ConnectTarget.COMPANION_PORT}")
            },
            live = live, busy = busy,
            // Another choice gives up the connection in progress.
            onDevice = { if (busy && it != device) host.disconnect(); if (!busy || it != device) choose(it) },
            onWay = { if (busy && it != way) host.disconnect(); choose(device, it) },
            onChange = { problem = null; sheet = true }, onGo = ::play,
        )
    }

    // ---------------------------------------------------------------- layouts

    fun active(portrait: Boolean) = if (portrait) activeTall else activeWide

    fun activate(portrait: Boolean, name: String) { if (portrait) activeTall = name else activeWide = name }

    /** The layout in use, null for the full one. */
    fun layout(portrait: Boolean): PadLayout? = active(portrait).let { name ->
        layouts.firstOrNull { it.portrait == portrait && it.name == name } ?: PadCanvas.ready.firstOrNull { it.portrait == portrait && it.name == name }
    }

    /** Why a layout cannot be called [name]: the ready ones keep their names. */
    fun nameProblem(name: String): String? =
        if (name.startsWith("@") || listOf("", PadCanvas.FIGHT, PadCanvas.TWO).any { str(PadCanvas.readyTitle(it)!!).equals(name, true) }) str(R.string.name_ready) else null

    /** Saves [layout] as [name] and uses it. [replaces]: the old name when it is only renamed. */
    fun saveLayout(layout: PadLayout, name: String, replaces: String? = null) {
        layouts = layouts.filter { !(it.portrait == layout.portrait && (it.name == name || it.name == replaces)) } + layout.copy(name = name)
        activate(layout.portrait, name)
        hint = Hint(str(R.string.layout_saved, name))
    }

    fun deleteLayout(layout: PadLayout) {
        layouts = layouts - layout
        activate(layout.portrait, "")
        hint = Hint(str(R.string.layout_deleted), str(R.string.edit_undo)) { saveLayout(layout, layout.name) }
    }

    /** Opens the editor on the layout in use; a ready one is saved under a new name. */
    fun edit(portrait: Boolean, rename: Boolean = false) =
        host.editLayout(layout(portrait) ?: PadLayout("", portrait), rename)
}

/** What comes after [current] in [list], going round. Null when there is nothing to change to. */
fun after(current: String, list: List<String>) = if (list.isEmpty()) null else list[(list.indexOf(current) + 1) % list.size]

/** Price in the phone's own format. */
fun euro(cents: Int): String = java.text.NumberFormat.getCurrencyInstance().run {
    currency = java.util.Currency.getInstance("EUR")
    format(cents / 100.0)
}
