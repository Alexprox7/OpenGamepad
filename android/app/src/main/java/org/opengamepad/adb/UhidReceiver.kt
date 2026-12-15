package org.opengamepad.adb

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.system.exitProcess

/**
 * Runs on the TV, started by [AdbGamepad] through ADB as the shell user:
 * `CLASSPATH=<this apk> app_process / org.opengamepad.adb.UhidReceiver`.
 * Creates a virtual HID gamepad with /dev/uhid (the shell user may open it), so every app on
 * the TV sees a real controller. Reads from stdin frames of [u16 length][bytes]: the first is
 * the HID report descriptor, the next ones input reports (report id first). EOF removes it.
 * Uses no Android context: only the kernel interface.
 */
object UhidReceiver {
    private const val UHID_DESTROY = 1
    private const val UHID_CREATE2 = 11
    private const val UHID_INPUT2 = 12
    private const val BUS_BLUETOOTH: Short = 0x05

    @JvmStatic
    fun main(args: Array<String>) {
        val input = DataInputStream(BufferedInputStream(System.`in`))
        val fd = try {
            Os.open("/dev/uhid", OsConstants.O_RDWR, 0)
        } catch (e: ErrnoException) {
            println("error: /dev/uhid: ${e.message}")
            exitProcess(1)
        }
        try {
            val create = create2(readFrame(input))
            Os.write(fd, create, 0, create.size)
        } catch (e: Exception) {
            println("error: ${e.message}")
            exitProcess(1)
        }
        println("ready")
        System.out.flush()
        // The kernel queues start/open/output events: read them so the queue never fills.
        thread(isDaemon = true) {
            val buf = ByteArray(4380)
            runCatching { while (true) Os.read(fd, buf, 0, buf.size) }
        }
        try {
            while (true) {
                val event = input2(readFrame(input))
                Os.write(fd, event, 0, event.size)
            }
        } catch (_: EOFException) {
        } catch (_: ErrnoException) {
        }
        runCatching { Os.write(fd, event(UHID_DESTROY, 0).array(), 0, 4) }
        Os.close(fd)
        exitProcess(0)
    }

    private fun readFrame(input: DataInputStream) = ByteArray(input.readUnsignedShort()).also(input::readFully)

    /** struct uhid_create2_req (linux/uhid.h), packed, after the u32 type. */
    fun create2(descriptor: ByteArray): ByteArray {
        val buf = event(UHID_CREATE2, 256 + 2 + 2 + 4 * 4 + descriptor.size)
        buf.put("OpenGamepad".toByteArray().copyOf(128)) // name
        buf.put(ByteArray(64 + 64)) // phys, uniq
        buf.putShort(descriptor.size.toShort())
        buf.putShort(BUS_BLUETOOTH)
        buf.putInt(0) // vendor
        buf.putInt(0) // product
        buf.putInt(0) // version
        buf.putInt(0) // country
        buf.put(descriptor)
        return buf.array()
    }

    /** struct uhid_input2_req: u16 size, then the report. */
    fun input2(report: ByteArray): ByteArray =
        event(UHID_INPUT2, 2 + report.size).putShort(report.size.toShort()).put(report).array()

    private fun event(type: Int, payload: Int): ByteBuffer =
        ByteBuffer.allocate(4 + payload).order(ByteOrder.nativeOrder()).putInt(type)
}
