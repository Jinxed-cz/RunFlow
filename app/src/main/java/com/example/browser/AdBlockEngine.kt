package com.example.browser

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class AdBlockListSource(
    val id: String,
    val name: String,
    val url: String,
)

data class AdBlockUiState(
    val enabled: Boolean = true,
    val isUpdating: Boolean = false,
    val ruleCount: Int = 0,
    val blockedSessionCount: Int = 0,
    val lastUpdatedMillis: Long = 0L,
    val lastStatus: String = "",
)

/**
 * Lightweight, auto-updating AdBlock domain filter engine combining popular open lists
 * (EasyList, EasyPrivacy, AdGuard DNS Filter, Peter Lowe's List, StevenBlack Unified Hosts).
 * Cached locally in filesDir/adblock/ and auto-refreshed every 7 days.
 */
class AdBlockEngine(private val context: Context) {
    private val cacheDir = File(context.filesDir, "adblock").apply { mkdirs() }
    private val cacheFile = File(cacheDir, "combined_domains.txt")
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    val sources = listOf(
        AdBlockListSource("easylist", "EasyList", "https://easylist.to/easylist/easylist.txt"),
        AdBlockListSource("easyprivacy", "EasyPrivacy", "https://easylist.to/easylist/easyprivacy.txt"),
        AdBlockListSource("adguard_dns", "AdGuard DNS", "https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt"),
        AdBlockListSource("peter_lowe", "Peter Lowe", "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext"),
        AdBlockListSource("stevenblack", "StevenBlack Hosts", "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts"),
    )

