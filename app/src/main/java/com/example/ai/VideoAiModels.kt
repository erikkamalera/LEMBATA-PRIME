package com.example.ai

import android.graphics.Bitmap
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Camera motion preset for on-device Ken Burns storyboard rendering. */
enum class StoryboardCameraMotion(val label: String, val key: String) {
    ZOOM_IN("Zoom In", "zoom_in"),
    ZOOM_OUT("Zoom Out", "zoom_out"),
    PAN_LEFT("Pan Kiri", "pan_left"),
    PAN_RIGHT("Pan Kanan", "pan_right"),
    STATIC_SOFT("Halus", "static_soft");

    companion object {
        fun fromKey(raw: String?): StoryboardCameraMotion = when (raw?.trim()?.lowercase()) {
            "zoom_in", "zoom in" -> ZOOM_IN
            "zoom_out", "zoom out" -> ZOOM_OUT
            "pan_left", "pan left" -> PAN_LEFT
            "pan_right", "pan right" -> PAN_RIGHT
            else -> STATIC_SOFT
        }
    }
}

data class AiStoryboardScene(
    val id: String = UUID.randomUUID().toString(),
    val index: Int,
    val title: String,
    val narration: String,
    val visualPrompt: String,
    val durationSec: Int,
    val cameraMotion: StoryboardCameraMotion,
    val overlayText: String,
    val generatedBitmap: Bitmap? = null,
    val savedImageUri: String? = null,
    val isGeneratingImage: Boolean = false,
    val imageError: String? = null
)

data class AiVideoPlan(
    val title: String,
    val viralHook: String,
    val caption: String,
    val hashtags: List<String>,
    val musicMood: String,
    val scenes: List<AiStoryboardScene>
)

sealed interface AiPlanUiState {
    data object Idle : AiPlanUiState
    data object Loading : AiPlanUiState
    data class Streaming(val partialText: String) : AiPlanUiState
    data class Success(val plan: AiVideoPlan) : AiPlanUiState
    data class Error(val message: String) : AiPlanUiState
}

sealed interface AiImageUiState {
    data object Idle : AiImageUiState
    data object Loading : AiImageUiState
    data class Success(val bitmap: Bitmap, val savedUri: Uri?, val prompt: String) : AiImageUiState
    data class Error(val message: String) : AiImageUiState
}

sealed interface AiTranslateUiState {
    data object Idle : AiTranslateUiState
    data object Loading : AiTranslateUiState
    data class Success(val targetLanguage: String, val lines: List<String>) : AiTranslateUiState
    data class Error(val message: String) : AiTranslateUiState
}

sealed interface AiRenderMp4UiState {
    data object Idle : AiRenderMp4UiState
    data class Rendering(val progress: Float, val statusLabel: String) : AiRenderMp4UiState
    data class Success(val uri: Uri, val fileName: String, val durationMs: Long, val sceneCount: Int) : AiRenderMp4UiState
    data class Error(val message: String) : AiRenderMp4UiState
}

/** Supported Stage 2 external full-motion AI video providers (via user-owned HTTPS proxy backend). */
enum class ExternalVideoProvider(val id: String, val displayName: String, val note: String) {
    GOOGLE_VEO("veo", "Google Veo (Vertex AI)", "Video gerak penuh 5–8 detik dengan kualitas sinematik"),
    RUNWAY("runway", "Runway Gen-4", "Text-to-Video & Image-to-Video dengan kontrol kamera"),
    KLING("kling", "Kling AI", "Gerakan manusia & tren Reels/TikTok dinamis"),
    REPLICATE("replicate", "Replicate Open Models", "Akses fleksibel model video open-source"),
    CUSTOM("custom", "Proxy Kustom", "Endpoint server HTTPS milik Anda sendiri")
}

data class ExternalVideoBackendConfig(
    val provider: ExternalVideoProvider = ExternalVideoProvider.GOOGLE_VEO,
    val baseUrl: String = "",
    val bearerToken: String = ""
) {
    val isConfigured: Boolean get() = validateExternalBackendUrl(baseUrl) == null
}

enum class ExternalJobPhase {
    QUEUED, PROCESSING, SUCCEEDED, FAILED, UNKNOWN
}

data class ExternalVideoJob(
    val jobId: String,
    val provider: String,
    val phase: ExternalJobPhase,
    val progressPercent: Int,
    val outputVideoUrl: String? = null,
    val errorMessage: String? = null
)

sealed interface ExternalVideoUiState {
    data object Idle : ExternalVideoUiState
    data class Submitting(val providerName: String) : ExternalVideoUiState
    data class Polling(val job: ExternalVideoJob) : ExternalVideoUiState
    data class Downloading(val jobId: String) : ExternalVideoUiState
    data class Completed(val uri: Uri, val fileName: String, val jobId: String) : ExternalVideoUiState
    data class Error(val message: String) : ExternalVideoUiState
}

/**
 * Pure Kotlin parsers & validators (directly unit-testable on the JVM without Android/Firebase runtime).
 */
