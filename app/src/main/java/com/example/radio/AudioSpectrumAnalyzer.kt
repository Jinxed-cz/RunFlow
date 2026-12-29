package com.example.radio

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Thread-safe snapshot of real-time decoded PCM audio features read directly from ExoPlayer.
 * Zero RECORD_AUDIO permission required because samples come straight from the radio stream decoder.
 */
class AudioSpectrumFrame {
    val bands = FloatArray(BAND_COUNT)
    val waveform = FloatArray(WAVE_COUNT)
    var bass: Float = 0f
    var mid: Float = 0f
    var treble: Float = 0f
    var energy: Float = 0f
    var beatPulse: Float = 0f
    var hasSignal: Boolean = false

    companion object {
        const val BAND_COUNT = 48
        const val WAVE_COUNT = 64
    }
}

/**
 * Real-time Radix-2 FFT + energy/beat extractor hooked into ExoPlayer via TeeAudioProcessor.
 * All audio-thread work is allocation-free after initialization so radio playback never glitches.
 */
@UnstableApi
class AudioSpectrumAnalyzer : TeeAudioProcessor.AudioBufferSink {

    private val lock = Any()
    private var sampleRate = 44100
    private var channelCount = 2
    private var encoding = C.ENCODING_PCM_16BIT

    private val fftSize = 256
    private val ringBuffer = FloatArray(fftSize)
    private var ringWritePos = 0
    private var samplesSinceFft = 0
    private val fftHop = 192

