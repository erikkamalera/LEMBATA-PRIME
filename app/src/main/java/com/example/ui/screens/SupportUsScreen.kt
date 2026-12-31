package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.data.OFFICIAL_SUPPORT_CHANNEL_ID
import com.example.core.data.OFFICIAL_SUPPORT_CHANNEL_URL
import com.example.core.data.YouTubeVideoUi
import com.example.core.database.YoutubeRecordEntity
import com.example.ui.SupportChannelUiState
import com.example.ui.components.LuxuryTopBar
import com.example.ui.components.shareText
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.ObsidianBlack

@Composable
fun SupportUsScreen(
    state: SupportChannelUiState,
    isApiKeyConfigured: Boolean,
    favorites: List<YoutubeRecordEntity>,
    watchLater: List<YoutubeRecordEntity>,
    onBack: () -> Unit,
    onInitialLoad: () -> Unit,
    onRefresh: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onOrderChange: (String) -> Unit,
    onLoadMore: () -> Unit,
    onSelectVideo: (YouTubeVideoUi?) -> Unit,
    onToggleFavorite: (YouTubeVideoUi) -> Unit,
    onToggleWatchLater: (YouTubeVideoUi) -> Unit,
    onOpenDownloadManager: () -> Unit,
    onRecordOfflineDownload: (YouTubeVideoUi, Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val ext = LocalLembataColors.current
    var downloadDialogVideo by remember { mutableStateOf<YouTubeVideoUi?>(null) }

    val openUrl: (String) -> Unit = { url ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    LaunchedEffect(Unit) {
        onInitialLoad()
    }

    BackHandler(enabled = state.activeVideo != null) {
        onSelectVideo(null)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(
            title = "Dukung Kami",
            subtitle = "Tonton, bagikan & dukung kanal resmi",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = {
                        shareText(
                            context,
                            "Dukung Kanal Resmi LEMBATA PRIME",
                            "Tonton, sukai, bagikan, dan berlangganan kanal YouTube resmi kami:\n$OFFICIAL_SUPPORT_CHANNEL_URL"
                        )
                    },
                    modifier = Modifier.testTag("support_share_channel_top")
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Bagikan channel", tint = ext.goldAccent)
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !state.isLoadingVideos,
                    modifier = Modifier.testTag("support_refresh_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh konten", tint = ext.goldAccent)
                }
            }
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 680.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Active Official Embedded YouTube Player
                state.activeVideo?.let { active ->
                    item(key = "active_player") {
                        OfficialYouTubePlayerCard(
                            video = active,
                            isFavorite = favorites.any { it.videoId == active.id },
                            isWatchLater = watchLater.any { it.videoId == active.id },
                            onToggleFavorite = { onToggleFavorite(active) },
                            onToggleWatchLater = { onToggleWatchLater(active) },
                            onOpenDownloadOptions = { downloadDialogVideo = active },
                            onClose = { onSelectVideo(null) }
                        )
                    }
                }

                // Channel Identity Hero Card
                item(key = "channel_hero") {
                    val ch = state.channel
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.goldAccent.copy(alpha = 0.5f), RoundedCornerShape(24.dp)),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(24.dp),
                        tonalElevation = 4.dp
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp)
                                    .background(
                                        Brush.linearGradient(listOf(ObsidianBlack, DeepNavy, ObsidianBlack))
                                    )
                            ) {
                                val bannerUrl = ch?.bannerUrl
                                if (!bannerUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = bannerUrl,
                                        contentDescription = "Banner kanal YouTube",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_hero_ocean),
                                        contentDescription = "LEMBATA PRIME ocean banner",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.85f))
                                            )
                                        )
                                )
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Official channel avatar (API) or LEMBATA PRIME whale logo
                                    val avatarUrl = ch?.avatarUrl
                                    if (!avatarUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = avatarUrl,
                                            contentDescription = "Foto profil kanal",
                                            modifier = Modifier
                                                .size(60.dp)
                                                .clip(CircleShape)
                                                .border(2.dp, ext.goldAccent, CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_launcher_whale),
                                            contentDescription = "Logo resmi LEMBATA PRIME",
                                            modifier = Modifier
                                                .size(60.dp)
                                                .clip(CircleShape)
                                                .border(2.dp, ext.goldAccent, CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ch?.title?.ifBlank { "Kanal YouTube Resmi" } ?: "Kanal YouTube Resmi",
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "ID: $OFFICIAL_SUPPORT_CHANNEL_ID",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.champagne,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Dukung perjalanan dan karya kami dengan menonton, menyukai, membagikan, serta berlangganan kanal YouTube resmi kami. Terima kasih atas dukungan Anda.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                val chDesc = ch?.description
                                if (!chDesc.isNullOrBlank()) {
                                    Text(
                                        text = chDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // Real API statistics only (never fabricated)
                                val subLabel = ch?.subscriberCountLabel
                                val vidLabel = ch?.videoCountLabel
                                if (!subLabel.isNullOrBlank() || !vidLabel.isNullOrBlank()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (!subLabel.isNullOrBlank()) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text(
                                                    text = "$subLabel Subscriber",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = ext.goldAccent,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                        if (!vidLabel.isNullOrBlank()) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text(
                                                    text = "$vidLabel Video",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Primary Support CTAs
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { openUrl("$OFFICIAL_SUPPORT_CHANNEL_URL?sub_confirmation=1") },
                                        colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                                        modifier = Modifier.weight(1f).testTag("support_subscribe_button")
                                    ) {
                                        Icon(Icons.Default.Subscriptions, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Langganan", color = Color.White, maxLines = 1)
                                    }
                                    Button(
                                        onClick = { openUrl(OFFICIAL_SUPPORT_CHANNEL_URL) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                                        modifier = Modifier.weight(1f).testTag("support_visit_channel_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = ext.onAccent, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Kunjungi", color = ext.onAccent, maxLines = 1)
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        shareText(
                                            context,
                                            "Dukung Kanal YouTube Resmi",
                                            "Dukung perjalanan dan karya kami di kanal YouTube resmi:\n$OFFICIAL_SUPPORT_CHANNEL_URL"
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("support_share_channel_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Bagikan Kanal")
                                }
                            }
                        }
                    }
                }

                // Search & Filter controls for channel videos
                item(key = "channel_controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = state.query,
                                    onValueChange = onQueryChange,
                                    placeholder = { Text("Cari video di kanal ini...") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = {
                                        keyboardController?.hide()
                                        onSearch()
                                    }),
                                    trailingIcon = if (state.query.isNotEmpty()) {
                                        {
                                            IconButton(onClick = { onQueryChange(""); onSearch() }) {
                                                Icon(Icons.Default.Close, contentDescription = "Hapus pencarian")
                                            }
                                        }
                                    } else null,
                                    modifier = Modifier.weight(1f).testTag("support_search_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { keyboardController?.hide(); onSearch() },
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                                    modifier = Modifier.height(52.dp).testTag("support_search_button")
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = "Cari video kanal", tint = ext.onAccent)
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = state.order == "date",
                                        onClick = { onOrderChange("date") },
                                        label = { Text("Terbaru") }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = state.order == "viewCount",
                                        onClick = { onOrderChange("viewCount") },
                                        label = { Text("Populer & Unggulan") }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = false,
                                        onClick = { openUrl("$OFFICIAL_SUPPORT_CHANNEL_URL/videos") },
                                        label = { Text("Lihat Semua di YouTube") }
                                    )
                                }
                        }
                    }
                }

                // Loading or error state (no API key gate — falls back automatically to official YouTube Atom feed)
                if (state.isLoadingVideos && state.videos.isEmpty()) {
                    item(key = "loading_state") {
                        Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ext.goldAccent)
                        }
                    }
                } else if (state.error != null && state.videos.isEmpty()) {
                    item(key = "error_state") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(34.dp))
                                Text(state.error, style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = onRefresh, modifier = Modifier.weight(1f)) {
                                        Text("Coba Lagi")
                                    }
                                    Button(
                                        onClick = { openUrl(OFFICIAL_SUPPORT_CHANNEL_URL) },
                                        colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Buka YouTube", color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Featured Video Highlight
                    state.featuredVideo?.let { featured ->
                        item(key = "featured_header") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "VIDEO UNGGULAN",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = MaterialTheme.typography.displayLarge.fontFamily,
                                        letterSpacing = 1.sp
                                    ),
                                    color = ext.goldAccent
                                )
                            }
                        }
                        item(key = "featured_card") {
                            YouTubeVideoCard(
                                video = featured,
                                isFavorite = favorites.any { it.videoId == featured.id },
                                isWatchLater = watchLater.any { it.videoId == featured.id },
                                onClick = { onSelectVideo(featured) },
                                onToggleFavorite = { onToggleFavorite(featured) },
                                onToggleWatchLater = { onToggleWatchLater(featured) },
                                showShareButton = true
                            )
                        }
                    }

                    if (state.videos.isNotEmpty()) {
                        item(key = "list_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    if (state.order == "viewCount") "VIDEO POPULER" else "VIDEO TERBARU",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = MaterialTheme.typography.displayLarge.fontFamily,
                                        letterSpacing = 1.sp
                                    )
                                )
                                Text(
                                    "${state.videos.size} dimuat",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (isWide) {
                            items(state.videos.chunked(2)) { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                                    pair.forEach { vid ->
                                        YouTubeVideoCard(
                                            video = vid,
                                            isFavorite = favorites.any { it.videoId == vid.id },
                                            isWatchLater = watchLater.any { it.videoId == vid.id },
                                            onClick = { onSelectVideo(vid) },
                                            onToggleFavorite = { onToggleFavorite(vid) },
                                            onToggleWatchLater = { onToggleWatchLater(vid) },
                                            showShareButton = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            items(state.videos, key = { it.id }) { vid ->
                                YouTubeVideoCard(
                                    video = vid,
                                    isFavorite = favorites.any { it.videoId == vid.id },
                                    isWatchLater = watchLater.any { it.videoId == vid.id },
                                    onClick = { onSelectVideo(vid) },
                                    onToggleFavorite = { onToggleFavorite(vid) },
                                    onToggleWatchLater = { onToggleWatchLater(vid) },
                                    showShareButton = true
                                )
                            }
                        }

                        // Load More pagination
                        if (!state.nextPageToken.isNullOrBlank()) {
                            item(key = "load_more") {
                                OutlinedButton(
                                    onClick = onLoadMore,
                                    enabled = !state.isLoadingMore,
                                    modifier = Modifier.fillMaxWidth().testTag("support_load_more_button")
                                ) {
                                    if (state.isLoadingMore) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ext.goldAccent)
                                    } else {
                                        Text("Muat Video Lainnya")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    downloadDialogVideo?.let { vid ->
        YouTubeOfflineOptionsDialog(
            video = vid,
            onSaveWatchLater = { onToggleWatchLater(vid) },
            onOpenDownloadManager = onOpenDownloadManager,
            onRecordOffline = { isAudio -> onRecordOfflineDownload(vid, isAudio) },
            onDismiss = { downloadDialogVideo = null }
        )
    }
}
