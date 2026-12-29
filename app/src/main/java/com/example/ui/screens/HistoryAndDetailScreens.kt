package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FitnessMath
import com.example.data.local.JsonCodecs
import com.example.data.local.WorkoutEntity
import com.example.data.model.TrainingMode
import com.example.export.ExportFormat
import com.example.export.WorkoutExporter
import com.example.ui.components.ChartLegendDot
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.MetricPill
import com.example.ui.components.MultiAxisWorkoutChart
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SecondaryEmerald
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TertiaryCoral
import com.example.ui.theme.TertiaryCoralContainer
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(
    workouts: List<WorkoutEntity>,
    selectedWorkoutId: Long?,
    onSelectWorkout: (Long?) -> Unit,
    onOpenCompare: (Long?, Long?) -> Unit,
    onOpenManualLog: () -> Unit,
    onUpdateWorkoutMeta: (WorkoutEntity, Int?, String) -> Unit,
    onDeleteWorkout: (Long) -> Unit,
    onStartFirstRun: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var filterMode by remember { mutableStateOf<TrainingMode?>(null) }
    val filtered = remember(workouts, filterMode) {
        if (filterMode == null) workouts else workouts.filter { it.modeId == filterMode?.id }
    }
    val selectedWorkout = workouts.firstOrNull { it.id == selectedWorkoutId }

    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val isSplitPane = maxWidth >= 820.dp

        if (!isSplitPane && selectedWorkout != null) {
            BackHandler { onSelectWorkout(null) }
            WorkoutDetailPane(
                workout = selectedWorkout,
                allWorkouts = workouts,
                showBackButton = true,
                onBack = { onSelectWorkout(null) },
                onCompare = { onOpenCompare(selectedWorkout.id, null) },
                onUpdateMeta = onUpdateWorkoutMeta,
                onDelete = { onDeleteWorkout(selectedWorkout.id) },
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
            )
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = if (isSplitPane) 1220.dp else 720.dp)
                    .fillMaxSize(),
            ) {
                // Top quick actions row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenManualLog,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_log_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Zapsat běh", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onOpenCompare(null, null) },
                        enabled = workouts.size >= 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_compare_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Srovnat", maxLines = 1)
                    }
                    if (workouts.isNotEmpty()) {
                        IconButton(
                            onClick = { WorkoutExporter.shareHistoryCsv(context, workouts) },
                            modifier = Modifier.testTag("export_all_csv_btn"),
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = "Export CSV", tint = PrimaryBlue)
                        }
                    }
                }

                // Mode filter chips
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        FilterChip(
                            selected = filterMode == null,
                            onClick = { filterMode = null },
                            label = { Text("Vše (${workouts.size})") },
                        )
                    }
                    items(TrainingMode.entries) { m ->
                        val c = workouts.count { it.modeId == m.id }
                        if (c > 0) {
                            FilterChip(
                                selected = filterMode == m,
                                onClick = { filterMode = if (filterMode == m) null else m },
                                label = { Text("${m.shortTitleCs} ($c)") },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            title = "Zatím žádná historie běhů",
                            subtitle = "Spusťte první trénink na pásu (nebo zapište běh ručně). Každý výkon si pak prohlédnete v grafech, srovnáte s ostatními a vyexportujete do Stravy.",
                            actionLabel = "Spustit první běh",
                            onAction = onStartFirstRun,
                        )
                    }
                } else if (isSplitPane) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        LazyColumn(
                            modifier = Modifier.weight(0.42f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            items(filtered, key = { it.id }) { w ->
                                WorkoutListCard(
                                    workout = w,
                                    isSelected = w.id == (selectedWorkout?.id ?: filtered.firstOrNull()?.id),
                                    onClick = { onSelectWorkout(w.id) },
                                )
                            }
                        }
                        val paneWorkout = selectedWorkout ?: filtered.first()
                        WorkoutDetailPane(
                            workout = paneWorkout,
                            allWorkouts = workouts,
                            showBackButton = false,
                            onBack = {},
                            onCompare = { onOpenCompare(paneWorkout.id, null) },
                            onUpdateMeta = onUpdateWorkoutMeta,
                            onDelete = { onDeleteWorkout(paneWorkout.id) },
                            modifier = Modifier.weight(0.58f),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(filtered, key = { it.id }) { w ->
                            WorkoutListCard(
                                workout = w,
                                isSelected = false,
                                onClick = { onSelectWorkout(w.id) },
                            )
                        }
                        item { Spacer(modifier = Modifier.height(24.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutListCard(
    workout: WorkoutEntity,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val mode = TrainingMode.fromId(workout.modeId)
    GlassCard(
        onClick = onClick,
        borderColor = if (isSelected) mode.accentColor else MaterialTheme.colorScheme.outlineVariant,
        containerColor = if (isSelected) mode.accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workout_card_${workout.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = workout.programTitle,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = mode.accentColor.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = "${mode.shortTitleCs} • St. ${workout.level}",
                        style = MaterialTheme.typography.labelSmall,
                        color = mode.accentColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Text(
                text = FitnessMath.formatDateTime(workout.startedAtMillis) + if (workout.isSimulated) " • Test" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    FitnessMath.formatDistanceKm(workout.distanceMeters),
                    style = TelemetryTextStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize, color = PrimaryBlue),
                )
                Text(
                    FitnessMath.formatDuration(workout.durationSec),
                    style = TelemetryTextStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize),
                )
                Text(
                    "${FitnessMath.formatDecimal1(workout.avgSpeedKmh)} km/h",
                    style = TelemetryTextStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize, color = SecondaryEmerald),
                )
                Text(
                    "${workout.calories} kcal",
                    style = TelemetryTextStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize, color = TertiaryCoral),
                )
            }
        }
    }
}

