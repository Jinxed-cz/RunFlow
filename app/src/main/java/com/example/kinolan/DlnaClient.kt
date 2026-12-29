package com.example.kinolan

import android.content.Context
import android.net.wifi.WifiManager
import com.example.data.local.DlnaServerEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.URI
import java.text.Collator
import java.util.Locale
import java.util.concurrent.TimeUnit

object KinoNetwork {
    /**
     * Shared OkHttpClient singleton with ConnectionPool for ExoPlayer & DLNA SOAP calls.
     */
    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}

data class DlnaMediaItem(
    val id: String,
    val title: String,
    val isFolder: Boolean,
    val mediaUrl: String? = null,
    val mimeType: String? = null,
    val sizeBytes: Long = 0L,
    val durationText: String? = null,
    val subtitleUrl: String? = null,
)

object DlnaClient {
    private val czechCollator = Collator.getInstance(Locale.forLanguageTag("cs-CZ")).apply {
        strength = Collator.PRIMARY
    }

    /**
     * SSDP multicast discovery for UPnP/DLNA MediaServers (prioritizes Serviio).
     */
    suspend fun discoverServers(context: Context, timeoutMs: Int = 3500): List<DlnaServerEntity> =
        withContext(Dispatchers.IO) {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val lock = wifiManager?.createMulticastLock("runflow_kinolan_ssdp")?.apply {
                setReferenceCounted(false)
                runCatching { acquire() }
            }
            val foundLocations = linkedSetOf<String>()
            try {
                val msg = (
                    "M-SEARCH * HTTP/1.1\r\n" +
                        "HOST: 239.255.255.250:1900\r\n" +
                        "MAN: \"ssdp:discover\"\r\n" +
                        "MX: 2\r\n" +
                        "ST: urn:schemas-upnp-org:service:ContentDirectory:1\r\n\r\n"
                    ).toByteArray(Charsets.UTF_8)

                DatagramSocket().use { socket ->
                    socket.soTimeout = 700
                    val group = InetAddress.getByName("239.255.255.250")
                    val packet = DatagramPacket(msg, msg.size, group, 1900)
                    runCatching { socket.send(packet) }
                    val endAt = System.currentTimeMillis() + timeoutMs
                    val buf = ByteArray(4096)
                    while (System.currentTimeMillis() < endAt) {
                        val resp = DatagramPacket(buf, buf.size)
                        val received = runCatching { socket.receive(resp) }.isSuccess
                        if (!received) continue
                        val text = String(resp.data, 0, resp.length, Charsets.UTF_8)
                        val locLine = text.lines().firstOrNull { it.startsWith("LOCATION:", ignoreCase = true) }
                        locLine?.substringAfter(":")?.trim()?.let { foundLocations.add(it) }
                    }
                }
            } finally {
                runCatching { if (lock?.isHeld == true) lock.release() }
            }

            val servers = foundLocations.mapNotNull { loc ->
                runCatching { fetchServerDescription(loc, isManual = false) }.getOrNull()
            }
            servers.sortedWith(
                compareByDescending<DlnaServerEntity> { it.name.contains("serviio", ignoreCase = true) }
                    .thenBy { it.name.lowercase() }
            )
        }

    suspend fun fetchServerDescription(urlInput: String, isManual: Boolean): DlnaServerEntity? =
        withContext(Dispatchers.IO) {
            val normalized = when {
                urlInput.startsWith("http://") || urlInput.startsWith("https://") -> urlInput.trim()
                else -> "http://${urlInput.trim()}"
            }
            val req = Request.Builder().url(normalized).build()
            val xml = KinoNetwork.okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                resp.body?.string() ?: return@withContext null
            }

            var friendlyName = ""
            var controlPath = ""
            var inContentDir = false

