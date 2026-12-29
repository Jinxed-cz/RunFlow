package com.example.ui.screens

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
import com.example.radio.AudioSpectrumFrame
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal class WarpStar(
    var x: Float,
    var y: Float,
    var z: Float,
    val colorIndex: Int,
)

internal class LiquidRipple(
    var cx: Float,
    var cy: Float,
    var age: Float,
    val maxRadius: Float,
    val color: Color,
)

internal class FireflyParticle(
    var angle: Float,
    var radius: Float,
    val speed: Float,
    val size: Float,
    val color: Color,
)

internal class VisualizerStateB {
    val stars = Array(90) { i ->
        val angle = (i * 137.508f) * (PI / 180.0)
        val dist = 0.08f + ((i * 29) % 100) / 100f * 0.92f
        WarpStar(
            x = (cos(angle) * dist).toFloat(),
            y = (sin(angle) * dist).toFloat(),
            z = ((i * 17) % 100) / 100f + 0.05f,
            colorIndex = i % 4,
        )
    }

    val ripples = ArrayList<LiquidRipple>(18)
    var rippleSpawnTimer = 0f
    var lastBeat = 0f

    val peakCaps = FloatArray(32)
    val polyPath = Path()
    val lissajousPath = Path()
    val lissajousPath2 = Path()

    val fireflies = Array(36) { i ->
        FireflyParticle(
            angle = i * (2f * PI.toFloat() / 36f),
            radius = 0.14f + (i % 7) * 0.06f,
            speed = (if (i % 2 == 0) 1f else -1f) * (0.28f + (i % 5) * 0.11f),
            size = 2.2f + (i % 4) * 1.4f,
            color = when (i % 3) {
                0 -> Color(0xFF00F0FF)
                1 -> Color(0xFFA855F7)
                else -> Color(0xFFFF5A8A)
            },
        )
    }

    fun step(dt: Float, frame: AudioSpectrumFrame) {
        // Warp speed stars
        val warpSpeed = 0.36f + frame.energy * 0.95f + frame.bass * 1.15f + frame.beatPulse * 0.65f
        for (st in stars) {
            st.z -= warpSpeed * dt
            if (st.z <= 0.04f) {
                st.z = 1.0f + (st.z * 0.05f).coerceAtLeast(0f)
            }
        }

        // Liquid ripples triggered by real beats or rhythmic timer
        rippleSpawnTimer += dt * (1f + frame.energy * 1.8f)
        val beatHit = frame.beatPulse > 0.56f && lastBeat <= 0.56f
        lastBeat = frame.beatPulse
        if (beatHit || (rippleSpawnTimer > 0.95f && frame.hasSignal)) {
            rippleSpawnTimer = 0f
            if (ripples.size >= 14) ripples.removeAt(0)
            val rx = if (beatHit) 0.25f + (System.nanoTime() % 500) / 1000f else 0.15f + (System.nanoTime() % 700) / 1000f
            val ry = 0.22f + ((System.nanoTime() / 7) % 500) / 1000f
            val color = when {
                frame.bass > 0.65f -> Color(0xFF00E5FF)
                frame.mid > 0.55f -> Color(0xFF818CF8)
                else -> Color(0xFF22C58B)
            }
            ripples.add(
                LiquidRipple(
                    cx = rx,
                    cy = ry,
                    age = 0f,
                    maxRadius = 0.26f + frame.bass * 0.28f,
                    color = color,
                ),
            )
        }
        val iter = ripples.iterator()
        while (iter.hasNext()) {
            val r = iter.next()
            r.age += dt * (0.48f + frame.energy * 0.35f)
            if (r.age >= 1f) iter.remove()
        }

        // Slow-falling peak caps for Neon Reflection Bars
        for (i in peakCaps.indices) {
            val b = frame.bands[(i * AudioSpectrumFrame.BAND_COUNT / peakCaps.size).coerceIn(0, AudioSpectrumFrame.BAND_COUNT - 1)]
            if (b > peakCaps[i]) peakCaps[i] = b
            else peakCaps[i] = (peakCaps[i] - dt * 0.38f).coerceAtLeast(0f)
        }

        // Orbiting fireflies
        for (f in fireflies) {
            f.angle += f.speed * dt * (0.75f + frame.energy * 1.4f + frame.beatPulse * 0.9f)
        }
    }
}

