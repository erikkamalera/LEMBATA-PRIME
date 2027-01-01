package com.example.ai

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.media.EditorAspectRatio
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "VideoAiViewModel"

/**
 * ViewModel for Stage 1 (Firebase AI Logic: Storyboard/Script/Subtitle Translation +
 * gemini-nano-banana-2.1 image gen/edit + real MediaCodec/MediaMuxer MP4 renderer) and
 * Stage 2 (External Full-Motion Video AI backend proxy client).
 */
class VideoAiViewModel(application: Application) : AndroidViewModel(application) {

    private val aiRepo = VideoAiLogicRepository()
    private val externalClient = ExternalVideoAiClient(application)

    private val _planState = MutableStateFlow<AiPlanUiState>(AiPlanUiState.Idle)
    val planState: StateFlow<AiPlanUiState> = _planState.asStateFlow()

    private val _customImageState = MutableStateFlow<AiImageUiState>(AiImageUiState.Idle)
    val customImageState: StateFlow<AiImageUiState> = _customImageState.asStateFlow()

    private val _translateState = MutableStateFlow<AiTranslateUiState>(AiTranslateUiState.Idle)
    val translateState: StateFlow<AiTranslateUiState> = _translateState.asStateFlow()

    private val _renderState = MutableStateFlow<AiRenderMp4UiState>(AiRenderMp4UiState.Idle)
    val renderState: StateFlow<AiRenderMp4UiState> = _renderState.asStateFlow()

    private val _backendConfig = MutableStateFlow(externalClient.loadConfig())
    val backendConfig: StateFlow<ExternalVideoBackendConfig> = _backendConfig.asStateFlow()

    private val _externalJobState = MutableStateFlow<ExternalVideoUiState>(ExternalVideoUiState.Idle)
    val externalJobState: StateFlow<ExternalVideoUiState> = _externalJobState.asStateFlow()

    private var activePollingJob: Job? = null

    fun generateStoryboardPlan(
        topic: String,
        style: String,
        sceneCount: Int,
        aspectRatio: EditorAspectRatio
    ) {
        val cleanTopic = topic.trim()
        if (cleanTopic.length < 3) {
            _planState.value = AiPlanUiState.Error("Tulis topik video minimal 3 karakter.")
            return
        }
        viewModelScope.launch {
            _planState.value = AiPlanUiState.Loading
            try {
                val plan = aiRepo.generateVideoPlanStream(
                    topic = cleanTopic,
                    style = style,
                    sceneCount = sceneCount,
                    aspectRatio = aspectRatio,
                    onStreamChunk = { partial ->
                        if (partial.isNotEmpty()) {
                            _planState.value = AiPlanUiState.Streaming(partial)
                        }
                    }
                )
                _planState.value = AiPlanUiState.Success(plan)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Storyboard plan generation failed", e)
                _planState.value = AiPlanUiState.Error(VideoAiLogicRepository.formatUserError(e, isImageCall = false))
            }
        }
    }

