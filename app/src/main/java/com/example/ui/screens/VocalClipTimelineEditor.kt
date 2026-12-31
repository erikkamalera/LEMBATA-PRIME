package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.STUDIO_SAMPLE_RATE
import com.example.media.VocalClipTimelineEngine
import com.example.media.VocalClipTimelineState
import com.example.media.VocalTakeBookmark
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private val CePanel = Color(0xFF141824)
private val CeCard = Color(0xFF0E111A)
private val CeHairline = Color(0xFF262C3D)
private val CeAmber = Color(0xFFFF7A2F)
private val CeGreen = Color(0xFF00E5B0)
private val CeCyan = Color(0xFF38BDF8)
private val CeGold = Color(0xFFF5B942)
private val CeRed = Color(0xFFFF4F5E)
private val CePurple = Color(0xFFC084FC)

private enum class ClipDragMode { NONE, SCRUB, SHIFT_CLIP, TRIM_START, TRIM_END }

@Composable
internal fun VocalClipTimelineEditor(
    title: String,
    isLivePausedMode: Boolean,
    state: VocalClipTimelineState,
    canUndo: Boolean,
    canRedo: Boolean,
    undoCount: Int,
    redoCount: Int,
    isPlayingPreview: Boolean,
    onStateChange: (VocalClipTimelineState) -> Unit,
    onCommitUndoSnapshot: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onTogglePreview: () -> Unit,
    onAddMarker: () -> Unit,
    onResetOriginal: () -> Unit,
    onApplyLiveToRecorder: (() -> Unit)? = null,
    onCloseLiveEditor: (() -> Unit)? = null,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val horizontalScroll = rememberScrollState()

    var zoomPxPerSec by remember { mutableFloatStateOf(78f) }
    var showMoreTools by remember { mutableStateOf(false) }
    var dragMode by remember { mutableStateOf(ClipDragMode.NONE) }
    var dragClipId by remember { mutableStateOf<String?>(null) }
    var dragAccumPx by remember { mutableFloatStateOf(0f) }
    var lastHapticStep by remember { mutableStateOf(0) }

    val totalMs = remember(state.clips) {
        max(3000L, state.totalDurationMs(STUDIO_SAMPLE_RATE) + 1200L)
    }
    val selected = state.selectedClip
    val canvasWidthDp = with(density) {
        ((totalMs / 1000f) * zoomPxPerSec).coerceAtLeast(320f).dp
    }
    val waveCache = remember(state.clips, zoomPxPerSec) {
        state.clips.associate { clip ->
            val clipW = ((clip.durationMs(STUDIO_SAMPLE_RATE) / 1000f) * zoomPxPerSec).toInt()
            val bars = (clipW / 5).coerceIn(8, 120)
            clip.id to VocalClipTimelineEngine.computeClipWaveformPeaks(clip, bars)
        }
    }

    Surface(
        color = CePanel,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (isLivePausedMode) 1.4.dp else 1.dp,
                color = if (isLivePausedMode) CeGold.copy(alpha = 0.72f) else CeCyan.copy(alpha = 0.42f),
                shape = RoundedCornerShape(16.dp)
            )
            .testTag("vocal_clip_editor_panel")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Title + Live/Final badge + Undo/Redo + Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = if (isLivePausedMode) CeGold.copy(alpha = 0.2f) else CeGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Text(
                                text = "${state.clips.size} klip",
                                color = if (isLivePausedMode) CeGold else CeGreen,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${formatClipTime(state.playheadMs)} / ${formatClipTime(state.totalDurationMs())}",
                        color = CeCyan,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("clip_undo_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo edit klip ($undoCount)",
                        tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.28f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.testTag("clip_redo_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo edit klip ($redoCount)",
                        tint = if (canRedo) Color.White else Color.White.copy(alpha = 0.28f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onTogglePreview,
                    modifier = Modifier
                        .background(
                            if (isPlayingPreview) CeRed.copy(alpha = 0.22f) else CeGreen.copy(alpha = 0.2f),
                            RoundedCornerShape(10.dp)
                        )
                        .testTag("clip_preview_play_btn")
                ) {
                    Icon(
                        if (isPlayingPreview) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isPlayingPreview) "Hentikan pratinjau klip" else "Putar pratinjau klip",
                        tint = if (isPlayingPreview) CeRed else CeGreen,
                        modifier = Modifier.size(21.dp)
                    )
                }
                if (onCloseLiveEditor != null) {
                    IconButton(
                        onClick = onCloseLiveEditor,
                        modifier = Modifier.testTag("clip_close_live_btn")
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Tutup editor klip",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Interactive Timeline Canvas (Ruler + Clips + Waveforms + Handles + Playhead + Markers)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CeCard)
                    .border(0.85.dp, CeHairline, RoundedCornerShape(12.dp))
                    .horizontalScroll(horizontalScroll)
            ) {
                Canvas(
                    modifier = Modifier
                        .width(canvasWidthDp)
                        .height(126.dp)
                        .pointerInput(state.clips, zoomPxPerSec, totalMs) {
                            detectTapGestures { offset ->
                                val pxPerMs = (zoomPxPerSec * density.density) / 1000f
                                val tappedMs = (offset.x / pxPerMs).toLong().coerceIn(0L, totalMs)
                                // Check if user tapped a clip body
                                if (offset.y >= 26.dp.toPx()) {
                                    val hit = state.clips.firstOrNull { clip ->
                                        val sPx = clip.startMs() * pxPerMs
                                        val ePx = clip.endMs() * pxPerMs
                                        offset.x in sPx..ePx
                                    }
                                    onStateChange(
                                        state.copy(
                                            selectedClipId = hit?.id ?: state.selectedClipId,
                                            playheadMs = tappedMs
                                        )
                                    )
                                } else {
                                    // Ruler tap jumps playhead cleanly (or snaps to nearest bookmark!)
                                    val nearPin = state.bookmarks.minByOrNull { abs(it.positionMs - tappedMs) }
                                    val snapMs = if (nearPin != null && abs(nearPin.positionMs - tappedMs) < 280L) {
                                        nearPin.positionMs
                                    } else tappedMs
                                    onStateChange(state.copy(playheadMs = snapMs))
                                }
                            }
                        }
                        .pointerInput(state.clips, state.selectedClipId, zoomPxPerSec, totalMs) {
                            val handleHitPx = 22.dp.toPx()
                            val rulerBottomPx = 26.dp.toPx()
                            detectHorizontalDragGestures(
                                onDragStart = { startPos ->
                                    val pxPerMs = (zoomPxPerSec * density.density) / 1000f
                                    dragAccumPx = 0f
                                    lastHapticStep = 0
                                    if (startPos.y < rulerBottomPx) {
                                        dragMode = ClipDragMode.SCRUB
                                        dragClipId = null
                                        val ms = (startPos.x / pxPerMs).toLong().coerceIn(0L, totalMs)
                                        onStateChange(state.copy(playheadMs = ms))
                                        return@detectHorizontalDragGestures
                                    }
                                    val sel = state.selectedClip
                                    if (sel != null) {
                                        val sPx = sel.startMs() * pxPerMs
                                        val ePx = sel.endMs() * pxPerMs
                                        when {
                                            abs(startPos.x - sPx) <= handleHitPx -> {
                                                onCommitUndoSnapshot()
                                                dragMode = ClipDragMode.TRIM_START
                                                dragClipId = sel.id
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            abs(startPos.x - ePx) <= handleHitPx -> {
                                                onCommitUndoSnapshot()
                                                dragMode = ClipDragMode.TRIM_END
                                                dragClipId = sel.id
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            startPos.x in sPx..ePx -> {
                                                onCommitUndoSnapshot()
                                                dragMode = ClipDragMode.SHIFT_CLIP
                                                dragClipId = sel.id
                                            }
                                            else -> {
                                                dragMode = ClipDragMode.SCRUB
                                                dragClipId = null
                                            }
                                        }
                                    } else {
                                        dragMode = ClipDragMode.SCRUB
                                        dragClipId = null
                                    }
                                },
                                onDragEnd = {
                                    dragMode = ClipDragMode.NONE
                                    dragClipId = null
                                    dragAccumPx = 0f
                                },
                                onDragCancel = {
                                    dragMode = ClipDragMode.NONE
                                    dragClipId = null
                                    dragAccumPx = 0f
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    val pxPerMs = (zoomPxPerSec * density.density) / 1000f
                                    when (dragMode) {
                                        ClipDragMode.SCRUB -> {
                                            val nextMs = (state.playheadMs + (dragAmount / pxPerMs).roundToInt())
                                                .coerceIn(0L, totalMs)
                                            onStateChange(state.copy(playheadMs = nextMs))
                                        }
                                        ClipDragMode.SHIFT_CLIP -> {
                                            val id = dragClipId ?: return@detectHorizontalDragGestures
                                            dragAccumPx += dragAmount
                                            val stepMs = (dragAccumPx / pxPerMs).toLong()
                                            if (abs(stepMs) >= 10L) {
                                                dragAccumPx -= stepMs * pxPerMs
                                                val next = VocalClipTimelineEngine.shiftClipMs(state, id, stepMs)
                                                val detent = ((next.clips.firstOrNull { it.id == id }?.startMs() ?: 0L) / 250L).toInt()
                                                if (detent != lastHapticStep) {
                                                    lastHapticStep = detent
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                onStateChange(next)
                                            }
                                        }
                                        ClipDragMode.TRIM_START -> {
                                            val id = dragClipId ?: return@detectHorizontalDragGestures
                                            val deltaSamples = ((dragAmount / pxPerMs) * STUDIO_SAMPLE_RATE / 1000f).toInt()
                                            if (deltaSamples != 0) {
                                                onStateChange(VocalClipTimelineEngine.trimEdgeBySamples(state, id, deltaSamples, 0))
                                            }
                                        }
                                        ClipDragMode.TRIM_END -> {
                                            val id = dragClipId ?: return@detectHorizontalDragGestures
                                            val deltaSamples = ((dragAmount / pxPerMs) * STUDIO_SAMPLE_RATE / 1000f).toInt()
                                            if (deltaSamples != 0) {
                                                onStateChange(VocalClipTimelineEngine.trimEdgeBySamples(state, id, 0, deltaSamples))
                                            }
                                        }
                                        ClipDragMode.NONE -> Unit
                                    }
                                }
                            )
                        }
                        .testTag("vocal_clip_timeline_canvas")
                ) {
                    val pxPerMs = (zoomPxPerSec * density.density) / 1000f
                    val rulerH = 26.dp.toPx()
                    val trackTop = rulerH + 6.dp.toPx()
                    val trackH = size.height - trackTop - 8.dp.toPx()

                    // Ruler background + ticks
                    drawRect(color = Color(0xFF1A2030), topLeft = Offset.Zero, size = Size(size.width, rulerH))
                    val secCount = (totalMs / 1000L).toInt() + 1
                    val tickStepSec = if (zoomPxPerSec < 50f) 2 else 1
                    for (s in 0..secCount step tickStepSec) {
                        val x = s * 1000f * pxPerMs
                        drawLine(
                            color = Color.White.copy(alpha = 0.25f),
                            start = Offset(x, rulerH - 8.dp.toPx()),
                            end = Offset(x, rulerH),
                            strokeWidth = 1.dp.toPx()
                        )
                        val lbl = String.format(java.util.Locale.US, "%02d:%02d", s / 60, s % 60)
                        val layout = textMeasurer.measure(
                            text = lbl,
                            style = TextStyle(color = Color.White.copy(alpha = 0.58f), fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                        )
                        drawText(layout, topLeft = Offset(x + 3.dp.toPx(), 4.dp.toPx()))
                        drawLine(
                            color = Color.White.copy(alpha = 0.05f),
                            start = Offset(x, rulerH),
                            end = Offset(x, size.height),
                            strokeWidth = 0.7.dp.toPx()
                        )
                    }

                    // Live marker pins on ruler
                    state.bookmarks.forEach { bm ->
                        val bx = bm.positionMs * pxPerMs
                        drawCircle(color = CeGold, radius = 4.dp.toPx(), center = Offset(bx, rulerH - 5.dp.toPx()))
                        drawLine(
                            color = CeGold.copy(alpha = 0.45f),
                            start = Offset(bx, rulerH),
                            end = Offset(bx, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Clips + Waveforms + Fades + Edge Handles
                    state.clips.forEach { clip ->
                        val x = clip.startMs() * pxPerMs
                        val w = (clip.durationMs() * pxPerMs).coerceAtLeast(10f)
                        val isSel = clip.id == selected?.id
                        val baseCol = when {
                            clip.isMuted -> Color(0xFF2B3242)
                            isSel -> CeAmber
                            clip.reverse -> CePurple
                            else -> CeGreen
                        }
                        drawRoundRect(
                            color = baseCol.copy(alpha = if (clip.isMuted) 0.35f else if (isSel) 0.28f else 0.18f),
                            topLeft = Offset(x, trackTop),
                            size = Size(w, trackH),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )

                        // Waveform bars
                        val bars = waveCache[clip.id] ?: FloatArray(0)
                        if (bars.isNotEmpty() && w > 12f) {
                            val midY = trackTop + trackH * 0.56f
                            val maxHalf = trackH * 0.34f
                            val step = w / bars.size
                            bars.forEachIndexed { idx, amp ->
                                val bx = x + idx * step + step * 0.5f
                                val half = (amp * maxHalf).coerceAtLeast(2f)
                                drawLine(
                                    color = if (clip.isMuted) Color.White.copy(alpha = 0.2f) else baseCol.copy(alpha = 0.92f),
                                    start = Offset(bx, midY - half),
                                    end = Offset(bx, midY + half),
                                    strokeWidth = (step * 0.62f).coerceIn(1.5f, 4.dp.toPx()),
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        // Fade-in & Fade-out ramps
                        val fadeInPx = (clip.fadeInMs * pxPerMs).coerceAtMost(w * 0.45f)
                        if (fadeInPx > 4f) {
                            val p = Path().apply {
                                moveTo(x, trackTop)
                                lineTo(x + fadeInPx, trackTop)
                                lineTo(x, trackTop + trackH * 0.42f)
                                close()
                            }
                            drawPath(p, color = Color.Black.copy(alpha = 0.45f))
                        }
                        val fadeOutPx = (clip.fadeOutMs * pxPerMs).coerceAtMost(w * 0.45f)
                        if (fadeOutPx > 4f) {
                            val p = Path().apply {
                                moveTo(x + w, trackTop)
                                lineTo(x + w - fadeOutPx, trackTop)
                                lineTo(x + w, trackTop + trackH * 0.42f)
                                close()
                            }
                            drawPath(p, color = Color.Black.copy(alpha = 0.45f))
                        }

                        // Outline border + label badge
                        drawRoundRect(
                            color = if (isSel) CeGold else baseCol.copy(alpha = 0.72f),
                            topLeft = Offset(x, trackTop),
                            size = Size(w, trackH),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                            style = Stroke(width = if (isSel) 2.2.dp.toPx() else 1.dp.toPx())
                        )
                        if (w >= 44f) {
                            val tagTxt = buildString {
                                append(clip.label)
                                if (clip.isMuted) append(" (BISU)")
                                if (clip.reverse) append(" ↺")
                            }
                            val layout = textMeasurer.measure(
                                text = tagTxt,
                                style = TextStyle(color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black)
                            )
                            drawText(layout, topLeft = Offset(x + 7.dp.toPx(), trackTop + 4.dp.toPx()))
                        }

                        // Selected clip trim handles (left & right amber grab bars)
                        if (isSel) {
                            val hW = 5.dp.toPx()
                            val hH = trackH * 0.54f
                            val hTop = trackTop + (trackH - hH) / 2f
                            drawRoundRect(
                                color = CeGold,
                                topLeft = Offset(x - hW * 0.3f, hTop),
                                size = Size(hW, hH),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                            drawRoundRect(
                                color = CeGold,
                                topLeft = Offset(x + w - hW * 0.7f, hTop),
                                size = Size(hW, hH),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                        }
                    }

                    // Playhead vertical cursor + diamond top
                    val phX = state.playheadMs * pxPerMs
                    drawLine(
                        color = Color.White,
                        start = Offset(phX, 0f),
                        end = Offset(phX, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                    val headPath = Path().apply {
                        moveTo(phX, rulerH - 1.dp.toPx())
                        lineTo(phX - 6.dp.toPx(), rulerH - 11.dp.toPx())
                        lineTo(phX + 6.dp.toPx(), rulerH - 11.dp.toPx())
                        close()
                    }
                    drawPath(headPath, color = CeRed)
                }
            }

            // Zoom + Marker + Hint row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Geser klip untuk pindah • tarik tepi emas untuk potong",
                    color = Color.White.copy(alpha = 0.58f),
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onAddMarker, modifier = Modifier.testTag("clip_add_marker_btn")) {
                        Icon(Icons.Default.Bookmark, contentDescription = "Tambah penanda", tint = CeGold, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = { zoomPxPerSec = (zoomPxPerSec * 0.76f).coerceIn(32f, 260f) },
                        modifier = Modifier.testTag("clip_zoom_out_btn")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Perkecil timeline", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = { zoomPxPerSec = (zoomPxPerSec * 1.32f).coerceIn(32f, 260f) },
                        modifier = Modifier.testTag("clip_zoom_in_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Perbesar timeline", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    Surface(
                        onClick = {
                            val sec = (totalMs / 1000f).coerceAtLeast(1f)
                            zoomPxPerSec = (320f / sec).coerceIn(28f, 180f)
                        },
                        color = CeCard,
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(0.75.dp, CeCyan.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                            .testTag("clip_fit_btn")
                    ) {
                        Text(
                            "Pas",
                            color = CeCyan,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Primary Clip Action Bar (Essential controls upfront for clarity)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClipActionChip(
                    label = "Belah",
                    icon = Icons.Default.CallSplit,
                    accent = CeAmber,
                    enabled = state.clips.isNotEmpty(),
                    testTag = "clip_split_btn"
                ) {
                    onCommitUndoSnapshot()
                    val (next, ok) = VocalClipTimelineEngine.splitAtMs(state, state.playheadMs)
                    if (ok) {
                        onStateChange(next)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShowMessage("Klip dibelah di ${formatClipTime(state.playheadMs)}.")
                    } else {
                        onShowMessage("Geser garis merah ke tengah klip sebelum Belah.")
                    }
                }
                ClipActionChip(
                    label = "Potong Awal",
                    icon = Icons.Default.ContentCut,
                    accent = CeGold,
                    enabled = selected != null,
                    testTag = "clip_trim_head_btn"
                ) {
                    onCommitUndoSnapshot()
                    val (next, ok) = VocalClipTimelineEngine.trimHeadToPlayhead(state)
                    if (ok) {
                        onStateChange(next)
                        onShowMessage("Bagian awal klip dipotong rapi.")
                    } else {
                        onShowMessage("Letakkan garis merah di dalam klip untuk Potong Awal.")
                    }
                }
                ClipActionChip(
                    label = "Potong Akhir",
                    icon = Icons.Default.ContentCut,
                    accent = CeGold,
                    enabled = selected != null,
                    testTag = "clip_trim_tail_btn"
                ) {
                    onCommitUndoSnapshot()
                    val (next, ok) = VocalClipTimelineEngine.trimTailToPlayhead(state)
                    if (ok) {
                        onStateChange(next)
                        onShowMessage("Bagian akhir klip dipotong rapi.")
                    } else {
                        onShowMessage("Letakkan garis merah di dalam klip untuk Potong Akhir.")
                    }
                }
                ClipActionChip(
                    label = "Rapatkan",
                    icon = Icons.Default.SwapHoriz,
                    accent = CeGreen,
                    enabled = selected != null,
                    testTag = "clip_ripple_btn"
                ) {
                    val id = selected?.id ?: return@ClipActionChip
                    onCommitUndoSnapshot()
                    val (next, ok) = VocalClipTimelineEngine.rippleCloseGap(state, id)
                    if (ok) {
                        onStateChange(next)
                        onShowMessage("Celah kosong sebelum klip dirapatkan.")
                    }
                }
                ClipActionChip(
                    label = "Salin",
                    icon = Icons.Default.ContentCopy,
                    accent = CePurple,
                    enabled = selected != null,
                    testTag = "clip_duplicate_btn"
                ) {
                    val id = selected?.id ?: return@ClipActionChip
                    onCommitUndoSnapshot()
                    onStateChange(VocalClipTimelineEngine.duplicateClip(state, id))
                    onShowMessage("Klip disalin.")
                }
                ClipActionChip(
                    label = "Hapus",
                    icon = Icons.Default.DeleteOutline,
                    accent = CeRed,
                    enabled = selected != null && state.clips.size > 1,
                    testTag = "clip_delete_btn"
                ) {
                    val id = selected?.id ?: return@ClipActionChip
                    onCommitUndoSnapshot()
                    onStateChange(VocalClipTimelineEngine.deleteClip(state, id))
                    onShowMessage("Klip dihapus. Tekan Undo bila ingin mengembalikan.")
                }
                if (state.bookmarks.isNotEmpty()) {
                    ClipActionChip(
                        label = "Belah Penanda (${state.bookmarks.size})",
                        icon = Icons.Default.Bookmark,
                        accent = CeGold,
                        enabled = state.clips.isNotEmpty(),
                        testTag = "clip_split_markers_btn"
                    ) {
                        onCommitUndoSnapshot()
                        val (next, cnt) = VocalClipTimelineEngine.splitAtAllBookmarks(state)
                        if (cnt > 0) {
                            onStateChange(next)
                            onShowMessage("Rekaman otomatis dibelah di $cnt titik penanda!")
                        } else {
                            onShowMessage("Tidak ada titik penanda di tengah klip.")
                        }
                    }
                }
                ClipActionChip(
                    label = if (showMoreTools) "Tutup" else "Lanjutan",
                    icon = if (showMoreTools) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    accent = CeCyan,
                    enabled = true,
                    testTag = "clip_more_tools_toggle"
                ) {
                    showMoreTools = !showMoreTools
                }
            }

            // Collapsible Advanced Clip Tools (Fade, Fine Shift, Normalize, Auto-Trim Silence, Reverse, Reset)
            AnimatedVisibility(visible = showMoreTools) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ClipActionChip(
                        label = "Fade Halus",
                        icon = Icons.Default.AutoFixHigh,
                        accent = CeCyan,
                        enabled = state.clips.isNotEmpty(),
                        testTag = "clip_smooth_fades_btn"
                    ) {
                        onCommitUndoSnapshot()
                        onStateChange(VocalClipTimelineEngine.smoothFadeAllClips(state))
                        onShowMessage("Fade masuk/keluar halus diterapkan ke semua klip (bebas bunyi klik).")
                    }
                    ClipActionChip(
                        label = "◀ 0.1d",
                        icon = Icons.Default.FastRewind,
                        accent = CeCyan,
                        enabled = selected != null,
                        testTag = "clip_shift_left_btn"
                    ) {
                        val id = selected?.id ?: return@ClipActionChip
                        onCommitUndoSnapshot()
                        onStateChange(VocalClipTimelineEngine.shiftClipMs(state, id, -100L))
                    }
                    ClipActionChip(
                        label = "0.1d ▶",
                        icon = Icons.Default.FastForward,
                        accent = CeCyan,
                        enabled = selected != null,
                        testTag = "clip_shift_right_btn"
                    ) {
                        val id = selected?.id ?: return@ClipActionChip
                        onCommitUndoSnapshot()
                        onStateChange(VocalClipTimelineEngine.shiftClipMs(state, id, 100L))
                    }
                    ClipActionChip(
                        label = "Rapat Semua",
                        icon = Icons.Default.SwapHoriz,
                        accent = CeGreen,
                        enabled = state.clips.size > 1,
                        testTag = "clip_pack_all_btn"
                    ) {
                        onCommitUndoSnapshot()
                        val (next, ok) = VocalClipTimelineEngine.ripplePackAll(state)
                        if (ok) {
                            onStateChange(next)
                            onShowMessage("Semua klip disusun rapat tanpa jeda kosong.")
                        }
                    }
                    ClipActionChip(
                        label = if (selected?.isMuted == true) "Bunyikan" else "Bisukan",
                        icon = if (selected?.isMuted == true) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        accent = CeRed,
                        enabled = selected != null,
                        testTag = "clip_mute_btn"
                    ) {
                        val id = selected?.id ?: return@ClipActionChip
                        onCommitUndoSnapshot()
                        onStateChange(VocalClipTimelineEngine.toggleMuteClip(state, id))
                    }
                    ClipActionChip(
                        label = "Normalisasi",
                        icon = Icons.Default.AutoFixHigh,
                        accent = CeGreen,
                        enabled = selected != null,
                        testTag = "clip_normalize_btn"
                    ) {
                        val id = selected?.id ?: return@ClipActionChip
                        onCommitUndoSnapshot()
                        val (next, gain) = VocalClipTimelineEngine.normalizeClipGain(state, id)
                        if (gain != null) {
                            onStateChange(next)
                            onShowMessage("Volume klip dinormalkan ke ${String.format(java.util.Locale.US, "%.2f", gain)}×.")
                        }
                    }
                    ClipActionChip(
                        label = "Potong Hening",
                        icon = Icons.Default.ContentCut,
                        accent = CeGreen,
                        enabled = state.clips.isNotEmpty(),
                        testTag = "clip_auto_trim_silence_btn"
                    ) {
                        onCommitUndoSnapshot()
                        val (next, cnt) = VocalClipTimelineEngine.autoTrimSilence(state)
                        if (cnt > 0) {
                            onStateChange(next)
                            onShowMessage("Bagian hening di $cnt klip dipangkas otomatis!")
                        } else {
                            onShowMessage("Tidak ada bagian hening berlebih pada klip.")
                        }
                    }
                    ClipActionChip(
                        label = if (selected?.reverse == true) "Normal" else "Balik",
                        icon = Icons.Default.Restore,
                        accent = CePurple,
                        enabled = selected != null,
                        testTag = "clip_reverse_btn"
                    ) {
                        val id = selected?.id ?: return@ClipActionChip
                        onCommitUndoSnapshot()
                        onStateChange(VocalClipTimelineEngine.toggleReverseClip(state, id))
                    }
                    ClipActionChip(
                        label = "Reset",
                        icon = Icons.Default.Restore,
                        accent = Color.White,
                        enabled = state.clips.isNotEmpty(),
                        testTag = "clip_reset_btn"
                    ) {
                        onCommitUndoSnapshot()
                        onResetOriginal()
                        onShowMessage("Semua klip dikembalikan ke rekaman awal.")
                    }
                }
            }

            // Per-Clip Gain & Fade Envelope Sliders
            if (selected != null) {
                Surface(
                    color = CeCard,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().border(0.75.dp, CeHairline, RoundedCornerShape(10.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${selected.label} • ${formatClipTime(selected.durationMs())}",
                                color = CeAmber,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                "Vol ${String.format(java.util.Locale.US, "%.2f", selected.gain)}× • Fade ${selected.fadeInMs}/${selected.fadeOutMs}ms",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Vol", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, modifier = Modifier.width(34.dp))
                            Slider(
                                value = selected.gain,
                                onValueChange = {
                                    onStateChange(VocalClipTimelineEngine.updateClipMix(state, selected.id, gain = it))
                                },
                                valueRange = 0.2f..2.5f,
                                colors = SliderDefaults.colors(thumbColor = CeAmber, activeTrackColor = CeAmber),
                                modifier = Modifier.weight(1f).height(28.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("In", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, modifier = Modifier.width(20.dp))
                            Slider(
                                value = selected.fadeInMs.toFloat(),
                                onValueChange = {
                                    onStateChange(VocalClipTimelineEngine.updateClipMix(state, selected.id, fadeInMs = it.roundToInt()))
                                },
                                valueRange = 0f..500f,
                                colors = SliderDefaults.colors(thumbColor = CeGreen, activeTrackColor = CeGreen),
                                modifier = Modifier.weight(1f).height(28.dp)
                            )
                            Text("Out", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, modifier = Modifier.width(26.dp))
                            Slider(
                                value = selected.fadeOutMs.toFloat(),
                                onValueChange = {
                                    onStateChange(VocalClipTimelineEngine.updateClipMix(state, selected.id, fadeOutMs = it.roundToInt()))
                                },
                                valueRange = 0f..500f,
                                colors = SliderDefaults.colors(thumbColor = CeCyan, activeTrackColor = CeCyan),
                                modifier = Modifier.weight(1f).height(28.dp)
                            )
                        }
                    }
                }
            }

            // Apply Edited Live Take back to Active Paused Recording
            if (isLivePausedMode && onApplyLiveToRecorder != null) {
                Surface(
                    onClick = onApplyLiveToRecorder,
                    color = CeGold.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .border(1.1.dp, CeGold, RoundedCornerShape(10.dp))
                        .testTag("clip_apply_live_btn")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            "Terapkan ke Rekaman",
                            color = CeGold,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (enabled) accent.copy(alpha = 0.14f) else CeCard,
        shape = RoundedCornerShape(9.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(
                width = 0.85.dp,
                color = if (enabled) accent.copy(alpha = 0.55f) else CeHairline,
                shape = RoundedCornerShape(9.dp)
            )
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (enabled) accent else Color.White.copy(alpha = 0.3f),
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                color = if (enabled) accent else Color.White.copy(alpha = 0.35f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

private fun formatClipTime(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val sec = safe / 1000L
    val min = sec / 60L
    val remSec = sec % 60L
    val tenths = (safe % 1000L) / 100L
    return String.format(java.util.Locale.US, "%02d:%02d.%d", min, remSec, tenths)
}
