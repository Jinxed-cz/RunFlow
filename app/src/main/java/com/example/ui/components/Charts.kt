package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.local.FitnessMath
import com.example.data.local.WeightEntryEntity
import com.example.data.model.ProgramSegment
import com.example.data.model.SegmentType
import com.example.data.model.TreadmillSpec
import com.example.data.model.TrendBucket
import com.example.data.model.WorkoutSample
import com.example.ui.theme.OutlineVariantLight
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SecondaryEmerald
import com.example.ui.theme.TertiaryCoral
import kotlin.math.max

/**
 * Interactive-looking bar profile showing speed blocks + incline overlay line.
 * Re-renders instantly as the user changes Difficulty Level (1..5) or warmup/cooldown toggle.
 */
@Composable
fun ProgramProfileChart(
    segments: List<ProgramSegment>,
    modifier: Modifier = Modifier,
    highlightIndex: Int = -1,
) {
    if (segments.isEmpty()) return
    val totalSec = segments.sumOf { it.durationSec }.coerceAtLeast(1)
    val maxSpeed = max(segments.maxOf { it.speedKmh } + 1.5, 10.0).coerceAtMost(TreadmillSpec.MAX_SPEED_KMH + 1.0)
    val maxIncline = max(segments.maxOf { it.inclinePct }, 5.0).coerceAtMost(TreadmillSpec.MAX_INCLINE_PCT + 1.0)

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp),
        ) {
            val w = size.width
            val h = size.height
            val chartBottom = h - 6f
            val chartTop = 10f
            val chartH = (chartBottom - chartTop).coerceAtLeast(10f)

            // Subtle horizontal guide lines
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            for (i in 0..2) {
                val y = chartTop + (chartH * i / 2f)
                drawLine(
                    color = OutlineVariantLight,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.5f,
                    pathEffect = dash,
                )
            }

            // Speed bars
            var cursorX = 0f
            val inclinePoints = mutableListOf<Offset>()
            segments.forEachIndexed { idx, seg ->
                val segW = (seg.durationSec.toFloat() / totalSec.toFloat()) * w
                val gap = if (segW > 6f) 3f else 1f
                val barW = (segW - gap).coerceAtLeast(2f)
                val normSpeed = (seg.speedKmh / maxSpeed).toFloat().coerceIn(0.08f, 1f)
                val barH = chartH * normSpeed
                val barTop = chartBottom - barH
                val barColor = when (seg.type) {
                    SegmentType.WARMUP -> SecondaryEmerald.copy(alpha = 0.65f)
                    SegmentType.COOLDOWN -> Color(0xFF0E88A6).copy(alpha = 0.6f)
                    SegmentType.SPRINT -> TertiaryCoral
                    SegmentType.HILL -> Color(0xFF7A44C8)
                    SegmentType.RECOVERY -> PrimaryBlue.copy(alpha = 0.40f)
                    SegmentType.RUN -> PrimaryBlue
                }
                val finalColor = if (highlightIndex >= 0 && idx != highlightIndex) {
                    barColor.copy(alpha = 0.28f)
                } else {
                    barColor
                }

                drawRoundRect(
                    color = finalColor,
                    topLeft = Offset(cursorX, barTop),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6f, 6f),
                )

                val incNorm = (seg.inclinePct / maxIncline).toFloat().coerceIn(0f, 1f)
                val incY = chartBottom - (chartH * 0.72f * incNorm)
                inclinePoints.add(Offset(cursorX + barW / 2f, incY))

                cursorX += segW
            }

            // Incline line overlay
            if (inclinePoints.size >= 2) {
                val path = Path().apply {
                    moveTo(inclinePoints.first().x, inclinePoints.first().y)
                    for (i in 1 until inclinePoints.size) {
                        lineTo(inclinePoints[i].x, inclinePoints[i].y)
                    }
                }
                drawPath(
                    path = path,
                    color = Color(0xFFD9820B),
                    style = Stroke(width = 4f, cap = StrokeCap.Round),
                )
                inclinePoints.forEach { pt ->
                    drawCircle(color = Color.White, radius = 5.5f, center = pt)
                    drawCircle(color = Color(0xFFD9820B), radius = 3.5f, center = pt)
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChartLegendDot(PrimaryBlue, "Rychlost (km/h)")
            ChartLegendDot(Color(0xFFD9820B), "Sklon (%)")
            ChartLegendDot(TertiaryCoral, "Sprint")
            ChartLegendDot(Color(0xFF7A44C8), "Kopec")
        }
    }
}

