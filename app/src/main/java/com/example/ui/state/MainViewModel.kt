package com.example.ui.state

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ble.BleConnectionState
import com.example.ble.ConnectionMode
import com.example.ble.FtmsBleManager
import com.example.browser.AdBlockEngine
import com.example.browser.AdBlockUiState
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.local.AppSettings
import com.example.data.local.BrowserBookmarkEntity
import com.example.data.local.BuiltInPrograms
import com.example.data.local.DlnaServerEntity
import com.example.data.local.FavoriteProgramEntity
import com.example.data.local.FavoriteRadioEntity
import com.example.data.local.FitnessMath
import com.example.data.local.JsonCodecs
import com.example.data.local.PlaybackProgressEntity
import com.example.data.local.RunnerProfileEntity
import com.example.data.local.TrainingProgramEntity
import com.example.data.local.WeightEntryEntity
import com.example.data.local.WorkoutEntity
import com.example.data.model.ActiveSessionDraft
import com.example.data.model.PacerConfig
import com.example.data.model.ProgramSegment
import com.example.data.model.SegmentType
import com.example.data.model.TargetType
import com.example.data.model.TrainingMode
import com.example.data.model.TreadmillProfile
import com.example.data.model.TreadmillProfiles
import com.example.data.model.TreadmillSpec
import com.example.data.model.WorkoutSample
import com.example.data.repository.DomyosRepository
import com.example.export.JsonBackupManager
import com.example.kinolan.DlnaClient
import com.example.kinolan.DlnaMediaItem
import com.example.radio.RadioBrowserClient
import com.example.radio.RadioPlaybackState
import com.example.radio.RadioPlayerManager
import com.example.radio.RadioStation
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AppTab {
    HOME,
    PROGRAMS,
    MEDIA,
    HISTORY,
    STATS,
}

data class ActiveMediaSelection(
    val title: String,
    val url: String,
    val subtitleUrl: String? = null,
    val initialPositionMs: Long = 0L,
)

data class PendingWorkoutConfig(
    val program: TrainingProgramEntity?,
    val title: String,
    val modeId: String,
    val level: Int,
    val extraWarmup: Boolean,
    val pacer: PacerConfig,
    val estimatedDurationSec: Int,
    val estimatedDistanceMeters: Double,
)

