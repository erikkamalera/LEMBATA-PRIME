package com.example.media

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Commercial-grade 44.1 kHz dual-track Vocal Mixing Engine:
 * 1) DC Blocker + 2-Pole Butterworth High-Pass Filter (rumble cut)
 * 2) Surgical 4-Band Musical EQ (165 Hz Body, 300 Hz Mud Cut Q=1.6, 3.2 kHz Presence, 10.5 kHz Air)
 * 3) Ratio-based Split-Band De-Esser (2nd-order 5.8 kHz HPF vs full-band vocal energy)
 * 4) True dB Soft-Knee Vocal Compressor with Gain-Reduction telemetry & auto makeup
 * 5) Analog Tube/Tape Saturation (even + odd warmth blend)
 * 6) Abbey Road FX Send Band-Pass (260 Hz HPF + 6.8 kHz LPF) feeding BOTH:
 *    - Warm Ping-Pong Stereo Delay
 *    - Wide Stereo Plate/Hall Schroeder Reverb (4 decorrelated damped combs + 2 allpass diffusers)
 * 7) Balanced Mono-Safe Symmetrical Stereo Doubler (9 ms L / 15 ms R warm filtered taps)
 * 8) Reactive Karaoke Pocket Carve (2.5 kHz dip behind vocal) + optional reverb tail on export
 */
object VocalMixingEngine {

    enum class AuditionMode { FULL_MIX, DRY_BYPASS, SOLO_VOCAL, SOLO_MUSIC }

    data class MixRenderResult(
        val stereoPcm: ShortArray,
        val telemetry: VocalMixTelemetry
    )

    suspend fun computeAutoBalance(
        monoVocal: ShortArray,
        karaokeStereo: ShortArray?,
        karaokeStartFrame: Int,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): Pair<Float, Float> = withContext(Dispatchers.Default) {
        if (karaokeStereo == null || karaokeStereo.size < 4) {
            val vRms = computeRmsMono(monoVocal)
            val targetV = (0.19 / vRms.coerceAtLeast(0.02)).toFloat().coerceIn(0.6f, 1.85f)
            return@withContext targetV to 0.80f
        }
        val vRms = computeRmsMono(monoVocal).coerceAtLeast(0.015)
        val kTotal = karaokeStereo.size / 2
        val kStart = karaokeStartFrame.coerceIn(0, max(0, kTotal - 1))
        val kLen = min(monoVocal.size, kTotal - kStart).coerceAtLeast(1)
        var kAcc = 0.0
        val step = max(1, kLen / 40_000)
        var cnt = 0
        var i = 0
        while (i < kLen) {
            val idx = kStart + i
            val l = karaokeStereo[idx * 2] / 32768.0
            val r = karaokeStereo[idx * 2 + 1] / 32768.0
            kAcc += (l * l + r * r) * 0.5
            cnt++
            i += step
        }
        val mRms = sqrt(kAcc / max(1, cnt)).coerceAtLeast(0.015)
        val musicGain = (0.15 / mRms).toFloat().coerceIn(0.45f, 1.15f)
        val targetVocalRms = mRms * musicGain * 1.32
        val vocalGain = (targetVocalRms / vRms).toFloat().coerceIn(0.55f, 1.90f)
        vocalGain to musicGain
    }

    suspend fun renderMix(
        monoVocal: ShortArray,
        karaokeStereo: ShortArray?,
        karaokeStartFrame: Int,
        fx: VocalMixFxParams,
        audition: AuditionMode = AuditionMode.FULL_MIX,
        maxFrames: Int = monoVocal.size,
        addTailMs: Long = 0L,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): ShortArray = renderMixWithTelemetry(
        monoVocal, karaokeStereo, karaokeStartFrame, fx, audition, maxFrames, addTailMs, sampleRate
    ).stereoPcm

