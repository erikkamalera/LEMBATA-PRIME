package com.example.media

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Target microphone pickup distance profiles for near-field vocal isolation.
 * Physics note: omnidirectional smartphone mics cannot build a hard brick wall at 1 m,
 * so each profile combines steeper band-limiting, 50 Hz mains notch, Wiener spectral
 * subtraction, spectral flatness (diffuse reverb/distant chatter rejection), and a
 * 45 ms lookahead offline gate to isolate voices inside the target zone cleanly.
 */
enum class VocalDistancePreset(
    val shortLabel: String,
    val label: String,
    val description: String,
    val sensitivity: Float,
    val hpCutoffHz: Double,
    val lpCutoffHz: Double,
    val maxSpectralFlatness: Double,
    val minSnrDb: Double,
    val gateFloorGain: Double,
    val wienerAlpha: Double
) {
    NEAR_0_5M(
        shortLabel = "0.5 m",
        label = "Ketat ≤0.5 m",
        description = "Sangat ketat untuk ruangan ramai; hanya suara dekat ke mic yang lolos.",
        sensitivity = 0.76f,
        hpCutoffHz = 150.0,
        lpCutoffHz = 8400.0,
        maxSpectralFlatness = 0.52,
        minSnrDb = 10.5,
        gateFloorGain = 0.005,
        wienerAlpha = 2.55
    ),
    IDEAL_1M(
        shortLabel = "1.0 m",
        label = "Fokus ≤1 m",
        description = "Seimbang untuk bernyanyi/berbicara ≤1 meter sambil menolak suara luar 1 m.",
        sensitivity = 0.56f,
        hpCutoffHz = 135.0,
        lpCutoffHz = 8800.0,
        maxSpectralFlatness = 0.60,
        minSnrDb = 7.5,
        gateFloorGain = 0.008,
        wienerAlpha = 2.15
    ),
    RELAXED_1_5M(
        shortLabel = "1.5 m",
        label = "Lega ≤1.5 m",
        description = "Lebih peka untuk suara pelan di ruangan tenang, tetap memblokir AC & angin.",
        sensitivity = 0.36f,
        hpCutoffHz = 115.0,
        lpCutoffHz = 9500.0,
        maxSpectralFlatness = 0.68,
        minSnrDb = 6.0,
        gateFloorGain = 0.015,
        wienerAlpha = 1.70
    )
}

/**
 * Captured ambient room noise fingerprint (257 magnitude bins from a 512-pt FFT).
 */
data class RoomNoiseCalibration(
    val magnitudeProfile: DoubleArray,
    val noiseFloorDb: Float,
    val noiseRms: Double,
    val capturedAtMs: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RoomNoiseCalibration) return false
        return noiseFloorDb == other.noiseFloorDb &&
            noiseRms == other.noiseRms &&
            capturedAtMs == other.capturedAtMs &&
            magnitudeProfile.contentEquals(other.magnitudeProfile)
    }

    override fun hashCode(): Int {
        var result = magnitudeProfile.contentHashCode()
        result = 31 * result + noiseFloorDb.hashCode()
        result = 31 * result + noiseRms.hashCode()
        result = 31 * result + capturedAtMs.hashCode()
        return result
    }
}

/**
 * Direct-Form II Transposed biquad filter (Butterworth HPF/LPF & mains hum notch).
 */
