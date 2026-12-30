package org.opengamepad

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.opengamepad.adb.AdbGamepad
import org.opengamepad.amiibo.AmiiboController
import org.opengamepad.amiibo.AmiiboLibrary
import org.opengamepad.amiibo.AmiiboMenu
import org.opengamepad.bt.BluetoothGamepad
import org.opengamepad.bt.BluetoothKeepAliveService
import org.opengamepad.bt.GenericGamepadProfile
import org.opengamepad.bt.SwitchProProfile
import org.opengamepad.input.GamepadInput
import org.opengamepad.input.PhysicalGamepad
import org.opengamepad.macro.MacroConfig
import org.opengamepad.macro.MacroEngine
import org.opengamepad.motion.AxisPreset
import org.opengamepad.motion.MotionController
import org.opengamepad.motion.MotionSettings
import org.opengamepad.net.ConnectTarget
import org.opengamepad.net.ConnectionStatus
import org.opengamepad.net.UPDATE_PAGE
import org.opengamepad.net.Updates
import org.opengamepad.net.WifiConnection
import org.opengamepad.protocol.Buttons
import org.opengamepad.protocol.ControllerState
import org.opengamepad.protocol.Feedback
import org.opengamepad.protocol.Wire
import org.opengamepad.screen.SaverState
import org.opengamepad.screen.ScreenSaver
import org.opengamepad.screen.ShizukuScreen
import org.opengamepad.ui.BluetoothPanel
import org.opengamepad.ui.ConnectScreen
import org.opengamepad.ui.ControllerScreen
import org.opengamepad.ui.EditStep
import org.opengamepad.ui.MacroEditorScreen
import org.opengamepad.ui.PadEditBar
import org.opengamepad.ui.PadFunction
import org.opengamepad.ui.play
import org.opengamepad.ui.PadLayout
import org.opengamepad.ui.PadState
import org.opengamepad.ui.StatusKind
import org.opengamepad.ui.editor.MacroHomeScreen
import org.opengamepad.ui.home.Device
import org.opengamepad.ui.home.Home
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.opengamepad.ui.home.Hint
import org.opengamepad.ui.home.HomeModel
import org.opengamepad.ui.home.Host
import org.opengamepad.ui.home.Link
import org.opengamepad.ui.home.Options
import org.opengamepad.ui.home.Parts
import org.opengamepad.ui.home.Place
import org.opengamepad.ui.home.TrialBar
import org.opengamepad.ui.home.Way
import org.opengamepad.ui.look
import org.opengamepad.ui.look.Catalog
import org.opengamepad.ui.look.Glyphs
import org.opengamepad.ui.look.Part

/** The only activity. The launcher starts it through one of the activity-aliases, one per icon. */
class GamepadActivity : ComponentActivity() {
    private val input = GamepadInput()
    private val physical = PhysicalGamepad(input)
    private lateinit var prefs: Prefs
    private lateinit var connection: WifiConnection
    private lateinit var shizuku: ShizukuScreen
    private lateinit var saver: ScreenSaver
    private lateinit var bluetooth: BluetoothGamepad
    private val adb by lazy { org.opengamepad.adb.AdbGamepad(applicationContext) }
    private lateinit var macros: MacroEngine
    private lateinit var motion: MotionController
    private lateinit var amiiboLibrary: AmiiboLibrary
    private lateinit var amiibo: AmiiboController

    private var showPad by mutableStateOf(false)
    private var rumbleOn by mutableStateOf(true)
    private var orientation by mutableStateOf(ScreenOrientation.LANDSCAPE)
    private var language by mutableStateOf("")
    private var homeSection by mutableStateOf(0)
    private var showMacros by mutableStateOf(false)
    private var showJson by mutableStateOf(false)
    private var faceWheel by mutableStateOf(false)
    private var floatingStick by mutableStateOf(false)
    private var floatingRight by mutableStateOf(false)
    private var gradualTriggers by mutableStateOf(false)
    private var triggerTravel by mutableStateOf(org.opengamepad.ui.TriggerTravel.MEDIUM)
    private var triggerTap by mutableStateOf(false)
    /** The game's vibration lasts at most until then (elapsed time). */
    private var rumbleUntil = 0L
    private lateinit var model: HomeModel
    /** The layout being edited, shown on the controller screen in its orientation. */
    private var editingPad by mutableStateOf<PadState?>(null)
    private var editStep by mutableStateOf(EditStep.MAIN)
    /** Name of the layout when only its name is being changed. */
    private var renaming: String? = null
    /** What to do once Bluetooth is on: connect to this address, or be visible when it is empty. */
    private var bluetoothNext: String? = null
    /** Where the Wi-Fi or USB link goes. */
    private var target: ConnectTarget? = null
    private var macroConfig by mutableStateOf(MacroConfig.EMPTY)
    private var saverMode by mutableStateOf(org.opengamepad.screen.SaverMode.BLACK)
    private var playerLed by mutableStateOf(0)
    private var switchPlayer by mutableStateOf(0)
    private var bluetoothProfileId by mutableStateOf(GenericGamepadProfile.ID)
    private var profileJobs: List<Job> = emptyList()

