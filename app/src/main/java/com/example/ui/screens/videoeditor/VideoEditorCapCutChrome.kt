package com.example.ui.screens.videoeditor

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import com.example.ui.components.premiumPressFx
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sin

internal const val TIMELINE_DP_PER_SEC = 34f
internal val TIMELINE_LEFT_RAIL_DP = 48.dp

internal object CapCutPalette {
    val Bg = Color(0xFF0A0A0C)
    val CanvasBg = Color(0xFF000000)
    val Surface = Color(0xFF13141A)
    val TrackBg = Color(0xFF1C1E26)
    val Hairline = Color(0xFF232632)
    val Accent = Color(0xFF00F2EA)
    val AccentInk = Color(0xFF041414)
    val TextTrack = Color(0xFFF59E0B)
    val OverlayTrack = Color(0xFF8B5CF6)
    val AudioTrack = Color(0xFF00BFA5)
    val Muted = Color(0xFF9EA3B0)
    val Danger = Color(0xFFFF5E73)
}

internal enum class CapCutClipAction(val label: String, val icon: ImageVector) {
    SPLIT("Bagi", Icons.Default.ContentCut),
    SPEED("Kecepatan", Icons.Default.Speed),
    VOLUME("Volume", Icons.Default.VolumeUp),
    EXTRACT_AUDIO("Ekstrak", Icons.Default.GraphicEq),
    OPACITY("Opasitas", Icons.Default.Opacity),
    ANIMATION("Animasi", Icons.Default.Animation),
    DELETE("Hapus", Icons.Default.Delete),
    DUPLICATE("Salin", Icons.Default.ContentCopy),
    REPLACE("Ganti", Icons.Default.SwapHoriz),
    MOVE_LEFT("Kiri", Icons.AutoMirrored.Filled.ArrowBack),
    MOVE_RIGHT("Kanan", Icons.AutoMirrored.Filled.ArrowForward),
    CROP("Ubah", Icons.Default.Crop),
    ROTATE("Putar", Icons.Default.RotateRight),
    FLIP("Balik", Icons.Default.Flip),
    MASK("Bentuk", Icons.Default.FilterBAndW),
    CHROMA("Kroma", Icons.Default.AutoFixHigh),
    FREEZE("Bekukan", Icons.Default.AcUnit),
    REVERSE("Mundur", Icons.Default.SlowMotionVideo),
    STABILIZE("Stabil", Icons.Default.Tune),
    BLEND("Campur", Icons.Default.BlurOn),
    APPLY_ALL("Semua", Icons.Default.DoneAll)
}

@Composable
internal fun CapCutTopBar(
    projectName: String,
    resolutionLabel: String,
    ratioLabel: String,
    onBack: () -> Unit,
    onOpenHome: () -> Unit,
    onResolutionClick: () -> Unit,
    onExportClick: () -> Unit,
    onRenameProjectClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CapCutPalette.Bg)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("ve_studio_back")
        ) {
            Icon(Icons.Default.Close, contentDescription = "Tutup editor", tint = Color.White)
        }
        IconButton(
            onClick = onOpenHome,
            modifier = Modifier.testTag("ve_top_home_btn")
        ) {
            Icon(Icons.Default.Home, contentDescription = "Beranda proyek", tint = Color.White.copy(alpha = 0.88f))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onRenameProjectClick)
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .testTag("ve_top_project_title")
        ) {
            Text(
                text = projectName,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$resolutionLabel • $ratioLabel",
                color = CapCutPalette.Muted,
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        val resInteraction = remember { MutableInteractionSource() }
        Surface(
            onClick = onResolutionClick,
            interactionSource = resInteraction,
            color = CapCutPalette.TrackBg,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .padding(end = 4.dp)
                .clip(RoundedCornerShape(10.dp))
                .premiumPressFx(resInteraction, RoundedCornerShape(10.dp), accentGlow = null, isDark = true)
                .border(
                    1.dp,
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), CapCutPalette.Hairline)),
                    RoundedCornerShape(10.dp)
                )
                .testTag("ve_top_res_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp)
            ) {
                Text(
                    text = resolutionLabel.substringBefore(" ").uppercase(Locale.US),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        val exportInteraction = remember { MutableInteractionSource() }
        Surface(
            onClick = onExportClick,
            interactionSource = exportInteraction,
            color = Color.Transparent,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .padding(end = 4.dp)
                .clip(RoundedCornerShape(10.dp))
                .premiumPressFx(exportInteraction, RoundedCornerShape(10.dp), accentGlow = CapCutPalette.Accent, isDark = true)
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF5CFFF9), CapCutPalette.Accent, Color(0xFF00B8B2))),
                    RoundedCornerShape(10.dp)
                )
                .border(
                    1.dp,
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.72f), CapCutPalette.Accent)),
                    RoundedCornerShape(10.dp)
                )
                .testTag("ve_top_export_btn")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    Icons.Default.FileUpload,
                    contentDescription = null,
                    tint = CapCutPalette.AccentInk,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Ekspor",
                    color = CapCutPalette.AccentInk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
