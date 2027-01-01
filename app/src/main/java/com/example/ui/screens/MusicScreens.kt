package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.example.R
import com.example.core.database.MediaItemEntity
import com.example.core.database.PlaylistEntity
import com.example.core.util.FormatUtils
import com.example.media.MusicPlayerState
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.AudioGenreSheet
import com.example.ui.components.AudioVisualizerBars
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.LuxuryTopBar
import com.example.ui.components.MediaInfoDialog
import com.example.ui.components.RenameMediaDialog
import com.example.ui.components.shareMedia
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBlack

@Composable
fun MusicLibraryScreen(
    tracks: List<MediaItemEntity>,
    recentlyPlayed: List<MediaItemEntity>,
    mostPlayed: List<MediaItemEntity>,
    musicState: MusicPlayerState,
    eqPresets: List<String>,
    playlists: List<PlaylistEntity>,
    onScanNow: () -> Unit,
    onPlayQueue: (List<MediaItemEntity>, Int) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onApplyEq: (String, Int, Int) -> Unit,
    onAddToPlaylist: (Long, String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenameTrack: (MediaItemEntity, String) -> Unit = { _, _ -> },
    onDeleteTrack: (MediaItemEntity) -> Unit = {},
    onOpenMixer: (MediaItemEntity?) -> Unit = {},
    onOpenEditor: (String, MediaItemEntity?) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current
    val tabs = listOf("Lagu", "Artis", "Album", "Terbaru", "Populer", "Favorit", "EQ")
    var selectedTab by remember { mutableStateOf("Lagu") }
    var sortMode by remember { mutableStateOf("TERBARU") }
    var showSortMenu by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var playlistTarget by remember { mutableStateOf<MediaItemEntity?>(null) }
    var renameTarget by remember { mutableStateOf<MediaItemEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<MediaItemEntity?>(null) }
    var infoTarget by remember { mutableStateOf<MediaItemEntity?>(null) }
    var openMenuUri by remember { mutableStateOf<String?>(null) }

    val activeTracks = remember(tracks, recentlyPlayed, mostPlayed, selectedTab, search, sortMode) {
        var list = when (selectedTab) {
            "Terbaru" -> recentlyPlayed.filter { it.type == "AUDIO" }
            "Populer" -> mostPlayed.filter { it.type == "AUDIO" }
            "Favorit" -> tracks.filter { it.isFavorite }
            else -> tracks
        }
        if (search.isNotBlank()) {
            list = list.filter {
                it.displayName.contains(search, true) || it.artist.contains(search, true) || it.album.contains(search, true)
            }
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
            title = "Musik",
            subtitle = "${tracks.size} lagu di perangkat",
            actions = {
                IconButton(
                    onClick = { onOpenEditor("TRIM_AUDIO", musicState.currentTrack) },
                    modifier = Modifier.testTag("music_open_editor_button")
                ) {
                    Icon(Icons.Default.ContentCut, contentDescription = "Buka Editor Video", tint = ext.goldAccent)
                }
                IconButton(
                    onClick = { onOpenMixer(musicState.currentTrack) },
                    modifier = Modifier.testTag("music_open_audio_studio_button")
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "Buka Studio Audio", tint = ext.goldAccent)
                }
                Box {
                    IconButton(onClick = { showSortMenu = true }, modifier = Modifier.testTag("music_sort_button")) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Urutkan musik", tint = ext.goldAccent)
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        listOf("TERBARU" to "Terbaru", "NAMA" to "Nama A–Z", "DURASI" to "Durasi Terpanjang", "UKURAN" to "Ukuran Terbesar").forEach { (k, l) ->
                            DropdownMenuItem(text = { Text(l) }, onClick = { sortMode = k; showSortMenu = false })
                        }
                    }
                }
                IconButton(onClick = { showSearch = !showSearch }, modifier = Modifier.testTag("music_search_toggle")) {
                    Icon(Icons.Default.Search, contentDescription = "Cari musik", tint = ext.goldAccent)
                }
                if (tracks.isNotEmpty()) {
                    IconButton(onClick = { onPlayQueue(tracks.shuffled(), 0); onOpenNowPlaying() }) {
                        Icon(Icons.Default.Shuffle, contentDescription = "Putar acak semua lagu", tint = ext.goldAccent)
                    }
                }
            }
        )

        if (showSearch) {
            val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Cari lagu, artis, atau album...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ext.goldAccent) },
                trailingIcon = if (search.isNotBlank()) {
                    {
                        IconButton(onClick = { search = "" }, modifier = Modifier.testTag("music_search_clear")) {
                            Icon(Icons.Default.Close, contentDescription = "Hapus pencarian")
                        }
                    }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag("music_search_input"),
                shape = RoundedCornerShape(14.dp)
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs) { t ->
                FilterChip(selected = selectedTab == t, onClick = { selectedTab = t }, label = { Text(t) })
            }
        }

        when (selectedTab) {
            "EQ" -> EqualizerPanel(musicState, eqPresets, onApplyEq)
            "Artis" -> {
                val groups = tracks.groupBy { it.artist.ifBlank { "Unknown Artist" } }.entries.sortedBy { it.key }
                if (groups.isEmpty()) {
                    LuxuryEmptyState(Icons.Default.MusicNote, "Belum ada artis", "Pindai musik perangkat Anda terlebih dahulu.", "Pindai Musik", onScanNow)
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(groups) { entry ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onPlayQueue(entry.value, 0); onOpenNowPlaying() },
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(44.dp).clip(CircleShape).background(ext.goldAccent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = ext.goldAccent)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.key, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${entry.value.size} lagu", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Play artist", tint = ext.goldAccent)
                                }
                            }
                        }
                    }
                }
            }
            "Album" -> {
                val groups = tracks.groupBy { it.album.ifBlank { "Unknown Album" } }.entries.sortedBy { it.key }
                if (groups.isEmpty()) {
                    LuxuryEmptyState(Icons.Default.MusicNote, "Belum ada album", "Pindai musik perangkat Anda terlebih dahulu.", "Pindai Musik", onScanNow)
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(groups) { entry ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onPlayQueue(entry.value, 0); onOpenNowPlaying() },
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(EmeraldGreen.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = EmeraldGreen)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.key, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${entry.value.size} lagu", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Play album", tint = ext.goldAccent)
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                if (activeTracks.isEmpty()) {
                    val emptyTitle = when {
                        search.isNotBlank() -> "Lagu tidak ditemukan"
                        selectedTab == "Favorit" -> "Belum ada lagu favorit"
                        selectedTab == "Terbaru" -> "Belum ada riwayat putar"
                        selectedTab == "Populer" -> "Belum ada lagu populer"
                        else -> "Belum ada musik lokal"
                    }
                    val emptyDesc = when {
                        search.isNotBlank() -> "Tidak ada lagu yang cocok dengan \"$search\"."
                        selectedTab == "Favorit" -> "Ketuk ikon hati pada lagu untuk menyimpannya di sini."
                        else -> "Mendukung MP3, AAC, M4A, FLAC, WAV, OGG, OPUS, dan lainnya sesuai decoder perangkat."
                    }
                    LuxuryEmptyState(
                        if (search.isNotBlank()) Icons.Default.Search else Icons.Default.MusicNote,
                        emptyTitle,
                        emptyDesc,
                        if (search.isNotBlank()) "Hapus Pencarian" else "Pindai Musik",
                        if (search.isNotBlank()) ({ search = "" }) else onScanNow
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(activeTracks, key = { _, it -> it.uri }) { idx, track ->
                            val isCurrent = musicState.currentTrack?.uri == track.uri
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (isCurrent) ext.goldAccent else ext.borderSubtle,
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        onPlayQueue(activeTracks, idx)
                                        onOpenNowPlaying()
                                    },
                                color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(ext.goldAccent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isCurrent && musicState.isPlaying) {
                                            AudioVisualizerBars(barCount = 4, barColor = ext.goldAccent, maxHeight = 20.dp)
                                        } else {
                                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = ext.goldAccent)
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            track.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isCurrent) ext.goldAccent else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${track.artist.ifBlank { "Unknown Artist" }} • ${FormatUtils.formatDuration(track.durationMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { playlistTarget = track }) {
                                        Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Add to playlist")
                                    }
                                    IconButton(onClick = { onToggleFavorite(track) }) {
                                        Icon(
                                            if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = "Favorite",
                                            tint = ext.goldAccent
                                        )
                                    }
                                    Box {
                                        IconButton(
                                            onClick = { openMenuUri = track.uri },
                                            modifier = Modifier.testTag("audio_more_${track.mediaStoreId}")
                                        ) {
                                            Icon(
                                                Icons.Default.MoreVert,
                                                contentDescription = "Menu lainnya",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = openMenuUri == track.uri,
                                            onDismissRequest = { openMenuUri = null }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Ubah nama file") },
                                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                                onClick = { openMenuUri = null; renameTarget = track }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Potong / Gabung Audio") },
                                                leadingIcon = { Icon(Icons.Default.ContentCut, contentDescription = null, tint = ext.goldAccent) },
                                                onClick = { openMenuUri = null; onOpenEditor("TRIM_AUDIO", track) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Mixing Audio") },
                                                leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, tint = ext.goldAccent) },
                                                onClick = { openMenuUri = null; onOpenMixer(track) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Tambah ke Playlist") },
                                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                                                onClick = { openMenuUri = null; playlistTarget = track }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (track.isFavorite) "Hapus dari Favorit" else "Tambah ke Favorit") },
                                                leadingIcon = {
                                                    Icon(
                                                        if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                        contentDescription = null,
                                                        tint = ext.goldAccent
                                                    )
                                                },
                                                onClick = { openMenuUri = null; onToggleFavorite(track) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Bagikan") },
                                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                                onClick = { openMenuUri = null; shareMedia(context, track) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Info File") },
                                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                                onClick = { openMenuUri = null; infoTarget = track }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
                                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                                onClick = { openMenuUri = null; deleteTarget = track }
                                            )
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

    playlistTarget?.let { target ->
        AddToPlaylistDialog(
            playlists = playlists,
            onPick = { onAddToPlaylist(it, target.uri) },
            onCreateNew = { onCreatePlaylist(it) },
            onDismiss = { playlistTarget = null }
        )
    }
    renameTarget?.let { target ->
        RenameMediaDialog(
            currentName = target.displayName,
            onConfirm = { newName -> onRenameTrack(target, newName) },
            onDismiss = { renameTarget = null }
        )
    }
    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            itemName = target.displayName,
            onConfirm = { onDeleteTrack(target) },
            onDismiss = { deleteTarget = null }
        )
    }
    infoTarget?.let { target ->
        MediaInfoDialog(target) { infoTarget = null }
    }
}

@Composable
private fun EqualizerPanel(
    musicState: MusicPlayerState,
    presets: List<String>,
    onApplyEq: (String, Int, Int) -> Unit
) {
    val ext = LocalLembataColors.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(20.dp)),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Equalizer, contentDescription = null, tint = ext.goldAccent)
                        Spacer(Modifier.width(8.dp))
                        Text("Equalizer & Efek Audio", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = if (musicState.audioEffectsSupported) "Efek audio perangkat keras aktif pada sesi pemutaran ini."
                        else "Putar lagu terlebih dahulu untuk mengaktifkan efek equalizer perangkat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets) { p ->
                            FilterChip(
                                selected = musicState.eqPreset == p,
                                onClick = { onApplyEq(p, musicState.bassBoost, musicState.virtualizer) },
                                label = { Text(p) }
                            )
                        }
                    }
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Bass Boost", style = MaterialTheme.typography.labelLarge)
                            Text("${musicState.bassBoost / 10}%", style = MaterialTheme.typography.labelMedium, color = ext.goldAccent)
                        }
                        Slider(
                            value = musicState.bassBoost.toFloat(),
                            onValueChange = { onApplyEq(musicState.eqPreset, it.toInt(), musicState.virtualizer) },
                            valueRange = 0f..1000f,
                            colors = SliderDefaults.colors(thumbColor = ext.goldAccent, activeTrackColor = ext.goldAccent)
                        )
                    }
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Virtualizer", style = MaterialTheme.typography.labelLarge)
                            Text("${musicState.virtualizer / 10}%", style = MaterialTheme.typography.labelMedium, color = ext.goldAccent)
                        }
                        Slider(
                            value = musicState.virtualizer.toFloat(),
                            onValueChange = { onApplyEq(musicState.eqPreset, musicState.bassBoost, it.toInt()) },
                            valueRange = 0f..1000f,
                            colors = SliderDefaults.colors(thumbColor = ext.goldAccent, activeTrackColor = ext.goldAccent)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    musicState: MusicPlayerState,
    eqPresets: List<String>,
    onBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetRepeatMode: (Int) -> Unit = {},
    onSetSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onApplyEq: (String, Int, Int) -> Unit,
    onSelectGenre: (String) -> Unit = {},
    onToggleEq: (Boolean) -> Unit = {},
    onChangeBand: (Int, Float) -> Unit = { _, _ -> },
    onChangeLoudness: (Int) -> Unit = {},
    onChangeVolume: (Float) -> Unit = {},
    onChangePitch: (Float) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onToggleSkipSilence: (Boolean) -> Unit = {},
    onRemoveFromQueue: (String) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit = {},
    onOpenMixer: (MediaItemEntity?) -> Unit = {},
    onOpenEditor: (MediaItemEntity?) -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current
    val track = musicState.currentTrack
    var showQueue by remember { mutableStateOf(false) }
    var showEqDialog by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showSleepMenu by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    val angle = if (musicState.isPlaying) {
        val rotationTransition = rememberInfiniteTransition(label = "disc_spin")
        rotationTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Restart),
            label = "disc_angle"
        ).value
    } else 0f

    val progressFraction = if (musicState.durationMs > 0L) {
        (musicState.positionMs.toFloat() / musicState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val remainingMs = (musicState.durationMs - musicState.positionMs).coerceAtLeast(0L)

    val neonBg = Brush.verticalGradient(
        listOf(
            Color(0xFF0E0948),
            Color(0xFF08144E),
            Color(0xFF040720)
        )
    )
    val playGradient = Brush.linearGradient(
        listOf(Color(0xFF2CC9FF), Color(0xFF146DFF))
    )
    val ringGradient = Brush.sweepGradient(
        listOf(
            NeonMagenta,
            Color(0xFF26C8FF),
            NeonPurple,
            Color(0xFF42E8FF),
            NeonMagenta
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(neonBg)
    ) {
        // Cosmic radial aura orbs behind the medallion matching reference
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeonMagenta.copy(alpha = 0.28f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.25f, size.height * 0.24f),
                    radius = size.width * 0.72f
                ),
                center = androidx.compose.ui.geometry.Offset(size.width * 0.25f, size.height * 0.24f),
                radius = size.width * 0.72f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1B8EFF).copy(alpha = 0.26f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.80f, size.height * 0.30f),
                    radius = size.width * 0.68f
                ),
                center = androidx.compose.ui.geometry.Offset(size.width * 0.80f, size.height * 0.30f),
                radius = size.width * 0.68f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeonPurple.copy(alpha = 0.20f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.50f, size.height * 0.92f),
                    radius = size.width * 0.80f
                ),
                center = androidx.compose.ui.geometry.Offset(size.width * 0.50f, size.height * 0.92f),
                radius = size.width * 0.80f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Pemutar Musik",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = listOfNotNull(
                            "LEMBATA PRIME AUDIO",
                            if (musicState.playbackSpeed != 1f) "${musicState.playbackSpeed}x" else null
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFAEC3FF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { showQueue = true }) {
                    Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Queue", tint = Color.White)
                }
            }

            Spacer(Modifier.height(14.dp))

            // Medallion hero with flanking vertical neon spectrum bars matching reference
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (musicState.isPlaying) {
                    AudioVisualizerBars(barCount = 6, barColor = NeonMagenta, maxHeight = 68.dp)
                    Spacer(Modifier.width(10.dp))
                } else {
                    Spacer(Modifier.width(10.dp))
                }
                Box(
                    modifier = Modifier.size(236.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(NeonMagenta.copy(alpha = 0.34f), Color(0xFF1DB8FF).copy(alpha = 0.14f), Color.Transparent),
                                radius = size.minDimension / 1.85f
                            )
                        )
                        val strokeWidth = 6.dp.toPx()
                        val pad = strokeWidth / 2f
                        drawArc(
                            color = Color.White.copy(alpha = 0.14f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(pad, pad),
                            size = androidx.compose.ui.geometry.Size(size.width - strokeWidth, size.height - strokeWidth),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = ringGradient,
                            startAngle = -90f,
                            sweepAngle = (if (progressFraction > 0.01f) progressFraction else 1f) * 360f,
                            useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(pad, pad),
                            size = androidx.compose.ui.geometry.Size(size.width - strokeWidth, size.height - strokeWidth),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(210.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                            .background(Color(0xFF060B2E))
                            .rotate(if (musicState.isPlaying) angle else 0f),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_launcher_whale),
                            contentDescription = "Playing medallion artwork",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
                if (musicState.isPlaying) {
                    Spacer(Modifier.width(10.dp))
                    AudioVisualizerBars(barCount = 6, barColor = Color(0xFF26C8FF), maxHeight = 68.dp)
                } else {
                    Spacer(Modifier.width(10.dp))
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = track?.displayName ?: "Tidak ada lagu dipilih",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = track?.artist?.ifBlank { "Unknown Artist" } ?: "LEMBATA PRIME",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFB5C7F7),
                maxLines = 1
            )
            musicState.errorMessage?.let { errText ->
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = Color(0xFF4A1218),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFFFF6B6B).copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = errText,
                        color = Color(0xFFFFD6D6),
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Slider(
                value = musicState.positionMs.toFloat().coerceIn(0f, musicState.durationMs.coerceAtLeast(1L).toFloat()),
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..musicState.durationMs.coerceAtLeast(1L).toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color(0xFF26C8FF),
                    inactiveTrackColor = Color.White.copy(alpha = 0.18f)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(FormatUtils.formatDuration(musicState.positionMs), style = MaterialTheme.typography.labelMedium, color = Color(0xFFD5E1FF))
                Text(
                    "-${FormatUtils.formatDuration(remainingMs)} / ${FormatUtils.formatDuration(musicState.durationMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF9DB0EA)
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (musicState.shuffleEnabled) Color(0xFF38E4FF) else Color(0xFFAEC0F0)
                    )
                }
                IconButton(onClick = onPrevious) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(playGradient)
                        .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                        .testTag("now_playing_toggle_button")
                ) {
                    Icon(
                        if (musicState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play or pause",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        if (musicState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = if (musicState.repeatMode != Player.REPEAT_MODE_OFF) Color(0xFF38E4FF) else Color(0xFFAEC0F0)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Full-width bottom neon spectrum wave matching reference
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                contentAlignment = Alignment.Center
            ) {
                if (musicState.isPlaying) {
                    AudioVisualizerBars(barCount = 24, barColor = Color(0xFF26C8FF), maxHeight = 32.dp)
                } else {
                    Canvas(modifier = Modifier.fillMaxWidth().height(18.dp)) {
                        val barCount = 28
                        val step = size.width / barCount
                        for (i in 0 until barCount) {
                            val wave = 0.25f + 0.55f * kotlin.math.abs(kotlin.math.sin(i * 0.45f))
                            val bh = size.height * wave
                            val color = when {
                                i < barCount / 3 -> NeonMagenta.copy(alpha = 0.55f)
                                i < barCount * 2 / 3 -> Color(0xFF22A8FF).copy(alpha = 0.60f)
                                else -> Color(0xFF38E4FF).copy(alpha = 0.55f)
                            }
                            drawRoundRect(
                                color = color,
                                topLeft = androidx.compose.ui.geometry.Offset(i * step + step * 0.25f, (size.height - bh) / 2f),
                                size = androidx.compose.ui.geometry.Size(step * 0.5f, bh),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
                            )
                        }
                    }
                }
            }

        Spacer(Modifier.height(14.dp))

        // Explicit playback mode selector (Sekali -> Lanjut / Ulang 1 / Ulang Semua + Acak / Berurutan)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            item {
                FilterChip(
                    selected = !musicState.shuffleEnabled,
                    onClick = { if (musicState.shuffleEnabled) onToggleShuffle() },
                    label = { Text("Berurutan", maxLines = 1) }
                )
            }
            item {
                FilterChip(
                    selected = musicState.shuffleEnabled,
                    onClick = { if (!musicState.shuffleEnabled) onToggleShuffle() },
                    label = { Text("Acak", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            item {
                FilterChip(
                    selected = musicState.repeatMode == Player.REPEAT_MODE_OFF,
                    onClick = { onSetRepeatMode(Player.REPEAT_MODE_OFF) },
                    label = { Text("Sekali → Lanjut", maxLines = 1) }
                )
            }
            item {
                FilterChip(
                    selected = musicState.repeatMode == Player.REPEAT_MODE_ONE,
                    onClick = { onSetRepeatMode(Player.REPEAT_MODE_ONE) },
                    label = { Text("Ulang 1", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.RepeatOne, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            item {
                FilterChip(
                    selected = musicState.repeatMode == Player.REPEAT_MODE_ALL,
                    onClick = { onSetRepeatMode(Player.REPEAT_MODE_ALL) },
                    label = { Text("Ulang Semua", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Prominent Music Genre button (affects audio live via DSP Equalizer)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, ext.goldAccent.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .clickable { showEqDialog = true }
                    .testTag("music_genre_button"),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Genre: ${musicState.eqPreset}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            FilterChip(
                selected = false,
                onClick = { onOpenMixer(track) },
                label = { Text("Studio Audio", maxLines = 1) },
                leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.goldAccent) },
                modifier = Modifier.height(48.dp).testTag("now_playing_audio_studio_button")
            )
            FilterChip(
                selected = musicState.skipSilence,
                onClick = { onToggleSkipSilence(!musicState.skipSilence) },
                label = { Text("No Jeda", maxLines = 1) },
                modifier = Modifier.height(48.dp)
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            IconButton(onClick = { track?.let(onToggleFavorite) }) {
                Icon(
                    if (track?.isFavorite == true) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = ext.goldAccent
                )
            }
            IconButton(onClick = onToggleMute) {
                Icon(
                    if (musicState.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (musicState.isMuted) "Bunyikan" else "Bisukan",
                    tint = if (musicState.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(onClick = { showEqDialog = true }) {
                Icon(Icons.Default.Equalizer, contentDescription = "Genre dan Equalizer", tint = ext.goldAccent)
            }
            IconButton(onClick = { onOpenEditor(track) }, modifier = Modifier.testTag("now_playing_trim_button")) {
                Icon(Icons.Default.ContentCut, contentDescription = "Potong audio", tint = ext.goldAccent)
            }
            IconButton(onClick = { track?.let { shareMedia(context, it) } }) {
                Icon(Icons.Default.Share, contentDescription = "Bagikan lagu")
            }
            IconButton(onClick = { if (track != null) showInfoDialog = true }) {
                Icon(Icons.Default.Info, contentDescription = "Informasi lagu")
            }
            Box {
                IconButton(onClick = { showSpeedMenu = true }) {
                    Icon(Icons.Default.Speed, contentDescription = "Speed")
                }
                DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { s ->
                        DropdownMenuItem(text = { Text("${s}x") }, onClick = { onSetSpeed(s); showSpeedMenu = false })
                    }
                }
            }
            Box {
                IconButton(onClick = { showSleepMenu = true }) {
                    Icon(Icons.Default.Bedtime, contentDescription = "Sleep timer", tint = if (musicState.sleepTimerRemainingSec > 0) ext.goldAccent else MaterialTheme.colorScheme.onSurface)
                }
                DropdownMenu(expanded = showSleepMenu, onDismissRequest = { showSleepMenu = false }) {
                    listOf(0 to "Nonaktif", 15 to "15 menit", 30 to "30 menit", 60 to "60 menit").forEach { (m, l) ->
                        DropdownMenuItem(text = { Text(l) }, onClick = { onSetSleepTimer(m); showSleepMenu = false })
                    }
                }
            }
        }
        if (musicState.sleepTimerRemainingSec > 0) {
            Text(
                "Sleep timer: ${FormatUtils.formatDuration(musicState.sleepTimerRemainingSec * 1000L)}",
                style = MaterialTheme.typography.labelMedium,
                color = ext.goldAccent
            )
        }
        }
    }

    if (showQueue) {
        ModalBottomSheet(onDismissRequest = { showQueue = false }) {
            Text(
                "Antrean Pemutaran (${musicState.queue.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.navigationBarsPadding()
            ) {
                itemsIndexed(musicState.queue, key = { idx, it -> "${idx}_${it.uri}" }) { idx, item ->
                    val isCurrent = track?.uri == item.uri
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (isCurrent) ext.goldAccent else ext.borderSubtle,
                                RoundedCornerShape(12.dp)
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onJumpToQueueIndex(idx)
                                showQueue = false
                            },
                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.width(26.dp), contentAlignment = Alignment.Center) {
                                if (isCurrent && musicState.isPlaying) {
                                    AudioVisualizerBars(barCount = 3, barColor = ext.goldAccent, maxHeight = 16.dp)
                                } else {
                                    Text(
                                        "${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isCurrent) ext.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    item.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCurrent) ext.goldAccent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${item.artist.ifBlank { "Unknown Artist" }} • ${FormatUtils.formatDuration(item.durationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            IconButton(onClick = { onRemoveFromQueue(item.uri) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove from queue")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEqDialog) {
        AudioGenreSheet(
            activeGenre = musicState.eqPreset,
            bassBoost = musicState.bassBoost,
            virtualizer = musicState.virtualizer,
            loudnessGain = musicState.loudnessGain,
            volume = musicState.volume,
            speed = musicState.playbackSpeed,
            pitch = musicState.pitch,
            eqEnabled = musicState.eqEnabled,
            isPlaying = musicState.isPlaying,
            bandFactors = musicState.bandFactors,
            audioFxSupported = musicState.audioEffectsSupported,
            onToggleEq = onToggleEq,
            onSelectGenre = { onSelectGenre(it) },
            onChangeBand = onChangeBand,
            onChangeBass = { onApplyEq(musicState.eqPreset, it, musicState.virtualizer) },
            onChangeVirtualizer = { onApplyEq(musicState.eqPreset, musicState.bassBoost, it) },
            onChangeLoudness = onChangeLoudness,
            onChangeVolume = onChangeVolume,
            onChangeSpeed = onSetSpeed,
            onChangePitch = onChangePitch,
            onDismiss = { showEqDialog = false }
        )
    }



    if (showInfoDialog && track != null) {
        MediaInfoDialog(track) { showInfoDialog = false }
    }
}
