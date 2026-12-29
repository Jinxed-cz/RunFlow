package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.FitnessMath
import com.example.data.local.RunnerProfileEntity
import com.example.data.local.WeightEntryEntity
import com.example.data.local.WorkoutEntity
import com.example.data.model.TrendPeriod
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.MetricPill
import com.example.ui.components.TrendBarChart
import com.example.ui.components.WeightTrendLineChart
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.AmberWarmContainer
import com.example.ui.theme.OnAmberWarmContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SecondaryEmerald
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TertiaryCoral
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    runner: RunnerProfileEntity?,
    workouts: List<WorkoutEntity>,
    weightEntries: List<WeightEntryEntity>,
    onLogWeight: (Double, String) -> Unit,
    onDeleteWeight: (Long) -> Unit,
    onStartFirstRun: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    var period by remember { mutableStateOf(TrendPeriod.WEEK) }
    var showWeightDialog by remember { mutableStateOf(false) }

    val buckets = remember(workouts, period) { FitnessMath.buildTrendBuckets(workouts, period) }
    val prs = remember(workouts) { FitnessMath.computePersonalRecords(workouts) }
    val streak = remember(workouts) { FitnessMath.computeWeeklyStreak(workouts) }
    val week = remember(workouts) { FitnessMath.currentWeekStats(workouts) }

    if (showWeightDialog) {
        var wVal by remember { mutableDoubleStateOf(runner?.weightKg ?: 75.0) }
        var wNote by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showWeightDialog = false },
            title = { Text(strings.logWeight) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${FitnessMath.formatDecimal1(wVal)} kg",
                        style = TelemetryTextStyle.copy(fontSize = MaterialTheme.typography.headlineMedium.fontSize, color = SecondaryEmerald),
                    )
                    Slider(
                        value = wVal.toFloat().coerceIn(35f, 180f),
                        onValueChange = { wVal = ((it * 2f).roundToInt() / 2.0) },
                        valueRange = 35f..180f,
                    )
                    OutlinedTextField(
                        value = wNote,
                        onValueChange = { wNote = it },
                        label = { Text(if (strings.language == AppLanguage.CS) "Poznámka (volitelné)" else "Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onLogWeight(wVal, wNote.trim())
                        showWeightDialog = false
                    },
                    modifier = Modifier.testTag("confirm_log_weight_btn"),
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showWeightDialog = false }) { Text(strings.cancel) }
            },
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val isWide = maxWidth >= 720.dp

        LazyColumn(
            modifier = Modifier
                .widthIn(max = if (isWide) 1140.dp else 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Weight Tracking Card (always visible even before first run)
            item {
                WeightTrackingCard(
                    runnerWeightKg = runner?.weightKg ?: 75.0,
                    entries = weightEntries,
                    totalDistanceKm = prs.totalDistanceMeters / 1000.0,
                    totalCalories = prs.totalCalories,
                    onLogClick = { showWeightDialog = true },
                    onDeleteEntry = onDeleteWeight,
                )
            }

            if (workouts.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Statistiky čekají na první běh",
                        subtitle = "Jakmile dokončíte nebo ručně zapíšete první trénink, zobrazí se zde grafy rychlosti a kalorií, rekordy i milníky.",
                        actionLabel = "Zahájit trénink",
                        onAction = onStartFirstRun,
                        icon = Icons.Rounded.EmojiEvents,
                    )
                }
                return@LazyColumn
            }

            // Period Switcher
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Trendy výkonnosti", style = MaterialTheme.typography.headlineMedium)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = AmberWarmContainer,
                            contentColor = OnAmberWarmContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = TertiaryCoral, modifier = Modifier.size(16.dp))
                                Text(
                                    "$streak týd. série",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnAmberWarmContainer,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TrendPeriod.entries) { p ->
                            FilterChip(
                                selected = period == p,
                                onClick = { period = p },
                                label = { Text(p.labelCs) },
                                modifier = Modifier.testTag("trend_period_${p.name}"),
                            )
                        }
                    }
                }
            }

            // Overall KPI Strip
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricPill("Tento týden", FitnessMath.formatDecimal1(week.distanceKm), "km", PrimaryBlue, Modifier.weight(1f))
                    MetricPill("Celkem km", FitnessMath.formatDecimal1(prs.totalDistanceMeters / 1000.0), "km", SecondaryEmerald, Modifier.weight(1f))
                    MetricPill("Celkem kcal", "${prs.totalCalories}", "kcal", TertiaryCoral, Modifier.weight(1f))
                }
            }

            // Trend Charts (adaptive 2-col on wide screens)
            item {
                if (isWide) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TrendCard("Vzdálenost", "km", PrimaryBlue, buckets, { it.distanceKm }, Modifier.weight(1f))
                            TrendCard("Spálené kalorie", "kcal", TertiaryCoral, buckets, { it.calories.toDouble() }, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TrendCard("Průměrná rychlost", "km/h", SecondaryEmerald, buckets, { it.avgSpeedKmh }, Modifier.weight(1f))
                            TrendCard("Nastoupané převýšení", "m", AmberWarm, buckets, { it.elevationMeters }, Modifier.weight(1f))
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TrendCard("Vzdálenost", "km", PrimaryBlue, buckets, { it.distanceKm })
                        TrendCard("Spálené kalorie", "kcal", TertiaryCoral, buckets, { it.calories.toDouble() })
                        TrendCard("Průměrná rychlost", "km/h", SecondaryEmerald, buckets, { it.avgSpeedKmh })
                        TrendCard("Nastoupané převýšení", "m", AmberWarm, buckets, { it.elevationMeters })
                    }
                }
            }

            // Personal Records (PR) (#10)
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = AmberWarm)
                            Text("Osobní rekordy (PR)", style = MaterialTheme.typography.titleLarge)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricPill("Nejrychlejší 1 km", prs.fastest1kSec?.let { FitnessMath.formatDuration(it) } ?: "—", modifier = Modifier.weight(1f))
                            MetricPill("Nejrychlejší 5 km", prs.fastest5kSec?.let { FitnessMath.formatDuration(it) } ?: "—", modifier = Modifier.weight(1f))
                            MetricPill("Nejrychlejší 10 km", prs.fastest10kSec?.let { FitnessMath.formatDuration(it) } ?: "—", modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricPill("Nejdelší běh", FitnessMath.formatDecimal1(prs.longestRunMeters / 1000.0), "km", PrimaryBlue, Modifier.weight(1f))
                            MetricPill("Max převýšení", "${prs.maxElevationMeters.roundToInt()}", "m", AmberWarm, Modifier.weight(1f))
                            MetricPill("Max rychlost", FitnessMath.formatDecimal1(prs.maxSpeedKmh), "km/h", TertiaryCoral, Modifier.weight(1f))
                        }
                    }
                }
            }

            // Milestones (#10)
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Milníky vzdálenosti", style = MaterialTheme.typography.titleLarge)
                        prs.milestones.forEach { badge ->
                            val frac = (badge.currentKm / badge.targetKm.toDouble()).toFloat().coerceIn(0f, 1f)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (badge.achieved) SecondaryEmerald.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (badge.achieved) Icons.Rounded.CheckCircle else Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = if (badge.achieved) SecondaryEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(badge.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${FitnessMath.formatDecimal1(badge.currentKm.coerceAtMost(badge.targetKm.toDouble()))} / ${badge.targetKm} km",
                                            style = TelemetryTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                            color = if (badge.achieved) SecondaryEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { frac },
                                        color = if (badge.achieved) SecondaryEmerald else PrimaryBlue,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainer,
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

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun TrendCard(
    title: String,
    unit: String,
    color: androidx.compose.ui.graphics.Color,
    buckets: List<com.example.data.model.TrendBucket>,
    selector: (com.example.data.model.TrendBucket) -> Double,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(10.dp))
            TrendBarChart(
                buckets = buckets,
                valueSelector = selector,
                barColor = color,
                unitLabel = unit,
            )
        }
    }
}

