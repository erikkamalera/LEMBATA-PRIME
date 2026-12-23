package com.example.ui.screens.videoeditor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.sin

internal object CapCutPalette {
    val Bg = Color(0xFF0A0A0C)
    val CanvasBg = Color(0xFF000000)
    val Surface = Color(0xFF13141A)
    val TrackBg = Color(0xFF1C1E26)
    val Hairline = Color(0xFF232632)
    val Accent = Color(0xFF00F2EA)
    val AccentInk = Color(0xFF041414)
    val TextTrack = Color(0xFFF59E0B)
    val AudioTrack = Color(0xFF00BFA5)
    val Muted = Color(0xFF9EA3B0)
}

@Composable
internal fun CapCutTopBar(
    projectName: String,
    resolutionLabel: String,
    ratioLabel: String,
    onBack: () -> Unit,
    onExportClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CapCutPalette.Bg)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("ve_studio_back")
        ) {
            Icon(Icons.Default.Close, contentDescription = "Tutup editor", tint = Color.White)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = projectName,
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$resolutionLabel • $ratioLabel",
                color = CapCutPalette.Muted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            color = CapCutPalette.TrackBg,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(end = 4.dp)
        ) {
            Text(
                text = resolutionLabel.substringBefore(" "),
                color = Color.White,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
            )
        }
        Surface(
            onClick = onExportClick,
            color = CapCutPalette.Accent,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .padding(end = 4.dp)
                .testTag("ve_top_export_btn")
        ) {
            Text(
                text = "Ekspor",
                color = CapCutPalette.AccentInk,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
internal fun CapCutTransportRow(
    totalDurationMs: Long,
    canUndo: Boolean,
    canRedo: Boolean,
    onPlayPreview: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFullscreen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CapCutPalette.Bg)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "00:00 / ${formatTimelineSec(totalDurationMs)}",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onPlayPreview,
            modifier = Modifier.testTag("ve_transport_play_btn")
        ) {
            Icon(
                Icons.Default.PlayArrow,
                contentDescription = "Putar pratinjau penuh",
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onUndo, enabled = canUndo) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.28f),
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onRedo, enabled = canRedo) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (canRedo) Color.White else Color.White.copy(alpha = 0.28f),
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onFullscreen) {
                Icon(
                    Icons.Default.Fullscreen,
                    contentDescription = "Pratinjau layar penuh",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
internal fun CapCutMultiTrackTimeline(
    state: VideoEditorStudioState,
    previewThumb: Bitmap?,
    onSelectClip: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onAddClip: () -> Unit,
    onJumpToAudio: () -> Unit,
    onJumpToText: () -> Unit
) {
    val activeClip = state.activeClip
    val isMuted = (activeClip?.volume ?: 1f) <= 0.05f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0E0F14))
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Fixed left rail (Mute + Cover badge)
            Column(
                modifier = Modifier.width(48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("ve_timeline_mute_btn")
                ) {
                    Icon(
                        if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = if (isMuted) "Aktifkan suara klip" else "Bisukan suara klip",
                        tint = if (isMuted) CapCutPalette.Accent else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Surface(
                    color = CapCutPalette.TrackBg,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "Sampul",
                        color = CapCutPalette.Muted,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }

            // Scrollable multi-track lanes
            Column(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .padding(end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Main Video/Photo Filmstrip Track
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (state.clips.isEmpty()) {
                        Surface(
                            onClick = onAddClip,
                            color = CapCutPalette.TrackBg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(46.dp)
                                .width(150.dp)
                                .border(1.dp, CapCutPalette.Hairline, RoundedCornerShape(8.dp))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Movie, contentDescription = null, tint = CapCutPalette.Muted, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ketuk + untuk media", color = CapCutPalette.Muted, fontSize = 10.5.sp)
                            }
                        }
                    } else {
                        state.clips.forEachIndexed { idx, clip ->
                            val selected = idx == state.selectedClipIdx
                            val clipWidthDp = ((clip.activeDurationMs / 1000f) * 26f).coerceIn(78f, 168f).dp
                            Box(
                                modifier = Modifier
                                    .width(clipWidthDp)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(CapCutPalette.TrackBg)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) Color.White else CapCutPalette.Hairline,
                                        shape = RoundedCornerShape(7.dp)
                                    )
                                    .clickable { onSelectClip(idx) }
                                    .testTag("ve_timeline_clip_$idx")
                            ) {
                                if (selected && previewThumb != null && !previewThumb.isRecycled) {
                                    Image(
                                        bitmap = previewThumb.asImageBitmap(),
                                        contentDescription = clip.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                                }
                                Text(
                                    text = clip.name,
                                    color = Color.White,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(horizontal = 5.dp, vertical = 3.dp)
                                )
                                Surface(
                                    color = Color.Black.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(4.dp)
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.1fd", clip.activeDurationMs / 1000f),
                                        color = Color.White,
                                        fontSize = 8.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Trailing white '+' add clip button (signature CapCut affordance)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .clickable(onClick = onAddClip)
                            .testTag("ve_timeline_add_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Tambah klip", tint = Color.Black, modifier = Modifier.size(20.dp))
                    }
                }

                // Text / Subtitle Track (amber capsule)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (state.texts.isEmpty()) {
                        Surface(
                            onClick = onJumpToText,
                            color = CapCutPalette.TrackBg.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(5.dp),
                            modifier = Modifier.height(22.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Default.Title, contentDescription = null, tint = CapCutPalette.TextTrack, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("+ Tambah teks / subtitle", color = CapCutPalette.Muted, fontSize = 9.5.sp)
                            }
                        }
                    } else {
                        state.texts.take(5).forEach { txt ->
                            Surface(
                                onClick = onJumpToText,
                                color = CapCutPalette.TextTrack.copy(alpha = 0.88f),
                                shape = RoundedCornerShape(5.dp),
                                modifier = Modifier
                                    .height(22.dp)
                                    .widthIn(min = 72.dp, max = 160.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp)
                                ) {
                                    Text(
                                        text = "T ${txt.text}",
                                        color = Color(0xFF1A1002),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Audio Track (teal capsule with miniature waveform)
                Surface(
                    onClick = onJumpToAudio,
                    color = if (state.audioTitle.isNotBlank()) CapCutPalette.AudioTrack.copy(alpha = 0.25f) else CapCutPalette.TrackBg.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier
                        .height(24.dp)
                        .widthIn(min = 168.dp, max = 280.dp)
                        .border(
                            1.dp,
                            if (state.audioTitle.isNotBlank()) CapCutPalette.AudioTrack.copy(alpha = 0.65f) else Color.Transparent,
                            RoundedCornerShape(5.dp)
                        )
                ) {
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (state.audioTitle.isNotBlank()) {
                            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
                                val bars = 38
                                val step = size.width / bars
                                val mid = size.height / 2f
                                for (i in 0 until bars) {
                                    val h = (0.25f + 0.65f * kotlin.math.abs(sin(i * 0.72).toFloat())) * size.height * 0.42f
                                    drawLine(
                                        color = CapCutPalette.AudioTrack.copy(alpha = 0.48f),
                                        start = Offset(i * step + 2f, mid - h),
                                        end = Offset(i * step + 2f, mid + h),
                                        strokeWidth = 2f,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = CapCutPalette.AudioTrack, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = state.audioTitle.ifBlank { "+ Tambah audio" },
                                color = if (state.audioTitle.isNotBlank()) Color.White else CapCutPalette.Muted,
                                fontSize = 9.5.sp,
                                fontWeight = if (state.audioTitle.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Fixed vertical white playhead spanning all tracks (signature CapCut focal marker)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 4.dp)
                .height(104.dp)
                .width(2.dp)
                .background(Color.White)
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(6.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
internal fun CapCutBottomToolbar(
    activeSection: VideoStudioSection,
    onSelectSection: (VideoStudioSection) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CapCutPalette.Bg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = CapCutPalette.Hairline, thickness = 0.8.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VideoStudioSection.entries.forEach { sec ->
                val selected = activeSection == sec
                val icon = sectionIcon(sec)
                val label = sectionBottomLabel(sec)
                Column(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .widthIn(min = 58.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                        .clickable { onSelectSection(sec) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("ve_tab_${sec.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = sec.fullTitle,
                        tint = if (selected) CapCutPalette.Accent else Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(21.dp)
                    )
                    Text(
                        text = label,
                        color = if (selected) CapCutPalette.Accent else Color.White.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun sectionIcon(sec: VideoStudioSection): ImageVector = when (sec) {
    VideoStudioSection.TIMELINE -> Icons.Default.ContentCut
    VideoStudioSection.AI_VIDEO -> Icons.Default.AutoAwesome
    VideoStudioSection.AUDIO -> Icons.Default.MusicNote
    VideoStudioSection.TEXT_LYRICS -> Icons.Default.Title
    VideoStudioSection.EFFECTS -> Icons.Default.AutoFixHigh
    VideoStudioSection.ANIMATION -> Icons.Default.Speed
    VideoStudioSection.PHOTO -> Icons.Default.PhotoLibrary
    VideoStudioSection.TEMPLATES -> Icons.Default.GridView
    VideoStudioSection.EXPORT -> Icons.Default.FileUpload
}

private fun sectionBottomLabel(sec: VideoStudioSection): String = when (sec) {
    VideoStudioSection.TIMELINE -> "Edit"
    VideoStudioSection.AI_VIDEO -> "AI Video"
    VideoStudioSection.AUDIO -> "Audio"
    VideoStudioSection.TEXT_LYRICS -> "Teks"
    VideoStudioSection.EFFECTS -> "Efek"
    VideoStudioSection.ANIMATION -> "Animasi"
    VideoStudioSection.PHOTO -> "Foto"
    VideoStudioSection.TEMPLATES -> "Template"
    VideoStudioSection.EXPORT -> "Ekspor"
}

private fun formatTimelineSec(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d", sec / 60L, sec % 60L)
}