object VideoAiParsers {
    fun parseVideoPlanJson(jsonString: String): Result<AiVideoPlan> = runCatching {
        val root = JSONObject(jsonString)
        val title = root.optString("title").trim().ifEmpty { "Rencana Video AI" }
        val viralHook = root.optString("viralHook").trim()
        val caption = root.optString("caption").trim()
        val musicMood = root.optString("musicMood").trim().ifEmpty { "Upbeat Modern" }

        val hashtagsArr = root.optJSONArray("hashtags") ?: JSONArray()
        val hashtags = (0 until hashtagsArr.length())
            .mapNotNull { i -> hashtagsArr.optString(i).trim().takeIf { it.isNotEmpty() } }
            .map { if (it.startsWith("#")) it else "#$it" }
            .take(12)

        val scenesArr = root.optJSONArray("scenes") ?: throw IllegalArgumentException("Respons AI tidak menyertakan daftar adegan.")
        val scenes = (0 until scenesArr.length()).mapNotNull { i ->
            val obj = scenesArr.optJSONObject(i) ?: return@mapNotNull null
            val visualPrompt = obj.optString("visualPrompt").trim()
            if (visualPrompt.isEmpty()) return@mapNotNull null
            AiStoryboardScene(
                index = i + 1,
                title = obj.optString("title").trim().ifEmpty { "Adegan ${i + 1}" },
                narration = obj.optString("narration").trim(),
                visualPrompt = visualPrompt,
                durationSec = obj.optInt("durationSec", 4).coerceIn(2, 10),
                cameraMotion = StoryboardCameraMotion.fromKey(obj.optString("cameraMotion")),
                overlayText = obj.optString("overlayText").trim()
            )
        }
        if (scenes.isEmpty()) {
            throw IllegalArgumentException("Daftar adegan storyboard kosong.")
        }
        AiVideoPlan(
            title = title,
            viralHook = viralHook,
            caption = caption,
            hashtags = hashtags,
            musicMood = musicMood,
            scenes = scenes
        )
    }

    fun parseTranslatedLinesJson(jsonString: String): Result<List<String>> = runCatching {
        val root = JSONObject(jsonString)
        val arr = root.optJSONArray("translatedLines")
            ?: throw IllegalArgumentException("Respons terjemahan tidak valid.")
        val lines = (0 until arr.length()).map { i -> arr.optString(i).trim() }
        if (lines.isEmpty()) {
            throw IllegalArgumentException("Hasil terjemahan kosong.")
        }
        lines
    }

    fun parseExternalJobJson(jsonString: String, fallbackProvider: String): Result<ExternalVideoJob> = runCatching {
        val root = JSONObject(jsonString)
        val jobId = root.optString("jobId").ifBlank { root.optString("id") }
        if (jobId.isBlank()) {
            throw IllegalArgumentException("Respons server tidak menyertakan jobId.")
        }
        val rawStatus = root.optString("status").trim().lowercase()
        val phase = when (rawStatus) {
            "queued", "pending", "submitted" -> ExternalJobPhase.QUEUED
            "processing", "running", "in_progress", "generating" -> ExternalJobPhase.PROCESSING
            "succeeded", "completed", "done", "ready" -> ExternalJobPhase.SUCCEEDED
            "failed", "error", "cancelled", "canceled" -> ExternalJobPhase.FAILED
            else -> ExternalJobPhase.UNKNOWN
        }
        val progress = root.optInt("progress", if (phase == ExternalJobPhase.SUCCEEDED) 100 else 0).coerceIn(0, 100)
        val videoUrl = root.optString("videoUrl").ifBlank { root.optString("outputUrl") }.takeIf { it.isNotBlank() }
        val error = root.optString("error").ifBlank { root.optString("message") }.takeIf { it.isNotBlank() && phase == ExternalJobPhase.FAILED }
        ExternalVideoJob(
            jobId = jobId,
            provider = root.optString("provider").ifBlank { fallbackProvider },
            phase = phase,
            progressPercent = progress,
            outputVideoUrl = videoUrl,
            errorMessage = error
        )
    }

    fun buildStoryboardStyles(): List<String> = listOf(
        "Viral TikTok Cepat",
        "Sinematik Storytelling",
        "Edukasi Singkat",
        "Promo Produk",
        "Video Lirik Estetik",
        "Dokumenter Mini"
    )

    fun buildTranslationLanguages(): List<String> = listOf(
        "English",
        "Bahasa Indonesia",
        "Español",
        "日本語 (Japanese)",
        "한국어 (Korean)",
        "العربية (Arabic)"
    )
}

/**
 * Ensures external AI Video backend proxy URLs always use HTTPS (matching Android's
 * usesCleartextTraffic=false policy) and have a valid host. Returns null if valid,
 * or a clear Indonesian validation message otherwise.
 */
fun validateExternalBackendUrl(rawUrl: String): String? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return "URL proxy backend HTTPS belum diisi."
    if (!trimmed.startsWith("https://", ignoreCase = true)) {
        return "URL backend wajib menggunakan HTTPS (contoh: https://api.domainanda.com)."
    }
    val afterScheme = trimmed.substringAfter("://")
    val host = afterScheme.substringBefore("/").substringBefore("?").substringBefore("#").substringBefore(":")
    if (host.isBlank() || !host.contains(".") || host.contains(" ")) {
        return "Nama host URL backend tidak valid."
    }
    return null
}

/**
 * Returns even multiples of 16 dimensions suitable for H.264 MediaCodec encoders.
 */
fun computeAlignedMp4Dimensions(aspectRatio: Float?): Pair<Int, Int> {
    val r = aspectRatio ?: (9f / 16f)
    return when {
        r < 0.65f -> 720 to 1280       // 9:16 vertical TikTok/Reels
        r < 0.88f -> 720 to 896        // ~4:5 portrait
        r < 1.15f -> 720 to 720        // 1:1 square
        r > 2.0f -> 1280 to 544        // ~21:9 cinema
        else -> 1280 to 720            // 16:9 landscape YouTube
    }
}
