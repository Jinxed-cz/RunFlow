package com.example.data.local

import com.example.data.model.KmSplit
import com.example.data.model.MilestoneBadge
import com.example.data.model.PersonalRecords
import com.example.data.model.PostRunInsight
import com.example.data.model.TrainingMode
import com.example.data.model.TrendBucket
import com.example.data.model.TrendPeriod
import com.example.data.model.WorkoutSample
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

object FitnessMath {
    private val czLocale = Locale.forLanguageTag("cs-CZ")

    /**
     * ACSM metabolic equation for walking / running on a treadmill with incline grade.
     * Speed in km/h, incline in %, weight in kg, duration in seconds.
     */
    fun caloriesForInterval(
        speedKmh: Double,
        inclinePct: Double,
        weightKg: Double,
        durationSec: Int,
    ): Double {
        if (speedKmh <= 0.1 || durationSec <= 0 || weightKg <= 10.0) return 0.0
        val speedMPerMin = speedKmh * 1000.0 / 60.0
        val grade = (inclinePct / 100.0).coerceAtLeast(0.0)
        // Transition smoothly between walking (<= 6.5 km/h) and running (> 6.5 km/h)
        val vo2 = if (speedKmh < 6.5) {
            0.1 * speedMPerMin + 1.8 * speedMPerMin * grade + 3.5
        } else {
            0.2 * speedMPerMin + 0.9 * speedMPerMin * grade + 3.5
        }
        val kcalPerMin = vo2 * weightKg / 200.0
        return kcalPerMin * (durationSec / 60.0)
    }

    /**
     * Minetti-inspired Grade Adjusted Pace (GAP) in seconds per km.
     */
    fun gapPaceSecPerKm(speedKmh: Double, inclinePct: Double): Int {
        if (speedKmh < 0.5) return 0
        val i = (inclinePct / 100.0).coerceIn(-0.1, 0.25)
        // Energy cost polynomial ratio relative to flat ground (3.6 J/kg/m)
        val costRatio = (155.4 * i.pow(5) - 30.4 * i.pow(4) - 43.3 * i.pow(3) + 46.3 * i.pow(2) + 19.5 * i + 3.6) / 3.6
        val flatPace = 3600.0 / speedKmh
        return (flatPace / costRatio.coerceAtLeast(0.7)).roundToInt().coerceIn(120, 1800)
    }

    fun paceSecPerKm(speedKmh: Double): Int {
        if (speedKmh < 0.5) return 0
        return (3600.0 / speedKmh).roundToInt().coerceIn(120, 1800)
    }

