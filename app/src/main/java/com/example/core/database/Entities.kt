package com.example.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object MediaType {
    const val IMAGE = "IMAGE"
    const val VIDEO = "VIDEO"
    const val AUDIO = "AUDIO"
}

object DownloadStatus {
    const val QUEUED = "QUEUED"
    const val DOWNLOADING = "DOWNLOADING"
    const val PAUSED = "PAUSED"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
    const val CANCELLED = "CANCELLED"
}

@Entity(
    tableName = "media_items",
    indices = [
        Index(value = ["type"]),
        Index(value = ["bucketName"]),
        Index(value = ["dateAdded"]),
        Index(value = ["isFavorite"]),
        Index(value = ["lastPlayedAt"])
    ]
)
data class MediaItemEntity(
    @PrimaryKey val uri: String,
    val mediaStoreId: Long = 0L,
    val displayName: String,
    val mimeType: String,
    val type: String,
    val sizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val bucketName: String = "",
    val folderPath: String = "",
    val artist: String = "",
    val album: String = "",
    val genre: String = "",
    val dateAdded: Long = 0L,
    val dateModified: Long = 0L,
    val isFavorite: Boolean = false,
    val lastPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val playCount: Int = 0,
    val isSafDocument: Boolean = false
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val category: String = "MIXED" // MIXED, AUDIO, VIDEO, IMAGE
)

@Entity(
    tableName = "playlist_items",
    primaryKeys = ["playlistId", "mediaUri"],
    indices = [Index(value = ["playlistId"]), Index(value = ["mediaUri"])]
)
data class PlaylistItemEntity(
    val playlistId: Long,
    val mediaUri: String,
    val sortOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "downloads",
    indices = [Index(value = ["status"]), Index(value = ["category"])]
)
data class DownloadItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val url: String,
    val fileName: String,
    val localPath: String = "",
    val mimeType: String = "application/octet-stream",
    val category: String = "OTHER", // VIDEO, AUDIO, IMAGE, OTHER
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val status: String = DownloadStatus.QUEUED,
    val errorMessage: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long = 0L,
    val workId: String = ""
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val query: String,
    val scope: String = "ALL",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "youtube_records")
data class YoutubeRecordEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val channelTitle: String,
    val channelId: String = "",
    val thumbnailUrl: String = "",
    val publishedAt: String = "",
    val description: String = "",
    val category: String = "",
    val isFavorite: Boolean = false,
    val isWatchLater: Boolean = false,
    val watchedAt: Long = 0L
)

@Entity(tableName = "scan_logs")
data class ScanLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val scannedAt: Long = System.currentTimeMillis(),
    val scanType: String,
    val imagesFound: Int,
    val videosFound: Int,
    val audioFound: Int,
    val newFiles: Int,
    val removedFiles: Int,
    val durationMs: Long
)

@Entity(tableName = "app_notifications")
data class AppNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val message: String,
    val category: String = "SYSTEM",
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)

@Entity(
    tableName = "tempo_profiles",
    indices = [Index(value = ["mediaUri"]), Index(value = ["savedAt"])]
)
data class TempoProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaUri: String,
    val title: String,
    val bpm: Float,
    val timeSignature: String = "4/4",
    val confidence: Float = 0f,
    val tempoStability: Float = 1f,
    val isVariableTempo: Boolean = false,
    val genreHint: String = "",
    val durationMs: Long = 0L,
    val beatOffsetShift: Float = 0f,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "stem_projects",
    indices = [Index(value = ["sourceUri"]), Index(value = ["createdAt"])]
)
data class StemProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceUri: String,
    val sourceTitle: String,
    val modeLabel: String,
    val stemLabel: String,
    val outputUri: String,
    val outputFileName: String,
    val durationMs: Long = 0L,
    val processingTimeMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

