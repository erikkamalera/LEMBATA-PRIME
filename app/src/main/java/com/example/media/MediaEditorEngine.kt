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
                put(MediaStore.Audio.Media.ARTIST, "LEMBATA PRIME Studio Editor")
                put(MediaStore.Audio.Media.ALBUM, "LEMBATA EDIT")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/LEMBATA_EDIT")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal membuat file audio di MediaStore.")
            val os = BufferedOutputStream(context.contentResolver.openOutputStream(uri)!!, 32 * 1024)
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
            if (audioTrackSrc >= 0 && audioFormat != null) {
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
                        muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                        val orient = readVideoOrientationHint(context, uri)
                        if (orient != 0) muxer!!.setOrientationHint(orient)
                        dstVideoTrack = muxer!!.addTrack(vFmt)
                        baseVideoMime = vMime
                        baseWidth = vW
                        baseHeight = vH
                        if (aFmt != null) {
                            dstAudioTrack = muxer!!.addTrack(aFmt)
                            baseAudioMime = aMime
                        }
                        muxer!!.start()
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
                        muxer!!.writeSampleData(dst, buffer, info)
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
        val decodeRes = AudioMixerEngine.decodeTrack(
            context = context,
            uriString = source.uri,
            title = source.displayName,
            onProgress = { onProgress(it * 0.5f) }
        )
        val decoded = decodeRes.getOrElse { return@withContext Result.failure(it) }

        val params = MixParams(
            trimStartRatio = startRatio.coerceIn(0f, 0.95f),
            trimEndRatio = endRatio.coerceIn(0.05f, 1f),
            fadeInSec = fadeInSec.coerceIn(0f, 10f),
            fadeOutSec = fadeOutSec.coerceIn(0f, 10f),
            limiterEnabled = true
        )
        val totalFrames = AudioMixerEngine.computeTotalOutFrames(decoded, null, params)
        if (totalFrames < 10) {
            return@withContext Result.failure(IllegalStateException("Durasi potongan terlalu pendek."))
        }

        val dataBytes = totalFrames.toLong() * 4L
        val header = buildWavHeader(dataBytes, MIX_SAMPLE_RATE, 2, 16)
        val processor = MixerDspProcessor()
        val chunkFrames = 2048
        val shortBuf = ShortArray(chunkFrames * 2)
        val byteBuf = ByteArray(chunkFrames * 4)

        var os: OutputStream? = null
        var target: OutputTarget? = null
        try {
            val created = createAudioOutputStream(context, fileName)
            os = created.first
            target = created.second
            os.write(header)

            var pos = 0
            while (pos < totalFrames) {
                if (!currentCoroutineContext().isActive) {
                    throw IllegalStateException("Pemotongan audio dibatalkan.")
                }
                val count = min(chunkFrames, totalFrames - pos)
                processor.renderChunk(decoded, null, params, pos, count, totalFrames, shortBuf)
                val bb = ByteBuffer.wrap(byteBuf, 0, count * 4).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until count * 2) bb.putShort(shortBuf[i])
                os.write(byteBuf, 0, count * 4)
                pos += count
                onProgress(0.5f + (pos.toFloat() / totalFrames.toFloat()) * 0.5f)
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
            val res = AudioMixerEngine.decodeTrack(
                context = context,
                uriString = item.uri,
                title = item.displayName,
                onProgress = { p -> onProgress(((idx + p) / tracks.size) * 0.55f) }
            )
            decodedList.add(res.getOrElse { return@withContext Result.failure(it) })
        }

        val maxFadeFrames = (crossfadeSec.coerceIn(0f, 5f) * MIX_SAMPLE_RATE).toInt()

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
        val header = buildWavHeader(dataBytes, MIX_SAMPLE_RATE, 2, 16)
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
