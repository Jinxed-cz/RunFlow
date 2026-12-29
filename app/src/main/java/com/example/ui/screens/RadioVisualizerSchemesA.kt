package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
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
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal class BokehOrb(
    var x: Float,
    var y: Float,
    val baseRadius: Float,
    val speedX: Float,
    val speedY: Float,
    val phase: Float,
    val color: Color,
)

internal class FlowingNote(
    var progress: Float,
    val lane: Int, // 0..4
    val glyph: String,
    val baseSize: Float,
    val speed: Float,
    val swayAmp: Float,
    val phase: Float,
    val bandIndex: Int,
)

internal class ReactiveBubble(
    var x: Float,
    var y: Float,
    val baseRadius: Float,
    val riseSpeed: Float,
    val driftPhase: Float,
    val hueIndex: Int,
    val bandIndex: Int,
    var popRing: Float = 0f,
)

internal class VisualizerStateA {
    val staffPath = Path()
    val auroraPath = Path()
    val innerPath = Path()

    val bokehOrbs = Array(18) { i ->
        val seed = (i * 9301 + 49297) % 233280 / 233280f
        val seed2 = ((i + 5) * 7919 + 12345) % 233280 / 233280f
        BokehOrb(
            x = seed,
            y = seed2,
            baseRadius = 0.035f + (i % 5) * 0.018f,
            speedX = (if (i % 2 == 0) 1f else -1f) * (0.004f + (i % 4) * 0.002f),
            speedY = -0.006f - (i % 3) * 0.003f,
            phase = i * 0.9f,
            color = when (i % 3) {
                0 -> Color(0xFF00D4FF)
                1 -> Color(0xFF0EA5E9)
                else -> Color(0xFF1E6091)
            },
        )
    }

    private val noteGlyphs = arrayOf("𝄞", "♪", "♫", "♬", "♩", "𝄞", "♫", "♪")
    val notes = Array(20) { i ->
        FlowingNote(
            progress = i / 20f,
            lane = i % 5,
            glyph = noteGlyphs[i % noteGlyphs.size],
            baseSize = if (i % 5 == 0) 1.55f else 0.95f + (i % 4) * 0.2f,
            speed = 0.065f + (i % 4) * 0.014f,
            swayAmp = 0.015f + (i % 3) * 0.008f,
            phase = i * 1.17f,
            bandIndex = (i * 2) % AudioSpectrumFrame.BAND_COUNT,
        )
    }

    val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.SERIF
        textAlign = Paint.Align.CENTER
    }
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.SERIF
        textAlign = Paint.Align.CENTER
    }

    val bubbles = Array(28) { i ->
        val fx = ((i * 37 + 13) % 100) / 100f
        val fy = ((i * 53 + 7) % 100) / 100f
        ReactiveBubble(
            x = fx,
            y = fy,
            baseRadius = 0.022f + (i % 6) * 0.013f,
            riseSpeed = 0.028f + (i % 5) * 0.012f,
            driftPhase = i * 0.77f,
            hueIndex = i % 5,
            bandIndex = (i * 3) % AudioSpectrumFrame.BAND_COUNT,
        )
    }

    val auroraBands = floatArrayOf(0.28f, 0.42f, 0.56f, 0.70f)
    val shockwaves = FloatArray(6) { -1f }
    var shockwaveCursor = 0
    var lastBeatGate = 0f

    fun step(dt: Float, frame: AudioSpectrumFrame) {
        val speedBoost = 1f + frame.energy * 1.8f + frame.bass * 1.2f
        for (o in bokehOrbs) {
            o.x += o.speedX * dt * speedBoost
            o.y += o.speedY * dt * speedBoost
            if (o.y < -0.15f) o.y = 1.15f
            if (o.x < -0.15f) o.x = 1.15f
            if (o.x > 1.15f) o.x = -0.15f
        }
        for (n in notes) {
            n.progress += n.speed * dt * (0.85f + frame.energy * 1.55f + frame.bass * 0.6f)
            if (n.progress > 1.18f) n.progress -= 1.36f
        }
        for (b in bubbles) {
            b.y -= b.riseSpeed * dt * (0.8f + frame.energy * 2.1f + frame.bass * 1.4f)
            if (b.y < -0.18f) {
                b.y = 1.16f
            }
            if (b.popRing > 0f) {
                b.popRing -= dt * 2.1f
                if (b.popRing < 0f) b.popRing = 0f
            }
        }
        if (frame.beatPulse > 0.62f && lastBeatGate <= 0.62f) {
            shockwaves[shockwaveCursor % shockwaves.size] = 0.01f
            shockwaveCursor++
            val idx = shockwaveCursor % bubbles.size
            bubbles[idx].popRing = 1f
            bubbles[(idx + 7) % bubbles.size].popRing = 1f
        }
        lastBeatGate = frame.beatPulse
        for (i in shockwaves.indices) {
            if (shockwaves[i] >= 0f) {
                shockwaves[i] += dt * (0.52f + frame.bass * 0.45f)
                if (shockwaves[i] > 1.35f) shockwaves[i] = -1f
            }
        }
    }
}

