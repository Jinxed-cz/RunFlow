package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "runner_profiles")
data class RunnerProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val weightKg: Double = 75.0,
    val heightCm: Int = 175,
    val weeklyGoalKm: Double = 20.0,
    val weeklyGoalMinutes: Int = 150,
    val weeklyGoalRuns: Int = 3,
    val colorIndex: Int = 0,
    val preferredMediaSource: String = "browser", // "browser" | "kinolan"
    val lastBrowserUrl: String = "https://m.youtube.com",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "weight_entries",
    indices = [Index("runnerId"), Index("recordedAtMillis")],
)
data class WeightEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val runnerId: Long,
    val weightKg: Double,
    val recordedAtMillis: Long = System.currentTimeMillis(),
    val note: String = "",
)

@Entity(tableName = "training_programs")
data class TrainingProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val modeId: String,
    val description: String,
    val isBuiltIn: Boolean,
    val ownerRunnerId: Long? = null,
    val defaultLevel: Int = 2,
    val segmentsJson: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "favorite_programs",
    indices = [Index(value = ["runnerId", "programId", "level"], unique = true)],
)
data class FavoriteProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val runnerId: Long,
    val programId: Long,
    val level: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "workouts",
    indices = [Index("runnerId"), Index("startedAtMillis")],
)
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val runnerId: Long,
    val programId: Long? = null,
    val programTitle: String,
    val modeId: String,
    val level: Int = 1,
    val startedAtMillis: Long,
    val durationSec: Int,
    val distanceMeters: Double,
    val calories: Int,
    val avgSpeedKmh: Double,
    val maxSpeedKmh: Double,
    val avgInclinePct: Double,
    val maxInclinePct: Double,
    val elevationGainMeters: Double,
    val gapPaceSecPerKm: Int,
    val avgHeartRateBpm: Int? = null,
    val rpe: Int? = null,
    val note: String = "",
    val isSimulated: Boolean = false,
    val samplesJson: String = "[]",
)

@Entity(tableName = "browser_bookmarks")
data class BrowserBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val isDefault: Boolean = false,
)

@Entity(
    tableName = "dlna_servers",
    indices = [Index(value = ["baseUrl"], unique = true)],
)
data class DlnaServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val baseUrl: String,
    val controlUrl: String,
    val isManual: Boolean = false,
)

@Entity(tableName = "playback_progress")
data class PlaybackProgressEntity(
    @PrimaryKey val itemKey: String,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "favorite_radios")
data class FavoriteRadioEntity(
    @PrimaryKey val stationUuid: String,
    val name: String,
    val streamUrl: String,
    val faviconUrl: String = "",
    val country: String = "",
    val tags: String = "",
    val bitrate: Int = 0,
    val codec: String = "",
    val addedAtMillis: Long = System.currentTimeMillis(),
)
