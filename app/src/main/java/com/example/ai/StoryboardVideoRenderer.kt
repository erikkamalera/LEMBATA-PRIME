package com.example.ai

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import com.example.media.EditorAspectRatio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

private const val TAG = "StoryboardVideoRenderer"

data class StoryboardRenderInput(
    val bitmap: Bitmap,
    val durationSec: Int,
    val cameraMotion: StoryboardCameraMotion,
    val overlayText: String
)

data class KenBurnsTransform(
    val scale: Float,
    val panXFrac: Float,
    val panYFrac: Float
)

data class StoryboardRenderResult(
    val uri: Uri,
    val fileName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int
)

/**
 * Real on-device H.264 MP4 storyboard video renderer using MediaCodec + MediaMuxer.
 * Turns generated AI scene Bitmaps into a genuine playable .mp4 with smooth Ken Burns
 * motion, crossfade transitions between scenes, and high-contrast overlay captions.
 */
object StoryboardVideoRenderer {

    private const val MIME_AVC = "video/avc"
    private const val FPS = 24
    private const val BITRATE = 3_200_000
    private const val CROSSFADE_SEC = 0.45f

    /** Pure math helper (directly unit-testable) for smooth eased Ken Burns motion. */
    fun computeKenBurnsTransform(motion: StoryboardCameraMotion, progress: Float): KenBurnsTransform {
        val p = progress.coerceIn(0f, 1f)
        val eased = p * p * (3f - 2f * p) // smoothstep
        return when (motion) {
            StoryboardCameraMotion.ZOOM_IN -> KenBurnsTransform(
                scale = 1.0f + 0.14f * eased,
                panXFrac = 0f,
                panYFrac = -0.01f * eased
            )
            StoryboardCameraMotion.ZOOM_OUT -> KenBurnsTransform(
                scale = 1.14f - 0.14f * eased,
                panXFrac = 0f,
                panYFrac = 0.01f * (1f - eased)
            )
            StoryboardCameraMotion.PAN_LEFT -> KenBurnsTransform(
                scale = 1.12f,
                panXFrac = 0.045f - 0.09f * eased,
                panYFrac = 0f
            )
            StoryboardCameraMotion.PAN_RIGHT -> KenBurnsTransform(
                scale = 1.12f,
                panXFrac = -0.045f + 0.09f * eased,
                panYFrac = 0f
            )
            StoryboardCameraMotion.STATIC_SOFT -> KenBurnsTransform(
                scale = 1.02f + 0.03f * eased,
                panXFrac = 0f,
                panYFrac = 0f
            )
        }
    }

    suspend fun renderStoryboardToMp4(
        context: Context,
        scenes: List<StoryboardRenderInput>,
        ratio: EditorAspectRatio,
        projectTitle: String,
        onProgress: (Float, String) -> Unit
    ): Result<StoryboardRenderResult> = withContext(Dispatchers.IO) {
        if (scenes.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Minimal 1 adegan bergambar diperlukan untuk merakit video MP4."))
        }
        val (width, height) = computeAlignedMp4Dimensions(ratio.ratio)
        val safeTitle = projectTitle.replace(Regex("[^A-Za-z0-9_]+"), "_").trim('_').take(24).ifEmpty { "AI_Story" }
        val fileName = "${safeTitle}_${System.currentTimeMillis()}.mp4"
        val tempFile = File(context.cacheDir, fileName)

        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1
        var frameBmp: Bitmap? = null
        var pixels: IntArray? = null

        try {
            val totalFrames = scenes.sumOf { (it.durationSec.coerceIn(2, 10) * FPS) }.coerceAtLeast(FPS)
            val totalDurationMs = (totalFrames * 1000L) / FPS

            val format = MediaFormat.createVideoFormat(MIME_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, BITRATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }

            val activeCodec = MediaCodec.createEncoderByType(MIME_AVC)
            codec = activeCodec
            activeCodec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            activeCodec.start()

            val activeMuxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = activeMuxer
            val bufferInfo = MediaCodec.BufferInfo()

            frameBmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(frameBmp)
            pixels = IntArray(width * height)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val fadePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = (width * 0.052f).coerceIn(26f, 44f)
                setShadowLayer(8f, 0f, 3f, Color.argb(210, 0, 0, 0))
            }
            val captionBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(150, 6, 12, 34)
            }

