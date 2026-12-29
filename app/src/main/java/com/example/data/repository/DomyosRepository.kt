package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.local.AppSettings
import com.example.data.local.BrowserBookmarkEntity
import com.example.data.local.BuiltInPrograms
import com.example.data.local.DlnaServerEntity
import com.example.data.local.FavoriteProgramEntity
import com.example.data.local.FavoriteRadioEntity
import com.example.data.local.PlaybackProgressEntity
import com.example.data.local.RunnerProfileEntity
import com.example.data.local.TrainingProgramEntity
import com.example.data.local.WeightEntryEntity
import com.example.data.local.WorkoutEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class DomyosRepository(
    val db: AppDatabase,
    private val prefs: AppPreferences,
) {
    val settings: Flow<AppSettings> = prefs.settingsFlow
    val allRunners: Flow<List<RunnerProfileEntity>> = db.runnerProfileDao().observeAll()
    val allPrograms: Flow<List<TrainingProgramEntity>> = db.trainingProgramDao().observeAll()
    val allWorkouts: Flow<List<WorkoutEntity>> = db.workoutDao().observeAll()
    val allBookmarks: Flow<List<BrowserBookmarkEntity>> = db.browserBookmarkDao().observeAll()
    val allDlnaServers: Flow<List<DlnaServerEntity>> = db.dlnaServerDao().observeAll()
    val allPlaybackProgress: Flow<List<PlaybackProgressEntity>> = db.playbackProgressDao().observeAll()
    val allFavoriteRadios: Flow<List<FavoriteRadioEntity>> = db.favoriteRadioDao().observeAll()

    fun observeFavorites(runnerId: Long): Flow<List<FavoriteProgramEntity>> =
        db.favoriteProgramDao().observeForRunner(runnerId)

    fun observeWorkouts(runnerId: Long): Flow<List<WorkoutEntity>> =
        db.workoutDao().observeForRunner(runnerId)

    fun observeWeights(runnerId: Long): Flow<List<WeightEntryEntity>> =
        db.weightEntryDao().observeForRunner(runnerId)

    suspend fun ensureSeeded(): Long {
        val existingBuiltInTitles = db.trainingProgramDao().getBuiltIns().map { it.title }.toSet()
        val missingTemplates = BuiltInPrograms.defaultEntities().filter { it.title !in existingBuiltInTitles }
        if (missingTemplates.isNotEmpty()) {
            db.trainingProgramDao().insertAll(missingTemplates)
        }
        val runners = db.runnerProfileDao().getAll()
        val currentSettings = prefs.settingsFlow.first()
        if (runners.isEmpty()) {
            // Fresh install: do NOT create preset placeholder runners; first-launch onboarding will create the user's real profile.
            return 0L
        }
        // Existing installs upgrading from older version: mark onboarding done if a real runner or workout already exists
        if (!currentSettings.onboardingCompleted) {
            val hasWorkouts = db.workoutDao().getAll().isNotEmpty()
            val hasCustomRunner = runners.any { it.name != "Běžec 1" }
            if (hasWorkouts || hasCustomRunner) {
                prefs.setOnboardingCompleted(true)
            }
        }
        val preferred = runners.firstOrNull { it.id == currentSettings.lastRunnerId }
            ?: runners.firstOrNull { it.id == currentSettings.lastRunnerForDeviceId }
            ?: runners.first()
        if (preferred.id != currentSettings.lastRunnerId) {
            prefs.setLastRunnerId(preferred.id)
        }
        return preferred.id
    }

    suspend fun selectRunner(runnerId: Long) = prefs.setLastRunnerId(runnerId)
    suspend fun setLanguage(code: String) = prefs.setLanguage(code)
    suspend fun setTreadmillProfile(id: String) = prefs.setTreadmillProfile(id)
    suspend fun setCustomTreadmillLimits(minS: Double, maxS: Double, maxI: Double) =
        prefs.setCustomTreadmillLimits(minS, maxS, maxI)

    suspend fun saveRunner(profile: RunnerProfileEntity): Long =
        if (profile.id == 0L) {
            val id = db.runnerProfileDao().insert(profile)
            db.weightEntryDao().insert(WeightEntryEntity(runnerId = id, weightKg = profile.weightKg, note = "Počáteční váha"))
            id
        } else {
            db.runnerProfileDao().update(profile)
            profile.id
        }

    suspend fun deleteRunner(id: Long) {
        db.workoutDao().deleteAllForRunner(id)
        db.weightEntryDao().deleteForRunner(id)
        db.runnerProfileDao().deleteById(id)
    }

    suspend fun logWeight(runner: RunnerProfileEntity, weightKg: Double, note: String) {
        db.weightEntryDao().insert(
            WeightEntryEntity(runnerId = runner.id, weightKg = weightKg, note = note.trim())
        )
        db.runnerProfileDao().update(runner.copy(weightKg = weightKg))
    }

    suspend fun deleteWeight(id: Long) = db.weightEntryDao().deleteById(id)

    suspend fun saveProgram(program: TrainingProgramEntity): Long =
        if (program.id == 0L) db.trainingProgramDao().insert(program)
        else {
            db.trainingProgramDao().update(program)
            program.id
        }

    suspend fun deleteProgram(id: Long) = db.trainingProgramDao().deleteById(id)

    suspend fun toggleFavorite(runnerId: Long, programId: Long, level: Int, isCurrentlyFav: Boolean) {
        if (isCurrentlyFav) db.favoriteProgramDao().remove(runnerId, programId, level)
        else db.favoriteProgramDao().insert(FavoriteProgramEntity(runnerId = runnerId, programId = programId, level = level))
    }

    suspend fun insertWorkout(workout: WorkoutEntity): Long = db.workoutDao().insert(workout)
    suspend fun updateWorkout(workout: WorkoutEntity) = db.workoutDao().update(workout)
    suspend fun deleteWorkout(id: Long) = db.workoutDao().deleteById(id)

    suspend fun saveBookmark(title: String, url: String): Long =
        db.browserBookmarkDao().insert(BrowserBookmarkEntity(title = title.trim(), url = url.trim()))
    suspend fun deleteBookmark(id: Long) = db.browserBookmarkDao().deleteById(id)

    suspend fun saveDlnaServer(server: DlnaServerEntity): Long = db.dlnaServerDao().insert(server)
    suspend fun deleteDlnaServer(id: Long) = db.dlnaServerDao().deleteById(id)

    suspend fun savePlaybackProgress(itemKey: String, title: String, posMs: Long, durMs: Long) =
        db.playbackProgressDao().upsert(PlaybackProgressEntity(itemKey, title, posMs, durMs))
    suspend fun getPlaybackProgress(itemKey: String): PlaybackProgressEntity? =
        db.playbackProgressDao().get(itemKey)

    suspend fun setAutoConnect(enabled: Boolean) = prefs.setAutoConnectEnabled(enabled)
    suspend fun saveLastDevice(address: String, name: String, runnerId: Long) =
        prefs.saveLastDevice(address, name, runnerId)
    suspend fun clearLastDevice() = prefs.clearLastDevice()
    suspend fun setDefaultWarmupCooldown(enabled: Boolean) = prefs.setDefaultWarmupCooldown(enabled)
    suspend fun setShowAllBleDevices(showAll: Boolean) = prefs.setShowAllBleDevices(showAll)
    suspend fun saveActiveDraftJson(json: String?) = prefs.saveActiveDraftJson(json)
    suspend fun setSplitRatio(ratio: Float) = prefs.setSplitRatio(ratio)
    suspend fun setAdBlockEnabled(enabled: Boolean) = prefs.setAdBlockEnabled(enabled)
    suspend fun setAdBlockLastUpdated(ts: Long) = prefs.setAdBlockLastUpdated(ts)
    suspend fun setActiveMediaSource(source: String) = prefs.setActiveMediaSource(source)
    suspend fun setLastBrowserUrl(url: String) = prefs.setLastBrowserUrl(url)
    suspend fun setKinoEngineMode(mode: String) = prefs.setKinoEngineMode(mode)
    suspend fun setKinoViewMode(mode: String) = prefs.setKinoViewMode(mode)
    suspend fun setKinoGridSize(size: String) = prefs.setKinoGridSize(size)
    suspend fun setKinoVolumeBoost(pct: Int) = prefs.setKinoVolumeBoost(pct)
    suspend fun setKinoSubtitlesEnabled(enabled: Boolean) = prefs.setKinoSubtitlesEnabled(enabled)
    suspend fun setKinoSubtitleEncoding(enc: String) = prefs.setKinoSubtitleEncoding(enc)
    suspend fun setKinoEqPreset(preset: String) = prefs.setKinoEqPreset(preset)
    suspend fun setOnboardingCompleted(completed: Boolean) = prefs.setOnboardingCompleted(completed)
    suspend fun setPerformanceMode(enabled: Boolean) = prefs.setPerformanceMode(enabled)
    suspend fun setMediaDarkTheme(enabled: Boolean) = prefs.setMediaDarkTheme(enabled)
    suspend fun setRadioVisualizerIndex(idx: Int) = prefs.setRadioVisualizerIndex(idx)

    suspend fun saveFavoriteRadio(station: FavoriteRadioEntity) = db.favoriteRadioDao().upsert(station)
    suspend fun deleteFavoriteRadio(uuid: String) = db.favoriteRadioDao().deleteByUuid(uuid)
    suspend fun saveLastRadio(
        uuid: String,
        name: String,
        url: String,
        favicon: String,
        tags: String,
        bitrate: Int,
        codec: String,
    ) = prefs.saveLastRadio(uuid, name, url, favicon, tags, bitrate, codec)
}