/**
 * Scheme 0: Notová vlna (inspired by user's 1st reference image)
 * Deep teal-midnight bokeh backdrop, 5 luminous undulating cyan musical staff lines,
 * glowing treble clefs & musical notes flowing and pulsing dynamically with the audio.
 */
internal fun DrawScope.drawMusicalStaffScheme(
    time: Float,
    frame: AudioSpectrumFrame,
    state: VisualizerStateA,
) {
    val w = size.width
    val h = size.height
    val minDim = min(w, h)

    // Deep atmospheric teal-navy gradient
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF06324A),
                Color(0xFF031926),
                Color(0xFF010B12),
            ),
            center = Offset(w * 0.62f, h * 0.48f),
            radius = max(w, h) * 0.9f,
        ),
    )

    // Soft glowing bokeh orbs drifting & swelling with bass
    for (orb in state.bokehOrbs) {
        val pulse = 1f + frame.bass * 0.55f + 0.12f * sin(time * 1.4f + orb.phase)
        val cx = orb.x * w
        val cy = orb.y * h
        val r = orb.baseRadius * minDim * pulse * 1.35f
        val alpha = (0.09f + frame.energy * 0.13f).coerceAtMost(0.28f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    orb.color.copy(alpha = alpha),
                    orb.color.copy(alpha = alpha * 0.35f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = r,
            ),
            radius = r,
            center = Offset(cx, cy),
            blendMode = BlendMode.Plus,
        )
    }

    // Center ambient aura behind the flowing staff
    val auraAlpha = 0.16f + frame.bass * 0.24f + frame.beatPulse * 0.16f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF00E5FF).copy(alpha = auraAlpha), Color.Transparent),
            center = Offset(w * 0.52f, h * 0.48f),
            radius = minDim * (0.62f + frame.bass * 0.25f),
        ),
        radius = minDim * (0.62f + frame.bass * 0.25f),
        center = Offset(w * 0.52f, h * 0.48f),
        blendMode = BlendMode.Plus,
    )

    // Flowing curved 5-line musical staff (horizontal wave ribbon rippling with audio!)
    val staffCenterY = h * 0.47f
    val staffSpread = minDim * (0.036f + frame.bass * 0.012f)
    val segments = 56
    val waveAmp = h * (0.09f + frame.bass * 0.11f + frame.energy * 0.05f)

    for (lineIdx in 0 until 5) {
        val offsetFromCenter = (lineIdx - 2) * staffSpread
        state.staffPath.reset()
        for (s in 0..segments) {
            val t = s.toFloat() / segments
            val x = t * w
            val waveIdx = (t * (AudioSpectrumFrame.WAVE_COUNT - 1)).toInt()
            val pcm = frame.waveform[waveIdx] * (h * 0.06f)
            val env = sin(t * PI).toFloat()
            val y = staffCenterY +
                offsetFromCenter +
                sin(t * PI * 2.4 + time * 1.15f + lineIdx * 0.12f).toFloat() * waveAmp * (0.45f + 0.55f * env) +
                cos(t * PI * 4.0 - time * 0.9f).toFloat() * (h * 0.025f) * frame.mid +
                pcm * (0.35f + 0.65f * env)
            if (s == 0) state.staffPath.moveTo(x, y) else state.staffPath.lineTo(x, y)
        }
        // Soft outer cyan halo
        drawPath(
            path = state.staffPath,
            color = Color(0xFF00D4FF).copy(alpha = 0.22f + frame.energy * 0.25f),
            style = Stroke(width = 5.5f + frame.bass * 5f, cap = StrokeCap.Round),
            blendMode = BlendMode.Plus,
        )
        // Crisp bright staff wire
        drawPath(
            path = state.staffPath,
            color = Color(0xFF7CE8FF).copy(alpha = 0.58f + frame.treble * 0.32f),
            style = Stroke(width = 1.6f, cap = StrokeCap.Round),
        )
    }

    // Glowing treble clefs & musical notes flowing along the undulating staff
    val nc = drawContext.canvas.nativeCanvas
    for (note in state.notes) {
        val t = note.progress.coerceIn(-0.15f, 1.15f)
        val band = frame.bands[note.bandIndex]
        val x = t * w
        val env = sin(t.coerceIn(0f, 1f) * PI).toFloat()
        val laneOffset = (note.lane - 2) * staffSpread
        val y = staffCenterY +
            laneOffset +
            sin(t * PI * 2.4 + time * 1.15f + note.lane * 0.12f).toFloat() * waveAmp * (0.45f + 0.55f * env) +
            cos(t * PI * 4.0 - time * 0.9f).toFloat() * (h * 0.025f) * frame.mid +
            sin(time * 2.2f + note.phase) * note.swayAmp * h * (0.7f + band)

        val alpha = (env * (0.55f + band * 0.45f)).coerceIn(0f, 1f)
        if (alpha <= 0.04f) continue

        val pulseScale = 1f + band * 0.42f + frame.beatPulse * 0.28f
        val textPx = minDim * 0.085f * note.baseSize * pulseScale

        // Neon radial aura behind each note
        val haloR = textPx * 0.85f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF00E5FF).copy(alpha = alpha * (0.35f + band * 0.3f)),
                    Color.Transparent,
                ),
                center = Offset(x, y),
                radius = haloR,
            ),
            radius = haloR,
            center = Offset(x, y),
            blendMode = BlendMode.Plus,
        )

        val tiltDeg = cos(t * PI * 2.4 + time * 1.15f).toFloat() * 14f + sin(time * 1.8f + note.phase) * 8f
        nc.save()
        nc.translate(x, y)
        nc.rotate(tiltDeg)

        state.glowPaint.textSize = textPx * 1.04f
        state.glowPaint.color = Color(0xFF00D8FF).copy(alpha = alpha * 0.55f).toArgb()
        state.glowPaint.style = Paint.Style.STROKE
        state.glowPaint.strokeWidth = 6f + band * 6f
        nc.drawText(note.glyph, 0f, textPx * 0.32f, state.glowPaint)

        state.notePaint.textSize = textPx
        state.notePaint.color = (if (band > 0.65f) Color(0xFFD6FAFF) else Color(0xFF28E1FF))
            .copy(alpha = alpha)
            .toArgb()
        nc.drawText(note.glyph, 0f, textPx * 0.32f, state.notePaint)
        nc.restore()
    }
}