    fun buildKmSplits(samples: List<WorkoutSample>): List<KmSplit> {
        if (samples.size < 2) return emptyList()
        val splits = mutableListOf<KmSplit>()
        var kmTarget = 1000.0
        var prevDist = 0.0
        var prevSec = 0
        var elevAccum = 0.0
        var inclineWeightedSum = 0.0
        var speedWeightedSum = 0.0
        var weightSecSum = 0

        for (i in 1 until samples.size) {
            val a = samples[i - 1]
            val b = samples[i]
            val dt = (b.elapsedSec - a.elapsedSec).coerceAtLeast(1)
            val dd = (b.distanceMeters - a.distanceMeters).coerceAtLeast(0.0)
            elevAccum += dd * (b.inclinePct / 100.0).coerceAtLeast(0.0)
            inclineWeightedSum += b.inclinePct * dt
            speedWeightedSum += b.speedKmh * dt
            weightSecSum += dt

            if (b.distanceMeters >= kmTarget) {
                val segDist = (b.distanceMeters - prevDist).coerceAtLeast(1.0)
                val segSec = (b.elapsedSec - prevSec).coerceAtLeast(1)
                val avgSpd = (segDist / segSec) * 3.6
                val avgInc = if (weightSecSum > 0) inclineWeightedSum / weightSecSum else b.inclinePct
                splits.add(
                    KmSplit(
                        kmIndex = splits.size + 1,
                        durationSec = segSec,
                        distanceMeters = segDist,
                        avgSpeedKmh = avgSpd,
                        paceSecPerKm = paceSecPerKm(avgSpd),
                        gapSecPerKm = gapPaceSecPerKm(avgSpd, avgInc),
                        avgInclinePct = avgInc,
                        elevationGainMeters = elevAccum,
                    )
                )
                prevDist = b.distanceMeters
                prevSec = b.elapsedSec
                kmTarget += 1000.0
                elevAccum = 0.0
                inclineWeightedSum = 0.0
                speedWeightedSum = 0.0
                weightSecSum = 0
            }
        }

        val last = samples.last()
        val remDist = last.distanceMeters - prevDist
        if (remDist >= 150.0) {
            val remSec = (last.elapsedSec - prevSec).coerceAtLeast(1)
            val avgSpd = (remDist / remSec) * 3.6
            val avgInc = if (weightSecSum > 0) inclineWeightedSum / weightSecSum else last.inclinePct
            splits.add(
                KmSplit(
                    kmIndex = splits.size + 1,
                    durationSec = remSec,
                    distanceMeters = remDist,
                    avgSpeedKmh = avgSpd,
                    paceSecPerKm = paceSecPerKm(avgSpd),
                    gapSecPerKm = gapPaceSecPerKm(avgSpd, avgInc),
                    avgInclinePct = avgInc,
                    elevationGainMeters = elevAccum,
                )
            )
        }
        return splits
    }

