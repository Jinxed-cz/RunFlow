package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AppSettings
import com.example.data.local.DlnaServerEntity
import com.example.data.local.FavoriteRadioEntity
import com.example.data.local.FitnessMath
import com.example.data.local.PlaybackProgressEntity
import com.example.data.model.TrainingMode
import com.example.data.model.TreadmillProfile
import com.example.kinolan.DlnaClient
import com.example.kinolan.DlnaMediaItem
import com.example.kinolan.DualMediaPlayerView
import com.example.kinolan.EqPreset
import com.example.kinolan.KinoEngineMode
import com.example.kinolan.VideoThumbnailExtractor
import com.example.radio.AudioSpectrumAnalyzer
import com.example.radio.RadioPlaybackState
import com.example.radio.RadioStation
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.state.ActiveMediaSelection
import com.example.ui.state.LiveWorkoutState
import com.example.ui.state.PendingWorkoutConfig
import kotlinx.coroutines.launch

/**
 * Combined RunFlow Media Hub:
 * - KinoLAN UPnP/DLNA Dual-Engine Player (ExoPlayer + FFmpeg + LibVLC)
 * - Online Radio (search, last played resume, favorites, custom stream URL)
 * - Default dark skin (toggleable to light skin) with full high-contrast adaptation
 * - Fullscreen playback with floating translucent gauge-style ("budíky") workout HUD overlay
 *   during active runs (NO solid opaque bottom bar, NO lock button).
 */
