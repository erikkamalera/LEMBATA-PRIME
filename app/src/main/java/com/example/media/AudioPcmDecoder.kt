package com.example.media

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tanh

const val STUDIO_SAMPLE_RATE = 44_100
private const val MAX_DECODE_SECONDS = 240 // 4 minutes max stereo @ 44.1 kHz

data class DecodedAudioTrack(
    val uri: String,
    val title: String,
    val sampleRate: Int,
    val totalFrames: Int,
    /** Interleaved stereo 16-bit PCM (L, R, L, R...) at STUDIO_SAMPLE_RATE */
    val pcm: ShortArray,
    /** Normalized waveform envelope (96 bins, 0f..1f) */
    val waveform: FloatArray,
    /** True if original media file had >= 2 distinct audio channels */
    val isStereoSource: Boolean = true
) {
    val durationMs: Long get() = (totalFrames * 1000L) / sampleRate
}

/**
 * Shared high-quality audio decoder & WAV writer used by Video Editor (audio trim/merge),
 * Tempo Detector, Vocal Separator, and FL-style Audio Studio.
 */
object AudioPcmDecoder {

    suspend fun decodeTrack(
        context: Context,
        uriString: String,
        title: String,
        maxSeconds: Int = MAX_DECODE_SECONDS,
        onProgress: (Float) -> Unit = {}
    ): Result<DecodedAudioTrack> = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            val uri = Uri.parse(uriString)
            val sourceSet = runCatching {
                extractor.setDataSource(context, uri, null)
            }.isSuccess
            if (!sourceSet) {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: return@withContext Result.failure(IllegalStateException("Tidak dapat membuka file audio. Coba pilih ulang file dari penyimpanan."))
                pfd.use { extractor.setDataSource(it.fileDescriptor) }
            }

            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) {
                return@withContext Result.failure(IllegalStateException("Track audio tidak ditemukan di file ini."))
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)
                ?: return@withContext Result.failure(IllegalStateException("Format track audio tidak dikenali."))
            var srcSampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else STUDIO_SAMPLE_RATE
            var srcChannels = (if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2).coerceAtLeast(1)
            var isFloatPcm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                format.getInteger(MediaFormat.KEY_PCM_ENCODING) == android.media.AudioFormat.ENCODING_PCM_FLOAT
            } else false
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
            val safeMaxSec = maxSeconds.coerceIn(10, MAX_DECODE_SECONDS)
            val maxSamplesPerChannel = safeMaxSec * STUDIO_SAMPLE_RATE

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEOS = false
            var sawOutputEOS = false

            val estFrames = if (durationUs > 0L) {
                min(((durationUs * srcSampleRate) / 1_000_000L).toInt() + 1024, safeMaxSec * srcSampleRate)
            } else {
                srcSampleRate * 45
            }
            var rawStereo = ShortArray(min(estFrames.coerceAtLeast(4096), safeMaxSec * srcSampleRate) * 2)
            var rawFrames = 0
            var maxRawFrames = safeMaxSec * srcSampleRate
            var sawSideDifference = false
            var emptyCycles = 0

            while (!sawOutputEOS && rawFrames < maxRawFrames && emptyCycles < 400) {
                if (!currentCoroutineContext().isActive) {
                    return@withContext Result.failure(IllegalStateException("Dibatalkan"))
                }
                if (!sawInputEOS) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEOS = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime.coerceAtLeast(0L), 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                            maxRawFrames = safeMaxSec * srcSampleRate
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            isFloatPcm = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING) == android.media.AudioFormat.ENCODING_PCM_FLOAT
                        }
                        emptyCycles = 0
                    }
                    outIdx >= 0 -> {
                        emptyCycles = 0
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            outBuf.order(ByteOrder.LITTLE_ENDIAN)

                            if (isFloatPcm) {
                                val floatBuf = outBuf.asFloatBuffer()
                                val inFrames = floatBuf.remaining() / srcChannels
                                if (rawFrames + inFrames > rawStereo.size / 2) {
                                    val newFrames = min(maxRawFrames, max(rawStereo.size / 2 * 2, rawFrames + inFrames + srcSampleRate * 8))
                                    if (newFrames > rawStereo.size / 2) rawStereo = rawStereo.copyOf(newFrames * 2)
                                }
                                var f = 0
                                while (f < inFrames && rawFrames < maxRawFrames && rawFrames < rawStereo.size / 2) {
                                    val base = f * srcChannels
                                    val fl = floatBuf.get(base).coerceIn(-1f, 1f)
                                    val fr = if (srcChannels >= 2) floatBuf.get(base + 1).coerceIn(-1f, 1f) else fl
                                    val l = (fl * 32767f).toInt().toShort()
                                    val r = (fr * 32767f).toInt().toShort()
                                    if (!sawSideDifference && abs(l.toInt() - r.toInt()) > 100) {
                                        sawSideDifference = true
                                    }
                                    rawStereo[rawFrames * 2] = l
                                    rawStereo[rawFrames * 2 + 1] = r
                                    rawFrames++
                                    f++
                                }
                            } else {
                                val shortBuf = outBuf.asShortBuffer()
                                val inFrames = shortBuf.remaining() / srcChannels
                                if (rawFrames + inFrames > rawStereo.size / 2) {
                                    val newFrames = min(maxRawFrames, max(rawStereo.size / 2 * 2, rawFrames + inFrames + srcSampleRate * 8))
                                    if (newFrames > rawStereo.size / 2) rawStereo = rawStereo.copyOf(newFrames * 2)
                                }
                                var f = 0
                                while (f < inFrames && rawFrames < maxRawFrames && rawFrames < rawStereo.size / 2) {
                                    val base = f * srcChannels
                                    val l = shortBuf.get(base)
                                    val r = if (srcChannels >= 2) shortBuf.get(base + 1) else l
                                    if (!sawSideDifference && abs(l.toInt() - r.toInt()) > 100) {
                                        sawSideDifference = true
                                    }
                                    rawStereo[rawFrames * 2] = l
                                    rawStereo[rawFrames * 2 + 1] = r
                                    rawFrames++
                                    f++
                                }
                            }

                            if (durationUs > 0L) {
                                onProgress((bufferInfo.presentationTimeUs.toFloat() / durationUs).coerceIn(0f, 0.95f))
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEOS = true
                        }
                    }
                    else -> {
                        if (sawInputEOS) emptyCycles++
                    }
                }
            }

            if (rawFrames < 2) {
                return@withContext Result.failure(IllegalStateException("File audio kosong atau format tidak didukung."))
            }

            val finalPcm: ShortArray
            val finalFrames: Int
            if (srcSampleRate == STUDIO_SAMPLE_RATE) {
                finalFrames = min(rawFrames, maxSamplesPerChannel)
                finalPcm = if (rawStereo.size == finalFrames * 2) rawStereo else rawStereo.copyOf(finalFrames * 2)
            } else {
                val ratio = srcSampleRate.toDouble() / STUDIO_SAMPLE_RATE.toDouble()
                finalFrames = min((rawFrames / ratio).toInt(), maxSamplesPerChannel)
                finalPcm = ShortArray(finalFrames * 2)
                for (i in 0 until finalFrames) {
                    val srcPos = i * ratio
                    val idx0 = srcPos.toInt().coerceIn(0, rawFrames - 1)
                    val idx1 = (idx0 + 1).coerceIn(0, rawFrames - 1)
                    val frac = (srcPos - idx0).toFloat()
                    val l0 = rawStereo[idx0 * 2]
                    val r0 = rawStereo[idx0 * 2 + 1]
                    val l1 = rawStereo[idx1 * 2]
                    val r1 = rawStereo[idx1 * 2 + 1]
                    finalPcm[i * 2] = (l0 + (l1 - l0) * frac).toInt().coerceIn(-32768, 32767).toShort()
                    finalPcm[i * 2 + 1] = (r0 + (r1 - r0) * frac).toInt().coerceIn(-32768, 32767).toShort()
                }
            }

            val waveform = buildWaveform(finalPcm, finalFrames, 96)
            onProgress(1f)
            Result.success(
                DecodedAudioTrack(
                    uri = uriString,
                    title = title,
                    sampleRate = STUDIO_SAMPLE_RATE,
                    totalFrames = finalFrames,
                    pcm = finalPcm,
                    waveform = waveform,
                    isStereoSource = srcChannels >= 2 && sawSideDifference
                )
            )
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    fun buildWaveform(pcm: ShortArray, totalFrames: Int, bins: Int): FloatArray {
        val out = FloatArray(bins)
        val block = max(1, totalFrames / bins)
        var maxPeak = 0.01f
        for (b in 0 until bins) {
            val start = b * block
            val end = min(totalFrames, start + block)
            var peak = 0f
            val step = max(1, (end - start) / 128)
            var i = start
            while (i < end) {
                val sample = max(abs(pcm[i * 2].toInt()), abs(pcm[i * 2 + 1].toInt())) / 32768f
                if (sample > peak) peak = sample
                i += step
            }
            out[b] = peak
            if (peak > maxPeak) maxPeak = peak
        }
        for (b in 0 until bins) out[b] = (out[b] / maxPeak).coerceIn(0.05f, 1f)
        return out
    }

    fun buildWavHeader(dataBytes: Long, sampleRate: Int = STUDIO_SAMPLE_RATE, channels: Int = 2, bitsPerSample: Int = 16): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val totalLen = dataBytes + 36L
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(totalLen.toInt())
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1.toShort()) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray())
            putInt(dataBytes.toInt())
        }.array()
    }

    fun saveStereoWav(
        context: Context,
        pcmInterleaved: ShortArray,
        totalFrames: Int,
        fileName: String,
        subFolder: String,
        artist: String = "LEMBATA PRIME Audio Studio",
        album: String = subFolder
    ): Result<Pair<String, String>> = runCatching {
        val safeName = if (fileName.endsWith(".wav", true)) fileName else "$fileName.wav"
        val dataBytes = totalFrames.toLong() * 4L
        val header = buildWavHeader(dataBytes, STUDIO_SAMPLE_RATE, 2, 16)
        val byteBuf = ByteArray(8192)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                put(MediaStore.Audio.Media.TITLE, safeName.removeSuffix(".wav"))
                put(MediaStore.Audio.Media.ARTIST, artist)
                put(MediaStore.Audio.Media.ALBUM, album)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$subFolder")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal membuat file WAV di Music/$subFolder")
            try {
                resolver.openOutputStream(uri)?.use { rawOut ->
                    val out = BufferedOutputStream(rawOut, 16384)
                    out.write(header)
                    var pos = 0
                    val chunkFrames = byteBuf.size / 4
                    while (pos < totalFrames) {
                        val count = min(chunkFrames, totalFrames - pos)
                        val bb = ByteBuffer.wrap(byteBuf, 0, count * 4).order(ByteOrder.LITTLE_ENDIAN)
                        val base = pos * 2
                        for (i in 0 until count * 2) bb.putShort(pcmInterleaved[base + i])
                        out.write(byteBuf, 0, count * 4)
                        pos += count
                    }
                    out.flush()
                } ?: throw IllegalStateException("Gagal membuka output stream WAV")
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri.toString() to safeName
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), subFolder)
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, safeName)
            BufferedOutputStream(FileOutputStream(file), 16384).use { out ->
                out.write(header)
                var pos = 0
                val chunkFrames = byteBuf.size / 4
                while (pos < totalFrames) {
                    val count = min(chunkFrames, totalFrames - pos)
                    val bb = ByteBuffer.wrap(byteBuf, 0, count * 4).order(ByteOrder.LITTLE_ENDIAN)
                    val base = pos * 2
                    for (i in 0 until count * 2) bb.putShort(pcmInterleaved[base + i])
                    out.write(byteBuf, 0, count * 4)
                    pos += count
                }
                out.flush()
            }
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("audio/wav"), null)
            Uri.fromFile(file).toString() to safeName
        }
    }

    fun softLimit(sample: Double): Short {
        val limited = if (abs(sample) > 0.85) tanh(sample * 0.96) else sample
        return (limited * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
    }
}
