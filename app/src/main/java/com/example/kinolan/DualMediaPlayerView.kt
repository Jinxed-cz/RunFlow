package com.example.kinolan

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.util.VLCVideoLayout
import kotlin.math.roundToInt

enum class KinoEngineMode(val id: String, val label: String) {
    AUTO("AUTO", "Auto"),
    EXO_FFMPEG("EXO_FFMPEG", "Exo + FFmpeg"),
    LIBVLC("LIBVLC", "LibVLC");

    companion object {
        fun fromId(id: String): KinoEngineMode = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class EqPreset(val id: String, val label: String, val bandsDb: List<Float>) {
    FLAT("FLAT", "Flat", listOf(0f, 0f, 0f, 0f, 0f)),
    CINEMA("CINEMA", "Kino", listOf(4f, 2f, -1f, 2f, 4f)),
    DIALOG("DIALOG", "Dialog", listOf(-3f, 1f, 5f, 4f, -1f)),
    BASS("BASS", "Basy", listOf(7f, 4f, 0f, -1f, 0f)),
    NIGHT("NIGHT", "Noc", listOf(-4f, 0f, 3f, 2f, -3f)),
    MUSIC("MUSIC", "Hudba", listOf(4f, 1f, 0f, 2f, 5f));

    companion object {
        fun fromId(id: String): EqPreset = entries.firstOrNull { it.id == id } ?: FLAT
    }
}

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * KinoLAN Full Dual Video Engine:
 * - Primary: Media3 ExoPlayer + Jellyfin FFmpeg Audio Decoder + shared OkHttp ConnectionPool
 * - Fallback / Manual: LibVLC with silent watchdog auto-switch (error / unsupported video / 0x0 videoSize)
 * - Software decoding fallback in LibVLC if voutCount remains 0 after 3.2s
 * - Volume boost 20%-300%, 5-band Equalizer (attached only when active!), external subtitle overlay
 */
@OptIn(UnstableApi::class)
@Composable
fun DualMediaPlayerView(
    title: String,
    mediaUrl: String,
    subtitleUrl: String?,
    initialPositionMs: Long,
    engineMode: KinoEngineMode,
    volumeBoostPct: Int,
    eqPreset: EqPreset,
    subtitlesEnabled: Boolean,
    subtitleEncoding: String,
    isFullscreen: Boolean,
    darkTheme: Boolean = true,
    bottomOverlayPadding: Dp = 0.dp,
    autoHideControlsOnStart: Boolean = false,
    onToggleFullscreen: () -> Unit,
    onVolumeBoostChange: (Int) -> Unit,
    onEqPresetChange: (EqPreset) -> Unit,
    onSubtitlesToggle: (Boolean) -> Unit,
    onSubtitleEncodingChange: (String) -> Unit,
    onProgressSave: (Long, Long) -> Unit,
    onSwitchToRadio: (() -> Unit)? = null,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var activeEngine by remember(mediaUrl, engineMode) {
        mutableStateOf(if (engineMode == KinoEngineMode.LIBVLC) KinoEngineMode.LIBVLC else KinoEngineMode.EXO_FFMPEG)
    }
    var useVlcSwDecode by remember(mediaUrl) { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(initialPositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var showControls by remember(autoHideControlsOnStart) { mutableStateOf(!autoHideControlsOnStart) }
    var showEqDialog by remember { mutableStateOf(false) }
    var subtitleCues by remember { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var errorNote by remember { mutableStateOf<String?>(null) }

    // Refs to control engines safely from UI buttons
    var exoRef by remember { mutableStateOf<ExoPlayer?>(null) }
    var vlcRef by remember { mutableStateOf<org.videolan.libvlc.MediaPlayer?>(null) }

    // Pause background thumbnail extraction while playback is active
    DisposableEffect(Unit) {
        VideoThumbnailExtractor.isPlaybackActive = true
        onDispose {
            VideoThumbnailExtractor.isPlaybackActive = false
            onProgressSave(positionMs, durationMs)
        }
    }

    // Keep screen awake while video is actively playing (MainActivity maintains global workout/radio wake lock)
    LaunchedEffect(isPlaying, isBuffering) {
        hostView.keepScreenOn = isPlaying || isBuffering
    }

    // Load external subtitles if URL provided
    LaunchedEffect(subtitleUrl, subtitleEncoding, subtitlesEnabled) {
        subtitleCues = if (subtitlesEnabled && !subtitleUrl.isNullOrBlank()) {
            SubtitleUtils.loadFromUrl(subtitleUrl, subtitleEncoding)
        } else emptyList()
    }

    // Auto-hide controls after 3.5s (during active workout) or 6s (browsing)
    LaunchedEffect(showControls, isPlaying, autoHideControlsOnStart) {
        if (showControls && isPlaying) {
            delay(if (autoHideControlsOnStart) 3500L else 6000L)
            showControls = false
        }
    }

    // Periodic progress persistence (every 10s)
    LaunchedEffect(mediaUrl) {
        while (true) {
            delay(10_000)
            if (positionMs > 2_000) onProgressSave(positionMs, durationMs)
        }
    }

    // Equalizer & Volume Boost dialog (adapts cleanly to dark & light player skin)
    if (showEqDialog) {
        val dlgBg = if (darkTheme) Color(0xFF151D2E) else Color.White
        val dlgText = if (darkTheme) Color(0xFFF3F6FC) else Color(0xFF0F172A)
        val dlgSub = if (darkTheme) Color(0xFF9EB0CE) else Color(0xFF475569)
        val dlgAccent = if (darkTheme) Color(0xFF5B9BFF) else Color(0xFF2563EB)
        val dlgOnAccent = if (darkTheme) Color(0xFF071124) else Color.White
        val dlgChipBg = if (darkTheme) Color(0xFF1E2940) else Color(0xFFEBF0F8)
        val dlgBorder = if (darkTheme) Color(0xFF2D3A56) else Color(0xFFD5DDEA)
        val chipColors = FilterChipDefaults.filterChipColors(
            containerColor = dlgChipBg,
            labelColor = dlgText,
            selectedContainerColor = dlgAccent,
            selectedLabelColor = dlgOnAccent,
        )
        val chipBorderSelected = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = true,
            borderColor = dlgBorder,
            selectedBorderColor = dlgAccent,
        )
        val chipBorderUnselected = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = false,
            borderColor = dlgBorder,
            selectedBorderColor = dlgAccent,
        )
        AlertDialog(
            onDismissRequest = { showEqDialog = false },
            containerColor = dlgBg,
            titleContentColor = dlgText,
            textContentColor = dlgSub,
            title = { Text("Zvuk, zesílení a ekvalizér", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Zesílení hlasitosti: $volumeBoostPct %", style = MaterialTheme.typography.titleSmall, color = dlgText)
                    Slider(
                        value = volumeBoostPct.toFloat(),
                        onValueChange = { onVolumeBoostChange(it.roundToInt()) },
                        valueRange = 20f..300f,
                        colors = SliderDefaults.colors(
                            thumbColor = dlgAccent,
                            activeTrackColor = dlgAccent,
                            inactiveTrackColor = dlgBorder,
                        ),
                    )
                    Text("Profil ekvalizéru", style = MaterialTheme.typography.titleSmall, color = dlgText)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        EqPreset.entries.take(3).forEach { p ->
                            FilterChip(
                                selected = eqPreset == p,
                                onClick = { onEqPresetChange(p) },
                                colors = chipColors,
                                border = if (eqPreset == p) chipBorderSelected else chipBorderUnselected,
                                label = { Text(p.label, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        EqPreset.entries.drop(3).forEach { p ->
                            FilterChip(
                                selected = eqPreset == p,
                                onClick = { onEqPresetChange(p) },
                                colors = chipColors,
                                border = if (eqPreset == p) chipBorderSelected else chipBorderUnselected,
                                label = { Text(p.label, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                    Text("Kódování titulků", style = MaterialTheme.typography.titleSmall, color = dlgText)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SubtitleUtils.supportedEncodings.take(3).forEach { enc ->
                            FilterChip(
                                selected = subtitleEncoding == enc,
                                onClick = { onSubtitleEncodingChange(enc) },
                                colors = chipColors,
                                border = if (subtitleEncoding == enc) chipBorderSelected else chipBorderUnselected,
                                label = { Text(enc, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showEqDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = dlgAccent, contentColor = dlgOnAccent),
                ) { Text("Hotovo", fontWeight = FontWeight.SemiBold) }
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable { showControls = !showControls },
    ) {
        if (activeEngine == KinoEngineMode.EXO_FFMPEG) {
            ExoPlayerHost(
                mediaUrl = mediaUrl,
                initialPositionMs = positionMs,
                volumeBoostPct = volumeBoostPct,
                eqPreset = eqPreset,
                allowFallbackToVlc = engineMode == KinoEngineMode.AUTO,
                showControlsOrSubs = showControls || (subtitlesEnabled && subtitleCues.isNotEmpty()),
                mainHandler = mainHandler,
                onPlayerReady = { exoRef = it },
                onState = { playing, buffering ->
                    isPlaying = playing
                    isBuffering = buffering
                },
                onProgress = { pos, dur ->
                    positionMs = pos
                    if (dur > 0) durationMs = dur
                },
                onSwitchToVlc = {
                    exoRef = null
                    activeEngine = KinoEngineMode.LIBVLC
                },
                onError = { errorNote = it },
            )
        } else {
            LibVlcPlayerHost(
                mediaUrl = mediaUrl,
                initialPositionMs = positionMs,
                useSwDecode = useVlcSwDecode,
                volumeBoostPct = volumeBoostPct,
                eqPreset = eqPreset,
                showControlsOrSubs = showControls || (subtitlesEnabled && subtitleCues.isNotEmpty()),
                mainHandler = mainHandler,
                onPlayerReady = { vlcRef = it },
                onState = { playing, buffering ->
                    isPlaying = playing
                    isBuffering = buffering
                },
                onProgress = { pos, dur ->
                    positionMs = pos
                    if (dur > 0) durationMs = dur
                },
                onRetrySwDecode = {
                    if (!useVlcSwDecode) {
                        useVlcSwDecode = true
                    } else {
                        errorNote = "Soubor se nepodařilo přehrát interně. Zkuste externí přehrávač."
                    }
                },
            )
        }

        // Compose Subtitle Overlay (avoids LibVLC dual SurfaceView crashes!)
        if (subtitlesEnabled && subtitleCues.isNotEmpty()) {
            val activeCue = SubtitleUtils.activeText(subtitleCues, positionMs)
            if (!activeCue.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = bottomOverlayPadding + if (showControls) 82.dp else 18.dp,
                            start = 20.dp,
                            end = 20.dp,
                        ),
                ) {
                    Text(
                        text = activeCue,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        if (isBuffering && errorNote == null) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        errorNote?.let { err ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(err, color = Color.White, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(10.dp))
                Button(onClick = { openExternally(context, mediaUrl) }) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Otevřít externě")
                }
            }
        }

        // Overlay HUD controls
        if (showControls) {
            // Top bar (subtle gradient so controls always stay readable over bright video)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.18f))
                        )
                    )
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Zpět", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    Text(
                        if (activeEngine == KinoEngineMode.LIBVLC) {
                            if (useVlcSwDecode) "LibVLC (SW)" else "LibVLC"
                        } else "ExoPlayer + FFmpeg",
                        color = Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (onSwitchToRadio != null) {
                    IconButton(
                        onClick = onSwitchToRadio,
                        modifier = Modifier.testTag("player_switch_to_radio_btn"),
                    ) {
                        Icon(
                            androidx.compose.material.icons.Icons.Rounded.Radio,
                            contentDescription = "Rádio",
                            tint = Color(0xFF38BDF8),
                        )
                    }
                }
                IconButton(onClick = { onSubtitlesToggle(!subtitlesEnabled) }) {
                    Icon(
                        if (subtitlesEnabled) Icons.Rounded.Subtitles else Icons.Rounded.SubtitlesOff,
                        contentDescription = "Titulky",
                        tint = if (subtitlesEnabled) Color(0xFF5B9BFF) else Color.White,
                    )
                }
                IconButton(onClick = { showEqDialog = true }) {
                    Icon(Icons.Rounded.Equalizer, contentDescription = "Ekvalizér", tint = Color.White)
                }
                IconButton(onClick = { openExternally(context, mediaUrl) }) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Externí přehrávač", tint = Color.White)
                }
                IconButton(onClick = onToggleFullscreen) {
                    Icon(
                        if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = if (isFullscreen) "Ukončit celou obrazovku" else "Celá obrazovka",
                        tint = Color.White,
                    )
                }
            }

            // Bottom playback bar (floats above workout gauge HUD when bottomOverlayPadding > 0)
            Surface(
                color = Color(0xFF0A0F1E).copy(alpha = if (bottomOverlayPadding > 0.dp) 0.76f else 0.72f),
                shape = if (bottomOverlayPadding > 0.dp) RoundedCornerShape(16.dp) else RoundedCornerShape(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = if (bottomOverlayPadding > 0.dp) 14.dp else 0.dp,
                        end = if (bottomOverlayPadding > 0.dp) 14.dp else 0.dp,
                        bottom = bottomOverlayPadding,
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                if (durationMs > 0) {
                    Slider(
                        value = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { frac ->
                            val target = (frac * durationMs).toLong()
                            positionMs = target
                            exoRef?.seekTo(target)
                            vlcRef?.time = target
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF5B9BFF),
                            activeTrackColor = Color(0xFF5B9BFF),
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                        ),
                        modifier = Modifier.height(28.dp),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            val t = (positionMs - 10_000L).coerceAtLeast(0L)
                            positionMs = t; exoRef?.seekTo(t); vlcRef?.time = t
                        }) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "-10 s", tint = Color.White)
                        }
                        IconButton(onClick = {
                            if (activeEngine == KinoEngineMode.EXO_FFMPEG) {
                                exoRef?.let { if (it.isPlaying) it.pause() else it.play() }
                            } else {
                                vlcRef?.let { if (it.isPlaying) it.pause() else it.play() }
                            }
                        }) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Přehrát / Pauza",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        IconButton(onClick = {
                            val t = (positionMs + 10_000L).let { if (durationMs > 0) it.coerceAtMost(durationMs) else it }
                            positionMs = t; exoRef?.seekTo(t); vlcRef?.time = t
                        }) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "+10 s", tint = Color.White)
                        }
                    }

                    // Quick Volume Boost − / % / + right in bottom bar
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = { onVolumeBoostChange((volumeBoostPct - 20).coerceAtLeast(20)) }) {
                            Text("−", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "$volumeBoostPct%",
                            color = if (volumeBoostPct > 100) Color(0xFFFDBA74) else Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.clickable { showEqDialog = true },
                        )
                        TextButton(onClick = { onVolumeBoostChange((volumeBoostPct + 20).coerceAtMost(300)) }) {
                            Text("+", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ExoPlayerHost(
    mediaUrl: String,
    initialPositionMs: Long,
    volumeBoostPct: Int,
    eqPreset: EqPreset,
    allowFallbackToVlc: Boolean,
    showControlsOrSubs: Boolean,
    mainHandler: Handler,
    onPlayerReady: (ExoPlayer) -> Unit,
    onState: (Boolean, Boolean) -> Unit,
    onProgress: (Long, Long) -> Unit,
    onSwitchToVlc: () -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    var switched by remember(mediaUrl) { mutableStateOf(false) }

    val exoPlayer = remember(mediaUrl) {
        val renderers = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 1_500, 3_500)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()
        val dataSourceFactory = OkHttpDataSource.Factory(KinoNetwork.okHttpClient)
        ExoPlayer.Builder(context, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(mediaUrl))
                if (initialPositionMs > 2_000L) seekTo(initialPositionMs)
                prepare()
                playWhenReady = true
            }
    }

    // Attach LoudnessEnhancer / Equalizer ONLY when active (>100% or != FLAT)
    var loudness by remember(exoPlayer) { mutableStateOf<LoudnessEnhancer?>(null) }
    var equalizer by remember(exoPlayer) { mutableStateOf<Equalizer?>(null) }
    LaunchedEffect(exoPlayer, volumeBoostPct, eqPreset) {
        exoPlayer.volume = (volumeBoostPct.coerceAtMost(100) / 100f)
        runCatching {
            val session = exoPlayer.audioSessionId
            if (session != C.AUDIO_SESSION_ID_UNSET && session != 0) {
                if (volumeBoostPct > 100) {
                    val le = loudness ?: LoudnessEnhancer(session).also { loudness = it }
                    val gainMb = ((volumeBoostPct - 100) * 10).coerceIn(0, 2000)
                    le.setTargetGain(gainMb)
                    le.enabled = true
                } else {
                    loudness?.enabled = false
                }
                if (eqPreset != EqPreset.FLAT) {
                    val eq = equalizer ?: Equalizer(0, session).also { equalizer = it }
                    val bands = eq.numberOfBands.toInt()
                    val src = eqPreset.bandsDb
                    for (b in 0 until bands) {
                        val pos = if (bands <= 1) 0f else (b.toFloat() / (bands - 1)) * (src.size - 1)
                        val idx = pos.roundToInt().coerceIn(0, src.lastIndex)
                        val mb = (src[idx] * 100).toInt().toShort()
                        eq.setBandLevel(b.toShort(), mb)
                    }
                    eq.enabled = true
                } else {
                    equalizer?.enabled = false
                }
            }
        }
    }

    // Watchdog: switch silently to LibVLC after 2.8s if videoSize remains 0x0 while playing
    LaunchedEffect(exoPlayer, allowFallbackToVlc) {
        onPlayerReady(exoPlayer)
        delay(2800)
        if (allowFallbackToVlc && !switched && exoPlayer.isPlaying && exoPlayer.videoSize == VideoSize.UNKNOWN) {
            switched = true
            mainHandler.post { onSwitchToVlc() }
        }
    }

    // Throttled position polling (250ms visible HUD/subs, 1000ms hidden)
    LaunchedEffect(exoPlayer, showControlsOrSubs) {
        var lastPos = -1L
        while (true) {
            val p = exoPlayer.currentPosition
            val d = exoPlayer.duration.coerceAtLeast(0L)
            if (p != lastPos) {
                lastPos = p
                onProgress(p, d)
            }
            delay(if (showControlsOrSubs) 250L else 1000L)
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                onState(exoPlayer.isPlaying, state == Player.STATE_BUFFERING)
            }
            override fun onIsPlayingChanged(playing: Boolean) {
                onState(playing, exoPlayer.playbackState == Player.STATE_BUFFERING)
            }
            override fun onTracksChanged(tracks: Tracks) {
                if (!allowFallbackToVlc || switched) return
                val hasUnsupportedVideo = tracks.groups.any { g ->
                    g.type == C.TRACK_TYPE_VIDEO && (0 until g.length).any { !g.isTrackSupported(it) }
                }
                if (hasUnsupportedVideo) {
                    switched = true
                    mainHandler.post { onSwitchToVlc() }
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                if (allowFallbackToVlc && !switched) {
                    switched = true
                    mainHandler.post { onSwitchToVlc() }
                } else {
                    onError("Chyba přehrávání: ${error.localizedMessage ?: error.errorCodeName}")
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            runCatching { loudness?.release() }
            runCatching { equalizer?.release() }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                isFocusable = false
                isFocusableInTouchMode = false
                player = exoPlayer
            }
        },
        update = { it.player = exoPlayer },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun LibVlcPlayerHost(
    mediaUrl: String,
    initialPositionMs: Long,
    useSwDecode: Boolean,
    volumeBoostPct: Int,
    eqPreset: EqPreset,
    showControlsOrSubs: Boolean,
    mainHandler: Handler,
    onPlayerReady: (org.videolan.libvlc.MediaPlayer) -> Unit,
    onState: (Boolean, Boolean) -> Unit,
    onProgress: (Long, Long) -> Unit,
    onRetrySwDecode: () -> Unit,
) {
    val context = LocalContext.current
    var isReleased by remember(mediaUrl, useSwDecode) { mutableStateOf(false) }
    var voutSeen by remember(mediaUrl, useSwDecode) { mutableStateOf(false) }
    var lastTimePush by remember { mutableLongStateOf(0L) }
    var lastEqId by remember { mutableStateOf("FLAT") }

    val holder = remember(mediaUrl, useSwDecode) {
        runCatching {
            val options = arrayListOf(
                "--network-caching=2500",
                "--file-caching=1500",
                "--live-caching=2000",
                "--drop-late-frames",
                "--avcodec-threads=0",
                "--no-osd",
                "--no-video-title-show",
            )
            val libVlc = LibVLC(context, options)
            val mp = org.videolan.libvlc.MediaPlayer(libVlc)
            libVlc to mp
        }.getOrNull()
    }

    LaunchedEffect(holder, volumeBoostPct, eqPreset) {
        val mp = holder?.second ?: return@LaunchedEffect
        runCatching {
            mp.volume = volumeBoostPct.coerceIn(0, 200)
            val desiredId = if (eqPreset == EqPreset.FLAT && volumeBoostPct <= 200) "FLAT" else "${eqPreset.id}_$volumeBoostPct"
            if (desiredId != lastEqId) {
                lastEqId = desiredId
                if (desiredId == "FLAT") {
                    mp.setEqualizer(null)
                } else {
                    val eq = org.videolan.libvlc.MediaPlayer.Equalizer.create()
                    val preAmp = if (volumeBoostPct > 200) ((volumeBoostPct - 200) / 10f).coerceIn(0f, 10f) else 0f
                    eq.preAmp = preAmp
                    val count = org.videolan.libvlc.MediaPlayer.Equalizer.getBandCount()
                    val src = eqPreset.bandsDb
                    for (i in 0 until count) {
                        val idx = ((i.toFloat() / (count - 1).coerceAtLeast(1)) * (src.size - 1)).roundToInt().coerceIn(0, src.lastIndex)
                        eq.setAmp(i, src[idx])
                    }
                    mp.setEqualizer(eq)
                }
            }
        }
    }

    // 3.2s watchdog: if audio plays but voutCount stays 0, fall back silently to SW decode
    LaunchedEffect(holder, useSwDecode) {
        val mp = holder?.second ?: return@LaunchedEffect
        onPlayerReady(mp)
        delay(3200)
        if (!isReleased && !voutSeen) {
            mainHandler.post { onRetrySwDecode() }
        }
    }

    DisposableEffect(holder) {
        val libVlc = holder?.first
        val mp = holder?.second
        if (libVlc != null && mp != null) {
            mp.setEventListener { ev ->
                if (isReleased) return@setEventListener
                when (ev.type) {
                    org.videolan.libvlc.MediaPlayer.Event.Playing -> mainHandler.post { onState(true, false) }
                    org.videolan.libvlc.MediaPlayer.Event.Paused -> mainHandler.post { onState(false, false) }
                    org.videolan.libvlc.MediaPlayer.Event.Buffering -> mainHandler.post { onState(mp.isPlaying, ev.buffering < 99f) }
                    org.videolan.libvlc.MediaPlayer.Event.Vout -> if (ev.voutCount > 0) voutSeen = true
                    org.videolan.libvlc.MediaPlayer.Event.TimeChanged -> {
                        val now = System.currentTimeMillis()
                        val minInterval = if (showControlsOrSubs) 250L else 1000L
                        if (now - lastTimePush >= minInterval) {
                            lastTimePush = now
                            val t = ev.timeChanged
                            val len = runCatching { mp.length }.getOrDefault(0L)
                            mainHandler.post { onProgress(t, len) }
                        }
                    }
                    org.videolan.libvlc.MediaPlayer.Event.EncounteredError -> {
                        mainHandler.post { onRetrySwDecode() }
                    }
                }
            }
        }
        onDispose {
            isReleased = true
            if (mp != null && libVlc != null) {
                Thread {
                    runCatching { mp.stop() }
                    mainHandler.post {
                        runCatching { mp.detachViews() }
                        runCatching { mp.release() }
                        runCatching { libVlc.release() }
                    }
                }.apply { isDaemon = true }.start()
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            VLCVideoLayout(ctx).apply {
                isFocusable = false
                isFocusableInTouchMode = false
                addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(v: View) {
                        val libVlc = holder?.first ?: return
                        val mp = holder?.second ?: return
                        runCatching {
                            mp.attachViews(this@apply, null, false, false) // subtitles = false prevents TV/Surface crash
                            val media = Media(libVlc, Uri.parse(mediaUrl)).apply {
                                if (useSwDecode) {
                                    setHWDecoderEnabled(false, false)
                                    addOption(":avcodec-skiploopfilter=1")
                                }
                                if (initialPositionMs > 2_000L) {
                                    addOption(":start-time=${initialPositionMs / 1000}")
                                }
                            }
                            mp.media = media
                            media.release()
                            mp.play()
                        }
                    }
                    override fun onViewDetachedFromWindow(v: View) {
                        runCatching { holder?.second?.detachViews() }
                    }
                })
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

private fun openExternally(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(url), "video/*")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Otevřít v přehrávači"))
    }
}
