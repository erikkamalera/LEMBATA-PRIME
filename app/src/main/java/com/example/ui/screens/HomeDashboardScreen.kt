package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.example.ui.components.premiumPressFx
import coil.compose.AsyncImage
import com.example.core.database.DownloadItemEntity
import com.example.core.database.MediaItemEntity
import com.example.core.database.MediaType
import com.example.core.util.FormatUtils
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.network.VpnConnectionState
import com.example.network.VpnStateHolder
import com.example.ui.Routes
import com.example.ui.StorageStats
import com.example.ui.components.VideoThumbnailImage
import com.example.ui.components.WhaleBrandHeader
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonOrange
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonYouTubeBottom
import com.example.ui.theme.NeonYouTubeTop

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
    val vpnConnState by VpnStateHolder.connectionState.collectAsStateWithLifecycle()
    val isVpnActive = vpnConnState == VpnConnectionState.CONNECTED
    val usedRatio = if (storageStats.totalBytes > 0L) {
        (storageStats.usedBytes.toFloat() / storageStats.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val (audioDownloads, videoDownloads) = remember(downloads) {
        val ytSaved = downloads.filter {
            (it.category == "VIDEO" || it.category == "AUDIO") &&
                (it.url.contains("youtube.com", true) || it.url.contains("youtu.be", true))
        }
        ytSaved.count { it.category == "AUDIO" } to ytSaved.count { it.category == "VIDEO" }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header + Actions (matching reference top bar)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("home_menu_button")) {
                    Icon(
                        Icons.Default.Menu,
                        contentDescription = if (isIndonesian) "Buka menu" else "Open menu",
                        tint = if (ext.isDark) Color.White else MaterialTheme.colorScheme.onBackground
                    )
                }
                WhaleBrandHeader(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = { onNavigate(Routes.NOTIFICATIONS) },
                    modifier = Modifier.testTag("home_notifications_button")
                ) {
                    Box {
                        Icon(
                            Icons.Default.Notifications,
                            contentDescription = "Notifikasi",
                            tint = if (ext.isDark) Color.White else MaterialTheme.colorScheme.onBackground
                        )
                        if (unreadNotifications > 0) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF334B))
                                    .align(Alignment.TopEnd)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { onNavigate(Routes.SETTINGS) },
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Pengaturan",
                        tint = if (ext.isDark) Color.White else MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // Luminous Neon Wave Hero Card (matching reference MediaHub hero!)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(200.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .border(
                        1.2.dp,
                        Brush.linearGradient(
                            listOf(
                                NeonMagenta.copy(alpha = 0.72f),
                                ElectricBlue.copy(alpha = 0.65f),
                                ChampagneGold.copy(alpha = 0.45f)
                            )
                        ),
                        RoundedCornerShape(26.dp)
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF1F0B5A), Color(0xFF0E299E), Color(0xFF091447))
                            )
                        )
                )
                // Glowing soundwave curves & neon aura orbs
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(NeonMagenta.copy(alpha = 0.62f), Color.Transparent),
                            center = Offset(w * 0.18f, h * 0.28f),
                            radius = h * 0.95f
                        ),
                        radius = h * 0.95f,
                        center = Offset(w * 0.18f, h * 0.28f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(ElectricBlue.copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(w * 0.85f, h * 0.42f),
                            radius = h * 0.9f
                        ),
                        radius = h * 0.9f,
                        center = Offset(w * 0.85f, h * 0.42f)
                    )
                    val wave1 = Path().apply {
                        moveTo(0f, h * 0.68f)
                        cubicTo(w * 0.28f, h * 0.28f, w * 0.62f, h * 0.92f, w, h * 0.34f)
                    }
                    drawPath(
                        path = wave1,
                        brush = Brush.horizontalGradient(listOf(NeonMagenta, ElectricBlue, ChampagneGold)),
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val wave2 = Path().apply {
                        moveTo(0f, h * 0.78f)
                        cubicTo(w * 0.35f, h * 0.96f, w * 0.68f, h * 0.16f, w, h * 0.58f)
                    }
                    drawPath(
                        path = wave2,
                        brush = Brush.horizontalGradient(listOf(ChampagneGold.copy(alpha = 0.5f), NeonMagenta.copy(alpha = 0.6f))),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isIndonesian) "Semua Media &\nStudio dalam Satu\nAplikasi" else "All Your Media &\nStudio in One\nSimple App",
                                color = Color.White,
                                fontSize = 20.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isIndonesian) "Putar, edit video, olah audio & tonton YouTube" else "Play, edit video, mix audio & watch YouTube",
                                color = Color(0xFFD6E4FF),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(NeonMagenta.copy(alpha = 0.36f), ElectricBlue.copy(alpha = 0.42f)))
                                )
                                .border(
                                    2.dp,
                                    Brush.linearGradient(listOf(ChampagneGold, NeonMagenta)),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Headphones,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Crisp white frost capsule CTA ("Mulai Sekarang") matching reference!
                        Surface(
                            onClick = { onNavigate(Routes.AUDIO_STUDIO) },
                            shape = RoundedCornerShape(99.dp),
                            color = Color(0xF0F4F8FF),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("home_start_now_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color(0xFF0A144A), modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (isIndonesian) "Buka Studio" else "Open Studio",
                                    color = Color(0xFF0A144A),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                            }
                        }
                        // Sleek Glass Universal Search Trigger
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(99.dp))
                                .clickable { onNavigate(Routes.SEARCH) }
                                .testTag("home_search_bar"),
                            color = Color(0x66091244)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Search, contentDescription = if (isIndonesian) "Cari" else "Search", tint = ChampagneGold, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = if (isIndonesian) "Cari media..." else "Search media...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD6E4FF),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3 Iconic Glossy Rounded Gradient Feature Cards (EXACT match to reference!)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlossyFeatureCard(
                    modifier = Modifier.weight(1f).testTag("home_card_music"),
                    icon = Icons.Default.MusicNote,
                    title = if (isIndonesian) "Musik" else "Music",
                    subtitle = if (isIndonesian) "$audioCount Lagu" else "$audioCount Tracks",
                    topColor = NeonMagenta,
                    bottomColor = NeonPurple,
                    onClick = { onNavigate(Routes.MUSIC) }
                )
                GlossyFeatureCard(
                    modifier = Modifier.weight(1f).testTag("home_card_video"),
                    icon = Icons.Default.PlayArrow,
                    title = "Video",
                    subtitle = if (isIndonesian) "$videosCount Video" else "$videosCount Videos",
                    topColor = Color(0xFF1DB8FF),
                    bottomColor = Color(0xFF125BFF),
                    onClick = { onNavigate(Routes.VIDEO) }
                )
                GlossyFeatureCard(
                    modifier = Modifier.weight(1f).testTag("home_card_youtube"),
                    icon = Icons.Default.OndemandVideo,
                    title = "YouTube",
                    subtitle = if (isIndonesian) "Tonton & Cari" else "Watch & Search",
                    topColor = NeonYouTubeTop,
                    bottomColor = NeonYouTubeBottom,
                    onClick = { onNavigate(Routes.YOUTUBE) }
                )
            }
        }

        // Permission callout if media permission hasn't been granted yet
        if (!hasMediaPermission) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .border(1.dp, ElectricBlue.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onRequestPermission)
                        .testTag("grant_media_permission_card"),
                    color = Color(0xD80D1B5E)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isIndonesian) "Aktifkan Akses Media Perangkat" else "Enable Device Media Access",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = if (isIndonesian) "Ketuk untuk memindai foto, video, dan musik lokal." else "Tap to scan local photos, videos, and music.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFB5C7F7)
                            )
                        }
                    }
                }
            }
        }

        // Studio Kreatif (with clear section title so users know what both editors do)
        item {
            SectionTitle(
                title = if (isIndonesian) "Studio Kreatif" else "Creative Studio"
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val audioCardInteraction = remember { MutableInteractionSource() }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .premiumPressFx(audioCardInteraction, RoundedCornerShape(18.dp), accentGlow = NeonMagenta, isDark = true)
                        .clip(RoundedCornerShape(18.dp))
                        .border(
                            1.1.dp,
                            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), NeonMagenta.copy(alpha = 0.55f))),
                            RoundedCornerShape(18.dp)
                        )
                        .clickable(interactionSource = audioCardInteraction, indication = null) { onNavigate(Routes.AUDIO_STUDIO) }
                        .testTag("home_audio_studio_card"),
                    color = Color(0xDD14134F)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Brush.linearGradient(listOf(NeonMagenta, NeonPurple)))
                                .border(0.8.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isIndonesian) "Studio Audio" else "Audio Studio", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1)
                            Text(if (isIndonesian) "Pisah, rekam & nada" else "Stems, voice & pitch", color = Color(0xFFC5B4FF), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                val videoCardInteraction = remember { MutableInteractionSource() }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .premiumPressFx(videoCardInteraction, RoundedCornerShape(18.dp), accentGlow = ElectricBlue, isDark = true)
                        .clip(RoundedCornerShape(18.dp))
                        .border(
                            1.1.dp,
                            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), ElectricBlue.copy(alpha = 0.55f))),
                            RoundedCornerShape(18.dp)
                        )
                        .clickable(interactionSource = videoCardInteraction, indication = null) { onNavigate(Routes.MEDIA_EDITOR) }
                        .testTag("home_media_editor_card"),
                    color = Color(0xDD0C1E5C)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Brush.linearGradient(listOf(ElectricBlue, Color(0xFF125BFF))))
                                .border(0.8.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.ContentCut, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isIndonesian) "Editor Video" else "Video Editor", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1)
                            Text(if (isIndonesian) "Potong, efek & ekspor" else "Cut, effects & export", color = Color(0xFFB5D4FF), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Baru & Lanjutkan (local files the user recently added or paused)
        item {
            SectionHeaderRow(
                title = if (isIndonesian) "Baru & Lanjutkan" else "Recent & Continue",
                actionText = if (isIndonesian) "Lihat Semua" else "See All",
                onAction = { onNavigate(if (videosCount > 0) Routes.VIDEO else Routes.MUSIC) }
            )
            Spacer(Modifier.height(10.dp))
            val recList = (continueWatching + recentlyAdded).distinctBy { it.uri }.take(12)
            if (recList.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .border(1.dp, ext.borderSubtle.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onScanNow),
                    color = Color(0xC80D1750)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = ChampagneGold)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Scan", tint = ChampagneGold, modifier = Modifier.size(24.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isIndonesian) "Pindai Media Anda" else "Scan Your Media",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = if (isIndonesian) "Ketuk untuk memuat lagu, video, dan foto ke beranda." else "Tap to load songs, videos, and photos here.",
                                color = Color(0xFFAEC0F0),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(recList, key = { it.uri }) { item ->
                        Column(
                            modifier = Modifier
                                .width(138.dp)
                                .clickable {
                                    when (item.type) {
                                        MediaType.VIDEO -> onOpenVideo(item)
                                        MediaType.AUDIO -> onPlayAudio(item, recList.filter { it.type == MediaType.AUDIO }.ifEmpty { listOf(item) })
                                        else -> onOpenPhoto(item)
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(92.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.linearGradient(
                                            when (item.type) {
                                                MediaType.AUDIO -> listOf(NeonPurple, NeonMagenta)
                                                MediaType.VIDEO -> listOf(Color(0xFF0A2A7A), ElectricBlue)
                                                else -> listOf(Color(0xFF1A255E), Color(0xFF3A4999))
                                            }
                                        )
                                    )
                            ) {
                                if (item.type == MediaType.VIDEO) {
                                    VideoThumbnailImage(
                                        videoUri = item.uri,
                                        contentDescription = item.displayName,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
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
                                        tint = Color.White,
                                        modifier = Modifier.size(34.dp).align(Alignment.Center)
                                    )
                                }
                                // Duration pill badge
                                if (item.durationMs > 0L) {
                                    Surface(
                                        color = Color(0xB8040720),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                if (item.type == MediaType.AUDIO) Icons.Default.Headphones else Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = FormatUtils.formatDuration(item.durationMs),
                                                color = Color.White,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = item.displayName,
                                color = if (ext.isDark) Color.White else MaterialTheme.colorScheme.onBackground,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }

        // Koleksi & Alat (clearer name than "Playlist Pilihan" + direct Galeri Foto access)
        item {
            SectionHeaderRow(
                title = if (isIndonesian) "Koleksi & Alat" else "Library & Tools",
                actionText = if (isIndonesian) "Semua" else "All",
                onAction = { onNavigate(Routes.COLLECTIONS) }
            )
            Spacer(Modifier.height(10.dp))
            val featured = listOf(
                Triple(
                    if (isVpnActive) (if (isIndonesian) "VPN Aktif" else "VPN Active")
                    else (if (isIndonesian) "VPN Cepat" else "Fast VPN"),
                    Icons.Default.VpnKey,
                    Pair(Color(0xFF00E5A0), Color(0xFF006BFF)) to Routes.VPN
                ),
                Triple(if (isIndonesian) "Galeri ($imagesCount)" else "Gallery ($imagesCount)", Icons.Default.PhotoLibrary, Pair(Color(0xFFFF6E9D), NeonPink) to Routes.GALLERY),
                Triple(if (isIndonesian) "Favorit ($favoritesCount)" else "Favorites ($favoritesCount)", Icons.Default.Favorite, Pair(NeonPink, Color(0xFFAA1066)) to Routes.FAVORITES),
                Triple(if (isIndonesian) "Playlist" else "Playlists", Icons.AutoMirrored.Filled.QueueMusic, Pair(NeonAmber, NeonOrange) to Routes.PLAYLISTS),
                Triple(if (isIndonesian) "Pindai" else "Scanner", Icons.Default.Radar, Pair(Color(0xFF00D9B5), Color(0xFF00789E)) to Routes.SCANNER),
                Triple(if (isIndonesian) "Bersihkan" else "Cleanup", Icons.Default.CleaningServices, Pair(Color(0xFFFF7A45), Color(0xFFC82850)) to Routes.CLEANUP),
                Triple(if (isIndonesian) "Bantuan" else "Help", Icons.AutoMirrored.Filled.HelpOutline, Pair(Color(0xFF6B8AFF), Color(0xFF283799)) to Routes.HELP),
                Triple(if (isIndonesian) "Dukung" else "Support", Icons.Default.VolunteerActivism, Pair(Color(0xFFFF4F7A), Color(0xFFAD0E48)) to Routes.SUPPORT_US)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(featured) { (label, icon, pair) ->
                    val (colors, route) = pair
                    Column(
                        modifier = Modifier
                            .width(96.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onNavigate(route) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.linearGradient(listOf(colors.first, colors.second)))
                                .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(32.dp)
                                    .background(
                                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.Transparent))
                                    )
                            )
                            Icon(
                                icon,
                                contentDescription = label,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp).align(Alignment.Center)
                            )
                            if (route == Routes.VPN && isVpnActive) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00F5A0))
                                        .border(1.2.dp, Color.White, CircleShape)
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = label,
                            color = if (ext.isDark) Color.White else MaterialTheme.colorScheme.onBackground,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )
                    }
                }
            }
        }

        // Clean Glass Storage & Unduhan Summary Strip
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
                        .border(1.dp, ElectricBlue.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigate(Routes.STORAGE) }
                        .testTag("home_storage_card"),
                    color = Color(0xCC0B164A)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Storage, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isIndonesian) "Penyimpanan" else "Storage",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(Modifier.height(9.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(usedRatio)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(Brush.horizontalGradient(listOf(NeonMagenta, ElectricBlue, ChampagneGold)))
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${FormatUtils.formatSize(storageStats.freeBytes)} ${if (isIndonesian) "tersedia" else "free"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFB8C9F8),
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, NeonMagenta.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigate(Routes.DOWNLOADS) }
                        .testTag("home_downloads_summary_card"),
                    color = Color(0xCC12124D)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = NeonMagenta, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isIndonesian) "Unduhan" else "Downloads",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${videoDownloads + audioDownloads}",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = Color.White
                        )
                        Text(
                            text = "$videoDownloads Video • $audioDownloads Audio",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Recently Played row (only shown when user has playback history)
        if (recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = if (isIndonesian) "Baru Diputar" else "Recently Played",
                    actionText = if (isIndonesian) "Riwayat" else "History",
                    onAction = { onNavigate(Routes.RECENT_OPENED) }
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(recentlyPlayed.take(10), key = { it.uri }) { item ->
                        Surface(
                            modifier = Modifier
                                .width(152.dp)
                                .border(1.dp, ext.borderSubtle.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    when (item.type) {
                                        MediaType.VIDEO -> onOpenVideo(item)
                                        MediaType.AUDIO -> onPlayAudio(item, recentlyPlayed.filter { it.type == MediaType.AUDIO })
                                        else -> onOpenPhoto(item)
                                    }
                                },
                            color = Color(0xCC0D1750)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when (item.type) {
                                                MediaType.AUDIO -> Brush.linearGradient(listOf(NeonMagenta, NeonPurple))
                                                MediaType.VIDEO -> Brush.linearGradient(listOf(ElectricBlue, Color(0xFF125BFF)))
                                                else -> Brush.linearGradient(listOf(ChampagneGold, ElectricBlue))
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when (item.type) {
                                            MediaType.VIDEO -> Icons.Default.VideoLibrary
                                            MediaType.AUDIO -> Icons.Default.MusicNote
                                            else -> Icons.Default.PhotoLibrary
                                        },
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.displayName,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (item.artist.isNotBlank()) item.artist else item.bucketName,
                                        color = Color(0xFFAEC0F0),
                                        fontSize = 10.sp,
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
}

@Composable
private fun GlossyFeatureCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    topColor: Color,
    bottomColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(114.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(1.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        // Glossy top specular sheen matching the reference cards
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f), Color.Transparent)))
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionText: String,
    onAction: () -> Unit
) {
    val ext = LocalLembataColors.current
    val actionColor = if (ext.isDark) Color(0xFFB8C9F8) else MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = if (ext.isDark) Color.White else MaterialTheme.colorScheme.onBackground,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(99.dp))
                .clickable(onClick = onAction)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = actionText,
                color = actionColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = actionText,
                tint = actionColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.4.sp
        ),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.padding(horizontal = 16.dp)
    )
}
