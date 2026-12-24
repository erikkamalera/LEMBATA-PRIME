package com.example.media

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Export & import helper for AI Music Studio:
 * - WAV 16-bit & 24-bit, mono or stereo, 22.05 / 44.1 / 48 kHz (linear resampling)
 * - Lyrics TXT & SRT export + TXT/LRC/SRT parsing
 * - Full analysis CSV export (Locale.US)
 * - Android 7..15+ MediaStore safe saving without broad storage permissions
 */
object AiMusicExportHelper {

    fun buildSrtLyrics(lines: List<LyricLine>): String {
        val sb = StringBuilder()
        lines.sortedBy { it.startMs }.forEachIndexed { idx, line ->
            val end = if (line.endMs > line.startMs) line.endMs else line.startMs + 3000L
            val prefix = if (line.singerTag.isNotBlank()) "[${line.singerTag}] " else ""
            sb.appendLine(idx + 1)
            sb.appendLine("${formatSrtTime(line.startMs)} --> ${formatSrtTime(end)}")
            sb.appendLine("$prefix${line.text.trim()}")
            sb.appendLine()
        }
        return sb.toString()
    }

    fun buildTxtLyrics(lines: List<LyricLine>, title: String): String {
        val sb = StringBuilder()
        sb.appendLine(title.ifBlank { "Lirik AI Music Studio" })
        sb.appendLine("=".repeat(32))
        lines.sortedBy { it.startMs }.forEach { line ->
            val prefix = if (line.singerTag.isNotBlank()) "[${line.singerTag}] " else ""
            sb.appendLine("[${formatStudioTimecode(line.startMs)}] $prefix${line.text.trim()}")
        }
        return sb.toString()
    }

    fun parseImportedLyrics(raw: String): List<LyricLine> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        // SRT detection
        val srtRegex = Regex("""(\d{2}):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{2}):(\d{2}):(\d{2})[,.](\d{3})""")
        if (srtRegex.containsMatchIn(trimmed)) {
            val out = mutableListOf<LyricLine>()
            val blocks = trimmed.split(Regex("""\r?\n\s*\r?\n"""))
            blocks.forEachIndexed { idx, block ->
                val match = srtRegex.find(block) ?: return@forEachIndexed
                val g = match.groupValues
                val sMs = ((g[1].toLong() * 3600 + g[2].toLong() * 60 + g[3].toLong()) * 1000L) + g[4].toLong()
                val eMs = ((g[5].toLong() * 3600 + g[6].toLong() * 60 + g[7].toLong()) * 1000L) + g[8].toLong()
                val text = block.substring(match.range.last + 1).trim().replace(Regex("""\s+"""), " ")
                if (text.isNotEmpty()) out.add(LyricLine(now + idx, sMs, eMs.coerceAtLeast(sMs + 500L), text))
            }
            if (out.isNotEmpty()) return out
        }

        // LRC detection [mm:ss.xx]
        val lrcRegex = Regex("""^\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?](.*)$""")
        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val lrcParsed = mutableListOf<LyricLine>()
        lines.forEachIndexed { idx, line ->
            val m = lrcRegex.find(line)
            if (m != null) {
                val mins = m.groupValues[1].toLongOrNull() ?: 0L
                val secs = m.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = m.groupValues[3]
                val ms = when (fracRaw.length) {
                    1 -> fracRaw.toLong() * 100L
                    2 -> fracRaw.toLong() * 10L
                    3 -> fracRaw.toLong()
                    else -> 0L
                }
                val startMs = (mins * 60L + secs) * 1000L + ms
                val text = m.groupValues[4].trim()
                if (text.isNotEmpty()) {
                    lrcParsed.add(LyricLine(now + idx, startMs, startMs + 3500L, text))
                }
            }
        }
        if (lrcParsed.isNotEmpty()) {
            return lrcParsed.mapIndexed { i, item ->
                val nextStart = lrcParsed.getOrNull(i + 1)?.startMs ?: (item.startMs + 4000L)
                item.copy(endMs = nextStart.coerceAtLeast(item.startMs + 500L))
            }
        }

