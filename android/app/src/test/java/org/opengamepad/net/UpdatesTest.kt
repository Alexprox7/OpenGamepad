package org.opengamepad.net

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    private val file = """{"github": {"version": "1.10.0", "news": {"en": "New", "es": "Nuevo"}}, "play": {"version": "1.9.0"}}"""

    @Test fun `numbers are compared as numbers`() {
        assertTrue(Updates.newer("1.10.0", "1.9.3"))
        assertTrue(Updates.newer("2", "1.9.3"))
        assertFalse(Updates.newer("1.9.0", "1.9"))
        assertFalse(Updates.newer("1.8.0", "1.9.0"))
        assertFalse(Updates.newer("1.99-beta", "1.9.0"))
        assertFalse(Updates.newer("99999999999", "1.9.0"))
    }

    @Test fun `each store has its own version, told in the language of the app`() {
        assertEquals("Nuevo", Updates.read(file, "github", "es", "1.9.0")!!.news)
        assertEquals("New", Updates.read(file, "github", "ja", "1.9.0")!!.news)
        assertNull(Updates.read(file, "play", "es", "1.9.0"))
        assertEquals("", Updates.read(file, "play", "es", "1.8.0")!!.news)
    }

    @Test fun `a broken file says nothing`() {
        for (bad in listOf("", "<html>", "[]", "{}", """{"github": 3}""", """{"github": {"version": {}}}""")) assertNull(Updates.read(bad, "github", "en", "1.0"))
    }

    @Test fun `waits for the days to go by`() {
        val day = 24 * 60 * 60 * 1000L
        assertTrue(Updates.due(day, "", 1))
        assertFalse(Updates.due(day * 6, "0", 7))
        assertTrue(Updates.due(day * 7, "0", 7))
        assertTrue("clock moved back", Updates.due(0, "$day", 1))
    }

    @Test fun `reads the file, and nothing else`() {
        val server = java.net.ServerSocket(0, 5, java.net.InetAddress.getLoopbackAddress())
        val site = "http://127.0.0.1:${server.localPort}"
        kotlin.concurrent.thread(isDaemon = true) {
            repeat(3) {
                server.accept().use { client ->
                    val request = client.getInputStream().bufferedReader()
                    val path = request.readLine().split(' ')[1]
                    while (request.readLine().isNotEmpty()) Unit
                    val body = if (path == "/huge") "x".repeat(40_000) else file
                    client.getOutputStream().write("HTTP/1.1 ${if (path == "/missing") 404 else 200} -\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body".toByteArray())
                }
            }
        }
        runBlocking {
            assertEquals(file, Updates.fetch("$site/ok"))
            assertNull(Updates.fetch("$site/missing"))
            assertNull(Updates.fetch("$site/huge"))
        }
        server.close()
        runBlocking { assertNull("offline", Updates.fetch("$site/ok")) }
    }
}