@Composable
private fun WeightTrackingCard(
    runnerWeightKg: Double,
    entries: List<WeightEntryEntity>,
    totalDistanceKm: Double,
    totalCalories: Int,
    onLogClick: () -> Unit,
    onDeleteEntry: (Long) -> Unit,
) {
    val strings = LocalAppStrings.current
    val sorted = entries.sortedBy { it.recordedAtMillis }
    val firstW = sorted.firstOrNull()?.weightKg ?: runnerWeightKg
    val latestW = sorted.lastOrNull()?.weightKg ?: runnerWeightKg
    val delta = latestW - firstW
    val deltaText = when {
        abs(delta) < 0.05 -> "0,0 kg"
        delta < 0 -> "−${FitnessMath.formatDecimal1(abs(delta))} kg"
        else -> "+${FitnessMath.formatDecimal1(delta)} kg"
    }

    GlassCard(modifier = Modifier.fillMaxWidth().testTag("weight_tracking_card")) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.MonitorWeight, contentDescription = null, tint = SecondaryEmerald)
                    Text(strings.weightTrackerTitle, style = MaterialTheme.typography.titleLarge)
                }
                TextButton(
                    onClick = onLogClick,
                    modifier = Modifier.testTag("log_weight_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(strings.logWeight)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricPill(
                    label = if (strings.language == AppLanguage.CS) "Aktuální" else "Current",
                    value = FitnessMath.formatDecimal1(latestW),
                    unit = "kg",
                    accent = SecondaryEmerald,
                    modifier = Modifier.weight(1f),
                )
                MetricPill(
                    label = if (strings.language == AppLanguage.CS) "Změna" else "Change",
                    value = deltaText,
                    accent = if (delta <= 0.0) PrimaryBlue else TertiaryCoral,
                    modifier = Modifier.weight(1f),
                )
                MetricPill(
                    label = if (strings.language == AppLanguage.CS) "Záznamů" else "Entries",
                    value = "${entries.size}",
                    modifier = Modifier.weight(1f),
                )
            }

            if (sorted.size >= 2) {
                WeightTrendLineChart(entries = sorted)
                if (delta < -0.2 && totalDistanceKm > 0.5) {
                    val kgLost = abs(delta)
                    val kmPerKg = totalDistanceKm / kgLost
                    val kcalPerKg = totalCalories / kgLost
                    Text(
                        text = if (strings.language == AppLanguage.CS) {
                            "Efektivita: ~${FitnessMath.formatDecimal1(kmPerKg)} km a ${kcalPerKg.roundToInt()} kcal na −1 kg"
                        } else {
                            "Efficiency: ~${FitnessMath.formatDecimal1(kmPerKg)} km and ${kcalPerKg.roundToInt()} kcal per −1 kg"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryEmerald,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                Text(
                    text = if (strings.language == AppLanguage.CS) {
                        "Zapište alespoň 2 vážení pro vykreslení grafu vývoje váhy."
                    } else {
                        "Log at least 2 weigh-ins to draw the trend chart."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (entries.isNotEmpty()) {
                HorizontalDivider()
                entries.sortedByDescending { it.recordedAtMillis }.take(3).forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${FitnessMath.formatDecimal1(entry.weightKg)} kg" + if (entry.note.isNotBlank()) " • ${entry.note}" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = FitnessMath.formatDateTime(entry.recordedAtMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (entries.size > 1) {
                            IconButton(onClick = { onDeleteEntry(entry.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = strings.delete, tint = ErrorRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

