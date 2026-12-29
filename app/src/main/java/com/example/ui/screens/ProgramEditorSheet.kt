package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.FitnessMath
import com.example.data.local.JsonCodecs
import com.example.data.local.TrainingProgramEntity
import com.example.data.model.ProgramSegment
import com.example.data.model.SegmentType
import com.example.data.model.TrainingMode
import com.example.data.model.TreadmillSpec
import com.example.ui.components.GlassCard
import com.example.ui.components.ProgramProfileChart
import com.example.ui.components.RunnerWatermarkBackground
import kotlin.math.roundToInt

@Composable
fun ProgramEditorScreen(
    existing: TrainingProgramEntity?,
    onSave: (Long, String, TrainingMode, String, Int, List<ProgramSegment>) -> Unit,
    onCancel: () -> Unit,
) {
    BackHandler(onBack = onCancel)

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var mode by remember(existing) {
        mutableStateOf(existing?.let { TrainingMode.fromId(it.modeId) } ?: TrainingMode.CUSTOM)
    }
    var defaultLevel by remember(existing) { mutableIntStateOf(existing?.defaultLevel ?: 2) }
    val segments = remember(existing) {
        val initial = existing?.let { JsonCodecs.decodeSegments(it.segmentsJson) }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(
                ProgramSegment(SegmentType.WARMUP, 180, 5.5, 0.5),
                ProgramSegment(SegmentType.SPRINT, 60, 12.0, 1.0),
                ProgramSegment(SegmentType.RECOVERY, 90, 6.5, 0.5),
                ProgramSegment(SegmentType.HILL, 120, 7.5, 5.0),
                ProgramSegment(SegmentType.COOLDOWN, 180, 4.5, 0.0),
            )
        mutableStateListOf<ProgramSegment>().apply { addAll(initial) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = 0.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Zpět")
                    }
                    Text(
                        text = if (existing == null) "Nový vlastní program" else "Upravit program",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (segments.isNotEmpty()) {
                                onSave(existing?.id ?: 0L, title, mode, description, defaultLevel, segments.toList())
                            }
                        },
                        enabled = segments.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("save_program_button"),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Uložit")
                    }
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
                        .widthIn(max = 760.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    label = { Text("Název programu") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("program_title_input"),
                                )
                                OutlinedTextField(
                                    value = description,
                                    onValueChange = { description = it },
                                    label = { Text("Krátký popis") },
                                    maxLines = 2,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text("Režim", style = MaterialTheme.typography.titleSmall)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(TrainingMode.entries) { m ->
                                        FilterChip(
                                            selected = mode == m,
                                            onClick = { mode = m },
                                            label = { Text(m.shortTitleCs) },
                                        )
                                    }
                                }
                                Text(
                                    "Výchozí stupeň: $defaultLevel",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TreadmillSpec.LEVEL_RANGE.forEach { lvl ->
                                        FilterChip(
                                            selected = defaultLevel == lvl,
                                            onClick = { defaultLevel = lvl },
                                            label = { Text("$lvl") },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                val total = segments.sumOf { it.durationSec }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Náhled profilu", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${segments.size} bloků • ${FitnessMath.formatDuration(total)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                ProgramProfileChart(segments = segments)
                            }
                        }
                    }

                    itemsIndexed(segments) { idx, seg ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        "${idx + 1}. ${seg.type.labelCs}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Row {
                                        IconButton(
                                            onClick = {
                                                if (idx > 0) {
                                                    val tmp = segments[idx - 1]
                                                    segments[idx - 1] = seg
                                                    segments[idx] = tmp
                                                }
                                            },
                                            enabled = idx > 0,
                                        ) {
                                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Posunout nahoru")
                                        }
                                        IconButton(
                                            onClick = {
                                                if (idx < segments.lastIndex) {
                                                    val tmp = segments[idx + 1]
                                                    segments[idx + 1] = seg
                                                    segments[idx] = tmp
                                                }
                                            },
                                            enabled = idx < segments.lastIndex,
                                        ) {
                                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Posunout dolů")
                                        }
                                        IconButton(
                                            onClick = { if (segments.size > 1) segments.removeAt(idx) },
                                            enabled = segments.size > 1,
                                        ) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Smazat blok", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(SegmentType.entries) { type ->
                                        FilterChip(
                                            selected = seg.type == type,
                                            onClick = { segments[idx] = seg.copy(type = type) },
                                            label = { Text(type.labelCs) },
                                        )
                                    }
                                }

                                Text(
                                    "Délka: ${FitnessMath.formatDuration(seg.durationSec)}",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                Slider(
                                    value = seg.durationSec.toFloat(),
                                    onValueChange = {
                                        val snapped = ((it / 15f).roundToInt() * 15).coerceIn(15, 900)
                                        segments[idx] = seg.copy(durationSec = snapped)
                                    },
                                    valueRange = 15f..900f,
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Rychlost: ${FitnessMath.formatDecimal1(seg.speedKmh)} km/h",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                        Slider(
                                            value = seg.speedKmh.toFloat(),
                                            onValueChange = {
                                                val v = ((it * 2f).roundToInt() / 2.0).coerceIn(TreadmillSpec.MIN_SPEED_KMH, TreadmillSpec.MAX_SPEED_KMH)
                                                segments[idx] = seg.copy(speedKmh = v)
                                            },
                                            valueRange = TreadmillSpec.MIN_SPEED_KMH.toFloat()..TreadmillSpec.MAX_SPEED_KMH.toFloat(),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Sklon: ${FitnessMath.formatDecimal1(seg.inclinePct)} %",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                        Slider(
                                            value = seg.inclinePct.toFloat(),
                                            onValueChange = {
                                                val v = ((it * 2f).roundToInt() / 2.0).coerceIn(TreadmillSpec.MIN_INCLINE_PCT, TreadmillSpec.MAX_INCLINE_PCT)
                                                segments[idx] = seg.copy(inclinePct = v)
                                            },
                                            valueRange = TreadmillSpec.MIN_INCLINE_PCT.toFloat()..TreadmillSpec.MAX_INCLINE_PCT.toFloat(),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        OutlinedButton(
                            onClick = {
                                segments.add(ProgramSegment(SegmentType.RUN, 120, 8.5, 1.0))
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Přidat intervalový blok")
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}
