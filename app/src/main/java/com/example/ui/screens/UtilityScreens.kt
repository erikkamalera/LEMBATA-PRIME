package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.AppNotificationEntity
import com.example.core.database.DownloadItemEntity
import com.example.core.database.DownloadStatus
import com.example.core.database.MediaItemEntity
import com.example.core.database.MediaType
import com.example.core.database.ScanLogEntity
import com.example.core.util.FormatUtils
import com.example.ui.DuplicateGroup
import com.example.ui.StorageStats
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.LuxuryTopBar
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.ObsidianBlack

@Composable
fun ScannerScreen(
    isScanning: Boolean,
    logs: List<ScanLogEntity>,
    onBack: () -> Unit,
    onIncrementalScan: () -> Unit,
    onFullScan: () -> Unit,
    onSafFolderPicked: (Uri) -> Unit
) {
    val ext = LocalLembataColors.current
    val safPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) onSafFolderPicked(uri)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "Pindai Media", subtitle = "Temukan foto, video & lagu terbaru", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().border(1.dp, ext.goldAccent.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Radar, contentDescription = null, tint = ext.goldAccent)
                            Spacer(Modifier.width(8.dp))
                            Text("Pemindaian Cerdas", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Pindai Cepat hanya memeriksa file baru, berubah, atau dihapus agar tetap ringan dan hemat baterai.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onIncrementalScan,
                                enabled = !isScanning,
                                colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                                modifier = Modifier.weight(1f).testTag("scanner_incremental_btn")
                            ) {
                                if (isScanning) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = ext.onAccent)
                                else Text("Pindai Cepat", color = ext.onAccent)
                            }
                            OutlinedButton(
                                onClick = onFullScan,
                                enabled = !isScanning,
                                modifier = Modifier.weight(1f).testTag("scanner_full_btn")
                            ) {
                                Text("Pindai Penuh")
                            }
                        }
                        OutlinedButton(
                            onClick = { safPicker.launch(null) },
                            enabled = !isScanning,
                            modifier = Modifier.fillMaxWidth().testTag("scanner_add_folder_btn")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Tambah Folder Manual")
                        }
                    }
                }
            }
            item { Text("Riwayat Pemindaian", style = MaterialTheme.typography.titleSmall) }
            if (logs.isEmpty()) {
                item {
                    LuxuryEmptyState(Icons.Default.Radar, "Belum ada log pemindaian", "Jalankan pemindaian untuk melihat statistik foto, video, dan audio.")
                }
            } else {
                items(logs, key = { it.id }) { log ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp)),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(log.scanType, style = MaterialTheme.typography.labelLarge, color = ext.goldAccent)
                                Text("${log.durationMs} ms", style = MaterialTheme.typography.labelMedium)
                            }
                            Text(FormatUtils.formatDateTime(log.scannedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${log.imagesFound} foto • ${log.videosFound} video • ${log.audioFound} audio (+${log.newFiles} baru, -${log.removedFiles} dihapus)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StorageAnalyzerScreen(
    stats: StorageStats,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onClearCache: () -> Unit
) {
    val ext = LocalLembataColors.current
    val total = stats.totalBytes.coerceAtLeast(1L).toFloat()
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "Penyimpanan", subtitle = "Ringkasan ruang perangkat & media", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().border(1.dp, ext.goldAccent.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Storage, contentDescription = null, tint = ext.goldAccent)
                            Spacer(Modifier.width(8.dp))
                            Text("Penyimpanan Internal", style = MaterialTheme.typography.titleMedium)
                        }
                        LinearProgressIndicator(
                            progress = { (stats.usedBytes / total).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(99.dp)),
                            color = ext.goldAccent,
                            trackColor = ext.borderSubtle
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Terpakai: ${FormatUtils.formatSize(stats.usedBytes)}", style = MaterialTheme.typography.labelMedium)
                            Text("Tersedia: ${FormatUtils.formatSize(stats.freeBytes)}", style = MaterialTheme.typography.labelMedium, color = EmeraldGreen)
                        }
                        Text("Total Kapasitas: ${FormatUtils.formatSize(stats.totalBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { StorageBarRow("Foto", stats.imagesBytes, total, ElectricBlue) }
            item { StorageBarRow("Video", stats.videosBytes, total, ext.goldAccent) }
            item { StorageBarRow("Musik / Audio", stats.audioBytes, total, EmeraldGreen) }
            item { StorageBarRow("Unduhan LEMBATA PRIME", stats.downloadsBytes, total, ElectricBlue) }
            item { StorageBarRow("Cache Aplikasi", stats.cacheBytes, total, MaterialTheme.colorScheme.error) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onRefresh, modifier = Modifier.weight(1f)) { Text("Perbarui") }
                    Button(
                        onClick = onClearCache,
                        enabled = stats.cacheBytes > 0L,
                        colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                        modifier = Modifier.weight(1f).testTag("storage_clear_cache_btn")
                    ) { Text("Bersihkan Cache", color = ext.onAccent) }
                }
            }
        }
    }
}

@Composable
private fun StorageBarRow(label: String, bytes: Long, total: Float, color: Color) {
    val ext = LocalLembataColors.current
    Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp)),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Text(FormatUtils.formatSize(bytes), style = MaterialTheme.typography.labelMedium, color = color)
            }
            LinearProgressIndicator(
                progress = { (bytes / total).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                color = color,
                trackColor = ext.borderSubtle
            )
        }
    }
}