/**
 * Scheme 1: Tečková matice (inspired by user's 2nd reference image)
 * Symmetric electric-blue to neon-cyan dot-matrix audio spectrum radiating outward from centerline.
 */
internal fun DrawScope.drawDotMatrixWaveScheme(
    time: Float,
    frame: AudioSpectrumFrame,
) {
    val w = size.width
    val h = size.height
    val midY = h * 0.47f

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF01040B), Color(0xFF031024), Color(0xFF01040A)),
        ),
    )

    // Wide luminous spine glow along the horizontal centerline
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFF00B8FF).copy(alpha = 0.14f + frame.bass * 0.24f),
                Color(0xFF00F0FF).copy(alpha = 0.24f + frame.beatPulse * 0.22f),
                Color(0xFF00B8FF).copy(alpha = 0.14f + frame.bass * 0.24f),
                Color.Transparent,
            ),
            startY = midY - h * 0.22f,
            endY = midY + h * 0.22f,
        ),
        blendMode = BlendMode.Plus,
    )

    val cols = 52
    val colStep = w / cols.toFloat()
    val dotSpacing = (h * 0.024f).coerceIn(9f, 20f)
    val maxDotsPerSide = ((h * 0.36f) / dotSpacing).toInt().coerceIn(8, 22)
    val dotBaseRadius = (min(colStep, dotSpacing) * 0.34f).coerceIn(2.6f, 6.5f)

    for (c in 0 until cols) {
        val normX = c.toFloat() / (cols - 1)
        // Mirror around center so bass punches strongly from the middle like an iconic waveform!
        val distFromCenter = kotlin.math.abs(normX - 0.5f) * 2f
        val bandIdx = ((1f - distFromCenter) * (AudioSpectrumFrame.BAND_COUNT - 1)).toInt()
            .coerceIn(0, AudioSpectrumFrame.BAND_COUNT - 1)
        val bandVal = frame.bands[bandIdx]
        val waveVal = kotlin.math.abs(frame.waveform[(normX * (AudioSpectrumFrame.WAVE_COUNT - 1)).toInt()])
        val envelope = 0.22f + 0.78f * sin(normX * PI).toFloat()
        val breathing = 0.06f + 0.05f * sin(time * 3.1f + c * 0.38f)

        val amplitude = ((bandVal * 0.85f + waveVal * 0.32f + frame.beatPulse * 0.25f * (1f - distFromCenter) + breathing) * envelope)
            .coerceIn(0.06f, 1f)
        val activeDots = (amplitude * maxDotsPerSide).toInt().coerceAtLeast(1)
        val cx = (c + 0.5f) * colStep

        // Center dot (blazing white-cyan)
        drawCircle(
            color = Color(0xFFE0FFFF).copy(alpha = 0.92f),
            radius = dotBaseRadius * (1.05f + frame.beatPulse * 0.25f),
            center = Offset(cx, midY),
            blendMode = BlendMode.Plus,
        )

        for (d in 1..activeDots) {
            val frac = d.toFloat() / maxDotsPerSide
            val dy = d * dotSpacing
            val radius = dotBaseRadius * (1.0f - frac * 0.36f)
            val color = when {
                frac < 0.22f -> Color(0xFF3BF7FF)
                frac < 0.50f -> Color(0xFF00B4FF)
                frac < 0.78f -> Color(0xFF1D6BFF)
                else -> Color(0xFF2544FF)
            }
            val alpha = (1.0f - frac * 0.42f).coerceIn(0.28f, 0.95f)
            // Soft dot halo on loud peaks
            if (d == activeDots && bandVal > 0.45f) {
                drawCircle(
                    color = Color(0xFF00F0FF).copy(alpha = 0.45f),
                    radius = radius * 2.1f,
                    center = Offset(cx, midY - dy),
                    blendMode = BlendMode.Plus,
                )
                drawCircle(
                    color = Color(0xFF00F0FF).copy(alpha = 0.45f),
                    radius = radius * 2.1f,
                    center = Offset(cx, midY + dy),
                    blendMode = BlendMode.Plus,
                )
            }
            drawCircle(color = color.copy(alpha = alpha), radius = radius, center = Offset(cx, midY - dy))
            drawCircle(color = color.copy(alpha = alpha), radius = radius, center = Offset(cx, midY + dy))
        }
    }
}

