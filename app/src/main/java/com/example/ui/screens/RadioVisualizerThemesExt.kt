package com.example.ui.screens

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.radio.AudioSpectrumFrame
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal class VisualizerStateExt {
    val path1 = Path()
    val path2 = Path()
    val rainNotes = Array(26) { i ->
        FlowingNote(
            progress = ((i * 37) % 100) / 100f,
            lane = i % 10,
            glyph = arrayOf("♪", "♫", "𝄞", "♬", "♩")[i % 5],
            baseSize = 0.72f + (i % 4) * 0.22f,
            speed = 0.14f + (i % 5) * 0.04f,
            swayAmp = 0.015f,
            phase = i * 0.91f,
            bandIndex = (i * 2) % AudioSpectrumFrame.BAND_COUNT,
        )
    }
    val matrixPeaks = FloatArray(24)
    val pearls = Array(42) { i ->
        FlowingNote(
            progress = ((i * 29) % 100) / 100f,
            lane = i % 14,
            glyph = "",
            baseSize = 0.55f + (i % 5) * 0.28f,
            speed = 0.16f + (i % 6) * 0.045f,
            swayAmp = 0.018f + (i % 3) * 0.01f,
            phase = i * 1.13f,
            bandIndex = (i * 3) % AudioSpectrumFrame.BAND_COUNT,
        )
    }

    fun step(dt: Float, frame: AudioSpectrumFrame) {
        val boost = 0.85f + frame.energy * 1.9f + frame.bass * 1.1f
        for (n in rainNotes) {
            n.progress += n.speed * dt * boost
            if (n.progress > 1.15f) n.progress -= 1.28f
        }
        for (p in pearls) {
            p.progress -= p.speed * dt * boost
            if (p.progress < -0.10f) p.progress += 1.20f
        }
        for (i in matrixPeaks.indices) {
            val b = frame.bands[(i * AudioSpectrumFrame.BAND_COUNT / matrixPeaks.size).coerceIn(0, AudioSpectrumFrame.BAND_COUNT - 1)]
            if (b > matrixPeaks[i]) matrixPeaks[i] = b
            else matrixPeaks[i] = (matrixPeaks[i] - dt * 0.42f).coerceAtLeast(0f)
        }
    }
}

// ============================================================
// THEME 0: NOTY & MELODIE (Schemes 1..4; Scheme 0 in SchemesA)
// ============================================================

/** Scheme 1: Zlatá symfonie — warm golden staff, amber bokeh & radiant treble clefs */
internal fun DrawScope.drawGoldenSymphonyScheme(
    time: Float,
    frame: AudioSpectrumFrame,
    stateA: VisualizerStateA,
) {
    val w = size.width
    val h = size.height
    val minDim = min(w, h)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF3E2606), Color(0xFF1A0F03), Color(0xFF0A0501)),
            center = Offset(w * 0.5f, h * 0.46f),
            radius = max(w, h) * 0.9f,
        ),
    )
    for (orb in stateA.bokehOrbs) {
        val r = orb.baseRadius * minDim * (1.1f + frame.bass * 0.6f)
        val col = if (orb.phase.toInt() % 2 == 0) Color(0xFFFBBF24) else Color(0xFFF97316)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(col.copy(alpha = 0.14f + frame.energy * 0.14f), Color.Transparent),
                center = Offset(orb.x * w, orb.y * h),
                radius = r,
            ),
            radius = r,
            center = Offset(orb.x * w, orb.y * h),
            blendMode = BlendMode.Plus,
        )
    }
    val cy = h * 0.47f
    val spread = minDim * (0.036f + frame.bass * 0.012f)
    val amp = h * (0.08f + frame.bass * 0.12f)
    for (l in 0 until 5) {
        stateA.staffPath.reset()
        for (s in 0..52) {
            val t = s / 52f
            val x = t * w
            val env = sin(t * PI).toFloat()
            val pcm = frame.waveform[(t * 63).toInt()] * h * 0.055f
            val y = cy + (l - 2) * spread +
                sin(t * PI * 2.2 + time * 1.1f + l * 0.14f).toFloat() * amp * (0.4f + 0.6f * env) + pcm
            if (s == 0) stateA.staffPath.moveTo(x, y) else stateA.staffPath.lineTo(x, y)
        }
        drawPath(stateA.staffPath, Color(0xFFF59E0B).copy(alpha = 0.25f + frame.energy * 0.22f), style = Stroke(6f + frame.bass * 4f), blendMode = BlendMode.Plus)
        drawPath(stateA.staffPath, Color(0xFFFDE68A).copy(alpha = 0.72f), style = Stroke(1.6f))
    }
    val nc = drawContext.canvas.nativeCanvas
    for (note in stateA.notes) {
        val t = note.progress.coerceIn(-0.1f, 1.1f)
        val env = sin(t.coerceIn(0f, 1f) * PI).toFloat()
        val band = frame.bands[note.bandIndex]
        val x = t * w
        val y = cy + (note.lane - 2) * spread +
            sin(t * PI * 2.2 + time * 1.1f + note.lane * 0.14f).toFloat() * amp * (0.4f + 0.6f * env) +
            cos(time * 2f + note.phase) * note.swayAmp * h
        val alpha = (env * (0.6f + band * 0.4f)).coerceIn(0f, 1f)
        if (alpha <= 0.05f) continue
        val px = minDim * 0.085f * note.baseSize * (1f + band * 0.42f + frame.beatPulse * 0.25f)
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFFFBBF24).copy(alpha = alpha * 0.45f), Color.Transparent), Offset(x, y), px * 0.85f),
            radius = px * 0.85f, center = Offset(x, y), blendMode = BlendMode.Plus,
        )
        nc.save()
        nc.translate(x, y)
        stateA.notePaint.textSize = px
        stateA.notePaint.color = (if (band > 0.6f) Color(0xFFFFFBEB) else Color(0xFFFBBF24)).copy(alpha = alpha).toArgb()
        nc.drawText(note.glyph, 0f, px * 0.32f, stateA.notePaint)
        nc.restore()
    }
}

