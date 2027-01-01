package com.example.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class SeparationMode(val label: String, val desc: String) {
    STUDIO_BALANCED(
        "Seimbang",
        "Vokal jernih alami, musik stereo utuh & bass tetap nendang"
    ),
    VOCAL_FOCUS(
        "Vokal Murni",
        "Isolasi vokal ketat: buang musik stereo, panning, bass, simbal & perkusi"
    ),
    KARAOKE_PRO(
        "Karaoke Pro",
        "Redam vokal tengah maksimal untuk bernyanyi dengan musik stereo"
    )
}

data class DualStemChannelMix(
    val gain: Float = 1f,
    val pan: Float = 0f, // -1f Left .. +1f Right
    val muted: Boolean = false,
    val solo: Boolean = false
)

data class DualStemPcmOutput(
    val vocalPcm: ShortArray,
    val musicPcm: ShortArray,
    val vocalWaveform: FloatArray,
    val musicWaveform: FloatArray,
    val vocalEnergyRatio: Float,
    val musicEnergyRatio: Float
)

data class SeparationResult(
    val sourceTitle: String,
    val sourceUri: String,
    val durationMs: Long,
    val mode: SeparationMode,
    val isStereoSource: Boolean,
    val sampleRate: Int = STUDIO_SAMPLE_RATE,
    val processingTimeMs: Long = 0L,
    val vocalUri: String = "",
    val vocalFileName: String = "",
    val instrumentalUri: String = "",
    val instrumentalFileName: String = "",
    val originalPcm: ShortArray,
    val vocalPcm: ShortArray,
    val instrumentalPcm: ShortArray,
    val totalFrames: Int,
    val vocalWaveform: FloatArray,
    val instrumentalWaveform: FloatArray,
    val vocalEnergyRatio: Float = 0.5f,
    val musicEnergyRatio: Float = 0.5f
) {
    fun pcmFor(stemId: String): ShortArray = when (stemId.lowercase()) {
        "vocals", "vocal", "vokal" -> vocalPcm
        "music", "musik", "instrumental", "inst" -> instrumentalPcm
        else -> originalPcm
    }

    override fun equals(other: Any?): Boolean = other is SeparationResult &&
        sourceUri == other.sourceUri &&
        mode == other.mode &&
        totalFrames == other.totalFrames &&
        processingTimeMs == other.processingTimeMs

    override fun hashCode(): Int =
        ((sourceUri.hashCode() * 31 + mode.hashCode()) * 31 + totalFrames) * 31 + processingTimeMs.hashCode()
}

/**
 * Studio-grade on-device 2-Stem Vocal / Music Separator powered by:
 * - 2048-pt Radix-2 Complex STFT (75% Hann overlap-add, ~21.5 Hz bin resolution @ 44.1 kHz)
 * - Stereo Mid/Side dominance + strict inter-channel phase coherence + L/R panning symmetry masking
 * - Spectral harmonic prominence gate (suppresses broadband noise, snare buzz & distorted guitars)
 * - Running HPSS-style percussive transient suppression (keeps centered snare/kick/hi-hat in Music)
 * - Zero-halo synthesis (no stereo Side bleed back into Vocal) + knee expander threshold
 * - Sub-bass coherent lock (<135-195 Hz stays in Music) + treble cymbal cutoff
 * - Sample-accurate complementary subtraction (Music = Original - VocalRaw * subSubtract)
 * - Post-subtraction vocal de-reverb, deep noise gate cleaner, and optional presence sheen
 * - Rolling ring-buffer overlap-add (tiny RAM footprint even on 3.5-minute stereo songs)
 */
object VocalSeparatorEngine {

    private const val FFT_SIZE = 2048
    private const val HOP_SIZE = 512 // 75% overlap (COLA with periodic Hann window)
    private const val HALF_BINS = FFT_SIZE / 2 + 1

    private val hannWindow = DoubleArray(FFT_SIZE) { i ->
        0.5 * (1.0 - cos(2.0 * PI * i / FFT_SIZE))
    }