            runCatching {
                val parser = XmlPullParserFactory.newInstance().newPullParser()
                parser.setInput(StringReader(xml))
                var event = parser.eventType
                var tag = ""
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> tag = parser.name
                        XmlPullParser.TEXT -> {
                            val txt = parser.text.trim()
                            if (txt.isNotEmpty()) {
                                when {
                                    tag.equals("friendlyName", true) && friendlyName.isEmpty() -> friendlyName = txt
                                    tag.equals("serviceType", true) && txt.contains("ContentDirectory", true) -> inContentDir = true
                                    tag.equals("controlURL", true) && inContentDir && controlPath.isEmpty() -> {
                                        controlPath = txt
                                        inContentDir = false
                                    }
                                }
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            if (parser.name.equals("service", true)) inContentDir = false
                            tag = ""
                        }
                    }
                    event = parser.next()
                }
            }

            if (controlPath.isEmpty()) return@withContext null
            val baseUri = URI(normalized)
            val resolvedControl = runCatching { baseUri.resolve(controlPath).toString() }.getOrDefault(normalized)
            val origin = "${baseUri.scheme}://${baseUri.host}" + if (baseUri.port > 0) ":${baseUri.port}" else ""
            DlnaServerEntity(
                name = friendlyName.ifBlank { baseUri.host ?: "DLNA Server" },
                baseUrl = origin,
                controlUrl = resolvedControl,
                isManual = isManual,
            )
        }

    suspend fun browseFolder(controlUrl: String, objectId: String): Result<List<DlnaMediaItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val soap = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                      <s:Body>
                        <u:Browse xmlns:u="urn:schemas-upnp-org:service:ContentDirectory:1">
                          <ObjectID>$objectId</ObjectID>
                          <BrowseFlag>BrowseDirectChildren</BrowseFlag>
                          <Filter>*</Filter>
                          <StartingIndex>0</StartingIndex>
                          <RequestedCount>300</RequestedCount>
                          <SortCriteria></SortCriteria>
                        </u:Browse>
                      </s:Body>
                    </s:Envelope>
                """.trimIndent()

                val body = soap.toRequestBody("text/xml; charset=\"utf-8\"".toMediaType())
                val req = Request.Builder()
                    .url(controlUrl)
                    .header("SOAPACTION", "\"urn:schemas-upnp-org:service:ContentDirectory:1#Browse\"")
                    .post(body)
                    .build()

                val responseXml = KinoNetwork.okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    resp.body?.string().orEmpty()
                }
                val didl = extractResultTag(responseXml)
                parseDidlLite(didl)
            }
        }

    private fun extractResultTag(soapXml: String): String {
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(soapXml))
        var event = parser.eventType
        var inside = false
        val sb = StringBuilder()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> if (parser.name.equals("Result", true)) inside = true
                XmlPullParser.TEXT -> if (inside) sb.append(parser.text)
                XmlPullParser.END_TAG -> if (parser.name.equals("Result", true)) inside = false
            }
            event = parser.next()
        }
        return sb.toString()
    }

    /**
     * Parses DIDL-Lite XML sorting folders first and then files using Czech collation.
     */
    fun parseDidlLite(didlXml: String): List<DlnaMediaItem> {
        if (didlXml.isBlank()) return emptyList()
        val items = mutableListOf<DlnaMediaItem>()
        runCatching {
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(StringReader(didlXml))
            var event = parser.eventType
            var id = ""
            var title = ""
            var isFolder = false
            var inEntry = false
            var mediaUrl: String? = null
            var mime: String? = null
            var sizeBytes = 0L
            var durationText: String? = null
            var subtitleUrl: String? = null
            var curTag = ""
            var curResProtocol = ""
            var curResSize = 0L
            var curResDuration: String? = null

            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val n = parser.name
                        curTag = n
                        if (n.equals("container", true) || n.equals("item", true)) {
                            inEntry = true
                            isFolder = n.equals("container", true)
                            id = parser.getAttributeValue(null, "id").orEmpty()
                            title = ""
                            mediaUrl = null
                            mime = null
                            sizeBytes = 0L
                            durationText = null
                            subtitleUrl = null
                        } else if (inEntry && n.equals("res", true)) {
                            curResProtocol = parser.getAttributeValue(null, "protocolInfo").orEmpty()
                            curResSize = parser.getAttributeValue(null, "size")?.toLongOrNull() ?: 0L
                            curResDuration = parser.getAttributeValue(null, "duration")
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inEntry) {
                            val txt = parser.text.trim()
                            if (txt.isNotEmpty()) {
                                when {
                                    curTag.endsWith("title", true) -> title += txt
                                    curTag.equals("res", true) -> {
                                        val isSub = curResProtocol.contains("text/", true) ||
                                            txt.endsWith(".srt", true) || txt.endsWith(".vtt", true)
                                        if (isSub && subtitleUrl == null) {
                                            subtitleUrl = txt
                                        } else if (mediaUrl == null && !isSub) {
                                            mediaUrl = txt
                                            mime = curResProtocol.split(":").getOrNull(2)?.takeIf { it != "*" }
                                            sizeBytes = curResSize
                                            durationText = curResDuration
                                        }
                                    }
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val n = parser.name
                        if ((n.equals("container", true) || n.equals("item", true)) && inEntry) {
                            if (id.isNotEmpty() && title.isNotEmpty() && (isFolder || mediaUrl != null)) {
                                items.add(
                                    DlnaMediaItem(
                                        id = id,
                                        title = title.trim(),
                                        isFolder = isFolder,
                                        mediaUrl = mediaUrl,
                                        mimeType = mime,
                                        sizeBytes = sizeBytes,
                                        durationText = durationText,
                                        subtitleUrl = subtitleUrl,
                                    )
                                )
                            }
                            inEntry = false
                        }
                        curTag = ""
                    }
                }
                event = parser.next()
            }
        }
        return items.sortedWith(
            compareByDescending<DlnaMediaItem> { it.isFolder }
                .thenComparator { a, b -> czechCollator.compare(a.title, b.title) }
        )
    }
}
