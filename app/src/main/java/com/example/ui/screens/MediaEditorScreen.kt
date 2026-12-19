package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Merge
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.example.core.database.MediaItemEntity
import com.example.core.util.FormatUtils
import com.example.media.AudioMixerEngine
import com.example.media.DecodedAudioTrack
import com.example.media.MediaEditorEngine
import com.example.ui.components.LuxuryTopBar
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.LocalLembataColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Professional Studio Media Editor for:
 * 1. Potong Video (Lossless MP4 stream copy)
 * 2. Gabung Video (Seamless MP4 concatenation)
 * 3. Potong Audio (All formats -> Lossless 44.1kHz Stereo WAV with Fade-In/Out)
 * 4. Gabung Audio (Sequential multi-track WAV with Equal-Power Crossfade)
 */
@Composable
fun MediaEditorScreen(
    videos: List<MediaItemEntity>,
    audios: List<MediaItemEntity>,
    initialMode: String = "TRIM_VIDEO",
    initialMedia: MediaItemEntity? = null,
    onBack: () -> Unit,
    onPauseMainPlayer: () -> Unit,
    onMediaSaved: (uri: String, fileName: String, isVideo: Boolean) -> Unit,
    onPlayResult: (uri: String, fileName: String, isVideo: Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalLembataColors.current

    var activeMode by remember(initialMode) { mutableStateOf(initialMode) }

    // Trim Video state
    var trimVideoSource by remember(initialMedia, initialMode) {
        mutableStateOf(
            if (initialMode == "TRIM_VIDEO" && initialMedia != null && initialMedia.mimeType.startsWith("video/", true)) initialMedia
            else videos.firstOrNull()
        )
    }
    var trimVideoRange by remember(trimVideoSource?.uri) { mutableStateOf(0f..1f) }
    var trimVideoPreviewPlaying by remember { mutableStateOf(false) }
    var trimVideoPosMs by remember { mutableLongStateOf(0L) }
    var trimVideoName by remember(trimVideoSource?.uri) {
        mutableStateOf("TRIM_${trimVideoSource?.displayName?.substringBeforeLast('.')?.take(22) ?: "Video"}")
    }

    // Merge Video state
    var mergeVideoClips by remember { mutableStateOf<List<MediaItemEntity>>(emptyList()) }
    var mergeVideoName by remember { mutableStateOf("GABUNG_VIDEO_${System.currentTimeMillis().toString().takeLast(5)}") }

    // Trim Audio state
    var trimAudioSource by remember(initialMedia, initialMode) {
        mutableStateOf(
            if (initialMode == "TRIM_AUDIO" && initialMedia != null) initialMedia
            else audios.firstOrNull()
        )
    }
    var decodedTrimAudio by remember { mutableStateOf<DecodedAudioTrack?>(null) }
    var decodingAudio by remember { mutableStateOf(false) }
    var trimAudioRange by remember(trimAudioSource?.uri) { mutableStateOf(0f..1f) }
    var trimAudioFadeIn by remember { mutableFloatStateOf(0.5f) }
    var trimAudioFadeOut by remember { mutableFloatStateOf(1.0f) }
    var trimAudioPlaying by remember { mutableStateOf(false) }
    var trimAudioName by remember(trimAudioSource?.uri) {
        mutableStateOf("TRIM_${trimAudioSource?.displayName?.substringBeforeLast('.')?.take(22) ?: "Audio"}")
    }

    // Merge Audio state
    var mergeAudioClips by remember { mutableStateOf<List<MediaItemEntity>>(emptyList()) }
    var mergeAudioCrossfade by remember { mutableFloatStateOf(1.5f) }
    var mergeAudioName by remember { mutableStateOf("GABUNG_AUDIO_${System.currentTimeMillis().toString().takeLast(5)}") }

    // Export state
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var lastResult by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) } // uri, name, isVideo

    // Picker state
    var showPickerFor by remember { mutableStateOf<String?>(null) }

    // Decode waveform automatically when switching to Trim Audio
    LaunchedEffect(activeMode, trimAudioSource?.uri) {
        if (activeMode == "TRIM_AUDIO" && trimAudioSource != null && decodedTrimAudio?.uri != trimAudioSource?.uri) {
            decodingAudio = true
            val src = trimAudioSource!!
            AudioMixerEngine.decodeTrack(context, src.uri, src.displayName).onSuccess {
                decodedTrimAudio = it
            }
            decodingAudio = false
        }
    }

    // Lightweight preview ExoPlayer for Trim Audio
    val trimAudioPlayer = remember(trimAudioSource?.uri, activeMode) {
        if (activeMode == "TRIM_AUDIO" && trimAudioSource != null) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(trimAudioSource!!.uri)))
                prepare()
            }
        } else null
    }
    DisposableEffect(trimAudioPlayer) {
        onDispose { trimAudioPlayer?.release() }
    }
    LaunchedEffect(trimAudioPlaying, trimAudioPlayer, trimAudioRange) {
        val p = trimAudioPlayer ?: return@LaunchedEffect
        val totalMs = (trimAudioSource?.durationMs ?: 0L).coerceAtLeast(1L)
        val startMs = (trimAudioRange.start * totalMs).toLong()
        val endMs = (trimAudioRange.endInclusive * totalMs).toLong()
        if (trimAudioPlaying) {
            onPauseMainPlayer()
            p.seekTo(startMs)
            p.play()
            while (trimAudioPlaying) {
                if (p.currentPosition >= endMs && endMs > startMs + 300L) {
                    p.seekTo(startMs)
                }
                delay(160L)
            }
        } else {
            p.pause()
        }
    }

    val modes = listOf(
        Triple("TRIM_VIDEO", "Potong Video", Icons.Default.ContentCut),
        Triple("MERGE_VIDEO", "Gabung Video", Icons.Default.Merge),
        Triple("TRIM_AUDIO", "Potong Audio", Icons.Default.GraphicEq),
        Triple("MERGE_AUDIO", "Gabung Audio", Icons.Default.MusicNote)
    )

    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(
            title = "STUDIO POTONG & GABUNG",
            subtitle = "Editor Video & Audio Tanpa Merusak File Asli",
            onBack = onBack
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(modes) { (key, label, icon) ->
                FilterChip(
                    selected = activeMode == key,
                    onClick = {
                        if (!isProcessing) {
                            activeMode = key
                            trimVideoPreviewPlaying = false
                            trimAudioPlaying = false
                            lastResult = null
                        }
                    },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("editor_tab_$key")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeMode) {
                "TRIM_VIDEO" -> {
                    item {
                        val src = trimVideoSource
                        if (src == null) {
                            OutlinedButton(onClick = { showPickerFor = "TRIM_VIDEO" }, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                                Icon(Icons.Default.VideoFile, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Pilih Video untuk Dipotong")
                            }
                        } else {
                            val totalMs = src.durationMs.coerceAtLeast(1000L)
                            val startMs = (trimVideoRange.start * totalMs).toLong()
                            val endMs = (trimVideoRange.endInclusive * totalMs).toLong().coerceAtLeast(startMs + 500L)

                            EditorVideoPreviewBox(
                                videoUri = src.uri,
                                startMs = startMs,
                                endMs = endMs,
                                isPlaying = trimVideoPreviewPlaying,
                                onTogglePlay = { trimVideoPreviewPlaying = !trimVideoPreviewPlaying },
                                onPauseMainPlayer = onPauseMainPlayer,
                                onPositionUpdate = { trimVideoPosMs = it }
                            )
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth().border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp)),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(src.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "Potongan: ${FormatUtils.formatDuration(endMs - startMs)} (dari ${FormatUtils.formatDuration(totalMs)}) • Lossless MP4",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ext.goldAccent
                                            )
                                        }
                                        OutlinedButton(onClick = { trimVideoPreviewPlaying = false; showPickerFor = "TRIM_VIDEO" }) {
                                            Text("Ganti")
                                        }
                                    }
                                    RangeSlider(
                                        value = trimVideoRange,
                                        onValueChange = {
                                            if (it.endInclusive - it.start >= 0.02f) trimVideoRange = it
                                        },
                                        valueRange = 0f..1f
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Mulai: ${FormatUtils.formatDuration(startMs)}", style = MaterialTheme.typography.labelMedium)
                                        Text("Posisi: ${FormatUtils.formatDuration(trimVideoPosMs)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("Selesai: ${FormatUtils.formatDuration(endMs)}", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                val s = (startMs - 1000L).coerceAtLeast(0L).toFloat() / totalMs
                                                trimVideoRange = s..trimVideoRange.endInclusive
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("-1s Awal") }
                                        OutlinedButton(
                                            onClick = {
                                                val e = (endMs + 1000L).coerceAtMost(totalMs).toFloat() / totalMs
                                                trimVideoRange = trimVideoRange.start..e
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("+1s Akhir") }
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            EditorExportControls(
                                outputName = trimVideoName,
                                onOutputNameChange = { trimVideoName = it },
                                fileExt = "mp4",
                                isProcessing = isProcessing,
                                progress = progress,
                                actionLabel = "Potong & Simpan Video (MP4)",
                                enabled = endMs > startMs + 500L,
                                testTag = "editor_trim_video_save",
                                onAction = {
                                    trimVideoPreviewPlaying = false
                                    isProcessing = true
                                    progress = 0f
                                    scope.launch {
                                        val res = MediaEditorEngine.trimVideo(context, src.uri, startMs, endMs, trimVideoName) { progress = it }
                                        isProcessing = false
                                        res.onSuccess { (uri, name) ->
                                            lastResult = Triple(uri, name, true)
                                            onMediaSaved(uri, name, true)
                                        }.onFailure { err ->
                                            onShowMessage(err.localizedMessage ?: "Gagal memotong video.")
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                "MERGE_VIDEO" -> {
                    item {
                        val totalDur = mergeVideoClips.sumOf { it.durationMs }
                        Surface(
                            modifier = Modifier.fillMaxWidth().border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp)),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Urutan Klip Video (${mergeVideoClips.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text("Total durasi: ${FormatUtils.formatDuration(totalDur)} • Resolusi & format sama", style = MaterialTheme.typography.bodySmall, color = ext.goldAccent)
                                    }
                                    Button(
                                        onClick = { showPickerFor = "MERGE_VIDEO" },
                                        colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent, contentColor = ext.onAccent)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Tambah")
                                    }
                                }
                            }
                        }
                    }
                    itemsIndexed(mergeVideoClips, key = { idx, it -> "${idx}_${it.uri}" }) { idx, clip ->
                        EditorMergeClipRow(
                            index = idx,
                            item = clip,
                            isVideo = true,
                            canMoveUp = idx > 0,
                            canMoveDown = idx < mergeVideoClips.lastIndex,
                            onMoveUp = {
                                val m = mergeVideoClips.toMutableList()
                                val tmp = m[idx - 1]; m[idx - 1] = m[idx]; m[idx] = tmp
                                mergeVideoClips = m
                            },
                            onMoveDown = {
                                val m = mergeVideoClips.toMutableList()
                                val tmp = m[idx + 1]; m[idx + 1] = m[idx]; m[idx] = tmp
                                mergeVideoClips = m
                            },
                            onRemove = {
                                mergeVideoClips = mergeVideoClips.toMutableList().also { it.removeAt(idx) }
                            }
                        )
                    }
                    item {
                        EditorExportControls(
                            outputName = mergeVideoName,
                            onOutputNameChange = { mergeVideoName = it },
                            fileExt = "mp4",
                            isProcessing = isProcessing,
                            progress = progress,
                            actionLabel = "Gabungkan & Simpan Video (MP4)",
                            enabled = mergeVideoClips.size >= 2,
                            testTag = "editor_merge_video_save",
                            onAction = {
                                isProcessing = true
                                progress = 0f
                                scope.launch {
                                    val res = MediaEditorEngine.mergeVideos(context, mergeVideoClips, mergeVideoName) { progress = it }
                                    isProcessing = false
                                    res.onSuccess { (uri, name) ->
                                        lastResult = Triple(uri, name, true)
                                        onMediaSaved(uri, name, true)
                                    }.onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "Gagal menggabungkan video.")
                                    }
                                }
                            }
                        )
                    }
                }

                "TRIM_AUDIO" -> {
                    item {
                        val src = trimAudioSource
                        if (src == null) {
                            OutlinedButton(onClick = { showPickerFor = "TRIM_AUDIO" }, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                                Icon(Icons.Default.MusicNote, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Pilih Audio / Video untuk Dipotong")
                            }
                        } else {
                            val totalMs = src.durationMs.coerceAtLeast(1000L)
                            val startMs = (trimAudioRange.start * totalMs).toLong()
                            val endMs = (trimAudioRange.endInclusive * totalMs).toLong().coerceAtLeast(startMs + 500L)
                            Surface(
                                modifier = Modifier.fillMaxWidth().border(1.dp, ext.goldAccent.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(src.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("Potongan: ${FormatUtils.formatDuration(endMs - startMs)} • WAV 44.1kHz Stereo", style = MaterialTheme.typography.bodySmall, color = ext.goldAccent)
                                        }
                                        OutlinedButton(onClick = { trimAudioPlaying = false; showPickerFor = "TRIM_AUDIO" }) {
                                            Text("Ganti")
                                        }
                                    }

                                    // Waveform Trim Visualizer
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(78.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF07233B))
                                            .padding(8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (decodingAudio) {
                                            CircularProgressIndicator(color = ChampagneGold, modifier = Modifier.size(24.dp))
                                        } else {
                                            val wf = decodedTrimAudio?.waveform
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                val bins = wf?.size ?: 64
                                                val step = size.width / bins
                                                val barW = (step * 0.62f).coerceAtLeast(2f)
                                                val mid = size.height / 2f
                                                for (i in 0 until bins) {
                                                    val ratio = i.toFloat() / bins
                                                    val inside = ratio in trimAudioRange
                                                    val amp = (wf?.getOrNull(i) ?: 0.35f) * size.height * 0.85f
                                                    drawRoundRect(
                                                        color = if (inside) ChampagneGold else Color(0xFF29B6F6).copy(alpha = 0.25f),
                                                        topLeft = Offset(i * step, mid - amp / 2f),
                                                        size = Size(barW, amp.coerceAtLeast(4f)),
                                                        cornerRadius = CornerRadius(2f, 2f)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    RangeSlider(
                                        value = trimAudioRange,
                                        onValueChange = {
                                            if (it.endInclusive - it.start >= 0.02f) trimAudioRange = it
                                        },
                                        valueRange = 0f..1f
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Mulai: ${FormatUtils.formatDuration(startMs)}", style = MaterialTheme.typography.labelMedium)
                                        Text("Selesai: ${FormatUtils.formatDuration(endMs)}", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(
                                            onClick = { trimAudioPlaying = !trimAudioPlaying },
                                            modifier = Modifier.fillMaxWidth().height(48.dp)
                                        ) {
                                            Icon(if (trimAudioPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (trimAudioPlaying) "Stop Preview" else "Preview Potongan")
                                        }
                                    }
                                    Text("Fade-In: ${String.format("%.1f", trimAudioFadeIn)} dtk", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = trimAudioFadeIn,
                                        onValueChange = { trimAudioFadeIn = it },
                                        valueRange = 0f..5f,
                                        colors = SliderDefaults.colors(thumbColor = ext.goldAccent, activeTrackColor = ext.goldAccent)
                                    )
                                    Text("Fade-Out: ${String.format("%.1f", trimAudioFadeOut)} dtk", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = trimAudioFadeOut,
                                        onValueChange = { trimAudioFadeOut = it },
                                        valueRange = 0f..5f,
                                        colors = SliderDefaults.colors(thumbColor = ext.goldAccent, activeTrackColor = ext.goldAccent)
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            EditorExportControls(
                                outputName = trimAudioName,
                                onOutputNameChange = { trimAudioName = it },
                                fileExt = "wav",
                                isProcessing = isProcessing,
                                progress = progress,
                                actionLabel = "Potong & Simpan Audio (WAV)",
                                enabled = endMs > startMs + 500L,
                                testTag = "editor_trim_audio_save",
                                onAction = {
                                    trimAudioPlaying = false
                                    isProcessing = true
                                    progress = 0f
                                    scope.launch {
                                        val res = MediaEditorEngine.trimAudio(
                                            context = context,
                                            source = src,
                                            startRatio = trimAudioRange.start,
                                            endRatio = trimAudioRange.endInclusive,
                                            fadeInSec = trimAudioFadeIn,
                                            fadeOutSec = trimAudioFadeOut,
                                            outputNameRaw = trimAudioName
                                        ) { progress = it }
                                        isProcessing = false
                                        res.onSuccess { (uri, name) ->
                                            lastResult = Triple(uri, name, false)
                                            onMediaSaved(uri, name, false)
                                        }.onFailure { err ->
                                            onShowMessage(err.localizedMessage ?: "Gagal memotong audio.")
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                "MERGE_AUDIO" -> {
                    item {
                        val totalDur = mergeAudioClips.sumOf { it.durationMs }
                        Surface(
                            modifier = Modifier.fillMaxWidth().border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp)),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Urutan Track Audio (${mergeAudioClips.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text("Estimasi: ${FormatUtils.formatDuration(totalDur)} • WAV 44.1kHz Stereo", style = MaterialTheme.typography.bodySmall, color = ext.goldAccent)
                                    }
                                    Button(
                                        onClick = { showPickerFor = "MERGE_AUDIO" },
                                        colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent, contentColor = ext.onAccent)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Tambah")
                                    }
                                }
                                Text("Crossfade Transisi: ${String.format("%.1f", mergeAudioCrossfade)} dtk", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = mergeAudioCrossfade,
                                    onValueChange = { mergeAudioCrossfade = it },
                                    valueRange = 0f..5f,
                                    colors = SliderDefaults.colors(thumbColor = ext.goldAccent, activeTrackColor = ext.goldAccent)
                                )
                            }
                        }
                    }
                    itemsIndexed(mergeAudioClips, key = { idx, it -> "${idx}_${it.uri}" }) { idx, clip ->
                        EditorMergeClipRow(
                            index = idx,
                            item = clip,
                            isVideo = false,
                            canMoveUp = idx > 0,
                            canMoveDown = idx < mergeAudioClips.lastIndex,
                            onMoveUp = {
                                val m = mergeAudioClips.toMutableList()
                                val tmp = m[idx - 1]; m[idx - 1] = m[idx]; m[idx] = tmp
                                mergeAudioClips = m
                            },
                            onMoveDown = {
                                val m = mergeAudioClips.toMutableList()
                                val tmp = m[idx + 1]; m[idx + 1] = m[idx]; m[idx] = tmp
                                mergeAudioClips = m
                            },
                            onRemove = {
                                mergeAudioClips = mergeAudioClips.toMutableList().also { it.removeAt(idx) }
                            }
                        )
                    }
                    item {
                        EditorExportControls(
                            outputName = mergeAudioName,
                            onOutputNameChange = { mergeAudioName = it },
                            fileExt = "wav",
                            isProcessing = isProcessing,
                            progress = progress,
                            actionLabel = "Gabungkan & Simpan Audio (WAV)",
                            enabled = mergeAudioClips.size >= 2,
                            testTag = "editor_merge_audio_save",
                            onAction = {
                                isProcessing = true
                                progress = 0f
                                scope.launch {
                                    val res = MediaEditorEngine.mergeAudios(context, mergeAudioClips, mergeAudioCrossfade, mergeAudioName) { progress = it }
                                    isProcessing = false
                                    res.onSuccess { (uri, name) ->
                                        lastResult = Triple(uri, name, false)
                                        onMediaSaved(uri, name, false)
                                    }.onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "Gagal menggabungkan audio.")
                                    }
                                }
                            }
                        )
                    }
                }
            }

            lastResult?.let { (uri, name, isVid) ->
                item {
                    EditorResultCard(
                        fileName = name,
                        folderLabel = if (isVid) "Movies/LEMBATA_EDIT" else "Music/LEMBATA_EDIT",
                        onPlay = { onPlayResult(uri, name, isVid) }
                    )
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }

    showPickerFor?.let { target ->
        EditorMediaPickerDialog(
            title = when (target) {
                "TRIM_VIDEO" -> "Pilih Video untuk Dipotong"
                "MERGE_VIDEO" -> "Tambah Video ke Gabungan"
                "TRIM_AUDIO" -> "Pilih Audio/Video untuk Dipotong"
                else -> "Tambah Audio/Video ke Gabungan"
            },
            videos = videos,
            audios = audios,
            allowVideo = true,
            allowAudio = target == "TRIM_AUDIO" || target == "MERGE_AUDIO",
            onPick = { picked ->
                when (target) {
                    "TRIM_VIDEO" -> { trimVideoSource = picked; trimVideoRange = 0f..1f }
                    "MERGE_VIDEO" -> mergeVideoClips = mergeVideoClips + picked
                    "TRIM_AUDIO" -> { trimAudioSource = picked; trimAudioRange = 0f..1f }
                    "MERGE_AUDIO" -> mergeAudioClips = mergeAudioClips + picked
                }
            },
            onDismiss = { showPickerFor = null }
        )
    }
}
