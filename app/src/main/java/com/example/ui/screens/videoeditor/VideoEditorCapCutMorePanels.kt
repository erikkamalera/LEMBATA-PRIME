package com.example.ui.screens.videoeditor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CropRotate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.EditorAspectRatio
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun CapCutTransitionQuickPanel(
    seamIndex: Int,
    clipCount: Int,
    currentTransition: String,
    durationMs: Long,
    onSelectTransition: (String) -> Unit,
    onChangeDurationMs: (Long) -> Unit,
    onApplyAll: () -> Unit,
    onDone: () -> Unit
) {
    val safeSeam = seamIndex.coerceIn(0, (clipCount - 2).coerceAtLeast(0))
    val categories = listOf("Semua", "Dasar", "Kamera", "Efek")
    var selectedCategory by remember { mutableStateOf("Semua") }
    val filteredTransitions = remember(selectedCategory) {
        when (selectedCategory) {
            "Dasar" -> listOf("Cut", "Crossfade", "Black Dip", "Flash White")
            "Kamera" -> listOf("Slide Left", "Slide Up", "Zoom In", "Spin Blur")
            "Efek" -> listOf("Glitch Wipe", "Flash White", "Spin Blur")
            else -> VideoEditorCatalogs.TRANSITIONS
        }
    }

    CapCutQuickPanelShell(
        icon = Icons.Default.CompareArrows,
        title = "Transisi #${safeSeam + 1}→${safeSeam + 2}",
        badge = "$currentTransition • ${String.format(Locale.US, "%.1fd", durationMs / 1000f)}",
        tint = CapCutPalette.Accent,
        testTag = "ve_quick_transition_panel",
        doneTag = "ve_quick_transition_done",
        doneDescription = "Selesai pilih transisi",
        onDone = onDone
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            categories.forEach { cat ->
                CapCutInlineChip(
                    label = cat,
                    selected = selectedCategory == cat,
                    tint = Color(0xFFF5B942)
                ) { selectedCategory = cat }
            }
            if (clipCount > 2) {
                Surface(
                    onClick = onApplyAll,
                    color = CapCutPalette.Accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(0.8.dp, CapCutPalette.Accent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        .testTag("ve_transition_apply_all_btn")
                ) {
                    Text(
                        text = "Terapkan Semua",
                        color = CapCutPalette.Accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            filteredTransitions.forEach { tr ->
                CapCutInlineChip(
                    label = tr,
                    selected = currentTransition == tr,
                    tint = CapCutPalette.Accent
                ) { onSelectTransition(tr) }
            }
        }
        CapCutInlineSlider(
            label = "Durasi Transisi",
            valueLabel = String.format(Locale.US, "%.1f dtk", durationMs / 1000f),
            value = durationMs.toFloat(),
            range = 200f..2000f,
            tint = CapCutPalette.Accent,
            onValueChange = { onChangeDurationMs(((it / 100f).toInt() * 100L).coerceIn(200L, 2000L)) }
        )
    }
}

@Composable
internal fun CapCutTransformQuickPanel(
    clip: VideoStudioClip,
    onUpdateClip: ((VideoStudioClip) -> VideoStudioClip) -> Unit,
    onDone: () -> Unit
) {
    CapCutQuickPanelShell(
        icon = Icons.Default.CropRotate,
        title = "Ubah & Potong",
        badge = "${String.format(Locale.US, "%.2f", clip.cropZoom)}× • ${clip.rotationDeg}°",
        tint = CapCutPalette.Accent,
        testTag = "ve_quick_transform_panel",
        doneTag = "ve_quick_transform_done",
        doneDescription = "Selesai atur posisi klip",
        onDone = onDone
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CapCutInlineChip(
                label = "Putar 90°",
                selected = clip.rotationDeg != 0,
                tint = CapCutPalette.Accent,
                icon = Icons.Default.RotateRight
            ) { onUpdateClip { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) } }
            CapCutInlineChip(
                label = "Balik H",
                selected = clip.flipH,
                tint = CapCutPalette.Accent,
                icon = Icons.Default.Flip
            ) { onUpdateClip { it.copy(flipH = !it.flipH) } }
            CapCutInlineChip(
                label = "Balik V",
                selected = clip.flipV,
                tint = CapCutPalette.Accent
            ) { onUpdateClip { it.copy(flipV = !it.flipV) } }
            CapCutInlineChip(
                label = "Reset",
                selected = false,
                tint = Color(0xFFF5B942),
                icon = Icons.Default.Refresh
            ) {
                onUpdateClip {
                    it.copy(cropZoom = 1f, rotationDeg = 0, fineRotationDeg = 0f, flipH = false, flipV = false, panX = 0f, panY = 0f)
                }
            }
        }
        CapCutInlineSlider(
            label = "Skala / Zoom",
            valueLabel = "${String.format(Locale.US, "%.2f", clip.cropZoom)}×",
            value = clip.cropZoom.coerceIn(0.6f, 2.5f),
            range = 0.6f..2.5f,
            tint = CapCutPalette.Accent,
            onValueChange = { z -> onUpdateClip { it.copy(cropZoom = z) } }
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                CapCutInlineSlider(
                    label = "Geser X",
                    valueLabel = "${(clip.panX * 100).toInt()}%",
                    value = clip.panX.coerceIn(-0.6f, 0.6f),
                    range = -0.6f..0.6f,
                    tint = Color(0xFF4C9BFF),
                    onValueChange = { px -> onUpdateClip { it.copy(panX = px) } }
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                CapCutInlineSlider(
                    label = "Geser Y",
                    valueLabel = "${(clip.panY * 100).toInt()}%",
                    value = clip.panY.coerceIn(-0.6f, 0.6f),
                    range = -0.6f..0.6f,
                    tint = Color(0xFF4C9BFF),
                    onValueChange = { py -> onUpdateClip { it.copy(panY = py) } }
                )
            }
        }
    }
}

@Composable
internal fun CapCutChromaQuickPanel(
    clip: VideoStudioClip,
    onUpdateClip: ((VideoStudioClip) -> VideoStudioClip) -> Unit,
    onDone: () -> Unit
) {
    CapCutQuickPanelShell(
        icon = Icons.Default.AutoFixHigh,
        title = "Hapus Latar (Kroma)",
        badge = if (clip.chromaKeyEnabled) "${clip.chromaKeyColor.label} • ${(clip.chromaKeyTolerance * 100).toInt()}%" else "Nonaktif",
        tint = Color(0xFF28E09B),
        testTag = "ve_quick_chroma_panel",
        doneTag = "ve_quick_chroma_done",
        doneDescription = "Selesai atur kroma",
        onDone = onDone
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Aktifkan Kunci Kroma", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Switch(
                checked = clip.chromaKeyEnabled,
                onCheckedChange = { en -> onUpdateClip { it.copy(chromaKeyEnabled = en) } }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ChromaKeyColor.entries.forEach { colorPreset ->
                val selected = clip.chromaKeyColor == colorPreset
                Surface(
                    onClick = { onUpdateClip { it.copy(chromaKeyEnabled = true, chromaKeyColor = colorPreset) } },
                    color = if (selected) CapCutPalette.Accent.copy(alpha = 0.18f) else CapCutPalette.TrackBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(0.8.dp, if (selected) CapCutPalette.Accent else CapCutPalette.Hairline, RoundedCornerShape(8.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color(colorPreset.colorHex))
                                .border(0.6.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                        )
                        Text(colorPreset.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (clip.chromaKeyEnabled) {
            CapCutInlineSlider(
                label = "Intensitas / Toleransi",
                valueLabel = "${(clip.chromaKeyTolerance * 100).toInt()}%",
                value = clip.chromaKeyTolerance.coerceIn(0.05f, 0.8f),
                range = 0.05f..0.8f,
                tint = Color(0xFF28E09B),
                onValueChange = { t -> onUpdateClip { it.copy(chromaKeyTolerance = t) } }
            )
        }
    }
}

@Composable
internal fun CapCutCanvasQuickPanel(
    ratio: EditorAspectRatio,
    canvasBg: CanvasBgPreset,
    onSelectRatio: (EditorAspectRatio) -> Unit,
    onSelectCanvasBg: (CanvasBgPreset) -> Unit,
    onDone: () -> Unit
) {
    CapCutQuickPanelShell(
        icon = Icons.Default.AspectRatio,
        title = "Rasio & Latar Kanvas",
        badge = "${ratio.label} • ${canvasBg.label}",
        tint = CapCutPalette.Accent,
        testTag = "ve_quick_canvas_panel",
        doneTag = "ve_quick_canvas_done",
        doneDescription = "Selesai atur rasio dan kanvas",
        onDone = onDone
    ) {
        Text("Rasio Layar", color = CapCutPalette.Muted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EditorAspectRatio.entries.forEach { r ->
                CapCutInlineChip(
                    label = r.label,
                    selected = ratio == r,
                    tint = CapCutPalette.Accent
                ) { onSelectRatio(r) }
            }
        }
        Text("Latar Belakang", color = CapCutPalette.Muted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CanvasBgPreset.entries.forEach { bg ->
                val selected = canvasBg == bg
                Surface(
                    onClick = { onSelectCanvasBg(bg) },
                    color = Color.Transparent,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(
                            if (selected) 1.5.dp else 0.8.dp,
                            if (selected) CapCutPalette.Accent else CapCutPalette.Hairline,
                            RoundedCornerShape(10.dp)
                        )
                        .testTag("ve_canvas_bg_${bg.name.lowercase()}")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    Brush.linearGradient(listOf(Color(bg.startHex), Color(bg.endHex)))
                                )
                                .border(0.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bg.isBlur) {
                                Text("B", color = CapCutPalette.Accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        Text(
                            text = bg.label,
                            color = if (selected) CapCutPalette.Accent else Color.White.copy(alpha = 0.82f),
                            fontSize = 9.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CapCutAdjustQuickPanel(
    state: VideoEditorStudioState,
    onUpdateState: ((VideoEditorStudioState) -> VideoEditorStudioState) -> Unit,
    onDone: () -> Unit
) {
    var activeMetric by remember { mutableStateOf("CERAH") }
    val metrics = listOf(
        "CERAH" to "Kecerahan",
        "KONTRAS" to "Kontras",
        "SATURASI" to "Saturasi",
        "HANGAT" to "Kehangatan",
        "VINYET" to "Vinyet"
    )
    CapCutQuickPanelShell(
        icon = Icons.Default.Tune,
        title = "Sesuaikan Warna",
        badge = metrics.firstOrNull { it.first == activeMetric }?.second ?: "",
        tint = Color(0xFFF5B942),
        testTag = "ve_quick_adjust_panel",
        doneTag = "ve_quick_adjust_done",
        doneDescription = "Selesai sesuaikan warna",
        onDone = onDone
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            metrics.forEach { (key, label) ->
                CapCutInlineChip(
                    label = label,
                    selected = activeMetric == key,
                    tint = Color(0xFFF5B942)
                ) { activeMetric = key }
            }
            CapCutInlineChip(
                label = "Reset",
                selected = false,
                tint = CapCutPalette.Danger,
                icon = Icons.Default.Refresh
            ) {
                onUpdateState {
                    it.copy(photoBrightness = 0f, photoContrast = 1f, photoSaturation = 1f, photoWarmth = 0f, photoVignette = 0f)
                }
            }
        }
        when (activeMetric) {
            "CERAH" -> CapCutInlineSlider("Kecerahan", "${(state.photoBrightness * 100).toInt()}%", state.photoBrightness, -0.6f..0.6f, Color(0xFFF5B942)) { v ->
                onUpdateState { it.copy(photoBrightness = v) }
            }
            "KONTRAS" -> CapCutInlineSlider("Kontras", String.format(Locale.US, "%.2f", state.photoContrast), state.photoContrast, 0.5f..1.8f, CapCutPalette.Accent) { v ->
                onUpdateState { it.copy(photoContrast = v) }
            }
            "SATURASI" -> CapCutInlineSlider("Saturasi", String.format(Locale.US, "%.2f", state.photoSaturation), state.photoSaturation, 0f..2f, Color(0xFFD83AFF)) { v ->
                onUpdateState { it.copy(photoSaturation = v) }
            }
            "HANGAT" -> CapCutInlineSlider("Kehangatan", "${(state.photoWarmth * 100).toInt()}%", state.photoWarmth, -1f..1f, Color(0xFFFF8F4C)) { v ->
                onUpdateState { it.copy(photoWarmth = v) }
            }
            "VINYET" -> CapCutInlineSlider("Vinyet", "${(state.photoVignette * 100).toInt()}%", state.photoVignette, 0f..0.9f, Color.White) { v ->
                onUpdateState { it.copy(photoVignette = v) }
            }
        }
    }
}

@Composable
internal fun CapCutStickerQuickPanel(
    stickers: List<VideoStudioStickerItem>,
    onAddSticker: (content: String, isBadge: Boolean) -> Unit,
    onDeleteLastSticker: () -> Unit,
    onClearStickers: () -> Unit,
    onDone: () -> Unit
) {
    var showBadges by remember { mutableStateOf(false) }
    CapCutQuickPanelShell(
        icon = Icons.Default.EmojiEmotions,
        title = "Stiker & Label",
        badge = "${stickers.size} aktif",
        tint = Color(0xFFFF6B8A),
        testTag = "ve_quick_sticker_panel",
        doneTag = "ve_quick_sticker_done",
        doneDescription = "Selesai pilih stiker",
        onDone = onDone
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CapCutInlineChip("Emoji", !showBadges, Color(0xFFFF6B8A)) { showBadges = false }
            CapCutInlineChip("Label", showBadges, Color(0xFFF5B942)) { showBadges = true }
            if (stickers.isNotEmpty()) {
                CapCutInlineChip("Hapus -1", false, CapCutPalette.Danger, icon = Icons.Default.Close) { onDeleteLastSticker() }
                CapCutInlineChip("Bersihkan", false, CapCutPalette.Danger, icon = Icons.Default.Delete) { onClearStickers() }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!showBadges) {
                CapCutMotionMath.STICKER_EMOJIS.forEach { emoji ->
                    Surface(
                        onClick = { onAddSticker(emoji, false) },
                        color = CapCutPalette.TrackBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(46.dp)
                            .border(0.7.dp, CapCutPalette.Hairline, RoundedCornerShape(10.dp))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(emoji, fontSize = 22.sp)
                        }
                    }
                }
            } else {
                CapCutMotionMath.STICKER_BADGES.forEach { badge ->
                    CapCutInlineChip(badge, false, Color(0xFFF5B942)) { onAddSticker(badge, true) }
                }
            }
        }
    }
}

@Composable
internal fun CapCutAnimationQuickPanel(
    state: VideoEditorStudioState,
    onUpdateState: ((VideoEditorStudioState) -> VideoEditorStudioState) -> Unit,
    onDone: () -> Unit
) {
    var tab by remember { mutableStateOf("MASUK") }
    CapCutQuickPanelShell(
        icon = Icons.Default.Animation,
        title = "Animasi Klip",
        badge = "${String.format(Locale.US, "%.1fd", state.animDurationMs / 1000f)}",
        tint = CapCutPalette.Accent,
        testTag = "ve_quick_animation_panel",
        doneTag = "ve_quick_animation_done",
        doneDescription = "Selesai pilih animasi",
        onDone = onDone
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CapCutInlineChip("Masuk", tab == "MASUK", Color(0xFF28E09B)) { tab = "MASUK" }
            CapCutInlineChip("Keluar", tab == "KELUAR", CapCutPalette.Danger) { tab = "KELUAR" }
            CapCutInlineChip("Gabungan", tab == "COMBO", Color(0xFFD83AFF)) { tab = "COMBO" }
        }
        val list = when (tab) {
            "KELUAR" -> VideoEditorCatalogs.OUT_ANIMATIONS
            "COMBO" -> VideoEditorCatalogs.COMBO_ANIMATIONS
            else -> VideoEditorCatalogs.IN_ANIMATIONS
        }
        val current = when (tab) {
            "KELUAR" -> state.outAnimation
            "COMBO" -> state.comboAnimation
            else -> state.inAnimation
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            list.forEach { item ->
                CapCutInlineChip(item, current == item, CapCutPalette.Accent) {
                    onUpdateState {
                        when (tab) {
                            "KELUAR" -> it.copy(outAnimation = item)
                            "COMBO" -> it.copy(comboAnimation = item)
                            else -> it.copy(inAnimation = item)
                        }
                    }
                }
            }
        }
        CapCutInlineSlider(
            label = "Durasi Animasi",
            valueLabel = String.format(Locale.US, "%.1f dtk", state.animDurationMs / 1000f),
            value = state.animDurationMs.toFloat(),
            range = 200f..1800f,
            tint = CapCutPalette.Accent,
            onValueChange = { ms -> onUpdateState { it.copy(animDurationMs = ((ms / 100f).toInt() * 100L).coerceIn(200L, 1800L)) } }
        )
    }
}

@Composable
internal fun CapCutTextQuickPanel(
    textItem: VideoStudioTextItem,
    onUpdateText: ((VideoStudioTextItem) -> VideoStudioTextItem) -> Unit,
    onDuplicateText: () -> Unit,
    onDeleteText: () -> Unit,
    onOpenFullTextTab: () -> Unit,
    onDone: () -> Unit
) {
    CapCutQuickPanelShell(
        icon = Icons.Default.Title,
        title = "Teks: ${textItem.text.take(16)}",
        badge = textItem.template,
        tint = CapCutPalette.TextTrack,
        testTag = "ve_quick_text_panel",
        doneTag = "ve_quick_text_done",
        doneDescription = "Selesai atur teks",
        onDone = onDone
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CapCutInlineChip("Edit Lengkap", false, CapCutPalette.Accent, icon = Icons.Default.Palette) { onOpenFullTextTab() }
            CapCutInlineChip("Karaoke", textItem.karaokeHighlight, CapCutPalette.TextTrack) {
                onUpdateText { it.copy(karaokeHighlight = !it.karaokeHighlight) }
            }
            CapCutInlineChip("+1 dtk", false, Color(0xFF28E09B)) {
                onUpdateText { it.copy(endMs = it.endMs + 1000L) }
            }
            CapCutInlineChip("Salin", false, Color.White, icon = Icons.Default.ContentCopy) { onDuplicateText() }
            CapCutInlineChip("Hapus", false, CapCutPalette.Danger, icon = Icons.Default.Delete) { onDeleteText() }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VideoEditorCatalogs.TEXT_TEMPLATES.forEach { tpl ->
                CapCutInlineChip(tpl, textItem.template == tpl, CapCutPalette.TextTrack) {
                    onUpdateText { it.copy(template = tpl) }
                }
            }
        }
        CapCutInlineSlider(
            label = "Ukuran Teks",
            valueLabel = "${(textItem.fontScale * 100).toInt()}%",
            value = textItem.fontScale.coerceIn(0.7f, 1.8f),
            range = 0.7f..1.8f,
            tint = CapCutPalette.TextTrack,
            onValueChange = { sc -> onUpdateText { it.copy(fontScale = sc) } }
        )
    }
}

@Composable
internal fun CapCutSpeedCurveMiniGraph(
    curve: SpeedCurvePreset,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0A0D16))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        // Horizontal 1x reference line
        val refY = size.height - ((1f / 2.6f) * size.height)
        drawLine(
            color = Color.White.copy(alpha = 0.16f),
            start = Offset(0f, refY),
            end = Offset(size.width, refY),
            strokeWidth = 1f
        )
        val pts = curve.points
        if (pts.size >= 2) {
            val path = Path()
            pts.forEachIndexed { idx, v ->
                val x = (idx.toFloat() / (pts.size - 1)) * size.width
                val y = size.height - ((v / 2.6f).coerceIn(0.06f, 0.94f) * size.height)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, CapCutPalette.Accent, style = Stroke(width = 3f))
            pts.forEachIndexed { idx, v ->
                val x = (idx.toFloat() / (pts.size - 1)) * size.width
                val y = size.height - ((v / 2.6f).coerceIn(0.06f, 0.94f) * size.height)
                drawCircle(Color(0xFFF5B942), radius = 4.5f, center = Offset(x, y))
            }
        }
    }
}

@Composable
private fun CapCutQuickPanelShell(
    icon: ImageVector,
    title: String,
    badge: String,
    tint: Color,
    testTag: String,
    doneTag: String,
    doneDescription: String,
    onDone: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CapCutPalette.Surface)
            .testTag(testTag)
    ) {
        HorizontalDivider(color = CapCutPalette.Hairline, thickness = 0.8.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                    Text(text = title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    if (badge.isNotBlank()) {
                        Surface(color = CapCutPalette.TrackBg, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = badge,
                                color = tint,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                IconButton(onClick = onDone, modifier = Modifier.testTag(doneTag)) {
                    Icon(Icons.Default.Check, contentDescription = doneDescription, tint = CapCutPalette.Accent)
                }
            }
            content()
        }
    }
}

@Composable
private fun CapCutInlineChip(
    label: String,
    selected: Boolean,
    tint: Color,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) tint.copy(alpha = 0.2f) else CapCutPalette.TrackBg,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(0.8.dp, if (selected) tint else CapCutPalette.Hairline, RoundedCornerShape(8.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (selected) tint else Color.White.copy(alpha = 0.8f), modifier = Modifier.size(13.dp))
            }
            Text(
                text = label,
                color = if (selected) tint else Color.White.copy(alpha = 0.85f),
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CapCutInlineSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    tint: Color,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White.copy(alpha = 0.82f), fontSize = 10.5.sp)
            Text(valueLabel, color = tint, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = tint,
                inactiveTrackColor = CapCutPalette.TrackBg
            ),
            modifier = Modifier.height(30.dp)
        )
    }
}