    // Reusable DSP scratch buffers (zero allocations on audio thread)
    private val window = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }
    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)
    private val magnitudes = FloatArray(fftSize / 2)
    private val rawBands = FloatArray(AudioSpectrumFrame.BAND_COUNT)
    private val rawWave = FloatArray(AudioSpectrumFrame.WAVE_COUNT)

    // Published latest values (guarded briefly by lock)
    private val pubBands = FloatArray(AudioSpectrumFrame.BAND_COUNT)
    private val pubWave = FloatArray(AudioSpectrumFrame.WAVE_COUNT)
    private var pubBass = 0f
    private var pubMid = 0f
    private var pubTreble = 0f
    private var pubEnergy = 0f
    private var pubBeat = 0f
    private var lastFrameNanos = 0L

    // Adaptive gain & beat tracking
    private var rollingPeak = 0.08f
    private var avgBass = 0.05f
    private var beatCooldownFrames = 0

    // Precomputed logarithmic FFT bin ranges for 48 spectrum bands
    private val bandStartBins = IntArray(AudioSpectrumFrame.BAND_COUNT)
    private val bandEndBins = IntArray(AudioSpectrumFrame.BAND_COUNT)

    init {
        recomputeBins(sampleRate)
    }

    private fun recomputeBins(sr: Int) {
        val minFreq = 45.0
        val maxFreq = (sr * 0.44).coerceAtLeast(4000.0)
        val half = fftSize / 2
        val binHz = sr.toDouble() / fftSize.toDouble()
        for (b in 0 until AudioSpectrumFrame.BAND_COUNT) {
            val f0 = minFreq * (maxFreq / minFreq).pow(b.toDouble() / AudioSpectrumFrame.BAND_COUNT)
            val f1 = minFreq * (maxFreq / minFreq).pow((b + 1).toDouble() / AudioSpectrumFrame.BAND_COUNT)
            val i0 = (f0 / binHz).toInt().coerceIn(1, half - 1)
            val i1 = (f1 / binHz).toInt().coerceIn(i0, half - 1)
            bandStartBins[b] = i0
            bandEndBins[b] = i1
        }
    }

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        synchronized(lock) {
            this.sampleRate = sampleRateHz.coerceAtLeast(8000)
            this.channelCount = channelCount.coerceAtLeast(1)
            this.encoding = encoding
            recomputeBins(this.sampleRate)
            ringWritePos = 0
            samplesSinceFft = 0
        }
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        if (!buffer.hasRemaining()) return
        val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val ch = channelCount
        if (encoding == C.ENCODING_PCM_16BIT) {
            val shortCount = dup.remaining() / 2
            val frameCount = shortCount / ch
            if (frameCount <= 0) return
            val invScale = 1f / 32768f
            for (f in 0 until frameCount) {
                var sum = 0f
                for (c in 0 until ch) {
                    if (dup.remaining() < 2) break
                    sum += dup.short * invScale
                }
                pushSample(sum / ch)
            }
        } else if (encoding == C.ENCODING_PCM_FLOAT) {
            val floatCount = dup.remaining() / 4
            val frameCount = floatCount / ch
            if (frameCount <= 0) return
            for (f in 0 until frameCount) {
                var sum = 0f
                for (c in 0 until ch) {
                    if (dup.remaining() < 4) break
                    sum += dup.float
                }
                pushSample((sum / ch).coerceIn(-1f, 1f))
            }
        }
    }

    private fun pushSample(sample: Float) {
        ringBuffer[ringWritePos] = sample
        ringWritePos = (ringWritePos + 1) % fftSize
        samplesSinceFft++
        if (samplesSinceFft >= fftHop) {
            samplesSinceFft = 0
            processFft()
        }
    }

    private fun processFft() {
        var rmsAcc = 0f
        var pos = ringWritePos
        for (i in 0 until fftSize) {
            val s = ringBuffer[pos]
            pos = (pos + 1) % fftSize
            rmsAcc += s * s
            real[i] = s * window[i]
            imag[i] = 0f
        }
        val rms = sqrt(rmsAcc / fftSize)

        // Downsample 256 -> 64 waveform samples
        val step = fftSize / AudioSpectrumFrame.WAVE_COUNT
        var wPos = ringWritePos
        for (i in 0 until AudioSpectrumFrame.WAVE_COUNT) {
            rawWave[i] = ringBuffer[wPos]
            wPos = (wPos + step) % fftSize
        }

        // In-place iterative Radix-2 Cooley-Tukey FFT
        fftInPlace(real, imag)

        val half = fftSize / 2
        val norm = 2f / fftSize
        var frameMax = 0.001f
        for (i in 1 until half) {
            val mag = hypot(real[i], imag[i]) * norm
            magnitudes[i] = mag
            if (mag > frameMax) frameMax = mag
        }

        // Smooth AGC (adapts swiftly to louder tracks, drifts down gently on softer tracks)
        rollingPeak = if (frameMax > rollingPeak) {
            rollingPeak * 0.65f + frameMax * 0.35f
        } else {
            (rollingPeak * 0.992f + frameMax * 0.008f).coerceAtLeast(0.025f)
        }
        val agcScale = 1f / rollingPeak

        // Map to 48 logarithmic bands with gentle perceptual tilt (lifts highs slightly)
        var bassAcc = 0f
        var midAcc = 0f
        var trebAcc = 0f
        for (b in 0 until AudioSpectrumFrame.BAND_COUNT) {
            val i0 = bandStartBins[b]
            val i1 = bandEndBins[b]
            var peak = 0f
            for (k in i0..i1) {
                if (magnitudes[k] > peak) peak = magnitudes[k]
            }
            val tilt = 0.78f + (b.toFloat() / AudioSpectrumFrame.BAND_COUNT) * 0.75f
            val linear = (peak * agcScale * tilt).coerceAtLeast(0f)
            // Soft logarithmic compression for musical feel
            val compressed = (ln(1f + linear * 5.2f) / ln(6.2f)).coerceIn(0f, 1f)
            rawBands[b] = compressed
            when {
                b < 11 -> bassAcc += compressed
                b < 30 -> midAcc += compressed
                else -> trebAcc += compressed
            }
        }

        val bass = (bassAcc / 11f).coerceIn(0f, 1f)
        val mid = (midAcc / 19f).coerceIn(0f, 1f)
        val treble = (trebAcc / 18f).coerceIn(0f, 1f)
        val energy = (20f * log10(rms.coerceAtLeast(0.0005f)) + 52f) / 48f
        val normEnergy = energy.coerceIn(0f, 1f)

        // Real beat transient detection on bass spike
        avgBass = avgBass * 0.92f + bass * 0.08f
        var beat = 0f
        if (beatCooldownFrames > 0) beatCooldownFrames--
        if (bass > avgBass * 1.24f && bass > 0.22f && beatCooldownFrames == 0) {
            beat = ((bass - avgBass) * 3.8f + 0.45f).coerceIn(0.45f, 1f)
            beatCooldownFrames = 7
        }

        synchronized(lock) {
            System.arraycopy(rawBands, 0, pubBands, 0, AudioSpectrumFrame.BAND_COUNT)
            System.arraycopy(rawWave, 0, pubWave, 0, AudioSpectrumFrame.WAVE_COUNT)
            pubBass = bass
            pubMid = mid
            pubTreble = treble
            pubEnergy = normEnergy
            if (beat > pubBeat) pubBeat = beat else pubBeat *= 0.86f
            lastFrameNanos = System.nanoTime()
        }
    }

    private fun fftInPlace(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wlenRe = cos(ang).toFloat()
            val wlenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                val half = len shr 1
                for (k in 0 until half) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + half] * wRe - im[i + k + half] * wIm
                    val vIm = re[i + k + half] * wIm + im[i + k + half] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + half] = uRe - vRe
                    im[i + k + half] = uIm - vIm
                    val nextWRe = wRe * wlenRe - wIm * wlenIm
                    wIm = wRe * wlenIm + wIm * wlenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
    }

    /**
     * Smoothly interpolates the latest audio spectrum into [target] on the UI animation thread.
     * Zero allocations. Falls back to subtle ambient decay when paused or buffering.
     */
    fun readSmoothed(target: AudioSpectrumFrame, dtSec: Float, isPlaying: Boolean) {
        val now = System.nanoTime()
        val attack = (dtSec * 22f).coerceIn(0.20f, 0.72f)
        val release = (dtSec * 5.8f).coerceIn(0.06f, 0.30f)

        synchronized(lock) {
            val fresh = isPlaying && (now - lastFrameNanos) < 450_000_000L
            target.hasSignal = fresh
            if (fresh) {
                for (i in 0 until AudioSpectrumFrame.BAND_COUNT) {
                    val goal = pubBands[i]
                    val cur = target.bands[i]
                    target.bands[i] = cur + (goal - cur) * if (goal > cur) attack else release
                }
                for (i in 0 until AudioSpectrumFrame.WAVE_COUNT) {
                    val goal = (pubWave[i] * 2.4f).coerceIn(-1f, 1f)
                    val cur = target.waveform[i]
                    target.waveform[i] = cur + (goal - cur) * 0.45f
                }
                target.bass = smooth(target.bass, pubBass, attack, release)
                target.mid = smooth(target.mid, pubMid, attack, release)
                target.treble = smooth(target.treble, pubTreble, attack, release)
                target.energy = smooth(target.energy, pubEnergy, attack * 0.8f, release)
                target.beatPulse = if (pubBeat > target.beatPulse) {
                    pubBeat
                } else {
                    (target.beatPulse - dtSec * 2.6f).coerceAtLeast(0f)
                }
                pubBeat *= 0.84f
            } else {
                val decay = (1f - dtSec * 4.5f).coerceIn(0.75f, 0.96f)
                for (i in 0 until AudioSpectrumFrame.BAND_COUNT) target.bands[i] *= decay
                for (i in 0 until AudioSpectrumFrame.WAVE_COUNT) target.waveform[i] *= decay
                target.bass *= decay
                target.mid *= decay
                target.treble *= decay
                target.energy *= decay
                target.beatPulse *= decay
            }
        }
    }

    private fun smooth(cur: Float, goal: Float, attack: Float, release: Float): Float {
        return cur + (goal - cur) * if (goal > cur) attack else release
    }

    fun reset() {
        synchronized(lock) {
            pubBands.fill(0f)
            pubWave.fill(0f)
            pubBass = 0f
            pubMid = 0f
            pubTreble = 0f
            pubEnergy = 0f
            pubBeat = 0f
            lastFrameNanos = 0L
        }
    }
}
