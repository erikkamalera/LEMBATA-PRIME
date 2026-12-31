package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CopyAll
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.EditorClip
import com.example.media.StudioPresets
import com.example.media.StudioProjectState
import com.example.media.formatStudioTimecode
import com.example.ui.components.VideoThumbnailImage
import kotlin.math.abs
import kotlin.math.sin

import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.filled.AudioFile

private val TimelineBg = Color(0xFF060B32)
private val TimelineLaneBg = Color(0xFF0D1750)
private val TimelineAccent = Color(0xFF22E6FF)
private val TimelineGold = Color(0xFFFFC857)
private val TimelineTextColor = Color(0xFFFF6EDB)
private val TimelineStickerColor = Color(0xFF28E09B)

@Composable
internal fun StudioEditorTimeline(
    project: StudioProjectState,
    globalPositionMs: Long,
    audioWaveform: FloatArray? = null,
    onSeekGlobal: (Long) -> Unit,
    onSelectClip: (Int) -> Unit,
    onAddClip: () -> Unit,
    onSplitClip: () -> Unit,
    onDuplicateClip: () -> Unit,
    onDeleteClip: () -> Unit,
    onMoveClipLeft: () -> Unit,
    onMoveClipRight: () -> Unit,
    onOpenTransition: (Int) -> Unit,
    onOpenAudioTab: () -> Unit,
    onOpenTextTab: () -> Unit,
    onOpenStickerTab: () -> Unit,
    onOpenEffectTab: () -> Unit,
    onOpenOverlayTab: () -> Unit = {},
    onExtractAudio: () -> Unit = {},
    onSelectTextTrack: (String) -> Unit = {},
    onSelectStickerTrack: (String) -> Unit = {},
    onSelectPipTrack: (String) -> Unit = {},
    beatSnapEnabled: Boolean = false,
    onToggleBeatSnap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeClip = project.selectedClip
    val scrollState = rememberScrollState()
    val totalMs = project.totalDurationMs.coerceAtLeast(1000L)
    var zoomFactor by remember { mutableFloatStateOf(1f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(TimelineBg)
    ) {
        // Quick Clip Actions Bar + Zoom Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimelineActionChip(
                icon = Icons.Default.ContentCut,
                label = "Potong",
                enabled = activeClip != null && activeClip.trimmedDurationMs > 1200L,
                onClick = onSplitClip,
                tag = "timeline_split"
            )
            TimelineActionChip(
                icon = Icons.Default.CopyAll,
                label = "Salin",
                enabled = activeClip != null,
                onClick = onDuplicateClip,
                tag = "timeline_duplicate"
            )
            TimelineActionChip(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                label = "Kiri",
                enabled = project.selectedClipIndex > 0,
                onClick = onMoveClipLeft,
                tag = "timeline_move_left"
            )
            TimelineActionChip(
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                label = "Kanan",
                enabled = project.selectedClipIndex < project.clips.lastIndex,
                onClick = onMoveClipRight,
                tag = "timeline_move_right"
            )
            TimelineActionChip(
                icon = Icons.Default.Delete,
                label = "Hapus",
                enabled = activeClip != null,
                tint = Color(0xFFFF595E),
                onClick = onDeleteClip,
                tag = "timeline_delete"
            )
            TimelineActionChip(
                icon = Icons.Default.Add,
                label = "Tambah Klip",
                enabled = true,
                tint = TimelineAccent,
                onClick = onAddClip,
                tag = "timeline_add_clip_chip"
            )
            TimelineActionChip(
                icon = Icons.Default.AudioFile,
                label = "Ambil Audio",
                enabled = activeClip != null && !activeClip.isFreezeFrame,
                tint = Color(0xFFD83AFF),
                onClick = onExtractAudio,
                tag = "timeline_extract_audio"
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .width(1.dp)
                    .height(20.dp)
                    .background(Color.White.copy(alpha = 0.2f))
            )
            TimelineActionChip(
                icon = Icons.Default.ZoomOut,
                label = "−",
                enabled = zoomFactor > 0.65f,
                onClick = { zoomFactor = (zoomFactor - 0.2f).coerceAtLeast(0.6f) },
                tag = "timeline_zoom_out"
            )
            TimelineActionChip(
                icon = Icons.Default.ZoomIn,
                label = "+",
                enabled = zoomFactor < 2.2f,
                onClick = { zoomFactor = (zoomFactor + 0.2f).coerceAtMost(2.2f) },
                tag = "timeline_zoom_in"
            )
            TimelineActionChip(
                icon = Icons.Default.FastRewind,
                label = "◀ 0.1d",
                enabled = activeClip != null,
                onClick = { onSeekGlobal((globalPositionMs - 100L).coerceAtLeast(0L)) },
                tag = "timeline_nudge_back"
            )
            TimelineActionChip(
                icon = Icons.Default.FastForward,
                label = "0.1d ▶",
                enabled = activeClip != null,
                onClick = { onSeekGlobal((globalPositionMs + 100L).coerceAtMost(totalMs)) },
                tag = "timeline_nudge_fwd"
            )
            if ((project.audioTrack?.beatBpm ?: 0) in 60..200) {
                TimelineActionChip(
                    icon = Icons.Default.MusicNote,
                    label = if (beatSnapEnabled) "Pas Beat ✓" else "Pas Beat",
                    enabled = true,
                    tint = if (beatSnapEnabled) TimelineGold else TimelineAccent,
                    onClick = onToggleBeatSnap,
                    tag = "timeline_beat_snap"
                )
            }
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = Color(0xFF0F1C5E),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(34.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .clickable { zoomFactor = 1f }
                    .testTag("timeline_zoom_reset")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "${String.format(java.util.Locale.US, "%.1f", zoomFactor)}× • ${project.clips.size} klip • ${formatStudioTimecode(totalMs)}",
                        color = TimelineGold,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Interactive Global Scrubbing Bar (Frame-Accurate Multi-Clip Seek + optional Beat Snap)
        if (project.clips.isNotEmpty()) {
            Slider(
                value = globalPositionMs.toFloat().coerceIn(0f, totalMs.toFloat()),
                onValueChange = { raw ->
                    val bpm = project.audioTrack?.beatBpm ?: 0
                    val target = if (beatSnapEnabled && bpm in 60..200) {
                        val stepMs = 60_000f / bpm
                        val snapped = (kotlin.math.round(raw / stepMs) * stepMs).toLong()
                        if (abs(snapped - raw.toLong()) <= (stepMs * 0.28f).toLong()) snapped else raw.toLong()
                    } else raw.toLong()
                    onSeekGlobal(target.coerceIn(0L, totalMs))
                },
                valueRange = 0f..totalMs.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = TimelineGold,
                    activeTrackColor = TimelineAccent,
                    inactiveTrackColor = Color(0xFF182A7E)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .padding(horizontal = 12.dp)
                    .testTag("timeline_scrub_slider")
            )
        }

        // Scrollable Multi-Track Timeline (supports 2-finger pinch-to-zoom)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.size >= 2) {
                                val zoom = event.calculateZoom()
                                if (kotlin.math.abs(zoom - 1f) > 0.01f) {
                                    zoomFactor = (zoomFactor * zoom).coerceIn(0.55f, 3.0f)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .horizontalScroll(scrollState)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            val clipCountWidth = (project.clips.sumOf { (clipCardWidthDp(it, zoomFactor)).toDouble() }.toFloat() + 140f).coerceAtLeast(360f)
            val playheadFraction = (globalPositionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
            Box(modifier = Modifier.width(clipCountWidth.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                // 1. Timecode ruler
                Row(
                    modifier = Modifier
                        .width(clipCountWidth.dp)
                        .height(15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val stepCount = (clipCountWidth / 72f).toInt().coerceAtLeast(4)
                    val msPerStep = totalMs / stepCount
                    for (i in 0..stepCount) {
                        Column(modifier = Modifier.width(72.dp)) {
                            Text(
                                text = formatStudioTimecode(msPerStep * i).dropLast(2),
                                color = Color(0xFF64748B),
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                // 2. Video Clip Track
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    project.clips.forEachIndexed { idx, clip ->
                        val isSelected = idx == project.selectedClipIndex
                        VideoClipTrackCard(
                            clip = clip,
                            zoomFactor = zoomFactor,
                            isSelected = isSelected,
                            onClick = { onSelectClip(idx) }
                        )
                        if (idx < project.clips.lastIndex) {
                            val hasTransition = clip.transitionToNextId != "none"
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (hasTransition) TimelineGold else Color(0xFF0F1C5E))
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                                    .clickable { onOpenTransition(idx) }
                                    .testTag("timeline_transition_$idx"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.SwapHoriz,
                                    contentDescription = "Atur transisi",
                                    tint = if (hasTransition) Color.Black else Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(52.dp)
                            .height(54.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(TimelineLaneBg)
                            .border(1.dp, TimelineAccent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .clickable { onAddClip() }
                            .testTag("timeline_add_clip_box"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Tambah klip", tint = TimelineAccent, modifier = Modifier.size(24.dp))
                    }
                }

                // 3. Audio Track (waveform strip + fade + beat markers)
                val audio = project.audioTrack
                val audioWidth = (clipCountWidth - 30f).coerceAtLeast(280f)
                Box(
                    modifier = Modifier
                        .width(audioWidth.dp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (audio != null) Color(0xFF0A2E45) else TimelineLaneBg)
                        .border(
                            1.dp,
                            if (audio != null) TimelineAccent.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.08f),
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { onOpenAudioTab() }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (audio != null) {
                        WaveformMiniBars(
                            modifier = Modifier.fillMaxSize().padding(vertical = 4.dp),
                            color = TimelineAccent.copy(alpha = 0.56f),
                            realPeaks = audioWaveform,
                            beatBpm = audio.beatBpm,
                            totalDurationMs = totalMs,
                            fadeInSec = audio.fadeInSec,
                            fadeOutSec = audio.fadeOutSec
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = TimelineAccent, modifier = Modifier.size(14.dp))
                            Text(
                                buildString {
                                    append(audio.name)
                                    append(" • ${(audio.volume * 100).toInt()}%")
                                    if (audio.beatBpm > 0) append(" • ${audio.beatBpm} BPM")
                                    if (audio.voiceIsolation) append(" • ISO")
                                },
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(13.dp))
                            Text("+ Tambah Musik / Voiceover / Beat Marker", color = Color(0xFF94A3B8), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // 4. Real Timed Multi-Layer Bars (Text, Sticker, PiP)
                val barSpanDp = (clipCountWidth - 30f).coerceAtLeast(280f)
                if (project.textOverlays.isNotEmpty()) {
                    TimedOverlayLane(
                        totalMs = totalMs,
                        spanWidthDp = barSpanDp,
                        items = project.textOverlays.map {
                            TimedBarSpec(it.id, "T: ${it.text.take(18)}", it.startMs, it.endMs, it.id == project.selectedTextId)
                        },
                        barColor = TimelineTextColor,
                        onClickItem = { id, startMs ->
                            onSelectTextTrack(id)
                            onSeekGlobal(startMs)
                            onOpenTextTab()
                        }
                    )
                }
                if (project.stickerOverlays.isNotEmpty()) {
                    TimedOverlayLane(
                        totalMs = totalMs,
                        spanWidthDp = barSpanDp,
                        items = project.stickerOverlays.map {
                            TimedBarSpec(it.id, it.content, it.startMs, it.endMs, it.id == project.selectedStickerId)
                        },
                        barColor = TimelineStickerColor,
                        onClickItem = { id, startMs ->
                            onSelectStickerTrack(id)
                            onSeekGlobal(startMs)
                            onOpenStickerTab()
                        }
                    )
                }
                if (project.pipOverlays.isNotEmpty()) {
                    TimedOverlayLane(
                        totalMs = totalMs,
                        spanWidthDp = barSpanDp,
                        items = project.pipOverlays.map {
                            TimedBarSpec(it.id, "PiP: ${it.name.take(14)}", it.startMs, it.endMs, it.id == project.selectedPipId)
                        },
                        barColor = TimelineAccent,
                        onClickItem = { id, startMs ->
                            onSelectPipTrack(id)
                            onSeekGlobal(startMs)
                            onOpenOverlayTab()
                        }
                    )
                }

                // 5. Overlay Tracks Quick Row
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OverlayTrackPill(
                        icon = Icons.Default.TextFields,
                        label = if (project.textOverlays.isEmpty()) "+ Teks" else "${project.textOverlays.size} Teks",
                        active = project.textOverlays.isNotEmpty(),
                        color = TimelineTextColor,
                        onClick = onOpenTextTab
                    )
                    OverlayTrackPill(
                        icon = Icons.Default.EmojiEmotions,
                        label = if (project.stickerOverlays.isEmpty()) "+ Stiker" else "${project.stickerOverlays.size} Stiker",
                        active = project.stickerOverlays.isNotEmpty(),
                        color = TimelineStickerColor,
                        onClick = onOpenStickerTab
                    )
                    val activeFx = StudioPresets.effectById(project.effectId)
                    OverlayTrackPill(
                        icon = Icons.Default.AutoAwesome,
                        label = if (project.effectId == "none") "+ Efek FX" else activeFx.name,
                        active = project.effectId != "none",
                        color = TimelineGold,
                        onClick = onOpenEffectTab
                    )
                    OverlayTrackPill(
                        icon = Icons.Default.Layers,
                        label = if (project.pipOverlays.isEmpty()) "+ PiP" else "${project.pipOverlays.size} PiP",
                        active = project.pipOverlays.isNotEmpty(),
                        color = TimelineAccent,
                        onClick = onOpenOverlayTab
                    )
                }
            }
            if (project.clips.isNotEmpty()) {
                val trackSpanWidth = (clipCountWidth - 52f).coerceAtLeast(180f)
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    val x = (playheadFraction * (trackSpanWidth / clipCountWidth) * size.width)
                        .coerceIn(2f, size.width - 2f)
                    drawLine(
                        color = TimelineGold,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = TimelineGold,
                        radius = 4.dp.toPx(),
                        center = Offset(x, 4.dp.toPx())
                    )
                }
            }
            }
        }
    }
}

private fun clipCardWidthDp(clip: EditorClip, zoomFactor: Float = 1f): Int {
    val secs = (clip.trimmedDurationMs / 1000f).coerceIn(1f, 30f)
    return ((72f + secs * 6f) * zoomFactor).toInt().coerceIn(72, 280)
}

@Composable
private fun VideoClipTrackCard(
    clip: EditorClip,
    zoomFactor: Float,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val w = clipCardWidthDp(clip, zoomFactor).dp
    Box(
        modifier = Modifier
            .width(w)
            .height(54.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0D1750))
            .border(
                width = if (isSelected) 2.2.dp else 1.dp,
                color = if (isSelected) TimelineGold else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
    ) {
        VideoThumbnailImage(
            videoUri = clip.uri,
            contentDescription = clip.name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (isSelected) 0.18f else 0.36f))
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Surface(color = Color.Black.copy(alpha = 0.7f), shape = RoundedCornerShape(4.dp)) {
                Text(
                    formatStudioTimecode(clip.trimmedDurationMs),
                    color = Color.White,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
            if (clip.speed != 1f) {
                Surface(color = TimelineAccent.copy(alpha = 0.9f), shape = RoundedCornerShape(4.dp)) {
                    Text(
                        "${String.format(java.util.Locale.US, "%.1f", clip.speed)}x",
                        color = Color.Black,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            if (clip.isFreezeFrame) {
                Surface(color = Color(0xFF00F5D4).copy(alpha = 0.92f), shape = RoundedCornerShape(4.dp)) {
                    Text(
                        "FREEZE",
                        color = Color.Black,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                    )
                }
            }
            if (clip.keyframeEnabled) {
                Surface(color = TimelineGold.copy(alpha = 0.95f), shape = RoundedCornerShape(4.dp)) {
                    Text(
                        "◆",
                        color = Color.Black,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                    )
                }
            }
            if (clip.filterIdOverride != null && clip.filterIdOverride != "normal") {
                Surface(color = Color(0xFFD83AFF).copy(alpha = 0.92f), shape = RoundedCornerShape(4.dp)) {
                    Text("FX", color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp))
                }
            }
            if (clip.reversePreview) {
                Surface(color = Color(0xFFFF6EDB).copy(alpha = 0.92f), shape = RoundedCornerShape(4.dp)) {
                    Text("REV", color = Color.Black, fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp))
                }
            }
            if (clip.cropZoom > 1.02f || clip.opacity < 0.99f) {
                Surface(color = TimelineAccent.copy(alpha = 0.85f), shape = RoundedCornerShape(4.dp)) {
                    Text("Z", color = Color.Black, fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp))
                }
            }
        }
        Text(
            text = clip.name,
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 5.dp, vertical = 3.dp)
        )
        if (isSelected) {
            Box(Modifier.align(Alignment.CenterStart).width(5.dp).fillMaxHeight().background(TimelineGold))
            Box(Modifier.align(Alignment.CenterEnd).width(5.dp).fillMaxHeight().background(TimelineGold))
        }
    }
}

@Composable
private fun TimelineActionChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    tint: Color = Color.White,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (enabled) Color(0xFF152678) else Color(0xFF0B1445),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(RoundedCornerShape(99.dp))
            .border(1.dp, if (enabled) tint.copy(alpha = 0.35f) else Color.Transparent, RoundedCornerShape(99.dp))
            .clickable(enabled = enabled) { onClick() }
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (enabled) tint else Color.Gray, modifier = Modifier.size(14.dp))
            Text(label, color = if (enabled) Color.White else Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun OverlayTrackPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (active) color.copy(alpha = 0.2f) else TimelineLaneBg,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, if (active) color.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (active) color else Color(0xFF94A3B8), modifier = Modifier.size(12.dp))
            Text(label, color = if (active) Color.White else Color(0xFF94A3B8), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun WaveformMiniBars(
    modifier: Modifier,
    color: Color,
    realPeaks: FloatArray? = null,
    beatBpm: Int = 0,
    totalDurationMs: Long = 10_000L,
    fadeInSec: Float = 0f,
    fadeOutSec: Float = 0f
) {
    val heights = remember(realPeaks) {
        if (realPeaks != null && realPeaks.isNotEmpty()) {
            realPeaks.toList()
        } else {
            List(64) { i -> 0.22f + 0.78f * abs(sin(i * 0.65f + 0.3f)) }
        }
    }
    Canvas(modifier = modifier) {
        val count = heights.size
        val step = size.width / count
        val midY = size.height / 2f
        val totalSec = (totalDurationMs / 1000f).coerceAtLeast(1f)
        heights.forEachIndexed { idx, h ->
            val tSec = (idx.toFloat() / count) * totalSec
            val inGain = if (fadeInSec > 0.05f) (tSec / fadeInSec).coerceIn(0.18f, 1f) else 1f
            val outGain = if (fadeOutSec > 0.05f) ((totalSec - tSec) / fadeOutSec).coerceIn(0.18f, 1f) else 1f
            val env = minOf(inGain, outGain)
            val x = idx * step + step / 2f
            val halfH = (size.height * h * env) / 2f
            drawLine(
                color = color,
                start = Offset(x, midY - halfH),
                end = Offset(x, midY + halfH),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        // Auto Beat Marker ticks (●)
        if (beatBpm in 60..200) {
            val beatIntervalMs = (60_000f / beatBpm)
            var t = beatIntervalMs
            while (t < totalDurationMs && t < 180_000f) {
                val x = (t / totalDurationMs.toFloat()).coerceIn(0f, 1f) * size.width
                drawCircle(
                    color = Color(0xFFFFC857),
                    radius = 2.6.dp.toPx(),
                    center = Offset(x, size.height - 3.dp.toPx())
                )
                t += beatIntervalMs
            }
        }
    }
}

private data class TimedBarSpec(
    val id: String,
    val label: String,
    val startMs: Long,
    val endMs: Long,
    val selected: Boolean
)

@Composable
private fun TimedOverlayLane(
    totalMs: Long,
    spanWidthDp: Float,
    items: List<TimedBarSpec>,
    barColor: Color,
    onClickItem: (String, Long) -> Unit
) {
    val safeTotal = totalMs.coerceAtLeast(1000L).toFloat()
    Box(
        modifier = Modifier
            .width(spanWidthDp.dp)
            .height(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(TimelineLaneBg.copy(alpha = 0.72f))
    ) {
        items.forEach { item ->
            val startFrac = (item.startMs.coerceIn(0L, totalMs) / safeTotal).coerceIn(0f, 0.94f)
            val endFrac = (item.endMs.coerceIn(item.startMs + 250L, totalMs) / safeTotal).coerceIn(startFrac + 0.06f, 1f)
            val barWidthDp = ((endFrac - startFrac) * spanWidthDp).coerceAtLeast(48f)
            val offsetXDp = (startFrac * spanWidthDp).coerceAtLeast(0f)
            Box(
                modifier = Modifier
                    .offset(x = offsetXDp.dp)
                    .width(barWidthDp.dp)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(barColor.copy(alpha = if (item.selected) 0.85f else 0.42f))
                    .border(
                        width = if (item.selected) 1.5.dp else 0.8.dp,
                        color = if (item.selected) Color.White else barColor.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(5.dp)
                    )
                    .clickable { onClickItem(item.id, item.startMs) }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = item.label,
                    color = Color.White,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}