/**
 * Scheme 5: Kosmos & hvězdy (Warp Starfield)
 * Deep-space hyperspace tunnel with light streaks accelerating sharply on bass kicks.
 */
internal fun DrawScope.drawWarpStarfieldScheme(
    time: Float,
    frame: AudioSpectrumFrame,
    state: VisualizerStateB,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.44f
    val maxDim = max(w, h)

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF131B42), Color(0xFF060918), Color(0xFF010207)),
            center = Offset(cx, cy),
            radius = maxDim * 0.72f,
        ),
    )

    // Pulsing cosmic nebula core
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF3B82F6).copy(alpha = 0.32f + frame.beatPulse * 0.35f),
                Color(0xFFA855F7).copy(alpha = 0.16f + frame.bass * 0.22f),
                Color.Transparent,
            ),
            center = Offset(cx, cy),
            radius = maxDim * (0.28f + frame.bass * 0.14f),
        ),
        radius = maxDim * (0.28f + frame.bass * 0.14f),
        center = Offset(cx, cy),
        blendMode = BlendMode.Plus,
    )

    val colors = arrayOf(
        Color(0xFFE0F7FF),
        Color(0xFF38BDF8),
        Color(0xFF818CF8),
        Color(0xFFFF6B9D),
    )
    val stretchFactor = 1.08f + frame.bass * 0.26f + frame.beatPulse * 0.22f
    for (st in state.stars) {
        val invZ = 1f / st.z
        val invPrevZ = 1f / (st.z * stretchFactor).coerceAtLeast(0.05f)
        val x1 = cx + st.x * w * 0.52f * invZ
        val y1 = cy + st.y * h * 0.52f * invZ
        val x0 = cx + st.x * w * 0.52f * invPrevZ
        val y0 = cy + st.y * h * 0.52f * invPrevZ
        if (x1 < -50f || x1 > w + 50f || y1 < -50f || y1 > h + 50f) continue
        val alpha = (1f - st.z).coerceIn(0.15f, 1f)
        val col = colors[st.colorIndex].copy(alpha = alpha)
        val strokeW = (1.6f + (1f - st.z) * 3.8f) * (1f + frame.bass * 0.45f)
        drawLine(
            color = col,
            start = Offset(x0, y0),
            end = Offset(x1, y1),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
            blendMode = BlendMode.Plus,
        )
    }

    // Subtle floating horizon ring reacting to mid frequencies
    drawCircle(
        color = Color(0xFF00E5FF).copy(alpha = 0.25f + frame.mid * 0.35f),
        radius = min(w, h) * (0.11f + frame.bass * 0.08f + 0.02f * sin(time * 2f)),
        center = Offset(cx, cy),
        style = Stroke(width = 2.5f + frame.beatPulse * 3f),
        blendMode = BlendMode.Plus,
    )
}

/**
 * Scheme 6: Vodní kruhy (Liquid Ripples)
 * Midnight water interference rings sparked by real beats over shimmering horizontal waves.
 */
