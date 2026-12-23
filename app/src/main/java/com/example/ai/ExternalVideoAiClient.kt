package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

private const val PREFS_NAME = "external_video_ai_config"
private const val KEY_PROVIDER = "provider_id"
private const val KEY_BASE_URL = "backend_base_url"
private const val KEY_TOKEN = "runtime_bearer_token"

/**
 * Stage 2: Provider-agnostic HTTPS async job client for user-owned AI Video backends
 * (Google Veo / Vertex AI, Runway Gen-4, Kling AI, Replicate, or custom proxy).
 *
 * Security rule: NEVER embeds provider API keys in the APK. The Android app only talks
 * to a user-deployed HTTPS backend proxy implementing:
 *   - POST /v1/video/generate   -> returns { jobId, status, progress }
 *   - GET  /v1/video/jobs/{id}  -> returns { jobId, status, progress, videoUrl?, error? }
 */
class ExternalVideoAiClient(context: Context? = null) {

    private val prefs = context?.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun loadConfig(): ExternalVideoBackendConfig {
        val providerId = prefs?.getString(KEY_PROVIDER, ExternalVideoProvider.GOOGLE_VEO.id).orEmpty()
        val provider = ExternalVideoProvider.entries.firstOrNull { it.id == providerId }
            ?: ExternalVideoProvider.GOOGLE_VEO
        return ExternalVideoBackendConfig(
            provider = provider,
            baseUrl = prefs?.getString(KEY_BASE_URL, "").orEmpty(),
            bearerToken = prefs?.getString(KEY_TOKEN, "").orEmpty()
        )
    }

    fun saveConfig(config: ExternalVideoBackendConfig) {
        prefs?.edit()
            ?.putString(KEY_PROVIDER, config.provider.id)
            ?.putString(KEY_BASE_URL, config.baseUrl.trim().trimEnd('/'))
            ?.putString(KEY_TOKEN, config.bearerToken.trim())
            ?.apply()
    }

    suspend fun submitJob(
        config: ExternalVideoBackendConfig,
        prompt: String,
        aspectRatio: String,
        durationSec: Int,
        referenceImage: Bitmap?
    ): Result<ExternalVideoJob> = withContext(Dispatchers.IO) {
        val urlErr = validateExternalBackendUrl(config.baseUrl)
        if (urlErr != null) return@withContext Result.failure(IllegalArgumentException(urlErr))
        if (prompt.trim().length < 5) {
            return@withContext Result.failure(IllegalArgumentException("Tulis deskripsi video minimal 5 karakter."))
        }

        val payload = buildGeneratePayload(
            providerId = config.provider.id,
            prompt = prompt.trim(),
            aspectRatio = aspectRatio,
            durationSec = durationSec,
            referenceImage = referenceImage
        )
        val endpoint = "${config.baseUrl.trim().trimEnd('/')}/v1/video/generate"
        val reqBuilder = Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody(jsonMediaType))
        if (config.bearerToken.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${config.bearerToken.trim()}")
        }

        runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Backend mengembalikan HTTP ${resp.code}: ${body.take(180).ifBlank { resp.message }}")
                }
                VideoAiParsers.parseExternalJobJson(body, config.provider.id).getOrThrow()
            }
        }
    }

    suspend fun pollJobStatus(
        config: ExternalVideoBackendConfig,
        jobId: String
    ): Result<ExternalVideoJob> = withContext(Dispatchers.IO) {
        val urlErr = validateExternalBackendUrl(config.baseUrl)
        if (urlErr != null) return@withContext Result.failure(IllegalArgumentException(urlErr))
        val encodedId = Uri.encode(jobId.trim())
        val endpoint = "${config.baseUrl.trim().trimEnd('/')}/v1/video/jobs/$encodedId"
        val reqBuilder = Request.Builder().url(endpoint).get()
        if (config.bearerToken.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${config.bearerToken.trim()}")
        }
        runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Gagal cek status HTTP ${resp.code}: ${body.take(160)}")
                }
                VideoAiParsers.parseExternalJobJson(body, config.provider.id).getOrThrow()
            }
        }
    }

    suspend fun downloadVideoToGallery(
        context: Context,
        videoUrl: String,
        bearerToken: String,
        jobId: String
    ): Result<Pair<Uri, String>> = withContext(Dispatchers.IO) {
        val urlErr = validateExternalBackendUrl(videoUrl)
        if (urlErr != null) return@withContext Result.failure(IllegalArgumentException("URL video output tidak valid: $urlErr"))
        val fileName = "AI_Video_${jobId.replace(Regex("[^A-Za-z0-9_-]"), "").take(16)}_${System.currentTimeMillis()}.mp4"
        val tempFile = File(context.cacheDir, fileName)
        runCatching {
            val reqBuilder = Request.Builder().url(videoUrl.trim()).get()
            if (bearerToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${bearerToken.trim()}")
            }
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Gagal mengunduh video hasil (HTTP ${resp.code}).")
                }
                val body = resp.body ?: throw IllegalStateException("Respons video kosong.")
                tempFile.outputStream().use { out -> body.byteStream().copyTo(out) }
            }
            if (tempFile.length() < 1024L) {
                throw IllegalStateException("File video yang diunduh terlalu kecil / rusak.")
            }
            val uri = StoryboardVideoRenderer.saveMp4ToMediaStore(context, tempFile, fileName)
            uri to fileName
        }.also {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    companion object {
        fun buildGeneratePayload(
            providerId: String,
            prompt: String,
            aspectRatio: String,
            durationSec: Int,
            referenceImage: Bitmap?
        ): JSONObject {
            val json = JSONObject().apply {
                put("provider", providerId)
                put("prompt", prompt)
                put("aspectRatio", aspectRatio)
                put("durationSec", durationSec.coerceIn(3, 10))
                put("mode", if (referenceImage != null) "image_to_video" else "text_to_video")
            }
            if (referenceImage != null) {
                val out = ByteArrayOutputStream()
                referenceImage.compress(Bitmap.CompressFormat.JPEG, 82, out)
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                json.put("referenceImageBase64", b64)
            }
            return json
        }
    }
}
