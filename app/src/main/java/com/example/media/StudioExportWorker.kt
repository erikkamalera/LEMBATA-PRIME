package com.example.media

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.File
import java.util.UUID

/**
 * WorkManager background worker that exports a Studio video project off the UI thread.
 * Project state is written to a private cache JSON file to bypass WorkManager's 10 KB Data limit.
 * Hardware thermal state is checked honestly before starting so users get transparent status updates.
 */
class StudioExportWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val projectFilePath = inputData.getString(KEY_PROJECT_FILE)
            ?: return Result.failure(workDataOf(KEY_ERROR to "Data proyek ekspor tidak ditemukan."))
        val outputName = inputData.getString(KEY_OUTPUT_NAME) ?: "Lembata_Studio_${System.currentTimeMillis() % 10000}"
        val mixBgm = inputData.getBoolean(KEY_MIX_BGM, true)
        val keepOriginalAudio = inputData.getBoolean(KEY_KEEP_ORIG_AUDIO, true)

        val tempFile = File(projectFilePath)
        try {
            if (!tempFile.exists()) {
                return Result.failure(workDataOf(KEY_ERROR to "File antrean proyek tidak tersedia."))
            }
            val project = StudioProjectState.fromJson(tempFile.readText())
                ?: return Result.failure(workDataOf(KEY_ERROR to "Gagal membaca proyek ekspor."))

            val videoClips = project.clips.filterNot { it.isFreezeFrame }
            if (videoClips.isEmpty()) {
                return Result.failure(workDataOf(KEY_ERROR to "Tidak ada klip video untuk diekspor (hanya Bingkai Beku)."))
            }

            val report = DevicePerformanceEngine.inspect(applicationContext)
            val initStatus = if (report.thermalLevel.shouldThrottle) {
                "Suhu tinggi (${String.format(java.util.Locale.US, "%.1f", report.batteryTempC)}°C) — ekspor latar belakang dijaga stabil..."
            } else {
                "Memulai ekspor MP4 (${project.resolution.shortLabel} • ${report.tier.shortLabel})..."
            }
            setProgress(workDataOf(KEY_PROGRESS to 0.05f, KEY_STATUS to initStatus))

            val segments = videoClips.map { c ->
                VideoTrimSegment(
                    uri = c.uri,
                    name = c.name,
                    trimStartMs = c.trimStartMs,
                    trimEndMs = c.trimEndMs,
                    isMuted = c.isMuted
                )
            }

            val bgmTrack = project.audioTrack
            val exportResult = if (mixBgm && bgmTrack != null) {
                MediaEditorEngine.exportVideoWithExternalAudio(
                    context = applicationContext,
                    segments = segments,
                    audioTrack = bgmTrack,
                    outputNameRaw = outputName,
                    keepOriginalAudio = keepOriginalAudio,
                    onProgress = { p ->
                        if (!isStopped) {
                            setProgressAsync(
                                workDataOf(
                                    KEY_PROGRESS to p.coerceIn(0f, 1f),
                                    KEY_STATUS to "Mengekspor MP4 + Audio AAC... ${(p * 100).toInt()}%"
                                )
                            )
                        }
                    }
                )
            } else {
                MediaEditorEngine.mergeVideoSegments(
                    context = applicationContext,
                    segments = segments,
                    outputNameRaw = outputName,
                    onProgress = { p ->
                        if (!isStopped) {
                            setProgressAsync(
                                workDataOf(
                                    KEY_PROGRESS to p.coerceIn(0f, 1f),
                                    KEY_STATUS to "Mengekspor MP4... ${(p * 100).toInt()}%"
                                )
                            )
                        }
                    }
                )
            }

            return exportResult.fold(
                onSuccess = { (uri, fileName) ->
                    val bgmTag = if (mixBgm && bgmTrack != null) " + Musik Latar AAC" else ""
                    Result.success(
                        workDataOf(
                            KEY_RESULT_URI to uri,
                            KEY_RESULT_NAME to fileName,
                            KEY_STATUS to "Selesai: $fileName$bgmTag"
                        )
                    )
                },
                onFailure = { err ->
                    Result.failure(workDataOf(KEY_ERROR to (err.message ?: "Ekspor latar belakang gagal.")))
                }
            )
        } catch (t: Throwable) {
            return Result.failure(workDataOf(KEY_ERROR to (t.message ?: "Kesalahan saat mengekspor video.")))
        } finally {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "lembata_studio_bg_export"
        const val KEY_PROJECT_FILE = "project_file"
        const val KEY_OUTPUT_NAME = "output_name"
        const val KEY_MIX_BGM = "mix_bgm"
        const val KEY_KEEP_ORIG_AUDIO = "keep_orig_audio"
        const val KEY_PROGRESS = "progress"
        const val KEY_STATUS = "status"
        const val KEY_RESULT_URI = "result_uri"
        const val KEY_RESULT_NAME = "result_name"
        const val KEY_ERROR = "error"

        fun enqueue(
            context: Context,
            project: StudioProjectState,
            outputName: String,
            mixBgm: Boolean,
            keepOriginalAudio: Boolean
        ): UUID {
            val queueDir = File(context.cacheDir, "export_queue").apply { mkdirs() }
            val cutoffMs = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            runCatching {
                queueDir.listFiles()?.forEach { old ->
                    if (old.isFile && old.lastModified() < cutoffMs) old.delete()
                }
            }
            val jsonFile = File(queueDir, "job_${System.currentTimeMillis()}.json")
            jsonFile.writeText(project.toJson())

            val req = OneTimeWorkRequestBuilder<StudioExportWorker>()
                .setInputData(
                    workDataOf(
                        KEY_PROJECT_FILE to jsonFile.absolutePath,
                        KEY_OUTPUT_NAME to outputName,
                        KEY_MIX_BGM to mixBgm,
                        KEY_KEEP_ORIG_AUDIO to keepOriginalAudio
                    )
                )
                .build()

            WorkManager.getInstance(context)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, req)

            return req.id
        }
    }
}