/**
 * Multi-axis telemetry chart for Workout Detail (Speed + Incline + optional Pace/HR).
 */
@Composable
fun MultiAxisWorkoutChart(
    samples: List<WorkoutSample>,
    showSpeed: Boolean,
    showIncline: Boolean,
    showPace: Boolean,
    modifier: Modifier = Modifier,
) {
    if (samples.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(140.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Nedostatek bodů pro vykreslení grafu",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val maxElapsed = samples.last().elapsedSec.coerceAtLeast(1).toFloat()
    val maxSpeed = max(samples.maxOf { it.speedKmh } + 1.0, 8.0).toFloat()
    val maxIncline = max(samples.maxOf { it.inclinePct }, 4.0).toFloat()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp),
    ) {
        val w = size.width
        val h = size.height
        val topPad = 14f
        val bottomPad = 14f
        val ch = (h - topPad - bottomPad).coerceAtLeast(10f)

        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
        for (i in 0..3) {
            val y = topPad + (ch * i / 3f)
            drawLine(OutlineVariantLight, Offset(0f, y), Offset(w, y), 1.5f, pathEffect = dash)
        }

        // Incline filled area
        if (showIncline) {
            val fillPath = Path()
            val linePath = Path()
            samples.forEachIndexed { idx, s ->
                val x = (s.elapsedSec / maxElapsed) * w
                val y = topPad + ch - (s.inclinePct.toFloat() / maxIncline).coerceIn(0f, 1f) * ch * 0.85f
                if (idx == 0) {
                    fillPath.moveTo(x, topPad + ch)
                    fillPath.lineTo(x, y)
                    linePath.moveTo(x, y)
                } else {
                    fillPath.lineTo(x, y)
                    linePath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, topPad + ch)
            fillPath.close()
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFD9820B).copy(alpha = 0.25f), Color.Transparent),
                ),
            )
            drawPath(linePath, Color(0xFFD9820B), style = Stroke(width = 3.5f, cap = StrokeCap.Round))
        }

        // Speed curve
        if (showSpeed) {
            val path = Path()
            samples.forEachIndexed { idx, s ->
                val x = (s.elapsedSec / maxElapsed) * w
                val y = topPad + ch - (s.speedKmh.toFloat() / maxSpeed).coerceIn(0f, 1f) * ch
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, PrimaryBlue, style = Stroke(width = 5f, cap = StrokeCap.Round))
        }

        // Normalized pace curve (faster pace = higher on chart for intuitive reading)
        if (showPace) {
            val path = Path()
            samples.forEachIndexed { idx, s ->
                val pace = if (s.speedKmh > 0.5) 3600f / s.speedKmh.toFloat() else 900f
                // Map 180s (3:00/km) to top, 720s (12:00/km) to bottom
                val norm = (1f - ((pace - 180f) / 540f)).coerceIn(0.04f, 1f)
                val x = (s.elapsedSec / maxElapsed) * w
                val y = topPad + ch - norm * ch
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path,
                SecondaryEmerald,
                style = Stroke(width = 3.5f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))),
            )
        }
    }
}

/**
 * Dual-series A vs B comparison Canvas chart normalized by progress (0..100%).
 */