    private val amiiboFiles = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) lifecycleScope.launch { reportImport(amiiboLibrary.importFiles(contentResolver, uris)) }
    }
    private val amiiboFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) lifecycleScope.launch { reportImport(amiiboLibrary.importTree(contentResolver, tree)) }
    }

    private fun reportImport(result: AmiiboLibrary.ImportResult) {
        toast(
            str(R.string.amiibo_imported, result.added) +
                if (result.skipped > 0) " · " + str(R.string.amiibo_skipped, result.skipped) else "",
        )
    }

    private val saveFile = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) lifecycleScope.launch {
            val all = Backup(macroConfig, model.layouts)
            val done = withContext(Dispatchers.IO) {
                runCatching { contentResolver.openOutputStream(uri, "wt")!!.use { it.write(all.toJson().toByteArray()) } }
            }
            model.hint = Hint(if (done.isSuccess) counted(R.string.backup_saved, all) else str(R.string.backup_unwritten))
        }
    }
    private val openFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) lifecycleScope.launch {
            val before = Backup(macroConfig, model.layouts)
            // The examples of a new installation give way to the user's own.
            val mine = if (prefs.hasMacros) before else before.copy(macros = MacroConfig.EMPTY)
            model.hint = try {
                val (added, all) = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)!!.use(Backup::read).let { it to it.addedTo(mine) }
                }
                restore(all)
                Hint(counted(R.string.backup_added, added), str(R.string.edit_undo)) { restore(before) }
            } catch (e: IllegalArgumentException) {
                Hint(e.message.orEmpty().take(200))
            } catch (e: Exception) {
                // Whatever the app that holds the file throws; the cancellation of the scope goes on.
                if (e is kotlinx.coroutines.CancellationException) throw e
                Hint(str(R.string.backup_unread))
            }
        }
    }

    private fun counted(text: Int, b: Backup) = str(text, b.macros.macros.size, b.macros.radials.size, b.layouts.size)

    private fun restore(all: Backup) {
        applyMacros(all.macros, save = true)
        model.layouts = all.layouts
    }

    private val scanner = registerForActivityResult(ScanContract()) { result ->
        result.contents?.let(::connectTo)
    }

    private val bluetoothPermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            // Notifications are optional: only the Bluetooth permissions are required.
            if (hasBluetoothPermission()) enableBluetooth()
            else toast(str(R.string.bt_perm_needed))
        }

    /**
     * Switch pairing: the console gives up if the "just works" request is not confirmed
     * within a few seconds, so in Switch mode it is confirmed at once through Shizuku.
     */
    private val pairingReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (bluetoothProfileId != SwitchProProfile.ID) return
            val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                ?: return
            val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1)
            val starting = intent.action == BluetoothDevice.ACTION_PAIRING_REQUEST || bondState == BluetoothDevice.BOND_BONDING
            val name = runCatching { device.name }.getOrNull().orEmpty()
            if (!(name.contains("Switch", true) || name.contains("Nintendo", true))) return
            if (bondState == BluetoothDevice.BOND_BONDED) {
                // A real controller opens the HID channels itself right after pairing;
                // the console closes the link if nothing arrives.
                android.util.Log.i("GamepadActivity", "paired with ${device.address}, connecting HID")
                bluetooth.connect(device)
                return
            }
            if (!starting) return
            if (model.shizuku != ShizukuScreen.Availability.READY) {
                toast(str(R.string.confirm_pair))
                return
            }
            lifecycleScope.launch {
                // The request may not be ready yet when bonding starts: retry briefly.
                repeat(10) {
                    if (shizuku.confirmPairing(device.address)) {
                        // Android announces BOND_BONDED seconds later, after its own service
                        // discovery; the console drops the link long before. Open the HID
                        // channels right away, as a real controller would.
                        repeat(5) { attempt ->
                            delay(if (attempt == 0) 60L else 250L)
                            if (bluetooth.state.value is BluetoothGamepad.State.Connected) return@launch
                            android.util.Log.i("GamepadActivity", "confirmed ${device.address}, connecting HID (#$attempt)")
                            bluetooth.connect(device)
                        }
                        return@launch
                    }
                    delay(150)
                }
            }
        }
    }

    private val discoverable =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        if (!prefs.returning) prefs.setFlag("guide", true)
        connection = WifiConnection(prefs.deviceId)
        model = HomeModel(prefs, host)
        if (savedInstanceState == null) model.rotate()
        updateHue()
        faceWheel = prefs.faceWheel
        floatingStick = prefs.floatingStick
        floatingRight = prefs.floatingRight
        gradualTriggers = prefs.gradualTriggers
        triggerTravel = prefs.triggerTravel
        triggerTap = prefs.triggerTap
        shizuku = ShizukuScreen(this)
        saver = ScreenSaver(this, lifecycleScope, shizuku, ::toast)
        saverMode = prefs.saverMode
        bluetooth = (application as OpenGamepadApp).bluetooth
        useBluetoothProfile(prefs.bluetoothProfile)
        macros = MacroEngine(lifecycleScope)
        applyMacros(
            runCatching { MacroConfig.parse(prefs.macroJson) }.getOrElse {
                toast(str(R.string.macro_invalid, it.message ?: ""))
                MacroConfig.EMPTY
            },
            save = false,
        )

        motion = MotionController(this, input, MotionSettings.parse(prefs.motionJson), { prefs.motionJson = it.toJson() }, switchAddress())
        // Gyro passthrough: type 17 to the Switch sysmodule and the PC companion, IMU fields of the Bluetooth Pro Controller.
        motion.onSample = { sample ->
            sample?.let {
                // The axis preset only concerns the Switch sysmodule (the companion, the Bluetooth Pro
                // Controller and DSU have their own conversions).
                val s = motion.settings.value
                val onSwitch = (connection.status.value as? ConnectionStatus.Connected)?.pcOs?.startsWith("Switch") == true
                connection.sendMotion(if (!onSwitch) it else if (s.axes == AxisPreset.CAPPY) it.flippedAccelXY() else it.scaledGyro(s.kartGain))
            }
            bluetooth.sendMotion(sample)
        }

        // Amiibo wheel for the Switch sysmodule: a dynamic radial menu, mappable to any combo.
        amiiboLibrary = AmiiboLibrary(filesDir)
        amiibo = AmiiboController(amiiboLibrary, connection::sendControl)
        if (!STORE) macros.registerDynamicRadial(AmiiboMenu.ID, amiibo::menu, amiibo::onPick)
        lifecycleScope.launch { snapshotFlow { model.linuxPc }.collect {
            bluetooth.linuxPc = it
            // A computer that is already connected keeps what it learnt when it was paired.
            if (bluetooth.state.value !is BluetoothGamepad.State.Connected) describeGamepad()
        } }
        connection.playStation = model.asPlayStation
        lifecycleScope.launch { snapshotFlow { model.asPlayStation }.drop(1).collect {
            connection.playStation = it
            // The controller is created with the connection: the PC gets the new one at once.
            if (model.link.live && model.link.device == Device.PC && model.link.way != Way.BLUETOOTH) target?.let(::connectTo)
        } }
        lifecycleScope.launch { amiiboLibrary.load() }
        lifecycleScope.launch { connection.hostMessages.collect(amiibo::onHostMessage) }
        lifecycleScope.launch { amiibo.messages.collect(::toast) }

        // The screen stays on only on the controller; elsewhere the phone locks as usual.
        rumbleOn = prefs.rumble
        orientation = prefs.orientation
        language = prefs.language
        lifecycleScope.launch {
            snapshotFlow {
                val edited = editingPad
                when {
                    edited != null -> if (edited.layout.portrait) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    showPad && !showMacros || model.trial?.part == Part.SKIN || model.oldHome && !showMacros -> orientation.android
                    else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            }.collect { requestedOrientation = it }
        }
        lifecycleScope.launch {
            snapshotFlow { showPad }.collect { pad ->
                if (pad) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        hideSystemBars()

        // touch + controller -> macro engine -> PC
        // While editing macros the controller is used for recording combos: nothing reaches the PC.
        lifecycleScope.launch {
            input.state.collect { macros.onInput(if (showMacros) ControllerState.NEUTRAL else it) }
        }
        lifecycleScope.launch {
            macros.output.collect { state ->
                connection.send(state)
                bluetooth.send(state)
                adb.send(state)
                motion.onPadState(state)
            }
        }
        lifecycleScope.launch {
            macros.keyboard.collect { keys ->
                connection.sendKeys(keys)
                bluetooth.sendKeys(keys.modifiers, keys.keys)
                adb.sendKeys(keys.modifiers, keys.keys)
            }
        }
        lifecycleScope.launch {
            bluetooth.state.collect { state ->
                if (state is BluetoothGamepad.State.Ready) afterBluetoothOn()
                if (state is BluetoothGamepad.State.Failed) tell(state.reason)
            }
        }
        lifecycleScope.launch {
            adb.state.collect { state ->
                if (state is org.opengamepad.adb.AdbGamepad.State.Failed) toast("ADB: ${state.reason}")
            }
        }
        lifecycleScope.launch {
            combine(connection.status, bluetooth.state, adb.state, ::linkOf).collect { link ->
                val was = model.link.live
                model.paired = pairedHosts()
                model.link = link
                if (link.live && !was) onLive(link)
            }
        }
        lifecycleScope.launch { connection.feedback.collect(::onFeedback) }
        lifecycleScope.launch {
            connection.status.collect { status ->
                if (status is ConnectionStatus.Connected) wifiLock.acquire() else if (wifiLock.isHeld) wifiLock.release()
                amiibo.available = status is ConnectionStatus.Connected &&
                    status.pcOs.startsWith("Switch") && "OpenGamepad" in status.pcOs
                if (status is ConnectionStatus.Failed) toast(str(R.string.connection_lost, status.reason))
            }
        }
        watchWakeCombo()
        ContextCompat.registerReceiver(
            this,
            pairingReceiver,
            IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_PAIRING_REQUEST)
            },
            ContextCompat.RECEIVER_EXPORTED,
        )
        if (prefs.bluetoothEnabled && hasBluetoothPermission()) enableBluetooth()
        if (BuildConfig.DEBUG) applyTestExtras()

        setContent {
            org.opengamepad.ui.OpenGamepadTheme(model.tokens(model.theme)) {
                // A new language rebuilds the screens, so every text is read again.
                key(language) { Screens() }
            }
        }
    }

    /** The three states as one, with what it reaches. */
    private fun linkOf(wifi: ConnectionStatus, bt: BluetoothGamepad.State, tv: AdbGamepad.State): Link {
        val panel = bluetoothPanel(bt)
        // In Switch mode the sheet explains what to do on the console: the note is only for problems.
        val base = Link(bluetoothOn = panel.active, bluetoothNote = if (bt == BluetoothGamepad.State.Ready && bluetoothProfileId == SwitchProProfile.ID) "" else panel.status)
        val pad = if (bluetoothProfileId == SwitchProProfile.ID) Device.SWITCH else (bt as? BluetoothGamepad.State.Connected)?.let { hostKind(it.name) }
            ?: model.device.takeIf { it != Device.SWITCH } ?: Device.PC
        return when {
            tv is AdbGamepad.State.Connected -> base.copy(live = true, device = Device.TV, way = Way.WIFI)
            bt is BluetoothGamepad.State.Connected -> base.copy(live = true, device = pad, way = Way.BLUETOOTH)
            wifi is ConnectionStatus.Connected -> base.copy(
                live = true, device = if (wifi.pcOs.startsWith("Switch")) Device.SWITCH else Device.PC,
                way = if (target?.usb == true) Way.USB else Way.WIFI,
            )
            tv is AdbGamepad.State.Connecting || wifi is ConnectionStatus.Connecting -> base.copy(busy = true)
            // Bluetooth also starts on its own with the app: it must not hold up the other ways.
            bt is BluetoothGamepad.State.Connecting || bt is BluetoothGamepad.State.Registering -> base.copy(busy = true, way = Way.BLUETOOTH)
            else -> base
        }
    }

    /** A paired host that came back on its own: a computer or a TV, unless it was saved for the device in use. */
    private fun hostKind(name: String): Device? {
        val host = runCatching { bluetooth.pairedHosts().firstOrNull { it.name == name } }.getOrNull() ?: return null
        if (model.place(model.device, Way.BLUETOOTH)?.address == host.address) return null
        return when (host.bluetoothClass?.majorDeviceClass) {
            BluetoothClass.Device.Major.COMPUTER -> Device.PC
            BluetoothClass.Device.Major.AUDIO_VIDEO -> Device.TV
            else -> null
        }
    }

    /** Just connected: the home shows this device, and the controller opens (the guide has its own last step). */
    private fun onLive(link: Link) {
        val device = link.device!!
        val way = link.way!!
        // An address first tried as a PC may turn out to be a Switch.
        target?.takeIf { way == Way.WIFI && device != Device.TV }?.let { t ->
            if (model.device != device) model.setPlace(model.place()?.name.orEmpty(), "${t.hosts.first()}:${t.port}", device, way)
        }
        if (model.device != device || model.way != way) model.choose(device, way)
        if (device == Device.PC && way != Way.BLUETOOTH && model.asPlayStation && (connection.status.value as? ConnectionStatus.Connected)?.playStation == false) toast(str(R.string.pad_kind_refused))
        val name = (bluetooth.state.value as? BluetoothGamepad.State.Connected)?.name
        if (way == Way.BLUETOOTH) model.paired.firstOrNull { it.second == name }?.let { model.setPlace(it.second, it.first) }
        model.sheet = false
        // Nor over a theme being tried: a paired PC may come back on its own at any time.
        if (model.guide == null && model.trial == null) showPad = true
    }

    private val host = object : Host {
        override fun connect(device: Device, way: Way, place: Place?) {
            // One link at a time: the state would otherwise reach two devices.
            if (way != Way.BLUETOOTH) bluetooth.disconnectHost()
            if (device != Device.TV || way != Way.WIFI) adb.disconnect()
            if (way == Way.BLUETOOTH || device == Device.TV) connection.disconnect()
            when {
                way == Way.USB -> connectTo(ConnectTarget.usb())
                way == Way.BLUETOOTH -> {
                    bluetoothNext = place?.address.orEmpty()
                    bluetooth(true, device)
                }
                device == Device.TV -> adb.connect(place!!.address)
                else -> ConnectTarget.parse(place!!.address)?.let(::connectTo)
            }
        }

        override fun disconnect() = this@GamepadActivity.disconnect()
        override fun openPad() { showPad = true }
        override fun search() = searchLan()
        override fun scan() = this@GamepadActivity.scan()

        override fun bluetooth(on: Boolean, device: Device) {
            if (!on) return disableBluetooth()
            val id = if (device == Device.SWITCH) SwitchProProfile.ID else GenericGamepadProfile.ID
            if (id != bluetoothProfileId) {
                prefs.bluetoothProfile = id
                useBluetoothProfile(id)
            }
            describeGamepad()
            when (bluetooth.state.value) {
                BluetoothGamepad.State.Ready -> afterBluetoothOn()
                BluetoothGamepad.State.Registering -> {} // goes on when it is ready
                else -> startBluetooth()
            }
        }

        override fun makeVisible() = this@GamepadActivity.makeVisible()
        override fun grantShizuku() = shizuku.requestPermission { refreshShizuku() }
        override fun openMacros() { showMacros = true }
        override fun editLayout(layout: PadLayout, rename: Boolean) {
            renaming = layout.name.takeIf { rename }
            editStep = if (rename) EditStep.SAVE else EditStep.MAIN
            editingPad = PadState(layout, editing = true)
        }
    }

    private fun afterBluetoothOn() {
        val next = bluetoothNext ?: return
        bluetoothNext = null
        if (next.isEmpty()) makeVisible()
        else runCatching { bluetooth.pairedHosts() }.getOrDefault(emptyList()).firstOrNull { it.address == next }?.let(bluetooth::connect) ?: makeVisible()
    }

    private fun disconnect() {
        saver.exit()
        connection.disconnect()
        when (bluetooth.state.value) {
            // Not there yet: only turning Bluetooth mode off really gives up, at the next start too.
            BluetoothGamepad.State.Registering, is BluetoothGamepad.State.Connecting -> disableBluetooth()
            else -> bluetooth.disconnectHost()
        }
        adb.disconnect()
        input.resetTouch()
        showPad = false
    }

    @Composable
    private fun Screens() {
        val editing = editingPad
        when {
            editing != null -> EditScreen(editing)
            showMacros && showJson -> MacroEditorScreen(
                initial = macroConfig.toJson(),
                onSave = { json ->
                    try {
                        applyMacros(MacroConfig.parse(json), save = true)
                        null
                    } catch (e: IllegalArgumentException) {
                        e.message ?: str(R.string.invalid_config)
                    }
                },
                onClose = { showJson = false },
            )
            showMacros -> MacroHomeScreen(
                config = macroConfig,
                rawInput = input.state,
                onConfig = { applyMacros(it, save = true) },
                onAdvanced = { showJson = true },
                dynamicRadials = macros.dynamicRadialIds,
                onIconStyle = model::setIcons,
                onClose = { showMacros = false },
            )
            showPad -> PadScreen()
            model.trial?.part == Part.SKIN -> {
                BackHandler { model.trial = null }
                val still = remember { GamepadInput() }
                ControllerScreen(
                    model.skin, still, "", "", blackout = false, radial = null, functions = emptyList(),
                    bar = { model.trial?.let { TrialBar(model, it, Modifier.width(366.dp)) } },
                )
            }
            model.oldHome -> OldHome()
            else -> Home(
                model, host,
                Parts(
                    motion, amiiboLibrary,
                    onImportFiles = { amiiboFiles.launch(arrayOf("application/octet-stream", "*/*")) },
                    onImportFolder = { amiiboFolder.launch(null) },
                    onDeleteAmiibo = { entry -> lifecycleScope.launch { amiiboLibrary.delete(entry) } },
                    macros = { macroConfig.macros.size to macroConfig.radials.size },
                    onSaveFile = { saveFile.launch("OpenGamepad.json") },
                    onOpenFile = { openFile.launch(arrayOf("*/*")) },
                    options = Options(
                        orientation, { orientation = it; prefs.orientation = it },
                        faceWheel, { faceWheel = it; prefs.faceWheel = it },
                        floatingStick, { floatingStick = it; prefs.floatingStick = it },
                        floatingRight, { floatingRight = it; prefs.floatingRight = it },
                        gradualTriggers, { gradualTriggers = it; prefs.gradualTriggers = it },
                        triggerTravel, { triggerTravel = it; prefs.triggerTravel = it },
                        triggerTap, { triggerTap = it; prefs.triggerTap = it },
                        rumbleOn, ::rumble,
                        saverMode, { saverMode = it; prefs.saverMode = it },
                        language, ::changeLanguage,
                    ),
                ),
            )
        }
    }

    private fun changeLanguage(tag: String) {
        prefs.language = tag
        (application as OpenGamepadApp).applyLanguage(tag)
        language = tag
    }

    private fun rumble(on: Boolean) {
        rumbleOn = on
        prefs.rumble = on
        if (!on) {
            vibrator()?.cancel()
            rumbleUntil = 0
        }
    }

    /** The controller while playing. */
    @Composable
    private fun PadScreen() {
        // Back shows the menus; the connection stays, and Play opens the controller again.
        BackHandler { input.resetTouch(); saver.exit(); showPad = false }
        val status by connection.status.collectAsState()
        val saverState by saver.state.collectAsState()
        val radial by macros.radial.collectAsState()
        val s by motion.settings.collectAsState()
        val link = model.link
        val onSwitch = link.live && link.device == Device.SWITCH
        val player = if (link.way == Way.BLUETOOTH) switchPlayer else playerLed
        var picking by remember { mutableStateOf(false) }
        val functions = buildList {
            // The sensor is for the hosts that read it; everywhere else the phone can aim with the right stick.
            val console = model.device == Device.SWITCH
            if (motion.hasGyro && !console) add(PadFunction(str(R.string.fn_aim), Glyphs.aim, s.aim) { motion.update { it.copy(aim = !it.aim) } })
            if (motion.hasGyro && (console || model.asPlayStation || s.gyro)) add(PadFunction(str(R.string.fn_sensor), Glyphs.gyro, s.gyro) {
                motion.update { it.copy(gyro = !it.gyro) }
                if (console && motion.settings.value.gyro && !prefs.motionHintShown) {
                    prefs.motionHintShown = true
                    toast(str(R.string.sensor_hint))
                }
            })
            if (motion.hasTilt) add(PadFunction(str(R.string.fn_steer), Glyphs.steer, s.steering) { motion.update { it.copy(steering = !it.steering) } })
            if (console && s.gyro || s.steering) add(PadFunction(str(R.string.center), Glyphs.center) {
                // Sensor: the console takes the current position as neutral; steering: the app does.
                if (s.gyro) connection.sendControl(Wire.TYPE_MOTION_RECENTER, ByteArray(0)) else motion.recenter()
            })
            if (console && s.gyro) {
                val kart = s.axes == AxisPreset.KART
                add(PadFunction(if (kart) "Kart" else str(R.string.axes_throw), if (kart) Glyphs.kart else Glyphs.cap) {
                    motion.update { it.copy(axes = if (kart) AxisPreset.CAPPY else AxisPreset.KART) }
                })
            }
            add(PadFunction(str(R.string.fn_rumble), Glyphs.rumble, rumbleOn) { rumble(!rumbleOn) })
            if (!STORE && (status as? ConnectionStatus.Connected)?.pcOs?.startsWith("Switch") == true) add(PadFunction(str(R.string.nav_amiibo), Glyphs.nfc) { macros.openRadial(AmiiboMenu.ID) })
            add(PadFunction(str(R.string.fn_skin), Glyphs.skins) { input.resetTouch(); picking = true })
            add(PadFunction(str(R.string.fn_dark), Glyphs.moon) { saver.enter(saverMode) })
            add(PadFunction(str(if (link.live) R.string.adb_disconnect else R.string.close), Glyphs.close) { disconnect() })
        }
        val choosing = picking && saverState == SaverState.OFF
        val pad = @Composable { skin: org.opengamepad.ui.look.Skin, to: GamepadInput ->
            ControllerScreen(
                skin, to,
                title = if (link.live) model.shown().title else "OpenGamepad",
                status = (if (link.live) str(R.string.state_live) else if (link.busy) str(R.string.state_busy) else str(R.string.not_connected)) +
                    if (link.live && player > 0) ", " + str(R.string.player, player) else "",
                blackout = saverState != SaverState.OFF,
                radial = radial.takeIf { !choosing },
                functions = functions,
                nintendoLayout = onSwitch,
                onRadialTap = macros::tapSlice,
                onRadialBack = macros::radialBack,
                faceWheel = faceWheel,
                floatingLeft = floatingStick,
                floatingRight = floatingRight,
                gradualTriggers = gradualTriggers,
                triggerTravel = triggerTravel,
                onTriggerEnd = ::tapTrigger,
                landscapePad = activePad(false),
                portraitPad = activePad(true),
                macroLook = { macroConfig.look(it) },
                onMacroPad = macros::padButton,
            )
        }
        if (!choosing) return pad(model.skin, input)
        val still = remember { GamepadInput() }
        org.opengamepad.ui.home.PadPicker(
            model, onClose = { picking = false },
            onShop = if (model.oldHome) null else { pack ->
                showPad = false
                model.go(org.opengamepad.ui.home.Tab.OPTIONS)
                model.open(org.opengamepad.ui.home.Sub.THEMES)
                model.open(org.opengamepad.ui.home.Sub.PACK, pack.id)
            },
        ) { pad(it, still) }
    }

    /** The layout in use for an orientation, as applied to the controller. */
    @Composable
    private fun activePad(portrait: Boolean): PadState? {
        val layout = model.layout(portrait)
        return remember(layout) { layout?.let { PadState(it) } }
    }

    @Composable
    private fun EditScreen(pad: PadState) {
        val close = { editingPad = null }
        val old = renaming
        // Leaving with changes asks what to do with them.
        BackHandler { if (editStep == EditStep.MAIN && pad.canUndo) editStep = EditStep.SAVE else if (editStep == EditStep.MAIN || old != null) close() else editStep = EditStep.MAIN }
        val base = str(R.string.my_layout)
        val name = pad.layout.name.takeIf { it.isNotEmpty() && !it.startsWith("@") }
            ?: (listOf(base) + (2..99).map { "$base $it" }).first { n -> model.layouts.none { it.name == n && it.portrait == pad.layout.portrait } }
        ControllerScreen(
            model.skin, input, "", "", blackout = false, radial = null, functions = emptyList(),
            landscapePad = pad.takeIf { !it.layout.portrait },
            portraitPad = pad.takeIf { it.layout.portrait },
            macroLook = { macroConfig.look(it) },
            bar = {
                PadEditBar(
                    pad, editStep, { if (old != null) close() else editStep = it }, macroConfig, name, model::nameProblem,
                    onSave = { model.saveLayout(pad.layout, it, old); close() }, onDiscard = close,
                )
            },
        )
    }

    /** The menus of the first versions, for who prefers them. */
    @Composable
    private fun OldHome() {
        val status by connection.status.collectAsState()
        val btState by bluetooth.state.collectAsState()
        val adbState by adb.state.collectAsState()
        val statusText = (adbState as? AdbGamepad.State.Connected)?.let { "ADB: ${it.host}" }
            ?: (btState as? BluetoothGamepad.State.Connected)?.let {
                if (bluetoothProfileId == SwitchProProfile.ID) {
                    "Switch: ${it.name}" + if (switchPlayer > 0) ", " + str(R.string.player, switchPlayer) else ""
                } else "Bluetooth: ${it.name}"
            } ?: describe(status)
        ConnectScreen(
            status = statusText,
            statusKind = when {
                model.link.live -> StatusKind.CONNECTED
                status is ConnectionStatus.Failed -> StatusKind.ERROR
                model.link.busy -> StatusKind.BUSY
                else -> StatusKind.IDLE
            },
            initialTarget = prefs.lastTarget,
            saverMode = saverMode,
            shizuku = model.shizuku,
            onScan = ::scan,
            found = model.found.orEmpty(),
            searching = model.searching,
            onSearch = ::searchLan,
            onFound = { h ->
                model.setPlace(h.name, "${h.host}:${h.port}", if (h.name.contains("Switch", true)) Device.SWITCH else Device.PC, Way.WIFI)
                connectTo(h.target())
            },
            onUsb = { connectTo(ConnectTarget.usb()) },
            onConnect = ::connectTo,
            onTryLayout = { showPad = true },
            onMacros = { showMacros = true },
            onSaverMode = { saverMode = it; prefs.saverMode = it },
            onNewHome = { model.oldHome = false },
            language = language,
            onLanguage = ::changeLanguage,
            sectionIndex = homeSection,
            onSection = { homeSection = it },
            orientation = orientation,
            onOrientation = { orientation = it; prefs.orientation = it },
            pad = org.opengamepad.ui.PadOptions(
                shapes = model.shapes,
                onShapes = { model.shapes = it },
                faceWheel = faceWheel,
                onFaceWheel = { faceWheel = it; prefs.faceWheel = it },
                floatingStick = floatingStick,
                onFloatingStick = { floatingStick = it; prefs.floatingStick = it },
                floatingRight = floatingRight,
                onFloatingRight = { floatingRight = it; prefs.floatingRight = it },
                gradual = gradualTriggers,
                onGradual = { gradualTriggers = it; prefs.gradualTriggers = it },
                travel = triggerTravel,
                onTravel = { triggerTravel = it; prefs.triggerTravel = it },
                triggerTap = triggerTap,
                onTriggerTap = { triggerTap = it; prefs.triggerTap = it },
                onCustomize = { model.edit(orientation == ScreenOrientation.PORTRAIT) },
            ),
            onShizukuPermission = host::grantShizuku,
            bluetooth = bluetoothPanel(btState),
            adb = org.opengamepad.ui.AdbPanel(
                host = prefs.adbHost,
                status = when (val s = adbState) {
                    AdbGamepad.State.Off -> ""
                    is AdbGamepad.State.Connecting -> str(R.string.adb_connecting, s.host)
                    is AdbGamepad.State.Connected -> str(R.string.connected_to, s.host)
                    is AdbGamepad.State.Failed -> str(R.string.error, s.reason)
                },
                active = adbState is AdbGamepad.State.Connected || adbState is AdbGamepad.State.Connecting,
                onConnect = { address ->
                    model.setPlace(model.tvs.firstOrNull { it.first == address }?.second.orEmpty(), address, Device.TV, Way.WIFI)
                    adb.connect(address)
                },
                onDisconnect = adb::disconnect,
                saved = model.tvs,
                onHostChange = { prefs.adbHost = it },
                onRemember = { address -> model.tvs = model.tvs + (address to address) },
                onRename = model::renameTv,
                onForget = { address -> model.tvs = model.tvs.filter { it.first != address } },
            ),
            motion = { org.opengamepad.ui.MotionCard(motion) },
            amiibo = if (STORE) null else ({
                org.opengamepad.ui.AmiiboCard(
                    amiiboLibrary,
                    onImportFiles = { amiiboFiles.launch(arrayOf("application/octet-stream", "*/*")) },
                    onImportFolder = { amiiboFolder.launch(null) },
                    onDelete = { entry -> lifecycleScope.launch { amiiboLibrary.delete(entry) } },
                )
            }),
        )
    }

    /** Hue of the wallpaper, for the "Yours" theme. */
    private fun updateHue() {
        val colour = if (Build.VERSION.SDK_INT >= 31) getColor(android.R.color.system_accent1_500)
        else runCatching { android.app.WallpaperManager.getInstance(this).getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb() }.getOrNull() ?: return
        org.opengamepad.ui.look.FreeSkins.hue = org.opengamepad.ui.look.hueOf(colour)
    }

    /**
     * Enables the launcher entry of the chosen icon. Done when the app is left: some launchers
     * close an app whose icon changes.
     */
    private fun applyIcon() {
        val wanted = Catalog.icon(model.iconId)
        fun name(alias: String) = ComponentName(packageName, "org.opengamepad.$alias")
        fun on(alias: String, default: Boolean) = when (packageManager.getComponentEnabledSetting(name(alias))) {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> default
            else -> packageManager.getComponentEnabledSetting(name(alias)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
        // The new entry first: the app is never without one.
        for (icon in Catalog.icons.sortedByDescending { it.id == wanted.id }) {
            val show = icon.id == wanted.id
            if (on(icon.alias, icon.alias == "MainActivity") != show) packageManager.setComponentEnabledSetting(
                name(icon.alias), if (show) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP,
            )
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) applyIcon()
    }

    override fun onResume() {
        super.onResume()
        refreshShizuku()
        updateHue()
        hideSystemBars()
        motion.resume()
    }

    override fun onPause() {
        // Safety: never leave the screen dark when the app is not in front.
        saver.exit()
        input.resetTouch()
        motion.pause()
        super.onPause()
    }

    /**
     * Keeps Wi-Fi out of power saving while connected: otherwise a state can wait for the next
     * beacon (tens to hundreds of ms) and input feels laggy or stuck.
     */
    private val wifiLock by lazy {
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) WifiManager.WIFI_MODE_FULL_LOW_LATENCY
        else @Suppress("DEPRECATION") WifiManager.WIFI_MODE_FULL_HIGH_PERF
        applicationContext.getSystemService(WifiManager::class.java)
            .createWifiLock(mode, "OpenGamepad:link")
            .apply { setReferenceCounted(false) }
    }

    override fun onStart() {
        super.onStart()
        if (model.checkUpdates) lifecycleScope.launch { checkUpdates() }
    }

    /** Asks the site at most once a day, and speaks at most once a week: the rest of the time it is only in the options. */
    private suspend fun checkUpdates() {
        val now = System.currentTimeMillis()
        if (Updates.due(now, prefs.text("updates_at"), days = 1)) Updates.fetch()?.let {
            prefs.setText("updates", it)
            prefs.setText("updates_at", "$now")
        }
        if (!model.checkUpdates) return
        val update = Updates.read(prefs.text("updates"), if (STORE) "play" else "github", str(R.string.language_tag), BuildConfig.VERSION_NAME)
        model.update = update
        if (update == null || model.guide != null || !Updates.due(now, prefs.text("updates_told"), days = 7)) return
        prefs.setText("updates_told", "$now")
        tell("${str(R.string.update_ready, update.version)}. ${update.news}".trim(), str(R.string.update_see)) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, UPDATE_PAGE.toUri())) }
        }
    }

    /** In the bar of the menus, which has room for the whole text; the classic home and the controller have none. */
    private fun tell(text: String, action: String? = null, run: () -> Unit = {}) {
        if (model.oldHome || showPad) toast(text) else model.hint = Hint(text, action, run)
    }

    override fun onDestroy() {
        if (wifiLock.isHeld) wifiLock.release()
        unregisterReceiver(pairingReceiver)
        connection.release()
        adb.disconnect()
        // With Bluetooth mode on, the registration stays alive in the foreground service.
        if (!prefs.bluetoothEnabled) bluetooth.stop()
        shizuku.release()
        motion.release()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (showPad && handleVolume(event)) return true
        if (physical.onKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        physical.onMotion(event) || super.dispatchGenericMotionEvent(event)

    /** Volume down: enter the screen saver. Volume up: leave it. */
    private fun handleVolume(event: KeyEvent): Boolean {
        val key = event.keyCode
        if (key != KeyEvent.KEYCODE_VOLUME_DOWN && key != KeyEvent.KEYCODE_VOLUME_UP) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            if (key == KeyEvent.KEYCODE_VOLUME_DOWN) saver.enter(saverMode) else saver.exit()
        }
        return true
    }

    /** Holding Back+Start on the physical controller for 1.5 s toggles the screen saver. */
    private fun watchWakeCombo() {
        var timer: Job? = null
        val combo = Buttons.BACK or Buttons.START
        lifecycleScope.launch {
            input.physicalState.collect { state ->
                val held = state.buttons and combo == combo
                if (held && timer == null) {
                    timer = launch {
                        delay(1500)
                        saver.toggle(saverMode)
                    }
                } else if (!held) {
                    timer?.cancel()
                    timer = null
                }
            }
        }
    }

    private fun applyMacros(config: MacroConfig, save: Boolean) {
        macroConfig = config
        macros.config = config
        if (save) prefs.macroJson = config.toJson()
    }

    private fun bluetoothPanel(state: BluetoothGamepad.State): BluetoothPanel {
        val active = state !is BluetoothGamepad.State.Off &&
            state !is BluetoothGamepad.State.Unsupported && state !is BluetoothGamepad.State.Failed
        val status = when (state) {
            BluetoothGamepad.State.Off -> ""
            BluetoothGamepad.State.Unsupported -> str(R.string.bt_unsupported)
            BluetoothGamepad.State.Registering -> str(R.string.bt_registering)
            BluetoothGamepad.State.Ready -> if (bluetoothProfileId == SwitchProProfile.ID) {
                str(R.string.bt_switch_hint)
            } else {
                str(R.string.bt_ready)
            }
            is BluetoothGamepad.State.Connecting -> str(R.string.connecting_to, state.name)
            is BluetoothGamepad.State.Connected -> str(R.string.connected_to, state.name)
            is BluetoothGamepad.State.Failed -> str(R.string.error, state.reason)
        }
        return BluetoothPanel(
            active = active,
            status = status,
            pairedHosts = if (active) pairedHosts() else emptyList(),
            onStart = ::startBluetooth,
            onVisible = ::makeVisible,
            onDisable = ::disableBluetooth,
            profileId = bluetoothProfileId,
            onProfile = { id ->
                prefs.bluetoothProfile = id
                useBluetoothProfile(id)
            },
            onConnect = { address ->
                bluetooth.pairedHosts().firstOrNull { it.address == address }?.let(bluetooth::connect)
            },
        )
    }

    private fun pairedHosts() = if (!hasBluetoothPermission()) emptyList()
    else runCatching { bluetooth.pairedHosts().map { it.address to (it.name ?: it.address) } }.getOrDefault(emptyList())

    private fun makeVisible() {
        describeGamepad()
        discoverable.launch(
            Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120),
        )
    }

    private fun hasBluetoothPermission() = Build.VERSION.SDK_INT < 31 ||
        checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private fun startBluetooth() {
        if (hasBluetoothPermission()) {
            enableBluetooth()
        } else {
            val permissions = mutableListOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE)
            if (Build.VERSION.SDK_INT >= 33) permissions += Manifest.permission.POST_NOTIFICATIONS
            bluetoothPermissions.launch(permissions.toTypedArray())
        }
    }

    /**
     * Selects what the phone emulates over Bluetooth. The Switch and the companion also send
     * rumble for the phone's vibrator and the player number.
     */
    private fun useBluetoothProfile(id: String) {
        profileJobs.forEach { it.cancel() }
        profileJobs = emptyList()
        switchPlayer = 0
        bluetoothProfileId = id
        if (id != SwitchProProfile.ID) {
            describeGamepad()
            restoreDeviceClass()
            return
        }
        applyGamepadDeviceClass()
        val current = bluetooth.profile as? SwitchProProfile ?: SwitchProProfile(switchAddress())
        bluetooth.profile = current
        profileJobs = listOf(
            lifecycleScope.launch { current.player.collect { switchPlayer = it } },
            lifecycleScope.launch {
                current.rumble.collect { on -> onFeedback(Feedback(if (on) 160 else 0, 0, 0)) }
            },
        )
    }

    /** The classic home does not ask what is on the other side, so there it stays as it always was. */
    private fun describeGamepad() {
        if (bluetoothProfileId == SwitchProProfile.ID) return
        bluetooth.profile = GenericGamepadProfile(computer = model.device == Device.PC && !model.linuxPc && !model.oldHome)
        val current = bluetooth.profile as GenericGamepadProfile // the one that was there, if it is the same kind
        profileJobs.forEach { it.cancel() }
        profileJobs = listOf(lifecycleScope.launch {
            // Vibration and player come from the companion, when it is open on the computer.
            current.feedback.collect {
                switchPlayer = if (it.ledNumber < 4) it.ledNumber + 1 else 0
                onFeedback(it.copy(ledNumber = 255))
            }
        })
    }

    /**
     * The Switch drops anything that is not a gamepad right after pairing: in Switch mode
     * the phone advertises class 0x002508 through Shizuku, and gets its own back afterwards.
     */
    private fun applyGamepadDeviceClass() {
        if (shizuku.availability() != ShizukuScreen.Availability.READY) {
            toast(str(R.string.switch_needs_shizuku))
            return
        }
        lifecycleScope.launch {
            val previous = shizuku.setDeviceClass(GAMEPAD_DEVICE_CLASS)
            model.phoneFits = previous >= 0
            if (previous >= 0 && previous != GAMEPAD_DEVICE_CLASS && prefs.originalDeviceClass < 0) {
                prefs.originalDeviceClass = previous
            }
        }
    }

    private fun restoreDeviceClass() {
        val original = prefs.originalDeviceClass
        if (original < 0 || shizuku.availability() != ShizukuScreen.Availability.READY) return
        lifecycleScope.launch {
            if (shizuku.setDeviceClass(original) >= 0) prefs.originalDeviceClass = -1
        }
    }

    /** Stable controller address for the Switch: Nintendo prefix + bytes of the device id. */
    private fun switchAddress(): ByteArray {
        val id = prefs.deviceId
        return byteArrayOf(
            0x98.toByte(), 0xB6.toByte(), 0xE9.toByte(),
            (id shr 16).toByte(), (id shr 8).toByte(), id.toByte(),
        )
    }

    private fun enableBluetooth() {
        prefs.bluetoothEnabled = true
        BluetoothKeepAliveService.start(this)
        bluetooth.start(callLast = bluetoothNext.isNullOrEmpty())
    }

    private fun disableBluetooth() {
        bluetoothNext = null
        restoreDeviceClass()
        prefs.bluetoothEnabled = false
        bluetooth.stop()
        BluetoothKeepAliveService.stop(this)
    }

    /** Looks for OpenGamepad companions and Switch sysmodules on the local network. */
    private fun searchLan() {
        model.searching = true
        lifecycleScope.launch {
            val hosts = runCatching { org.opengamepad.net.Discovery.search() }
                .onFailure { android.util.Log.e("Discovery", "search failed", it) }
                .getOrDefault(emptyList())
            model.found = hosts
            model.searching = false
            if (hosts.isEmpty() && model.oldHome) toast(str(R.string.none_found))
        }
    }

    private fun scan() {
        scanner.launch(
            ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt(str(R.string.qr_prompt))
                .setBeepEnabled(false)
                .setOrientationLocked(false),
        )
    }

    private fun connectTo(raw: String) {
        android.util.Log.i("GamepadActivity", "connect target: $raw")
        val parsed = ConnectTarget.parse(raw)
        if (parsed == null) {
            toast(str(R.string.bad_format, raw))
            return
        }
        val address = "${parsed.hosts.first()}:${parsed.port}"
        if (model.place(Device.PC, Way.WIFI)?.address != address) model.setPlace("", address, Device.PC, Way.WIFI)
        connectTo(parsed)
    }

    private fun connectTo(to: ConnectTarget) {
        target = to
        connection.connect(to)
    }

    private fun onFeedback(feedback: Feedback) {
        // 255 = the host has no player numbers (Linux companion).
        if (feedback.ledNumber < 16) playerLed = feedback.ledNumber
        if (!rumbleOn) return
        val strength = maxOf(feedback.largeMotor, feedback.smallMotor)
        val vibrator = vibrator() ?: return
        rumbleUntil = if (strength == 0) 0 else SystemClock.elapsedRealtime() + RUMBLE_MAX_MS
        if (strength == 0) {
            vibrator.cancel()
        } else if (vibrator.hasAmplitudeControl()) {
            vibrator.play(VibrationEffect.createOneShot(RUMBLE_MAX_MS, strength.coerceIn(1, 255)))
        } else {
            vibrator.play(VibrationEffect.createOneShot(RUMBLE_MAX_MS, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    /** A light tap at the end of a trigger's travel. Not while the game vibrates: a new effect would cut its own short. */
    private fun tapTrigger() {
        if (!triggerTap || SystemClock.elapsedRealtime() < rumbleUntil) return
        vibrator()?.play(
            if (Build.VERSION.SDK_INT >= 29) VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
            else VibrationEffect.createOneShot(12, VibrationEffect.DEFAULT_AMPLITUDE),
        )
    }

    private fun vibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }

    /**
     * Debug builds only, for testing over ADB:
     *   --es target IP:PORT | --ez usb true | --es macrosFile /data/local/tmp/macros.json |
     *   --es trial THEME:B (or SKIN:C)
     */
    private fun applyTestExtras() {
        intent.getStringExtra("target")?.let(::connectTo)
        if (intent.getBooleanExtra("usb", false)) connectTo(ConnectTarget.usb())
        intent.getStringExtra("macrosFile")?.let { path ->
            runCatching { applyMacros(MacroConfig.parse(java.io.File(path).readText()), save = false) }
                .onFailure { toast("Macro di test non caricate: ${it.message}") }
        }
        // Screenshots: open the controller, optionally with a wheel already shown.
        if (intent.getBooleanExtra("pad", false)) showPad = true
        // A new version, without waiting for one: read as if the site had just told it.
        intent.getStringExtra("updates")?.let { prefs.setText("updates", it); prefs.setText("updates_at", "${System.currentTimeMillis()}"); prefs.setText("updates_told", "") }
        intent.getStringExtra("radial")?.let { macros.openRadial(it) }
        intent.getStringExtra("trial")?.let { t -> model.trial = Catalog.packs.flatMap { it.pieces }.firstOrNull { it.key == t } }
    }

    private fun describe(status: ConnectionStatus): String = when (status) {
        ConnectionStatus.Idle -> str(R.string.not_connected)
        is ConnectionStatus.Connecting -> str(R.string.connecting_to, status.target.toString())
        is ConnectionStatus.Connected ->
            str(R.string.connected_os, status.target.toString(), status.pcOs) +
                if (playerLed > 0) " · " + str(R.string.player, playerLed) else ""
        is ConnectionStatus.Failed -> str(R.string.error, status.reason)
    }

    private fun refreshShizuku() {
        model.shizuku = shizuku.availability()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    companion object {
        private const val RUMBLE_MAX_MS = 10_000L
        private const val GAMEPAD_DEVICE_CLASS = 0x002508 // peripheral, gamepad
    }
}