    suspend fun renderMixWithTelemetry(
        monoVocal: ShortArray,
        karaokeStereo: ShortArray?,
        karaokeStartFrame: Int,
        fx: VocalMixFxParams,
        audition: AuditionMode = AuditionMode.FULL_MIX,
        maxFrames: Int = monoVocal.size,
        addTailMs: Long = 0L,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): MixRenderResult = withContext(Dispatchers.Default) {
        val baseFrames = min(monoVocal.size, maxFrames).coerceAtLeast(1)
        val tailFrames = if (audition != AuditionMode.DRY_BYPASS && addTailMs > 0L) {
            ((addTailMs * sampleRate) / 1000L).toInt()
        } else 0
        val frames = baseFrames + tailFrames
        val outStereo = ShortArray(frames * 2)
        val sr = sampleRate.toDouble()

        val dryOnly = audition == AuditionMode.DRY_BYPASS
        val includeVocal = audition != AuditionMode.SOLO_MUSIC
        val includeMusic = audition != AuditionMode.SOLO_VOCAL && karaokeStereo != null && karaokeStereo.size >= 4

        val vGain = fx.vocalVolume.coerceIn(0f, 2f).toDouble()
        val mGain = fx.musicVolume.coerceIn(0f, 1.5f).toDouble()
        val offsetFrames = ((fx.vocalOffsetMs.toLong() * sampleRate) / 1000L).toInt()
        val kTotal = (karaokeStereo?.size ?: 0) / 2
        val kStart = karaokeStartFrame.coerceIn(0, max(0, kTotal - 1))

        // 0. DC blocker, 1. True Butterworth 2-pole HPF & 1b. Soft-Knee Noise Gate (hiss/breath cleaner)
        var dcIn = 0.0; var dcOut = 0.0
        val hpfBq = BiquadFilter.highPass(sr, fx.hpfHz.coerceIn(40f, 220f).toDouble())
        val gateAmt = fx.noiseGate.coerceIn(0f, 1f).toDouble()
        val gateThresh = 0.008 + gateAmt * 0.032 // ~ -42 dBFS .. -28 dBFS
        val gateFloor = 1.0 - gateAmt * 0.88     // gentle max attenuation (never sterile drop-outs)
        val gateAtt = exp(-1.0 / (sr * 0.0025))
        val gateRel = exp(-1.0 / (sr * 0.095))
        var gateEnv = 0.0
        var gateGain = 1.0
        val panAngle = ((fx.vocalPan.coerceIn(-1f, 1f).toDouble() + 1.0) * 0.25 * PI)
        val panL = cos(panAngle) * sqrt(2.0)
        val panR = sin(panAngle) * sqrt(2.0)

        // 2. Surgical 4-Band Musical EQ (separated 165 Hz Body vs 300 Hz Mud Cut)
        val bodyBq = BiquadFilter.peaking(sr, 165.0, 0.85, fx.bodyGainDb.toDouble())
        val mudBq = BiquadFilter.peaking(sr, 300.0, 1.6, fx.mudCutDb.toDouble())
        val presBq = BiquadFilter.peaking(sr, 3200.0, 1.0, fx.presenceDb.toDouble())
        val airBq = BiquadFilter.highShelf(sr, 10500.0, fx.airShelfDb.toDouble())

        // 3. Ratio-based Split-Band De-Esser (2nd-order 5.8 kHz HPF vs full-band vocal energy)
        val deEssHp = BiquadFilter.highPass(sr, 5800.0, 0.85)
        var sibEnv = 0.0
        var fullEnv = 0.0

        // 4. True dB Soft-Knee Compressor
        val compAmt = fx.compression.coerceIn(0f, 1f).toDouble()
        val threshDb = -10.0 - compAmt * 18.0
        val ratio = 1.0 + compAmt * 5.0
        val kneeDb = 6.0
        val halfKnee = kneeDb * 0.5
        val makeupGain = 10.0.pow((compAmt * 4.8) / 20.0)
        val compAtt = exp(-1.0 / (sr * 0.007))
        val compRel = exp(-1.0 / (sr * 0.115))
        var compEnv = 0.0
        var grSumDb = 0.0
        var grActiveCount = 0
        var peakGrDb = 0.0
        var dcPrevIn = 0.0
        var dcPrevOut = 0.0
        val dcPole = 1.0 - (2.0 * Math.PI * 14.0 / sr).coerceIn(0.0005, 0.01)

        // 5. Abbey Road FX Send Band-Pass (260 Hz HPF + 6.8 kHz LPF = zero mud & zero sibilance in reverb/delay!)
        val sendHp = BiquadFilter.highPass(sr, 260.0)
        val sendLp = BiquadFilter.lowPass(sr, 6800.0)

        // 6. Ping-Pong Stereo Delay
        val dFrames = ((fx.delayMs.coerceIn(80, 480) * sampleRate) / 1000.0).toInt().coerceAtLeast(128)
        val dBufL = DoubleArray(dFrames)
        val dBufR = DoubleArray(dFrames)
        var dIdx = 0
        var dLpL = 0.0; var dLpR = 0.0
        val dFb = fx.delayFeedback.coerceIn(0f, 0.62f).toDouble()
        val dMix = fx.delayMix.coerceIn(0f, 0.55f).toDouble()

        // 7. Wide Decorrelated Schroeder Plate/Hall Reverb (4 combs + 2 cascaded allpass diffusers)
        val preDelayL = ((fx.reverbPreDelayMs.coerceIn(10, 65) * sampleRate) / 1000.0).toInt().coerceAtLeast(1)
        val preDelayR = preDelayL + (sampleRate * 0.0035).toInt() // +3.5 ms natural stereo spread
        val preBufL = DoubleArray(preDelayL)
        val preBufR = DoubleArray(preDelayR)
        var preIdxL = 0; var preIdxR = 0
        val sz = fx.reverbSize.coerceIn(0.2f, 1.0f).toDouble()
        val combFb = 0.68 + sz * 0.23
        val c1 = CombFilter((sampleRate * 0.0297).toInt(), combFb, 0.62)
        val c2 = CombFilter((sampleRate * 0.0371).toInt(), combFb, 0.66)
        val c3 = CombFilter((sampleRate * 0.0411).toInt(), combFb, 0.64)
        val c4 = CombFilter((sampleRate * 0.0437).toInt(), combFb, 0.68)
        val apL1 = AllpassFilter((sampleRate * 0.0051).toInt(), 0.58)
        val apL2 = AllpassFilter((sampleRate * 0.0017).toInt(), 0.52)
        val apR1 = AllpassFilter((sampleRate * 0.0057).toInt(), 0.58)
        val apR2 = AllpassFilter((sampleRate * 0.0021).toInt(), 0.52)
        val rMix = fx.reverbMix.coerceIn(0f, 0.60f).toDouble()

        // 8. Mono-Safe Symmetrical Stereo Doubler (9 ms L / 15 ms R warm filtered taps)
        val dblLenL = (sampleRate * 0.009).toInt().coerceAtLeast(16)
        val dblLenR = (sampleRate * 0.015).toInt().coerceAtLeast(16)
        val dblBufL = DoubleArray(dblLenL)
        val dblBufR = DoubleArray(dblLenR)
        var dblIdxL = 0; var dblIdxR = 0
        val dblWarmLp = BiquadFilter.lowPass(sr, 4500.0)
        val dblMix = fx.stereoDoubler.coerceIn(0f, 0.55f).toDouble()

        // 9. Karaoke Music Pocket Carve (~2.5 kHz dip reactive to vocal)
        var pocketEnv = 0.0
        val musicMidBqL = BiquadFilter.peaking(sr, 2500.0, 0.9, -(fx.pocketCarve.toDouble() * 4.5))
        val musicMidBqR = BiquadFilter.peaking(sr, 2500.0, 0.9, -(fx.pocketCarve.toDouble() * 4.5))

        val fadeFrames = min(frames / 12, (sampleRate * 0.035).toInt())
        var outPeak = 1e-6
        var vSqAcc = 0.0; var vCount = 0
        var mSqAcc = 0.0; var mCount = 0

        for (i in 0 until frames) {
            val env = when {
                i < fadeFrames -> i.toDouble() / fadeFrames.coerceAtLeast(1)
                i > frames - fadeFrames -> (frames - i).toDouble() / fadeFrames.coerceAtLeast(1)
                else -> 1.0
            }

            val vIdx = i - offsetFrames
            val rawV = if (includeVocal && vIdx in monoVocal.indices && i < baseFrames) {
                (monoVocal[vIdx] / 32768.0) * vGain * env
            } else 0.0

            var vL: Double
            var vR: Double
            if (!includeVocal) {
                vL = 0.0; vR = 0.0
            } else if (dryOnly) {
                vL = rawV; vR = rawV
                vSqAcc += rawV * rawV; vCount++
            } else {
                // DC block + 2-pole Butterworth HPF
                dcOut = rawV - dcIn + 0.995 * dcOut
                dcIn = rawV
                var sig = hpfBq.process(dcOut)

                // Soft-Knee Noise Gate (tames room hiss & breath gaps before comp/reverb)
                if (gateAmt > 0.02) {
                    val gAbs = abs(sig)
                    gateEnv = if (gAbs > gateEnv) gateAtt * gateEnv + (1.0 - gateAtt) * gAbs
                    else gateRel * gateEnv + (1.0 - gateRel) * gAbs
                    val targetG = if (gateEnv >= gateThresh) 1.0 else {
                        val r = (gateEnv / gateThresh).coerceIn(0.0, 1.0)
                        gateFloor + (1.0 - gateFloor) * (r * r)
                    }
                    gateGain = if (targetG > gateGain) gateAtt * gateGain + (1.0 - gateAtt) * targetG
                    else gateRel * gateGain + (1.0 - gateRel) * targetG
                    sig *= gateGain
                }

                // Surgical 4-Band EQ
                sig = bodyBq.process(sig)
                sig = mudBq.process(sig)
                sig = presBq.process(sig)
                sig = airBq.process(sig)

                // Ratio-based Split-Band De-Esser (only ducks true sibilance bursts relative to vocal level!)
                val sibBand = deEssHp.process(sig)
                val absSib = abs(sibBand)
                val absFull = abs(sig)
                sibEnv = if (absSib > sibEnv) 0.90 * sibEnv + 0.10 * absSib else 0.995 * sibEnv
                fullEnv = if (absFull > fullEnv) 0.92 * fullEnv + 0.08 * absFull else 0.997 * fullEnv
                if (fx.deEsser > 0.02f && sibEnv > 0.02) {
                    val sibRatio = sibEnv / (fullEnv + 1e-4)
                    if (sibRatio > 0.36) {
                        val excess = (sibRatio - 0.36) * (fx.deEsser * 3.8)
                        val atten = (1.0 / (1.0 + excess)).coerceIn(0.32, 1.0)
                        sig = (sig - sibBand) + sibBand * atten
                    }
                }

                // True dB Soft-Knee Compressor
                val absSig = abs(sig)
                compEnv = if (absSig > compEnv) compAtt * compEnv + (1.0 - compAtt) * absSig
                else compRel * compEnv + (1.0 - compRel) * absSig
                var grDb = 0.0
                if (compAmt > 0.02 && compEnv > 1e-5) {
                    val envDb = 20.0 * log10(compEnv)
                    val slope = 1.0 - (1.0 / ratio)
                    grDb = when {
                        envDb <= threshDb - halfKnee -> 0.0
                        envDb >= threshDb + halfKnee -> (envDb - threshDb) * slope
                        else -> {
                            val d = envDb - threshDb + halfKnee
                            slope * (d * d) / (2.0 * kneeDb)
                        }
                    }.coerceIn(0.0, 14.0)
                    if (grDb > 0.15) {
                        grSumDb += grDb
                        grActiveCount++
                        if (grDb > peakGrDb) peakGrDb = grDb
                    }
                }
                sig *= 10.0.pow(-grDb / 20.0) * makeupGain

                // Analog Tube/Tape Saturation (gentle even-harmonic sheen + smooth tanh)
                val wAmt = fx.warmth.coerceIn(0f, 1f).toDouble()
                if (wAmt > 0.02) {
                    val drive = 1.0 + wAmt * 1.45
                    val biased = sig + 0.08 * wAmt * sig * sig
                    val sat = tanh(biased * drive) / tanh(drive)
                    sig = sig * (1.0 - wAmt * 0.55) + sat * (wAmt * 0.55)
                    val dcOut = sig - dcPrevIn + dcPole * dcPrevOut
                    dcPrevIn = sig
                    dcPrevOut = dcOut
                    sig = dcOut
                }

                pocketEnv = 0.9985 * pocketEnv + 0.0015 * abs(sig)
                if (i < baseFrames) { vSqAcc += sig * sig; vCount++ }

                // Abbey Road FX Send Band-Pass (260 Hz - 6.8 kHz) keeps reverb & delay lush and mud-free!
                val fxSend = sendLp.process(sendHp.process(sig))

                // Warm Ping-Pong Stereo Delay
                val delOutL = dBufL[dIdx]
                val delOutR = dBufR[dIdx]
                dLpL = 0.70 * dLpL + 0.30 * delOutL
                dLpR = 0.70 * dLpR + 0.30 * delOutR
                dBufL[dIdx] = fxSend * 0.72 + dLpR * dFb
                dBufR[dIdx] = dLpL * dFb
                dIdx = (dIdx + 1) % dFrames

                // Wide Decorrelated Schroeder Reverb
                val preSampleL = preBufL[preIdxL]
                preBufL[preIdxL] = fxSend
                preIdxL = (preIdxL + 1) % preDelayL
                val preSampleR = preBufR[preIdxR]
                preBufR[preIdxR] = fxSend
                preIdxR = (preIdxR + 1) % preDelayR

                val rawRevL = (c1.process(preSampleL) + c3.process(preSampleL)) * 0.5
                val rawRevR = (c2.process(preSampleR) + c4.process(preSampleR)) * 0.5
                val revL = apL2.process(apL1.process(rawRevL))
                val revR = apR2.process(apR1.process(rawRevR))

                // Mono-Safe Symmetrical Stereo Doubler (warm L/R taps keep center vocal rock-solid!)
                val dSrc = dblWarmLp.process(fxSend)
                val dblOutL = dblBufL[dblIdxL]
                val dblOutR = dblBufR[dblIdxR]
                dblBufL[dblIdxL] = dSrc
                dblBufR[dblIdxR] = dSrc
                dblIdxL = (dblIdxL + 1) % dblLenL
                dblIdxR = (dblIdxR + 1) % dblLenR

                vL = sig * panL + (delOutL * dMix) + (revL * rMix) + (dblOutL * dblMix * 0.24)
                vR = sig * panR + (delOutR * dMix) + (revR * rMix) + (dblOutR * dblMix * 0.24)
            }

            // Read & carve backing karaoke music
            var mL = 0.0
            var mR = 0.0
            if (includeMusic && karaokeStereo != null) {
                val kIdx = kStart + i
                if (kIdx in 0 until kTotal) {
                    val tailFade = if (i >= baseFrames && tailFrames > 0) {
                        (1.0 - (i - baseFrames).toDouble() / tailFrames).coerceIn(0.0, 1.0)
                    } else 1.0
                    val rawL = (karaokeStereo[kIdx * 2] / 32768.0) * mGain * env * tailFade
                    val rawR = (karaokeStereo[kIdx * 2 + 1] / 32768.0) * mGain * env * tailFade
                    if (dryOnly || !includeVocal || fx.pocketCarve <= 0.02f) {
                        mL = rawL; mR = rawR
                    } else {
                        val duck = (1.0 - (pocketEnv * fx.pocketCarve * 0.65)).coerceIn(0.75, 1.0)
                        mL = musicMidBqL.process(rawL) * duck
                        mR = musicMidBqR.process(rawR) * duck
                    }
                    if (i < baseFrames) { mSqAcc += (mL * mL + mR * mR) * 0.5; mCount++ }
                }
            }

            val endFade = if (tailFrames > 0 && i >= frames - (sampleRate / 8).coerceAtMost(tailFrames)) {
                val remain = (frames - 1 - i).coerceAtLeast(0)
                val len = (sampleRate / 8).coerceAtMost(tailFrames).coerceAtLeast(1)
                (remain.toDouble() / len.toDouble()).coerceIn(0.0, 1.0)
            } else 1.0
            val sumL = (mL + vL) * 0.94 * endFade
            val sumR = (mR + vR) * 0.94 * endFade
            val limL = AudioPcmDecoder.softLimit(sumL)
            val limR = AudioPcmDecoder.softLimit(sumR)
            val pk = max(abs(limL / 32768.0), abs(limR / 32768.0))
            if (pk > outPeak) outPeak = pk
            outStereo[i * 2] = limL
            outStereo[i * 2 + 1] = limR
        }

        val vRmsDb = if (vCount > 0) (20.0 * log10(sqrt(vSqAcc / vCount).coerceAtLeast(1e-5))).toFloat() else -60f
        val mRmsDb = if (mCount > 0) (20.0 * log10(sqrt(mSqAcc / mCount).coerceAtLeast(1e-5))).toFloat() else -60f
        val telemetry = VocalMixTelemetry(
            avgGrDb = if (grActiveCount > 0) (grSumDb / grActiveCount).toFloat() else 0f,
            peakGrDb = peakGrDb.toFloat(),
            outputPeakDb = (20.0 * log10(outPeak)).toFloat().coerceIn(-60f, 0f),
            vocalRmsDb = vRmsDb.coerceIn(-60f, 0f),
            musicRmsDb = mRmsDb.coerceIn(-60f, 0f)
        )
        MixRenderResult(outStereo, telemetry)
    }

