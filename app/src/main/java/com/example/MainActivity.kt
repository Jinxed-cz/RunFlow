package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.FitnessMath
import com.example.data.local.RunnerProfileEntity
import com.example.export.ExportFormat
import com.example.export.WorkoutExporter
import com.example.ui.components.DomyosTopHeader
import com.example.ui.components.RunnerWatermarkBackground
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.CompareScreen
import com.example.ui.screens.ConnectionBottomSheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveWorkoutScreen
import com.example.ui.screens.ManualWorkoutLogDialog
import com.example.ui.screens.MediaHubScreen
import com.example.ui.screens.OnboardingRunnerDialog
import com.example.ui.screens.ProgramEditorScreen
import com.example.ui.screens.ProgramsScreen
import com.example.ui.screens.RunnerEditorDialog
import com.example.ui.screens.SettingsBottomSheet
import com.example.ui.screens.StatsScreen
import com.example.ui.state.AppTab
import com.example.ui.state.MainViewModel
import com.example.ui.theme.DomyosRunTheme
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SecondaryEmerald
import com.example.ui.theme.TertiaryCoral

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DomyosRunTheme {
                RunFlowApp()
            }
        }
    }
}

@Composable
fun RunFlowApp(
    viewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val runners by viewModel.runners.collectAsStateWithLifecycle()
    val programs by viewModel.programs.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val workouts by viewModel.workouts.collectAsStateWithLifecycle()
    val allWorkouts by viewModel.allWorkouts.collectAsStateWithLifecycle()
    val weightEntries by viewModel.weightEntries.collectAsStateWithLifecycle()
    val dlnaServers by viewModel.dlnaServers.collectAsStateWithLifecycle()
    val playbackProgress by viewModel.playbackProgress.collectAsStateWithLifecycle()
    val favoriteRadios by viewModel.favoriteRadios.collectAsStateWithLifecycle()
    val radioState by viewModel.radioState.collectAsStateWithLifecycle()
    val radioSearchResults by viewModel.radioSearchResults.collectAsStateWithLifecycle()
    val isSearchingRadio by viewModel.isSearchingRadio.collectAsStateWithLifecycle()
    val radioSearchError by viewModel.radioSearchError.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val treadmillProfile by viewModel.activeTreadmillProfile.collectAsStateWithLifecycle()
    val detectedSpeedRange by viewModel.bleManager.detectedSpeedRange.collectAsStateWithLifecycle()
    val detectedInclineRange by viewModel.bleManager.detectedInclineRange.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val selectedLevel by viewModel.selectedLevel.collectAsStateWithLifecycle()
    val selectedProgramId by viewModel.selectedProgramId.collectAsStateWithLifecycle()
    val addExtraWarmup by viewModel.addExtraWarmup.collectAsStateWithLifecycle()
    val pacerConfig by viewModel.pacerConfig.collectAsStateWithLifecycle()
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val isMediaSplitMode by viewModel.isMediaSplitMode.collectAsStateWithLifecycle()
    val isMediaFullscreen by viewModel.isMediaFullscreen.collectAsStateWithLifecycle()
    val pendingWorkout by viewModel.pendingWorkout.collectAsStateWithLifecycle()
    val activeKinoMedia by viewModel.activeKinoMedia.collectAsStateWithLifecycle()
    val isScanningDlna by viewModel.isScanningDlna.collectAsStateWithLifecycle()
    val selectedWorkoutDetailId by viewModel.selectedWorkoutDetailId.collectAsStateWithLifecycle()
    val postRunSummaryId by viewModel.postRunSummaryWorkoutId.collectAsStateWithLifecycle()
    val compareIdA by viewModel.compareIdA.collectAsStateWithLifecycle()
    val compareIdB by viewModel.compareIdB.collectAsStateWithLifecycle()
    val showConnectionSheet by viewModel.showConnectionSheet.collectAsStateWithLifecycle()
    val showSettingsSheet by viewModel.showSettingsSheet.collectAsStateWithLifecycle()
    val showProgramEditor by viewModel.showProgramEditor.collectAsStateWithLifecycle()
    val editingProgram by viewModel.editingProgram.collectAsStateWithLifecycle()
    val showManualLogDialog by viewModel.showManualLogDialog.collectAsStateWithLifecycle()
    val showCompareScreen by viewModel.showCompareScreen.collectAsStateWithLifecycle()
    val recoverableDraft by viewModel.recoverableDraft.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val isSeeded by viewModel.isSeeded.collectAsStateWithLifecycle()
    val startCountdownSec by viewModel.startCountdownSec.collectAsStateWithLifecycle()
    val isCountdownForMedia by viewModel.isCountdownForMedia.collectAsStateWithLifecycle()

    val view = LocalView.current
    val currentLang = AppLanguage.fromCode(settings.languageCode)
    val isMediaImmersive = isMediaFullscreen ||
        isCountdownForMedia ||
        (liveState.isActive && isMediaSplitMode)

    // Master screen-on lock: guarantees display NEVER sleeps during workouts, radio, video, or visualizer
    val keepScreenAwake = liveState.isActive ||
        isCountdownForMedia ||
        radioState.isPlaying ||
        radioState.isBuffering ||
        isMediaFullscreen ||
        activeKinoMedia != null

    DisposableEffect(keepScreenAwake, view) {
        val window = context.findActivityOrNull()?.window
        view.keepScreenOn = keepScreenAwake
        runCatching {
            if (keepScreenAwake) {
                window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            // Keep screen-on flag aligned only when the root composable genuinely exits
            if (!keepScreenAwake) {
                runCatching { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            }
        }
    }

    // Always use white status/navigation icons on dark app theme, and hide system bars in fullscreen media/run
    LaunchedEffect(isMediaImmersive) {
        val window = context.findActivityOrNull()?.window ?: return@LaunchedEffect
        runCatching {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isMediaImmersive) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val strings = remember(currentLang) { stringsFor(currentLang) }
    val activeRunner = remember(runners, settings.lastRunnerId) {
        runners.firstOrNull { it.id == settings.lastRunnerId } ?: runners.firstOrNull()
    }
    val lastRadio = remember(
        settings.lastRadioUuid,
        settings.lastRadioName,
        settings.lastRadioUrl,
        settings.lastRadioFavicon,
        settings.lastRadioTags,
        settings.lastRadioBitrate,
        settings.lastRadioCodec,
    ) {
        val url = settings.lastRadioUrl
        if (!url.isNullOrBlank()) {
            com.example.radio.RadioStation(
                uuid = settings.lastRadioUuid ?: url.hashCode().toString(),
                name = settings.lastRadioName ?: "Online rádio",
                streamUrl = url,
                faviconUrl = settings.lastRadioFavicon,
                tags = settings.lastRadioTags,
                bitrate = settings.lastRadioBitrate,
                codec = settings.lastRadioCodec,
            )
        } else null
    }
    val snackbarHostState = remember { SnackbarHostState() }

    // Direct runner editor modal opened straight from top bar dropdown (NO Settings sheet!)
    var directEditingRunner by remember { mutableStateOf<RunnerProfileEntity?>(null) }
    var showDirectAddRunner by remember { mutableStateOf(false) }

    val showOnboarding = isSeeded && !settings.onboardingCompleted &&
        (runners.isEmpty() || (workouts.isEmpty() && runners.singleOrNull()?.name == "Běžec 1"))

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }

    CompositionLocalProvider(LocalAppStrings provides strings) {
        // --- Overlays / Full-screen secondary destinations ---
        when {
            liveState.isActive && !isMediaSplitMode -> {
                Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                    LiveWorkoutScreen(
                        state = liveState,
                        treadmillProfile = treadmillProfile,
                        onAdjustSpeed = viewModel::adjustSpeed,
                        onAdjustIncline = viewModel::adjustIncline,
                        onTogglePause = viewModel::togglePause,
                        onStartCoolDown = viewModel::startCoolDown,
                        onToggleHolderMode = viewModel::toggleHolderMode,
                        onToggleScreenLock = viewModel::toggleScreenLock,
                        onOpenMediaSplit = { viewModel.toggleMediaSplitMode(true) },
                        onReconnectClick = { viewModel.openConnectionSheet(true) },
                        onFinishSave = viewModel::finishAndSaveWorkout,
                        onDiscard = viewModel::discardActiveWorkout,
                    )
                }
            }
            showProgramEditor -> {
                Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                    ProgramEditorScreen(
                        existing = editingProgram,
                        onSave = viewModel::saveCustomProgram,
                        onCancel = viewModel::closeProgramEditor,
                    )
                }
            }
            showCompareScreen -> {
                Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                    CompareScreen(
                        workouts = workouts,
                        idA = compareIdA,
                        idB = compareIdB,
                        onSelectA = viewModel::setCompareA,
                        onSelectB = viewModel::setCompareB,
                        onClose = viewModel::closeCompare,
                    )
                }
            }
            else -> {
                val showMediaNow = selectedTab == AppTab.MEDIA || (liveState.isActive && isMediaSplitMode) || isCountdownForMedia
                val hideChromeForMedia = isMediaFullscreen || isCountdownForMedia || (liveState.isActive && isMediaSplitMode)

                // --- Main Adaptive App Shell (Compact -> Bottom NavigationBar; Medium/Expanded -> NavigationRail) ---
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    RunnerWatermarkBackground(performanceMode = settings.performanceMode) {
                        Scaffold(
                            containerColor = Color.Transparent,
                            contentWindowInsets = if (hideChromeForMedia) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            bottomBar = {
                                if (!useNavRail && !hideChromeForMedia) {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        tonalElevation = 0.dp,
                                    ) {
                                        AppTab.entries.forEach { tab ->
                                            val label = tabLabel(tab, strings)
                                            NavigationBarItem(
                                                selected = selectedTab == tab,
                                                onClick = { viewModel.selectTab(tab) },
                                                icon = { Icon(tabIcon(tab), contentDescription = label) },
                                                label = { Text(label, maxLines = 1) },
                                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                            )
                                        }
                                    }
                                }
                            },
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding),
                            ) {
                                if (useNavRail && !hideChromeForMedia) {
                                    NavigationRail(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.fillMaxHeight(),
                                    ) {
                                        Spacer(modifier = Modifier.weight(0.2f))
                                        AppTab.entries.forEach { tab ->
                                            val label = tabLabel(tab, strings)
                                            NavigationRailItem(
                                                selected = selectedTab == tab,
                                                onClick = { viewModel.selectTab(tab) },
                                                icon = { Icon(tabIcon(tab), contentDescription = label) },
                                                label = { Text(label, maxLines = 1) },
                                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}"),
                                            )
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }

                                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    if (!hideChromeForMedia) {
                                        DomyosTopHeader(
                                            runner = activeRunner,
                                            runners = runners,
                                            treadmillName = if (currentLang == AppLanguage.CS) treadmillProfile.nameCs else treadmillProfile.nameEn,
                                            connectionState = connectionState,
                                            autoConnectEnabled = settings.autoConnectEnabled,
                                            onSelectRunner = viewModel::selectRunner,
                                            onEditRunner = { r ->
                                                showDirectAddRunner = false
                                                directEditingRunner = r
                                            },
                                            onAddRunner = {
                                                directEditingRunner = null
                                                showDirectAddRunner = true
                                            },
                                            onConnectionClick = { viewModel.openConnectionSheet(true) },
                                            onSettingsClick = {
                                                viewModel.openSettingsSheet(true)
                                            },
                                        )
                                    }

                                    // Keep MediaHubScreen in a stable slot so playback NEVER reloads when entering split-view!
                                    if (showMediaNow) {
                                        MediaHubScreen(
                                            settings = settings,
                                            liveState = liveState,
                                            pendingWorkout = pendingWorkout,
                                            treadmillProfile = treadmillProfile,
                                            dlnaServers = dlnaServers,
                                            playbackProgress = playbackProgress,
                                            activeKinoMedia = activeKinoMedia,
                                            isScanningDlna = isScanningDlna,
                                            favoriteRadios = favoriteRadios,
                                            radioState = radioState,
                                            lastRadio = lastRadio,
                                            radioSearchResults = radioSearchResults,
                                            isSearchingRadio = isSearchingRadio,
                                            radioSearchError = radioSearchError,
                                            isFullscreen = isMediaFullscreen,
                                            hideChromeForCountdown = isCountdownForMedia,
                                            onSetMediaSource = viewModel::setMediaSource,
                                            onSetMediaDarkTheme = viewModel::setMediaDarkTheme,
                                            onSetFullscreen = viewModel::setMediaFullscreen,
                                            onDiscoverDlna = viewModel::discoverDlnaServers,
                                            onAddManualDlna = viewModel::addManualDlnaServer,
                                            onDeleteDlna = viewModel::deleteDlnaServer,
                                            onPlayKinoItem = viewModel::playKinoItem,
                                            onPlayLocalUri = viewModel::playLocalMediaUri,
                                            onCloseKinoMedia = viewModel::closeActiveKinoMedia,
                                            onSaveKinoProgress = viewModel::saveKinoProgress,
                                            onSetKinoEngine = viewModel::setKinoEngineMode,
                                            onSetKinoViewMode = viewModel::setKinoViewMode,
                                            onSetKinoGridSize = viewModel::setKinoGridSize,
                                            onSetKinoVolumeBoost = viewModel::setKinoVolumeBoost,
                                            onSetKinoSubtitles = viewModel::setKinoSubtitlesEnabled,
                                            onSetKinoSubtitleEncoding = viewModel::setKinoSubtitleEncoding,
                                            onSetKinoEqPreset = viewModel::setKinoEqPreset,
                                            onSearchRadio = viewModel::searchRadioStations,
                                            onLoadTopCzechRadios = viewModel::loadTopCzechRadios,
                                            onSearchRadioByTag = viewModel::searchRadioByTag,
                                            onPlayRadioStation = viewModel::playRadioStation,
                                            onPlayCustomRadioUrl = viewModel::playCustomRadioUrl,
                                            onToggleRadioPause = viewModel::toggleRadioPause,
                                            onStopRadio = viewModel::stopRadio,
                                            onRadioVolumeChange = viewModel::setRadioVolume,
                                            onToggleFavoriteRadio = viewModel::toggleFavoriteRadio,
                                            radioSpectrumAnalyzer = viewModel.radioSpectrumAnalyzer,
                                            onSelectRadioVisualizer = viewModel::setRadioVisualizerIndex,
                                            onClearPendingWorkout = viewModel::clearPendingWorkout,
                                            onStartFreeRunWithMedia = viewModel::startPreparedOrFreeRun,
                                            onAdjustSpeed = viewModel::adjustSpeed,
                                            onAdjustIncline = viewModel::adjustIncline,
                                            onTogglePause = viewModel::togglePause,
                                            onFinishWorkout = { viewModel.finishAndSaveWorkout() },
                                            modifier = Modifier.weight(1f).fillMaxWidth(),
                                        )
                                    } else {
                                        // Direct tab switch (no full-screen Crossfade offscreen alpha layer) for crisp performance on slower tablets
                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                            when (selectedTab) {
                                                AppTab.HOME -> HomeScreen(
                                                    runner = activeRunner,
                                                    allRunners = runners,
                                                    workouts = workouts,
                                                    allWorkouts = allWorkouts,
                                                    programs = programs,
                                                    favorites = favorites,
                                                    treadmillProfile = treadmillProfile,
                                                    selectedMode = selectedMode,
                                                    recoverableDraft = recoverableDraft,
                                                    onSelectModeAndOpen = { mode ->
                                                        viewModel.selectMode(mode)
                                                        viewModel.selectTab(AppTab.PROGRAMS)
                                                    },
                                                    onStartFreeRun = { viewModel.startFreeRun() },
                                                    onStartFreeRunWithMedia = viewModel::prepareFreeRunForMedia,
                                                    onStartFavorite = { prog, lvl ->
                                                        viewModel.startProgramWorkout(prog, lvl)
                                                    },
                                                    onResumeDraft = viewModel::resumeRecoverableDraft,
                                                    onSaveDraft = viewModel::saveRecoverableDraftNow,
                                                    onDiscardDraft = viewModel::discardRecoverableDraft,
                                                    onOpenStats = { viewModel.selectTab(AppTab.STATS) },
                                                )
                                                AppTab.PROGRAMS -> ProgramsScreen(
                                                    programs = programs,
                                                    favorites = favorites,
                                                    weightKg = activeRunner?.weightKg ?: 75.0,
                                                    treadmillProfile = treadmillProfile,
                                                    selectedMode = selectedMode,
                                                    selectedProgramId = selectedProgramId,
                                                    selectedLevel = selectedLevel,
                                                    addExtraWarmup = addExtraWarmup,
                                                    pacerConfig = pacerConfig,
                                                    onSelectMode = viewModel::selectMode,
                                                    onSelectProgram = viewModel::selectProgram,
                                                    onLevelChange = viewModel::setLevel,
                                                    onToggleExtraWarmup = viewModel::setAddExtraWarmup,
                                                    onPacerChange = viewModel::setPacerConfig,
                                                    onToggleFavorite = viewModel::toggleFavorite,
                                                    onStartProgram = { prog, lvl ->
                                                        viewModel.startProgramWorkout(prog, lvl)
                                                    },
                                                    onStartProgramWithMedia = viewModel::prepareProgramForMedia,
                                                    onCreateNewProgram = { viewModel.openProgramEditor(null) },
                                                    onEditProgram = { viewModel.openProgramEditor(it) },
                                                    onDuplicateProgram = viewModel::duplicateProgramAsCustom,
                                                    onDeleteProgram = viewModel::deleteCustomProgram,
                                                )
                                                AppTab.HISTORY -> HistoryScreen(
                                                    workouts = workouts,
                                                    selectedWorkoutId = selectedWorkoutDetailId,
                                                    onSelectWorkout = viewModel::selectWorkoutDetail,
                                                    onOpenCompare = viewModel::openCompare,
                                                    onOpenManualLog = { viewModel.openManualLogDialog(true) },
                                                    onUpdateWorkoutMeta = viewModel::updateWorkoutMeta,
                                                    onDeleteWorkout = viewModel::deleteWorkout,
                                                    onStartFirstRun = { viewModel.startFreeRun() },
                                                )
                                                AppTab.STATS -> StatsScreen(
                                                    runner = activeRunner,
                                                    workouts = workouts,
                                                    weightEntries = weightEntries,
                                                    onLogWeight = viewModel::logWeight,
                                                    onDeleteWeight = viewModel::deleteWeightEntry,
                                                    onStartFirstRun = { viewModel.startFreeRun() },
                                                )
                                                AppTab.MEDIA -> Unit
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- Shared Modal Sheets & Dialogs ---
        if (showConnectionSheet) {
            ConnectionBottomSheet(
                connectionState = connectionState,
                treadmillProfile = treadmillProfile,
                settings = settings,
                hasBlePermissions = viewModel.bleManager.hasBlePermissions(),
                detectedSpeedRange = detectedSpeedRange,
                detectedInclineRange = detectedInclineRange,
                onToggleAutoConnect = viewModel::setAutoConnectEnabled,
                onToggleShowAllBle = viewModel::setShowAllBleDevices,
                onStartScan = viewModel::startBleScan,
                onStopScan = viewModel::stopBleScan,
                onConnectDevice = viewModel::connectBleDevice,
                onStartSimulation = viewModel::startSimulationMode,
                onDisconnect = viewModel::disconnectTreadmill,
                onForgetSaved = viewModel::forgetSavedTreadmill,
                onDismiss = { viewModel.openConnectionSheet(false) },
            )
        }

        if (showSettingsSheet) {
            SettingsBottomSheet(
                runners = runners,
                activeRunnerId = activeRunner?.id ?: 0L,
                workouts = workouts,
                settings = settings,
                treadmillProfile = treadmillProfile,
                onSelectRunner = viewModel::selectRunner,
                onSaveRunner = viewModel::saveRunner,
                onDeleteRunner = viewModel::deleteRunner,
                onSetLanguage = viewModel::setLanguage,
                onSelectTreadmillProfile = viewModel::selectTreadmillProfile,
                onSaveCustomTreadmillLimits = viewModel::setCustomTreadmillLimits,
                onToggleAutoConnect = viewModel::setAutoConnectEnabled,
                onToggleDefaultWarmup = viewModel::setDefaultWarmupCooldown,
                onTogglePerformanceMode = viewModel::setPerformanceMode,
                onExportJsonBackup = viewModel::exportJsonBackup,
                onImportJsonBackup = viewModel::importJsonBackup,
                onOpenConnection = { viewModel.openConnectionSheet(true) },
                onForgetSavedDevice = viewModel::forgetSavedTreadmill,
                onDismiss = { viewModel.openSettingsSheet(false) },
            )
        }

        // Direct Runner Add/Edit Dialog from top bar dropdown (NEVER opens Settings sheet!)
        if (showDirectAddRunner || directEditingRunner != null) {
            RunnerEditorDialog(
                existing = directEditingRunner,
                defaultColorIdx = runners.size % com.example.ui.theme.RunnerAvatarPalette.size,
                onSave = {
                    viewModel.saveRunner(it)
                    showDirectAddRunner = false
                    directEditingRunner = null
                },
                onDismiss = {
                    showDirectAddRunner = false
                    directEditingRunner = null
                },
            )
        }

        // First-launch runner profile setup (replaces preset placeholder runner!)
        if (showOnboarding) {
            OnboardingRunnerDialog(
                currentLanguage = currentLang,
                initialTreadmillId = settings.treadmillProfileId,
                onSetLanguage = viewModel::setLanguage,
                onComplete = viewModel::completeOnboarding,
            )
        }

        if (showManualLogDialog) {
            ManualWorkoutLogDialog(
                onSave = viewModel::logManualWorkout,
                onDismiss = { viewModel.openManualLogDialog(false) },
            )
        }

        // Post-Run Smart Coaching Summary Dialog with Strava TCX export + Keep watching video!
        val summaryWorkout = postRunSummaryId?.let { id -> workouts.firstOrNull { it.id == id } }
        if (summaryWorkout != null) {
            val insight = remember(summaryWorkout, workouts) {
                FitnessMath.buildPostRunInsight(summaryWorkout, workouts)
            }
            AlertDialog(
                onDismissRequest = viewModel::dismissPostRunSummary,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PrimaryBlue)
                        Text(insight.headline)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "${FitnessMath.formatDistanceKm(summaryWorkout.distanceMeters)} • ${FitnessMath.formatDuration(summaryWorkout.durationSec)} • ${summaryWorkout.calories} kcal",
                            style = MaterialTheme.typography.titleSmall,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.Bold,
                        )
                        Text("Zátěž: ${insight.loadLabel} (${insight.loadScore}/100)", style = MaterialTheme.typography.labelLarge)
                        Text(insight.pacingSummary, style = MaterialTheme.typography.bodySmall)
                        Text(insight.elevationNote, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Doporučená regenerace: ~${insight.recoveryHours} hod • Další tip: ${insight.recommendedNextMode.titleCs}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SecondaryEmerald,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            WorkoutExporter.shareWorkout(context, summaryWorkout, ExportFormat.TCX)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TertiaryCoral),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Strava TCX")
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = { viewModel.keepWatchingAfterRun() },
                            modifier = Modifier.testTag("keep_watching_btn"),
                        ) { Text(strings.mediaKeepWatching) }
                        TextButton(
                            onClick = {
                                viewModel.dismissPostRunSummary()
                                viewModel.selectTab(AppTab.HISTORY)
                                viewModel.selectWorkoutDetail(summaryWorkout.id)
                            },
                        ) { Text("Detail") }
                    }
                },
            )
        }
        // Centered 3-second start countdown overlay (3 -> 2 -> 1)
        AnimatedVisibility(
            visible = startCountdownSec != null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(180)),
        ) {
            StartCountdownOverlay(
                seconds = startCountdownSec ?: 1,
                isCs = currentLang == AppLanguage.CS,
                onCancel = viewModel::cancelStartCountdown,
            )
        }
    }
}