    // Baseline built-in ad/tracker domains active immediately before first network sync
    private val builtInBaseline = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "google-analytics.com",
        "googletagmanager.com", "googletagservices.com", "adservice.google.com", "pagead2.googlesyndication.com",
        "adnxs.com", "adsrvr.org", "criteo.com", "criteo.net", "taboola.com", "outbrain.com",
        "scorecardresearch.com", "quantserve.com", "pubmatic.com", "rubiconproject.com",
        "openx.net", "casalemedia.com", "advertising.com", "popads.net", "popcash.net",
        "propellerads.com", "adcolony.com", "unityads.unity3d.com", "applovin.com",
        "smartadserver.com", "moatads.com", "zedo.com", "exoclick.com", "mgid.com",
        "hotjar.com", "mixpanel.com", "amplitude.com", "seznam.cz.ad", "imedia.cz",
        "hit.gemius.pl", "gacz.hit.gemius.pl", "ssp.imedia.cz", "i.imedia.cz",
    )

    @Volatile
    private var blockedDomains: Set<String> = builtInBaseline
    private val blockedCounter = AtomicInteger(0)

    private val _state = MutableStateFlow(AdBlockUiState(ruleCount = builtInBaseline.size))
    val state: StateFlow<AdBlockUiState> = _state.asStateFlow()

    suspend fun loadCachedAndAutoUpdateIfNeeded(
        enabled: Boolean,
        lastUpdatedMillis: Long,
        onUpdatedTimestamp: suspend (Long) -> Unit,
    ) {
        _state.update { it.copy(enabled = enabled, lastUpdatedMillis = lastUpdatedMillis) }
        withContext(Dispatchers.IO) {
            if (cacheFile.exists() && cacheFile.length() > 100) {
                val loaded = runCatching {
                    cacheFile.bufferedReader().useLines { lines ->
                        lines.map { it.trim() }.filter { it.isNotEmpty() }.toHashSet()
                    }
                }.getOrDefault(emptySet())
                if (loaded.isNotEmpty()) {
                    blockedDomains = loaded + builtInBaseline
                    _state.update { it.copy(ruleCount = blockedDomains.size) }
                }
            }
        }
        val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
        if (System.currentTimeMillis() - lastUpdatedMillis > sevenDaysMs || !cacheFile.exists()) {
            updateAllLists(onUpdatedTimestamp)
        }
    }

    fun setEnabled(enabled: Boolean) {
        _state.update { it.copy(enabled = enabled) }
    }

    suspend fun updateAllLists(onUpdatedTimestamp: suspend (Long) -> Unit) {
        if (_state.value.isUpdating) return
        _state.update { it.copy(isUpdating = true, lastStatus = "Stahuji seznamy…") }

        val merged = HashSet<String>(builtInBaseline)
        var okLists = 0

        withContext(Dispatchers.IO) {
            for (src in sources) {
                runCatching {
                    val req = Request.Builder().url(src.url).header("User-Agent", "RunFlow/1.0").build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body ?: return@use
                            body.byteStream().bufferedReader().useLines { lines ->
                                parseFilterLinesInto(lines, merged, maxNewPerList = 15_000)
                            }
                            okLists++
                        }
                    }
                }
            }

            if (okLists > 0) {
                runCatching {
                    cacheFile.bufferedWriter().use { writer ->
                        merged.forEach { d ->
                            writer.write(d)
                            writer.newLine()
                        }
                    }
                }
                blockedDomains = merged
                val now = System.currentTimeMillis()
                onUpdatedTimestamp(now)
                _state.update {
                    it.copy(
                        isUpdating = false,
                        ruleCount = merged.size,
                        lastUpdatedMillis = now,
                        lastStatus = "OK ($okLists/${sources.size})",
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        isUpdating = false,
                        lastStatus = "Offline — použit lokální seznam",
                    )
                }
            }
        }
    }

    private fun parseFilterLinesInto(lines: Sequence<String>, out: MutableSet<String>, maxNewPerList: Int) {
        var added = 0
        for (raw in lines) {
            if (added >= maxNewPerList) break
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("!") || line.startsWith("#") || line.startsWith("[")) continue

            val domain: String? = when {
                // Adblock syntax: ||domain.com^
                line.startsWith("||") -> {
                    val after = line.removePrefix("||")
                    val cut = after.indexOfAny(charArrayOf('^', '/', '$', ' '))
                    val candidate = if (cut >= 0) after.substring(0, cut) else after
                    if (!candidate.contains('*') && candidate.contains('.')) candidate else null
                }
                // Hosts syntax: 0.0.0.0 domain.com or 127.0.0.1 domain.com
                line.startsWith("0.0.0.0 ") || line.startsWith("127.0.0.1 ") -> {
                    val spaceIdx = line.indexOf(' ')
                    if (spaceIdx > 0 && spaceIdx < line.length - 1) {
                        val rest = line.substring(spaceIdx + 1).trimStart()
                        val endIdx = rest.indexOfFirst { it == ' ' || it == '\t' || it == '#' }
                        val host = if (endIdx >= 0) rest.substring(0, endIdx) else rest
                        host.takeIf { it != "localhost" && it.contains('.') }
                    } else null
                }
                else -> null
            }

            if (domain != null && isSafeBlockableDomain(domain)) {
                if (out.add(domain.lowercase())) added++
            }
        }
    }

    // Never accidentally break core video playback, player init, or auth hosts
    private fun isSafeBlockableDomain(domain: String): Boolean {
        val d = domain.lowercase()
        if (d.length < 4 || d.length > 120) return false
        if (isProtectedHost(d)) return false
        return true
    }

    private fun isProtectedHost(host: String): Boolean {
        return host == "youtube.com" || host.endsWith(".youtube.com") ||
            host == "youtube-nocookie.com" || host.endsWith(".youtube-nocookie.com") ||
            host == "youtu.be" || host.endsWith(".youtu.be") ||
            host == "googlevideo.com" || host.endsWith(".googlevideo.com") ||
            host == "ytimg.com" || host.endsWith(".ytimg.com") ||
            host == "ggpht.com" || host.endsWith(".ggpht.com") ||
            host == "gstatic.com" || host.endsWith(".gstatic.com") ||
            host == "googleapis.com" || host.endsWith(".googleapis.com") ||
            host == "googleusercontent.com" || host.endsWith(".googleusercontent.com") ||
            host == "play.google.com" ||
            host == "accounts.google.com" ||
            host == "www.google.com"
    }

    /**
     * Zero-allocation fast host extraction for WebView shouldInterceptRequest hot path.
     */
    private fun extractHostFast(url: String): String? {
        val schemeEnd = url.indexOf("://")
        val start = if (schemeEnd >= 0) schemeEnd + 3 else return null
        var end = url.length
        for (i in start until url.length) {
            val c = url[i]
            if (c == '/' || c == '?' || c == '#' || c == ':') {
                end = i
                break
            }
        }
        if (end <= start) return null
        val host = url.substring(start, end).lowercase()
        val at = host.lastIndexOf('@')
        return if (at >= 0) host.substring(at + 1) else host
    }

    fun shouldBlock(url: String): Boolean {
        if (!_state.value.enabled) return false
        val host = extractHostFast(url) ?: return false
        if (isProtectedHost(host)) return false

        val set = blockedDomains
        var candidate = host
        while (true) {
            if (set.contains(candidate)) {
                val count = blockedCounter.incrementAndGet()
                if (count % 20 == 0 || count == 1 || count == 5) {
                    _state.update { it.copy(blockedSessionCount = count) }
                }
                return true
            }
            val dot = candidate.indexOf('.')
            if (dot < 0 || dot >= candidate.length - 1) break
            candidate = candidate.substring(dot + 1)
        }
        return false
    }

    /**
     * Lightweight cosmetic CSS & skip-button helper injected safely without breaking YouTube player APIs.
     */
    val cosmeticCleanupJs: String = """
        (function() {
            if (window.__runflowAdClean) return;
            window.__runflowAdClean = true;
            var style = document.createElement('style');
            style.id = '__runflowAdStyle';
            style.textContent = 'ins.adsbygoogle, [id^="div-gpt-ad"], .ad-banner, .ytp-ad-overlay-container, ytm-promoted-sparkles-web-renderer, ytm-companion-ad-renderer, ytm-ad-slot-renderer { display:none !important; }';
            (document.head || document.documentElement).appendChild(style);
            setInterval(function() {
                var skip = document.querySelector('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button');
                if (skip && skip.offsetParent !== null) {
                    try { skip.click(); } catch(e) {}
                }
            }, 1800);
        })();
    """.trimIndent()

    /**
     * Responsive CSS injected when the browser is shown in split-view (especially landscape tablets)
     * so YouTube video elements ALWAYS fit inside the visible pane height without clipping or stretching,
     * while preserving vertical page scrolling below the video.
     */
    fun buildViewportFitJs(constrainVideoToPane: Boolean): String = """
        (function() {
            var id = '__runflowFitStyle';
            var existing = document.getElementById(id);
            if (${if (constrainVideoToPane) "true" else "false"}) {
                var css = [
                    'html, body { max-width: 100vw !important; overflow-x: hidden !important; overflow-y: auto !important; }',
                    'ytm-watch-flexy #player-container-id, #player-container-id, .player-container, ytm-player { max-height: calc(100vh - 8px) !important; background: #000 !important; }',
                    '.html5-video-player, .html5-video-container { max-height: calc(100vh - 8px) !important; width: 100% !important; }',
                    'video.html5-main-video, video { max-height: calc(100vh - 8px) !important; max-width: 100% !important; width: 100% !important; height: 100% !important; object-fit: contain !important; left: 0 !important; top: 0 !important; }',
                    'ytm-watch-flexy .player-size { padding-bottom: min(56.25%, calc(100vh - 8px)) !important; }'
                ].join('\n');
                if (!existing) {
                    existing = document.createElement('style');
                    existing.id = id;
                    (document.head || document.documentElement).appendChild(existing);
                }
                existing.textContent = css;
            } else if (existing && existing.parentNode) {
                existing.parentNode.removeChild(existing);
            }
            setTimeout(function() {
                try { window.dispatchEvent(new Event('resize')); } catch(e) {}
            }, 120);
        })();
    """.trimIndent()
}