@Composable
fun MediaHubScreen(
    settings: AppSettings,
    liveState: LiveWorkoutState,
    pendingWorkout: PendingWorkoutConfig?,
    treadmillProfile: TreadmillProfile,
    dlnaServers: List<DlnaServerEntity>,
    playbackProgress: List<PlaybackProgressEntity>,
    activeKinoMedia: ActiveMediaSelection?,
    isScanningDlna: Boolean,
    favoriteRadios: List<FavoriteRadioEntity>,
    radioState: RadioPlaybackState,
    lastRadio: RadioStation?,
    radioSearchResults: List<RadioStation>,
    isSearchingRadio: Boolean,
    radioSearchError: String?,
    isFullscreen: Boolean,
    hideChromeForCountdown: Boolean = false,
    onSetMediaSource: (String) -> Unit,
    onSetMediaDarkTheme: (Boolean) -> Unit,
    onSetFullscreen: (Boolean) -> Unit,
    onDiscoverDlna: () -> Unit,
    onAddManualDlna: (String) -> Unit,
    onDeleteDlna: (Long) -> Unit,
    onPlayKinoItem: (DlnaMediaItem) -> Unit,
    onPlayLocalUri: (Uri, String) -> Unit,
    onCloseKinoMedia: () -> Unit,
    onSaveKinoProgress: (String, String, Long, Long) -> Unit,
    onSetKinoEngine: (String) -> Unit,
    onSetKinoViewMode: (String) -> Unit,
    onSetKinoGridSize: (String) -> Unit,
    onSetKinoVolumeBoost: (Int) -> Unit,
    onSetKinoSubtitles: (Boolean) -> Unit,
    onSetKinoSubtitleEncoding: (String) -> Unit,
    onSetKinoEqPreset: (String) -> Unit,
    onSearchRadio: (String) -> Unit,
    onLoadTopCzechRadios: () -> Unit,
    onSearchRadioByTag: (String) -> Unit,
    onPlayRadioStation: (RadioStation) -> Unit,
    onPlayCustomRadioUrl: (String, String) -> Unit,
    onToggleRadioPause: () -> Unit,
    onStopRadio: () -> Unit,
    onRadioVolumeChange: (Int) -> Unit,
    onToggleFavoriteRadio: (RadioStation) -> Unit,
    radioSpectrumAnalyzer: AudioSpectrumAnalyzer? = null,
    onSelectRadioVisualizer: (Int) -> Unit = {},
    onClearPendingWorkout: () -> Unit,
    onStartFreeRunWithMedia: () -> Unit,
    onAdjustSpeed: (Double) -> Unit,
    onAdjustIncline: (Double) -> Unit,
    onTogglePause: () -> Unit,
    onFinishWorkout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val skin = MediaSkinPalette.of(settings.mediaDarkTheme)
    val isRadioActive = settings.activeMediaSource == "radio"
    val showGaugeOverlay = liveState.isActive && !isFullscreen
    var hudVisible by remember(liveState.isActive) { mutableStateOf(true) }
    var showRadioPickerInRun by remember { mutableStateOf(false) }

    LaunchedEffect(isRadioActive, liveState.isActive) {
        if (!liveState.isActive) showRadioPickerInRun = false
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(skin.background),
    ) {
        val isWide = maxWidth >= 700.dp
        val gaugeOverlayHeight = if (showGaugeOverlay && hudVisible) {
            if (isWide) 82.dp else 132.dp
        } else {
            0.dp
        }

        val isPlayingVideoInRun = (liveState.isActive || hideChromeForCountdown) && !isRadioActive && activeKinoMedia != null
        val hasActiveRadioStation = radioState.station != null
        val isRadioVisualizerInRun = (liveState.isActive || hideChromeForCountdown) && isRadioActive && radioSpectrumAnalyzer != null && hasActiveRadioStation && !showRadioPickerInRun
        val showRadioVisualizerNow = isRadioActive && radioSpectrumAnalyzer != null && (isRadioVisualizerInRun || (isFullscreen && hasActiveRadioStation))
        val showTopSwitcher = !isFullscreen && !isPlayingVideoInRun && !isRadioVisualizerInRun && !hideChromeForCountdown

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Media Hub switcher bar (stays visible during run when browsing radio stations or movies!)
            if (showTopSwitcher) {
                Surface(
                    color = skin.topBar,
                    border = BorderStroke(1.dp, skin.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = !isRadioActive,
                            onClick = { onSetMediaSource("kinolan") },
                            colors = mediaFilterChipColors(skin),
                            border = mediaFilterChipBorder(skin, !isRadioActive),
                            label = { Text(strings.mediaKinoLanTab, maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold) },
                            leadingIcon = { Icon(Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("media_source_kinolan"),
                        )
                        FilterChip(
                            selected = isRadioActive,
                            onClick = { onSetMediaSource("radio") },
                            colors = mediaFilterChipColors(skin),
                            border = mediaFilterChipBorder(skin, isRadioActive),
                            label = { Text(strings.mediaRadioTab, maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold) },
                            leadingIcon = { Icon(Icons.Rounded.Radio, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("media_source_radio"),
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        // Dark / Light media skin toggle (Dark is default!)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = skin.surfaceElevated,
                            border = BorderStroke(1.dp, skin.border),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { onSetMediaDarkTheme(!settings.mediaDarkTheme) }
                                .testTag("media_skin_toggle"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    if (settings.mediaDarkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                    contentDescription = if (settings.mediaDarkTheme) strings.mediaSkinDark else strings.mediaSkinLight,
                                    tint = if (settings.mediaDarkTheme) skin.amber else skin.accent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (settings.mediaDarkTheme) strings.mediaSkinDark else strings.mediaSkinLight,
                                    color = skin.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        if (liveState.isActive && isRadioActive && hasActiveRadioStation && radioSpectrumAnalyzer != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = skin.accent.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, skin.accent),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { showRadioPickerInRun = false }
                                    .testTag("radio_back_to_visualizer_btn"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text("Efekty", color = skin.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        } else if (!liveState.isActive) {
                            IconButton(onClick = { onSetFullscreen(true) }) {
                                Icon(
                                    Icons.Rounded.Fullscreen,
                                    contentDescription = strings.mediaFullscreen,
                                    tint = skin.textPrimary,
                                )
                            }
                        }
                    }
                }
            }

            // Full-bleed Media Content + Floating Gauge HUD Overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                if (isRadioActive) {
                    if (showRadioVisualizerNow && radioSpectrumAnalyzer != null) {
                        RadioVisualizerView(
                            analyzer = radioSpectrumAnalyzer,
                            radioState = radioState,
                            selectedSchemeIndex = settings.radioVisualizerIndex,
                            language = AppLanguage.fromCode(settings.languageCode),
                            isWorkoutActive = liveState.isActive,
                            onSelectScheme = onSelectRadioVisualizer,
                            onTogglePause = onToggleRadioPause,
                            onOpenRadioPicker = if (liveState.isActive) ({ showRadioPickerInRun = true }) else null,
                            onSwitchToMovie = if (liveState.isActive) ({
                                showRadioPickerInRun = false
                                onSetMediaSource("kinolan")
                            }) else null,
                            onClose = if (!liveState.isActive) ({ onSetFullscreen(false) }) else null,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        RadioPanel(
                            skin = skin,
                            radioState = radioState,
                            lastRadio = lastRadio,
                            favorites = favoriteRadios,
                            searchResults = radioSearchResults,
                            isSearching = isSearchingRadio,
                            searchError = radioSearchError,
                            bottomOverlayPadding = if (showGaugeOverlay) gaugeOverlayHeight + 16.dp else 0.dp,
                            onSearch = onSearchRadio,
                            onLoadTopCzech = onLoadTopCzechRadios,
                            onSearchByTag = onSearchRadioByTag,
                            onPlayStation = { st ->
                                onPlayRadioStation(st)
                                showRadioPickerInRun = false
                            },
                            onPlayCustomUrl = { name, url ->
                                onPlayCustomRadioUrl(name, url)
                                showRadioPickerInRun = false
                            },
                            onTogglePause = onToggleRadioPause,
                            onStop = onStopRadio,
                            onVolumeChange = onRadioVolumeChange,
                            onToggleFavorite = onToggleFavoriteRadio,
                            onOpenVisualizer = if (radioSpectrumAnalyzer != null) ({
                                if (liveState.isActive) showRadioPickerInRun = false else onSetFullscreen(true)
                            }) else null,
                        )
                    }
                } else {
                    if (activeKinoMedia != null) {
                        DualMediaPlayerView(
                            title = activeKinoMedia.title,
                            mediaUrl = activeKinoMedia.url,
                            subtitleUrl = activeKinoMedia.subtitleUrl,
                            initialPositionMs = activeKinoMedia.initialPositionMs,
                            engineMode = KinoEngineMode.fromId(settings.kinolanEngineMode),
                            volumeBoostPct = settings.kinolanVolumeBoost,
                            eqPreset = EqPreset.fromId(settings.kinolanEqPreset),
                            subtitlesEnabled = settings.kinolanSubtitlesEnabled,
                            subtitleEncoding = settings.kinolanSubtitleEncoding,
                            isFullscreen = isFullscreen,
                            darkTheme = settings.mediaDarkTheme,
                            bottomOverlayPadding = if (showGaugeOverlay && hudVisible) gaugeOverlayHeight + 8.dp else 0.dp,
                            autoHideControlsOnStart = isPlayingVideoInRun,
                            onToggleFullscreen = { onSetFullscreen(!isFullscreen) },
                            onVolumeBoostChange = onSetKinoVolumeBoost,
                            onEqPresetChange = { onSetKinoEqPreset(it.id) },
                            onSubtitlesToggle = onSetKinoSubtitles,
                            onSubtitleEncodingChange = onSetKinoSubtitleEncoding,
                            onProgressSave = { pos, dur ->
                                onSaveKinoProgress(activeKinoMedia.url, activeKinoMedia.title, pos, dur)
                            },
                            onSwitchToRadio = {
                                showRadioPickerInRun = (radioState.station == null)
                                onSetMediaSource("radio")
                            },
                            onClose = onCloseKinoMedia,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        KinoLanBrowserPanel(
                            skin = skin,
                            servers = dlnaServers,
                            isScanning = isScanningDlna,
                            viewMode = settings.kinolanViewMode,
                            gridSize = settings.kinolanGridSize,
                            engineMode = settings.kinolanEngineMode,
                            playbackProgress = playbackProgress,
                            bottomOverlayPadding = if (showGaugeOverlay) gaugeOverlayHeight + 16.dp else 0.dp,
                            onDiscover = onDiscoverDlna,
                            onAddManualServer = onAddManualDlna,
                            onDeleteServer = onDeleteDlna,
                            onToggleViewMode = onSetKinoViewMode,
                            onSetGridSize = onSetKinoGridSize,
                            onSetEngineMode = onSetKinoEngine,
                            onPlayItem = onPlayKinoItem,
                            onPlayLocalUri = onPlayLocalUri,
                        )
                    }
                }

                // Floating translucent instrument gauges directly OVER the bottom of the fullscreen video / radio!
                if (showGaugeOverlay) {
                    FloatingWorkoutGaugeHud(
                        liveState = liveState,
                        profile = treadmillProfile,
                        isWide = isWide,
                        visible = hudVisible,
                        onToggleVisible = { hudVisible = !hudVisible },
                        onAdjustSpeed = onAdjustSpeed,
                        onAdjustIncline = onAdjustIncline,
                        onTogglePause = onTogglePause,
                        onFinishWorkout = onFinishWorkout,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

            // Pre-run launch bar (when workout is not running yet)
            if (!liveState.isActive && !isFullscreen && !hideChromeForCountdown) {
                Surface(
                    color = skin.topBar,
                    border = BorderStroke(1.dp, skin.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (pendingWorkout != null && pendingWorkout.program != null) {
                                val mode = TrainingMode.fromId(pendingWorkout.modeId)
                                Text(
                                    text = "${strings.preparedRunLabel}: ${pendingWorkout.title} (St. ${pendingWorkout.level})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (skin.isDark) skin.accent else mode.accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${mode.shortTitleCs} • ${FitnessMath.formatDuration(pendingWorkout.estimatedDurationSec)} • ~${FitnessMath.formatDistanceKm(pendingWorkout.estimatedDistanceMeters)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = skin.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                Text(
                                    text = "${strings.preparedRunLabel}: ${strings.freeRunLabel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = skin.textPrimary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = "${if (isRadioActive) strings.preRunRadioTip else strings.preRunKinoTip} ${strings.startRunBtn}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = skin.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (pendingWorkout?.program != null) {
                            IconButton(
                                onClick = onClearPendingWorkout,
                                modifier = Modifier.testTag("clear_pending_workout_btn"),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.cancel, tint = skin.textSecondary)
                            }
                        }
                        Button(
                            onClick = onStartFreeRunWithMedia,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = skin.accent, contentColor = skin.onAccent),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("start_run_with_media_btn"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.startRunBtn, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// KINOLAN UPnP/DLNA BROWSER (Dark / Light Skin)
// ==========================================
@Composable
private fun KinoLanBrowserPanel(
    skin: MediaSkinPalette,
    servers: List<DlnaServerEntity>,
    isScanning: Boolean,
    viewMode: String,
    gridSize: String,
    engineMode: String,
    playbackProgress: List<PlaybackProgressEntity>,
    bottomOverlayPadding: Dp = 0.dp,
    onDiscover: () -> Unit,
    onAddManualServer: (String) -> Unit,
    onDeleteServer: (Long) -> Unit,
    onToggleViewMode: (String) -> Unit,
    onSetGridSize: (String) -> Unit,
    onSetEngineMode: (String) -> Unit,
    onPlayItem: (DlnaMediaItem) -> Unit,
    onPlayLocalUri: (Uri, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var activeServer by remember { mutableStateOf<DlnaServerEntity?>(null) }
    val breadcrumbs = remember { mutableStateListOf<Pair<String, String>>() }
    var items by remember { mutableStateOf<List<DlnaMediaItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showAddServer by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val localPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            onPlayLocalUri(uri, uri.lastPathSegment?.substringAfterLast('/') ?: "Lokální video")
        }
    }

    fun loadFolder(server: DlnaServerEntity, objectId: String, pushLabel: String? = null) {
        scope.launch {
            isLoading = true
            errorMsg = null
            if (pushLabel != null) breadcrumbs.add(objectId to pushLabel)
            DlnaClient.browseFolder(server.controlUrl, objectId)
                .onSuccess { items = it }
                .onFailure { errorMsg = it.localizedMessage ?: "Chyba čtení složky" }
            isLoading = false
        }
    }

    if (showAddServer) {
        var ipInput by remember { mutableStateOf("http://192.168.1.") }
        AlertDialog(
            onDismissRequest = { showAddServer = false },
            containerColor = skin.dialogContainer,
            titleContentColor = skin.textPrimary,
            textContentColor = skin.textSecondary,
            title = { Text("Přidat DLNA server", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = ipInput,
                    onValueChange = { ipInput = it },
                    label = { Text("URL description.xml") },
                    singleLine = true,
                    colors = mediaTextFieldColors(skin),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddManualServer(ipInput)
                        showAddServer = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = skin.accent, contentColor = skin.onAccent),
                ) { Text("Přidat", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddServer = false }) {
                    Text("Zrušit", color = skin.textSecondary)
                }
            },
        )
    }

    val filtered = remember(items, searchQuery) {
        if (searchQuery.isBlank()) items else items.filter { it.title.contains(searchQuery, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(skin.background),
    ) {
        // KinoLAN Toolbar
        Surface(color = skin.surface, border = BorderStroke(1.dp, skin.border)) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (activeServer != null) {
                        IconButton(onClick = {
                            if (breadcrumbs.size > 1) {
                                breadcrumbs.removeAt(breadcrumbs.lastIndex)
                                loadFolder(activeServer!!, breadcrumbs.last().first)
                            } else {
                                activeServer = null
                                breadcrumbs.clear()
                                items = emptyList()
                            }
                        }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Zpět", tint = skin.textPrimary) }
                    }
                    Text(
                        text = activeServer?.name ?: "KinoLAN DLNA",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = skin.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { showSearch = !showSearch }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Hledat", tint = skin.textPrimary)
                    }
                    IconButton(onClick = { onToggleViewMode(if (viewMode == "GRID") "LIST" else "GRID") }) {
                        Icon(
                            if (viewMode == "GRID") Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = "Přepnout zobrazení",
                            tint = skin.textPrimary,
                        )
                    }
                    IconButton(onClick = { localPicker.launch(arrayOf("video/*", "audio/*")) }) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = "Místní soubor", tint = skin.accent)
                    }
                }
                AnimatedVisibility(visible = showSearch) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Filtr ve složce…") },
                        singleLine = true,
                        colors = mediaTextFieldColors(skin),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    )
                }
                if (activeServer == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                        Button(
                            onClick = onDiscover,
                            enabled = !isScanning,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = skin.accent, contentColor = skin.onAccent),
                            modifier = Modifier.height(48.dp),
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = skin.onAccent, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Hledat v síti", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showAddServer = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, skin.border),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = skin.textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ručně", color = skin.textPrimary, maxLines = 1)
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                        items(KinoEngineMode.entries) { m ->
                            val selected = engineMode == m.id
                            FilterChip(
                                selected = selected,
                                onClick = { onSetEngineMode(m.id) },
                                colors = mediaFilterChipColors(skin),
                                border = mediaFilterChipBorder(skin, selected),
                                label = { Text(m.label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                } else if (breadcrumbs.isNotEmpty()) {
                    Text(
                        breadcrumbs.joinToString(" › ") { it.second },
                        style = MaterialTheme.typography.labelSmall,
                        color = skin.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = skin.accent)
            }
        } else if (activeServer == null) {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 12.dp,
                    bottom = 16.dp + bottomOverlayPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (servers.isEmpty()) {
                    item {
                        Surface(
                            color = skin.surface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, skin.border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Movie, contentDescription = null, tint = skin.accent, modifier = Modifier.size(38.dp))
                                Text("Žádný DLNA server", style = MaterialTheme.typography.titleMedium, color = skin.textPrimary, fontWeight = FontWeight.Bold)
                                Text(
                                    "Klepněte na „Hledat v síti“ (např. Serviio) nebo otevřete místní video soubor ikonou složky.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = skin.textSecondary,
                                )
                            }
                        }
                    }
                } else {
                    items(servers, key = { it.id }) { s ->
                        Surface(
                            color = skin.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, skin.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    activeServer = s
                                    breadcrumbs.clear()
                                    loadFolder(s, "0", s.name)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = skin.amber)
                                    Column {
                                        Text(s.name, style = MaterialTheme.typography.titleSmall, color = skin.textPrimary, fontWeight = FontWeight.SemiBold)
                                        Text(s.baseUrl, style = MaterialTheme.typography.labelSmall, color = skin.textSecondary)
                                    }
                                }
                                IconButton(onClick = { onDeleteServer(s.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Odebrat", tint = skin.coral)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            errorMsg?.let { Text(it, color = skin.coral, modifier = Modifier.padding(12.dp)) }
            if (viewMode == "GRID") {
                val minCell = when (gridSize) {
                    "COMPACT" -> 120.dp
                    "LARGE" -> 210.dp
                    else -> 155.dp
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minCell),
                    contentPadding = PaddingValues(
                        start = 10.dp,
                        end = 10.dp,
                        top = 10.dp,
                        bottom = 16.dp + bottomOverlayPadding,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        KinoGridCard(skin, item, playbackProgress.firstOrNull { it.itemKey == item.mediaUrl }) {
                            if (item.isFolder) loadFolder(activeServer!!, item.id, item.title)
                            else onPlayItem(item)
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 10.dp,
                        end = 10.dp,
                        top = 10.dp,
                        bottom = 16.dp + bottomOverlayPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val prog = playbackProgress.firstOrNull { it.itemKey == item.mediaUrl }
                        Surface(
                            color = skin.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, skin.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (item.isFolder) loadFolder(activeServer!!, item.id, item.title)
                                    else onPlayItem(item)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    if (item.isFolder) Icons.Rounded.Folder else Icons.Rounded.Movie,
                                    contentDescription = null,
                                    tint = if (item.isFolder) skin.amber else skin.accent,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = skin.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val meta = listOfNotNull(
                                        item.durationText,
                                        if (prog != null && prog.durationMs > 0) "${((prog.positionMs * 100) / prog.durationMs)}%" else null,
                                    ).joinToString(" • ")
                                    if (meta.isNotEmpty()) {
                                        Text(meta, style = MaterialTheme.typography.labelSmall, color = skin.textSecondary)
                                    }
                                }
                                if (item.subtitleUrl != null) {
                                    Icon(Icons.Rounded.Subtitles, contentDescription = "Titulky", tint = skin.emerald, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KinoGridCard(
    skin: MediaSkinPalette,
    item: DlnaMediaItem,
    progress: PlaybackProgressEntity?,
    onClick: () -> Unit,
) {
    var thumb by remember(item.mediaUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.mediaUrl) {
        if (!item.isFolder && !item.mediaUrl.isNullOrBlank()) {
            thumb = VideoThumbnailExtractor.getThumbnail(item.mediaUrl)
        }
    }
    Surface(
        color = skin.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, skin.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(if (item.isFolder) skin.folderBg else skin.placeholderVideoBg),
                contentAlignment = Alignment.Center,
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!.asImageBitmap(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        if (item.isFolder) Icons.Rounded.Folder else Icons.Rounded.Movie,
                        contentDescription = item.title,
                        tint = if (item.isFolder) skin.amber else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(34.dp),
                    )
                }
                if (item.subtitleUrl != null) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = skin.emerald,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp),
                    ) {
                        Text(
                            "SUB",
                            color = Color(0xFF071124),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
                if (progress != null && progress.durationMs > 0) {
                    LinearProgressIndicator(
                        progress = { (progress.positionMs.toFloat() / progress.durationMs.toFloat()).coerceIn(0f, 1f) },
                        color = skin.coral,
                        trackColor = Color.Black.copy(alpha = 0.35f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter),
                    )
                }
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelMedium,
                color = skin.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(8.dp),
            )
        }
    }
}
