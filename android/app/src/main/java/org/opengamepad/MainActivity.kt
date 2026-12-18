package org.opengamepad

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import android.content.Intent
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.opengamepad.amiibo.AmiiboController
import org.opengamepad.amiibo.AmiiboLibrary
import org.opengamepad.amiibo.AmiiboMenu
import org.opengamepad.bt.BluetoothGamepad
import org.opengamepad.bt.BluetoothKeepAliveService
import org.opengamepad.bt.GenericGamepadProfile
import org.opengamepad.bt.SwitchProProfile
import org.opengamepad.input.GamepadInput
import org.opengamepad.macro.MacroConfig
import org.opengamepad.macro.MacroEngine
import org.opengamepad.input.PhysicalGamepad
import org.opengamepad.motion.AxisPreset
import org.opengamepad.motion.MotionController
import org.opengamepad.motion.MotionSettings
import org.opengamepad.net.ConnectTarget
import org.opengamepad.net.ConnectionStatus
import org.opengamepad.net.WifiConnection
import org.opengamepad.protocol.Buttons
import org.opengamepad.protocol.Feedback
import org.opengamepad.protocol.Wire
import org.opengamepad.screen.SaverState
import org.opengamepad.screen.ScreenSaver
import org.opengamepad.screen.ShizukuScreen
import org.opengamepad.ui.BluetoothPanel
import org.opengamepad.ui.ConnectScreen
import org.opengamepad.ui.look
import org.opengamepad.ui.StatusKind
import org.opengamepad.ui.ControllerScreen
import org.opengamepad.ui.MacroEditorScreen
import org.opengamepad.ui.editor.MacroHomeScreen
import org.opengamepad.protocol.ControllerState