    suspend fun saveMixedWav(
        context: Context,
        stereoMix: ShortArray,
        baseName: String
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val safe = baseName.trim()
            .removeSuffix(".wav").removeSuffix(".WAV")
            .removeSuffix("_Vokal").removeSuffix("_Pitch").removeSuffix("_Mix_Pro")
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .ifBlank { "Lagu" }
            .take(36)
        AudioPcmDecoder.saveStereoWav(
            context = context,
            pcmInterleaved = stereoMix,
            totalFrames = stereoMix.size / 2,
            fileName = "${safe}_Mix_Pro.wav",
            subFolder = "LEMBATA_VOCALS",
            artist = "LEMBATA PRIME Audio Studio",
            album = "LEMBATA MIX"
        )
    }

    private fun computeRmsMono(samples: ShortArray): Double {
        if (samples.isEmpty()) return 0.0
        var acc = 0.0
        val step = max(1, samples.size / 40_000)
        var cnt = 0
        var i = 0
        while (i < samples.size) {
            val s = samples[i] / 32768.0
            acc += s * s
            cnt++
            i += step
        }
        return sqrt(acc / max(1, cnt))
    }

    private class CombFilter(size: Int, private val feedback: Double, private val damp: Double) {
        private val buf = DoubleArray(size.coerceAtLeast(16))
        private var idx = 0
        private var dampLp = 0.0