@Composable
fun ComparisonOverlayChart(
    seriesA: List<Float>,
    seriesB: List<Float>,
    invertForPace: Boolean = false,
    colorA: Color = PrimaryBlue,
    colorB: Color = TertiaryCoral,
    modifier: Modifier = Modifier,
) {
    val all = seriesA + seriesB
    if (all.isEmpty()) return
    val minV = all.minOrNull() ?: 0f
    val maxV = max(all.maxOrNull() ?: 1f, minV + 0.5f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp),
    ) {
        val w = size.width
        val h = size.height
        val pad = 16f
        val ch = (h - 2 * pad).coerceAtLeast(10f)

        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
        for (i in 0..3) {
            val y = pad + (ch * i / 3f)
            drawLine(OutlineVariantLight, Offset(0f, y), Offset(w, y), 1.5f, pathEffect = dash)
        }

        fun drawSeries(values: List<Float>, color: Color, strokeWidth: Float) {
            if (values.size < 2) return
            val path = Path()
            values.forEachIndexed { idx, v ->
                val x = (idx.toFloat() / (values.size - 1).coerceAtLeast(1)) * w
                val rawNorm = ((v - minV) / (maxV - minV)).coerceIn(0f, 1f)
                val norm = if (invertForPace) 1f - rawNorm else rawNorm
                val y = pad + ch - norm * ch
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
        }

        drawSeries(seriesB, colorB, 4.5f)
        drawSeries(seriesA, colorA, 5f)
    }
}

/**
 * Clean bar chart for weekly / monthly / quarterly / yearly trends.
 */