internal fun CapCutTransportRow(
    playheadMs: Long,
    totalDurationMs: Long,
    isPlaying: Boolean,
    keyframeActive: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    hasActiveClip: Boolean = false,
    clipCount: Int = 0,
    selectedClipIdx: Int = 0,
    beatSyncActive: Boolean = false,
    onPlayPause: () -> Unit,
    onSeekStepMs: (Long) -> Unit = {},
    onJumpStart: () -> Unit = {},
    onJumpNextBeat: () -> Unit = {},
    onPrevClip: () -> Unit = {},
    onNextClip: () -> Unit = {},
    onQuickSplit: () -> Unit = {},
    onToggleKeyframe: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFullscreen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CapCutPalette.Bg)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: CapCut live timecode pill (tap jumps to 00:00)
        Row(
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .clickable(onClick = onJumpStart)
                .testTag("ve_transport_timecode_btn"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = formatTimelineTenths(playheadMs),
                color = if (isPlaying) CapCutPalette.Accent else Color.White,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = "/ ${formatTimelineTenths(totalDurationMs)}",
                color = CapCutPalette.Muted,
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
        }

        // Center: Signature crisp Play/Pause button
        val playInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .premiumPressFx(playInteraction, CircleShape, accentGlow = if (isPlaying) CapCutPalette.Accent else null, isDark = true)
                .background(if (isPlaying) CapCutPalette.Accent.copy(alpha = 0.16f) else Color.Transparent)
                .clickable(interactionSource = playInteraction, indication = null, onClick = onPlayPause)
                .testTag("ve_transport_play_btn"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Jeda pratinjau" else "Putar pratinjau",
                tint = if (isPlaying) CapCutPalette.Accent else Color.White,
                modifier = Modifier.size(28.dp)
            )
        }

        // Right: CapCut Undo / Redo / Keyframe / Fullscreen controls
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (beatSyncActive) {
                IconButton(
                    onClick = onJumpNextBeat,
                    enabled = hasActiveClip,
                    modifier = Modifier.testTag("ve_transport_beat_snap_btn")
                ) {
                    Icon(
                        Icons.Default.GraphicEq,
                        contentDescription = "Lompat ke ketukan beat berikutnya",
                        tint = CapCutPalette.TextTrack,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onToggleKeyframe,
                    modifier = Modifier.testTag("ve_transport_keyframe_btn")
                ) {
                    Icon(
                        Icons.Default.Diamond,
                        contentDescription = "Keyframe zoom",
                        tint = if (keyframeActive) CapCutPalette.Accent else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.testTag("ve_transport_undo_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Urungkan",
                    tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.28f),
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier.testTag("ve_transport_redo_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Ulangi",
                    tint = if (canRedo) Color.White else Color.White.copy(alpha = 0.28f),
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onFullscreen,
                modifier = Modifier.testTag("ve_transport_fullscreen_btn")
            ) {
                Icon(
                    Icons.Default.Fullscreen,
                    contentDescription = "Pratinjau layar penuh",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
internal fun CapCutMultiTrackTimeline(
    state: VideoEditorStudioState,
    previewThumb: Bitmap?,
    clipThumbs: Map<String, Bitmap> = emptyMap(),
    isClipSelectedMode: Boolean,
    timelineScrollState: ScrollState,
    dpPerSec: Float = TIMELINE_DP_PER_SEC,
    zoomLabel: String = "1×",
    onCycleZoom: () -> Unit = {},
    onPinchZoomScale: (Float) -> Unit = {},
    onSelectClip: (Int) -> Unit,
    onTrimClipEdge: (deltaStartMs: Long, deltaEndMs: Long) -> Unit,
    onTransitionClick: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onCoverClick: () -> Unit,
    onAddClip: () -> Unit,
    onAddOverlay: () -> Unit,
    onClearOverlay: () -> Unit = {},
    onJumpToAudio: () -> Unit,
    onJumpToText: () -> Unit,
    onSelectTextMs: (Long) -> Unit = { onJumpToText() },
    onSelectTextItem: (id: String, startMs: Long) -> Unit = { _, startMs -> onSelectTextMs(startMs) },
    onOpenStickers: () -> Unit = {},
    onToggleEnding: () -> Unit = {}
) {
    val activeClip = state.activeClip
    val isMuted = (activeClip?.volume ?: 1f) <= 0.05f
    val totalMs = state.clips.sumOf { it.activeDurationMs }.coerceAtLeast(5000L)
    val totalSeconds = ceil(totalMs / 1000f).toInt().coerceAtLeast(5)
    val rulerWidthDp = (totalSeconds * dpPerSec).dp
    val density = LocalDensity.current
    val pxPerSec = with(density) { dpPerSec.dp.toPx() }.coerceAtLeast(1f)
    val currentOnPinchZoom by rememberUpdatedState(onPinchZoomScale)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0E0F14))
            .pointerInput(Unit) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.size >= 2) {
                            val zoomFactor = event.calculateZoom()
                            if (abs(zoomFactor - 1f) > 0.01f) {
                                currentOnPinchZoom(zoomFactor)
                                event.changes.forEach { it.consume() }
                            }
                        } else if (event.changes.none { it.pressed }) {
                            break
                        }
                    }
                }
            }
            .padding(top = 4.dp, bottom = 8.dp)
    ) {
        val trackAreaWidth = (maxWidth - TIMELINE_LEFT_RAIL_DP).coerceAtLeast(180.dp)
        val centerLeadPadding = trackAreaWidth / 2f

        Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Fixed left rail (Mute toggle + clickable Sampul/Cover + timeline zoom chip)
            Column(
                modifier = Modifier.width(TIMELINE_LEFT_RAIL_DP).padding(top = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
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
                val coverInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onCoverClick,
                    interactionSource = coverInteraction,
                    color = CapCutPalette.TrackBg,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(width = 38.dp, height = 44.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .premiumPressFx(coverInteraction, RoundedCornerShape(6.dp), accentGlow = null, isDark = true)
                        .border(0.8.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(6.dp))
                        .testTag("ve_timeline_cover_btn")
                ) {
                    Box(contentAlignment = Alignment.BottomCenter) {
                        if (previewThumb != null && !previewThumb.isRecycled) {
                            Image(
                                bitmap = previewThumb.asImageBitmap(),
                                contentDescription = "Sampul video",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.Black.copy(alpha = 0.58f))
                            )
                        }
                        Text(
                            text = "Sampul",
                            color = Color.White,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                        )
                    }
                }
                val zoomInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onCycleZoom,
                    interactionSource = zoomInteraction,
                    color = CapCutPalette.TrackBg.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(5.dp))
                        .premiumPressFx(zoomInteraction, RoundedCornerShape(5.dp), accentGlow = CapCutPalette.Accent, isDark = true)
                        .border(0.6.dp, CapCutPalette.Accent.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
                        .testTag("ve_timeline_zoom_btn")
                ) {
                    Text(
                        text = zoomLabel,
                        color = CapCutPalette.Accent,
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // Scrollable multi-track lanes aligned so scroll = 0 puts 00:00 under the center playhead
            Column(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(timelineScrollState)
                    .padding(start = centerLeadPadding, end = centerLeadPadding),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Time Ruler (00:00, 00:02, 00:04...) with CapCut Beat Sync ticks
                Box(modifier = Modifier.width(rulerWidthDp + 44.dp).height(18.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stepPxPerSec = size.width / (totalSeconds + (44f / dpPerSec))
                        for (s in 0..totalSeconds) {
                            val x = s * stepPxPerSec
                            val isMajor = s % 2 == 0
                            drawLine(
                                color = Color.White.copy(alpha = if (isMajor) 0.55f else 0.25f),
                                start = Offset(x, size.height - if (isMajor) 8f else 4f),
                                end = Offset(x, size.height),
                                strokeWidth = if (isMajor) 1.5f else 1f
                            )
                        }
                        if (state.beatSyncEnabled && state.detectedBpm > 30f) {
                            val beatSec = (60f / state.detectedBpm).coerceIn(0.25f, 2.5f)
                            var t = 0f
                            var beatIdx = 0
                            val maxSec = totalSeconds.toFloat()
                            while (t <= maxSec && beatIdx < 400) {
                                val bx = t * stepPxPerSec
                                val isBar = beatIdx % 4 == 0
                                if (isBar) {
                                    drawLine(
                                        color = CapCutPalette.Accent.copy(alpha = 0.45f),
                                        start = Offset(bx, 2f),
                                        end = Offset(bx, size.height),
                                        strokeWidth = 1.2f
                                    )
                                }
                                drawCircle(
                                    color = if (isBar) CapCutPalette.Accent else CapCutPalette.TextTrack.copy(alpha = 0.85f),
                                    radius = if (isBar) 2.8f else 1.8f,
                                    center = Offset(bx, size.height - 2.5f)
                                )
                                t += beatSec
                                beatIdx++
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (s in 0..totalSeconds step 2) {
                            Text(
                                text = formatTimelineSec(s * 1000L),
                                color = CapCutPalette.Muted,
                                fontSize = 8.5.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.width((dpPerSec * 2f).dp)
                            )
                        }
                    }
                }

                // Main Video/Photo Filmstrip Track with trim handles & transition connectors
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    if (state.clips.isEmpty()) {
                        Surface(
                            onClick = onAddClip,
                            color = CapCutPalette.TrackBg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .width(156.dp)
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
                        Box(contentAlignment = Alignment.CenterStart) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                state.clips.forEachIndexed { idx, clip ->
                                    val selected = idx == state.selectedClipIdx
                                    val clipWidthDp = ((clip.activeDurationMs / 1000f) * dpPerSec).coerceIn(52f, 2400f).dp
                                    Box(
                                        modifier = Modifier
                                            .width(clipWidthDp)
                                            .height(50.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(CapCutPalette.TrackBg)
                                            .border(
                                                width = if (selected && isClipSelectedMode) 2.2.dp else if (selected) 1.5.dp else 1.dp,
                                                color = if (selected) Color.White else CapCutPalette.Hairline,
                                                shape = RoundedCornerShape(6.dp)
                                            )
                                            .clickable { onSelectClip(idx) }
                                            .testTag("ve_timeline_clip_$idx")
                                    ) {
                                        // Tiled multi-frame filmstrip thumbnails across every clip like CapCut Android
                                        val tileThumb = clipThumbs[clip.uri] ?: if (selected) previewThumb else null
                                        if (tileThumb != null && !tileThumb.isRecycled) {
                                            val tileCount = (clipWidthDp.value / 42f).toInt().coerceIn(2, 16)
                                            Row(modifier = Modifier.fillMaxSize()) {
                                                repeat(tileCount) {
                                                    Image(
                                                        bitmap = tileThumb.asImageBitmap(),
                                                        contentDescription = if (it == 0) clip.name else null,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .fillMaxHeight()
                                                    )
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = if (selected) 0.22f else 0.36f))
                                            )
                                        }
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val tiles = (size.width / 46f).toInt().coerceAtLeast(2)
                                            val step = size.width / tiles
                                            for (t in 1 until tiles) {
                                                drawLine(
                                                    color = Color.White.copy(alpha = if (selected) 0.16f else 0.08f),
                                                    start = Offset(t * step, 0f),
                                                    end = Offset(t * step, size.height),
                                                    strokeWidth = 1f
                                                )
                                            }
                                        }

                                        // Clip title
                                        Text(
                                            text = clip.name,
                                            color = Color.White,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(horizontal = 12.dp, vertical = 3.dp)
                                        )

                                        // Duration & quick status micro-badges
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(start = 12.dp, bottom = 4.dp, end = 12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.68f),
                                                shape = RoundedCornerShape(3.dp)
                                            ) {
                                                Text(
                                                    text = String.format(Locale.US, "%.1fd", clip.activeDurationMs / 1000f),
                                                    color = Color.White,
                                                    fontSize = 8.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                                )
                                            }
                                            if (clip.speed != 1f) {
                                                MicroBadge("${String.format(Locale.US, "%.1f", clip.speed)}×", CapCutPalette.Accent)
                                            }
                                            if (clip.reversed) {
                                                MicroBadge("BALIK", Color(0xFFD83AFF))
                                            }
                                            if (clip.isFreeze) {
                                                MicroBadge("BEKU", Color(0xFF4C9BFF))
                                            }
                                            if (clip.stabilized) {
                                                MicroBadge("STABIL", Color(0xFF28E09B))
                                            }
                                            if (clip.chromaKeyEnabled) {
                                                MicroBadge("KROMA", Color(0xFF28E09B))
                                            }
                                        }

                                        // Real per-clip keyframe diamonds rendered directly along clip strip
                                        if (clip.keyframes.isNotEmpty()) {
                                            clip.keyframes.forEach { kf ->
                                                val kfOffsetDp = (clipWidthDp.value * kf.timeFraction.coerceIn(0.06f, 0.94f) - 4f).coerceAtLeast(8f).dp
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .padding(start = kfOffsetDp, top = 19.dp)
                                                        .size(8.dp)
                                                        .rotate(45f)
                                                        .background(CapCutPalette.Accent)
                                                        .border(0.8.dp, Color.Black)
                                                )
                                            }
                                        }

                                        // Draggable Signature White Trim Grip Handles on selected clip edges
                                        if (selected && isClipSelectedMode) {
                                            TrimHandle(
                                                isLeft = true,
                                                pxPerSec = pxPerSec,
                                                onDragDeltaMs = { delta -> onTrimClipEdge(delta, 0L) },
                                                modifier = Modifier.align(Alignment.CenterStart)
                                            )
                                            TrimHandle(
                                                isLeft = false,
                                                pxPerSec = pxPerSec,
                                                onDragDeltaMs = { delta -> onTrimClipEdge(0L, delta) },
                                                modifier = Modifier.align(Alignment.CenterEnd)
                                            )
                                        }
                                    }
                                }
                            }

                            // Per-seam transition connector badges floating cleanly over clip seams
                            var seamOffsetDp = 0f
                            for (idx in 0 until state.clips.lastIndex) {
                                val seamClip = state.clips[idx]
                                val seamTr = seamClip.transitionOut.ifBlank { state.activeTransition }
                                val hasTr = seamTr != "Cut"
                                seamOffsetDp += ((seamClip.activeDurationMs / 1000f) * dpPerSec).coerceIn(52f, 2400f)
                                Box(
                                    modifier = Modifier
                                        .padding(start = (seamOffsetDp - 24f).coerceAtLeast(0f).dp)
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .clickable { onTransitionClick(idx) }
                                        .testTag("ve_transition_btn_$idx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .height(18.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (hasTr) CapCutPalette.Accent else Color.White)
                                            .border(1.dp, CapCutPalette.Bg, RoundedCornerShape(4.dp))
                                            .padding(horizontal = if (hasTr) 4.dp else 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (hasTr) {
                                            Text(
                                                text = seamTr.take(3).uppercase(Locale.US),
                                                color = CapCutPalette.AccentInk,
                                                fontSize = 6.5.sp,
                                                fontWeight = FontWeight.Black,
                                                maxLines = 1
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .rotate(45f)
                                                    .background(Color.Black.copy(alpha = 0.72f))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                    }

                    // Trailing white '+' add clip button matching CapCut filmstrip height
                    val addClipInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(width = 36.dp, height = 46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .premiumPressFx(addClipInteraction, RoundedCornerShape(8.dp), accentGlow = Color.White, isDark = true)
                            .background(Color.White)
                            .clickable(interactionSource = addClipInteraction, indication = null, onClick = onAddClip)
                            .testTag("ve_timeline_add_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Tambah klip", tint = Color.Black, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    // CapCut-style Ending card toggle (controls studio watermark / closing tag)
                    Surface(
                        onClick = onToggleEnding,
                        color = if (state.showWatermark) CapCutPalette.Accent.copy(alpha = 0.16f) else CapCutPalette.TrackBg.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(46.dp)
                            .border(
                                1.dp,
                                if (state.showWatermark) CapCutPalette.Accent else CapCutPalette.Hairline,
                                RoundedCornerShape(8.dp)
                            )
                            .testTag("ve_timeline_ending_btn")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (state.showWatermark) "Akhir ✓" else "+ Akhir",
                                color = if (state.showWatermark) CapCutPalette.Accent else CapCutPalette.Muted,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = "LEMBATA",
                                color = if (state.showWatermark) Color.White else CapCutPalette.Muted.copy(alpha = 0.7f),
                                fontSize = 7.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Overlay / PIP Track (violet capsule + clear chip when active)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val overlayInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onAddOverlay,
                        interactionSource = overlayInteraction,
                        color = if (state.overlayCount > 0) CapCutPalette.OverlayTrack.copy(alpha = 0.3f) else CapCutPalette.TrackBg.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(5.dp),
                        modifier = Modifier
                            .height(21.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .premiumPressFx(overlayInteraction, RoundedCornerShape(5.dp), accentGlow = if (state.overlayCount > 0) CapCutPalette.OverlayTrack else null, isDark = true)
                            .border(
                                0.8.dp,
                                if (state.overlayCount > 0) CapCutPalette.OverlayTrack.copy(alpha = 0.75f) else Color.Transparent,
                                RoundedCornerShape(5.dp)
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = null, tint = CapCutPalette.OverlayTrack, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (state.overlayCount > 0) "Overlay / PIP (${state.overlayCount} layer)" else "+ Tambah overlay / PIP",
                                color = if (state.overlayCount > 0) Color.White else CapCutPalette.Muted,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (state.overlayCount > 0) {
                        val clearOverlayInt = remember { MutableInteractionSource() }
                        Surface(
                            onClick = onClearOverlay,
                            interactionSource = clearOverlayInt,
                            color = CapCutPalette.Danger.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(5.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(21.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .premiumPressFx(clearOverlayInt, RoundedCornerShape(5.dp), accentGlow = CapCutPalette.Danger, isDark = true)
                                .border(0.75.dp, CapCutPalette.Danger.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                                .testTag("ve_timeline_clear_overlay_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Hapus satu overlay", tint = CapCutPalette.Danger, modifier = Modifier.size(10.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("-1", color = CapCutPalette.Danger, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }

                // Text / Subtitle Track (amber capsule)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (state.texts.isEmpty()) {
                        val emptyTextInt = remember { MutableInteractionSource() }
                        Surface(
                            onClick = onJumpToText,
                            interactionSource = emptyTextInt,
                            color = CapCutPalette.TrackBg.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(5.dp),
                            modifier = Modifier
                                .height(22.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .premiumPressFx(emptyTextInt, RoundedCornerShape(5.dp), accentGlow = CapCutPalette.TextTrack, isDark = true)
                                .border(0.7.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(5.dp))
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
                        state.texts.take(10).forEach { txt ->
                            val textWidthDp = (((txt.endMs - txt.startMs).coerceAtLeast(1500L) / 1000f) * dpPerSec).coerceIn(64f, 480f).dp
                            val isSelectedTxt = txt.id == state.selectedTextId
                            val txtInt = remember(txt.id) { MutableInteractionSource() }
                            Surface(
                                onClick = { onSelectTextItem(txt.id, txt.startMs) },
                                interactionSource = txtInt,
                                color = if (isSelectedTxt) Color(0xFFFFC857) else CapCutPalette.TextTrack.copy(alpha = 0.9f),
                                shape = RoundedCornerShape(5.dp),
                                modifier = Modifier
                                    .height(22.dp)
                                    .width(textWidthDp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .premiumPressFx(txtInt, RoundedCornerShape(5.dp), accentGlow = CapCutPalette.TextTrack, isDark = true)
                                    .border(
                                        if (isSelectedTxt) 1.4.dp else 0.75.dp,
                                        if (isSelectedTxt) Color.White else Color.White.copy(alpha = 0.45f),
                                        RoundedCornerShape(5.dp)
                                    )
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

                // Sticker / Label Track (shows active stickers or compact add pill)
                if (state.stickers.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        state.stickers.take(8).forEach { st ->
                            Surface(
                                onClick = onOpenStickers,
                                color = Color(0xFFFF6B8A).copy(alpha = 0.25f),
                                shape = RoundedCornerShape(5.dp),
                                modifier = Modifier
                                    .height(20.dp)
                                    .border(0.75.dp, Color(0xFFFF6B8A).copy(alpha = 0.75f), RoundedCornerShape(5.dp))
                            ) {
                                Text(
                                    text = st.content,
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Audio Track (teal capsule with miniature waveform & live Beat Sync BPM)
                val audioInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onJumpToAudio,
                    interactionSource = audioInteraction,
                    color = if (state.audioTitle.isNotBlank()) CapCutPalette.AudioTrack.copy(alpha = 0.25f) else CapCutPalette.TrackBg.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier
                        .height(24.dp)
                        .widthIn(min = 178.dp, max = rulerWidthDp.coerceAtLeast(180.dp))
                        .clip(RoundedCornerShape(5.dp))
                        .premiumPressFx(audioInteraction, RoundedCornerShape(5.dp), accentGlow = if (state.audioTitle.isNotBlank()) CapCutPalette.AudioTrack else null, isDark = true)
                        .border(
                            1.dp,
                            if (state.audioTitle.isNotBlank()) CapCutPalette.AudioTrack.copy(alpha = 0.65f) else Color.Transparent,
                            RoundedCornerShape(5.dp)
                        )
                        .testTag("ve_timeline_audio_track")
                ) {
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (state.audioTitle.isNotBlank()) {
                            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
                                val bars = (size.width / 8f).toInt().coerceIn(24, 160)
                                val step = size.width / bars
                                val mid = size.height / 2f
                                val fadeInBars = if (state.audioFadeInMs > 0L) (bars * 0.16f).toInt().coerceAtLeast(3) else 0
                                val fadeOutBars = if (state.audioFadeOutMs > 0L) (bars * 0.16f).toInt().coerceAtLeast(3) else 0
                                for (i in 0 until bars) {
                                    var env = 1f
                                    if (fadeInBars > 0 && i < fadeInBars) env = (i + 1f) / fadeInBars
                                    if (fadeOutBars > 0 && i >= bars - fadeOutBars) env = minOf(env, (bars - i).toFloat() / fadeOutBars)
                                    val h = (0.25f + 0.65f * abs(sin(i * 0.72).toFloat())) * size.height * 0.42f * env
                                    drawLine(
                                        color = CapCutPalette.AudioTrack.copy(alpha = 0.5f),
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
                            val bpmSuffix = if (state.beatSyncEnabled && state.detectedBpm > 30f) " • ${state.detectedBpm.toInt()} BPM" else ""
                            Text(
                                text = if (state.audioTitle.isNotBlank()) "${state.audioTitle}$bpmSuffix" else "+ Tambah audio",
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

        // Fixed vertical white playhead spanning full height of all timeline lanes
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(start = TIMELINE_LEFT_RAIL_DP + centerLeadPadding - 1.dp, top = 16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(2.dp)
                    .background(Color.White)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = TIMELINE_LEFT_RAIL_DP + centerLeadPadding - 3.dp, top = 13.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
        }
    }
}

@Composable
private fun TrimHandle(
    isLeft: Boolean,
    pxPerSec: Float,
    onDragDeltaMs: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentCallback by rememberUpdatedState(onDragDeltaMs)
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(16.dp)
            .pointerInput(isLeft, pxPerSec) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    val deltaMs = ((dragAmount / pxPerSec) * 1000f).toLong()
                    if (deltaMs != 0L) {
                        currentCallback(deltaMs)
                    }
                }
            },
        contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        val capShape = if (isLeft) {
            RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)
        } else {
            RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(9.dp)
                .clip(capShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(1.8.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(CapCutPalette.Bg.copy(alpha = 0.72f))
            )
        }
    }
}

@Composable
private fun MicroBadge(text: String, tint: Color) {
    Surface(
        color = tint.copy(alpha = 0.25f),
        shape = RoundedCornerShape(3.dp)
    ) {
        Text(
            text = text,
            color = tint,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
        )
    }
}

@Composable
internal fun CapCutBottomToolbar(
    activeSection: VideoStudioSection,
    isClipSelectedMode: Boolean,
    hasActiveClip: Boolean,
    activeClip: VideoStudioClip? = null,
    ratioLabel: String = "",
    onSelectSection: (VideoStudioSection) -> Unit,
    onQuickOverlay: () -> Unit = {},
    onQuickStickers: () -> Unit = {},
    onQuickAdjust: () -> Unit = {},
    onCycleRatio: () -> Unit = {},
    onExitClipMode: () -> Unit,
    onClipAction: (CapCutClipAction) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CapCutPalette.Bg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = CapCutPalette.Hairline, thickness = 0.8.dp)
        AnimatedContent(
            targetState = isClipSelectedMode && hasActiveClip,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "capcut_bottom_toolbar"
        ) { clipMode ->
            if (clipMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Signature leading '<' return button to top-level toolbar
                    val backClipInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .width(42.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .premiumPressFx(backClipInteraction, RoundedCornerShape(10.dp), accentGlow = null, isDark = true)
                            .background(CapCutPalette.TrackBg)
                            .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                            .clickable(interactionSource = backClipInteraction, indication = null, onClick = onExitClipMode)
                            .testTag("ve_clip_toolbar_back"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Kembali ke menu utama",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CapCutClipAction.entries.forEach { action ->
                            val isDanger = action == CapCutClipAction.DELETE
                            val isActive = when (action) {
                                CapCutClipAction.SPEED -> (activeClip?.speed ?: 1f) != 1f
                                CapCutClipAction.VOLUME -> (activeClip?.volume ?: 1f) <= 0.05f || (activeClip?.audioFadeInMs ?: 0L) > 0L || (activeClip?.audioFadeOutMs ?: 0L) > 0L
                                CapCutClipAction.OPACITY -> (activeClip?.opacity ?: 1f) < 0.99f
                                CapCutClipAction.ROTATE -> (activeClip?.rotationDeg ?: 0) != 0
                                CapCutClipAction.FLIP -> activeClip?.flipH == true || activeClip?.flipV == true
                                CapCutClipAction.CROP -> (activeClip?.cropZoom ?: 1f) > 1.02f || (activeClip?.panX ?: 0f) != 0f || (activeClip?.panY ?: 0f) != 0f
                                CapCutClipAction.MASK -> (activeClip?.maskShape ?: MaskShape.NONE) != MaskShape.NONE
                                CapCutClipAction.CHROMA -> activeClip?.chromaKeyEnabled == true
                                CapCutClipAction.REVERSE -> activeClip?.reversed == true
                                CapCutClipAction.STABILIZE -> activeClip?.stabilized == true
                                CapCutClipAction.BLEND -> (activeClip?.blendMode ?: BlendModePreset.NORMAL) != BlendModePreset.NORMAL
                                else -> false
                            }
                            if (action == CapCutClipAction.DUPLICATE ||
                                action == CapCutClipAction.CROP ||
                                action == CapCutClipAction.FREEZE ||
                                action == CapCutClipAction.APPLY_ALL
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 5.dp)
                                        .width(1.dp)
                                        .height(28.dp)
                                        .background(Color.White.copy(alpha = 0.2f))
                                )
                            }
                            val tintColor = when {
                                isDanger -> CapCutPalette.Danger
                                isActive -> CapCutPalette.Accent
                                else -> Color.White.copy(alpha = 0.9f)
                            }
                            val itemInteraction = remember { MutableInteractionSource() }
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .widthIn(min = 54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .premiumPressFx(
                                        interactionSource = itemInteraction,
                                        shape = RoundedCornerShape(10.dp),
                                        accentGlow = when {
                                            isDanger -> CapCutPalette.Danger
                                            isActive -> CapCutPalette.Accent
                                            else -> null
                                        },
                                        isDark = true
                                    )
                                    .background(if (isActive && !isDanger) CapCutPalette.Accent.copy(alpha = 0.1f) else Color.Transparent)
                                    .clickable(
                                        interactionSource = itemInteraction,
                                        indication = androidx.compose.material3.ripple(color = Color.White.copy(alpha = 0.22f)),
                                        onClick = { onClipAction(action) }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                                    .testTag("ve_clip_action_${action.name.lowercase()}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription = action.label,
                                    tint = tintColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = action.label,
                                    color = if (isDanger || isActive) tintColor else Color.White.copy(alpha = 0.8f),
                                    fontSize = 9.5.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val orderedSections = listOf(
                        VideoStudioSection.TIMELINE,
                        VideoStudioSection.AUDIO,
                        VideoStudioSection.TEXT_LYRICS,
                        VideoStudioSection.EFFECTS,
                        VideoStudioSection.ANIMATION,
                        VideoStudioSection.PHOTO,
                        VideoStudioSection.TEMPLATES,
                        VideoStudioSection.AI_VIDEO,
                        VideoStudioSection.EXPORT
                    )
                    orderedSections.forEach { sec ->
                        val selected = activeSection == sec
                        val icon = sectionIcon(sec)
                        val label = sectionBottomLabel(sec)
                        val secInteraction = remember { MutableInteractionSource() }
                        Column(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .widthIn(min = 58.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .premiumPressFx(
                                    interactionSource = secInteraction,
                                    shape = RoundedCornerShape(10.dp),
                                    accentGlow = if (selected) CapCutPalette.Accent else null,
                                    isDark = true
                                )
                                .background(if (selected) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                                .clickable(
                                    interactionSource = secInteraction,
                                    indication = androidx.compose.material3.ripple(color = Color.White.copy(alpha = 0.22f)),
                                    onClick = { onSelectSection(sec) }
                                )
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("ve_tab_${sec.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .height(2.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) CapCutPalette.Accent else Color.Transparent)
                            )
                        }
                        if (sec == VideoStudioSection.TEXT_LYRICS) {
                            val ovInteraction = remember { MutableInteractionSource() }
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .widthIn(min = 58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .premiumPressFx(
                                        interactionSource = ovInteraction,
                                        shape = RoundedCornerShape(10.dp),
                                        accentGlow = null,
                                        isDark = true
                                    )
                                    .clickable(
                                        interactionSource = ovInteraction,
                                        indication = androidx.compose.material3.ripple(color = Color.White.copy(alpha = 0.22f)),
                                        onClick = onQuickOverlay
                                    )
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .testTag("ve_tab_overlay"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = "Tambah Overlay / PIP",
                                    tint = Color.White.copy(alpha = 0.82f),
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = "Overlay",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                                Box(modifier = Modifier.width(16.dp).height(2.dp))
                            }
                            val stkInteraction = remember { MutableInteractionSource() }
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .widthIn(min = 58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .premiumPressFx(
                                        interactionSource = stkInteraction,
                                        shape = RoundedCornerShape(10.dp),
                                        accentGlow = null,
                                        isDark = true
                                    )
                                    .clickable(
                                        interactionSource = stkInteraction,
                                        indication = androidx.compose.material3.ripple(color = Color.White.copy(alpha = 0.22f)),
                                        onClick = onQuickStickers
                                    )
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .testTag("ve_tab_stickers"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEmotions,
                                    contentDescription = "Tambah Stiker & Label",
                                    tint = Color.White.copy(alpha = 0.82f),
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = "Stiker",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                                Box(modifier = Modifier.width(16.dp).height(2.dp))
                            }
                        }
                        if (sec == VideoStudioSection.EFFECTS) {
                            val adjInteraction = remember { MutableInteractionSource() }
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .widthIn(min = 58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .premiumPressFx(
                                        interactionSource = adjInteraction,
                                        shape = RoundedCornerShape(10.dp),
                                        accentGlow = null,
                                        isDark = true
                                    )
                                    .clickable(
                                        interactionSource = adjInteraction,
                                        indication = androidx.compose.material3.ripple(color = Color.White.copy(alpha = 0.22f)),
                                        onClick = onQuickAdjust
                                    )
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .testTag("ve_tab_adjust"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Sesuaikan Warna",
                                    tint = Color.White.copy(alpha = 0.82f),
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = "Sesuai",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                                Box(modifier = Modifier.width(16.dp).height(2.dp))
                            }
                        }
                        if (sec == VideoStudioSection.ANIMATION) {
                            val ratioInteraction = remember { MutableInteractionSource() }
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .widthIn(min = 58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .premiumPressFx(
                                        interactionSource = ratioInteraction,
                                        shape = RoundedCornerShape(10.dp),
                                        accentGlow = null,
                                        isDark = true
                                    )
                                    .clickable(
                                        interactionSource = ratioInteraction,
                                        indication = androidx.compose.material3.ripple(color = Color.White.copy(alpha = 0.22f)),
                                        onClick = onCycleRatio
                                    )
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .testTag("ve_tab_ratio"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AspectRatio,
                                    contentDescription = "Rasio & Latar Kanvas",
                                    tint = Color.White.copy(alpha = 0.82f),
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = if (ratioLabel.isNotBlank()) ratioLabel else "Rasio",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                                Box(modifier = Modifier.width(16.dp).height(2.dp))
                            }
                        }
                    }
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
    VideoStudioSection.AI_VIDEO -> "Video AI"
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

private fun formatTimelineTenths(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val sec = safe / 1000L
    val tenths = (safe % 1000L) / 100L
    return String.format(Locale.US, "%02d:%02d.%d", sec / 60L, sec % 60L, tenths)
}
