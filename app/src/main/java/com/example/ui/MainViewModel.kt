package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.content.IntentSender
import com.example.LembataPrimeApp
import com.example.core.data.MediaFileOpResult
import com.example.core.data.MediaFileOps
import com.example.core.data.ScanResult
import com.example.core.data.UserPreferences
import com.example.core.data.YouTubeChannelUi
import com.example.core.data.YouTubeVideoUi
import com.example.core.database.AppNotificationEntity
import com.example.core.database.DownloadItemEntity
import com.example.core.database.MediaItemEntity
import com.example.core.database.MediaType
import com.example.core.database.PlaylistEntity
import com.example.core.database.PlaylistItemEntity
import com.example.core.database.ScanLogEntity
import com.example.core.database.SearchHistoryEntity
import com.example.core.database.YoutubeRecordEntity
import com.example.media.MusicPlayerState
import com.example.ui.theme.AppAccent
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class StorageStats(
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val imagesBytes: Long = 0L,
    val videosBytes: Long = 0L,
    val audioBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val downloadsBytes: Long = 0L
)

data class DuplicateGroup(
    val key: String,
    val sizeBytes: Long,
    val items: List<MediaItemEntity>
)

data class YouTubeUiState(
    val query: String = "",
    val selectedType: String = "video", // "video" or "channel"
    val results: List<YouTubeVideoUi> = emptyList(),
    val trending: List<YouTubeVideoUi> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val activeVideo: YouTubeVideoUi? = null
)

