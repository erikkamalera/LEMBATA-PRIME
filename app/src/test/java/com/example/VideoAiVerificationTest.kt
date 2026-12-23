package com.example

import com.example.ai.ExternalJobPhase
import com.example.ai.StoryboardCameraMotion
import com.example.ai.StoryboardVideoRenderer
import com.example.ai.VideoAiLogicRepository
import com.example.ai.VideoAiParsers
import com.example.ai.computeAlignedMp4Dimensions
import com.example.ai.validateExternalBackendUrl
import com.example.media.EditorAspectRatio
import com.google.firebase.ai.type.AspectRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VideoAiVerificationTest {

    @Test
    fun parseVideoPlanJson_parsesScenesAndNormalizesHashtags() {
        val raw = """
            {
              "title": "Sunset Lembata",
              "viralHook": "Pernah lihat laut ungu seperti ini?",
              "caption": "Senja terbaik di ujung timur.",
              "hashtags": ["Lembata", "#WisataNTT", ""],
              "musicMood": "Ambient Chill 92 BPM",
              "scenes": [
                {
                  "title": "Opening Drone",
                  "narration": "Sore itu langit berubah jingga.",
                  "visualPrompt": "Cinematic aerial drone shot over volcanic coast at sunset",
                  "durationSec": 4,
                  "cameraMotion": "zoom_in",
                  "overlayText": "Sunset Lembata"
                },
                {
                  "title": "Waves",
                  "narration": "Ombak tenang memantulkan cahaya.",
                  "visualPrompt": "Calm ocean waves reflecting golden sky",
                  "durationSec": 99,
                  "cameraMotion": "pan_left",
                  "overlayText": "Damai Banget"
                }
              ]
            }
        """.trimIndent()

        val result = VideoAiParsers.parseVideoPlanJson(raw)
        assertTrue(result.isSuccess)
        val plan = result.getOrThrow()
        assertEquals("Sunset Lembata", plan.title)
        assertEquals(listOf("#Lembata", "#WisataNTT"), plan.hashtags)
        assertEquals(2, plan.scenes.size)
        assertEquals(StoryboardCameraMotion.ZOOM_IN, plan.scenes[0].cameraMotion)
        assertEquals(10, plan.scenes[1].durationSec) // clamped to 2..10
        assertEquals(StoryboardCameraMotion.PAN_LEFT, plan.scenes[1].cameraMotion)
    }

    @Test
    fun parseVideoPlanJson_rejectsEmptyScenes() {
        val bad = """{"title":"Kosong","scenes":[]}"""
        assertTrue(VideoAiParsers.parseVideoPlanJson(bad).isFailure)
    }

    @Test
    fun parseTranslatedLinesJson_validatesLines() {
        val ok = """{"translatedLines":["Hello world","Good morning"]}"""
        val res = VideoAiParsers.parseTranslatedLinesJson(ok)
        assertTrue(res.isSuccess)
        assertEquals(listOf("Hello world", "Good morning"), res.getOrThrow())
        assertTrue(VideoAiParsers.parseTranslatedLinesJson("""{"translatedLines":[]}""").isFailure)
    }

    @Test
    fun parseExternalJobJson_handlesAllPhases() {
        val running = """{"jobId":"job_123","provider":"veo","status":"processing","progress":65}"""
        val j1 = VideoAiParsers.parseExternalJobJson(running, "veo").getOrThrow()
        assertEquals("job_123", j1.jobId)
        assertEquals(ExternalJobPhase.PROCESSING, j1.phase)
        assertEquals(65, j1.progressPercent)

        val done = """{"id":"job_456","status":"completed","videoUrl":"https://cdn.example.com/v.mp4"}"""
        val j2 = VideoAiParsers.parseExternalJobJson(done, "runway").getOrThrow()
        assertEquals(ExternalJobPhase.SUCCEEDED, j2.phase)
        assertEquals(100, j2.progressPercent)
        assertEquals("https://cdn.example.com/v.mp4", j2.outputVideoUrl)

        val failed = """{"jobId":"job_789","status":"failed","error":"Quota exceeded"}"""
        val j3 = VideoAiParsers.parseExternalJobJson(failed, "kling").getOrThrow()
        assertEquals(ExternalJobPhase.FAILED, j3.phase)
        assertEquals("Quota exceeded", j3.errorMessage)
    }

    @Test
    fun validateExternalBackendUrl_enforcesHttpsAndHost() {
        assertNotNull(validateExternalBackendUrl(""))
        assertNotNull(validateExternalBackendUrl("http://api.example.com"))
        assertNotNull(validateExternalBackendUrl("https://localhost"))
        assertNotNull(validateExternalBackendUrl("https://bad host.com"))
        assertNull(validateExternalBackendUrl("https://api.lembataprime.app"))
        assertNull(validateExternalBackendUrl("https://proxy.my-studio.io/v1"))
    }

    @Test
    fun computeAlignedMp4Dimensions_areMultiplesOf16() {
        EditorAspectRatio.entries.forEach { r ->
            val (w, h) = computeAlignedMp4Dimensions(r.ratio)
            assertTrue("Width $w not multiple of 16 for ${r.label}", w > 0 && w % 16 == 0)
            assertTrue("Height $h not multiple of 16 for ${r.label}", h > 0 && h % 16 == 0)
        }
    }

    @Test
    fun kenBurnsTransforms_stayBoundedAndSmooth() {
        StoryboardCameraMotion.entries.forEach { motion ->
            val start = StoryboardVideoRenderer.computeKenBurnsTransform(motion, 0f)
            val mid = StoryboardVideoRenderer.computeKenBurnsTransform(motion, 0.5f)
            val end = StoryboardVideoRenderer.computeKenBurnsTransform(motion, 1f)
            assertTrue(start.scale >= 1.0f && mid.scale >= 1.0f && end.scale >= 1.0f)
            assertTrue(kotlin.math.abs(start.panXFrac) <= 0.1f && kotlin.math.abs(end.panXFrac) <= 0.1f)
        }
    }

    @Test
    fun mapToImageAspectRatio_mapsAllEditorRatios() {
        assertEquals(AspectRatio.PORTRAIT_9x16, VideoAiLogicRepository.mapToImageAspectRatio(EditorAspectRatio.TIKTOK_9_16))
        assertEquals(AspectRatio.LANDSCAPE_16x9, VideoAiLogicRepository.mapToImageAspectRatio(EditorAspectRatio.YOUTUBE_16_9))
        assertEquals(AspectRatio.SQUARE_1x1, VideoAiLogicRepository.mapToImageAspectRatio(EditorAspectRatio.INSTAGRAM_1_1))
        assertEquals(AspectRatio.PORTRAIT_3x4, VideoAiLogicRepository.mapToImageAspectRatio(EditorAspectRatio.PORTRAIT_4_5))
    }
}