@Composable
fun CleanupScreen(
    duplicates: List<DuplicateGroup>,
    cacheBytes: Long,
    onBack: () -> Unit,
    onClearCache: () -> Unit,
    onDeleteItem: (MediaItemEntity) -> Unit
) {
    val ext = LocalLembataColors.current
    var pendingDelete by remember { mutableStateOf<MediaItemEntity?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "Bersihkan Duplikat", subtitle = "Temukan file ganda & rapikan aman", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().border(1.dp, ext.goldAccent.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, tint = ext.goldAccent)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cache Aplikasi", style = MaterialTheme.typography.titleSmall)
                            Text(FormatUtils.formatSize(cacheBytes), style = MaterialTheme.typography.labelMedium, color = ext.goldAccent)
                        }
                        Button(
                            onClick = onClearCache,
                            enabled = cacheBytes > 0L,
                            colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                            modifier = Modifier.testTag("cleanup_clear_cache_btn")
                        ) {
                            Text("Bersihkan", color = ext.onAccent)
                        }
                    }
                }
            }
            item {
                Text(
                    "File Duplikat (${duplicates.size} grup) — Penghapusan selalu memerlukan persetujuan Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (duplicates.isEmpty()) {
                item {
                    LuxuryEmptyState(Icons.Default.CleaningServices, "Tidak ada duplikat terdeteksi", "Pustaka media Anda terlihat rapi dan bebas duplikat nama/ukuran yang sama.")
                }
            } else {
                items(duplicates, key = { it.key }) { grp ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp)),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val primaryName = grp.items.firstOrNull()?.displayName ?: "-"
                            Text("$primaryName (${grp.items.size}× • ${FormatUtils.formatSize(grp.sizeBytes)})", style = MaterialTheme.typography.titleSmall)
                            grp.items.forEach { item ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.bucketName.ifBlank { item.uri }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    IconButton(onClick = { pendingDelete = item }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus duplikat", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        ConfirmDeleteDialog(target.displayName, { onDeleteItem(target) }) { pendingDelete = null }
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<AppNotificationEntity>,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit
) {
    val ext = LocalLembataColors.current
    var showClearConfirm by remember { mutableStateOf(false) }
    val unreadCount = remember(notifications) { notifications.count { !it.isRead } }
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(
            title = "Notifikasi",
            subtitle = "$unreadCount belum dibaca",
            onBack = onBack,
            actions = {
                if (notifications.isNotEmpty()) {
                    IconButton(onClick = onMarkAllRead, modifier = Modifier.testTag("notifications_mark_read_btn")) {
                        Icon(Icons.Default.DoneAll, contentDescription = "Tandai semua dibaca", tint = ext.goldAccent)
                    }
                    IconButton(onClick = { showClearConfirm = true }, modifier = Modifier.testTag("notifications_clear_btn")) {
                        Icon(Icons.Default.Delete, contentDescription = "Hapus semua")
                    }
                }
            }
        )
        if (notifications.isEmpty()) {
            LuxuryEmptyState(Icons.Default.Notifications, "Tidak ada notifikasi", "Info pemindaian media, unduhan, dan pembaruan sistem akan tampil di sini.")
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(notifications, key = { it.id }) { n ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().border(1.dp, if (!n.isRead) ext.goldAccent.copy(alpha = 0.45f) else ext.borderSubtle, RoundedCornerShape(16.dp)),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    n.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (!n.isRead) ext.goldAccent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(n.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            Text(n.message, style = MaterialTheme.typography.bodySmall)
                            Text(FormatUtils.formatDateTime(n.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Hapus semua notifikasi?") },
            text = { Text("Seluruh riwayat notifikasi di aplikasi akan dibersihkan.") },
            confirmButton = {
                TextButton(onClick = { showClearConfirm = false; onClearAll() }) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
fun RecentMediaScreen(
    items: List<MediaItemEntity>,
    onBack: () -> Unit,
    onOpenMedia: (MediaItemEntity) -> Unit
) {
    val ext = LocalLembataColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "Riwayat Putar", subtitle = "${items.size} media terakhir dibuka", onBack = onBack)
        if (items.isEmpty()) {
            LuxuryEmptyState(Icons.Default.History, "Belum ada riwayat", "Media yang Anda putar atau buka akan tampil di sini.")
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { it.uri }) { item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).clickable { onOpenMedia(item) },
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                when (item.type) {
                                    MediaType.VIDEO -> Icons.Default.VideoLibrary
                                    MediaType.AUDIO -> Icons.Default.MusicNote
                                    else -> Icons.Default.PhotoLibrary
                                },
                                contentDescription = null,
                                tint = ext.goldAccent
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(FormatUtils.formatDateTime(item.lastPlayedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecentDownloadsScreen(
    downloads: List<DownloadItemEntity>,
    onBack: () -> Unit
) {
    val ytItems = remember(downloads) {
        downloads.filter {
            (it.category == "VIDEO" || it.category == "AUDIO") &&
                (it.url.contains("youtube.com", true) || it.url.contains("youtu.be", true))
        }
    }
    val ext = LocalLembataColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "Baru Diunduh", subtitle = "${ytItems.size} video & audio YouTube tersimpan", onBack = onBack)
        if (ytItems.isEmpty()) {
            LuxuryEmptyState(Icons.Default.Download, "Belum ada unduhan YouTube", "Video dan Audio dari YouTube yang Anda pilih akan muncul di sini.")
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ytItems, key = { it.id }) { d ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp)),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = EmeraldGreen)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(d.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${if (d.category == "AUDIO") "Audio • YouTube Music" else "Video • YouTube"} • ${FormatUtils.formatDateTime(d.createdAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
