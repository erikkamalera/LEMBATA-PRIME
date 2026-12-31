package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.DownloadItemEntity
import com.example.core.database.MediaItemEntity
import com.example.core.database.MediaType
import com.example.core.database.PlaylistEntity
import com.example.core.database.PlaylistItemEntity
import com.example.core.database.SearchHistoryEntity
import com.example.core.database.YoutubeRecordEntity
import com.example.core.util.FormatUtils
import com.example.ui.Routes
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.LuxuryTopBar
import com.example.ui.components.VideoThumbnailImage
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.components.AudioVisualizerBars
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonOrange
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonYouTubeBottom
import com.example.ui.theme.NeonYouTubeTop
import com.example.ui.theme.ObsidianBlack

@Composable
fun UniversalSearchScreen(
    query: String,
    allMedia: List<MediaItemEntity>,
    playlists: List<PlaylistEntity>,
    downloads: List<DownloadItemEntity>,
    youtubeRecords: List<YoutubeRecordEntity>,
    history: List<SearchHistoryEntity>,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitQuery: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenMedia: (MediaItemEntity) -> Unit,
    onNavigate: (String) -> Unit = {}
) {
    val ext = LocalLembataColors.current
    val scopes = listOf(
        "ALL" to "Semua",
        "IMAGE" to "Foto",
        "VIDEO" to "Video",
        "AUDIO" to "Musik",
        "PLAYLIST" to "Playlist",
        "DOWNLOAD" to "Unduhan",
        "YOUTUBE" to "YouTube"
    )
    var scope by remember { mutableStateOf("ALL") }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }

    val mediaResults = remember(query, scope, allMedia) {
        if (query.isBlank() || scope in listOf("PLAYLIST", "DOWNLOAD", "YOUTUBE")) emptyList()
        else allMedia.filter {
            (scope == "ALL" || it.type == scope) &&
                (it.displayName.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true) || it.bucketName.contains(query, true))
        }
    }
    val playlistResults = remember(query, scope, playlists) {
        if (query.isBlank() || scope !in listOf("ALL", "PLAYLIST")) emptyList()
        else playlists.filter { it.name.contains(query, true) }
    }
    val downloadResults = remember(query, scope, downloads) {
        if (query.isBlank() || scope !in listOf("ALL", "DOWNLOAD")) emptyList()
        else downloads.filter { it.fileName.contains(query, true) }
    }
    val ytResults = remember(query, scope, youtubeRecords) {
        if (query.isBlank() || scope !in listOf("ALL", "YOUTUBE")) emptyList()
        else youtubeRecords.filter { it.title.contains(query, true) || it.channelTitle.contains(query, true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "Pencarian", subtitle = "Cari foto, video, musik, playlist & unduhan", onBack = onBack)
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ext.goldAccent) },
            placeholder = { Text("Ketik judul, artis, atau nama folder...") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank()) onSubmitQuery(query) }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("universal_search_input"),
            shape = RoundedCornerShape(16.dp),
            trailingIcon = {
                if (query.isNotBlank()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Hapus kata kunci", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        )
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(scopes) { (key, label) ->
                FilterChip(selected = scope == key, onClick = { scope = key }, label = { Text(label) })
            }
        }

        if (query.isBlank()) {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Riwayat Pencarian", style = MaterialTheme.typography.titleSmall)
                        if (history.isNotEmpty()) {
                            TextButton(onClick = { showClearHistoryConfirm = true }) { Text("Hapus semua") }
                        }
                    }
                }
                if (history.isEmpty()) {
                    item {
                        LuxuryEmptyState(Icons.Default.History, "Mulai pencarian", "Ketik kata kunci untuk mencari di seluruh pustaka LEMBATA PRIME.")
                    }
                } else {
                    items(history, key = { it.id }) { h ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onQueryChange(h.query) },
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.History, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(h.query, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(h.scope, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(mediaResults, key = { "m_${it.uri}" }) { item ->
                    MediaSearchRow(item) { onOpenMedia(item) }
                }
                items(playlistResults, key = { "p_${it.id}" }) { pl ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onNavigate(Routes.PLAYLISTS) },
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = ext.goldAccent)
                            Spacer(Modifier.width(10.dp))
                            Text("Playlist: ${pl.name}", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
                items(downloadResults, key = { "d_${it.id}" }) { dl ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onNavigate(Routes.DOWNLOADS) },
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = ext.goldAccent)
                            Spacer(Modifier.width(10.dp))
                            Text(dl.fileName, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
                items(ytResults, key = { "y_${it.videoId}" }) { yt ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onNavigate(Routes.YOUTUBE) },
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ext.youtubeRed)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(yt.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("YouTube • ${yt.channelTitle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (mediaResults.isEmpty() && playlistResults.isEmpty() && downloadResults.isEmpty() && ytResults.isEmpty()) {
                    item {
                        LuxuryEmptyState(Icons.Default.Search, "Tidak ditemukan", "Tidak ada hasil untuk \"$query\".")
                    }
                }
            }
        }
    }
    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text("Hapus riwayat pencarian?") },
            text = { Text("Semua kata kunci yang pernah dicari akan dihapus.") },
            confirmButton = {
                TextButton(onClick = { showClearHistoryConfirm = false; onClearHistory() }) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun MediaSearchRow(item: MediaItemEntity, onClick: () -> Unit) {
    val ext = LocalLembataColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item.type == MediaType.VIDEO) {
                VideoThumbnailImage(
                    videoUri = item.uri,
                    contentDescription = item.displayName,
                    modifier = Modifier
                        .width(56.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(6.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    when (item.type) {
                        MediaType.AUDIO -> Icons.Default.MusicNote
                        else -> Icons.Default.PhotoLibrary
                    },
                    contentDescription = null,
                    tint = ext.goldAccent
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${item.type} • ${FormatUtils.formatSize(item.sizeBytes)} • ${item.bucketName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private data class CollectionTileData(
    val title: String,
    val subtitle: String,
    val route: String,
    val icon: ImageVector,
    val topColor: Color,
    val bottomColor: Color
)

@Composable
fun CollectionsScreen(
    allMedia: List<MediaItemEntity>,
    favoritesCount: Int,
    downloadsCount: Int,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalLembataColors.current
    val images = allMedia.count { it.type == MediaType.IMAGE }
    val videos = allMedia.count { it.type == MediaType.VIDEO }
    val audio = allMedia.count { it.type == MediaType.AUDIO }
    val folders = allMedia.map { it.bucketName }.distinct().size
    val cards = listOf(
        CollectionTileData("Favorit", "$favoritesCount media favorit", Routes.FAVORITES, Icons.Default.Favorite, NeonPink, NeonMagenta),
        CollectionTileData("Terakhir Diputar", "$images + $videos + $audio item", Routes.RECENT_OPENED, Icons.Default.Schedule, NeonPurple, Color(0xFF5635FF)),
        CollectionTileData("Musik Offline", "$audio lagu siap diputar", Routes.MUSIC, Icons.Default.MusicNote, NeonMagenta, NeonPurple),
        CollectionTileData("Playlist Saya", "Buat, atur & putar berurutan / acak", Routes.PLAYLISTS, Icons.Default.Star, NeonAmber, NeonOrange),
        CollectionTileData("Video Favorit", "$videos video tersimpan", Routes.VIDEO, Icons.Default.PlayArrow, ElectricBlue, Color(0xFF145BFF)),
        CollectionTileData("Unduhan YouTube", "$downloadsCount Video & Audio", Routes.DOWNLOADS, Icons.Default.Download, Color(0xFF28C3FF), Color(0xFF126BFF)),
        CollectionTileData("Galeri Foto", "$images foto", Routes.GALLERY, Icons.Default.PhotoLibrary, Color(0xFFFF6E9D), NeonPink),
        CollectionTileData("Folder Media", "$folders folder terindeks", Routes.SCANNER, Icons.Default.Folder, NeonYouTubeTop, NeonYouTubeBottom)
    )
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "Semua Koleksi", subtitle = "Galeri, favorit, playlist & alat media", onBack = onBack)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(cards) { card ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigate(card.route) },
                    color = if (ext.isDark) Color(0xCC0D1750) else MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.verticalGradient(listOf(card.topColor, card.bottomColor)))
                                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                card.icon,
                                contentDescription = card.title,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                card.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (ext.isDark) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                card.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ext.isDark) Color(0xFFB5C7F7) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        // Subtle neon spectrum equalizer footer matching reference Playlist Saya screen
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            AudioVisualizerBars(barCount = 24, barColor = ElectricBlue, maxHeight = 28.dp)
        }
    }
}

@Composable
fun FavoritesScreen(
    favorites: List<MediaItemEntity>,
    onBack: () -> Unit,
    onOpenMedia: (MediaItemEntity) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit
) {
    val ext = LocalLembataColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "Favorit", subtitle = "${favorites.size} media tersimpan", onBack = onBack)
        if (favorites.isEmpty()) {
            LuxuryEmptyState(Icons.Default.Favorite, "Belum ada favorit", "Ketuk ikon hati pada foto, video, atau musik untuk menambahkannya ke Favorit.")
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(favorites, key = { it.uri }) { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenMedia(item) },
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (item.type == MediaType.VIDEO) {
                                VideoThumbnailImage(
                                    videoUri = item.uri,
                                    contentDescription = item.displayName,
                                    modifier = Modifier
                                        .width(56.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(6.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    when (item.type) {
                                        MediaType.AUDIO -> Icons.Default.MusicNote
                                        else -> Icons.Default.PhotoLibrary
                                    },
                                    contentDescription = null,
                                    tint = ext.goldAccent
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${item.type} • ${FormatUtils.formatSize(item.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onToggleFavorite(item) }) {
                                Icon(Icons.Default.Favorite, contentDescription = "Hapus favorit", tint = ext.goldAccent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistManagerScreen(
    playlists: List<PlaylistEntity>,
    allPlaylistItems: List<PlaylistItemEntity>,
    allMedia: List<MediaItemEntity>,
    onBack: () -> Unit,
    onCreatePlaylist: (String, String, String) -> Unit,
    onRenamePlaylist: (Long, String, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onAddMultipleToPlaylist: (Long, List<String>) -> Unit,
    onRemoveFromPlaylist: (Long, String) -> Unit,
    onReorderItems: (Long, List<String>) -> Unit,
    onPlayAudioPlaylist: (List<MediaItemEntity>, Int, Boolean) -> Unit,
    onPlayVideoPlaylist: (List<MediaItemEntity>, Int, Boolean) -> Unit,
    onOpenPhoto: (List<MediaItemEntity>, Int) -> Unit
) {
    val ext = LocalLembataColors.current
    var showCreate by remember { mutableStateOf(false) }
    var selectedPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var editingPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var deletingPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var showAddMediaPicker by remember { mutableStateOf(false) }

    val mediaByUri = remember(allMedia) { allMedia.associateBy { it.uri } }

    val itemsForPlaylist: (Long) -> List<MediaItemEntity> = { pid ->
        allPlaylistItems
            .filter { it.playlistId == pid }
            .sortedBy { it.sortOrder }
            .mapNotNull { mediaByUri[it.mediaUri] }
    }

    val active = selectedPlaylist?.let { sp -> playlists.find { it.id == sp.id } }

    BackHandler(enabled = active != null) {
        selectedPlaylist = null
    }

    if (active != null) {
        val entries = itemsForPlaylist(active.id)
        val audioEntries = entries.filter { it.type == MediaType.AUDIO }
        val videoEntries = entries.filter { it.type == MediaType.VIDEO }

        Scaffold(
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showAddMediaPicker = true },
                    containerColor = ext.goldAccent,
                    contentColor = ext.onAccent,
                    modifier = Modifier.testTag("playlist_add_media_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah media ke playlist")
                }
            }
        ) { inner ->
            Column(modifier = Modifier.fillMaxSize().padding(bottom = inner.calculateBottomPadding())) {
                LuxuryTopBar(
                    title = active.name.uppercase(),
                    subtitle = "${entries.size} item • ${active.category}",
                    onBack = { selectedPlaylist = null },
                    actions = {
                        IconButton(onClick = { editingPlaylist = active }) {
                            Icon(Icons.Default.Edit, contentDescription = "Ubah daftar putar", tint = ext.goldAccent)
                        }
                        IconButton(onClick = { deletingPlaylist = active }) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus playlist", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                )

                // Play Sequential / Shuffle Header Controls
                if (audioEntries.isNotEmpty() || videoEntries.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (audioEntries.isNotEmpty() && (active.category == "AUDIO" || videoEntries.isEmpty())) {
                                    onPlayAudioPlaylist(audioEntries, 0, false)
                                } else if (videoEntries.isNotEmpty()) {
                                    onPlayVideoPlaylist(videoEntries, 0, false)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                            modifier = Modifier.weight(1f).testTag("playlist_play_sequential")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ext.onAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Putar Berurutan", color = ext.onAccent, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                if (audioEntries.isNotEmpty() && (active.category == "AUDIO" || videoEntries.isEmpty())) {
                                    onPlayAudioPlaylist(audioEntries, 0, true)
                                } else if (videoEntries.isNotEmpty()) {
                                    onPlayVideoPlaylist(videoEntries, 0, true)
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("playlist_play_shuffle")
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Putar Acak", maxLines = 1)
                        }
                    }
                }

                if (entries.isEmpty()) {
                    LuxuryEmptyState(
                        Icons.AutoMirrored.Filled.QueueMusic,
                        "Playlist masih kosong",
                        "Ketuk tombol + untuk memilih Video atau Audio dari perangkat Anda.",
                        "Tambah Media",
                        { showAddMediaPicker = true }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(entries, key = { _, it -> it.uri }) { idx, media ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        when (media.type) {
                                            MediaType.AUDIO -> onPlayAudioPlaylist(audioEntries, audioEntries.indexOfFirst { it.uri == media.uri }.coerceAtLeast(0), false)
                                            MediaType.VIDEO -> onPlayVideoPlaylist(videoEntries, videoEntries.indexOfFirst { it.uri == media.uri }.coerceAtLeast(0), false)
                                            else -> {
                                                val photos = entries.filter { it.type == MediaType.IMAGE }
                                                onOpenPhoto(photos, photos.indexOfFirst { it.uri == media.uri }.coerceAtLeast(0))
                                            }
                                        }
                                    },
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ext.goldAccent,
                                        modifier = Modifier.width(24.dp)
                                    )
                                    if (media.type == MediaType.VIDEO) {
                                        VideoThumbnailImage(
                                            videoUri = media.uri,
                                            contentDescription = media.displayName,
                                            modifier = Modifier
                                                .width(52.dp)
                                                .height(32.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .border(1.dp, ext.borderSubtle, RoundedCornerShape(6.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(
                                            when (media.type) {
                                                MediaType.AUDIO -> Icons.Default.MusicNote
                                                else -> Icons.Default.PhotoLibrary
                                            },
                                            contentDescription = null,
                                            tint = ext.goldAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(media.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${media.type} • ${if (media.durationMs > 0) FormatUtils.formatDuration(media.durationMs) else FormatUtils.formatSize(media.sizeBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (idx > 0) {
                                        IconButton(onClick = {
                                            val uris = entries.map { it.uri }.toMutableList()
                                            val tmp = uris[idx - 1]; uris[idx - 1] = uris[idx]; uris[idx] = tmp
                                            onReorderItems(active.id, uris)
                                        }) {
                                            Icon(Icons.Default.ArrowUpward, contentDescription = "Naikkan urutan", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    if (idx < entries.lastIndex) {
                                        IconButton(onClick = {
                                            val uris = entries.map { it.uri }.toMutableList()
                                            val tmp = uris[idx + 1]; uris[idx + 1] = uris[idx]; uris[idx] = tmp
                                            onReorderItems(active.id, uris)
                                        }) {
                                            Icon(Icons.Default.ArrowDownward, contentDescription = "Turunkan urutan", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(onClick = { onRemoveFromPlaylist(active.id, media.uri) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus dari playlist", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddMediaPicker) {
            MultiSelectMediaPickerDialog(
                available = allMedia.filter { m ->
                    val isPlayable = m.type == MediaType.VIDEO || m.type == MediaType.AUDIO
                    isPlayable && (active.category == "MIXED" || m.type == active.category)
                },
                existingUris = entries.map { it.uri }.toSet(),
                onAdd = { uris ->
                    onAddMultipleToPlaylist(active.id, uris)
                    showAddMediaPicker = false
                },
                onDismiss = { showAddMediaPicker = false }
            )
        }
    } else {
        Scaffold(
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showCreate = true },
                    containerColor = ext.goldAccent,
                    contentColor = ext.onAccent,
                    modifier = Modifier.testTag("playlist_create_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Buat playlist")
                }
            }
        ) { inner ->
            Column(modifier = Modifier.fillMaxSize().padding(bottom = inner.calculateBottomPadding())) {
                LuxuryTopBar(title = "Playlist Saya", subtitle = "${playlists.size} playlist • Urut & acak", onBack = onBack)
                if (playlists.isEmpty()) {
                    LuxuryEmptyState(
                        Icons.AutoMirrored.Filled.QueueMusic,
                        "Belum ada playlist",
                        "Buat playlist Musik, Video, atau Campuran lalu pilih Putar Berurutan atau Putar Acak.",
                        "Buat Playlist",
                        { showCreate = true }
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(playlists, key = { it.id }) { pl ->
                            val plItems = itemsForPlaylist(pl.id)
                            val plAudio = plItems.filter { it.type == MediaType.AUDIO }
                            val plVideo = plItems.filter { it.type == MediaType.VIDEO }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { selectedPlaylist = pl },
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(ext.goldAccent.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = ext.goldAccent)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${plItems.size} item • ${pl.category}" + (if (pl.description.isNotBlank()) " • ${pl.description}" else ""),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { editingPlaylist = pl }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Ubah daftar putar")
                                        }
                                        IconButton(onClick = { deletingPlaylist = pl }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Hapus playlist", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    if (plAudio.isNotEmpty() || plVideo.isNotEmpty()) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    if (plAudio.isNotEmpty() && (pl.category == "AUDIO" || plVideo.isEmpty())) {
                                                        onPlayAudioPlaylist(plAudio, 0, false)
                                                    } else {
                                                        onPlayVideoPlaylist(plVideo, 0, false)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Berurutan", maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    if (plAudio.isNotEmpty() && (pl.category == "AUDIO" || plVideo.isEmpty())) {
                                                        onPlayAudioPlaylist(plAudio, 0, true)
                                                    } else {
                                                        onPlayVideoPlaylist(plVideo, 0, true)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.goldAccent)
                                                Spacer(Modifier.width(4.dp))
                                                Text("Acak", maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("MIXED") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Playlist Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama playlist") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("playlist_name_input"))
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Deskripsi (opsional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Kategori:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("MIXED" to "Video & Audio", "AUDIO" to "Musik", "VIDEO" to "Video")) { (k, l) ->
                            FilterChip(selected = category == k, onClick = { category = k }, label = { Text(l) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { if (name.isNotBlank()) { onCreatePlaylist(name, desc, category); showCreate = false } },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent, contentColor = ext.onAccent),
                    modifier = Modifier.testTag("playlist_save_button")
                ) { Text("Buat") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Batal") } }
        )
    }

    editingPlaylist?.let { pl ->
        var name by remember(pl.id) { mutableStateOf(pl.name) }
        var desc by remember(pl.id) { mutableStateOf(pl.description) }
        AlertDialog(
            onDismissRequest = { editingPlaylist = null },
            title = { Text("Ubah Daftar Putar") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama playlist") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Deskripsi") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) onRenamePlaylist(pl.id, name, desc)
                    editingPlaylist = null
                }, colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent, contentColor = ext.onAccent)) {
                    Text("Simpan")
                }
            },
            dismissButton = { TextButton(onClick = { editingPlaylist = null }) { Text("Batal") } }
        )
    }

    deletingPlaylist?.let { pl ->
        ConfirmDeleteDialog(
            itemName = pl.name,
            onConfirm = {
                onDeletePlaylist(pl.id)
                if (selectedPlaylist?.id == pl.id) selectedPlaylist = null
            },
            onDismiss = { deletingPlaylist = null }
        )
    }
}

@Composable
private fun MultiSelectMediaPickerDialog(
    available: List<MediaItemEntity>,
    existingUris: Set<String>,
    onAdd: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalLembataColors.current
    var checked by remember { mutableStateOf(setOf<String>()) }
    var search by remember { mutableStateOf("") }
    val candidates = remember(available, existingUris, search) {
        available
            .filter { it.type == MediaType.VIDEO || it.type == MediaType.AUDIO }
            .filter { it.uri !in existingUris }
            .filter { search.isBlank() || it.displayName.contains(search, true) || it.artist.contains(search, true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Video / Audio (${checked.size})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Cari video atau lagu...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (candidates.isEmpty()) {
                    Text("Tidak ada media baru untuk ditambahkan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(candidates, key = { it.uri }) { m ->
                            val isOn = m.uri in checked
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { checked = if (isOn) checked - m.uri else checked + m.uri }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = isOn, onCheckedChange = { checked = if (it) checked + m.uri else checked - m.uri })
                                if (m.type == MediaType.VIDEO) {
                                    VideoThumbnailImage(
                                        videoUri = m.uri,
                                        contentDescription = m.displayName,
                                        modifier = Modifier
                                            .width(44.dp)
                                            .height(28.dp)
                                            .clip(RoundedCornerShape(5.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.displayName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(m.type, style = MaterialTheme.typography.labelSmall, color = ext.goldAccent)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(checked.toList()) },
                enabled = checked.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent, contentColor = ext.onAccent)
            ) { Text("Tambahkan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