@Composable
private fun StartCountdownOverlay(
    seconds: Int,
    isCs: Boolean,
    onCancel: () -> Unit,
) {
    val accent = when (seconds) {
        1 -> TertiaryCoral
        2 -> Color(0xFF818CF8)
        else -> PrimaryBlue
    }
    val sweepFraction by animateFloatAsState(
        targetValue = seconds / 3f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "countdownSweep",
    )
    val scaleAnim by animateFloatAsState(
        targetValue = if (seconds == 1) 1.08f else 1.0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "countdownScale",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8060A14))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .testTag("start_countdown_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                text = if (isCs) "Připravte se" else "Get ready",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFE2E8F5),
                letterSpacing = 1.sp,
            )

            Box(
                modifier = Modifier
                    .size(216.dp)
                    .scale(scaleAnim),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 10.dp.toPx()
                    drawCircle(
                        color = Color.White.copy(alpha = 0.14f),
                        style = Stroke(width = strokeW),
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(PrimaryBlue, accent, TertiaryCoral, PrimaryBlue),
                        ),
                        startAngle = -90f,
                        sweepAngle = 360f * sweepFraction,
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(accent.copy(alpha = 0.30f), Color(0xFF0A0F1A).copy(alpha = 0.85f)),
                            ),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = seconds.toString(),
                        fontSize = 118.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        modifier = Modifier.testTag("countdown_number"),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0x99121A2B),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                modifier = Modifier
                    .height(48.dp)
                    .clickable(onClick = onCancel)
                    .testTag("countdown_cancel_btn"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = if (isCs) "Zrušit" else "Cancel",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (isCs) "Zrušit" else "Cancel",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

private fun Context.findActivityOrNull(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private fun tabIcon(tab: AppTab) = when (tab) {
    AppTab.HOME -> Icons.Rounded.Home
    AppTab.PROGRAMS -> Icons.AutoMirrored.Rounded.ListAlt
    AppTab.MEDIA -> Icons.Rounded.SmartDisplay
    AppTab.HISTORY -> Icons.Rounded.History
    AppTab.STATS -> Icons.Rounded.BarChart
}

private fun tabLabel(tab: AppTab, strings: AppStrings) = when (tab) {
    AppTab.HOME -> strings.tabHome
    AppTab.PROGRAMS -> strings.tabPrograms
    AppTab.MEDIA -> strings.tabMedia
    AppTab.HISTORY -> strings.tabHistory
    AppTab.STATS -> strings.tabStats
}
