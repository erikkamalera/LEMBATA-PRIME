package com.example.media

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure on-device DSP suite for AI Music Studio:
 * - Granular overlap-add Pitch Shift (tempo preserved) + gentle formant tilt preservation
 * - Overlap-add Time Stretch (pitch preserved)
 * - Smart Metronome click synthesis & WAV buffer rendering
 * - Non-destructive Audio Editor transforms (trim, fade, gain, normalize, reverse, silence trim, gate)
 * - Audio Enhancement chain (hum filter, noise reduction, vocal clarity EQ, de-esser, de-reverb, loudness)
 * - Autocorrelation Tuner pitch detection (Guitar, Bass, Vocal Range Finder)
 */
object AiMusicDspEngine {

    /**
     * Tempo-independent pitch shifting using Hann overlap-add resampling grains.
     * Output always preserves the exact frame count of [pcm].
     */
    fun pitchShiftPreserveTempo(
        pcm: ShortArray,
        totalFrames: Int,
        semitones: Float,
        cents: Float = 0f,
        preserveFormant: Boolean = true,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): ShortArray {
        val safeFrames = min(totalFrames, pcm.size / 2)
        val totalSemi = semitones + cents / 100f
        if (abs(totalSemi) < 0.02f || safeFrames <= 1024) return pcm.copyOf()

        val ratio = 2.0.pow(totalSemi.toDouble() / 12.0).coerceIn(0.45, 2.2)
        val grainSize = 2048
        val hopOut = grainSize / 4
        val hann = DoubleArray(grainSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (grainSize - 1))) }

        val outL = DoubleArray(safeFrames)
        val outR = DoubleArray(safeFrames)
        val norm = DoubleArray(safeFrames)

        var pos = 0
        while (pos < safeFrames) {
            val grainStart = pos
            for (i in 0 until grainSize) {
                val outIdx = pos + i
                if (outIdx >= safeFrames) break
                val srcPos = grainStart + i * ratio
                val idx0 = srcPos.toInt().coerceIn(0, safeFrames - 1)
                val idx1 = (idx0 + 1).coerceAtMost(safeFrames - 1)
                val frac = (srcPos - idx0).coerceIn(0.0, 1.0)

                val l = (pcm[idx0 * 2] * (1.0 - frac) + pcm[idx1 * 2] * frac) / 32768.0
                val r = (pcm[idx0 * 2 + 1] * (1.0 - frac) + pcm[idx1 * 2 + 1] * frac) / 32768.0
                val w = hann[i]
                outL[outIdx] += l * w
                outR[outIdx] += r * w
                norm[outIdx] += w
            }
            pos += hopOut
        }

        val out = ShortArray(safeFrames * 2)
        // Simple shelf tilt compensation to reduce chipmunk/monster artifacts
        val tiltAmount = if (preserveFormant) (-totalSemi / 24.0).coerceIn(-0.45, 0.45) else 0.0
        val alpha = (2.0 * PI * 1400.0 / sampleRate.coerceAtLeast(8000)).coerceIn(0.05, 0.6)
        var lpL = 0.0; var lpR = 0.0
        for (i in 0 until safeFrames) {
            val inv = 1.0 / norm[i].coerceAtLeast(1e-5)
            var l = outL[i] * inv
            var r = outR[i] * inv
            if (abs(tiltAmount) > 0.01) {
                lpL += alpha * (l - lpL)
                lpR += alpha * (r - lpR)
                val hiL = l - lpL
                val hiR = r - lpR
                l = lpL + hiL * (1.0 + tiltAmount * 0.7)
                r = lpR + hiR * (1.0 + tiltAmount * 0.7)
            }
            out[i * 2] = AudioPcmDecoder.softLimit(l)
            out[i * 2 + 1] = AudioPcmDecoder.softLimit(r)
        }
        return out
    }

    /**
     * Pitch-independent tempo/speed changer using overlap-add time stretching.
     * [speedFactor] > 1.0 speeds up (shorter output); < 1.0 slows down (longer output).
     */
    fun timeStretchPreservePitch(
        pcm: ShortArray,
        totalFrames: Int,
        speedFactor: Float
    ): Pair<ShortArray, Int> {
        val safeFrames = min(totalFrames, pcm.size / 2)
        val factor = speedFactor.coerceIn(0.5f, 2.0f).toDouble()
        if (abs(factor - 1.0) < 0.01 || safeFrames <= 2048) {
            return pcm.copyOf() to safeFrames
        }
        val outFrames = (safeFrames / factor).roundToInt().coerceAtLeast(1024)
        val grainSize = 2048
        val hopOut = grainSize / 4
        val hopIn = hopOut * factor
        val hann = DoubleArray(grainSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (grainSize - 1))) }

        val outL = DoubleArray(outFrames)
        val outR = DoubleArray(outFrames)
        val norm = DoubleArray(outFrames)

        var outPos = 0
        var inPos = 0.0
        while (outPos < outFrames) {
            val baseIn = inPos.roundToInt().coerceIn(0, max(0, safeFrames - 1))
            for (i in 0 until grainSize) {
                val oIdx = outPos + i
                val iIdx = baseIn + i
                if (oIdx >= outFrames || iIdx >= safeFrames) break
                val w = hann[i]
                outL[oIdx] += (pcm[iIdx * 2] / 32768.0) * w
                outR[oIdx] += (pcm[iIdx * 2 + 1] / 32768.0) * w
                norm[oIdx] += w
            }
            outPos += hopOut
            inPos += hopIn
        }

        val out = ShortArray(outFrames * 2)
        for (i in 0 until outFrames) {
            val inv = 1.0 / norm[i].coerceAtLeast(1e-5)
            out[i * 2] = AudioPcmDecoder.softLimit(outL[i] * inv)
            out[i * 2 + 1] = AudioPcmDecoder.softLimit(outR[i] * inv)
        }
        return out to outFrames
    }

    /**
     * Synthesizes a stereo metronome click track PCM (44.1 kHz) ready for preview or WAV export.
     */
    fun generateClickTrackPcm(
        bpm: Float,
        beatsPerBar: Int,
        durationSeconds: Int,
        accentFirstBeat: Boolean = true,
        includeCountIn: Boolean = false,
        sound: MetronomeSound = MetronomeSound.WOOD,
        volume: Float = 0.85f,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): Pair<ShortArray, Int> {
        val safeBpm = bpm.coerceIn(30f, 260f)
        val safeBar = beatsPerBar.coerceIn(1, 12)
        val safeSec = durationSeconds.coerceIn(2, 300)
        val countInBars = if (includeCountIn) 1 else 0
        val beatFrames = ((60.0 / safeBpm) * sampleRate).roundToInt().coerceAtLeast(1000)
        val totalFrames = (safeSec * sampleRate) + (countInBars * safeBar * beatFrames)
        val out = ShortArray(totalFrames * 2)
        val vol = volume.coerceIn(0f, 1f).toDouble()

        val clickLen = (sampleRate * 0.045).roundToInt()
        var beatIdx = 0
        var framePos = 0
        while (framePos < totalFrames) {
            val isAccent = accentFirstBeat && (beatIdx % safeBar == 0)
            val baseFreq = when (sound) {
                MetronomeSound.WOOD -> if (isAccent) 1550.0 else 1080.0
                MetronomeSound.BEEP -> if (isAccent) 1200.0 else 840.0
                MetronomeSound.COWBELL -> if (isAccent) 820.0 else 560.0
                MetronomeSound.CLICK -> if (isAccent) 2100.0 else 1450.0
            }
            val amp = vol * (if (isAccent) 0.92 else 0.56)
            for (i in 0 until clickLen) {
                val idx = framePos + i
                if (idx >= totalFrames) break
                val t = i.toDouble() / sampleRate
                val env = exp(-t * when (sound) {
                    MetronomeSound.BEEP -> 75.0
                    MetronomeSound.COWBELL -> 60.0
                    else -> 130.0
                })
                val raw = when (sound) {
                    MetronomeSound.COWBELL -> sin(2.0 * PI * baseFreq * t) + 0.55 * sin(2.0 * PI * baseFreq * 1.48 * t)
                    MetronomeSound.WOOD -> sin(2.0 * PI * baseFreq * t) + 0.25 * sin(2.0 * PI * baseFreq * 2.1 * t)
                    else -> sin(2.0 * PI * baseFreq * t)
                }
                val s = AudioPcmDecoder.softLimit(raw * env * amp)
                out[idx * 2] = s
                out[idx * 2 + 1] = s
            }
            beatIdx++
            framePos += beatFrames
        }
        return out to totalFrames
    }

    /**
     * Applies non-destructive editor transforms cleanly without mutating the source PCM.
     */
    fun applyAudioEdits(
        sourcePcm: ShortArray,
        sourceFrames: Int,
        state: AudioEditState,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): Pair<ShortArray, Int> {
        val safeSourceFrames = min(sourceFrames, sourcePcm.size / 2)
        if (safeSourceFrames <= 0) return ShortArray(0) to 0
        val safeStartFrac = state.trimStartFrac.coerceIn(0f, 0.98f)
        val safeEndFrac = state.trimEndFrac.coerceIn(safeStartFrac + 0.02f, 1f)
        val startF = (safeStartFrac * safeSourceFrames).toInt().coerceIn(0, safeSourceFrames - 1)
        val endF = (safeEndFrac * safeSourceFrames).toInt().coerceIn(startF + 1, safeSourceFrames)
        var frames = (endF - startF).coerceAtLeast(1)
        var buf = ShortArray(frames * 2)
        System.arraycopy(sourcePcm, startF * 2, buf, 0, frames * 2)

        if (state.silenceRemoved && frames > sampleRate / 2) {
            val win = sampleRate / 20 // 50 ms
            val keep = BooleanArray(frames)
            val threshold = 420 // ~ -38 dBFS
            var w = 0
            while (w < frames) {
                val e = min(frames, w + win)
                var peak = 0
                for (i in w until e) {
                    val m = max(abs(buf[i * 2].toInt()), abs(buf[i * 2 + 1].toInt()))
                    if (m > peak) peak = m
                }
                if (peak >= threshold) {
                    for (i in w until e) keep[i] = true
                }
                w += win
            }
            val first = keep.indexOfFirst { it }.let { if (it < 0) 0 else it }
            val last = keep.indexOfLast { it }.let { if (it < first) frames - 1 else it }
            val newLen = (last - first + 1).coerceAtLeast(1)
            if (newLen < frames) {
                val trimmed = ShortArray(newLen * 2)
                System.arraycopy(buf, first * 2, trimmed, 0, newLen * 2)
                buf = trimmed
                frames = newLen
            }
        }

        if (state.reversed) {
            val rev = ShortArray(frames * 2)
            for (i in 0 until frames) {
                val srcIdx = (frames - 1 - i) * 2
                rev[i * 2] = buf[srcIdx]
                rev[i * 2 + 1] = buf[srcIdx + 1]
            }
            buf = rev
        }

        val gainLin = 10.0.pow(state.gainDb.coerceIn(-24f, 18f) / 20.0)
        var peak = 1e-4
        if (state.normalized) {
            for (i in 0 until frames * 2) {
                val v = abs(buf[i] / 32768.0)
                if (v > peak) peak = v
            }
        }
        val normMul = if (state.normalized) (0.89 / peak).coerceIn(0.4, 6.0) else 1.0
        val fadeInF = ((state.fadeInMs / 1000.0) * sampleRate).roundToInt().coerceIn(0, frames / 2)
        val fadeOutF = ((state.fadeOutMs / 1000.0) * sampleRate).roundToInt().coerceIn(0, frames / 2)
        val gateThr = state.noiseGateLevel.coerceIn(0f, 1f) * 0.08
        var gateEnv = 0.0

        for (i in 0 until frames) {
            var env = gainLin * normMul
            if (fadeInF > 0 && i < fadeInF) env *= (i.toDouble() / fadeInF)
            if (fadeOutF > 0 && i >= frames - fadeOutF) env *= ((frames - 1 - i).toDouble() / fadeOutF).coerceAtLeast(0.0)
            var l = (buf[i * 2] / 32768.0) * env
            var r = (buf[i * 2 + 1] / 32768.0) * env
            if (gateThr > 0.001) {
                val pk = max(abs(l), abs(r))
                gateEnv += (pk - gateEnv) * (if (pk > gateEnv) 0.08 else 0.004)
                if (gateEnv < gateThr) {
                    val g = (gateEnv / gateThr).pow(2.0).coerceIn(0.08, 1.0)
                    l *= g; r *= g
                }
            }
            buf[i * 2] = AudioPcmDecoder.softLimit(l)
            buf[i * 2 + 1] = AudioPcmDecoder.softLimit(r)
        }
        return buf to frames
    }

    /**
     * Real on-device audio enhancement chain with hum HPF, adaptive noise reduction,
     * vocal clarity EQ, dynamic de-esser, soft de-reverb tightening, and loudness normalization.
     */
    fun enhanceAudio(
        sourcePcm: ShortArray,
        totalFrames: Int,
        params: AudioEnhanceParams,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): ShortArray {
        val safeFrames = min(totalFrames, sourcePcm.size / 2)
        if (safeFrames <= 0) return sourcePcm.copyOf()
        val wet = params.wetDryMix.coerceIn(0f, 1f).toDouble()
        if (wet < 0.01) return sourcePcm.copyOf()

        val out = ShortArray(safeFrames * 2)
        val hpCutoff = if (params.humRemovalHz > 0) params.humRemovalHz.toDouble() else 0.0
        val safeSr = sampleRate.coerceAtLeast(8000)
        val hpAlpha = if (hpCutoff > 0) exp(-2.0 * PI * hpCutoff / safeSr) else 0.0
        var hpPrevXL = 0.0; var hpPrevYL = 0.0
        var hpPrevXR = 0.0; var hpPrevYR = 0.0

        val aLo = (2.0 * PI * 1800.0 / safeSr).coerceIn(0.05, 0.7)
        val aHi = (2.0 * PI * 4800.0 / safeSr).coerceIn(0.10, 0.9)
        val aEss = (2.0 * PI * 6200.0 / safeSr).coerceIn(0.12, 0.95)
        var loL = 0.0; var hiL = 0.0; var essL = 0.0
        var loR = 0.0; var hiR = 0.0; var essR = 0.0
        var envFast = 0.0
        var envSlow = 0.0
        val nrThr = 0.008 + params.noiseReduction.coerceIn(0f, 1f) * 0.045

        val processedL = DoubleArray(safeFrames)
        val processedR = DoubleArray(safeFrames)
        var peak = 1e-4

        for (i in 0 until safeFrames) {
            val origL = sourcePcm[i * 2] / 32768.0
            val origR = sourcePcm[i * 2 + 1] / 32768.0
            var l = origL
            var r = origR

            if (hpCutoff > 0) {
                val yl = hpAlpha * (hpPrevYL + l - hpPrevXL)
                val yr = hpAlpha * (hpPrevYR + r - hpPrevXR)
                hpPrevXL = l; hpPrevYL = yl; l = yl
                hpPrevXR = r; hpPrevYR = yr; r = yr
            }

            if (params.vocalClarity > 0.01f) {
                loL += aLo * (l - loL); hiL += aHi * (l - hiL)
                loR += aLo * (r - loR); hiR += aHi * (r - hiR)
                val g = params.vocalClarity * 0.55
                l += (hiL - loL) * g
                r += (hiR - loR) * g
            }

            if (params.deEsser > 0.01f) {
                essL += aEss * (l - essL); essR += aEss * (r - essR)
                val sL = l - essL; val sR = r - essR
                val sMag = max(abs(sL), abs(sR))
                if (sMag > 0.09) {
                    val atten = (1.0 - params.deEsser * 0.55).coerceIn(0.35, 1.0)
                    l = essL + sL * atten
                    r = essR + sR * atten
                }
            }

            val pk = max(abs(l), abs(r))
            envFast += (pk - envFast) * (if (pk > envFast) 0.09 else 0.004)
            envSlow += (pk - envSlow) * 0.0005

            if (params.noiseReduction > 0.01f && envFast < nrThr) {
                val ratio = (envFast / nrThr).coerceIn(0.0, 1.0)
                val floor = (1.0 - params.noiseReduction * 0.78).coerceIn(0.15, 1.0)
                val gate = floor + (1.0 - floor) * ratio * ratio
                l *= gate; r *= gate
            }

            if (params.deReverb > 0.01f && envFast < envSlow * 0.65) {
                val d = (1.0 - params.deReverb * 0.45).coerceIn(0.45, 1.0)
                l *= d; r *= d
            }

            processedL[i] = l; processedR[i] = r
            val m = max(abs(l), abs(r))
            if (m > peak) peak = m
        }

        val normGain = if (params.normalizeLoudness) (0.89 / peak).coerceIn(0.5, 4.0) else 1.0
        for (i in 0 until safeFrames) {
            val origL = sourcePcm[i * 2] / 32768.0
            val origR = sourcePcm[i * 2 + 1] / 32768.0
            val l = origL * (1.0 - wet) + (processedL[i] * normGain) * wet
            val r = origR * (1.0 - wet) + (processedR[i] * normGain) * wet
            out[i * 2] = AudioPcmDecoder.softLimit(l)
            out[i * 2 + 1] = AudioPcmDecoder.softLimit(r)
        }
        return out
    }

    /**
     * Normalized autocorrelation pitch detector for live Guitar/Bass Tuner & Vocal Range Finder.
     */
    fun detectPitchHz(
        monoSamples: ShortArray,
        sampleCount: Int,
        sampleRate: Int,
        minHz: Float = 38f,
        maxHz: Float = 1100f
    ): TunerReading? {
        val safeCount = min(sampleCount, monoSamples.size)
        if (safeCount < 512) return null
        var sumSq = 0.0
        var mean = 0.0
        for (i in 0 until safeCount) mean += monoSamples[i]
        mean /= safeCount
        val x = DoubleArray(safeCount) { i ->
            val v = (monoSamples[i] - mean) / 32768.0
            sumSq += v * v
            v
        }
        val rms = sqrt(sumSq / safeCount)
        if (rms < 0.012) return null

        val minLag = (sampleRate / maxHz).toInt().coerceAtLeast(16)
        val maxLag = min((sampleRate / minHz).toInt(), safeCount / 2)
        if (minLag >= maxLag) return null

        var bestLag = -1
        var bestCorr = 0.0
        val corr = DoubleArray(maxLag + 2)
        for (lag in minLag..maxLag) {
            var num = 0.0
            var d1 = 0.0
            var d2 = 0.0
            val limit = safeCount - lag
            var i = 0
            while (i < limit) {
                val a = x[i]
                val b = x[i + lag]
                num += a * b
                d1 += a * a
                d2 += b * b
                i++
            }
            val c = num / sqrt((d1 * d2).coerceAtLeast(1e-12))
            corr[lag] = c
            if (c > bestCorr) {
                bestCorr = c
                bestLag = lag
            }
        }
        if (bestCorr < 0.55) return null

        // First-maximum selection (prevents picking 2T/3T subharmonic octave drops on periodic signals)
        val peakThreshold = max(0.55, bestCorr * 0.90)
        var pickedLag = bestLag
        for (lag in (minLag + 1) until maxLag) {
            if (corr[lag] >= peakThreshold && corr[lag] >= corr[lag - 1] && corr[lag] >= corr[lag + 1]) {
                pickedLag = lag
                break
            }
        }
        bestLag = pickedLag

        if (bestLag <= minLag || bestLag >= maxLag) return null

        // Parabolic interpolation around bestLag for sub-cent precision
        val cPrev = corr[bestLag - 1]
        val cCurr = corr[bestLag]
        val cNext = corr[bestLag + 1]
        val denom = (cPrev - 2.0 * cCurr + cNext)
        val shift = if (abs(denom) > 1e-6) 0.5 * (cPrev - cNext) / denom else 0.0
        val refinedLag = (bestLag + shift.coerceIn(-0.5, 0.5))
        val freq = (sampleRate / refinedLag).toFloat()
        if (freq < minHz || freq > maxHz) return null

        val midiFloat = MusicTheoryUtil.frequencyToMidi(freq)
        val midiRound = midiFloat.roundToInt()
        val noteIdx = ((midiRound % 12) + 12) % 12
        val octave = (midiRound / 12) - 1
        val targetHz = MusicTheoryUtil.midiToFrequency(midiRound.toFloat())
        val centsOff = MusicTheoryUtil.centsBetween(freq, targetHz)

        return TunerReading(
            frequencyHz = freq,
            noteName = MusicTheoryUtil.NOTE_NAMES[noteIdx],
            octave = octave,
            midiNote = midiFloat,
            centsOff = centsOff,
            confidence = bestCorr.toFloat().coerceIn(0f, 1f)
        )
    }
}
