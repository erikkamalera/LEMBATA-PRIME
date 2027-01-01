package com.example.core.data

import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.LembataPrimeApp
import com.example.R
import com.example.core.database.AppNotificationEntity
import com.example.core.database.DownloadDao
import com.example.core.database.DownloadItemEntity
import com.example.core.database.DownloadStatus
import com.example.core.database.LembataDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.net.URI
import java.util.concurrent.TimeUnit

class DownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val downloadId = inputData.getLong(KEY_DOWNLOAD_ID, -1L)
        if (downloadId <= 0L) return@withContext Result.failure()

        val db = LembataDatabase.getInstance(applicationContext)
        val dao = db.downloadDao()
        val notifDao = db.notificationDao()
        val item = dao.getById(downloadId) ?: return@withContext Result.failure()

        val baseDir = File(
            applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: applicationContext.filesDir,
            "LembataPrime/${item.category}"
        )
        if (!baseDir.exists()) baseDir.mkdirs()

        val safeName = item.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "file_$downloadId" }
        val targetFile = if (item.localPath.isNotBlank()) File(item.localPath) else File(baseDir, safeName)
        var existingLength = if (targetFile.exists()) targetFile.length() else 0L

        val client = sharedHttpClient

        runCatching {
            val reqBuilder = Request.Builder().url(item.url)
            if (existingLength > 0L) {
                reqBuilder.addHeader("Range", "bytes=$existingLength-")
            }
            val response = client.newCall(reqBuilder.build()).execute()
            if (!response.isSuccessful && response.code != 416) {
                val msg = "HTTP ${response.code}: ${response.message}"
                dao.updateProgress(downloadId, DownloadStatus.FAILED, existingLength, item.totalBytes, targetFile.absolutePath, msg)
                response.close()
                return@withContext Result.failure()
            }

            if (response.code == 416) {
                response.close()
                if (existingLength > 0L) {
                    dao.updateProgress(downloadId, DownloadStatus.COMPLETED, existingLength, existingLength, targetFile.absolutePath, "", System.currentTimeMillis())
                    return@withContext Result.success()
                } else {
                    dao.updateProgress(downloadId, DownloadStatus.FAILED, 0L, item.totalBytes, targetFile.absolutePath, "Server menolak rentang byte (HTTP 416).")
                    return@withContext Result.failure()
                }
            }

            val body = response.body ?: run {
                dao.updateProgress(downloadId, DownloadStatus.FAILED, existingLength, item.totalBytes, targetFile.absolutePath, "Empty response")
                response.close()
                return@withContext Result.failure()
            }

            val isPartial = response.code == 206
            if (!isPartial) {
                existingLength = 0L
            }
            val contentLength = body.contentLength()
            val totalBytes = if (contentLength > 0) existingLength + contentLength else item.totalBytes

            dao.updateProgress(downloadId, DownloadStatus.DOWNLOADING, existingLength, totalBytes, targetFile.absolutePath)
            runCatching { setForeground(createForegroundInfo(downloadId.toInt(), safeName, existingLength, totalBytes)) }

            val raf = RandomAccessFile(targetFile, "rw")
            try {
                if (isPartial) raf.seek(existingLength) else raf.setLength(0L)
                body.byteStream().use { input ->
                    val buffer = ByteArray(16 * 1024)
                    var downloaded = existingLength
                    var lastReport = 0L
                    while (!isStopped) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        raf.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastReport > 350L) {
                            lastReport = now
                            dao.updateProgress(downloadId, DownloadStatus.DOWNLOADING, downloaded, totalBytes, targetFile.absolutePath)
                            runCatching { updateNotification(downloadId.toInt(), safeName, downloaded, totalBytes) }
                        }
                    }

                    if (isStopped) {
                        dao.updateProgress(downloadId, DownloadStatus.PAUSED, downloaded, totalBytes, targetFile.absolutePath)
                        return@withContext Result.success()
                    }

                    dao.updateProgress(
                        id = downloadId,
                        status = DownloadStatus.COMPLETED,
                        downloadedBytes = downloaded,
                        totalBytes = if (totalBytes > 0) totalBytes else downloaded,
                        localPath = targetFile.absolutePath,
                        completedAt = System.currentTimeMillis()
                    )
                    notifDao.insert(
                        AppNotificationEntity(
                            title = "Unduhan Selesai",
                            message = "$safeName berhasil disimpan di kategori ${item.category}.",
                            category = "DOWNLOAD"
                        )
                    )
                }
            } finally {
                raf.close()
                response.close()
            }
            Result.success()
        }.getOrElse { err ->
            dao.updateProgress(downloadId, DownloadStatus.FAILED, existingLength, item.totalBytes, targetFile.absolutePath, err.message ?: "Download error")
            Result.failure()
        }
    }

    private fun createForegroundInfo(notifId: Int, fileName: String, done: Long, total: Long): ForegroundInfo {
        val progress = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else 0
        val notif = NotificationCompat.Builder(applicationContext, LembataPrimeApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("LEMBATA PRIME • Unduhan")
            .setContentText(fileName)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, total <= 0)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notifId, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notifId, notif)
        }
    }

    private fun updateNotification(notifId: Int, fileName: String, done: Long, total: Long) {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val progress = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else 0
        val notif = NotificationCompat.Builder(applicationContext, LembataPrimeApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Mengunduh • $progress%")
            .setContentText(fileName)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, total <= 0)
            .build()
        nm.notify(notifId, notif)
    }

    companion object {
        const val KEY_DOWNLOAD_ID = "download_id"

        private val sharedHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(25, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()
        }
    }
}