data class SupportChannelUiState(
    val channel: YouTubeChannelUi? = null,
    val videos: List<YouTubeVideoUi> = emptyList(),
    val featuredVideo: YouTubeVideoUi? = null,
    val query: String = "",
    val order: String = "date",
    val nextPageToken: String? = null,
    val isLoadingChannel: Boolean = false,
    val isLoadingVideos: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val activeVideo: YouTubeVideoUi? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LembataPrimeApp
    private val db = app.database
    private val mediaDao = db.mediaDao()
    private val playlistDao = db.playlistDao()
    private val downloadDao = db.downloadDao()
    private val searchHistoryDao = db.searchHistoryDao()
    private val youtubeDao = db.youtubeRecordDao()
    private val scanLogDao = db.scanLogDao()
    private val notifDao = db.notificationDao()
    private val prefsRepo = app.preferencesRepository
    private val scanner = app.mediaScanner
    val downloadController = app.downloadController
    val youtubeRepo = app.youtubeRepository
    val musicController = app.musicController

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val allMedia: StateFlow<List<MediaItemEntity>> = mediaDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val images: StateFlow<List<MediaItemEntity>> = mediaDao.observeByType(MediaType.IMAGE)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videos: StateFlow<List<MediaItemEntity>> = mediaDao.observeByType(MediaType.VIDEO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val audioTracks: StateFlow<List<MediaItemEntity>> = mediaDao.observeByType(MediaType.AUDIO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<MediaItemEntity>> = mediaDao.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val continueWatching: StateFlow<List<MediaItemEntity>> = mediaDao.observeContinueWatching()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayed: StateFlow<List<MediaItemEntity>> = mediaDao.observeRecentlyPlayed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mostPlayed: StateFlow<List<MediaItemEntity>> = mediaDao.observeMostPlayed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyAdded: StateFlow<List<MediaItemEntity>> = mediaDao.observeRecentlyAdded()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = playlistDao.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPlaylistItems: StateFlow<List<PlaylistItemEntity>> = playlistDao.observeAllPlaylistItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloads: StateFlow<List<DownloadItemEntity>> = downloadDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = searchHistoryDao.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val youtubeWatchHistory: StateFlow<List<YoutubeRecordEntity>> = youtubeDao.observeWatchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val youtubeFavorites: StateFlow<List<YoutubeRecordEntity>> = youtubeDao.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val youtubeWatchLater: StateFlow<List<YoutubeRecordEntity>> = youtubeDao.observeWatchLater()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scanLogs: StateFlow<List<ScanLogEntity>> = scanLogDao.observeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<AppNotificationEntity>> = notifDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val musicState: StateFlow<MusicPlayerState> = musicController.state

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _lastScanResult = MutableStateFlow<ScanResult?>(null)
    val lastScanResult: StateFlow<ScanResult?> = _lastScanResult.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _youtubeState = MutableStateFlow(YouTubeUiState())
    val youtubeState: StateFlow<YouTubeUiState> = _youtubeState.asStateFlow()

    private val _supportChannelState = MutableStateFlow(SupportChannelUiState())
    val supportChannelState: StateFlow<SupportChannelUiState> = _supportChannelState.asStateFlow()

    private val _activeVideo = MutableStateFlow<MediaItemEntity?>(null)
    val activeVideo: StateFlow<MediaItemEntity?> = _activeVideo.asStateFlow()

    private val _activeVideoQueue = MutableStateFlow<List<MediaItemEntity>>(emptyList())
    val activeVideoQueue: StateFlow<List<MediaItemEntity>> = _activeVideoQueue.asStateFlow()

    private val _activeVideoShuffle = MutableStateFlow(false)
    val activeVideoShuffle: StateFlow<Boolean> = _activeVideoShuffle.asStateFlow()

    private val _activePhotoIndex = MutableStateFlow(0)
    val activePhotoIndex: StateFlow<Int> = _activePhotoIndex.asStateFlow()

    private val _activePhotoList = MutableStateFlow<List<MediaItemEntity>>(emptyList())
    val activePhotoList: StateFlow<List<MediaItemEntity>> = _activePhotoList.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _mixerInitialTrack = MutableStateFlow<MediaItemEntity?>(null)
    val mixerInitialTrack: StateFlow<MediaItemEntity?> = _mixerInitialTrack.asStateFlow()

    fun setMixerInitialTrack(track: MediaItemEntity?) {
        _mixerInitialTrack.value = track
    }

    private val _editorInitialMode = MutableStateFlow("TRIM_VIDEO")
    val editorInitialMode: StateFlow<String> = _editorInitialMode.asStateFlow()

    private val _editorInitialMedia = MutableStateFlow<MediaItemEntity?>(null)
    val editorInitialMedia: StateFlow<MediaItemEntity?> = _editorInitialMedia.asStateFlow()

    fun setEditorInitial(mode: String, media: MediaItemEntity? = null) {
        _editorInitialMode.value = mode
        _editorInitialMedia.value = media
    }

    val duplicates: StateFlow<List<DuplicateGroup>> = combine(allMedia, _isScanning) { items, _ ->
        items.filter { it.sizeBytes > 0L }
            .groupBy { "${it.displayName.lowercase()}|${it.sizeBytes}" }
            .filter { it.value.size > 1 }
            .map { DuplicateGroup(it.key, it.value.first().sizeBytes, it.value) }
            .sortedByDescending { it.sizeBytes * it.items.size }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshStorageStats()
        if (youtubeRepo.isApiKeyConfigured) {
            loadYouTubeTrending()
        }
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearMessage() {
        _snackbarMessage.value = null
    }

    fun scanDeviceMedia(incremental: Boolean = true) {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val excluded = preferences.value.excludedFolders
            val res = scanner.scanMediaStore(excludedFolders = excluded, incremental = incremental)
            _lastScanResult.value = res
            prefsRepo.setLastScanTimestamp(System.currentTimeMillis())
            refreshStorageStats()
            _isScanning.value = false
            val isId = preferences.value.language == "id"
            showMessage(
                if (isId) "Pemindaian selesai: ${res.imagesFound} foto, ${res.videosFound} video, ${res.audioFound} audio (${res.durationMs} ms)"
                else "Scan complete: ${res.imagesFound} photos, ${res.videosFound} videos, ${res.audioFound} audio (${res.durationMs} ms)"
            )
        }
    }

    fun scanSafFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isScanning.value = true
            prefsRepo.addSafFolderUri(treeUri.toString())
            val res = scanner.scanSafTree(treeUri)
            _lastScanResult.value = res
            refreshStorageStats()
            _isScanning.value = false
            showMessage("SAF Folder dipindai: ${res.newFiles} media ditambahkan.")
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
            val total = stat?.totalBytes ?: 0L
            val free = stat?.availableBytes ?: 0L
            val items = mediaDao.getAllSnapshot()
            val imgBytes = items.filter { it.type == MediaType.IMAGE }.sumOf { it.sizeBytes }
            val vidBytes = items.filter { it.type == MediaType.VIDEO }.sumOf { it.sizeBytes }
            val audBytes = items.filter { it.type == MediaType.AUDIO }.sumOf { it.sizeBytes }
            val cacheBytes = dirSize(app.cacheDir)
            val dlDir = File(app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: app.filesDir, "LembataPrime")
            val dlBytes = dirSize(dlDir)
            _storageStats.value = StorageStats(
                totalBytes = total,
                freeBytes = free,
                usedBytes = (total - free).coerceAtLeast(0L),
                imagesBytes = imgBytes,
                videosBytes = vidBytes,
                audioBytes = audBytes,
                cacheBytes = cacheBytes,
                downloadsBytes = dlBytes
            )
        }
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun clearAppCache() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { app.cacheDir.deleteRecursively() }
            app.cacheDir.mkdirs()
            refreshStorageStats()
            withContext(Dispatchers.Main) {
                showMessage(if (preferences.value.language == "id") "Cache aplikasi berhasil dibersihkan." else "App cache cleared.")
            }
        }
    }

    // Media actions
    fun toggleFavorite(item: MediaItemEntity) {
        viewModelScope.launch {
            mediaDao.setFavorite(item.uri, !item.isFavorite)
        }
    }

    fun renameMedia(item: MediaItemEntity, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            val finalName = MediaFileOps.resolveFinalFileName(item.displayName, newName)
            mediaDao.updateName(item.uri, finalName)
            showMessage("Nama diperbarui menjadi $finalName")
        }
    }

    fun renameMediaSmart(
        context: Context,
        item: MediaItemEntity,
        newName: String,
        onNeedsPermission: (IntentSender, () -> Unit) -> Unit
    ) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            when (val res = MediaFileOps.renameFile(context, item, newName)) {
                is MediaFileOpResult.Success -> {
                    val finalName = res.finalName.ifBlank { MediaFileOps.resolveFinalFileName(item.displayName, newName) }
                    mediaDao.updateName(item.uri, finalName)
                    showMessage("Nama file diubah menjadi: $finalName")
                }
                is MediaFileOpResult.NeedsPermission -> {
                    onNeedsPermission(res.intentSender) {
                        renameMediaSmart(context, item, newName, onNeedsPermission)
                    }
                }
                is MediaFileOpResult.Error -> {
                    showMessage(res.message)
                }
            }
        }
    }

    fun deleteMedia(context: Context, item: MediaItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(item.uri)
                if (item.uri.startsWith("content://")) {
                    context.contentResolver.delete(uri, null, null)
                } else {
                    File(item.uri).delete()
                }
            }
            mediaDao.deleteByUri(item.uri)
            refreshStorageStats()
            withContext(Dispatchers.Main) {
                showMessage("Media dihapus: ${item.displayName}")
            }
        }
    }

    fun deleteMediaSmart(
        context: Context,
        item: MediaItemEntity,
        onNeedsPermission: (IntentSender, () -> Unit) -> Unit
    ) {
        viewModelScope.launch {
            when (val res = MediaFileOps.deleteFile(context, item)) {
                is MediaFileOpResult.Success -> {
                    mediaDao.deleteByUri(item.uri)
                    refreshStorageStats()
                    showMessage("File dihapus: ${item.displayName}")
                }
                is MediaFileOpResult.NeedsPermission -> {
                    onNeedsPermission(res.intentSender) {
                        deleteMediaSmart(context, item, onNeedsPermission)
                    }
                }
                is MediaFileOpResult.Error -> {
                    showMessage(res.message)
                }
            }
        }
    }

    fun openVideo(item: MediaItemEntity, queue: List<MediaItemEntity> = listOf(item), shuffle: Boolean = false) {
        val ordered = if (shuffle && queue.size > 1) queue.shuffled() else queue.ifEmpty { listOf(item) }
        _activeVideoQueue.value = ordered
        _activeVideoShuffle.value = shuffle
        _activeVideo.value = if (shuffle) ordered.firstOrNull() ?: item else item
    }

    fun saveVideoPosition(uri: String, positionMs: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            mediaDao.updatePlayback(uri, positionMs.coerceAtLeast(0L), System.currentTimeMillis(), 1)
        }
    }

    fun openPhotoViewer(list: List<MediaItemEntity>, index: Int) {
        _activePhotoList.value = list
        _activePhotoIndex.value = index.coerceIn(0, (list.size - 1).coerceAtLeast(0))
    }

    // Playlist actions
    fun createPlaylist(name: String, description: String, category: String = "MIXED") {
        if (name.isBlank()) return
        viewModelScope.launch {
            playlistDao.createPlaylist(PlaylistEntity(name = name.trim(), description = description.trim(), category = category))
            showMessage("Playlist '$name' dibuat.")
        }
    }

    fun renamePlaylist(playlistId: Long, name: String, description: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            playlistDao.updatePlaylist(playlistId, name.trim(), description.trim())
            showMessage("Playlist diperbarui.")
        }
    }

    fun addMediaToPlaylist(playlistId: Long, mediaUri: String) {
        viewModelScope.launch {
            val nextOrder = allPlaylistItems.value.count { it.playlistId == playlistId }
            playlistDao.addItemToPlaylist(PlaylistItemEntity(playlistId = playlistId, mediaUri = mediaUri, sortOrder = nextOrder))
            showMessage("Ditambahkan ke playlist.")
        }
    }

    fun addMultipleToPlaylist(playlistId: Long, mediaUris: List<String>) {
        if (mediaUris.isEmpty()) return
        viewModelScope.launch {
            val baseOrder = allPlaylistItems.value.count { it.playlistId == playlistId }
            val entries = mediaUris.mapIndexed { idx, uri ->
                PlaylistItemEntity(playlistId = playlistId, mediaUri = uri, sortOrder = baseOrder + idx)
            }
            playlistDao.addItemsToPlaylist(entries)
            showMessage("${mediaUris.size} media ditambahkan ke playlist.")
        }
    }

    fun reorderPlaylistItems(playlistId: Long, orderedUris: List<String>) {
        viewModelScope.launch {
            orderedUris.forEachIndexed { idx, uri ->
                playlistDao.updateSortOrder(playlistId, uri, idx)
            }
        }
    }

    fun observePlaylistMedia(playlistId: Long) = playlistDao.observePlaylistMedia(playlistId)

    fun removeMediaFromPlaylist(playlistId: Long, uri: String) {
        viewModelScope.launch { playlistDao.removeItemFromPlaylist(playlistId, uri) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            playlistDao.clearPlaylistItems(playlistId)
            playlistDao.deletePlaylist(playlistId)
            showMessage("Playlist dihapus.")
        }
    }

    // Download actions
    fun enqueueDownload(url: String, preferredName: String = "") {
        viewModelScope.launch {
            val res = downloadController.enqueueDownload(url, preferredName)
            res.onSuccess {
                showMessage("Unduhan ditambahkan ke antrean.")
                refreshStorageStats()
            }.onFailure { err ->
                showMessage(err.message ?: "Gagal menambahkan unduhan.")
            }
        }
    }

    fun pauseDownload(item: DownloadItemEntity) = downloadController.pause(item)

    fun resumeDownload(item: DownloadItemEntity) {
        viewModelScope.launch { downloadController.resumeOrRetry(item) }
    }

    fun removeDownload(item: DownloadItemEntity, deleteFile: Boolean) {
        viewModelScope.launch {
            downloadController.cancelAndRemove(item, deleteFile)
            refreshStorageStats()
        }
    }

    fun recordYouTubeOfflineEntry(video: YouTubeVideoUi, isAudioOnly: Boolean) {
        viewModelScope.launch {
            val url = if (isAudioOnly) {
                "https://music.youtube.com/watch?v=${video.id}"
            } else {
                "https://www.youtube.com/watch?v=${video.id}"
            }
            val existing = downloadDao.findByUrl(url)
            if (existing == null) {
                downloadDao.insert(
                    DownloadItemEntity(
                        url = url,
                        fileName = video.title.ifBlank { video.id },
                        mimeType = if (isAudioOnly) "audio/*" else "video/*",
                        category = if (isAudioOnly) "AUDIO" else "VIDEO",
                        status = "OFFICIAL_YOUTUBE",
                        completedAt = System.currentTimeMillis()
                    )
                )
            }
            showMessage(
                if (isAudioOnly) "Audio YouTube disimpan ke Unduhan."
                else "Video YouTube disimpan ke Unduhan."
            )
        }
    }

    // Universal search
    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun recordSearchQuery(q: String, scope: String = "ALL") {
        if (q.isBlank()) return
        viewModelScope.launch {
            searchHistoryDao.insert(SearchHistoryEntity(query = q.trim(), scope = scope))
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            searchHistoryDao.clearAll()
            showMessage("Riwayat pencarian dibersihkan.")
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            youtubeDao.clearWatchHistory()
            showMessage("Riwayat tontonan YouTube dibersihkan.")
        }
    }

    fun clearPlaybackHistory() {
        viewModelScope.launch {
            mediaDao.clearPlaybackHistory()
            showMessage("Riwayat pemutaran dibersihkan.")
        }
    }

    // YouTube actions
    fun updateYouTubeQuery(q: String) {
        _youtubeState.value = _youtubeState.value.copy(query = q)
    }

    fun setYouTubeSearchType(type: String) {
        _youtubeState.value = _youtubeState.value.copy(selectedType = type)
    }

    fun searchYouTube(query: String = _youtubeState.value.query) {
        if (query.isBlank()) return
        recordSearchQuery(query, "YOUTUBE")
        viewModelScope.launch {
            _youtubeState.value = _youtubeState.value.copy(query = query, isLoading = true, error = null)
            val res = youtubeRepo.search(query, _youtubeState.value.selectedType)
            res.onSuccess { list ->
                _youtubeState.value = _youtubeState.value.copy(results = list, isLoading = false, error = null)
            }.onFailure { err ->
                _youtubeState.value = _youtubeState.value.copy(isLoading = false, error = err.message)
            }
        }
    }

    fun loadYouTubeTrending() {
        viewModelScope.launch {
            _youtubeState.value = _youtubeState.value.copy(isLoading = true, error = null)
            val res = youtubeRepo.getTrending("ID")
            res.onSuccess { list ->
                _youtubeState.value = _youtubeState.value.copy(trending = list, isLoading = false)
            }.onFailure { err ->
                _youtubeState.value = _youtubeState.value.copy(isLoading = false, error = err.message)
            }
        }
    }

    fun recordYouTubeWatched(video: YouTubeVideoUi) {
        viewModelScope.launch {
            val prev = youtubeDao.getById(video.id)
            youtubeDao.upsert(
                YoutubeRecordEntity(
                    videoId = video.id,
                    title = video.title,
                    channelTitle = video.channelTitle,
                    channelId = video.channelId,
                    thumbnailUrl = video.thumbnailUrl,
                    publishedAt = video.publishedAt,
                    description = video.description,
                    isFavorite = prev?.isFavorite ?: false,
                    isWatchLater = prev?.isWatchLater ?: false,
                    watchedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun toggleYouTubeFavorite(video: YouTubeVideoUi) {
        viewModelScope.launch {
            val prev = youtubeDao.getById(video.id)
            youtubeDao.upsert(
                YoutubeRecordEntity(
                    videoId = video.id,
                    title = video.title,
                    channelTitle = video.channelTitle,
                    channelId = video.channelId,
                    thumbnailUrl = video.thumbnailUrl,
                    publishedAt = video.publishedAt,
                    description = video.description,
                    isFavorite = !(prev?.isFavorite ?: false),
                    isWatchLater = prev?.isWatchLater ?: false,
                    watchedAt = prev?.watchedAt ?: 0L
                )
            )
        }
    }

    fun toggleYouTubeWatchLater(video: YouTubeVideoUi) {
        viewModelScope.launch {
            val prev = youtubeDao.getById(video.id)
            youtubeDao.upsert(
                YoutubeRecordEntity(
                    videoId = video.id,
                    title = video.title,
                    channelTitle = video.channelTitle,
                    channelId = video.channelId,
                    thumbnailUrl = video.thumbnailUrl,
                    publishedAt = video.publishedAt,
                    description = video.description,
                    isFavorite = prev?.isFavorite ?: false,
                    isWatchLater = !(prev?.isWatchLater ?: false),
                    watchedAt = prev?.watchedAt ?: 0L
                )
            )
        }
    }

    fun setActiveYouTubeVideo(video: YouTubeVideoUi?) {
        _youtubeState.value = _youtubeState.value.copy(activeVideo = video)
        if (video != null && !video.isChannel) recordYouTubeWatched(video)
    }

    // Support Us (Official Channel: UCBqI8BIKh6Q099XWNxSq_NA)
    fun updateSupportQuery(q: String) {
        _supportChannelState.value = _supportChannelState.value.copy(query = q)
    }

    fun setSupportOrder(order: String) {
        if (_supportChannelState.value.order == order) return
        _supportChannelState.value = _supportChannelState.value.copy(order = order)
        loadSupportVideos(reset = true, forceRefresh = false)
    }

    fun setActiveSupportVideo(video: YouTubeVideoUi?) {
        _supportChannelState.value = _supportChannelState.value.copy(activeVideo = video)
        if (video != null) recordYouTubeWatched(video)
    }

    fun loadSupportChannel(forceRefresh: Boolean = false) {
        if (!forceRefresh && _supportChannelState.value.videos.isNotEmpty()) return
        viewModelScope.launch {
            if (youtubeRepo.isApiKeyConfigured) {
                _supportChannelState.value = _supportChannelState.value.copy(isLoadingChannel = true, error = null)
                youtubeRepo.getChannelInfo(forceRefresh = forceRefresh).onSuccess { ch ->
                    _supportChannelState.value = _supportChannelState.value.copy(channel = ch, isLoadingChannel = false)
                }.onFailure {
                    _supportChannelState.value = _supportChannelState.value.copy(isLoadingChannel = false)
                }
            }
            loadSupportVideos(reset = true, forceRefresh = forceRefresh)
        }
    }

    fun loadSupportVideos(reset: Boolean = true, forceRefresh: Boolean = false) {
        val cur = _supportChannelState.value
        viewModelScope.launch {
            _supportChannelState.value = cur.copy(isLoadingVideos = true, error = null)
            val primaryResult = youtubeRepo.getChannelVideos(
                query = cur.query,
                order = cur.order,
                pageToken = if (reset) null else cur.nextPageToken,
                forceRefresh = forceRefresh
            )
            val finalResult = if (primaryResult.isFailure && youtubeRepo.isApiKeyConfigured && reset) {
                // Automatic graceful fallback to official public Atom feed if Data API is restricted/over quota
                youtubeRepo.getChannelVideosFromFeed(
                    query = cur.query,
                    forceRefresh = forceRefresh
                )
            } else {
                primaryResult
            }
            finalResult.onSuccess { page ->
                val combined = if (reset) page.videos else (cur.videos + page.videos).distinctBy { it.id }
                _supportChannelState.value = _supportChannelState.value.copy(
                    videos = combined,
                    featuredVideo = if (cur.query.isBlank()) combined.firstOrNull() else null,
                    nextPageToken = page.nextPageToken,
                    isLoadingVideos = false,
                    error = null
                )
            }.onFailure { err ->
                _supportChannelState.value = _supportChannelState.value.copy(
                    isLoadingVideos = false,
                    error = err.message
                )
            }
        }
    }

    fun loadMoreSupportVideos() {
        val cur = _supportChannelState.value
        val token = cur.nextPageToken ?: return
        if (cur.isLoadingMore || cur.isLoadingVideos) return
        viewModelScope.launch {
            _supportChannelState.value = cur.copy(isLoadingMore = true)
            youtubeRepo.getChannelVideos(
                query = cur.query,
                order = cur.order,
                pageToken = token
            ).onSuccess { page ->
                val merged = (cur.videos + page.videos).distinctBy { it.id }
                _supportChannelState.value = _supportChannelState.value.copy(
                    videos = merged,
                    nextPageToken = page.nextPageToken,
                    isLoadingMore = false
                )
            }.onFailure { err ->
                _supportChannelState.value = _supportChannelState.value.copy(
                    isLoadingMore = false,
                    error = err.message
                )
            }
        }
    }

    // Notifications
    fun markAllNotificationsRead() {
        viewModelScope.launch { notifDao.markAllRead() }
    }

    fun clearNotifications() {
        viewModelScope.launch { notifDao.clearAll() }
    }

    // Settings updates
    fun setThemeMode(mode: AppThemeMode) { viewModelScope.launch { prefsRepo.setThemeMode(mode) } }
    fun setAccent(accent: AppAccent) { viewModelScope.launch { prefsRepo.setAccent(accent) } }
    fun setLanguage(lang: String) { viewModelScope.launch { prefsRepo.setLanguage(lang) } }
    fun setGridColumns(cols: Int) { viewModelScope.launch { prefsRepo.setGridColumns(cols) } }
    fun setPlaybackSpeed(speed: Float) {
        viewModelScope.launch {
            prefsRepo.setPlaybackSpeed(speed)
            musicController.setSpeed(speed)
        }
    }
    fun setAutoplayNext(enabled: Boolean) { viewModelScope.launch { prefsRepo.setAutoplayNext(enabled) } }
    fun setAnimationsEnabled(enabled: Boolean) { viewModelScope.launch { prefsRepo.setAnimationsEnabled(enabled) } }
    fun setNotifications(download: Boolean? = null, playback: Boolean? = null, general: Boolean? = null) {
        viewModelScope.launch { prefsRepo.setNotifications(download, playback, general) }
    }
    fun setPerformanceMode(mode: String) { viewModelScope.launch { prefsRepo.setPerformanceMode(mode) } }
    fun toggleExcludedFolder(folder: String) { viewModelScope.launch { prefsRepo.toggleExcludedFolder(folder) } }
    fun setSubtitleSize(sizeSp: Float) { viewModelScope.launch { prefsRepo.setSubtitleSize(sizeSp) } }
    fun setHardwareAcceleration(enabled: Boolean) { viewModelScope.launch { prefsRepo.setHardwareAcceleration(enabled) } }
    fun setBackgroundAudioVideo(enabled: Boolean) { viewModelScope.launch { prefsRepo.setBackgroundAudioVideo(enabled) } }
    fun setThumbnailQuality(quality: String) { viewModelScope.launch { prefsRepo.setThumbnailQuality(quality) } }
    fun resetSettings() {
        viewModelScope.launch {
            prefsRepo.resetAll()
            showMessage("Pengaturan dikembalikan ke default.")
        }
    }

    fun applyEq(preset: String, bass: Int, virtualizer: Int) {
        musicController.applyEqualizerPreset(preset)
        musicController.setBassBoost(bass)
        musicController.setVirtualizer(virtualizer)
        viewModelScope.launch { prefsRepo.setEqualizer(preset, bass, virtualizer) }
    }

    fun selectGenre(genreName: String) {
        val preset = com.example.media.AudioGenres.find(genreName)
        applyEq(preset.name, preset.defaultBass, preset.defaultVirtualizer)
    }

    fun toggleMusicMute() {
        musicController.toggleMute()
    }

    fun setMusicSkipSilence(enabled: Boolean) {
        musicController.setSkipSilence(enabled)
        showMessage(if (enabled) "Lewati jeda sunyi diaktifkan" else "Lewati jeda sunyi dimatikan")
    }
}
