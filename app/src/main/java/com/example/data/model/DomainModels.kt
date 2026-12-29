package com.example.data.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ModeCustom
import com.example.ui.theme.ModeEndurance
import com.example.ui.theme.ModeFatBurn
import com.example.ui.theme.ModeHealth
import com.example.ui.theme.ModeHiit
import com.example.ui.theme.ModeSpeed
import com.example.ui.theme.ModeStrength

object TreadmillSpec {
    const val MODEL_NAME = "Domyos T900D"
    const val MIN_SPEED_KMH = 1.0
    const val MAX_SPEED_KMH = 18.0
    const val MIN_INCLINE_PCT = 0.0
    const val MAX_INCLINE_PCT = 10.0

    val SPEED_PRESETS = listOf(4.0, 6.0, 8.0, 10.0, 12.0, 14.0, 16.0)
    val INCLINE_PRESETS = listOf(0.0, 2.0, 4.0, 6.0, 8.0, 10.0)
    val LEVEL_RANGE = 1..5
}

enum class TrainingMode(
    val id: String,
    val titleCs: String,
    val shortTitleCs: String,
    val descriptionCs: String,
    val accentColor: Color,
) {
    FAT_BURN(
        id = "fat_burn",
        titleCs = "Hubnutí & Zóna 2",
        shortTitleCs = "Hubnutí",
        descriptionCs = "Nenáročné spalování tuků (Zóna 2, 12-3-30) i kombinace s HIIT",
        accentColor = ModeFatBurn,
    ),
    HIIT(
        id = "hiit",
        titleCs = "HIIT & Afterburn",
        shortTitleCs = "HIIT",
        descriptionCs = "Krátké intenzivní intervaly pro rychlé spalování a výbušnost",
        accentColor = ModeHiit,
    ),
    STRENGTH(
        id = "strength",
        titleCs = "Kopce & Síla",
        shortTitleCs = "Kopce",
        descriptionCs = "Posílení nohou a hýždí se sklonem až 10–12 %",
        accentColor = ModeStrength,
    ),
    ENDURANCE(
        id = "endurance",
        titleCs = "Vytrvalost & Tempo",
        shortTitleCs = "Vytrvalost",
        descriptionCs = "Pyramida, tempové bloky a dlouhé běhy pro posun prahu",
        accentColor = ModeEndurance,
    ),
    SPEED(
        id = "speed",
        titleCs = "Rychlost & Sprint",
        shortTitleCs = "Rychlost",
        descriptionCs = "Fartlek, dráhové úseky a sprinty pro vyšší tempo i VO2 max",
        accentColor = ModeSpeed,
    ),
    HEALTH(
        id = "health",
        titleCs = "Zdraví & Regenerace",
        shortTitleCs = "Zdraví",
        descriptionCs = "Svižná chůze, ranní rozhýbání, návrat po pauze a výklus",
        accentColor = ModeHealth,
    ),
    CUSTOM(
        id = "custom",
        titleCs = "Vlastní",
        shortTitleCs = "Vlastní",
        descriptionCs = "Vaše ručně sestavené intervalové programy",
        accentColor = ModeCustom,
    );

    companion object {
        fun fromId(id: String): TrainingMode = entries.firstOrNull { it.id == id } ?: ENDURANCE
    }
}

enum class SegmentType(val id: String, val labelCs: String) {
    WARMUP("warmup", "Zahřátí"),
    RUN("run", "Běh"),
    SPRINT("sprint", "Sprint"),
    HILL("hill", "Kopec"),
    RECOVERY("recovery", "Klus"),
    COOLDOWN("cooldown", "Zklidnění");

    companion object {
        fun fromId(id: String): SegmentType = entries.firstOrNull { it.id == id } ?: RUN
    }
}

data class ProgramSegment(
    val type: SegmentType,
    val durationSec: Int,
    val speedKmh: Double,
    val inclinePct: Double,
)

data class ScaledProgramPreview(
    val segments: List<ProgramSegment>,
    val totalDurationSec: Int,
    val estimatedDistanceMeters: Double,
    val estimatedElevationGainMeters: Double,
    val estimatedCalories: Int,
    val avgSpeedKmh: Double,
    val maxSpeedKmh: Double,
    val maxInclinePct: Double,
)

data class WorkoutSample(
    val elapsedSec: Int,
    val speedKmh: Double,
    val inclinePct: Double,
    val distanceMeters: Double,
    val calories: Int,
    val heartRateBpm: Int? = null,
)

data class KmSplit(
    val kmIndex: Int,
    val durationSec: Int,
    val distanceMeters: Double,
    val avgSpeedKmh: Double,
    val paceSecPerKm: Int,
    val gapSecPerKm: Int,
    val avgInclinePct: Double,
    val elevationGainMeters: Double,
)

enum class TargetType(val id: String, val labelCs: String, val unit: String) {
    NONE("none", "Bez cíle", ""),
    DISTANCE("distance", "Vzdálenost", "km"),
    TIME("time", "Čas", "min"),
    CALORIES("calories", "Kalorie", "kcal"),
}

data class PacerConfig(
    val targetType: TargetType = TargetType.NONE,
    val targetValue: Double = 5.0,
    val targetPaceSecPerKm: Int = 360, // 6:00 min/km
)

data class ActiveSessionDraft(
    val runnerId: Long,
    val programId: Long?,
    val programTitle: String,
    val modeId: String,
    val level: Int,
    val isSimulated: Boolean,
    val segments: List<ProgramSegment>,
    val pacer: PacerConfig,
    val elapsedSec: Int,
    val distanceMeters: Double,
    val elevationGainMeters: Double,
    val calories: Int,
    val currentSpeedKmh: Double,
    val currentInclinePct: Double,
    val samples: List<WorkoutSample>,
    val startedAtMillis: Long,
    val wasDisconnected: Boolean = false,
)

data class PostRunInsight(
    val headline: String,
    val loadLabel: String,
    val loadScore: Int, // 0..100
    val pacingSummary: String,
    val elevationNote: String,
    val recoveryHours: Int,
    val recommendedNextMode: TrainingMode,
    val recommendedTip: String,
    val deltaVsRecentSpeedPct: Double?,
)

data class MilestoneBadge(
    val id: String,
    val title: String,
    val targetKm: Int,
    val currentKm: Double,
    val achieved: Boolean,
)

data class PersonalRecords(
    val fastest1kSec: Int? = null,
    val fastest5kSec: Int? = null,
    val fastest10kSec: Int? = null,
    val longestRunMeters: Double = 0.0,
    val maxElevationMeters: Double = 0.0,
    val maxSpeedKmh: Double = 0.0,
    val totalDistanceMeters: Double = 0.0,
    val totalRuns: Int = 0,
    val totalCalories: Int = 0,
    val totalDurationSec: Int = 0,
    val milestones: List<MilestoneBadge> = emptyList(),
)

data class TrendBucket(
    val label: String,
    val distanceKm: Double,
    val calories: Int,
    val avgSpeedKmh: Double,
    val elevationMeters: Double,
    val runCount: Int,
)

enum class TrendPeriod(val labelCs: String, val days: Int) {
    WEEK("Týden", 7),
    MONTH("Měsíc", 30),
    QUARTER("3 měsíce", 90),
    YEAR("Rok", 365),
}

enum class ComparisonMetric(val labelCs: String, val unit: String) {
    SPEED("Rychlost", "km/h"),
    PACE("Tempo", "min/km"),
    INCLINE("Sklon", "%"),
}
