package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.FitnessMath
import com.example.data.model.TreadmillProfile
import com.example.ui.components.LiveTerrainStripChart
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.state.LiveWorkoutState
import com.example.ui.theme.TelemetryTextStyle
import kotlin.math.abs
import kotlin.math.roundToInt

private val HudGlassFill = Color(0xFF070B16).copy(alpha = 0.62f)
private val HudGlassBorder = Color.White.copy(alpha = 0.22f)
private val HudSpeedBlue = Color(0xFF4F9CFF)
private val HudInclineAmber = Color(0xFFFBBF24)
private val HudEmerald = Color(0xFF22C58B)
private val HudCoral = Color(0xFFFF5A5F)
private val HudTextMain = Color(0xFFF8FAFC)
private val HudTextSub = Color(0xFFCBD5E1)

/**
 * Ultra-compact floating instrument-gauge ("budíky") HUD anchored at the very bottom
 * edge over fullscreen playing video. Minimal vertical footprint preserves maximum field
 * of view: small circular dial gauges, sleek single-row metric pills, 1/3-size terrain
 * strip, and slim floating pill controls with NO solid opaque bottom bar and NO lock button.
 */
@Composable
fun FloatingWorkoutGaugeHud(
    liveState: LiveWorkoutState,
    profile: TreadmillProfile,
    isWide: Boolean,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    onAdjustSpeed: (Double) -> Unit,
    onAdjustIncline: (Double) -> Unit,
    onTogglePause: () -> Unit,
    onFinishWorkout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    var expandedPresets by remember { mutableStateOf(false) }

    val curSeg = liveState.currentSegment
    val nextSeg = liveState.nextSegment

    val nextChangeShort = remember(curSeg, nextSeg, profile.supportsIncline) {
        if (curSeg == null || nextSeg == null) return@remember null
        val spd = FitnessMath.formatDecimal1(nextSeg.speedKmh)
        val arrow = when {
            nextSeg.speedKmh - curSeg.speedKmh >= 0.2 -> "»"
            curSeg.speedKmh - nextSeg.speedKmh >= 0.2 -> "«"
            else -> ""
        }
        val incPart = if (profile.supportsIncline && nextSeg.inclinePct > 0.0) {
            " ${FitnessMath.formatDecimal1(nextSeg.inclinePct)}%"
        } else ""
        "→ $arrow$spd$incPart"
    }

    val speedProgress = (liveState.currentSpeedKmh / profile.maxSpeedKmh.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    val inclineProgress = if (profile.supportsIncline && profile.maxInclinePct > 0.0) {
        (liveState.currentInclinePct / profile.maxInclinePct).toFloat().coerceIn(0f, 1f)
    } else 0f

    // Overall remaining time & completion percentage (works for programs AND time/distance/calorie targets)
    val progressPct: Int? = liveState.targetProgressFraction?.let { (it * 100f).roundToInt().coerceIn(0, 100) }
    val remainingTotalSec: Int? = remember(liveState.totalProgramDurationSec, liveState.elapsedSec, liveState.pacer) {
        when {
            liveState.totalProgramDurationSec > 0 -> (liveState.totalProgramDurationSec - liveState.elapsedSec).coerceAtLeast(0)
            liveState.pacer.targetType == com.example.data.model.TargetType.TIME && liveState.pacer.targetValue > 0.0 ->
                ((liveState.pacer.targetValue * 60.0).toInt() - liveState.elapsedSec).coerceAtLeast(0)
            else -> null
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (!visible) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = HudGlassFill,
                    border = BorderStroke(1.dp, HudGlassBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(34.dp)
                        .clickable { onToggleVisible() }
                        .testTag("hud_restore_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = strings.hudShowLabel, tint = HudSpeedBlue, modifier = Modifier.size(15.dp))
                        Text(strings.hudShowLabel, color = HudTextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            return@Column
        }

        // Expandable quick speed/incline presets floating as glass chips
        AnimatedVisibility(visible = expandedPresets) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF070B16).copy(alpha = 0.80f),
                border = BorderStroke(1.dp, HudGlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val presetColors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.White.copy(alpha = 0.12f),
                        labelColor = HudTextMain,
                        selectedContainerColor = HudSpeedBlue,
                        selectedLabelColor = Color(0xFF071124),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(profile.speedPresets()) { spd ->
                            val sel = abs(liveState.targetSpeedKmh - spd) < 0.25
                            FilterChip(
                                selected = sel,
                                onClick = { onAdjustSpeed(spd) },
                                colors = presetColors,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = sel,
                                    borderColor = HudGlassBorder,
                                    selectedBorderColor = HudSpeedBlue,
                                ),
                                label = { Text("${FitnessMath.formatDecimal1(spd)} km/h", fontSize = 10.sp, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                    if (profile.supportsIncline) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(profile.inclinePresets()) { inc ->
                                val sel = abs(liveState.targetInclinePct - inc) < 0.25
                                FilterChip(
                                    selected = sel,
                                    onClick = { onAdjustIncline(inc) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = Color.White.copy(alpha = 0.12f),
                                        labelColor = HudTextMain,
                                        selectedContainerColor = HudInclineAmber,
                                        selectedLabelColor = Color(0xFF071124),
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = sel,
                                        borderColor = HudGlassBorder,
                                        selectedBorderColor = HudInclineAmber,
                                    ),
                                    label = { Text("${FitnessMath.formatDecimal1(inc)} %", fontSize = 10.sp, maxLines = 1, softWrap = false) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isWide) {
            // LANDSCAPE TABLET: Gauges + stacked metrics/controls on left, tall Pause & Stop buttons spanning BOTH rows on right!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CircularDialGauge(
                    label = strings.speedLabel,
                    value = FitnessMath.formatDecimal1(liveState.currentSpeedKmh),
                    unit = "km/h",
                    progress = speedProgress,
                    accent = HudSpeedBlue,
                    diameter = 60.dp,
                )
                if (profile.supportsIncline) {
                    CircularDialGauge(
                        label = strings.inclineLabel,
                        value = FitnessMath.formatDecimal1(liveState.currentInclinePct),
                        unit = "%",
                        progress = inclineProgress,
                        accent = HudInclineAmber,
                        diameter = 56.dp,
                    )
                }

                // Two stacked rows: metrics + mini terrain on top, speed/incline buttons + expand/hide on bottom
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CompactMetricPill(FitnessMath.formatDuration(liveState.elapsedSec), "", HudTextMain)
                        if (remainingTotalSec != null) {
                            CompactMetricPill("−${FitnessMath.formatDuration(remainingTotalSec)}", "", HudInclineAmber)
                        }
                        if (progressPct != null) {
                            CompactMetricPill("$progressPct%", "", Color(0xFF38BDF8))
                        }
                        CompactMetricPill(FitnessMath.formatDecimal1(liveState.distanceMeters / 1000.0), "km", HudEmerald)
                        CompactMetricPill(FitnessMath.formatPace(liveState.currentPaceSecPerKm), "/km", HudSpeedBlue)
                        CompactMetricPill("${liveState.calories.roundToInt()}", "kcal", HudCoral)

                        CompactTerrainCard(
                            liveState = liveState,
                            profile = profile,
                            nextChangeShort = nextChangeShort,
                            chartHeight = 15.dp,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SlimControlPill("−0,5", HudSpeedBlue.copy(alpha = 0.65f)) { onAdjustSpeed(liveState.targetSpeedKmh - 0.5) }
                        SlimControlPill("+0,5", HudSpeedBlue.copy(alpha = 0.65f)) { onAdjustSpeed(liveState.targetSpeedKmh + 0.5) }
                        if (profile.supportsIncline) {
                            SlimControlPill("↓0,5%", HudInclineAmber.copy(alpha = 0.65f), HudInclineAmber) { onAdjustIncline(liveState.targetInclinePct - 0.5) }
                            SlimControlPill("↑0,5%", HudInclineAmber.copy(alpha = 0.65f), HudInclineAmber) { onAdjustIncline(liveState.targetInclinePct + 0.5) }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        SlimIconPill(
                            icon = if (expandedPresets) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = strings.mediaExpandControls,
                            tint = HudTextMain,
                            onClick = { expandedPresets = !expandedPresets },
                        )
                        SlimIconPill(
                            icon = Icons.Rounded.VisibilityOff,
                            contentDescription = strings.hudHideLabel,
                            tint = HudTextSub,
                            onClick = onToggleVisible,
                            testTag = "hud_hide_btn",
                        )
                    }
                }

                // Tall Pause & Stop buttons side-by-side spanning BOTH rows for effortless tapping!
                TallPauseButton(
                    isPaused = liveState.isPaused,
                    onClick = onTogglePause,
                    modifier = Modifier.fillMaxHeight(),
                )
                TallStopButton(
                    onClick = onFinishWorkout,
                    modifier = Modifier.fillMaxHeight(),
                )
            }
        } else {
            // PORTRAIT / COMPACT: Mini terrain on top + 2 stacked metric/control rows beside tall Pause & Stop!
            CompactTerrainCard(
                liveState = liveState,
                profile = profile,
                nextChangeShort = nextChangeShort,
                chartHeight = 14.dp,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        CircularDialGauge(
                            label = strings.speedLabel,
                            value = FitnessMath.formatDecimal1(liveState.currentSpeedKmh),
                            unit = "km/h",
                            progress = speedProgress,
                            accent = HudSpeedBlue,
                            diameter = 50.dp,
                        )
                        if (profile.supportsIncline) {
                            CircularDialGauge(
                                label = strings.inclineLabel,
                                value = FitnessMath.formatDecimal1(liveState.currentInclinePct),
                                unit = "%",
                                progress = inclineProgress,
                                accent = HudInclineAmber,
                                diameter = 46.dp,
                            )
                        }
                        CompactMetricPill(FitnessMath.formatDuration(liveState.elapsedSec), "", HudTextMain, Modifier.weight(1f))
                        if (remainingTotalSec != null) {
                            CompactMetricPill("−${FitnessMath.formatDuration(remainingTotalSec)}", "", HudInclineAmber, Modifier.weight(1f))
                        }
                        if (progressPct != null) {
                            CompactMetricPill("$progressPct%", "", Color(0xFF38BDF8))
                        } else {
                            CompactMetricPill(FitnessMath.formatDecimal1(liveState.distanceMeters / 1000.0), "km", HudEmerald, Modifier.weight(1f))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SlimControlPill("−0,5", HudSpeedBlue.copy(alpha = 0.65f)) { onAdjustSpeed(liveState.targetSpeedKmh - 0.5) }
                        SlimControlPill("+0,5", HudSpeedBlue.copy(alpha = 0.65f)) { onAdjustSpeed(liveState.targetSpeedKmh + 0.5) }
                        Spacer(modifier = Modifier.weight(1f))
                        SlimIconPill(
                            icon = if (expandedPresets) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = strings.mediaExpandControls,
                            tint = HudTextMain,
                            onClick = { expandedPresets = !expandedPresets },
                        )
                        SlimIconPill(
                            icon = Icons.Rounded.VisibilityOff,
                            contentDescription = strings.hudHideLabel,
                            tint = HudTextSub,
                            onClick = onToggleVisible,
                            testTag = "hud_hide_btn",
                        )
                    }
                }
                // Tall Pause & Stop spanning both rows on portrait too!
                TallPauseButton(
                    isPaused = liveState.isPaused,
                    onClick = onTogglePause,
                    modifier = Modifier.fillMaxHeight(),
                )
                TallStopButton(
                    onClick = onFinishWorkout,
                    modifier = Modifier.fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun CircularDialGauge(
    label: String,
    value: String,
    unit: String,
    progress: Float,
    accent: Color,
    diameter: Dp,
) {
    val tiny = diameter < 56.dp
    Box(
        modifier = Modifier
            .size(diameter)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFF0E1629).copy(alpha = 0.74f), Color(0xFF050812).copy(alpha = 0.62f))
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = if (tiny) 3.dp.toPx() else 3.5.dp.toPx()
            val inset = strokePx / 2f + 1.5.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = size.minDimension / 2f - 0.8.dp.toPx(),
                style = Stroke(width = 0.8.dp.toPx()),
            )
            drawArc(
                color = Color.White.copy(alpha = 0.16f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (progress > 0.01f) {
                drawArc(
                    color = accent,
                    startAngle = 135f,
                    sweepAngle = 270f * progress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = value,
                style = TelemetryTextStyle.copy(
                    fontSize = if (tiny) 13.5.sp else 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = HudTextMain,
                    lineHeight = 16.sp,
                ),
                maxLines = 1,
            )
            Text(
                text = unit.ifBlank { label },
                color = accent,
                fontSize = if (tiny) 7.5.sp else 8.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 9.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CompactMetricPill(
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = HudGlassFill,
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = value,
                style = TelemetryTextStyle.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                ),
                maxLines = 1,
            )
            if (unit.isNotEmpty()) {
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = unit,
                    color = HudTextSub,
                    fontSize = 8.5.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CompactTerrainCard(
    liveState: LiveWorkoutState,
    profile: TreadmillProfile,
    nextChangeShort: String?,
    chartHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val curSeg = liveState.currentSegment
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = HudGlassFill,
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LiveTerrainStripChart(
                segments = liveState.segments,
                currentSegmentIndex = liveState.currentSegmentIndex,
                segmentElapsedSec = liveState.segmentElapsedSec,
                elapsedSec = liveState.elapsedSec,
                samples = liveState.samples,
                supportsIncline = profile.supportsIncline,
                darkBackground = true,
                modifier = Modifier
                    .weight(1f)
                    .height(chartHeight)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.05f)),
            )
            if (curSeg != null) {
                Text(
                    text = FitnessMath.formatDuration(liveState.currentSegmentRemainingSec),
                    style = TelemetryTextStyle.copy(fontSize = 10.sp, color = HudCoral, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                if (nextChangeShort != null) {
                    Text(
                        text = nextChangeShort,
                        color = HudTextSub,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SlimControlPill(
    text: String,
    borderColor: Color = HudGlassBorder,
    textColor: Color = HudTextMain,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = HudGlassFill,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun TallPauseButton(
    isPaused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = (if (isPaused) HudEmerald else HudSpeedBlue).copy(alpha = 0.92f),
        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.35f)),
        modifier = modifier
            .width(64.dp)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("hud_pause_resume_btn"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                contentDescription = if (isPaused) strings.resume else strings.pause,
                tint = Color(0xFF06101F),
                modifier = Modifier.size(26.dp),
            )
            Text(
                text = if (isPaused) strings.resume else strings.pause,
                color = Color(0xFF06101F),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun TallStopButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = HudCoral.copy(alpha = 0.92f),
        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.35f)),
        modifier = modifier
            .width(58.dp)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("hud_stop_btn"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                Icons.Rounded.Stop,
                contentDescription = strings.finishSave,
                tint = Color(0xFF06101F),
                modifier = Modifier.size(26.dp),
            )
            Text(
                text = "STOP",
                color = Color(0xFF06101F),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun SlimIconPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = HudGlassFill,
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(16.dp))
        }
    }
}
