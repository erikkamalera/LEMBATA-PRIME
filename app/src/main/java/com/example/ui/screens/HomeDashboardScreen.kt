package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.database.DownloadItemEntity
import com.example.core.database.DownloadStatus
import com.example.core.database.MediaItemEntity
import com.example.core.database.MediaType
import com.example.core.util.FormatUtils
import com.example.ui.Routes
import com.example.ui.StorageStats
import com.example.ui.components.VideoThumbnailImage
import com.example.ui.components.WhaleBrandHeader
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.ObsidianBlack

@Composable
fun HomeDashboardScreen(
    isIndonesian: Boolean,
    imagesCount: Int,
    videosCount: Int,
    audioCount: Int,
    favoritesCount: Int,
    unreadNotifications: Int,
    storageStats: StorageStats,
    continueWatching: List<MediaItemEntity>,
    recentlyPlayed: List<MediaItemEntity>,
    recentlyAdded: List<MediaItemEntity>,
    downloads: List<DownloadItemEntity>,
    isScanning: Boolean,
    hasMediaPermission: Boolean,
    onRequestPermission: () -> Unit,
    onScanNow: () -> Unit,
    onOpenDrawer: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenVideo: (MediaItemEntity) -> Unit,
    onPlayAudio: (MediaItemEntity, List<MediaItemEntity>) -> Unit,
    onOpenPhoto: (MediaItemEntity) -> Unit
) {
    val ext = LocalLembataColors.current
    val usedRatio = if (storageStats.totalBytes > 0L) {
        (storageStats.usedBytes.toFloat() / storageStats.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val ytSaved = downloads.filter {
        (it.category == "VIDEO" || it.category == "AUDIO") &&
            (it.url.contains("youtube.com", true) || it.url.contains("youtu.be", true))
    }
    val activeDownloads = ytSaved.count { it.category == "AUDIO" }
    val completedDownloads = ytSaved.count { it.category == "VIDEO" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header + Actions
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("home_menu_button")) {
                    Icon(Icons.Default.Menu, contentDescription = "Open navigation menu", tint = ext.goldAccent)
                }
                WhaleBrandHeader(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = { onNavigate(Routes.NOTIFICATIONS) },
                    modifier = Modifier.testTag("home_notifications_button")
                ) {
                    Box {
                        Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = MaterialTheme.colorScheme.onBackground)
                        if (unreadNotifications > 0) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(ext.goldAccent)
                                    .align(Alignment.TopEnd)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onScanNow,
                    modifier = Modifier.testTag("home_scan_button")
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = ext.goldAccent)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Scan media", tint = ext.goldAccent)
                    }
                }
            }
        }

        // Cinematic Lembata Ocean Hero Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(176.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, ext.goldAccent.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_lamalera_whale_bg_1797646591919),
                    contentDescription = "Nelayan Lamalera menangkap ikan paus di laut biru Lembata",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xDD043B6E),
                                    Color(0x88026EB2),
                                    Color(0x180077C2)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = FormatUtils.greetingForHour(isIndonesian),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFB3E5FC)
                            )
                            Surface(
                                color = Color.White.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(99.dp)
                            ) {
                                Text(
                                    text = "STUDIO • HD",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isIndonesian) "Pusat Hiburan Premium" else "Premium Media Hub",
                            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 22.sp),
                            color = Color.White,
                            maxLines = 2
                        )
                        Text(
                            text = if (isIndonesian) "Video Editor • Musik • Audio Studio • YouTube"
                            else "Video Editor • Music • Audio Studio • YouTube",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }

                    // Universal Search Bar Trigger
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                            .clickable { onNavigate(Routes.SEARCH) }
                            .testTag("home_search_bar"),
                        color = if (ext.isDark) ObsidianBlack.copy(alpha = 0.72f) else Color(0xF5FFFFFF)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = ext.goldAccent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (isIndonesian) "Cari video, musik, playlist, YouTube..." else "Search videos, music, playlists, YouTube...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (ext.isDark) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Permission callout if media permission hasn't been granted yet
        if (!hasMediaPermission) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .border(1.dp, ext.goldAccent.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onRequestPermission)
                        .testTag("grant_media_permission_card"),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isIndonesian) "Aktifkan Akses Media Perangkat" else "Enable Device Media Access",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isIndonesian) "Ketuk untuk memindai foto, video, dan musik lokal secara aman." else "Tap to safely scan local photos, videos, and music.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Media Stats Row (Photos / Videos / Music)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Tune,
                    label = "Audio Studio",
                    value = "PRO",
                    accent = ElectricBlue,
                    onClick = { onNavigate(Routes.AUDIO_STUDIO) }
                )
                StatTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.VideoLibrary,
                    label = "Video",
                    value = videosCount.toString(),
                    accent = ext.goldAccent,
                    onClick = { onNavigate(Routes.VIDEO) }
                )
                StatTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.MusicNote,
                    label = if (isIndonesian) "Musik" else "Music",
                    value = audioCount.toString(),
                    accent = EmeraldGreen,
                    onClick = { onNavigate(Routes.MUSIC) }
                )
            }
        }

        // Video Editor Banner
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(1.dp, ext.goldAccent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onNavigate(Routes.MEDIA_EDITOR) }
                    .testTag("home_media_editor_card"),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ext.goldAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.ContentCut,
                            contentDescription = null,
                            tint = ext.goldAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Video Editor",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isIndonesian) "Editor pro multi-track: 32+ filter LUT, efek FX, keyframe, animasi, transisi & potong/gabung HD." else "Pro multi-track editor: 32+ LUT filters, FX, keyframes, animations, transitions & HD trim/merge.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isIndonesian) "Buka →" else "Open →",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.goldAccent
                    )
                }
            }
        }

        // Storage & Download Summary Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1.25f)
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigate(Routes.STORAGE) }
                        .testTag("home_storage_card"),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Storage, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isIndonesian) "Penyimpanan" else "Storage",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { usedRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = ext.goldAccent,
                            trackColor = ext.borderSubtle
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${FormatUtils.formatSize(storageStats.freeBytes)} ${if (isIndonesian) "tersedia" else "free"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigate(Routes.DOWNLOADS) }
                        .testTag("home_downloads_summary_card"),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isIndonesian) "Unduhan" else "Downloads",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${completedDownloads + activeDownloads}",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = MaterialTheme.typography.labelMedium.fontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$completedDownloads Video • $activeDownloads Audio",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldGreen,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Quick Access Hub
        item {
            SectionTitle(if (isIndonesian) "Akses Cepat" else "Quick Access")
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val shortcuts = listOf(
                    Triple("Video Editor", Icons.Default.ContentCut, Routes.MEDIA_EDITOR),
                    Triple("Audio Studio", Icons.Default.GraphicEq, Routes.AUDIO_STUDIO),
                    Triple(if (isIndonesian) "Koleksi" else "Collections", Icons.Default.CollectionsBookmark, Routes.COLLECTIONS),
                    Triple(if (isIndonesian) "Favorit ($favoritesCount)" else "Favorites ($favoritesCount)", Icons.Default.Favorite, Routes.FAVORITES),
                    Triple("Playlist", Icons.AutoMirrored.Filled.QueueMusic, Routes.PLAYLISTS),
                    Triple("Scanner", Icons.Default.Radar, Routes.SCANNER),
                    Triple("Cleanup", Icons.Default.CleaningServices, Routes.CLEANUP),
                    Triple("Dukung Kami", Icons.Default.VolunteerActivism, Routes.SUPPORT_US),
                    Triple(if (isIndonesian) "Pengaturan" else "Settings", Icons.Default.Settings, Routes.SETTINGS),
                    Triple(if (isIndonesian) "Bantuan" else "Help", Icons.AutoMirrored.Filled.HelpOutline, Routes.HELP),
                    Triple(if (isIndonesian) "Tentang" else "About", Icons.Default.Info, Routes.ABOUT)
                )
                items(shortcuts) { (label, icon, route) ->
                    Surface(
                        modifier = Modifier
                            .width(92.dp)
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onNavigate(route) },
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(icon, contentDescription = label, tint = ext.goldAccent, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Continue Watching
        if (continueWatching.isNotEmpty()) {
            item {
                SectionTitle(if (isIndonesian) "Lanjutkan Menonton" else "Continue Watching")
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(continueWatching, key = { it.uri }) { vid ->
                        val ratio = if (vid.durationMs > 0) (vid.lastPositionMs.toFloat() / vid.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                        Surface(
                            modifier = Modifier
                                .width(200.dp)
                                .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenVideo(vid) },
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(106.dp)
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
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(ObsidianBlack.copy(alpha = 0.65f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ext.goldAccent)
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier.fillMaxWidth().height(3.dp),
                                    color = ext.goldAccent,
                                    trackColor = ext.borderSubtle
                                )
                                Text(
                                    text = vid.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recently Played Music / Media
        if (recentlyPlayed.isNotEmpty()) {
            item {
                SectionTitle(if (isIndonesian) "Baru Diputar" else "Recently Played")
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(recentlyPlayed.take(10), key = { it.uri }) { item ->
                        Surface(
                            modifier = Modifier
                                .width(150.dp)
                                .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    when (item.type) {
                                        MediaType.VIDEO -> onOpenVideo(item)
                                        MediaType.AUDIO -> onPlayAudio(item, recentlyPlayed.filter { it.type == MediaType.AUDIO })
                                        else -> onOpenPhoto(item)
                                    }
                                },
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Icon(
                                    imageVector = when (item.type) {
                                        MediaType.VIDEO -> Icons.Default.VideoLibrary
                                        MediaType.AUDIO -> Icons.Default.MusicNote
                                        else -> Icons.Default.PhotoLibrary
                                    },
                                    contentDescription = null,
                                    tint = ext.goldAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = item.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (item.artist.isNotBlank()) item.artist else item.bucketName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recently Added Media
        item {
            SectionTitle(if (isIndonesian) "Media Terbaru" else "Recently Added")
            Spacer(Modifier.height(8.dp))
            if (recentlyAdded.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp)),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isIndonesian) "Belum ada media terindeks" else "No media indexed yet",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isIndonesian) "Berikan izin media atau ketuk ikon segarkan untuk memindai galeri, video, dan musik Anda."
                            else "Grant media access or tap refresh to scan your photos, videos, and music.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(recentlyAdded.take(14), key = { it.uri }) { item ->
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable {
                                    when (item.type) {
                                        MediaType.IMAGE -> onOpenPhoto(item)
                                        MediaType.VIDEO -> onOpenVideo(item)
                                        else -> onPlayAudio(item, recentlyAdded.filter { it.type == MediaType.AUDIO })
                                    }
                                }
                        ) {
                            if (item.type == MediaType.VIDEO) {
                                VideoThumbnailImage(
                                    videoUri = item.uri,
                                    contentDescription = item.displayName,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianBlack.copy(alpha = 0.6f))
                                        .align(Alignment.Center),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(16.dp))
                                }
                            } else if (item.type == MediaType.IMAGE) {
                                AsyncImage(
                                    model = Uri.parse(item.uri),
                                    contentDescription = item.displayName,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = ext.goldAccent,
                                    modifier = Modifier.size(34.dp).align(Alignment.Center)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomStart)
                                    .background(ObsidianBlack.copy(alpha = 0.72f))
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = item.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit
) {
    val ext = LocalLembataColors.current
    Surface(
        modifier = modifier
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(
            fontFamily = MaterialTheme.typography.displayLarge.fontFamily,
            letterSpacing = 0.8.sp
        ),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.padding(horizontal = 16.dp)
    )
}