    // In-place iterative Cooley-Tukey Radix-2 FFT
    private fun fft(re: DoubleArray, im: DoubleArray, inverse: Boolean) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        val sign = if (inverse) 2.0 * PI else -2.0 * PI
        while (len <= n) {
            val half = len shr 1
            val ang = sign / len
            val wStepRe = cos(ang)
            val wStepIm = sin(ang)
            var i = 0
            while (i < n) {
                var wRe = 1.0
                var wIm = 0.0
                for (k in 0 until half) {
                    val u = i + k
                    val v = u + half
                    val tRe = re[v] * wRe - im[v] * wIm
                    val tIm = re[v] * wIm + im[v] * wRe
                    re[v] = re[u] - tRe
                    im[v] = im[u] - tIm
                    re[u] += tRe
                    im[u] += tIm
                    val nextWRe = wRe * wStepRe - wIm * wStepIm
                    wIm = wRe * wStepIm + wIm * wStepRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
        if (inverse) {
            val invN = 1.0 / n
            for (i in 0 until n) {
                re[i] *= invN
                im[i] *= invN
            }
        }
    }

    /**
     * Pure JVM 2-stem separator directly on interleaved stereo 16-bit PCM.
     * Safe for unit testing and guarantees zero-delay phase-exact complementary subtraction.
     */
    fun separateDualStemPcm(
        src: ShortArray,
        requestedFrames: Int,
        sampleRate: Int,
        isStereoSource: Boolean,
        mode: SeparationMode = SeparationMode.VOCAL_FOCUS,
        isolationStrength: Float = 0.96f,
        percussionSuppress: Float = 0.88f,
        vocalCleaner: Float = 0.58f,
        vocalDeReverb: Float = 0.48f,
        vocalEnhance: Float = 0.12f,
        isCancelled: () -> Boolean = { false },
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): DualStemPcmOutput {
        val totalFrames = min(requestedFrames.coerceAtLeast(0), src.size / 2)
        if (totalFrames == 0) {
            return DualStemPcmOutput(
                vocalPcm = ShortArray(0),
                musicPcm = ShortArray(0),
                vocalWaveform = FloatArray(64) { 0.05f },
                musicWaveform = FloatArray(64) { 0.05f },
                vocalEnergyRatio = 0f,
                musicEnergyRatio = 0f
            )
        }

        val sr = sampleRate.coerceAtLeast(8000).toDouble()
        val strength = isolationStrength.coerceIn(0.35f, 1.0f).toDouble()
        val percAmt = percussionSuppress.coerceIn(0f, 1f).toDouble()
        val cleanerAmt = vocalCleaner.coerceIn(0f, 1f).toDouble()
        val deRev = vocalDeReverb.coerceIn(0f, 1f).toDouble()
        val enhance = vocalEnhance.coerceIn(0f, 1f).toDouble()
        val air = (0.28 + enhance * 0.65).coerceIn(0.2, 1.0)
        val binHz = sr / FFT_SIZE.toDouble()

        val vocalOut = ShortArray(totalFrames * 2)
        val musicOut = ShortArray(totalFrames * 2)

        // Reusable STFT scratch buffers (tiny RAM footprint!)
        val reL = DoubleArray(FFT_SIZE)
        val imL = DoubleArray(FFT_SIZE)
        val reR = DoubleArray(FFT_SIZE)
        val imR = DoubleArray(FFT_SIZE)
        val vocReL = DoubleArray(FFT_SIZE)
        val vocImL = DoubleArray(FFT_SIZE)
        val vocReR = DoubleArray(FFT_SIZE)
        val vocImR = DoubleArray(FFT_SIZE)

        val rawMaskBuf = DoubleArray(HALF_BINS)
        val prevMask = DoubleArray(HALF_BINS)
        val prevMagM = DoubleArray(HALF_BINS)
        val prevMagS = DoubleArray(HALF_BINS)
        val prevMagAvg = DoubleArray(HALF_BINS)
        val runningBase = DoubleArray(HALF_BINS)
        val magLBuf = DoubleArray(HALF_BINS)
        val magRBuf = DoubleArray(HALF_BINS)
        val magAvgBuf = DoubleArray(HALF_BINS)
        val midReBuf = DoubleArray(HALF_BINS)
        val midImBuf = DoubleArray(HALF_BINS)
        val sideReBuf = DoubleArray(HALF_BINS)
        val sideImBuf = DoubleArray(HALF_BINS)

        // Rolling overlap-add ring buffers (just 3 * 2048 doubles = ~48 KB total!)
        val olaVocL = DoubleArray(FFT_SIZE)
        val olaVocR = DoubleArray(FFT_SIZE)
        val olaWin = DoubleArray(FFT_SIZE)

        val isStrictVocal = mode == SeparationMode.VOCAL_FOCUS
        val lowCutHz = when (mode) {
            SeparationMode.STUDIO_BALANCED -> 135.0
            SeparationMode.VOCAL_FOCUS -> 195.0
            SeparationMode.KARAOKE_PRO -> 120.0
        }
        val lowStartHz = when (mode) {
            SeparationMode.STUDIO_BALANCED -> lowCutHz * 0.65
            SeparationMode.VOCAL_FOCUS -> 145.0
            SeparationMode.KARAOKE_PRO -> lowCutHz * 0.65
        }
        val highCutHz = when (mode) {
            SeparationMode.STUDIO_BALANCED -> 5200.0
            SeparationMode.VOCAL_FOCUS -> 4200.0
            SeparationMode.KARAOKE_PRO -> 6000.0
        }
        val highStopHz = when (mode) {
            SeparationMode.STUDIO_BALANCED -> 11000.0
            SeparationMode.VOCAL_FOCUS -> 7800.0
            SeparationMode.KARAOKE_PRO -> 11000.0
        }
        val sideBias = when (mode) {
            SeparationMode.STUDIO_BALANCED -> 1.05
            SeparationMode.VOCAL_FOCUS -> 1.65 + strength * 0.65
            SeparationMode.KARAOKE_PRO -> 0.65
        }
        val maskSharpness = when (mode) {
            SeparationMode.STUDIO_BALANCED -> 1.55 + strength * 0.90
            SeparationMode.VOCAL_FOCUS -> 2.35 + strength * 1.45
            SeparationMode.KARAOKE_PRO -> 1.05 + strength * 0.75
        }
        val subSubtract = when (mode) {
            SeparationMode.STUDIO_BALANCED -> (0.95 + strength * 0.05).coerceIn(0.85, 1.0)
            SeparationMode.VOCAL_FOCUS -> (0.94 + strength * 0.06).coerceIn(0.88, 1.0)
            SeparationMode.KARAOKE_PRO -> 1.00
        }

        // Smooth per-bin vocal formant, sub-bass lock & cymbal/hi-hat cutoff curve
        val bandWeight = DoubleArray(HALF_BINS) { k ->
            val f = k * binHz
            if (isStrictVocal) {
                val airScale = (enhance * 0.16).coerceIn(0.0, 0.16)
                when {
                    f < lowStartHz -> 0.0
                    f < lowCutHz -> {
                        val t = (f - lowStartHz) / (lowCutHz - lowStartHz)
                        val c = 0.5 * (1.0 - cos(PI * t))
                        c * c
                    }
                    f <= highCutHz -> 1.0
                    f < highStopHz -> {
                        val t = (f - highCutHz) / (highStopHz - highCutHz)
                        val falloff = 0.5 * (1.0 + cos(PI * t))
                        falloff * falloff * (0.92 + airScale)
                    }
                    else -> 0.0
                }
            } else {
                when {
                    f < lowStartHz -> 0.0
                    f < lowCutHz -> {
                        val t = (f - lowStartHz) / (lowCutHz - lowStartHz)
                        0.5 * (1.0 - cos(PI * t))
                    }
                    f <= highCutHz -> 1.0
                    f < highStopHz -> {
                        val t = (f - highCutHz) / (highStopHz - highCutHz)
                        val falloff = 0.5 * (1.0 + cos(PI * t))
                        falloff * (0.28 + air * 0.72) + (1.0 - falloff) * (air * 0.22)
                    }
                    else -> air * 0.10
                }
            }
        }

        // Mono fallback curve strictly focused on core vocal fundamental & formants
        val monoBandWeight = DoubleArray(HALF_BINS) { k ->
            val f = k * binHz
            when {
                f < 165.0 -> 0.0
                f < 250.0 -> {
                    val t = (f - 165.0) / 85.0
                    val c = 0.5 * (1.0 - cos(PI * t))
                    c * c
                }
                f <= 3600.0 -> 1.0
                f < 6500.0 -> {
                    val t = (f - 3600.0) / 2900.0
                    val falloff = 0.5 * (1.0 + cos(PI * t))
                    falloff * falloff
                }
                else -> 0.0
            }
        }

        // Percussive rejection weighting (protects centered kicks/snares/claps/hi-hats into Music)
        val percFreqWt = DoubleArray(HALF_BINS) { k ->
            val f = k * binHz
            when {
                f < 140.0 -> 0.0 // already bass-locked in Music
                f < 260.0 -> if (isStrictVocal) 0.85 else 0.55
                f <= 4500.0 -> if (isStrictVocal) 1.0 else 0.85
                else -> 1.0
            }
        }

        val totalHops = max(1, (totalFrames + HOP_SIZE - 1) / HOP_SIZE)
        val reportInterval = max(1, totalHops / 35)
        val colaInv = 1.0 / 1.5

        // Post-subtraction vocal EQ sheen & deep soft gate state
        val lpLoAlpha = (2.0 * PI * 1800.0 / sr).coerceIn(0.05, 0.70)
        val lpHiAlpha = (2.0 * PI * 4800.0 / sr).coerceIn(0.10, 0.90)
        var lpLoL = 0.0; var lpHiL = 0.0
        var lpLoR = 0.0; var lpHiR = 0.0
        val cleanerThr = if (isStrictVocal) {
            0.014 + cleanerAmt * 0.048
        } else {
            0.008 + cleanerAmt * 0.032
        }
        var vEnv = 0.0
        var maxSamplePeak = 0.0001
        var vocalEnergySum = 0.0
        var musicEnergySum = 0.0

        val statusLabel = when {
            !isStereoSource -> "Memisahkan Vokal Murni (Filter Harmonik Mono)..."
            isStrictVocal -> "Mengisolasi Vokal Murni (STFT + Panning + Harmonik)..."
            else -> "Memisahkan Vokal & Musik (STFT 2048-pt)..."
        }

        for (hopIdx in 0..totalHops + 3) {
            if (hopIdx % reportInterval == 0) {
                if (isCancelled()) throw IllegalStateException("Pemisahan dibatalkan.")
                val p = (hopIdx.toFloat() / (totalHops + 3)).coerceIn(0f, 1f)
                onProgress(0.32f + p * 0.58f, statusLabel)
            }

            val frameStart = hopIdx * HOP_SIZE - (FFT_SIZE / 2)
            for (i in 0 until FFT_SIZE) {
                val idx = frameStart + i
                val w = hannWindow[i]
                if (idx in 0 until totalFrames) {
                    reL[i] = (src[idx * 2] / 32768.0) * w
                    reR[i] = (src[idx * 2 + 1] / 32768.0) * w
                } else {
                    reL[i] = 0.0
                    reR[i] = 0.0
                }
                imL[i] = 0.0
                imR[i] = 0.0
            }

            fft(reL, imL, inverse = false)
            fft(reR, imR, inverse = false)

            // Pass 0: cache Mid/Side spectra and magnitudes for exact neighbor harmonic analysis
            for (k in 0 until HALF_BINS) {
                val lr = reL[k]; val li = imL[k]
                val rr = reR[k]; val ri = imR[k]
                midReBuf[k] = 0.5 * (lr + rr); midImBuf[k] = 0.5 * (li + ri)
                sideReBuf[k] = 0.5 * (lr - rr); sideImBuf[k] = 0.5 * (li - ri)
                val magL = sqrt(lr * lr + li * li)
                val magR = sqrt(rr * rr + ri * ri)
                magLBuf[k] = magL
                magRBuf[k] = magR
                magAvgBuf[k] = 0.5 * (magL + magR)
            }

            // Pass 1: compute strict vocal likelihood mask per bin
            for (k in 0 until HALF_BINS) {
                val lr = reL[k]; val li = imL[k]
                val rr = reR[k]; val ri = imR[k]
                val mr = midReBuf[k]; val mi = midImBuf[k]
                val srBin = sideReBuf[k]; val siBin = sideImBuf[k]
                val magL = magLBuf[k]
                val magR = magRBuf[k]
                val magAvg = magAvgBuf[k]

                // Running spectral baseline for HPSS percussive suppression & de-reverb
                val baseMag = if (hopIdx == 0) magAvg else runningBase[k]
                runningBase[k] = 0.88 * baseMag + 0.12 * magAvg
                val flux = (magAvg - prevMagAvg[k]).coerceAtLeast(0.0)
                prevMagAvg[k] = magAvg

                // Spectral harmonic prominence vs bins ±2..±3 (Hann main-lobe is narrow; flat noise/guitar/cymbals are wide)
                val leftRef = max(
                    if (k >= 3) magAvgBuf[k - 3] else 0.0,
                    if (k >= 2) magAvgBuf[k - 2] * 0.65 else 0.0
                )
                val rightRef = max(
                    if (k + 3 < HALF_BINS) magAvgBuf[k + 3] else 0.0,
                    if (k + 2 < HALF_BINS) magAvgBuf[k + 2] * 0.65 else 0.0
                )
                val sideAvg = 0.5 * (leftRef + rightRef) + 1e-9
                val promRatio = (magAvg / sideAvg).coerceIn(0.0, 6.0)

                val baseMask: Double
                if (isStereoSource) {
                    val magM = sqrt(mr * mr + mi * mi)
                    val magS = sqrt(srBin * srBin + siBin * siBin)
                    val smM = 0.78 * magM + 0.22 * prevMagM[k]
                    val smS = 0.78 * magS + 0.22 * prevMagS[k]
                    prevMagM[k] = smM
                    prevMagS[k] = smS

                    val m2 = smM * smM
                    val s2 = smS * smS
                    val phaseCoh = ((lr * rr + li * ri) / (magL * magR + 1e-10)).coerceIn(0.0, 1.0)
                    val msDominance = ((m2 - sideBias * s2) / (m2 + s2 + 1e-10)).coerceIn(0.0, 1.0)
                    val lrSym = min(magL, magR) / (max(magL, magR) + 1e-10)

                    if (isStrictVocal) {
                        // Strict dead-center panning + phase coherence gate (crushes wide & panned instruments!)
                        val cohGate = ((phaseCoh - 0.58) / 0.38).coerceIn(0.0, 1.0)
                        val panGate = ((lrSym - 0.56) / 0.36).coerceIn(0.0, 1.0)
                        // Harmonic purity gate (crushes flat broadband snare buzz, distortion guitars & room hiss)
                        val harmFloor = 1.15 + strength * 0.30
                        val harmGate = ((promRatio - harmFloor) / 0.95).coerceIn(0.0, 1.0)
                        val harmonicBlend = 1.0 - (1.0 - harmGate) * (0.55 + strength * 0.42)
                        val combined = msDominance * (cohGate * cohGate) * (panGate * panGate)
                        baseMask = Math.pow(combined, maskSharpness) * harmonicBlend * bandWeight[k]
                    } else {
                        // Balanced / Karaoke: clean stereo suppression without harming centered vocal reconstruction
                        val cohGate = (0.12 + 0.88 * phaseCoh)
                        val panGate = ((lrSym - 0.30) / 0.60).coerceIn(0.0, 1.0)
                        val combined = msDominance * cohGate * (0.25 + 0.75 * panGate)
                        baseMask = Math.pow(combined, maskSharpness) * bandWeight[k]
                    }
                } else {
                    // Mono source fallback: strict harmonic prominence without permanent bleed floor
                    val harmFloor = if (isStrictVocal) 1.25 + strength * 0.35 else 1.05
                    val harmonicity = ((promRatio - harmFloor) / 0.95).coerceIn(0.0, 1.0)
                    baseMask = (harmonicity * harmonicity) * monoBandWeight[k] * (0.85 + 0.15 * strength)
                }

                // Suppress centered transient drum hits (snare/kick/clap/hi-hat) so they stay cleanly in Music
                val percFactor = if (percAmt > 0.01 && baseMag > 1e-5) {
                    val ratio = flux / (baseMag + 1e-5)
                    val percProb = if (isStrictVocal) {
                        ((ratio - 0.14) / 0.52).coerceIn(0.0, 1.0)
                    } else {
                        ((ratio - 0.22) / 0.80).coerceIn(0.0, 1.0)
                    }
                    val maxCut = if (isStrictVocal) 0.985 else 0.86
                    val minFloor = if (isStrictVocal) 0.015 else 0.12
                    (1.0 - percProb * percFreqWt[k] * percAmt * maxCut).coerceIn(minFloor, 1.0)
                } else 1.0

                // Suppress diffuse reverb tails & faint background instruments on low-energy frames
                val deReverbFactor = if (deRev > 0.01 && magAvg < baseMag * (if (isStrictVocal) 0.82 else 0.72)) {
                    if (isStrictVocal) {
                        (1.0 - deRev * 0.88).coerceIn(0.08, 1.0)
                    } else {
                        (1.0 - deRev * 0.58).coerceIn(0.30, 1.0)
                    }
                } else 1.0

                rawMaskBuf[k] = (baseMask * percFactor * deReverbFactor).coerceIn(0.0, 1.0)
            }

            // Pass 2: narrow spectral smoothing + knee bleed expander + fast temporal tracking + zero-halo synthesis
            for (k in 0 until HALF_BINS) {
                val mPrev = if (k > 0) rawMaskBuf[k - 1] else rawMaskBuf[k]
                val mCur = rawMaskBuf[k]
                val mNext = if (k < HALF_BINS - 1) rawMaskBuf[k + 1] else rawMaskBuf[k]

                val freqSmoothed = if (isStrictVocal) {
                    if (mCur < 0.08) 0.0 else (0.10 * mPrev + 0.80 * mCur + 0.10 * mNext)
                } else {
                    0.18 * mPrev + 0.64 * mCur + 0.18 * mNext
                }

                // Soft knee expander collapses faint residual instrument bleed cleanly to zero in Vokal Murni mode
                val shaped = if (isStrictVocal) {
                    val lo = 0.14 + strength * 0.12
                    val hi = 0.60
                    when {
                        freqSmoothed <= lo -> 0.0
                        freqSmoothed >= hi -> freqSmoothed
                        else -> {
                            val t = (freqSmoothed - lo) / (hi - lo)
                            hi * t * t
                        }
                    }
                } else {
                    freqSmoothed
                }

                val rawTempered = if (isStrictVocal) {
                    if (shaped > prevMask[k]) {
                        0.78 * shaped + 0.22 * prevMask[k]
                    } else {
                        0.74 * shaped + 0.26 * prevMask[k]
                    }
                } else {
                    if (shaped > prevMask[k]) {
                        0.70 * shaped + 0.30 * prevMask[k]
                    } else {
                        0.50 * shaped + 0.50 * prevMask[k]
                    }
                }
                val mask = if (rawTempered < 0.01) 0.0 else rawTempered
                prevMask[k] = mask

                val mr = midReBuf[k]; val mi = midImBuf[k]
                // Zero-halo synthesis: NEVER mix stereo Side (L-R) instruments back into Vocal!
                val vLr = mr * mask
                val vLi = mi * mask

                vocReL[k] = vLr; vocImL[k] = vLi
                vocReR[k] = vLr; vocImR[k] = vLi
                if (k in 1 until FFT_SIZE / 2) {
                    val sym = FFT_SIZE - k
                    vocReL[sym] = vLr; vocImL[sym] = -vLi
                    vocReR[sym] = vLr; vocImR[sym] = -vLi
                }
            }

            fft(vocReL, vocImL, inverse = true)
            fft(vocReR, vocImR, inverse = true)

            for (i in 0 until FFT_SIZE) {
                val w = hannWindow[i]
                olaVocL[i] += vocReL[i] * w
                olaVocR[i] += vocReR[i] * w
                olaWin[i] += w * w
            }

            // Drain finalized HOP_SIZE samples with zero-delay complementary subtraction
            val drainStart = hopIdx * HOP_SIZE - (FFT_SIZE / 2)
            for (i in 0 until HOP_SIZE) {
                val outIdx = drainStart + i
                if (outIdx in 0 until totalFrames) {
                    val norm = if (olaWin[i] > 0.25) 1.0 / olaWin[i] else colaInv
                    val vRawL = olaVocL[i] * norm
                    val vRawR = olaVocR[i] * norm
                    val origL = src[outIdx * 2] / 32768.0
                    val origR = src[outIdx * 2 + 1] / 32768.0

                    // Exact phase-coherent Music stem computed FIRST (zero vocal-FX bleed!)
                    val mL = origL - vRawL * subSubtract
                    val mR = origR - vRawR * subSubtract

                    // Optional subtle vocal presence sheen & deep soft gate cleaner on Vocal stem only
                    var vL = vRawL
                    var vR = vRawR
                    if (enhance > 0.01) {
                        lpLoL += lpLoAlpha * (vL - lpLoL); lpHiL += lpHiAlpha * (vL - lpHiL)
                        lpLoR += lpLoAlpha * (vR - lpLoR); lpHiR += lpHiAlpha * (vR - lpHiR)
                        val bandGain = enhance * (if (isStrictVocal) 0.20 else 0.28)
                        vL += (lpHiL - lpLoL) * bandGain
                        vR += (lpHiR - lpLoR) * bandGain
                    }
                    if (cleanerAmt > 0.02) {
                        val pk = max(abs(vL), abs(vR))
                        val atk = if (isStrictVocal) 0.08 else 0.03
                        val rel = if (isStrictVocal) 0.0022 else 0.0012
                        vEnv += (pk - vEnv) * (if (pk > vEnv) atk else rel)
                        if (vEnv < cleanerThr) {
                            val ratio = (vEnv / cleanerThr).coerceIn(0.0, 1.0)
                            val floor = if (isStrictVocal) {
                                (1.0 - cleanerAmt * 0.992).coerceIn(0.006, 1.0)
                            } else {
                                (1.0 - cleanerAmt * 0.85).coerceIn(0.08, 1.0)
                            }
                            val gate = floor + (1.0 - floor) * ratio * ratio
                            vL *= gate; vR *= gate
                        }
                    }

                    vocalEnergySum += vL * vL + vR * vR
                    musicEnergySum += mL * mL + mR * mR
                    val pkAll = max(max(abs(vL), abs(vR)), max(abs(mL), abs(mR)))
                    if (pkAll > maxSamplePeak) maxSamplePeak = pkAll

                    vocalOut[outIdx * 2] = AudioPcmDecoder.softLimit(vL)
                    vocalOut[outIdx * 2 + 1] = AudioPcmDecoder.softLimit(vR)
                    musicOut[outIdx * 2] = AudioPcmDecoder.softLimit(mL)
                    musicOut[outIdx * 2 + 1] = AudioPcmDecoder.softLimit(mR)
                }
            }

            // Shift ring buffers left by HOP_SIZE
            System.arraycopy(olaVocL, HOP_SIZE, olaVocL, 0, FFT_SIZE - HOP_SIZE)
            System.arraycopy(olaVocR, HOP_SIZE, olaVocR, 0, FFT_SIZE - HOP_SIZE)
            System.arraycopy(olaWin, HOP_SIZE, olaWin, 0, FFT_SIZE - HOP_SIZE)
            for (i in FFT_SIZE - HOP_SIZE until FFT_SIZE) {
                olaVocL[i] = 0.0
                olaVocR[i] = 0.0
                olaWin[i] = 0.0
            }
        }

        // Preserve exact relative balance between Vokal & Musik (only protect against > -0.3 dBFS overshoot)
        if (maxSamplePeak > 0.96) {
            val trim = 0.95 / maxSamplePeak
            for (i in 0 until totalFrames * 2) {
                vocalOut[i] = AudioPcmDecoder.softLimit((vocalOut[i] / 32768.0) * trim)
                musicOut[i] = AudioPcmDecoder.softLimit((musicOut[i] / 32768.0) * trim)
            }
        }

        val totalEnergy = (vocalEnergySum + musicEnergySum).coerceAtLeast(1e-10)
        val vocRatio = (vocalEnergySum / totalEnergy).toFloat().coerceIn(0f, 1f)
        val musRatio = (musicEnergySum / totalEnergy).toFloat().coerceIn(0f, 1f)

        return DualStemPcmOutput(
            vocalPcm = vocalOut,
            musicPcm = musicOut,
            vocalWaveform = AudioPcmDecoder.buildWaveform(vocalOut, totalFrames, 64),
            musicWaveform = AudioPcmDecoder.buildWaveform(musicOut, totalFrames, 64),
            vocalEnergyRatio = vocRatio,
            musicEnergyRatio = musRatio
        )
    }

    /**
     * Decodes audio and separates strictly into 2 stereo stems (Vocal & Music) without polluting
     * MediaStore until the user explicitly exports/saves.
     */
    suspend fun separateToMemory(
        context: Context,
        uriString: String,
        title: String,
        mode: SeparationMode = SeparationMode.VOCAL_FOCUS,
        isolationStrength: Float = 0.96f,
        percussionSuppress: Float = 0.88f,
        vocalCleaner: Float = 0.58f,
        vocalDeReverb: Float = 0.48f,
        vocalEnhance: Float = 0.12f,
        maxSeconds: Int = 210,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<SeparationResult> = withContext(Dispatchers.Default) {
        val startedAt = System.currentTimeMillis()
        try {
            onProgress(0.04f, "Mendekode audio asli...")
            val decoded = AudioPcmDecoder.decodeTrack(
                context = context,
                uriString = uriString,
                title = title,
                maxSeconds = maxSeconds.coerceIn(30, 240),
                onProgress = { p -> onProgress(0.04f + p * 0.28f, "Mendekode waveform stereo...") }
            ).getOrElse { return@withContext Result.failure(it) }

            val ctx = currentCoroutineContext()
            val sep = separateDualStemPcm(
                src = decoded.pcm,
                requestedFrames = decoded.totalFrames,
                sampleRate = decoded.sampleRate,
                isStereoSource = decoded.isStereoSource,
                mode = mode,
                isolationStrength = isolationStrength,
                percussionSuppress = percussionSuppress,
                vocalCleaner = vocalCleaner,
                vocalDeReverb = vocalDeReverb,
                vocalEnhance = vocalEnhance,
                isCancelled = { !ctx.isActive },
                onProgress = onProgress
            )

            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            onProgress(1f, "Vokal & Musik siap diputar (${String.format(java.util.Locale.US, "%.1f", elapsed / 1000.0)}d)!")
            Result.success(
                SeparationResult(
                    sourceTitle = title,
                    sourceUri = uriString,
                    durationMs = decoded.durationMs,
                    mode = mode,
                    isStereoSource = decoded.isStereoSource,
                    sampleRate = decoded.sampleRate,
                    processingTimeMs = elapsed,
                    originalPcm = decoded.pcm,
                    vocalPcm = sep.vocalPcm,
                    instrumentalPcm = sep.musicPcm,
                    totalFrames = decoded.totalFrames,
                    vocalWaveform = sep.vocalWaveform,
                    instrumentalWaveform = sep.musicWaveform,
                    vocalEnergyRatio = sep.vocalEnergyRatio,
                    musicEnergyRatio = sep.musicEnergyRatio
                )
            )
        } catch (oom: OutOfMemoryError) {
            Result.failure(IllegalStateException("Memori perangkat tidak cukup untuk lagu sebesar ini. Coba lagu berdurasi lebih pendek."))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    /**
     * Backwards-compatible wrapper that separates into 2 stems and immediately saves both WAVs.
     */
    suspend fun separate(
        context: Context,
        uriString: String,
        title: String,
        mode: SeparationMode = SeparationMode.VOCAL_FOCUS,
        isolationStrength: Float = 0.96f,
        airPreserve: Float = 0.12f,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<SeparationResult> = withContext(Dispatchers.Default) {
        val mem = separateToMemory(
            context = context,
            uriString = uriString,
            title = title,
            mode = mode,
            isolationStrength = isolationStrength,
            vocalEnhance = airPreserve,
            onProgress = onProgress
        ).getOrElse { return@withContext Result.failure(it) }

        onProgress(0.92f, "Menyimpan file Vokal & Musik...")
        val (vocalUri, vocalName) = exportDualStemWav(context, mem, "vocals", "Vokal")
            .getOrElse { return@withContext Result.failure(it) }
        val (instUri, instName) = exportDualStemWav(context, mem, "music", "Musik")
            .getOrElse { return@withContext Result.failure(it) }

        onProgress(1f, "Pemisahan Vokal & Musik selesai!")
        Result.success(
            mem.copy(
                vocalUri = vocalUri,
                vocalFileName = vocalName,
                instrumentalUri = instUri,
                instrumentalFileName = instName
            )
        )
    }
}

suspend fun exportDualStemWav(
    context: Context,
    result: SeparationResult,
    stemId: String,
    stemLabel: String
): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
    val cleanBase = result.sourceTitle
        .substringBeforeLast('.')
        .replace(Regex("[^a-zA-Z0-9_\\- ]"), "")
        .trim()
        .replace(Regex("\\s+"), "_")
        .ifBlank { "LEMBATA_TRACK" }
        .take(30)
    val stamp = (System.currentTimeMillis() / 1000L) % 10000L
    val tag = if (stemId.lowercase().startsWith("v")) "VOCAL" else "MUSIK"
    AudioPcmDecoder.saveStereoWav(
        context = context,
        pcmInterleaved = result.pcmFor(stemId),
        totalFrames = result.totalFrames,
        fileName = "${cleanBase}_${stamp}_${tag}.wav",
        subFolder = "LEMBATA_STEMS",
        artist = "LEMBATA PRIME ($stemLabel)",
        album = "LEMBATA VOKAL & MUSIK"
    )
}

/**
 * Sample-accurate 2-stem (Vocal & Music) stereo AudioTrack mixer with per-channel Gain, Pan,
 * Solo, Mute, Master Volume, Stereo Width, A-B Loop, and instant A/B Original comparison.
 */
class DualStemAuditionPlayer {
    private var job: Job? = null
    @Volatile private var vocalMix = DualStemChannelMix()
    @Volatile private var musicMix = DualStemChannelMix()
    @Volatile private var masterGain = 1f
    @Volatile private var stereoWidth = 1f
    @Volatile private var auditionMode = "MIX" // "MIX", "ORIG", "vocals", "music"
    @Volatile private var currentFrame = 0
    @Volatile private var isPlayingFlag = false
    @Volatile private var loopEnabled = false
    @Volatile private var loopStartFrac = 0f
    @Volatile private var loopEndFrac = 1f

    val isPlaying: Boolean get() = isPlayingFlag

    fun setLoop(enabled: Boolean, startFrac: Float, endFrac: Float) {
        loopEnabled = enabled
        loopStartFrac = startFrac.coerceIn(0f, 0.98f)
        loopEndFrac = endFrac.coerceIn(loopStartFrac + 0.01f, 1f)
    }

    fun updateMix(
        vocal: DualStemChannelMix,
        music: DualStemChannelMix,
        master: Float = 1f,
        width: Float = 1f,
        mode: String = "MIX"
    ) {
        vocalMix = vocal
        musicMix = music
        masterGain = master.coerceIn(0f, 1.5f)
        stereoWidth = width.coerceIn(0f, 1.5f)
        auditionMode = mode
    }

    fun setMix(vocal: Float, instrumental: Float, original: Boolean) {
        vocalMix = DualStemChannelMix(gain = vocal.coerceIn(0f, 1.4f))
        musicMix = DualStemChannelMix(gain = instrumental.coerceIn(0f, 1.4f))
        auditionMode = if (original) "ORIG" else "MIX"
    }

    fun seekToFraction(fraction: Float, totalFrames: Int) {
        if (totalFrames <= 0) {
            currentFrame = 0
            return
        }
        currentFrame = (fraction.coerceIn(0f, 0.99f) * totalFrames).toInt().coerceIn(0, totalFrames - 1)
    }

    fun start(
        scope: CoroutineScope,
        result: SeparationResult,
        startFrame: Int = currentFrame,
        onProgress: (Float, Boolean) -> Unit
    ) {
        stop()
        if (result.totalFrames <= 0) {
            onProgress(0f, false)
            return
        }
        currentFrame = startFrame.coerceIn(0, (result.totalFrames - 1).coerceAtLeast(0))
        isPlayingFlag = true

        job = scope.launch(Dispatchers.Default) {
            val sr = result.sampleRate.coerceAtLeast(8000)
            val minBuf = AudioTrack.getMinBufferSize(
                sr,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(8192)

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
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf)
                    .build()
            }.getOrNull()
            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { track?.release() }
                isPlayingFlag = false
                onProgress(currentFrame.toFloat() / max(1, result.totalFrames), false)
                return@launch
            }

            try {
                track.play()
                val framesPerChunk = 1024
                val outBuf = ShortArray(framesPerChunk * 2)
                var reportCounter = 0
                var writeError = false

                fun panL(p: Float): Double = cos(((p.coerceIn(-1f, 1f) + 1f) * 0.25f * PI.toFloat()).toDouble()) * 1.4142
                fun panR(p: Float): Double = sin(((p.coerceIn(-1f, 1f) + 1f) * 0.25f * PI.toFloat()).toDouble()) * 1.4142

                while (isActive && !writeError && currentFrame < result.totalFrames) {
                    val count = min(framesPerChunk, result.totalFrames - currentFrame)
                    val mode = auditionMode
                    val master = masterGain.toDouble()
                    val width = stereoWidth.toDouble()
                    val v = vocalMix
                    val m = musicMix
                    val anySolo = v.solo || m.solo
                    val vOn = mode == "MIX" && !v.muted && (!anySolo || v.solo)
                    val mOn = mode == "MIX" && !m.muted && (!anySolo || m.solo)
                    val vPanL = panL(v.pan); val vPanR = panR(v.pan)
                    val mPanL = panL(m.pan); val mPanR = panR(m.pan)
                    val base = currentFrame

                    for (i in 0 until count) {
                        val idx = (base + i) * 2
                        if (mode == "ORIG") {
                            outBuf[i * 2] = result.originalPcm[idx]
                            outBuf[i * 2 + 1] = result.originalPcm[idx + 1]
                        } else if (mode != "MIX") {
                            val pcm = result.pcmFor(mode)
                            outBuf[i * 2] = AudioPcmDecoder.softLimit((pcm[idx] / 32768.0) * master)
                            outBuf[i * 2 + 1] = AudioPcmDecoder.softLimit((pcm[idx + 1] / 32768.0) * master)
                        } else {
                            var sL = 0.0
                            var sR = 0.0
                            if (vOn) {
                                sL += result.vocalPcm[idx] * v.gain * vPanL
                                sR += result.vocalPcm[idx + 1] * v.gain * vPanR
                            }
                            if (mOn) {
                                sL += result.instrumentalPcm[idx] * m.gain * mPanL
                                sR += result.instrumentalPcm[idx + 1] * m.gain * mPanR
                            }
                            val mid = (sL + sR) * 0.5 / 32768.0 * master
                            val side = (sL - sR) * 0.5 / 32768.0 * master * width
                            outBuf[i * 2] = AudioPcmDecoder.softLimit(mid + side)
                            outBuf[i * 2 + 1] = AudioPcmDecoder.softLimit(mid - side)
                        }
                    }

                    var written = 0
                    val totalShorts = count * 2
                    while (written < totalShorts && isActive) {
                        val w = track.write(outBuf, written, totalShorts - written)
                        if (w <= 0) {
                            writeError = true
                            break
                        }
                        written += w
                    }
                    currentFrame += written / 2
                    if (loopEnabled && loopEndFrac > loopStartFrac) {
                        val endFrame = (loopEndFrac * result.totalFrames).toInt().coerceAtMost(result.totalFrames)
                        val startLoop = (loopStartFrac * result.totalFrames).toInt().coerceIn(0, (endFrame - 1).coerceAtLeast(0))
                        if (currentFrame >= endFrame) {
                            currentFrame = startLoop
                        }
                    }
                    reportCounter++
                    if (reportCounter >= 3) {
                        reportCounter = 0
                        onProgress(currentFrame.toFloat() / max(1, result.totalFrames), true)
                    }
                }
                if (currentFrame >= result.totalFrames) {
                    currentFrame = 0
                }
            } finally {
                isPlayingFlag = false
                runCatching { track.stop() }
                runCatching { track.release() }
                onProgress(currentFrame.toFloat() / max(1, result.totalFrames), false)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        isPlayingFlag = false
    }
}

data class QuadSeparationResult(
    val sourceTitle: String,
    val sourceUri: String,
    val durationMs: Long,
    val isStereoSource: Boolean,
    val sampleRate: Int,
    val totalFrames: Int,
    val processingTimeMs: Long,
    val originalPcm: ShortArray,
    val vocalsPcm: ShortArray,
    val drumsPcm: ShortArray,
    val bassPcm: ShortArray,
    val otherPcm: ShortArray,
    val vocalsWave: FloatArray,
    val drumsWave: FloatArray,
    val bassWave: FloatArray,
    val otherWave: FloatArray,
    val engineLabel: String = "STFT + HPSS On-Device DSP (Bukan Deep Learning Demucs)"
) {
    fun pcmFor(stemId: String): ShortArray = when (stemId) {
        "vocals" -> vocalsPcm
        "drums" -> drumsPcm
        "bass" -> bassPcm
        "other" -> otherPcm
        else -> originalPcm
    }
}

data class QuadStemChannelMix(
    val gain: Float = 1f,
    val pan: Float = 0f, // -1f Left .. +1f Right
    val muted: Boolean = false,
    val solo: Boolean = false
)

/**
 * Genuine 4-stem on-device DSP separator (Vocals, Drums, Bass, Other) using:
 * - 2048-pt Radix-2 Complex STFT with 75% Hann overlap-add
 * - Sub-bass coherent crossover (<180 Hz) for Bass
 * - Inter-channel phase-coherence Wiener vocal masking (160 Hz..7.8 kHz) for Vocals
 * - Running temporal-baseline percussive flux masking (HPSS-style) for Drums
 * - Complementary stereo residual for Other Instruments (sample-aligned!)
 * Clearly labeled as on-device DSP (NOT a bundled Demucs/ONNX neural model).
 */
suspend fun separate4StemOnDevice(
    context: Context,
    uriString: String,
    title: String,
    isolationStrength: Float = 0.94f,
    vocalCleaner: Float = 0.48f,
    vocalDeReverb: Float = 0.42f,
    vocalEnhance: Float = 0f,
    onProgress: (Float, String) -> Unit = { _, _ -> }
): Result<QuadSeparationResult> = withContext(Dispatchers.Default) {
    val startedAt = System.currentTimeMillis()
    try {
        onProgress(0.04f, "Mendekode audio stereo asli...")
        val decoded = AudioPcmDecoder.decodeTrack(
            context = context,
            uriString = uriString,
            title = title,
            maxSeconds = 180,
            onProgress = { p -> onProgress(0.04f + p * 0.28f, "Mendekode waveform stereo...") }
        ).getOrElse { return@withContext Result.failure(it) }

        separate4StemPcm(
            decoded = decoded,
            isolationStrength = isolationStrength,
            vocalCleaner = vocalCleaner,
            vocalDeReverb = vocalDeReverb,
            vocalEnhance = vocalEnhance,
            startedAtMs = startedAt,
            onProgress = onProgress
        )
    } catch (oom: OutOfMemoryError) {
        Result.failure(IllegalStateException("Memori tidak cukup untuk 4-stem. Gunakan mode 2-Stem atau lagu lebih pendek."))
    } catch (t: Throwable) {
        Result.failure(t)
    }
}

internal suspend fun separate4StemPcm(
    decoded: DecodedAudioTrack,
    isolationStrength: Float = 0.94f,
    vocalCleaner: Float = 0.48f,
    vocalDeReverb: Float = 0.42f,
    vocalEnhance: Float = 0f,
    startedAtMs: Long = System.currentTimeMillis(),
    onProgress: (Float, String) -> Unit = { _, _ -> }
): Result<QuadSeparationResult> = withContext(Dispatchers.Default) {
    val startedAt = startedAtMs
    val title = decoded.title
    val uriString = decoded.uri
    try {
        val sr = decoded.sampleRate.toDouble()
        val totalFrames = decoded.totalFrames
        val src = decoded.pcm
        val fftSize = 2048
        val hopSize = 512
        val halfBins = fftSize / 2 + 1
        val binHz = sr / fftSize.toDouble()
        val strength = isolationStrength.coerceIn(0.35f, 1f).toDouble()
        val hann = DoubleArray(fftSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / fftSize)) }

        val vBufL = DoubleArray(totalFrames)
        val vBufR = DoubleArray(totalFrames)
        val dBufL = DoubleArray(totalFrames)
        val dBufR = DoubleArray(totalFrames)
        val bBufL = DoubleArray(totalFrames)
        val bBufR = DoubleArray(totalFrames)
        val normBuf = DoubleArray(totalFrames)

        val reL = DoubleArray(fftSize)
        val imL = DoubleArray(fftSize)
        val reR = DoubleArray(fftSize)
        val imR = DoubleArray(fftSize)

        val vReL = DoubleArray(fftSize); val vImL = DoubleArray(fftSize)
        val vReR = DoubleArray(fftSize); val vImR = DoubleArray(fftSize)
        val dReL = DoubleArray(fftSize); val dImL = DoubleArray(fftSize)
        val dReR = DoubleArray(fftSize); val dImR = DoubleArray(fftSize)
        val bReL = DoubleArray(fftSize); val bImL = DoubleArray(fftSize)
        val bReR = DoubleArray(fftSize); val bImR = DoubleArray(fftSize)

        // Running temporal spectral averages for HPSS percussive detection & smooth vocal masking
        val prevVocalMask = DoubleArray(halfBins)
        val smoothMag = DoubleArray(halfBins)
        val prevMag = DoubleArray(halfBins)
        val magAvgArr = DoubleArray(halfBins)

        fun localFft(re: DoubleArray, im: DoubleArray, inverse: Boolean) {
            val n = re.size
            var j = 0
            for (i in 1 until n) {
                var bit = n shr 1
                while ((j and bit) != 0) { j = j xor bit; bit = bit shr 1 }
                j = j xor bit
                if (i < j) {
                    val tr = re[i]; re[i] = re[j]; re[j] = tr
                    val ti = im[i]; im[i] = im[j]; im[j] = ti
                }
            }
            var len = 2
            val sign = if (inverse) 2.0 * PI else -2.0 * PI
            while (len <= n) {
                val half = len shr 1
                val ang = sign / len
                val wsRe = cos(ang); val wsIm = sin(ang)
                var i = 0
                while (i < n) {
                    var wRe = 1.0; var wIm = 0.0
                    for (k in 0 until half) {
                        val u = i + k; val v = u + half
                        val tRe = re[v] * wRe - im[v] * wIm
                        val tIm = re[v] * wIm + im[v] * wRe
                        re[v] = re[u] - tRe; im[v] = im[u] - tIm
                        re[u] += tRe; im[u] += tIm
                        val nwRe = wRe * wsRe - wIm * wsIm
                        wIm = wRe * wsIm + wIm * wsRe
                        wRe = nwRe
                    }
                    i += len
                }
                len = len shl 1
            }
            if (inverse) {
                val invN = 1.0 / n
                for (i in 0 until n) { re[i] *= invN; im[i] *= invN }
            }
        }

        val numHops = ((totalFrames - fftSize).coerceAtLeast(0) / hopSize) + 1
        val deRev = vocalDeReverb.coerceIn(0f, 1f).toDouble()
        val enhance = vocalEnhance.coerceIn(0f, 1f).toDouble()

        for (h in 0 until numHops) {
            if (!currentCoroutineContext().isActive) {
                return@withContext Result.failure(IllegalStateException("Proses dibatalkan."))
            }
            val start = h * hopSize
            for (i in 0 until fftSize) {
                val f = start + i
                val win = hann[i]
                if (f < totalFrames) {
                    reL[i] = (src[f * 2] / 32768.0) * win
                    reR[i] = (src[f * 2 + 1] / 32768.0) * win
                } else {
                    reL[i] = 0.0; reR[i] = 0.0
                }
                imL[i] = 0.0; imR[i] = 0.0
            }
            localFft(reL, imL, false)
            localFft(reR, imR, false)

            // Precompute average magnitude per bin for local harmonic prominence analysis (buffer reused across hops)
            for (k in 0 until halfBins) {
                val ml = sqrt(reL[k] * reL[k] + imL[k] * imL[k])
                val mr = sqrt(reR[k] * reR[k] + imR[k] * imR[k])
                magAvgArr[k] = 0.5 * (ml + mr)
            }

            for (k in 0 until halfBins) {
                val hz = k * binHz
                val lR = reL[k]; val lI = imL[k]
                val rR = reR[k]; val rI = imR[k]
                val magL = sqrt(lR * lR + lI * lI)
                val magR = sqrt(rR * rR + rI * rI)
                val magAvg = magAvgArr[k]

                // 1. Bass stem (<180 Hz coherent crossover)
                val bassMask = when {
                    hz < 130.0 -> 0.94
                    hz < 200.0 -> 0.94 * (1.0 - (hz - 130.0) / 70.0)
                    else -> 0.0
                }

                // 2. Percussive transient flux mask (HPSS temporal contrast)
                val baseMag = smoothMag[k]
                smoothMag[k] = if (h == 0) magAvg else (baseMag * 0.86 + magAvg * 0.14)
                val flux = (magAvg - prevMag[k]).coerceAtLeast(0.0)
                prevMag[k] = magAvg
                val ratio = if (baseMag > 1e-6) flux / (baseMag + 1e-5) else 0.0
                val percRaw = ((ratio - 0.18) / 0.85).coerceIn(0.0, 1.0)
                val drumFreqWt = when {
                    hz in 45.0..180.0 -> 0.55
                    hz in 180.0..5000.0 -> 0.90
                    hz in 5000.0..14000.0 -> 0.95
                    else -> 0.25
                }
                val drumMask = (percRaw * drumFreqWt * (1.0 - bassMask * 0.65)).coerceIn(0.0, 0.92)

                // 3. Strict Vocal mask (Mid/Side + phase coherence + L/R symmetry + harmonic prominence)
                val mRe = 0.5 * (lR + rR); val mIm = 0.5 * (lI + rI)
                val sRe = 0.5 * (lR - rR); val sIm = 0.5 * (lI - rI)
                val mPow = mRe * mRe + mIm * mIm
                val sPow = sRe * sRe + sIm * sIm
                val crossRe = lR * rR + lI * rI
                val coherence = if (magL * magR > 1e-10) (crossRe / (magL * magR)).coerceIn(0.0, 1.0) else 0.0
                val centerDom = if (mPow + sPow > 1e-10) ((mPow - 1.45 * sPow) / (mPow + sPow + 1e-10)).coerceIn(0.0, 1.0) else 0.0
                val lrSym = min(magL, magR) / (max(magL, magR) + 1e-10)
                val cohGate = ((coherence - 0.55) / 0.40).coerceIn(0.0, 1.0)
                val panGate = ((lrSym - 0.54) / 0.38).coerceIn(0.0, 1.0)
                val leftRef = max(
                    if (k >= 3) magAvgArr[k - 3] else 0.0,
                    if (k >= 2) magAvgArr[k - 2] * 0.65 else 0.0
                )
                val rightRef = max(
                    if (k + 3 < halfBins) magAvgArr[k + 3] else 0.0,
                    if (k + 2 < halfBins) magAvgArr[k + 2] * 0.65 else 0.0
                )
                val promRatio = (magAvg / (0.5 * (leftRef + rightRef) + 1e-9)).coerceIn(0.0, 6.0)
                val harmFloor = 1.25 + strength * 0.25
                val harmGate = ((promRatio - harmFloor) / 0.95).coerceIn(0.0, 1.0)
                val harmBlend = 1.0 - (1.0 - harmGate) * (0.55 + strength * 0.40)
                val bandWt = when {
                    hz < 165.0 -> 0.0
                    hz < 220.0 -> {
                        val t = (hz - 165.0) / 55.0
                        t * t
                    }
                    hz <= 4100.0 -> 1.0
                    hz <= 7400.0 -> {
                        val t = (hz - 4100.0) / 3300.0
                        (1.0 - t) * (1.0 - t)
                    }
                    else -> 0.0
                }
                val rawVocal = centerDom * (cohGate * cohGate) * (panGate * panGate) * harmBlend * bandWt * strength
                val shapedVocal = if (rawVocal < 0.18) 0.0 else (rawVocal * rawVocal).coerceIn(0.0, 1.0)
                val vMaskSmoothed = prevVocalMask[k] * 0.24 + shapedVocal * 0.76
                prevVocalMask[k] = vMaskSmoothed

                // De-reverb suppresses low-energy diffuse instrument/vocal tails
                val deReverbFactor = if (deRev > 0.01 && magAvg < baseMag * 0.80) {
                    (1.0 - deRev * 0.88).coerceIn(0.08, 1.0)
                } else 1.0

                // Normalize masks strictly so sum <= 1.0 (Other absorbs remainder cleanly with zero phase inversion)
                var vm = (vMaskSmoothed * (1.0 - bassMask) * (1.0 - drumMask * 0.97)).coerceIn(0.0, 1.0)
                val bm = bassMask.coerceIn(0.0, 1.0)
                val dm = drumMask.coerceIn(0.0, (1.0 - bm).coerceAtLeast(0.0))
                if (vm + bm + dm > 1.0) {
                    vm = (1.0 - bm - dm).coerceAtLeast(0.0)
                }

                val vFinal = (vm * deReverbFactor).coerceIn(0.0, 1.0)
                // Zero-side vocal synthesis (pure Mid image)
                vReL[k] = mRe * vFinal; vImL[k] = mIm * vFinal
                vReR[k] = mRe * vFinal; vImR[k] = mIm * vFinal
                dReL[k] = lR * dm; dImL[k] = lI * dm
                dReR[k] = rR * dm; dImR[k] = rI * dm
                bReL[k] = lR * bm; bImL[k] = lI * bm
                bReR[k] = rR * bm; bImR[k] = rI * bm

                if (k in 1 until fftSize / 2) {
                    val mk = fftSize - k
                    vReL[mk] = vReL[k]; vImL[mk] = -vImL[k]
                    vReR[mk] = vReR[k]; vImR[mk] = -vImR[k]
                    dReL[mk] = dReL[k]; dImL[mk] = -dImL[k]
                    dReR[mk] = dReR[k]; dImR[mk] = -dImR[k]
                    bReL[mk] = bReL[k]; bImL[mk] = -bImL[k]
                    bReR[mk] = bReR[k]; bImR[mk] = -bImR[k]
                }
            }

            localFft(vReL, vImL, true); localFft(vReR, vImR, true)
            localFft(dReL, dImL, true); localFft(dReR, dImR, true)
            localFft(bReL, bImL, true); localFft(bReR, bImR, true)

            for (i in 0 until fftSize) {
                val f = start + i
                if (f >= totalFrames) break
                val w = hann[i]
                vBufL[f] += vReL[i] * w; vBufR[f] += vReR[i] * w
                dBufL[f] += dReL[i] * w; dBufR[f] += dReR[i] * w
                bBufL[f] += bReL[i] * w; bBufR[f] += bReR[i] * w
                normBuf[f] += w * w
            }

            if (h % 64 == 0) {
                onProgress(0.32f + 0.62f * (h.toFloat() / numHops.coerceAtLeast(1)), "Memisahkan 4 stem (STFT + HPSS)...")
            }
        }

        val vocalsPcm = ShortArray(totalFrames * 2)
        val drumsPcm = ShortArray(totalFrames * 2)
        val bassPcm = ShortArray(totalFrames * 2)
        val otherPcm = ShortArray(totalFrames * 2)

        val cleanerAmt = vocalCleaner.coerceIn(0f, 1f).toDouble()
        val cleanerThr = 0.010 + cleanerAmt * 0.036
        var vEnv = 0.0
        val lpLoAlpha = (2.0 * PI * 1800.0 / sr).coerceIn(0.05, 0.7)
        val lpHiAlpha = (2.0 * PI * 5200.0 / sr).coerceIn(0.10, 0.9)
        var lpLoL = 0.0; var lpHiL = 0.0
        var lpLoR = 0.0; var lpHiR = 0.0

        for (i in 0 until totalFrames) {
            val invW = 1.0 / normBuf[i].coerceAtLeast(1e-6)
            val oL = src[i * 2] / 32768.0
            val oR = src[i * 2 + 1] / 32768.0
            val vRawL = vBufL[i] * invW; val vRawR = vBufR[i] * invW
            val dL = dBufL[i] * invW; val dR = dBufR[i] * invW
            val bL = bBufL[i] * invW; val bR = bBufR[i] * invW

            // Compute exact complementary residual FIRST (zero phase inversion from vocal DSP!)
            val otL = oL - vRawL - dL - bL
            val otR = oR - vRawR - dR - bR

            var vL = vRawL; var vR = vRawR
            if (enhance > 0.01) {
                lpLoL += lpLoAlpha * (vL - lpLoL); lpHiL += lpHiAlpha * (vL - lpHiL)
                lpLoR += lpLoAlpha * (vR - lpLoR); lpHiR += lpHiAlpha * (vR - lpHiR)
                val bandGain = enhance * 0.36
                vL += (lpHiL - lpLoL) * bandGain
                vR += (lpHiR - lpLoR) * bandGain
            }
            if (cleanerAmt > 0.02) {
                val pk = max(abs(vL), abs(vR))
                vEnv += (pk - vEnv) * (if (pk > vEnv) 0.08 else 0.0022)
                if (vEnv < cleanerThr) {
                    val ratio = (vEnv / cleanerThr).coerceIn(0.0, 1.0)
                    val floor = (1.0 - cleanerAmt * 0.99).coerceIn(0.008, 1.0)
                    val gate = floor + (1.0 - floor) * ratio * ratio
                    vL *= gate; vR *= gate
                }
            }

            vocalsPcm[i * 2] = AudioPcmDecoder.softLimit(vL); vocalsPcm[i * 2 + 1] = AudioPcmDecoder.softLimit(vR)
            drumsPcm[i * 2] = AudioPcmDecoder.softLimit(dL); drumsPcm[i * 2 + 1] = AudioPcmDecoder.softLimit(dR)
            bassPcm[i * 2] = AudioPcmDecoder.softLimit(bL); bassPcm[i * 2 + 1] = AudioPcmDecoder.softLimit(bR)
            otherPcm[i * 2] = AudioPcmDecoder.softLimit(otL); otherPcm[i * 2 + 1] = AudioPcmDecoder.softLimit(otR)
        }

        val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
        onProgress(1f, "4 stem siap diputar (${elapsed / 1000.0}d)!")
        Result.success(
            QuadSeparationResult(
                sourceTitle = title,
                sourceUri = uriString,
                durationMs = decoded.durationMs,
                isStereoSource = decoded.isStereoSource,
                sampleRate = decoded.sampleRate,
                totalFrames = totalFrames,
                processingTimeMs = elapsed,
                originalPcm = src,
                vocalsPcm = vocalsPcm,
                drumsPcm = drumsPcm,
                bassPcm = bassPcm,
                otherPcm = otherPcm,
                vocalsWave = AudioPcmDecoder.buildWaveform(vocalsPcm, totalFrames, 64),
                drumsWave = AudioPcmDecoder.buildWaveform(drumsPcm, totalFrames, 64),
                bassWave = AudioPcmDecoder.buildWaveform(bassPcm, totalFrames, 64),
                otherWave = AudioPcmDecoder.buildWaveform(otherPcm, totalFrames, 64)
            )
        )
    } catch (oom: OutOfMemoryError) {
        Result.failure(IllegalStateException("Memori tidak cukup untuk 4-stem. Gunakan mode 2-Stem atau lagu lebih pendek."))
    } catch (t: Throwable) {
        Result.failure(t)
    }
}

suspend fun exportSingleStemWav(
    context: Context,
    result: QuadSeparationResult,
    stemId: String,
    stemLabel: String
): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
    val cleanBase = result.sourceTitle.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9_-]"), "_").take(22).ifBlank { "STEM" }
    val stamp = System.currentTimeMillis() % 100000
    AudioPcmDecoder.saveStereoWav(
        context = context,
        pcmInterleaved = result.pcmFor(stemId),
        totalFrames = result.totalFrames,
        fileName = "${cleanBase}_${stemLabel.uppercase()}_${stamp}.wav",
        subFolder = "LEMBATA_STEMS",
        artist = "LEMBATA PRIME ($stemLabel)",
        album = "LEMBATA 4-STEM"
    )
}

/**
 * Sample-accurate 4-stem stereo AudioTrack mixer with per-channel Gain, Pan, Solo, Mute,
 * Master Volume, and instant A/B Original comparison.
 */
class QuadStemAuditionPlayer {
    private var job: Job? = null
    @Volatile private var vocalsMix = QuadStemChannelMix()
    @Volatile private var drumsMix = QuadStemChannelMix()
    @Volatile private var bassMix = QuadStemChannelMix()
    @Volatile private var otherMix = QuadStemChannelMix()
    @Volatile private var masterGain = 1f
    @Volatile private var auditionMode = "MIX" // "ORIG", "MIX", "vocals", "drums", "bass", "other"
    @Volatile private var currentFrame = 0
    @Volatile private var isPlayingFlag = false
    @Volatile private var loopEnabled = false
    @Volatile private var loopStartFrac = 0f
    @Volatile private var loopEndFrac = 1f

