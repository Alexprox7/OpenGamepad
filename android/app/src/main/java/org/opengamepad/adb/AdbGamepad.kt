package org.opengamepad.adb

import android.content.Context
import android.util.Log
import dadb.AdbKeyPair
import dadb.AdbStream
import dadb.Dadb
import dadb.SyncResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okio.source
import org.opengamepad.bt.GenericGamepadProfile
import org.opengamepad.bt.HidDescriptor
import org.opengamepad.protocol.ControllerState
import java.io.File
import java.util.concurrent.Executors

/**
 * Phone as a gamepad of an Android TV / Fire TV through ADB debugging, for hosts whose
 * Bluetooth menu does not list phones (Fire OS). Pushes this APK to the TV and runs
 * [UhidReceiver] there; the reports are the same as the Bluetooth generic profile.
 */
class AdbGamepad(private val context: Context) {

    sealed interface State {
        data object Off : State
        data class Connecting(val host: String) : State
        data class Connected(val host: String) : State
        data class Failed(val reason: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Off)
    val state: StateFlow<State> = _state

    private val profile = GenericGamepadProfile()
    // One thread: the connection is set up and every report is written in order, off the UI thread.
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile private var dadb: Dadb? = null
    @Volatile private var stream: AdbStream? = null

    /** [host] is the TV's address, with an optional port (5555 by default). */
    fun connect(host: String) {
        disconnect()
        _state.value = State.Connecting(host)
        executor.execute {
            try {
                open(host)
            } catch (e: Exception) {
                Log.w(TAG, "adb $host", e)
                close(stream, dadb)
                // Superseded by disconnect() or another connect(): keep that state.
                if (_state.value == State.Connecting(host)) _state.value = State.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    private fun open(target: String) {
        val host = target.substringBefore(':').trim()
        val port = target.substringAfter(':', "").toIntOrNull() ?: 5555
        // The first time, the TV asks to allow this phone's key ("Always allow").
        val d = Dadb.create(host, port, keyPair(), connectTimeout = 5000)
        dadb = d
        val apk = File(context.applicationInfo.sourceDir)
        // The push is slow (~250 KB/s): skip it when this version is already on the TV.
        val size = d.shell("stat -c %s $REMOTE_APK").output.trim()
        if (size != apk.length().toString()) {
            // Explicit mode: dadb reads it with java.nio attributes that Android lacks.
            val pushed = d.push(apk.source(), REMOTE_APK, 420, apk.lastModified())
            if (pushed is SyncResult.Failure) error(pushed.reason)
        }
        val s = d.open("exec:CLASSPATH=$REMOTE_APK app_process / ${UhidReceiver::class.java.name}")
        stream = s
        write(HidDescriptor.DESCRIPTOR)
        val answer = s.source.readUtf8Line() ?: "receiver closed"
        if (answer != "ready") error(answer.removePrefix("error: "))
        if (dadb !== d) return // disconnected meanwhile
        profile.attach { id, data -> runCatching { write(byteArrayOf(id.toByte()) + data) }.isSuccess }
        _state.value = State.Connected(host)
        // Ends when the TV closes the stream (receiver stopped, TV off, network lost).
        Thread {
            runCatching { while (!s.source.exhausted()) s.source.skip(s.source.buffer.size) }
            if (stream === s) {
                profile.detach()
                _state.value = State.Failed("$host: connection closed")
            }
        }.start()
    }

    private fun write(frame: ByteArray) {
        val sink = stream?.sink ?: return
        sink.writeShort(frame.size).write(frame).flush()
    }

    /** Generated once and kept: the TV remembers it after "Always allow". */
    private fun keyPair(): AdbKeyPair {
        val private = File(context.filesDir, "adbkey")
        val public = File(context.filesDir, "adbkey.pub")
        if (!private.exists() || !public.exists()) AdbKeyPair.generate(private, public)
        return AdbKeyPair.read(private, public)
    }

    fun send(state: ControllerState) {
        if (stream != null) executor.execute { profile.onState(state) }
    }

    fun sendKeys(modifiers: Int, keys: List<Int>) {
        if (stream != null) executor.execute { profile.onKeys(modifiers, keys) }
    }

    fun disconnect() {
        if (_state.value == State.Off) return
        _state.value = State.Off
        val s = stream
        val d = dadb
        // Closing the socket also unblocks a connect still waiting on the TV.
        Thread { close(s, d) }.start()
    }

    private fun close(s: AdbStream?, d: Dadb?) {
        if (stream === s) stream = null
        if (dadb === d) dadb = null
        if (stream == null) profile.detach()
        runCatching { s?.close() }
        runCatching { d?.close() }
    }

    companion object {
        private const val TAG = "AdbGamepad"
        private const val REMOTE_APK = "/data/local/tmp/opengamepad-${org.opengamepad.BuildConfig.VERSION_CODE}.apk"
    }
}