/**
 * Scheme 2: Neonové bubliny
 * Glassy iridescent bubbles that swell with bass/mids, drift upward, and pop into expanding rings on beats!
 */
internal fun DrawScope.drawReactiveBubblesScheme(
    time: Float,
    frame: AudioSpectrumFrame,
    state: VisualizerStateA,
) {
    val w = size.width
    val h = size.height
    val minDim = min(w, h)

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF12264B), Color(0xFF091224), Color(0xFF040710)),
            center = Offset(w * 0.5f, h * 0.55f),
            radius = max(w, h) * 0.85f,
        ),
    )

    val palette = arrayOf(
        Color(0xFF00E5FF),
        Color(0xFF3B82F6),
        Color(0xFFA855F7),
        Color(0xFF22C58B),
        Color(0xFFFF5A8A),
    )

    for (b in state.bubbles) {
        val band = frame.bands[b.bandIndex]
        val sway = sin(time * 1.15f + b.driftPhase) * (0.04f + frame.mid * 0.03f)
        val cx = ((b.x + sway).coerceIn(0.03f, 0.97f)) * w
        val cy = b.y * h
        val inflate = 1f + band * 0.72f + frame.bass * 0.35f + frame.beatPulse * 0.26f
        val r = b.baseRadius * minDim * inflate
        val accent = palette[b.hueIndex]

        // Soft ambient glow halo behind bubble
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.20f + band * 0.22f), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 1.65f,
            ),
            radius = r * 1.65f,
            center = Offset(cx, cy),
            blendMode = BlendMode.Plus,
        )

        // Translucent iridescent glass body
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.06f + band * 0.06f),
                    accent.copy(alpha = 0.14f + band * 0.18f),
                    accent.copy(alpha = 0.42f + band * 0.22f),
                ),
                center = Offset(cx - r * 0.28f, cy - r * 0.28f),
                radius = r * 1.18f,
            ),
            radius = r,
            center = Offset(cx, cy),
        )

        // Luminous iridescent rim
        drawCircle(
            color = accent.copy(alpha = 0.65f + band * 0.3f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.8f + band * 2.2f),
        )

        // Specular crescent highlight (makes bubbles look genuinely 3D!)
        drawArc(
            color = Color.White.copy(alpha = 0.68f),
            startAngle = 205f,
            sweepAngle = 62f,
            useCenter = false,
            topLeft = Offset(cx - r * 0.76f, cy - r * 0.76f),
            size = Size(r * 1.52f, r * 1.52f),
            style = Stroke(width = max(2f, r * 0.09f), cap = StrokeCap.Round),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.72f),
            radius = max(1.8f, r * 0.09f),
            center = Offset(cx - r * 0.38f, cy - r * 0.42f),
        )

        // Popping sparkle ring on beat transient!
        if (b.popRing > 0.01f) {
            val expand = r * (1.1f + (1f - b.popRing) * 1.25f)
            drawCircle(
                color = accent.copy(alpha = b.popRing * 0.75f),
                radius = expand,
                center = Offset(cx, cy),
                style = Stroke(width = 3f * b.popRing),
                blendMode = BlendMode.Plus,
            )
        }
    }
}

