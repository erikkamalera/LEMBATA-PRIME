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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.DownloadItemEntity
import com.example.core.util.FormatUtils
import com.example.ui.StorageStats
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.LuxuryTopBar
import com.example.ui.components.shareText
import com.example.ui.theme.LocalLembataColors

@Composable
fun DownloadManagerScreen(
    downloads: List<DownloadItemEntity>,
    @Suppress("UNUSED_PARAMETER") storageStats: StorageStats,
    onOpenYouTube: () -> Unit,
    onDelete: (DownloadItemEntity, Boolean) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current

    // Only show YouTube Video & Audio entries (all non-YouTube categories removed)
    val ytOnlyDownloads = remember(downloads) {
        downloads.filter {
            (it.category == "VIDEO" || it.category == "AUDIO") &&
                (it.url.contains("youtube.com", ignoreCase = true) || it.url.contains("youtu.be", ignoreCase = true))
        }
    }

    var selectedFilter by remember { mutableStateOf("SEMUA") }
    var pendingDelete by remember { mutableStateOf<DownloadItemEntity?>(null) }

    val filtered = remember(ytOnlyDownloads, selectedFilter) {
        when (selectedFilter) {
            "VIDEO" -> ytOnlyDownloads.filter { it.category == "VIDEO" }
            "AUDIO" -> ytOnlyDownloads.filter { it.category == "AUDIO" }
            else -> ytOnlyDownloads
        }
    }

    val openUrl: (String) -> Unit = { url ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(
            title = "UNDUHAN YOUTUBE",
            subtitle = "${ytOnlyDownloads.size} item • Video & Audio resmi"
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listOf("SEMUA" to "Semua", "VIDEO" to "Video", "AUDIO" to "Audio")) { (key, label) ->
                FilterChip(
                    selected = selectedFilter == key,
                    onClick = { selectedFilter = key },
                    label = { Text(label) },
                    modifier = Modifier.testTag("download_filter_${key.lowercase()}")
                )
            }
        }

        if (filtered.isEmpty()) {
            LuxuryEmptyState(
                icon = Icons.Default.OndemandVideo,
                title = "Belum ada unduhan YouTube",
                description = "Pilih Video atau Audio Saja dari tombol Unduh / Offline saat memutar video di YouTube Center atau Dukung Kami. Item akan tersimpan di sini untuk dibuka resmi melalui YouTube / YouTube Music.",
                actionLabel = "Buka YouTube Center",
                onAction = onOpenYouTube
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
                    val isAudio = item.category == "AUDIO"
                    val accent = if (isAudio) ext.goldAccent else YouTubeRed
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
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isAudio) Icons.Default.Audiotrack else Icons.Default.Videocam,
                                    contentDescription = if (isAudio) "YouTube Audio" else "YouTube Video",
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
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
                                    text = (if (isAudio) "Audio • YouTube Music" else "Video • YouTube") +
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

    pendingDelete?.let { target ->
        ConfirmDeleteDialog(
            itemName = target.fileName,
            onConfirm = { onDelete(target, false) },
            onDismiss = { pendingDelete = null }
        )
    }
}