            val crossfadeFrames = (CROSSFADE_SEC * FPS).roundToInt().coerceAtLeast(4)
            var globalFrame = 0

            fun drainEncoder(endOfStream: Boolean) {
                var emptyTries = 0
                val maxEosEmptyTries = 250 // ~2.5s cap so buggy encoders cannot hang indefinitely
                while (true) {
                    val outIdx = activeCodec.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                            emptyTries++
                            if (emptyTries >= maxEosEmptyTries) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (muxerStarted) throw IllegalStateException("Format output encoder berubah dua kali.")
                            trackIndex = activeMuxer.addTrack(activeCodec.outputFormat)
                            activeMuxer.start()
                            muxerStarted = true
                            emptyTries = 0
                        }
                        outIdx >= 0 -> {
                            emptyTries = 0
                            val encoded = activeCodec.getOutputBuffer(outIdx)
                            if (encoded != null && bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && muxerStarted) {
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                activeMuxer.writeSampleData(trackIndex, encoded, bufferInfo)
                            }
                            activeCodec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                        else -> break
                    }
                }
            }

            for ((sceneIdx, scene) in scenes.withIndex()) {
                val sceneFrames = (scene.durationSec.coerceIn(2, 10) * FPS)
                val nextScene = scenes.getOrNull(sceneIdx + 1)
                for (f in 0 until sceneFrames) {
                    coroutineContext.ensureActive()
                    val progress = if (sceneFrames > 1) f.toFloat() / (sceneFrames - 1) else 1f
                    canvas.drawColor(Color.BLACK)

                    // Draw main scene with smooth Ken Burns zoom/pan
                    drawKenBurnsBitmap(canvas, scene.bitmap, width, height, scene.cameraMotion, progress, 255, paint)

                    // Smooth crossfade into the next scene during the tail window
                    if (nextScene != null && f >= sceneFrames - crossfadeFrames) {
                        val fadeT = ((f - (sceneFrames - crossfadeFrames) + 1).toFloat() / crossfadeFrames).coerceIn(0f, 1f)
                        fadePaint.alpha = (fadeT * 255f).roundToInt().coerceIn(0, 255)
                        drawKenBurnsBitmap(canvas, nextScene.bitmap, width, height, nextScene.cameraMotion, 0f, fadePaint.alpha, fadePaint)
                    }

                    // Crisp high-contrast caption overlay
                    if (scene.overlayText.isNotBlank()) {
                        drawOverlayCaption(canvas, scene.overlayText, width, height, captionPaint, captionBgPaint)
                    }

                    // Feed frame into MediaCodec
                    val inputIdx = activeCodec.dequeueInputBuffer(15_000L)
                    if (inputIdx < 0) {
                        drainEncoder(false)
                        continue
                    }
                    val ptsUs = (globalFrame * 1_000_000L) / FPS
                    frameBmp.getPixels(pixels, 0, width, 0, 0, width, height)

                    val image: Image? = runCatching { activeCodec.getInputImage(inputIdx) }.getOrNull()
                    if (image != null) {
                        fillYuv420ImageFromArgb(image, pixels, width, height)
                        activeCodec.queueInputBuffer(inputIdx, 0, width * height * 3 / 2, ptsUs, 0)
                    } else {
                        val buf: ByteBuffer = activeCodec.getInputBuffer(inputIdx)
                            ?: throw IllegalStateException("Buffer input encoder video tidak tersedia.")
                        buf.clear()
                        val requiredBytes = width * height * 3 / 2
                        if (buf.remaining() < requiredBytes) {
                            throw IllegalStateException("Kapasitas buffer encoder terlalu kecil ($requiredBytes byte dibutuhkan).")
                        }
                        fillI420BufferFromArgb(buf, pixels, width, height)
                        activeCodec.queueInputBuffer(inputIdx, 0, requiredBytes, ptsUs, 0)
                    }
                    drainEncoder(false)
                    globalFrame++

                    if (globalFrame % 6 == 0 || globalFrame == totalFrames) {
                        val pct = (globalFrame.toFloat() / totalFrames).coerceIn(0f, 0.96f)
                        onProgress(pct, "Merakit adegan ${sceneIdx + 1}/${scenes.size} (${(pct * 100).roundToInt()}%)")
                    }
                }
            }

            // Signal EOS and drain remaining packets
            val eosIdx = activeCodec.dequeueInputBuffer(15_000L)
            if (eosIdx >= 0) {
                val endPtsUs = (globalFrame * 1_000_000L) / FPS
                activeCodec.queueInputBuffer(eosIdx, 0, 0, endPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            drainEncoder(true)

            runCatching { activeCodec.stop() }
            runCatching { activeCodec.release() }
            codec = null
            if (muxerStarted) {
                runCatching { activeMuxer.stop() }
            }
            runCatching { activeMuxer.release() }
            muxer = null

            if (!tempFile.exists() || tempFile.length() < 1024L) {
                throw IllegalStateException("File MP4 hasil render kosong atau rusak.")
            }

            onProgress(0.98f, "Menyimpan MP4 ke galeri...")
            val savedUri = saveMp4ToMediaStore(context, tempFile, fileName)
            onProgress(1f, "Selesai!")
            Result.success(
                StoryboardRenderResult(
                    uri = savedUri,
                    fileName = fileName,
                    durationMs = totalDurationMs,
                    width = width,
                    height = height
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Storyboard MP4 render failed", e)
            Result.failure(e)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            frameBmp?.recycle()
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    private fun drawKenBurnsBitmap(
        canvas: Canvas,
        bmp: Bitmap,
        canvasW: Int,
        canvasH: Int,
        motion: StoryboardCameraMotion,
        progress: Float,
        alpha: Int,
        paint: Paint
    ) {
        if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return
        val tf = computeKenBurnsTransform(motion, progress)
        val bmpRatio = bmp.width.toFloat() / bmp.height.toFloat()
        val dstRatio = canvasW.toFloat() / canvasH.toFloat()

        // Center-crop source rect to match target aspect ratio cleanly without distortion
        val baseSrcW: Float
        val baseSrcH: Float
        if (bmpRatio > dstRatio) {
            baseSrcH = bmp.height.toFloat()
            baseSrcW = baseSrcH * dstRatio
        } else {
            baseSrcW = bmp.width.toFloat()
            baseSrcH = baseSrcW / dstRatio
        }
        val cropW = (baseSrcW / tf.scale).coerceIn(1f, bmp.width.toFloat())
        val cropH = (baseSrcH / tf.scale).coerceIn(1f, bmp.height.toFloat())
        val maxShiftX = (bmp.width - cropW) / 2f
        val maxShiftY = (bmp.height - cropH) / 2f
        val centerX = bmp.width / 2f + tf.panXFrac * bmp.width
        val centerY = bmp.height / 2f + tf.panYFrac * bmp.height
        val left = (centerX - cropW / 2f).coerceIn(0f, (bmp.width - cropW).coerceAtLeast(0f))
        val top = (centerY - cropH / 2f).coerceIn(0f, (bmp.height - cropH).coerceAtLeast(0f))
        // Suppress unused warnings if maxShift used only conceptually
        @Suppress("UNUSED_EXPRESSION") maxShiftX + maxShiftY

        paint.alpha = alpha
        val srcRect = Rect(left.roundToInt(), top.roundToInt(), (left + cropW).roundToInt(), (top + cropH).roundToInt())
        val dstRect = Rect(0, 0, canvasW, canvasH)
        canvas.drawBitmap(bmp, srcRect, dstRect, paint)
    }

    @Suppress("DEPRECATION")
    private fun drawOverlayCaption(
        canvas: Canvas,
        text: String,
        canvasW: Int,
        canvasH: Int,
        textPaint: TextPaint,
        bgPaint: Paint
    ) {
        val maxTextW = (canvasW * 0.84f).roundToInt().coerceAtLeast(100)
        val layout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, textPaint, maxTextW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(3)
                .setIncludePad(false)
                .build()
        } else {
            StaticLayout(text, textPaint, maxTextW, Layout.Alignment.ALIGN_CENTER, 1.15f, 0f, false)
        }
        val padH = 26f
        val padV = 16f
        val blockW = maxTextW.toFloat() + padH * 2f
        val blockH = layout.height.toFloat() + padV * 2f
        val left = (canvasW - blockW) / 2f
        val bottom = canvasH * 0.88f
        val top = bottom - blockH

        canvas.drawRoundRect(RectF(left, top, left + blockW, bottom), 22f, 22f, bgPaint)
        canvas.save()
        canvas.translate((canvasW - maxTextW) / 2f, top + padV)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun fillYuv420ImageFromArgb(image: Image, argb: IntArray, width: Int, height: Int) {
        val planes = image.planes
        val yBuf = planes[0].buffer
        val uBuf = planes[1].buffer
        val vBuf = planes[2].buffer
        val yRowStride = planes[0].rowStride
        val yPixStride = planes[0].pixelStride
        val uvRowStride = planes[1].rowStride
        val uvPixStride = planes[1].pixelStride

        for (y in 0 until height) {
            val rowOffset = y * width
            val yBase = y * yRowStride
            val uvBase = (y / 2) * uvRowStride
            for (x in 0 until width) {
                val c = argb[rowOffset + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val yVal = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
                yBuf.put(yBase + x * yPixStride, yVal.toByte())
                if ((y and 1) == 0 && (x and 1) == 0) {
                    val uVal = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val vVal = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val uvPos = uvBase + (x / 2) * uvPixStride
                    if (uvPos < uBuf.capacity()) uBuf.put(uvPos, uVal.toByte())
                    if (uvPos < vBuf.capacity()) vBuf.put(uvPos, vVal.toByte())
                }
            }
        }
    }

    private fun fillI420BufferFromArgb(buf: ByteBuffer, argb: IntArray, width: Int, height: Int) {
        val frameSize = width * height
        var yIdx = 0
        var uIdx = frameSize
        var vIdx = frameSize + frameSize / 4
        for (y in 0 until height) {
            for (x in 0 until width) {
                val c = argb[y * width + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val yVal = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
                buf.put(yIdx++, yVal.toByte())
                if ((y and 1) == 0 && (x and 1) == 0) {
                    val uVal = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val vVal = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    if (uIdx < buf.capacity()) buf.put(uIdx++, uVal.toByte())
                    if (vIdx < buf.capacity()) buf.put(vIdx++, vVal.toByte())
                }
            }
        }
    }

    fun saveBitmapPngToMediaStore(context: Context, bitmap: Bitmap, titlePrefix: String): Uri {
        val safePrefix = titlePrefix.replace(Regex("[^A-Za-z0-9_]+"), "_").trim('_').take(20).ifEmpty { "AI_Scene" }
        val fileName = "${safePrefix}_${System.currentTimeMillis()}.png"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LEMBATA_AI")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Gagal membuat entri gambar di MediaStore.")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)) {
                    throw IllegalStateException("Gagal menulis PNG.")
                }
            } ?: throw IllegalStateException("Tidak dapat membuka OutputStream gambar.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            return uri
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }

    fun saveMp4ToMediaStore(context: Context, sourceFile: File, fileName: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/LEMBATA_EDIT")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Gagal membuat entri video di MediaStore.")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { inp -> inp.copyTo(out) }
            } ?: throw IllegalStateException("Tidak dapat membuka OutputStream video.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            return uri
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }
}
