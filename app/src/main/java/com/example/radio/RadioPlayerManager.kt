package com.example.radio

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.kinolan.KinoNetwork
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class RadioPlaybackState(
    val station: RadioStation? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val nowPlayingTitle: String = "",
    val volumePct: Int = 100,
    val error: String? = null,
)

/**
 * Lightweight ExoPlayer-based online radio stream controller supporting MP3, AAC, Icecast/SHOUTcast, and HLS.
 * Shares KinoNetwork.okHttpClient connection pool and attaches LoudnessEnhancer only above 100%.
 */
@OptIn(UnstableApi::class)
class RadioPlayerManager(private val context: Context) {
    private val _state = MutableStateFlow(RadioPlaybackState())
    val state: StateFlow<RadioPlaybackState> = _state.asStateFlow()

    val spectrumAnalyzer = AudioSpectrumAnalyzer()

    private var player: ExoPlayer? = null
    private var loudness: LoudnessEnhancer? = null

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(8_000, 30_000, 1_500, 3_000)
            .build()
        val dataSourceFactory = OkHttpDataSource.Factory(KinoNetwork.okHttpClient)
            .setUserAgent("RunFlow/1.0 (Android)")
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // Tap decoded PCM directly from the radio stream for 100% real-time visualization (no RECORD_AUDIO needed)
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(TeeAudioProcessor(spectrumAnalyzer)))
                    .build()
            }
        }.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

        val exo = ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                _state.update {
                    it.copy(
                        isPlaying = exo.isPlaying,
                        isBuffering = playbackState == Player.STATE_BUFFERING,
                    )
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update {
                    it.copy(
                        isPlaying = isPlaying,
                        isBuffering = exo.playbackState == Player.STATE_BUFFERING,
                    )
                }
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                val trackTitle = mediaMetadata.title?.toString()?.trim().orEmpty()
                val artist = mediaMetadata.artist?.toString()?.trim().orEmpty()
                val combined = listOf(artist, trackTitle).filter { it.isNotEmpty() }.joinToString(" — ")
                if (combined.isNotBlank()) {
                    _state.update { it.copy(nowPlayingTitle = combined) }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        error = "Stream se nepodařilo přehrát (${error.errorCodeName}).",
                    )
                }
            }
        })
        applyVolume(exo, _state.value.volumePct)
        player = exo
        return exo
    }

    fun play(station: RadioStation) {
        val exo = ensurePlayer()
        _state.update {
            it.copy(
                station = station,
                isPlaying = false,
                isBuffering = true,
                nowPlayingTitle = "",
                error = null,
            )
        }
        exo.setMediaItem(MediaItem.fromUri(station.streamUrl))
        exo.prepare()
        exo.playWhenReady = true
    }

    fun togglePlayPause() {
        val current = _state.value
        val station = current.station ?: return
        val exo = player
        if (exo == null || current.error != null) {
            play(station)
            return
        }
        if (exo.isPlaying || exo.playbackState == Player.STATE_BUFFERING) {
            exo.pause()
        } else {
            if (exo.playbackState == Player.STATE_IDLE) {
                exo.setMediaItem(MediaItem.fromUri(station.streamUrl))
                exo.prepare()
            }
            exo.play()
        }
    }

    fun stop() {
        player?.stop()
        player?.clearMediaItems()
        spectrumAnalyzer.reset()
        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                nowPlayingTitle = "",
                error = null,
            )
        }
    }

    fun setVolumePct(pct: Int) {
        val clamped = pct.coerceIn(0, 200)
        _state.update { it.copy(volumePct = clamped) }
        player?.let { applyVolume(it, clamped) }
    }

    private fun applyVolume(exo: ExoPlayer, pct: Int) {
        exo.volume = (pct.coerceAtMost(100) / 100f)
        runCatching {
            val session = exo.audioSessionId
            if (session != C.AUDIO_SESSION_ID_UNSET && session != 0) {
                if (pct > 100) {
                    val le = loudness ?: LoudnessEnhancer(session).also { loudness = it }
                    le.setTargetGain(((pct - 100) * 10).coerceIn(0, 1500))
                    le.enabled = true
                } else {
                    loudness?.enabled = false
                }
            }
        }
    }

    fun release() {
        spectrumAnalyzer.reset()
        runCatching { loudness?.release() }
        loudness = null
        player?.release()
        player = null
    }
}
