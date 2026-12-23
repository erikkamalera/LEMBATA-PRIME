package com.example.media

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Unified on-device Music Analyzer reusing TempoDetectorEngine + Goertzel chromagram
 * chord progression matching, Krumhansl-Schmuckler key detection, RMS/novelty song
 * section segmentation, vocal activity estimation, and spectrum/spectrogram snapshots.
 */
object AiMusicAnalyzerEngine {

    private val KS_MAJOR = doubleArrayOf(6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88)
    private val KS_MINOR = doubleArrayOf(6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17)

    suspend fun analyzeFull(
        context: Context,
        uriString: String,
        title: String,
        perfTier: StudioPerfTier = StudioPerfTier.STANDARD,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<AiMusicAnalysisResult> = withContext(Dispatchers.Default) {
        try {
            onProgress(0.05f, "Menganalisis BPM, birama & transien...")
            val tempoRes = TempoDetectorEngine.analyze(
                context = context,
                uriString = uriString,
                title = title,
                onProgress = { p, msg -> onProgress(0.05f + p * 0.45f, msg) }
            ).getOrElse { return@withContext Result.failure(it) }

            onProgress(0.52f, "Mendekode audio untuk analisis harmoni & spektrum...")
            val decoded = AudioPcmDecoder.decodeTrack(
                context = context,
                uriString = uriString,
                title = title,
                maxSeconds = perfTier.maxDecodeSeconds,
                onProgress = { p -> onProgress(0.52f + p * 0.16f, "Menyiapkan PCM analisis...") }
            ).getOrElse { return@withContext Result.failure(it) }

            onProgress(0.72f, "Mendeteksi key, akor, & struktur lagu...")
            val result = analyzeFromPcm(
                uri = uriString,
                title = title,
                pcm = decoded.pcm,
                totalFrames = decoded.totalFrames,
                sampleRate = decoded.sampleRate,
                isStereo = decoded.isStereoSource,
                tempoResult = tempoRes,
                waveform = decoded.waveform,
                spectrogramFrames = perfTier.spectrogramFrames
            )
            onProgress(1f, "Analisis selesai!")
            Result.success(result)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    /**
     * Pure DSP analysis entry point (also directly unit-testable with synthetic PCM).
     */
    fun analyzeFromPcm(
        uri: String,
        title: String,
        pcm: ShortArray,
        totalFrames: Int,
        sampleRate: Int,
        isStereo: Boolean,
        tempoResult: TempoAnalysisResult,
        waveform: FloatArray = AudioPcmDecoder.buildWaveform(pcm, totalFrames, 96),
        spectrogramFrames: Int = 48
    ): AiMusicAnalysisResult {
        val durationMs = (totalFrames * 1000L) / sampleRate.coerceAtLeast(1)
        val (keyRoot, keyMinor, keyConf) = detectKeyFromPcm(pcm, totalFrames, sampleRate)
        val chords = detectChordProgression(pcm, totalFrames, sampleRate, keyRoot, keyMinor)
        val sections = detectSongSections(pcm, totalFrames, sampleRate, durationMs)
        val vocalActivity = estimateVocalActivityRatio(pcm, totalFrames, sampleRate)
        val spectrum = computeSpectrumBins(pcm, totalFrames, sampleRate, 48)
        val spectrogram = computeSpectrogram(pcm, totalFrames, sampleRate, spectrogramFrames, 24)
        val keyLabel = "${MusicTheoryUtil.NOTE_NAMES[keyRoot]} ${if (keyMinor) "Minor" else "Mayor"}"

        return AiMusicAnalysisResult(
            uri = uri,
            title = title,
            durationMs = durationMs,
            tempoResult = tempoResult,
            keyRootIndex = keyRoot,
            keyIsMinor = keyMinor,
            keyLabel = keyLabel,
            keyConfidence = keyConf,
            chords = chords,
            sections = sections,
            vocalActivityRatio = vocalActivity,
            spectrumBins = spectrum,
            spectrogram = spectrogram,
            waveform = waveform,
            sampleRate = sampleRate,
            isStereo = isStereo
        )
    }

    fun detectKeyFromPcm(pcm: ShortArray, totalFrames: Int, sampleRate: Int): Triple<Int, Boolean, Float> {
        val chroma = computeGlobalChroma(pcm, totalFrames, sampleRate)
        return matchKrumhanslSchmuckler(chroma)
    }

    internal fun matchKrumhanslSchmuckler(chroma: DoubleArray): Triple<Int, Boolean, Float> {
        val meanC = chroma.average()
        var varC = 0.0
        for (v in chroma) varC += (v - meanC) * (v - meanC)
        if (varC < 1e-9) return Triple(0, false, 0f)

        var bestScore = -2.0
        var bestRoot = 0
        var bestMinor = false
        for (root in 0..11) {
            for (isMinor in listOf(false, true)) {
                val prof = if (isMinor) KS_MINOR else KS_MAJOR
                val meanP = prof.average()
                var num = 0.0
                var varP = 0.0
                for (i in 0..11) {
                    val c = chroma[(root + i) % 12] - meanC
                    val p = prof[i] - meanP
                    num += c * p
                    varP += p * p
                }
                val corr = num / sqrt(varC * varP).coerceAtLeast(1e-9)
                if (corr > bestScore) {
                    bestScore = corr
                    bestRoot = root
                    bestMinor = isMinor
                }
            }
        }
        return Triple(bestRoot, bestMinor, ((bestScore + 1.0) * 0.5).toFloat().coerceIn(0f, 1f))
    }

    private fun computeGlobalChroma(pcm: ShortArray, totalFrames: Int, sampleRate: Int): DoubleArray {
        val winSize = 2048
        val chroma = DoubleArray(12)
        val safeFrames = min(totalFrames, pcm.size / 2)
        if (safeFrames < winSize) return chroma
        val numWindows = 36
        val stride = max(winSize, (safeFrames - winSize) / max(1, numWindows - 1))
        val midiNotes = (40..76).toList()
        val coeff = DoubleArray(midiNotes.size) { i ->
            val hz = 440.0 * 2.0.pow((midiNotes[i] - 69) / 12.0)
            2.0 * cos(2.0 * PI * hz / sampleRate)
        }
        val hann = DoubleArray(winSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (winSize - 1))) }
        val buf = DoubleArray(winSize)

        var w = 0
        while (w < numWindows) {
            val base = w * stride
            if (base + winSize >= totalFrames) break
            var e = 0.0
            for (i in 0 until winSize) {
                val p = (base + i) * 2
                val mono = (pcm[p] + pcm[p + 1]) * (0.5 / 32768.0) * hann[i]
                buf[i] = mono
                e += mono * mono
            }
            if (sqrt(e / winSize) > 0.01) {
                for (nIdx in midiNotes.indices) {
                    val c = coeff[nIdx]
                    var s1 = 0.0; var s2 = 0.0
                    for (i in 0 until winSize) {
                        val s0 = buf[i] + c * s1 - s2
                        s2 = s1; s1 = s0
                    }
                    val mag = sqrt(max(0.0, s1 * s1 + s2 * s2 - c * s1 * s2))
                    chroma[midiNotes[nIdx] % 12] += mag
                }
            }
            w++
        }
        val mx = chroma.maxOrNull()?.coerceAtLeast(1e-6) ?: 1.0
        for (i in 0..11) chroma[i] /= mx
        return chroma
    }

    /**
     * Detects timed major/minor triads across the track using Goertzel chroma per window,
     * biased gently toward chords diatonic to the detected key to avoid stray glitches.
     */
    fun detectChordProgression(
        pcm: ShortArray,
        totalFrames: Int,
        sampleRate: Int,
        keyRoot: Int,
        keyIsMinor: Boolean
    ): List<ChordEvent> {
        val safeFrames = min(totalFrames, pcm.size / 2)
        val windowSec = 2.0
        val winFrames = (sampleRate * windowSec).toInt().coerceAtLeast(2048)
        val fftWin = 2048
        if (safeFrames < fftWin) return emptyList()

        val midiNotes = (40..76).toList()
        val coeff = DoubleArray(midiNotes.size) { i ->
            val hz = 440.0 * 2.0.pow((midiNotes[i] - 69) / 12.0)
            2.0 * cos(2.0 * PI * hz / sampleRate)
        }
        val hann = DoubleArray(fftWin) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (fftWin - 1))) }
        val buf = DoubleArray(fftWin)
        val safeRoot = ((keyRoot % 12) + 12) % 12
        val scaleMask = if (keyIsMinor) setOf(0, 2, 3, 5, 7, 8, 10) else setOf(0, 2, 4, 5, 7, 9, 11)
        val keyPitchClasses = scaleMask.map { (safeRoot + it) % 12 }.toSet()

        val raw = mutableListOf<ChordEvent>()
        var startFrame = 0
        while (startFrame < safeFrames) {
            val endFrame = min(safeFrames, startFrame + winFrames)
            val chroma = DoubleArray(12)
            var active = false
            // Sample up to 3 evenly spaced sub-windows inside each 2s chord segment
            for (sub in 0..2) {
                val off = startFrame + ((endFrame - startFrame - fftWin).coerceAtLeast(0) * sub) / 2
                if (off + fftWin > safeFrames) continue
                var e = 0.0
                for (i in 0 until fftWin) {
                    val p = (off + i) * 2
                    val mono = (pcm[p] + pcm[p + 1]) * (0.5 / 32768.0) * hann[i]
                    buf[i] = mono
                    e += mono * mono
                }
                if (sqrt(e / fftWin) < 0.008) continue
                active = true
                for (nIdx in midiNotes.indices) {
                    val c = coeff[nIdx]
                    var s1 = 0.0; var s2 = 0.0
                    for (i in 0 until fftWin) {
                        val s0 = buf[i] + c * s1 - s2
                        s2 = s1; s1 = s0
                    }
                    chroma[midiNotes[nIdx] % 12] += sqrt(max(0.0, s1 * s1 + s2 * s2 - c * s1 * s2))
                }
            }

            if (active) {
                val sum = chroma.sum().coerceAtLeast(1e-6)
                for (i in 0..11) chroma[i] /= sum
                var bestScore = -1.0
                var bestRoot = keyRoot
                var bestMinor = keyIsMinor
                for (r in 0..11) {
                    for (isMin in listOf(false, true)) {
                        val third = (r + if (isMin) 3 else 4) % 12
                        val fifth = (r + 7) % 12
                        val triadEnergy = chroma[r] * 1.15 + chroma[third] * 1.0 + chroma[fifth] * 0.9
                        val inKey = r in keyPitchClasses && third in keyPitchClasses && fifth in keyPitchClasses
                        val score = triadEnergy + if (inKey) 0.12 else 0.0
                        if (score > bestScore) {
                            bestScore = score
                            bestRoot = r
                            bestMinor = isMin
                        }
                    }
                }
                val startMs = (startFrame * 1000L) / sampleRate
                val endMs = (endFrame * 1000L) / sampleRate
                val conf = bestScore.toFloat().coerceIn(0f, 1f)
                val prev = raw.lastOrNull()
                if (prev != null && prev.rootIndex == bestRoot && prev.isMinor == bestMinor) {
                    raw[raw.lastIndex] = prev.copy(endMs = endMs, confidence = (prev.confidence + conf) * 0.5f)
                } else {
                    raw.add(ChordEvent(startMs, endMs, bestRoot, bestMinor, conf))
                }
            }
            startFrame += winFrames
        }
        return raw.take(120)
    }

    /**
     * Estimates Intro / Verse / Chorus / Bridge / Outro regions from RMS energy contour.
     */
    fun detectSongSections(
        pcm: ShortArray,
        totalFrames: Int,
        sampleRate: Int,
        durationMs: Long
    ): List<SongSection> {
        val safeFrames = min(totalFrames, pcm.size / 2)
        if (durationMs < 8_000L || safeFrames < sampleRate) {
            return listOf(SongSection(1, "Full Track", 0L, durationMs, 0.7f))
        }
        val numSlices = 24
        val sliceFrames = max(1, safeFrames / numSlices)
        val energies = FloatArray(numSlices)
        var maxE = 0.001f
        for (s in 0 until numSlices) {
            val st = s * sliceFrames
            val en = min(safeFrames, st + sliceFrames)
            var sumSq = 0.0
            val step = max(1, (en - st) / 512)
            var count = 0
            var i = st
            while (i < en) {
                val m = (pcm[i * 2] + pcm[i * 2 + 1]) * (0.5 / 32768.0)
                sumSq += m * m
                count++
                i += step
            }
            val rms = sqrt(sumSq / max(1, count)).toFloat()
            energies[s] = rms
            if (rms > maxE) maxE = rms
        }
        for (s in 0 until numSlices) energies[s] = (energies[s] / maxE).coerceIn(0f, 1f)

        val avgE = energies.average().toFloat()
        val boundaries = listOf(0, 3, 8, 13, 17, 21, numSlices)
        val labels = listOf("Intro", "Verse 1", "Chorus 1", "Verse 2", "Bridge", "Outro")
        val sections = mutableListOf<SongSection>()
        for (idx in 0 until labels.size) {
            val bStart = boundaries[idx]
            val bEnd = boundaries[idx + 1]
            var eSum = 0f
            for (k in bStart until bEnd) eSum += energies[k]
            val meanE = eSum / max(1, bEnd - bStart)
            val resolvedName = when (idx) {
                0 -> "Intro"
                labels.lastIndex -> "Outro"
                else -> if (meanE >= avgE * 1.12f) "Chorus ${if (idx >= 3) 2 else 1}" else labels[idx]
            }
            val sMs = (durationMs * bStart) / numSlices
            val eMs = (durationMs * bEnd) / numSlices
            sections.add(SongSection(idx + 1, resolvedName, sMs, eMs, meanE))
        }
        return sections
    }

    /**
     * Approximates mid-channel vocal energy ratio relative to total energy.
     */
    fun estimateVocalActivityRatio(pcm: ShortArray, totalFrames: Int, sampleRate: Int): Float {
        val safeFrames = min(totalFrames, pcm.size / 2)
        if (safeFrames < 1024) return 0f
        val step = max(1, safeFrames / 12000)
        var midHits = 0
        var total = 0
        var lpLow = 0.0
        var lpHigh = 0.0
        val aLow = (2.0 * PI * 260.0 / sampleRate).coerceIn(0.01, 0.5)
        val aHigh = (2.0 * PI * 3400.0 / sampleRate).coerceIn(0.05, 0.85)
        var i = 0
        while (i < safeFrames) {
            val l = pcm[i * 2] / 32768.0
            val r = pcm[i * 2 + 1] / 32768.0
            val mid = (l + r) * 0.5
            val side = (l - r) * 0.5
            lpLow += aLow * (mid - lpLow)
            lpHigh += aHigh * (mid - lpHigh)
            val vocBand = abs(lpHigh - lpLow)
            if (vocBand > 0.02 && vocBand > abs(side) * 1.15) midHits++
            total++
            i += step
        }
        return (midHits.toFloat() / max(1, total)).coerceIn(0f, 1f)
    }

    /**
     * Computes log-spaced magnitude spectrum snapshot (bins 0..1) via Goertzel bank.
     */
    fun computeSpectrumBins(pcm: ShortArray, totalFrames: Int, sampleRate: Int, bins: Int = 48): FloatArray {
        val out = FloatArray(bins)
        val safeFrames = min(totalFrames, pcm.size / 2)
        val winSize = min(2048, safeFrames)
        if (winSize < 256) return out
        val start = max(0, (safeFrames - winSize) / 2)
        val hann = DoubleArray(winSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (winSize - 1))) }
        val buf = DoubleArray(winSize)
        for (i in 0 until winSize) {
            val p = (start + i) * 2
            buf[i] = (pcm[p] + pcm[p + 1]) * (0.5 / 32768.0) * hann[i]
        }
        val minHz = 40.0
        val maxHz = min(14000.0, sampleRate * 0.45)
        var maxMag = 1e-6
        val mags = DoubleArray(bins)
        for (b in 0 until bins) {
            val frac = b.toDouble() / max(1, bins - 1)
            val hz = minHz * (maxHz / minHz).pow(frac)
            val coeff = 2.0 * cos(2.0 * PI * hz / sampleRate)
            var s1 = 0.0; var s2 = 0.0
            for (i in 0 until winSize) {
                val s0 = buf[i] + coeff * s1 - s2
                s2 = s1; s1 = s0
            }
            val mag = sqrt(max(0.0, s1 * s1 + s2 * s2 - coeff * s1 * s2))
            mags[b] = mag
            if (mag > maxMag) maxMag = mag
        }
        for (b in 0 until bins) {
            val db = 20.0 * log10((mags[b] / maxMag).coerceAtLeast(1e-3))
            out[b] = ((db + 55.0) / 55.0).toFloat().coerceIn(0.04f, 1f)
        }
        return out
    }

    /**
     * Computes compact spectrogram frames × bands for on-device Canvas rendering.
     */
    fun computeSpectrogram(
        pcm: ShortArray,
        totalFrames: Int,
        sampleRate: Int,
        frames: Int = 48,
        bands: Int = 24
    ): List<FloatArray> {
        val safeFrames = min(totalFrames, pcm.size / 2)
        val winSize = min(1024, safeFrames)
        if (winSize < 256 || frames <= 0) return emptyList()
        val hann = DoubleArray(winSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (winSize - 1))) }
        val minHz = 60.0
        val maxHz = min(12000.0, sampleRate * 0.44)
        val coeffs = DoubleArray(bands) { b ->
            val hz = minHz * (maxHz / minHz).pow(b.toDouble() / max(1, bands - 1))
            2.0 * cos(2.0 * PI * hz / sampleRate)
        }
        val stride = max(1, (safeFrames - winSize) / max(1, frames - 1))
        val rawFrames = Array(frames) { DoubleArray(bands) }
        var globalMax = 1e-6
        val buf = DoubleArray(winSize)

        for (f in 0 until frames) {
            val base = min(max(0, safeFrames - winSize), f * stride)
            for (i in 0 until winSize) {
                val p = (base + i) * 2
                buf[i] = (pcm[p] + pcm[p + 1]) * (0.5 / 32768.0) * hann[i]
            }
            for (b in 0 until bands) {
                val c = coeffs[b]
                var s1 = 0.0; var s2 = 0.0
                for (i in 0 until winSize) {
                    val s0 = buf[i] + c * s1 - s2
                    s2 = s1; s1 = s0
                }
                val mag = sqrt(max(0.0, s1 * s1 + s2 * s2 - c * s1 * s2))
                rawFrames[f][b] = mag
                if (mag > globalMax) globalMax = mag
            }
        }
        return rawFrames.map { row ->
            FloatArray(bands) { b ->
                val db = 20.0 * log10((row[b] / globalMax).coerceAtLeast(1e-3))
                ((db + 50.0) / 50.0).toFloat().coerceIn(0f, 1f)
            }
        }
    }
}