    fun buildPostRunInsight(
        workout: WorkoutEntity,
        recentWorkouts: List<WorkoutEntity>,
    ): PostRunInsight {
        val samples = JsonCodecs.decodeSamples(workout.samplesJson)
        val minutes = workout.durationSec / 60.0
        val intensityFactor = ((workout.avgSpeedKmh / 10.0) + (workout.avgInclinePct / 12.0)).coerceIn(0.4, 2.0)
        val loadScore = (minutes * intensityFactor * 1.9).roundToInt().coerceIn(8, 100)

        val loadLabel = when {
            loadScore < 30 -> "Lehká regenerace"
            loadScore < 55 -> "Vyvážený trénink"
            loadScore < 78 -> "Intenzivní zátěž"
            else -> "Maximální výkon"
        }

        val pacingSummary = if (samples.size >= 6) {
            val mid = samples.size / 2
            val firstHalf = samples.take(mid).map { it.speedKmh }.average()
            val secondHalf = samples.drop(mid).map { it.speedKmh }.average()
            val diff = secondHalf - firstHalf
            when {
                diff >= 0.45 -> "Skvělý progresivní závěr (negative split): druhá polovina byla o +${formatDecimal1(diff)} km/h rychlejší."
                diff <= -0.45 -> "Rychlejší start a volnější dojezd (−${formatDecimal1(abs(diff))} km/h v druhé půlce). Zkuste příště první blok lehčeji."
                else -> "Vyrovnané tempo po celou dobu tréninku (odchylka ${formatDecimal1(abs(diff))} km/h)."
            }
        } else {
            "Průměrná rychlost ${formatDecimal1(workout.avgSpeedKmh)} km/h při délce ${formatDuration(workout.durationSec)}."
        }

        val elevationNote = when {
            workout.elevationGainMeters >= 150 -> "Výrazný silový profil: nastoupal/a jste ${workout.elevationGainMeters.roundToInt()} m, GAP tempo ${formatPace(workout.gapPaceSecPerKm)}/km."
            workout.elevationGainMeters >= 50 -> "Mírné kopce (${workout.elevationGainMeters.roundToInt()} m převýšení) hezky zapojily zadní řetězec."
            else -> "Rovinatý profil ideální pro plynulé aerobní tempo nebo rychlost."
        }

        val recoveryHours = when {
            loadScore >= 80 -> 48
            loadScore >= 60 -> 36
            loadScore >= 38 -> 24
            else -> 12
        }

        val currentMode = TrainingMode.fromId(workout.modeId)
        val recommendedNextMode = when {
            loadScore >= 72 -> TrainingMode.HEALTH
            currentMode == TrainingMode.HIIT -> TrainingMode.ENDURANCE
            currentMode == TrainingMode.SPEED -> TrainingMode.ENDURANCE
            currentMode == TrainingMode.STRENGTH -> TrainingMode.FAT_BURN
            currentMode == TrainingMode.FAT_BURN -> TrainingMode.HIIT
            else -> TrainingMode.SPEED
        }

        val recommendedTip = when (recommendedNextMode) {
            TrainingMode.HEALTH -> "Po náročné zátěži doporučujeme lehký regenerační výklus nebo svižnou chůzi."
            TrainingMode.ENDURANCE -> "Po rychlostním bloku skvěle sedne klidnější aerobní vytrvalost."
            TrainingMode.FAT_BURN -> "Pro další trénink zkuste delší spalovací vlny v zóně 2."
            TrainingMode.HIIT -> "Tělo je připravené — zkuste krátký HIIT pro extra afterburn efekt."
            TrainingMode.STRENGTH -> "Zkuste doplnit objem krátkým silovým tréninkem do kopce."
            TrainingMode.SPEED -> "Nohy jsou dobře rozběhané — příště zkuste intervaly pro vyšší tempo."
            TrainingMode.CUSTOM -> "Upravte si vlastní bloky podle aktuální nálady."
        }

        val comparable = recentWorkouts
            .filter { it.id != workout.id && it.avgSpeedKmh > 0.5 }
            .take(8)
        val deltaPct = if (comparable.isNotEmpty()) {
            val avgRecent = comparable.map { it.avgSpeedKmh }.average()
            if (avgRecent > 0.1) ((workout.avgSpeedKmh - avgRecent) / avgRecent) * 100.0 else null
        } else null

        val headline = when {
            workout.distanceMeters >= 10000 -> "Skvělá desítka na pásu!"
            loadScore >= 75 -> "Silný tréninkový impuls"
            workout.elevationGainMeters >= 120 -> "Solidní kopce za vámi"
            workout.distanceMeters >= 5000 -> "Výborně odběhnutých ${formatDistanceKm(workout.distanceMeters)}"
            else -> "Trénink úspěšně dokončen"
        }

        return PostRunInsight(
            headline = headline,
            loadLabel = loadLabel,
            loadScore = loadScore,
            pacingSummary = pacingSummary,
            elevationNote = elevationNote,
            recoveryHours = recoveryHours,
            recommendedNextMode = recommendedNextMode,
            recommendedTip = recommendedTip,
            deltaVsRecentSpeedPct = deltaPct,
        )
    }

    private fun bestTimeForDistance(samples: List<WorkoutSample>, targetMeters: Double): Int? {
        if (samples.size < 2 || samples.last().distanceMeters < targetMeters) return null
        var best: Int? = null
        var startIdx = 0
        for (endIdx in 1 until samples.size) {
            while (startIdx < endIdx &&
                samples[endIdx].distanceMeters - samples[startIdx + 1].distanceMeters >= targetMeters
            ) {
                startIdx++
            }
            val dist = samples[endIdx].distanceMeters - samples[startIdx].distanceMeters
            if (dist >= targetMeters) {
                val rawTime = samples[endIdx].elapsedSec - samples[startIdx].elapsedSec
                val scaledTime = (rawTime * (targetMeters / dist)).roundToInt()
                if (best == null || scaledTime < best) best = scaledTime
            }
        }
        return best
    }