/**
 * Scheme 3: Aurorální stuhy (Windows Media Player Alchemy inspired)
 * Layered additive silk ribbons glowing in cyan, emerald, violet, and coral across a starry sky.
 */
internal fun DrawScope.drawAuroraRibbonsScheme(
    time: Float,
    frame: AudioSpectrumFrame,
    state: VisualizerStateA,
) {
    val w = size.width
    val h = size.height

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF040814), Color(0xFF0A142C), Color(0xFF060B18)),
        ),
    )

    // Subtle twinkling stars
    for (i in 0 until 45) {
        val sx = ((i * 73 + 19) % 1000) / 1000f * w
        val sy = ((i * 41 + 11) % 600) / 1000f * h
        val twinkle = (0.35f + 0.65f * sin(time * (1.2f + (i % 5) * 0.35f) + i))
        drawCircle(
            color = Color(0xFFE0F2FE).copy(alpha = (twinkle * (0.3f + frame.treble * 0.45f)).coerceIn(0.1f, 0.85f)),
            radius = 1.2f + (i % 3) * 0.8f,
            center = Offset(sx, sy),
        )
    }

    val ribbonColors = arrayOf(
        Pair(Color(0xFF00F0FF), Color(0xFF22C58B)),
        Pair(Color(0xFF3B82F6), Color(0xFF8B5CF6)),
        Pair(Color(0xFFEC4899), Color(0xFFFF5A5F)),
        Pair(Color(0xFF06B6D4), Color(0xFF6366F1)),
    )

    val steps = 44
    for (rIdx in state.auroraBands.indices) {
        val baseY = h * state.auroraBands[rIdx]
        val (c1, c2) = ribbonColors[rIdx]
        val bandEnergy = when (rIdx) {
            0 -> frame.bass
            1 -> frame.mid
            2 -> frame.treble
            else -> frame.energy
        }
        val amp = h * (0.06f + bandEnergy * 0.14f + frame.beatPulse * 0.05f)
        state.auroraPath.reset()
        state.innerPath.reset()
        val halfThick = h * (0.045f + bandEnergy * 0.09f)

        for (s in 0..steps) {
            val t = s.toFloat() / steps
            val x = t * w
            val bVal = frame.bands[((t * 47f).toInt() + rIdx * 6) % AudioSpectrumFrame.BAND_COUNT]
            val y = baseY +
                sin(t * PI * (1.8 + rIdx * 0.45) + time * (0.7f + rIdx * 0.22f)).toFloat() * amp +
                cos(t * PI * 3.1 - time * 0.5f + rIdx).toFloat() * h * 0.04f * (0.5f + bVal) -
                bVal * h * 0.06f
            val localThick = halfThick * (0.35f + 0.65f * sin(t * PI).toFloat()) * (0.75f + bVal * 0.6f)
            if (s == 0) {
                state.auroraPath.moveTo(x, y - localThick)
                state.innerPath.moveTo(x, y)
            } else {
                state.auroraPath.lineTo(x, y - localThick)
                state.innerPath.lineTo(x, y)
            }
        }
        for (s in steps downTo 0) {
            val t = s.toFloat() / steps
            val x = t * w
            val bVal = frame.bands[((t * 47f).toInt() + rIdx * 6) % AudioSpectrumFrame.BAND_COUNT]
            val y = baseY +
                sin(t * PI * (1.8 + rIdx * 0.45) + time * (0.7f + rIdx * 0.22f)).toFloat() * amp +
                cos(t * PI * 3.1 - time * 0.5f + rIdx).toFloat() * h * 0.04f * (0.5f + bVal) -
                bVal * h * 0.06f
            val localThick = halfThick * (0.35f + 0.65f * sin(t * PI).toFloat()) * (0.75f + bVal * 0.6f)
            state.auroraPath.lineTo(x, y + localThick)
        }
        state.auroraPath.close()

        drawPath(
            path = state.auroraPath,
            brush = Brush.horizontalGradient(
                colors = listOf(c1.copy(alpha = 0f), c1.copy(alpha = 0.28f + bandEnergy * 0.22f), c2.copy(alpha = 0.28f + bandEnergy * 0.22f), c2.copy(alpha = 0f)),
            ),
            blendMode = BlendMode.Plus,
        )
        drawPath(
            path = state.innerPath,
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, c1.copy(alpha = 0.78f), Color.White.copy(alpha = 0.55f + bandEnergy * 0.35f), c2.copy(alpha = 0.78f), Color.Transparent),
            ),
            style = Stroke(width = 2.6f + frame.beatPulse * 2.5f, cap = StrokeCap.Round),
            blendMode = BlendMode.Plus,
        )
    }
}

