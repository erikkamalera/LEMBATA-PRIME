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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.core.database.MediaItemEntity
import com.example.core.database.PlaylistEntity
import com.example.core.util.FormatUtils
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.LuxuryTopBar
import com.example.ui.components.MediaInfoDialog
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.ObsidianBlack
import kotlinx.coroutines.delay

@Composable
fun VideoLibraryScreen(
    videos: List<MediaItemEntity>,
    onScanNow: () -> Unit,
    onOpenVideo: (MediaItemEntity, List<MediaItemEntity>, Boolean) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit
) {
    val ext = LocalLembataColors.current
    var filter by remember { mutableStateOf("SEMUA") }
    var search by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }

    val filtered = remember(videos, filter, search) {
        var list = when (filter) {
            "LANJUTKAN" -> videos.filter { it.lastPositionMs > 0L }
            "FAVORIT" -> videos.filter { it.isFavorite }
            else -> videos
        }
        if (search.isNotBlank()) {
            list = list.filter { it.displayName.contains(search, true) || it.bucketName.contains(search, true) }
        }
        list
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(
            title = "VIDEO PLAYER",
            subtitle = "${videos.size} video tersedia • Media3 ExoPlayer",
            actions = {
                if (filtered.size > 1) {
                    IconButton(onClick = { onOpenVideo(filtered.first(), filtered, true) }) {
                        Icon(Icons.Default.Shuffle, contentDescription = "Putar acak video", tint = ext.goldAccent)
                    }
                }
                IconButton(onClick = { showSearch = !showSearch }, modifier = Modifier.testTag("video_search_toggle")) {
                    Icon(Icons.Default.Search, contentDescription = "Search videos", tint = ext.goldAccent)
                }
            }
        )
        if (showSearch) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Cari video...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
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
            LuxuryEmptyState(
                icon = Icons.Default.VideoLibrary,
                title = "Belum ada video lokal",
                description = "Berikan izin media atau pindai perangkat untuk memutar MP4, MKV, WEBM, AVI, MOV, dan lainnya.",
                actionLabel = "Pindai Video",
                onAction = onScanNow
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.uri }) { vid ->
                    val resumeRatio = if (vid.durationMs > 0L) (vid.lastPositionMs.toFloat() / vid.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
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
                                    .width(126.dp)
                                    .height(74.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = Uri.parse(vid.uri),
                                    contentDescription = vid.displayName,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianBlack.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(18.dp))
                                }
                                if (vid.durationMs > 0) {
                                    Text(
                                        text = FormatUtils.formatDuration(vid.durationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .background(ObsidianBlack.copy(alpha = 0.78f), RoundedCornerShape(4.dp))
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
                            IconButton(onClick = { onToggleFavorite(vid) }) {
                                Icon(
                                    if (vid.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = ext.goldAccent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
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
    onBack: () -> Unit,
    onSavePosition: (String, Long) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onAddToPlaylist: (Long, String) -> Unit,
    onCreatePlaylist: (String) -> Unit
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
    var externalSubtitleUri by remember { mutableStateOf<Uri?>(null) }

    // Pro A-B Loop feature
    var loopStartMs by remember { mutableStateOf<Long?>(null) }
    var loopEndMs by remember { mutableStateOf<Long?>(null) }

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
            playbackParameters = PlaybackParameters(speed)
            if (currentVideo.lastPositionMs > 1000L && currentVideo.lastPositionMs < currentVideo.durationMs - 2000L) {
                seekTo(currentVideo.lastPositionMs)
            }
            prepare()
            playWhenReady = true
        }
    }

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) externalSubtitleUri = uri
    }

    DisposableEffect(exoPlayer, repeatMode, currentIndex, shuffleEnabled) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(1L)
                } else if (state == Player.STATE_ENDED) {
                    when (repeatMode) {
                        Player.REPEAT_MODE_ONE -> {
                            exoPlayer.seekTo(0L)
                            exoPlayer.play()
                        }
                        Player.REPEAT_MODE_ALL -> {
                            if (queue.size > 1) goNextVideo()
                            else {
                                exoPlayer.seekTo(0L)
                                exoPlayer.play()
                            }
                        }
                        else -> {
                            // Sekali saja langsung ke video berikutnya
                            if (currentIndex < queue.lastIndex || (shuffleEnabled && queue.size > 1)) {
                                goNextVideo()
                            }
                        }
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            onSavePosition(currentVideo.uri, exoPlayer.currentPosition)
            exoPlayer.removeListener(listener)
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
                            gestureHudText = "Brightness: ${(next * 100).toInt()}%"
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
            if (gestureHudText != null && (gestureHudText!!.startsWith("+") || gestureHudText!!.startsWith("-"))) {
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
                // Top Control Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(ObsidianBlack.copy(alpha = 0.75f))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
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
                            "${currentIndex + 1}/${queue.size} • $repeatLabel • ${if (shuffleEnabled) "Acak" else "Berurutan"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.goldAccent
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
                        modifier = Modifier.size(68.dp).background(ext.goldAccent, CircleShape).testTag("video_play_pause")
                    ) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play or pause",
                            tint = ObsidianBlack,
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

                // Bottom Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(ObsidianBlack.copy(alpha = 0.80f))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    // Explicit Repeat & Sequential/Shuffle pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = repeatMode == Player.REPEAT_MODE_OFF,
                            onClick = { repeatMode = Player.REPEAT_MODE_OFF },
                            label = { Text("Sekali → Lanjut", maxLines = 1) }
                        )
                        FilterChip(
                            selected = repeatMode == Player.REPEAT_MODE_ONE,
                            onClick = { repeatMode = Player.REPEAT_MODE_ONE },
                            label = { Text("Ulang 1", maxLines = 1) },
                            leadingIcon = { Icon(Icons.Default.RepeatOne, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        FilterChip(
                            selected = repeatMode == Player.REPEAT_MODE_ALL,
                            onClick = { repeatMode = Player.REPEAT_MODE_ALL },
                            label = { Text("Ulang Semua", maxLines = 1) },
                            leadingIcon = { Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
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
                        Text(FormatUtils.formatDuration(durationMs), style = MaterialTheme.typography.labelMedium, color = Color.White)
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
                            // A-B Loop toggle
                            when {
                                loopStartMs == null -> {
                                    loopStartMs = exoPlayer.currentPosition
                                    gestureHudText = "Loop A: ${FormatUtils.formatDuration(loopStartMs!!)}"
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
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${idx + 1}", style = MaterialTheme.typography.labelMedium, color = ext.goldAccent, modifier = Modifier.width(24.dp))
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

    if (showInfo) MediaInfoDialog(currentVideo) { showInfo = false }
    if (showPlaylist) AddToPlaylistDialog(playlists, { onAddToPlaylist(it, currentVideo.uri) }, onCreatePlaylist) { showPlaylist = false }
}
