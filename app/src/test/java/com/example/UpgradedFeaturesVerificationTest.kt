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
        assertTrue(embedUrl.contains("origin=https://www.youtube.com"))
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
        assertTrue(h264Script.contains("window.lpAutoStart"))
        assertTrue(h264Script.contains("window.lpToggleFullscreen"))
        assertTrue(h264Script.contains("__lpLastHref"))
        assertTrue(h264Script.contains("playsinline"))
        assertTrue(!h264Script.contains("translateZ(0)"))

        val pinnedWatchScript = com.example.ui.screens.buildYouTubeVideoFixScript(
            forceH264 = true,
            isEmbedPage = false,
            pinWatchPlayer = true
        )
        assertTrue(pinnedWatchScript.contains("position: fixed !important"))
        assertTrue(pinnedWatchScript.contains("ytm-mobile-topbar-renderer"))
        assertTrue(pinnedWatchScript.contains("ytm-player-error-message-renderer"))
        assertTrue(!pinnedWatchScript.contains("translateZ(0)"))

        val autoScript = com.example.ui.screens.buildYouTubeVideoFixScript(forceH264 = false, isEmbedPage = false)
        assertTrue(autoScript.contains("/av01|av1/i"))
        assertTrue(!autoScript.contains("vp09|vp9"))
        assertTrue(autoScript.contains("YT_VIDEO_OK"))
        assertTrue(!autoScript.contains("position: fixed !important"))
    }

    @Test
    fun `formatSpeed rounds raw slider floats cleanly with US decimal format`() {
        assertEquals("1x", com.example.core.util.FormatUtils.formatSpeed(1.0f))
        assertEquals("1.25x", com.example.core.util.FormatUtils.formatSpeed(1.234829f))
        assertEquals("1.5x", com.example.core.util.FormatUtils.formatSpeed(1.49f))
        assertEquals("0.25x", com.example.core.util.FormatUtils.formatSpeed(0.1f))
        assertEquals("4x", com.example.core.util.FormatUtils.formatSpeed(5.0f))
    }

    @Test
    fun `formatDate uses Indonesian locale consistently and handles zero epoch`() {
        assertEquals("-", com.example.core.util.FormatUtils.formatDate(0L))
        assertEquals("-", com.example.core.util.FormatUtils.formatDateTime(-5L))
        val prevLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            // 2026-12-30T12:00:00Z -> Indonesian December ("Des")
            val formatted = com.example.core.util.FormatUtils.formatDate(1798632000_000L)
            assertTrue("Expected Indonesian month abbreviation 'Des' in '$formatted'", formatted.contains("Des"))
            assertTrue("Expected year 2026 in '$formatted'", formatted.contains("2026"))
        } finally {
            Locale.setDefault(prevLocale)
        }
    }

    @Test
    fun `remapNoteShiftsOnMerge handles single-sided and paired shifts safely`() {
        val onlySecond = com.example.media.VocalHarmonyEngine.remapNoteShiftsOnMerge(
            shifts = mapOf(2 to 1.5f, 4 to -0.5f),
            mergeIndex = 1
        )
        assertEquals(1.5f, onlySecond[1] ?: Float.NaN, 0.001f)
        assertEquals(-0.5f, onlySecond[3] ?: Float.NaN, 0.001f)

        val both = com.example.media.VocalHarmonyEngine.remapNoteShiftsOnMerge(
            shifts = mapOf(1 to 1.0f, 2 to 3.0f),
            mergeIndex = 1
        )
        assertEquals(2.0f, both[1] ?: Float.NaN, 0.001f)
        assertEquals(1, both.size)

        val onlyFirst = com.example.media.VocalHarmonyEngine.remapNoteShiftsOnMerge(
            shifts = mapOf(1 to -2.0f),
            mergeIndex = 1
        )
        assertEquals(-2.0f, onlyFirst[1] ?: Float.NaN, 0.001f)
    }

    @Test
    fun `studio editor parses SRT subtitles and splits auto captions cleanly`() {
        val sampleSrt = """
            1
            00:00:01,000 --> 00:00:03,500
            Baris satu
            lanjut baris dua

            2
            00:00:05.000 --> 00:00:02.000
            Timestamp terbalik

            3
            tidak valid
        """.trimIndent()
        val parsed = com.example.media.StudioEditorProjectStore.parseSrtSubtitles(sampleSrt)
        assertEquals(2, parsed.size)
        assertEquals("Baris satu lanjut baris dua", parsed[0].text)
        assertEquals(1000L, parsed[0].startMs)
        assertEquals(3500L, parsed[0].endMs)
        assertTrue("Inverted SRT endMs must be clamped >= startMs + 500", parsed[1].endMs >= parsed[1].startMs + 500L)

        val autoEmpty = com.example.media.StudioEditorProjectStore.generateAutoCaptionsFromScript("   ", 5000L)
        assertTrue(autoEmpty.isEmpty())

        val autoCaptions = com.example.media.StudioEditorProjectStore.generateAutoCaptionsFromScript(
            "Halo semua. Selamat datang di studio!",
            6000L
        )
        assertEquals(2, autoCaptions.size)
        assertEquals(0L, autoCaptions[0].startMs)
        assertEquals(6000L, autoCaptions[1].endMs)
        assertTrue(autoCaptions[0].endMs > autoCaptions[0].startMs)
    }

    @Test
    fun `music player state defaults cleanly with null error`() {
        val state = com.example.media.MusicPlayerState()
        assertNull(state.errorMessage)
        assertEquals(0L, state.durationMs)
        assertEquals(1.0f, state.playbackSpeed, 0.001f)
    }

    @Test
    fun `audio effects scales asymmetric hardware EQ ranges accurately and clamps bounds`() {
        assertEquals(1200.toShort(), com.example.media.AudioEffectsEngine.computeScaledBandLevel(1.0f, -1500, 1200))
        assertEquals(600.toShort(), com.example.media.AudioEffectsEngine.computeScaledBandLevel(0.5f, -1500, 1200))
        assertEquals((-1500).toShort(), com.example.media.AudioEffectsEngine.computeScaledBandLevel(-1.0f, -1500, 1200))
        assertEquals((-750).toShort(), com.example.media.AudioEffectsEngine.computeScaledBandLevel(-0.5f, -1500, 1200))
        assertEquals(0.toShort(), com.example.media.AudioEffectsEngine.computeScaledBandLevel(0.0f, -1500, 1200))
        assertEquals(1200.toShort(), com.example.media.AudioEffectsEngine.computeScaledBandLevel(2.5f, -1500, 1200))
        assertEquals((-1500).toShort(), com.example.media.AudioEffectsEngine.computeScaledBandLevel(-2.5f, -1500, 1200))
    }

    @Test
    fun `storyboard ken burns transform eases smoothly across all camera motions`() {
        val zoomInStart = com.example.ai.StoryboardVideoRenderer.computeKenBurnsTransform(
            com.example.ai.StoryboardCameraMotion.ZOOM_IN, -0.5f
        )
        val zoomInEnd = com.example.ai.StoryboardVideoRenderer.computeKenBurnsTransform(
            com.example.ai.StoryboardCameraMotion.ZOOM_IN, 1.5f
        )
        assertEquals(1.0f, zoomInStart.scale, 0.001f)
        assertEquals(1.14f, zoomInEnd.scale, 0.001f)

        val panLeftMid = com.example.ai.StoryboardVideoRenderer.computeKenBurnsTransform(
            com.example.ai.StoryboardCameraMotion.PAN_LEFT, 0.5f
        )
        assertEquals(0f, panLeftMid.panXFrac, 0.001f)
    }

    @Test
    fun `vocal focus strictly rejects panned guitar, wide stereo music, sub bass, and cymbals`() {
        val sr = STUDIO_SAMPLE_RATE
        val frames = sr // 1 second
        val stereo = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            val vocal = sin(2.0 * PI * 1000.0 * t) * 0.40
            // Panned guitar (75% Left, 25% Right) inside vocal band (1450 Hz)
            val panned = sin(2.0 * PI * 1450.0 * t) * 0.36
            // Wide anti-phase stereo pad (600 Hz)
            val wide = sin(2.0 * PI * 600.0 * t) * 0.30
            // Centered sub-bass (90 Hz)
            val bass = sin(2.0 * PI * 90.0 * t) * 0.28
            // Centered hi-hat/cymbal treble (9200 Hz)
            val cymbal = sin(2.0 * PI * 9200.0 * t) * 0.22
            val l = vocal + panned * 0.75 + wide + bass + cymbal
            val r = vocal + panned * 0.25 - wide + bass + cymbal
            stereo[i * 2] = (l * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            stereo[i * 2 + 1] = (r * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
        }

        val out = com.example.media.VocalSeparatorEngine.separateDualStemPcm(
            src = stereo,
            requestedFrames = frames,
            sampleRate = sr,
            isStereoSource = true,
            mode = com.example.media.SeparationMode.VOCAL_FOCUS,
            isolationStrength = 0.96f,
            percussionSuppress = 0.88f,
            vocalCleaner = 0f,
            vocalDeReverb = 0f,
            vocalEnhance = 0f
        )

        val start = sr / 4
        val end = (sr * 3) / 4
        var vocInVoc = 0.0; var pannedInVoc = 0.0
        var wideInVoc = 0.0; var bassInVoc = 0.0; var cymbalInVoc = 0.0
        for (i in start until end) {
            val t = i.toDouble() / sr
            val vL = out.vocalPcm[i * 2] / 32768.0
            val vR = out.vocalPcm[i * 2 + 1] / 32768.0
            val vMid = 0.5 * (vL + vR)
            val vSide = 0.5 * (vL - vR)
            vocInVoc += vMid * sin(2.0 * PI * 1000.0 * t)
            pannedInVoc += vMid * sin(2.0 * PI * 1450.0 * t)
            wideInVoc += vSide * sin(2.0 * PI * 600.0 * t)
            bassInVoc += vMid * sin(2.0 * PI * 90.0 * t)
            cymbalInVoc += vMid * sin(2.0 * PI * 9200.0 * t)
        }

        assertTrue("Centered vocal should be strongly preserved ($vocInVoc)", abs(vocInVoc) > 1000.0)
        assertTrue("Panned 1450 Hz guitar must be rejected from Vocal ($pannedInVoc vs $vocInVoc)", abs(pannedInVoc) < abs(vocInVoc) * 0.03)
        assertTrue("Wide stereo 600 Hz music must be zeroed from Vocal ($wideInVoc vs $vocInVoc)", abs(wideInVoc) < abs(vocInVoc) * 0.01)
        assertTrue("Sub-bass 90 Hz must be locked out of Vocal ($bassInVoc vs $vocInVoc)", abs(bassInVoc) < abs(vocInVoc) * 0.02)
        assertTrue("Cymbal 9.2 kHz must be rejected from Vocal ($cymbalInVoc vs $vocInVoc)", abs(cymbalInVoc) < abs(vocInVoc) * 0.02)
    }

    @Test
    fun `tempo detector accurately resolves bpm across multiple tempos`() {
        val sr = 22050
        val durationSec = 14
        val totalFrames = sr * durationSec
        val targetBpms = listOf(78f, 100f, 120f, 128f, 138f, 174f)

        for (target in targetBpms) {
            val pcm = ShortArray(totalFrames * 2)
            val beatPeriodSec = 60.0 / target
            var beatIdx = 0
            while (beatIdx * beatPeriodSec < durationSec) {
                val startFrame = (beatIdx * beatPeriodSec * sr).toInt()
                val isKick = (beatIdx % 2 == 0) || target >= 120f
                val len = (sr * 0.09).toInt()
                for (k in 0 until len) {
                    val f = startFrame + k
                    if (f >= totalFrames) break
                    val t = k.toDouble() / sr
                    val env = kotlin.math.exp(-t / (if (isKick) 0.028 else 0.018))
                    val freq = if (isKick) 68.0 + 95.0 * kotlin.math.exp(-t / 0.012) else 220.0 + (k % 17) * 55.0
                    val sample = (sin(2.0 * PI * freq * t) * env * 0.72 * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                    pcm[f * 2] = sample
                    pcm[f * 2 + 1] = sample
                }
                beatIdx++
            }
            val res = com.example.media.TempoDetectorEngine.analyzeFromPcm(
                pcm = pcm,
                totalFrames = totalFrames,
                sampleRate = sr,
                isStereo = false,
                title = "Test $target BPM"
            ).getOrThrow()

            val diff = abs(res.bpm - target)
            assertTrue("Expected ~${target} BPM, got ${res.bpm} BPM (diff=$diff)", diff <= 1.2f)
        }
    }

    @Test
    fun `music analyzer distinguishes relative major vs minor using bass roots and handles 432hz tuning`() {
        val sr = 22050
        // 1. A Minor progression with real bass roots (Am -> F -> Dm -> Em)
        val segFrames = sr * 2
        val aMinorPcm = ShortArray(segFrames * 4 * 2)
        val prog = listOf(
            doubleArrayOf(110.0, 220.0, 261.63, 329.63), // Am (A2 bass)
            doubleArrayOf(87.31, 174.61, 220.0, 261.63), // F (F2 bass)
            doubleArrayOf(73.42, 146.83, 220.0, 293.66), // Dm (D2 bass)
            doubleArrayOf(82.41, 164.81, 246.94, 329.63) // Em (E2 bass)
        )
        for (cIdx in prog.indices) {
            val freqs = prog[cIdx]
            val base = cIdx * segFrames
            for (k in 0 until segFrames) {
                val t = k.toDouble() / sr
                var s = 0.0
                for (fIdx in freqs.indices) {
                    val gain = if (fIdx == 0) 0.45 else 0.18
                    s += sin(2.0 * PI * freqs[fIdx] * t) * gain
                }
                val v = (s * 28000.0).toInt().coerceIn(-32768, 32767).toShort()
                aMinorPcm[(base + k) * 2] = v
                aMinorPcm[(base + k) * 2 + 1] = v
            }
        }
        val (amRoot, amMinor, _) = com.example.media.AiMusicAnalyzerEngine.detectKeyFromPcm(aMinorPcm, segFrames * 4, sr)
        assertEquals("Expected A Minor root (9), got $amRoot (isMinor=$amMinor)", 9, amRoot)
        assertTrue("Expected A Minor (isMinor=true)", amMinor)

        // 2. G Major tuned to A4 = 432 Hz (-31.8 cents)
        val ratio = 432.0 / 440.0
        val gMajFrames = sr * 4
        val gMaj432 = ShortArray(gMajFrames * 2)
        val gFreqs = doubleArrayOf(98.0 * ratio, 196.0 * ratio, 246.94 * ratio, 293.66 * ratio)
        for (k in 0 until gMajFrames) {
            val t = k.toDouble() / sr
            var s = 0.0
            for (fIdx in gFreqs.indices) s += sin(2.0 * PI * gFreqs[fIdx] * t) * (if (fIdx == 0) 0.42 else 0.19)
            val v = (s * 28000.0).toInt().coerceIn(-32768, 32767).toShort()
            gMaj432[k * 2] = v
            gMaj432[k * 2 + 1] = v
        }
        val (gRoot, gMinor, gConf) = com.example.media.AiMusicAnalyzerEngine.detectKeyFromPcm(gMaj432, gMajFrames, sr)
        assertEquals("Expected G Major root (7) at 432 Hz, got $gRoot (isMinor=$gMinor)", 7, gRoot)
        assertTrue("Expected Major mode at 432 Hz", !gMinor)
        assertTrue("Expected solid confidence at 432 Hz, got $gConf", gConf > 0.5f)
    }

    @Test
    fun `tempo detector survives loud outlier spikes and detects 3-4 waltz meter`() {
        val sr = 22050
        val durationSec = 16
        val totalFrames = sr * durationSec

        // 1. 112 BPM track with a massive full-scale glitch/crash outlier spike
        val pcm112 = ShortArray(totalFrames * 2)
        val p112 = 60.0 / 112.0
        var idx = 0
        while (idx * p112 < durationSec) {
            val sf = (idx * p112 * sr).toInt()
            val len = (sr * 0.08).toInt()
            for (k in 0 until len) {
                val f = sf + k
                if (f >= totalFrames) break
                val t = k.toDouble() / sr
                val env = kotlin.math.exp(-t / 0.025)
                val v = (sin(2.0 * PI * 72.0 * t) * env * 0.35 * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                pcm112[f * 2] = v
                pcm112[f * 2 + 1] = v
            }
            idx++
        }
        // Inject 100% full-scale crash outlier spike midway
        for (k in 0 until 120) {
            val f = sr * 7 + k
            val v = if (k % 2 == 0) Short.MAX_VALUE else Short.MIN_VALUE
            pcm112[f * 2] = v
            pcm112[f * 2 + 1] = v
        }
        val res112 = com.example.media.TempoDetectorEngine.analyzeFromPcm(pcm112, totalFrames, sr, false).getOrThrow()
        assertTrue("Expected ~112 BPM despite outlier spike, got ${res112.bpm}", abs(res112.bpm - 112f) <= 1.2f)

        // 2. 108 BPM 3/4 Waltz (strong accent on beat 1, lighter on beats 2 and 3)
        val pcmWaltz = ShortArray(totalFrames * 2)
        val p108 = 60.0 / 108.0
        idx = 0
        while (idx * p108 < durationSec) {
            val sf = (idx * p108 * sr).toInt()
            val isDownbeat = (idx % 3 == 0)
            val amp = if (isDownbeat) 0.90 else 0.28
            val len = (sr * 0.08).toInt()
            for (k in 0 until len) {
                val f = sf + k
                if (f >= totalFrames) break
                val t = k.toDouble() / sr
                val env = kotlin.math.exp(-t / (if (isDownbeat) 0.032 else 0.015))
                val freq = if (isDownbeat) 65.0 + 90.0 * kotlin.math.exp(-t / 0.012) else 260.0
                val v = (sin(2.0 * PI * freq * t) * env * amp * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                pcmWaltz[f * 2] = v
                pcmWaltz[f * 2 + 1] = v
            }
            idx++
        }
        val resWaltz = com.example.media.TempoDetectorEngine.analyzeFromPcm(pcmWaltz, totalFrames, sr, false).getOrThrow()
        assertTrue("Expected ~108 BPM waltz, got ${resWaltz.bpm}", abs(resWaltz.bpm - 108f) <= 1.2f)
        assertEquals("Expected 3/4 waltz meter", "3/4", resWaltz.timeSignature)
    }

    @Test
    fun `vocal focus attenuates centered broadband noise bursts relative to clean vocal`() {
        val sr = STUDIO_SAMPLE_RATE
        val frames = sr
        val stereo = ShortArray(frames * 2)
        val rng = java.util.Random(42L)
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            val vocal = if (i in sr / 2 until frames) sin(2.0 * PI * 880.0 * t) * 0.42 else 0.0
            // Broadband centered snare-like noise bursts during the first half (vocal silent)
            val isBurst = i in (sr / 8 until sr / 8 + sr / 20) || i in (sr / 3 until sr / 3 + sr / 20)
            val noise = if (isBurst) (rng.nextDouble() * 2.0 - 1.0) * 0.35 else 0.0
            val v = ((vocal + noise) * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            stereo[i * 2] = v
            stereo[i * 2 + 1] = v
        }

        val out = com.example.media.VocalSeparatorEngine.separateDualStemPcm(
            src = stereo,
            requestedFrames = frames,
            sampleRate = sr,
            isStereoSource = true,
            mode = com.example.media.SeparationMode.VOCAL_FOCUS,
            isolationStrength = 0.96f,
            percussionSuppress = 0.92f,
            vocalCleaner = 0.60f,
            vocalDeReverb = 0.50f,
            vocalEnhance = 0f
        )

        var noiseOrigSq = 0.0; var noiseVocSq = 0.0
        for (i in (sr / 8) until (sr / 8 + sr / 20)) {
            val o = stereo[i * 2] / 32768.0
            val v = out.vocalPcm[i * 2] / 32768.0
            noiseOrigSq += o * o
            noiseVocSq += v * v
        }
        var vocSq = 0.0
        for (i in (sr * 5 / 8) until (sr * 7 / 8)) {
            val v = out.vocalPcm[i * 2] / 32768.0
            vocSq += v * v
        }
        val noiseRmsRatio = kotlin.math.sqrt(noiseVocSq / noiseOrigSq.coerceAtLeast(1e-9))
        assertTrue("Vocal must remain strong (${kotlin.math.sqrt(vocSq)})", vocSq > 100.0)
        assertTrue("Broadband snare burst must be strongly attenuated in Vocal stem (ratio=$noiseRmsRatio)", noiseRmsRatio < 0.12)
    }

    @Test
    fun `music analyzer detects harmonic minor key with dominant E major chord`() {
        val sr = 22050
        val segFrames = sr * 2
        val pcm = ShortArray(segFrames * 4 * 2)
        // Am -> Dm -> E (harmonic minor dominant w/ G#!) -> Am
        val prog = listOf(
            doubleArrayOf(110.0, 220.0, 261.63, 329.63), // Am
            doubleArrayOf(73.42, 146.83, 220.0, 293.66), // Dm
            doubleArrayOf(82.41, 164.81, 207.65, 246.94), // E major (G# leading tone)
            doubleArrayOf(110.0, 220.0, 261.63, 329.63)  // Am
        )
        for (cIdx in prog.indices) {
            val freqs = prog[cIdx]
            val base = cIdx * segFrames
            for (k in 0 until segFrames) {
                val t = k.toDouble() / sr
                var s = 0.0
                for (fIdx in freqs.indices) {
                    s += sin(2.0 * PI * freqs[fIdx] * t) * (if (fIdx == 0) 0.46 else 0.18)
                }
                val v = (s * 28000.0).toInt().coerceIn(-32768, 32767).toShort()
                pcm[(base + k) * 2] = v
                pcm[(base + k) * 2 + 1] = v
            }
        }
        val (root, isMinor, conf) = com.example.media.AiMusicAnalyzerEngine.detectKeyFromPcm(pcm, segFrames * 4, sr)
        assertEquals("Expected A Minor (9), got $root (isMinor=$isMinor)", 9, root)
        assertTrue("Expected minor mode", isMinor)
        assertTrue("Expected solid confidence, got $conf", conf > 0.5f)
        val chords = com.example.media.AiMusicAnalyzerEngine.detectChordProgression(pcm, segFrames * 4, sr, root, isMinor)
        assertTrue("Expected at least 3 distinct chords, got ${chords.map { it.label }}", chords.size >= 3)
        assertEquals("Am", chords.first().label)
    }

    @Test
    fun `tempo detector computes accurate non integer bpm and firstBeatMs bounds`() = runTest {
        val sr = 22050
        val seconds = 16
        val totalFrames = sr * seconds
        val pcm = ShortArray(totalFrames * 2)
        val targetBpm = 128.5
        val periodSec = 60.0 / targetBpm
        val offsetSec = 0.21
        var tBeat = offsetSec
        while (tBeat < seconds - 0.1) {
            val start = (tBeat * sr).toInt()
            val len = minOf(totalFrames - start, (sr * 0.09).toInt())
            for (k in 0 until len) {
                val t = k.toDouble() / sr
                val env = kotlin.math.exp(-t * 34.0)
                val kick = sin(2.0 * PI * (60.0 + 95.0 * kotlin.math.exp(-t * 48.0)) * t) * env * 0.85
                val v = (kick * 28000.0).toInt().coerceIn(-32768, 32767).toShort()
                pcm[(start + k) * 2] = v
                pcm[(start + k) * 2 + 1] = v
            }
            tBeat += periodSec
        }
        val res = com.example.media.TempoDetectorEngine.analyzeFromPcm(
            uriString = "test://128_5",
            title = "NonIntBpm",
            pcm = pcm,
            totalFrames = totalFrames,
            sampleRate = sr,
            isStereo = true
        ).getOrThrow()
        assertTrue("Expected ~128.5 BPM, got ${res.bpm}", abs(res.bpm - 128.5f) < 1.2f)
        val periodMs = (60_000.0 / res.bpm.toDouble()).toLong()
        assertTrue("firstBeatMs=${res.firstBeatMs} must be within 0..$periodMs", res.firstBeatMs in 0L..periodMs)
    }

    @Test
    fun `music analyzer fallback chroma keeps key accurate in noisy dense mix`() {
        val sr = 22050
        val totalFrames = sr * 8
        val pcm = ShortArray(totalFrames * 2)
        val rng = java.util.Random(77L)
        // C Major triad buried under steady dense noise (low crest factor)
        val freqs = doubleArrayOf(130.81, 261.63, 329.63, 392.00)
        for (i in 0 until totalFrames) {
            val t = i.toDouble() / sr
            var sig = 0.0
            for (idx in freqs.indices) {
                sig += sin(2.0 * PI * freqs[idx] * t) * (if (idx == 0) 0.22 else 0.14)
            }
            val noise = (rng.nextDouble() * 2.0 - 1.0) * 0.32
            val v = ((sig + noise) * 26000.0).toInt().coerceIn(-32768, 32767).toShort()
            pcm[i * 2] = v
            pcm[i * 2 + 1] = v
        }
        val summary = com.example.media.AiMusicAnalyzerEngine.computeSharpChromas(pcm, totalFrames, sr)
        assertTrue("Fallback or active windows must be non-empty", summary.activeWindows >= 4)
        val (root, isMinor, _) = com.example.media.AiMusicAnalyzerEngine.detectKeyFromPcm(pcm, totalFrames, sr)
        assertEquals("Expected C Major (0), got $root (isMinor=$isMinor)", 0, root)
        assertTrue("Expected major mode", !isMinor)
    }

    @Test
    fun `four stem separator isolates centered vocal and rejects panned guitar and bass`() = runTest {
        val sr = STUDIO_SAMPLE_RATE
        val frames = sr
        val stereo = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            val vocal = sin(2.0 * PI * 980.0 * t) * 0.42
            val bass = sin(2.0 * PI * 85.0 * t) * 0.35
            val pannedGuitar = sin(2.0 * PI * 1450.0 * t) * 0.35
            val l = ((vocal + bass + pannedGuitar) * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            val r = ((vocal + bass) * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            stereo[i * 2] = l
            stereo[i * 2 + 1] = r
        }
        val decoded = com.example.media.DecodedAudioTrack(
            uri = "test://4stem",
            title = "FourStemTest",
            sampleRate = sr,
            totalFrames = frames,
            pcm = stereo,
            waveform = FloatArray(16) { 0.5f },
            isStereoSource = true
        )
        val res = com.example.media.separate4StemPcm(
            decoded = decoded,
            isolationStrength = 0.96f,
            vocalCleaner = 0.58f,
            vocalDeReverb = 0.48f,
            vocalEnhance = 0.0f
        ).getOrThrow()

        // Measure 980 Hz (vocal), 85 Hz (bass), and 1450 Hz (panned guitar) in Vocals stem (middle 0.5s)
        val start = sr / 4
        val len = sr / 2
        fun goertzelMag(pcm: ShortArray, ch: Int, hz: Double): Double {
            val c = 2.0 * kotlin.math.cos(2.0 * PI * hz / sr)
            var s1 = 0.0; var s2 = 0.0
            for (k in 0 until len) {
                val x = pcm[(start + k) * 2 + ch] / 32768.0
                val s0 = x + c * s1 - s2
                s2 = s1; s1 = s0
            }
            return kotlin.math.sqrt(kotlin.math.max(0.0, s1 * s1 + s2 * s2 - c * s1 * s2))
        }
        val vocIn = goertzelMag(stereo, 0, 980.0)
        val vocOut = goertzelMag(res.vocalsPcm, 0, 980.0)
        val bassIn = goertzelMag(stereo, 0, 85.0)
        val bassOut = goertzelMag(res.vocalsPcm, 0, 85.0)
        val gtrIn = goertzelMag(stereo, 0, 1450.0)
        val gtrOut = goertzelMag(res.vocalsPcm, 0, 1450.0)

        assertTrue("Vocal must stay strong in 4-stem Vocals (ratio=${vocOut / vocIn})", vocOut / vocIn > 0.65)
        assertTrue("Sub bass must be crushed in 4-stem Vocals (ratio=${bassOut / bassIn})", bassOut / bassIn < 0.05)
        assertTrue("Panned guitar must be crushed in 4-stem Vocals (ratio=${gtrOut / gtrIn})", gtrOut / gtrIn < 0.08)
    }
}
