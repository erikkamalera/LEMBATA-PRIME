package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.os.Build
import android.view.TextureView
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.media.applyChromaKeyToBitmap
import androidx.annotation.OptIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import android.net.Uri
import coil.compose.AsyncImage
import com.example.media.EditorClip
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.text.font.FontStyle
import com.example.media.EditorPipBlendMode
import com.example.media.EditorPipMask
import com.example.media.applyKeyframeEasing
import com.example.media.EditorFramePreset
import com.example.media.EditorGridOverlay
import com.example.media.EditorPipOverlay
import com.example.media.EditorSplitTonePreset
import com.example.media.EditorStickerOverlay
import com.example.media.EditorTextOverlay
import com.example.media.EditorTextStyle
import com.example.media.StudioPresets
import com.example.media.StudioProjectState
import com.example.media.buildStudioColorMatrix
import com.example.media.formatStudioTimecode
import com.example.media.toComposeColor
import com.example.ui.components.VideoThumbnailImage
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val StudioAccentBlue = Color(0xFF22E6FF)
private val StudioAccentGold = Color(0xFFFFC857)
private val StudioAccentMagenta = Color(0xFFD83AFF)
private val StudioBgDark = Color(0xFF040720)
private val StudioSurfaceDark = Color(0xFF091347)

private val HEAVY_FX_IDS = setOf(
    "sparkle", "bokeh", "rain", "glitch_rgb", "rgb_wave", "strobe", "neon_edge"
)