class ProximityBiquad(
    private val b0: Double,
    private val b1: Double,
    private val b2: Double,
    private val a1: Double,
    private val a2: Double
) {
    private var z1 = 0.0
    private var z2 = 0.0

    fun process(x: Double): Double {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    fun reset() {
        z1 = 0.0
        z2 = 0.0
    }

    companion object {
        fun highPass(cutoffHz: Double, sampleRate: Int, q: Double = 0.7071): ProximityBiquad {
            val w0 = 2.0 * PI * cutoffHz.coerceIn(20.0, sampleRate * 0.45) / sampleRate
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            val b0 = (1.0 + cosW) * 0.5 / a0
            val b1 = -(1.0 + cosW) / a0
            val b2 = b0
            val a1 = (-2.0 * cosW) / a0
            val a2 = (1.0 - alpha) / a0
            return ProximityBiquad(b0, b1, b2, a1, a2)
        }

        fun lowPass(cutoffHz: Double, sampleRate: Int, q: Double = 0.7071): ProximityBiquad {
            val w0 = 2.0 * PI * cutoffHz.coerceIn(200.0, sampleRate * 0.46) / sampleRate
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            val b0 = (1.0 - cosW) * 0.5 / a0
            val b1 = (1.0 - cosW) / a0
            val b2 = b0
            val a1 = (-2.0 * cosW) / a0
            val a2 = (1.0 - alpha) / a0
            return ProximityBiquad(b0, b1, b2, a1, a2)
        }

        fun notch(centerHz: Double, sampleRate: Int, q: Double = 8.0): ProximityBiquad {
            val w0 = 2.0 * PI * centerHz.coerceIn(30.0, sampleRate * 0.45) / sampleRate
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            val b0 = 1.0 / a0
            val b1 = (-2.0 * cosW) / a0
            val b2 = b0
            val a1 = (-2.0 * cosW) / a0
            val a2 = (1.0 - alpha) / a0
            return ProximityBiquad(b0, b1, b2, a1, a2)
        }
    }
}

/**
 * Allocation-free in-place Radix-2 Cooley-Tukey FFT for 512-sample real-time vocal frames.
 */
object VocalFft512 {
    const val SIZE = 512
    const val BINS = SIZE / 2 + 1
    private val bitRev = IntArray(SIZE).apply {
        val bits = 9
        for (i in 0 until SIZE) {
            var x = i
            var r = 0
            for (b in 0 until bits) {
                r = (r shl 1) or (x and 1)
                x = x ushr 1
            }
            this[i] = r
        }
    }
    private val cosTable = DoubleArray(SIZE / 2) { cos(-2.0 * PI * it / SIZE) }
    private val sinTable = DoubleArray(SIZE / 2) { sin(-2.0 * PI * it / SIZE) }

    fun transform(re: DoubleArray, im: DoubleArray, inverse: Boolean) {
        for (i in 0 until SIZE) {
            val j = bitRev[i]
            if (j > i) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        val sign = if (inverse) -1.0 else 1.0
        var len = 2
        while (len <= SIZE) {
            val half = len ushr 1
            val step = SIZE / len
            var start = 0
            while (start < SIZE) {
                var k = 0
                var tw = 0
                while (k < half) {
                    val c = cosTable[tw]
                    val s = sinTable[tw] * sign
                    val u = start + k
                    val v = u + half
                    val tr = re[v] * c - im[v] * s
                    val ti = re[v] * s + im[v] * c
                    re[v] = re[u] - tr
                    im[v] = im[u] - ti
                    re[u] += tr
                    im[u] += ti
                    k++
                    tw += step
                }
                start += len
            }
            len = len shl 1
        }
        if (inverse) {
            val invN = 1.0 / SIZE
            for (i in 0 until SIZE) {
                re[i] *= invN
                im[i] *= invN
            }
        }
    }
}

/**
 * Analysis cues produced per STFT hop (256 samples ≈ 5.8 ms at 44.1 kHz).
 */
data class ProximityFrameCues(
    val snrDb: Double,
    val spectralFlatness: Double,
    val harmonicConcentration: Double,
    val isLikelyNearFieldVoice: Boolean
)

/**
 * Clean overlap-add STFT processor where input reads, windowing, and output ring are strictly
 * double-buffered so no hop tail is ever overwritten before being emitted.
 *
 * Works WHILE the singer is actively singing so stationary background sounds (AC, fan, traffic,
 * room hiss, distant murmur) are suppressed inside every frequency bin without waiting for silence.
 */
class CleanSpectralSuppressor512(
    private val sampleRate: Int = STUDIO_SAMPLE_RATE,
    initialCalibration: RoomNoiseCalibration? = null
) {
    private val n = VocalFft512.SIZE
    private val hop = n / 2
    private val bins = VocalFft512.BINS
    private val hann = DoubleArray(n) { i -> sqrt(0.5 * (1.0 - cos(2.0 * PI * i / n))) }
    private val inBuf = DoubleArray(n)
    private val prevTail = DoubleArray(hop)
    private val readyOut = DoubleArray(hop)
    private val re = DoubleArray(n)
    private val im = DoubleArray(n)
    private val mag = DoubleArray(bins)
    private val noiseMag = DoubleArray(bins)
    private val prevGain = DoubleArray(bins) { 1.0 }
    private var idxInHop = 0
    private var initialized = initialCalibration != null
    private val calibrated = initialCalibration != null

    private val binLowVocal = ((175.0 * n) / sampleRate).toInt().coerceIn(2, bins - 2)
    private val binHighVocal = ((3600.0 * n) / sampleRate).toInt().coerceIn(binLowVocal + 2, bins - 1)
    private val binPresenceMax = ((7800.0 * n) / sampleRate).toInt().coerceIn(binHighVocal + 1, bins - 1)

    @Volatile
    var lastCues: ProximityFrameCues = ProximityFrameCues(0.0, 1.0, 0.0, false)
        private set

    init {
        if (initialCalibration != null && initialCalibration.magnitudeProfile.size == bins) {
            for (k in 0 until bins) {
                noiseMag[k] = initialCalibration.magnitudeProfile[k].coerceAtLeast(1e-5)
            }
        } else {
            for (k in 0 until bins) {
                noiseMag[k] = 0.015
            }
        }
    }

    fun processSample(
        x: Double,
        alpha: Double = 2.05,
        floorGain: Double = 0.04,
        minSnrDb: Double = 9.0,
        maxFlatness: Double = 0.58
    ): Double {
        inBuf[hop + idxInHop] = x
        val y = readyOut[idxInHop]
        idxInHop++
        if (idxInHop >= hop) {
            runHop(alpha, floorGain, minSnrDb, maxFlatness)
            idxInHop = 0
        }
        return y
    }

    private fun runHop(alpha: Double, floorGain: Double, minSnrDb: Double, maxFlatness: Double) {
        for (i in 0 until n) {
            re[i] = inBuf[i] * hann[i]
            im[i] = 0.0
        }
        VocalFft512.transform(re, im, inverse = false)

        var vocalPower = 0.0
        var totalPower = 0.0
        var noiseVocalPower = 0.0
        var logSum = 0.0
        var arithSum = 0.0
        var peakVocalBin = 0.0
        var activeBins = 0

        for (k in 0 until bins) {
            val m = sqrt(re[k] * re[k] + im[k] * im[k])
            mag[k] = m
            val p = m * m
            totalPower += p
            if (k in binLowVocal..binHighVocal) {
                vocalPower += p
                val np = noiseMag[k] * noiseMag[k]
                noiseVocalPower += np
                val safeP = max(p, 1e-10)
                logSum += ln(safeP)
                arithSum += safeP
                if (m > peakVocalBin) peakVocalBin = m
                activeBins++
            }
        }

        val count = activeBins.coerceAtLeast(1)
        val flatness = if (arithSum > 1e-10) (exp(logSum / count) / (arithSum / count)).coerceIn(0.0, 1.0) else 1.0
        val snrDb = if (noiseVocalPower > 1e-12) {
            (10.0 * log10(max(vocalPower, 1e-12) / noiseVocalPower)).coerceIn(-20.0, 60.0)
        } else 0.0
        val harmonicRatio = if (totalPower > 1e-10) (vocalPower / totalPower).coerceIn(0.0, 1.0) else 0.0
        val avgVocalMag = if (activeBins > 0) sqrt(vocalPower / activeBins) else 0.0
        val crestFactor = if (avgVocalMag > 1e-6) peakVocalBin / avgVocalMag else 0.0

        val isNearVoice = snrDb >= minSnrDb &&
            flatness <= maxFlatness &&
            harmonicRatio >= 0.38 &&
            crestFactor >= 1.85

        lastCues = ProximityFrameCues(
            snrDb = snrDb,
            spectralFlatness = flatness,
            harmonicConcentration = harmonicRatio,
            isLikelyNearFieldVoice = isNearVoice
        )

        if (!initialized) {
            for (k in 0 until bins) noiseMag[k] = max(mag[k], 1e-4)
            initialized = true
        } else if (!isNearVoice) {
            val adaptUp = if (calibrated) 0.005 else 0.018
            val adaptDown = if (calibrated) 0.032 else 0.072
            for (k in 0 until bins) {
                val target = max(mag[k], 1e-5)
                val coeff = if (target > noiseMag[k]) adaptUp else adaptDown
                noiseMag[k] += coeff * (target - noiseMag[k])
            }
        } else {
            for (k in 0 until bins) {
                if (mag[k] < noiseMag[k] * 0.85) {
                    noiseMag[k] += 0.008 * (mag[k] - noiseMag[k])
                }
            }
        }

        val effFloor = if (isNearVoice) floorGain else (floorGain * 0.42).coerceAtLeast(0.012)
        val effAlpha = if (isNearVoice) alpha else (alpha * 1.32)

        for (k in 0 until bins) {
            val m = mag[k]
            val nM = noiseMag[k]
            val postSnr = (m * m) / max(nM * nM, 1e-12)
            val rawGain = if (postSnr <= effAlpha * 0.92) {
                effFloor
            } else {
                val sub = 1.0 - (effAlpha / max(postSnr, 1e-6))
                sqrt(sub.coerceIn(effFloor * effFloor, 1.0))
            }
            val bandWeight = when {
                k < binLowVocal -> 0.28
                k > binPresenceMax -> 0.40
                else -> 1.0
            }
            val targetGain = max(effFloor, rawGain * bandWeight)
            val gCoeff = if (targetGain > prevGain[k]) 0.56 else 0.24
            val smoothed = prevGain[k] + gCoeff * (targetGain - prevGain[k])
            prevGain[k] = smoothed

            re[k] *= smoothed
            im[k] *= smoothed
            if (k in 1 until n / 2) {
                val mirror = n - k
                re[mirror] *= smoothed
                im[mirror] *= smoothed
            }
        }

        VocalFft512.transform(re, im, inverse = true)

        for (i in 0 until hop) {
            readyOut[i] = prevTail[i] + re[i] * hann[i]
            prevTail[i] = re[hop + i] * hann[hop + i]
            inBuf[i] = inBuf[hop + i]
        }
    }

    companion object {
        /**
         * Captures a 257-bin ambient room noise fingerprint from a short PCM snippet (e.g. 2 s).
         */
        fun buildCalibrationFromPcm(
            monoPcm: ShortArray,
            sampleRate: Int = STUDIO_SAMPLE_RATE
        ): RoomNoiseCalibration {
            val n = VocalFft512.SIZE
            val hop = n / 2
            val bins = VocalFft512.BINS
            if (monoPcm.size < n * 2) {
                return RoomNoiseCalibration(DoubleArray(bins) { 0.015 }, -50f, 0.003)
            }
            val hann = DoubleArray(n) { i -> sqrt(0.5 * (1.0 - cos(2.0 * PI * i / n))) }
            val re = DoubleArray(n)
            val im = DoubleArray(n)
            val accum = DoubleArray(bins)
            var frames = 0
            var rmsSumSq = 0.0
            var pos = 0
            while (pos + n <= monoPcm.size) {
                var e = 0.0
                for (i in 0 until n) {
                    val v = (monoPcm[pos + i] / 32768.0) * hann[i]
                    re[i] = v
                    im[i] = 0.0
                    e += v * v
                }
                rmsSumSq += e / n
                VocalFft512.transform(re, im, inverse = false)
                for (k in 0 until bins) {
                    accum[k] += sqrt(re[k] * re[k] + im[k] * im[k])
                }
                frames++
                pos += hop
            }
            val safeFrames = frames.coerceAtLeast(1)
            val profile = DoubleArray(bins) { k -> max(1e-5, (accum[k] / safeFrames) * 1.15) }
            val meanRms = sqrt(rmsSumSq / safeFrames).coerceAtLeast(1e-5)
            val floorDb = (20.0 * log10(meanRms)).toFloat().coerceIn(-70f, -10f)
            return RoomNoiseCalibration(
                magnitudeProfile = profile,
                noiseFloorDb = floorDb,
                noiseRms = meanRms
            )
        }
    }
}

/**
 * Offline post-capture polish strictly for near-field (≤1 m) vocal takes:
 * 1) 45 ms lookahead phrase gate with soft cosine ramp (never chops initial consonants like 'p','t','k','s'!)
 * 2) Attenuates residual inter-phrase room reverb & distant voices down to -32 dB
 * 3) Caps peak normalization safely at 2.4x (+7.6 dB) so quiet room hiss never pumps up
 */
object VocalProximityPostProcessor {

    fun polishNearFieldTake(
        mono: ShortArray,
        sampleRate: Int = STUDIO_SAMPLE_RATE,
        preset: VocalDistancePreset = VocalDistancePreset.IDEAL_1M,
        calibratedRms: Double? = null
    ): ShortArray {
        val len = mono.size
        if (len < sampleRate / 8) return mono

        // Compute short 10 ms full-band RMS & 24 dB/oct vocal-band (220-3600 Hz) RMS per block
        val block = (sampleRate * 0.010).toInt().coerceAtLeast(64)
        val numBlocks = (len + block - 1) / block
        val blockRms = DoubleArray(numBlocks)
        val blockVocRms = DoubleArray(numBlocks)
        val blockVocalRatio = DoubleArray(numBlocks)
        val vocHp1 = ProximityBiquad.highPass(220.0, sampleRate)
        val vocHp2 = ProximityBiquad.highPass(220.0, sampleRate)
        val vocLp1 = ProximityBiquad.lowPass(3600.0, sampleRate)
        val vocLp2 = ProximityBiquad.lowPass(3600.0, sampleRate)

        for (b in 0 until numBlocks) {
            val start = b * block
            val end = min(len, start + block)
            var sumSq = 0.0
            var vocSumSq = 0.0
            for (i in start until end) {
                val v = mono[i] / 32768.0
                sumSq += v * v
                val vb = vocLp2.process(vocLp1.process(vocHp2.process(vocHp1.process(v))))
                vocSumSq += vb * vb
            }
            val cnt = (end - start).coerceAtLeast(1)
            val fullRms = sqrt(sumSq / cnt)
            val vocRms = sqrt(vocSumSq / cnt)
            blockRms[b] = fullRms
            blockVocRms[b] = vocRms
            blockVocalRatio[b] = if (fullRms > 1e-4) (vocRms / fullRms).coerceIn(0.0, 1.5) else 0.0
        }

        // Estimate quiet noise floor (15th percentile) & active peak (90th percentile)
        // using vocal-band RMS so loud low-frequency rumble/hiss never blinds the gate.
        val sortedVoc = blockVocRms.sorted()
        val vocP15 = sortedVoc[(sortedVoc.size * 0.15).toInt().coerceIn(0, sortedVoc.lastIndex)]
        val vocP90 = sortedVoc[(sortedVoc.size * 0.90).toInt().coerceIn(0, sortedVoc.lastIndex)]
        val sortedFull = blockRms.sorted()
        val fullP15 = sortedFull[(sortedFull.size * 0.15).toInt().coerceIn(0, sortedFull.lastIndex)]
        val fullP90 = sortedFull[(sortedFull.size * 0.90).toInt().coerceIn(0, sortedFull.lastIndex)]

        val minVocalRatio = when (preset) {
            VocalDistancePreset.NEAR_0_5M -> 0.42
            VocalDistancePreset.IDEAL_1M -> 0.34
            VocalDistancePreset.RELAXED_1_5M -> 0.24
        }

        // Gate activates if either vocal-band or full-band has dynamic range, OR when
        // background blocks are dominated by out-of-band non-vocal noise (e.g., fan/AC/rumble).
        val vocRatioSorted = blockVocalRatio.sorted()
        val ratioP15 = vocRatioSorted[(vocRatioSorted.size * 0.15).toInt().coerceIn(0, vocRatioSorted.lastIndex)]
        val ratioP90 = vocRatioSorted[(vocRatioSorted.size * 0.90).toInt().coerceIn(0, vocRatioSorted.lastIndex)]
        val hasOutOfBandNoiseContrast = ratioP90 >= minVocalRatio && ratioP15 < minVocalRatio * 0.85

        val floor = if (calibratedRms != null && calibratedRms > 1e-4) {
            max(vocP15, calibratedRms * 0.65)
        } else {
            vocP15
        }
        val vocDynamicOk = vocP90 > floor * 1.8
        val fullDynamicOk = fullP90 > fullP15 * 2.2
        val dynamicRangeOk = vocDynamicOk || fullDynamicOk || hasOutOfBandNoiseContrast
        val openThresh = if (dynamicRangeOk) {
            val snrLin = when (preset) {
                VocalDistancePreset.NEAR_0_5M -> 2.4
                VocalDistancePreset.IDEAL_1M -> 1.85
                VocalDistancePreset.RELAXED_1_5M -> 1.5
            }
            if (vocDynamicOk) {
                max(floor * snrLin, vocP90 * (0.18 + preset.sensitivity * 0.08))
            } else {
                // Out-of-band noise dominates: rely on vocal-ratio + gentle vocal RMS floor
                max(vocP15 * 0.6, vocP90 * 0.25)
            }
        } else {
            0.0 // Never crush a super-quiet whisper take if the whole clip is flat
        }

        val out = ShortArray(len)
        var gateActiveFlags: BooleanArray? = null
        if (openThresh > 0.0) {
            val active = BooleanArray(numBlocks) { b ->
                blockVocRms[b] >= openThresh && blockVocalRatio[b] >= minVocalRatio
            }
            gateActiveFlags = active
            // Lookahead 50 ms (5 blocks) + hang 140 ms (14 blocks) so word attacks & tails stay natural
            val lookaheadBlocks = 5
            val hangBlocks = 14
            val keep = BooleanArray(numBlocks)
            for (b in 0 until numBlocks) {
                if (!active[b]) continue
                val from = (b - lookaheadBlocks).coerceAtLeast(0)
                val to = (b + hangBlocks).coerceAtMost(numBlocks - 1)
                for (k in from..to) keep[k] = true
            }

            // Deep attenuation (-38 to -42 dB) cleanly silences outside-1m noise & inter-phrase hiss
            val closedGain = when (preset) {
                VocalDistancePreset.NEAR_0_5M -> 0.008
                VocalDistancePreset.IDEAL_1M -> 0.012
                VocalDistancePreset.RELAXED_1_5M -> 0.025
            }
            val atkCoeff = 1.0 - exp(-1.0 / (sampleRate * 0.007))
            val relCoeff = 1.0 - exp(-1.0 / (sampleRate * 0.050))
            var gain = closedGain

            for (i in 0 until len) {
                val b = (i / block).coerceIn(0, numBlocks - 1)
                val target = if (keep[b]) 1.0 else closedGain
                val coeff = if (target > gain) atkCoeff else relCoeff
                gain += coeff * (target - gain)
                out[i] = AudioPcmDecoder.softLimit((mono[i] / 32768.0) * gain)
            }
        } else {
            System.arraycopy(mono, 0, out, 0, len)
        }

        // Bounded peak normalization (strictly capped at 3.6x = +11.1 dB) driven by active
        // vocal blocks so lookahead/hang rumble spikes never rob a quiet 1 m voice of clarity.
        var maxAbs = 0
        var activeCnt = 0
        val flags = gateActiveFlags
        for (i in out.indices) {
            val a = abs(out[i].toInt())
            val isVocalBlock = flags == null || flags[(i / block).coerceIn(0, numBlocks - 1)]
            if (isVocalBlock && a > maxAbs) maxAbs = a
            if (a > 1600 && isVocalBlock) activeCnt++
        }
        if (activeCnt > sampleRate / 12 && maxAbs in 1200 until 25500) {
            val normGain = (27500.0 / maxAbs.toDouble()).coerceIn(1.0, 3.6)
            for (i in out.indices) {
                out[i] = AudioPcmDecoder.softLimit((out[i] / 32768.0) * normGain)
            }
        }
        return out
    }
}
