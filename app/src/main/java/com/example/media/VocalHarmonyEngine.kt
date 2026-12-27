package com.example.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class MusicKeyDetectionResult(
    val scale: PitchScalePreset,
    val confidence: Float, // 0..1f
    val sourceLabel: String // "Musik Karaoke" or "Analisis Vokal"
)

enum class HarmonyStackPreset(
    val title: String,
    val shortLabel: String,
    val subtitle: String,
    val voices: List<HarmonyVoiceType>
) {
    DUET_THIRD(
        title = "Duet 2 Suara",
        shortLabel = "+3 / -3",
        subtitle = "Seimbang kiri-kanan",
        voices = listOf(HarmonyVoiceType.HIGH_THIRD, HarmonyVoiceType.LOW_THIRD)
    ),
    TRIO_POP(
        title = "Trio 3 Suara",
        shortLabel = "+3 / -3 / +5",
        subtitle = "Reff lebar & penuh",
        voices = listOf(HarmonyVoiceType.HIGH_THIRD, HarmonyVoiceType.LOW_THIRD, HarmonyVoiceType.HIGH_FIFTH)
    ),
    CHOIR_WIDE(
        title = "Paduan 4 Suara",
        shortLabel = "4 Suara",
        subtitle = "Paduan suara studio",
        voices = listOf(
            HarmonyVoiceType.HIGH_THIRD,
            HarmonyVoiceType.LOW_THIRD,
            HarmonyVoiceType.HIGH_FIFTH,
            HarmonyVoiceType.LOW_OCTAVE
        )
    ),
    DOUBLE_WIDE(
        title = "Ganda Tebal",
        shortLabel = "Kiri/Kanan",
        subtitle = "Penebal vokal studio",
        voices = listOf(HarmonyVoiceType.HIGH_THIRD, HarmonyVoiceType.LOW_THIRD)
    )
}

/**
 * Studio-grade Vocal Harmony & Music Key Detection engine:
 * 1) Extracts a folded 12-bin chromagram directly from the aligned karaoke backing track
 *    using Goertzel resonance filters and matches Krumhansl-Schmuckler major/minor profiles
 *    across all 24 keys.
 * 2) Generates exact diatonic harmony shifts (+3/+5/+8 or -3/-5/-8) keyed to the song's scale.
 * 3) Renders natural wide-range (-12..+12 semitones) harmony layers with sibilance guard,
 *    4-point Catmull-Rom cubic interpolation, WSOLA grain alignment, subtle backing-vocal EQ
 *    tucking, micro-delay humanization (prevents comb filtering), and equal-power stereo spread.
 */
data class DetectedChordSpan(
    val startMs: Long,
    val endMs: Long,
    val rootPc: Int,
    val isMinor: Boolean,
    val confidence: Float
) {
    val label: String
        get() = NOTE_LABELS[((rootPc % 12) + 12) % 12] + if (isMinor) "m" else ""

    val chordPitchClasses: Set<Int>
        get() {
            val r = ((rootPc % 12) + 12) % 12
            val third = if (isMinor) 3 else 4
            return setOf(r, (r + third) % 12, (r + 7) % 12)
        }

    companion object {
        private val NOTE_LABELS = arrayOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
    }
}

object VocalHarmonyEngine {

    // Krumhansl-Schmuckler tonic-normalized key profiles
    private val MAJOR_PROFILE = doubleArrayOf(
        6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88
    )
    private val MINOR_PROFILE = doubleArrayOf(
        6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17
    )

    private data class KeyCandidate(val rootPc: Int, val isMinor: Boolean, val scale: PitchScalePreset)

    private val ALL_DIATONIC_KEYS: List<KeyCandidate> = listOf(
        KeyCandidate(0, false, PitchScalePreset.C_MAJOR),
        KeyCandidate(1, false, PitchScalePreset.D_FLAT_MAJOR),
        KeyCandidate(2, false, PitchScalePreset.D_MAJOR),
        KeyCandidate(3, false, PitchScalePreset.E_FLAT_MAJOR),
        KeyCandidate(4, false, PitchScalePreset.E_MAJOR),
        KeyCandidate(5, false, PitchScalePreset.F_MAJOR),
        KeyCandidate(6, false, PitchScalePreset.F_SHARP_MAJOR),
        KeyCandidate(7, false, PitchScalePreset.G_MAJOR),
        KeyCandidate(8, false, PitchScalePreset.A_FLAT_MAJOR),
        KeyCandidate(9, false, PitchScalePreset.A_MAJOR),
        KeyCandidate(10, false, PitchScalePreset.B_FLAT_MAJOR),
        KeyCandidate(11, false, PitchScalePreset.B_MAJOR),
        KeyCandidate(0, true, PitchScalePreset.C_MINOR),
        KeyCandidate(1, true, PitchScalePreset.C_SHARP_MINOR),
        KeyCandidate(2, true, PitchScalePreset.D_MINOR),
        KeyCandidate(3, true, PitchScalePreset.E_FLAT_MINOR),
        KeyCandidate(4, true, PitchScalePreset.E_MINOR),
        KeyCandidate(5, true, PitchScalePreset.F_MINOR),
        KeyCandidate(6, true, PitchScalePreset.F_SHARP_MINOR),
        KeyCandidate(7, true, PitchScalePreset.G_MINOR),
        KeyCandidate(8, true, PitchScalePreset.G_SHARP_MINOR),
        KeyCandidate(9, true, PitchScalePreset.A_MINOR),
        KeyCandidate(10, true, PitchScalePreset.B_FLAT_MINOR),
        KeyCandidate(11, true, PitchScalePreset.B_MINOR)
    )

