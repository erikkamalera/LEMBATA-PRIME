package com.example.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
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

data class TempoAnalysisResult(
    val uri: String,
    val title: String,
    val bpm: Float,
    val halfBpm: Float,
    val doubleBpm: Float,
    val confidence: Float, // 0f..1f
    val genreHint: String,
    val durationMs: Long,
    val analyzedStartMs: Long,
    val analyzedDurationMs: Long,
    val firstBeatMs: Long,
    val beatCountEstimate: Int,
    /** Normalized onset/energy envelope (64 bins) for UI chart */
    val onsetEnvelope: FloatArray,
    /** Normalized BPM candidate score curve from 60..190 BPM (66 bins, 2 BPM step) */
    val bpmHistogram: FloatArray,
    /** Approximate relative beat marker positions inside onsetEnvelope (0f..1f) */
    val beatMarkers: FloatArray,
    val energyLevel: String,
    val isStereo: Boolean
)

/**
 * High-accuracy on-device BPM / tempo detector using dual-band spectral energy flux,
 * adaptive local mean normalization, harmonic comb autocorrelation, perceptual tempo prior,
 * and parabolic peak interpolation (0.1 BPM precision).
 */
object TempoDetectorEngine {

    private const val MIN_BPM = 58f
    private const val MAX_BPM = 196f
    private const val FRAME_SIZE = 1024
    private const val HOP_SIZE = 512 // ~11.6 ms @ 44.1 kHz