internal fun DrawScope.drawLiquidRipplesScheme(
    time: Float,
    frame: AudioSpectrumFrame,
    state: VisualizerStateB,
) {
    val w = size.width
    val h = size.height
    val minDim = min(w, h)

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF031527), Color(0xFF06253C), Color(0xFF020C16)),
        ),
    )

    // Gently shimmering water reflection lines
    val lineCount = 14
    for (i in 0 until lineCount) {
        val ly = (i + 0.5f) / lineCount * h
        val band = frame.bands[(i * 3) % AudioSpectrumFrame.BAND_COUNT]
        val amp = (6f + band * 18f)
        val path = state.polyPath
        path.reset()
        val segs = 28
        for (s in 0..segs) {
            val t = s.toFloat() / segs
            val x = t * w
            val y = ly + sin(t * PI * 3.0 + time * 1.3f + i * 0.6f).toFloat() * amp
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = Color(0xFF0EA5E9).copy(alpha = 0.08f + band * 0.14f),
            style = Stroke(width = 1.6f),
            blendMode = BlendMode.Plus,
        )
    }

    // Concentric expanding beat ripples
    for (r in state.ripples) {
        val cx = r.cx * w
        val cy = r.cy * h
        val radius = r.age * r.maxRadius * minDim * 1.65f
        val fade = (1f - r.age).coerceIn(0f, 1f)
        for (ring in 0 until 3) {
            val rr = radius - ring * 24f
            if (rr <= 2f) continue
            val ringAlpha = fade * (0.72f - ring * 0.22f)
            drawCircle(
                color = r.color.copy(alpha = ringAlpha.coerceAtLeast(0f)),
                radius = rr,
                center = Offset(cx, cy),
                style = Stroke(width = (3.6f - ring * 0.9f) * (0.6f + fade)),
                blendMode = BlendMode.Plus,
            )
        }
    }

    // Central luminous drop glow synchronized to bass
    val dropR = minDim * (0.12f + frame.bass * 0.14f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF38F9D7).copy(alpha = 0.30f + frame.beatPulse * 0.28f), Color.Transparent),
            center = Offset(w * 0.5f, h * 0.44f),
            radius = dropR * 1.9f,
        ),
        radius = dropR * 1.9f,
        center = Offset(w * 0.5f, h * 0.44f),
        blendMode = BlendMode.Plus,
    )
}

/**
 * Scheme 7: Klasický ekvalizér (Neon Reflection Bars)
 * Glossy modern WMP/Winamp tribute with vivid vertical gradient bars, peak caps, and mirrored floor reflection.
 */
internal fun DrawScope.drawNeonBarsScheme(
    frame: AudioSpectrumFrame,
    state: VisualizerStateB,
) {
    val w = size.width
    val h = size.height
    val floorY = h * 0.62f
    val maxBarH = h * 0.46f

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF060A16), Color(0xFF0B142A), Color(0xFF040711)),
        ),
    )

    // Subtle reflective horizon glow line
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, Color(0xFF00E5FF).copy(alpha = 0.55f), Color.Transparent),
        ),
        start = Offset(0f, floorY),
        end = Offset(w, floorY),
        strokeWidth = 2.5f,
    )

    val count = state.peakCaps.size
    val totalStep = (w * 0.92f) / count
    val startX = w * 0.04f
    val barW = (totalStep * 0.68f).coerceAtLeast(4f)
    val barBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFFF4D6D),
            Color(0xFFA855F7),
            Color(0xFF3B82F6),
            Color(0xFF00E5FF),
        ),
        startY = floorY - maxBarH,
        endY = floorY,
    )
    val reflectBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF00E5FF).copy(alpha = 0.30f),
            Color(0xFF3B82F6).copy(alpha = 0.08f),
            Color.Transparent,
        ),
        startY = floorY,
        endY = floorY + maxBarH * 0.42f,
    )

    for (i in 0 until count) {
        val band = frame.bands[(i * AudioSpectrumFrame.BAND_COUNT / count).coerceIn(0, AudioSpectrumFrame.BAND_COUNT - 1)]
        val barH = (band * maxBarH).coerceAtLeast(6f)
        val x = startX + i * totalStep + (totalStep - barW) * 0.5f

        // Soft neon halo behind loud bars
        if (band > 0.38f) {
            drawRoundRect(
                color = Color(0xFF38BDF8).copy(alpha = (band - 0.3f) * 0.32f),
                topLeft = Offset(x - 4f, floorY - barH - 4f),
                size = Size(barW + 8f, barH + 4f),
                cornerRadius = CornerRadius(6f, 6f),
                blendMode = BlendMode.Plus,
            )
        }
        // Main crisp bar
        drawRoundRect(
            brush = barBrush,
            topLeft = Offset(x, floorY - barH),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(5f, 5f),
        )
        // Floating white-hot peak cap
        val capY = floorY - (state.peakCaps[i] * maxBarH).coerceAtLeast(8f) - 5f
        drawRoundRect(
            color = Color(0xFFE0FFFF).copy(alpha = 0.92f),
            topLeft = Offset(x, capY),
            size = Size(barW, 3.8f),
            cornerRadius = CornerRadius(2f, 2f),
            blendMode = BlendMode.Plus,
        )
        // Glossy floor reflection
        drawRoundRect(
            brush = reflectBrush,
            topLeft = Offset(x, floorY + 2f),
            size = Size(barW, barH * 0.38f),
            cornerRadius = CornerRadius(4f, 4f),
        )
    }
}

