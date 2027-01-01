package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.core.database.MediaItemEntity
import com.example.core.util.FormatUtils
import com.example.ui.components.VideoThumbnailImage
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalLembataColors
import kotlinx.coroutines.delay

@Composable
internal fun EditorVideoPreviewBox(
    videoUri: String,
    startMs: Long,
    endMs: Long,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onPauseMainPlayer: () -> Unit,
    onPositionUpdate: (Long) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current

    val player = remember(videoUri) {
        onPauseMainPlayer()
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(videoUri)))
            prepare()
            playWhenReady = false
        }
    }

    LaunchedEffect(isPlaying, player) {
        if (isPlaying) {
            if (player.currentPosition < startMs || player.currentPosition >= endMs - 100L) {
                player.seekTo(startMs)
            }
            player.play()
        } else {
            player.pause()
        }
    }

    val latestStartMs by androidx.compose.runtime.rememberUpdatedState(startMs)
    val latestOnPositionUpdate by androidx.compose.runtime.rememberUpdatedState(onPositionUpdate)

    LaunchedEffect(player, isPlaying, startMs, endMs) {
        val initialPos = player.currentPosition.coerceAtLeast(0L)
        latestOnPositionUpdate(initialPos)
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            val pos = player.currentPosition.coerceAtLeast(0L)
            latestOnPositionUpdate(pos)
            if (endMs > startMs + 300L && pos >= endMs) {
                player.seekTo(startMs)
            }
            delay(180L)
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    player.seekTo(latestStartMs)
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                }
            },
            update = { view -> view.player = player },
            modifier = Modifier.fillMaxSize()
        )
        IconButton(
            onClick = onTogglePlay,
            modifier = Modifier
                .align(Alignment.Center)
                .size(56.dp)
                .background(ext.goldAccent.copy(alpha = 0.88f), RoundedCornerShape(50))
                .testTag("editor_video_preview_toggle")
        ) {
            Icon(
                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Jeda preview" else "Putar preview",
                tint = ext.onAccent,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
internal fun EditorResultCard(
    fileName: String,
    folderLabel: String,
    onPlay: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, EmeraldGreen, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(26.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Berhasil Disimpan!", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text("$folderLabel/$fileName", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = onPlay,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen, contentColor = Color.White)
            ) {
                Text("Putar")
            }
        }
    }
}

@Composable
internal fun EditorExportControls(
    outputName: String,
    onOutputNameChange: (String) -> Unit,
    fileExt: String,
    isProcessing: Boolean,
    progress: Float,
    actionLabel: String,
    enabled: Boolean,
    onAction: () -> Unit,
    testTag: String
) {
    val ext = LocalLembataColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = outputName,
                onValueChange = onOutputNameChange,
                label = { Text("Nama file hasil (.$fileExt)") },
                singleLine = true,
                enabled = !isProcessing,
                modifier = Modifier.fillMaxWidth()
            )
            if (isProcessing) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                    color = ext.goldAccent
                )
                Text(
                    "Memproses... ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.goldAccent
                )
            }
            Button(
                onClick = onAction,
                enabled = enabled && !isProcessing && outputName.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent, contentColor = ext.onAccent),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag(testTag)
            ) {
                Text(if (isProcessing) "Memproses..." else actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun EditorMergeClipRow(
    index: Int,
    item: MediaItemEntity,
    isVideo: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    val ext = LocalLembataColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${index + 1}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = ext.goldAccent,
                modifier = Modifier.width(22.dp)
            )
            if (isVideo) {
                VideoThumbnailImage(
                    videoUri = item.uri,
                    contentDescription = item.displayName,
                    modifier = Modifier
                        .width(56.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ext.goldAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(FormatUtils.formatDuration(item.durationMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                Icon(Icons.Default.ArrowUpward, contentDescription = "Geser ke atas", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                Icon(Icons.Default.ArrowDownward, contentDescription = "Geser ke bawah", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Close, contentDescription = "Hapus dari daftar", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun EditorMediaPickerDialog(
    title: String,
    videos: List<MediaItemEntity>,
    audios: List<MediaItemEntity>,
    allowVideo: Boolean,
    allowAudio: Boolean,
    onPick: (MediaItemEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalLembataColors.current
    var filter by remember {
        mutableStateOf(
            when {
                allowVideo && !allowAudio -> "Video"
                !allowVideo && allowAudio -> "Audio"
                else -> "Audio"
            }
        )
    }
    val list = remember(videos, audios, filter) {
        when (filter) {
            "Video" -> videos
            "Audio" -> audios
            else -> audios + videos
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (allowVideo && allowAudio) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Audio", "Video").forEach { f ->
                            FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f) })
                        }
                    }
                }
                if (list.isEmpty()) {
                    Text("Belum ada media lokal yang sesuai. Pindai perangkat dari Beranda terlebih dahulu.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(list, key = { it.uri }) { item ->
                            val isVid = item.mimeType.startsWith("video/", true)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onPick(item)
                                        onDismiss()
                                    },
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (isVid) {
                                        VideoThumbnailImage(
                                            videoUri = item.uri,
                                            contentDescription = item.displayName,
                                            modifier = Modifier.width(52.dp).height(34.dp).clip(RoundedCornerShape(6.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(Icons.Default.AudioFile, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(22.dp))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${if (isVid) "VIDEO" else item.artist.ifBlank { "Audio" }} • ${FormatUtils.formatDuration(item.durationMs)}",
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