/**
 * Scheme 4: Kruhový reaktor (Radial Pulse Halo)
 * Hypnotic sci-fi ring spectrum with mirrored glowing rays, breathing inner core & beat shockwaves.
 */
internal fun DrawScope.drawRadialReactorScheme(
    time: Float,
    frame: AudioSpectrumFrame,
    state: VisualizerStateA,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.44f
    val minDim = min(w, h)
    val baseRadius = minDim * (0.19f + frame.bass * 0.045f + frame.beatPulse * 0.03f)

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF10244D), Color(0xFF071022), Color(0xFF02040A)),
            center = Offset(cx, cy),
            radius = max(w, h) * 0.8f,
        ),
    )

    // Expanding shockwave rings triggered by real bass kicks
    for (sw in state.shockwaves) {
        if (sw < 0f) continue
        val sr = baseRadius + sw * minDim * 0.55f
        val alpha = (1f - sw / 1.35f).coerceIn(0f, 1f) * 0.65f
        drawCircle(
            color = Color(0xFF00E5FF).copy(alpha = alpha),
            radius = sr,
            center = Offset(cx, cy),
            style = Stroke(width = 4f * alpha + 1f),
            blendMode = BlendMode.Plus,
        )
    }

    // Core glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF38BDF8).copy(alpha = 0.55f + frame.beatPulse * 0.35f),
                Color(0xFF6366F1).copy(alpha = 0.28f + frame.bass * 0.25f),
                Color.Transparent,
            ),
            center = Offset(cx, cy),
            radius = baseRadius * 1.45f,
        ),
        radius = baseRadius * 1.45f,
        center = Offset(cx, cy),
        blendMode = BlendMode.Plus,
    )

    // Mirrored circular FFT rays
    val rays = 64
    val angleStep = (2.0 * PI) / rays
    val rotOffset = time * 0.22f
    for (i in 0 until rays) {
        val mirrored = if (i < rays / 2) i else rays - 1 - i
        val bandIdx = (mirrored * AudioSpectrumFrame.BAND_COUNT / (rays / 2)).coerceIn(0, AudioSpectrumFrame.BAND_COUNT - 1)
        val band = frame.bands[bandIdx]
        val len = baseRadius * (0.14f + band * 0.92f + frame.beatPulse * 0.2f)
        val angle = i * angleStep + rotOffset
        val cosA = cos(angle).toFloat()
        val sinA = sin(angle).toFloat()
        val start = Offset(cx + cosA * baseRadius, cy + sinA * baseRadius)
        val end = Offset(cx + cosA * (baseRadius + len), cy + sinA * (baseRadius + len))
        val rayColor = when {
            band > 0.72f -> Color(0xFFFF5A5F)
            band > 0.42f -> Color(0xFF00E5FF)
            else -> Color(0xFF3B82F6)
        }
        drawLine(
            color = rayColor.copy(alpha = 0.32f + band * 0.28f),
            start = start,
            end = end,
            strokeWidth = 8.5f,
            cap = StrokeCap.Round,
            blendMode = BlendMode.Plus,
        )
        drawLine(
            color = rayColor.copy(alpha = 0.92f),
            start = start,
            end = end,
            strokeWidth = 3.2f,
            cap = StrokeCap.Round,
        )
        // Tiny outer tip dot
        drawCircle(
            color = Color.White.copy(alpha = 0.55f + band * 0.45f),
            radius = 2.2f + band * 2f,
            center = end,
            blendMode = BlendMode.Plus,
        )
    }

    // Crisp luminous inner reactor ring + spinning arc accents
    drawCircle(
        color = Color(0xFF7DD3FC).copy(alpha = 0.85f),
        radius = baseRadius,
        center = Offset(cx, cy),
        style = Stroke(width = 3.2f + frame.beatPulse * 3f),
    )
    rotate(degrees = time * 42f, pivot = Offset(cx, cy)) {
        drawArc(
            color = Color(0xFFFF5A5F).copy(alpha = 0.8f),
            startAngle = 0f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = Offset(cx - baseRadius * 0.74f, cy - baseRadius * 0.74f),
            size = Size(baseRadius * 1.48f, baseRadius * 1.48f),
            style = Stroke(width = 3.5f, cap = StrokeCap.Round),
        )
        drawArc(
            color = Color(0xFF00F0FF).copy(alpha = 0.8f),
            startAngle = 180f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = Offset(cx - baseRadius * 0.74f, cy - baseRadius * 0.74f),
            size = Size(baseRadius * 1.48f, baseRadius * 1.48f),
            style = Stroke(width = 3.5f, cap = StrokeCap.Round),
        )
    }

    // Orbiting energy dots
    for (o in 0 until 6) {
        val ang = time * (0.9f + o * 0.14f) * (1f + frame.energy * 0.6f) + o * 1.05f
        val orbitR = baseRadius * (0.48f + (o % 2) * 0.14f)
        drawCircle(
            color = if (o % 2 == 0) Color(0xFF00F0FF) else Color(0xFFA78BFA),
            radius = 3.5f + frame.beatPulse * 3f,
            center = Offset(cx + cos(ang) * orbitR, cy + sin(ang) * orbitR),
            blendMode = BlendMode.Plus,
        )
    }
}
