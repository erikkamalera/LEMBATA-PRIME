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
    // Temperley-Kostka-Payne (stronger on modern Pop / Rock / Electronic harmony)
    private val TKP_MAJOR = doubleArrayOf(5.0, 2.0, 3.5, 2.0, 4.5, 4.0, 2.0, 4.5, 2.0, 3.5, 1.5, 4.0)
    private val TKP_MINOR = doubleArrayOf(5.0, 2.0, 3.5, 4.5, 2.0, 4.0, 2.0, 4.5, 3.5, 2.0, 1.5, 4.0)
    // Sha'ath / EDMA-inspired balanced profile (reduces relative major/minor drift on EDM & Dangdut)
    private val EDMA_MAJOR = doubleArrayOf(1.0, 0.29, 0.62, 0.28, 0.80, 0.60, 0.30, 0.88, 0.32, 0.56, 0.28, 0.50)
    private val EDMA_MINOR = doubleArrayOf(1.0, 0.28, 0.58, 0.82, 0.30, 0.62, 0.29, 0.86, 0.56, 0.30, 0.54, 0.36)

    internal data class SharpChromaSummary(
        val fullChroma: DoubleArray,
        val bassChroma: DoubleArray,
        val cadenceChroma: DoubleArray,
        val tuningCents: Double,
        val activeWindows: Int
    )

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
        val summary = computeSharpChromas(pcm, totalFrames, sampleRate, maxWindows = 96)
        return matchKeyEnsemble(summary.fullChroma, summary.bassChroma, summary.cadenceChroma)
    }

    /**
     * Allows VocalHarmonyEngine to share the exact same high-resolution key engine while optionally
     * fusing a vocal melody pitch histogram.
     */
    internal fun detectKeyWithOptionalVocalHint(
        pcm: ShortArray,
        totalFrames: Int,
        sampleRate: Int,
        vocalHistogram: DoubleArray? = null,
        vocalWeight: Double = 0.14
    ): Triple<Int, Boolean, Float> {
        val summary = computeSharpChromas(pcm, totalFrames, sampleRate, maxWindows = 96)
        if (summary.activeWindows < 2) return Triple(0, false, 0f)
        val blended = summary.fullChroma.copyOf()
        if (vocalHistogram != null && vocalHistogram.size == 12) {
            val vSum = vocalHistogram.sum()
            val cSum = blended.sum()
            if (vSum > 1e-6 && cSum > 1e-6) {
                val w = vocalWeight.coerceIn(0.0, 0.35)
                for (i in 0..11) {
                    blended[i] = (blended[i] / cSum) * (1.0 - w) + (vocalHistogram[i] / vSum) * w
                }
            }
        }
        return matchKeyEnsemble(blended, summary.bassChroma, summary.cadenceChroma)
    }

    internal fun matchKrumhanslSchmuckler(chroma: DoubleArray): Triple<Int, Boolean, Float> =
        matchKeyEnsemble(chroma, null, null)

    internal fun matchKeyEnsemble(
        fullChroma: DoubleArray,
        bassChroma: DoubleArray?,
        cadenceChroma: DoubleArray?
    ): Triple<Int, Boolean, Float> {
        val normFull = normalizeMax(fullChroma)
        val meanC = normFull.average()
        var varC = 0.0
        for (v in normFull) varC += (v - meanC) * (v - meanC)
        if (varC < 1e-9) return Triple(0, false, 0f)

        val normBass = bassChroma?.takeIf { it.sum() > 1e-6 }?.let(::normalizeMax)
        val normCad = cadenceChroma?.takeIf { it.sum() > 1e-6 }?.let(::normalizeMax)

        var bestScore = -4.0
        var secondScore = -4.0
        var bestRoot = 0
        var bestMinor = false

        for (root in 0..11) {
            for (isMinor in listOf(false, true)) {
                val cKs = pearsonRotate(normFull, meanC, varC, if (isMinor) KS_MINOR else KS_MAJOR, root)
                val cTkp = pearsonRotate(normFull, meanC, varC, if (isMinor) TKP_MINOR else TKP_MAJOR, root)
                val cEdma = pearsonRotate(normFull, meanC, varC, if (isMinor) EDMA_MINOR else EDMA_MAJOR, root)
                var score = cKs * 0.36 + cTkp * 0.34 + cEdma * 0.30

                // Disambiguate relative Major vs Minor using true bass roots & opening/closing cadence
                if (normBass != null) {
                    val fifth = (root + 7) % 12
                    val relTonic = if (isMinor) (root + 3) % 12 else (root + 9) % 12
                    val bassAdvantage = (normBass[root] + 0.38 * normBass[fifth] - 0.32 * normBass[relTonic])
                    score += 0.075 * bassAdvantage
                }
                if (normCad != null) {
                    val relTonic = if (isMinor) (root + 3) % 12 else (root + 9) % 12
                    score += 0.042 * (normCad[root] - 0.55 * normCad[relTonic])
                }

                if (score > bestScore) {
                    secondScore = bestScore
                    bestScore = score
                    bestRoot = root
                    bestMinor = isMinor
                } else if (score > secondScore) {
                    secondScore = score
                }
            }
        }
        val corrConf = ((bestScore + 0.15) / 1.08).coerceIn(0.0, 1.0)
        val marginConf = ((bestScore - secondScore) / 0.22).coerceIn(0.0, 1.0)
        val conf = (corrConf * 0.72 + marginConf * 0.28).toFloat().coerceIn(0.25f, 0.99f)
        return Triple(bestRoot, bestMinor, conf)
    }

    private fun normalizeMax(arr: DoubleArray): DoubleArray {
        val mx = arr.maxOrNull()?.coerceAtLeast(1e-9) ?: 1.0
        return DoubleArray(arr.size) { arr[it] / mx }
    }

    private fun pearsonRotate(
        chroma: DoubleArray,
        meanC: Double,
        varC: Double,
        profile: DoubleArray,
        root: Int
    ): Double {
        val meanP = profile.average()
        var num = 0.0
        var varP = 0.0
        for (i in 0..11) {
            val c = chroma[(root + i) % 12] - meanC
            val p = profile[i] - meanP
            num += c * p
            varP += p * p
        }
        return num / sqrt(varC * varP).coerceAtLeast(1e-9)
    }

    /**
     * Downsamples stereo PCM to ~11.025 kHz mono for 8x sharper Goertzel low-note frequency
     * resolution (~2.7 Hz/bin @ 4096-pt), cleanly separating E2 (82.4 Hz) vs F2 (87.3 Hz) bass notes!
     */
    private fun downsampleMono(pcm: ShortArray, safeFrames: Int, sampleRate: Int): Pair<FloatArray, Double> {
        val decim = when {
            sampleRate >= 32000 && safeFrames >= 16384 -> 4
            sampleRate >= 16000 && safeFrames >= 8192 -> 2
            else -> 1
        }
        val outLen = safeFrames / decim
        val out = FloatArray(outLen)
        val invScale = 0.5f / 32768f
        if (decim == 1) {
            for (i in 0 until outLen) {
                val p = i * 2
                out[i] = (pcm[p] + pcm[p + 1]) * invScale
            }
            return out to sampleRate.toDouble()
        }
        // 2-pole low-pass anti-aliasing prefilter (~0.38 * new Nyquist) before decimation
        val targetNyquist = (sampleRate.toDouble() / decim) * 0.5
        val fc = targetNyquist * 0.72
        val alpha = (1.0 - kotlin.math.exp(-2.0 * PI * fc / sampleRate.toDouble())).coerceIn(0.05, 0.85).toFloat()
        var lp1 = 0f
        var lp2 = 0f
        var i = 0
        while (i < outLen) {
            var acc = 0f
            val base = i * decim
            for (d in 0 until decim) {
                val p = (base + d) * 2
                val mono = (pcm[p] + pcm[p + 1]) * invScale
                lp1 += alpha * (mono - lp1)
                lp2 += alpha * (lp1 - lp2)
                acc += lp2
            }
            out[i] = acc / decim
            i++
        }
        return out to (sampleRate.toDouble() / decim)
    }

    /**
     * Estimates A4 tuning offset (-45..+45 cents) by picking the reference shift producing the
     * sharpest chroma peak-to-mean contrast (handles 432 Hz, 442 Hz, & slightly pitch-shifted rips).
     */
    private fun estimateTuningCents(mono: FloatArray, sr: Double, winSize: Int): Double {
        if (mono.size < winSize * 2) return 0.0
        val probeWindows = min(14, max(2, mono.size / winSize))
        val stride = max(winSize / 2, (mono.size - winSize) / max(1, probeWindows - 1))
        val hann = DoubleArray(winSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (winSize - 1))) }
        val midiNotes = (45..76).toList() // focus on clean midrange fundamentals
        val candidateOffsets = doubleArrayOf(-45.0, -30.0, -15.0, 0.0, 15.0, 30.0, 45.0)
        var bestOffset = 0.0
        var bestSharpness = -1.0

        val activeBufs = ArrayList<DoubleArray>(probeWindows)
        for (w in 0 until probeWindows) {
            val base = w * stride
            if (base + winSize > mono.size) break
            var e = 0.0
            val tmp = DoubleArray(winSize)
            for (i in 0 until winSize) {
                val v = mono[base + i] * hann[i]
                tmp[i] = v
                e += v * v
            }
            if (sqrt(e / winSize) > 0.012) {
                activeBufs.add(tmp)
            }
        }
        if (activeBufs.isEmpty()) return 0.0

        val localChroma = DoubleArray(12)
        for (cents in candidateOffsets) {
            val a4 = 440.0 * 2.0.pow(cents / 1200.0)
            var sharpnessSum = 0.0
            localChroma.fill(0.0)
            for (idx in midiNotes.indices) {
                val hz = a4 * 2.0.pow((midiNotes[idx] - 69) / 12.0)
                if (hz >= sr * 0.45) continue
                val c = 2.0 * cos(2.0 * PI * hz / sr)
                var magSum = 0.0
                for (b in activeBufs) {
                    var s1 = 0.0; var s2 = 0.0
                    for (i in 0 until winSize) {
                        val s0 = b[i] + c * s1 - s2
                        s2 = s1; s1 = s0
                    }
                    magSum += sqrt(max(0.0, s1 * s1 + s2 * s2 - c * s1 * s2))
                }
                sharpnessSum += magSum
                localChroma[midiNotes[idx] % 12] += magSum
            }
            var chromaSq = 0.0
            val total = localChroma.sum().coerceAtLeast(1e-9)
            for (pc in 0..11) {
                val p = localChroma[pc] / total
                chromaSq += p * p
            }
            val score = chromaSq * (sharpnessSum / activeBufs.size).coerceAtLeast(1e-6)
            if (score > bestSharpness) {
                bestSharpness = score
                bestOffset = cents
            }
        }
        return bestOffset
    }

    internal fun computeSharpChromas(
        pcm: ShortArray,
        totalFrames: Int,
        sampleRate: Int,
        maxWindows: Int = 96
    ): SharpChromaSummary {
        val fullChroma = DoubleArray(12)
        val bassChroma = DoubleArray(12)
        val cadenceChroma = DoubleArray(12)
        val safeFrames = min(totalFrames, pcm.size / 2)
        if (safeFrames < 512) return SharpChromaSummary(fullChroma, bassChroma, cadenceChroma, 0.0, 0)

        val (mono, effSr) = downsampleMono(pcm, safeFrames, sampleRate)
        val winSize = when {
            mono.size >= 4096 -> 4096
            mono.size >= 2048 -> 2048
            mono.size >= 1024 -> 1024
            else -> mono.size
        }
        val tuningCents = if (mono.size >= winSize * 4) estimateTuningCents(mono, effSr, min(2048, winSize)) else 0.0
        val a4 = 440.0 * 2.0.pow(tuningCents / 1200.0)

        val numWindows = maxWindows.coerceAtLeast(4)
        val stride = max(winSize / 2, (mono.size - winSize) / max(1, numWindows - 1))
        val midiNotes = (36..84).filter { m ->
            val hz = a4 * 2.0.pow((m - 69) / 12.0)
            hz in 55.0..(effSr * 0.45)
        }
        val coeff = DoubleArray(midiNotes.size) { i ->
            val hz = a4 * 2.0.pow((midiNotes[i] - 69) / 12.0)
            2.0 * cos(2.0 * PI * hz / effSr)
        }
        val hann = DoubleArray(winSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (winSize - 1))) }
        val buf = DoubleArray(winSize)

        var activeWindows = 0
        var fallbackWindows = 0
        val fallbackFull = DoubleArray(12)
        val fallbackBass = DoubleArray(12)
        val fallbackCadence = DoubleArray(12)
        val winChroma = DoubleArray(12)
        val winBass = DoubleArray(12)
        var w = 0
        while (w < numWindows) {
            val base = w * stride
            if (base + winSize > mono.size) break
            var e = 0.0
            for (i in 0 until winSize) {
                val x = mono[base + i] * hann[i]
                buf[i] = x
                e += x * x
            }
            val rms = sqrt(e / winSize)
            if (rms > 0.008) {
                winChroma.fill(0.0)
                winBass.fill(0.0)
                for (nIdx in midiNotes.indices) {
                    val c = coeff[nIdx]
                    var s1 = 0.0; var s2 = 0.0
                    for (i in 0 until winSize) {
                        val s0 = buf[i] + c * s1 - s2
                        s2 = s1; s1 = s0
                    }
                    val mag = sqrt(max(0.0, s1 * s1 + s2 * s2 - c * s1 * s2))
                    val midi = midiNotes[nIdx]
                    val pc = midi % 12
                    // Weight bass register slightly stronger so harmonic root grounds the key
                    val weight = if (midi <= 55) 1.25 else if (midi >= 74) 0.78 else 1.0
                    winChroma[pc] += mag * weight
                    if (midi in 36..55) winBass[pc] += mag
                }

                val winMean = winChroma.average().coerceAtLeast(1e-9)
                val winMax = winChroma.maxOrNull() ?: 0.0
                // Log-compress & L2-normalize per window so soft verses & loud choruses vote equally
                var l2Sq = 0.0
                val comp = DoubleArray(12) { pc ->
                    val v = kotlin.math.ln(1.0 + 14.0 * (winChroma[pc] / winMax.coerceAtLeast(1e-9)))
                    l2Sq += v * v
                    v
                }
                val invL2 = 1.0 / sqrt(l2Sq).coerceAtLeast(1e-9)
                val isCadence = (base < mono.size / 8) || (base + winSize > (mono.size * 7) / 8)
                val bMax = winBass.maxOrNull() ?: 0.0

                for (pc in 0..11) {
                    val nv = comp[pc] * invL2
                    fallbackFull[pc] += nv
                    if (isCadence) fallbackCadence[pc] += nv
                }
                if (bMax > 1e-6) {
                    for (pc in 0..11) {
                        fallbackBass[pc] += kotlin.math.ln(1.0 + 10.0 * (winBass[pc] / bMax))
                    }
                }
                fallbackWindows++

                // Prefer tonal windows over flat broadband drum-only/noise windows
                val crest = winMax / winMean
                if (crest >= 1.48 || numWindows <= 12) {
                    for (pc in 0..11) {
                        val nv = comp[pc] * invL2
                        fullChroma[pc] += nv
                        if (isCadence) cadenceChroma[pc] += nv
                    }
                    if (bMax > 1e-6) {
                        for (pc in 0..11) {
                            bassChroma[pc] += kotlin.math.ln(1.0 + 10.0 * (winBass[pc] / bMax))
                        }
                    }
                    activeWindows++
                }
            }
            w++
        }

        val useFallback = activeWindows < min(4, fallbackWindows)
        val normFull = normalizeMax(if (useFallback) fallbackFull else fullChroma)
        val outBass = if (useFallback) fallbackBass else bassChroma
        val outCadence = if (useFallback) fallbackCadence else cadenceChroma
        val outCount = if (useFallback) fallbackWindows else activeWindows
        return SharpChromaSummary(normFull, outBass, outCadence, tuningCents, outCount)
    }

    /**
     * Detects timed major/minor triads across the track using sharp downsampled Goertzel chroma
     * per segment, with bass-root reinforcement and diatonic key bias.
     */
    fun detectChordProgression(
        pcm: ShortArray,
        totalFrames: Int,
        sampleRate: Int,
        keyRoot: Int,
        keyIsMinor: Boolean
    ): List<ChordEvent> {
        val safeFrames = min(totalFrames, pcm.size / 2)
        if (safeFrames < 512) return emptyList()

        val (mono, effSr) = downsampleMono(pcm, safeFrames, sampleRate)
        val winFrames = (effSr * 2.0).toInt().coerceAtLeast(512)
        val fftWin = when {
            mono.size >= 2048 -> 2048
            mono.size >= 1024 -> 1024
            else -> mono.size
        }
        val tuningCents = if (mono.size >= fftWin * 4) estimateTuningCents(mono, effSr, fftWin) else 0.0
        val a4 = 440.0 * 2.0.pow(tuningCents / 1200.0)

        val midiNotes = (36..80).filter { m ->
            val hz = a4 * 2.0.pow((m - 69) / 12.0)
            hz in 55.0..(effSr * 0.45)
        }
        val coeff = DoubleArray(midiNotes.size) { i ->
            val hz = a4 * 2.0.pow((midiNotes[i] - 69) / 12.0)
            2.0 * cos(2.0 * PI * hz / effSr)
        }
        val hann = DoubleArray(fftWin) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (fftWin - 1))) }
        val buf = DoubleArray(fftWin)
        val safeRoot = ((keyRoot % 12) + 12) % 12
        val scaleMask = if (keyIsMinor) setOf(0, 2, 3, 5, 7, 8, 10) else setOf(0, 2, 4, 5, 7, 9, 11)
        val keyPitchClasses = scaleMask.map { (safeRoot + it) % 12 }.toSet()

        val raw = mutableListOf<ChordEvent>()
        var startFrame = 0
        while (startFrame < mono.size) {
            val endFrame = min(mono.size, startFrame + winFrames)
            val chroma = DoubleArray(12)
            val bass = DoubleArray(12)
            val rawChromaFallback = DoubleArray(12)
            val rawBassFallback = DoubleArray(12)
            val subChroma = DoubleArray(12)
            val subBass = DoubleArray(12)
            var active = false
            var tonalSubCount = 0
            for (sub in 0..2) {
                val off = startFrame + ((endFrame - startFrame - fftWin).coerceAtLeast(0) * sub) / 2
                if (off + fftWin > mono.size) continue
                var e = 0.0
                for (i in 0 until fftWin) {
                    val x = mono[off + i] * hann[i]
                    buf[i] = x
                    e += x * x
                }
                if (sqrt(e / fftWin) < 0.008) continue
                active = true
                subChroma.fill(0.0)
                subBass.fill(0.0)
                for (nIdx in midiNotes.indices) {
                    val c = coeff[nIdx]
                    var s1 = 0.0; var s2 = 0.0
                    for (i in 0 until fftWin) {
                        val s0 = buf[i] + c * s1 - s2
                        s2 = s1; s1 = s0
                    }
                    val mag = sqrt(max(0.0, s1 * s1 + s2 * s2 - c * s1 * s2))
                    val midi = midiNotes[nIdx]
                    val pc = midi % 12
                    subChroma[pc] += mag
                    if (midi in 36..55) subBass[pc] += mag
                }
                for (pc in 0..11) {
                    rawChromaFallback[pc] += subChroma[pc]
                    rawBassFallback[pc] += subBass[pc]
                }
                val sMean = subChroma.average().coerceAtLeast(1e-9)
                val sMax = subChroma.maxOrNull() ?: 0.0
                if (sMax / sMean >= 1.35) {
                    tonalSubCount++
                    for (pc in 0..11) {
                        chroma[pc] += subChroma[pc]
                        bass[pc] += subBass[pc]
                    }
                }
            }
            if (active && tonalSubCount == 0) {
                for (pc in 0..11) {
                    chroma[pc] = rawChromaFallback[pc]
                    bass[pc] = rawBassFallback[pc]
                }
            }

            if (active) {
                val sum = chroma.sum().coerceAtLeast(1e-6)
                for (i in 0..11) chroma[i] /= sum
                val bSum = bass.sum()
                if (bSum > 1e-6) for (i in 0..11) bass[i] /= bSum

                var bestScore = -1.0
                var bestRoot = safeRoot
                var bestMinor = keyIsMinor
                for (r in 0..11) {
                    for (isMin in listOf(false, true)) {
                        val third = (r + if (isMin) 3 else 4) % 12
                        val fifth = (r + 7) % 12
                        val triadEnergy = chroma[r] * 1.18 + chroma[third] * 1.02 + chroma[fifth] * 0.88
                        val bassBoost = if (bSum > 1e-6) bass[r] * 0.16 else 0.0
                        val inKey = r in keyPitchClasses && third in keyPitchClasses && fifth in keyPitchClasses
                        val score = triadEnergy + bassBoost + if (inKey) 0.10 else 0.0
                        if (score > bestScore) {
                            bestScore = score
                            bestRoot = r
                            bestMinor = isMin
                        }
                    }
                }
                val startMs = ((startFrame * 1000L) / effSr).toLong()
                val endMs = ((endFrame * 1000L) / effSr).toLong()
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
