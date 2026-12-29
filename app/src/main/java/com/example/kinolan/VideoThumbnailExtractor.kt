package com.example.kinolan

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Concurrency-limited video thumbnail extractor per KinoLAN stability rules:
 * - Semaphore(1) to prevent overloading hardware decoders
 * - Scaled down to max 320x180
 * - Pauses automatically when isPlaybackActive == true
 */
object VideoThumbnailExtractor {
    private val decodeSemaphore = Semaphore(1)
    private val cache = object : LinkedHashMap<String, Bitmap>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > 36
    }

    @Volatile
    var isPlaybackActive: Boolean = false

    suspend fun getThumbnail(mediaUrl: String): Bitmap? = withContext(Dispatchers.IO) {
        if (isPlaybackActive) return@withContext null
        synchronized(cache) {
            cache[mediaUrl]?.let { if (!it.isRecycled) return@withContext it }
        }
        decodeSemaphore.withPermit {
            if (isPlaybackActive) return@withPermit null
            val bmp = runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    if (mediaUrl.startsWith("http://") || mediaUrl.startsWith("https://")) {
                        retriever.setDataSource(mediaUrl, HashMap())
                    } else {
                        retriever.setDataSource(mediaUrl)
                    }
                    val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(3_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 320, 180)
                    } else {
                        val raw = retriever.getFrameAtTime(3_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        if (raw != null) {
                            val scaled = Bitmap.createScaledBitmap(raw, 320, 180, true)
                            if (scaled !== raw) raw.recycle()
                            scaled
                        } else null
                    }
                    frame
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull()

            if (bmp != null) {
                synchronized(cache) { cache[mediaUrl] = bmp }
            }
            bmp
        }
    }
}