    fun generateImageForScene(sceneId: String, ratio: EditorAspectRatio) {
        val current = _planState.value as? AiPlanUiState.Success ?: return
        val scene = current.plan.scenes.firstOrNull { it.id == sceneId } ?: return
        updateScene(sceneId) { it.copy(isGeneratingImage = true, imageError = null) }

        viewModelScope.launch {
            try {
                val bmp = aiRepo.generateSceneImage(scene.visualPrompt, ratio)
                val uri = withContext(Dispatchers.IO) {
                    runCatching {
                        StoryboardVideoRenderer.saveBitmapPngToMediaStore(
                            getApplication(),
                            bmp,
                            "Scene_${scene.index}"
                        )
                    }.getOrNull()
                }
                updateScene(sceneId) {
                    it.copy(
                        generatedBitmap = bmp,
                        savedImageUri = uri?.toString(),
                        isGeneratingImage = false,
                        imageError = null
                    )
                }
            } catch (e: CancellationException) {
                updateScene(sceneId) { it.copy(isGeneratingImage = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Scene image generation failed", e)
                updateScene(sceneId) {
                    it.copy(
                        isGeneratingImage = false,
                        imageError = VideoAiLogicRepository.formatUserError(e, isImageCall = true)
                    )
                }
            }
        }
    }

    private fun updateScene(sceneId: String, transform: (AiStoryboardScene) -> AiStoryboardScene) {
        val current = _planState.value as? AiPlanUiState.Success ?: return
        val updated = current.plan.scenes.map { if (it.id == sceneId) transform(it) else it }
        _planState.value = AiPlanUiState.Success(current.plan.copy(scenes = updated))
    }

    fun generateCustomImage(
        prompt: String,
        ratio: EditorAspectRatio,
        sourcePhotoUri: Uri?
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.length < 3) {
            _customImageState.value = AiImageUiState.Error("Tulis prompt visual minimal 3 karakter.")
            return
        }
        viewModelScope.launch {
            _customImageState.value = AiImageUiState.Loading
            try {
                val sourceBmp = if (sourcePhotoUri != null) {
                    withContext(Dispatchers.IO) { decodeScaledBitmap(sourcePhotoUri, 1024) }
                        ?: throw IllegalArgumentException("Tidak dapat membaca foto referensi.")
                } else null

                val resultBmp = if (sourceBmp != null) {
                    aiRepo.editSceneImage(sourceBmp, cleanPrompt, ratio)
                } else {
                    aiRepo.generateSceneImage(cleanPrompt, ratio)
                }
                val savedUri = withContext(Dispatchers.IO) {
                    runCatching {
                        StoryboardVideoRenderer.saveBitmapPngToMediaStore(
                            getApplication(),
                            resultBmp,
                            if (sourceBmp != null) "AI_Edit" else "AI_Gen"
                        )
                    }.getOrNull()
                }
                _customImageState.value = AiImageUiState.Success(resultBmp, savedUri, cleanPrompt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Custom AI image generation failed", e)
                _customImageState.value = AiImageUiState.Error(VideoAiLogicRepository.formatUserError(e, isImageCall = true))
            }
        }
    }

    fun translateSubtitleLines(lines: List<String>, targetLanguage: String) {
        if (lines.isEmpty()) {
            _translateState.value = AiTranslateUiState.Error("Belum ada subtitle untuk diterjemahkan.")
            return
        }
        viewModelScope.launch {
            _translateState.value = AiTranslateUiState.Loading
            try {
                val translated = aiRepo.translateSubtitles(lines, targetLanguage)
                _translateState.value = AiTranslateUiState.Success(targetLanguage, translated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Subtitle translation failed", e)
                _translateState.value = AiTranslateUiState.Error(VideoAiLogicRepository.formatUserError(e, isImageCall = false))
            }
        }
    }

    fun clearTranslateState() {
        _translateState.value = AiTranslateUiState.Idle
    }

    fun renderStoryboardMp4(
        ratio: EditorAspectRatio,
        onSaved: (uri: String, fileName: String, isVideo: Boolean) -> Unit
    ) {
        val current = _planState.value as? AiPlanUiState.Success
        val inputs = current?.plan?.scenes?.mapNotNull { scene ->
            val bmp = scene.generatedBitmap ?: return@mapNotNull null
            StoryboardRenderInput(
                bitmap = bmp,
                durationSec = scene.durationSec,
                cameraMotion = scene.cameraMotion,
                overlayText = scene.overlayText
            )
        }.orEmpty()

        val fallbackSingle = (_customImageState.value as? AiImageUiState.Success)?.let {
            listOf(
                StoryboardRenderInput(
                    bitmap = it.bitmap,
                    durationSec = 5,
                    cameraMotion = StoryboardCameraMotion.ZOOM_IN,
                    overlayText = ""
                )
            )
        }.orEmpty()

        val finalScenes = if (inputs.isNotEmpty()) inputs else fallbackSingle
        if (finalScenes.isEmpty()) {
            _renderState.value = AiRenderMp4UiState.Error(
                "Generate minimal 1 gambar adegan AI (di atas) sebelum merakit video MP4."
            )
            return
        }

        viewModelScope.launch {
            _renderState.value = AiRenderMp4UiState.Rendering(0.02f, "Menyiapkan encoder H.264...")
            val title = current?.plan?.title ?: "AI_Reel"
            val result = StoryboardVideoRenderer.renderStoryboardToMp4(
                context = getApplication(),
                scenes = finalScenes,
                ratio = ratio,
                projectTitle = title,
                onProgress = { pct, label ->
                    _renderState.value = AiRenderMp4UiState.Rendering(pct, label)
                }
            )
            result.onSuccess { r ->
                _renderState.value = AiRenderMp4UiState.Success(
                    uri = r.uri,
                    fileName = r.fileName,
                    durationMs = r.durationMs,
                    sceneCount = finalScenes.size
                )
                onSaved(r.uri.toString(), r.fileName, true)
            }.onFailure { err ->
                _renderState.value = AiRenderMp4UiState.Error(
                    err.localizedMessage ?: "Gagal merakit video MP4 di perangkat."
                )
            }
        }
    }

    fun updateBackendConfig(config: ExternalVideoBackendConfig) {
        _backendConfig.value = config
        externalClient.saveConfig(config)
    }

    fun submitExternalVideoJob(
        prompt: String,
        aspectRatioLabel: String,
        durationSec: Int,
        referencePhotoUri: Uri?,
        onSaved: (uri: String, fileName: String, isVideo: Boolean) -> Unit
    ) {
        val cfg = _backendConfig.value
        val err = validateExternalBackendUrl(cfg.baseUrl)
        if (err != null) {
            _externalJobState.value = ExternalVideoUiState.Error(err)
            return
        }
        activePollingJob?.cancel()
        activePollingJob = viewModelScope.launch {
            _externalJobState.value = ExternalVideoUiState.Submitting(cfg.provider.displayName)
            try {
                val refBmp = if (referencePhotoUri != null) {
                    withContext(Dispatchers.IO) { decodeScaledBitmap(referencePhotoUri, 1024) }
                } else null

                val initialJob = try {
                    externalClient.submitJob(
                        config = cfg,
                        prompt = prompt,
                        aspectRatio = aspectRatioLabel,
                        durationSec = durationSec,
                        referenceImage = refBmp
                    ).getOrThrow()
                } finally {
                    if (refBmp != null && !refBmp.isRecycled) refBmp.recycle()
                }

                pollUntilDone(cfg, initialJob, onSaved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "External video submit failed", e)
                _externalJobState.value = ExternalVideoUiState.Error(
                    e.localizedMessage ?: "Gagal mengirim permintaan ke proxy AI Video."
                )
            }
        }
    }

    private suspend fun pollUntilDone(
        cfg: ExternalVideoBackendConfig,
        initial: ExternalVideoJob,
        onSaved: (uri: String, fileName: String, isVideo: Boolean) -> Unit
    ) {
        var latest = initial
        var attempts = 0
        while (attempts < 40) {
            _externalJobState.value = ExternalVideoUiState.Polling(latest)
            when (latest.phase) {
                ExternalJobPhase.SUCCEEDED -> {
                    val outUrl = latest.outputVideoUrl
                    if (outUrl.isNullOrBlank()) {
                        _externalJobState.value = ExternalVideoUiState.Error(
                            "Server menyatakan selesai tetapi tidak mengirim videoUrl."
                        )
                        return
                    }
                    _externalJobState.value = ExternalVideoUiState.Downloading(latest.jobId)
                    val downloaded = externalClient.downloadVideoToGallery(
                        getApplication(),
                        outUrl,
                        cfg.bearerToken,
                        latest.jobId
                    ).getOrThrow()
                    _externalJobState.value = ExternalVideoUiState.Completed(
                        downloaded.first,
                        downloaded.second,
                        latest.jobId
                    )
                    onSaved(downloaded.first.toString(), downloaded.second, true)
                    return
                }
                ExternalJobPhase.FAILED -> {
                    _externalJobState.value = ExternalVideoUiState.Error(
                        latest.errorMessage ?: "Proses render AI di backend gagal."
                    )
                    return
                }
                else -> {
                    delay(4_000L)
                    attempts++
                    latest = externalClient.pollJobStatus(cfg, latest.jobId).getOrThrow()
                }
            }
        }
        _externalJobState.value = ExternalVideoUiState.Error(
            "Waktu tunggu render backend habis. Periksa status job ${latest.jobId} di server Anda."
        )
    }

    private fun decodeScaledBitmap(uri: Uri, maxDim: Int): Bitmap? = runCatching {
        val resolver = getApplication<Application>().contentResolver
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while ((opts.outWidth / sample) > maxDim || (opts.outHeight / sample) > maxDim) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    }.getOrNull()

    override fun onCleared() {
        activePollingJob?.cancel()
        super.onCleared()
    }
}
