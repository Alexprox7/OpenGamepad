package org.opengamepad.adb

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Offsets of linux/uhid.h (packed structs, native = little-endian order on Android). */
class UhidReceiverTest {
    private fun le(bytes: ByteArray) = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

    @Test
    fun create2Layout() {
        val descriptor = byteArrayOf(0x05, 0x01, 0x09, 0x05)
        val e = UhidReceiver.create2(descriptor)
        assertEquals(280 + descriptor.size, e.size)
        assertEquals(11, le(e).getInt(0)) // UHID_CREATE2
        assertEquals("OpenGamepad", String(e, 4, 11))
        assertEquals(descriptor.size.toShort(), le(e).getShort(260)) // rd_size
        assertEquals(0x05.toShort(), le(e).getShort(262)) // bus
        assertArrayEquals(descriptor, e.copyOfRange(280, e.size)) // rd_data
    }

    @Test
    fun input2Layout() {
        val report = byteArrayOf(1, 2, 3)
        val e = UhidReceiver.input2(report)
        assertEquals(12, le(e).getInt(0)) // UHID_INPUT2
        assertEquals(3.toShort(), le(e).getShort(4))
        assertArrayEquals(report, e.copyOfRange(6, e.size))
    }
}
