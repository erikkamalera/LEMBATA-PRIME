package com.example.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class TempoCandidate(
    val bpm: Float,
    val score: Float // normalized 0..1 relative to top peak
)

data class TempoAnalysisResult(
    val uri: String,
    val title: String,
    val bpm: Float,
    val halfBpm: Float,
    val doubleBpm: Float,
    val confidence: Float, // 0f..1f signal consistency score (NOT guaranteed accuracy)
    val genreHint: String,
    val durationMs: Long,
    val analyzedStartMs: Long,
    val analyzedDurationMs: Long,
    val firstBeatMs: Long,
    val beatCountEstimate: Int,
    /** Normalized onset/energy envelope (96 bins) for UI waveform/onset chart */
    val onsetEnvelope: FloatArray,
    /** Normalized BPM candidate score curve from 40..240 BPM (101 bins, 2 BPM step) */
    val bpmHistogram: FloatArray,
    /** Approximate relative beat marker positions inside onsetEnvelope (0f..1f) */
    val beatMarkers: FloatArray,
    val energyLevel: String,
    val isStereo: Boolean,
    // Upgraded Stage 5 metadata (defaulted for full backward compatibility)
    val downbeatMarkers: FloatArray = FloatArray(0),
    val timeSignature: String = "4/4",
    val tempoStability: Float = 1f,
    val isVariableTempo: Boolean = false,
    val localTempoTimeline: List<Float> = emptyList(),
    val alternativeCandidates: List<TempoCandidate> = emptyList(),
    val detectionQuality: String = "Sedang",
    val analysisDurationMs: Long = 0L,
    val sampleRate: Int = STUDIO_SAMPLE_RATE,
    val channels: Int = 2
)

/**
 * Multi-stage on-device BPM / tempo detector (40..240 BPM configurable):
 * - 3-band cascaded 2-pole crossover onset flux (kick <160 Hz, snare/mid 160..2400 Hz, perc >2400 Hz)
 * - Energy-floor gated, 98.5th-percentile outlier-safe adaptive normalization
 * - Fractional-lag harmonic comb autocorrelation + 3x/4x/half/double/triplet pulse resolver
 * - 0.05 BPM phase-aligned Gaussian pulse-train refinement + local multi-window stability check
 * - Beat-accent periodicity estimate for 4/4 vs 3/4 time signature + downbeat markers
 */
object TempoDetectorEngine {

    const val DEFAULT_MIN_BPM = 40f
    const val DEFAULT_MAX_BPM = 240f
    private const val FRAME_SIZE = 1024
    private const val HOP_SIZE = 512 // ~11.6 ms @ 44.1 kHz

