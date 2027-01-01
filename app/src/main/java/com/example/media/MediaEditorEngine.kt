package com.example.media

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.core.database.MediaItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Lossless / Studio-grade Media Editor Engine supporting:
 * - Video Trim (lossless stream-copy MediaExtractor + MediaMuxer, preserving HD/4K quality & rotation)
 * - Video Merge (monotonic PTS concatenation via MediaMuxer for compatible clips)
 * - Audio Trim (all formats decoded cleanly to 44.1 kHz 16-bit Stereo WAV with smooth Fade-In/Out)
 * - Audio Merge (seamless sequential concatenation with optional equal-power crossfade & soft-clip limiter)
 *
 * Original source files are NEVER modified or deleted.
 */
data class VideoTrimSegment(
    val uri: String,
    val name: String,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val isMuted: Boolean = false
)

object MediaEditorEngine {

    private const val MUX_BUFFER_BYTES = 1024 * 1024 // 1 MB sample buffer

    private fun safeFileName(raw: String, fallbackPrefix: String, ext: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[/\\\\:*?\"<>|]"), "_")
            .ifBlank { "${fallbackPrefix}_${System.currentTimeMillis()}" }
        return if (cleaned.endsWith(".$ext", ignoreCase = true)) cleaned else "$cleaned.$ext"
    }

    private fun readVideoOrientationHint(context: Context, uri: Uri): Int {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        } catch (_: Throwable) {
            0
        } finally {
            runCatching { retriever.release() }
        }
    }

    private data class OutputTarget(
        val file: File,
        val mediaStoreUri: Uri?
    )

    private fun createTempMp4(context: Context): File {
        val dir = File(context.cacheDir, "lembata_edit_tmp")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "tmp_${System.currentTimeMillis()}.mp4")
    }

    private fun publishVideoToGallery(context: Context, tempFile: File, fileName: String): Result<String> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.TITLE, fileName.removeSuffix(".mp4"))
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/LEMBATA_EDIT")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Gagal membuat file video di penyimpanan.")
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        tempFile.inputStream().use { inp -> inp.copyTo(out, 64 * 1024) }
                    } ?: throw IllegalStateException("Gagal membuka stream output video.")
                    val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                    context.contentResolver.update(uri, done, null, null)
                    uri.toString()
                } catch (t: Throwable) {
                    runCatching { context.contentResolver.delete(uri, null, null) }
                    throw t
                }
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "LEMBATA_EDIT")
                if (!dir.exists()) dir.mkdirs()
                val dest = File(dir, fileName)
                tempFile.copyTo(dest, overwrite = true)
                MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf("video/mp4"), null)
                Uri.fromFile(dest).toString()
            }
        }
    }

    private fun createAudioOutputStream(context: Context, fileName: String): Pair<OutputStream, OutputTarget> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                put(MediaStore.Audio.Media.TITLE, fileName.removeSuffix(".wav"))
                put(MediaStore.Audio.Media.ARTIST, "LEMBATA PRIME Video Editor")
                put(MediaStore.Audio.Media.ALBUM, "LEMBATA EDIT")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/LEMBATA_EDIT")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal membuat file audio di MediaStore.")
            val os = try {
                val rawOut = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Gagal membuka stream output audio di MediaStore.")
                BufferedOutputStream(rawOut, 32 * 1024)
            } catch (t: Throwable) {
                runCatching { context.contentResolver.delete(uri, null, null) }
                throw t
            }
            return os to OutputTarget(File(""), uri)
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "LEMBATA_EDIT")
            if (!dir.exists()) dir.mkdirs()
            val f = File(dir, fileName)
            return BufferedOutputStream(FileOutputStream(f), 32 * 1024) to OutputTarget(f, null)
        }
    }

    private fun finalizeAudioOutput(context: Context, target: OutputTarget): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && target.mediaStoreUri != null) {
            val done = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
            context.contentResolver.update(target.mediaStoreUri, done, null, null)
            target.mediaStoreUri.toString()
        } else {
            MediaScannerConnection.scanFile(context, arrayOf(target.file.absolutePath), arrayOf("audio/wav"), null)
            Uri.fromFile(target.file).toString()
        }
    }

    private fun cleanupAudioOutput(context: Context, target: OutputTarget?) {
        target ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && target.mediaStoreUri != null) {
            runCatching { context.contentResolver.delete(target.mediaStoreUri, null, null) }
        } else {
            runCatching { target.file.delete() }
        }
    }

    /**
     * Lossless video trim (no re-encoding) saving to Movies/LEMBATA_EDIT/<fileName>.mp4.
     */
    suspend fun trimVideo(
        context: Context,
        sourceUri: String,
        startMs: Long,
        endMs: Long,
        outputNameRaw: String,
        muteAudio: Boolean = false,
        onProgress: (Float) -> Unit
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val safeStartUs = startMs.coerceAtLeast(0L) * 1000L
        val safeEndUs = endMs.coerceAtLeast(startMs + 500L) * 1000L
        val durationUs = (safeEndUs - safeStartUs).coerceAtLeast(1L)
        val fileName = safeFileName(outputNameRaw, "TRIM_VIDEO", "mp4")

        val tempFile = createTempMp4(context)
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            val uri = Uri.parse(sourceUri)
            extractor.setDataSource(context, uri, null)

            var videoTrackSrc = -1
            var audioTrackSrc = -1
            var videoFormat: MediaFormat? = null
            var audioFormat: MediaFormat? = null

            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") && videoTrackSrc < 0) {
                    videoTrackSrc = i
                    videoFormat = f
                } else if (mime.startsWith("audio/") && audioTrackSrc < 0) {
                    audioTrackSrc = i
                    audioFormat = f
                }
            }

            if (videoTrackSrc < 0 || videoFormat == null) {
                return@withContext Result.failure(IllegalStateException("Track video tidak ditemukan di file ini."))
            }

            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val orientation = readVideoOrientationHint(context, uri)
            if (orientation != 0) muxer.setOrientationHint(orientation)

            val trackMap = mutableMapOf<Int, Int>()
            extractor.selectTrack(videoTrackSrc)
            trackMap[videoTrackSrc] = muxer.addTrack(videoFormat)
            if (!muteAudio && audioTrackSrc >= 0 && audioFormat != null) {
                runCatching {
                    extractor.selectTrack(audioTrackSrc)
                    trackMap[audioTrackSrc] = muxer.addTrack(audioFormat)
                }
            }

            muxer.start()
            muxerStarted = true

            extractor.seekTo(safeStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val buffer = ByteBuffer.allocateDirect(MUX_BUFFER_BYTES)
            val info = MediaCodec.BufferInfo()
            var firstPtsUs = -1L

            while (currentCoroutineContext().isActive) {
                val srcTrack = extractor.sampleTrackIndex
                if (srcTrack < 0) break
                val dstTrack = trackMap[srcTrack]
                if (dstTrack == null) {
                    extractor.advance()
                    continue
                }
                val pts = extractor.sampleTime
                if (pts < 0L) break
                if (pts > safeEndUs) {
                    if (srcTrack == videoTrackSrc) break
                    extractor.advance()
                    continue
                }
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                if (firstPtsUs < 0L) firstPtsUs = pts
                info.offset = 0
                info.size = size
                info.presentationTimeUs = (pts - firstPtsUs).coerceAtLeast(0L)
                info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else {
                    0
                }
                muxer.writeSampleData(dstTrack, buffer, info)
                val p = ((pts - safeStartUs).toFloat() / durationUs.toFloat()).coerceIn(0f, 0.92f)
                onProgress(p)
                extractor.advance()
            }

            muxer.stop()
            muxer.release()
            muxer = null
            muxerStarted = false

            if (!tempFile.exists() || tempFile.length() < 1024L) {
                return@withContext Result.failure(IllegalStateException("Format video tidak mendukung pemotongan langsung (coba file MP4/H.264)."))
            }

            val savedUri = publishVideoToGallery(context, tempFile, fileName).getOrThrow()
            onProgress(1f)
            Result.success(savedUri to fileName)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(t.localizedMessage ?: "Gagal memotong video. Pastikan file berformat MP4/AAC.", t))
        } finally {
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
            runCatching { tempFile.delete() }
        }
    }

    /**
     * Concatenates 2 or more compatible video clips into a single seamless MP4
     * saved under Movies/LEMBATA_EDIT/<fileName>.mp4.
     */
    suspend fun mergeVideos(
        context: Context,
        videos: List<MediaItemEntity>,
        outputNameRaw: String,
        onProgress: (Float) -> Unit
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        if (videos.size < 2) {
            return@withContext Result.failure(IllegalStateException("Pilih minimal 2 video untuk digabungkan."))
        }
        val fileName = safeFileName(outputNameRaw, "GABUNG_VIDEO", "mp4")
        val tempFile = createTempMp4(context)
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            var dstVideoTrack = -1
            var dstAudioTrack = -1
            var baseVideoMime: String? = null
            var baseAudioMime: String? = null
            var baseWidth = 0
            var baseHeight = 0

            val buffer = ByteBuffer.allocateDirect(MUX_BUFFER_BYTES)
            val info = MediaCodec.BufferInfo()
            var globalPtsOffsetUs = 0L

            videos.forEachIndexed { clipIdx, clip ->
                if (!currentCoroutineContext().isActive) {
                    throw IllegalStateException("Penggabungan dibatalkan.")
                }
                val extractor = MediaExtractor()
                try {
                    val uri = Uri.parse(clip.uri)
                    extractor.setDataSource(context, uri, null)

                    var srcVideo = -1
                    var srcAudio = -1
                    var vFmt: MediaFormat? = null
                    var aFmt: MediaFormat? = null

                    for (i in 0 until extractor.trackCount) {
                        val f = extractor.getTrackFormat(i)
                        val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                        if (mime.startsWith("video/") && srcVideo < 0) {
                            srcVideo = i
                            vFmt = f
                        } else if (mime.startsWith("audio/") && srcAudio < 0) {
                            srcAudio = i
                            aFmt = f
                        }
                    }

                    if (srcVideo < 0 || vFmt == null) {
                        throw IllegalStateException("Video '${clip.displayName}' tidak memiliki stream video yang valid.")
                    }

                    val vMime = vFmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    val vW = if (vFmt.containsKey(MediaFormat.KEY_WIDTH)) vFmt.getInteger(MediaFormat.KEY_WIDTH) else 0
                    val vH = if (vFmt.containsKey(MediaFormat.KEY_HEIGHT)) vFmt.getInteger(MediaFormat.KEY_HEIGHT) else 0
                    val aMime = aFmt?.getString(MediaFormat.KEY_MIME)

                    if (clipIdx == 0) {
                        val localMuxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                        muxer = localMuxer
                        val orient = readVideoOrientationHint(context, uri)
                        if (orient != 0) localMuxer.setOrientationHint(orient)
                        dstVideoTrack = localMuxer.addTrack(vFmt)
                        baseVideoMime = vMime
                        baseWidth = vW
                        baseHeight = vH
                        if (aFmt != null) {
                            dstAudioTrack = localMuxer.addTrack(aFmt)
                            baseAudioMime = aMime
                        }
                        localMuxer.start()
                        muxerStarted = true
                    } else {
                        if (vMime != baseVideoMime || (baseWidth > 0 && vW > 0 && (vW != baseWidth || vH != baseHeight))) {
                            throw IllegalStateException(
                                "Resolusi atau codec '${clip.displayName}' berbeda (${vW}x$vH $vMime). Gunakan klip dengan resolusi & format yang sama."
                            )
                        }
                    }

                    extractor.selectTrack(srcVideo)
                    val includeAudio = srcAudio >= 0 && dstAudioTrack >= 0 && aMime == baseAudioMime
                    if (includeAudio) extractor.selectTrack(srcAudio)

                    var clipMaxPtsUs = 0L
                    var clipFirstPtsUs = -1L

                    while (currentCoroutineContext().isActive) {
                        val tr = extractor.sampleTrackIndex
                        if (tr < 0) break
                        val dst = when (tr) {
                            srcVideo -> dstVideoTrack
                            srcAudio -> if (includeAudio) dstAudioTrack else -1
                            else -> -1
                        }
                        if (dst < 0) {
                            extractor.advance()
                            continue
                        }
                        val pts = extractor.sampleTime
                        if (pts < 0L) break
                        buffer.clear()
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) break
                        if (clipFirstPtsUs < 0L) clipFirstPtsUs = pts
                        val relPts = (pts - clipFirstPtsUs).coerceAtLeast(0L)
                        if (relPts > clipMaxPtsUs) clipMaxPtsUs = relPts
                        info.offset = 0
                        info.size = size
                        info.presentationTimeUs = globalPtsOffsetUs + relPts
                        info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                            MediaCodec.BUFFER_FLAG_KEY_FRAME
                        } else {
                            0
                        }
                        val activeMuxer = muxer ?: throw IllegalStateException("Muxer video belum siap.")
                        activeMuxer.writeSampleData(dst, buffer, info)
                        extractor.advance()
                    }
                    // Add 1 frame (~33ms) cushion to guarantee strictly monotonic timestamps
                    globalPtsOffsetUs += clipMaxPtsUs + 33_333L
                    onProgress(((clipIdx + 1).toFloat() / videos.size.toFloat()) * 0.92f)
                } finally {
                    runCatching { extractor.release() }
                }
            }

            muxer?.stop()
            muxer?.release()
            muxer = null
            muxerStarted = false

            if (!tempFile.exists() || tempFile.length() < 1024L) {
                return@withContext Result.failure(IllegalStateException("Gagal membuat file gabungan video."))
            }

            val savedUri = publishVideoToGallery(context, tempFile, fileName).getOrThrow()
            onProgress(1f)
            Result.success(savedUri to fileName)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(t.localizedMessage ?: "Gagal menggabungkan video.", t))
        } finally {
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { tempFile.delete() }
        }
    }

    /**
     * Concatenates multiple TRIMMED video segments accurately using each clip's
     * trimStartMs..trimEndMs window and optional muteAudio setting.
     */
    suspend fun mergeVideoSegments(
        context: Context,
        segments: List<VideoTrimSegment>,
        outputNameRaw: String,
        muteAllAudio: Boolean = false,
        onProgress: (Float) -> Unit
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        if (segments.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Tidak ada klip video untuk diekspor."))
        }
        if (segments.size == 1) {
            val s = segments.first()
            return@withContext trimVideo(
                context = context,
                sourceUri = s.uri,
                startMs = s.trimStartMs,
                endMs = s.trimEndMs,
                outputNameRaw = outputNameRaw,
                muteAudio = muteAllAudio || s.isMuted,
                onProgress = onProgress
            )
        }
        val fileName = safeFileName(outputNameRaw, "STUDIO_VIDEO", "mp4")
        val tempFile = createTempMp4(context)
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            var dstVideoTrack = -1
            var dstAudioTrack = -1
            var baseVideoMime: String? = null
            var baseAudioMime: String? = null
            var baseWidth = 0
            var baseHeight = 0

            val buffer = ByteBuffer.allocateDirect(MUX_BUFFER_BYTES)
            val info = MediaCodec.BufferInfo()
            var globalPtsOffsetUs = 0L

            segments.forEachIndexed { clipIdx, seg ->
                if (!currentCoroutineContext().isActive) {
                    throw IllegalStateException("Penggabungan dibatalkan.")
                }
                val startUs = seg.trimStartMs.coerceAtLeast(0L) * 1000L
                val endUs = seg.trimEndMs.coerceAtLeast(seg.trimStartMs + 400L) * 1000L
                val extractor = MediaExtractor()
                try {
                    val uri = Uri.parse(seg.uri)
                    extractor.setDataSource(context, uri, null)

                    var srcVideo = -1
                    var srcAudio = -1
                    var vFmt: MediaFormat? = null
                    var aFmt: MediaFormat? = null

                    for (i in 0 until extractor.trackCount) {
                        val f = extractor.getTrackFormat(i)
                        val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                        if (mime.startsWith("video/") && srcVideo < 0) {
                            srcVideo = i
                            vFmt = f
                        } else if (mime.startsWith("audio/") && srcAudio < 0) {
                            srcAudio = i
                            aFmt = f
                        }
                    }

                    if (srcVideo < 0 || vFmt == null) {
                        throw IllegalStateException("Klip '${seg.name}' tidak memiliki stream video yang valid.")
                    }

                    val vMime = vFmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    val vW = if (vFmt.containsKey(MediaFormat.KEY_WIDTH)) vFmt.getInteger(MediaFormat.KEY_WIDTH) else 0
                    val vH = if (vFmt.containsKey(MediaFormat.KEY_HEIGHT)) vFmt.getInteger(MediaFormat.KEY_HEIGHT) else 0
                    val aMime = aFmt?.getString(MediaFormat.KEY_MIME)

                    if (clipIdx == 0) {
                        val localMuxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                        muxer = localMuxer
                        val orient = readVideoOrientationHint(context, uri)
                        if (orient != 0) localMuxer.setOrientationHint(orient)
                        dstVideoTrack = localMuxer.addTrack(vFmt)
                        baseVideoMime = vMime
                        baseWidth = vW
                        baseHeight = vH
                        if (!muteAllAudio && aFmt != null) {
                            dstAudioTrack = localMuxer.addTrack(aFmt)
                            baseAudioMime = aMime
                        }
                        localMuxer.start()
                        muxerStarted = true
                    } else if (vMime != baseVideoMime || (baseWidth > 0 && vW > 0 && (vW != baseWidth || vH != baseHeight))) {
                        throw IllegalStateException(
                            "Resolusi atau codec '${seg.name}' berbeda (${vW}x$vH). Gunakan klip dengan resolusi sama atau hasil potongan dari video yang sama."
                        )
                    }

                    extractor.selectTrack(srcVideo)
                    val includeAudio = !muteAllAudio && !seg.isMuted && srcAudio >= 0 && dstAudioTrack >= 0 && aMime == baseAudioMime
                    if (includeAudio) extractor.selectTrack(srcAudio)

                    extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                    var clipMaxPtsUs = 0L
                    var clipFirstPtsUs = -1L

                    while (currentCoroutineContext().isActive) {
                        val tr = extractor.sampleTrackIndex
                        if (tr < 0) break
                        val dst = when (tr) {
                            srcVideo -> dstVideoTrack
                            srcAudio -> if (includeAudio) dstAudioTrack else -1
                            else -> -1
                        }
                        if (dst < 0) {
                            extractor.advance()
                            continue
                        }
                        val pts = extractor.sampleTime
                        if (pts < 0L) break
                        if (pts > endUs) {
                            if (tr == srcVideo) break
                            extractor.advance()
                            continue
                        }
                        buffer.clear()
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) break
                        if (clipFirstPtsUs < 0L) clipFirstPtsUs = pts
                        val relPts = (pts - clipFirstPtsUs).coerceAtLeast(0L)
                        if (relPts > clipMaxPtsUs) clipMaxPtsUs = relPts
                        info.offset = 0
                        info.size = size
                        info.presentationTimeUs = globalPtsOffsetUs + relPts
                        info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                            MediaCodec.BUFFER_FLAG_KEY_FRAME
                        } else {
                            0
                        }
                        val activeMuxer = muxer ?: throw IllegalStateException("Muxer video belum siap.")
                        activeMuxer.writeSampleData(dst, buffer, info)
                        extractor.advance()
                    }
                    globalPtsOffsetUs += clipMaxPtsUs + 33_333L
                    onProgress(((clipIdx + 1).toFloat() / segments.size.toFloat()) * 0.92f)
                } finally {
                    runCatching { extractor.release() }
                }
            }

            muxer?.stop()
            muxer?.release()
            muxer = null
            muxerStarted = false

            if (!tempFile.exists() || tempFile.length() < 1024L) {
                return@withContext Result.failure(IllegalStateException("Gagal membuat file gabungan video."))
            }

            val savedUri = publishVideoToGallery(context, tempFile, fileName).getOrThrow()
            onProgress(1f)
            Result.success(savedUri to fileName)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(t.localizedMessage ?: "Gagal menggabungkan segmen video.", t))
        } finally {
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { tempFile.delete() }
        }
    }

    /**
     * Extracts audio from a video clip directly to lossless 44.1 kHz Stereo WAV
     * saved under Music/LEMBATA_EDIT/<fileName>.wav (CapCut "Ekstrak Audio").
     */
    suspend fun extractAudioFromVideo(
        context: Context,
        videoUri: String,
        videoName: String,
        startMs: Long,
        endMs: Long,
        outputNameRaw: String,
        onProgress: (Float) -> Unit
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val fileName = safeFileName(outputNameRaw, "EKSTRAK_AUDIO", "wav")
        val decodeRes = AudioPcmDecoder.decodeTrack(
            context = context,
            uriString = videoUri,
            title = videoName,
            onProgress = { onProgress(it * 0.6f) }
        )
        val decoded = decodeRes.getOrElse {
            return@withContext Result.failure(IllegalStateException("Klip video tidak memiliki trek audio yang dapat diekstrak."))
        }
        val sr = STUDIO_SAMPLE_RATE
        val sFrame = ((startMs.coerceAtLeast(0L) / 1000.0) * sr).toInt().coerceIn(0, (decoded.totalFrames - 1).coerceAtLeast(0))
        val eFrame = ((endMs.coerceAtLeast(startMs + 300L) / 1000.0) * sr).toInt().coerceIn(sFrame + 1, decoded.totalFrames)
        val count = (eFrame - sFrame).coerceAtLeast(1)
        val slice = ShortArray(count * 2)
        System.arraycopy(decoded.pcm, sFrame * 2, slice, 0, count * 2)
        val saved = AudioPcmDecoder.saveStereoWav(
            context = context,
            pcmInterleaved = slice,
            totalFrames = count,
            fileName = fileName,
            subFolder = "LEMBATA_EDIT",
            artist = "LEMBATA PRIME Video Editor",
            album = "LEMBATA EXTRACTED"
        )
        onProgress(1f)
        saved
    }

    /**
     * Muxes trimmed video segments with an external edited audio track (encoded to AAC via MediaCodec)
     * so background music, volume, fade-in, fade-out, and optional original clip audio are baked directly
     * into the exported MP4.
     */
    suspend fun exportVideoWithExternalAudio(
        context: Context,
        segments: List<VideoTrimSegment>,
        audioTrack: EditorAudioTrackState,
        outputNameRaw: String,
        keepOriginalAudio: Boolean = true,
        originalAudioVolume: Float = 0.72f,
        onProgress: (Float) -> Unit
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val tempVideoOnly = createTempMp4(context)
        val tempAac = File(context.cacheDir, "lembata_edit_tmp/bgm_${System.currentTimeMillis()}.m4a")
        tempAac.parentFile?.mkdirs()
        val tempFinal = createTempMp4(context)
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            // 1. Export video-only trimmed/merged stream
            val videoOnlyRes = mergeVideoSegmentsInternalToFile(
                context = context,
                segments = segments,
                destFile = tempVideoOnly,
                onProgress = { onProgress(it * 0.38f) }
            )
            videoOnlyRes.getOrElse { return@withContext Result.failure(it) }

            // 2. Decode & trim external audio with volume + fade-in/fade-out
            val totalVideoMs = segments.sumOf { (it.trimEndMs - it.trimStartMs).coerceAtLeast(400L) }.coerceAtLeast(1000L)
            val decoded = AudioPcmDecoder.decodeTrack(
                context = context,
                uriString = audioTrack.uri,
                title = audioTrack.name,
                maxSeconds = ((totalVideoMs / 1000L) + 4L).toInt().coerceIn(5, 300),
                onProgress = { onProgress(0.38f + it * 0.16f) }
            ).getOrElse { return@withContext Result.failure(it) }

            val sr = STUDIO_SAMPLE_RATE
            val targetFrames = ((totalVideoMs / 1000.0) * sr).toInt().coerceAtLeast(1024)
            val srcStart = ((audioTrack.trimStartMs.coerceAtLeast(0L) / 1000.0) * sr).toInt().coerceIn(0, (decoded.totalFrames - 1).coerceAtLeast(0))
            val srcEnd = ((audioTrack.trimEndMs.coerceAtLeast(audioTrack.trimStartMs + 500L) / 1000.0) * sr).toInt().coerceIn(srcStart + 1, decoded.totalFrames)
            val srcLen = (srcEnd - srcStart).coerceAtLeast(1)
            val fadeInFrames = (audioTrack.fadeInSec.coerceIn(0f, 8f) * sr).toInt().coerceAtMost(targetFrames / 2)
            val fadeOutFrames = (audioTrack.fadeOutSec.coerceIn(0f, 8f) * sr).toInt().coerceAtMost(targetFrames / 2)

            val mixBufL = FloatArray(targetFrames)
            val mixBufR = FloatArray(targetFrames)
            val vol = audioTrack.volume.coerceIn(0f, 1.5f)
            val offsetFrames = ((audioTrack.syncOffsetMs.coerceIn(-1000L, 1000L) / 1000.0) * sr).toInt()
            // Voice isolation HPF (~130 Hz) & noise gate state
            var hpPrevInL = 0f
            var hpPrevOutL = 0f
            var hpPrevInR = 0f
            var hpPrevOutR = 0f
            val hpAlpha = 0.9816f
            var noiseEnv = 0f
            val nrAmount = audioTrack.noiseReduction.coerceIn(0f, 1f)
            val nrThreshold = 0.008f + nrAmount * 0.032f

            for (i in 0 until targetFrames) {
                val shifted = i - offsetFrames
                if (shifted < 0) {
                    mixBufL[i] = 0f
                    mixBufR[i] = 0f
                    continue
                }
                val loopIdx = (shifted % srcLen) + srcStart
                val gIn = if (fadeInFrames > 0 && shifted < fadeInFrames) shifted.toFloat() / fadeInFrames else 1f
                val rem = targetFrames - 1 - i
                val gOut = if (fadeOutFrames > 0 && rem < fadeOutFrames) rem.toFloat() / fadeOutFrames else 1f
                val g = vol * min(gIn, gOut)
                var sL = (decoded.pcm[loopIdx * 2] / 32768f) * g
                var sR = (decoded.pcm[loopIdx * 2 + 1] / 32768f) * g

                if (audioTrack.voiceIsolation) {
                    val outL = hpAlpha * (hpPrevOutL + sL - hpPrevInL)
                    val outR = hpAlpha * (hpPrevOutR + sR - hpPrevInR)
                    hpPrevInL = sL; hpPrevOutL = outL
                    hpPrevInR = sR; hpPrevOutR = outR
                    // Gentle mid-focus blend to reduce muddy low rumble and highlight speech
                    sL = outL * 1.12f
                    sR = outR * 1.12f
                }

                if (nrAmount > 0.02f) {
                    val pk = max(abs(sL), abs(sR))
                    noiseEnv += (pk - noiseEnv) * (if (pk > noiseEnv) 0.025f else 0.0008f)
                    if (noiseEnv < nrThreshold) {
                        val ratio = (noiseEnv / nrThreshold).coerceIn(0f, 1f)
                        val floor = (1f - nrAmount * 0.85f).coerceIn(0.10f, 1f)
                        val gate = (floor + (1f - floor) * (ratio * ratio)).coerceIn(0.10f, 1f)
                        sL *= gate
                        sR *= gate
                    }
                }

                mixBufL[i] = sL
                mixBufR[i] = sR
            }

            // 2b. Optionally mix unmuted original clip audio tracks aligned segment-by-segment
            //     and apply smooth RMS-driven BGM auto-ducking when dialogue/audio is active.
            if (keepOriginalAudio) {
                var writeCursor = 0
                val origVol = originalAudioVolume.coerceIn(0f, 1.5f)
                val duckDepth = audioTrack.autoDucking.coerceIn(0f, 0.85f)
                val maxClipReadCache = HashMap<String, DecodedAudioTrack>()
                val origBufL = FloatArray(targetFrames)
                val origBufR = FloatArray(targetFrames)
                for (seg in segments) {
                    val segDurMs = (seg.trimEndMs - seg.trimStartMs).coerceAtLeast(400L)
                    val segFrames = ((segDurMs / 1000.0) * sr).toInt().coerceAtLeast(1)
                    if (!seg.isMuted && writeCursor < targetFrames) {
                        val origDecoded = maxClipReadCache[seg.uri] ?: runCatching {
                            AudioPcmDecoder.decodeTrack(
                                context = context,
                                uriString = seg.uri,
                                title = seg.name,
                                maxSeconds = ((seg.trimEndMs / 1000L) + 2L).toInt().coerceIn(5, 300)
                            ).getOrNull()
                        }.getOrNull()?.also { maxClipReadCache[seg.uri] = it }

                        if (origDecoded != null && origDecoded.totalFrames > 0) {
                            val oStart = ((seg.trimStartMs.coerceAtLeast(0L) / 1000.0) * sr).toInt().coerceIn(0, origDecoded.totalFrames - 1)
                            val count = min(segFrames, min(targetFrames - writeCursor, origDecoded.totalFrames - oStart))
                            for (k in 0 until count) {
                                val srcIdx = (oStart + k) * 2
                                val dstIdx = writeCursor + k
                                origBufL[dstIdx] = (origDecoded.pcm[srcIdx] / 32768f) * origVol
                                origBufR[dstIdx] = (origDecoded.pcm[srcIdx + 1] / 32768f) * origVol
                            }
                        }
                    }
                    writeCursor += segFrames
                }
                var env = 0f
                val attackCoeff = 0.008f
                val releaseCoeff = 0.00018f
                for (i in 0 until targetFrames) {
                    val absPeak = maxOf(abs(origBufL[i]), abs(origBufR[i]))
                    val targetEnv = if (absPeak > 0.045f) 1f else 0f
                    env += (targetEnv - env) * (if (targetEnv > env) attackCoeff else releaseCoeff)
                    val bgmDuckGain = if (duckDepth > 0.01f) (1f - env * duckDepth).coerceIn(0.15f, 1f) else 1f
                    mixBufL[i] = mixBufL[i] * bgmDuckGain + origBufL[i]
                    mixBufR[i] = mixBufR[i] * bgmDuckGain + origBufR[i]
                }
            }

            // 2c. Optional peak normalization toward -1.0 dBFS (~0.891) before soft limiter
            var normGain = 1f
            if (audioTrack.normalizeExportAudio) {
                var peak = 0.0001f
                for (i in 0 until targetFrames) {
                    val p = max(abs(mixBufL[i]), abs(mixBufR[i]))
                    if (p > peak) peak = p
                }
                normGain = (0.891f / peak).coerceIn(0.5f, 6f)
            }

            val mixedPcm = ShortArray(targetFrames * 2)
            for (i in 0 until targetFrames) {
                mixedPcm[i * 2] = (softLimit(mixBufL[i] * normGain) * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                mixedPcm[i * 2 + 1] = (softLimit(mixBufR[i] * normGain) * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            }
            onProgress(0.68f)

            // 3. Encode PCM to AAC M4A via MediaCodec
            encodeStereoPcmToAacM4a(mixedPcm, targetFrames, sr, tempAac)
            onProgress(0.84f)

            // 4. Mux video stream + new AAC audio stream into final MP4
            val vExt = MediaExtractor()
            val aExt = MediaExtractor()
            try {
                vExt.setDataSource(tempVideoOnly.absolutePath)
                aExt.setDataSource(tempAac.absolutePath)

                var vIdx = -1; var vFmt: MediaFormat? = null
                for (i in 0 until vExt.trackCount) {
                    val f = vExt.getTrackFormat(i)
                    if (f.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) { vIdx = i; vFmt = f; break }
                }
                var aIdx = -1; var aFmt: MediaFormat? = null
                for (i in 0 until aExt.trackCount) {
                    val f = aExt.getTrackFormat(i)
                    if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) { aIdx = i; aFmt = f; break }
                }
                if (vIdx < 0 || vFmt == null || aIdx < 0 || aFmt == null) {
                    throw IllegalStateException("Gagal menyiapkan trek video atau audio AAC untuk muxing.")
                }

                muxer = MediaMuxer(tempFinal.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                val orient = readVideoOrientationHint(context, Uri.fromFile(tempVideoOnly))
                if (orient != 0) muxer.setOrientationHint(orient)
                val outV = muxer.addTrack(vFmt)
                val outA = muxer.addTrack(aFmt)
                muxer.start()
                muxerStarted = true

                val buf = ByteBuffer.allocateDirect(MUX_BUFFER_BYTES)
                val info = MediaCodec.BufferInfo()
                vExt.selectTrack(vIdx)
                while (currentCoroutineContext().isActive) {
                    buf.clear()
                    val sz = vExt.readSampleData(buf, 0)
                    if (sz < 0) break
                    info.set(0, sz, vExt.sampleTime.coerceAtLeast(0L), if ((vExt.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                    muxer.writeSampleData(outV, buf, info)
                    vExt.advance()
                }
                aExt.selectTrack(aIdx)
                while (currentCoroutineContext().isActive) {
                    buf.clear()
                    val sz = aExt.readSampleData(buf, 0)
                    if (sz < 0) break
                    info.set(0, sz, aExt.sampleTime.coerceAtLeast(0L), 0)
                    muxer.writeSampleData(outA, buf, info)
                    aExt.advance()
                }
                muxer.stop(); muxer.release(); muxer = null; muxerStarted = false
            } finally {
                runCatching { vExt.release() }
                runCatching { aExt.release() }
            }

            val fileName = safeFileName(outputNameRaw, "STUDIO_MIX", "mp4")
            val savedUri = publishVideoToGallery(context, tempFinal, fileName).getOrThrow()
            onProgress(1f)
            Result.success(savedUri to fileName)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(t.localizedMessage ?: "Gagal mencampur musik latar ke video MP4.", t))
        } finally {
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { tempVideoOnly.delete() }
            runCatching { tempAac.delete() }
            runCatching { tempFinal.delete() }
        }
    }

    private fun mergeVideoSegmentsInternalToFile(
        context: Context,
        segments: List<VideoTrimSegment>,
        destFile: File,
        onProgress: (Float) -> Unit
    ): Result<Unit> {
        var muxer: MediaMuxer? = null
        var started = false
        return try {
            var dstVideoTrack = -1
            var baseMime: String? = null
            var baseW = 0
            var baseH = 0
            val buf = ByteBuffer.allocateDirect(MUX_BUFFER_BYTES)
            val info = MediaCodec.BufferInfo()
            var globalPtsOffsetUs = 0L

            segments.forEachIndexed { idx, seg ->
                val ext = MediaExtractor()
                try {
                    val uri = Uri.parse(seg.uri)
                    ext.setDataSource(context, uri, null)
                    var srcVideo = -1; var vFmt: MediaFormat? = null
                    for (i in 0 until ext.trackCount) {
                        val f = ext.getTrackFormat(i)
                        if (f.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) {
                            srcVideo = i; vFmt = f; break
                        }
                    }
                    if (srcVideo < 0 || vFmt == null) throw IllegalStateException("Klip '${seg.name}' tidak valid.")
                    val vMime = vFmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    val vW = if (vFmt.containsKey(MediaFormat.KEY_WIDTH)) vFmt.getInteger(MediaFormat.KEY_WIDTH) else 0
                    val vH = if (vFmt.containsKey(MediaFormat.KEY_HEIGHT)) vFmt.getInteger(MediaFormat.KEY_HEIGHT) else 0
                    if (idx == 0) {
                        val localMuxer = MediaMuxer(destFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                        muxer = localMuxer
                        val orient = readVideoOrientationHint(context, uri)
                        if (orient != 0) localMuxer.setOrientationHint(orient)
                        dstVideoTrack = localMuxer.addTrack(vFmt)
                        baseMime = vMime; baseW = vW; baseH = vH
                        localMuxer.start(); started = true
                    } else if (vMime != baseMime || (baseW > 0 && vW > 0 && (vW != baseW || vH != baseH))) {
                        throw IllegalStateException("Resolusi '${seg.name}' berbeda; samakan resolusi klip terlebih dahulu.")
                    }
                    ext.selectTrack(srcVideo)
                    val startUs = seg.trimStartMs.coerceAtLeast(0L) * 1000L
                    val endUs = seg.trimEndMs.coerceAtLeast(seg.trimStartMs + 400L) * 1000L
                    ext.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                    var firstPts = -1L; var maxPts = 0L
                    while (true) {
                        val pts = ext.sampleTime
                        if (pts < 0L || pts > endUs) break
                        buf.clear()
                        val sz = ext.readSampleData(buf, 0)
                        if (sz < 0) break
                        if (firstPts < 0L) firstPts = pts
                        val rel = (pts - firstPts).coerceAtLeast(0L)
                        if (rel > maxPts) maxPts = rel
                        info.set(0, sz, globalPtsOffsetUs + rel, if ((ext.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                        val activeMuxer = muxer ?: throw IllegalStateException("Muxer video belum siap.")
                        activeMuxer.writeSampleData(dstVideoTrack, buf, info)
                        ext.advance()
                    }
                    globalPtsOffsetUs += maxPts + 33_333L
                    onProgress((idx + 1f) / segments.size)
                } finally {
                    runCatching { ext.release() }
                }
            }
            muxer?.stop(); muxer?.release(); muxer = null; started = false
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    private fun encodeStereoPcmToAacM4a(pcmInterleaved: ShortArray, totalFrames: Int, sampleRate: Int, outFile: File) {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 2).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, android.media.MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var trackIdx = -1
        var muxerStarted = false
        val info = MediaCodec.BufferInfo()
        var frameOffset = 0
        var eosQueued = false
        var outputDone = false
        try {
            val activeCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec = activeCodec
            activeCodec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            activeCodec.start()
            val activeMuxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = activeMuxer
            while (!outputDone) {
                if (!eosQueued) {
                    val inIdx = activeCodec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = activeCodec.getInputBuffer(inIdx) ?: continue
                        inBuf.clear()
                        val maxFrames = (inBuf.remaining() / 4).coerceAtLeast(1)
                        val chunk = min(maxFrames, totalFrames - frameOffset)
                        val ptsUs = (frameOffset.toLong() * 1_000_000L) / sampleRate
                        if (chunk <= 0) {
                            activeCodec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            eosQueued = true
                        } else {
                            inBuf.order(ByteOrder.LITTLE_ENDIAN)
                            for (i in 0 until chunk * 2) {
                                inBuf.putShort(pcmInterleaved[frameOffset * 2 + i])
                            }
                            activeCodec.queueInputBuffer(inIdx, 0, chunk * 4, ptsUs, 0)
                            frameOffset += chunk
                        }
                    }
                }
                val outIdx = activeCodec.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            trackIdx = activeMuxer.addTrack(activeCodec.outputFormat)
                            activeMuxer.start()
                            muxerStarted = true
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = activeCodec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0 && muxerStarted && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            activeMuxer.writeSampleData(trackIdx, outBuf, info)
                        }
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                        activeCodec.releaseOutputBuffer(outIdx, false)
                    }
                }
            }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    /**
     * Synthesizes real, crisp, offline CapCut-style sound effects into cached 44.1 kHz Stereo WAV files.
     */
    suspend fun generateSfxWav(context: Context, preset: EditorSfxPreset): Result<Pair<String, Long>> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "studio_sfx").apply { if (!exists()) mkdirs() }
            val outFile = File(dir, "sfx_${preset.id}.wav")
            val sr = STUDIO_SAMPLE_RATE
            val totalFrames = (preset.durationMs * sr) / 1000
            if (!outFile.exists() || outFile.length() < 128L) {
                val pcm = ShortArray(totalFrames * 2)
                var seed = 1337L
                fun nextNoise(): Float {
                    seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
                    return (seed / 1073741824f) - 1f
                }
                for (i in 0 until totalFrames) {
                    val t = i.toFloat() / sr
                    val p = i.toFloat() / totalFrames.coerceAtLeast(1)
                    val s = when (preset) {
                        EditorSfxPreset.WHOOSH -> {
                            val env = sin(p * PI).toFloat().let { it * it }
                            val tone = sin(2.0 * PI * (180.0 + 950.0 * p) * t).toFloat() * 0.25f
                            (nextNoise() * 0.65f + tone) * env * 0.85f
                        }
                        EditorSfxPreset.POP -> {
                            val env = kotlin.math.exp((-t * 28f).toDouble()).toFloat()
                            sin(2.0 * PI * (560.0 - 380.0 * p) * t).toFloat() * env * 0.9f
                        }
                        EditorSfxPreset.DING -> {
                            val env = kotlin.math.exp((-t * 5.2f).toDouble()).toFloat()
                            (sin(2.0 * PI * 1318.5 * t) * 0.65 + sin(2.0 * PI * 2637.0 * t) * 0.35).toFloat() * env * 0.78f
                        }
                        EditorSfxPreset.BASS_DROP -> {
                            val env = kotlin.math.exp((-t * 2.1f).toDouble()).toFloat()
                            val freq = 140.0 * kotlin.math.exp((-p * 2.0).toDouble()) + 34.0
                            sin(2.0 * PI * freq * t).toFloat() * env * 0.92f
                        }
                        EditorSfxPreset.SHUTTER -> {
                            val env = if (p < 0.25f) 1f - p * 4f else if (p in 0.4f..0.6f) 0.55f else 0f
                            (nextNoise() * 0.7f + sin(2.0 * PI * 1800.0 * t).toFloat() * 0.2f) * env * 0.75f
                        }
                        EditorSfxPreset.SWEEP -> {
                            val env = (p * p).coerceAtMost(1f) * (1f - (p - 0.92f).coerceAtLeast(0f) * 12f).coerceAtLeast(0f)
                            val freq = 120.0 + 1800.0 * p * p
                            (sin(2.0 * PI * freq * t).toFloat() * 0.55f + nextNoise() * 0.25f) * env * 0.8f
                        }
                        EditorSfxPreset.CLICK -> {
                            val env = kotlin.math.exp((-t * 55f).toDouble()).toFloat()
                            (sin(2.0 * PI * 2100.0 * t).toFloat() * 0.7f + nextNoise() * 0.3f) * env * 0.85f
                        }
                        EditorSfxPreset.CHIME -> {
                            val env = kotlin.math.exp((-t * 3.8f).toDouble()).toFloat()
                            val chord = sin(2.0 * PI * 1046.5 * t) * 0.4 + sin(2.0 * PI * 1318.5 * t) * 0.35 + sin(2.0 * PI * 1568.0 * t) * 0.35
                            chord.toFloat() * env * 0.75f
                        }
                    }
                    val pan = if (preset == EditorSfxPreset.WHOOSH) (p * 0.7f + 0.15f) else 0.5f
                    val sl = softLimit(s * (1.15f - pan * 0.3f))
                    val srVal = softLimit(s * (0.85f + pan * 0.3f))
                    pcm[i * 2] = (sl * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    pcm[i * 2 + 1] = (srVal * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                }
                val dataBytes = totalFrames.toLong() * 4L
                FileOutputStream(outFile).use { fos ->
                    fos.write(buildWavHeader(dataBytes, sr, 2, 16))
                    val bb = ByteBuffer.allocate(pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                    pcm.forEach { bb.putShort(it) }
                    fos.write(bb.array())
                }
            }
            Uri.fromFile(outFile).toString() to preset.durationMs.toLong()
        }
    }

    /**
     * Trims any local audio (or audio inside a video) to lossless 44.1 kHz / 16-bit Stereo WAV
     * saved under Music/LEMBATA_EDIT/<fileName>.wav with smooth optional Fade-In / Fade-Out.
     */
    suspend fun trimAudio(
        context: Context,
        source: MediaItemEntity,
        startRatio: Float,
        endRatio: Float,
        fadeInSec: Float,
        fadeOutSec: Float,
        outputNameRaw: String,
        onProgress: (Float) -> Unit
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val fileName = safeFileName(outputNameRaw, "TRIM_AUDIO", "wav")
        val decodeRes = AudioPcmDecoder.decodeTrack(
            context = context,
            uriString = source.uri,
            title = source.displayName,
            onProgress = { onProgress(it * 0.5f) }
        )
        val decoded = decodeRes.getOrElse { return@withContext Result.failure(it) }

        val sRatio = startRatio.coerceIn(0f, 0.95f)
        val eRatio = endRatio.coerceIn((sRatio + 0.02f).coerceAtMost(1f), 1f)
        val startFrame = (decoded.totalFrames * sRatio).toInt().coerceIn(0, decoded.totalFrames - 1)
        val endFrame = (decoded.totalFrames * eRatio).toInt().coerceIn(startFrame + 1, decoded.totalFrames)
        val totalFrames = endFrame - startFrame
        if (totalFrames < 10) {
            return@withContext Result.failure(IllegalStateException("Durasi potongan terlalu pendek."))
        }

        val fadeInFrames = (fadeInSec.coerceIn(0f, 10f) * STUDIO_SAMPLE_RATE).toInt().coerceAtMost(totalFrames / 2)
        val fadeOutFrames = (fadeOutSec.coerceIn(0f, 10f) * STUDIO_SAMPLE_RATE).toInt().coerceAtMost(totalFrames / 2)
        val outPcm = ShortArray(totalFrames * 2)
        for (i in 0 until totalFrames) {
            val gainIn = if (fadeInFrames > 0 && i < fadeInFrames) i.toFloat() / fadeInFrames else 1f
            val rem = totalFrames - 1 - i
            val gainOut = if (fadeOutFrames > 0 && rem < fadeOutFrames) rem.toFloat() / fadeOutFrames else 1f
            val gain = min(gainIn, gainOut)
            val srcIdx = (startFrame + i) * 2
            outPcm[i * 2] = AudioPcmDecoder.softLimit((decoded.pcm[srcIdx] / 32768.0) * gain)
            outPcm[i * 2 + 1] = AudioPcmDecoder.softLimit((decoded.pcm[srcIdx + 1] / 32768.0) * gain)
            if (i % 16384 == 0) onProgress(0.5f + (i.toFloat() / totalFrames) * 0.45f)
        }
        val res = AudioPcmDecoder.saveStereoWav(
            context = context,
            pcmInterleaved = outPcm,
            totalFrames = totalFrames,
            fileName = fileName,
            subFolder = "LEMBATA_EDIT",
            artist = "LEMBATA PRIME Video Editor",
            album = "LEMBATA EDIT"
        )
        onProgress(1f)
        res
    }

    /**
     * Merges 2 or more audio files sequentially into a single lossless 44.1 kHz / 16-bit Stereo WAV
     * with optional equal-power crossfade between adjacent tracks and soft-clip peak limiting.
     */
    suspend fun mergeAudios(
        context: Context,
        tracks: List<MediaItemEntity>,
        crossfadeSec: Float,
        outputNameRaw: String,
        onProgress: (Float) -> Unit
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        if (tracks.size < 2) {
            return@withContext Result.failure(IllegalStateException("Pilih minimal 2 file audio untuk digabungkan."))
        }
        val fileName = safeFileName(outputNameRaw, "GABUNG_AUDIO", "wav")

        val decodedList = mutableListOf<DecodedAudioTrack>()
        tracks.forEachIndexed { idx, item ->
            val res = AudioPcmDecoder.decodeTrack(
                context = context,
                uriString = item.uri,
                title = item.displayName,
                onProgress = { p -> onProgress(((idx + p) / tracks.size) * 0.55f) }
            )
            decodedList.add(res.getOrElse { return@withContext Result.failure(it) })
        }

        val maxFadeFrames = (crossfadeSec.coerceIn(0f, 5f) * STUDIO_SAMPLE_RATE).toInt()

        // Precompute exact start frame for each track with equal-power overlap
        val startFrames = IntArray(decodedList.size)
        var totalFrames = 0
        decodedList.forEachIndexed { idx, tr ->
            if (idx == 0) {
                startFrames[0] = 0
                totalFrames = tr.totalFrames
            } else {
                val prevLen = decodedList[idx - 1].totalFrames
                val overlap = min(maxFadeFrames, min(prevLen / 2, tr.totalFrames / 2))
                startFrames[idx] = (totalFrames - overlap).coerceAtLeast(0)
                totalFrames = startFrames[idx] + tr.totalFrames
            }
        }

        if (totalFrames < 10) {
            return@withContext Result.failure(IllegalStateException("Total durasi audio terlalu pendek."))
        }

        val dataBytes = totalFrames.toLong() * 4L
        val header = buildWavHeader(dataBytes, STUDIO_SAMPLE_RATE, 2, 16)
        val chunkFrames = 2048
        val byteBuf = ByteArray(chunkFrames * 4)

        var os: OutputStream? = null
        var target: OutputTarget? = null
        try {
            val created = createAudioOutputStream(context, fileName)
            os = created.first
            target = created.second
            os.write(header)

            var outPos = 0
            while (outPos < totalFrames) {
                if (!currentCoroutineContext().isActive) {
                    throw IllegalStateException("Penggabungan audio dibatalkan.")
                }
                val count = min(chunkFrames, totalFrames - outPos)
                val bb = ByteBuffer.wrap(byteBuf, 0, count * 4).order(ByteOrder.LITTLE_ENDIAN)

                for (i in 0 until count) {
                    val gIdx = outPos + i
                    var l = 0f
                    var r = 0f
                    for (tIdx in decodedList.indices) {
                        val tStart = startFrames[tIdx]
                        val tr = decodedList[tIdx]
                        val local = gIdx - tStart
                        if (local in 0 until tr.totalFrames) {
                            var gain = 1f
                            // Fade in overlap with previous track
                            if (tIdx > 0 && maxFadeFrames > 0) {
                                val prevEnd = startFrames[tIdx - 1] + decodedList[tIdx - 1].totalFrames
                                val overlapLen = (prevEnd - tStart).coerceAtLeast(0)
                                if (overlapLen > 0 && local < overlapLen) {
                                    val t = local.toFloat() / overlapLen.toFloat()
                                    gain *= sin(t * PI * 0.5).toFloat()
                                }
                            }
                            // Fade out overlap with next track
                            if (tIdx < decodedList.lastIndex && maxFadeFrames > 0) {
                                val nextStart = startFrames[tIdx + 1]
                                val thisEnd = tStart + tr.totalFrames
                                val overlapLen = (thisEnd - nextStart).coerceAtLeast(0)
                                val rem = thisEnd - gIdx
                                if (overlapLen > 0 && rem in 0 until overlapLen) {
                                    val t = rem.toFloat() / overlapLen.toFloat()
                                    gain *= sin(t * PI * 0.5).toFloat()
                                }
                            }
                            l += (tr.pcm[local * 2] / 32768f) * gain
                            r += (tr.pcm[local * 2 + 1] / 32768f) * gain
                        }
                    }
                    // Gentle soft-clip limiter so crossfades never clip
                    val sl = softLimit(l)
                    val sr = softLimit(r)
                    bb.putShort((sl * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                    bb.putShort((sr * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                }

                os.write(byteBuf, 0, count * 4)
                outPos += count
                onProgress(0.55f + (outPos.toFloat() / totalFrames.toFloat()) * 0.45f)
            }

            os.flush()
            os.close()
            os = null
            val savedUri = finalizeAudioOutput(context, target)
            onProgress(1f)
            Result.success(savedUri to fileName)
        } catch (t: Throwable) {
            runCatching { os?.close() }
            cleanupAudioOutput(context, target)
            Result.failure(t)
        }
    }

    private fun softLimit(x: Float): Float {
        val threshold = 0.88f
        val ax = abs(x)
        if (ax <= threshold) return x
        val sign = if (x >= 0f) 1f else -1f
        val excess = (ax - threshold) / (1f - threshold)
        return sign * (threshold + (1f - threshold) * tanh(excess.toDouble()).toFloat())
    }

    private fun buildWavHeader(dataBytes: Long, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val buf = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray())
        buf.putInt((36L + dataBytes).toInt())
        buf.put("WAVE".toByteArray())
        buf.put("fmt ".toByteArray())
        buf.putInt(16)
        buf.putShort(1)
        buf.putShort(channels.toShort())
        buf.putInt(sampleRate)
        buf.putInt(byteRate)
        buf.putShort(blockAlign)
        buf.putShort(bitsPerSample.toShort())
        buf.put("data".toByteArray())
        buf.putInt(dataBytes.toInt())
        return buf.array()
    }
}