    /**
     * Detects the musical key directly from the aligned karaoke backing track using a Goertzel
     * chromagram + Krumhansl-Schmuckler correlation across all major & minor keys.
     */
    suspend fun detectKeyFromMusic(
        karaokeStereo: ShortArray?,
        karaokeStartFrame: Int,
        vocalLengthFrames: Int,
        fallbackSegments: List<PitchNoteSegment>,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): MusicKeyDetectionResult = withContext(Dispatchers.Default) {
        if (karaokeStereo == null || karaokeStereo.size < sampleRate * 2) {
            val vocKey = detectBestPitchScale(fallbackSegments)
            return@withContext MusicKeyDetectionResult(vocKey, 0.62f, "Analisis Vokal")
        }

        val kTotal = karaokeStereo.size / 2
        val kStart = karaokeStartFrame.coerceIn(0, max(0, kTotal - 1))
        val available = min(max(vocalLengthFrames, sampleRate * 6), kTotal - kStart)
        if (available < sampleRate) {
            val vocKey = detectBestPitchScale(fallbackSegments)
            return@withContext MusicKeyDetectionResult(vocKey, 0.62f, "Analisis Vokal")
        }

        // Analyze up to 48 evenly spaced harmonic windows of 2048 samples (~46 ms each)
        val winSize = 2048
        val numWindows = 48
        val stride = max(winSize, (available - winSize) / max(1, numWindows - 1))
        val hann = DoubleArray(winSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (winSize - 1))) }
        val buf = DoubleArray(winSize)

        // Precompute Goertzel coefficients for MIDI 40 (E2=82.4 Hz) .. 76 (E5=659 Hz)
        val midiNotes = (40..76).toList()
        val coeff = DoubleArray(midiNotes.size) { idx ->
            val hz = 440.0 * 2.0.pow((midiNotes[idx] - 69) / 12.0)
            2.0 * cos(2.0 * PI * hz / sampleRate)
        }
        val chroma = DoubleArray(12)

        var activeWindows = 0
        var wIdx = 0
        while (wIdx < numWindows) {
            val base = kStart + wIdx * stride
            if (base + winSize >= kTotal) break
            var e = 0.0
            for (i in 0 until winSize) {
                val p = (base + i) * 2
                val mono = (karaokeStereo[p] + karaokeStereo[p + 1]) * (0.5 / 32768.0)
                val x = mono * hann[i]
                buf[i] = x
                e += x * x
            }
            val rms = sqrt(e / winSize)
            if (rms > 0.015) {
                activeWindows++
                for (mIdx in midiNotes.indices) {
                    val c = coeff[mIdx]
                    var s1 = 0.0
                    var s2 = 0.0
                    for (i in 0 until winSize) {
                        val s0 = buf[i] + c * s1 - s2
                        s2 = s1
                        s1 = s0
                    }
                    val power = (s1 * s1 + s2 * s2 - c * s1 * s2).coerceAtLeast(0.0)
                    val pc = midiNotes[mIdx] % 12
                    chroma[pc] += sqrt(power)
                }
            }
            wIdx++
        }

        if (activeWindows < 3 || chroma.sum() < 1e-6) {
            val vocKey = detectBestPitchScale(fallbackSegments)
            return@withContext MusicKeyDetectionResult(vocKey, 0.62f, "Analisis Vokal")
        }

        // Light vocal histogram fusion (15% weight) reinforces ambiguous instrumental intros
        val cSum = chroma.sum().coerceAtLeast(1e-6)
        for (i in 0 until 12) chroma[i] /= cSum
        val voiced = fallbackSegments.filter { it.isVoiced && it.confidence >= 0.45f }
        if (voiced.size >= 4) {
            val vHist = DoubleArray(12)
            voiced.forEach { seg ->
                val pc = ((seg.detectedMidi.roundToInt() % 12) + 12) % 12
                vHist[pc] += (seg.energy * seg.confidence).toDouble()
            }
            val vSum = vHist.sum()
            if (vSum > 1e-5) {
                for (i in 0 until 12) chroma[i] = chroma[i] * 0.85 + (vHist[i] / vSum) * 0.15
            }
        }

        // Correlate against Krumhansl-Schmuckler major & minor templates
        var bestCand = ALL_DIATONIC_KEYS.first()
        var bestCorr = -2.0
        var secondCorr = -2.0
        val chromaMean = chroma.average()

        for (cand in ALL_DIATONIC_KEYS) {
            val prof = if (cand.isMinor) MINOR_PROFILE else MAJOR_PROFILE
            val pMean = prof.average()
            var num = 0.0
            var dA = 0.0
            var dB = 0.0
            for (pc in 0 until 12) {
                val a = chroma[(pc + cand.rootPc) % 12] - chromaMean
                val b = prof[pc] - pMean
                num += a * b
                dA += a * a
                dB += b * b
            }
            val corr = if (dA > 1e-12 && dB > 1e-12) num / sqrt(dA * dB) else 0.0
            if (corr > bestCorr) {
                secondCorr = bestCorr
                bestCorr = corr
                bestCand = cand
            } else if (corr > secondCorr) {
                secondCorr = corr
            }
        }

        val corrScore = ((bestCorr + 0.15) / 1.05).coerceIn(0.0, 1.0)
        val marginScore = ((bestCorr - secondCorr) / 0.25).coerceIn(0.0, 1.0)
        val confidence = (corrScore * 0.72 + marginScore * 0.28).toFloat().coerceIn(0.35f, 0.98f)
        MusicKeyDetectionResult(
            scale = bestCand.scale,
            confidence = confidence,
            sourceLabel = "Musik Karaoke"
        )
    }

    /**
     * Computes exact diatonic harmony shifts for every vocal note segment based on the song's key.
     * Each returned shift is relative to the ORIGINAL lead vocal pitch (-12..+12 semitones),
     * so harmony always follows the corrected lead melody harmonically in key!
     */
    fun generateDiatonicNoteShifts(
        leadSegments: List<PitchNoteSegment>,
        scale: PitchScalePreset,
        voiceType: HarmonyVoiceType
    ): Map<Int, Float> {
        val map = HashMap<Int, Float>(leadSegments.size)
        for (seg in leadSegments) {
            if (!seg.isVoiced) continue
            val targetLead = seg.targetMidi
            val harmonyShift = if (scale == PitchScalePreset.CHROMATIC) {
                (seg.shiftSemitones + voiceType.chromaticFallback).coerceIn(-12f, 12f)
            } else {
                val snappedLead = scale.nearestMidiNote(targetLead).roundToInt()
                val harmonyMidi = walkDiatonicSteps(snappedLead, scale.pitchClasses, voiceType.diatonicStep)
                (harmonyMidi - seg.detectedMidi).coerceIn(-12f, 12f)
            }
            map[seg.id] = harmonyShift
        }
        return map
    }

    private data class FittedTriad(val rootPc: Int, val isMinor: Boolean, val score: Double, val confidence: Float)

    private fun fitBestTriadChord(
        chroma: DoubleArray,
        bassChroma: DoubleArray,
        scale: PitchScalePreset
    ): FittedTriad {
        val sumChroma = chroma.sum().coerceAtLeast(1e-6)
        val hasBass = bassChroma.sum() > 1e-4
        val scalePcs = if (scale != PitchScalePreset.CHROMATIC) scale.pitchClasses else emptySet()
        var bestRoot = 0
        var bestMinor = false
        var bestScore = -1e9
        var secondScore = -1e9
        for (root in 0 until 12) {
            for (isMinor in booleanArrayOf(false, true)) {
                val third = (root + if (isMinor) 3 else 4) % 12
                val fifth = (root + 7) % 12
                val triadSum = chroma[root] * 1.25 + chroma[third] * 1.10 + chroma[fifth] * 0.90
                val nonTriadSum = (sumChroma - (chroma[root] + chroma[third] + chroma[fifth])).coerceAtLeast(0.0)
                val bassBoost = if (hasBass) bassChroma[root] * 0.52 + bassChroma[fifth] * 0.14 else 0.0
                val diatonicBoost = if (scalePcs.isNotEmpty()) {
                    var inScale = 0
                    if (root in scalePcs) inScale++
                    if (third in scalePcs) inScale++
                    if (fifth in scalePcs) inScale++
                    when (inScale) {
                        3 -> 0.42
                        2 -> 0.06
                        else -> -0.35
                    }
                } else 0.0
                val score = triadSum - nonTriadSum * 0.16 + bassBoost + diatonicBoost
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
        val margin = ((bestScore - secondScore.coerceAtLeast(0.0)) / bestScore.coerceAtLeast(0.8)).coerceIn(0.15, 0.98)
        return FittedTriad(bestRoot, bestMinor, bestScore, margin.toFloat())
    }

    /**
     * Extracts a time-aligned chord progression directly from the karaoke backing track using
     * Goertzel chromagrams (full + bass root weighting) and 24 Major/Minor triad templates.
     */
    suspend fun detectChordsFromMusic(
        karaokeStereo: ShortArray?,
        karaokeStartFrame: Int,
        durationMs: Long,
        offsetMs: Int,
        scale: PitchScalePreset = PitchScalePreset.CHROMATIC,
        windowMs: Long = 1000L,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): List<DetectedChordSpan> = withContext(Dispatchers.Default) {
        if (karaokeStereo == null || karaokeStereo.size < sampleRate || durationMs < 400L) {
            return@withContext emptyList()
        }
        val kTotal = karaokeStereo.size / 2
        val kStart = karaokeStartFrame.coerceIn(0, max(0, kTotal - 1))
        val winSize = 4096
        val hann = DoubleArray(winSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (winSize - 1))) }
        val midiNotes = (40..76).toList()
        val coeffs = DoubleArray(midiNotes.size) { idx ->
            val hz = 440.0 * 2.0.pow((midiNotes[idx] - 69) / 12.0)
            2.0 * cos(2.0 * PI * hz / sampleRate)
        }
        val buf = DoubleArray(winSize)
        val chroma = DoubleArray(12)
        val bassChroma = DoubleArray(12)
        val prevChroma = DoubleArray(12)
        var hasPrev = false
        val raw = ArrayList<DetectedChordSpan>()
        val safeWin = windowMs.coerceIn(500L, 2500L)
        var t = 0L
        while (t < durationMs) {
            val endT = min(durationMs, t + safeWin)
            for (c in 0 until 12) {
                chroma[c] = 0.0
                bassChroma[c] = 0.0
            }
            var slices = 0
            for (frac in doubleArrayOf(0.25, 0.5, 0.75)) {
                val songMs = t + ((endT - t) * frac).toLong() + offsetMs
                val centerFrame = kStart + ((songMs * sampleRate) / 1000L).toInt()
                val startF = (centerFrame - winSize / 2).coerceIn(0, max(0, kTotal - winSize - 1))
                if (startF + winSize >= kTotal) continue
                var energySq = 0.0
                for (i in 0 until winSize) {
                    val p = (startF + i) * 2
                    val mono = (karaokeStereo[p] + karaokeStereo[p + 1]) * (0.5 / 32768.0)
                    val x = mono * hann[i]
                    buf[i] = x
                    energySq += x * x
                }
                if (sqrt(energySq / winSize) < 0.011) continue
                for (mIdx in midiNotes.indices) {
                    val midi = midiNotes[mIdx]
                    val c = coeffs[mIdx]
                    var s1 = 0.0
                    var s2 = 0.0
                    for (i in 0 until winSize) {
                        val s0 = buf[i] + c * s1 - s2
                        s2 = s1
                        s1 = s0
                    }
                    val mag = sqrt((s1 * s1 + s2 * s2 - c * s1 * s2).coerceAtLeast(0.0))
                    val pc = midi % 12
                    chroma[pc] += mag
                    if (midi <= 52) bassChroma[pc] += mag
                }
                slices++
            }
            if (slices > 0) {
                val cMax = chroma.maxOrNull()?.coerceAtLeast(1e-6) ?: 1e-6
                val bMax = bassChroma.maxOrNull()?.coerceAtLeast(1e-6) ?: 1e-6
                for (c in 0 until 12) {
                    val cur = chroma[c] / cMax
                    chroma[c] = if (hasPrev) cur * 0.78 + prevChroma[c] * 0.22 else cur
                    prevChroma[c] = chroma[c]
                    bassChroma[c] /= bMax
                }
                hasPrev = true
                val fit = fitBestTriadChord(chroma, bassChroma, scale)
                raw.add(DetectedChordSpan(t, endT, fit.rootPc, fit.isMinor, fit.confidence))
            } else if (raw.isNotEmpty()) {
                val last = raw.last()
                raw[raw.lastIndex] = last.copy(endMs = endT)
            }
            t = endT
        }
        // Merge consecutive identical chords into clean spans
        val merged = ArrayList<DetectedChordSpan>()
        for (span in raw) {
            val prev = merged.lastOrNull()
            if (prev != null && prev.rootPc == span.rootPc && prev.isMinor == span.isMinor) {
                merged[merged.lastIndex] = prev.copy(
                    endMs = span.endMs,
                    confidence = (prev.confidence + span.confidence) * 0.5f
                )
            } else {
                merged.add(span)
            }
        }
        merged
    }

    /**
     * Smart chord-aware vocal harmonizer: extracts both full (E2..E5) and bass (E2..E3) Goertzel
     * chromagrams of the aligned karaoke backing track, fits the active 24-triad chord template
     * per vocal note window, and locks harmony notes cleanly to active chord tones with smooth
     * voice-leading (works in both diatonic scales and Chromatic auto-detect mode).
     */
    suspend fun generateChordAwareHarmonyShifts(
        leadSegments: List<PitchNoteSegment>,
        scale: PitchScalePreset,
        voiceType: HarmonyVoiceType,
        karaokeStereo: ShortArray?,
        karaokeStartFrame: Int,
        offsetMs: Int,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): Map<Int, Float> = withContext(Dispatchers.Default) {
        val baseShifts = generateDiatonicNoteShifts(leadSegments, scale, voiceType)
        if (karaokeStereo == null || karaokeStereo.size < sampleRate) {
            return@withContext baseShifts
        }

        val kTotal = karaokeStereo.size / 2
        val kStart = karaokeStartFrame.coerceIn(0, max(0, kTotal - 1))
        val winSize = 4096
        val hann = DoubleArray(winSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (winSize - 1))) }
        val midiNotes = (40..76).toList() // E2..E5 full chord & bass resolution
        val coeffs = DoubleArray(midiNotes.size) { idx ->
            val hz = 440.0 * 2.0.pow((midiNotes[idx] - 69) / 12.0)
            2.0 * cos(2.0 * PI * hz / sampleRate)
        }
        val buf = DoubleArray(winSize)
        val chroma = DoubleArray(12)
        val bassChroma = DoubleArray(12)
        val prevChroma = DoubleArray(12)
        var hasPrevChroma = false
        val subChroma = DoubleArray(12)
        val subBass = DoubleArray(12)
        val out = HashMap<Int, Float>(leadSegments.size)
        var prevHarmMidi: Float? = null
        val sampleFracs = doubleArrayOf(0.25, 0.50, 0.75)

        for (seg in leadSegments) {
            if (!seg.isVoiced) continue
            val isChromatic = scale == PitchScalePreset.CHROMATIC
            val snappedLead = if (isChromatic) seg.targetMidi.roundToInt() else scale.nearestMidiNote(seg.targetMidi).roundToInt()
            val idealMidi = if (isChromatic) {
                (snappedLead + voiceType.chromaticFallback).roundToInt()
            } else {
                walkDiatonicSteps(snappedLead, scale.pitchClasses, voiceType.diatonicStep)
            }

            val segDur = (seg.endMs - seg.startMs).coerceAtLeast(1L)
            for (c in 0 until 12) {
                chroma[c] = 0.0
                bassChroma[c] = 0.0
            }
            var validSlices = 0

            for (frac in sampleFracs) {
                val songMs = seg.startMs + (segDur * frac).toLong() + offsetMs
                val centerFrame = kStart + ((songMs * sampleRate) / 1000L).toInt()
                val startF = (centerFrame - winSize / 2).coerceIn(0, max(0, kTotal - winSize - 1))
                if (startF + winSize >= kTotal) continue

                var energySq = 0.0
                for (i in 0 until winSize) {
                    val p = (startF + i) * 2
                    val mono = (karaokeStereo[p] + karaokeStereo[p + 1]) * (0.5 / 32768.0)
                    val x = mono * hann[i]
                    buf[i] = x
                    energySq += x * x
                }
                val rms = sqrt(energySq / winSize)
                if (rms < 0.011) continue

                for (c in 0 until 12) {
                    subChroma[c] = 0.0
                    subBass[c] = 0.0
                }
                for (mIdx in midiNotes.indices) {
                    val midi = midiNotes[mIdx]
                    val c = coeffs[mIdx]
                    var s1 = 0.0
                    var s2 = 0.0
                    for (i in 0 until winSize) {
                        val s0 = buf[i] + c * s1 - s2
                        s2 = s1
                        s1 = s0
                    }
                    val mag = sqrt((s1 * s1 + s2 * s2 - c * s1 * s2).coerceAtLeast(0.0))
                    val pc = midi % 12
                    subChroma[pc] += mag
                    if (midi <= 52) subBass[pc] += mag
                }
                val subMax = subChroma.maxOrNull()?.coerceAtLeast(1e-6) ?: 1e-6
                val subBassMax = subBass.maxOrNull()?.coerceAtLeast(1e-6) ?: 1e-6
                for (c in 0 until 12) {
                    chroma[c] += subChroma[c] / subMax
                    bassChroma[c] += subBass[c] / subBassMax
                }
                validSlices++
            }

            if (validSlices == 0 && !hasPrevChroma) {
                out[seg.id] = baseShifts[seg.id] ?: (idealMidi - seg.detectedMidi).coerceIn(-12f, 12f)
                prevHarmMidi = idealMidi.toFloat()
                continue
            }

            if (validSlices > 0) {
                val cMax = chroma.maxOrNull()?.coerceAtLeast(1e-6) ?: 1e-6
                val bMax = bassChroma.maxOrNull()?.coerceAtLeast(1e-6) ?: 1e-6
                for (c in 0 until 12) {
                    val cur = chroma[c] / cMax
                    chroma[c] = if (hasPrevChroma) cur * 0.85 + prevChroma[c] * 0.15 else cur
                    prevChroma[c] = chroma[c]
                    bassChroma[c] /= bMax
                }
                hasPrevChroma = true
            } else {
                for (c in 0 until 12) chroma[c] = prevChroma[c]
            }

            val triad = fitBestTriadChord(chroma, bassChroma, scale)
            val chordPcs = setOf(
                triad.rootPc,
                (triad.rootPc + if (triad.isMinor) 3 else 4) % 12,
                (triad.rootPc + 7) % 12
            )

            // Keep octave doubles strictly locked to the octave; allow chord-tone adaptation for 3rd/5th voices
            val candidateMidis: List<Pair<Int, Double>> = when (voiceType) {
                HarmonyVoiceType.HIGH_OCTAVE, HarmonyVoiceType.LOW_OCTAVE -> listOf(
                    idealMidi to 1.0
                )
                else -> if (isChromatic) {
                    val base = voiceType.chromaticFallback.roundToInt()
                    val deltas = if (voiceType.isHigh) listOf(-1, 0, 1, 2, -2) else listOf(1, 0, -1, -2, 2)
                    deltas.mapNotNull { d ->
                        val stepSemi = base + d
                        if (stepSemi == 0 || (voiceType.isHigh && stepSemi < 0) || (!voiceType.isHigh && stepSemi > 0)) null
                        else (snappedLead + stepSemi) to (1.0 - abs(d) * 0.14)
                    }
                } else {
                    listOf(
                        walkDiatonicSteps(snappedLead, scale.pitchClasses, voiceType.diatonicStep) to 1.0,
                        walkDiatonicSteps(snappedLead, scale.pitchClasses, voiceType.diatonicStep + if (voiceType.isHigh) 1 else -1) to 0.76,
                        walkDiatonicSteps(snappedLead, scale.pitchClasses, voiceType.diatonicStep + if (voiceType.isHigh) -1 else 1) to 0.76
                    )
                }
            }

            var bestMidi = idealMidi
            var bestScore = -1e9
            for ((candMidi, basePref) in candidateMidis) {
                val pc = ((candMidi % 12) + 12) % 12
                val chordFit = chroma[pc]
                val isTriadTone = pc in chordPcs
                val triadBonus = if (isTriadTone) 0.90 else -0.45
                val leadDist = abs(candMidi - snappedLead)
                val intervalMod12 = leadDist % 12
                val clashPenalty = when {
                    leadDist <= 2 -> 1.25                       // Strictly avoid harsh unison/2nd rub
                    intervalMod12 == 6 -> 1.05                  // Avoid exposed tritone dissonance
                    intervalMod12 == 1 || intervalMod12 == 11 -> 0.95 // Avoid minor 9th / major 7th clash
                    else -> 0.0
                }
                val consonanceBonus = when (intervalMod12) {
                    3, 4, 7, 0 -> 0.36                          // Sweet 3rds, 5ths & octaves
                    8, 9 -> 0.22                                // Smooth 6ths
                    else -> 0.0
                }
                val lowMudPenalty = if (candMidi < 46 && voiceType != HarmonyVoiceType.LOW_OCTAVE) 0.35 else 0.0
                val leapPenalty = prevHarmMidi?.let { min(0.45, abs(candMidi - it) * 0.042) } ?: 0.0
                val score = chordFit * 0.92 + triadBonus + basePref * 0.44 + consonanceBonus - clashPenalty - lowMudPenalty - leapPenalty
                if (score > bestScore) {
                    bestScore = score
                    bestMidi = candMidi
                }
            }
            out[seg.id] = (bestMidi - seg.detectedMidi).coerceIn(-12f, 12f)
            prevHarmMidi = bestMidi.toFloat()
        }
        out
    }

    /**
     * Joint collision-free multi-voice harmony arranger: solves all requested voices together
     * per vocal note so sibling tracks (e.g., Duet +3/-3, Trio +3/-3/+5, Choir 4-Voice) never
     * collide on the same MIDI pitch or form harsh minor-2nd/tritone clusters against each other.
     */
    suspend fun generateMultiVoiceHarmonyStacks(
        leadSegments: List<PitchNoteSegment>,
        scale: PitchScalePreset,
        voiceTypes: List<HarmonyVoiceType>,
        karaokeStereo: ShortArray?,
        karaokeStartFrame: Int,
        offsetMs: Int,
        useChordSmart: Boolean = true,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): List<Map<Int, Float>> = withContext(Dispatchers.Default) {
        if (voiceTypes.isEmpty()) return@withContext emptyList()
        val individual = voiceTypes.map { vt ->
            if (useChordSmart && karaokeStereo != null) {
                generateChordAwareHarmonyShifts(
                    leadSegments = leadSegments,
                    scale = scale,
                    voiceType = vt,
                    karaokeStereo = karaokeStereo,
                    karaokeStartFrame = karaokeStartFrame,
                    offsetMs = offsetMs,
                    sampleRate = sampleRate
                )
            } else {
                generateDiatonicNoteShifts(leadSegments, scale, vt)
            }
        }
        if (voiceTypes.size == 1 || scale == PitchScalePreset.CHROMATIC) {
            return@withContext individual
        }

        val resolved = List(voiceTypes.size) { HashMap<Int, Float>(leadSegments.size) }
        val prevMidiByVoice = arrayOfNulls<Int>(voiceTypes.size)

        for (seg in leadSegments) {
            if (!seg.isVoiced) continue
            val snappedLead = scale.nearestMidiNote(seg.targetMidi).roundToInt()
            val occupied = ArrayList<Int>(voiceTypes.size + 1)
            occupied.add(snappedLead)

            for (vIdx in voiceTypes.indices) {
                val vt = voiceTypes[vIdx]
                val baseShift = individual[vIdx][seg.id] ?: computeDiatonicShiftForNote(seg, scale, vt)
                val baseMidi = (seg.detectedMidi + baseShift).roundToInt()

                val isOctave = vt == HarmonyVoiceType.HIGH_OCTAVE || vt == HarmonyVoiceType.LOW_OCTAVE
                val baseConflict = !isOctave && occupied.any { other ->
                    val d = abs(baseMidi - other) % 12
                    baseMidi == other || d == 1 || d == 6
                }

                val chosenMidi = if (!baseConflict) {
                    baseMidi
                } else {
                    // Search nearby diatonic steps in the same direction to avoid unison/2nd/tritone rub
                    val stepOffsets = if (vt.isHigh) intArrayOf(1, -1, 2, -2, 3) else intArrayOf(-1, 1, -2, 2, -3)
                    var best = baseMidi
                    var bestScore = -1e9
                    for (delta in stepOffsets) {
                        val candStep = vt.diatonicStep + delta
                        if (candStep == 0 || (vt.isHigh && candStep < 0) || (!vt.isHigh && candStep > 0)) continue
                        val cand = walkDiatonicSteps(snappedLead, scale.pitchClasses, candStep)
                        var penalty = abs(delta) * 0.35
                        for (other in occupied) {
                            val dist = abs(cand - other)
                            val mod = dist % 12
                            if (cand == other) penalty += 2.6
                            else if (mod == 1) penalty += 1.9
                            else if (mod == 6) penalty += 1.4
                            else if (dist == 2) penalty += 0.9
                            else if (mod == 3 || mod == 4 || mod == 7) penalty -= 0.45
                        }
                        if (cand < 45 && vt != HarmonyVoiceType.LOW_OCTAVE) penalty += 0.5
                        if (cand > 82) penalty += 0.5
                        prevMidiByVoice[vIdx]?.let { prev ->
                            penalty += min(0.6, abs(cand - prev) * 0.05)
                        }
                        val score = -penalty
                        if (score > bestScore) {
                            bestScore = score
                            best = cand
                        }
                    }
                    best
                }

                occupied.add(chosenMidi)
                prevMidiByVoice[vIdx] = chosenMidi
                resolved[vIdx][seg.id] = (chosenMidi - seg.detectedMidi).coerceIn(-12f, 12f)
            }
        }
        resolved
    }

    private fun walkDiatonicSteps(startMidi: Int, pitchClasses: Set<Int>, steps: Int): Int {
        if (steps == 0 || pitchClasses.isEmpty()) return startMidi
        val dir = if (steps > 0) 1 else -1
        var remaining = abs(steps)
        var cur = startMidi
        var safety = 0
        while (remaining > 0 && safety < 36) {
            cur += dir
            val pc = ((cur % 12) + 12) % 12
            if (pc in pitchClasses) remaining--
            safety++
        }
        return cur.coerceIn(32, 88)
    }

    /**
     * Remaps a harmony track's noteShifts after a Lead segment at [splitIndex] is split into two
     * consecutive segments (splitIndex and splitIndex + 1), preserving manual edits cleanly.
     */
    fun remapNoteShiftsOnSplit(shifts: Map<Int, Float>, splitIndex: Int): Map<Int, Float> {
        if (shifts.isEmpty()) return emptyMap()
        val out = HashMap<Int, Float>(shifts.size + 1)
        for ((id, shift) in shifts) {
            when {
                id < splitIndex -> out[id] = shift
                id == splitIndex -> {
                    out[splitIndex] = shift
                    out[splitIndex + 1] = shift
                }
                else -> out[id + 1] = shift
            }
        }
        return out
    }

    /**
     * Remaps a harmony track's noteShifts after Lead segments [mergeIndex] and [mergeIndex + 1]
     * are merged together, averaging the pair's shifts and compacting subsequent IDs.
     */
    fun remapNoteShiftsOnMerge(shifts: Map<Int, Float>, mergeIndex: Int): Map<Int, Float> {
        if (shifts.isEmpty()) return emptyMap()
        val out = HashMap<Int, Float>(shifts.size)
        val sA = shifts[mergeIndex]
        val sB = shifts[mergeIndex + 1]
        if (sA != null || sB != null) {
            out[mergeIndex] = when {
                sA != null && sB != null -> (sA + sB) * 0.5f
                sA != null -> sA
                else -> sB!!
            }
        }
        for ((id, shift) in shifts) {
            when {
                id < mergeIndex -> out[id] = shift
                id > mergeIndex + 1 -> out[id - 1] = shift
            }
        }
        return out
    }

    /**
     * Remaps a harmony track's erased/muted note IDs after Lead segment [splitIndex] is split.
     */
    fun remapMutedIdsOnSplit(mutedIds: Set<Int>, splitIndex: Int): Set<Int> {
        if (mutedIds.isEmpty()) return emptySet()
        val out = HashSet<Int>(mutedIds.size + 1)
        for (id in mutedIds) {
            when {
                id < splitIndex -> out.add(id)
                id == splitIndex -> {
                    out.add(splitIndex)
                    out.add(splitIndex + 1)
                }
                else -> out.add(id + 1)
            }
        }
        return out
    }

    /**
     * Remaps a harmony track's erased/muted note IDs after Lead segments [mergeIndex] and [mergeIndex + 1] are merged.
     * Keeps the merged segment muted only if BOTH halves were muted.
     */
    fun remapMutedIdsOnMerge(mutedIds: Set<Int>, mergeIndex: Int): Set<Int> {
        if (mutedIds.isEmpty()) return emptySet()
        val out = HashSet<Int>(mutedIds.size)
        if (mergeIndex in mutedIds && (mergeIndex + 1) in mutedIds) {
            out.add(mergeIndex)
        }
        for (id in mutedIds) {
            when {
                id < mergeIndex -> out.add(id)
                id > mergeIndex + 1 -> out.add(id - 1)
            }
        }
        return out
    }

    /**
     * Computes a clean diatonic harmony shift for a single Lead segment inside [scale]
     * (never falls back to out-of-key chromatic offsets when [scale] is diatonic).
     */
    fun computeDiatonicShiftForNote(
        seg: PitchNoteSegment,
        scale: PitchScalePreset,
        voiceType: HarmonyVoiceType
    ): Float {
        if (!seg.isVoiced) return 0f
        if (scale == PitchScalePreset.CHROMATIC) {
            return (seg.shiftSemitones + voiceType.chromaticFallback).coerceIn(-12f, 12f)
        }
        val snappedLead = scale.nearestMidiNote(seg.targetMidi).roundToInt()
        val harmonyMidi = walkDiatonicSteps(snappedLead, scale.pitchClasses, voiceType.diatonicStep)
        return (harmonyMidi - seg.detectedMidi).coerceIn(-12f, 12f)
    }

    /**
     * Wide-range (-12..+12 semitones) natural vocal harmony renderer with sibilance guard,
     * 4-point Catmull-Rom interpolation, WSOLA alignment, subtle backing-vocal warmth filter,
     * and slight humanizing micro-delay to avoid phasey comb filtering against lead vocal.
     */
    suspend fun renderHarmonyLayer(
        monoVocal: ShortArray,
        leadSegments: List<PitchNoteSegment>,
        harmonyTrack: VocalHarmonyTrack,
        formantPreserve: Float = 0.72f,
        smoothing: Float = 0.48f,
        sampleRate: Int = STUDIO_SAMPLE_RATE,
        scale: PitchScalePreset? = null
    ): ShortArray = withContext(Dispatchers.Default) {
        val raw = renderHarmonyLayerRaw(monoVocal, leadSegments, harmonyTrack, formantPreserve, smoothing, sampleRate, scale)
        ShortArray(raw.size) { i -> AudioPcmDecoder.softLimit(raw[i]) }
    }

    /**
     * High-precision 64-bit floating-point harmony renderer with 75% overlap OLA (zero grain tremolo),
     * dual ZCR+HF sibilance guard, corrected WSOLA phase coherence, 2-band vocal formant tilt shelf,
     * tight diatonic pitch lock, zero-pop per-note erase/mute, and backing-vocal warmth EQ tucking.
     */
    suspend fun renderHarmonyLayerRaw(
        monoVocal: ShortArray,
        leadSegments: List<PitchNoteSegment>,
        harmonyTrack: VocalHarmonyTrack,
        formantPreserve: Float = 0.72f,
        smoothing: Float = 0.48f,
        sampleRate: Int = STUDIO_SAMPLE_RATE,
        scale: PitchScalePreset? = null
    ): DoubleArray = withContext(Dispatchers.Default) {
        if (monoVocal.isEmpty() || leadSegments.isEmpty()) return@withContext DoubleArray(0)
        val n = monoVocal.size
        val outAcc = DoubleArray(n)
        val winAcc = DoubleArray(n)

        // 75% overlap OLA eliminates watery tremolo on large shifts (+3..+12 / -3..-12 st)
        val grainSize = (sampleRate * 0.036).toInt().coerceAtLeast(1024).let { (it / 4) * 4 }
        val hop = grainSize / 4
        val maxAlignShift = (sampleRate * 0.0055).toInt().coerceAtLeast(40)
        val window = DoubleArray(grainSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (grainSize - 1))) }

        // Compute exact per-note shifts (scale-aware fallback so missing entries never drift out of key!)
        val rawShifts = DoubleArray(leadSegments.size) { i ->
            val seg = leadSegments[i]
            val explicit = harmonyTrack.noteShifts[seg.id]
            val valSemi = explicit ?: if (scale != null) {
                computeDiatonicShiftForNote(seg, scale, harmonyTrack.voiceType)
            } else {
                seg.shiftSemitones + harmonyTrack.voiceType.chromaticFallback
            }
            valSemi.coerceIn(-12f, 12f).toDouble()
        }
        // Keep smoothing tight so each harmony note stays locked squarely on its true scale degree
        val alpha = smoothing.coerceIn(0f, 0.85f).toDouble() * 0.18
        val fwd = DoubleArray(leadSegments.size)
        var acc = rawShifts.first()
        var prevVoiced = false
        for (i in leadSegments.indices) {
            val segI = leadSegments[i]
            val v = segI.isVoiced && !segI.isMuted && segI.id !in harmonyTrack.mutedNoteIds
            val jump = abs(rawShifts[i] - acc)
            // Never smear across large interval leaps (>1.5 semitones)
            acc = if (v && prevVoiced && jump <= 1.5) acc * alpha + rawShifts[i] * (1.0 - alpha) else rawShifts[i]
            fwd[i] = acc
            prevVoiced = v
        }
        val segShifts = DoubleArray(leadSegments.size)
        acc = fwd.last()
        var nextVoiced = false
        for (i in leadSegments.lastIndex downTo 0) {
            val segI = leadSegments[i]
            val v = segI.isVoiced && !segI.isMuted && segI.id !in harmonyTrack.mutedNoteIds
            val jump = abs(fwd[i] - acc)
            acc = if (v && nextVoiced && jump <= 1.5) acc * alpha + fwd[i] * (1.0 - alpha) else fwd[i]
            segShifts[i] = acc
            nextVoiced = v
        }

        // Very subtle per-voice chorus shimmer (<= ~4 cents) so harmonies stay dead-center in tune with Lead
        val humanFactor = harmonyTrack.humanize.coerceIn(0f, 1f).toDouble()
        val baseDetune = when (harmonyTrack.voiceType) {
            HarmonyVoiceType.HIGH_THIRD -> 0.025
            HarmonyVoiceType.HIGH_FIFTH -> -0.030
            HarmonyVoiceType.HIGH_OCTAVE -> 0.020
            HarmonyVoiceType.LOW_THIRD -> -0.025
            HarmonyVoiceType.LOW_FIFTH -> 0.030
            HarmonyVoiceType.LOW_OCTAVE -> -0.020
        }
        val humanDetuneSemi = baseDetune * (0.15 + 0.85 * humanFactor)

        var segCursor = 0
        var pos = 0
        val curGrain = DoubleArray(grainSize)
        val prevTail = DoubleArray(hop)
        var hasPrev = false
        val halfGrain = grainSize * 0.5
        val lpSplitAlpha = (2.0 * PI * 1450.0 / sampleRate).coerceIn(0.08, 0.55)

        while (pos < n) {
            val midMs = ((pos + grainSize / 2) * 1000.0) / sampleRate
            while (segCursor < leadSegments.lastIndex && midMs > leadSegments[segCursor].endMs) {
                segCursor++
            }
            val iA = segCursor
            val iB = min(leadSegments.lastIndex, iA + 1)
            val seg = leadSegments[iA]
            val segNext = leadSegments[iB]
            val segDurMs = (seg.endMs - seg.startMs).coerceAtLeast(1L).toDouble()
            val segFrac = ((midMs - seg.startMs) / segDurMs).coerceIn(0.0, 1.0)
            val nextErased = segNext.isMuted || segNext.id in harmonyTrack.mutedNoteIds
            val dynBlend = if (!nextErased && iB > iA && segFrac > 0.72) {
                ((segFrac - 0.72) / 0.28).coerceIn(0.0, 1.0)
            } else 0.0

            // Respect BOTH Lead blob mute AND per-note Harmony eraser with smooth zero-pop window release
            if (seg.isMuted || seg.id in harmonyTrack.mutedNoteIds) {
                for (k in 0 until grainSize) {
                    val outIdx = pos + k
                    curGrain[k] = 0.0
                    if (outIdx < n) winAcc[outIdx] += window[k]
                }
                for (k in 0 until hop) prevTail[k] = 0.0
                hasPrev = false
                pos += hop
                continue
            }

            val grainEnd = min(n, pos + grainSize)
            val grainLen = grainEnd - pos
            var zc = 0
            var gSumSq = 0.0
            var hfDiffSq = 0.0
            var prevRaw = monoVocal[pos].toInt()
            for (k in 1 until grainLen) {
                val cur = monoVocal[pos + k].toInt()
                if ((cur >= 0 && prevRaw < 0) || (cur < 0 && prevRaw >= 0)) zc++
                val v = cur / 32768.0
                val dv = (cur - prevRaw) / 32768.0
                gSumSq += v * v
                hfDiffSq += dv * dv
                prevRaw = cur
            }
            val zcr = if (grainLen > 1) zc.toDouble() / grainLen else 0.0
            val grainRms = if (grainLen > 0) sqrt(gSumSq / grainLen) else 0.0
            val hfRatio = if (gSumSq > 1e-8) hfDiffSq / gSumSq else 0.0
            // Soften unvoiced consonants/breaths so harmony never duplicates harsh 's'/'t'/'sh' clicks
            val isConsonant = zcr > 0.14 || hfRatio > 0.36 || grainRms < 0.013

            // Follow lead vocal expression naturally (no inverted contour clash against the sung melody!)
            val trackPhase = ((harmonyTrack.id.hashCode() and 0xFF) / 255.0) * (2.0 * PI)
            val lfoSec = midMs / 1000.0
            val organicDrift = sin(2.0 * PI * 0.36 * lfoSec + trackPhase) * 0.016 * humanFactor
            // Hold harmony note solidly on its harmonic pitch center; crisp S-curve glide only at transition edge
            val harmTransWidth = (0.06 + smoothing.coerceIn(0f, 1f) * 0.14).coerceIn(0.06, 0.20)
            val harmTransStart = 1.0 - harmTransWidth
            val harmBlend = if (seg.isVoiced && segNext.isVoiced && !nextErased && iB > iA && segFrac > harmTransStart) {
                val u = ((segFrac - harmTransStart) / harmTransWidth).coerceIn(0.0, 1.0)
                0.5 * (1.0 - cos(PI * u))
            } else 0.0
            val semi = segShifts[iA] * (1.0 - harmBlend) + segShifts[iB] * harmBlend + (if (seg.isVoiced) humanDetuneSemi + organicDrift else 0.0)
            val ratio = if (seg.isVoiced && !isConsonant && abs(semi) > 0.02) {
                2.0.pow(semi / 12.0)
            } else {
                1.0
            }

            // Corrected WSOLA cross-correlation alignment (centered at halfGrain for tight phase coherence)
            var alignOffset = 0
            if (hasPrev && abs(ratio - 1.0) > 0.015 && pos > maxAlignShift && pos + grainSize + maxAlignShift < n) {
                var bestScore = -1e18
                var cand = -maxAlignShift
                while (cand <= maxAlignShift) {
                    var score = 0.0
                    var k = 0
                    val centerBase = pos + cand + halfGrain
                    while (k < hop) {
                        val srcIdx = (centerBase + (k - halfGrain) * ratio).toInt().coerceIn(0, n - 1)
                        score += prevTail[k] * (monoVocal[srcIdx] / 32768.0)
                        k += 4
                    }
                    if (score > bestScore) {
                        bestScore = score
                        alignOffset = cand
                    }
                    cand += 4
                }
            }

            // 2-band vocal formant tilt shelf combining wider pitch-ratio compensation (for ±5..±12 st) + per-harmony Formant Shift
            val autoFormant = if (abs(ratio - 1.0) > 0.02) {
                val rangeGain = if (abs(semi) >= 6.0) 0.46 else 0.36
                (ratio - 1.0).coerceIn(-0.65, 1.05) * formantPreserve.toDouble() * rangeGain
            } else 0.0
            val manualFormant = (-harmonyTrack.formantShift.coerceIn(-4f, 4f) / 4.0) * 0.44
            val formantTilt = (autoFormant + manualFormant).coerceIn(-0.68, 0.68)
            var lpBody = readCubic(monoVocal, (pos + alignOffset + halfGrain) - halfGrain * ratio)

            // Smoothly follow Lead per-note amplitude so dynamics stay cohesive across transitions
            val interpAmp = seg.amplitudeGain * (1.0 - dynBlend) + segNext.amplitudeGain * dynBlend
            val leadDyn = (0.35 + 0.65 * interpAmp).coerceIn(0.25, 1.65)
            val consScale = (if (isConsonant) 0.34 else 1.0) * leadDyn
            for (k in 0 until grainSize) {
                val outIdx = pos + k
                if (outIdx >= n) {
                    curGrain[k] = 0.0
                    continue
                }
                val srcPos = (pos + alignOffset + halfGrain) + (k - halfGrain) * ratio
                var s = if (ratio == 1.0 && alignOffset == 0) {
                    monoVocal[outIdx] / 32768.0
                } else {
                    readCubic(monoVocal, srcPos)
                }
                if (abs(formantTilt) > 0.015) {
                    lpBody += lpSplitAlpha * (s - lpBody)
                    val hiBand = s - lpBody
                    val bodyGain = (1.0 + formantTilt * 0.72).coerceIn(0.46, 1.54)
                    val hiGain = (1.0 - formantTilt * 0.36).coerceIn(0.66, 1.36)
                    s = lpBody * bodyGain + hiBand * hiGain
                }
                val scaled = s * consScale
                curGrain[k] = scaled
                val w = window[k]
                outAcc[outIdx] += scaled * w
                winAcc[outIdx] += w
            }

            for (k in 0 until hop) {
                val idx = hop + k
                prevTail[k] = if (idx < grainSize) curGrain[idx] else 0.0
            }
            hasPrev = true
            pos += hop
        }

        // Dynamic humanization delay + warmth EQ tucking (HPF 170 Hz + variable silky LPF 4.8..10.5 kHz)
        val baseDelayMs = when (harmonyTrack.voiceType) {
            HarmonyVoiceType.HIGH_THIRD -> 12.0
            HarmonyVoiceType.HIGH_FIFTH -> 19.0
            HarmonyVoiceType.HIGH_OCTAVE -> 24.0
            HarmonyVoiceType.LOW_THIRD -> 15.0
            HarmonyVoiceType.LOW_FIFTH -> 21.0
            HarmonyVoiceType.LOW_OCTAVE -> 27.0
        }
        val delayMs = (baseDelayMs * (0.28 + 0.85 * humanFactor)).toInt().coerceIn(3, 32)
        val delayFrames = (sampleRate * delayMs) / 1000
        val hpAlpha = (1.0 / (1.0 + (2.0 * PI * 175.0 / sampleRate))).coerceIn(0.5, 0.999)
        val lpCutoffHz = 10500.0 - harmonyTrack.warmth.coerceIn(0f, 1f).toDouble() * 5700.0
        val lpAlpha = (2.0 * PI * lpCutoffHz / sampleRate).coerceIn(0.05, 0.85)
        // Gentle 2.3..4.1 kHz nasal dip keeps stacked backing vocals silky & tucked behind Lead
        val nLoAlpha = (2.0 * PI * 2300.0 / sampleRate).coerceIn(0.06, 0.65)
        val nHiAlpha = (2.0 * PI * 4100.0 / sampleRate).coerceIn(0.10, 0.78)
        var hpPrevX = 0.0
        var hpPrevY = 0.0
        var lpState = 0.0
        var nLo = 0.0
        var nHi = 0.0
        val rawOut = DoubleArray(n)
        for (i in 0 until n) {
            val x = if (winAcc[i] > 1e-4) outAcc[i] / winAcc[i] else 0.0
            val hp = hpAlpha * (hpPrevY + x - hpPrevX)
            hpPrevX = x
            hpPrevY = hp
            lpState += lpAlpha * (hp - lpState)
            nLo += nLoAlpha * (lpState - nLo)
            nHi += nHiAlpha * (lpState - nHi)
            val harshBand = nHi - nLo
            rawOut[i] = lpState - harshBand * 0.18
        }

        val out = DoubleArray(n)
        for (i in 0 until n) {
            val src = i - delayFrames
            out[i] = if (src in 0 until n) rawOut[src] else 0.0
        }
        out
    }

    /**
     * Mixes active harmony tracks directly into a clean 64-bit floating-point stereo bus
     * (zero premature softLimit saturation) with equal-power panning and dual-comb stereo plate bloom.
     */
    suspend fun mixHarmonyBusStereoDoubleRaw(
        leadMono: ShortArray,
        leadSegments: List<PitchNoteSegment>,
        harmonies: List<VocalHarmonyTrack>,
        formantPreserve: Float,
        smoothing: Float,
        soloHarmonyId: String? = null,
        sampleRate: Int = STUDIO_SAMPLE_RATE,
        scale: PitchScalePreset? = null
    ): Pair<DoubleArray, DoubleArray> = withContext(Dispatchers.Default) {
        mixBusDoubleInternal(
            leadMono = leadMono,
            leadSegments = leadSegments,
            harmonies = harmonies,
            formantPreserve = formantPreserve,
            smoothing = smoothing,
            includeLead = false,
            soloHarmonyId = soloHarmonyId,
            sampleRate = sampleRate,
            scale = scale
        )
    }

    /**
     * Mixes active harmony tracks directly into a stereo ShortArray bus (compatibility wrapper).
     */
    suspend fun mixHarmonyBusStereoRaw(
        leadMono: ShortArray,
        leadSegments: List<PitchNoteSegment>,
        harmonies: List<VocalHarmonyTrack>,
        formantPreserve: Float,
        smoothing: Float,
        soloHarmonyId: String? = null,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): ShortArray = withContext(Dispatchers.Default) {
        mixLeadWithHarmoniesStereo(
            leadMono = leadMono,
            leadSegments = leadSegments,
            harmonies = harmonies,
            formantPreserve = formantPreserve,
            smoothing = smoothing,
            includeLead = false,
            soloHarmonyId = soloHarmonyId,
            sampleRate = sampleRate
        )
    }

    /**
     * Mixes lead vocal mono PCM with all active (non-muted) harmony tracks using equal-power panning,
     * subtle per-harmony stereo reverb bloom (puts harmonies behind Lead in 3D space),
     * and headroom-safe limiting so choirs never distort.
     */
    suspend fun mixLeadWithHarmoniesStereo(
        leadMono: ShortArray,
        leadSegments: List<PitchNoteSegment>,
        harmonies: List<VocalHarmonyTrack>,
        formantPreserve: Float,
        smoothing: Float,
        includeLead: Boolean = true,
        soloHarmonyId: String? = null,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): ShortArray = withContext(Dispatchers.Default) {
        val (outL, outR) = mixBusDoubleInternal(
            leadMono = leadMono,
            leadSegments = leadSegments,
            harmonies = harmonies,
            formantPreserve = formantPreserve,
            smoothing = smoothing,
            includeLead = includeLead,
            soloHarmonyId = soloHarmonyId,
            sampleRate = sampleRate
        )
        val n = leadMono.size
        val stereo = ShortArray(n * 2)
        for (i in 0 until n) {
            stereo[i * 2] = AudioPcmDecoder.softLimit(outL[i])
            stereo[i * 2 + 1] = AudioPcmDecoder.softLimit(outR[i])
        }
        stereo
    }

    private suspend fun mixBusDoubleInternal(
        leadMono: ShortArray,
        leadSegments: List<PitchNoteSegment>,
        harmonies: List<VocalHarmonyTrack>,
        formantPreserve: Float,
        smoothing: Float,
        includeLead: Boolean,
        soloHarmonyId: String?,
        sampleRate: Int,
        scale: PitchScalePreset? = null
    ): Pair<DoubleArray, DoubleArray> {
        val n = leadMono.size
        val outL = DoubleArray(n)
        val outR = DoubleArray(n)
        val revInL = DoubleArray(n)
        val revInR = DoubleArray(n)
        var hasReverb = false

        if (includeLead && soloHarmonyId == null) {
            for (i in 0 until n) {
                val s = leadMono[i] / 32768.0
                outL[i] += s
                outR[i] += s
            }
        }

        val active = if (soloHarmonyId != null) {
            harmonies.filter { it.id == soloHarmonyId }
        } else {
            harmonies.filter { !it.isMuted && it.volume > 0.01f }
        }

        val stackHeadroom = if (soloHarmonyId != null || active.size <= 1) 1.0 else (1.0 / sqrt(1.0 + 0.34 * (active.size - 1)))
        for (h in active) {
            val layer = renderHarmonyLayerRaw(
                monoVocal = leadMono,
                leadSegments = leadSegments,
                harmonyTrack = h,
                formantPreserve = formantPreserve,
                smoothing = smoothing,
                sampleRate = sampleRate,
                scale = scale
            )
            // Equal-power panning (mono-safe, zero phase inversion)
            val angle = ((h.pan.coerceIn(-1f, 1f) + 1f) * 0.5f) * (PI * 0.5)
            val baseGain = h.volume.coerceIn(0f, 1.2f) * (if (soloHarmonyId != null) 1.0 else 0.90) * stackHeadroom
            val gL = cos(angle) * baseGain
            val gR = sin(angle) * baseGain
            val send = h.reverbSend.coerceIn(0f, 0.6f).toDouble()
            if (send > 0.01) hasReverb = true
            val len = min(n, layer.size)
            for (i in 0 until len) {
                val s = layer[i]
                val sl = s * gL
                val sr = s * gR
                outL[i] += sl
                outR[i] += sr
                if (send > 0.01) {
                    // Cross-send slightly so room bloom widens harmoniously across the stereo stage
                    revInL[i] += (sl * 0.7 + sr * 0.3) * send
                    revInR[i] += (sr * 0.7 + sl * 0.3) * send
                }
            }
        }

        // Lush 3D studio plate bloom solely on the harmony bus:
        // 18 ms pre-delay separates dry Lead vocal from wet reverb halo, dual damped combs +
        // Schroeder all-pass stereo diffusion deliver silky width without metallic ringing.
        if (hasReverb) {
            val preDelayLen = ((sampleRate * 18.0) / 1000.0).toInt().coerceAtLeast(128)
            val preL = DoubleArray(preDelayLen)
            val preR = DoubleArray(preDelayLen)
            var preIdx = 0

            val d1L = ((sampleRate * 29.7) / 1000.0).toInt().coerceAtLeast(128)
            val d2L = ((sampleRate * 41.3) / 1000.0).toInt().coerceAtLeast(160)
            val d1R = ((sampleRate * 34.1) / 1000.0).toInt().coerceAtLeast(128)
            val d2R = ((sampleRate * 46.7) / 1000.0).toInt().coerceAtLeast(160)
            val c1L = DoubleArray(d1L); val c2L = DoubleArray(d2L)
            val c1R = DoubleArray(d1R); val c2R = DoubleArray(d2R)
            var p1L = 0; var p2L = 0; var p1R = 0; var p2R = 0
            var lp1L = 0.0; var lp2L = 0.0; var lp1R = 0.0; var lp2R = 0.0

            // All-pass diffuser delays (~5.1 ms L / ~6.3 ms R) soften comb echoes smoothly
            val apLenL = ((sampleRate * 5.1) / 1000.0).toInt().coerceAtLeast(64)
            val apLenR = ((sampleRate * 6.3) / 1000.0).toInt().coerceAtLeast(64)
            val apBufL = DoubleArray(apLenL)
            val apBufR = DoubleArray(apLenR)
            var apIdxL = 0; var apIdxR = 0
            val apG = 0.52

            val fb = 0.62
            val damp = 0.44
            for (i in 0 until n) {
                val iL = preL[preIdx]; preL[preIdx] = revInL[i]
                val iR = preR[preIdx]; preR[preIdx] = revInR[i]
                preIdx = (preIdx + 1) % preDelayLen

                val y1L = c1L[p1L]; lp1L = y1L * (1.0 - damp) + lp1L * damp; c1L[p1L] = iL + lp1L * fb; p1L = (p1L + 1) % d1L
                val y2L = c2L[p2L]; lp2L = y2L * (1.0 - damp) + lp2L * damp; c2L[p2L] = iL + lp2L * fb; p2L = (p2L + 1) % d2L
                val y1R = c1R[p1R]; lp1R = y1R * (1.0 - damp) + lp1R * damp; c1R[p1R] = iR + lp1R * fb; p1R = (p1R + 1) % d1R
                val y2R = c2R[p2R]; lp2R = y2R * (1.0 - damp) + lp2R * damp; c2R[p2R] = iR + lp2R * fb; p2R = (p2R + 1) % d2R

                val sumL = (y1L + y2L) * 0.5
                val sumR = (y1R + y2R) * 0.5

                val bufL = apBufL[apIdxL]; val outApL = -apG * sumL + bufL; apBufL[apIdxL] = sumL + apG * bufL; apIdxL = (apIdxL + 1) % apLenL
                val bufR = apBufR[apIdxR]; val outApR = -apG * sumR + bufR; apBufR[apIdxR] = sumR + apG * bufR; apIdxR = (apIdxR + 1) % apLenR

                outL[i] += outApL * 0.68
                outR[i] += outApR * 0.68
            }
        }

        return outL to outR
    }

    private fun readCubic(buf: ShortArray, pos: Double): Double {
        val last = buf.size - 1
        val i1 = pos.toInt().coerceIn(0, last)
        val t = (pos - i1).coerceIn(0.0, 1.0)
        val y0 = buf[(i1 - 1).coerceAtLeast(0)] / 32768.0
        val y1 = buf[i1] / 32768.0
        val y2 = buf[(i1 + 1).coerceAtMost(last)] / 32768.0
        val y3 = buf[(i1 + 2).coerceAtMost(last)] / 32768.0
        val c0 = y1
        val c1 = 0.5 * (y2 - y0)
        val c2 = y0 - 2.5 * y1 + 2.0 * y2 - 0.5 * y3
        val c3 = 0.5 * (y3 - y0) + 1.5 * (y1 - y2)
        return ((c3 * t + c2) * t + c1) * t + c0
    }
}