/**
 * Scheme 8: Kvantový tunel (Energy Vortex)
 * Rotating luminous geometric polygon tunnel rushing toward the viewer on the beat.
 */
internal fun DrawScope.drawQuantumTunnelScheme(
    time: Float,
    frame: AudioSpectrumFrame,
    state: VisualizerStateB,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.44f
    val maxR = max(w, h) * 0.65f

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF1D1040), Color(0xFF0A081E), Color(0xFF02030A)),
            center = Offset(cx, cy),
            radius = maxR * 1.1f,
        ),
    )

    val layers = 11
    val sides = 6
    val speed = 0.42f + frame.energy * 0.72f + frame.bass * 0.45f

    for (l in 0 until layers) {
        val raw = ((l.toFloat() / layers) + (time * speed) % 1f) % 1f
        // Perspective exponential zoom
        val radius = (raw * raw) * maxR + 18f
        val alpha = sin(raw * PI).toFloat().coerceIn(0f, 1f) * (0.55f + frame.energy * 0.45f)
        val rot = time * 18f + l * 14f + frame.mid * 24f
        val col = when (l % 3) {
            0 -> Color(0xFF00E5FF)
            1 -> Color(0xFF8B5CF6)
            else -> Color(0xFFFF4D6D)
        }
        val path = state.polyPath
        path.reset()
        for (s in 0 until sides) {
            val ang = (2.0 * PI * s / sides)
            val wobble = 1f + frame.bands[(s * 6 + l * 2) % AudioSpectrumFrame.BAND_COUNT] * 0.16f
            val px = cx + (cos(ang) * radius * wobble).toFloat()
            val py = cy + (sin(ang) * radius * wobble).toFloat()
            if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        rotate(degrees = rot, pivot = Offset(cx, cy)) {
            drawPath(
                path = path,
                color = col.copy(alpha = alpha * 0.35f),
                style = Stroke(width = 7f + frame.beatPulse * 5f),
                blendMode = BlendMode.Plus,
            )
            drawPath(
                path = path,
                color = col.copy(alpha = alpha),
                style = Stroke(width = 2.2f + raw * 2.5f),
            )
        }
    }

    // Blazing vortex core
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.65f + frame.beatPulse * 0.35f), Color(0xFF6366F1).copy(alpha = 0.3f), Color.Transparent),
            center = Offset(cx, cy),
            radius = min(w, h) * (0.09f + frame.beatPulse * 0.08f),
        ),
        radius = min(w, h) * (0.09f + frame.beatPulse * 0.08f),
        center = Offset(cx, cy),
        blendMode = BlendMode.Plus,
    )
}

/**
 * Scheme 9: Fotonový proud (Lissajous / Plasma Flow)
 * Organic interwoven harmonic light ribbons & orbiting fireflies reacting to waveform and tones.
 */
