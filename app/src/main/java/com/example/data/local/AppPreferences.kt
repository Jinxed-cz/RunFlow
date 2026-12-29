package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.domyosDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "domyos_run_prefs"
)

data class AppSettings(
    val lastRunnerId: Long = 0L,
    val languageCode: String = "cs",
    val autoConnectEnabled: Boolean = false,
    val lastDeviceAddress: String? = null,
    val lastDeviceName: String? = null,
    val lastRunnerForDeviceId: Long = 0L,
    val treadmillProfileId: String = "domyos_t900d",
    val customMinSpeed: Double = 1.0,
    val customMaxSpeed: Double = 18.0,
    val customMaxIncline: Double = 10.0,
    val defaultWarmupCooldown: Boolean = true,
    val showAllBleDevices: Boolean = false,
    val activeDraftJson: String? = null,
    // Media / Split-View / KinoLAN / Radio
    val splitRatio: Float = 0.75f,
    val adBlockEnabled: Boolean = true,
    val adBlockLastUpdatedMillis: Long = 0L,
    val activeMediaSource: String = "kinolan", // "kinolan" | "radio"
    val lastBrowserUrl: String = "https://m.youtube.com",
    val mediaDarkTheme: Boolean = true,
    // Last played online radio
    val lastRadioUuid: String? = null,
    val lastRadioName: String? = null,
    val lastRadioUrl: String? = null,
    val lastRadioFavicon: String = "",
    val lastRadioTags: String = "",
    val lastRadioBitrate: Int = 0,
    val lastRadioCodec: String = "",
    val radioVisualizerIndex: Int = 0,
    // KinoLAN preferences
    val kinolanEngineMode: String = "AUTO", // AUTO | EXO_FFMPEG | LIBVLC
    val kinolanViewMode: String = "GRID", // GRID | LIST
    val kinolanGridSize: String = "MEDIUM", // COMPACT | MEDIUM | LARGE
    val kinolanVolumeBoost: Int = 100, // 20..300
    val kinolanSubtitlesEnabled: Boolean = false,
    val kinolanSubtitleEncoding: String = "UTF-8",
    val kinolanEqPreset: String = "FLAT",
    val onboardingCompleted: Boolean = false,
    val performanceMode: Boolean = false,
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val LAST_RUNNER_ID = longPreferencesKey("last_runner_id")
        val LANGUAGE = stringPreferencesKey("app_language")
        val AUTO_CONNECT = booleanPreferencesKey("auto_connect_enabled")
        val LAST_DEVICE_ADDRESS = stringPreferencesKey("last_device_address")
        val LAST_DEVICE_NAME = stringPreferencesKey("last_device_name")
        val LAST_RUNNER_FOR_DEVICE = longPreferencesKey("last_runner_for_device")
        val TREADMILL_PROFILE = stringPreferencesKey("treadmill_profile_id")
        val CUSTOM_MIN_SPEED = doublePreferencesKey("custom_min_speed")
        val CUSTOM_MAX_SPEED = doublePreferencesKey("custom_max_speed")
        val CUSTOM_MAX_INCLINE = doublePreferencesKey("custom_max_incline")
        val DEFAULT_WARMUP_COOLDOWN = booleanPreferencesKey("default_warmup_cooldown")
        val SHOW_ALL_BLE = booleanPreferencesKey("show_all_ble_devices")
        val ACTIVE_DRAFT = stringPreferencesKey("active_draft_json")
        val SPLIT_RATIO = floatPreferencesKey("media_split_ratio")
        val ADBLOCK_ENABLED = booleanPreferencesKey("adblock_enabled")
        val ADBLOCK_LAST_UPDATED = longPreferencesKey("adblock_last_updated")
        val ACTIVE_MEDIA_SOURCE = stringPreferencesKey("active_media_source")
        val LAST_BROWSER_URL = stringPreferencesKey("last_browser_url")
        val KINO_ENGINE = stringPreferencesKey("kinolan_engine_mode")
        val KINO_VIEW = stringPreferencesKey("kinolan_view_mode")
        val KINO_GRID = stringPreferencesKey("kinolan_grid_size")
        val KINO_BOOST = intPreferencesKey("kinolan_volume_boost")
        val KINO_SUBS = booleanPreferencesKey("kinolan_subs_enabled")
        val KINO_SUB_ENC = stringPreferencesKey("kinolan_sub_encoding")
        val KINO_EQ = stringPreferencesKey("kinolan_eq_preset")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PERFORMANCE_MODE = booleanPreferencesKey("performance_mode")
        val MEDIA_DARK_THEME = booleanPreferencesKey("media_dark_theme")
        val LAST_RADIO_UUID = stringPreferencesKey("last_radio_uuid")
        val LAST_RADIO_NAME = stringPreferencesKey("last_radio_name")
        val LAST_RADIO_URL = stringPreferencesKey("last_radio_url")
        val LAST_RADIO_FAVICON = stringPreferencesKey("last_radio_favicon")
        val LAST_RADIO_TAGS = stringPreferencesKey("last_radio_tags")
        val LAST_RADIO_BITRATE = intPreferencesKey("last_radio_bitrate")
        val LAST_RADIO_CODEC = stringPreferencesKey("last_radio_codec")
        val RADIO_VISUALIZER_INDEX = intPreferencesKey("radio_visualizer_index")
    }

    val settingsFlow: Flow<AppSettings> = context.domyosDataStore.data.map { prefs ->
        AppSettings(
            lastRunnerId = prefs[Keys.LAST_RUNNER_ID] ?: 0L,
            languageCode = prefs[Keys.LANGUAGE] ?: "cs",
            autoConnectEnabled = prefs[Keys.AUTO_CONNECT] ?: false,
            lastDeviceAddress = prefs[Keys.LAST_DEVICE_ADDRESS],
            lastDeviceName = prefs[Keys.LAST_DEVICE_NAME],
            lastRunnerForDeviceId = prefs[Keys.LAST_RUNNER_FOR_DEVICE] ?: 0L,
            treadmillProfileId = prefs[Keys.TREADMILL_PROFILE] ?: "domyos_t900d",
            customMinSpeed = prefs[Keys.CUSTOM_MIN_SPEED] ?: 1.0,
            customMaxSpeed = prefs[Keys.CUSTOM_MAX_SPEED] ?: 18.0,
            customMaxIncline = prefs[Keys.CUSTOM_MAX_INCLINE] ?: 10.0,
            defaultWarmupCooldown = prefs[Keys.DEFAULT_WARMUP_COOLDOWN] ?: true,
            showAllBleDevices = prefs[Keys.SHOW_ALL_BLE] ?: false,
            activeDraftJson = prefs[Keys.ACTIVE_DRAFT],
            splitRatio = prefs[Keys.SPLIT_RATIO] ?: 0.75f,
            adBlockEnabled = prefs[Keys.ADBLOCK_ENABLED] ?: true,
            adBlockLastUpdatedMillis = prefs[Keys.ADBLOCK_LAST_UPDATED] ?: 0L,
            activeMediaSource = prefs[Keys.ACTIVE_MEDIA_SOURCE]?.takeIf { it == "radio" || it == "kinolan" } ?: "kinolan",
            lastBrowserUrl = prefs[Keys.LAST_BROWSER_URL] ?: "https://m.youtube.com",
            mediaDarkTheme = prefs[Keys.MEDIA_DARK_THEME] ?: true,
            lastRadioUuid = prefs[Keys.LAST_RADIO_UUID],
            lastRadioName = prefs[Keys.LAST_RADIO_NAME],
            lastRadioUrl = prefs[Keys.LAST_RADIO_URL],
            lastRadioFavicon = prefs[Keys.LAST_RADIO_FAVICON] ?: "",
            lastRadioTags = prefs[Keys.LAST_RADIO_TAGS] ?: "",
            lastRadioBitrate = prefs[Keys.LAST_RADIO_BITRATE] ?: 0,
            lastRadioCodec = prefs[Keys.LAST_RADIO_CODEC] ?: "",
            radioVisualizerIndex = (prefs[Keys.RADIO_VISUALIZER_INDEX] ?: 0).coerceIn(0, 24),
            kinolanEngineMode = prefs[Keys.KINO_ENGINE] ?: "AUTO",
            kinolanViewMode = prefs[Keys.KINO_VIEW] ?: "GRID",
            kinolanGridSize = prefs[Keys.KINO_GRID] ?: "MEDIUM",
            kinolanVolumeBoost = prefs[Keys.KINO_BOOST] ?: 100,
            kinolanSubtitlesEnabled = prefs[Keys.KINO_SUBS] ?: false,
            kinolanSubtitleEncoding = prefs[Keys.KINO_SUB_ENC] ?: "UTF-8",
            kinolanEqPreset = prefs[Keys.KINO_EQ] ?: "FLAT",
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            performanceMode = prefs[Keys.PERFORMANCE_MODE] ?: false,
        )
    }

    suspend fun setLastRunnerId(id: Long) = edit { it[Keys.LAST_RUNNER_ID] = id }
    suspend fun setLanguage(code: String) = edit { it[Keys.LANGUAGE] = code }
    suspend fun setAutoConnectEnabled(enabled: Boolean) = edit { it[Keys.AUTO_CONNECT] = enabled }
    suspend fun setTreadmillProfile(id: String) = edit { it[Keys.TREADMILL_PROFILE] = id }
    suspend fun setCustomTreadmillLimits(minS: Double, maxS: Double, maxI: Double) = edit {
        it[Keys.CUSTOM_MIN_SPEED] = minS
        it[Keys.CUSTOM_MAX_SPEED] = maxS
        it[Keys.CUSTOM_MAX_INCLINE] = maxI
        it[Keys.TREADMILL_PROFILE] = "custom"
    }
    suspend fun saveLastDevice(address: String, name: String, runnerId: Long) = edit {
        it[Keys.LAST_DEVICE_ADDRESS] = address
        it[Keys.LAST_DEVICE_NAME] = name
        it[Keys.LAST_RUNNER_FOR_DEVICE] = runnerId
        it[Keys.LAST_RUNNER_ID] = runnerId
    }
    suspend fun clearLastDevice() = edit {
        it.remove(Keys.LAST_DEVICE_ADDRESS)
        it.remove(Keys.LAST_DEVICE_NAME)
    }
    suspend fun setDefaultWarmupCooldown(enabled: Boolean) = edit { it[Keys.DEFAULT_WARMUP_COOLDOWN] = enabled }
    suspend fun setShowAllBleDevices(showAll: Boolean) = edit { it[Keys.SHOW_ALL_BLE] = showAll }
    suspend fun saveActiveDraftJson(json: String?) = edit {
        if (json == null) it.remove(Keys.ACTIVE_DRAFT) else it[Keys.ACTIVE_DRAFT] = json
    }
    suspend fun setSplitRatio(ratio: Float) = edit { it[Keys.SPLIT_RATIO] = ratio.coerceIn(0.45f, 0.80f) }
    suspend fun setAdBlockEnabled(enabled: Boolean) = edit { it[Keys.ADBLOCK_ENABLED] = enabled }
    suspend fun setAdBlockLastUpdated(ts: Long) = edit { it[Keys.ADBLOCK_LAST_UPDATED] = ts }
    suspend fun setActiveMediaSource(source: String) = edit { it[Keys.ACTIVE_MEDIA_SOURCE] = source }
    suspend fun setLastBrowserUrl(url: String) = edit { it[Keys.LAST_BROWSER_URL] = url }
    suspend fun setKinoEngineMode(mode: String) = edit { it[Keys.KINO_ENGINE] = mode }
    suspend fun setKinoViewMode(mode: String) = edit { it[Keys.KINO_VIEW] = mode }
    suspend fun setKinoGridSize(size: String) = edit { it[Keys.KINO_GRID] = size }
    suspend fun setKinoVolumeBoost(pct: Int) = edit { it[Keys.KINO_BOOST] = pct.coerceIn(20, 300) }
    suspend fun setKinoSubtitlesEnabled(enabled: Boolean) = edit { it[Keys.KINO_SUBS] = enabled }
    suspend fun setKinoSubtitleEncoding(enc: String) = edit { it[Keys.KINO_SUB_ENC] = enc }
    suspend fun setKinoEqPreset(preset: String) = edit { it[Keys.KINO_EQ] = preset }
    suspend fun setOnboardingCompleted(completed: Boolean) = edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    suspend fun setPerformanceMode(enabled: Boolean) = edit { it[Keys.PERFORMANCE_MODE] = enabled }
    suspend fun setMediaDarkTheme(enabled: Boolean) = edit { it[Keys.MEDIA_DARK_THEME] = enabled }
    suspend fun setRadioVisualizerIndex(idx: Int) = edit { it[Keys.RADIO_VISUALIZER_INDEX] = idx.coerceIn(0, 24) }
    suspend fun saveLastRadio(
        uuid: String,
        name: String,
        url: String,
        favicon: String,
        tags: String,
        bitrate: Int,
        codec: String,
    ) = edit {
        it[Keys.LAST_RADIO_UUID] = uuid
        it[Keys.LAST_RADIO_NAME] = name
        it[Keys.LAST_RADIO_URL] = url
        it[Keys.LAST_RADIO_FAVICON] = favicon
        it[Keys.LAST_RADIO_TAGS] = tags
        it[Keys.LAST_RADIO_BITRATE] = bitrate
        it[Keys.LAST_RADIO_CODEC] = codec
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.domyosDataStore.edit(block)
    }
}