/** Scheme 2: Neonové partitury — double intersecting pink/violet & cyan staves */
internal fun DrawScope.drawNeonDuetsStaffScheme(
    time: Float,
    frame: AudioSpectrumFrame,
    stateA: VisualizerStateA,
    ext: VisualizerStateExt,
) {
    val w = size.width
    val h = size.height
    val minDim = min(w, h)
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF140524), Color(0xFF0A0A26), Color(0xFF050410))),
    )
    val cy = h * 0.46f
    val spread = minDim * 0.03f
    val amp = h * (0.09f + frame.bass * 0.10f)
    for (set in 0..1) {
        val col = if (set == 0) Color(0xFF00F0FF) else Color(0xFFFF4D9E)
        val sign = if (set == 0) 1f else -1f
        for (l in 0 until 4) {
            ext.path1.reset()
            for (s in 0..48) {
                val t = s / 48f
                val x = t * w
                val env = sin(t * PI).toFloat()
                val y = cy + (l - 1.5f) * spread +
                    sign * sin(t * PI * 2.5 + time * (1.25f + set * 0.25f) + l * 0.15f).toFloat() * amp * (0.4f + 0.6f * env) +
                    frame.waveform[(t * 63).toInt()] * h * 0.04f * sign
                if (s == 0) ext.path1.moveTo(x, y) else ext.path1.lineTo(x, y)
            }
            drawPath(ext.path1, col.copy(alpha = 0.22f + frame.energy * 0.22f), style = Stroke(5f + frame.beatPulse * 4f), blendMode = BlendMode.Plus)
            drawPath(ext.path1, col.copy(alpha = 0.78f), style = Stroke(1.5f))
        }
    }
    val nc = drawContext.canvas.nativeCanvas
    for (note in stateA.notes) {
        val t = note.progress.coerceIn(-0.1f, 1.1f)
        val env = sin(t.coerceIn(0f, 1f) * PI).toFloat()
        val set = note.lane % 2
        val sign = if (set == 0) 1f else -1f
        val col = if (set == 0) Color(0xFF67E8F9) else Color(0xFFFF7EC3)
        val band = frame.bands[note.bandIndex]
        val x = t * w
        val y = cy + sign * sin(t * PI * 2.5 + time * (1.25f + set * 0.25f)).toFloat() * amp * (0.4f + 0.6f * env) +
            ((note.lane - 2) * spread)
        val alpha = (env * (0.55f + band * 0.45f)).coerceIn(0f, 1f)
        if (alpha <= 0.04f) continue
        val px = minDim * 0.08f * note.baseSize * (1f + band * 0.38f + frame.beatPulse * 0.22f)
        drawCircle(
            Brush.radialGradient(listOf(col.copy(alpha = alpha * 0.45f), Color.Transparent), Offset(x, y), px * 0.9f),
            radius = px * 0.9f, center = Offset(x, y), blendMode = BlendMode.Plus,
        )
        nc.save()
        nc.translate(x, y)
        stateA.notePaint.textSize = px
        stateA.notePaint.color = col.copy(alpha = alpha).toArgb()
        nc.drawText(note.glyph, 0f, px * 0.32f, stateA.notePaint)
        nc.restore()
    }
}