@OptIn(UnstableApi::class)
@Composable
internal fun StudioEditorPreviewSection(
    project: StudioProjectState,
    activeClip: EditorClip?,
    player: ExoPlayer?,
    isPlaying: Boolean,
    clipPositionMs: Long,
    globalPositionMs: Long,
    totalDurationMs: Long,
    gridMode: EditorGridOverlay,
    compareOriginal: Boolean,
    isFullscreenPreview: Boolean,
    onToggleGrid: () -> Unit,
    onToggleCompareOriginal: () -> Unit,
    onToggleFullscreenPreview: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrevClip: () -> Unit,
    onNextClip: () -> Unit,
    onToggleMuteClip: () -> Unit,
    onAddClipClick: () -> Unit,
    onSelectText: (String?) -> Unit,
    onMoveText: (String, Float, Float) -> Unit,
    onDeleteText: (String) -> Unit,
    onSelectSticker: (String?) -> Unit,
    onMoveSticker: (String, Float, Float) -> Unit,
    onDeleteSticker: (String) -> Unit,
    onSelectPip: (String?) -> Unit = {},
    onMovePip: (String, Float, Float) -> Unit = { _, _, _ -> },
    onDeletePip: (String) -> Unit = {},
    onOpenRatioTab: () -> Unit,
    enableHeavyFx: Boolean = true,
    modifier: Modifier = Modifier
) {
    val animPhase: Float
    val pulsePhase: Float
    if (isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "studio_fx_clock")
        animPhase = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 2600, easing = LinearEasing), RepeatMode.Restart),
            label = "fx_phase"
        ).value
        pulsePhase = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing), RepeatMode.Reverse),
            label = "pulse_phase"
        ).value
    } else {
        animPhase = 0f
        pulsePhase = 0f
    }

    val effectiveFilterId = activeClip?.filterIdOverride ?: project.filterId
    val colorMatrix = remember(effectiveFilterId, project.filterIntensity, project.adjustments, project.lutPresetId, project.customLutMatrix) {
        buildStudioColorMatrix(effectiveFilterId, project.filterIntensity, project.adjustments, project.lutPresetId, project.customLutMatrix)
    }
    val filterPreset = remember(effectiveFilterId) { StudioPresets.filterById(effectiveFilterId) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioBgDark)
    ) {
        // Preview Canvas Area
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clickable(enabled = true) {
                    onSelectText(null)
                    onSelectSticker(null)
                    onSelectPip(null)
                },
            contentAlignment = Alignment.Center
        ) {
            if (activeClip == null) {
                EmptyStudioCanvas(onAddClipClick = onAddClipClick)
            } else {
                val targetRatio = project.aspectRatio.ratio ?: (16f / 9f)
                val maxW = maxWidth
                val maxH = maxHeight
                val maxAspect = if (maxH.value > 0f) maxW.value / maxH.value else 16f / 9f
                val canvasModifier = if (targetRatio >= maxAspect) {
                    Modifier.fillMaxWidth().aspectRatio(targetRatio)
                } else {
                    Modifier.fillMaxHeight().aspectRatio(targetRatio)
                }

                // Compute live clip animation transforms
                val clipStart = activeClip.trimStartMs
                val clipEnd = activeClip.trimEndMs.coerceAtLeast(clipStart + 400L)
                val elapsed = (clipPositionMs - clipStart).coerceAtLeast(0L)
                val remaining = (clipEnd - clipPositionMs).coerceAtLeast(0L)
                val dur = activeClip.animDurationMs.coerceAtLeast(250L).toFloat()
                val inP = (elapsed / dur).coerceIn(0f, 1f)
                val outP = (1f - (remaining / dur)).coerceIn(0f, 1f)

                val stabZoom = 1f + activeClip.stabilizeLevel.coerceIn(0f, 1f) * 0.14f
                var scaleXMod = project.fitFillScale * activeClip.cropZoom.coerceIn(1f, 2.5f) * stabZoom * (if (activeClip.flipH) -1f else 1f)
                var scaleYMod = project.fitFillScale * activeClip.cropZoom.coerceIn(1f, 2.5f) * stabZoom * (if (activeClip.flipV) -1f else 1f)
                var transX = 0f
                var transY = 0f
                var rot = activeClip.rotationDeg
                var alphaMod = activeClip.opacity.coerceIn(0.1f, 1f)
                var flashWhiteAlpha = 0f

                // Entrance animation
                if (activeClip.animInId != "none" && elapsed < dur.toLong()) {
                    val inv = 1f - inP
                    when (activeClip.animInId) {
                        "in_fade" -> alphaMod *= inP
                        "in_zoom" -> { val s = 0.72f + 0.28f * inP; scaleXMod *= s; scaleYMod *= s; alphaMod *= inP.coerceAtLeast(0.25f) }
                        "in_zoom_out" -> { val s = 1.38f - 0.38f * inP; scaleXMod *= s; scaleYMod *= s; alphaMod *= inP.coerceAtLeast(0.3f) }
                        "in_slide_left" -> transX += -180f * inv
                        "in_slide_right" -> transX += 180f * inv
                        "in_slide_up" -> transY += 160f * inv
                        "in_bounce" -> { val b = 1f + sin(inP * PI).toFloat() * 0.14f; scaleXMod *= b; scaleYMod *= b }
                        "in_spin" -> { rot += -180f * inv; val s = 0.65f + 0.35f * inP; scaleXMod *= s; scaleYMod *= s }
                        "in_flash" -> flashWhiteAlpha = maxOf(flashWhiteAlpha, inv * 0.85f)
                    }
                }
                // Exit animation
                if (activeClip.animOutId != "none" && remaining < dur.toLong()) {
                    when (activeClip.animOutId) {
                        "out_fade" -> alphaMod *= (1f - outP)
                        "out_zoom" -> { val s = 1f + 0.32f * outP; scaleXMod *= s; scaleYMod *= s; alphaMod *= (1f - outP * 0.6f) }
                        "out_slide_left" -> transX += -180f * outP
                        "out_slide_down" -> transY += 160f * outP
                        "out_spin" -> { rot += 160f * outP; alphaMod *= (1f - outP * 0.5f) }
                        "out_flash" -> flashWhiteAlpha = maxOf(flashWhiteAlpha, outP * 0.9f)
                    }
                }
                // Live clip-to-clip transition preview at end of clip
                var transitionBlackAlpha = 0f
                var transitionOceanWipe = 0f
                if (activeClip.transitionToNextId != "none" && project.selectedClipIndex < project.clips.lastIndex) {
                    val trDur = activeClip.transitionDurationMs.coerceIn(200L, 1500L).toFloat()
                    if (remaining < trDur.toLong()) {
                        val trP = (1f - remaining / trDur).coerceIn(0f, 1f)
                        when (activeClip.transitionToNextId) {
                            "fade_black", "dip_black" -> transitionBlackAlpha = trP * 0.95f
                            "flash_white", "flash" -> flashWhiteAlpha = maxOf(flashWhiteAlpha, trP * 0.92f)
                            "dissolve", "crossfade" -> alphaMod *= (1f - trP * 0.72f)
                            "zoom_in", "zoom_blur" -> {
                                val s = 1f + 0.42f * trP
                                scaleXMod *= s; scaleYMod *= s
                                alphaMod *= (1f - trP * 0.55f)
                            }
                            "slide_left" -> transX += -260f * trP
                            "slide_right" -> transX += 260f * trP
                            "ocean_wipe", "wipe" -> transitionOceanWipe = trP
                            else -> transitionBlackAlpha = trP * 0.65f
                        }
                    }
                }
                // Combo animation (active continuously)
                when (activeClip.animComboId) {
                    "combo_ken_burns" -> { val s = 1f + 0.12f * pulsePhase; scaleXMod *= s; scaleYMod *= s }
                    "combo_pulse" -> { val s = 1f + 0.06f * pulsePhase; scaleXMod *= s; scaleYMod *= s }
                    "combo_swing" -> rot += sin(animPhase * 2 * PI).toFloat() * 3.5f
                    "combo_pendulum" -> { rot += sin(animPhase * 2 * PI).toFloat() * 5f; transY += abs(sin(animPhase * 2 * PI).toFloat()) * 6f }
                    "combo_shake" -> {
                        transX += sin(animPhase * 18 * PI).toFloat() * 6f
                        transY += sin(animPhase * 23 * PI).toFloat() * 4f
                    }
                    "combo_drift" -> {
                        transX += sin(animPhase * 2 * PI).toFloat() * 14f
                        val s = 1.06f + 0.03f * pulsePhase
                        scaleXMod *= s; scaleYMod *= s
                    }
                }
                // Keyframe interpolation (smooth Start -> End motion across clip duration with easing)
                if (activeClip.keyframeEnabled) {
                    val rawKfProg = ((clipPositionMs - clipStart).toFloat() / (clipEnd - clipStart).coerceAtLeast(300L).toFloat()).coerceIn(0f, 1f)
                    val kfProg = applyKeyframeEasing(activeClip.kfEasing, rawKfProg)
                    val sKf = activeClip.kfStartScale + (activeClip.kfEndScale - activeClip.kfStartScale) * kfProg
                    scaleXMod *= sKf
                    scaleYMod *= sKf
                    transX += (activeClip.kfStartOffsetX + (activeClip.kfEndOffsetX - activeClip.kfStartOffsetX) * kfProg) * 180f
                    alphaMod *= (activeClip.kfStartAlpha + (activeClip.kfEndAlpha - activeClip.kfStartAlpha) * kfProg)
                }
                // Effect shake cam
                if (!compareOriginal && project.effectId == "shake_cam" && isPlaying) {
                    val amt = 10f * project.effectIntensity
                    transX += sin(animPhase * 28 * PI).toFloat() * amt
                    transY += sin(animPhase * 34 * PI).toFloat() * (amt * 0.7f)
                }

                BoxWithConstraints(
                    modifier = canvasModifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(project.canvasBg.startHex.toComposeColor(), project.canvasBg.endHex.toComposeColor())
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                ) {
                    val boxWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
                    val boxHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

                    // 1. Live video player surface or Freeze Frame still
                    if (activeClip.isFreezeFrame && !activeClip.freezeImagePath.isNullOrBlank()) {
                        val composeColorMatrix = remember(colorMatrix) {
                            androidx.compose.ui.graphics.ColorMatrix(colorMatrix.array)
                        }
                        AsyncImage(
                            model = File(activeClip.freezeImagePath),
                            contentDescription = "Bingkai Beku ${activeClip.name}",
                            contentScale = ContentScale.Fit,
                            colorFilter = if (compareOriginal) null else ColorFilter.colorMatrix(composeColorMatrix),
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scaleXMod
                                    scaleY = scaleYMod
                                    translationX = transX
                                    translationY = transY
                                    rotationZ = rot
                                    alpha = alphaMod.coerceIn(0f, 1f)
                                }
                        )
                    } else if (player != null) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    this.player = player
                                }
                            },
                            update = { view ->
                                if (view.player !== player) view.player = player
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    if (compareOriginal) {
                                        view.setRenderEffect(null)
                                    } else {
                                        val effect = RenderEffect.createColorFilterEffect(
                                            ColorMatrixColorFilter(colorMatrix)
                                        )
                                        view.setRenderEffect(effect)
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scaleXMod
                                    scaleY = scaleYMod
                                    translationX = transX
                                    translationY = transY
                                    rotationZ = rot
                                    alpha = alphaMod.coerceIn(0f, 1f)
                                }
                        )
                    }

                    // 2. Fallback / atmospheric tint blend & Split-Tone grading
                    if (!compareOriginal) {
                        val tintAlpha = ((filterPreset.overlayTintHex ushr 24) and 0xFF).toInt() / 255f
                        if (tintAlpha > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Color(filterPreset.overlayTintHex).copy(
                                            alpha = (tintAlpha * project.filterIntensity * 1.15f).coerceIn(0f, 0.55f)
                                        )
                                    )
                            )
                        }
                        if (project.adjustments.splitTone != EditorSplitTonePreset.NEUTRAL) {
                            val st = project.adjustments.splitTone
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(st.highlightHex.toComposeColor(), st.shadowHex.toComposeColor())
                                        )
                                    )
                            )
                        }
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                            val b = project.adjustments.brightness + project.adjustments.exposure * 0.4f
                            if (b > 0.02f) {
                                Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = (b * 0.42f).coerceAtMost(0.45f))))
                            } else if (b < -0.02f) {
                                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = (-b * 0.5f).coerceAtMost(0.55f))))
                            }
                            val w = project.adjustments.warmth
                            if (abs(w) > 0.04f) {
                                val col = if (w > 0f) Color(0xFFFF9F1C) else Color(0xFF00B4D8)
                                Box(Modifier.fillMaxSize().background(col.copy(alpha = (abs(w) * 0.24f).coerceAtMost(0.28f))))
                            }
                        }
                    }

                    // 3. Visual Effects Canvas (skips heavy particle/glitch FX when thermal/RAM guard is active)
                    val isHeavyFxThrottled = !enableHeavyFx && project.effectId in HEAVY_FX_IDS && !compareOriginal
                    val effectiveEffectId = when {
                        compareOriginal -> "none"
                        isHeavyFxThrottled -> "none"
                        else -> project.effectId
                    }
                    StudioEffectsCanvas(
                        effectId = effectiveEffectId,
                        intensity = project.effectIntensity,
                        phase = animPhase,
                        pulse = pulsePhase,
                        vignette = if (compareOriginal) 0f else project.adjustments.vignette,
                        framePreset = if (compareOriginal) EditorFramePreset.NONE else project.framePreset,
                        flashWhiteAlpha = flashWhiteAlpha,
                        transitionBlackAlpha = transitionBlackAlpha,
                        transitionOceanWipe = transitionOceanWipe
                    )

                    // 3b. Pro Safe-Zone / Rule-of-Thirds Grid Overlay
                    if (gridMode != EditorGridOverlay.OFF) {
                        StudioGridGuideCanvas(gridMode = gridMode)
                    }

                    // 3c. Before / After Badge
                    if (compareOriginal) {
                        Surface(
                            color = StudioAccentGold.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
                        ) {
                            Text(
                                "PREVIEW ASLI (TANPA FILTER)",
                                color = Color.Black,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // 4. Watermark badge
                    if (project.showWatermark && project.watermarkText.isNotBlank()) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.42f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = project.watermarkText,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // 5. Ratio pill indicator top-left
                    Surface(
                        color = Color.Black.copy(alpha = 0.52f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clickable { onOpenRatioTab() }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                project.aspectRatio.label,
                                color = StudioAccentBlue,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (activeClip.isFreezeFrame) {
                                Text(" • FREEZE", color = Color(0xFF00F5D4), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                            } else if (effectiveFilterId != "normal") {
                                Text(" • ${filterPreset.name}", color = StudioAccentGold, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (activeClip.reversePreview) {
                                Text(" • REV", color = StudioAccentMagenta, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            if (isHeavyFxThrottled) {
                                Text(" • FX Hemat", color = StudioAccentGold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }

                    // 5b. Draggable Picture-in-Picture (PiP) Overlay Layers
                    val boxWidthDp = maxWidth
                    project.pipOverlays.forEach { pip ->
                        if (globalPositionMs in pip.startMs..pip.endMs || project.selectedPipId == pip.id) {
                            DraggablePipOverlay(
                                pip = pip,
                                isSelected = project.selectedPipId == pip.id,
                                parentWidthPx = boxWidthPx,
                                parentHeightPx = boxHeightPx,
                                parentWidthDp = boxWidthDp.value,
                                onSelect = { onSelectPip(pip.id) },
                                onMove = { nx, ny -> onMovePip(pip.id, nx, ny) },
                                onDelete = { onDeletePip(pip.id) }
                            )
                        }
                    }

                    // 6. Draggable Stickers (timed visibility)
                    project.stickerOverlays.forEach { st ->
                        if (globalPositionMs in st.startMs..st.endMs || project.selectedStickerId == st.id) {
                            DraggableStickerOverlay(
                                sticker = st,
                                isSelected = project.selectedStickerId == st.id,
                                parentWidthPx = boxWidthPx,
                                parentHeightPx = boxHeightPx,
                                onSelect = { onSelectSticker(st.id) },
                                onMove = { nx, ny -> onMoveSticker(st.id, nx, ny) },
                                onDelete = { onDeleteSticker(st.id) }
                            )
                        }
                    }

                    // 7. Draggable Texts (timed visibility + live CapCut text animations)
                    project.textOverlays.forEach { tx ->
                        if (globalPositionMs in tx.startMs..tx.endMs || project.selectedTextId == tx.id) {
                            DraggableTextOverlay(
                                textOverlay = tx,
                                globalPositionMs = globalPositionMs,
                                pulsePhase = pulsePhase,
                                isSelected = project.selectedTextId == tx.id,
                                parentWidthPx = boxWidthPx,
                                parentHeightPx = boxHeightPx,
                                onSelect = { onSelectText(tx.id) },
                                onMove = { nx, ny -> onMoveText(tx.id, nx, ny) },
                                onDelete = { onDeleteText(tx.id) }
                            )
                        }
                    }

                    // 8. Tap preview center to toggle play/pause subtly when paused
                    if (!isPlaying) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f))
                                .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                                .clickable { onTogglePlay() }
                                .testTag("studio_preview_center_play"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Putar", tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                }
            }
        }

        // Compact Pro Transport Controls Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(StudioSurfaceDark)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.padding(start = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatStudioTimecode(globalPositionMs),
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = " / ${formatStudioTimecode(totalDurationMs)}",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                if (isPlaying) {
                    StudioMiniVuMeter(phase = animPhase)
                }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onPrevClip, enabled = project.selectedClipIndex > 0) {
                Icon(
                    Icons.Default.SkipPrevious,
                    contentDescription = "Klip sebelumnya",
                    tint = if (project.selectedClipIndex > 0) Color.White else Color.Gray,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onTogglePlay,
                enabled = activeClip != null,
                modifier = Modifier.testTag("studio_transport_play")
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (activeClip != null) StudioAccentBlue else Color.DarkGray),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Jeda" else "Putar",
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            IconButton(
                onClick = onNextClip,
                enabled = project.selectedClipIndex < project.clips.lastIndex
            ) {
                Icon(
                    Icons.Default.SkipNext,
                    contentDescription = "Klip berikutnya",
                    tint = if (project.selectedClipIndex < project.clips.lastIndex) Color.White else Color.Gray,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onToggleCompareOriginal, modifier = Modifier.testTag("studio_compare_btn")) {
                Icon(
                    Icons.Default.Compare,
                    contentDescription = "Bandingkan Asli vs Edit",
                    tint = if (compareOriginal) StudioAccentGold else Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = onToggleGrid, modifier = Modifier.testTag("studio_grid_btn")) {
                Icon(
                    Icons.Default.GridOn,
                    contentDescription = "Grid & Safe Zone",
                    tint = if (gridMode != EditorGridOverlay.OFF) StudioAccentBlue else Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onToggleMuteClip, enabled = activeClip != null) {
                Icon(
                    if (activeClip?.isMuted == true) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                    contentDescription = "Bisu audio klip",
                    tint = if (activeClip?.isMuted == true) Color(0xFFFF595E) else Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onToggleFullscreenPreview, modifier = Modifier.testTag("studio_fullscreen_preview_btn")) {
                Icon(
                    if (isFullscreenPreview) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                    contentDescription = "Layar penuh preview",
                    tint = if (isFullscreenPreview) StudioAccentGold else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyStudioCanvas(onAddClipClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioSurfaceDark,
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
            .border(1.dp, StudioAccentBlue.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(StudioAccentBlue.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = StudioAccentBlue, modifier = Modifier.size(28.dp))
            }
            Text("Editor Video", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Tambahkan video atau klip pertama untuk mulai mengedit dengan filter, animasi, efek, teks, dan multi-track timeline.",
                color = Color(0xFF94A3B8),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onAddClipClick,
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccentBlue, contentColor = Color.Black),
                modifier = Modifier.height(48.dp).testTag("studio_empty_add_clip")
            ) {
                Text("+ Proyek Baru / Tambah Klip", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StudioEffectsCanvas(
    effectId: String,
    intensity: Float,
    phase: Float,
    pulse: Float,
    vignette: Float,
    framePreset: EditorFramePreset,
    flashWhiteAlpha: Float,
    transitionBlackAlpha: Float = 0f,
    transitionOceanWipe: Float = 0f
) {
    val k = intensity.coerceIn(0f, 1f)
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Visual FX overlays
        when (effectId) {
            "light_leak" -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFFF9F1C).copy(alpha = 0.45f * k), Color(0xFFFF595E).copy(alpha = 0.18f * k), Color.Transparent),
                        center = Offset(w * (0.1f + 0.25f * pulse), h * 0.22f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * (0.1f + 0.25f * pulse), h * 0.22f)
                )
            }
            "vhs" -> {
                val lineStep = 6.dp.toPx()
                var y = (phase * lineStep * 4) % lineStep
                while (y < h) {
                    drawLine(
                        Color.Black.copy(alpha = 0.24f * k),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.5f
                    )
                    y += lineStep
                }
                val barY = h * phase
                drawRect(Color.White.copy(alpha = 0.14f * k), Offset(0f, barY), Size(w, 8.dp.toPx()))
            }
            "glitch_rgb" -> {
                val barH = 6.dp.toPx()
                val rand = Random((phase * 20).toInt())
                repeat(4) {
                    val y = rand.nextFloat() * h
                    drawRect(
                        color = if (it % 2 == 0) Color(0xFF00F5D4).copy(alpha = 0.32f * k) else Color(0xFFFF006E).copy(alpha = 0.28f * k),
                        topLeft = Offset(0f, y),
                        size = Size(w, barH * (1f + rand.nextFloat() * 2f))
                    )
                }
            }
            "film_grain" -> {
                val rand = Random((phase * 30).toInt())
                repeat(90) {
                    drawCircle(
                        color = if (it % 2 == 0) Color.White.copy(alpha = 0.22f * k) else Color.Black.copy(alpha = 0.22f * k),
                        radius = 1.6f,
                        center = Offset(rand.nextFloat() * w, rand.nextFloat() * h)
                    )
                }
            }
            "sparkle" -> {
                val rand = Random(42)
                repeat(18) {
                    val cx = rand.nextFloat() * w
                    val cy = (rand.nextFloat() * h + phase * h * 0.25f) % h
                    val r = (3f + rand.nextFloat() * 6f) * (0.4f + 0.6f * abs(sin((phase + it * 0.13f) * PI).toFloat()))
                    drawCircle(Color(0xFFFFD166).copy(alpha = 0.68f * k), radius = r, center = Offset(cx, cy))
                }
            }
            "bokeh" -> {
                val rand = Random(99)
                repeat(10) {
                    val cx = rand.nextFloat() * w
                    val cy = rand.nextFloat() * h
                    val r = (18f + rand.nextFloat() * 32f)
                    drawCircle(
                        Color(0xFF72EFDD).copy(alpha = (0.14f + 0.08f * pulse) * k),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                }
            }
            "rain" -> {
                val rand = Random(12)
                repeat(28) {
                    val x = rand.nextFloat() * w
                    val y = (rand.nextFloat() * h + phase * h * 2.2f) % h
                    drawLine(
                        Color(0xFFB3E5FC).copy(alpha = 0.42f * k),
                        start = Offset(x, y),
                        end = Offset(x - 6f, y + 26f),
                        strokeWidth = 1.8f
                    )
                }
            }
            "ocean_mist" -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xFF00B4D8).copy(alpha = 0.34f * k))
                    )
                )
            }
            "neon_edge" -> {
                val stroke = 4.dp.toPx() * (0.7f + 0.6f * pulse)
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(Color(0xFFD500F9), Color(0xFF00E5FF))),
                    topLeft = Offset(stroke, stroke),
                    size = Size(w - stroke * 2, h - stroke * 2),
                    cornerRadius = CornerRadius(18f, 18f),
                    style = Stroke(width = stroke),
                    alpha = 0.78f * k
                )
            }
            "warm_haze" -> {
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFFFB703).copy(alpha = 0.25f * k), Color(0xFFFB8500).copy(alpha = 0.14f * k))
                    )
                )
            }
            "strobe" -> {
                val a = if (sin(phase * 16 * PI) > 0.85) 0.45f * k else 0f
                if (a > 0f) drawRect(Color.White.copy(alpha = a))
            }
            "crt_glow" -> {
                val step = 5.dp.toPx()
                var yy = 0f
                while (yy < h) {
                    drawLine(Color(0xFF1A0033).copy(alpha = 0.28f * k), Offset(0f, yy), Offset(w, yy), strokeWidth = 1.6f)
                    yy += step
                }
                drawRect(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF22E6FF).copy(alpha = 0.16f * k), Color(0xFFD83AFF).copy(alpha = 0.18f * k)),
                        center = Offset(w / 2f, h / 2f),
                        radius = maxOf(w, h) * 0.68f
                    )
                )
            }
            "lens_flare" -> {
                val cx = w * (0.22f + 0.56f * pulse)
                val cy = h * 0.26f
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.72f * k), Color(0xFF22E6FF).copy(alpha = 0.34f * k), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = w * 0.28f
                    ),
                    radius = w * 0.28f,
                    center = Offset(cx, cy)
                )
                drawLine(
                    brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f * k), Color.Transparent)),
                    start = Offset(0f, cy),
                    end = Offset(w, cy),
                    strokeWidth = 3.dp.toPx()
                )
                drawCircle(Color(0xFFD83AFF).copy(alpha = 0.22f * k), radius = w * 0.08f, center = Offset(w - cx, h * 0.72f))
            }
            "rgb_wave" -> {
                val waveH = h * (0.14f + 0.06f * pulse)
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF22E6FF).copy(alpha = 0.26f * k), Color.Transparent, Color(0xFFD83AFF).copy(alpha = 0.28f * k))
                    )
                )
                val barY = (phase * h) % h
                drawRect(Color(0xFF22E6FF).copy(alpha = 0.22f * k), Offset(0f, barY), Size(w, waveH * 0.3f))
                drawRect(Color(0xFFD83AFF).copy(alpha = 0.22f * k), Offset(0f, (barY + waveH * 0.3f) % h), Size(w, waveH * 0.22f))
            }
            "mirror_split" -> {
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF22E6FF).copy(alpha = 0.24f * k), Color.Transparent, Color(0xFFD83AFF).copy(alpha = 0.26f * k))
                    )
                )
                drawLine(
                    Color.White.copy(alpha = 0.65f * k),
                    start = Offset(w / 2f, 0f),
                    end = Offset(w / 2f, h),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        // Vignette
        if (vignette > 0.01f) {
            drawRect(
                brush = Brush.radialGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = (vignette * 0.78f).coerceIn(0f, 0.85f))),
                    center = Offset(w / 2f, h / 2f),
                    radius = maxOf(w, h) * 0.72f
                )
            )
        }

        // Transition / Animation flash, dip-to-black & ocean wipe overlays
        if (flashWhiteAlpha > 0.01f) {
            drawRect(Color.White.copy(alpha = flashWhiteAlpha.coerceIn(0f, 1f)))
        }
        if (transitionBlackAlpha > 0.01f) {
            drawRect(Color.Black.copy(alpha = transitionBlackAlpha.coerceIn(0f, 1f)))
        }
        if (transitionOceanWipe > 0.01f) {
            val wipeW = w * transitionOceanWipe.coerceIn(0f, 1f)
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF0077B6), Color(0xFF00B4D8), Color(0xFF90E0EF))
                ),
                topLeft = Offset.Zero,
                size = Size(wipeW, h)
            )
        }

        // Frame Overlays
        when (framePreset) {
            EditorFramePreset.NONE -> Unit
            EditorFramePreset.CINEMA_BARS -> {
                val barH = h * 0.11f
                drawRect(Color.Black, Offset.Zero, Size(w, barH))
                drawRect(Color.Black, Offset(0f, h - barH), Size(w, barH))
            }
            EditorFramePreset.POLAROID -> {
                val side = minOf(w, h) * 0.04f
                val bottom = h * 0.14f
                drawRect(Color.White, Offset.Zero, Size(w, side))
                drawRect(Color.White, Offset.Zero, Size(side, h))
                drawRect(Color.White, Offset(w - side, 0f), Size(side, h))
                drawRect(Color.White, Offset(0f, h - bottom), Size(w, bottom))
            }
            EditorFramePreset.FILM_STRIP -> {
                val barW = w * 0.06f
                drawRect(Color.Black, Offset.Zero, Size(barW, h))
                drawRect(Color.Black, Offset(w - barW, 0f), Size(barW, h))
                val step = h / 8f
                for (i in 0..7) {
                    val yy = i * step + step * 0.25f
                    drawRoundRect(Color.White.copy(alpha = 0.82f), Offset(barW * 0.25f, yy), Size(barW * 0.5f, step * 0.45f), CornerRadius(3f, 3f))
                    drawRoundRect(Color.White.copy(alpha = 0.82f), Offset(w - barW * 0.75f, yy), Size(barW * 0.5f, step * 0.45f), CornerRadius(3f, 3f))
                }
            }
            EditorFramePreset.GOLD_FRAME -> {
                drawRect(
                    color = Color(0xFFE6BE53),
                    topLeft = Offset(6f, 6f),
                    size = Size(w - 12f, h - 12f),
                    style = Stroke(width = 5.dp.toPx())
                )
            }
            EditorFramePreset.NEON_FRAME -> {
                drawRoundRect(
                    color = Color(0xFF00E5FF),
                    topLeft = Offset(6f, 6f),
                    size = Size(w - 12f, h - 12f),
                    cornerRadius = CornerRadius(18f, 18f),
                    style = Stroke(width = 4.dp.toPx())
                )
            }
            EditorFramePreset.SOFT_ROUND -> {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.72f),
                    topLeft = Offset(5f, 5f),
                    size = Size(w - 10f, h - 10f),
                    cornerRadius = CornerRadius(20f, 20f),
                    style = Stroke(width = 4.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun DraggablePipOverlay(
    pip: EditorPipOverlay,
    isSelected: Boolean,
    parentWidthPx: Float,
    parentHeightPx: Float,
    parentWidthDp: Float,
    onSelect: () -> Unit,
    onMove: (Float, Float) -> Unit,
    onDelete: () -> Unit
) {
    val pipW = (parentWidthDp * pip.scale.coerceIn(0.18f, 0.85f)).coerceIn(56f, 260f)
    val pipH = (pipW * 0.62f).coerceIn(40f, 180f)
    val density = LocalDensity.current
    val halfW = with(density) { (pipW.dp / 2f).toPx() }
    val halfH = with(density) { (pipH.dp / 2f).toPx() }
    val offsetX = (pip.xFraction * parentWidthPx - halfW).roundToInt()
    val offsetY = (pip.yFraction * parentHeightPx - halfH).roundToInt()

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .pointerInput(pip.id, parentWidthPx, parentHeightPx) {
                detectDragGestures(
                    onDragStart = { onSelect() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (parentWidthPx > 1f && parentHeightPx > 1f) {
                            val nx = (pip.xFraction + dragAmount.x / parentWidthPx).coerceIn(0.1f, 0.9f)
                            val ny = (pip.yFraction + dragAmount.y / parentHeightPx).coerceIn(0.1f, 0.9f)
                            onMove(nx, ny)
                        }
                    }
                )
            }
            .clickable { onSelect() }
    ) {
        val shape = when (pip.maskShape) {
            EditorPipMask.ROUNDED -> RoundedCornerShape(pip.cornerRadiusDp.dp)
            EditorPipMask.CIRCLE -> CircleShape
            EditorPipMask.CAPSULE -> RoundedCornerShape(99.dp)
            EditorPipMask.DIAMOND -> GenericShape { sz, _ ->
                moveTo(sz.width / 2f, 0f)
                lineTo(sz.width, sz.height / 2f)
                lineTo(sz.width / 2f, sz.height)
                lineTo(0f, sz.height / 2f)
                close()
            }
            EditorPipMask.SPLIT_HALF -> GenericShape { sz, _ ->
                moveTo(0f, 0f)
                lineTo(sz.width * 0.68f, 0f)
                lineTo(sz.width, sz.height)
                lineTo(0f, sz.height)
                close()
            }
        }
        val blendFilter = when (pip.blendMode) {
            EditorPipBlendMode.NORMAL -> null
            EditorPipBlendMode.SCREEN -> ColorFilter.tint(Color(0x5522E6FF), BlendMode.Screen)
            EditorPipBlendMode.MULTIPLY -> ColorFilter.tint(Color(0xAA4050B0), BlendMode.Multiply)
        }
        val ctx = LocalContext.current
        var keyedImage by remember(pip.uri, pip.chromaEnabled, pip.chromaSensitivity, pip.chromaColor, pip.isVideo) {
            mutableStateOf<ImageBitmap?>(null)
        }
        LaunchedEffect(pip.uri, pip.chromaEnabled, pip.chromaSensitivity, pip.chromaColor, pip.isVideo) {
            if (!pip.isVideo && pip.chromaEnabled) {
                keyedImage = withContext(Dispatchers.Default) {
                    runCatching {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        ctx.contentResolver.openInputStream(Uri.parse(pip.uri))?.use {
                            BitmapFactory.decodeStream(it, null, bounds)
                        }
                        var sample = 1
                        while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > 480) {
                            sample *= 2
                        }
                        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                        val raw = ctx.contentResolver.openInputStream(Uri.parse(pip.uri))?.use {
                            BitmapFactory.decodeStream(it, null, opts)
                        } ?: return@runCatching null
                        val keyed = applyChromaKeyToBitmap(raw, pip.chromaColor, pip.chromaSensitivity)
                        if (keyed !== raw) raw.recycle()
                        keyed.asImageBitmap()
                    }.getOrNull()
                }
            } else {
                keyedImage = null
            }
        }
        val useRealKeyedBitmap = keyedImage != null
        Box(
            modifier = Modifier
                .width(pipW.dp)
                .height(pipH.dp)
                .graphicsLayer {
                    rotationZ = pip.rotationDeg
                    alpha = pip.opacity.coerceIn(0.18f, 1f)
                }
                .shadow(if (useRealKeyedBitmap) 0.dp else 6.dp, shape)
                .clip(shape)
                .background(if (pip.chromaEnabled && !pip.isVideo) Color.Transparent else Color(0xFF091347))
                .border(
                    width = if (isSelected) 2.dp else if (useRealKeyedBitmap) 0.dp else 1.2.dp,
                    color = if (isSelected) StudioAccentBlue else if (pip.chromaEnabled) Color(0xFF00F5D4) else pip.borderColorHex.toComposeColor().copy(alpha = 0.85f),
                    shape = shape
                )
        ) {
            if (pip.isVideo) {
                VideoThumbnailImage(
                    videoUri = pip.uri,
                    contentDescription = "PiP ${pip.name}",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else if (keyedImage != null) {
                val safeKeyed = keyedImage
                if (safeKeyed != null) {
                    androidx.compose.foundation.Image(
                        bitmap = safeKeyed,
                        contentDescription = "PiP Chroma Key ${pip.name}",
                        colorFilter = blendFilter,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
            } else {
                AsyncImage(
                    model = Uri.parse(pip.uri),
                    contentDescription = "PiP ${pip.name}",
                    colorFilter = blendFilter,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            if (pip.isVideo || pip.chromaEnabled || pip.blendMode != EditorPipBlendMode.NORMAL) {
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.align(Alignment.BottomStart).padding(3.dp)
                ) {
                    Text(
                        buildString {
                            append(if (pip.isVideo) "PiP" else "IMG")
                            if (pip.chromaEnabled) append(" • CK ${pip.chromaColor.label}")
                            if (pip.blendMode != EditorPipBlendMode.NORMAL) append(" • ${pip.blendMode.label.take(3).uppercase()}")
                        },
                        color = if (pip.chromaEnabled) Color(0xFF00F5D4) else StudioAccentBlue,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 8.dp, y = (-8).dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE53935))
                    .clickable { onDelete() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, contentDescription = "Hapus PiP", tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
    }
}

@Composable
private fun DraggableTextOverlay(
    textOverlay: EditorTextOverlay,
    globalPositionMs: Long,
    pulsePhase: Float,
    isSelected: Boolean,
    parentWidthPx: Float,
    parentHeightPx: Float,
    onSelect: () -> Unit,
    onMove: (Float, Float) -> Unit,
    onDelete: () -> Unit
) {
    val offsetX = (textOverlay.xFraction * parentWidthPx).roundToInt()
    val offsetY = (textOverlay.yFraction * parentHeightPx).roundToInt()

    // Live animation progress inside text visibility window
    val elapsed = (globalPositionMs - textOverlay.startMs).coerceAtLeast(0L)
    val p = (elapsed / 700f).coerceIn(0f, 1f)
    var animAlpha = 1f
    var animScale = 1f
    var animTransY = 0f
    var displayedText = textOverlay.text
    when (textOverlay.animId) {
        "in_fade" -> { animAlpha = if (isSelected && elapsed < 100L) 1f else p.coerceAtLeast(0.25f) }
        "in_slide_up" -> {
            val inv = 1f - p
            animTransY = if (isSelected && elapsed < 100L) 0f else inv * 56f
            animAlpha = p.coerceAtLeast(0.35f)
        }
        "in_pop" -> {
            animScale = if (isSelected && elapsed < 100L) 1f else (0.58f + 0.42f * p + sin(p * PI).toFloat() * 0.14f)
        }
        "in_bounce" -> {
            animTransY = if (isSelected && elapsed < 100L) 0f else -abs(sin(p * PI * 2.0).toFloat()) * (1f - p) * 28f
            animScale = 0.88f + 0.12f * p
        }
        "in_typewriter" -> {
            if (!isSelected && elapsed < 1100L && textOverlay.text.isNotEmpty()) {
                val frac = (elapsed / 1000f).coerceIn(0.08f, 1f)
                val chars = (textOverlay.text.length * frac).roundToInt().coerceIn(1, textOverlay.text.length)
                displayedText = textOverlay.text.take(chars)
            }
        }
        "in_glow" -> {
            animScale = 1f + 0.035f * pulsePhase
        }
    }

    // Exit animation near endMs
    val remainingMs = (textOverlay.endMs - globalPositionMs).coerceAtLeast(0L)
    if (!isSelected && textOverlay.animOutId != "none" && remainingMs < 600L) {
        val outP = (1f - remainingMs / 600f).coerceIn(0f, 1f)
        when (textOverlay.animOutId) {
            "out_fade" -> animAlpha *= (1f - outP)
            "out_slide_down" -> { animTransY += outP * 54f; animAlpha *= (1f - outP * 0.7f) }
            "out_zoom" -> { animScale *= (1f + outP * 0.35f); animAlpha *= (1f - outP * 0.7f) }
        }
    }

    val bgAlpha = textOverlay.backgroundAlpha.coerceIn(0f, 1f)
    val bgColor = when (textOverlay.style) {
        EditorTextStyle.PILL_DARK -> textOverlay.bgHex.toComposeColor().copy(alpha = bgAlpha)
        EditorTextStyle.PILL_OCEAN -> Color(0xFF0A4DA2).copy(alpha = bgAlpha)
        EditorTextStyle.PILL_GOLD -> Color(0xFFC59B27).copy(alpha = bgAlpha)
        else -> Color.Transparent
    }
    val shadow = when {
        textOverlay.hasStroke -> Shadow(textOverlay.strokeColorHex.toComposeColor(), Offset(0f, 0f), 10f)
        textOverlay.animId == "in_glow" -> Shadow(Color(0xFF22E6FF).copy(alpha = 0.65f + 0.35f * pulsePhase), Offset.Zero, 18f)
        textOverlay.style == EditorTextStyle.OUTLINE || textOverlay.style == EditorTextStyle.CINEMA -> Shadow(Color.Black, Offset(0f, 2f), 8f)
        textOverlay.style == EditorTextStyle.NEON -> Shadow(Color(0xFF22E6FF), Offset.Zero, 16f)
        else -> null
    }
    val fontFamily = when (textOverlay.style) {
        EditorTextStyle.TYPEWRITER -> FontFamily.Monospace
        EditorTextStyle.CINEMA -> FontFamily.Serif
        else -> FontFamily.SansSerif
    }

    Box(
        modifier = Modifier
            .offset { IntOffset((offsetX - 80).coerceAtLeast(-20), (offsetY - 26).coerceAtLeast(-10)) }
            .pointerInput(textOverlay.id, parentWidthPx, parentHeightPx) {
                detectDragGestures(
                    onDragStart = { onSelect() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (parentWidthPx > 1f && parentHeightPx > 1f) {
                            val nx = (textOverlay.xFraction + dragAmount.x / parentWidthPx).coerceIn(0.08f, 0.92f)
                            val ny = (textOverlay.yFraction + dragAmount.y / parentHeightPx).coerceIn(0.08f, 0.92f)
                            onMove(nx, ny)
                        }
                    }
                )
            }
            .clickable { onSelect() }
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = animScale
                    scaleY = animScale
                    translationY = animTransY
                    rotationZ = textOverlay.rotationDeg
                    alpha = (textOverlay.opacity * animAlpha).coerceIn(0.05f, 1f)
                }
                .clip(RoundedCornerShape(8.dp))
                .background(bgColor)
                .then(
                    if (isSelected) Modifier.border(1.5.dp, StudioAccentBlue, RoundedCornerShape(8.dp))
                    else if (textOverlay.hasStroke && bgColor == Color.Transparent) Modifier
                    else Modifier
                )
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            if (textOverlay.hasStroke) {
                Text(
                    text = displayedText,
                    color = textOverlay.strokeColorHex.toComposeColor(),
                    style = TextStyle(
                        fontSize = textOverlay.fontSizeSp.sp,
                        fontWeight = if (textOverlay.isBold) FontWeight.ExtraBold else FontWeight.Medium,
                        fontStyle = if (textOverlay.isItalic) FontStyle.Italic else FontStyle.Normal,
                        fontFamily = fontFamily,
                        drawStyle = Stroke(width = 5f),
                        letterSpacing = if (textOverlay.style == EditorTextStyle.CINEMA) 2.2.sp else textOverlay.letterSpacingSp.sp
                    ),
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = displayedText,
                color = textOverlay.colorHex.toComposeColor(),
                style = TextStyle(
                    fontSize = textOverlay.fontSizeSp.sp,
                    fontWeight = if (textOverlay.isBold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (textOverlay.isItalic) FontStyle.Italic else FontStyle.Normal,
                    fontFamily = fontFamily,
                    shadow = shadow,
                    letterSpacing = if (textOverlay.style == EditorTextStyle.CINEMA) 2.2.sp else textOverlay.letterSpacingSp.sp
                ),
                textAlign = TextAlign.Center
            )
        }
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 8.dp, y = (-8).dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE53935))
                    .clickable { onDelete() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, contentDescription = "Hapus teks", tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
    }
}

@Composable
private fun DraggableStickerOverlay(
    sticker: EditorStickerOverlay,
    isSelected: Boolean,
    parentWidthPx: Float,
    parentHeightPx: Float,
    onSelect: () -> Unit,
    onMove: (Float, Float) -> Unit,
    onDelete: () -> Unit
) {
    val offsetX = (sticker.xFraction * parentWidthPx).roundToInt()
    val offsetY = (sticker.yFraction * parentHeightPx).roundToInt()

    Box(
        modifier = Modifier
            .offset { IntOffset((offsetX - 36).coerceAtLeast(-16), (offsetY - 26).coerceAtLeast(-16)) }
            .pointerInput(sticker.id, parentWidthPx, parentHeightPx) {
                detectDragGestures(
                    onDragStart = { onSelect() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (parentWidthPx > 1f && parentHeightPx > 1f) {
                            val nx = (sticker.xFraction + dragAmount.x / parentWidthPx).coerceIn(0.06f, 0.94f)
                            val ny = (sticker.yFraction + dragAmount.y / parentHeightPx).coerceIn(0.06f, 0.94f)
                            onMove(nx, ny)
                        }
                    }
                )
            }
            .clickable { onSelect() }
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = sticker.scale * (if (sticker.flipH) -1f else 1f)
                    scaleY = sticker.scale
                    rotationZ = sticker.rotationDeg
                    alpha = sticker.opacity.coerceIn(0.1f, 1f)
                }
                .then(
                    if (isSelected) Modifier.border(1.5.dp, StudioAccentGold, RoundedCornerShape(10.dp)).padding(2.dp)
                    else Modifier
                )
        ) {
            if (sticker.isBadge) {
                Surface(
                    color = sticker.badgeBgHex.toComposeColor(),
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.shadow(4.dp, RoundedCornerShape(99.dp))
                ) {
                    Text(
                        sticker.content,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            } else {
                Text(sticker.content, fontSize = 34.sp)
            }
        }
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 8.dp, y = (-8).dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE53935))
                    .clickable { onDelete() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, contentDescription = "Hapus stiker", tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
    }
}

@Composable
private fun StudioGridGuideCanvas(gridMode: EditorGridOverlay) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val lineCol = Color.White.copy(alpha = 0.42f)
        val stroke = 1.dp.toPx()
        when (gridMode) {
            EditorGridOverlay.OFF -> Unit
            EditorGridOverlay.THIRDS -> {
                drawLine(lineCol, Offset(w / 3f, 0f), Offset(w / 3f, h), stroke)
                drawLine(lineCol, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), stroke)
                drawLine(lineCol, Offset(0f, h / 3f), Offset(w, h / 3f), stroke)
                drawLine(lineCol, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), stroke)
            }
            EditorGridOverlay.REELS_SAFE -> {
                val safeCol = Color(0xFFFFC857).copy(alpha = 0.55f)
                val padX = w * 0.08f
                val topY = h * 0.12f
                val botY = h * 0.22f
                drawRect(
                    color = safeCol,
                    topLeft = Offset(padX, topY),
                    size = Size(w - padX * 2f, h - topY - botY),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
            EditorGridOverlay.CENTER -> {
                drawLine(lineCol, Offset(w / 2f, 0f), Offset(w / 2f, h), stroke)
                drawLine(lineCol, Offset(0f, h / 2f), Offset(w, h / 2f), stroke)
                drawCircle(lineCol, radius = 14.dp.toPx(), center = Offset(w / 2f, h / 2f), style = Stroke(width = stroke))
            }
        }
    }
}

@Composable
private fun StudioMiniVuMeter(phase: Float) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(6.dp).padding(top = 1.dp)
    ) {
        val barCount = 10
        for (i in 0 until barCount) {
            val active = abs(sin((phase * 14f) + i * 0.7f)) > 0.32f
            val col = when {
                i >= 8 -> Color(0xFFFF595E)
                i >= 6 -> Color(0xFFFFC857)
                else -> Color(0xFF06D6A0)
            }
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (active) col else Color.White.copy(alpha = 0.15f))
            )
        }
    }
}