        fun process(input: Double): Double {
            val out = buf[idx]
            dampLp = damp * dampLp + (1.0 - damp) * out
            buf[idx] = input + dampLp * feedback
            idx = (idx + 1) % buf.size
            return out
        }
    }

    private class AllpassFilter(size: Int, private val gain: Double) {
        private val buf = DoubleArray(size.coerceAtLeast(8))
        private var idx = 0

        fun process(input: Double): Double {
            val bufOut = buf[idx]
            val out = -input + bufOut
            buf[idx] = input + bufOut * gain
            idx = (idx + 1) % buf.size
            return out
        }
    }
}

/**
 * Shared 2nd-order RBJ biquad filter (peaking, shelving, high-pass & low-pass) used by
 * VocalMixingEngine and AudioMasteringEngine.
 */
internal class BiquadFilter(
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

    /**
     * Exact digital magnitude response in dB at [freqHz] for live EQ curve graphing.
     */
    fun magnitudeDb(freqHz: Double, sr: Double): Double {
        val w = 2.0 * PI * freqHz / sr
        val cosW = cos(w)
        val cos2W = cos(2.0 * w)
        val num = b0 * b0 + b1 * b1 + b2 * b2 + 2.0 * (b0 * b1 + b1 * b2) * cosW + 2.0 * b0 * b2 * cos2W
        val den = 1.0 + a1 * a1 + a2 * a2 + 2.0 * (a1 + a1 * a2) * cosW + 2.0 * a2 * cos2W
        val magSq = (num / den.coerceAtLeast(1e-18)).coerceAtLeast(1e-12)
        return 10.0 * log10(magSq)
    }

    companion object {
        fun peaking(sr: Double, freqHz: Double, q: Double, gainDb: Double): BiquadFilter {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * freqHz / sr
            val alpha = sin(w0) / (2.0 * q)
            val cosW = cos(w0)
            val a0 = 1.0 + alpha / a
            return BiquadFilter(
                b0 = (1.0 + alpha * a) / a0,
                b1 = (-2.0 * cosW) / a0,
                b2 = (1.0 - alpha * a) / a0,
                a1 = (-2.0 * cosW) / a0,
                a2 = (1.0 - alpha / a) / a0
            )
        }

        fun highShelf(sr: Double, freqHz: Double, gainDb: Double): BiquadFilter {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * freqHz / sr
            val cosW = cos(w0)
            val alpha = sin(w0) / 2.0 * sqrt((a + 1.0 / a) * (1.0 / 0.9 - 1.0) + 2.0)
            val sqA = 2.0 * sqrt(a) * alpha
            val a0 = (a + 1.0) - (a - 1.0) * cosW + sqA
            return BiquadFilter(
                b0 = (a * ((a + 1.0) + (a - 1.0) * cosW + sqA)) / a0,
                b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW)) / a0,
                b2 = (a * ((a + 1.0) + (a - 1.0) * cosW - sqA)) / a0,
                a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW)) / a0,
                a2 = ((a + 1.0) - (a - 1.0) * cosW - sqA) / a0
            )
        }

        fun lowShelf(sr: Double, freqHz: Double, gainDb: Double): BiquadFilter {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * freqHz / sr
            val cosW = cos(w0)
            val alpha = sin(w0) / 2.0 * sqrt((a + 1.0 / a) * (1.0 / 0.9 - 1.0) + 2.0)
            val sqA = 2.0 * sqrt(a) * alpha
            val a0 = (a + 1.0) + (a - 1.0) * cosW + sqA
            return BiquadFilter(
                b0 = (a * ((a + 1.0) - (a - 1.0) * cosW + sqA)) / a0,
                b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW)) / a0,
                b2 = (a * ((a + 1.0) - (a - 1.0) * cosW - sqA)) / a0,
                a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW)) / a0,
                a2 = ((a + 1.0) + (a - 1.0) * cosW - sqA) / a0
            )
        }

        fun highPass(sr: Double, freqHz: Double, q: Double = 0.7071): BiquadFilter {
            val w0 = 2.0 * PI * freqHz / sr
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            return BiquadFilter(
                b0 = ((1.0 + cosW) * 0.5) / a0,
                b1 = -(1.0 + cosW) / a0,
                b2 = ((1.0 + cosW) * 0.5) / a0,
                a1 = (-2.0 * cosW) / a0,
                a2 = (1.0 - alpha) / a0
            )
        }

        fun lowPass(sr: Double, freqHz: Double, q: Double = 0.7071): BiquadFilter {
            val w0 = 2.0 * PI * freqHz / sr
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            return BiquadFilter(
                b0 = ((1.0 - cosW) * 0.5) / a0,
                b1 = (1.0 - cosW) / a0,
                b2 = ((1.0 - cosW) * 0.5) / a0,
                a1 = (-2.0 * cosW) / a0,
                a2 = (1.0 - alpha) / a0
            )
        }
    }
}