/** Scheme 3: Dešťové noty — cascading vertical rain of glowing emerald & cyan notes */
internal fun DrawScope.drawFallingNotesRainScheme(
    time: Float,
    frame: AudioSpectrumFrame,
    stateA: VisualizerStateA,
    ext: VisualizerStateExt,
) {
    val w = size.width
    val h = size.height
    val minDim = min(w, h)
    drawRect(Brush.verticalGradient(listOf(Color(0xFF021118), Color(0xFF052226), Color(0xFF010B0E))))

    // Vertical luminous staff guide strings pulsing softly
    for (col in 0 until 10) {
        val x = (col + 0.5f) / 10f * w
        val b = frame.bands[(col * 4) % AudioSpectrumFrame.BAND_COUNT]
        drawLine(
            brush = Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF22C58B).copy(alpha = 0.14f + b * 0.28f), Color.Transparent)),
            start = Offset(x, 0f), end = Offset(x, h), strokeWidth = 1.6f + b * 2.5f, blendMode = BlendMode.Plus,
        )
    }
    val nc = drawContext.canvas.nativeCanvas
    for (n in ext.rainNotes) {
        val x = ((n.lane + 0.5f) / 10f) * w + sin(time * 1.4f + n.phase) * 14f
        val y = n.progress * h
        val band = frame.bands[n.bandIndex]
        val fade = sin(n.progress.coerceIn(0f, 1f) * PI).toFloat().coerceIn(0f, 1f)
        if (fade <= 0.04f) continue
        val col = if (n.lane % 2 == 0) Color(0xFF34D399) else Color(0xFF22D3EE)
        val px = minDim * 0.075f * n.baseSize * (1f + band * 0.35f + frame.beatPulse * 0.2f)
        // Falling shimmer tail
        drawLine(
            brush = Brush.verticalGradient(listOf(Color.Transparent, col.copy(alpha = fade * 0.38f)), startY = y - px * 2.6f, endY = y),
            start = Offset(x, y - px * 2.6f), end = Offset(x, y), strokeWidth = 3f, cap = StrokeCap.Round, blendMode = BlendMode.Plus,
        )
        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = fade * 0.42f), Color.Transparent), Offset(x, y), px * 0.85f), px * 0.85f, Offset(x, y), blendMode = BlendMode.Plus)
        nc.save()
        nc.translate(x, y)
        stateA.notePaint.textSize = px
        stateA.notePaint.color = (if (band > 0.65f) Color.White else col).copy(alpha = fade).toArgb()
        nc.drawText(n.glyph, 0f, px * 0.32f, stateA.notePaint)
        nc.restore()
    }
}

/** Scheme 4: Katedrální kruh — circular curved musical staff orbiting a radiant beating clef */
internal fun DrawScope.drawOrbitalNotesRingScheme(
    time: Float,
    frame: AudioSpectrumFrame,
    stateA: VisualizerStateA,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.44f
    val minDim = min(w, h)
    val baseR = minDim * (0.24f + frame.bass * 0.04f)
    drawRect(Brush.radialGradient(listOf(Color(0xFF1A1E46), Color(0xFF0A0D20), Color(0xFF03040A)), Offset(cx, cy), max(w, h) * 0.85f))

    // 5 concentric luminous circular staff rings
    for (i in 0 until 5) {
        val r = baseR + (i - 2) * minDim * 0.028f + sin(time * 2.5f + i) * frame.mid * 5f
        drawCircle(
            color = Color(0xFF38BDF8).copy(alpha = 0.28f + frame.energy * 0.25f),
            radius = r, center = Offset(cx, cy), style = Stroke(1.8f + frame.beatPulse * 1.5f), blendMode = BlendMode.Plus,
        )
    }
    // Radiant central treble clef
    val nc = drawContext.canvas.nativeCanvas
    val clefSize = minDim * (0.21f + frame.beatPulse * 0.06f + frame.bass * 0.04f)
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFF38BDF8).copy(alpha = 0.42f + frame.beatPulse * 0.28f), Color.Transparent), Offset(cx, cy), clefSize * 0.9f),
        clefSize * 0.9f, Offset(cx, cy), blendMode = BlendMode.Plus,
    )
    nc.save()
    nc.translate(cx, cy)
    stateA.notePaint.textSize = clefSize
    stateA.notePaint.color = Color(0xFFE0F7FF).toArgb()
    nc.drawText("𝄞", 0f, clefSize * 0.34f, stateA.notePaint)
    nc.restore()

    // Orbiting notes dancing radially on FFT bands
    val count = 14
    for (i in 0 until count) {
        val ang = time * 0.45f + i * (2f * PI.toFloat() / count)
        val band = frame.bands[(i * 3) % AudioSpectrumFrame.BAND_COUNT]
        val r = baseR + (i % 5 - 2) * minDim * 0.028f + band * minDim * 0.09f
        val x = cx + cos(ang) * r
        val y = cy + sin(ang) * r
        val col = if (i % 2 == 0) Color(0xFF00F0FF) else Color(0xFFC084FC)
        val px = minDim * (0.06f + band * 0.032f)
        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.45f), Color.Transparent), Offset(x, y), px), px, Offset(x, y), blendMode = BlendMode.Plus)
        nc.save()
        nc.translate(x, y)
        stateA.notePaint.textSize = px
        stateA.notePaint.color = col.toArgb()
        nc.drawText(if (i % 2 == 0) "♪" else "♫", 0f, px * 0.32f, stateA.notePaint)
        nc.restore()
    }
}