data class LiveWorkoutState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val isCoolDown: Boolean = false,
    val isHolderMode: Boolean = false,
    val isScreenLocked: Boolean = false,
    val isSimulated: Boolean = false,
    val disconnectedDuringRun: Boolean = false,
    val programId: Long? = null,
    val programTitle: String = "Volný běh",
    val modeId: String = TrainingMode.ENDURANCE.id,
    val level: Int = 2,
    val segments: List<ProgramSegment> = emptyList(),
    val currentSegmentIndex: Int = 0,
    val segmentElapsedSec: Int = 0,
    val pacer: PacerConfig = PacerConfig(),
    val startedAtMillis: Long = 0L,
    val elapsedSec: Int = 0,
    val distanceMeters: Double = 0.0,
    val elevationGainMeters: Double = 0.0,
    val calories: Double = 0.0,
    val targetSpeedKmh: Double = 6.0,
    val currentSpeedKmh: Double = 6.0,
    val targetInclinePct: Double = 0.0,
    val currentInclinePct: Double = 0.0,
    val heartRateBpm: Int? = null,
    val samples: List<WorkoutSample> = emptyList(),
) {
    val currentSegment: ProgramSegment?
        get() = segments.getOrNull(currentSegmentIndex)
    val nextSegment: ProgramSegment?
        get() = segments.getOrNull(currentSegmentIndex + 1)
    val currentSegmentRemainingSec: Int
        get() = currentSegment?.let { (it.durationSec - segmentElapsedSec).coerceAtLeast(0) } ?: 0
    val totalProgramDurationSec: Int
        get() = segments.sumOf { it.durationSec }
    val currentPaceSecPerKm: Int
        get() = FitnessMath.paceSecPerKm(currentSpeedKmh)
    val currentGapPaceSecPerKm: Int
        get() = FitnessMath.gapPaceSecPerKm(currentSpeedKmh, currentInclinePct)
    val avgSpeedKmh: Double
        get() = if (elapsedSec > 0) (distanceMeters / elapsedSec) * 3.6 else 0.0

    val pacerDeltaSec: Int?
        get() {
            if (pacer.targetType == TargetType.NONE || pacer.targetPaceSecPerKm <= 0 || distanceMeters < 50.0) {
                return null
            }
            val expectedTimeSec = (distanceMeters / 1000.0) * pacer.targetPaceSecPerKm
            return (expectedTimeSec - elapsedSec).roundToInt()
        }

    val targetProgressFraction: Float?
        get() = when (pacer.targetType) {
            TargetType.NONE -> if (totalProgramDurationSec > 0) {
                (elapsedSec.toFloat() / totalProgramDurationSec.toFloat()).coerceIn(0f, 1f)
            } else null
            TargetType.DISTANCE -> ((distanceMeters / 1000.0) / pacer.targetValue.coerceAtLeast(0.1)).toFloat().coerceIn(0f, 1f)
            TargetType.TIME -> (elapsedSec / (pacer.targetValue * 60.0).coerceAtLeast(60.0)).toFloat().coerceIn(0f, 1f)
            TargetType.CALORIES -> (calories / pacer.targetValue.coerceAtLeast(10.0)).toFloat().coerceIn(0f, 1f)
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val prefs = AppPreferences(application)
    private val repository = DomyosRepository(db, prefs)
    val bleManager = FtmsBleManager(application)
    val adBlockEngine = AdBlockEngine(application)
    private val radioPlayer = RadioPlayerManager(application)

    val settings: StateFlow<AppSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val runners: StateFlow<List<RunnerProfileEntity>> = repository.allRunners
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val programs: StateFlow<List<TrainingProgramEntity>> = repository.allPrograms
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allWorkouts: StateFlow<List<WorkoutEntity>> = repository.allWorkouts
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val bookmarks: StateFlow<List<BrowserBookmarkEntity>> = repository.allBookmarks
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dlnaServers: StateFlow<List<DlnaServerEntity>> = repository.allDlnaServers
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val playbackProgress: StateFlow<List<PlaybackProgressEntity>> = repository.allPlaybackProgress
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favoriteRadios: StateFlow<List<FavoriteRadioEntity>> = repository.allFavoriteRadios
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val radioState: StateFlow<RadioPlaybackState> = radioPlayer.state
    val radioSpectrumAnalyzer = radioPlayer.spectrumAnalyzer

    private val _radioSearchResults = MutableStateFlow<List<RadioStation>>(emptyList())
    val radioSearchResults: StateFlow<List<RadioStation>> = _radioSearchResults.asStateFlow()

    private val _isSearchingRadio = MutableStateFlow(false)
    val isSearchingRadio: StateFlow<Boolean> = _isSearchingRadio.asStateFlow()

    private val _radioSearchError = MutableStateFlow<String?>(null)
    val radioSearchError: StateFlow<String?> = _radioSearchError.asStateFlow()

    val connectionState: StateFlow<BleConnectionState> = bleManager.connectionState
    val adBlockState: StateFlow<AdBlockUiState> = adBlockEngine.state

    val activeTreadmillProfile: StateFlow<TreadmillProfile> = combine(
        settings,
        bleManager.detectedSpeedRange,
        bleManager.detectedInclineRange,
    ) { s, spdRange, incRange ->
        TreadmillProfiles.resolve(
            profileId = s.treadmillProfileId,
            customMinSpeed = s.customMinSpeed,
            customMaxSpeed = s.customMaxSpeed,
            customMaxIncline = s.customMaxIncline,
            detectedSpeedRange = spdRange,
            detectedInclineRange = incRange,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, TreadmillProfiles.DOMYOS_T900D)

    private val activeRunnerIdFlow = settings.map { it.lastRunnerId }.distinctUntilChanged()

    val favorites: StateFlow<List<FavoriteProgramEntity>> = activeRunnerIdFlow
        .flatMapLatest { id -> if (id > 0L) repository.observeFavorites(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val workouts: StateFlow<List<WorkoutEntity>> = activeRunnerIdFlow
        .flatMapLatest { id -> if (id > 0L) repository.observeWorkouts(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val weightEntries: StateFlow<List<WeightEntryEntity>> = activeRunnerIdFlow
        .flatMapLatest { id -> if (id > 0L) repository.observeWeights(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _selectedMode = MutableStateFlow(TrainingMode.FAT_BURN)
    val selectedMode: StateFlow<TrainingMode> = _selectedMode.asStateFlow()

    private val _selectedLevel = MutableStateFlow(2)
    val selectedLevel: StateFlow<Int> = _selectedLevel.asStateFlow()

    private val _selectedProgramId = MutableStateFlow<Long?>(null)
    val selectedProgramId: StateFlow<Long?> = _selectedProgramId.asStateFlow()

    private val _addExtraWarmup = MutableStateFlow(false)
    val addExtraWarmup: StateFlow<Boolean> = _addExtraWarmup.asStateFlow()

    private val _pacerConfig = MutableStateFlow(PacerConfig())
    val pacerConfig: StateFlow<PacerConfig> = _pacerConfig.asStateFlow()

    private val _liveState = MutableStateFlow(LiveWorkoutState())
    val liveState: StateFlow<LiveWorkoutState> = _liveState.asStateFlow()

    private val _isMediaSplitMode = MutableStateFlow(false)
    val isMediaSplitMode: StateFlow<Boolean> = _isMediaSplitMode.asStateFlow()

    private val _isMediaFullscreen = MutableStateFlow(false)
    val isMediaFullscreen: StateFlow<Boolean> = _isMediaFullscreen.asStateFlow()

    private val _pendingWorkout = MutableStateFlow<PendingWorkoutConfig?>(null)
    val pendingWorkout: StateFlow<PendingWorkoutConfig?> = _pendingWorkout.asStateFlow()

    private val _activeKinoMedia = MutableStateFlow<ActiveMediaSelection?>(null)
    val activeKinoMedia: StateFlow<ActiveMediaSelection?> = _activeKinoMedia.asStateFlow()

    private var lastKinoSelection: ActiveMediaSelection? = null

    private val _isScanningDlna = MutableStateFlow(false)
    val isScanningDlna: StateFlow<Boolean> = _isScanningDlna.asStateFlow()

    private val _selectedWorkoutDetailId = MutableStateFlow<Long?>(null)
    val selectedWorkoutDetailId: StateFlow<Long?> = _selectedWorkoutDetailId.asStateFlow()

    private val _postRunSummaryWorkoutId = MutableStateFlow<Long?>(null)
    val postRunSummaryWorkoutId: StateFlow<Long?> = _postRunSummaryWorkoutId.asStateFlow()

    private val _compareIdA = MutableStateFlow<Long?>(null)
    val compareIdA: StateFlow<Long?> = _compareIdA.asStateFlow()
    private val _compareIdB = MutableStateFlow<Long?>(null)
    val compareIdB: StateFlow<Long?> = _compareIdB.asStateFlow()

    private val _showConnectionSheet = MutableStateFlow(false)
    val showConnectionSheet: StateFlow<Boolean> = _showConnectionSheet.asStateFlow()

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _showProgramEditor = MutableStateFlow(false)
    val showProgramEditor: StateFlow<Boolean> = _showProgramEditor.asStateFlow()

    private val _editingProgram = MutableStateFlow<TrainingProgramEntity?>(null)
    val editingProgram: StateFlow<TrainingProgramEntity?> = _editingProgram.asStateFlow()

    private val _showManualLogDialog = MutableStateFlow(false)
    val showManualLogDialog: StateFlow<Boolean> = _showManualLogDialog.asStateFlow()

    private val _showCompareScreen = MutableStateFlow(false)
    val showCompareScreen: StateFlow<Boolean> = _showCompareScreen.asStateFlow()

    private val _recoverableDraft = MutableStateFlow<ActiveSessionDraft?>(null)
    val recoverableDraft: StateFlow<ActiveSessionDraft?> = _recoverableDraft.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isSeeded = MutableStateFlow(false)
    val isSeeded: StateFlow<Boolean> = _isSeeded.asStateFlow()

    private val _startCountdownSec = MutableStateFlow<Int?>(null)
    val startCountdownSec: StateFlow<Int?> = _startCountdownSec.asStateFlow()

    private val _isCountdownForMedia = MutableStateFlow(false)
    val isCountdownForMedia: StateFlow<Boolean> = _isCountdownForMedia.asStateFlow()

    private var tickerJob: Job? = null
    private var countdownJob: Job? = null
    private var autoConnectAttempted = false

    init {
        viewModelScope.launch {
            val activeId = repository.ensureSeeded()
            _isSeeded.value = true
            delay(150)
            val s = settings.value
            _addExtraWarmup.value = s.defaultWarmupCooldown

            s.activeDraftJson?.let { json ->
                decodeDraft(json)?.let { _recoverableDraft.value = it }
            }

            // ONLY auto-connect if user explicitly enabled it in Menu/Settings!
            if (!autoConnectAttempted && s.autoConnectEnabled && !s.lastDeviceAddress.isNullOrBlank()) {
                autoConnectAttempted = true
                if (bleManager.hasBlePermissions() && bleManager.isBluetoothEnabled()) {
                    bleManager.connectToDevice(s.lastDeviceAddress, s.lastDeviceName)
                }
            }

            if (activeId > 0L && s.lastRunnerId == 0L) {
                repository.selectRunner(activeId)
            }
        }

        // Sync active treadmill limits to BLE manager
        viewModelScope.launch {
            activeTreadmillProfile.collect { p ->
                bleManager.updateActiveLimits(p.minSpeedKmh, p.maxSpeedKmh, p.maxInclinePct)
            }
        }

        viewModelScope.launch {
            bleManager.connectionState.collect { state ->
                if (state.mode == ConnectionMode.CONNECTED_BLE && !state.connectedAddress.isNullOrBlank()) {
                    val rid = currentRunner()?.id ?: settings.value.lastRunnerId
                    if (rid > 0L) {
                        repository.saveLastDevice(
                            address = state.connectedAddress,
                            name = state.connectedName ?: activeTreadmillProfile.value.nameCs,
                            runnerId = rid,
                        )
                    }
                }
                if (state.unexpectedDisconnect && _liveState.value.isActive && !_liveState.value.isSimulated) {
                    _liveState.update { it.copy(isPaused = true, disconnectedDuringRun = true) }
                    persistDraftSnapshot(wasDisconnected = true)
                    showMessage("Spojení s pásem přerušeno — běh pozastaven.")
                }
            }
        }
    }

    fun currentRunner(): RunnerProfileEntity? {
        val list = runners.value
        val activeId = settings.value.lastRunnerId
        return list.firstOrNull { it.id == activeId } ?: list.firstOrNull()
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun selectMode(mode: TrainingMode) {
        _selectedMode.value = mode
        val first = programs.value.firstOrNull { it.modeId == mode.id }
        _selectedProgramId.value = first?.id
        if (first != null) _selectedLevel.value = first.defaultLevel.coerceIn(TreadmillSpec.LEVEL_RANGE)
    }

    fun selectProgram(program: TrainingProgramEntity) {
        _selectedProgramId.value = program.id
        _selectedMode.value = TrainingMode.fromId(program.modeId)
        _selectedLevel.value = program.defaultLevel.coerceIn(TreadmillSpec.LEVEL_RANGE)
    }

    fun setLevel(level: Int) {
        _selectedLevel.value = level.coerceIn(TreadmillSpec.LEVEL_RANGE)
    }

    fun setAddExtraWarmup(enabled: Boolean) { _addExtraWarmup.value = enabled }
    fun setPacerConfig(config: PacerConfig) { _pacerConfig.value = config }
    fun openConnectionSheet(open: Boolean) { _showConnectionSheet.value = open }
    fun openSettingsSheet(open: Boolean) { _showSettingsSheet.value = open }
    fun openProgramEditor(program: TrainingProgramEntity? = null) { _editingProgram.value = program; _showProgramEditor.value = true }
    fun closeProgramEditor() { _showProgramEditor.value = false; _editingProgram.value = null }
    fun openManualLogDialog(open: Boolean) { _showManualLogDialog.value = open }
    fun selectWorkoutDetail(id: Long?) { _selectedWorkoutDetailId.value = id }
    fun dismissPostRunSummary() { _postRunSummaryWorkoutId.value = null }
    fun openCompare(idA: Long? = null, idB: Long? = null) {
        val list = workouts.value
        _compareIdA.value = idA ?: list.getOrNull(0)?.id
        _compareIdB.value = idB ?: list.getOrNull(1)?.id
        _showCompareScreen.value = true
    }
    fun closeCompare() { _showCompareScreen.value = false }
    fun setCompareA(id: Long) { _compareIdA.value = id }
    fun setCompareB(id: Long) { _compareIdB.value = id }
    fun clearToast() { _toastMessage.value = null }
    private fun showMessage(msg: String) { _toastMessage.value = msg }

    // --- Language & Treadmill Profile ---
    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { repository.setLanguage(lang.code) }
    }

    fun selectTreadmillProfile(profileId: String) {
        viewModelScope.launch {
            repository.setTreadmillProfile(profileId)
            showMessage("Profil pásu změněn.")
        }
    }

    fun setCustomTreadmillLimits(minS: Double, maxS: Double, maxI: Double) {
        viewModelScope.launch {
            repository.setCustomTreadmillLimits(minS, maxS, maxI)
            showMessage("Vlastní limity pásu uloženy.")
        }
    }

    fun setPerformanceMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setPerformanceMode(enabled)
        }
    }

    fun completeOnboarding(
        name: String,
        weightKg: Double,
        colorIndex: Int,
        treadmillProfileId: String,
    ) {
        viewModelScope.launch {
            val existingDefault = runners.value.singleOrNull()?.takeIf { it.name == "Běžec 1" }
            val profile = (existingDefault ?: RunnerProfileEntity(name = "")).copy(
                name = name.trim().ifBlank { "Běžec" },
                weightKg = weightKg.coerceIn(35.0, 180.0),
                colorIndex = colorIndex,
            )
            val savedId = repository.saveRunner(profile)
            repository.selectRunner(savedId)
            repository.setTreadmillProfile(treadmillProfileId)
            repository.setOnboardingCompleted(true)
            showMessage("Profil „${profile.name}“ připraven!")
        }
    }

    // --- Runner Profiles & Weight Tracking ---
    fun selectRunner(runnerId: Long) {
        viewModelScope.launch {
            repository.selectRunner(runnerId)
            val addr = connectionState.value.connectedAddress
            val name = connectionState.value.connectedName
            if (connectionState.value.mode == ConnectionMode.CONNECTED_BLE && addr != null && name != null) {
                repository.saveLastDevice(addr, name, runnerId)
            }
            _selectedWorkoutDetailId.value = null
        }
    }

    fun saveRunner(profile: RunnerProfileEntity) {
        viewModelScope.launch {
            val id = repository.saveRunner(profile)
            if (profile.id == 0L) repository.selectRunner(id)
            showMessage("Profil „${profile.name}“ uložen.")
        }
    }

    fun deleteRunner(id: Long) {
        viewModelScope.launch {
            if (runners.value.size <= 1) {
                showMessage("Aspoň jeden profil běžce musí zůstat.")
                return@launch
            }
            repository.deleteRunner(id)
            runners.value.firstOrNull { it.id != id }?.let { repository.selectRunner(it.id) }
            showMessage("Profil odstraněn.")
        }
    }

    fun logWeight(weightKg: Double, note: String = "") {
        val r = currentRunner() ?: return
        viewModelScope.launch {
            repository.logWeight(r, weightKg.coerceIn(30.0, 220.0), note)
            showMessage("Váha ${FitnessMath.formatDecimal1(weightKg)} kg zapsána.")
        }
    }

    fun deleteWeightEntry(id: Long) {
        viewModelScope.launch { repository.deleteWeight(id) }
    }

    // --- Full JSON Backup & Restore ---
    fun exportJsonBackup(uri: Uri) {
        viewModelScope.launch {
            val res = JsonBackupManager.exportToUri(getApplication(), db, uri)
            res.onSuccess { showMessage("Záloha uložena ($it záznamů).") }
                .onFailure { showMessage("Chyba zálohy: ${it.localizedMessage}") }
        }
    }

    fun importJsonBackup(uri: Uri) {
        viewModelScope.launch {
            val res = JsonBackupManager.importFromUri(getApplication(), db, uri)
            res.onSuccess {
                repository.ensureSeeded()
                showMessage("Záloha obnovena ($it záznamů).")
            }.onFailure {
                showMessage("Chyba obnovy: ${it.localizedMessage}")
            }
        }
    }

    // --- Settings / BLE ---
    fun setAutoConnectEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoConnect(enabled) }
    }

    fun setDefaultWarmupCooldown(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDefaultWarmupCooldown(enabled)
            _addExtraWarmup.value = enabled
        }
    }

    fun setShowAllBleDevices(showAll: Boolean) {
        viewModelScope.launch { repository.setShowAllBleDevices(showAll) }
    }

    fun startBleScan() = bleManager.startScan(settings.value.showAllBleDevices)
    fun stopBleScan() = bleManager.stopScan()
    fun connectBleDevice(address: String, name: String) = bleManager.connectToDevice(address, name)
    fun startSimulationMode() {
        bleManager.startSimulationMode()
        _showConnectionSheet.value = false
        showMessage("Spuštěn testovací režim bez pásu.")
    }
    fun disconnectTreadmill() { bleManager.disconnect(); showMessage("Pás odpojen.") }
    fun forgetSavedTreadmill() { viewModelScope.launch { repository.clearLastDevice() } }

    // --- Media / Browser / AdBlock / KinoLAN ---
    fun setMediaSource(source: String) {
        if (source == "kinolan") {
            // Stop radio when switching back to KinoLAN video so audio never overlaps
            if (radioState.value.isPlaying || radioState.value.isBuffering) {
                radioPlayer.stop()
            }
            if (_activeKinoMedia.value == null && lastKinoSelection != null) {
                _activeKinoMedia.value = lastKinoSelection
            }
        } else if (source == "radio") {
            _activeKinoMedia.value?.let {
                lastKinoSelection = it
                _activeKinoMedia.value = null
            }
        }
        viewModelScope.launch {
            repository.setActiveMediaSource(source)
            currentRunner()?.let { repository.saveRunner(it.copy(preferredMediaSource = source)) }
        }
    }

    fun saveLastBrowserUrl(url: String) {
        viewModelScope.launch {
            repository.setLastBrowserUrl(url)
            currentRunner()?.let { repository.saveRunner(it.copy(lastBrowserUrl = url)) }
        }
    }

    fun setSplitRatio(ratio: Float) {
        viewModelScope.launch { repository.setSplitRatio(ratio) }
    }

    fun setMediaFullscreen(fullscreen: Boolean) {
        _isMediaFullscreen.value = fullscreen
    }

    fun toggleMediaSplitMode(enabled: Boolean) {
        _isMediaSplitMode.value = enabled
        if (enabled) _isMediaFullscreen.value = false
    }

    fun keepWatchingAfterRun() {
        _postRunSummaryWorkoutId.value = null
        _isMediaSplitMode.value = true
        _isMediaFullscreen.value = true
        _selectedTab.value = AppTab.MEDIA
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        adBlockEngine.setEnabled(enabled)
        viewModelScope.launch { repository.setAdBlockEnabled(enabled) }
    }

    fun updateAdBlockListsNow() {
        viewModelScope.launch {
            adBlockEngine.updateAllLists { ts -> repository.setAdBlockLastUpdated(ts) }
        }
    }

    fun addBookmark(title: String, url: String) {
        val clean = url.trim().let { if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it" }
        viewModelScope.launch { repository.saveBookmark(title.ifBlank { clean }, clean) }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { repository.deleteBookmark(id) }
    }

    fun discoverDlnaServers() {
        if (_isScanningDlna.value) return
        viewModelScope.launch {
            _isScanningDlna.value = true
            val found = DlnaClient.discoverServers(getApplication())
            found.forEach { repository.saveDlnaServer(it) }
            _isScanningDlna.value = false
            showMessage(if (found.isEmpty()) "V síti nenalezen žádný DLNA server." else "Nalezeno serverů: ${found.size}")
        }
    }

    fun addManualDlnaServer(urlOrIp: String) {
        viewModelScope.launch {
            val server = DlnaClient.fetchServerDescription(urlOrIp, isManual = true)
            if (server != null) {
                repository.saveDlnaServer(server)
                showMessage("Server „${server.name}“ přidán.")
            } else {
                showMessage("Server na adrese neodpovídá (zkontrolujte URL/port).")
            }
        }
    }

    fun deleteDlnaServer(id: Long) {
        viewModelScope.launch { repository.deleteDlnaServer(id) }
    }

    fun playKinoItem(item: DlnaMediaItem) {
        val url = item.mediaUrl ?: return
        radioPlayer.stop()
        viewModelScope.launch {
            val saved = repository.getPlaybackProgress(url)
            _activeKinoMedia.value = ActiveMediaSelection(
                title = item.title,
                url = url,
                subtitleUrl = item.subtitleUrl,
                initialPositionMs = if (saved != null && saved.durationMs > 0 && saved.positionMs < saved.durationMs - 15_000) saved.positionMs else 0L,
            )
            repository.setActiveMediaSource("kinolan")
        }
    }

    fun playLocalMediaUri(uri: Uri, title: String) {
        radioPlayer.stop()
        _activeKinoMedia.value = ActiveMediaSelection(title = title, url = uri.toString())
        viewModelScope.launch { repository.setActiveMediaSource("kinolan") }
    }

    fun closeActiveKinoMedia() {
        _activeKinoMedia.value = null
    }

    fun saveKinoProgress(url: String, title: String, posMs: Long, durMs: Long) {
        if (posMs < 2000L) return
        viewModelScope.launch { repository.savePlaybackProgress(url, title, posMs, durMs) }
    }

    fun setKinoEngineMode(mode: String) { viewModelScope.launch { repository.setKinoEngineMode(mode) } }
    fun setKinoViewMode(mode: String) { viewModelScope.launch { repository.setKinoViewMode(mode) } }
    fun setKinoGridSize(size: String) { viewModelScope.launch { repository.setKinoGridSize(size) } }
    fun setKinoVolumeBoost(pct: Int) { viewModelScope.launch { repository.setKinoVolumeBoost(pct) } }
    fun setKinoSubtitlesEnabled(enabled: Boolean) { viewModelScope.launch { repository.setKinoSubtitlesEnabled(enabled) } }
    fun setKinoSubtitleEncoding(enc: String) { viewModelScope.launch { repository.setKinoSubtitleEncoding(enc) } }
    fun setKinoEqPreset(preset: String) { viewModelScope.launch { repository.setKinoEqPreset(preset) } }
    fun setMediaDarkTheme(enabled: Boolean) { viewModelScope.launch { repository.setMediaDarkTheme(enabled) } }
    fun setRadioVisualizerIndex(idx: Int) { viewModelScope.launch { repository.setRadioVisualizerIndex(idx) } }

    // --- Online Radio ---
    fun loadTopCzechRadios() {
        viewModelScope.launch {
            _isSearchingRadio.value = true
            _radioSearchError.value = null
            RadioBrowserClient.fetchTopCzech()
                .onSuccess { _radioSearchResults.value = it }
                .onFailure { _radioSearchError.value = "Nepodařilo se načíst rádia: ${it.localizedMessage ?: "chyba sítě"}" }
            _isSearchingRadio.value = false
        }
    }

    fun searchRadioStations(query: String) {
        viewModelScope.launch {
            _isSearchingRadio.value = true
            _radioSearchError.value = null
            RadioBrowserClient.searchByName(query)
                .onSuccess { _radioSearchResults.value = it }
                .onFailure { _radioSearchError.value = "Chyba vyhledávání: ${it.localizedMessage ?: "chyba sítě"}" }
            _isSearchingRadio.value = false
        }
    }

    fun searchRadioByTag(tag: String) {
        viewModelScope.launch {
            _isSearchingRadio.value = true
            _radioSearchError.value = null
            RadioBrowserClient.searchByTag(tag)
                .onSuccess { _radioSearchResults.value = it }
                .onFailure { _radioSearchError.value = "Chyba načítání žánru: ${it.localizedMessage ?: "chyba sítě"}" }
            _isSearchingRadio.value = false
        }
    }

    fun playRadioStation(station: RadioStation) {
        // Remember current KinoLAN video before pausing/clearing it so user can jump right back
        _activeKinoMedia.value?.let { lastKinoSelection = it }
        _activeKinoMedia.value = null
        radioPlayer.play(station)
        viewModelScope.launch {
            repository.setActiveMediaSource("radio")
            repository.saveLastRadio(
                uuid = station.uuid,
                name = station.name,
                url = station.streamUrl,
                favicon = station.faviconUrl,
                tags = station.tags,
                bitrate = station.bitrate,
                codec = station.codec,
            )
        }
    }

    fun playCustomRadioUrl(name: String, url: String) {
        val station = RadioStation(
            uuid = "custom_${url.hashCode()}",
            name = name.ifBlank { "Online rádio" },
            streamUrl = url,
            tags = "Vlastní stream",
        )
        playRadioStation(station)
    }

    fun toggleRadioPause() = radioPlayer.togglePlayPause()
    fun stopRadio() = radioPlayer.stop()
    fun setRadioVolume(pct: Int) = radioPlayer.setVolumePct(pct)

    fun toggleFavoriteRadio(station: RadioStation) {
        val exists = favoriteRadios.value.any { it.stationUuid == station.uuid }
        viewModelScope.launch {
            if (exists) {
                repository.deleteFavoriteRadio(station.uuid)
                showMessage("Odebráno z oblíbených rádií.")
            } else {
                repository.saveFavoriteRadio(
                    FavoriteRadioEntity(
                        stationUuid = station.uuid,
                        name = station.name,
                        streamUrl = station.streamUrl,
                        faviconUrl = station.faviconUrl,
                        country = station.country,
                        tags = station.tags,
                        bitrate = station.bitrate,
                        codec = station.codec,
                    )
                )
                showMessage("Přidáno do oblíbených rádií.")
            }
        }
    }

    // --- Programs & Favorites ---
    fun saveCustomProgram(
        existingId: Long,
        title: String,
        mode: TrainingMode,
        description: String,
        defaultLevel: Int,
        segments: List<ProgramSegment>,
    ) {
        viewModelScope.launch {
            val entity = TrainingProgramEntity(
                id = existingId,
                title = title.trim().ifBlank { "Vlastní program" },
                modeId = mode.id,
                description = description.trim().ifBlank { "Vlastní intervalový trénink" },
                isBuiltIn = false,
                ownerRunnerId = currentRunner()?.id,
                defaultLevel = defaultLevel.coerceIn(TreadmillSpec.LEVEL_RANGE),
                segmentsJson = JsonCodecs.encodeSegments(segments),
            )
            val id = repository.saveProgram(entity)
            _selectedProgramId.value = id
            _selectedMode.value = mode
            _selectedLevel.value = entity.defaultLevel
            closeProgramEditor()
            showMessage("Program „${entity.title}“ uložen.")
        }
    }

    fun duplicateProgramAsCustom(program: TrainingProgramEntity) {
        viewModelScope.launch {
            val copy = program.copy(
                id = 0L,
                title = "${program.title} (kopie)",
                isBuiltIn = false,
                ownerRunnerId = currentRunner()?.id,
                createdAt = System.currentTimeMillis(),
            )
            val id = repository.saveProgram(copy)
            openProgramEditor(copy.copy(id = id))
        }
    }

    fun deleteCustomProgram(program: TrainingProgramEntity) {
        if (program.isBuiltIn) return
        viewModelScope.launch {
            repository.deleteProgram(program.id)
            if (_selectedProgramId.value == program.id) _selectedProgramId.value = null
            showMessage("Program smazán.")
        }
    }

    fun toggleFavorite(programId: Long, level: Int) {
        val runner = currentRunner() ?: return
        val isFav = favorites.value.any { it.programId == programId && it.level == level }
        viewModelScope.launch {
            repository.toggleFavorite(runner.id, programId, level, isFav)
            showMessage(if (isFav) "Odebráno z oblíbených." else "Přidáno do oblíbených.")
        }
    }

    // --- Two-Step Player Setup + Run Lifecycle ---
    fun prepareProgramForMedia(program: TrainingProgramEntity, level: Int) {
        val tp = activeTreadmillProfile.value
        val weightKg = currentRunner()?.weightKg ?: 75.0
        val extraWarmup = _addExtraWarmup.value
        val preview = BuiltInPrograms.buildPreview(
            JsonCodecs.decodeSegments(program.segmentsJson),
            level,
            weightKg,
            extraWarmup,
            minSpeed = tp.minSpeedKmh,
            maxSpeed = tp.maxSpeedKmh,
            maxIncline = tp.maxInclinePct,
        )
        _pendingWorkout.value = PendingWorkoutConfig(
            program = program,
            title = program.title,
            modeId = program.modeId,
            level = level.coerceIn(TreadmillSpec.LEVEL_RANGE),
            extraWarmup = extraWarmup,
            pacer = _pacerConfig.value,
            estimatedDurationSec = preview.totalDurationSec,
            estimatedDistanceMeters = preview.estimatedDistanceMeters,
        )
        _isMediaFullscreen.value = false
        _selectedTab.value = AppTab.MEDIA
    }

    fun prepareFreeRunForMedia() {
        _pendingWorkout.value = PendingWorkoutConfig(
            program = null,
            title = "Volný běh",
            modeId = TrainingMode.ENDURANCE.id,
            level = 2,
            extraWarmup = false,
            pacer = _pacerConfig.value,
            estimatedDurationSec = 0,
            estimatedDistanceMeters = 0.0,
        )
        _isMediaFullscreen.value = false
        _selectedTab.value = AppTab.MEDIA
    }

    fun clearPendingWorkout() {
        _pendingWorkout.value = null
    }

    fun startPreparedOrFreeRun() {
        val pending = _pendingWorkout.value
        _pendingWorkout.value = null
        if (pending?.program != null) {
            _pacerConfig.value = pending.pacer
            startProgramWorkout(
                program = pending.program,
                level = pending.level,
                extraWarmup = pending.extraWarmup,
                launchWithMediaSplit = true,
            )
        } else {
            startFreeRun(launchWithMediaSplit = true)
        }
    }

    private fun launchWithCountdown(forMedia: Boolean, action: () -> Unit) {
        if (countdownJob?.isActive == true) return
        countdownJob?.cancel()
        if (forMedia) {
            _isMediaSplitMode.value = true
            _isMediaFullscreen.value = false
        }
        _isCountdownForMedia.value = forMedia
        countdownJob = viewModelScope.launch {
            for (sec in 3 downTo 1) {
                _startCountdownSec.value = sec
                delay(1000L)
            }
            _startCountdownSec.value = null
            _isCountdownForMedia.value = false
            countdownJob = null
            action()
        }
    }

    fun cancelStartCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        _startCountdownSec.value = null
        if (_isCountdownForMedia.value && !_liveState.value.isActive) {
            _isMediaSplitMode.value = false
        }
        _isCountdownForMedia.value = false
    }

    // --- Live Workout Lifecycle ---
    fun startProgramWorkout(
        program: TrainingProgramEntity,
        level: Int,
        extraWarmup: Boolean = _addExtraWarmup.value,
        launchWithMediaSplit: Boolean = false,
    ) {
        launchWithCountdown(forMedia = launchWithMediaSplit) {
            startProgramWorkoutNow(program, level, extraWarmup, launchWithMediaSplit)
        }
    }

    private fun startProgramWorkoutNow(
        program: TrainingProgramEntity,
        level: Int,
        extraWarmup: Boolean,
        launchWithMediaSplit: Boolean,
    ) {
        val conn = connectionState.value
        val isSim = !conn.isConnected || conn.isSimulated
        if (!conn.isConnected) bleManager.startSimulationMode()

        val tp = activeTreadmillProfile.value
        val baseSegs = JsonCodecs.decodeSegments(program.segmentsJson)
        val scaledSegs = BuiltInPrograms.scaleSegments(
            baseSegs, level, extraWarmup, tp.minSpeedKmh, tp.maxSpeedKmh, tp.maxInclinePct,
        )
        val firstSeg = scaledSegs.firstOrNull()
        val initialSpeed = firstSeg?.speedKmh ?: tp.minSpeedKmh.coerceAtLeast(5.0)
        val initialIncline = if (tp.supportsIncline) (firstSeg?.inclinePct ?: 0.0) else 0.0

        _isMediaSplitMode.value = launchWithMediaSplit
        _isMediaFullscreen.value = false
        _liveState.value = LiveWorkoutState(
            isActive = true,
            isPaused = false,
            isSimulated = isSim,
            programId = program.id,
            programTitle = program.title,
            modeId = program.modeId,
            level = level.coerceIn(TreadmillSpec.LEVEL_RANGE),
            segments = scaledSegs,
            pacer = _pacerConfig.value,
            startedAtMillis = System.currentTimeMillis(),
            targetSpeedKmh = initialSpeed,
            currentSpeedKmh = initialSpeed,
            targetInclinePct = initialIncline,
            currentInclinePct = initialIncline,
            samples = listOf(WorkoutSample(0, initialSpeed, initialIncline, 0.0, 0)),
        )
        bleManager.sendStartOrResume()
        bleManager.sendTargetSpeed(initialSpeed)
        if (tp.supportsIncline) bleManager.sendTargetIncline(initialIncline)
        startTicker()
    }

    fun startFreeRun(
        initialSpeed: Double = 6.0,
        initialIncline: Double = 1.0,
        launchWithMediaSplit: Boolean = false,
    ) {
        launchWithCountdown(forMedia = launchWithMediaSplit) {
            startFreeRunNow(initialSpeed, initialIncline, launchWithMediaSplit)
        }
    }

    private fun startFreeRunNow(
        initialSpeed: Double,
        initialIncline: Double,
        launchWithMediaSplit: Boolean,
    ) {
        val conn = connectionState.value
        val isSim = !conn.isConnected || conn.isSimulated
        if (!conn.isConnected) bleManager.startSimulationMode()
        val tp = activeTreadmillProfile.value
        val clampedSpeed = initialSpeed.coerceIn(tp.minSpeedKmh, tp.maxSpeedKmh)
        val clampedInc = if (tp.supportsIncline) initialIncline.coerceIn(0.0, tp.maxInclinePct) else 0.0

        _isMediaSplitMode.value = launchWithMediaSplit
        _isMediaFullscreen.value = false
        _liveState.value = LiveWorkoutState(
            isActive = true,
            isPaused = false,
            isSimulated = isSim,
            programId = null,
            programTitle = "Volný běh",
            modeId = TrainingMode.ENDURANCE.id,
            level = 2,
            segments = emptyList(),
            pacer = _pacerConfig.value,
            startedAtMillis = System.currentTimeMillis(),
            targetSpeedKmh = clampedSpeed,
            currentSpeedKmh = clampedSpeed,
            targetInclinePct = clampedInc,
            currentInclinePct = clampedInc,
            samples = listOf(WorkoutSample(0, clampedSpeed, clampedInc, 0.0, 0)),
        )
        bleManager.sendStartOrResume()
        bleManager.sendTargetSpeed(clampedSpeed)
        if (tp.supportsIncline) bleManager.sendTargetIncline(clampedInc)
        startTicker()
    }

    fun adjustSpeed(newSpeedKmh: Double) {
        val tp = activeTreadmillProfile.value
        val clamped = ((newSpeedKmh.coerceIn(tp.minSpeedKmh, tp.maxSpeedKmh)) * 10.0).roundToInt() / 10.0
        _liveState.update {
            it.copy(
                targetSpeedKmh = clamped,
                currentSpeedKmh = if (it.isSimulated) clamped else it.currentSpeedKmh,
            )
        }
        bleManager.sendTargetSpeed(clamped)
    }

    fun adjustIncline(newInclinePct: Double) {
        val tp = activeTreadmillProfile.value
        if (!tp.supportsIncline) return
        val clamped = ((newInclinePct.coerceIn(0.0, tp.maxInclinePct)) * 2.0).roundToInt() / 2.0
        _liveState.update {
            it.copy(
                targetInclinePct = clamped,
                currentInclinePct = if (it.isSimulated) clamped else it.currentInclinePct,
            )
        }
        bleManager.sendTargetIncline(clamped)
    }

    fun togglePause() {
        val current = _liveState.value
        if (!current.isActive) return
        val newPaused = !current.isPaused
        _liveState.update { it.copy(isPaused = newPaused, disconnectedDuringRun = false) }
        if (newPaused) {
            bleManager.sendPause()
            viewModelScope.launch { persistDraftSnapshot(false) }
        } else {
            bleManager.sendStartOrResume()
        }
    }

    fun startCoolDown() {
        val current = _liveState.value
        if (!current.isActive || current.isCoolDown) return
        val tp = activeTreadmillProfile.value
        val s1 = ((current.currentSpeedKmh * 0.72).coerceIn(tp.minSpeedKmh, 8.0) * 10.0).roundToInt() / 10.0
        val s2 = ((current.currentSpeedKmh * 0.50).coerceIn(tp.minSpeedKmh, 5.5) * 10.0).roundToInt() / 10.0
        val inc1 = if (tp.supportsIncline) 0.5 else 0.0
        val coolSegments = listOf(
            ProgramSegment(SegmentType.COOLDOWN, 60, s1, inc1),
            ProgramSegment(SegmentType.COOLDOWN, 60, s2, 0.0),
            ProgramSegment(SegmentType.COOLDOWN, 30, tp.minSpeedKmh.coerceAtLeast(2.5), 0.0),
        )
        _liveState.update {
            it.copy(
                isCoolDown = true,
                isPaused = false,
                segments = coolSegments,
                currentSegmentIndex = 0,
                segmentElapsedSec = 0,
                targetSpeedKmh = s1,
                currentSpeedKmh = if (it.isSimulated) s1 else it.currentSpeedKmh,
                targetInclinePct = inc1,
                currentInclinePct = if (it.isSimulated) inc1 else it.currentInclinePct,
            )
        }
        bleManager.sendTargetSpeed(s1)
        if (tp.supportsIncline) bleManager.sendTargetIncline(inc1)
    }

    fun toggleHolderMode() {
        _liveState.update {
            val next = !it.isHolderMode
            it.copy(isHolderMode = next, isScreenLocked = if (!next) false else it.isScreenLocked)
        }
    }

    fun toggleScreenLock() {
        _liveState.update { it.copy(isScreenLocked = !it.isScreenLocked) }
    }

    fun finishAndSaveWorkout(rpe: Int? = null, note: String = "") {
        tickerJob?.cancel()
        val live = _liveState.value
        bleManager.sendStop()
        viewModelScope.launch {
            repository.saveActiveDraftJson(null)
            _recoverableDraft.value = null
            if (live.elapsedSec >= 10 && live.distanceMeters >= 10.0) {
                val workout = buildWorkoutEntityFromLive(live, rpe, note)
                val newId = repository.insertWorkout(workout)
                _postRunSummaryWorkoutId.value = newId
                _selectedWorkoutDetailId.value = newId
            }
            _liveState.value = LiveWorkoutState()
        }
    }

    fun discardActiveWorkout() {
        countdownJob?.cancel()
        countdownJob = null
        _startCountdownSec.value = null
        _isCountdownForMedia.value = false
        tickerJob?.cancel()
        bleManager.sendStop()
        _liveState.value = LiveWorkoutState()
        _isMediaSplitMode.value = false
        viewModelScope.launch {
            repository.saveActiveDraftJson(null)
            _recoverableDraft.value = null
        }
    }

    fun resumeRecoverableDraft() {
        val draft = _recoverableDraft.value ?: return
        _recoverableDraft.value = null
        _liveState.value = LiveWorkoutState(
            isActive = true,
            isPaused = true,
            isSimulated = true,
            disconnectedDuringRun = draft.wasDisconnected,
            programId = draft.programId,
            programTitle = draft.programTitle,
            modeId = draft.modeId,
            level = draft.level,
            segments = draft.segments,
            pacer = draft.pacer,
            startedAtMillis = draft.startedAtMillis,
            elapsedSec = draft.elapsedSec,
            distanceMeters = draft.distanceMeters,
            elevationGainMeters = draft.elevationGainMeters,
            calories = draft.calories.toDouble(),
            targetSpeedKmh = draft.currentSpeedKmh,
            currentSpeedKmh = draft.currentSpeedKmh,
            targetInclinePct = draft.currentInclinePct,
            currentInclinePct = draft.currentInclinePct,
            samples = draft.samples,
        )
        startTicker()
    }

    fun saveRecoverableDraftNow() {
        val draft = _recoverableDraft.value ?: return
        viewModelScope.launch {
            val avgSpd = if (draft.elapsedSec > 0) (draft.distanceMeters / draft.elapsedSec) * 3.6 else draft.currentSpeedKmh
            val maxSpd = draft.samples.maxOfOrNull { it.speedKmh } ?: avgSpd
            val avgInc = if (draft.samples.isNotEmpty()) draft.samples.map { it.inclinePct }.average() else draft.currentInclinePct
            val maxInc = draft.samples.maxOfOrNull { it.inclinePct } ?: avgInc
            val w = WorkoutEntity(
                runnerId = draft.runnerId,
                programId = draft.programId,
                programTitle = draft.programTitle,
                modeId = draft.modeId,
                level = draft.level,
                startedAtMillis = draft.startedAtMillis,
                durationSec = draft.elapsedSec,
                distanceMeters = draft.distanceMeters,
                calories = draft.calories,
                avgSpeedKmh = avgSpd,
                maxSpeedKmh = maxSpd,
                avgInclinePct = avgInc,
                maxInclinePct = maxInc,
                elevationGainMeters = draft.elevationGainMeters,
                gapPaceSecPerKm = FitnessMath.gapPaceSecPerKm(avgSpd, avgInc),
                isSimulated = draft.isSimulated,
                samplesJson = JsonCodecs.encodeSamples(draft.samples),
                note = "Uloženo po přerušení spojení",
            )
            val newId = repository.insertWorkout(w)
            repository.saveActiveDraftJson(null)
            _recoverableDraft.value = null
            _postRunSummaryWorkoutId.value = newId
        }
    }

    fun discardRecoverableDraft() {
        viewModelScope.launch {
            repository.saveActiveDraftJson(null)
            _recoverableDraft.value = null
        }
    }

    fun logManualWorkout(
        title: String,
        mode: TrainingMode,
        level: Int,
        durationMin: Int,
        distanceKm: Double,
        avgInclinePct: Double,
        rpe: Int?,
        note: String,
    ) {
        val runner = currentRunner() ?: return
        val durSec = (durationMin * 60).coerceAtLeast(60)
        val distM = (distanceKm * 1000.0).coerceAtLeast(100.0)
        val avgSpd = (distM / durSec) * 3.6
        val elev = distM * (avgInclinePct / 100.0).coerceAtLeast(0.0)
        val kcal = FitnessMath.caloriesForInterval(avgSpd, avgInclinePct, runner.weightKg, durSec).roundToInt()
        val stepCount = (durSec / 30).coerceIn(6, 80)
        val samples = (0..stepCount).map { idx ->
            val f = idx.toDouble() / stepCount
            WorkoutSample(
                elapsedSec = (durSec * f).roundToInt(),
                speedKmh = avgSpd.coerceIn(0.5, 25.0),
                inclinePct = avgInclinePct.coerceIn(0.0, 20.0),
                distanceMeters = distM * f,
                calories = (kcal * f).roundToInt(),
            )
        }
        viewModelScope.launch {
            val id = repository.insertWorkout(
                WorkoutEntity(
                    runnerId = runner.id,
                    programTitle = title.trim().ifBlank { "Trénink" },
                    modeId = mode.id,
                    level = level.coerceIn(1, 5),
                    startedAtMillis = System.currentTimeMillis() - durSec * 1000L,
                    durationSec = durSec,
                    distanceMeters = distM,
                    calories = kcal,
                    avgSpeedKmh = avgSpd,
                    maxSpeedKmh = avgSpd,
                    avgInclinePct = avgInclinePct,
                    maxInclinePct = avgInclinePct,
                    elevationGainMeters = elev,
                    gapPaceSecPerKm = FitnessMath.gapPaceSecPerKm(avgSpd, avgInclinePct),
                    rpe = rpe,
                    note = note.trim(),
                    samplesJson = JsonCodecs.encodeSamples(samples),
                )
            )
            _showManualLogDialog.value = false
            _selectedWorkoutDetailId.value = id
        }
    }

    fun updateWorkoutMeta(workout: WorkoutEntity, rpe: Int?, note: String) {
        viewModelScope.launch { repository.updateWorkout(workout.copy(rpe = rpe, note = note)) }
    }

    fun deleteWorkout(id: Long) {
        viewModelScope.launch {
            repository.deleteWorkout(id)
            if (_selectedWorkoutDetailId.value == id) _selectedWorkoutDetailId.value = null
            if (_compareIdA.value == id) _compareIdA.value = null
            if (_compareIdB.value == id) _compareIdB.value = null
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (_liveState.value.isActive) {
                delay(1000L)
                val state = _liveState.value
                if (!state.isActive || state.isPaused) continue

                val weightKg = currentRunner()?.weightKg ?: 75.0
                val bleTelem = bleManager.telemetry.value
                val useBle = !state.isSimulated &&
                    connectionState.value.mode == ConnectionMode.CONNECTED_BLE &&
                    (System.currentTimeMillis() - bleTelem.updatedAtMillis) < 5000L

                val liveSpeed = if (useBle) bleTelem.speedKmh else state.targetSpeedKmh
                val liveIncline = if (useBle) bleTelem.inclinePct else state.targetInclinePct
                val hr = if (useBle) bleTelem.heartRateBpm else null

                val distDelta = (liveSpeed / 3.6)
                val newDist = state.distanceMeters + distDelta
                val newElev = state.elevationGainMeters + distDelta * (liveIncline / 100.0).coerceAtLeast(0.0)
                val newCal = state.calories + FitnessMath.caloriesForInterval(liveSpeed, liveIncline, weightKg, 1)
                val newElapsed = state.elapsedSec + 1

                var segIdx = state.currentSegmentIndex
                var segElapsed = state.segmentElapsedSec + 1
                var nextTargetSpeed = state.targetSpeedKmh
                var nextTargetIncline = state.targetInclinePct
                var shouldAutoFinish = false

                if (state.segments.isNotEmpty()) {
                    val seg = state.segments.getOrNull(segIdx)
                    if (seg != null && segElapsed >= seg.durationSec) {
                        segIdx++
                        segElapsed = 0
                        val nextSeg = state.segments.getOrNull(segIdx)
                        if (nextSeg != null) {
                            nextTargetSpeed = nextSeg.speedKmh
                            nextTargetIncline = nextSeg.inclinePct
                            bleManager.sendTargetSpeed(nextTargetSpeed)
                            bleManager.sendTargetIncline(nextTargetIncline)
                        } else if (state.isCoolDown) {
                            shouldAutoFinish = true
                        }
                    }
                }

                val newSamples = if (newElapsed % 2 == 0 || abs(liveSpeed - state.currentSpeedKmh) >= 0.4 || shouldAutoFinish) {
                    state.samples + WorkoutSample(newElapsed, liveSpeed, liveIncline, newDist, newCal.roundToInt(), hr)
                } else state.samples

                _liveState.update {
                    it.copy(
                        elapsedSec = newElapsed,
                        distanceMeters = newDist,
                        elevationGainMeters = newElev,
                        calories = newCal,
                        currentSpeedKmh = liveSpeed,
                        currentInclinePct = liveIncline,
                        targetSpeedKmh = nextTargetSpeed,
                        targetInclinePct = nextTargetIncline,
                        currentSegmentIndex = segIdx.coerceAtMost((state.segments.size - 1).coerceAtLeast(0)),
                        segmentElapsedSec = segElapsed,
                        heartRateBpm = hr,
                        samples = newSamples,
                    )
                }

                if (newElapsed % 5 == 0) persistDraftSnapshot(false)
                if (shouldAutoFinish) {
                    finishAndSaveWorkout()
                    break
                }
            }
        }
    }

    private fun buildWorkoutEntityFromLive(live: LiveWorkoutState, rpe: Int?, note: String): WorkoutEntity {
        val avgSpd = if (live.elapsedSec > 0) (live.distanceMeters / live.elapsedSec) * 3.6 else live.currentSpeedKmh
        val maxSpd = (live.samples.map { it.speedKmh } + live.currentSpeedKmh).maxOrNull() ?: avgSpd
        val avgInc = if (live.samples.isNotEmpty()) live.samples.map { it.inclinePct }.average() else live.currentInclinePct
        val maxInc = (live.samples.map { it.inclinePct } + live.currentInclinePct).maxOrNull() ?: avgInc
        val hrValues = live.samples.mapNotNull { it.heartRateBpm }
        return WorkoutEntity(
            runnerId = currentRunner()?.id ?: 1L,
            programId = live.programId,
            programTitle = live.programTitle,
            modeId = live.modeId,
            level = live.level,
            startedAtMillis = live.startedAtMillis,
            durationSec = live.elapsedSec,
            distanceMeters = live.distanceMeters,
            calories = live.calories.roundToInt(),
            avgSpeedKmh = avgSpd,
            maxSpeedKmh = maxSpd,
            avgInclinePct = avgInc,
            maxInclinePct = maxInc,
            elevationGainMeters = live.elevationGainMeters,
            gapPaceSecPerKm = FitnessMath.gapPaceSecPerKm(avgSpd, avgInc),
            avgHeartRateBpm = if (hrValues.isNotEmpty()) hrValues.average().roundToInt() else null,
            rpe = rpe,
            note = note.trim(),
            isSimulated = live.isSimulated,
            samplesJson = JsonCodecs.encodeSamples(live.samples),
        )
    }

    private suspend fun persistDraftSnapshot(wasDisconnected: Boolean) {
        val live = _liveState.value
        if (!live.isActive || live.elapsedSec < 5) return
        val obj = JSONObject().apply {
            put("runnerId", currentRunner()?.id ?: 1L)
            if (live.programId != null) put("programId", live.programId)
            put("programTitle", live.programTitle)
            put("modeId", live.modeId)
            put("level", live.level)
            put("isSimulated", live.isSimulated)
            put("segments", JsonCodecs.encodeSegments(live.segments))
            put("elapsedSec", live.elapsedSec)
            put("distanceMeters", live.distanceMeters)
            put("elevationGainMeters", live.elevationGainMeters)
            put("calories", live.calories.roundToInt())
            put("speed", live.currentSpeedKmh)
            put("incline", live.currentInclinePct)
            put("samples", JsonCodecs.encodeSamples(live.samples.takeLast(300)))
            put("startedAt", live.startedAtMillis)
            put("disconnected", wasDisconnected)
        }
        repository.saveActiveDraftJson(obj.toString())
    }

    private fun decodeDraft(json: String): ActiveSessionDraft? = runCatching {
        val o = JSONObject(json)
        ActiveSessionDraft(
            runnerId = o.optLong("runnerId", 1L),
            programId = if (o.has("programId")) o.optLong("programId") else null,
            programTitle = o.optString("programTitle", "Přerušený běh"),
            modeId = o.optString("modeId", TrainingMode.ENDURANCE.id),
            level = o.optInt("level", 2),
            isSimulated = o.optBoolean("isSimulated", false),
            segments = JsonCodecs.decodeSegments(o.optString("segments", "[]")),
            pacer = PacerConfig(),
            elapsedSec = o.optInt("elapsedSec", 0),
            distanceMeters = o.optDouble("distanceMeters", 0.0),
            elevationGainMeters = o.optDouble("elevationGainMeters", 0.0),
            calories = o.optInt("calories", 0),
            currentSpeedKmh = o.optDouble("speed", 6.0),
            currentInclinePct = o.optDouble("incline", 0.0),
            samples = JsonCodecs.decodeSamples(o.optString("samples", "[]")),
            startedAtMillis = o.optLong("startedAt", System.currentTimeMillis()),
            wasDisconnected = o.optBoolean("disconnected", false),
        )
    }.getOrNull()

    override fun onCleared() {
        countdownJob?.cancel()
        tickerJob?.cancel()
        radioPlayer.release()
        bleManager.disconnect()
        super.onCleared()
    }
}
