package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.StudioHistoryRepository
import com.example.core.database.LembataDatabase
import com.example.media.EditorChromaColorPreset
import com.example.media.PitchCorrectionSettings
import com.example.media.PitchNoteSegment
import com.example.media.PitchScalePreset
import com.example.media.QuadSeparationResult
import com.example.media.STUDIO_SAMPLE_RATE
import com.example.media.TempoAnalysisResult
import com.example.media.TempoBatchExportHelper
import com.example.media.TempoDetectorEngine
import com.example.media.VocalPitchCorrectionEngine
import com.example.media.applyChromaKeyToBitmap
import com.example.media.parseCubeLutToColorMatrix
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class UpgradedFeaturesVerificationTest {

    // 1. VIDEO EDITOR: .cube LUT parser & ARGB Chroma Key compositor
    @Test
    fun `video editor parses cube LUT and rejects malformed input`() {
        val validCube = """
            # Sample 2x2x2 identity LUT
            LUT_3D_SIZE 2
            0.0 0.0 0.0
            1.0 0.0 0.0
            0.0 1.0 0.0
            1.0 1.0 0.0
            0.0 0.0 1.0
            1.0 0.0 1.0
            0.0 1.0 1.0
            1.0 1.0 1.0
        """.trimIndent()
        val parsed = parseCubeLutToColorMatrix(validCube)
        assertNotNull("Expected valid LUT parse", parsed)
        assertEquals(20, parsed!!.first.size)
        assertEquals(2, parsed.second)
        assertNull("Expected malformed LUT to return null", parseCubeLutToColorMatrix("invalid lut data"))
    }

    @Test
    fun `video editor chroma key removes green screen while preserving subject`() {
        val bmp = Bitmap.createBitmap(4, 2, Bitmap.Config.ARGB_8888)
        // Left pixels pure green, right pixels pure red subject
        for (y in 0 until 2) {
            bmp.setPixel(0, y, Color.argb(255, 10, 240, 20))
            bmp.setPixel(1, y, Color.argb(255, 10, 240, 20))
            bmp.setPixel(2, y, Color.argb(255, 220, 30, 30))
            bmp.setPixel(3, y, Color.argb(255, 220, 30, 30))
        }
        val keyed = applyChromaKeyToBitmap(bmp, EditorChromaColorPreset.GREEN, 0.55f)
        val greenAlpha = Color.alpha(keyed.getPixel(0, 0))
        val redAlpha = Color.alpha(keyed.getPixel(2, 0))
        assertEquals("Green screen pixel should be keyed transparent", 0, greenAlpha)
        assertEquals("Subject red pixel should remain opaque", 255, redAlpha)
    }

    // 2. PITCH CORRECTION: YIN detection, note separation, expressive snap & render
    @Test
    fun `pitch correction detects 440Hz A4 accurately and renders without length drift`() = runTest {
        val sr = STUDIO_SAMPLE_RATE
        val durationFrames = sr * 1 // 1 second
        val sine440 = ShortArray(durationFrames) { i ->
            (sin(2.0 * PI * 440.0 * i / sr) * 18000.0).toInt().toShort()
        }

        val segs = VocalPitchCorrectionEngine.analyzeVocalNotesSegmented(sine440, sr, adaptiveSyllables = false)
        assertTrue("Expected voiced pitch segments", segs.any { it.isVoiced })
        val firstVoiced = segs.first { it.isVoiced }
        assertTrue(
            "Expected MIDI ~69.0 (A4), got ${firstVoiced.detectedMidi}",
            abs(firstVoiced.detectedMidi - 69.0f) < 0.35f
        )

        val shifted = segs.map { it.copy(shiftSemitones = 0.5f) }
        val rendered = VocalPitchCorrectionEngine.renderCorrectedVocal(
            monoVocal = sine440,
            segments = shifted,
            settings = PitchCorrectionSettings(strength = 0.85f, smoothing = 0.4f),
            sampleRate = sr
        )
        assertEquals(sine440.size, rendered.size)
    }

    @Test
    fun `pitch correction note separation, expressive snap, and intonation report work`() {
        val jumpBlob = PitchNoteSegment(
            id = 0,
            startMs = 0L,
            endMs = 600L,
            detectedMidi = 60.4f,
            confidence = 0.9f,
            energy = 0.5f,
            isVoiced = true,
            shiftSemitones = 0f,
            contourOffsets = listOf(-0.2f, -0.15f, -0.1f, 0.9f, 0.95f, 1.0f, 1.0f)
        )
        val (separated, splits) = VocalPitchCorrectionEngine.applyAutoNoteSeparation(listOf(jumpBlob))
        assertEquals(1, splits)
        assertEquals(2, separated.size)

        val offKeyLong = PitchNoteSegment(0, 0L, 450L, 60.48f, 0.9f, 0.4f, true)
        val offKeyShort = PitchNoteSegment(1, 450L, 560L, 60.48f, 0.9f, 0.4f, true)
        val (snapped, count) = VocalPitchCorrectionEngine.autoSnapSegmentsExpressive(
            listOf(offKeyLong, offKeyShort),
            PitchScalePreset.C_MAJOR
        )
        assertEquals(2, count)
        assertTrue(
            "Long sustained note should snap more strongly than short passing note",
            abs(snapped[0].shiftSemitones) > abs(snapped[1].shiftSemitones)
        )

        val report = VocalPitchCorrectionEngine.analyzeIntonationReport(listOf(offKeyLong), PitchScalePreset.C_MAJOR)
        assertEquals(1, report.voicedCount)
        assertEquals(0, report.inTuneCount)
        assertEquals(1, report.offKeyCount)
        assertEquals(0, report.accuracyPercent)
    }

    // 3. TEMPO DETECTOR & BATCH CSV/PDF EXPORT (verifies Indonesian Locale decimal fix!)
    @Test
    fun `tempo batch CSV uses dot decimals under Indonesian locale and escapes quotes`() {
        val prevLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("id-ID"))
            val sample = TempoAnalysisResult(
                uri = "content://test/song.mp3",
                title = "Lagu, Uji \"Remixed\"",
                bpm = 127.48f,
                halfBpm = 63.74f,
                doubleBpm = 254.96f,
                confidence = 0.84f,
                genreHint = "House / Dance Pop",
                durationMs = 185_000L,
                analyzedStartMs = 0L,
                analyzedDurationMs = 180_000L,
                firstBeatMs = 120L,
                beatCountEstimate = 393,
                onsetEnvelope = FloatArray(96) { 0.5f },
                bpmHistogram = FloatArray(101) { 0.4f },
                beatMarkers = floatArrayOf(0.1f, 0.3f),
                energyLevel = "Tinggi",
                isStereo = true,
                timeSignature = "4/4",
                tempoStability = 0.92f,
                isVariableTempo = false,
                detectionQuality = "Tinggi"
            )

            val csv = TempoBatchExportHelper.buildCsv(listOf(sample))
            assertTrue("CSV must contain dot-formatted BPM 127.48 under id-ID locale", csv.contains(",127.48,63.74,"))
            assertTrue("CSV must escape quotes in title", csv.contains("\"Lagu, Uji \"\"Remixed\"\"\""))
            assertTrue("CSV should have header + 1 data row", csv.trim().lines().size == 2)
            assertEquals("House / Dance Pop", TempoDetectorEngine.classifyTempo(127.48f))
            assertEquals("Ambient / Slow Ballad", TempoDetectorEngine.classifyTempo(58.0f))
            assertEquals("Drum & Bass / Speedcore", TempoDetectorEngine.classifyTempo(174.0f))
        } finally {
            Locale.setDefault(prevLocale)
        }
    }

    // 4. VOCAL SEPARATOR MODEL + ROOM DATABASE PERSISTENCE
    @Test
    fun `quad separation result routes all four stems accurately`() {
        val v = shortArrayOf(1, 2)
        val d = shortArrayOf(3, 4)
        val b = shortArrayOf(5, 6)
        val o = shortArrayOf(7, 8)
        val orig = shortArrayOf(9, 10)
        val res = QuadSeparationResult(
            sourceTitle = "Test",
            sourceUri = "content://test",
            durationMs = 1000L,
            isStereoSource = true,
            sampleRate = 44100,
            totalFrames = 1,
            processingTimeMs = 100L,
            originalPcm = orig,
            vocalsPcm = v,
            drumsPcm = d,
            bassPcm = b,
            otherPcm = o,
            vocalsWave = floatArrayOf(0.5f),
            drumsWave = floatArrayOf(0.5f),
            bassWave = floatArrayOf(0.5f),
            otherWave = floatArrayOf(0.5f)
        )
        assertEquals(v, res.pcmFor("vocals"))
        assertEquals(d, res.pcmFor("drums"))
        assertEquals(b, res.pcmFor("bass"))
        assertEquals(o, res.pcmFor("other"))
        assertEquals(orig, res.pcmFor("orig"))
    }

    @Test
    fun `room database persists updates and deletes tempo profiles and stem history`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LembataDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = StudioHistoryRepository(db.tempoProfileDao(), db.stemProjectDao())

            // Save & upsert tempo profile by URI
            repo.saveTempoProfile("content://a", "Song A", 120.0f, "4/4", 0.8f, 0.9f, false, "Pop", 120_000L, 0.0f)
            repo.saveTempoProfile("content://a", "Song A", 124.5f, "3/4", 0.85f, 0.92f, false, "Pop", 120_000L, 0.05f)
            val profiles = repo.tempoProfiles.first()
            assertEquals("Upsert by URI should keep single profile row", 1, profiles.size)
            assertEquals(124.5f, profiles[0].bpm, 0.01f)
            assertEquals("3/4", profiles[0].timeSignature)

            repo.deleteTempoProfile(profiles[0].id)
            assertTrue(repo.tempoProfiles.first().isEmpty())

            // Save & delete stem project export record
            repo.saveStemExport("content://a", "Song A", "4-Stem HPSS", "VOCALS", "content://out/v.wav", "v.wav", 120_000L, 3500L)
            val stems = repo.stemProjects.first()
            assertEquals(1, stems.size)
            assertEquals("VOCALS", stems[0].stemLabel)
            repo.deleteStemProject(stems[0].id)
            assertTrue(repo.stemProjects.first().isEmpty())
        } finally {
            db.close()
        }
    }

    // 5. HARMONY ACCURACY, KEY DETECTION, PER-NOTE ERASE & CODEC ROUND-TRIP
    @Test
    fun `detectBestPitchScale distinguishes C Major from relative A Minor`() {
        val cMajorSegs = listOf(
            PitchNoteSegment(0, 0L, 400L, 60f, 0.9f, 0.8f, true), // C4
            PitchNoteSegment(1, 400L, 800L, 64f, 0.9f, 0.7f, true), // E4
            PitchNoteSegment(2, 800L, 1200L, 67f, 0.9f, 0.8f, true), // G4
            PitchNoteSegment(3, 1200L, 1600L, 65f, 0.9f, 0.6f, true), // F4
            PitchNoteSegment(4, 1600L, 2100L, 60f, 0.9f, 0.9f, true) // C4 tonic cadence
        )
        assertEquals(PitchScalePreset.C_MAJOR, com.example.media.detectBestPitchScale(cMajorSegs))

        val aMinorSegs = listOf(
            PitchNoteSegment(0, 0L, 400L, 57f, 0.9f, 0.8f, true), // A3
            PitchNoteSegment(1, 400L, 800L, 60f, 0.9f, 0.7f, true), // C4
            PitchNoteSegment(2, 800L, 1200L, 64f, 0.9f, 0.8f, true), // E4
            PitchNoteSegment(3, 1200L, 1600L, 62f, 0.9f, 0.6f, true), // D4
            PitchNoteSegment(4, 1600L, 2100L, 57f, 0.9f, 0.9f, true) // A3 tonic cadence
        )
        assertEquals(PitchScalePreset.A_MINOR, com.example.media.detectBestPitchScale(aMinorSegs))
    }

    @Test
    fun `diatonic harmony stays strictly inside song scale and muted notes render silent`() = runTest {
        val segs = listOf(
            PitchNoteSegment(0, 0L, 350L, 60f, 0.9f, 0.7f, true), // C4
            PitchNoteSegment(1, 350L, 700L, 62f, 0.9f, 0.7f, true), // D4
            PitchNoteSegment(2, 700L, 1050L, 64f, 0.9f, 0.7f, true), // E4
            PitchNoteSegment(3, 1050L, 1400L, 67f, 0.9f, 0.7f, true) // G4
        )
        val scale = PitchScalePreset.G_MAJOR
        val shifts = com.example.media.VocalHarmonyEngine.generateDiatonicNoteShifts(
            segs,
            scale,
            com.example.media.HarmonyVoiceType.HIGH_THIRD
        )
        segs.forEach { s ->
            val harmMidi = kotlin.math.round(s.detectedMidi + (shifts[s.id] ?: 0f)).toInt()
            val pc = ((harmMidi % 12) + 12) % 12
            assertTrue("Harmony note $harmMidi (pc=$pc) must be inside ${scale.label}", pc in scale.pitchClasses)
        }

        // Verify per-note erase/mute silences middle region completely in renderHarmonyLayerRaw
        val sr = STUDIO_SAMPLE_RATE
        val durFrames = (sr * 1.4).toInt()
        val vocal = ShortArray(durFrames) { i ->
            (sin(2.0 * PI * 440.0 * i / sr) * 16000.0).toInt().toShort()
        }
        val track = com.example.media.VocalHarmonyTrack(
            id = "h_test",
            name = "Harmony +3",
            voiceType = com.example.media.HarmonyVoiceType.HIGH_THIRD,
            noteShifts = shifts,
            mutedNoteIds = setOf(1) // Erase note #1 (350..700 ms)
        )
        val rendered = com.example.media.VocalHarmonyEngine.renderHarmonyLayerRaw(
            monoVocal = vocal,
            leadSegments = segs,
            harmonyTrack = track,
            scale = scale,
            sampleRate = sr
        )
        // Check center of muted note #1 (450..600 ms) is silent
        val startCheck = (sr * 0.45).toInt()
        val endCheck = (sr * 0.60).toInt()
        var maxMutedAmp = 0.0
        for (i in startCheck until endCheck) {
            maxMutedAmp = maxOf(maxMutedAmp, abs(rendered[i]))
        }
        assertTrue("Erased harmony note should be silent, got max amp=$maxMutedAmp", maxMutedAmp < 0.001)

        // Check active note #0 (100..250 ms) is audible
        var maxActiveAmp = 0.0
        for (i in (sr * 0.10).toInt() until (sr * 0.25).toInt()) {
            maxActiveAmp = maxOf(maxActiveAmp, abs(rendered[i]))
        }
        assertTrue("Non-erased harmony note should remain audible, got max amp=$maxActiveAmp", maxActiveAmp > 0.05)

        // Round-trip mutedNoteIds via StudioSessionCodec
        val json = com.example.media.StudioSessionCodec.encodePitchSessionWithHarmonies(
            PitchCorrectionSettings(scale = scale),
            segs,
            listOf(track)
        )
        val decoded = com.example.media.StudioSessionCodec.decodePitchSessionFull(json)
        assertNotNull(decoded)
        assertEquals(setOf(1), decoded!!.harmonies.first().mutedNoteIds)

        // Verify split/merge remapping of mutedNoteIds
        assertEquals(setOf(1, 2), com.example.media.VocalHarmonyEngine.remapMutedIdsOnSplit(setOf(1), 1))
        assertEquals(setOf(2), com.example.media.VocalHarmonyEngine.remapMutedIdsOnSplit(setOf(1), 0))
        assertEquals(setOf(1), com.example.media.VocalHarmonyEngine.remapMutedIdsOnMerge(setOf(1, 2), 1))
        assertEquals(emptySet<Int>(), com.example.media.VocalHarmonyEngine.remapMutedIdsOnMerge(setOf(1), 1))
        assertEquals(setOf(2), com.example.media.VocalHarmonyEngine.remapMutedIdsOnMerge(setOf(3), 1))
    }

    // 6. YOUTUBE ATOM FEED PARSER & INSTANT CACHE
    @Test
    fun `youtube repository parses Atom feed XML and caches videos locally`() {
        val sampleXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/">
              <author><name>Felly Kamalera</name></author>
              <entry>
                <yt:videoId>oeCIQA5QT9I</yt:videoId>
                <yt:channelId>UCBqI8BIKh6Q099XWNxSq_NA</yt:channelId>
                <title>Kolam Susu &amp; Remix</title>
                <published>2026-12-01T10:00:00+00:00</published>
                <media:group>
                  <media:thumbnail url="https://i.ytimg.com/vi/oeCIQA5QT9I/hqdefault.jpg" />
                  <media:description>Deskripsi uji</media:description>
                </media:group>
              </entry>
            </feed>
        """.trimIndent()
        val repo = com.example.core.data.YouTubeRepository()
        val parsed = repo.parseChannelAtomFeed(sampleXml, "UCBqI8BIKh6Q099XWNxSq_NA")
        assertEquals(1, parsed.size)
        assertEquals("oeCIQA5QT9I", parsed[0].id)
        assertEquals("Kolam Susu & Remix", parsed[0].title)
        assertEquals("Felly Kamalera", parsed[0].channelTitle)

        val context = ApplicationProvider.getApplicationContext<Context>()
        repo.saveCachedFeed(context, parsed, "UCBqI8BIKh6Q099XWNxSq_NA")
        val cached = repo.loadCachedFeed(context, "UCBqI8BIKh6Q099XWNxSq_NA")
        assertEquals(1, cached.size)
        assertEquals("oeCIQA5QT9I", cached[0].id)
        assertEquals("Kolam Susu & Remix", cached[0].title)
    }

    @Test
    fun `youtube ytInitialData extractor parses nested videoRenderer search and home results`() {
        val sampleHtml = """
            <html><body><script>
            var ytInitialData = {"contents":{"twoColumnSearchResultsRenderer":{"primaryContents":{"sectionListRenderer":{"contents":[{"itemSectionRenderer":{"contents":[{"videoRenderer":{"videoId":"dQw4w9WgXcQ","title":{"runs":[{"text":"Tutorial Edit Video CapCut"}]},"ownerText":{"runs":[{"text":"Studio Kreator","navigationEndpoint":{"browseEndpoint":{"browseId":"UC123456"}}}]},"lengthText":{"simpleText":"08:12"},"shortViewCountText":{"simpleText":"120 rb x ditonton"},"publishedTimeText":{"simpleText":"2 hari yang lalu"},"thumbnail":{"thumbnails":[{"url":"https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg"}]}}}]}}]}}}}};
            </script></body></html>
        """.trimIndent()
        val repo = com.example.core.data.YouTubeRepository()
        val json = repo.extractYtInitialDataJson(sampleHtml)
        assertNotNull("Expected extracted ytInitialData JSON", json)
        val parsed = repo.parseYtInitialData(json!!, onlyChannels = false)
        assertEquals(1, parsed.size)
        assertEquals("dQw4w9WgXcQ", parsed[0].id)
        assertEquals("Tutorial Edit Video CapCut", parsed[0].title)
        assertEquals("Studio Kreator", parsed[0].channelTitle)
        assertEquals("08:12", parsed[0].durationLabel)
        assertEquals("120 rb", parsed[0].viewCountLabel)
    }

    // 7. AI MUSIC STUDIO DSP, ANALYZER, TUNER, LYRICS & PROJECT STORE
    @Test
    fun `ai music dsp pitch shift preserves length and time stretch changes duration`() {
        val sr = STUDIO_SAMPLE_RATE
        val frames = sr // 1 second
        val pcm = ShortArray(frames * 2) { idx ->
            val i = idx / 2
            (sin(2.0 * PI * 440.0 * i / sr) * 18000.0).toInt().toShort()
        }
        val shifted = com.example.media.AiMusicDspEngine.pitchShiftPreserveTempo(pcm, frames, 4f, 0f, true, sr)
        assertEquals(pcm.size, shifted.size)

        val (faster, fastFrames) = com.example.media.AiMusicDspEngine.timeStretchPreservePitch(pcm, frames, 2.0f)
        assertTrue("2x speed should halve frame count, got $fastFrames", fastFrames in (frames / 2 - 64)..(frames / 2 + 64))
        assertEquals(fastFrames * 2, faster.size)

        val (clickPcm, clickFrames) = com.example.media.AiMusicDspEngine.generateClickTrackPcm(120f, 4, 4, true, false)
        assertEquals(4 * sr, clickFrames)
        assertTrue("Click track should contain audible peaks", clickPcm.any { abs(it.toInt()) > 5000 })
    }

    @Test
    fun `ai music dsp editor transforms and autocorrelation tuner detect A4 and E2`() {
        val sr = STUDIO_SAMPLE_RATE
        val frames = 4096
        val a4 = ShortArray(frames) { i -> (sin(2.0 * PI * 440.0 * i / sr) * 18000.0).toInt().toShort() }
        val rA4 = com.example.media.AiMusicDspEngine.detectPitchHz(a4, frames, sr, 70f, 1050f)
        assertNotNull(rA4)
        assertEquals("A", rA4!!.noteName)
        assertEquals(4, rA4.octave)
        assertTrue("Expected ~440 Hz, got ${rA4.frequencyHz}", abs(rA4.frequencyHz - 440f) < 6f)

        val e2 = ShortArray(frames) { i -> (sin(2.0 * PI * 82.41 * i / sr) * 18000.0).toInt().toShort() }
        val rE2 = com.example.media.AiMusicDspEngine.detectPitchHz(e2, frames, sr, 38f, 400f)
        assertNotNull(rE2)
        assertEquals("E", rE2!!.noteName)
        assertTrue("Expected ~82.4 Hz, got ${rE2.frequencyHz}", abs(rE2.frequencyHz - 82.41f) < 3f)

        val stereo = ShortArray(2000 * 2) { i -> (i / 2).toShort() }
        val (rev, revFrames) = com.example.media.AiMusicDspEngine.applyAudioEdits(
            stereo,
            2000,
            com.example.media.AudioEditState(trimStartFrac = 0.25f, trimEndFrac = 0.75f, reversed = true, normalized = true),
            sr
        )
        assertEquals(1000, revFrames)
        assertTrue("Reversed & normalized buffer should be non-empty", rev.size == 2000 && abs(rev[0].toInt()) > abs(rev[1998].toInt()))
    }

    @Test
    fun `ai music analyzer detects C major chord progression and lyrics SRT round-trips`() {
        val sr = 22050
        val frames = sr * 2
        val cMaj = ShortArray(frames * 2) { idx ->
            val i = idx / 2
            val s = sin(2.0 * PI * 261.63 * i / sr) + sin(2.0 * PI * 329.63 * i / sr) + sin(2.0 * PI * 392.0 * i / sr)
            (s * 7000.0).toInt().toShort()
        }
        val (root, isMinor, conf) = com.example.media.AiMusicAnalyzerEngine.detectKeyFromPcm(cMaj, frames, sr)
        assertEquals(0, root) // C
        assertTrue(!isMinor)
        assertTrue(conf > 0.5f)
        val chords = com.example.media.AiMusicAnalyzerEngine.detectChordProgression(cMaj, frames, sr, root, isMinor)
        assertTrue(chords.isNotEmpty())
        assertEquals("C", chords.first().label)

        val lyrics = listOf(
            com.example.media.LyricLine(1L, 0L, 2500L, "Baris pertama", "Vokal 1"),
            com.example.media.LyricLine(2L, 3000L, 6000L, "Baris kedua", "")
        )
        val srt = com.example.media.AiMusicExportHelper.buildSrtLyrics(lyrics)
        assertTrue(srt.contains("00:00:00,000 --> 00:00:02,500"))
        val reparsed = com.example.media.AiMusicExportHelper.parseImportedLyrics(srt)
        assertEquals(2, reparsed.size)
        assertEquals("[Vokal 1] Baris pertama", reparsed[0].text)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val proj = com.example.media.AiStudioProject(id = "p1", title = "Demo Lagu", sourceUri = "content://x", sourceTitle = "Demo.wav", bpm = 120f, keyLabel = "C Mayor")
        com.example.media.AiMusicStudioStore.upsertProject(context, proj)
        val duped = com.example.media.AiMusicStudioStore.duplicateProject(context, "p1")
        assertEquals(2, duped.size)
        val afterDel = com.example.media.AiMusicStudioStore.deleteProject(context, "p1")
        assertEquals(1, afterDel.size)
    }

    // 8. VIDEO EDITOR STUDIO OVERHAUL, 1M WIND/NOISE REJECTION & CHORD-AWARE HARMONY
    @Test
    fun `video editor studio exposes all 9 sections and 10 template categories`() {
        val sections = com.example.ui.screens.videoeditor.VideoStudioSection.entries
        assertEquals(9, sections.size)
        val templates = com.example.ui.screens.videoeditor.VideoEditorCatalogs.TEMPLATES
        assertEquals(10, templates.size)
        val categories = templates.map { it.category }.toSet()
        assertEquals(10, categories.size)
        assertTrue(com.example.ui.screens.videoeditor.VideoEditorCatalogs.EFFECT_GROUPS.size == 8)
        assertEquals(com.example.media.VocalRecordMode.FAR_1M, com.example.media.VocalRecordMode.entries.first())
    }

    @Test
    fun `pitch correction rejects quiet wind noise while detecting clean C4 vocal`() = runTest {
        val sr = STUDIO_SAMPLE_RATE
        // Simulate low-frequency wind rumble + faint hiss (no clear voiced vocal)
        val windNoise = ShortArray(sr) { i ->
            val rumble = sin(2.0 * PI * 65.0 * i / sr) * 900.0
            val hiss = if (i % 3 == 0) 220.0 else -190.0
            (rumble + hiss).toInt().toShort()
        }
        val noiseSegs = VocalPitchCorrectionEngine.analyzeVocalNotesSegmented(windNoise, sr, adaptiveSyllables = false)
        assertTrue(
            "Wind/hiss should not produce voiced pitch blobs, got ${noiseSegs.count { it.isVoiced }}",
            noiseSegs.none { it.isVoiced }
        )

        // Clean voiced C4 (261.63 Hz) should still be detected accurately
        val c4Vocal = ShortArray(sr) { i ->
            (sin(2.0 * PI * 261.63 * i / sr) * 16000.0).toInt().toShort()
        }
        val vocalSegs = VocalPitchCorrectionEngine.analyzeVocalNotesSegmented(c4Vocal, sr, adaptiveSyllables = false)
        assertTrue("Expected voiced C4 segment", vocalSegs.any { it.isVoiced })
        val firstVoiced = vocalSegs.first { it.isVoiced }
        assertTrue(
            "Expected MIDI ~60.0 (C4), got ${firstVoiced.detectedMidi}",
            abs(firstVoiced.detectedMidi - 60.0f) < 0.35f
        )
    }

    @Test
    fun `chord aware harmony stays consonant against C major backing`() = runTest {
        val sr = STUDIO_SAMPLE_RATE
        val frames = (sr * 1.5).toInt()
        val cMajorStereo = ShortArray(frames * 2) { idx ->
            val i = idx / 2
            val wave = sin(2.0 * PI * 130.81 * i / sr) + // C3
                sin(2.0 * PI * 164.81 * i / sr) + // E3
                sin(2.0 * PI * 196.00 * i / sr)   // G3
            (wave * 6000.0).toInt().toShort()
        }
        val leadSegs = listOf(
            PitchNoteSegment(0, 100L, 600L, 60f, 0.95f, 0.8f, true), // C4
            PitchNoteSegment(1, 650L, 1200L, 64f, 0.95f, 0.8f, true) // E4
        )
        val shifts = com.example.media.VocalHarmonyEngine.generateChordAwareHarmonyShifts(
            leadSegments = leadSegs,
            scale = PitchScalePreset.C_MAJOR,
            voiceType = com.example.media.HarmonyVoiceType.HIGH_THIRD,
            karaokeStereo = cMajorStereo,
            karaokeStartFrame = 0,
            offsetMs = 0,
            sampleRate = sr
        )
        assertEquals(2, shifts.size)
        leadSegs.forEach { seg ->
            val shift = shifts[seg.id] ?: 0f
            val harmMidi = kotlin.math.round(seg.detectedMidi + shift).toInt()
            val leadMidi = kotlin.math.round(seg.detectedMidi).toInt()
            val interval = abs(harmMidi - leadMidi) % 12
            val pc = ((harmMidi % 12) + 12) % 12
            assertTrue("Harmony pc=$pc must remain in C Major", pc in PitchScalePreset.C_MAJOR.pitchClasses)
            assertTrue("Avoid harsh unison/second/tritone interval=$interval", interval !in setOf(1, 2, 6, 11))
        }
    }

    @Test
    fun `video editor color matrix produces finite 20 values and honors BW and warmth`() {
        val identity = com.example.ui.screens.videoeditor.VideoEditorCatalogs.buildColorMatrixValues(0f, 1f, 1f, 0f, "Original")
        assertEquals(20, identity.size)
        assertTrue(identity.all { it.isFinite() })
        assertEquals(1f, identity[0], 0.001f)
        assertEquals(1f, identity[6], 0.001f)
        assertEquals(1f, identity[12], 0.001f)

        val bw = com.example.ui.screens.videoeditor.VideoEditorCatalogs.buildColorMatrixValues(0f, 1f, 1f, 0f, "B&W Contrast")
        assertEquals(0.2126f, bw[0], 0.001f)
        assertEquals(0.7152f, bw[1], 0.001f)
        assertEquals(0.0722f, bw[2], 0.001f)

        val warm = com.example.ui.screens.videoeditor.VideoEditorCatalogs.buildColorMatrixValues(0.2f, 1.1f, 1.0f, 0.8f, "Golden Hour")
        assertTrue("Warmth + Golden Hour should boost red gain above blue gain", warm[0] > warm[12])
    }

    @Test
    fun `ai music dsp and analyzer handle extreme trim, inverted SRT, and oversized frame counts safely`() {
        val pcm = ShortArray(4000 * 2) { idx ->
            val i = idx / 2
            (sin(2.0 * PI * 440.0 * i / 44100.0) * 14000.0).toInt().toShort()
        }
        // Regression: trimStartFrac = 0.99f previously crashed with IllegalArgumentException
        val (edited, editFrames) = com.example.media.AiMusicDspEngine.applyAudioEdits(
            sourcePcm = pcm,
            sourceFrames = 99_999, // intentionally oversized
            state = com.example.media.AudioEditState(trimStartFrac = 0.99f, trimEndFrac = 1.0f),
            sampleRate = 44100
        )
        assertTrue(editFrames > 0 && edited.size == editFrames * 2)

        // Regression: negative keyRoot and oversized totalFrames in chord progression
        val chords = com.example.media.AiMusicAnalyzerEngine.detectChordProgression(pcm, 99_999, 44100, -1, false)
        assertTrue(chords.isNotEmpty())

        // Regression: inverted SRT timestamps clamp endMs >= startMs + 500
        val badSrt = "1\n00:00:05,000 --> 00:00:02,000\nBaris uji\n"
        val parsed = com.example.media.AiMusicExportHelper.parseImportedLyrics(badSrt)
        assertEquals(1, parsed.size)
        assertTrue(parsed[0].endMs >= parsed[0].startMs + 500L)

        // Regression: invalid sample rate in resampleStereo returns input safely
        val (same, sameF) = com.example.media.AiMusicExportHelper.resampleStereo(pcm, 99_999, 0, 44100)
        assertEquals(4000, sameF)
        assertEquals(pcm.size, same.size)
    }

    @Test
    fun `dual stem separator isolates centered vocal from wide music and locks sub bass`() {
        val sr = STUDIO_SAMPLE_RATE
        val frames = sr // 1 second
        val stereo = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            // Centered vocal-band tone (1000 Hz, equal L and R)
            val vocal = sin(2.0 * PI * 1000.0 * t) * 0.42
            // Wide anti-phase stereo music tone (600 Hz, inverted R)
            val music = sin(2.0 * PI * 600.0 * t) * 0.35
            // Centered sub-bass kick/bass (80 Hz, equal L and R — must remain in Music!)
            val subBass = sin(2.0 * PI * 80.0 * t) * 0.30
            stereo[i * 2] = ((vocal + music + subBass) * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            stereo[i * 2 + 1] = ((vocal - music + subBass) * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
        }

        val out = com.example.media.VocalSeparatorEngine.separateDualStemPcm(
            src = stereo,
            requestedFrames = frames,
            sampleRate = sr,
            isStereoSource = true,
            mode = com.example.media.SeparationMode.STUDIO_BALANCED,
            isolationStrength = 0.90f,
            percussionSuppress = 0.40f,
            vocalCleaner = 0f,
            vocalDeReverb = 0f,
            vocalEnhance = 0f
        )

        assertEquals(frames * 2, out.vocalPcm.size)
        assertEquals(frames * 2, out.musicPcm.size)
        assertEquals(64, out.vocalWaveform.size)
        assertEquals(64, out.musicWaveform.size)

        // Check mid-segment energy via correlation with the 1000 Hz vocal, 600 Hz music, and 80 Hz sub-bass
        val start = sr / 4
        val end = (sr * 3) / 4
        var vocInVoc = 0.0; var vocInMus = 0.0
        var sideInVoc = 0.0; var sideInMus = 0.0
        var bassInVoc = 0.0; var bassInMus = 0.0
        var reconErrSq = 0.0; var origSq = 0.0
        for (i in start until end) {
            val t = i.toDouble() / sr
            val refVoc = sin(2.0 * PI * 1000.0 * t)
            val refMus = sin(2.0 * PI * 600.0 * t)
            val refBass = sin(2.0 * PI * 80.0 * t)

            val vL = out.vocalPcm[i * 2] / 32768.0
            val vR = out.vocalPcm[i * 2 + 1] / 32768.0
            val mL = out.musicPcm[i * 2] / 32768.0
            val mR = out.musicPcm[i * 2 + 1] / 32768.0
            val oL = stereo[i * 2] / 32768.0

            val vMid = 0.5 * (vL + vR)
            val vSide = 0.5 * (vL - vR)
            val mMid = 0.5 * (mL + mR)
            val mSide = 0.5 * (mL - mR)

            vocInVoc += vMid * refVoc
            vocInMus += mMid * refVoc
            sideInVoc += vSide * refMus
            sideInMus += mSide * refMus
            bassInVoc += vMid * refBass
            bassInMus += mMid * refBass

            val diff = oL - (vL + mL)
            reconErrSq += diff * diff
            origSq += oL * oL
        }

        assertTrue("Centered 1 kHz vocal should dominate Vocal stem ($vocInVoc vs $vocInMus)", abs(vocInVoc) > abs(vocInMus) * 4.0)
        assertTrue("Wide stereo 600 Hz music should stay in Music stem ($sideInMus vs $sideInVoc)", abs(sideInMus) > abs(sideInVoc) * 10.0)
        assertTrue("Sub-bass 80 Hz must stay locked in Music stem ($bassInMus vs $bassInVoc)", abs(bassInMus) > abs(bassInVoc) * 10.0)
        val relErr = reconErrSq / origSq.coerceAtLeast(1e-9)
        assertTrue("Vocal + Music should reconstruct original closely, relErr=$relErr", relErr < 0.02)

        // Edge case: zero frames and oversized requestedFrames never crash
        val emptyOut = com.example.media.VocalSeparatorEngine.separateDualStemPcm(ShortArray(0), 100, sr, true)
        assertEquals(0, emptyOut.vocalPcm.size)
        val clampedOut = com.example.media.VocalSeparatorEngine.separateDualStemPcm(ShortArray(64), 9999, sr, false)
        assertEquals(64, clampedOut.vocalPcm.size)
    }

    @Test
    fun `dual separation result routes vocal and music stems cleanly`() {
        val v = shortArrayOf(1, 2)
        val m = shortArrayOf(3, 4)
        val o = shortArrayOf(5, 6)
        val res = com.example.media.SeparationResult(
            sourceTitle = "Lagu Uji",
            sourceUri = "content://test/uji.mp3",
            durationMs = 1000L,
            mode = com.example.media.SeparationMode.KARAOKE_PRO,
            isStereoSource = true,
            originalPcm = o,
            vocalPcm = v,
            instrumentalPcm = m,
            totalFrames = 1,
            vocalWaveform = floatArrayOf(0.5f),
            instrumentalWaveform = floatArrayOf(0.5f)
        )
        assertEquals(v, res.pcmFor("vocals"))
        assertEquals(v, res.pcmFor("Vokal"))
        assertEquals(m, res.pcmFor("music"))
        assertEquals(m, res.pcmFor("Musik"))
        assertEquals(o, res.pcmFor("orig"))
    }

    @Test
    fun `capcut motion math interpolates keyframes and applies per-seam transitions`() {
        val kfs = listOf(
            com.example.ui.screens.videoeditor.ClipKeyframe(timeFraction = 0f, zoom = 1.0f, rotationDeg = 0f, opacity = 1.0f),
            com.example.ui.screens.videoeditor.ClipKeyframe(timeFraction = 1f, zoom = 2.0f, rotationDeg = 20f, opacity = 0.5f)
        )
        val mid = com.example.ui.screens.videoeditor.CapCutMotionMath.interpolateKeyframes(kfs, 0.5f)
        assertNotNull(mid)
        assertEquals(1.5f, mid!!.zoom, 0.01f)
        assertEquals(10f, mid.rotationDeg, 0.1f)
        assertEquals(0.75f, mid.opacity, 0.01f)

        val (afterAdd, added) = com.example.ui.screens.videoeditor.CapCutMotionMath.toggleKeyframe(
            kfs, 0.5f, zoom = 1.4f, rotationDeg = 5f, opacity = 0.9f, panX = 0.1f, panY = -0.1f
        )
        assertTrue(added)
        assertEquals(3, afterAdd.size)

        val (afterRemove, removedAdded) = com.example.ui.screens.videoeditor.CapCutMotionMath.toggleKeyframe(
            afterAdd, 0.52f, zoom = 1.4f, rotationDeg = 5f, opacity = 0.9f, panX = 0f, panY = 0f
        )
        assertTrue(!removedAdded)
        assertEquals(2, afterRemove.size)

        val clips = listOf(
            com.example.ui.screens.videoeditor.VideoStudioClip(id = "c1", uri = "content://1", name = "A"),
            com.example.ui.screens.videoeditor.VideoStudioClip(id = "c2", uri = "content://2", name = "B"),
            com.example.ui.screens.videoeditor.VideoStudioClip(id = "c3", uri = "content://3", name = "C")
        )
        val single = com.example.ui.screens.videoeditor.CapCutMotionMath.applyTransition(clips, 0, "Crossfade", 800L, applyAll = false)
        assertEquals("Crossfade", single[0].transitionOut)
        assertEquals(800L, single[0].transitionOutDurationMs)
        assertEquals("Cut", single[1].transitionOut)

        val all = com.example.ui.screens.videoeditor.CapCutMotionMath.applyTransition(clips, 0, "Flash White", 400L, applyAll = true)
        assertEquals("Flash White", all[0].transitionOut)
        assertEquals("Flash White", all[1].transitionOut)
        assertEquals("Cut", all[2].transitionOut) // last clip has no outgoing seam

        val curveMid = com.example.ui.screens.videoeditor.CapCutMotionMath.sampleSpeedCurve(
            com.example.ui.screens.videoeditor.SpeedCurvePreset.HERO, 0.5f
        )
        assertEquals(0.35f, curveMid, 0.01f)
    }

    @Test
    fun `studio project store renames and duplicates drafts cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val draft = com.example.media.StudioProjectState(id = "draft_test_capcut", title = "Awal")
        assertTrue(com.example.media.StudioEditorProjectStore.saveDraft(context, draft))

        assertTrue(com.example.media.StudioEditorProjectStore.renameDraft(context, draft.id, "Proyek CapCut"))
        val renamed = com.example.media.StudioEditorProjectStore.loadDraft(context, draft.id)
        assertNotNull(renamed)
        assertEquals("Proyek CapCut", renamed!!.title)

        val copy = com.example.media.StudioEditorProjectStore.duplicateDraft(context, draft.id)
        assertNotNull(copy)
        assertTrue(copy!!.title.contains("Salinan"))
        assertTrue(copy.id != draft.id)

        // Cleanup
        com.example.media.StudioEditorProjectStore.deleteDraft(context, draft.id)
        com.example.media.StudioEditorProjectStore.deleteDraft(context, copy.id)
    }

    @Test
    fun `youtube webview support parses all link formats and builds direct embed url`() {
        assertEquals("dQw4w9WgXcQ", com.example.ui.screens.sanitizeYouTubeVideoId("dQw4w9WgXcQ"))
        assertEquals(
            "dQw4w9WgXcQ",
            com.example.ui.screens.sanitizeYouTubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=12s")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            com.example.ui.screens.sanitizeYouTubeVideoId("https://youtu.be/dQw4w9WgXcQ?si=abc")
        )
        assertEquals(
            "abc123XYZ09",
            com.example.ui.screens.extractYouTubeVideoId("https://m.youtube.com/shorts/abc123XYZ09")
        )
        assertEquals(
            "live999AAAA",
            com.example.ui.screens.extractYouTubeVideoId("https://www.youtube.com/live/live999AAAA")
        )

        val embedUrl = com.example.ui.screens.buildYouTubeDirectEmbedUrl("https://youtu.be/dQw4w9WgXcQ")
        assertTrue(embedUrl.startsWith("https://www.youtube.com/embed/dQw4w9WgXcQ?"))
        assertTrue(embedUrl.contains("playsinline=1"))
        assertTrue(embedUrl.contains("enablejsapi=1"))
        assertTrue(!embedUrl.contains("youtube-nocookie.com"))
    }

    @Test
    fun `youtube video fix script filters problematic codecs and installs blank video monitor`() {
        val h264Script = com.example.ui.screens.buildYouTubeVideoFixScript(forceH264 = true, isEmbedPage = true)
        assertTrue(h264Script.contains("av01"))
        assertTrue(h264Script.contains("vp9"))
        assertTrue(h264Script.contains("canPlayType"))
        assertTrue(h264Script.contains("MediaSource.isTypeSupported"))
        assertTrue(h264Script.contains("YT_VIDEO_BLANK"))
        assertTrue(h264Script.contains("window.lpSeekBy"))
        assertTrue(h264Script.contains("playsinline"))

        val autoScript = com.example.ui.screens.buildYouTubeVideoFixScript(forceH264 = false, isEmbedPage = false)
        assertTrue(autoScript.contains("/av01|av1/i"))
        assertTrue(!autoScript.contains("vp09|vp9"))
        assertTrue(autoScript.contains("YT_VIDEO_OK"))
    }

    @Test
    fun `formatSpeed rounds raw slider floats cleanly with US decimal format`() {
        assertEquals("1x", com.example.core.util.FormatUtils.formatSpeed(1.0f))
        assertEquals("1.25x", com.example.core.util.FormatUtils.formatSpeed(1.234829f))
        assertEquals("1.5x", com.example.core.util.FormatUtils.formatSpeed(1.49f))
        assertEquals("0.25x", com.example.core.util.FormatUtils.formatSpeed(0.1f))
        assertEquals("4x", com.example.core.util.FormatUtils.formatSpeed(5.0f))
    }
}