// ============================================================
// THEME 1: TEČKY & EQ (Schemes 6, 7, 9; Schemes 5, 8 existing)
// ============================================================

/** Scheme 6: Ohnivá matice — fiery crimson/amber/white symmetric dot-matrix waveform */
internal fun DrawScope.drawCrimsonDotMatrixScheme(time: Float, frame: AudioSpectrumFrame) {
    val w = size.width
    val h = size.height
    val midY = h * 0.47f
    drawRect(Brush.verticalGradient(listOf(Color(0xFF0A0203), Color(0xFF20060A), Color(0xFF090102))))
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, Color(0xFFFF4D6D).copy(alpha = 0.16f + frame.bass * 0.25f), Color(0xFFFBBF24).copy(alpha = 0.28f + frame.beatPulse * 0.2f), Color(0xFFFF4D6D).copy(alpha = 0.16f + frame.bass * 0.25f), Color.Transparent),
            startY = midY - h * 0.22f, endY = midY + h * 0.22f,
        ),
        blendMode = BlendMode.Plus,
    )
    val cols = 52
    val step = w / cols.toFloat()
    val dyStep = (h * 0.024f).coerceIn(9f, 20f)
    val maxDots = ((h * 0.36f) / dyStep).toInt().coerceIn(8, 22)
    val baseR = (min(step, dyStep) * 0.34f).coerceIn(2.6f, 6.4f)
    for (c in 0 until cols) {
        val nx = c.toFloat() / (cols - 1)
        val dist = abs(nx - 0.5f) * 2f
        val b = frame.bands[((1f - dist) * 47).toInt().coerceIn(0, 47)]
        val amp = ((b * 0.88f + frame.beatPulse * 0.26f * (1f - dist) + 0.07f + 0.05f * sin(time * 3f + c * 0.3f)) * (0.24f + 0.76f * sin(nx * PI).toFloat())).coerceIn(0.06f, 1f)
        val active = (amp * maxDots).toInt().coerceAtLeast(1)
        val cx = (c + 0.5f) * step
        drawCircle(Color(0xFFFFFBEB), baseR * 1.1f, Offset(cx, midY), blendMode = BlendMode.Plus)
        for (d in 1..active) {
            val f = d.toFloat() / maxDots
            val col = when {
                f < 0.25f -> Color(0xFFFDE047)
                f < 0.55f -> Color(0xFFFB923C)
                f < 0.80f -> Color(0xFFFF4D6D)
                else -> Color(0xFFDC2626)
            }
            val r = baseR * (1f - f * 0.35f)
            drawCircle(col.copy(alpha = (1f - f * 0.4f).coerceIn(0.3f, 0.95f)), r, Offset(cx, midY - d * dyStep))
            drawCircle(col.copy(alpha = (1f - f * 0.4f).coerceIn(0.3f, 0.95f)), r, Offset(cx, midY + d * dyStep))
        }
    }
}

/** Scheme 7: Kruhová matice — radial concentric rings of glowing dots expanding outward */
internal fun DrawScope.drawRadialDotMatrixScheme(time: Float, frame: AudioSpectrumFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.44f
    val minDim = min(w, h)
    drawRect(Brush.radialGradient(listOf(Color(0xFF0A203E), Color(0xFF040C1C), Color(0xFF010309)), Offset(cx, cy), max(w, h) * 0.85f))

    val spokes = 36
    val rings = 11
    val innerR = minDim * (0.09f + frame.bass * 0.03f)
    val ringGap = minDim * 0.029f
    for (s in 0 until spokes) {
        val mirrored = if (s < spokes / 2) s else spokes - 1 - s
        val band = frame.bands[(mirrored * 47 / (spokes / 2)).coerceIn(0, 47)]
        val activeRings = (band * rings + frame.beatPulse * 2.4f).toInt().coerceIn(2, rings)
        val ang = s * (2.0 * PI / spokes) + time * 0.18f
        val ca = cos(ang).toFloat()
        val sa = sin(ang).toFloat()
        for (rIdx in 0 until activeRings) {
            val f = rIdx.toFloat() / rings
            val rad = innerR + rIdx * ringGap
            val col = when {
                f < 0.30f -> Color(0xFF7CE8FF)
                f < 0.65f -> Color(0xFF3B82F6)
                else -> Color(0xFFA855F7)
            }
            val dotR = (3.4f + (1f - f) * 2.8f) * (1f + frame.beatPulse * 0.25f)
            val pt = Offset(cx + ca * rad, cy + sa * rad)
            if (rIdx == activeRings - 1 && band > 0.5f) {
                drawCircle(col.copy(alpha = 0.45f), dotR * 2f, pt, blendMode = BlendMode.Plus)
            }
            drawCircle(col.copy(alpha = 0.92f - f * 0.35f), dotR, pt)
        }
    }
}