@Composable
fun TrendBarChart(
    buckets: List<TrendBucket>,
    valueSelector: (TrendBucket) -> Double,
    barColor: Color,
    unitLabel: String,
    modifier: Modifier = Modifier,
) {
    if (buckets.isEmpty()) return
    val maxVal = max(buckets.maxOf { valueSelector(it) }, 1.0).toFloat()

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        ) {
            val w = size.width
            val h = size.height
            val slotW = w / buckets.size
            val barW = (slotW * 0.56f).coerceIn(8f, 44f)

            drawLine(
                color = OutlineVariantLight,
                start = Offset(0f, h - 4f),
                end = Offset(w, h - 4f),
                strokeWidth = 2f,
            )

            buckets.forEachIndexed { idx, b ->
                val v = valueSelector(b).toFloat()
                val frac = (v / maxVal).coerceIn(0f, 1f)
                val bh = if (v > 0f) (frac * (h - 18f)).coerceAtLeast(8f) else 4f
                val x = idx * slotW + (slotW - barW) / 2f
                val y = h - 4f - bh
                drawRoundRect(
                    color = if (v > 0f) barColor else OutlineVariantLight,
                    topLeft = Offset(x, y),
                    size = Size(barW, bh),
                    cornerRadius = CornerRadius(10f, 10f),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            val step = if (buckets.size > 8) 2 else 1
            buckets.forEachIndexed { idx, b ->
                Text(
                    text = if (idx % step == 0) b.label else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        if (unitLabel.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Max: ${String.format(java.util.Locale.forLanguageTag("cs-CZ"), "%.1f", maxVal)} $unitLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ChartLegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Clean line + dots Canvas chart for runner weight tracking over time.
 */
@Composable
fun WeightTrendLineChart(
    entries: List<WeightEntryEntity>,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return
    val sorted = entries.sortedBy { it.recordedAtMillis }
    val minW = (sorted.minOf { it.weightKg } - 1.5).coerceAtLeast(30.0)
    val maxW = (sorted.maxOf { it.weightKg } + 1.5).coerceAtLeast(minW + 2.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        ) {
            val w = size.width
            val h = size.height
            val padX = 18f
            val padY = 18f
            val usableW = (w - 2 * padX).coerceAtLeast(10f)
            val usableH = (h - 2 * padY).coerceAtLeast(10f)

            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            for (i in 0..2) {
                val y = padY + (usableH * i / 2f)
                drawLine(OutlineVariantLight, Offset(padX, y), Offset(w - padX, y), 1.5f, pathEffect = dash)
            }

            val pts = sorted.mapIndexed { idx, e ->
                val x = if (sorted.size == 1) w / 2f else padX + (idx.toFloat() / (sorted.size - 1)) * usableW
                val norm = ((e.weightKg - minW) / (maxW - minW)).toFloat().coerceIn(0f, 1f)
                val y = padY + usableH - norm * usableH
                Offset(x, y)
            }

            if (pts.size >= 2) {
                val linePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                }
                val fillPath = Path().apply {
                    moveTo(pts.first().x, padY + usableH)
                    pts.forEach { lineTo(it.x, it.y) }
                    lineTo(pts.last().x, padY + usableH)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(SecondaryEmerald.copy(alpha = 0.22f), Color.Transparent)
                    ),
                )
                drawPath(
                    path = linePath,
                    color = SecondaryEmerald,
                    style = Stroke(width = 5f, cap = StrokeCap.Round),
                )
            }

            pts.forEachIndexed { idx, pt ->
                val isLast = idx == pts.lastIndex
                drawCircle(color = Color.White, radius = if (isLast) 9f else 6.5f, center = pt)
                drawCircle(color = SecondaryEmerald, radius = if (isLast) 6f else 4.2f, center = pt)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Min: ${FitnessMath.formatDecimal1(sorted.minOf { it.weightKg })} kg",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Max: ${FitnessMath.formatDecimal1(sorted.maxOf { it.weightKg })} kg",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Compact, high-contrast live terrain strip for the split-view bottom HUD.
 * Displays past segments (dimmed), current segment (highlighted), upcoming segments
 * (clear speed blocks + incline elevation ridge), and a live vertical playhead marker.
 * Falls back smoothly to recent recorded speed/incline samples during free runs.
 */
@Composable
fun LiveTerrainStripChart(
    segments: List<ProgramSegment>,
    currentSegmentIndex: Int,
    segmentElapsedSec: Int,
    elapsedSec: Int,
    samples: List<WorkoutSample>,
    supportsIncline: Boolean,
    darkBackground: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return@Canvas

        val padTop = 6f
        val padBottom = 3f
        val chartH = (h - padTop - padBottom).coerceAtLeast(8f)
        val baseY = h - padBottom
        val baselineColor = if (darkBackground) Color.White.copy(alpha = 0.25f) else OutlineVariantLight
        val highlightColor = if (darkBackground) Color.White else Color(0xFF0E1B33)

        // Subtle baseline
        drawLine(
            color = baselineColor,
            start = Offset(0f, baseY),
            end = Offset(w, baseY),
            strokeWidth = 1.5f,
        )

        if (segments.isNotEmpty()) {
            val totalSec = segments.sumOf { it.durationSec }.coerceAtLeast(1)
            val maxSpeed = max(segments.maxOf { it.speedKmh } + 1.0, 9.0)
            val maxIncline = max(segments.maxOf { it.inclinePct }, 4.0)

            var cursorX = 0f
            val inclinePath = Path()
            val inclineFill = Path()
            var hasFillStart = false
            var playheadX = 0f
            var elapsedBeforeCurrent = 0

            segments.forEachIndexed { idx, seg ->
                val segFrac = seg.durationSec.toFloat() / totalSec.toFloat()
                val segW = segFrac * w
                val gap = if (segW > 5f) 2f else 0.6f
                val barW = (segW - gap).coerceAtLeast(1.2f)

                val normSpd = (seg.speedKmh / maxSpeed).toFloat().coerceIn(0.14f, 1f)
                val barH = chartH * 0.88f * normSpd
                val barTop = baseY - barH

                val baseColor = when (seg.type) {
                    SegmentType.WARMUP -> SecondaryEmerald
                    SegmentType.COOLDOWN -> Color(0xFF0E88A6)
                    SegmentType.SPRINT -> TertiaryCoral
                    SegmentType.HILL -> Color(0xFF7A44C8)
                    SegmentType.RECOVERY -> Color(0xFF5FA3E8)
                    SegmentType.RUN -> PrimaryBlue
                }

                val isPast = idx < currentSegmentIndex
                val isCurrent = idx == currentSegmentIndex
                val isNext = idx == currentSegmentIndex + 1

                val fillAlpha = when {
                    isCurrent -> 0.95f
                    isNext -> 0.62f
                    isPast -> 0.24f
                    else -> 0.44f
                }

                drawRoundRect(
                    color = baseColor.copy(alpha = fillAlpha),
                    topLeft = Offset(cursorX, barTop),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(4f, 4f),
                )

                // Crisp border on current segment so runner spots it immediately from distance
                if (isCurrent) {
                    drawRoundRect(
                        color = highlightColor,
                        topLeft = Offset(cursorX, barTop),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = 2.4f),
                    )
                    val innerFrac = if (seg.durationSec > 0) {
                        (segmentElapsedSec.toFloat() / seg.durationSec.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    playheadX = (cursorX + barW * innerFrac).coerceIn(2f, w - 2f)
                } else if (idx == 0 && currentSegmentIndex == 0) {
                    playheadX = (elapsedSec.toFloat() / totalSec.toFloat() * w).coerceIn(2f, w - 2f)
                }

                if (supportsIncline) {
                    val incNorm = (seg.inclinePct / maxIncline).toFloat().coerceIn(0f, 1f)
                    val incY = baseY - (chartH * 0.78f * incNorm)
                    if (!hasFillStart) {
                        inclineFill.moveTo(cursorX, baseY)
                        inclineFill.lineTo(cursorX, incY)
                        inclinePath.moveTo(cursorX, incY)
                        hasFillStart = true
                    } else {
                        inclineFill.lineTo(cursorX, incY)
                        inclinePath.lineTo(cursorX, incY)
                    }
                    inclineFill.lineTo(cursorX + segW, incY)
                    inclinePath.lineTo(cursorX + segW, incY)
                }

                if (idx < currentSegmentIndex) elapsedBeforeCurrent += seg.durationSec
                cursorX += segW
            }

            if (supportsIncline && hasFillStart) {
                inclineFill.lineTo(w, baseY)
                inclineFill.close()
                drawPath(inclineFill, Color(0xFFD9820B).copy(alpha = 0.14f))
                drawPath(
                    path = inclinePath,
                    color = Color(0xFFD9820B),
                    style = Stroke(width = 3f, cap = StrokeCap.Round),
                )
            }

            if (currentSegmentIndex >= segments.size) {
                playheadX = w - 2f
            }

            // Crisp vertical NOW playhead line + dot
            drawLine(
                color = highlightColor,
                start = Offset(playheadX, 2f),
                end = Offset(playheadX, baseY),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = Color.White,
                radius = 5.5f,
                center = Offset(playheadX, 5.5f),
            )
            drawCircle(
                color = TertiaryCoral,
                radius = 3.8f,
                center = Offset(playheadX, 5.5f),
            )
        } else {
            // Free run mode: draw live speed + incline trace from recent samples
            if (samples.size >= 2) {
                val window = if (samples.size > 90) samples.takeLast(90) else samples
                val maxSpd = max(window.maxOf { it.speedKmh } + 1.5, 9.0).toFloat()
                val maxInc = max(window.maxOf { it.inclinePct }, 4.0).toFloat()
                val spdPath = Path()
                val spdFill = Path()
                val incPath = Path()

                window.forEachIndexed { i, s ->
                    val x = (i.toFloat() / (window.size - 1).coerceAtLeast(1)) * w
                    val y = baseY - (s.speedKmh.toFloat() / maxSpd).coerceIn(0.08f, 1f) * chartH * 0.9f
                    if (i == 0) {
                        spdFill.moveTo(x, baseY)
                        spdFill.lineTo(x, y)
                        spdPath.moveTo(x, y)
                    } else {
                        spdFill.lineTo(x, y)
                        spdPath.lineTo(x, y)
                    }
                    if (supportsIncline) {
                        val iy = baseY - (s.inclinePct.toFloat() / maxInc).coerceIn(0f, 1f) * chartH * 0.72f
                        if (i == 0) incPath.moveTo(x, iy) else incPath.lineTo(x, iy)
                    }
                }
                spdFill.lineTo(w, baseY)
                spdFill.close()
                drawPath(spdFill, PrimaryBlue.copy(alpha = 0.16f))
                drawPath(spdPath, PrimaryBlue, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                if (supportsIncline) {
                    drawPath(incPath, Color(0xFFD9820B), style = Stroke(width = 2.5f, cap = StrokeCap.Round))
                }
                // Current live dot on the right
                val lastSpdY = baseY - (window.last().speedKmh.toFloat() / maxSpd).coerceIn(0.08f, 1f) * chartH * 0.9f
                drawCircle(Color.White, 5.5f, Offset(w - 4f, lastSpdY))
                drawCircle(PrimaryBlue, 3.8f, Offset(w - 4f, lastSpdY))
            }
        }
    }
}
