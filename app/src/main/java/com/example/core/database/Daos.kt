package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items ORDER BY dateAdded DESC")
    fun observeAll(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE type = :type ORDER BY dateAdded DESC")
    fun observeByType(type: String): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE isFavorite = 1 ORDER BY dateAdded DESC")
    fun observeFavorites(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE type = 'VIDEO' AND lastPositionMs > 0 AND durationMs > 0 ORDER BY lastPlayedAt DESC LIMIT 12")
    fun observeContinueWatching(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 24")
    fun observeRecentlyPlayed(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE playCount > 0 ORDER BY playCount DESC, lastPlayedAt DESC LIMIT 24")
    fun observeMostPlayed(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items ORDER BY dateAdded DESC LIMIT 20")
    fun observeRecentlyAdded(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): MediaItemEntity?

    @Query("SELECT * FROM media_items")
    suspend fun getAllSnapshot(): List<MediaItemEntity>

    @Query("SELECT * FROM media_items WHERE displayName LIKE '%' || :q || '%' OR artist LIKE '%' || :q || '%' OR album LIKE '%' || :q || '%' OR bucketName LIKE '%' || :q || '%' ORDER BY dateAdded DESC")
    fun search(q: String): Flow<List<MediaItemEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(items: List<MediaItemEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MediaItemEntity)

    @Update
    suspend fun update(item: MediaItemEntity)

    @Query("UPDATE media_items SET isFavorite = :favorite WHERE uri = :uri")
    suspend fun setFavorite(uri: String, favorite: Boolean)

    @Query("UPDATE media_items SET displayName = :newName WHERE uri = :uri")
    suspend fun updateName(uri: String, newName: String)

    @Query("UPDATE media_items SET lastPositionMs = :positionMs, lastPlayedAt = :playedAt, playCount = playCount + :inc WHERE uri = :uri")
    suspend fun updatePlayback(uri: String, positionMs: Long, playedAt: Long, inc: Int)

    @Query("UPDATE media_items SET lastPositionMs = 0, lastPlayedAt = 0, playCount = 0")
    suspend fun clearPlaybackHistory()

    @Query("DELETE FROM media_items WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)

    @Query("DELETE FROM media_items WHERE uri IN (:uris)")
    suspend fun deleteByUris(uris: List<String>)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT m.* FROM media_items m INNER JOIN playlist_items pi ON m.uri = pi.mediaUri WHERE pi.playlistId = :playlistId ORDER BY pi.sortOrder ASC, pi.addedAt DESC")
    fun observePlaylistMedia(playlistId: Long): Flow<List<MediaItemEntity>>

    @Query("SELECT COUNT(*) FROM playlist_items WHERE playlistId = :playlistId")
    fun observePlaylistCount(playlistId: Long): Flow<Int>

    @Query("SELECT * FROM playlist_items ORDER BY sortOrder ASC, addedAt DESC")
    fun observeAllPlaylistItems(): Flow<List<PlaylistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, description = :description WHERE id = :playlistId")
    suspend fun updatePlaylist(playlistId: Long, name: String, description: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addItemToPlaylist(entry: PlaylistItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addItemsToPlaylist(entries: List<PlaylistItemEntity>)

    @Query("UPDATE playlist_items SET sortOrder = :sortOrder WHERE playlistId = :playlistId AND mediaUri = :uri")
    suspend fun updateSortOrder(playlistId: Long, uri: String, sortOrder: Int)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaUri = :uri")
    suspend fun removeItemFromPlaylist(playlistId: Long, uri: String)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun clearPlaylistItems(playlistId: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadItemEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadItemEntity?

    @Query("SELECT * FROM downloads WHERE url = :url AND status != 'CANCELLED' LIMIT 1")
    suspend fun findByUrl(url: String): DownloadItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DownloadItemEntity): Long

    @Update
    suspend fun update(item: DownloadItemEntity)

    @Query("UPDATE downloads SET status = :status, downloadedBytes = :downloadedBytes, totalBytes = :totalBytes, localPath = :localPath, errorMessage = :errorMessage, completedAt = :completedAt WHERE id = :id")
    suspend fun updateProgress(
        id: Long,
        status: String,
        downloadedBytes: Long,
        totalBytes: Long,
        localPath: String,
        errorMessage: String = "",
        completedAt: Long = 0L
    )

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 20")
    fun observeRecent(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun deleteByQuery(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface YoutubeRecordDao {
    @Query("SELECT * FROM youtube_records WHERE watchedAt > 0 ORDER BY watchedAt DESC LIMIT 50")
    fun observeWatchHistory(): Flow<List<YoutubeRecordEntity>>

    @Query("SELECT * FROM youtube_records WHERE isFavorite = 1 ORDER BY watchedAt DESC")
    fun observeFavorites(): Flow<List<YoutubeRecordEntity>>

    @Query("SELECT * FROM youtube_records WHERE isWatchLater = 1 ORDER BY watchedAt DESC")
    fun observeWatchLater(): Flow<List<YoutubeRecordEntity>>

    @Query("SELECT * FROM youtube_records WHERE videoId = :videoId LIMIT 1")
    suspend fun getById(videoId: String): YoutubeRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: YoutubeRecordEntity)

    @Query("UPDATE youtube_records SET watchedAt = 0")
    suspend fun clearWatchHistory()
}

@Dao
interface ScanLogDao {
    @Query("SELECT * FROM scan_logs ORDER BY scannedAt DESC LIMIT 30")
    fun observeLogs(): Flow<List<ScanLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ScanLogEntity)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM app_notifications ORDER BY timestamp DESC LIMIT 50")
    fun observeAll(): Flow<List<AppNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: AppNotificationEntity)

    @Query("UPDATE app_notifications SET isRead = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM app_notifications")
    suspend fun clearAll()
}

@Dao
interface TempoProfileDao {
    @Query("SELECT * FROM tempo_profiles ORDER BY savedAt DESC LIMIT 100")
    fun observeAll(): Flow<List<TempoProfileEntity>>

    @Query("SELECT * FROM tempo_profiles WHERE mediaUri = :uri LIMIT 1")
    suspend fun findByUri(uri: String): TempoProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: TempoProfileEntity): Long

    @Query("DELETE FROM tempo_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM tempo_profiles")
    suspend fun clearAll()
}

@Dao
interface StemProjectDao {
    @Query("SELECT * FROM stem_projects ORDER BY createdAt DESC LIMIT 100")
    fun observeAll(): Flow<List<StemProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(project: StemProjectEntity): Long

    @Query("DELETE FROM stem_projects WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM stem_projects")
    suspend fun clearAll()
}

