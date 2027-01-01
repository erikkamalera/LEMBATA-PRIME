package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight in-memory LRU cache (capped at ~8 MB) for decoded video frame previews.
 * Works reliably across Android 7.0 (API 24) through Android 16+ without extra heavy decoders.
 */
internal object VideoThumbCache {
    private const val MAX_BYTES = 8 * 1024 * 1024
    private val cache = object : LruCache<String, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(uri: String): Bitmap? {
        val bmp = cache.get(uri) ?: return null
        if (bmp.isRecycled) {
            cache.remove(uri)
            return null
        }
        return bmp
    }

    fun put(uri: String, bitmap: Bitmap) {
        if (!bitmap.isRecycled && bitmap.byteCount <= MAX_BYTES / 4) cache.put(uri, bitmap)
    }

    fun clear() {
        cache.evictAll()
    }
}

private suspend fun extractVideoThumbnail(context: Context, uriString: String): Bitmap? =
    withContext(Dispatchers.IO) {
        VideoThumbCache.get(uriString)?.let { return@withContext it }
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null

        // Fast native OS thumbnail loader (API 29+)
        val osThumb = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                context.contentResolver.loadThumbnail(uri, Size(360, 220), null)
            }.getOrNull()
        } else null

        val bitmap = osThumb ?: runCatching {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(context, uri)
                val frame = mmr.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: mmr.frameAtTime
                frame?.let { src ->
                    val maxW = 360
                    if (src.width > maxW) {
                        val targetH = (src.height.toFloat() * maxW / src.width).toInt().coerceAtLeast(1)
                        Bitmap.createScaledBitmap(src, maxW, targetH, true).also {
                            if (it !== src) src.recycle()
                        }
                    } else src
                }
            } finally {
                runCatching { mmr.release() }
            }
        }.getOrNull()

        if (bitmap != null) VideoThumbCache.put(uriString, bitmap)
        bitmap
    }

@Composable
fun VideoThumbnailImage(
    videoUri: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    var bitmap by remember(videoUri) { mutableStateOf(VideoThumbCache.get(videoUri)) }

    LaunchedEffect(videoUri) {
        if (bitmap == null) {
            bitmap = extractVideoThumbnail(context, videoUri)
        }
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        val current = bitmap
        if (current != null && !current.isRecycled) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale
            )
        } else {
            Icon(
                imageVector = Icons.Default.VideoLibrary,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}
