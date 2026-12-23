package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.media.EditorAspectRatio
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "VideoAiLogicRepo"
private const val PRIMARY_TEXT_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_TEXT_MODEL = "gemini-3.5-flash-lite"
private const val IMAGE_MODEL = "gemini-nano-banana-2.1"

private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

/**
 * Firebase AI Logic repository (no API key required — secured via Firebase App Check).
 * - Storyboard/Script/Caption/Hook/Hashtags & Subtitle Translation:
 *   gemini-4-hydrogen (ThinkingLevel.LOW) -> automatic failover to gemini-3.5-flash-lite (ThinkingLevel.MINIMAL).
 * - Image Scene Generation & Image-to-Image Editing:
 *   gemini-nano-banana-2.1 with ResponseModality.IMAGE and 60s timeout.
 * Strictly surfaces real backend errors (no fake/mock AI responses or placeholder images).
 */
class VideoAiLogicRepository {

    private val videoPlanSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Judul singkat proyek video yang menarik"),
            "viralHook" to Schema.string(description = "Kalimat pembuka 3 detik pertama yang memancing perhatian penonton"),
            "caption" to Schema.string(description = "Caption singkat siap unggah ke TikTok, Reels, atau YouTube Shorts"),
            "hashtags" to Schema.array(
                items = Schema.string(description = "Hashtag relevan tanpa spasi"),
                description = "5 sampai 8 hashtag trending relevan"
            ),
            "musicMood" to Schema.string(description = "Rekomendasi mood dan kisaran BPM musik latar"),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Judul adegan singkat"),
                        "narration" to Schema.string(description = "Narasi voiceover Bahasa Indonesia alami untuk adegan ini"),
                        "visualPrompt" to Schema.string(description = "Prompt visual deskriptif dalam bahasa Inggris untuk generator gambar AI"),
                        "durationSec" to Schema.integer(description = "Durasi adegan antara 3 sampai 6 detik"),
                        "cameraMotion" to Schema.enumeration(
                            values = listOf("zoom_in", "zoom_out", "pan_left", "pan_right", "static_soft"),
                            description = "Gerakan kamera Ken Burns untuk adegan ini"
                        ),
                        "overlayText" to Schema.string(description = "Teks layar singkat 2-6 kata untuk subtitle/hook")
                    )
                ),
                description = "Daftar 3 sampai 5 adegan berurutan"
            )
        )
    )

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "translatedLines" to Schema.array(
                items = Schema.string(description = "Baris subtitle hasil terjemahan alami"),
                description = "Daftar baris terjemahan dengan urutan dan jumlah yang sama persis dengan input"
            )
        )
    )

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryPlanModel by lazy {
        createStructuredModel(PRIMARY_TEXT_MODEL, ThinkingLevel.LOW, videoPlanSchema, 8192)
    }

    private val fallbackPlanModel by lazy {
        createStructuredModel(FALLBACK_TEXT_MODEL, ThinkingLevel.MINIMAL, videoPlanSchema, 8192)
    }

    private val primaryTranslateModel by lazy {
        createStructuredModel(PRIMARY_TEXT_MODEL, ThinkingLevel.LOW, translationSchema, 4096)
    }

    private val fallbackTranslateModel by lazy {
        createStructuredModel(FALLBACK_TEXT_MODEL, ThinkingLevel.MINIMAL, translationSchema, 4096)
    }

    private fun createImageModel(ratio: EditorAspectRatio): GenerativeModel {
        val mapped = mapToImageAspectRatio(ratio)
        return Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(mapped)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; switching to fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateVideoPlanStream(
        topic: String,
        style: String,
        sceneCount: Int,
        aspectRatio: EditorAspectRatio,
        onStreamChunk: (String) -> Unit
    ): AiVideoPlan {
        val safeCount = sceneCount.coerceIn(3, 5)
        val prompt = buildString {
            appendLine("Anda adalah sutradara konten pendek profesional untuk TikTok, Reels, dan YouTube Shorts.")
            appendLine("Buatkan rencana video lengkap dan storyboard berjumlah tepat $safeCount adegan.")
            appendLine("Topik: $topic")
            appendLine("Gaya video: $style")
            appendLine("Rasio layar: ${aspectRatio.label}")
            appendLine("Aturan:")
            appendLine("- Tulis title, viralHook, caption, hashtags, musicMood, narration, dan overlayText dalam Bahasa Indonesia yang natural dan menarik.")
            appendLine("- Tulis visualPrompt dalam bahasa Inggris yang detail, sinematik, tanpa teks di dalam gambar, cocok untuk rasio ${aspectRatio.label}.")
            appendLine("- durationSec setiap adegan antara 3 sampai 5 detik.")
            appendLine("- cameraMotion pilih dari: zoom_in, zoom_out, pan_left, pan_right, static_soft.")
        }

        val jsonString = runWithFallback(primaryPlanModel, fallbackPlanModel) { model ->
            val buffer = StringBuilder()
            onStreamChunk("")
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamChunk(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Model AI mengembalikan respons kosong.")
        }
        return VideoAiParsers.parseVideoPlanJson(jsonString).getOrThrow()
    }

    suspend fun translateSubtitles(
        lines: List<String>,
        targetLanguage: String
    ): List<String> {
        val clean = lines.map { it.trim() }
        if (clean.isEmpty()) throw IllegalArgumentException("Tidak ada baris subtitle untuk diterjemahkan.")

        val numberedInput = clean.mapIndexed { idx, line -> "${idx + 1}. $line" }.joinToString("\n")
        val prompt = buildString {
            appendLine("Terjemahkan setiap baris subtitle berikut ke bahasa: $targetLanguage.")
            appendLine("Pertahankan jumlah baris tepat ${clean.size} item dengan urutan yang sama persis, alami untuk subtitle video.")
            appendLine("Subtitle asli:")
            appendLine(numberedInput)
        }

        val jsonString = runWithFallback(primaryTranslateModel, fallbackTranslateModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Model AI mengembalikan hasil terjemahan kosong.")
        }
        return VideoAiParsers.parseTranslatedLinesJson(jsonString).getOrThrow()
    }

    suspend fun generateSceneImage(
        promptText: String,
        ratio: EditorAspectRatio
    ): Bitmap {
        val model = createImageModel(ratio)
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = model.generateContent(promptText)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("Model tidak mengembalikan gambar.")
        }
    }

    suspend fun editSceneImage(
        inputBitmap: Bitmap,
        instruction: String,
        ratio: EditorAspectRatio
    ): Bitmap {
        val model = createImageModel(ratio)
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = model.generateContent(
                content {
                    image(inputBitmap)
                    text(instruction)
                }
            )
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("Model tidak mengembalikan gambar hasil edit.")
        }
    }

    companion object {
        fun mapToImageAspectRatio(ratio: EditorAspectRatio): AspectRatio = when (ratio) {
            EditorAspectRatio.TIKTOK_9_16 -> AspectRatio.PORTRAIT_9x16
            EditorAspectRatio.YOUTUBE_16_9 -> AspectRatio.LANDSCAPE_16x9
            EditorAspectRatio.PORTRAIT_4_5 -> AspectRatio.PORTRAIT_3x4
            EditorAspectRatio.CINEMA_21_9 -> AspectRatio.LANDSCAPE_16x9
            EditorAspectRatio.INSTAGRAM_1_1, EditorAspectRatio.ORIGINAL -> AspectRatio.SQUARE_1x1
        }

        fun formatUserError(e: Exception, isImageCall: Boolean = false): String = when (e) {
            is TimeoutCancellationException -> if (isImageCall) {
                "Pembuatan gambar melewati batas waktu 60 detik. Coba lagi dengan prompt lebih ringkas."
            } else {
                "Permintaan AI melewati batas waktu. Periksa koneksi internet lalu coba lagi."
            }
            is QuotaExceededException -> if (isImageCall) {
                "Kuota pembuatan gambar habis atau proyek Firebase belum di-upgrade ke paket Blaze (Pay-as-you-go)."
            } else {
                "Kuota permintaan AI sementara penuh. Coba beberapa saat lagi."
            }
            is ServerException -> {
                val raw = e.message.orEmpty()
                when {
                    "app check" in raw.lowercase() || "403" in raw ->
                        "Verifikasi Firebase App Check gagal (HTTP 403). Pastikan app terhubung ke proyek Firebase yang valid."
                    "billing" in raw.lowercase() || "blaze" in raw.lowercase() ->
                        "Pembuatan gambar Gemini memerlukan paket Firebase Blaze (Pay-as-you-go)."
                    else -> raw.ifBlank { "Server AI mengalami gangguan sementara." }
                }
            }
            else -> e.localizedMessage ?: "Gagal memproses permintaan AI."
        }
    }
}