class DownloadManagerController(
    private val context: Context,
    private val downloadDao: DownloadDao
) {
    private val workManager by lazy { WorkManager.getInstance(context) }

    fun isBlockedSource(url: String): Boolean {
        val host = runCatching { URI(url.trim()).host?.lowercase().orEmpty() }.getOrDefault("")
        return host.contains("youtube.com") || host.contains("youtu.be") || host.contains("googlevideo.com")
    }

    suspend fun enqueueDownload(rawUrl: String, preferredName: String = ""): Result<Long> {
        val url = rawUrl.trim()
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            return Result.failure(IllegalArgumentException("Gunakan URL HTTP/HTTPS langsung yang valid."))
        }
        if (isBlockedSource(url)) {
            return Result.failure(
                IllegalArgumentException(
                    "Sesuai kebijakan resmi YouTube, pengunduhan tidak resmi dari YouTube tidak diizinkan. Gunakan fitur offline resmi pada aplikasi YouTube."
                )
            )
        }

        val existing = downloadDao.findByUrl(url)
        if (existing != null && (existing.status == DownloadStatus.DOWNLOADING || existing.status == DownloadStatus.QUEUED)) {
            return Result.failure(IllegalStateException("File ini sudah berada dalam antrean unduhan."))
        }

        val inferredName = preferredName.ifBlank {
            url.substringAfterLast('/').substringBefore('?').ifBlank { "media_${System.currentTimeMillis()}" }
        }
        val ext = inferredName.substringAfterLast('.', "").lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        val category = when {
            mime.startsWith("video/") || ext in listOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp") -> "VIDEO"
            mime.startsWith("audio/") || ext in listOf("mp3", "m4a", "flac", "wav", "ogg", "opus", "aac") -> "AUDIO"
            mime.startsWith("image/") || ext in listOf("jpg", "jpeg", "png", "webp", "gif", "bmp") -> "IMAGE"
            else -> "OTHER"
        }

        val id = downloadDao.insert(
            DownloadItemEntity(
                url = url,
                fileName = inferredName,
                mimeType = mime,
                category = category,
                status = DownloadStatus.QUEUED
            )
        )
        scheduleWorker(id)
        return Result.success(id)
    }

    fun pause(item: DownloadItemEntity) {
        workManager.cancelUniqueWork(workName(item.id))
    }

    suspend fun resumeOrRetry(item: DownloadItemEntity) {
        downloadDao.updateProgress(item.id, DownloadStatus.QUEUED, item.downloadedBytes, item.totalBytes, item.localPath)
        scheduleWorker(item.id)
    }

    suspend fun cancelAndRemove(item: DownloadItemEntity, deleteFile: Boolean = false) {
        workManager.cancelUniqueWork(workName(item.id))
        if (deleteFile && item.localPath.isNotBlank()) {
            runCatching { File(item.localPath).delete() }
        }
        downloadDao.deleteById(item.id)
    }

    private fun scheduleWorker(downloadId: Long) {
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(Data.Builder().putLong(DownloadWorker.KEY_DOWNLOAD_ID, downloadId).build())
            .build()
        workManager.enqueueUniqueWork(workName(downloadId), ExistingWorkPolicy.REPLACE, request)
    }

    private fun workName(id: Long) = "lembata_download_$id"
}