/** Scheme 9: Matrix kaskáda — emerald/cyan LED pixel towers with falling peaks */
internal fun DrawScope.drawMatrixLedCascadeScheme(frame: AudioSpectrumFrame, ext: VisualizerStateExt) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFF010B0A), Color(0xFF03191A), Color(0xFF010608))))
    val cols = ext.matrixPeaks.size
    val colStep = (w * 0.92f) / cols
    val startX = w * 0.04f
    val floorY = h * 0.78f
    val maxH = h * 0.62f
    val cellH = (maxH / 22f).coerceIn(8f, 22f)
    val cellW = (colStep * 0.72f).coerceAtLeast(6f)
    val maxCells = (maxH / cellH).toInt().coerceIn(8, 22)

    for (i in 0 until cols) {
        val band = frame.bands[(i * 47 / cols).coerceIn(0, 47)]
        val active = (band * maxCells).toInt().coerceAtLeast(1)
        val x = startX + i * colStep + (colStep - cellW) * 0.5f
        for (c in 0 until active) {
            val f = c.toFloat() / maxCells
            val y = floorY - (c + 1) * cellH
            val col = when {
                f > 0.80f -> Color(0xFFFF4D6D)
                f > 0.58f -> Color(0xFFFBBF24)
                f > 0.28f -> Color(0xFF22D3EE)
                else -> Color(0xFF22C58B)
            }
            drawRoundRect(
                color = col.copy(alpha = 0.9f),
                topLeft = Offset(x, y + 2f),
                size = Size(cellW, cellH - 4f),
                cornerRadius = CornerRadius(3f, 3f),
            )
        }
        val peakCell = (ext.matrixPeaks[i] * maxCells).toInt().coerceIn(1, maxCells)
        val py = floorY - peakCell * cellH
        drawRoundRect(
            color = Color.White.copy(alpha = 0.9f),
            topLeft = Offset(x, py - 2f),
            size = Size(cellW, 4f),
            cornerRadius = CornerRadius(2f, 2f),
            blendMode = BlendMode.Plus,
        )
    }
}

// ============================================================
// THEME 2: BUBLINY & VODA (Schemes 12..14; 10, 11 existing)
// ============================================================

/** Scheme 12: Lávová lampa — big soft glowing bioluminescent blobs merging & breathing with bass */
internal fun DrawScope.drawLavaLampBlobsScheme(time: Float, frame: AudioSpectrumFrame) {
    val w = size.width
    val h = size.height
    val minDim = min(w, h)
    drawRect(Brush.verticalGradient(listOf(Color(0xFF140724), Color(0xFF240B2F), Color(0xFF0B0414))))
    val palette = arrayOf(
        Color(0xFFFF4D6D), Color(0xFFF97316), Color(0xFFA855F7),
        Color(0xFFEC4899), Color(0xFF6366F1), Color(0xFFFBBF24),
        Color(0xFFFF5A8A), Color(0xFF8B5CF6),
    )
    for (i in 0 until 8) {
        val band = frame.bands[(i * 5) % AudioSpectrumFrame.BAND_COUNT]
        val bx = (0.18f + 0.64f * (0.5f + 0.5f * sin(time * (0.28f + i * 0.05f) + i * 1.3f))) * w
        val by = (0.16f + 0.62f * (0.5f + 0.5f * cos(time * (0.22f + i * 0.04f) + i * 0.9f))) * h
        val br = minDim * (0.12f + (i % 3) * 0.04f + band * 0.075f + frame.bass * 0.04f)
        val col = palette[i]
        drawCircle(
            Brush.radialGradient(listOf(col.copy(alpha = 0.62f + band * 0.25f), col.copy(alpha = 0.22f), Color.Transparent), Offset(bx, by), br * 1.35f),
            radius = br * 1.35f, center = Offset(bx, by), blendMode = BlendMode.Plus,
        )
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), Offset(bx - br * 0.25f, by - br * 0.25f), br * 0.45f),
            radius = br * 0.45f, center = Offset(bx - br * 0.25f, by - br * 0.25f), blendMode = BlendMode.Plus,
        )
    }
}