    suspend fun analyze(
        context: Context,
        uriString: String,
        title: String,
        minBpm: Float = DEFAULT_MIN_BPM,
        maxBpm: Float = DEFAULT_MAX_BPM,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<TempoAnalysisResult> = withContext(Dispatchers.Default) {
        val startedAtMs = System.currentTimeMillis()
        try {
            val safeMinBpm = minBpm.coerceIn(30f, 180f)
            val safeMaxBpm = maxBpm.coerceIn(safeMinBpm + 20f, 300f)

            onProgress(0.05f, "Membaca & mendekode seluruh audio...")
            val decoded = AudioPcmDecoder.decodeTrack(
                context = context,
                uriString = uriString,
                title = title,
                maxSeconds = 300,
                onProgress = { p -> onProgress(0.05f + p * 0.45f, "Mendekode waveform audio...") }
            ).getOrElse { return@withContext Result.failure(it) }

            val elapsedMs = System.currentTimeMillis() - startedAtMs
            val result = analyzeFromPcm(
                pcm = decoded.pcm,
                totalFrames = decoded.totalFrames,
                sampleRate = decoded.sampleRate,
                isStereo = decoded.isStereoSource,
                durationMs = decoded.durationMs,
                uriString = uriString,
                title = title,
                minBpm = safeMinBpm,
                maxBpm = safeMaxBpm,
                externalElapsedMs = elapsedMs,
                onProgress = { p, msg -> onProgress(0.52f + p * 0.48f, msg) }
            )
            result
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    /**
     * Pure JVM BPM / tempo analyzer entry point (also directly unit-testable with synthetic PCM).
     * Uses 3-band 2-pole crossover onset extraction (kick/snare/hi-hat), percentile-safe adaptive
     * normalization, fractional-lag harmonic comb autocorrelation, explicit octave/triplet pulse
     * verification, and 0.05 BPM phase-matched comb refinement.
     */
    fun analyzeFromPcm(
        pcm: ShortArray,
        totalFrames: Int,
        sampleRate: Int,
        isStereo: Boolean = true,
        durationMs: Long = (totalFrames * 1000L) / sampleRate.coerceAtLeast(1),
        uriString: String = "",
        title: String = "Track",
        minBpm: Float = DEFAULT_MIN_BPM,
        maxBpm: Float = DEFAULT_MAX_BPM,
        externalElapsedMs: Long = 0L,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<TempoAnalysisResult> {
        val startedAtMs = System.currentTimeMillis()
        val safeMinBpm = minBpm.coerceIn(30f, 180f)
        val safeMaxBpm = maxBpm.coerceIn(safeMinBpm + 20f, 300f)
        val sr = sampleRate.coerceAtLeast(8000)
        val safeFrames = min(totalFrames, pcm.size / 2)
        if (safeFrames < sr * 4) {
            return Result.failure(IllegalStateException("Durasi audio terlalu pendek (minimal 4 detik untuk deteksi BPM)."))
        }

        onProgress(0.05f, "Mengekstrak onset 3-band (kick, snare, perkusi)...")
        val hopRate = sr.toFloat() / HOP_SIZE.toFloat()
        val fullNumHops = ((safeFrames - FRAME_SIZE) / HOP_SIZE).coerceAtLeast(1)
        val hann = FloatArray(FRAME_SIZE) { i -> (0.5f * (1f - cos(2.0 * PI * i / (FRAME_SIZE - 1)))).toFloat() }

        // Cascaded 2-pole LPF crossover coefficients (12 dB/oct) for kick (<160 Hz) & mid (<2400 Hz)
        val alphaKick = (2.0 * PI * 160.0 / sr).coerceIn(0.002, 0.45).toFloat()
        val alphaMid = (2.0 * PI * 2400.0 / sr).coerceIn(0.02, 0.85).toFloat()

        var lpK1 = 0f; var lpK2 = 0f
        var lpM1 = 0f; var lpM2 = 0f
        var prevKick = 0f; var prevMid = 0f; var prevHigh = 0f; var prevPeak = 0f
        var rmsSum = 0.0

        val rawOnset = FloatArray(fullNumHops)
        val rawKickOnset = FloatArray(fullNumHops)
        val hopEnergy = FloatArray(fullNumHops)

        for (h in 0 until fullNumHops) {
            val baseFrame = h * HOP_SIZE
            var eKick = 0.0
            var eMid = 0.0
            var eHigh = 0.0
            var peak = 0f
            for (i in 0 until FRAME_SIZE) {
                val idx = (baseFrame + i) * 2
                val mono = (pcm[idx] + pcm[idx + 1]) * (0.5f / 32768f)
                val w = hann[i]
                lpK1 += alphaKick * (mono - lpK1)
                lpK2 += alphaKick * (lpK1 - lpK2)
                lpM1 += alphaMid * (mono - lpM1)
                lpM2 += alphaMid * (lpM1 - lpM2)

                val kickSig = lpK2 * w
                val midSig = (lpM2 - lpK2) * w
                val highSig = (mono - lpM2) * w
                eKick += kickSig * kickSig
                eMid += midSig * midSig
                eHigh += highSig * highSig
                val ab = abs(mono)
                if (ab > peak) peak = ab
            }
            val kickMag = ln(1.0 + 48.0 * sqrt(eKick / FRAME_SIZE)).toFloat()
            val midMag = ln(1.0 + 36.0 * sqrt(eMid / FRAME_SIZE)).toFloat()
            val highMag = ln(1.0 + 30.0 * sqrt(eHigh / FRAME_SIZE)).toFloat()
            val avgE = (eKick + eMid + eHigh) / FRAME_SIZE
            hopEnergy[h] = sqrt(avgE).toFloat()
            rmsSum += avgE

            val dKick = (kickMag - prevKick).coerceAtLeast(0f)
            val dMid = (midMag - prevMid).coerceAtLeast(0f)
            val dHigh = (highMag - prevHigh).coerceAtLeast(0f)
            val dPeak = (peak - prevPeak).coerceAtLeast(0f)
            rawOnset[h] = dKick * 0.48f + dMid * 0.34f + dHigh * 0.13f + dPeak * 0.05f
            rawKickOnset[h] = dKick * 0.72f + dMid * 0.28f
            prevKick = kickMag
            prevMid = midMag
            prevHigh = highMag
            prevPeak = peak
            if (h % 4096 == 0) {
                onProgress(0.05f + 0.30f * (h.toFloat() / fullNumHops), "Menganalisis transien & spectral flux...")
            }
        }

        val energyFloor = computeEnergyFloor(hopEnergy)
        val normOnset = adaptiveNormalizeRobust(rawOnset, hopEnergy, energyFloor, halfWin = (hopRate * 0.45f).toInt().coerceAtLeast(8))
        val normKick = adaptiveNormalizeRobust(rawKickOnset, hopEnergy, energyFloor, halfWin = (hopRate * 0.45f).toInt().coerceAtLeast(8))

        // 1. Multi-segment local tempo timeline (up to 8 segments covering the full track)
        onProgress(0.42f, "Mendeteksi perubahan tempo lokal...")
        val segCount = when {
            fullNumHops < (hopRate * 28f).toInt() -> 1
            fullNumHops < (hopRate * 75f).toInt() -> 3
            fullNumHops < (hopRate * 160f).toInt() -> 5
            else -> 8
        }
        val segLen = fullNumHops / segCount
        val localBpms = ArrayList<Float>(segCount)
        for (s in 0 until segCount) {
            val startH = s * segLen
            val endH = if (s == segCount - 1) fullNumHops else (s + 1) * segLen
            if (endH - startH > (hopRate * 6f).toInt()) {
                val slice = normOnset.copyOfRange(startH, endH)
                val kSlice = normKick.copyOfRange(startH, endH)
                val localEst = estimateTempoOnOnset(slice, kSlice, hopRate, safeMinBpm, safeMaxBpm)
                localBpms.add(round2(localEst.bpm))
            }
        }

        // 2. Global tempo estimation on full normalized onset (up to 150s energetic window)
        onProgress(0.65f, "Menghitung korelasi comb-filter & tempogram...")
        val maxGlobalHops = min(fullNumHops, (hopRate * 150f).toInt())
        val globalStartHop = if (fullNumHops > maxGlobalHops + (hopRate * 8f).toInt()) {
            findEnergeticHopStart(hopEnergy, maxGlobalHops)
        } else 0
        val globalEndHop = min(fullNumHops, globalStartHop + maxGlobalHops)
        val globalSlice = normOnset.copyOfRange(globalStartHop, globalEndHop)
        val globalKickSlice = normKick.copyOfRange(globalStartHop, globalEndHop)
        val globalEst = estimateTempoOnOnset(globalSlice, globalKickSlice, hopRate, safeMinBpm, safeMaxBpm)

        // Fuse median octave-folded local BPM lightly if multiple segments strongly agree
        val validLocals = localBpms.filter { it in safeMinBpm..safeMaxBpm }
        val finalBpmRaw = if (validLocals.size >= 3) {
            val folded = validLocals.map { b -> foldToTargetOctave(b, globalEst.bpm) }.sorted()
            val medianLocal = folded[folded.size / 2]
            if (abs(medianLocal - globalEst.bpm) < 3.5f) {
                refineTempoFineGrid(globalSlice, globalKickSlice, hopRate, (globalEst.bpm * 0.72f + medianLocal * 0.28f), safeMinBpm, safeMaxBpm)
            } else {
                globalEst.bpm
            }
        } else {
            globalEst.bpm
        }
        val finalBpm = round2(finalBpmRaw.coerceIn(safeMinBpm, safeMaxBpm))

        // 3. Tempo stability & variable tempo check
        val stability = if (validLocals.size >= 2) {
            val folded = validLocals.map { foldToTargetOctave(it, finalBpm) }
            val meanDev = folded.map { abs(it - finalBpm) }.average().toFloat()
            (1f - meanDev / 10f).coerceIn(0.15f, 1f)
        } else 0.90f
        val isVariableTempo = stability < 0.78f && validLocals.size >= 2

        // 4. Fine phase alignment with Gaussian-tolerant beat window (±1.5 hops)
        onProgress(0.84f, "Menyelaraskan beat grid & tanda birama...")
        val periodHops = hopRate * 60f / finalBpm
        val bestPhase = findBestBeatPhase(globalSlice, globalKickSlice, periodHops)

        // Collect beat onset strengths to estimate 4/4 vs 3/4 time signature & downbeat phase
        val beatStrengths = ArrayList<Float>(128)
        var bPos = bestPhase
        while (bPos.roundToInt() < globalSlice.size && beatStrengths.size < 128) {
            val idx = bPos.roundToInt().coerceIn(0, globalSlice.lastIndex)
            beatStrengths.add(globalSlice[idx] * 0.65f + globalKickSlice[idx] * 0.35f)
            bPos += periodHops
        }
        val (timeSig, downbeatPhase) = estimateTimeSignatureAndPhase(beatStrengths)

        val firstBeatOffsetInWinMs = bestPhase.toDouble() * 1000.0 / hopRate.toDouble()
        val analyzedStartMs = (globalStartHop * HOP_SIZE * 1000L) / sr
        val firstBeatGlobalMs = analyzedStartMs.toDouble() + firstBeatOffsetInWinMs
        val beatPeriodMs = 60_000f / finalBpm
        val periodD = 60_000.0 / finalBpm.toDouble()
        val firstBeatMod = ((firstBeatGlobalMs % periodD) + periodD) % periodD
        val firstBeatMs = firstBeatMod.toLong().coerceIn(0L, periodD.toLong().coerceAtLeast(1L))

        // Build 96-bin onset waveform preview from a 12-second energetic window
        val previewHops = min(globalSlice.size, (hopRate * 12f).toInt())
        val onsetEnv = FloatArray(96)
        var envMax = 0.01f
        for (b in 0 until 96) {
            val s = (b * previewHops) / 96
            val e = max(s + 1, ((b + 1) * previewHops) / 96)
            var mx = 0f
            for (i in s until min(e, previewHops)) if (globalSlice[i] > mx) mx = globalSlice[i]
            onsetEnv[b] = mx
            if (mx > envMax) envMax = mx
        }
        for (b in 0 until 96) onsetEnv[b] = (onsetEnv[b] / envMax).coerceIn(0.04f, 1f)

        val beatMarkers = mutableListOf<Float>()
        val downbeatMarkers = mutableListOf<Float>()
        val beatsPerBar = if (timeSig == "3/4") 3 else 4
        var bp = bestPhase
        var beatCounter = 0
        while (bp < previewHops) {
            val normPos = (bp / previewHops).coerceIn(0f, 1f)
            beatMarkers.add(normPos)
            if ((beatCounter % beatsPerBar) == downbeatPhase % beatsPerBar) {
                downbeatMarkers.add(normPos)
            }
            bp += periodHops
            beatCounter++
        }

        // Combined confidence strictly from signal prominence + runner-up margin + stability
        val confidence = (globalEst.confidence * 0.72f + stability * 0.28f).coerceIn(0.15f, 0.99f)
        val quality = when {
            confidence >= 0.72f -> "Tinggi"
            confidence >= 0.48f -> "Sedang"
            else -> "Rendah (cek manual / Tap)"
        }

        val avgRms = sqrt(rmsSum / max(1, fullNumHops)).toFloat()
        val energyLabel = when {
            avgRms > 0.22f -> "Sangat Tinggi"
            avgRms > 0.13f -> "Tinggi"
            avgRms > 0.07f -> "Sedang"
            else -> "Lembut"
        }

        val elapsedMs = (externalElapsedMs + (System.currentTimeMillis() - startedAtMs)).coerceAtLeast(1L)
        onProgress(1f, "Analisis selesai (${elapsedMs} ms)!")
        return Result.success(
            TempoAnalysisResult(
                uri = uriString,
                title = title,
                bpm = finalBpm,
                halfBpm = round2(finalBpm * 0.5f),
                doubleBpm = round2(finalBpm * 2f),
                confidence = confidence,
                genreHint = classifyTempo(finalBpm),
                durationMs = durationMs,
                analyzedStartMs = analyzedStartMs,
                analyzedDurationMs = (fullNumHops * HOP_SIZE * 1000L) / sr,
                firstBeatMs = firstBeatMs,
                beatCountEstimate = (durationMs / beatPeriodMs).roundToInt().coerceAtLeast(1),
                onsetEnvelope = onsetEnv,
                bpmHistogram = globalEst.histogram,
                beatMarkers = beatMarkers.toFloatArray(),
                energyLevel = energyLabel,
                isStereo = isStereo,
                downbeatMarkers = downbeatMarkers.toFloatArray(),
                timeSignature = timeSig,
                tempoStability = stability,
                isVariableTempo = isVariableTempo,
                localTempoTimeline = validLocals,
                alternativeCandidates = globalEst.alternatives,
                detectionQuality = quality,
                analysisDurationMs = elapsedMs,
                sampleRate = sr,
                channels = if (isStereo) 2 else 1
            )
        )
    }

    private data class OnsetTempoEstimate(
        val bpm: Float,
        val confidence: Float,
        val histogram: FloatArray,
        val alternatives: List<TempoCandidate>
    )

    private fun sampleLinear(arr: FloatArray, pos: Float): Float {
        if (pos < 0f || pos >= arr.size - 1) return 0f
        val idx = pos.toInt()
        val frac = pos - idx
        return arr[idx] + (arr[idx + 1] - arr[idx]) * frac
    }

    private fun foldToTargetOctave(bpm: Float, target: Float): Float {
        var v = bpm
        while (v < target * 0.72f) v *= 2f
        while (v > target * 1.42f) v *= 0.5f
        return v
    }

    private fun tempoPriorWeight(bpm: Float): Float {
        // Ellis-style log-Gaussian perceptual tempo prior centered at 116 BPM
        val octDist = ln((bpm.coerceAtLeast(20f) / 116f).toDouble()) / ln(2.0)
        return exp(-(octDist * octDist) / (2.0 * 0.68 * 0.68)).toFloat()
    }

    private fun estimateTempoOnOnset(
        normOnset: FloatArray,
        kickOnset: FloatArray,
        hopRate: Float,
        minBpm: Float,
        maxBpm: Float
    ): OnsetTempoEstimate {
        val numHops = normOnset.size
        val minLag = max(10, (hopRate * 60f / maxBpm).toInt())
        val maxLag = min(numHops / 2 - 2, (hopRate * 60f / minBpm).toInt() + 1).coerceAtLeast(minLag + 4)
        val acfMax = min(numHops - 1, maxLag * 4 + 4)
        val acf = FloatArray(acfMax + 4)

        val meanOnset = normOnset.average().toFloat()
        val meanKick = kickOnset.average().toFloat()
        for (lag in max(6, minLag / 2)..acfMax) {
            var sum = 0.0
            val limit = numHops - lag
            if (limit <= 0) continue
            var n = 0
            while (n < limit) {
                val a = (normOnset[n] - meanOnset * 0.45f) * 0.62f + (kickOnset[n] - meanKick * 0.45f) * 0.38f
                val b = (normOnset[n + lag] - meanOnset * 0.45f) * 0.62f + (kickOnset[n + lag] - meanKick * 0.45f) * 0.38f
                sum += a.toDouble() * b.toDouble()
                n++
            }
            acf[lag] = (sum / limit).toFloat().coerceAtLeast(0f)
        }

        val scores = FloatArray(maxLag + 3)
        var bestLag = minLag
        var bestScore = 0f

        for (lag in minLag..maxLag) {
            val lf = lag.toFloat()
            val bpm = hopRate * 60f / lf
            // Fractional-lag interpolated harmonic comb (eliminates rounding smear at high BPMs!)
            val c1 = sampleLinear(acf, lf)
            val c2 = sampleLinear(acf, lf * 2f)
            val c3 = sampleLinear(acf, lf * 3f)
            val c4 = sampleLinear(acf, lf * 4f)
            val c15 = sampleLinear(acf, lf * 1.5f)
            val c05 = sampleLinear(acf, lf * 0.5f)

            val comb = c1 * 0.44f + c2 * 0.28f + c3 * 0.14f + c4 * 0.08f + c05 * 0.06f - c15 * 0.10f
            val prior = tempoPriorWeight(bpm)
            val s = (comb * (0.70f + 0.30f * prior)).coerceAtLeast(0f)
            scores[lag] = s
            if (s > bestScore) {
                bestScore = s
                bestLag = lag
            }
        }

        // Parabolic sub-lag refinement
        val yL = scores[(bestLag - 1).coerceAtLeast(minLag)]
        val yC = scores[bestLag]
        val yR = scores[(bestLag + 1).coerceAtMost(maxLag)]
        val denom = (yL - 2f * yC + yR)
        val delta = if (abs(denom) > 1e-6f) (0.5f * (yL - yR) / denom).coerceIn(-0.5f, 0.5f) else 0f
        val refinedLag = (bestLag + delta).coerceAtLeast(minLag.toFloat())
        val coarseBpm = (hopRate * 60f / refinedLag).coerceIn(minBpm, maxBpm)

        // Explicit half / double / triplet / 3x / 4x octave resolver via phase-aligned on-beat vs off-beat contrast
        val octaveResolvedBpm = resolveOctaveAmbiguity(normOnset, kickOnset, hopRate, coarseBpm, minBpm, maxBpm)

        // Fine 0.05 BPM phase-aligned pulse-train comb refinement around resolved BPM
        val refinedBpm = refineTempoFineGrid(normOnset, kickOnset, hopRate, octaveResolvedBpm, minBpm, maxBpm)

        // Build top 3 distinct alternative candidates (tempo-proportional spacing >= 3.5 BPM)
        val localPeaks = ArrayList<TempoCandidate>()
        for (lag in (minLag + 1) until maxLag) {
            if (scores[lag] >= scores[lag - 1] && scores[lag] >= scores[lag + 1] && scores[lag] > 0f) {
                val candBpm = round2((hopRate * 60f / lag).coerceIn(minBpm, maxBpm))
                val rel = if (bestScore > 1e-5f) (scores[lag] / bestScore).coerceIn(0f, 1f) else 0f
                localPeaks.add(TempoCandidate(candBpm, rel))
            }
        }
        var secondScore = 0f
        for (p in localPeaks) {
            if (abs(p.bpm - refinedBpm) >= 3.5f) {
                val sc = p.score * bestScore
                if (sc > secondScore) secondScore = sc
            }
        }
        val alternatives = localPeaks
            .sortedByDescending { it.score }
            .filter { abs(it.bpm - refinedBpm) >= 3.5f }
            .fold(mutableListOf<TempoCandidate>()) { acc, c ->
                if (acc.size < 3 && acc.none { abs(it.bpm - c.bpm) < 3.5f }) acc.add(c)
                acc
            }

        // Build BPM histogram curve covering 40..240 BPM (101 bins, 2 BPM step)
        val hist = FloatArray(101)
        var hMax = 0.001f
        for (i in 0 until 101) {
            val b = 40f + i * 2f
            val l = (hopRate * 60f / b).roundToInt().coerceIn(minLag, maxLag)
            val v = scores[l]
            hist[i] = v
            if (v > hMax) hMax = v
        }
        for (i in 0 until 101) hist[i] = (hist[i] / hMax).coerceIn(0.03f, 1f)

        val meanScore = scores.slice(minLag..maxLag).average().toFloat().coerceAtLeast(1e-5f)
        val prominence = ((bestScore / meanScore - 1f) / 3.0f).coerceIn(0f, 1f)
        val margin = if (bestScore > 1e-5f) ((bestScore - secondScore) / bestScore).coerceIn(0f, 1f) else 0f
        val conf = (prominence * 0.65f + margin * 0.35f).coerceIn(0.15f, 0.99f)

        return OnsetTempoEstimate(refinedBpm, conf, hist, alternatives)
    }

    private fun resolveOctaveAmbiguity(
        normOnset: FloatArray,
        kickOnset: FloatArray,
        hopRate: Float,
        baseBpm: Float,
        minBpm: Float,
        maxBpm: Float
    ): Float {
        val candidates = listOf(
            baseBpm,
            baseBpm * 0.5f,
            baseBpm * 2f,
            baseBpm * (2f / 3f),
            baseBpm * 1.5f,
            baseBpm * 3f,
            baseBpm / 3f,
            baseBpm * 4f
        )
            .filter { it in minBpm..maxBpm }
            .distinct()
        var bestCand = baseBpm
        var bestWeighted = -1f

        for (cand in candidates) {
            val period = hopRate * 60f / cand
            val phase = findBestBeatPhase(normOnset, kickOnset, period)
            val contrast = pulseOnOffContrast(normOnset, kickOnset, period, phase)
            val prior = tempoPriorWeight(cand)
            val score = contrast * (0.58f + 0.42f * prior)
            if (score > bestWeighted) {
                bestWeighted = score
                bestCand = cand
            }
        }
        return bestCand
    }

    private fun refineTempoFineGrid(
        normOnset: FloatArray,
        kickOnset: FloatArray,
        hopRate: Float,
        centerBpm: Float,
        minBpm: Float,
        maxBpm: Float
    ): Float {
        val startBpm = (centerBpm - 1.2f).coerceAtLeast(minBpm)
        val endBpm = (centerBpm + 1.2f).coerceAtMost(maxBpm)
        var bestBpm = centerBpm.coerceIn(minBpm, maxBpm)
        var bestScore = -1f
        var b = startBpm
        while (b <= endBpm + 1e-4f) {
            val period = hopRate * 60f / b
            val phase = findBestBeatPhase(normOnset, kickOnset, period)
            val score = pulseScoreGaussian(normOnset, kickOnset, period, phase)
            if (score > bestScore) {
                bestScore = score
                bestBpm = b
            }
            b += 0.05f
        }
        return bestBpm
    }

    private fun findBestBeatPhase(normOnset: FloatArray, kickOnset: FloatArray, periodHops: Float): Float {
        val limit = min(normOnset.size, (periodHops * 96f).toInt().coerceAtLeast(normOnset.size.coerceAtMost(1024)))
        val steps = periodHops.roundToInt().coerceAtLeast(1)
        var bestPh = 0f
        var bestScore = -1f
        for (ph in 0 until steps) {
            var sum = 0f
            var count = 0
            var pos = ph.toFloat()
            while (pos < limit - 1 && count < 96) {
                val idx = pos.roundToInt().coerceIn(0, normOnset.lastIndex)
                val v = normOnset[idx] * 0.55f + kickOnset[idx] * 0.45f
                val prev = if (idx > 0) normOnset[idx - 1] * 0.55f + kickOnset[idx - 1] * 0.45f else 0f
                val next = if (idx + 1 < normOnset.size) normOnset[idx + 1] * 0.55f + kickOnset[idx + 1] * 0.45f else 0f
                sum += max(v, max(prev, next) * 0.85f)
                pos += periodHops
                count++
            }
            if (count > 0 && sum / count > bestScore) {
                bestScore = sum / count
                bestPh = ph.toFloat()
            }
        }
        return bestPh
    }

    private fun pulseScoreGaussian(
        normOnset: FloatArray,
        kickOnset: FloatArray,
        periodHops: Float,
        phase: Float
    ): Float {
        val n = normOnset.size
        var sum = 0f
        var count = 0
        var pos = phase
        while (pos < n - 1 && count < 180) {
            val base = pos.roundToInt().coerceIn(0, n - 1)
            val c0 = normOnset[base] * 0.58f + kickOnset[base] * 0.42f
            val cm = if (base > 0) normOnset[base - 1] * 0.58f + kickOnset[base - 1] * 0.42f else 0f
            val cp = if (base + 1 < n) normOnset[base + 1] * 0.58f + kickOnset[base + 1] * 0.42f else 0f
            sum += c0 + 0.45f * (cm + cp)
            pos += periodHops
            count++
        }
        return if (count > 0) sum / count else 0f
    }

    private fun pulseOnOffContrast(
        normOnset: FloatArray,
        kickOnset: FloatArray,
        periodHops: Float,
        phase: Float
    ): Float {
        val n = normOnset.size
        var onSum = 0f
        var offHalfSum = 0f
        var offThirdSum = 0f
        var offTwoThirdSum = 0f
        var count = 0
        var pos = phase
        fun samplePeak(center: Float): Float {
            val idx = center.roundToInt().coerceIn(0, n - 1)
            val c = normOnset[idx] * 0.42f + kickOnset[idx] * 0.58f
            val p = if (idx > 0) (normOnset[idx - 1] * 0.42f + kickOnset[idx - 1] * 0.58f) * 0.85f else 0f
            val nx = if (idx + 1 < n) (normOnset[idx + 1] * 0.42f + kickOnset[idx + 1] * 0.58f) * 0.85f else 0f
            return max(c, max(p, nx))
        }
        while (pos + periodHops * 0.7f < n - 1 && count < 128) {
            onSum += samplePeak(pos)
            offHalfSum += samplePeak(pos + periodHops * 0.5f)
            offThirdSum += samplePeak(pos + periodHops / 3f)
            offTwoThirdSum += samplePeak(pos + periodHops * (2f / 3f))
            pos += periodHops
            count++
        }
        if (count == 0) return 0f
        val onMean = onSum / count
        // Penalize ANY strong hidden regular pulse at 1/2, 1/3, or 2/3 of the candidate period
        val maxSubPulse = max(offHalfSum / count, 0.5f * ((offThirdSum + offTwoThirdSum) / count))
        return (onMean - maxSubPulse * 0.78f).coerceAtLeast(0f)
    }

    private fun estimateTimeSignatureAndPhase(beatStrengths: List<Float>): Pair<String, Int> {
        if (beatStrengths.size < 16) return "4/4" to 0
        val scores3 = FloatArray(3)
        val scores4 = FloatArray(4)
        for (i in beatStrengths.indices) {
            scores3[i % 3] += beatStrengths[i]
            scores4[i % 4] += beatStrengths[i]
        }
        val avg3 = scores3.map { it / (beatStrengths.size / 3f).coerceAtLeast(1f) }
        val avg4 = scores4.map { it / (beatStrengths.size / 4f).coerceAtLeast(1f) }
        val contrast3 = (avg3.maxOrNull() ?: 0f) - (avg3.average().toFloat())
        val contrast4 = (avg4.maxOrNull() ?: 0f) - (avg4.average().toFloat())
        return if (contrast3 > contrast4 * 1.15f) {
            val ph = avg3.indices.maxByOrNull { avg3[it] } ?: 0
            "3/4" to ph
        } else {
            val ph = avg4.indices.maxByOrNull { avg4[it] } ?: 0
            "4/4" to ph
        }
    }

    private fun findEnergeticHopStart(hopEnergy: FloatArray, windowHops: Int): Int {
        val step = 128
        var bestStart = 0
        var bestEnergy = -1.0
        var i = 0
        while (i + windowHops <= hopEnergy.size) {
            var sum = 0.0
            var k = i
            val end = i + windowHops
            while (k < end) {
                sum += hopEnergy[k]
                k += 8
            }
            if (sum > bestEnergy) {
                bestEnergy = sum
                bestStart = i
            }
            i += step
        }
        return bestStart
    }

    private fun computeEnergyFloor(hopEnergy: FloatArray): Float {
        if (hopEnergy.isEmpty()) return 0f
        val sampleStep = max(1, hopEnergy.size / 512)
        val samples = FloatArray((hopEnergy.size + sampleStep - 1) / sampleStep)
        var j = 0
        var i = 0
        while (i < hopEnergy.size && j < samples.size) {
            samples[j++] = hopEnergy[i]
            i += sampleStep
        }
        val trimmed = samples.copyOf(j).sortedArray()
        return if (trimmed.isNotEmpty()) trimmed[trimmed.size / 8] * 0.45f else 0f
    }

    private fun adaptiveNormalizeRobust(
        src: FloatArray,
        hopEnergy: FloatArray,
        energyFloor: Float,
        halfWin: Int
    ): FloatArray {
        val n = src.size
        val out = FloatArray(n)
        for (i in 0 until n) {
            if (hopEnergy[i] < energyFloor) {
                out[i] = 0f
                continue
            }
            val lo = (i - halfWin).coerceAtLeast(0)
            val hi = (i + halfWin).coerceAtMost(n - 1)
            var sum = 0f
            var k = lo
            while (k <= hi) {
                sum += src[k]
                k += 2
            }
            val count = ((hi - lo) / 2) + 1
            val mean = sum / count
            out[i] = (src[i] - mean * 0.94f).coerceAtLeast(0f)
        }
        // 98.5th-percentile normalization prevents one crash/glitch from crushing all real beats
        val step = max(1, n / 1024)
        val sample = ArrayList<Float>((n / step) + 2)
        var s = 0
        while (s < n) {
            if (out[s] > 0f) sample.add(out[s])
            s += step
        }
        val refMax = if (sample.size >= 8) {
            sample.sort()
            sample[((sample.size - 1) * 985) / 1000].coerceAtLeast(1e-4f)
        } else {
            out.maxOrNull()?.coerceAtLeast(1e-4f) ?: 1e-4f
        }
        for (i in 0 until n) {
            val scaled = out[i] / refMax
            out[i] = if (scaled > 1f) (1f + (scaled - 1f) / (1f + (scaled - 1f))).coerceAtMost(1.35f) else scaled
        }
        return out
    }

    private fun round2(v: Float): Float = (v * 100f).roundToInt() / 100f

    fun classifyTempo(bpm: Float): String = when {
        bpm < 65f -> "Ambient / Slow Ballad"
        bpm < 78f -> "Ballad / Slow Jam"
        bpm < 90f -> "R&B / Lo-Fi Chill"
        bpm < 102f -> "Hip-Hop / Boom Bap"
        bpm < 112f -> "Reggaeton / Afro Pop"
        bpm < 122f -> "Pop / Funk Groove"
        bpm < 130f -> "House / Dance Pop"
        bpm < 138f -> "Koplo / Dangdut / Techno"
        bpm < 150f -> "Trap / Trance / EDM"
        bpm < 170f -> "Hardstyle / Dubstep"
        else -> "Drum & Bass / Speedcore"
    }
}

/**
 * Sample-accurate AudioTrack metronome click synthesizer with configurable time signature (4/4, 3/4, 2/4, 6/8).
 */
class StudioMetronome {
    private var job: Job? = null
    @Volatile private var currentBpm: Float = 120f
    @Volatile private var beatsPerBar: Int = 4
    @Volatile private var activeBeatCallback: ((Int) -> Unit)? = null

    fun setBpm(bpm: Float) {
        currentBpm = bpm.coerceIn(40f, 240f)
    }

    fun setBeatsPerBar(beats: Int) {
        beatsPerBar = beats.coerceIn(2, 6)
    }

    fun start(scope: CoroutineScope, bpm: Float, beatsPerBar: Int = 4, onBeat: (Int) -> Unit) {
        stop()
        currentBpm = bpm.coerceIn(40f, 240f)
        this.beatsPerBar = beatsPerBar.coerceIn(2, 6)
        activeBeatCallback = onBeat
        job = scope.launch(Dispatchers.Default) {
            val sr = STUDIO_SAMPLE_RATE
            val minBuf = AudioTrack.getMinBufferSize(
                sr,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sr)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf)
                    .build()
            }.getOrNull()
            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { track?.release() }
                return@launch
            }

            try {
                track.play()
                val chunk = ShortArray(1024)
                var samplePos = 0.0
                var nextBeatSample = 0.0
                var beatIndex = 0
                var clickRemaining = 0
                var clickFreq = 1600.0
                var clickPhase = 0.0
                var clickAge = 0
                var writeError = false

                while (isActive && !writeError) {
                    val beatIntervalSamples = (sr * 60.0 / currentBpm.toDouble()).coerceAtLeast(sr / 8.0)
                    for (i in chunk.indices) {
                        if (samplePos >= nextBeatSample) {
                            val b = beatIndex % this@StudioMetronome.beatsPerBar.coerceIn(2, 6)
                            clickFreq = if (b == 0) 1720.0 else 980.0
                            clickRemaining = (sr * 0.042).toInt()
                            clickAge = 0
                            clickPhase = 0.0
                            nextBeatSample += beatIntervalSamples
                            if (nextBeatSample <= samplePos) nextBeatSample = samplePos + beatIntervalSamples
                            beatIndex++
                            activeBeatCallback?.invoke(b)
                        }
                        if (clickRemaining > 0) {
                            val env = exp(-clickAge.toDouble() / (sr * 0.0085))
                            val sig = sin(clickPhase) * env * 0.78
                            clickPhase += 2.0 * PI * clickFreq / sr
                            chunk[i] = (sig * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                            clickAge++
                            clickRemaining--
                        } else {
                            chunk[i] = 0
                        }
                        samplePos += 1.0
                    }
                    var written = 0
                    while (written < chunk.size && isActive) {
                        val w = track.write(chunk, written, chunk.size - written)
                        if (w <= 0) {
                            writeError = true
                            break
                        }
                        written += w
                    }
                }
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        activeBeatCallback = null
    }
}
