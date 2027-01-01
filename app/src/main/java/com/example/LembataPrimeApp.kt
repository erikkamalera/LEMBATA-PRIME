package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.core.data.DownloadManagerController
import com.example.core.data.SmartMediaScanner
import com.example.core.data.StudioHistoryRepository
import com.example.core.data.UserPreferencesRepository
import com.example.core.data.YouTubeRepository
import com.example.core.database.LembataDatabase
import com.example.media.MusicController

class LembataPrimeApp : Application(), ImageLoaderFactory {
    lateinit var database: LembataDatabase
        private set
    lateinit var preferencesRepository: UserPreferencesRepository
        private set
    lateinit var mediaScanner: SmartMediaScanner
        private set
    lateinit var downloadController: DownloadManagerController
        private set
    lateinit var youtubeRepository: YouTubeRepository
        private set
    lateinit var musicController: MusicController
        private set
    lateinit var studioHistoryRepository: StudioHistoryRepository
        private set

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        database = LembataDatabase.getInstance(this)
        preferencesRepository = UserPreferencesRepository(this)
        mediaScanner = SmartMediaScanner(
            context = this,
            mediaDao = database.mediaDao(),
            scanLogDao = database.scanLogDao(),
            notificationDao = database.notificationDao()
        )
        downloadController = DownloadManagerController(this, database.downloadDao())
        youtubeRepository = YouTubeRepository()
        musicController = MusicController(this, database.mediaDao())
        studioHistoryRepository = StudioHistoryRepository(
            tempoProfileDao = database.tempoProfileDao(),
            stemProjectDao = database.stemProjectDao()
        )
    }

    // Lightweight Coil image loader tuned for smooth performance across low-RAM and high-RAM Android devices
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("lembata_img_cache"))
                    .maxSizeBytes(40L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(true)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) {
            com.example.ui.components.VideoThumbCache.clear()
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_DOWNLOADS,
                    "LEMBATA PRIME Unduhan",
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = "Progres dan status unduhan media" }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_PLAYBACK,
                    "LEMBATA PRIME Pemutar Media",
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = "Kontrol pemutaran musik di latar belakang" }
            )
        }
    }

    companion object {
        const val CHANNEL_DOWNLOADS = "lembata_downloads"
        const val CHANNEL_PLAYBACK = "lembata_playback"
    }
}