/** Scheme 13: Šampaňské perly — shimmering rising champagne/gold/aqua pearl streams */
internal fun DrawScope.drawChampagnePearlsScheme(time: Float, frame: AudioSpectrumFrame, ext: VisualizerStateExt) {
    val w = size.width
    val h = size.height
    val minDim = min(w, h)
    drawRect(Brush.verticalGradient(listOf(Color(0xFF0A0D1F), Color(0xFF1A1B33), Color(0xFF080A14))))
    for (p in ext.pearls) {
        val band = frame.bands[p.bandIndex]
        val x = ((p.lane + 0.5f) / 14f) * w + sin(time * 2.1f + p.phase) * p.swayAmp * w
        val y = p.progress * h
        val r = minDim * 0.011f * p.baseSize * (1f + band * 0.85f + frame.beatPulse * 0.35f)
        val col = if (p.lane % 3 == 0) Color(0xFFFDE68A) else if (p.lane % 3 == 1) Color(0xFF67E8F9) else Color(0xFFF9A8D4)
        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.45f), Color.Transparent), Offset(x, y), r * 2.6f), r * 2.6f, Offset(x, y), blendMode = BlendMode.Plus)
        drawCircle(Color.White.copy(alpha = 0.85f), r * 0.65f, Offset(x, y))
        drawCircle(col.copy(alpha = 0.8f), r, Offset(x, y), style = Stroke(1.4f))
    }
}

/** Scheme 14: Medúzový tanec — translucent glowing ocean jellyfish bells & undulating tentacles */
internal fun DrawScope.drawJellyfishGlowScheme(time: Float, frame: AudioSpectrumFrame, ext: VisualizerStateExt) {
    val w = size.width
    val h = size.height
    val minDim = min(w, h)
    drawRect(Brush.verticalGradient(listOf(Color(0xFF020B1A), Color(0xFF051C36), Color(0xFF020812))))
    for (j in 0 until 4) {
        val jx = (0.18f + j * 0.21f) * w + sin(time * 0.7f + j * 1.4f) * 28f
        val jy = (0.28f + (j % 2) * 0.14f) * h + cos(time * 0.9f + j * 1.1f) * 22f - frame.bass * 24f
        val bellR = minDim * (0.075f + (j % 2) * 0.02f + frame.bass * 0.025f + frame.beatPulse * 0.015f)
        val col = when (j % 3) {
            0 -> Color(0xFF00E5FF)
            1 -> Color(0xFFC084FC)
            else -> Color(0xFF34D399)
        }
        // Undulating glowing tentacles
        for (tIdx in 0 until 5) {
            ext.path1.reset()
            val startX = jx + (tIdx - 2) * (bellR * 0.36f)
            ext.path1.moveTo(startX, jy + bellR * 0.25f)
            for (seg in 1..12) {
                val f = seg / 12f
                val tx = startX + sin(time * 2.4f + tIdx * 0.7f + j + f * 4.5f) * (10f + frame.mid * 22f) * f
                val ty = jy + bellR * 0.25f + f * minDim * (0.22f + frame.energy * 0.08f)
                ext.path1.lineTo(tx, ty)
            }
            drawPath(ext.path1, col.copy(alpha = 0.42f + frame.treble * 0.25f), style = Stroke(2.2f, cap = StrokeCap.Round), blendMode = BlendMode.Plus)
        }
        // Glowing translucent dome bell
        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.45f), Color.Transparent), Offset(jx, jy), bellR * 1.8f), bellR * 1.8f, Offset(jx, jy), blendMode = BlendMode.Plus)
        drawArc(
            brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.85f), col.copy(alpha = 0.55f), col.copy(alpha = 0.15f)), startY = jy - bellR, endY = jy + bellR * 0.4f),
            startAngle = 180f, sweepAngle = 180f, useCenter = true,
            topLeft = Offset(jx - bellR, jy - bellR * 0.85f), size = Size(bellR * 2f, bellR * 1.7f),
        )
        drawArc(
            color = col.copy(alpha = 0.9f), startAngle = 180f, sweepAngle = 180f, useCenter = false,
            topLeft = Offset(jx - bellR, jy - bellR * 0.85f), size = Size(bellR * 2f, bellR * 1.7f),
            style = Stroke(2.6f),
        )
    }
}

// ============================================================
// THEME 3: ZÁŘE & PLAZMA (Schemes 17..19; 15, 16 existing)
// ============================================================

