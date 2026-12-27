package com.example.media

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class VocalIsolationAndHarmonyTest {

    private val sr = STUDIO_SAMPLE_RATE

    private fun rms(samples: DoubleArray, start: Int = 0, end: Int = samples.size): Double {
        var sum = 0.0
        val count = (end - start).coerceAtLeast(1)
        for (i in start until end) sum += samples[i] * samples[i]
        return sqrt(sum / count)
    }

    @Test
    fun biquadHighPassAndNotchReject50HzHumButKeepVocalTone() {
        val n = sr / 2
        val hp1 = ProximityBiquad.highPass(135.0, sr)
        val hp2 = ProximityBiquad.highPass(135.0, sr)
        val notch = ProximityBiquad.notch(50.0, sr, q = 8.0)

        val lowOut = DoubleArray(n) { i ->
            val x = sin(2.0 * PI * 50.0 * i / sr)
            notch.process(hp2.process(hp1.process(x)))
        }

        val hp1v = ProximityBiquad.highPass(135.0, sr)
        val hp2v = ProximityBiquad.highPass(135.0, sr)
        val notchV = ProximityBiquad.notch(50.0, sr, q = 8.0)
        val midOut = DoubleArray(n) { i ->
            val x = sin(2.0 * PI * 1000.0 * i / sr)
            notchV.process(hp2v.process(hp1v.process(x)))
        }

        val settle = sr / 10
        val lowRms = rms(lowOut, settle)
        val midRms = rms(midOut, settle)
        assertTrue("50 Hz hum must be heavily attenuated (got $lowRms)", lowRms < 0.05)
        assertTrue("1 kHz vocal tone must stay strong (got $midRms)", midRms > 0.65)
    }

    @Test
    fun spectralSuppressorSuppressesStationaryNoiseAndPreservesVoice() {
        val noise = ShortArray(sr / 2) { i ->
            // Deterministic pseudo-noise hiss
            val v = sin(i * 12.9898) * 43758.5453
            val frac = (v - kotlin.math.floor(v)) * 2.0 - 1.0
            (frac * 2200.0).toInt().toShort()
        }
        val cal = CleanSpectralSuppressor512.buildCalibrationFromPcm(noise, sr)
        assertTrue(cal.magnitudeProfile.size == VocalFft512.BINS)
        assertTrue(cal.noiseFloorDb < -10f)

        val sup = CleanSpectralSuppressor512(sr, cal)
        val onlyNoiseOut = DoubleArray(noise.size) { i ->
            sup.processSample(
                x = noise[i] / 32768.0,
                alpha = VocalDistancePreset.IDEAL_1M.wienerAlpha,
                floorGain = 0.036,
                minSnrDb = 9.0,
                maxFlatness = 0.58
            )
        }
        val noiseInRms = rms(DoubleArray(noise.size) { noise[it] / 32768.0 }, 2048)
        val noiseOutRms = rms(onlyNoiseOut, 2048)
        assertTrue("Stationary noise must be suppressed (in=$noiseInRms, out=$noiseOutRms)", noiseOutRms < noiseInRms * 0.45)

        val voiceOut = DoubleArray(sr / 2) { i ->
            val tone = sin(2.0 * PI * 440.0 * i / sr) * 0.35 + sin(2.0 * PI * 880.0 * i / sr) * 0.14
            sup.processSample(
                x = tone,
                alpha = VocalDistancePreset.IDEAL_1M.wienerAlpha,
                floorGain = 0.036,
                minSnrDb = 9.0,
                maxFlatness = 0.58
            )
        }
        val voiceOutRms = rms(voiceOut, 2048)
        assertTrue("Near-field harmonic tone must pass strongly (got $voiceOutRms)", voiceOutRms > 0.15)
        assertTrue("SNR must be positive for near-field tone", sup.lastCues.snrDb > 8.0)
    }

    @Test
    fun polishNearFieldTakeAttenuatesDistantGapAndKeepsPhrase() {
        val len = sr * 2
        val pcm = ShortArray(len) { i ->
            if (i in (sr / 4) until (sr * 3 / 4)) {
                (sin(2.0 * PI * 330.0 * i / sr) * 14000.0).toInt().toShort()
            } else {
                // Distant low-level murmur
                (sin(2.0 * PI * 500.0 * i / sr) * 650.0).toInt().toShort()
            }
        }
        val polished = VocalProximityPostProcessor.polishNearFieldTake(
            mono = pcm,
            sampleRate = sr,
            preset = VocalDistancePreset.IDEAL_1M
        )
        val activeRms = rms(DoubleArray(sr / 4) { polished[sr * 3 / 8 + it] / 32768.0 })
        val gapRms = rms(DoubleArray(sr / 2) { polished[sr * 5 / 4 + it] / 32768.0 })
        assertTrue("Active vocal phrase must remain strong ($activeRms)", activeRms > 0.25)
        assertTrue("Quiet distant gap must be strongly attenuated ($gapRms)", gapRms < 0.015)
    }

    @Test
    fun polishNearFieldTakeRejectsNonVocalBandNoiseAndBoostsQuietPhrase() {
        val len = sr * 2
        val pcm = ShortArray(len) { i ->
            if (i in (sr / 4) until (sr * 3 / 4)) {
                // Soft clear 1-meter vocal tone (fundamental + harmonic)
                val v = sin(2.0 * PI * 320.0 * i / sr) * 0.10 + sin(2.0 * PI * 640.0 * i / sr) * 0.05
                (v * 32767.0).toInt().toShort()
            } else {
                // Loud out-of-band rumble / hiss outside vocal band
                val rumble = sin(2.0 * PI * 80.0 * i / sr) * 0.25 + sin(2.0 * PI * 6200.0 * i / sr) * 0.18
                (rumble * 32767.0).toInt().toShort()
            }
        }
        val polished = VocalProximityPostProcessor.polishNearFieldTake(
            mono = pcm,
            sampleRate = sr,
            preset = VocalDistancePreset.IDEAL_1M
        )
        val activeRms = rms(DoubleArray(sr / 4) { polished[sr * 3 / 8 + it] / 32768.0 })
        val noiseRms = rms(DoubleArray(sr / 2) { polished[sr * 5 / 4 + it] / 32768.0 })
        assertTrue("Quiet 1m vocal phrase must be lifted cleanly (got $activeRms)", activeRms > 0.20)
        assertTrue("Non-vocal outside noise must be strongly rejected (got $noiseRms)", noiseRms < 0.025)
    }

    @Test
    fun quickAutoTuneImprovesIntonationAccuracy() {
        val offKey = listOf(
            PitchNoteSegment(0, 0, 400, 60.48f, 0.9f, 0.3f, true, 0f),
            PitchNoteSegment(1, 400, 800, 62.45f, 0.9f, 0.3f, true, 0f),
            PitchNoteSegment(2, 800, 1200, 64.52f, 0.9f, 0.3f, true, 0f),
            PitchNoteSegment(3, 1200, 1600, 67.38f, 0.9f, 0.3f, true, 0f)
        )
        val res = VocalPitchCorrectionEngine.quickAutoTuneSegments(
            segments = offKey,
            scale = PitchScalePreset.C_MAJOR,
            style = PitchStylePreset.POP_MODERN
        )
        assertTrue("Should tune off-key notes", res.notesTuned == 4)
        assertTrue(
            "Accuracy must jump dramatically (${res.beforeAccuracyPercent}% -> ${res.afterAccuracyPercent}%)",
            res.afterAccuracyPercent > res.beforeAccuracyPercent
        )
        assertEquals(100, res.afterAccuracyPercent)
    }

    @Test
    fun multiVoiceHarmonyStacksAvoidCollisions() = runBlocking {
        val lead = listOf(
            PitchNoteSegment(0, 0, 500, 60f, 0.9f, 0.3f, true, 0f), // C4
            PitchNoteSegment(1, 500, 1000, 64f, 0.9f, 0.3f, true, 0f), // E4
            PitchNoteSegment(2, 1000, 1500, 67f, 0.9f, 0.3f, true, 0f) // G4
        )
        val voices = listOf(
            HarmonyVoiceType.HIGH_THIRD,
            HarmonyVoiceType.LOW_THIRD,
            HarmonyVoiceType.HIGH_FIFTH
        )
        val stacks = VocalHarmonyEngine.generateMultiVoiceHarmonyStacks(
            leadSegments = lead,
            scale = PitchScalePreset.C_MAJOR,
            voiceTypes = voices,
            karaokeStereo = null,
            karaokeStartFrame = 0,
            offsetMs = 0,
            useChordSmart = false
        )
        assertEquals(3, stacks.size)
        for (seg in lead) {
            val pitches = mutableSetOf(seg.detectedMidi.roundToInt())
            stacks.forEach { map ->
                val shift = map[seg.id] ?: 0f
                val midi = (seg.detectedMidi + shift).roundToInt()
                assertTrue("Voice collided on duplicate MIDI $midi at seg ${seg.id}", pitches.add(midi))
                assertTrue("Harmony shift $shift out of bounds", abs(shift) <= 12f)
            }
        }
    }

    @Test
    fun chordDetectionAndChordAwareHarmonyFollowMusicChords() = runBlocking {
        // Synthesize 4 seconds of stereo backing music: C (0..1s), Am (1..2s), F (2..3s), G (3..4s)
        val chordMidis = listOf(
            intArrayOf(48, 55, 60, 64, 67), // C major with C3 bass
            intArrayOf(45, 52, 57, 60, 64), // A minor with A2 bass
            intArrayOf(41, 48, 53, 57, 60), // F major with F2 bass
            intArrayOf(43, 50, 55, 59, 62)  // G major with G2 bass
        )
        val totalFrames = sr * 4
        val stereo = ShortArray(totalFrames * 2)
        for (chordIdx in 0 until 4) {
            val startF = chordIdx * sr
            val notes = chordMidis[chordIdx]
            for (i in 0 until sr) {
                var sum = 0.0
                for (m in notes) {
                    val hz = 440.0 * Math.pow(2.0, (m - 69) / 12.0)
                    sum += sin(2.0 * PI * hz * i / sr) * 0.14
                }
                val pcm = (sum * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                val idx = (startF + i) * 2
                stereo[idx] = pcm
                stereo[idx + 1] = pcm
            }
        }

        val detected = VocalHarmonyEngine.detectChordsFromMusic(
            karaokeStereo = stereo,
            karaokeStartFrame = 0,
            durationMs = 4000L,
            offsetMs = 0,
            scale = PitchScalePreset.C_MAJOR,
            windowMs = 1000L
        )
        val labels = detected.map { it.label }
        assertEquals("Expected C -> Am -> F -> G chord detection", listOf("C", "Am", "F", "G"), labels)

        // Lead melody singing root notes over each chord, verifying Chromatic chord-aware mode locks to chord tones
        val lead = listOf(
            PitchNoteSegment(0, 100, 900, 60f, 0.9f, 0.3f, true, 0f),  // C4 over C -> harmony must be E4/G4
            PitchNoteSegment(1, 1100, 1900, 57f, 0.9f, 0.3f, true, 0f), // A3 over Am -> harmony must be C4/E4
            PitchNoteSegment(2, 2100, 2900, 53f, 0.9f, 0.3f, true, 0f), // F3 over F -> harmony must be A3/C4
            PitchNoteSegment(3, 3100, 3900, 55f, 0.9f, 0.3f, true, 0f)  // G3 over G -> harmony must be B3/D4
        )
        val shifts = VocalHarmonyEngine.generateChordAwareHarmonyShifts(
            leadSegments = lead,
            scale = PitchScalePreset.CHROMATIC,
            voiceType = HarmonyVoiceType.HIGH_THIRD,
            karaokeStereo = stereo,
            karaokeStartFrame = 0,
            offsetMs = 0
        )
        lead.forEachIndexed { idx, seg ->
            val harmMidi = (seg.detectedMidi + (shifts[seg.id] ?: 0f)).roundToInt()
            val harmPc = ((harmMidi % 12) + 12) % 12
            val expectedPcs = detected[idx].chordPitchClasses
            assertTrue(
                "Harmony note MIDI $harmMidi (pc=$harmPc) must belong to detected chord ${detected[idx].label} ($expectedPcs)",
                harmPc in expectedPcs
            )
        }
    }
}
