package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.database.DownloadItemEntity
import com.example.core.database.MediaItemEntity
import com.example.core.database.MediaType
import com.example.core.util.FormatUtils
import com.example.ui.StorageStats
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.LuxuryTopBar
import com.example.ui.components.VideoThumbnailImage
import com.example.ui.components.shareMedia
import com.example.ui.components.shareText
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.ObsidianBlack

private fun extractDownloadVideoId(url: String): String? {
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return null
    val host = parsed.host?.lowercase().orEmpty()
    if (!host.contains("youtube.com") && !host.contains("youtu.be")) return null
    val candidate = when {
        host.contains("youtu.be") -> parsed.pathSegments.firstOrNull()
        parsed.path?.startsWith("/watch") == true -> parsed.getQueryParameter("v")
        parsed.path?.startsWith("/shorts/") == true -> parsed.pathSegments.getOrNull(1)
        parsed.path?.startsWith("/live/") == true -> parsed.pathSegments.getOrNull(1)
        else -> null
    }?.trim() ?: return null
    return candidate.takeIf { it.length == 11 && it.all { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '-' } }
}

@Composable
fun DownloadManagerScreen(
    downloads: List<DownloadItemEntity>,
    @Suppress("UNUSED_PARAMETER") storageStats: StorageStats,
    studioMedia: List<MediaItemEntity> = emptyList(),
    onOpenYouTube: () -> Unit,
    onOpenStudioMedia: (MediaItemEntity) -> Unit = {},
    onOpenEditor: () -> Unit = {},
    onDelete: (DownloadItemEntity, Boolean) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current

    val ytOnlyDownloads = remember(downloads) {
        downloads.filter {
            (it.category == "VIDEO" || it.category == "AUDIO") &&
                (it.url.contains("youtube.com", ignoreCase = true) || it.url.contains("youtu.be", ignoreCase = true))
        }
    }

    val studioOutputs = remember(studioMedia) {
        studioMedia.filter {
            it.folderPath.contains("LEMBATA_EDIT", ignoreCase = true) ||
                it.folderPath.contains("LEMBATA_MIX", ignoreCase = true) ||
                it.bucketName.contains("LEMBATA_EDIT", ignoreCase = true) ||
                it.bucketName.contains("LEMBATA_MIX", ignoreCase = true) ||
                it.displayName.startsWith("MIX_", ignoreCase = true) ||
                it.displayName.startsWith("TRIM_", ignoreCase = true) ||
                it.displayName.startsWith("MERGE_", ignoreCase = true)
        }
    }

    var selectedFilter by remember { mutableStateOf("SEMUA") }
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<DownloadItemEntity?>(null) }

    val ytVideoCount = remember(ytOnlyDownloads) { ytOnlyDownloads.count { it.category == "VIDEO" } }
    val ytAudioCount = remember(ytOnlyDownloads) { ytOnlyDownloads.count { it.category == "AUDIO" } }

    val filteredYt = remember(ytOnlyDownloads, selectedFilter, searchQuery) {
        var list = when (selectedFilter) {
            "VIDEO" -> ytOnlyDownloads.filter { it.category == "VIDEO" }
            "AUDIO" -> ytOnlyDownloads.filter { it.category == "AUDIO" }
            "STUDIO" -> emptyList()
            else -> ytOnlyDownloads
        }
        if (searchQuery.isNotBlank()) {
            list = list.filter { it.fileName.contains(searchQuery, ignoreCase = true) }
        }
        list
    }

    val filteredStudio = remember(studioOutputs, selectedFilter, searchQuery) {
        var list = if (selectedFilter == "SEMUA" || selectedFilter == "STUDIO") studioOutputs else emptyList()
        if (searchQuery.isNotBlank()) {
            list = list.filter { it.displayName.contains(searchQuery, ignoreCase = true) }
        }
        list
    }

    val openUrl: (String) -> Unit = { url ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    androidx.activity.compose.BackHandler(enabled = showSearch) {
        showSearch = false
        searchQuery = ""
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(
            title = "Unduhan",
            subtitle = "${ytOnlyDownloads.size} YouTube • ${studioOutputs.size} hasil studio",
            actions = {
                IconButton(
                    onClick = {
                        if (showSearch) {
                            showSearch = false
                            searchQuery = ""
                        } else {
                            showSearch = true
                        }
                    },
                    modifier = Modifier.testTag("download_search_toggle")
                ) {
                    Icon(
                        if (showSearch) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = if (showSearch) "Tutup pencarian" else "Cari unduhan",
                        tint = ext.goldAccent
                    )
                }
                IconButton(
                    onClick = onOpenEditor,
                    modifier = Modifier.testTag("download_open_editor")
                ) {
                    Icon(Icons.Default.ContentCut, contentDescription = "Buka Video Editor", tint = ext.goldAccent)
                }
            }
        )

        if (showSearch) {
            val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari unduhan atau hasil edit/mix...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ext.goldAccent) },
                trailingIcon = if (searchQuery.isNotBlank()) {
                    {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.testTag("download_search_clear")) {
                            Icon(Icons.Default.Close, contentDescription = "Hapus pencarian")
                        }
                    }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("download_search_input")
            )
        }

        // Compact Summary Stats Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DownloadSummaryPill(
                label = "Video YT",
                value = "$ytVideoCount",
                accent = YouTubeRed,
                modifier = Modifier.weight(1f),
                onClick = { selectedFilter = "VIDEO" }
            )
            DownloadSummaryPill(
                label = "Audio YT",
                value = "$ytAudioCount",
                accent = ext.goldAccent,
                modifier = Modifier.weight(1f),
                onClick = { selectedFilter = "AUDIO" }
            )
            DownloadSummaryPill(
                label = "Hasil Studio",
                value = "${studioOutputs.size}",
                accent = EmeraldGreen,
                modifier = Modifier.weight(1f),
                onClick = { selectedFilter = "STUDIO" }
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                listOf(
                    "SEMUA" to "Semua",
                    "VIDEO" to "Video YT",
                    "AUDIO" to "Audio YT",
                    "STUDIO" to "Hasil Studio"
                )
            ) { (key, label) ->
                FilterChip(
                    selected = selectedFilter == key,
                    onClick = { selectedFilter = key },
                    label = { Text(label) },
                    modifier = Modifier.testTag("download_filter_${key.lowercase()}")
                )
            }
        }

        if (filteredYt.isEmpty() && filteredStudio.isEmpty()) {
            LuxuryEmptyState(
                icon = when {
                    searchQuery.isNotBlank() -> Icons.Default.Search
                    selectedFilter == "STUDIO" -> Icons.Default.GraphicEq
                    else -> Icons.Default.OndemandVideo
                },
                title = when {
                    searchQuery.isNotBlank() -> "Hasil tidak ditemukan"
                    selectedFilter == "STUDIO" -> "Belum ada hasil Edit / Mix"
                    else -> "Belum ada unduhan YouTube"
                },
                description = when {
                    searchQuery.isNotBlank() -> "Tidak ada unduhan atau hasil studio yang cocok dengan \"$searchQuery\"."
                    selectedFilter == "STUDIO" -> "Hasil potong/gabung video & audio atau export Mixing akan muncul otomatis di sini."
                    else -> "Pilih Unduh Video atau Unduh Audio saat menonton di YouTube Center. Semua tautan resmi tersimpan rapi di sini."
                },
                actionLabel = when {
                    searchQuery.isNotBlank() -> "Hapus Pencarian"
                    selectedFilter == "STUDIO" -> "Buka Video Editor"
                    else -> "Buka YouTube Center"
                },
                onAction = when {
                    searchQuery.isNotBlank() -> ({ searchQuery = "" })
                    selectedFilter == "STUDIO" -> onOpenEditor
                    else -> onOpenYouTube
                }
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filteredStudio.isNotEmpty()) {
                    item(key = "header_studio") {
                        Text(
                            text = "HASIL STUDIO (EDIT & MIX)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldGreen,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }
                    items(filteredStudio, key = { "studio_${it.uri}" }) { item ->
                        val isVideo = item.type == MediaType.VIDEO
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, EmeraldGreen.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenStudioMedia(item) }
                                .testTag("studio_output_${item.mediaStoreId}"),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(86.dp)
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(EmeraldGreen.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isVideo) {
                                        VideoThumbnailImage(
                                            videoUri = item.uri,
                                            contentDescription = item.displayName,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .background(ObsidianBlack.copy(alpha = 0.65f), RoundedCornerShape(50)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    } else {
                                        Icon(
                                            Icons.Default.MusicNote,
                                            contentDescription = null,
                                            tint = EmeraldGreen,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isVideo) "MP4" else "WAV",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .background(ObsidianBlack.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            if (item.displayName.startsWith("MIX_", true)) "Studio Mix"
                                            else if (item.displayName.startsWith("MERGE_", true)) "Gabungan"
                                            else if (item.displayName.startsWith("TRIM_", true)) "Potongan"
                                            else "Studio",
                                            item.durationMs.takeIf { it > 0L }?.let { FormatUtils.formatDuration(it) },
                                            FormatUtils.formatSize(item.sizeBytes)
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldGreen,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onOpenStudioMedia(item) }) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Putar hasil studio", tint = EmeraldGreen)
                                }
                                IconButton(onClick = { shareMedia(context, item) }) {
                                    Icon(Icons.Default.Share, contentDescription = "Bagikan file studio")
                                }
                            }
                        }
                    }
                }

                if (filteredYt.isNotEmpty()) {
                    item(key = "header_yt") {
                        Text(
                            text = "DAFTAR OFFLINE YOUTUBE RESMI",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ext.goldAccent,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                    items(filteredYt, key = { it.id }) { item ->
                        val isAudio = item.category == "AUDIO"
                        val accent = if (isAudio) ext.goldAccent else YouTubeRed
                        val videoId = remember(item.url) { extractDownloadVideoId(item.url) }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { openUrl(item.url) }
                                .testTag("yt_download_item_${item.id}"),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(92.dp)
                                        .height(58.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (videoId != null) {
                                        AsyncImage(
                                            model = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                                            contentDescription = item.fileName,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (isAudio) Icons.Default.Audiotrack else Icons.Default.Videocam,
                                            contentDescription = if (isAudio) "YouTube Audio" else "YouTube Video",
                                            tint = accent,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isAudio) "AUDIO" else "VIDEO",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .background(accent.copy(alpha = 0.92f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.fileName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = (if (isAudio) "YouTube Music" else "YouTube") +
                                            " • ${FormatUtils.formatDateTime(item.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { openUrl(item.url) }) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Buka di YouTube resmi",
                                        tint = accent
                                    )
                                }
                                IconButton(onClick = {
                                    shareText(context, item.fileName, "${item.fileName}\n${item.url}")
                                }) {
                                    Icon(Icons.Default.Share, contentDescription = "Bagikan tautan")
                                }
                                IconButton(onClick = { pendingDelete = item }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Hapus dari daftar",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        ConfirmDeleteDialog(
            itemName = target.fileName,
            onConfirm = { onDelete(target, false) },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun DownloadSummaryPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