internal fun DrawScope.drawPlasmaLissajousScheme(
    time: Float,
    frame: AudioSpectrumFrame,
    state: VisualizerStateB,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.44f
    val rx = min(w, h) * (0.34f + frame.bass * 0.12f)
    val ry = min(w, h) * (0.28f + frame.mid * 0.10f)

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF141736), Color(0xFF070917), Color(0xFF020309)),
            center = Offset(cx, cy),
            radius = max(w, h) * 0.85f,
        ),
    )

    // First glowing harmonic Lissajous ribbon
    val pts = 110
    state.lissajousPath.reset()
    state.lissajousPath2.reset()
    val a = 3f + frame.bass * 0.5f
    val b = 2f + frame.mid * 0.4f
    for (i in 0..pts) {
        val t = (i.toFloat() / pts) * (2f * PI.toFloat())
        val wave = frame.waveform[i % AudioSpectrumFrame.WAVE_COUNT] * min(w, h) * 0.06f
        val x1 = cx + sin(a * t + time * 0.8f) * (rx + wave)
        val y1 = cy + sin(b * t + time * 0.55f) * (ry + wave * 0.6f)
        val x2 = cx + cos(b * t - time * 0.65f) * (rx * 0.78f - wave * 0.6f)
        val y2 = cy + sin((a + 1f) * t + time * 0.9f) * (ry * 0.86f + wave * 0.7f)
        if (i == 0) {
            state.lissajousPath.moveTo(x1, y1)
            state.lissajousPath2.moveTo(x2, y2)
        } else {
            state.lissajousPath.lineTo(x1, y1)
            state.lissajousPath2.lineTo(x2, y2)
        }
    }

    drawPath(
        path = state.lissajousPath,
        brush = Brush.sweepGradient(
            colors = listOf(Color(0xFF00F0FF), Color(0xFF3B82F6), Color(0xFFA855F7), Color(0xFFFF5A5F), Color(0xFF00F0FF)),
            center = Offset(cx, cy),
        ),
        style = Stroke(width = 11f + frame.beatPulse * 8f, cap = StrokeCap.Round),
        alpha = 0.28f + frame.energy * 0.25f,
        blendMode = BlendMode.Plus,
    )
    drawPath(
        path = state.lissajousPath,
        brush = Brush.sweepGradient(
            colors = listOf(Color(0xFF7CE8FF), Color(0xFF93C5FD), Color(0xFFD8B4FE), Color(0xFFFF9FB2), Color(0xFF7CE8FF)),
            center = Offset(cx, cy),
        ),
        style = Stroke(width = 2.8f + frame.bass * 1.8f, cap = StrokeCap.Round),
    )

    drawPath(
        path = state.lissajousPath2,
        color = Color(0xFF22C58B).copy(alpha = 0.26f + frame.mid * 0.28f),
        style = Stroke(width = 8f + frame.beatPulse * 5f, cap = StrokeCap.Round),
        blendMode = BlendMode.Plus,
    )
    drawPath(
        path = state.lissajousPath2,
        color = Color(0xFF6EE7B7).copy(alpha = 0.85f),
        style = Stroke(width = 2.0f, cap = StrokeCap.Round),
    )

    // Dancing luminous fireflies
    val minDim = min(w, h)
    for (f in state.fireflies) {
        val rr = f.radius * minDim * (1f + frame.bass * 0.35f + frame.beatPulse * 0.22f)
        val fx = cx + cos(f.angle) * rr * 1.15f
        val fy = cy + sin(f.angle * 1.25f) * rr * 0.82f
        val r = f.size * (1f + frame.treble * 0.9f)
        drawCircle(
            color = f.color.copy(alpha = 0.35f + frame.energy * 0.35f),
            radius = r * 2.4f,
            center = Offset(fx, fy),
            blendMode = BlendMode.Plus,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = r * 0.65f,
            center = Offset(fx, fy),
            blendMode = BlendMode.Plus,
        )
    }
}