    fun computePersonalRecords(workouts: List<WorkoutEntity>): PersonalRecords {
        var best1k: Int? = null
        var best5k: Int? = null
        var best10k: Int? = null
        var longest = 0.0
        var maxElev = 0.0
        var maxSpd = 0.0
        var totalDist = 0.0
        var totalCal = 0
        var totalSec = 0

        for (w in workouts) {
            totalDist += w.distanceMeters
            totalCal += w.calories
            totalSec += w.durationSec
            if (w.distanceMeters > longest) longest = w.distanceMeters
            if (w.elevationGainMeters > maxElev) maxElev = w.elevationGainMeters
            if (w.maxSpeedKmh > maxSpd) maxSpd = w.maxSpeedKmh

            val samples = JsonCodecs.decodeSamples(w.samplesJson)
            val s1k = bestTimeForDistance(samples, 1000.0)
                ?: if (w.distanceMeters >= 1000.0 && w.avgSpeedKmh > 0.5) (3600.0 / w.avgSpeedKmh).roundToInt() else null
            val s5k = bestTimeForDistance(samples, 5000.0)
                ?: if (w.distanceMeters >= 5000.0 && w.avgSpeedKmh > 0.5) (18000.0 / w.avgSpeedKmh).roundToInt() else null
            val s10k = bestTimeForDistance(samples, 10000.0)
                ?: if (w.distanceMeters >= 10000.0 && w.avgSpeedKmh > 0.5) (36000.0 / w.avgSpeedKmh).roundToInt() else null

            if (s1k != null && (best1k == null || s1k < best1k)) best1k = s1k
            if (s5k != null && (best5k == null || s5k < best5k)) best5k = s5k
            if (s10k != null && (best10k == null || s10k < best10k)) best10k = s10k
        }

        val totalKm = totalDist / 1000.0
        val milestones = listOf(
            MilestoneBadge("m10", "Prvních 10 km", 10, totalKm, totalKm >= 10.0),
            MilestoneBadge("m50", "50 km v nohách", 50, totalKm, totalKm >= 50.0),
            MilestoneBadge("m100", "Stovkař", 100, totalKm, totalKm >= 100.0),
            MilestoneBadge("m250", "Vytrvalec 250 km", 250, totalKm, totalKm >= 250.0),
            MilestoneBadge("m500", "Maratonský klub 500 km", 500, totalKm, totalKm >= 500.0),
        )

        return PersonalRecords(
            fastest1kSec = best1k,
            fastest5kSec = best5k,
            fastest10kSec = best10k,
            longestRunMeters = longest,
            maxElevationMeters = maxElev,
            maxSpeedKmh = maxSpd,
            totalDistanceMeters = totalDist,
            totalRuns = workouts.size,
            totalCalories = totalCal,
            totalDurationSec = totalSec,
            milestones = milestones,
        )
    }

    /**
     * Computes consecutive weeks (including current week if met, or ending last week)
     * with at least one workout.
     */
    fun computeWeeklyStreak(workouts: List<WorkoutEntity>): Int {
        if (workouts.isEmpty()) return 0
        val weekKeys = workouts.map { weekKey(it.startedAtMillis) }.toSet()
        val cal = Calendar.getInstance()
        var streak = 0
        val currentKey = weekKey(cal.timeInMillis)
        if (!weekKeys.contains(currentKey)) {
            cal.add(Calendar.WEEK_OF_YEAR, -1)
        }
        while (weekKeys.contains(weekKey(cal.timeInMillis))) {
            streak++
            cal.add(Calendar.WEEK_OF_YEAR, -1)
        }
        return streak
    }

    fun currentWeekStats(workouts: List<WorkoutEntity>): TrendBucket {
        val cal = startOfCurrentWeek()
        val start = cal.timeInMillis
        val inWeek = workouts.filter { it.startedAtMillis >= start }
        return TrendBucket(
            label = "Tento týden",
            distanceKm = inWeek.sumOf { it.distanceMeters } / 1000.0,
            calories = inWeek.sumOf { it.calories },
            avgSpeedKmh = if (inWeek.isNotEmpty()) inWeek.map { it.avgSpeedKmh }.average() else 0.0,
            elevationMeters = inWeek.sumOf { it.elevationGainMeters },
            runCount = inWeek.size,
        )
    }

