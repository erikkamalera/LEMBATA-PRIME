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
 * - Dual-band spectral/energy flux (kick/bass <185 Hz + snare/hat >185 Hz + crest attack)
 * - Adaptive local mean normalization + log compression
 * - Harmonic comb autocorrelation with perceptual tempo prior + parabolic 0.01 BPM peak refinement
 * - Full-track multi-window local tempo tracking (detects variable tempo & stability honestly)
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

            val sr = decoded.sampleRate
            val totalFrames = decoded.totalFrames
            if (totalFrames < sr * 4) {
                return@withContext Result.failure(IllegalStateException("Durasi audio terlalu pendek (minimal 4 detik untuk deteksi BPM)."))
            }

            onProgress(0.55f, "Mengekstrak onset seluruh trek...")
            val hopRate = sr.toFloat() / HOP_SIZE.toFloat()
            // Build onset flux for the full decoded track (bounded to 300s)
            val fullNumHops = ((totalFrames - FRAME_SIZE) / HOP_SIZE).coerceAtLeast(1)
            val hann = FloatArray(FRAME_SIZE) { i -> (0.5f * (1f - cos(2.0 * PI * i / (FRAME_SIZE - 1)))).toFloat() }
            val lpfAlpha = (2.0 * PI * 185.0 / sr).coerceIn(0.001, 0.5).toFloat()

            var lpState = 0f
            var prevLow = 0f
            var prevHigh = 0f
            var prevPeak = 0f
            var rmsSum = 0.0
            val rawOnset = FloatArray(fullNumHops)
            val hopEnergy = FloatArray(fullNumHops)

            for (h in 0 until fullNumHops) {
                val baseFrame = h * HOP_SIZE
                var eLow = 0.0
                var eHigh = 0.0
                var peak = 0f
                for (i in 0 until FRAME_SIZE) {
                    val idx = (baseFrame + i) * 2
                    val mono = (decoded.pcm[idx] + decoded.pcm[idx + 1]) * (0.5f / 32768f)
                    val w = mono * hann[i]
                    lpState += lpfAlpha * (mono - lpState)
                    val lp = lpState * hann[i]
                    val hp = w - lp
                    eLow += lp * lp
                    eHigh += hp * hp
                    val ab = abs(mono)
                    if (ab > peak) peak = ab
                }
                val lowMag = ln(1.0 + 38.0 * sqrt(eLow / FRAME_SIZE)).toFloat()
                val highMag = ln(1.0 + 32.0 * sqrt(eHigh / FRAME_SIZE)).toFloat()
                val avgE = ((eLow + eHigh) / FRAME_SIZE)
                hopEnergy[h] = sqrt(avgE).toFloat()
                rmsSum += avgE

                val dLow = (lowMag - prevLow).coerceAtLeast(0f)
                val dHigh = (highMag - prevHigh).coerceAtLeast(0f)
                val dPeak = (peak - prevPeak).coerceAtLeast(0f)
                rawOnset[h] = dLow * 0.58f + dHigh * 0.34f + dPeak * 0.08f
                prevLow = lowMag
                prevHigh = highMag
                prevPeak = peak
                if (h % 4096 == 0) {
                    onProgress(0.55f + 0.17f * (h.toFloat() / fullNumHops), "Menganalisis transien & spectral flux...")
                }
            }

            val normOnset = adaptiveNormalize(rawOnset, halfWin = (hopRate * 0.45f).toInt().coerceAtLeast(8))

            // 1. Multi-segment local tempo timeline (up to 8 segments of ~20–30s covering the full track)
            onProgress(0.75f, "Mendeteksi perubahan tempo lokal...")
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
                val slice = normOnset.copyOfRange(startH, endH)
                if (slice.size > (hopRate * 6f).toInt()) {
                    val localEst = estimateTempoOnOnset(slice, hopRate, safeMinBpm, safeMaxBpm)
                    localBpms.add(round2(localEst.bpm))
                }
            }

            // 2. Global tempo estimation on full normalized onset (capped to 180s centered on energetic region for fast runtime)
            onProgress(0.84f, "Menghitung korelasi comb-filter & tempogram...")
            val maxGlobalHops = min(fullNumHops, (hopRate * 140f).toInt())
            val globalStartHop = if (fullNumHops > maxGlobalHops + (hopRate * 8f).toInt()) {
                findEnergeticHopStart(hopEnergy, maxGlobalHops)
            } else 0
            val globalSlice = normOnset.copyOfRange(globalStartHop, min(fullNumHops, globalStartHop + maxGlobalHops))
            val globalEst = estimateTempoOnOnset(globalSlice, hopRate, safeMinBpm, safeMaxBpm)
            val finalBpm = round2(globalEst.bpm)

            // 3. Tempo stability & variable tempo check
            val validLocals = localBpms.filter { it in safeMinBpm..safeMaxBpm }
            val stability = if (validLocals.size >= 2) {
                // Fold octave equivalents to avoid penalizing 64 vs 128 BPM local segments
                val folded = validLocals.map { b ->
                    var v = b
                    while (v < finalBpm * 0.72f) v *= 2f
                    while (v > finalBpm * 1.42f) v *= 0.5f
                    v
                }
                val meanDev = folded.map { abs(it - finalBpm) }.average().toFloat()
                (1f - meanDev / 12f).coerceIn(0.15f, 1f)
            } else 0.90f
            val isVariableTempo = stability < 0.78f && validLocals.size >= 2

            // 4. Beat phase alignment & dynamic-style beat tracking
            onProgress(0.92f, "Menyelaraskan beat grid & tanda birama...")
            val periodHops = hopRate * 60f / finalBpm
            var bestPhase = 0
            var bestPhaseScore = -1f
            val stepsToCheck = periodHops.toInt().coerceAtLeast(1)
            for (ph in 0 until stepsToCheck) {
                var sum = 0f
                var count = 0
                var pos = ph.toFloat()
                while (pos.toInt() < globalSlice.size && count < 96) {
                    sum += globalSlice[pos.toInt()]
                    pos += periodHops
                    count++
                }
                if (count > 0 && sum / count > bestPhaseScore) {
                    bestPhaseScore = sum / count
                    bestPhase = ph
                }
            }

            // Collect beat onset strengths to estimate 4/4 vs 3/4 time signature & downbeat phase
            val beatStrengths = ArrayList<Float>(128)
            var bPos = bestPhase.toFloat()
            while (bPos.toInt() < globalSlice.size && beatStrengths.size < 128) {
                beatStrengths.add(globalSlice[bPos.toInt()])
                bPos += periodHops
            }
            val (timeSig, downbeatPhase) = estimateTimeSignatureAndPhase(beatStrengths)

            val firstBeatOffsetInWinMs = (bestPhase * 1000f / hopRate).toLong()
            val analyzedStartMs = (globalStartHop * HOP_SIZE * 1000L) / sr
            val firstBeatGlobalMs = analyzedStartMs + firstBeatOffsetInWinMs
            val beatPeriodMs = 60_000f / finalBpm
            val firstBeatMs = ((firstBeatGlobalMs % beatPeriodMs) + beatPeriodMs).toLong() % beatPeriodMs.toLong().coerceAtLeast(1L)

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
            var bp = bestPhase.toFloat()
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

            val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
            onProgress(1f, "Analisis selesai (${elapsedMs} ms)!")
            Result.success(
                TempoAnalysisResult(
                    uri = uriString,
                    title = title,
                    bpm = finalBpm,
                    halfBpm = round2(finalBpm * 0.5f),
                    doubleBpm = round2(finalBpm * 2f),
                    confidence = confidence,
                    genreHint = classifyTempo(finalBpm),
                    durationMs = decoded.durationMs,
                    analyzedStartMs = analyzedStartMs,
                    analyzedDurationMs = (fullNumHops * HOP_SIZE * 1000L) / sr,
                    firstBeatMs = firstBeatMs,
                    beatCountEstimate = (decoded.durationMs / beatPeriodMs).roundToInt().coerceAtLeast(1),
                    onsetEnvelope = onsetEnv,
                    bpmHistogram = globalEst.histogram,
                    beatMarkers = beatMarkers.toFloatArray(),
                    energyLevel = energyLabel,
                    isStereo = decoded.isStereoSource,
                    downbeatMarkers = downbeatMarkers.toFloatArray(),
                    timeSignature = timeSig,
                    tempoStability = stability,
                    isVariableTempo = isVariableTempo,
                    localTempoTimeline = validLocals,
                    alternativeCandidates = globalEst.alternatives,
                    detectionQuality = quality,
                    analysisDurationMs = elapsedMs,
                    sampleRate = sr,
                    channels = if (decoded.isStereoSource) 2 else 1
                )
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private data class OnsetTempoEstimate(
        val bpm: Float,
        val confidence: Float,
        val histogram: FloatArray,
        val alternatives: List<TempoCandidate>
    )

    private fun estimateTempoOnOnset(
        normOnset: FloatArray,
        hopRate: Float,
        minBpm: Float,
        maxBpm: Float
    ): OnsetTempoEstimate {
        val numHops = normOnset.size
        val minLag = max(10, (hopRate * 60f / maxBpm).toInt())
        val maxLag = min(numHops / 2 - 2, (hopRate * 60f / minBpm).toInt() + 1).coerceAtLeast(minLag + 4)
        val acfMax = min(numHops - 1, maxLag * 3 + 2)
        val acf = FloatArray(acfMax + 4)

        for (lag in max(6, minLag / 2)..acfMax) {
            var sum = 0.0
            val limit = numHops - lag
            if (limit <= 0) continue
            var n = 0
            while (n < limit) {
                sum += normOnset[n].toDouble() * normOnset[n + lag].toDouble()
                n++
            }
            acf[lag] = (sum / limit).toFloat()
        }

        val scores = FloatArray(maxLag + 3)
        var bestLag = minLag
        var bestScore = 0f
        var secondScore = 0f

        for (lag in minLag..maxLag) {
            val bpm = hopRate * 60f / lag
            val c1 = acf[lag]
            val c2 = if (lag * 2 < acf.size) acf[lag * 2] else 0f
            val c3 = if (lag * 3 < acf.size) acf[lag * 3] else 0f
            val ch = if (lag / 2 >= 1 && lag / 2 < acf.size) acf[lag / 2] else 0f
            val c15 = if ((lag * 3) / 2 < acf.size) acf[(lag * 3) / 2] else 0f

            val comb = c1 * 0.50f + c2 * 0.28f + c3 * 0.14f + ch * 0.10f - c15 * 0.05f
            val octDist = ln((bpm / 120f).toDouble()) / ln(2.0)
            val prior = exp(-(octDist * octDist) / (2.0 * 0.65 * 0.65)).toFloat()
            val s = (comb * (0.76f + 0.24f * prior)).coerceAtLeast(0f)
            scores[lag] = s
            if (s > bestScore) {
                if (bestScore > 0f && abs(lag - bestLag) > 4) {
                    secondScore = bestScore
                }
                bestScore = s
                bestLag = lag
            } else if (s > secondScore && abs(lag - bestLag) > 4) {
                secondScore = s
            }
        }

        val yL = scores[(bestLag - 1).coerceAtLeast(minLag)]
        val yC = scores[bestLag]
        val yR = scores[(bestLag + 1).coerceAtMost(maxLag)]
        val denom = (yL - 2f * yC + yR)
        val delta = if (abs(denom) > 1e-6f) (0.5f * (yL - yR) / denom).coerceIn(-0.5f, 0.5f) else 0f
        val refinedLag = (bestLag + delta).coerceAtLeast(minLag.toFloat())
        val rawBpm = (hopRate * 60f / refinedLag).coerceIn(minBpm, maxBpm)

        // Extract top 3 distinct alternative candidates
        val localPeaks = ArrayList<TempoCandidate>()
        for (lag in (minLag + 1) until maxLag) {
            if (scores[lag] >= scores[lag - 1] && scores[lag] >= scores[lag + 1] && scores[lag] > 0f) {
                val candBpm = round2((hopRate * 60f / lag).coerceIn(minBpm, maxBpm))
                val rel = if (bestScore > 1e-5f) (scores[lag] / bestScore).coerceIn(0f, 1f) else 0f
                localPeaks.add(TempoCandidate(candBpm, rel))
            }
        }
        val alternatives = localPeaks
            .sortedByDescending { it.score }
            .filter { abs(it.bpm - rawBpm) >= 3.5f }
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
        val prominence = ((bestScore / meanScore - 1f) / 3.2f).coerceIn(0f, 1f)
        val margin = if (bestScore > 1e-5f) ((bestScore - secondScore) / bestScore).coerceIn(0f, 1f) else 0f
        val conf = (prominence * 0.65f + margin * 0.35f).coerceIn(0.15f, 0.99f)

        return OnsetTempoEstimate(rawBpm, conf, hist, alternatives)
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
        return if (contrast3 > contrast4 * 1.18f) {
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

    private fun adaptiveNormalize(src: FloatArray, halfWin: Int): FloatArray {
        val n = src.size
        val out = FloatArray(n)
        var maxVal = 1e-4f
        for (i in 0 until n) {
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
            val v = (src[i] - mean * 0.92f).coerceAtLeast(0f)
            out[i] = v
            if (v > maxVal) maxVal = v
        }
        for (i in 0 until n) out[i] /= maxVal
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

            val track = AudioTrack.Builder()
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

            try {
                track.play()
                val chunk = ShortArray(1024)
                var samplePos = 0L
                var nextBeatSample = 0L
                var beatIndex = 0
                var clickRemaining = 0
                var clickFreq = 1600.0
                var clickPhase = 0.0
                var clickAge = 0

                while (isActive) {
                    val beatIntervalSamples = (sr * 60.0 / currentBpm.toDouble()).toLong().coerceAtLeast(sr / 8L)
                    for (i in chunk.indices) {
                        if (samplePos >= nextBeatSample) {
                            val b = beatIndex % this@StudioMetronome.beatsPerBar.coerceIn(2, 6)
                            clickFreq = if (b == 0) 1720.0 else 980.0
                            clickRemaining = (sr * 0.042).toInt()
                            clickAge = 0
                            clickPhase = 0.0
                            nextBeatSample = samplePos + beatIntervalSamples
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
                        samplePos++
                    }
                    track.write(chunk, 0, chunk.size)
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