    val isPlaying: Boolean get() = isPlayingFlag

    fun setLoop(enabled: Boolean, startFrac: Float, endFrac: Float) {
        loopEnabled = enabled
        loopStartFrac = startFrac.coerceIn(0f, 0.98f)
        loopEndFrac = endFrac.coerceIn(loopStartFrac + 0.01f, 1f)
    }

    fun updateMix(
        vocals: QuadStemChannelMix,
        drums: QuadStemChannelMix,
        bass: QuadStemChannelMix,
        other: QuadStemChannelMix,
        master: Float,
        mode: String
    ) {
        vocalsMix = vocals; drumsMix = drums; bassMix = bass; otherMix = other
        masterGain = master.coerceIn(0f, 1.5f)
        auditionMode = mode
    }

    fun seekToFraction(fraction: Float, totalFrames: Int) {
        if (totalFrames <= 0) {
            currentFrame = 0
            return
        }
        currentFrame = (fraction.coerceIn(0f, 0.99f) * totalFrames).toInt().coerceIn(0, totalFrames - 1)
    }

    fun start(
        scope: CoroutineScope,
        result: QuadSeparationResult,
        onProgress: (Float, Boolean) -> Unit
    ) {
        stop()
        if (result.totalFrames <= 0) {
            onProgress(0f, false)
            return
        }
        if (currentFrame >= result.totalFrames || currentFrame < 0) currentFrame = 0
        isPlayingFlag = true
        job = scope.launch(Dispatchers.Default) {
            val sr = result.sampleRate.coerceAtLeast(8000)
            val minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(8192)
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
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf)
                    .build()
            }.getOrNull()
            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { track?.release() }
                isPlayingFlag = false
                onProgress(currentFrame.toFloat() / max(1, result.totalFrames), false)
                return@launch
            }