    fun buildTrendBuckets(workouts: List<WorkoutEntity>, period: TrendPeriod): List<TrendBucket> {
        val now = Calendar.getInstance()
        return when (period) {
            TrendPeriod.WEEK -> {
                val labels = listOf("Po", "Út", "St", "Čt", "Pá", "So", "Ne")
                val weekStart = startOfCurrentWeek()
                (0..6).map { dayOffset ->
                    val dayStart = (weekStart.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
                    val dayEnd = (dayStart.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
                    val list = workouts.filter { it.startedAtMillis in dayStart.timeInMillis until dayEnd.timeInMillis }
                    bucket(labels[dayOffset], list)
                }
            }
            TrendPeriod.MONTH -> {
                // 4 weekly buckets
                (3 downTo 0).map { weeksAgo ->
                    val start = startOfCurrentWeek().apply { add(Calendar.WEEK_OF_YEAR, -weeksAgo) }
                    val end = (start.clone() as Calendar).apply { add(Calendar.WEEK_OF_YEAR, 1) }
                    val label = SimpleDateFormat("d.M.", czLocale).format(start.time)
                    val list = workouts.filter { it.startedAtMillis in start.timeInMillis until end.timeInMillis }
                    bucket(label, list)
                }
            }
            TrendPeriod.QUARTER -> {
                // 6 bi-weekly buckets (~12 weeks)
                (5 downTo 0).map { biIdx ->
                    val end = (now.clone() as Calendar).apply {
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        add(Calendar.DAY_OF_YEAR, -(biIdx * 14))
                    }
                    val start = (end.clone() as Calendar).apply {
                        add(Calendar.DAY_OF_YEAR, -13)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                    }
                    val label = SimpleDateFormat("d.M.", czLocale).format(start.time)
                    val list = workouts.filter { it.startedAtMillis in start.timeInMillis..end.timeInMillis }
                    bucket(label, list)
                }
            }
            TrendPeriod.YEAR -> {
                val monthFmt = SimpleDateFormat("MMM", czLocale)
                (11 downTo 0).map { monthsAgo ->
                    val start = Calendar.getInstance().apply {
                        set(Calendar.DAY_OF_MONTH, 1)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                        add(Calendar.MONTH, -monthsAgo)
                    }
                    val end = (start.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
                    val list = workouts.filter { it.startedAtMillis in start.timeInMillis until end.timeInMillis }
                    bucket(monthFmt.format(start.time).replace(".", ""), list)
                }
            }
        }
    }

    private fun bucket(label: String, list: List<WorkoutEntity>) = TrendBucket(
        label = label,
        distanceKm = list.sumOf { it.distanceMeters } / 1000.0,
        calories = list.sumOf { it.calories },
        avgSpeedKmh = if (list.isNotEmpty()) list.map { it.avgSpeedKmh }.average() else 0.0,
        elevationMeters = list.sumOf { it.elevationGainMeters },
        runCount = list.size,
    )

    private fun startOfCurrentWeek(): Calendar = Calendar.getInstance().apply {
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun weekKey(millis: Long): Int {
        val c = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = millis
        }
        return c.get(Calendar.YEAR) * 100 + c.get(Calendar.WEEK_OF_YEAR)
    }

    fun formatDuration(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
        } else {
            String.format(Locale.US, "%02d:%02d", m, sec)
        }
    }

    fun formatPace(secPerKm: Int): String {
        if (secPerKm <= 0) return "--:--"
        val m = secPerKm / 60
        val s = secPerKm % 60
        return String.format(Locale.US, "%d:%02d", m, s)
    }

    fun formatDistanceKm(meters: Double): String =
        String.format(czLocale, "%.2f km", meters / 1000.0)

    fun formatDecimal1(value: Double): String =
        String.format(czLocale, "%.1f", value)

    fun formatDateTime(millis: Long): String =
        SimpleDateFormat("d. M. yyyy • HH:mm", czLocale).format(Date(millis))

    fun formatShortDate(millis: Long): String =
        SimpleDateFormat("d. M.", czLocale).format(Date(millis))
}
