package com.example.radio

import com.example.kinolan.KinoNetwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder

data class RadioStation(
    val uuid: String,
    val name: String,
    val streamUrl: String,
    val faviconUrl: String = "",
    val country: String = "",
    val tags: String = "",
    val bitrate: Int = 0,
    val codec: String = "",
)

/**
 * Lightweight Radio Browser API client (zero API key required).
 * Queries de1 mirror first, falling back to at1 / nl1 mirrors automatically.
 */
object RadioBrowserClient {
    private val mirrors = listOf(
        "https://de1.api.radio-browser.info",
        "https://at1.api.radio-browser.info",
        "https://nl1.api.radio-browser.info",
    )

    suspend fun fetchTopCzech(limit: Int = 35): Result<List<RadioStation>> =
        query("/json/stations/search?countrycode=CZ&hidebroken=true&order=clickcount&reverse=true&limit=$limit")

    suspend fun searchByName(rawQuery: String, limit: Int = 35): Result<List<RadioStation>> {
        val q = rawQuery.trim()
        if (q.isEmpty()) return fetchTopCzech(limit)
        val encoded = URLEncoder.encode(q, "UTF-8")
        return query("/json/stations/search?name=$encoded&hidebroken=true&order=clickcount&reverse=true&limit=$limit")
    }

    suspend fun searchByTag(tag: String, limit: Int = 35): Result<List<RadioStation>> {
        val encoded = URLEncoder.encode(tag.trim().lowercase(), "UTF-8")
        return query("/json/stations/search?tag=$encoded&hidebroken=true&order=clickcount&reverse=true&limit=$limit")
    }

    private suspend fun query(path: String): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (base in mirrors) {
            try {
                val request = Request.Builder()
                    .url("$base$path")
                    .header("User-Agent", "RunFlow/1.0 (Android)")
                    .header("Accept", "application/json")
                    .get()
                    .build()

                val stations = KinoNetwork.okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code}")
                    }
                    val body = resp.body?.string().orEmpty()
                    parseStations(body)
                }
                return@withContext Result.success(stations)
            } catch (t: Throwable) {
                lastError = t
            }
        }
        Result.failure(lastError ?: IllegalStateException("Radio Browser API unavailable"))
    }

    private fun parseStations(json: String): List<RadioStation> {
        if (json.isBlank()) return emptyList()
        val arr = JSONArray(json)
        val result = ArrayList<RadioStation>(arr.length())
        val seenUrls = HashSet<String>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val resolved = obj.optString("url_resolved").trim()
            val fallback = obj.optString("url").trim()
            val streamUrl = resolved.ifBlank { fallback }
            if (streamUrl.isBlank() || (!streamUrl.startsWith("http://") && !streamUrl.startsWith("https://"))) {
                continue
            }
            val name = obj.optString("name").trim().replace(Regex("\\s+"), " ")
            if (name.isBlank()) continue
            if (!seenUrls.add(streamUrl)) continue

            val uuid = obj.optString("stationuuid").trim().ifBlank { streamUrl.hashCode().toString() }
            val favicon = obj.optString("favicon").trim().takeIf {
                it.startsWith("http://") || it.startsWith("https://")
            }.orEmpty()
            val tags = obj.optString("tags")
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(3)
                .joinToString(" • ")
            result.add(
                RadioStation(
                    uuid = uuid,
                    name = name,
                    streamUrl = streamUrl,
                    faviconUrl = favicon,
                    country = obj.optString("countrycode").trim().ifBlank { obj.optString("country").trim() },
                    tags = tags,
                    bitrate = obj.optInt("bitrate", 0),
                    codec = obj.optString("codec").trim().uppercase(),
                )
            )
        }
        return result
    }
}
