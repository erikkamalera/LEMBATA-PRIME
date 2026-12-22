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
}
