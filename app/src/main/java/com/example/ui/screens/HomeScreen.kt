package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BuiltInPrograms
import com.example.data.local.FavoriteProgramEntity
import com.example.data.local.FitnessMath
import com.example.data.local.JsonCodecs
import com.example.data.local.RunnerProfileEntity
import com.example.data.local.TrainingProgramEntity
import com.example.data.local.WorkoutEntity
import com.example.data.model.ActiveSessionDraft
import com.example.data.model.TrainingMode
import com.example.data.model.TreadmillProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.modeIcon
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.AmberWarmContainer
import com.example.ui.theme.OnAmberWarmContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueDark
import com.example.ui.theme.RunnerAvatarPalette
import com.example.ui.theme.SecondaryEmerald
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TertiaryCoral
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    runner: RunnerProfileEntity?,
    allRunners: List<RunnerProfileEntity>,
    workouts: List<WorkoutEntity>,
    allWorkouts: List<WorkoutEntity>,
    programs: List<TrainingProgramEntity>,
    favorites: List<FavoriteProgramEntity>,
    treadmillProfile: TreadmillProfile,
    selectedMode: TrainingMode,
    recoverableDraft: ActiveSessionDraft?,
    onSelectModeAndOpen: (TrainingMode) -> Unit,
    onStartFreeRun: () -> Unit,
    onStartFreeRunWithMedia: () -> Unit,
    onStartFavorite: (TrainingProgramEntity, Int) -> Unit,
    onResumeDraft: () -> Unit,
    onSaveDraft: () -> Unit,
    onDiscardDraft: () -> Unit,
    onOpenStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val week = remember(workouts) { FitnessMath.currentWeekStats(workouts) }
    val streak = remember(workouts) { FitnessMath.computeWeeklyStreak(workouts) }
    val weekMinutes = remember(workouts) {
        val cal = java.util.Calendar.getInstance().apply {
            firstDayOfWeek = java.util.Calendar.MONDAY
            set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.MONDAY)
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val mondayMillis = cal.timeInMillis
        workouts.filter { it.startedAtMillis >= mondayMillis }.sumOf { it.durationSec } / 60
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWide = maxWidth >= 680.dp
        val maxContentWidth = if (isWide) 1080.dp else 640.dp

        LazyColumn(
            modifier = Modifier
                .widthIn(max = maxContentWidth)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Recoverable interrupted session banner
            if (recoverableDraft != null) {
                item {
                    GlassCard(
                        borderColor = AmberWarm.copy(alpha = 0.45f),
                        containerColor = AmberWarmContainer,
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberWarm)
                                Text(
                                    text = "Nalezen přerušený trénink",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = OnAmberWarmContainer,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${recoverableDraft.programTitle} • ${FitnessMath.formatDuration(recoverableDraft.elapsedSec)} • ${FitnessMath.formatDistanceKm(recoverableDraft.distanceMeters)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Button(
                                    onClick = onResumeDraft,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Navázat", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onSaveDraft,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Uložit", maxLines = 1)
                                }
                                TextButton(onClick = onDiscardDraft) {
                                    Text("Zahodit")
                                }
                            }
                        }
                    }
                }
            }

            // Hero greeting + Quick Free Run card
            item {
                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                        HeroQuickStartCard(
                            runnerName = runner?.name ?: if (strings.language == AppLanguage.CS) "Běžče" else "Runner",
                            treadmillProfile = treadmillProfile,
                            onStartFreeRun = onStartFreeRun,
                            onStartFreeRunWithMedia = onStartFreeRunWithMedia,
                            modifier = Modifier.weight(1.1f),
                        )
                        WeeklyGoalSummaryCard(
                            distanceKm = week.distanceKm,
                            runs = week.runCount,
                            minutes = weekMinutes,
                            calories = week.calories,
                            streak = streak,
                            onClick = onOpenStats,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HeroQuickStartCard(
                            runnerName = runner?.name ?: if (strings.language == AppLanguage.CS) "Běžče" else "Runner",
                            treadmillProfile = treadmillProfile,
                            onStartFreeRun = onStartFreeRun,
                            onStartFreeRunWithMedia = onStartFreeRunWithMedia,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        WeeklyGoalSummaryCard(
                            distanceKm = week.distanceKm,
                            runs = week.runCount,
                            minutes = weekMinutes,
                            calories = week.calories,
                            streak = streak,
                            onClick = onOpenStats,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Mode Selection Grid (Requested: choice of mode at the start -> shows matching programs)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (strings.language == AppLanguage.CS) "Vyberte tréninkový režim" else "Select training mode",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (strings.language == AppLanguage.CS) {
                            "Podle zvoleného režimu vám nabídneme programy se stupněm obtížnosti 1–5 pro ${treadmillProfile.nameCs}."
                        } else {
                            "Programs scaled to level 1–5 for ${treadmillProfile.nameEn}."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(2.dp))

                    val cols = if (isWide) 3 else 2
                    val rows = TrainingMode.entries.chunked(cols)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows.forEach { rowModes ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                rowModes.forEach { mode ->
                                    val count = programs.count { it.modeId == mode.id }
                                    ModeTileCard(
                                        mode = mode,
                                        programCount = count,
                                        isSelected = mode == selectedMode,
                                        onClick = { onSelectModeAndOpen(mode) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(cols - rowModes.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Pinned Favorites (Oblíbené programy a rychlý start)
            if (favorites.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = AmberWarm, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Oblíbené pro rychlý start",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(favorites, key = { it.id }) { fav ->
                                val prog = programs.firstOrNull { it.id == fav.programId } ?: return@items
                                val mode = TrainingMode.fromId(prog.modeId)
                                val preview = remember(prog.id, prog.segmentsJson, fav.level, runner?.weightKg, treadmillProfile) {
                                    BuiltInPrograms.buildPreview(
                                        baseSegments = JsonCodecs.decodeSegments(prog.segmentsJson),
                                        level = fav.level,
                                        weightKg = runner?.weightKg ?: 75.0,
                                        minSpeed = treadmillProfile.minSpeedKmh,
                                        maxSpeed = treadmillProfile.maxSpeedKmh,
                                        maxIncline = treadmillProfile.maxInclinePct,
                                    )
                                }
                                GlassCard(
                                    modifier = Modifier
                                        .width(240.dp)
                                        .testTag("favorite_card_${fav.id}"),
                                    onClick = { onStartFavorite(prog, fav.level) },
                                    borderColor = mode.accentColor.copy(alpha = 0.35f),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = mode.accentColor.copy(alpha = 0.14f),
                                            ) {
                                                Text(
                                                    text = "${mode.shortTitleCs} • St. ${fav.level}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = mode.accentColor,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                )
                                            }
                                            Icon(
                                                Icons.Rounded.PlayArrow,
                                                contentDescription = "Spustit",
                                                tint = mode.accentColor,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = prog.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "${FitnessMath.formatDuration(preview.totalDurationSec)} • ~${FitnessMath.formatDistanceKm(preview.estimatedDistanceMeters)} • ${preview.estimatedCalories} kcal",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Activity Snapshot
            if (workouts.isNotEmpty()) {
                item {
                    val last = workouts.first()
                    val mode = TrainingMode.fromId(last.modeId)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Poslední trénink",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = last.programTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${mode.titleCs} • Stupeň ${last.level} • ${FitnessMath.formatDateTime(last.startedAtMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Text(
                                            text = FitnessMath.formatDistanceKm(last.distanceMeters),
                                            style = TelemetryTextStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize, color = PrimaryBlue),
                                        )
                                        Text(
                                            text = FitnessMath.formatDuration(last.durationSec),
                                            style = TelemetryTextStyle.copy(
                                                fontSize = MaterialTheme.typography.titleSmall.fontSize,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            ),
                                        )
                                        Text(
                                            text = "${last.calories} kcal",
                                            style = TelemetryTextStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize, color = TertiaryCoral),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Family Weekly Overview Card (household local leaderboard)
            if (allRunners.size > 1) {
                item {
                    FamilyWeeklyOverviewCard(
                        runners = allRunners,
                        allWorkouts = allWorkouts,
                        activeRunnerId = runner?.id ?: 0L,
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun FamilyWeeklyOverviewCard(
    runners: List<RunnerProfileEntity>,
    allWorkouts: List<WorkoutEntity>,
    activeRunnerId: Long,
) {
    val strings = LocalAppStrings.current
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("family_weekly_overview_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Group, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(20.dp))
                Text(strings.familyOverviewTitle, style = MaterialTheme.typography.titleMedium)
            }
            val runnerStats = remember(runners, allWorkouts) {
                runners.map { r ->
                    val rWeek = FitnessMath.currentWeekStats(allWorkouts.filter { it.runnerId == r.id })
                    r to rWeek
                }
            }
            val maxDistKm = remember(runnerStats) {
                (runnerStats.maxOfOrNull { it.second.distanceKm } ?: 0.0).coerceAtLeast(1.0)
            }
            runnerStats.forEach { (r, rWeek) ->
                val frac = (rWeek.distanceKm / maxDistKm).toFloat().coerceIn(0f, 1f)
                val avatarCol = RunnerAvatarPalette.getOrElse(r.colorIndex) { PrimaryBlue }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(avatarCol),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = r.name.take(1).uppercase(),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (r.id == activeRunnerId) "${r.name} •" else r.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (r.id == activeRunnerId) FontWeight.Bold else FontWeight.Medium,
                            )
                            Text(
                                text = "${FitnessMath.formatDecimal1(rWeek.distanceKm)} km • ${rWeek.runCount} ${if (strings.language == AppLanguage.CS) "běhů" else "runs"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { frac },
                            color = avatarCol,
                            trackColor = avatarCol.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroQuickStartCard(
    runnerName: String,
    treadmillProfile: TreadmillProfile,
    onStartFreeRun: () -> Unit,
    onStartFreeRunWithMedia: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val specLine = if (treadmillProfile.supportsIncline) {
        "${if (strings.language == AppLanguage.CS) treadmillProfile.nameCs else treadmillProfile.nameEn} • ${FitnessMath.formatDecimal1(treadmillProfile.minSpeedKmh)}–${FitnessMath.formatDecimal1(treadmillProfile.maxSpeedKmh)} km/h • 0–${treadmillProfile.maxInclinePct.toInt()} %"
    } else {
        "${if (strings.language == AppLanguage.CS) treadmillProfile.nameCs else treadmillProfile.nameEn} • ${FitnessMath.formatDecimal1(treadmillProfile.minSpeedKmh)}–${FitnessMath.formatDecimal1(treadmillProfile.maxSpeedKmh)} km/h"
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        contentColor = Color.White,
        border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.45f)),
        modifier = modifier.background(
            brush = androidx.compose.ui.graphics.Brush.linearGradient(
                listOf(Color(0xFF153166), Color(0xFF1B1F3B), Color(0xFF3E1929))
            ),
            shape = RoundedCornerShape(24.dp),
        ),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = if (strings.language == AppLanguage.CS) "Ahoj, $runnerName" else "Hi, $runnerName",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = specLine,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = onStartFreeRun,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = PrimaryBlueDark,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("quick_free_run_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.startRunBtn, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("quick_free_run_media_button")
                        .clickable(onClick = onStartFreeRunWithMedia),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Rounded.SmartDisplay, contentDescription = strings.setupPlayerBtn, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text(strings.setupPlayerBtn, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyGoalSummaryCard(
    distanceKm: Double,
    runs: Int,
    minutes: Int,
    calories: Int,
    streak: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    GlassCard(
        modifier = modifier.testTag("weekly_goal_card"),
        onClick = onClick,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (strings.language == AppLanguage.CS) "Tento týden" else "This week",
                    style = MaterialTheme.typography.titleMedium,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (streak > 0) AmberWarmContainer else MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = if (streak > 0) OnAmberWarmContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (streak > 0) TertiaryCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (streak > 0) {
                                if (strings.language == AppLanguage.CS) "$streak týd. v řadě" else "${streak}w streak"
                            } else {
                                if (strings.language == AppLanguage.CS) "Začni sérii" else "Start streak"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (streak > 0) OnAmberWarmContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WeekStatMini(strings.distanceLabel, FitnessMath.formatDecimal1(distanceKm), "km", PrimaryBlue, Modifier.weight(1f))
                WeekStatMini(if (strings.language == AppLanguage.CS) "Běhy" else "Runs", "$runs", "", SecondaryEmerald, Modifier.weight(1f))
                WeekStatMini(strings.timeLabel, "$minutes", "min", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                WeekStatMini(strings.caloriesLabel, "$calories", "kcal", TertiaryCoral, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WeekStatMini(label: String, value: String, unit: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = TelemetryTextStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize, color = color),
            maxLines = 1,
        )
        if (unit.isNotEmpty()) {
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ModeTileCard(
    mode: TrainingMode,
    programCount: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier.testTag("mode_tile_${mode.id}"),
        onClick = onClick,
        borderColor = if (isSelected) mode.accentColor.copy(alpha = 0.75f) else MaterialTheme.colorScheme.outlineVariant,
        containerColor = if (isSelected) mode.accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(mode.accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = modeIcon(mode),
                        contentDescription = mode.titleCs,
                        tint = mode.accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = mode.accentColor.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = mode.titleCs,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (programCount > 0) "$programCount programů" else "Vytvořit vlastní",
                style = MaterialTheme.typography.labelSmall,
                color = mode.accentColor,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = mode.descriptionCs,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
