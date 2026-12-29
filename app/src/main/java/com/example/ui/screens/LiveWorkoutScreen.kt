package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.FitnessMath
import com.example.data.model.TrainingMode
import com.example.data.model.TreadmillProfile
import com.example.data.model.TreadmillSpec
import com.example.ui.components.GlassCard
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.components.MetricPill
import com.example.ui.components.ProgramProfileChart
import com.example.ui.components.RunnerWatermarkBackground
import com.example.ui.state.LiveWorkoutState
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.AmberWarmContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SecondaryEmerald
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TertiaryCoral
import com.example.ui.theme.TertiaryCoralContainer
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun LiveWorkoutScreen(
    state: LiveWorkoutState,
    treadmillProfile: TreadmillProfile,
    onAdjustSpeed: (Double) -> Unit,
    onAdjustIncline: (Double) -> Unit,
    onTogglePause: () -> Unit,
    onStartCoolDown: () -> Unit,
    onToggleHolderMode: () -> Unit,
    onToggleScreenLock: () -> Unit,
    onOpenMediaSplit: () -> Unit,
    onReconnectClick: () -> Unit,
    onFinishSave: (Int?, String) -> Unit,
    onDiscard: () -> Unit,
) {
    val strings = LocalAppStrings.current
    // Keep screen awake during active workout on the T900D console mount
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var showFinishDialog by remember { mutableStateOf(false) }
    var finishRpe by remember { mutableIntStateOf(6) }
    var finishNote by remember { mutableStateOf("") }

    BackHandler {
        if (state.isScreenLocked) return@BackHandler
        showFinishDialog = true
    }

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("Ukončit trénink?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${FitnessMath.formatDistanceKm(state.distanceMeters)} • ${FitnessMath.formatDuration(state.elapsedSec)} • ${state.calories.roundToInt()} kcal",
                        style = MaterialTheme.typography.titleSmall,
                        color = PrimaryBlue,
                    )
                    Text("Pocitová námaha (RPE): $finishRpe / 10", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = finishRpe.toFloat(),
                        onValueChange = { finishRpe = it.roundToInt() },
                        valueRange = 1f..10f,
                        steps = 8,
                    )
                    OutlinedTextField(
                        value = finishNote,
                        onValueChange = { finishNote = it },
                        label = { Text("Krátká poznámka (volitelné)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFinishDialog = false
                        onFinishSave(finishRpe, finishNote)
                    },
                    modifier = Modifier.testTag("confirm_save_workout_btn"),
                ) {
                    Text("Uložit")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            showFinishDialog = false
                            onDiscard()
                        },
                    ) {
                        Text("Zahodit", color = ErrorRed)
                    }
                    TextButton(onClick = { showFinishDialog = false }) {
                        Text("Pokračovat")
                    }
                }
            },
        )
    }

    val mode = TrainingMode.fromId(state.modeId)

    RunnerWatermarkBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 720.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top Control Strip
                Row(
                    modifier = Modifier
                        .widthIn(max = 1180.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.isCoolDown) "Plynulé zklidnění" else state.programTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${mode.shortTitleCs} • St. ${state.level}",
                                style = MaterialTheme.typography.labelSmall,
                                color = mode.accentColor,
                            )
                            if (state.isSimulated) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = TertiaryCoralContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(Icons.Rounded.Science, contentDescription = null, tint = TertiaryCoral, modifier = Modifier.size(12.dp))
                                        Text("Testovací režim", style = MaterialTheme.typography.labelSmall, color = TertiaryCoral)
                                    }
                                }
                            }
                        }
                    }

                    // Switch to Media Split-View (3/4 video + 1/4 HUD)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("live_open_media_split_btn")
                            .clickable(enabled = !state.isScreenLocked, onClick = onOpenMediaSplit),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.SmartDisplay,
                                contentDescription = strings.tabMedia,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = strings.tabMedia,
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryBlue,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    // Holder Mode Toggle
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (state.isHolderMode) PrimaryBlue else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("holder_mode_toggle")
                            .clickable(enabled = !state.isScreenLocked, onClick = onToggleHolderMode),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.PhoneAndroid,
                                contentDescription = "Režim držáku",
                                tint = if (state.isHolderMode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Držák",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.isHolderMode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Screen Lock Toggle
                    IconButton(
                        onClick = onToggleScreenLock,
                        modifier = Modifier.testTag("screen_lock_toggle"),
                    ) {
                        Icon(
                            imageVector = if (state.isScreenLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = if (state.isScreenLocked) "Odemknout displej" else "Zamknout displej",
                            tint = if (state.isScreenLocked) TertiaryCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Disconnect Warning Banner
                if (state.disconnectedDuringRun) {
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassCard(
                        borderColor = AmberWarm,
                        containerColor = AmberWarmContainer,
                        modifier = Modifier
                            .widthIn(max = 1180.dp)
                            .fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberWarm)
                                Text(
                                    "Spojení s pásem ztraceno. Běh je pozastaven a nic se neztratí.",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            TextButton(onClick = onReconnectClick) {
                                Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Připojit")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (state.isHolderMode) {
                    // --- HUGE READABLE HOLDER MODE (for T900D console mount) ---
                    HolderModeContent(
                        state = state,
                        onTogglePause = onTogglePause,
                        onUnlock = onToggleScreenLock,
                        onFinishClick = { showFinishDialog = true },
                        modifier = Modifier
                            .widthIn(max = 1000.dp)
                            .weight(1f),
                    )
                } else {
                    // --- FULL INTERACTIVE COCKPIT ---
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 1180.dp)
                            .fillMaxWidth(),
                    ) {
                        if (isWide) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    TelemetryHeroCard(state)
                                    PacerAndIntervalCard(state)
                                    if (state.segments.isNotEmpty()) {
                                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                                            Box(modifier = Modifier.padding(14.dp)) {
                                                ProgramProfileChart(
                                                    segments = state.segments,
                                                    highlightIndex = state.currentSegmentIndex,
                                                )
                                            }
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SpeedAndInclineControls(
                                        state = state,
                                        treadmillProfile = treadmillProfile,
                                        locked = state.isScreenLocked,
                                        onAdjustSpeed = onAdjustSpeed,
                                        onAdjustIncline = onAdjustIncline,
                                    )
                                    LiveActionBar(
                                        state = state,
                                        locked = state.isScreenLocked,
                                        onTogglePause = onTogglePause,
                                        onStartCoolDown = onStartCoolDown,
                                        onFinishClick = { showFinishDialog = true },
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TelemetryHeroCard(state)
                                PacerAndIntervalCard(state)
                                SpeedAndInclineControls(
                                    state = state,
                                    treadmillProfile = treadmillProfile,
                                    locked = state.isScreenLocked,
                                    onAdjustSpeed = onAdjustSpeed,
                                    onAdjustIncline = onAdjustIncline,
                                )
                                if (state.segments.isNotEmpty()) {
                                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                                        Box(modifier = Modifier.padding(14.dp)) {
                                            ProgramProfileChart(
                                                segments = state.segments,
                                                highlightIndex = state.currentSegmentIndex,
                                            )
                                        }
                                    }
                                }
                                LiveActionBar(
                                    state = state,
                                    locked = state.isScreenLocked,
                                    onTogglePause = onTogglePause,
                                    onStartCoolDown = onStartCoolDown,
                                    onFinishClick = { showFinishDialog = true },
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                        }

                        if (state.isScreenLocked) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.White.copy(alpha = 0.25f))
                                    .clickable(onClick = {}),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = TertiaryCoral,
                                    modifier = Modifier
                                        .padding(bottom = 24.dp)
                                        .clickable(onClick = onToggleScreenLock),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White)
                                        Text("Displej zamčen — klepněte pro odemčení", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HolderModeContent(
    state: LiveWorkoutState,
    onTogglePause: () -> Unit,
    onUnlock: () -> Unit,
    onFinishClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("RYCHLOST", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = FitnessMath.formatDecimal1(state.currentSpeedKmh),
                    style = TelemetryTextStyle.copy(fontSize = 84.sp, lineHeight = 88.sp, color = PrimaryBlue),
                )
                Text("km/h  •  sklon ${FitnessMath.formatDecimal1(state.currentInclinePct)} %", style = MaterialTheme.typography.titleMedium)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            GlassCard(modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("ČAS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        FitnessMath.formatDuration(state.elapsedSec),
                        style = TelemetryTextStyle.copy(fontSize = 36.sp),
                    )
                }
            }
            GlassCard(modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("VZDÁLENOST", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        String.format(java.util.Locale.forLanguageTag("cs-CZ"), "%.2f", state.distanceMeters / 1000.0),
                        style = TelemetryTextStyle.copy(fontSize = 36.sp, color = SecondaryEmerald),
                    )
                    Text("km", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            MetricPill("Tempo", FitnessMath.formatPace(state.currentPaceSecPerKm), "/km", modifier = Modifier.weight(1f))
            MetricPill("GAP", FitnessMath.formatPace(state.currentGapPaceSecPerKm), "/km", PrimaryBlue, Modifier.weight(1f))
            MetricPill("Kalorie", "${state.calories.roundToInt()}", "kcal", TertiaryCoral, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (state.isScreenLocked) {
            Button(
                onClick = onUnlock,
                colors = ButtonDefaults.buttonColors(containerColor = TertiaryCoral),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Odemknout ovládání", fontWeight = FontWeight.Bold)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onTogglePause,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                ) {
                    Icon(if (state.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (state.isPaused) "Pokračovat" else "Pauza", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onFinishClick,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ukončit")
                }
            }
        }
    }
}

@Composable
private fun TelemetryHeroCard(state: LiveWorkoutState) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Čas běhu", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = FitnessMath.formatDuration(state.elapsedSec),
                        style = TelemetryTextStyle.copy(fontSize = 40.sp, color = MaterialTheme.colorScheme.onSurface),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Vzdálenost", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = FitnessMath.formatDistanceKm(state.distanceMeters),
                        style = TelemetryTextStyle.copy(fontSize = 28.sp, color = PrimaryBlue),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricPill("Rychlost", FitnessMath.formatDecimal1(state.currentSpeedKmh), "km/h", PrimaryBlue, Modifier.weight(1f))
                MetricPill("Sklon", FitnessMath.formatDecimal1(state.currentInclinePct), "%", AmberWarm, Modifier.weight(1f))
                MetricPill("Kalorie", "${state.calories.roundToInt()}", "kcal", TertiaryCoral, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricPill("Tempo", FitnessMath.formatPace(state.currentPaceSecPerKm), "/km", modifier = Modifier.weight(1f))
                MetricPill("GAP", FitnessMath.formatPace(state.currentGapPaceSecPerKm), "/km", SecondaryEmerald, Modifier.weight(1f))
                MetricPill("Převýšení", "${state.elevationGainMeters.roundToInt()}", "m", modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PacerAndIntervalCard(state: LiveWorkoutState) {
    val seg = state.currentSegment
    val next = state.nextSegment
    val pacerDelta = state.pacerDeltaSec
    val prog = state.targetProgressFraction

    if (seg == null && pacerDelta == null && prog == null) return

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (seg != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Interval ${state.currentSegmentIndex + 1}/${state.segments.size}: ${seg.type.labelCs}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = FitnessMath.formatDuration(state.currentSegmentRemainingSec),
                        style = TelemetryTextStyle.copy(fontSize = 18.sp, color = PrimaryBlue),
                    )
                }
                if (next != null) {
                    Text(
                        text = "Další: ${next.type.labelCs} • ${FitnessMath.formatDecimal1(next.speedKmh)} km/h • ${FitnessMath.formatDecimal1(next.inclinePct)} % (${FitnessMath.formatDuration(next.durationSec)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (pacerDelta != null) {
                val ahead = pacerDelta >= 0
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (ahead) SecondaryEmerald.copy(alpha = 0.14f) else TertiaryCoralContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (ahead) {
                            "Virtuální vodič: náskok +${FitnessMath.formatDuration(pacerDelta)}"
                        } else {
                            "Virtuální vodič: ztráta −${FitnessMath.formatDuration(abs(pacerDelta))}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (ahead) SecondaryEmerald else TertiaryCoral,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            if (prog != null) {
                LinearProgressIndicator(
                    progress = { prog },
                    color = PrimaryBlue,
                    trackColor = PrimaryBlue.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                )
            }
        }
    }
}

@Composable
private fun SpeedAndInclineControls(
    state: LiveWorkoutState,
    treadmillProfile: TreadmillProfile,
    locked: Boolean,
    onAdjustSpeed: (Double) -> Unit,
    onAdjustIncline: (Double) -> Unit,
) {
    val speedPresets = treadmillProfile.speedPresets()
    val inclinePresets = treadmillProfile.inclinePresets()

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Speed Control (dynamic per treadmill profile)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Rychlost (${treadmillProfile.nameCs})", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${FitnessMath.formatDecimal1(state.targetSpeedKmh)} km/h",
                        style = TelemetryTextStyle.copy(fontSize = 18.sp, color = PrimaryBlue),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onAdjustSpeed(state.targetSpeedKmh - 0.5) },
                        enabled = !locked,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("speed_minus_05"),
                    ) { Text("−0,5") }
                    OutlinedButton(
                        onClick = { onAdjustSpeed(state.targetSpeedKmh - 0.1) },
                        enabled = !locked,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) { Icon(Icons.Rounded.Remove, contentDescription = "Zpomalit", modifier = Modifier.size(18.dp)) }
                    Button(
                        onClick = { onAdjustSpeed(state.targetSpeedKmh + 0.1) },
                        enabled = !locked,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) { Icon(Icons.Rounded.Add, contentDescription = "Zrychlit", modifier = Modifier.size(18.dp)) }
                    Button(
                        onClick = { onAdjustSpeed(state.targetSpeedKmh + 0.5) },
                        enabled = !locked,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("speed_plus_05"),
                    ) { Text("+0,5") }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(speedPresets) { spd ->
                        val active = abs(state.targetSpeedKmh - spd) < 0.2
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) PrimaryBlue else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .height(48.dp)
                                .clickable(enabled = !locked) { onAdjustSpeed(spd) },
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = FitnessMath.formatDecimal1(spd).removeSuffix(",0"),
                                    style = TelemetryTextStyle.copy(
                                        fontSize = 14.sp,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // Incline Control (hidden on WalkingPad / treadmills without incline)
            if (treadmillProfile.supportsIncline) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Sklon (0–${treadmillProfile.maxInclinePct.toInt()} %)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${FitnessMath.formatDecimal1(state.targetInclinePct)} %",
                            style = TelemetryTextStyle.copy(fontSize = 18.sp, color = AmberWarm),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onAdjustIncline(state.targetInclinePct - 0.5) },
                            enabled = !locked,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) { Text("−0,5 %") }
                        OutlinedButton(
                            onClick = { onAdjustIncline(state.targetInclinePct + 0.5) },
                            enabled = !locked,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) { Text("+0,5 %") }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(inclinePresets) { inc ->
                            val active = abs(state.targetInclinePct - inc) < 0.25
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) AmberWarm else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable(enabled = !locked) { onAdjustIncline(inc) },
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${FitnessMath.formatDecimal1(inc).removeSuffix(",0")} %",
                                        style = TelemetryTextStyle.copy(
                                            fontSize = 14.sp,
                                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveActionBar(
    state: LiveWorkoutState,
    locked: Boolean,
    onTogglePause: () -> Unit,
    onStartCoolDown: () -> Unit,
    onFinishClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onTogglePause,
                enabled = !locked,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.isPaused) SecondaryEmerald else PrimaryBlue,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("live_pause_resume_btn"),
            ) {
                Icon(if (state.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (state.isPaused) "Pokračovat" else "Pauza", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onStartCoolDown,
                enabled = !locked && !state.isCoolDown,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("live_cooldown_btn"),
            ) {
                Icon(Icons.Rounded.AcUnit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Zklidnit", maxLines = 1)
            }
        }
        Button(
            onClick = onFinishClick,
            enabled = !locked,
            colors = ButtonDefaults.buttonColors(containerColor = TertiaryCoral),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("live_finish_btn"),
        ) {
            Icon(Icons.Rounded.Stop, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Ukončit a uložit trénink", fontWeight = FontWeight.Bold)
        }
    }
}
