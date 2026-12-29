package com.example.kinolan

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.nio.charset.Charset

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

object SubtitleUtils {
    val supportedEncodings = listOf("UTF-8", "windows-1250", "ISO-8859-2", "windows-1251", "UTF-16")

    suspend fun loadFromUrl(url: String, encoding: String): List<SubtitleCue> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(url).build()
                val bytes = KinoNetwork.okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext emptyList()
                    resp.body?.bytes() ?: return@withContext emptyList()
                }
                decodeAndParse(bytes, encoding)
            }.getOrDefault(emptyList())
        }

    fun decodeAndParse(bytes: ByteArray, encoding: String): List<SubtitleCue> {
        val cs = runCatching { Charset.forName(encoding) }.getOrDefault(Charsets.UTF_8)
        val raw = String(bytes, cs).removePrefix("\uFEFF")
        return parseSrtOrVtt(raw)
    }

    fun parseSrtOrVtt(content: String): List<SubtitleCue> {
        val normalized = content.replace("\r\n", "\n").replace('\r', '\n')
        val blocks = normalized.split(Regex("\n\\s*\n"))
        val cues = mutableListOf<SubtitleCue>()
        val timeRegex = Regex("(\\d{1,2}:)?(\\d{2}):(\\d{2})[,.](\\d{3})\\s*-->\\s*(\\d{1,2}:)?(\\d{2}):(\\d{2})[,.](\\d{3})")

        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            val matchIdx = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
            if (matchIdx < 0) continue
            val m = timeRegex.find(lines[matchIdx]) ?: continue
            val startMs = toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
            val endMs = toMs(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8])
            val text = lines.drop(matchIdx + 1)
                .joinToString("\n")
                .replace(Regex("<[^>]+>"), "")
                .trim()
            if (text.isNotEmpty() && endMs > startMs) {
                cues.add(SubtitleCue(startMs, endMs, text))
            }
        }
        return cues
    }

    private fun toMs(hoursPart: String, min: String, sec: String, ms: String): Long {
        val h = hoursPart.removeSuffix(":").toLongOrNull() ?: 0L
        val m = min.toLongOrNull() ?: 0L
        val s = sec.toLongOrNull() ?: 0L
        val mil = ms.toLongOrNull() ?: 0L
        return h * 3600_000L + m * 60_000L + s * 1000L + mil
    }

    fun activeText(cues: List<SubtitleCue>, positionMs: Long): String? {
        if (cues.isEmpty()) return null
        return cues.firstOrNull { positionMs in it.startMs..it.endMs }?.text
    }
}