        // Plain TXT fallback: evenly spaced 3.5s lines
        return lines.mapIndexed { idx, text ->
            val s = idx * 3500L
            LyricLine(now + idx, s, s + 3500L, text)
        }
    }

    fun formatSrtTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val mins = (safe % 3_600_000L) / 60_000L
        val secs = (safe % 60_000L) / 1_000L
        val millis = safe % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, mins, secs, millis)
    }

    fun buildAnalysisCsv(result: AiMusicAnalysisResult): String {
        val sb = StringBuilder()
        sb.appendLine("Judul,BPM,Birama,Key,Confidence_Key,Aktivitas_Vokal,Durasi_Detik,Progresi_Akor")
        val safeTitle = "\"" + result.title.replace("\"", "\"\"") + "\""
        val chordSummary = "\"" + result.chords.take(24).joinToString(" - ") { it.label } + "\""
        sb.appendLine(
            "$safeTitle,${String.format(Locale.US, "%.2f", result.tempoResult.bpm)}," +
                "${result.tempoResult.timeSignature},\"${result.keyLabel}\"," +
                "${String.format(Locale.US, "%.2f", result.keyConfidence)}," +
                "${String.format(Locale.US, "%.2f", result.vocalActivityRatio)}," +
                "${String.format(Locale.US, "%.1f", result.durationMs / 1000f)},$chordSummary"
        )
        return sb.toString()
    }

    /**
     * Resamples interleaved stereo PCM from [srcRate] to [dstRate] via linear interpolation.
     */
    fun resampleStereo(pcm: ShortArray, srcFrames: Int, srcRate: Int, dstRate: Int): Pair<ShortArray, Int> {
        val safeFrames = min(srcFrames, pcm.size / 2)
        if (srcRate <= 0 || dstRate <= 0 || srcRate == dstRate || safeFrames <= 2) return pcm to safeFrames
        val dstFrames = ((safeFrames.toLong() * dstRate) / srcRate).toInt().coerceAtLeast(1)
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val out = ShortArray(dstFrames * 2)
        for (i in 0 until dstFrames) {
            val pos = i * ratio
            val i0 = pos.toInt().coerceIn(0, safeFrames - 1)
            val i1 = (i0 + 1).coerceAtMost(safeFrames - 1)
            val frac = pos - i0
            val l = pcm[i0 * 2] * (1.0 - frac) + pcm[i1 * 2] * frac
            val r = pcm[i0 * 2 + 1] * (1.0 - frac) + pcm[i1 * 2 + 1] * frac
            out[i * 2] = l.roundToInt().coerceIn(-32768, 32767).toShort()
            out[i * 2 + 1] = r.roundToInt().coerceIn(-32768, 32767).toShort()
        }
        return out to dstFrames
    }

    /**
     * Exports stereo PCM as WAV with configurable sample rate, bit depth (16/24-bit), and mono/stereo.
     */
    fun exportCustomWav(
        context: Context,
        pcmInterleaved: ShortArray,
        totalFrames: Int,
        srcSampleRate: Int,
        fileName: String,
        config: AiExportConfig
    ): Result<Pair<String, String>> = runCatching {
        val (resampled, outFrames) = resampleStereo(pcmInterleaved, totalFrames, srcSampleRate, config.sampleRate)
        val channels = if (config.stereo) 2 else 1
        val bits = if (config.bitDepth == 24) 24 else 16
        val bytesPerSample = bits / 8
        val dataBytes = outFrames.toLong() * channels * bytesPerSample
        val header = AudioPcmDecoder.buildWavHeader(dataBytes, config.sampleRate, channels, bits)
        val safeName = if (fileName.endsWith(".wav", true)) fileName else "$fileName.wav"

        val writeBody: (BufferedOutputStream) -> Unit = { out ->
            out.write(header)
            val chunkFrames = 1024
            val buf = ByteArray(chunkFrames * channels * bytesPerSample)
            var pos = 0
            while (pos < outFrames) {
                val count = min(chunkFrames, outFrames - pos)
                val bb = ByteBuffer.wrap(buf, 0, count * channels * bytesPerSample).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until count) {
                    val idx = (pos + i) * 2
                    val l = resampled[idx].toInt()
                    val r = resampled[idx + 1].toInt()
                    if (channels == 1) {
                        val m = ((l + r) / 2).coerceIn(-32768, 32767)
                        putSample(bb, m, bits)
                    } else {
                        putSample(bb, l, bits)
                        putSample(bb, r, bits)
                    }
                }
                out.write(buf, 0, count * channels * bytesPerSample)
                pos += count
            }
            out.flush()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                put(MediaStore.Audio.Media.TITLE, safeName.removeSuffix(".wav"))
                put(MediaStore.Audio.Media.ARTIST, "LEMBATA AI Music Studio")
                put(MediaStore.Audio.Media.ALBUM, config.subFolder)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/${config.subFolder}")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal membuat file ekspor di Music/${config.subFolder}")
            try {
                resolver.openOutputStream(uri)?.use { raw ->
                    writeBody(BufferedOutputStream(raw, 16384))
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
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), config.subFolder)
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, safeName)
            BufferedOutputStream(FileOutputStream(file), 16384).use { writeBody(it) }
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("audio/wav"), null)
            Uri.fromFile(file).toString() to safeName
        }
    }

    private fun putSample(bb: ByteBuffer, sample16: Int, bits: Int) {
        if (bits == 24) {
            val v24 = (sample16 shl 8)
            bb.put((v24 and 0xFF).toByte())
            bb.put(((v24 shr 8) and 0xFF).toByte())
            bb.put(((v24 shr 16) and 0xFF).toByte())
        } else {
            bb.putShort(sample16.toShort())
        }
    }

    fun saveTextFileToDocuments(
        context: Context,
        fileName: String,
        content: String,
        mimeType: String = "text/plain",
        subFolder: String = "LEMBATA_AI_STUDIO"
    ): Result<String> = saveBinaryFileToDocuments(
        context = context,
        fileName = fileName,
        bytes = content.toByteArray(Charsets.UTF_8),
        mimeType = mimeType,
        subFolder = subFolder
    )

    fun saveBinaryFileToDocuments(
        context: Context,
        fileName: String,
        bytes: ByteArray,
        mimeType: String = "application/octet-stream",
        subFolder: String = "LEMBATA_AI_STUDIO"
    ): Result<String> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/$subFolder")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Files.getContentUri("external"), values)
                ?: throw IllegalStateException("Gagal menyimpan file $fileName")
            try {
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw IllegalStateException("Gagal menulis $fileName")
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri.toString()
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), subFolder)
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            file.writeBytes(bytes)
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mimeType), null)
            file.absolutePath
        }
    }
}