@Composable
fun WorkoutDetailPane(
    workout: WorkoutEntity,
    allWorkouts: List<WorkoutEntity>,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onCompare: () -> Unit,
    onUpdateMeta: (WorkoutEntity, Int?, String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mode = TrainingMode.fromId(workout.modeId)
    val samples = remember(workout.samplesJson) { JsonCodecs.decodeSamples(workout.samplesJson) }
    val splits = remember(samples) { FitnessMath.buildKmSplits(samples) }
    val insight = remember(workout, allWorkouts) { FitnessMath.buildPostRunInsight(workout, allWorkouts) }

    var showSpeed by remember { mutableStateOf(true) }
    var showIncline by remember { mutableStateOf(true) }
    var showPace by remember { mutableStateOf(false) }

    var rpe by remember(workout.id) { mutableIntStateOf(workout.rpe ?: 6) }
    var note by remember(workout.id) { mutableStateOf(workout.note) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Smazat trénink?") },
            text = { Text("Záznam „${workout.programTitle}“ bude trvale odstraněn z telefonu.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                ) { Text("Smazat") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Zrušit") }
            },
        )
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = if (showBackButton) 16.dp else 0.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (showBackButton) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Zpět")
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(workout.programTitle, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${mode.titleCs} • Stupeň ${workout.level} • ${FitnessMath.formatDateTime(workout.startedAtMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Smazat", tint = ErrorRed)
                }
            }
        }

        // Core Telemetry Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricPill("Vzdálenost", FitnessMath.formatDecimal1(workout.distanceMeters / 1000.0), "km", PrimaryBlue, Modifier.weight(1f))
                    MetricPill("Čas", FitnessMath.formatDuration(workout.durationSec), modifier = Modifier.weight(1f))
                    MetricPill("Kalorie", "${workout.calories}", "kcal", TertiaryCoral, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricPill("Prům. / max", "${FitnessMath.formatDecimal1(workout.avgSpeedKmh)}/${FitnessMath.formatDecimal1(workout.maxSpeedKmh)}", "km/h", modifier = Modifier.weight(1f))
                    MetricPill("GAP tempo", FitnessMath.formatPace(workout.gapPaceSecPerKm), "/km", SecondaryEmerald, Modifier.weight(1f))
                    MetricPill("Převýšení", "${workout.elevationGainMeters.roundToInt()}", "m", AmberWarm, Modifier.weight(1f))
                }
            }
        }

        // Strava Export + Compare Actions
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Export do Stravy a srovnání", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { WorkoutExporter.shareWorkout(context, workout, ExportFormat.TCX) },
                            colors = ButtonDefaults.buttonColors(containerColor = TertiaryCoral),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_strava_tcx_btn"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Strava TCX", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { WorkoutExporter.shareWorkout(context, workout, ExportFormat.GPX) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) { Text("GPX", maxLines = 1) }
                        OutlinedButton(
                            onClick = { WorkoutExporter.shareWorkout(context, workout, ExportFormat.CSV) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) { Text("CSV", maxLines = 1) }
                    }
                    OutlinedButton(
                        onClick = onCompare,
                        enabled = allWorkouts.size >= 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Porovnat s jiným tréninkem (A vs. B)")
                    }
                }
            }
        }

        // Smart Post-Run Coaching Summary (#8)
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = PrimaryBlue.copy(alpha = 0.35f),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(20.dp))
                            Text("Chytré shrnutí po běhu", style = MaterialTheme.typography.titleMedium)
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = PrimaryBlue.copy(alpha = 0.12f),
                        ) {
                            Text(
                                text = "Zátěž ${insight.loadScore}/100",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryBlue,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Text(insight.headline, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(insight.pacingSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(insight.elevationNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider()
                    Text(
                        "Doporučená regenerace: ~${insight.recoveryHours} hod • Další tip: ${insight.recommendedNextMode.titleCs}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SecondaryEmerald,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(insight.recommendedTip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Interactive Multi-Axis Chart (#9)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Víceosý průběh tréninku", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = showSpeed, onClick = { showSpeed = !showSpeed }, label = { Text("Rychlost") })
                        FilterChip(selected = showIncline, onClick = { showIncline = !showIncline }, label = { Text("Sklon") })
                        FilterChip(selected = showPace, onClick = { showPace = !showPace }, label = { Text("Tempo") })
                    }
                    MultiAxisWorkoutChart(
                        samples = samples,
                        showSpeed = showSpeed,
                        showIncline = showIncline,
                        showPace = showPace,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (showSpeed) ChartLegendDot(PrimaryBlue, "Rychlost")
                        if (showIncline) ChartLegendDot(AmberWarm, "Sklon")
                        if (showPace) ChartLegendDot(SecondaryEmerald, "Tempo")
                    }
                }
            }
        }

        // Splits table per 1 km (#9)
        if (splits.isNotEmpty()) {
            item {
                val bestPace = splits.filter { it.distanceMeters >= 800 }.minOfOrNull { it.paceSecPerKm }
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Mezičasy po kilometrech (Splits)", style = MaterialTheme.typography.titleMedium)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("KM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.7f))
                            Text("Tempo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text("GAP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text("Sklon", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.9f))
                            Text("↑ m", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.8f))
                        }
                        HorizontalDivider()
                        splits.forEach { sp ->
                            val isFastest = bestPace != null && sp.paceSecPerKm == bestPace && sp.distanceMeters >= 800
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isFastest) SecondaryEmerald.copy(alpha = 0.12f) else Color.Transparent,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (sp.distanceMeters >= 950) "${sp.kmIndex}." else "${FitnessMath.formatDecimal1(sp.distanceMeters / 1000.0)}",
                                        style = TelemetryTextStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                                        modifier = Modifier.weight(0.7f),
                                    )
                                    Text(
                                        text = "${FitnessMath.formatPace(sp.paceSecPerKm)}",
                                        style = TelemetryTextStyle.copy(
                                            fontSize = MaterialTheme.typography.labelMedium.fontSize,
                                            color = if (isFastest) SecondaryEmerald else MaterialTheme.colorScheme.onSurface,
                                        ),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = FitnessMath.formatPace(sp.gapSecPerKm),
                                        style = TelemetryTextStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize, color = PrimaryBlue),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${FitnessMath.formatDecimal1(sp.avgInclinePct)} %",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.weight(0.9f),
                                    )
                                    Text(
                                        text = "${sp.elevationGainMeters.roundToInt()} m",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.weight(0.8f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Feeling RPE & Note editor
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pocit z běhu (RPE: $rpe / 10)", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = rpe.toFloat(),
                        onValueChange = { rpe = it.roundToInt() },
                        valueRange = 1f..10f,
                        steps = 8,
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Poznámka k tréninku") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onUpdateMeta(workout, rpe, note) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.align(Alignment.End),
                    ) { Text("Uložit poznámku") }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
fun ManualWorkoutLogDialog(
    onSave: (String, TrainingMode, Int, Int, Double, Double, Int?, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("Trénink na pásu") }
    var mode by remember { mutableStateOf(TrainingMode.ENDURANCE) }
    var level by remember { mutableIntStateOf(2) }
    var minutes by remember { mutableIntStateOf(30) }
    var distanceKm by remember { mutableStateOf(5.0) }
    var incline by remember { mutableStateOf(1.0) }
    var rpe by remember { mutableIntStateOf(6) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Zapsat běh ručně") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Název") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(TrainingMode.entries.filter { it != TrainingMode.CUSTOM }) { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.shortTitleCs) })
                        }
                    }
                }
                item {
                    Text("Čas: $minutes min", style = MaterialTheme.typography.labelMedium)
                    Slider(value = minutes.toFloat(), onValueChange = { minutes = it.roundToInt() }, valueRange = 5f..180f)
                }
                item {
                    Text("Vzdálenost: ${FitnessMath.formatDecimal1(distanceKm)} km", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = distanceKm.toFloat(),
                        onValueChange = { distanceKm = ((it * 10f).roundToInt() / 10.0) },
                        valueRange = 0.5f..30f,
                    )
                }
                item {
                    Text("Průměrný sklon: ${FitnessMath.formatDecimal1(incline)} %", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = incline.toFloat(),
                        onValueChange = { incline = ((it * 2f).roundToInt() / 2.0) },
                        valueRange = 0f..10f,
                    )
                }
                item {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Poznámka") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, mode, level, minutes, distanceKm, incline, rpe, note) },
                modifier = Modifier.testTag("confirm_manual_log_btn"),
            ) { Text("Uložit") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Zrušit") }
        },
    )
}
