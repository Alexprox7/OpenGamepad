package org.opengamepad.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.opengamepad.STORE
import java.net.HttpURLConnection
import java.net.URL

/** Where a new version is found. It is never read from the network: the file below only tells that there is one. */
val UPDATE_PAGE = if (STORE) "https://play.google.com/store/apps/details?id=org.opengamepad" else "https://github.com/Alexprox7/OpenGamepad/releases/latest"

class Update(val version: String, val news: String)

/**
 * New versions, from a small file on the project's site. The request carries nothing about the phone or the user.
 * {"github": {"version": "1.9.0", "news": {"en": "…", "it": "…"}}, "play": {…}}
 */
object Updates {
    private const val FILE = "https://alexprox7.github.io/opengamepad/version.json"
    private const val MAX_BYTES = 32 * 1024
    private const val DAY = 24 * 60 * 60 * 1000L

    /** Null when the phone is offline or the site does not answer: the next start tries again. */
    suspend fun fetch(address: String = FILE): String? = withContext(Dispatchers.IO) {
        runCatching {
            val link = URL(address).openConnection() as HttpURLConnection
            try {
                link.connectTimeout = 5000
                link.readTimeout = 5000
                link.setRequestProperty("User-Agent", "OpenGamepad")
                if (link.responseCode != 200) return@runCatching null
                val bytes = link.inputStream.use { input ->
                    val buffer = java.io.ByteArrayOutputStream()
                    val part = ByteArray(4096)
                    while (true) {
                        val read = input.read(part)
                        if (read < 0) break
                        buffer.write(part, 0, read)
                        if (buffer.size() > MAX_BYTES) return@runCatching null
                    }
                    buffer.toByteArray()
                }
                String(bytes, Charsets.UTF_8)
            } finally {
                link.disconnect()
            }
        }.getOrNull()
    }

    /** What [store] offers beyond [installed], told in [language] or else in English. */
    fun read(json: String, store: String, language: String, installed: String): Update? = runCatching {
        val entry = JSONObject(json).getJSONObject(store)
        val version = entry.getString("version")
        if (!newer(version, installed)) return null
        val news = entry.optJSONObject("news")
        Update(version, (news?.optString(language).orEmpty().ifEmpty { news?.optString("en").orEmpty() }).take(160))
    }.getOrNull()

    fun newer(version: String, than: String): Boolean {
        val a = numbers(version) ?: return false
        val b = numbers(than) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val order = a.getOrElse(i) { 0 }.compareTo(b.getOrElse(i) { 0 })
            if (order != 0) return order > 0
        }
        return false
    }

    private fun numbers(version: String): List<Int>? =
        if (Regex("""\d{1,4}(\.\d{1,4}){0,3}""").matches(version)) version.split('.').map { it.toInt() } else null

    /** Whether [days] have gone by since [last]; a clock moved back does not stop the checks. */
    fun due(now: Long, last: String, days: Int): Boolean = last.toLongOrNull()?.let { now - it !in 0 until days * DAY } ?: true
}