class MainActivity : ComponentActivity() {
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
    /** Saved TVs of the ADB mode, mirrored in [Prefs.adbSaved]. */
    private var adbSaved by mutableStateOf(emptyList<Pair<String, String>>())
    private var rumbleOn by mutableStateOf(true)
    private var orientation by mutableStateOf(ScreenOrientation.LANDSCAPE)
    private var theme by mutableStateOf(org.opengamepad.ui.AppTheme.DARK)
    private var language by mutableStateOf("")
    private var homeSection by mutableStateOf(0)
    private var showMacros by mutableStateOf(false)
    private var showJson by mutableStateOf(false)
    private var faceWheel by mutableStateOf(false)
    private var floatingStick by mutableStateOf(false)
    private var floatingRight by mutableStateOf(false)
    private var padLayouts by mutableStateOf(emptyList<org.opengamepad.ui.PadLayout>())
    private var activeLandscape by mutableStateOf("")
    private var activePortrait by mutableStateOf("")
    private var showLayouts by mutableStateOf(false)
    /** The layout being edited, shown on the controller screen in its orientation. */
    private var editingPad by mutableStateOf<org.opengamepad.ui.PadState?>(null)
    private var foundHosts by mutableStateOf(emptyList<org.opengamepad.net.FoundHost>())
    private var searching by mutableStateOf(false)
    private var macroConfig by mutableStateOf(MacroConfig.EMPTY)
    private var saverMode by mutableStateOf(org.opengamepad.screen.SaverMode.BLACK)
    private var shizukuState by mutableStateOf(ShizukuScreen.Availability.NOT_RUNNING)
    private var playerLed by mutableStateOf(0)
    private var switchPlayer by mutableStateOf(0)
    private var bluetoothProfileId by mutableStateOf(GenericGamepadProfile.ID)
    private var switchJobs: List<Job> = emptyList()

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
                android.util.Log.i("MainActivity", "paired with ${device.address}, connecting HID")
                bluetooth.connect(device)
                return
            }
            if (!starting) return
            if (shizukuState != ShizukuScreen.Availability.READY) {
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
                            android.util.Log.i("MainActivity", "confirmed ${device.address}, connecting HID (#$attempt)")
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
        connection = WifiConnection(prefs.deviceId)
        adbSaved = prefs.adbSaved
        faceWheel = prefs.faceWheel
        floatingStick = prefs.floatingStick
        floatingRight = prefs.floatingRight
        padLayouts = prefs.padLayouts
        activeLandscape = prefs.activeLayout(false)
        activePortrait = prefs.activeLayout(true)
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
        // Gyro passthrough: type 17 to the Switch sysmodule, IMU fields of the Bluetooth Pro Controller.
        motion.onSample = { sample ->
            sample?.let {
                // The axis preset only concerns the Switch sysmodule (the Bluetooth Pro Controller
                // and DSU have their own conversions).
                val s = motion.settings.value
                connection.sendMotion(if (s.axes == AxisPreset.CAPPY) it.flippedAccelXY() else it.scaledGyro(s.kartGain))
            }
            bluetooth.sendMotion(sample)
        }

        // Amiibo wheel for the Switch sysmodule: a dynamic radial menu, mappable to any combo.
        amiiboLibrary = AmiiboLibrary(filesDir)
        amiibo = AmiiboController(amiiboLibrary, connection::sendControl)
        macros.registerDynamicRadial(AmiiboMenu.ID, amiibo::menu, amiibo::onPick)
        lifecycleScope.launch { amiiboLibrary.load() }
        lifecycleScope.launch { connection.hostMessages.collect(amiibo::onHostMessage) }
        lifecycleScope.launch { amiibo.messages.collect(::toast) }

        // The screen stays on only on the controller; elsewhere the phone locks as usual.
        rumbleOn = prefs.rumble
        orientation = prefs.orientation
        theme = prefs.theme
        language = prefs.language
        requestedOrientation = orientation.android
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
                if (state is BluetoothGamepad.State.Connected) showPad = true
                if (state is BluetoothGamepad.State.Failed) toast("Bluetooth: ${state.reason}")
            }
        }
        lifecycleScope.launch {
            adb.state.collect { state ->
                if (state is org.opengamepad.adb.AdbGamepad.State.Connected) showPad = true
                if (state is org.opengamepad.adb.AdbGamepad.State.Failed) toast("ADB: ${state.reason}")
            }
        }
        lifecycleScope.launch { connection.feedback.collect(::onFeedback) }
        lifecycleScope.launch {
            connection.status.collect { status ->
                if (status is ConnectionStatus.Connected) wifiLock.acquire() else if (wifiLock.isHeld) wifiLock.release()
                if (status is ConnectionStatus.Connected) showPad = true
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
            org.opengamepad.ui.OpenGamepadTheme(theme) {
                // A new language rebuilds the screens, so every text is read again.
                androidx.compose.runtime.key(language) { Screens() }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Screens() {
        run {
            val status by connection.status.collectAsState()
            val saverState by saver.state.collectAsState()
            val btState by bluetooth.state.collectAsState()
            val adbState by adb.state.collectAsState()
            val statusText = (adbState as? org.opengamepad.adb.AdbGamepad.State.Connected)?.let { "ADB: ${it.host}" }
                ?: (btState as? BluetoothGamepad.State.Connected)?.let {
                if (bluetoothProfileId == SwitchProProfile.ID) {
                    "Switch: ${it.name}" + if (switchPlayer > 0) " · " + str(R.string.player, switchPlayer) else ""
                } else {
                    "Bluetooth: ${it.name}"
                }
            } ?: describe(status)
            val radial by macros.radial.collectAsState()
            val motionSettings by motion.settings.collectAsState()
            val editing = editingPad
            if (editing != null) {
                ControllerScreen(
                    input = input,
                    status = "",
                    blackout = false,
                    radial = null,
                    onScreenSaver = {},
                    onDisconnect = {},
                    faceWheel = faceWheel,
                    landscapePad = editing.takeIf { !it.layout.portrait },
                    portraitPad = editing.takeIf { it.layout.portrait },
                    macroLook = { macroConfig.look(it) },
                    editBar = {
                        org.opengamepad.ui.PadEditBar(
                            editing,
                            macroConfig,
                            onSave = { savePadLayout(editing.layout); closePadEditor() },
                            onCancel = ::closePadEditor,
                        )
                    },
                )
                androidx.activity.compose.BackHandler(onBack = ::closePadEditor)
            } else if (showLayouts) {
                org.opengamepad.ui.PadLayoutsScreen(
                    layouts = padLayouts,
                    activeLandscape = activeLandscape,
                    activePortrait = activePortrait,
                    onActivate = ::activatePadLayout,
                    onCreate = { portrait, name -> openPadEditor(org.opengamepad.ui.PadLayout(name, portrait)) },
                    onEdit = ::openPadEditor,
                    onRename = { layout, name ->
                        padLayouts = padLayouts.map { if (it == layout) it.copy(name = name) else it }
                        prefs.padLayouts = padLayouts
                        if (layout.name == (if (layout.portrait) activePortrait else activeLandscape)) activatePadLayout(layout.portrait, name)
                    },
                    onDelete = { layout ->
                        padLayouts = padLayouts - layout
                        prefs.padLayouts = padLayouts
                        if (layout.name == (if (layout.portrait) activePortrait else activeLandscape)) activatePadLayout(layout.portrait, "")
                    },
                    onClose = { showLayouts = false },
                )
            } else if (showMacros && showJson) {
                MacroEditorScreen(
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
            } else if (showMacros) {
                MacroHomeScreen(
                    config = macroConfig,
                    rawInput = input.state,
                    onConfig = { applyMacros(it, save = true) },
                    onAdvanced = { showJson = true },
                    dynamicRadials = macros.dynamicRadialIds,
                    onClose = { showMacros = false },
                )
            } else if (showPad) {
                ControllerScreen(
                    input = input,
                    status = statusText,
                    blackout = saverState != SaverState.OFF,
                    radial = radial,
                    nintendoLayout = (bluetoothProfileId == SwitchProProfile.ID &&
                        btState is BluetoothGamepad.State.Connected) ||
                        (status as? ConnectionStatus.Connected)?.pcOs?.startsWith("Switch") == true,
                    onScreenSaver = { saver.enter(saverMode) },
                    onDisconnect = {
                        saver.exit()
                        connection.disconnect()
                        bluetooth.disconnectHost()
                        adb.disconnect()
                        input.resetTouch()
                        showPad = false
                    },
                    onRadialTap = macros::tapSlice,
                    onRadialBack = macros::radialBack,
                    steering = motionSettings.steering && motion.hasTilt,
                    onSteering = if (motion.hasTilt) ({ motion.update { it.copy(steering = !it.steering) } }) else null,
                    onRecenter = {
                        // Sensor: the console takes the current position as neutral; steering: the app does.
                        if (motionSettings.gyro) connection.sendControl(Wire.TYPE_MOTION_RECENTER, ByteArray(0))
                        else motion.recenter()
                    },
                    motionSensor = motionSettings.gyro,
                    onMotionSensor = if (motion.hasGyro) ({
                        motion.update { it.copy(gyro = !it.gyro) }
                        if (motion.settings.value.gyro && !prefs.motionHintShown) {
                            prefs.motionHintShown = true
                            toast(str(R.string.sensor_hint))
                        }
                    }) else null,
                    axisPreset = motionSettings.axes.takeIf { motionSettings.gyro },
                    onAxisPreset = { preset -> motion.update { it.copy(axes = preset) } },
                    rumble = rumbleOn,
                    onRumble = {
                        rumbleOn = !rumbleOn
                        prefs.rumble = rumbleOn
                        if (!rumbleOn) vibrator()?.cancel()
                    },
                    onAmiibo = if ((status as? ConnectionStatus.Connected)?.pcOs?.startsWith("Switch") == true) {
                        { macros.openRadial(AmiiboMenu.ID) }
                    } else null,
                    faceWheel = faceWheel,
                    floatingStick = floatingStick,
                    floatingRight = floatingRight,
                    landscapePad = activePad(false),
                    portraitPad = activePad(true),
                    macroLook = { macroConfig.look(it) },
                    onMacroPad = macros::padButton,
                )
            } else {
                ConnectScreen(
                    status = statusText,
                    statusKind = when {
                        btState is BluetoothGamepad.State.Connected || status is ConnectionStatus.Connected ||
                            adbState is org.opengamepad.adb.AdbGamepad.State.Connected -> StatusKind.CONNECTED
                        status is ConnectionStatus.Failed -> StatusKind.ERROR
                        status is ConnectionStatus.Connecting -> StatusKind.BUSY
                        else -> StatusKind.IDLE
                    },
                    initialTarget = prefs.lastTarget,
                    saverMode = saverMode,
                    shizuku = shizukuState,
                    onScan = ::scan,
                    found = foundHosts,
                    searching = searching,
                    onSearch = ::searchLan,
                    onFound = { host ->
                        prefs.lastTarget = "${host.host}:${host.port}"
                        connection.connect(host.target())
                    },
                    onUsb = { connection.connect(ConnectTarget.usb()) },
                    onConnect = ::connectTo,
                    onTryLayout = { showPad = true },
                    onMacros = { showMacros = true },
                    onSaverMode = { saverMode = it; prefs.saverMode = it },
                    theme = theme,
                    onTheme = {
                        theme = it
                        prefs.theme = it
                    },
                    language = language,
                    sectionIndex = homeSection,
                    onSection = { homeSection = it },
                    onLanguage = {
                        prefs.language = it
                        (application as OpenGamepadApp).applyLanguage(it)
                        language = it
                    },
                    orientation = orientation,
                    onOrientation = {
                        orientation = it
                        prefs.orientation = it
                        requestedOrientation = it.android
                    },
                    pad = org.opengamepad.ui.PadOptions(
                        faceWheel = faceWheel,
                        onFaceWheel = { faceWheel = it; prefs.faceWheel = it },
                        floatingStick = floatingStick,
                        onFloatingStick = { floatingStick = it; prefs.floatingStick = it },
                        floatingRight = floatingRight,
                        onFloatingRight = { floatingRight = it; prefs.floatingRight = it },
                        onCustomize = { showLayouts = true },
                    ),
                    onShizukuPermission = {
                        shizuku.requestPermission { refreshShizuku() }
                    },
                    bluetooth = bluetoothPanel(btState),
                    adb = org.opengamepad.ui.AdbPanel(
                        host = prefs.adbHost,
                        status = when (val s = adbState) {
                            org.opengamepad.adb.AdbGamepad.State.Off -> ""
                            is org.opengamepad.adb.AdbGamepad.State.Connecting -> str(R.string.adb_connecting, s.host)
                            is org.opengamepad.adb.AdbGamepad.State.Connected -> str(R.string.connected_to, s.host)
                            is org.opengamepad.adb.AdbGamepad.State.Failed -> str(R.string.error, s.reason)
                        },
                        active = adbState is org.opengamepad.adb.AdbGamepad.State.Connected ||
                            adbState is org.opengamepad.adb.AdbGamepad.State.Connecting,
                        onConnect = { host -> prefs.adbHost = host; adb.connect(host) },
                        onDisconnect = adb::disconnect,
                        saved = adbSaved,
                        onHostChange = { prefs.adbHost = it },
                        onRemember = { host -> adbSaved = (adbSaved + (host to host)).also { prefs.adbSaved = it } },
                        onRename = { host, name ->
                            adbSaved = adbSaved.map { if (it.first == host) host to name else it }.also { prefs.adbSaved = it }
                        },
                        onForget = { host -> adbSaved = adbSaved.filter { it.first != host }.also { prefs.adbSaved = it } },
                    ),
                    motion = { org.opengamepad.ui.MotionCard(motion) },
                    amiibo = {
                        org.opengamepad.ui.AmiiboCard(
                            amiiboLibrary,
                            onImportFiles = { amiiboFiles.launch(arrayOf("application/octet-stream", "*/*")) },
                            onImportFolder = { amiiboFolder.launch(null) },
                            onDelete = { entry -> lifecycleScope.launch { amiiboLibrary.delete(entry) } },
                        )
                    },
                )
            }
        }
    }

    /** The active user layout of an orientation, as applied to the controller. */
    @androidx.compose.runtime.Composable
    private fun activePad(portrait: Boolean): org.opengamepad.ui.PadState? {
        val name = if (portrait) activePortrait else activeLandscape
        val layout = padLayouts.firstOrNull { it.portrait == portrait && it.name == name }
        return androidx.compose.runtime.remember(layout) { layout?.let { org.opengamepad.ui.PadState(it) } }
    }

    private fun activatePadLayout(portrait: Boolean, name: String) {
        if (portrait) activePortrait = name else activeLandscape = name
        prefs.setActiveLayout(portrait, name)
    }

    /** Edits [layout] in its own orientation; the screen turns back when the editor closes. */
    private fun openPadEditor(layout: org.opengamepad.ui.PadLayout) {
        requestedOrientation = if (layout.portrait) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        editingPad = org.opengamepad.ui.PadState(layout, editing = true)
    }

    private fun closePadEditor() {
        editingPad = null
        requestedOrientation = orientation.android
    }

    /** Saves an edited layout (new or existing, by name) and makes it the active one. */
    private fun savePadLayout(layout: org.opengamepad.ui.PadLayout) {
        padLayouts = padLayouts.filter { !(it.name == layout.name && it.portrait == layout.portrait) } + layout
        prefs.padLayouts = padLayouts
        activatePadLayout(layout.portrait, layout.name)
    }

    override fun onResume() {
        super.onResume()
        refreshShizuku()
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
        val hosts = if (active && hasBluetoothPermission()) {
            runCatching { bluetooth.pairedHosts().map { it.address to (it.name ?: it.address) } }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        return BluetoothPanel(
            active = active,
            status = status,
            pairedHosts = hosts,
            onStart = ::startBluetooth,
            onVisible = {
                discoverable.launch(
                    Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                        .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120),
                )
            },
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
     * Selects what the phone emulates over Bluetooth. The Switch profile also forwards
     * rumble to the phone's vibrator and shows the player number.
     */
    private fun useBluetoothProfile(id: String) {
        switchJobs.forEach { it.cancel() }
        switchJobs = emptyList()
        switchPlayer = 0
        bluetoothProfileId = id
        if (id != SwitchProProfile.ID) {
            bluetooth.profile = GenericGamepadProfile()
            restoreDeviceClass()
            return
        }
        applyGamepadDeviceClass()
        val current = bluetooth.profile as? SwitchProProfile ?: SwitchProProfile(switchAddress())
        bluetooth.profile = current
        switchJobs = listOf(
            lifecycleScope.launch { current.player.collect { switchPlayer = it } },
            lifecycleScope.launch {
                current.rumble.collect { on -> onFeedback(Feedback(if (on) 160 else 0, 0, 0)) }
            },
        )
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
        bluetooth.start()
    }

    private fun disableBluetooth() {
        restoreDeviceClass()
        prefs.bluetoothEnabled = false
        bluetooth.stop()
        BluetoothKeepAliveService.stop(this)
    }

    /** Looks for OpenGamepad companions and Switch sysmodules on the local network. */
    private fun searchLan() {
        searching = true
        lifecycleScope.launch {
            foundHosts = runCatching { org.opengamepad.net.Discovery.search() }
                .onFailure { android.util.Log.e("Discovery", "search failed", it) }
                .getOrDefault(emptyList())
            searching = false
            if (foundHosts.isEmpty()) toast(str(R.string.none_found))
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
        android.util.Log.i("MainActivity", "connect target: $raw")
        val target = ConnectTarget.parse(raw)
        if (target == null) {
            toast(str(R.string.bad_format, raw))
            return
        }
        if (!target.usb) prefs.lastTarget = "${target.hosts.first()}:${target.port}"
        connection.connect(target)
    }

    private fun onFeedback(feedback: Feedback) {
        // 255 = the host has no player numbers (Linux companion).
        if (feedback.ledNumber < 16) playerLed = feedback.ledNumber
        if (!rumbleOn) return
        val strength = maxOf(feedback.largeMotor, feedback.smallMotor)
        val vibrator = vibrator() ?: return
        if (strength == 0) {
            vibrator.cancel()
        } else if (vibrator.hasAmplitudeControl()) {
            vibrator.vibrate(VibrationEffect.createOneShot(RUMBLE_MAX_MS, strength.coerceIn(1, 255)))
        } else {
            vibrator.vibrate(VibrationEffect.createOneShot(RUMBLE_MAX_MS, VibrationEffect.DEFAULT_AMPLITUDE))
        }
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
     *   --es target IP:PORT | --ez usb true | --es macrosFile /data/local/tmp/macros.json
     */
    private fun applyTestExtras() {
        intent.getStringExtra("target")?.let(::connectTo)
        if (intent.getBooleanExtra("usb", false)) connection.connect(ConnectTarget.usb())
        intent.getStringExtra("macrosFile")?.let { path ->
            runCatching { applyMacros(MacroConfig.parse(java.io.File(path).readText()), save = false) }
                .onFailure { toast("Macro di test non caricate: ${it.message}") }
        }
        // Screenshots: open the controller, optionally with a wheel already shown.
        if (intent.getBooleanExtra("pad", false)) showPad = true
        intent.getStringExtra("radial")?.let { macros.openRadial(it) }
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
        shizukuState = shizuku.availability()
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