            try {
                track.play()
                val framesPerChunk = 1024
                val outBuf = ShortArray(framesPerChunk * 2)
                var reportCounter = 0
                var writeError = false

                fun panL(p: Float): Double = cos(((p.coerceIn(-1f, 1f) + 1f) * 0.25f * PI.toFloat()).toDouble()) * 1.4142
                fun panR(p: Float): Double = sin(((p.coerceIn(-1f, 1f) + 1f) * 0.25f * PI.toFloat()).toDouble()) * 1.4142

                while (isActive && !writeError && currentFrame < result.totalFrames) {
                    val count = min(framesPerChunk, result.totalFrames - currentFrame)
                    val mode = auditionMode
                    val master = masterGain.toDouble()
                    val v = vocalsMix; val d = drumsMix; val b = bassMix; val o = otherMix
                    val anySolo = v.solo || d.solo || b.solo || o.solo

                    val vOn = mode == "MIX" && !v.muted && (!anySolo || v.solo)
                    val dOn = mode == "MIX" && !d.muted && (!anySolo || d.solo)
                    val bOn = mode == "MIX" && !b.muted && (!anySolo || b.solo)
                    val oOn = mode == "MIX" && !o.muted && (!anySolo || o.solo)

                    val base = currentFrame
                    for (i in 0 until count) {
                        val idx = (base + i) * 2
                        if (mode == "ORIG") {
                            outBuf[i * 2] = result.originalPcm[idx]
                            outBuf[i * 2 + 1] = result.originalPcm[idx + 1]
                        } else if (mode != "MIX") {
                            val pcm = result.pcmFor(mode)
                            outBuf[i * 2] = AudioPcmDecoder.softLimit((pcm[idx] / 32768.0) * master)
                            outBuf[i * 2 + 1] = AudioPcmDecoder.softLimit((pcm[idx + 1] / 32768.0) * master)
                        } else {
                            var sL = 0.0; var sR = 0.0
                            if (vOn) { sL += result.vocalsPcm[idx] * v.gain * panL(v.pan); sR += result.vocalsPcm[idx + 1] * v.gain * panR(v.pan) }
                            if (dOn) { sL += result.drumsPcm[idx] * d.gain * panL(d.pan); sR += result.drumsPcm[idx + 1] * d.gain * panR(d.pan) }
                            if (bOn) { sL += result.bassPcm[idx] * b.gain * panL(b.pan); sR += result.bassPcm[idx + 1] * b.gain * panR(b.pan) }
                            if (oOn) { sL += result.otherPcm[idx] * o.gain * panL(o.pan); sR += result.otherPcm[idx + 1] * o.gain * panR(o.pan) }
                            outBuf[i * 2] = AudioPcmDecoder.softLimit((sL / 32768.0) * master)
                            outBuf[i * 2 + 1] = AudioPcmDecoder.softLimit((sR / 32768.0) * master)
                        }
                    }

                    var written = 0
                    val totalShorts = count * 2
                    while (written < totalShorts && isActive) {
                        val w = track.write(outBuf, written, totalShorts - written)
                        if (w <= 0) {
                            writeError = true
                            break
                        }
                        written += w
                    }
                    currentFrame += written / 2
                    if (loopEnabled && loopEndFrac > loopStartFrac) {
                        val endFrame = (loopEndFrac * result.totalFrames).toInt().coerceAtMost(result.totalFrames)
                        val startFrame = (loopStartFrac * result.totalFrames).toInt().coerceIn(0, (endFrame - 1).coerceAtLeast(0))
                        if (currentFrame >= endFrame) {
                            currentFrame = startFrame
                        }
                    }
                    reportCounter++
                    if (reportCounter >= 3) {
                        reportCounter = 0
                        onProgress(currentFrame.toFloat() / max(1, result.totalFrames), true)
                    }
                }
                if (currentFrame >= result.totalFrames) {
                    currentFrame = 0
                }
            } finally {
                isPlayingFlag = false
                runCatching { track.stop() }
                runCatching { track.release() }
                onProgress(currentFrame.toFloat() / max(1, result.totalFrames), false)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        isPlayingFlag = false
    }
}
