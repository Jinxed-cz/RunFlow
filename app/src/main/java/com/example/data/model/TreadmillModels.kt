package com.example.data.model

data class TreadmillProfile(
    val id: String,
    val nameCs: String,
    val nameEn: String,
    val minSpeedKmh: Double,
    val maxSpeedKmh: Double,
    val maxInclinePct: Double,
    val notesCs: String,
) {
    val supportsIncline: Boolean
        get() = maxInclinePct > 0.0

    fun speedPresets(): List<Double> = when {
        maxSpeedKmh <= 6.5 -> listOf(2.0, 3.0, 4.0, 5.0, maxSpeedKmh).distinct()
        maxSpeedKmh <= 12.5 -> listOf(3.0, 5.0, 7.0, 9.0, 11.0, maxSpeedKmh).distinct()
        maxSpeedKmh <= 16.5 -> listOf(4.0, 6.0, 8.0, 10.0, 12.0, 14.0, maxSpeedKmh).distinct()
        else -> listOf(4.0, 6.0, 8.0, 10.0, 12.0, 14.0, 16.0, maxSpeedKmh).distinct().take(7)
    }

    fun inclinePresets(): List<Double> = when {
        !supportsIncline -> emptyList()
        maxInclinePct <= 6.0 -> listOf(0.0, 1.5, 3.0, 4.5, maxInclinePct).distinct()
        maxInclinePct <= 10.5 -> listOf(0.0, 2.0, 4.0, 6.0, 8.0, 10.0)
        else -> listOf(0.0, 2.0, 5.0, 8.0, 10.0, maxInclinePct).distinct()
    }
}

object TreadmillProfiles {
    val DOMYOS_T900D = TreadmillProfile(
        id = "domyos_t900d",
        nameCs = "Domyos T900D",
        nameEn = "Domyos T900D",
        minSpeedKmh = 1.0,
        maxSpeedKmh = 18.0,
        maxInclinePct = 10.0,
        notesCs = "1–18 km/h • sklon 0–10 % • FTMS",
    )
    val DOMYOS_T540 = TreadmillProfile(
        id = "domyos_t540",
        nameCs = "Domyos T540 / T520",
        nameEn = "Domyos T540 / T520",
        minSpeedKmh = 1.0,
        maxSpeedKmh = 16.0,
        maxInclinePct = 10.0,
        notesCs = "1–16 km/h • sklon 0–10 % • FTMS",
    )
    val UNIVERSAL_FTMS = TreadmillProfile(
        id = "universal_ftms",
        nameCs = "Univerzální FTMS pás",
        nameEn = "Universal FTMS Treadmill",
        minSpeedKmh = 1.0,
        maxSpeedKmh = 20.0,
        maxInclinePct = 12.0,
        notesCs = "NordicTrack, Horizon, Sole, Reebok, Tunturi…",
    )
    val WALKING_PAD = TreadmillProfile(
        id = "walking_pad",
        nameCs = "Chodecký pás (WalkingPad)",
        nameEn = "Walking Pad (No Incline)",
        minSpeedKmh = 0.5,
        maxSpeedKmh = 6.0,
        maxInclinePct = 0.0,
        notesCs = "0,5–6 km/h • bez motorického sklonu",
    )
    val CUSTOM = TreadmillProfile(
        id = "custom",
        nameCs = "Vlastní limity pásu",
        nameEn = "Custom Limits",
        minSpeedKmh = 1.0,
        maxSpeedKmh = 18.0,
        maxInclinePct = 10.0,
        notesCs = "Ručně zadaný rozsah rychlosti a sklonu",
    )

    val allPresets = listOf(DOMYOS_T900D, UNIVERSAL_FTMS, DOMYOS_T540, WALKING_PAD, CUSTOM)

    fun resolve(
        profileId: String,
        customMinSpeed: Double,
        customMaxSpeed: Double,
        customMaxIncline: Double,
        detectedSpeedRange: Pair<Double, Double>?,
        detectedInclineRange: Pair<Double, Double>?,
    ): TreadmillProfile {
        val base = allPresets.firstOrNull { it.id == profileId } ?: DOMYOS_T900D
        if (profileId == CUSTOM.id) {
            return base.copy(
                minSpeedKmh = customMinSpeed.coerceIn(0.5, 5.0),
                maxSpeedKmh = customMaxSpeed.coerceIn(4.0, 25.0),
                maxInclinePct = customMaxIncline.coerceIn(0.0, 20.0),
            )
        }
        // When a real FTMS treadmill reports its hardware limits, honor them automatically!
        if (detectedSpeedRange != null) {
            return base.copy(
                minSpeedKmh = detectedSpeedRange.first.coerceIn(0.5, 5.0),
                maxSpeedKmh = detectedSpeedRange.second.coerceIn(4.0, 25.0),
                maxInclinePct = (detectedInclineRange?.second ?: base.maxInclinePct).coerceIn(0.0, 20.0),
            )
        }
        return base
    }
}
