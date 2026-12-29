package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BuiltInPrograms
import com.example.data.local.FavoriteProgramEntity
import com.example.data.local.FitnessMath
import com.example.data.local.JsonCodecs
import com.example.data.local.TrainingProgramEntity
import com.example.data.model.PacerConfig
import com.example.data.model.TargetType
import com.example.data.model.TrainingMode
import com.example.data.model.TreadmillProfile
import com.example.data.model.TreadmillSpec
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.MetricPill
import com.example.ui.components.ProgramProfileChart
import com.example.ui.components.modeIcon
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SecondaryEmerald
import com.example.ui.theme.TertiaryCoral
import kotlin.math.roundToInt

@Composable
fun ProgramsScreen(
    programs: List<TrainingProgramEntity>,
    favorites: List<FavoriteProgramEntity>,
    weightKg: Double,
    treadmillProfile: TreadmillProfile,
    selectedMode: TrainingMode,
    selectedProgramId: Long?,
    selectedLevel: Int,
    addExtraWarmup: Boolean,
    pacerConfig: PacerConfig,
    onSelectMode: (TrainingMode) -> Unit,
    onSelectProgram: (TrainingProgramEntity) -> Unit,
    onLevelChange: (Int) -> Unit,
    onToggleExtraWarmup: (Boolean) -> Unit,
    onPacerChange: (PacerConfig) -> Unit,
    onToggleFavorite: (Long, Int) -> Unit,
    onStartProgram: (TrainingProgramEntity, Int) -> Unit,
    onStartProgramWithMedia: (TrainingProgramEntity, Int) -> Unit,
    onCreateNewProgram: () -> Unit,
    onEditProgram: (TrainingProgramEntity) -> Unit,
    onDuplicateProgram: (TrainingProgramEntity) -> Unit,
    onDeleteProgram: (TrainingProgramEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val modePrograms = remember(programs, selectedMode) { programs.filter { it.modeId == selectedMode.id } }
    val activeProgram = remember(modePrograms, selectedProgramId) {
        modePrograms.firstOrNull { it.id == selectedProgramId } ?: modePrograms.firstOrNull()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val isSplitPane = maxWidth >= 820.dp

        Column(
            modifier = Modifier
                .widthIn(max = if (isSplitPane) 1200.dp else 680.dp)
                .fillMaxSize(),
        ) {
            // Mode Chips Bar
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(TrainingMode.entries) { mode ->
                    val selected = mode == selectedMode
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectMode(mode) },
                        label = { Text(mode.shortTitleCs) },
                        leadingIcon = {
                            Icon(
                                imageVector = modeIcon(mode),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = mode.accentColor.copy(alpha = 0.16f),
                            selectedLabelColor = mode.accentColor,
                            selectedLeadingIconColor = mode.accentColor,
                        ),
                        modifier = Modifier.testTag("program_mode_chip_${mode.id}"),
                    )
                }
            }

            if (isSplitPane) {
                // Canonical List-Detail for tablets / wide windows
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    LazyColumn(
                        modifier = Modifier.weight(0.45f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        item {
                            CreateCustomProgramButton(onCreateNewProgram)
                        }
                        if (modePrograms.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "Zatím žádné vlastní programy",
                                    subtitle = "Poskládejte si vlastní intervaly rychlosti a sklonu pro váš běžecký pás.",
                                    actionLabel = "Vytvořit program",
                                    onAction = onCreateNewProgram,
                                )
                            }
                        } else {
                            items(modePrograms, key = { it.id }) { prog ->
                                ProgramListItem(
                                    program = prog,
                                    isSelected = prog.id == activeProgram?.id,
                                    weightKg = weightKg,
                                    treadmillProfile = treadmillProfile,
                                    level = if (prog.id == activeProgram?.id) selectedLevel else prog.defaultLevel,
                                    onClick = { onSelectProgram(prog) },
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(0.55f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        if (activeProgram != null) {
                            item {
                                val isFav = favorites.any { it.programId == activeProgram.id && it.level == selectedLevel }
                                ProgramDetailConfigCard(
                                    program = activeProgram,
                                    level = selectedLevel,
                                    weightKg = weightKg,
                                    treadmillProfile = treadmillProfile,
                                    addExtraWarmup = addExtraWarmup,
                                    pacerConfig = pacerConfig,
                                    isFavorite = isFav,
                                    onLevelChange = onLevelChange,
                                    onToggleExtraWarmup = onToggleExtraWarmup,
                                    onPacerChange = onPacerChange,
                                    onToggleFavorite = { onToggleFavorite(activeProgram.id, selectedLevel) },
                                    onStart = { onStartProgram(activeProgram, selectedLevel) },
                                    onStartWithMedia = { onStartProgramWithMedia(activeProgram, selectedLevel) },
                                    onEdit = { onEditProgram(activeProgram) },
                                    onDuplicate = { onDuplicateProgram(activeProgram) },
                                    onDelete = { onDeleteProgram(activeProgram) },
                                )
                            }
                        }
                    }
                }
            } else {
                // Single-column stacked layout for Compact / Medium phones
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        CreateCustomProgramButton(onCreateNewProgram)
                    }

                    if (modePrograms.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Zatím žádné vlastní programy",
                                subtitle = "Sestavte si vlastní bloky (zahřátí, sprint, kopec, klus, zklidnění).",
                                actionLabel = "Vytvořit program",
                                onAction = onCreateNewProgram,
                            )
                        }
                    } else {
                        items(modePrograms, key = { it.id }) { prog ->
                            val isSelected = prog.id == activeProgram?.id
                            ProgramListItem(
                                program = prog,
                                isSelected = isSelected,
                                weightKg = weightKg,
                                treadmillProfile = treadmillProfile,
                                level = if (isSelected) selectedLevel else prog.defaultLevel,
                                onClick = { onSelectProgram(prog) },
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.height(10.dp))
                                val isFav = favorites.any { it.programId == prog.id && it.level == selectedLevel }
                                ProgramDetailConfigCard(
                                    program = prog,
                                    level = selectedLevel,
                                    weightKg = weightKg,
                                    treadmillProfile = treadmillProfile,
                                    addExtraWarmup = addExtraWarmup,
                                    pacerConfig = pacerConfig,
                                    isFavorite = isFav,
                                    onLevelChange = onLevelChange,
                                    onToggleExtraWarmup = onToggleExtraWarmup,
                                    onPacerChange = onPacerChange,
                                    onToggleFavorite = { onToggleFavorite(prog.id, selectedLevel) },
                                    onStart = { onStartProgram(prog, selectedLevel) },
                                    onStartWithMedia = { onStartProgramWithMedia(prog, selectedLevel) },
                                    onEdit = { onEditProgram(prog) },
                                    onDuplicate = { onDuplicateProgram(prog) },
                                    onDelete = { onDeleteProgram(prog) },
                                )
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
private fun CreateCustomProgramButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("create_custom_program_button"),
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Nový vlastní intervalový program")
    }
}

@Composable
private fun ProgramListItem(
    program: TrainingProgramEntity,
    isSelected: Boolean,
    weightKg: Double,
    treadmillProfile: TreadmillProfile,
    level: Int,
    onClick: () -> Unit,
) {
    val mode = TrainingMode.fromId(program.modeId)
    val preview = remember(program.id, program.segmentsJson, level, weightKg, treadmillProfile) {
        BuiltInPrograms.buildPreview(
            JsonCodecs.decodeSegments(program.segmentsJson),
            level = level,
            weightKg = weightKg,
            minSpeed = treadmillProfile.minSpeedKmh,
            maxSpeed = treadmillProfile.maxSpeedKmh,
            maxIncline = treadmillProfile.maxInclinePct,
        )
    }

    GlassCard(
        onClick = onClick,
        borderColor = if (isSelected) mode.accentColor else MaterialTheme.colorScheme.outlineVariant,
        containerColor = if (isSelected) mode.accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("program_item_${program.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = program.title,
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
                        text = "St. $level",
                        style = MaterialTheme.typography.labelSmall,
                        color = mode.accentColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = program.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${FitnessMath.formatDuration(preview.totalDurationSec)} • ~${FitnessMath.formatDistanceKm(preview.estimatedDistanceMeters)} • ↑ ${preview.estimatedElevationGainMeters.roundToInt()} m • ${preview.estimatedCalories} kcal",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun ProgramDetailConfigCard(
    program: TrainingProgramEntity,
    level: Int,
    weightKg: Double,
    treadmillProfile: TreadmillProfile,
    addExtraWarmup: Boolean,
    pacerConfig: PacerConfig,
    isFavorite: Boolean,
    onLevelChange: (Int) -> Unit,
    onToggleExtraWarmup: (Boolean) -> Unit,
    onPacerChange: (PacerConfig) -> Unit,
    onToggleFavorite: () -> Unit,
    onStart: () -> Unit,
    onStartWithMedia: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val mode = TrainingMode.fromId(program.modeId)
    val preview = remember(program.id, program.segmentsJson, level, weightKg, addExtraWarmup, treadmillProfile) {
        BuiltInPrograms.buildPreview(
            JsonCodecs.decodeSegments(program.segmentsJson),
            level, weightKg, addExtraWarmup,
            minSpeed = treadmillProfile.minSpeedKmh,
            maxSpeed = treadmillProfile.maxSpeedKmh,
            maxIncline = treadmillProfile.maxInclinePct,
        )
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = mode.accentColor.copy(alpha = 0.4f),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(program.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${mode.titleCs} • ${if (program.isBuiltIn) "Přednastavený" else "Vlastní"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = mode.accentColor,
                    )
                }
                Row {
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.testTag("toggle_favorite_btn")) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Oblíbené",
                            tint = if (isFavorite) AmberWarm else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!program.isBuiltIn) {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Upravit")
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Smazat", tint = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        IconButton(onClick = onDuplicate) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Kopírovat jako vlastní")
                        }
                    }
                }
            }

            // Difficulty level selector (Stupeň 1..5 -> immediately recalculates preview chart & telemetry!)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Stupeň obtížnosti: ${level} — ${BuiltInPrograms.levelLabel(level)}",
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TreadmillSpec.LEVEL_RANGE.forEach { lvl ->
                        val active = lvl == level
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) mode.accentColor else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, if (active) mode.accentColor else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("level_btn_$lvl")
                                .clickable { onLevelChange(lvl) },
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = "$lvl",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Live Profile Preview Chart
            ProgramProfileChart(segments = preview.segments)

            // Recalculated summary metrics
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricPill("Čas", FitnessMath.formatDuration(preview.totalDurationSec), modifier = Modifier.weight(1f))
                MetricPill("Odhad km", FitnessMath.formatDecimal1(preview.estimatedDistanceMeters / 1000.0), "km", PrimaryBlue, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricPill("Max rychlost", FitnessMath.formatDecimal1(preview.maxSpeedKmh), "km/h", TertiaryCoral, Modifier.weight(1f))
                if (treadmillProfile.supportsIncline) {
                    MetricPill("Převýšení", "${preview.estimatedElevationGainMeters.roundToInt()}", "m", SecondaryEmerald, Modifier.weight(1f))
                }
                MetricPill("Kalorie", "${preview.estimatedCalories}", "kcal", TertiaryCoral, Modifier.weight(1f))
            }

            // Optional Extra Warm-up & Cool-down toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Automatické zahřátí a zklidnění", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Přidá 3 min lehké chůze před i po tréninku",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = addExtraWarmup,
                    onCheckedChange = onToggleExtraWarmup,
                    modifier = Modifier.testTag("extra_warmup_switch"),
                )
            }

            // Optional Virtual Pacer / Target Mode
            PacerConfigMiniBox(pacerConfig = pacerConfig, onPacerChange = onPacerChange)

            // Start buttons side-by-side: direct run (no video) OR configure player first
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = onStart,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = mode.accentColor),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("start_program_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.startRunBtn,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onStartWithMedia,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, mode.accentColor.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("start_program_with_media_button"),
                ) {
                    Icon(Icons.Rounded.SmartDisplay, contentDescription = null, tint = mode.accentColor, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.setupPlayerBtn,
                        color = mode.accentColor,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PacerConfigMiniBox(
    pacerConfig: PacerConfig,
    onPacerChange: (PacerConfig) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Cílový režim a virtuální vodič (Pacer)", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TargetType.entries) { type ->
                    FilterChip(
                        selected = pacerConfig.targetType == type,
                        onClick = {
                            val defaultVal = when (type) {
                                TargetType.DISTANCE -> 5.0
                                TargetType.TIME -> 30.0
                                TargetType.CALORIES -> 350.0
                                TargetType.NONE -> 0.0
                            }
                            onPacerChange(pacerConfig.copy(targetType = type, targetValue = defaultVal))
                        },
                        label = { Text(type.labelCs, maxLines = 1) },
                    )
                }
            }
            if (pacerConfig.targetType != TargetType.NONE) {
                val (range, stepLabel) = when (pacerConfig.targetType) {
                    TargetType.DISTANCE -> 1f..21f to "${FitnessMath.formatDecimal1(pacerConfig.targetValue)} km"
                    TargetType.TIME -> 10f..120f to "${pacerConfig.targetValue.roundToInt()} min"
                    TargetType.CALORIES -> 100f..1200f to "${pacerConfig.targetValue.roundToInt()} kcal"
                    TargetType.NONE -> 0f..1f to ""
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Cíl: $stepLabel", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "Vodič: ${FitnessMath.formatPace(pacerConfig.targetPaceSecPerKm)} /km",
                        style = MaterialTheme.typography.labelMedium,
                        color = PrimaryBlue,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Slider(
                    value = pacerConfig.targetValue.toFloat().coerceIn(range),
                    onValueChange = { onPacerChange(pacerConfig.copy(targetValue = it.toDouble())) },
                    valueRange = range,
                )
                Text("Tempo virtuálního vodiče (min/km)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = pacerConfig.targetPaceSecPerKm.toFloat().coerceIn(210f, 600f),
                    onValueChange = { onPacerChange(pacerConfig.copy(targetPaceSecPerKm = it.roundToInt())) },
                    valueRange = 210f..600f,
                )
            }
        }
    }
}
