package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FitnessMath
import com.example.data.local.JsonCodecs
import com.example.data.local.WorkoutEntity
import com.example.data.model.ComparisonMetric
import com.example.ui.components.ChartLegendDot
import com.example.ui.components.ComparisonOverlayChart
import com.example.ui.components.GlassCard
import com.example.ui.components.RunnerWatermarkBackground
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SecondaryEmerald
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TertiaryCoral
import kotlin.math.roundToInt

@Composable
fun CompareScreen(
    workouts: List<WorkoutEntity>,
    idA: Long?,
    idB: Long?,
    onSelectA: (Long) -> Unit,
    onSelectB: (Long) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)

    val workoutA = workouts.firstOrNull { it.id == idA } ?: workouts.getOrNull(0)
    val workoutB = workouts.firstOrNull { it.id == idB } ?: workouts.getOrNull(1)
    var metric by remember { mutableStateOf(ComparisonMetric.SPEED) }

    fun extractSeries(w: WorkoutEntity?, m: ComparisonMetric): List<Float> {
        if (w == null) return emptyList()
        val samples = JsonCodecs.decodeSamples(w.samplesJson)
        if (samples.isEmpty()) return listOf(w.avgSpeedKmh.toFloat(), w.avgSpeedKmh.toFloat())
        val raw = samples.map { s ->
            when (m) {
                ComparisonMetric.SPEED -> s.speedKmh.toFloat()
                ComparisonMetric.PACE -> if (s.speedKmh > 0.5) (3600.0 / s.speedKmh).toFloat() else 600f
                ComparisonMetric.INCLINE -> s.inclinePct.toFloat()
            }
        }
        // Resample to 32 points for crisp overlay
        val target = 32
        return (0 until target).map { idx ->
            val pos = (idx.toFloat() / (target - 1)) * (raw.size - 1)
            raw[pos.roundToInt().coerceIn(0, raw.lastIndex)]
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Zpět")
                    }
                    Text("Srovnání tréninků (A vs. B)", style = MaterialTheme.typography.titleLarge)
                }
            }
        },
    ) { innerPadding ->
        RunnerWatermarkBackground(modifier = Modifier.padding(innerPadding)) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Pickers A & B
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChartLegendDot(PrimaryBlue, "Trénink A (modrá)")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(workouts, key = { "a_${it.id}" }) { w ->
                                        FilterChip(
                                            selected = w.id == workoutA?.id,
                                            onClick = { onSelectA(w.id) },
                                            label = {
                                                Text(
                                                    "${FitnessMath.formatShortDate(w.startedAtMillis)} • ${w.programTitle}",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                        )
                                    }
                                }
                                ChartLegendDot(TertiaryCoral, "Trénink B (korálová)")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(workouts, key = { "b_${it.id}" }) { w ->
                                        FilterChip(
                                            selected = w.id == workoutB?.id,
                                            onClick = { onSelectB(w.id) },
                                            label = {
                                                Text(
                                                    "${FitnessMath.formatShortDate(w.startedAtMillis)} • ${w.programTitle}",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Overlay Chart
                    if (workoutA != null && workoutB != null) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ComparisonMetric.entries.forEach { m ->
                                            FilterChip(
                                                selected = metric == m,
                                                onClick = { metric = m },
                                                label = { Text(m.labelCs) },
                                            )
                                        }
                                    }
                                    ComparisonOverlayChart(
                                        seriesA = extractSeries(workoutA, metric),
                                        seriesB = extractSeries(workoutB, metric),
                                        invertForPace = metric == ComparisonMetric.PACE,
                                    )
                                    Text(
                                        "Průběh normalizovaný od 0 % do 100 % délky tréninku.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        // Delta Table
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Přímé porovnání hodnot", style = MaterialTheme.typography.titleMedium)
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Text("Parametr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.2f))
                                        Text("A", style = MaterialTheme.typography.labelSmall, color = PrimaryBlue, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f))
                                        Text("B", style = MaterialTheme.typography.labelSmall, color = TertiaryCoral, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f))
                                        Text("Rozdíl", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.9f))
                                    }
                                    HorizontalDivider()
                                    DeltaRow(
                                        label = "Vzdálenost",
                                        a = FitnessMath.formatDistanceKm(workoutA.distanceMeters),
                                        b = FitnessMath.formatDistanceKm(workoutB.distanceMeters),
                                        delta = (workoutA.distanceMeters - workoutB.distanceMeters) / 1000.0,
                                        unit = "km",
                                    )
                                    DeltaRow(
                                        label = "Čas",
                                        a = FitnessMath.formatDuration(workoutA.durationSec),
                                        b = FitnessMath.formatDuration(workoutB.durationSec),
                                        delta = (workoutA.durationSec - workoutB.durationSec) / 60.0,
                                        unit = "m",
                                    )
                                    DeltaRow(
                                        label = "Prům. rychlost",
                                        a = "${FitnessMath.formatDecimal1(workoutA.avgSpeedKmh)}",
                                        b = "${FitnessMath.formatDecimal1(workoutB.avgSpeedKmh)}",
                                        delta = workoutA.avgSpeedKmh - workoutB.avgSpeedKmh,
                                        unit = "km/h",
                                    )
                                    DeltaRow(
                                        label = "Převýšení",
                                        a = "${workoutA.elevationGainMeters.roundToInt()} m",
                                        b = "${workoutB.elevationGainMeters.roundToInt()} m",
                                        delta = workoutA.elevationGainMeters - workoutB.elevationGainMeters,
                                        unit = "m",
                                    )
                                    DeltaRow(
                                        label = "Kalorie",
                                        a = "${workoutA.calories}",
                                        b = "${workoutB.calories}",
                                        delta = (workoutA.calories - workoutB.calories).toDouble(),
                                        unit = "kcal",
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun DeltaRow(
    label: String,
    a: String,
    b: String,
    delta: Double,
    unit: String,
) {
    val positive = delta >= 0
    val deltaText = (if (positive) "+" else "") + FitnessMath.formatDecimal1(delta) + " " + unit
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.2f))
        Text(a, style = TelemetryTextStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize, color = PrimaryBlue), modifier = Modifier.weight(0.9f))
        Text(b, style = TelemetryTextStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize, color = TertiaryCoral), modifier = Modifier.weight(0.9f))
        Text(
            deltaText,
            style = TelemetryTextStyle.copy(
                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                color = if (positive) SecondaryEmerald else TertiaryCoral,
            ),
            modifier = Modifier.weight(0.9f),
        )
    }
}