/** Scheme 17: Solární erupce — fiery amber/red/magenta plasma arcs around a glowing limb */
internal fun DrawScope.drawSolarFlaresScheme(time: Float, frame: AudioSpectrumFrame, ext: VisualizerStateExt) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.46f
    val r = min(w, h) * (0.20f + frame.bass * 0.04f)
    drawRect(Brush.radialGradient(listOf(Color(0xFF3B1206), Color(0xFF170604), Color(0xFF070202)), Offset(cx, cy), max(w, h) * 0.85f))
    // Fiery corona arcs
    for (i in 0 until 24) {
        val band = frame.bands[(i * 2) % AudioSpectrumFrame.BAND_COUNT]
        val ang = i * (2f * PI.toFloat() / 24f) + time * 0.25f
        val flareLen = r * (0.25f + band * 0.95f + frame.beatPulse * 0.3f)
        val x0 = cx + cos(ang) * r
        val y0 = cy + sin(ang) * r
        val x1 = cx + cos(ang + sin(time * 2f + i) * 0.12f) * (r + flareLen)
        val y1 = cy + sin(ang + sin(time * 2f + i) * 0.12f) * (r + flareLen)
        drawLine(
            brush = Brush.linearGradient(listOf(Color(0xFFFDE047), Color(0xFFF97316), Color(0xFFFF4D6D).copy(alpha = 0f)), Offset(x0, y0), Offset(x1, y1)),
            start = Offset(x0, y0), end = Offset(x1, y1),
            strokeWidth = 7f + band * 8f, cap = StrokeCap.Round, blendMode = BlendMode.Plus,
        )
    }
    // Solar eclipse ring
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFF4D6D).copy(alpha = 0.55f), Color.Transparent), Offset(cx, cy), r * 1.6f), r * 1.6f, Offset(cx, cy), blendMode = BlendMode.Plus)
    drawCircle(Color(0xFF070203), r, Offset(cx, cy))
    drawCircle(Color(0xFFFDE047).copy(alpha = 0.9f), r, Offset(cx, cy), style = Stroke(3.5f + frame.beatPulse * 3f), blendMode = BlendMode.Plus)
}

/** Scheme 18: Smaragdová mlha — silky layered emerald/teal/cyan glowing wave sheets */
internal fun DrawScope.drawEmeraldMistScheme(time: Float, frame: AudioSpectrumFrame, ext: VisualizerStateExt) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFF021318), Color(0xFF04262A), Color(0xFF020B10))))
    val layers = 5
    val colors = arrayOf(Color(0xFF10B981), Color(0xFF22C58B), Color(0xFF14B8A6), Color(0xFF06B6D4), Color(0xFF38BDF8))
    for (l in 0 until layers) {
        ext.path1.reset()
        val baseY = h * (0.28f + l * 0.11f)
        ext.path1.moveTo(0f, h)
        for (s in 0..42) {
            val t = s / 42f
            val x = t * w
            val b = frame.bands[((t * 47).toInt() + l * 5) % AudioSpectrumFrame.BAND_COUNT]
            val y = baseY +
                sin(t * PI * (1.5 + l * 0.4) + time * (0.8f + l * 0.18f)).toFloat() * h * (0.06f + frame.bass * 0.08f) -
                b * h * 0.08f
            ext.path1.lineTo(x, y)
        }
        ext.path1.lineTo(w, h)
        ext.path1.close()
        drawPath(
            ext.path1,
            Brush.verticalGradient(listOf(colors[l].copy(alpha = 0.24f + frame.energy * 0.18f), Color.Transparent), startY = baseY - h * 0.1f, endY = h),
            blendMode = BlendMode.Plus,
        )
    }
}

/** Scheme 19: Duha & Harmonie — vivid full-spectrum harmonic sine ribbons weaving with live PCM */
internal fun DrawScope.drawRainbowHarmonicsScheme(time: Float, frame: AudioSpectrumFrame, ext: VisualizerStateExt) {
    val w = size.width
    val h = size.height
    val cy = h * 0.46f
    drawRect(Brush.verticalGradient(listOf(Color(0xFF050714), Color(0xFF0D1126), Color(0xFF04050E))))
    val colors = arrayOf(
        Color(0xFFFF4D6D), Color(0xFFFB923C), Color(0xFFFDE047),
        Color(0xFF22C58B), Color(0xFF00E5FF), Color(0xFF818CF8), Color(0xFFC084FC),
    )
    val segs = 60
    for (i in colors.indices) {
        ext.path1.reset()
        val freq = 1.6 + i * 0.35
        val phase = time * (1.1f + i * 0.22f)
        val amp = h * (0.07f + frame.energy * 0.13f + frame.bands[(i * 6) % 48] * 0.10f)
        for (s in 0..segs) {
            val t = s / segs.toFloat()
            val x = t * w
            val env = sin(t * PI).toFloat()
            val pcm = frame.waveform[(t * 63).toInt()] * h * 0.08f
            val y = cy + (sin(t * PI * freq + phase).toFloat() * amp + pcm) * env
            if (s == 0) ext.path1.moveTo(x, y) else ext.path1.lineTo(x, y)
        }
        drawPath(ext.path1, colors[i].copy(alpha = 0.25f + frame.energy * 0.2f), style = Stroke(8f + frame.beatPulse * 4f, cap = StrokeCap.Round), blendMode = BlendMode.Plus)
        drawPath(ext.path1, colors[i].copy(alpha = 0.88f), style = Stroke(2.2f, cap = StrokeCap.Round))
    }
}

