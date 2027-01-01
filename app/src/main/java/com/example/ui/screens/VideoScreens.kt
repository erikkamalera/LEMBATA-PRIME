package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.Rational
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.core.database.MediaItemEntity
import com.example.core.database.PlaylistEntity
import com.example.core.util.FormatUtils
import com.example.media.AudioEffectsEngine
import com.example.media.AudioGenres
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.AudioGenreSheet
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.LuxuryTopBar
import com.example.ui.components.MediaInfoDialog
import com.example.ui.components.RenameMediaDialog
import com.example.ui.components.VideoThumbnailImage
import com.example.ui.components.shareMedia
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.ObsidianBlack
import kotlinx.coroutines.delay

@Composable
fun VideoLibraryScreen(
    videos: List<MediaItemEntity>,
    playlists: List<PlaylistEntity> = emptyList(),
    onScanNow: () -> Unit,
    onOpenVideo: (MediaItemEntity, List<MediaItemEntity>, Boolean) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onRenameVideo: (MediaItemEntity, String) -> Unit = { _, _ -> },
    onDeleteVideo: (MediaItemEntity) -> Unit = {},
    onAddToPlaylist: (Long, String) -> Unit = { _, _ -> },
    onCreatePlaylist: (String) -> Unit = {},
    onOpenEditor: (String, MediaItemEntity?) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current
    var filter by remember { mutableStateOf("SEMUA") }
    var sortMode by remember { mutableStateOf("TERBARU") }
    var showSortMenu by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var isGridView by remember { mutableStateOf(false) }
    var openMenuUri by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<MediaItemEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<MediaItemEntity?>(null) }
    var playlistTarget by remember { mutableStateOf<MediaItemEntity?>(null) }
    var infoTarget by remember { mutableStateOf<MediaItemEntity?>(null) }

    val filtered = remember(videos, filter, search, sortMode) {
        var list = when (filter) {
            "LANJUTKAN" -> videos.filter { it.lastPositionMs > 0L }
            "FAVORIT" -> videos.filter { it.isFavorite }
            else -> videos
        }
        if (search.isNotBlank()) {
            list = list.filter { it.displayName.contains(search, true) || it.bucketName.contains(search, true) }
        }
        when (sortMode) {
            "NAMA" -> list.sortedBy { it.displayName.lowercase() }
            "DURASI" -> list.sortedByDescending { it.durationMs }
            "UKURAN" -> list.sortedByDescending { it.sizeBytes }
            else -> list
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(
            title = "Video",
            subtitle = "${videos.size} video di perangkat",
            actions = {
                IconButton(
                    onClick = { onOpenEditor("TRIM_VIDEO", null) },
                    modifier = Modifier.testTag("video_open_editor_button")
                ) {
                    Icon(Icons.Default.ContentCut, contentDescription = "Buka Editor Video", tint = ext.goldAccent)
                }
                Box {
                    IconButton(onClick = { showSortMenu = true }, modifier = Modifier.testTag("video_sort_button")) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Urutkan video", tint = ext.goldAccent)
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        listOf("TERBARU" to "Terbaru", "NAMA" to "Nama A–Z", "DURASI" to "Durasi Terpanjang", "UKURAN" to "Ukuran Terbesar").forEach { (k, l) ->
                            DropdownMenuItem(text = { Text(l) }, onClick = { sortMode = k; showSortMenu = false })
                        }
                    }
                }
                IconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier.testTag("video_view_mode_toggle")
                ) {
                    Icon(
                        if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                        contentDescription = if (isGridView) "Tampilan daftar" else "Tampilan grid preview",
                        tint = ext.goldAccent
                    )
                }
                if (filtered.size > 1) {
                    IconButton(onClick = { onOpenVideo(filtered.first(), filtered, true) }) {
                        Icon(Icons.Default.Shuffle, contentDescription = "Putar acak video", tint = ext.goldAccent)
                    }
                }
                IconButton(onClick = { showSearch = !showSearch }, modifier = Modifier.testTag("video_search_toggle")) {
                    Icon(Icons.Default.Search, contentDescription = "Cari video", tint = ext.goldAccent)
                }
            }
        )
        if (showSearch) {
            val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Cari video...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ext.goldAccent) },
                trailingIcon = if (search.isNotBlank()) {
                    {
                        IconButton(onClick = { search = "" }, modifier = Modifier.testTag("video_search_clear")) {
                            Icon(Icons.Default.Close, contentDescription = "Hapus pencarian")
                        }
                    }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag("video_search_input"),
                shape = RoundedCornerShape(14.dp)
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listOf("SEMUA" to "Semua Video", "LANJUTKAN" to "Lanjutkan", "FAVORIT" to "Favorit")) { (key, label) ->
                FilterChip(selected = filter == key, onClick = { filter = key }, label = { Text(label) })
            }
        }

        if (filtered.isEmpty()) {
            val emptyTitle = when {
                search.isNotBlank() -> "Video tidak ditemukan"
                filter == "LANJUTKAN" -> "Belum ada video dilanjutkan"
                filter == "FAVORIT" -> "Belum ada video favorit"
                else -> "Belum ada video lokal"
            }
            val emptyDesc = when {
                search.isNotBlank() -> "Tidak ada video yang cocok dengan \"$search\"."
                filter == "LANJUTKAN" -> "Tonton video terlebih dahulu agar progresnya tersimpan otomatis."
                filter == "FAVORIT" -> "Ketuk ikon hati pada video untuk menyimpannya di sini."
                else -> "Berikan izin media atau pindai perangkat untuk memutar MP4, MKV, WEBM, AVI, MOV, dan lainnya."
            }
            LuxuryEmptyState(
                icon = if (search.isNotBlank()) Icons.Default.Search else Icons.Default.VideoLibrary,
                title = emptyTitle,
                description = emptyDesc,
                actionLabel = if (search.isNotBlank()) "Hapus Pencarian" else "Pindai Video",
                onAction = if (search.isNotBlank()) ({ search = "" }) else onScanNow
            )
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                gridItems(filtered, key = { it.uri }) { vid ->
                    val resumeRatio = if (vid.durationMs > 0L) (vid.lastPositionMs.toFloat() / vid.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                    val extBadge = videoFormatBadge(vid)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenVideo(vid, filtered, false) }
                            .testTag("video_card_${vid.mediaStoreId}"),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center
                            ) {
                                VideoThumbnailImage(
                                    videoUri = vid.uri,
                                    contentDescription = vid.displayName,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianBlack.copy(alpha = 0.65f))
                                        .border(1.dp, ext.goldAccent.copy(alpha = 0.7f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(20.dp))
                                }
                                if (extBadge.isNotEmpty()) {
                                    Text(
                                        text = extBadge,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ObsidianBlack,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                            .background(ext.goldAccent.copy(alpha = 0.92f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                if (vid.durationMs > 0) {
                                    Text(
                                        text = FormatUtils.formatDuration(vid.durationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .background(ObsidianBlack.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (resumeRatio > 0.02f) {
                                LinearProgressIndicator(
                                    progress = { resumeRatio },
                                    modifier = Modifier.fillMaxWidth().height(3.dp),
                                    color = ext.goldAccent,
                                    trackColor = ext.borderSubtle
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(vid.displayName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        FormatUtils.formatSize(vid.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { openMenuUri = vid.uri },
                                        modifier = Modifier.testTag("video_more_${vid.mediaStoreId}")
                                    ) {
                                        Icon(
                                            Icons.Default.MoreVert,
                                            contentDescription = "Menu lainnya",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    VideoOverflowMenu(
                                        expanded = openMenuUri == vid.uri,
                                        isFavorite = vid.isFavorite,
                                        onDismiss = { openMenuUri = null },
                                        onTrim = { openMenuUri = null; onOpenEditor("TRIM_VIDEO", vid) },
                                        onRename = { openMenuUri = null; renameTarget = vid },
                                        onDelete = { openMenuUri = null; deleteTarget = vid },
                                        onToggleFavorite = { openMenuUri = null; onToggleFavorite(vid) },
                                        onAddToPlaylist = { openMenuUri = null; playlistTarget = vid },
                                        onShare = { openMenuUri = null; shareMedia(context, vid) },
                                        onInfo = { openMenuUri = null; infoTarget = vid }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.uri }) { vid ->
                    val resumeRatio = if (vid.durationMs > 0L) (vid.lastPositionMs.toFloat() / vid.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                    val extBadge = videoFormatBadge(vid)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenVideo(vid, filtered, false) }
                            .testTag("video_card_${vid.mediaStoreId}"),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .width(136.dp)
                                    .height(78.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, ext.goldAccent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center
                            ) {
                                VideoThumbnailImage(
                                    videoUri = vid.uri,
                                    contentDescription = vid.displayName,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianBlack.copy(alpha = 0.65f))
                                        .border(1.dp, ext.goldAccent.copy(alpha = 0.7f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(18.dp))
                                }
                                if (extBadge.isNotEmpty()) {
                                    Text(
                                        text = extBadge,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ObsidianBlack,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(4.dp)
                                            .background(ext.goldAccent.copy(alpha = 0.92f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                                if (vid.durationMs > 0) {
                                    Text(
                                        text = FormatUtils.formatDuration(vid.durationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .background(ObsidianBlack.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(vid.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "${FormatUtils.formatSize(vid.sizeBytes)} • ${vid.bucketName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                if (resumeRatio > 0.02f) {
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { resumeRatio },
                                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(99.dp)),
                                        color = ext.goldAccent,
                                        trackColor = ext.borderSubtle
                                    )
                                }
                            }
                            Box {
                                IconButton(
                                    onClick = { openMenuUri = vid.uri },
                                    modifier = Modifier.testTag("video_more_${vid.mediaStoreId}")
                                ) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = "Menu lainnya",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                VideoOverflowMenu(
                                    expanded = openMenuUri == vid.uri,
                                    isFavorite = vid.isFavorite,
                                    onDismiss = { openMenuUri = null },
                                    onTrim = { openMenuUri = null; onOpenEditor("TRIM_VIDEO", vid) },
                                    onRename = { openMenuUri = null; renameTarget = vid },
                                    onDelete = { openMenuUri = null; deleteTarget = vid },
                                    onToggleFavorite = { openMenuUri = null; onToggleFavorite(vid) },
                                    onAddToPlaylist = { openMenuUri = null; playlistTarget = vid },
                                    onShare = { openMenuUri = null; shareMedia(context, vid) },
                                    onInfo = { openMenuUri = null; infoTarget = vid }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        RenameMediaDialog(
            currentName = target.displayName,
            onConfirm = { newName -> onRenameVideo(target, newName) },
            onDismiss = { renameTarget = null }
        )
    }
    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            itemName = target.displayName,
            onConfirm = { onDeleteVideo(target) },
            onDismiss = { deleteTarget = null }
        )
    }
    playlistTarget?.let { target ->
        AddToPlaylistDialog(
            playlists = playlists,
            onPick = { onAddToPlaylist(it, target.uri) },
            onCreateNew = { onCreatePlaylist(it) },
            onDismiss = { playlistTarget = null }
        )
    }
    infoTarget?.let { target ->
        MediaInfoDialog(target) { infoTarget = null }
    }
}

@Composable
private fun VideoOverflowMenu(
    expanded: Boolean,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onTrim: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onInfo: () -> Unit
) {
    val ext = LocalLembataColors.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Potong / Gabung Video") },
            leadingIcon = { Icon(Icons.Default.ContentCut, contentDescription = null, tint = ext.goldAccent) },
            onClick = onTrim
        )
        DropdownMenuItem(
            text = { Text("Ubah nama file") },
            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
            onClick = onRename
        )
        DropdownMenuItem(
            text = { Text(if (isFavorite) "Hapus dari Favorit" else "Tambah ke Favorit") },
            leadingIcon = {
                Icon(
                    if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = null,
                    tint = ext.goldAccent
                )
            },
            onClick = onToggleFavorite
        )
        DropdownMenuItem(
            text = { Text("Tambah ke Playlist") },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
            onClick = onAddToPlaylist
        )
        DropdownMenuItem(
            text = { Text("Bagikan") },
            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
            onClick = onShare
        )
        DropdownMenuItem(
            text = { Text("Info File") },
            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
            onClick = onInfo
        )
        DropdownMenuItem(
            text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            onClick = onDelete
        )
    }
}

private fun videoFormatBadge(vid: MediaItemEntity): String {
    val fromName = vid.displayName.substringAfterLast('.', "").uppercase()
    if (fromName.length in 2..4 && fromName.all { it.isLetterOrDigit() }) return fromName
    return vid.mimeType.substringAfterLast('/').uppercase().take(4)
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    video: MediaItemEntity,
    videoQueue: List<MediaItemEntity> = listOf(video),
    initialShuffle: Boolean = false,
    playlists: List<PlaylistEntity>,
    initialSpeed: Float,
    initialGenre: String = "Normal",
    initialBassBoost: Int = 0,
    initialVirtualizer: Int = 0,
    onSaveAudioProfile: (String, Int, Int) -> Unit = { _, _, _ -> },
    onBack: () -> Unit,
    onSavePosition: (String, Long) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onAddToPlaylist: (Long, String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onOpenDualDeckMixer: (MediaItemEntity) -> Unit = {},
    onOpenEditor: (MediaItemEntity) -> Unit = {},
    onMixSaved: (savedUri: String, fileName: String) -> Unit = { _, _ -> },
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val ext = LocalLembataColors.current

    val queue = remember(videoQueue, video) { videoQueue.ifEmpty { listOf(video) } }
    var currentIndex by remember(video.uri, queue) {
        mutableIntStateOf(queue.indexOfFirst { it.uri == video.uri }.coerceAtLeast(0))
    }
    val currentVideo = queue.getOrElse(currentIndex) { video }

    var shuffleEnabled by remember { mutableStateOf(initialShuffle) }
    // REPEAT_MODE_OFF = Sekali lalu lanjut ke video berikutnya; REPEAT_MODE_ONE = Ulang video ini; REPEAT_MODE_ALL = Ulang semua
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(currentVideo.lastPositionMs) }
    var durationMs by remember { mutableLongStateOf(currentVideo.durationMs.coerceAtLeast(1L)) }
    var speed by remember { mutableFloatStateOf(initialSpeed) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var showSleepMenu by remember { mutableStateOf(false) }
    var sleepRemainingSec by remember { mutableIntStateOf(0) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var showInfo by remember { mutableStateOf(false) }
    var showPlaylist by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showGenreSheet by remember { mutableStateOf(false) }
    var externalSubtitleUri by remember { mutableStateOf<Uri?>(null) }

    // Live Music Genre / DSP Audio Effects attached to the video player audioSessionId
    val videoFxEngine = remember { AudioEffectsEngine() }
    var activeGenre by remember { mutableStateOf(initialGenre) }
    var bassBoost by remember { mutableIntStateOf(initialBassBoost) }
    var virtualizer by remember { mutableIntStateOf(initialVirtualizer) }
    var loudnessGain by remember { mutableIntStateOf(AudioGenres.find(initialGenre).defaultLoudness) }
    var eqEnabled by remember { mutableStateOf(true) }
    var bandFactors by remember { mutableStateOf(AudioGenres.find(initialGenre).bandFactors) }
    var volumeLevel by remember { mutableFloatStateOf(1f) }
    var pitch by remember { mutableFloatStateOf(1f) }
    var audioFxSupported by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }

    // Pro A-B Loop & Timestamp Bookmarks
    var loopStartMs by remember { mutableStateOf<Long?>(null) }
    var loopEndMs by remember { mutableStateOf<Long?>(null) }
    var bookmarks by remember(currentVideo.uri) { mutableStateOf(listOf<Long>()) }

    val goNextVideo: () -> Unit = {
        if (queue.size > 1) {
            onSavePosition(currentVideo.uri, 0L)
            currentIndex = if (shuffleEnabled) {
                (queue.indices - currentIndex).randomOrNull() ?: currentIndex
            } else {
                (currentIndex + 1) % queue.size
            }
            loopStartMs = null
            loopEndMs = null
        }
    }

    val goPreviousVideo: () -> Unit = {
        if (queue.size > 1) {
            currentIndex = if (currentIndex > 0) currentIndex - 1 else queue.lastIndex
            loopStartMs = null
            loopEndMs = null
        }
    }

    val exoPlayer = remember(currentVideo.uri, externalSubtitleUri) {
        ExoPlayer.Builder(context).build().apply {
            val builder = MediaItem.Builder().setUri(Uri.parse(currentVideo.uri))
            externalSubtitleUri?.let { subUri ->
                val mime = if (subUri.toString().endsWith(".vtt", true)) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
                builder.setSubtitleConfigurations(
                    listOf(
                        MediaItem.SubtitleConfiguration.Builder(subUri)
                            .setMimeType(mime)
                            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                            .build()
                    )
                )
            }
            setMediaItem(builder.build())
            playbackParameters = PlaybackParameters(speed, pitch)
            if (currentVideo.lastPositionMs > 1000L && currentVideo.lastPositionMs < currentVideo.durationMs - 2000L) {
                seekTo(currentVideo.lastPositionMs)
            }
            prepare()
            playWhenReady = true
        }
    }

    val resetVideoLiveMix: () -> Unit = {
        speed = 1.0f
        pitch = 1.0f
        exoPlayer.playbackParameters = PlaybackParameters(1.0f, 1.0f)
        val flat = listOf(0f, 0f, 0f, 0f, 0f)
        activeGenre = "Normal"
        bandFactors = flat
        bassBoost = 0
        virtualizer = 0
        loudnessGain = 0
        videoFxEngine.setEnabled(false)
        videoFxEngine.applyBands(flat)
        videoFxEngine.setBassBoost(0)
        videoFxEngine.setVirtualizer(0)
        videoFxEngine.setLoudnessGain(0)
    }

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) externalSubtitleUri = uri
    }

    val latestRepeatMode by androidx.compose.runtime.rememberUpdatedState(repeatMode)
    val latestCurrentIndex by androidx.compose.runtime.rememberUpdatedState(currentIndex)
    val latestShuffleEnabled by androidx.compose.runtime.rememberUpdatedState(shuffleEnabled)
    val latestQueue by androidx.compose.runtime.rememberUpdatedState(queue)
    val latestGoNextVideo by androidx.compose.runtime.rememberUpdatedState(goNextVideo)
    val latestVideoUri by androidx.compose.runtime.rememberUpdatedState(currentVideo.uri)
    val latestActiveGenre by androidx.compose.runtime.rememberUpdatedState(activeGenre)
    val latestBassBoost by androidx.compose.runtime.rememberUpdatedState(bassBoost)
    val latestVirtualizer by androidx.compose.runtime.rememberUpdatedState(virtualizer)

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(1L)
                    audioFxSupported = videoFxEngine.attach(
                        exoPlayer.audioSessionId,
                        latestActiveGenre,
                        latestBassBoost,
                        latestVirtualizer
                    )
                } else if (state == Player.STATE_ENDED) {
                    when (latestRepeatMode) {
                        Player.REPEAT_MODE_ONE -> {
                            exoPlayer.seekTo(0L)
                            exoPlayer.play()
                        }
                        Player.REPEAT_MODE_ALL -> {
                            if (latestQueue.size > 1) latestGoNextVideo()
                            else {
                                exoPlayer.seekTo(0L)
                                exoPlayer.play()
                            }
                        }
                        else -> {
                            // Sekali saja langsung ke video berikutnya
                            if (latestCurrentIndex < latestQueue.lastIndex || (latestShuffleEnabled && latestQueue.size > 1)) {
                                latestGoNextVideo()
                            }
                        }
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            onSavePosition(latestVideoUri, exoPlayer.currentPosition)
            exoPlayer.removeListener(listener)
            videoFxEngine.release()
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(exoPlayer, isPlaying, loopStartMs, loopEndMs) {
        while (true) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            positionMs = pos
            val a = loopStartMs
            val b = loopEndMs
            if (a != null && b != null && b > a + 500L && pos >= b) {
                exoPlayer.seekTo(a)
            }
            delay(350L)
        }
    }

    LaunchedEffect(sleepRemainingSec) {
        if (sleepRemainingSec > 0) {
            delay(1000L)
            sleepRemainingSec--
            if (sleepRemainingSec == 0) exoPlayer.pause()
        }
    }

    val repeatLabel = when (repeatMode) {
        Player.REPEAT_MODE_ONE -> "Ulang 1"
        Player.REPEAT_MODE_ALL -> "Ulang Semua"
        else -> "Sekali → Lanjut"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isLocked) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        if (!isLocked) {
                            val third = size.width / 3f
                            when {
                                offset.x < third -> {
                                    val t = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                    exoPlayer.seekTo(t)
                                    gestureHudText = "-10 dtk"
                                }
                                offset.x > third * 2f -> {
                                    val t = (exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs)
                                    exoPlayer.seekTo(t)
                                    gestureHudText = "+10 dtk"
                                }
                                else -> if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            }
                        }
                    }
                )
            }
            .pointerInput(isLocked) {
                if (isLocked) return@pointerInput
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        val delta = (dragAmount * 120).toLong()
                        val target = (exoPlayer.currentPosition + delta).coerceIn(0L, durationMs)
                        exoPlayer.seekTo(target)
                        positionMs = target
                        gestureHudText = "Seek: ${FormatUtils.formatDuration(target)}"
                    },
                    onDragEnd = { gestureHudText = null }
                )
            }
            .pointerInput(isLocked) {
                if (isLocked) return@pointerInput
                detectVerticalDragGestures(
                    onVerticalDrag = { change, dragAmount ->
                        val isRight = change.position.x > size.width / 2f
                        if (isRight) {
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            val delta = if (dragAmount < -14f) 1 else if (dragAmount > 14f) -1 else 0
                            if (delta != 0) {
                                val next = (curVol + delta).coerceIn(0, maxVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                gestureHudText = "Volume: ${(next * 100) / maxVol}%"
                            }
                        } else if (activity != null) {
                            val attrs = activity.window.attributes
                            val cur = if (attrs.screenBrightness < 0f) 0.5f else attrs.screenBrightness
                            val next = (cur - dragAmount / 700f).coerceIn(0.05f, 1.0f)
                            attrs.screenBrightness = next
                            activity.window.attributes = attrs
                            gestureHudText = "Kecerahan: ${(next * 100).toInt()}%"
                        }
                    },
                    onDragEnd = { gestureHudText = null }
                )
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    this.resizeMode = resizeMode
                }
            },
            update = { view ->
                view.player = exoPlayer
                view.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        LaunchedEffect(gestureHudText) {
            val hud = gestureHudText
            if (hud != null && (hud.startsWith("+") || hud.startsWith("-"))) {
                delay(700L)
                gestureHudText = null
            }
        }

        if (gestureHudText != null) {
            Surface(
                modifier = Modifier.align(Alignment.Center),
                color = ObsidianBlack.copy(alpha = 0.8f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    gestureHudText.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.goldAccent,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }

        if (controlsVisible) {
            if (isLocked) {
                IconButton(
                    onClick = { isLocked = false },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(20.dp)
                        .background(ObsidianBlack.copy(alpha = 0.72f), CircleShape)
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = "Unlock screen", tint = ext.goldAccent)
                }
            } else {
                // Top Control Bar with smooth cinema gradient scrim + notch safe-area
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(ObsidianBlack.copy(alpha = 0.88f), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            currentVideo.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${currentIndex + 1}/${queue.size} • $repeatLabel • ${speed}x • $activeGenre",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.goldAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { showQueueSheet = true }) {
                        Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Antrean video", tint = Color.White)
                    }
                    IconButton(onClick = { subtitlePicker.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Default.Subtitles, contentDescription = "Load subtitle", tint = if (externalSubtitleUri != null) ext.goldAccent else Color.White)
                    }
                    IconButton(onClick = { onToggleFavorite(currentVideo) }) {
                        Icon(if (currentVideo.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "Favorite", tint = ext.goldAccent)
                    }
                    IconButton(onClick = { shareMedia(context, currentVideo) }) {
                        Icon(Icons.Default.Share, contentDescription = "Bagikan video", tint = Color.White)
                    }
                    IconButton(onClick = { showPlaylist = true }) {
                        Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Add to playlist", tint = Color.White)
                    }
                    IconButton(onClick = { showInfo = true }) {
                        Icon(Icons.Default.Info, contentDescription = "Media info", tint = Color.White)
                    }
                }

                // Center Transport Controls (Prev / -10s / Play-Pause / +10s / Next)
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (queue.size > 1) {
                        IconButton(
                            onClick = goPreviousVideo,
                            modifier = Modifier.size(48.dp).background(ObsidianBlack.copy(alpha = 0.55f), CircleShape)
                        ) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Video sebelumnya", tint = Color.White)
                        }
                    }
                    IconButton(
                        onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                        modifier = Modifier.size(52.dp).background(ObsidianBlack.copy(alpha = 0.55f), CircleShape)
                    ) {
                        Icon(Icons.Default.Replay10, contentDescription = "Back 10s", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    IconButton(
                        onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFF2CC9FF), Color(0xFF146DFF))))
                            .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                            .testTag("video_play_pause")
                    ) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play or pause",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    IconButton(
                        onClick = { exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs)) },
                        modifier = Modifier.size(52.dp).background(ObsidianBlack.copy(alpha = 0.55f), CircleShape)
                    ) {
                        Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    if (queue.size > 1) {
                        IconButton(
                            onClick = goNextVideo,
                            modifier = Modifier.size(48.dp).background(ObsidianBlack.copy(alpha = 0.55f), CircleShape)
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Video berikutnya", tint = Color.White)
                        }
                    }
                }

                // Bottom Controls with smooth cinema gradient scrim + gesture bar safe-area
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.90f))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    // Explicit Repeat, Mixing, Potong Video, Genre Musik, and Bookmarks bar
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { onOpenDualDeckMixer(currentVideo) },
                                label = { Text("Studio Audio", maxLines = 1) },
                                leadingIcon = { Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("video_audio_studio_button")
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { onOpenEditor(currentVideo) },
                                label = { Text("Potong", maxLines = 1) },
                                leadingIcon = { Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("video_trim_chip")
                            )
                        }
                        item {
                            FilterChip(
                                selected = activeGenre != "Normal",
                                onClick = { showGenreSheet = true },
                                label = { Text("Genre: $activeGenre", maxLines = 1) },
                                leadingIcon = { Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("video_genre_button")
                            )
                        }
                        item {
                            FilterChip(
                                selected = repeatMode == Player.REPEAT_MODE_OFF,
                                onClick = { repeatMode = Player.REPEAT_MODE_OFF },
                                label = { Text("Sekali → Lanjut", maxLines = 1) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = repeatMode == Player.REPEAT_MODE_ONE,
                                onClick = { repeatMode = Player.REPEAT_MODE_ONE },
                                label = { Text("Ulang 1", maxLines = 1) },
                                leadingIcon = { Icon(Icons.Default.RepeatOne, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = repeatMode == Player.REPEAT_MODE_ALL,
                                onClick = { repeatMode = Player.REPEAT_MODE_ALL },
                                label = { Text("Ulang Semua", maxLines = 1) },
                                leadingIcon = { Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                        itemsIndexed(bookmarks) { idx, markMs ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    exoPlayer.seekTo(markMs)
                                    gestureHudText = "Momen #${idx + 1}: ${FormatUtils.formatDuration(markMs)}"
                                },
                                label = { Text("Momen ${FormatUtils.formatDuration(markMs)}", maxLines = 1) }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(FormatUtils.formatDuration(positionMs), style = MaterialTheme.typography.labelMedium, color = Color.White)
                        Slider(
                            value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                            onValueChange = { positionMs = it.toLong() },
                            onValueChangeFinished = { exoPlayer.seekTo(positionMs) },
                            valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                            colors = SliderDefaults.colors(thumbColor = ext.goldAccent, activeTrackColor = ext.goldAccent),
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                        val remainMs = (durationMs - positionMs).coerceAtLeast(0L)
                        Text(
                            "-${FormatUtils.formatDuration(remainMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { shuffleEnabled = !shuffleEnabled }) {
                            Icon(Icons.Default.Shuffle, contentDescription = "Putar acak atau berurutan", tint = if (shuffleEnabled) ext.goldAccent else Color.White)
                        }
                        IconButton(onClick = {
                            isMuted = !isMuted
                            exoPlayer.volume = if (isMuted) 0f else 1f
                            gestureHudText = if (isMuted) "Audio Dibisukan" else "Audio Aktif"
                        }) {
                            Icon(
                                if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Bunyikan video" else "Bisukan video",
                                tint = if (isMuted) MaterialTheme.colorScheme.error else Color.White
                            )
                        }
                        IconButton(onClick = {
                            val mark = exoPlayer.currentPosition.coerceAtLeast(0L)
                            if (bookmarks.none { kotlin.math.abs(it - mark) < 2000L }) {
                                bookmarks = (bookmarks + mark).sorted()
                                gestureHudText = "Ditandai: ${FormatUtils.formatDuration(mark)}"
                            }
                        }) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Tandai momen video", tint = if (bookmarks.isNotEmpty()) ext.goldAccent else Color.White)
                        }
                        IconButton(onClick = {
                            // A-B Loop toggle
                            when {
                                loopStartMs == null -> {
                                    val startPos = exoPlayer.currentPosition
                                    loopStartMs = startPos
                                    gestureHudText = "Loop A: ${FormatUtils.formatDuration(startPos)}"
                                }
                                loopEndMs == null -> {
                                    loopEndMs = exoPlayer.currentPosition
                                    gestureHudText = "Loop A–B Aktif"
                                }
                                else -> {
                                    loopStartMs = null
                                    loopEndMs = null
                                    gestureHudText = "Loop A–B Nonaktif"
                                }
                            }
                        }) {
                            Icon(Icons.Default.Loop, contentDescription = "A-B Loop", tint = if (loopStartMs != null) ext.goldAccent else Color.White)
                        }
                        IconButton(onClick = { isLocked = true }) {
                            Icon(Icons.Default.Lock, contentDescription = "Lock controls", tint = Color.White)
                        }
                        Box {
                            IconButton(onClick = { showSpeedMenu = true }) {
                                Icon(Icons.Default.Speed, contentDescription = "Playback speed", tint = ext.goldAccent)
                            }
                            DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                                listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f).forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text("${s}x") },
                                        onClick = {
                                            speed = s
                                            exoPlayer.playbackParameters = PlaybackParameters(s)
                                            showSpeedMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        IconButton(onClick = {
                            resizeMode = when (resizeMode) {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        }) {
                            Icon(Icons.Default.AspectRatio, contentDescription = "Aspect ratio", tint = Color.White)
                        }
                        IconButton(onClick = {
                            val isLand = activity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            activity?.requestedOrientation = if (isLand) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        }) {
                            Icon(Icons.Default.ScreenRotation, contentDescription = "Rotate screen", tint = Color.White)
                        }
                        Box {
                            IconButton(onClick = { showSleepMenu = true }) {
                                Icon(Icons.Default.Bedtime, contentDescription = "Sleep timer", tint = if (sleepRemainingSec > 0) ext.goldAccent else Color.White)
                            }
                            DropdownMenu(expanded = showSleepMenu, onDismissRequest = { showSleepMenu = false }) {
                                listOf(0 to "Nonaktif", 15 to "15 menit", 30 to "30 menit", 60 to "60 menit").forEach { (m, label) ->
                                    DropdownMenuItem(text = { Text(label) }, onClick = { sleepRemainingSec = m * 60; showSleepMenu = false })
                                }
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                            IconButton(onClick = {
                                runCatching {
                                    activity.enterPictureInPictureMode(
                                        PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                                    )
                                }
                            }) {
                                Icon(Icons.Default.PictureInPictureAlt, contentDescription = "Picture in picture", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(onDismissRequest = { showQueueSheet = false }) {
            Text(
                "Antrean Video (${queue.size}) • ${if (shuffleEnabled) "Acak" else "Berurutan"}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(queue, key = { idx, it -> "${idx}_${it.uri}" }) { idx, item ->
                    val active = idx == currentIndex
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                currentIndex = idx
                                loopStartMs = null
                                loopEndMs = null
                                showQueueSheet = false
                            },
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${idx + 1}", style = MaterialTheme.typography.labelMedium, color = ext.goldAccent, modifier = Modifier.width(22.dp))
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
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(FormatUtils.formatDuration(item.durationMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (active) Icon(Icons.Default.PlayArrow, contentDescription = "Sedang diputar", tint = ext.goldAccent)
                        }
                    }
                }
            }
        }
    }

    if (showGenreSheet) {
        AudioGenreSheet(
            activeGenre = activeGenre,
            bassBoost = bassBoost,
            virtualizer = virtualizer,
            loudnessGain = loudnessGain,
            volume = volumeLevel,
            speed = speed,
            pitch = pitch,
            eqEnabled = eqEnabled,
            isPlaying = isPlaying,
            bandFactors = bandFactors,
            audioFxSupported = audioFxSupported,
            onToggleEq = { en ->
                eqEnabled = en
                videoFxEngine.setEnabled(en)
                gestureHudText = if (en) "EQ Aktif" else "EQ Bypass"
            },
            onSelectGenre = { name ->
                val p = AudioGenres.find(name)
                activeGenre = p.name
                bandFactors = p.bandFactors
                bassBoost = p.defaultBass
                virtualizer = p.defaultVirtualizer
                loudnessGain = p.defaultLoudness
                eqEnabled = true
                videoFxEngine.attach(
                    audioSessionId = exoPlayer.audioSessionId,
                    presetName = p.name,
                    bass = p.defaultBass,
                    virtualizer = p.defaultVirtualizer,
                    loudness = p.defaultLoudness,
                    enabled = true,
                    customBands = p.bandFactors
                )
                onSaveAudioProfile(p.name, p.defaultBass, p.defaultVirtualizer)
                gestureHudText = "Genre Audio: ${p.name}"
            },
            onChangeBand = { idx, f ->
                val updated = bandFactors.toMutableList()
                while (updated.size <= idx) updated.add(0f)
                updated[idx] = f
                bandFactors = updated
                activeGenre = "Custom"
                eqEnabled = true
                videoFxEngine.setEnabled(true)
                videoFxEngine.setBandFactor(idx, f)
            },
            onChangeBass = { b ->
                bassBoost = b
                videoFxEngine.setBassBoost(b)
                onSaveAudioProfile(activeGenre, b, virtualizer)
            },
            onChangeVirtualizer = { v ->
                virtualizer = v
                videoFxEngine.setVirtualizer(v)
                onSaveAudioProfile(activeGenre, bassBoost, v)
            },
            onChangeLoudness = { g ->
                loudnessGain = g
                videoFxEngine.setLoudnessGain(g)
            },
            onChangeVolume = { v ->
                volumeLevel = v.coerceIn(0f, 1f)
                isMuted = volumeLevel == 0f
                exoPlayer.volume = volumeLevel
            },
            onChangeSpeed = { s ->
                speed = s.coerceIn(0.5f, 2.5f)
                exoPlayer.playbackParameters = PlaybackParameters(speed, pitch)
            },
            onChangePitch = { p ->
                pitch = p.coerceIn(0.6f, 1.5f)
                exoPlayer.playbackParameters = PlaybackParameters(speed, pitch)
            },
            onDismiss = { showGenreSheet = false }
        )
    }



    if (showInfo) MediaInfoDialog(currentVideo) { showInfo = false }
    if (showPlaylist) AddToPlaylistDialog(playlists, { onAddToPlaylist(it, currentVideo.uri) }, onCreatePlaylist) { showPlaylist = false }
}