    suspend fun analyze(
        context: Context,
        uriString: String,
        title: String,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<TempoAnalysisResult> = withContext(Dispatchers.Default) {
        try {
            onProgress(0.05f, "Membaca & mendekode audio...")
            val decoded = AudioPcmDecoder.decodeTrack(
                context = context,
                uriString = uriString,
                title = title,
                maxSeconds = 120,
                onProgress = { p -> onProgress(0.05f + p * 0.55f, "Mendekode waveform audio...") }
            ).getOrElse { return@withContext Result.failure(it) }

            val sr = decoded.sampleRate
            val totalFrames = decoded.totalFrames
            if (totalFrames < sr * 4) {
                return@withContext Result.failure(IllegalStateException("Durasi audio terlalu pendek (minimal 4 detik untuk deteksi BPM akurat)."))
            }

            onProgress(0.62f, "Memilih segmen ritme paling kuat...")
            // Pick the highest-energy window up to 75 seconds so ambient intros don't skew BPM
            val windowSec = min(75, totalFrames / sr)
            val windowFrames = windowSec * sr
            val startFrame = if (totalFrames > windowFrames + sr * 4) {
                findEnergeticStartFrame(decoded.pcm, totalFrames, windowFrames, sr)
            } else {
                0
            }

            onProgress(0.70f, "Mengekstrak transien kick, snare & bass...")
            val numHops = ((windowFrames - FRAME_SIZE) / HOP_SIZE).coerceAtLeast(1)
            val hann = FloatArray(FRAME_SIZE) { i -> (0.5f * (1f - cos(2.0 * PI * i / (FRAME_SIZE - 1)))).toFloat() }

            // 1-pole crossover (~185 Hz) separates kick/bass pulse from snare/hat/vocal flux
            val lpfAlpha = (2.0 * PI * 185.0 / sr).coerceIn(0.001, 0.5).toFloat()
            var lpState = 0f
            var prevLowEnergy = 0f
            var prevHighEnergy = 0f
            var prevPeak = 0f

            val rawOnset = FloatArray(numHops)
            val lowOnset = FloatArray(numHops)
            var rmsSum = 0.0

            val monoWin = FloatArray(FRAME_SIZE)
            val lowWin = FloatArray(FRAME_SIZE)

            for (h in 0 until numHops) {
                val baseFrame = startFrame + h * HOP_SIZE
                var eLow = 0.0
                var eHigh = 0.0
                var peak = 0f

                for (i in 0 until FRAME_SIZE) {
                    val idx = (baseFrame + i) * 2
                    val mono = (decoded.pcm[idx] + decoded.pcm[idx + 1]) * (0.5f / 32768f)
                    val w = mono * hann[i]
                    monoWin[i] = w
                    lpState += lpfAlpha * (mono - lpState)
                    val lp = lpState * hann[i]
                    lowWin[i] = lp
                    val hp = w - lp
                    eLow += lp * lp
                    eHigh += hp * hp
                    val ab = abs(mono)
                    if (ab > peak) peak = ab
                }

                // Log compression makes soft percussive attacks stand out clearly next to loud choruses
                val lowMag = ln(1.0 + 38.0 * sqrt(eLow / FRAME_SIZE)).toFloat()
                val highMag = ln(1.0 + 32.0 * sqrt(eHigh / FRAME_SIZE)).toFloat()
                rmsSum += (eLow + eHigh) / FRAME_SIZE

                val dLow = (lowMag - prevLowEnergy).coerceAtLeast(0f)
                val dHigh = (highMag - prevHighEnergy).coerceAtLeast(0f)
                val dPeak = (peak - prevPeak).coerceAtLeast(0f)

                // Weight kick/bass heavily (60%), mid/high transient (32%), sharp crest attack (8%)
                lowOnset[h] = dLow
                rawOnset[h] = dLow * 0.60f + dHigh * 0.32f + dPeak * 0.08f
                prevLowEnergy = lowMag
                prevHighEnergy = highMag
                prevPeak = peak
            }

            onProgress(0.82f, "Menghitung korelasi comb-filter BPM...")
            val hopRate = sr.toFloat() / HOP_SIZE.toFloat() // ~86.13 Hz
            val normOnset = adaptiveNormalize(rawOnset, halfWin = (hopRate * 0.45f).toInt().coerceAtLeast(8))

            // Autocorrelation over tempo lags
            val minLag = max(12, (hopRate * 60f / MAX_BPM).toInt())
            val maxLag = min(numHops / 3, (hopRate * 60f / MIN_BPM).toInt() + 1)
            val acf = FloatArray(maxLag * 3 + 4)

            // Precompute normalized lag correlation
            val acfMaxCheck = min(numHops - 1, maxLag * 3 + 2)
            for (lag in minLag / 2..acfMaxCheck) {
                var sum = 0.0
                val limit = numHops - lag
                var n = 0
                while (n < limit) {
                    sum += normOnset[n].toDouble() * normOnset[n + lag].toDouble()
                    n++
                }
                acf[lag] = (sum / max(1, limit)).toFloat()
            }

            // Evaluate harmonic comb score with perceptual Gaussian prior centered near 118 BPM
            val scores = FloatArray(maxLag + 2)
            var bestLag = minLag
            var bestScore = -1f
            var secondScore = 0f

            for (lag in minLag..maxLag) {
                val bpm = hopRate * 60f / lag
                val c1 = acf[lag]
                val c2 = if (lag * 2 < acf.size) acf[lag * 2] else 0f
                val c3 = if (lag * 3 < acf.size) acf[lag * 3] else 0f
                val ch = if (lag / 2 >= 1) acf[lag / 2] else 0f
                val c15 = if ((lag * 3) / 2 < acf.size) acf[(lag * 3) / 2] else 0f

                // Penalize triplet false lock softly while reinforcing binary pulse hierarchy (1x, 2x, 3x)
                val comb = c1 * 0.50f + c2 * 0.28f + c3 * 0.14f + ch * 0.10f - c15 * 0.05f

                // Subtle perceptual prior around 118 BPM (in log2 octave space)
                val octDist = ln((bpm / 118f).toDouble()) / ln(2.0)
                val prior = exp(-(octDist * octDist) / (2.0 * 0.58 * 0.58)).toFloat()
                val s = (comb * (0.72f + 0.28f * prior)).coerceAtLeast(0f)
                scores[lag] = s

                if (s > bestScore) {
                    secondScore = bestScore
                    bestScore = s
                    bestLag = lag
                } else if (s > secondScore && abs(lag - bestLag) > 3) {
                    secondScore = s
                }
            }

            onProgress(0.92f, "Menyempurnakan presisi beat & fase...")
            // Parabolic peak interpolation for sub-lag 0.1 BPM accuracy
            val yL = scores[(bestLag - 1).coerceAtLeast(minLag)]
            val yC = scores[bestLag]
            val yR = scores[(bestLag + 1).coerceAtMost(maxLag)]
            val denom = (yL - 2f * yC + yR)
            val delta = if (abs(denom) > 1e-6f) (0.5f * (yL - yR) / denom).coerceIn(-0.5f, 0.5f) else 0f
            val refinedLag = (bestLag + delta).coerceAtLeast(minLag.toFloat())
            val rawBpm = (hopRate * 60f / refinedLag).coerceIn(MIN_BPM, MAX_BPM)
            val finalBpm = (rawBpm * 10f).roundToInt() / 10f

            // Find best beat phase alignment inside the onset envelope
            var bestPhase = 0
            var bestPhaseScore = -1f
            val periodHops = hopRate * 60f / finalBpm
            val stepsToCheck = periodHops.toInt().coerceAtLeast(1)
            for (ph in 0 until stepsToCheck) {
                var sum = 0f
                var count = 0
                var pos = ph.toFloat()
                while (pos.toInt() < numHops && count < 64) {
                    sum += normOnset[pos.toInt()]
                    pos += periodHops
                    count++
                }
                if (count > 0 && sum / count > bestPhaseScore) {
                    bestPhaseScore = sum / count
                    bestPhase = ph
                }
            }

            val firstBeatOffsetInWinMs = (bestPhase * 1000f / hopRate).toLong()
            val analyzedStartMs = (startFrame * 1000L) / sr
            val firstBeatGlobalMs = analyzedStartMs + firstBeatOffsetInWinMs
            // Modulo beat phase back to track start
            val beatPeriodMs = 60_000f / finalBpm
            val firstBeatMs = ((firstBeatGlobalMs % beatPeriodMs) + beatPeriodMs).toLong() % beatPeriodMs.toLong().coerceAtLeast(1L)

            // Confidence metric combining peak sharpness over noise floor + second-peak margin
            val meanScore = scores.slice(minLag..maxLag).average().toFloat().coerceAtLeast(1e-5f)
            val prominence = ((bestScore / meanScore - 1f) / 3.2f).coerceIn(0f, 1f)
            val margin = if (bestScore > 1e-5f) ((bestScore - secondScore) / bestScore).coerceIn(0f, 1f) else 0f
            val confidence = (prominence * 0.65f + margin * 0.35f).coerceIn(0.18f, 0.99f)

            // Build 64-bin onset visualization from a crisp 10-second preview slice
            val previewHops = min(numHops, (hopRate * 10f).toInt())
            val onsetEnv = FloatArray(64)
            var envMax = 0.01f
            for (b in 0 until 64) {
                val s = (b * previewHops) / 64
                val e = max(s + 1, ((b + 1) * previewHops) / 64)
                var mx = 0f
                for (i in s until min(e, previewHops)) if (normOnset[i] > mx) mx = normOnset[i]
                onsetEnv[b] = mx
                if (mx > envMax) envMax = mx
            }
            for (b in 0 until 64) onsetEnv[b] = (onsetEnv[b] / envMax).coerceIn(0.04f, 1f)

            // Build normalized beat marker positions across the 10-second preview window
            val markers = mutableListOf<Float>()
            var bp = bestPhase.toFloat()
            while (bp < previewHops) {
                markers.add((bp / previewHops).coerceIn(0f, 1f))
                bp += periodHops
            }

            // Build BPM histogram curve (60..190 BPM in 2 BPM steps = 66 bins)
            val hist = FloatArray(66)
            var hMax = 0.001f
            for (i in 0 until 66) {
                val b = 60f + i * 2f
                val l = (hopRate * 60f / b).roundToInt().coerceIn(minLag, maxLag)
                val v = scores[l]
                hist[i] = v
                if (v > hMax) hMax = v
            }
            for (i in 0 until 66) hist[i] = (hist[i] / hMax).coerceIn(0.03f, 1f)

            val avgRms = sqrt(rmsSum / max(1, numHops)).toFloat()
            val energyLabel = when {
                avgRms > 0.22f -> "Sangat Tinggi"
                avgRms > 0.13f -> "Tinggi"
                avgRms > 0.07f -> "Sedang"
                else -> "Lembut"
            }

            onProgress(1f, "Analisis BPM selesai!")
            Result.success(
                TempoAnalysisResult(
                    uri = uriString,
                    title = title,
                    bpm = finalBpm,
                    halfBpm = ((finalBpm * 0.5f) * 10f).roundToInt() / 10f,
                    doubleBpm = ((finalBpm * 2f) * 10f).roundToInt() / 10f,
                    confidence = confidence,
                    genreHint = classifyTempo(finalBpm),
                    durationMs = decoded.durationMs,
                    analyzedStartMs = analyzedStartMs,
                    analyzedDurationMs = windowSec * 1000L,
                    firstBeatMs = firstBeatMs,
                    beatCountEstimate = (decoded.durationMs / beatPeriodMs).roundToInt().coerceAtLeast(1),
                    onsetEnvelope = onsetEnv,
                    bpmHistogram = hist,
                    beatMarkers = markers.toFloatArray(),
                    energyLevel = energyLabel,
                    isStereo = decoded.isStereoSource
                )
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun findEnergeticStartFrame(pcm: ShortArray, totalFrames: Int, windowFrames: Int, sr: Int): Int {
        val blockFrames = sr * 4
        val numBlocks = totalFrames / blockFrames
        val blocksInWindow = max(1, windowFrames / blockFrames)
        val energies = DoubleArray(numBlocks)

        for (b in 0 until numBlocks) {
            val start = b * blockFrames
            val end = min(totalFrames, start + blockFrames)
            var sum = 0.0
            var i = start
            while (i < end) {
                val s = (pcm[i * 2] + pcm[i * 2 + 1]) * (0.5 / 32768.0)
                sum += s * s
                i += 16
            }
            energies[b] = sum
        }

        var bestStartBlock = 0
        var bestEnergy = -1.0
        for (b in 0..(numBlocks - blocksInWindow).coerceAtLeast(0)) {
            var sum = 0.0
            for (k in 0 until blocksInWindow) sum += energies[b + k]
            if (sum > bestEnergy) {
                bestEnergy = sum
                bestStartBlock = b
            }
        }
        return (bestStartBlock * blockFrames).coerceIn(0, (totalFrames - windowFrames).coerceAtLeast(0))
    }

    private fun adaptiveNormalize(src: FloatArray, halfWin: Int): FloatArray {
        val n = src.size
        val out = FloatArray(n)
        var maxVal = 1e-4f
        for (i in 0 until n) {
            val lo = (i - halfWin).coerceAtLeast(0)
            val hi = (i + halfWin).coerceAtMost(n - 1)
            var sum = 0f
            for (k in lo..hi) sum += src[k]
            val mean = sum / (hi - lo + 1)
            val v = (src[i] - mean * 0.92f).coerceAtLeast(0f)
            out[i] = v
            if (v > maxVal) maxVal = v
        }
        for (i in 0 until n) out[i] /= maxVal
        return out
    }

    fun classifyTempo(bpm: Float): String = when {
        bpm < 72f -> "Ballad / Slow Jam"
        bpm < 86f -> "R&B / Lo-Fi Chill"
        bpm < 98f -> "Hip-Hop / Boom Bap"
        bpm < 110f -> "Reggaeton / Afro Pop"
        bpm < 120f -> "Pop / Funk Groove"
        bpm < 128f -> "House / Dance Pop"
        bpm < 136f -> "Koplo / Dangdut / Techno"
        bpm < 146f -> "Trap / Trance / EDM"
        bpm < 162f -> "Hardstyle / Dubstep"
        else -> "Drum & Bass / Fast Core"
    }
}

/**
 * Sample-accurate AudioTrack metronome click synthesizer to audibly verify detected BPM.
 */
class StudioMetronome {
    private var job: Job? = null
    @Volatile private var currentBpm: Float = 120f
    @Volatile private var activeBeatCallback: ((Int) -> Unit)? = null

    fun setBpm(bpm: Float) {
        currentBpm = bpm.coerceIn(40f, 220f)
    }

    fun start(scope: CoroutineScope, bpm: Float, onBeat: (Int) -> Unit) {
        stop()
        currentBpm = bpm.coerceIn(40f, 220f)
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
                    val beatIntervalSamples = (sr * 60.0 / currentBpm.toDouble()).toLong().coerceAtLeast(sr / 6L)
                    for (i in chunk.indices) {
                        if (samplePos >= nextBeatSample) {
                            val b = beatIndex % 4
                            clickFreq = if (b == 0) 1680.0 else 980.0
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