// ============================================================
// THEME 4: KOSMOS & REAKTOR (Schemes 23, 24; 20, 21, 22 existing)
// ============================================================

/** Scheme 23: Kaleidoskop — spinning 8-fold crystalline diamond petals breathing with FFT bands */
internal fun DrawScope.drawKaleidoscopeScheme(time: Float, frame: AudioSpectrumFrame, ext: VisualizerStateExt) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.44f
    val minDim = min(w, h)
    drawRect(Brush.radialGradient(listOf(Color(0xFF1F1240), Color(0xFF0A071E), Color(0xFF030208)), Offset(cx, cy), max(w, h) * 0.85f))
    val petals = 8
    val colors = arrayOf(Color(0xFF00F0FF), Color(0xFFA855F7), Color(0xFFFF4D9E), Color(0xFF38BDF8))
    for (ring in 0 until 3) {
        val rot = time * (if (ring % 2 == 0) 24f else -18f) + ring * 15f
        rotate(rot, Offset(cx, cy)) {
            for (p in 0 until petals) {
                val band = frame.bands[(p * 5 + ring * 7) % AudioSpectrumFrame.BAND_COUNT]
                val ang = p * (2f * PI.toFloat() / petals)
                val len = minDim * (0.14f + ring * 0.09f + band * 0.14f + frame.beatPulse * 0.04f)
                val spread = minDim * (0.04f + band * 0.04f)
                val tipX = cx + cos(ang) * len
                val tipY = cy + sin(ang) * len
                val leftX = cx + cos(ang - 0.35f) * (len * 0.52f + spread)
                val leftY = cy + sin(ang - 0.35f) * (len * 0.52f + spread)
                val rightX = cx + cos(ang + 0.35f) * (len * 0.52f + spread)
                val rightY = cy + sin(ang + 0.35f) * (len * 0.52f + spread)
                ext.path1.reset()
                ext.path1.moveTo(cx, cy)
                ext.path1.lineTo(leftX, leftY)
                ext.path1.lineTo(tipX, tipY)
                ext.path1.lineTo(rightX, rightY)
                ext.path1.close()
                val col = colors[(p + ring) % colors.size]
                drawPath(ext.path1, col.copy(alpha = 0.14f + band * 0.22f), blendMode = BlendMode.Plus)
                drawPath(ext.path1, col.copy(alpha = 0.85f), style = Stroke(2.2f))
            }
        }
    }
}

/** Scheme 24: Pulzující galaxie — rotating spiral arms of glowing stardust & pulsing core */
internal fun DrawScope.drawGalaxySpiralScheme(time: Float, frame: AudioSpectrumFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.44f
    val minDim = min(w, h)
    drawRect(Brush.radialGradient(listOf(Color(0xFF1A1744), Color(0xFF07081C), Color(0xFF020208)), Offset(cx, cy), max(w, h) * 0.85f))

    // Glowing galactic core
    val coreR = minDim * (0.14f + frame.bass * 0.08f + frame.beatPulse * 0.06f)
    drawCircle(
        Brush.radialGradient(listOf(Color.White.copy(alpha = 0.72f), Color(0xFF818CF8).copy(alpha = 0.4f), Color(0xFFFF4D9E).copy(alpha = 0.14f), Color.Transparent), Offset(cx, cy), coreR * 2.1f),
        coreR * 2.1f, Offset(cx, cy), blendMode = BlendMode.Plus,
    )
    // 4 swirling logarithmic spiral arms
    val arms = 4
    val dotsPerArm = 26
    for (a in 0 until arms) {
        val baseAng = a * (2f * PI.toFloat() / arms) + time * (0.32f + frame.energy * 0.25f)
        for (d in 1..dotsPerArm) {
            val f = d.toFloat() / dotsPerArm
            val band = frame.bands[(d * 2 + a * 6) % AudioSpectrumFrame.BAND_COUNT]
            val rad = f * minDim * (0.48f + frame.bass * 0.08f)
            val ang = baseAng + f * 3.1f
            val sx = cx + cos(ang) * rad
            val sy = cy + sin(ang) * rad * 0.86f
            val col = when {
                f < 0.25f -> Color(0xFFE0F2FE)
                f < 0.55f -> Color(0xFF38BDF8)
                a % 2 == 0 -> Color(0xFFA855F7)
                else -> Color(0xFFFF5A8A)
            }
            val dotR = (2.0f + (1f - f) * 3.8f + band * 3.2f)
            drawCircle(col.copy(alpha = (1f - f * 0.55f) * (0.65f + band * 0.35f)), dotR, Offset(sx, sy), blendMode = BlendMode.Plus)
        }
    }
}
