package com.example.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Subtitles
import com.example.media.EditorKeyframeEasing
import com.example.media.EditorSfxPreset
import com.example.media.EditorAdjustments
import com.example.media.EditorAudioTrackState
import com.example.media.EditorClip
import com.example.media.EditorFilterCategory
import com.example.media.EditorSpeedCurve
import com.example.media.EditorStickerPreset
import com.example.media.EditorSubtitleTemplate
import com.example.media.EditorTextAnimPreset
import com.example.media.EditorVoicePreset
import com.example.media.StudioPresets
import com.example.media.StudioProjectState
import com.example.media.StudioToolTab
import com.example.media.evaluateSpeedCurve
import com.example.media.formatStudioTimecode
import com.example.media.toComposeColor

internal val PanelSurface = Color(0xFF091347)
internal val PanelCard = Color(0xFF0F1C5E)
internal val PanelAccent = Color(0xFF22E6FF)
internal val PanelGold = Color(0xFFFFC857)
internal val PanelMagenta = Color(0xFFD83AFF)
internal val PanelMuted = Color(0xFF9DB0EA)

@Composable
internal fun StudioToolDock(
    selectedTab: StudioToolTab,
    onSelectTab: (StudioToolTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF040720))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        StudioToolTab.entries.forEach { tab ->
            val active = tab == selectedTab
            val icon = when (tab) {
                StudioToolTab.EDIT -> Icons.Default.ContentCut
                StudioToolTab.AUDIO -> Icons.Default.MusicNote
                StudioToolTab.TEXT -> Icons.Default.TextFields
                StudioToolTab.STICKER -> Icons.Default.EmojiEmotions
                StudioToolTab.FILTER -> Icons.Default.ColorLens
                StudioToolTab.ADJUST -> Icons.Default.Tune
                StudioToolTab.EFFECT -> Icons.Default.AutoAwesome
                StudioToolTab.ANIMATION -> Icons.Default.Animation
                StudioToolTab.TRANSITION -> Icons.Default.SwapHoriz
                StudioToolTab.RATIO -> Icons.Default.AspectRatio
                StudioToolTab.OVERLAY -> Icons.Default.Layers
                StudioToolTab.EXPORT -> Icons.Default.Download
            }
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) PanelAccent.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .testTag("studio_tab_${tab.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(icon, contentDescription = tab.label, tint = if (active) PanelAccent else Color.White.copy(alpha = 0.78f), modifier = Modifier.size(20.dp))
                    Text(
                        text = tab.label,
                        color = if (active) PanelAccent else Color(0xFFCBD5E1),
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
                if (tab.badge != null) {
                    Surface(
                        color = if (tab.badge == "PRO") PanelGold else Color(0xFF06D6A0),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp)
                    ) {
                        Text(
                            tab.badge,
                            color = Color.Black,
                            fontSize = 6.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudioEditPanel(
    clip: EditorClip?,
    playheadMs: Long = 0L,
    onUpdateClip: ((EditorClip) -> EditorClip) -> Unit,
    onAddClip: () -> Unit,
    onSplitClip: () -> Unit,
    onDuplicateClip: () -> Unit,
    onSetTrimStartHere: () -> Unit = {},
    onSetTrimEndHere: () -> Unit = {},
    onFreezeFrame: () -> Unit = {},
    onExtractAudio: () -> Unit = {},
    onReplaceClip: () -> Unit = {}
) {
    if (clip == null) {
        EmptyPanelHint("Pilih atau tambahkan klip video terlebih dahulu.", "Tambah Klip", onAddClip)
        return
    }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Trim Range Slider
        val maxDur = clip.originalDurationMs.coerceAtLeast(1000L).toFloat()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (clip.isFreezeFrame) "Durasi Bingkai Beku" else "Potong Klip", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                "${formatStudioTimecode(clip.trimStartMs)} → ${formatStudioTimecode(clip.trimEndMs)}",
                color = PanelAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        RangeSlider(
            value = clip.trimStartMs.toFloat().coerceIn(0f, maxDur)..clip.trimEndMs.toFloat().coerceIn(0f, maxDur),
            onValueChange = { range ->
                val s = range.start.toLong().coerceAtLeast(0L)
                val e = range.endInclusive.toLong().coerceAtLeast(s + 300L).coerceAtMost(clip.originalDurationMs)
                onUpdateClip { it.copy(trimStartMs = s, trimEndMs = e) }
            },
            valueRange = 0f..maxDur,
            colors = SliderDefaults.colors(thumbColor = PanelGold, activeTrackColor = PanelAccent)
        )
        // Precision ±0.1s trim nudge chips
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioPillChip("Awal -0.1d", false) {
                onUpdateClip { it.copy(trimStartMs = (it.trimStartMs - 100L).coerceAtLeast(0L)) }
            }
            StudioPillChip("Awal +0.1d", false) {
                onUpdateClip { it.copy(trimStartMs = (it.trimStartMs + 100L).coerceAtMost((it.trimEndMs - 300L).coerceAtLeast(0L))) }
            }
            StudioPillChip("Akhir -0.1d", false) {
                onUpdateClip { it.copy(trimEndMs = (it.trimEndMs - 100L).coerceAtLeast(it.trimStartMs + 300L)) }
            }
            StudioPillChip("Akhir +0.1d", false) {
                onUpdateClip { it.copy(trimEndMs = (it.trimEndMs + 100L).coerceAtMost(it.originalDurationMs)) }
            }
        }

        // Speed & Curve
        StudioLabeledSlider(
            label = "Kecepatan (${String.format(java.util.Locale.US, "%.2f", clip.speed)}x)",
            value = clip.speed,
            range = 0.25f..4f,
            onValueChange = { v -> onUpdateClip { it.copy(speed = v) } }
        )
        Text("Kurva Kecepatan", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EditorSpeedCurve.entries.forEach { curve ->
                StudioPillChip(
                    label = curve.label,
                    selected = clip.speedCurve == curve,
                    isPro = curve.isPremium,
                    onClick = { onUpdateClip { it.copy(speedCurve = curve, speed = curve.avgMultiplier) } }
                )
            }
        }
        if (clip.speedCurve != EditorSpeedCurve.NORMAL) {
            SpeedCurveGraphCard(curve = clip.speedCurve)
        }

        // Volume, Opacity & Crop/Zoom
        StudioLabeledSlider(
            label = "Volume Klip (${(clip.volume * 100).toInt()}%)",
            value = clip.volume,
            range = 0f..2f,
            onValueChange = { v -> onUpdateClip { it.copy(volume = v, isMuted = v <= 0.01f) } }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) {
                StudioLabeledSlider(
                    label = "Crop / Zoom (${String.format(java.util.Locale.US, "%.2f", clip.cropZoom)}×)",
                    value = clip.cropZoom,
                    range = 1f..2.5f,
                    onValueChange = { v -> onUpdateClip { it.copy(cropZoom = v) } }
                )
            }
            Box(Modifier.weight(1f)) {
                StudioLabeledSlider(
                    label = "Opasitas (${(clip.opacity * 100).toInt()}%)",
                    value = clip.opacity,
                    range = 0.1f..1f,
                    onValueChange = { v -> onUpdateClip { it.copy(opacity = v) } }
                )
            }
        }
        StudioLabeledSlider(
            label = "Stabilisasi Anti-Goyang (${(clip.stabilizeLevel * 100).toInt()}%)",
            value = clip.stabilizeLevel,
            range = 0f..1f,
            onValueChange = { v -> onUpdateClip { it.copy(stabilizeLevel = v) } }
        )

        // Per-Clip Filter Override Quick Strip
        Text("Filter Khusus Klip Ini", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioPillChip("Global", clip.filterIdOverride == null, false) {
                onUpdateClip { it.copy(filterIdOverride = null) }
            }
            StudioPresets.filters.take(10).forEach { fp ->
                StudioPillChip(fp.name, clip.filterIdOverride == fp.id, fp.isPremium) {
                    onUpdateClip { it.copy(filterIdOverride = fp.id) }
                }
            }
        }

        // Transform & playhead trim buttons
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioSmallActionButton(Icons.Default.ContentCut, "Bagi di Playhead") { onSplitClip() }
            StudioSmallActionButton(Icons.Default.AudioFile, "Ekstrak Audio") { onExtractAudio() }
            StudioSmallActionButton(Icons.Default.Refresh, "Ganti Klip") { onReplaceClip() }
            StudioSmallActionButton(Icons.Default.AcUnit, "Bingkai Beku") { onFreezeFrame() }
            StudioSmallActionButton(Icons.Default.Refresh, "Set Awal") { onSetTrimStartHere() }
            StudioSmallActionButton(Icons.Default.Refresh, "Set Akhir") { onSetTrimEndHere() }
            StudioSmallActionButton(Icons.Default.Flip, if (clip.flipH) "Balik H ✓" else "Balik H") { onUpdateClip { it.copy(flipH = !it.flipH) } }
            StudioSmallActionButton(Icons.Default.Flip, if (clip.flipV) "Balik V ✓" else "Balik V") { onUpdateClip { it.copy(flipV = !it.flipV) } }
            StudioSmallActionButton(Icons.Default.RotateRight, "Putar 90°") { onUpdateClip { it.copy(rotationDeg = (it.rotationDeg + 90f) % 360f) } }
            StudioSmallActionButton(Icons.Default.Refresh, if (clip.reversePreview) "Mundur ✓" else "Mundur") { onUpdateClip { it.copy(reversePreview = !it.reversePreview) } }
            StudioSmallActionButton(Icons.Default.Add, "Duplikat") { onDuplicateClip() }
            StudioSmallActionButton(Icons.Default.Refresh, "Reset Klip") {
                onUpdateClip {
                    it.copy(
                        trimStartMs = 0L,
                        trimEndMs = it.originalDurationMs,
                        speed = 1f,
                        speedCurve = EditorSpeedCurve.NORMAL,
                        volume = 1f,
                        opacity = 1f,
                        cropZoom = 1f,
                        isMuted = false,
                        flipH = false,
                        flipV = false,
                        reversePreview = false,
                        filterIdOverride = null,
                        rotationDeg = 0f,
                        keyframeEnabled = false,
                        kfEasing = EditorKeyframeEasing.LINEAR,
                        stabilizeLevel = 0f
                    )
                }
            }
        }

        // Keyframe Motion 2026 Pro
        Surface(color = PanelCard, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("◆ Gerak Kunci (Perbesar & Geser)", color = PanelGold, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        Text("Gerakan kamera halus otomatis dari awal ke akhir klip.", color = PanelMuted, fontSize = 9.5.sp)
                    }
                    Switch(
                        checked = clip.keyframeEnabled,
                        onCheckedChange = { en -> onUpdateClip { it.copy(keyframeEnabled = en) } },
                        colors = SwitchDefaults.colors(checkedTrackColor = PanelGold)
                    )
                }
                if (clip.keyframeEnabled) {
                    Text("Preset Gerakan 1-Ketuk", color = PanelAccent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioPillChip("Ken Burns", false, true) {
                            onUpdateClip { it.copy(kfStartScale = 1.0f, kfEndScale = 1.24f, kfStartOffsetX = 0f, kfEndOffsetX = 0f, kfStartAlpha = 1f, kfEndAlpha = 1f, kfEasing = EditorKeyframeEasing.EASE_IN_OUT) }
                        }
                        StudioPillChip("Zoom Out", false, false) {
                            onUpdateClip { it.copy(kfStartScale = 1.28f, kfEndScale = 1.0f, kfStartOffsetX = 0f, kfEndOffsetX = 0f, kfStartAlpha = 1f, kfEndAlpha = 1f, kfEasing = EditorKeyframeEasing.EASE_IN_OUT) }
                        }
                        StudioPillChip("Pan Kiri", false, false) {
                            onUpdateClip { it.copy(kfStartScale = 1.18f, kfEndScale = 1.18f, kfStartOffsetX = 0.14f, kfEndOffsetX = -0.14f, kfStartAlpha = 1f, kfEndAlpha = 1f, kfEasing = EditorKeyframeEasing.EASE_IN_OUT) }
                        }
                        StudioPillChip("Fade In", false, false) {
                            onUpdateClip { it.copy(kfStartAlpha = 0f, kfEndAlpha = 1f, kfEasing = EditorKeyframeEasing.EASE_IN_OUT) }
                        }
                        StudioPillChip("Fade Out", false, false) {
                            onUpdateClip { it.copy(kfStartAlpha = 1f, kfEndAlpha = 0f, kfEasing = EditorKeyframeEasing.EASE_IN_OUT) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            StudioLabeledSlider("Zoom Awal (${String.format(java.util.Locale.US, "%.2f", clip.kfStartScale)}x)", clip.kfStartScale, 0.8f..1.8f) { v ->
                                onUpdateClip { it.copy(kfStartScale = v) }
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            StudioLabeledSlider("Zoom Akhir (${String.format(java.util.Locale.US, "%.2f", clip.kfEndScale)}x)", clip.kfEndScale, 0.8f..1.8f) { v ->
                                onUpdateClip { it.copy(kfEndScale = v) }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            StudioLabeledSlider("Pan Awal X", clip.kfStartOffsetX, -0.5f..0.5f) { v ->
                                onUpdateClip { it.copy(kfStartOffsetX = v) }
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            StudioLabeledSlider("Pan Akhir X", clip.kfEndOffsetX, -0.5f..0.5f) { v ->
                                onUpdateClip { it.copy(kfEndOffsetX = v) }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            StudioLabeledSlider("Alpha Awal (${(clip.kfStartAlpha * 100).toInt()}%)", clip.kfStartAlpha, 0f..1f) { v ->
                                onUpdateClip { it.copy(kfStartAlpha = v) }
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            StudioLabeledSlider("Alpha Akhir (${(clip.kfEndAlpha * 100).toInt()}%)", clip.kfEndAlpha, 0f..1f) { v ->
                                onUpdateClip { it.copy(kfEndAlpha = v) }
                            }
                        }
                    }
                    Text("Kurva Kehalusan Gerak", color = PanelMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditorKeyframeEasing.entries.forEach { ease ->
                            StudioPillChip(ease.label, clip.kfEasing == ease, ease != EditorKeyframeEasing.LINEAR) {
                                onUpdateClip { it.copy(kfEasing = ease) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudioAudioPanel(
    audioTrack: EditorAudioTrackState?,
    mergeAudioCount: Int,
    onPickBackgroundAudio: () -> Unit,
    onRemoveAudio: () -> Unit,
    onUpdateAudio: ((EditorAudioTrackState) -> EditorAudioTrackState) -> Unit,
    onAddMergeAudio: () -> Unit,
    onOpenExportAudio: () -> Unit,
    onExtractAudioFromVideo: () -> Unit = {},
    onRecordVoiceover: () -> Unit = {},
    onApplySfx: (EditorSfxPreset) -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Quick CapCut Audio Actions: Voiceover, Extract, Merge, SFX
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioSmallActionButton(Icons.Default.Mic, "Rekam Voiceover") { onRecordVoiceover() }
            StudioSmallActionButton(Icons.Default.AudioFile, "Ekstrak dari Video") { onExtractAudioFromVideo() }
            StudioSmallActionButton(Icons.Default.MusicNote, "Gabung Audio ($mergeAudioCount)") { onAddMergeAudio() }
        }
        Text("Efek Suara Instan (SFX Studio)", color = PanelGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EditorSfxPreset.entries.forEach { preset ->
                StudioPillChip(preset.label, false, false) { onApplySfx(preset) }
            }
        }
        if (audioTrack == null) {
            EmptyPanelHint("Tambahkan musik latar, rekam voiceover, atau pilih efek SFX di atas.", "+ Pilih Musik / Audio", onPickBackgroundAudio)
            OutlinedButton(onClick = onOpenExportAudio, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Ekstrak Audio Video ke WAV", color = PanelGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            Surface(color = PanelCard, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = PanelAccent, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(audioTrack.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${formatStudioTimecode(audioTrack.trimStartMs)} → ${formatStudioTimecode(audioTrack.trimEndMs)}", color = PanelMuted, fontSize = 10.sp)
                    }
                    IconButton(onClick = onPickBackgroundAudio) {
                        Icon(Icons.Default.Refresh, contentDescription = "Ganti audio", tint = PanelAccent)
                    }
                    IconButton(onClick = onRemoveAudio) {
                        Icon(Icons.Default.Delete, contentDescription = "Hapus audio", tint = Color(0xFFFF595E))
                    }
                }
            }
            val maxDur = audioTrack.originalDurationMs.coerceAtLeast(1000L).toFloat()
            RangeSlider(
                value = audioTrack.trimStartMs.toFloat().coerceIn(0f, maxDur)..audioTrack.trimEndMs.toFloat().coerceIn(0f, maxDur),
                onValueChange = { r ->
                    val s = r.start.toLong().coerceAtLeast(0L)
                    val e = r.endInclusive.toLong().coerceAtLeast(s + 300L).coerceAtMost(audioTrack.originalDurationMs)
                    onUpdateAudio { it.copy(trimStartMs = s, trimEndMs = e) }
                },
                valueRange = 0f..maxDur,
                colors = SliderDefaults.colors(thumbColor = PanelGold, activeTrackColor = PanelAccent)
            )
            StudioLabeledSlider("Volume Musik (${(audioTrack.volume * 100).toInt()}%)", audioTrack.volume, 0f..1.5f) { v ->
                onUpdateAudio { it.copy(volume = v) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    StudioLabeledSlider("Fade In (${String.format(java.util.Locale.US, "%.1f", audioTrack.fadeInSec)}d)", audioTrack.fadeInSec, 0f..5f) { v ->
                        onUpdateAudio { it.copy(fadeInSec = v) }
                    }
                }
                Box(Modifier.weight(1f)) {
                    StudioLabeledSlider("Fade Out (${String.format(java.util.Locale.US, "%.1f", audioTrack.fadeOutSec)}d)", audioTrack.fadeOutSec, 0f..5f) { v ->
                        onUpdateAudio { it.copy(fadeOutSec = v) }
                    }
                }
            }
            StudioLabeledSlider("Crossfade Gabung Audio (${String.format(java.util.Locale.US, "%.1f", audioTrack.crossfadeSec)}d)", audioTrack.crossfadeSec, 0f..5f) { v ->
                onUpdateAudio { it.copy(crossfadeSec = v) }
            }
            Text("Preset Karakter Suara", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EditorVoicePreset.entries.forEach { vp ->
                    StudioPillChip(vp.label, audioTrack.voicePreset == vp, vp != EditorVoicePreset.ORIGINAL) {
                        onUpdateAudio { it.copy(voicePreset = vp) }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Isolasi Vokal & Redam Bising", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("Fokuskan dialog/vokal agar lebih jernih.", color = PanelMuted, fontSize = 9.5.sp)
                }
                Switch(
                    checked = audioTrack.voiceIsolation,
                    onCheckedChange = { iso -> onUpdateAudio { it.copy(voiceIsolation = iso) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = PanelAccent)
                )
            }
            StudioLabeledSlider("Auto Ducking Musik (${(audioTrack.autoDucking * 100).toInt()}%)", audioTrack.autoDucking, 0f..0.85f) { v ->
                onUpdateAudio { it.copy(autoDucking = v) }
            }
            StudioLabeledSlider(
                "Sinkronisasi Audio/Video (${if (audioTrack.syncOffsetMs > 0) "+" else ""}${audioTrack.syncOffsetMs} ms)",
                audioTrack.syncOffsetMs.toFloat(),
                -500f..500f
            ) { v ->
                onUpdateAudio { it.copy(syncOffsetMs = v.toLong().coerceIn(-500L, 500L)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioPillChip("-50 ms", false, false) {
                    onUpdateAudio { it.copy(syncOffsetMs = (it.syncOffsetMs - 50L).coerceIn(-500L, 500L)) }
                }
                StudioPillChip("Reset 0 ms", audioTrack.syncOffsetMs == 0L, true) {
                    onUpdateAudio { it.copy(syncOffsetMs = 0L) }
                }
                StudioPillChip("+50 ms", false, false) {
                    onUpdateAudio { it.copy(syncOffsetMs = (it.syncOffsetMs + 50L).coerceIn(-500L, 500L)) }
                }
            }
            StudioLabeledSlider("Reduksi Derau Ekspor (${(audioTrack.noiseReduction * 100).toInt()}%)", audioTrack.noiseReduction, 0f..1f) { v ->
                onUpdateAudio { it.copy(noiseReduction = v) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Normalisasi Ekspor (-1 dBFS)", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("Ratakan puncak volume AAC dengan limiter halus saat ekspor.", color = PanelMuted, fontSize = 9.5.sp)
                }
                Switch(
                    checked = audioTrack.normalizeExportAudio,
                    onCheckedChange = { norm -> onUpdateAudio { it.copy(normalizeExportAudio = norm) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = PanelGold)
                )
            }
            Text("Penanda Ketukan Otomatis", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    0 to "Off", 75 to "75", 86 to "86", 100 to "100",
                    112 to "112", 120 to "120", 128 to "128", 132 to "132",
                    140 to "140", 150 to "150", 160 to "160"
                ).forEach { (bpm, label) ->
                    StudioPillChip(if (bpm == 0) label else "$label BPM", audioTrack.beatBpm == bpm, bpm > 0) {
                        onUpdateAudio { it.copy(beatBpm = bpm) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onAddMergeAudio, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Gabung Audio ($mergeAudioCount)", color = PanelAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = onOpenExportAudio, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Ekspor WAV", color = PanelGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun StudioTextPanel(
    project: StudioProjectState,
    onAddTextClick: () -> Unit,
    onSelectText: (String) -> Unit,
    onUpdateSelectedText: ((com.example.media.EditorTextOverlay) -> com.example.media.EditorTextOverlay) -> Unit,
    onDeleteText: (String) -> Unit,
    onEditTextClick: (String) -> Unit = {},
    onDuplicateText: (String) -> Unit = {},
    onOpenAutoCaption: () -> Unit = {},
    onImportSrt: () -> Unit = {}
) {
    val selected = project.textOverlays.firstOrNull { it.id == project.selectedTextId }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = onAddTextClick,
                colors = ButtonDefaults.buttonColors(containerColor = PanelAccent, contentColor = Color.Black),
                modifier = Modifier.height(48.dp).testTag("studio_add_text_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tambah Teks", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
            StudioSmallActionButton(Icons.Default.Subtitles, "Auto-Subtitle") { onOpenAutoCaption() }
            StudioSmallActionButton(Icons.Default.AudioFile, "Impor .SRT") { onImportSrt() }
        }
        if (project.textOverlays.isNotEmpty()) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                project.textOverlays.forEach { tx ->
                    StudioPillChip(
                        label = tx.text.take(14),
                        selected = tx.id == project.selectedTextId,
                        onClick = { onSelectText(tx.id) }
                    )
                }
            }
        }
        if (selected != null) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioSmallActionButton(Icons.Default.Edit, "Edit Isi") { onEditTextClick(selected.id) }
                StudioSmallActionButton(Icons.Default.ContentCopy, "Duplikat") { onDuplicateText(selected.id) }
                StudioPillChip("Bold", selected.isBold) { onUpdateSelectedText { it.copy(isBold = !it.isBold) } }
                StudioPillChip("Italic", selected.isItalic) { onUpdateSelectedText { it.copy(isItalic = !it.isItalic) } }
                StudioPillChip("Outline", selected.hasStroke) { onUpdateSelectedText { it.copy(hasStroke = !it.hasStroke) } }
            }
            Text("Template Subtitle Cepat (1-Ketuk)", color = PanelGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EditorSubtitleTemplate.entries.forEach { tpl ->
                    StudioPillChip(tpl.label, selected.style == tpl.style && selected.colorHex == tpl.colorHex, true) {
                        onUpdateSelectedText {
                            it.copy(
                                style = tpl.style,
                                colorHex = tpl.colorHex,
                                bgHex = tpl.bgHex,
                                fontSizeSp = tpl.fontSizeSp,
                                yFraction = tpl.yFraction,
                                animId = tpl.animId
                            )
                        }
                    }
                }
            }
            Text("Animasi Masuk Teks", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EditorTextAnimPreset.entries.forEach { anim ->
                    StudioPillChip(anim.label, selected.animId == anim.id, anim != EditorTextAnimPreset.NONE) {
                        onUpdateSelectedText { it.copy(animId = anim.id) }
                    }
                }
            }
            Text("Animasi Keluar Teks", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("none" to "Statis", "out_fade" to "Fade Out", "out_slide_down" to "Turun", "out_zoom" to "Zoom Out").forEach { (id, lbl) ->
                    StudioPillChip(lbl, selected.animOutId == id, id != "none") {
                        onUpdateSelectedText { it.copy(animOutId = id) }
                    }
                }
            }
            StudioLabeledSlider("Opasitas Latar Pill (${(selected.backgroundAlpha * 100).toInt()}%)", selected.backgroundAlpha, 0f..1f) { v ->
                onUpdateSelectedText { it.copy(backgroundAlpha = v) }
            }
            Text("Warna Latar Pill", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    0xCC07131EL to "Gelap",
                    0xEE0077B6L to "Biru",
                    0xEEFFC857L to "Emas",
                    0xEEB5179EL to "Magenta",
                    0xEE06D6A0L to "Cyan",
                    0xEEE63946L to "Merah",
                    0x00000000L to "Transp"
                ).forEach { (hex, _) ->
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(if (hex == 0x00000000L) Color.White.copy(alpha = 0.08f) else hex.toComposeColor())
                            .border(
                                width = if (selected.bgHex == hex) 2.5.dp else 1.dp,
                                color = if (selected.bgHex == hex) PanelAccent else Color.White.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                            .clickable {
                                onUpdateSelectedText {
                                    it.copy(
                                        bgHex = hex,
                                        backgroundAlpha = if (hex == 0x00000000L) 0f else it.backgroundAlpha.coerceAtLeast(0.72f)
                                    )
                                }
                            }
                    )
                }
            }
            Text("Gaya Teks", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                com.example.media.EditorTextStyle.entries.forEach { st ->
                    StudioPillChip(st.label, selected.style == st, false) {
                        onUpdateSelectedText { it.copy(style = st) }
                    }
                }
            }
            Text("Posisi Cepat & Aksi Teks", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioPillChip("Atas", selected.yFraction < 0.30f) { onUpdateSelectedText { it.copy(xFraction = 0.5f, yFraction = 0.16f) } }
                StudioPillChip("Tengah", selected.yFraction in 0.38f..0.62f) { onUpdateSelectedText { it.copy(xFraction = 0.5f, yFraction = 0.5f) } }
                StudioPillChip("Bawah", selected.yFraction > 0.70f) { onUpdateSelectedText { it.copy(xFraction = 0.5f, yFraction = 0.82f) } }
            }
            Text("Warna Teks", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StudioPresets.textColorPalette.forEach { hex ->
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(hex.toComposeColor())
                            .border(
                                width = if (selected.colorHex == hex) 2.5.dp else 1.dp,
                                color = if (selected.colorHex == hex) PanelAccent else Color.White.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                            .clickable { onUpdateSelectedText { it.copy(colorHex = hex) } }
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { onDeleteText(selected.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Hapus teks", tint = Color(0xFFFF595E))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    StudioLabeledSlider("Ukuran (${selected.fontSizeSp.toInt()}sp)", selected.fontSizeSp, 12f..46f) { v ->
                        onUpdateSelectedText { it.copy(fontSizeSp = v) }
                    }
                }
                Box(Modifier.weight(1f)) {
                    StudioLabeledSlider("Rotasi (${selected.rotationDeg.toInt()}°)", selected.rotationDeg, -45f..45f) { v ->
                        onUpdateSelectedText { it.copy(rotationDeg = v) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    StudioLabeledSlider("Opasitas (${(selected.opacity * 100).toInt()}%)", selected.opacity, 0.2f..1f) { v ->
                        onUpdateSelectedText { it.copy(opacity = v) }
                    }
                }
                Box(Modifier.weight(1f)) {
                    StudioLabeledSlider("Spasi (${String.format(java.util.Locale.US, "%.1f", selected.letterSpacingSp)})", selected.letterSpacingSp, 0f..6f) { v ->
                        onUpdateSelectedText { it.copy(letterSpacingSp = v) }
                    }
                }
            }
            val totalMs = project.totalDurationMs.coerceAtLeast(1000L).toFloat()
            Text(
                "Durasi Tampil: ${formatStudioTimecode(selected.startMs)} → ${formatStudioTimecode(selected.endMs.coerceAtMost(totalMs.toLong()))}",
                color = PanelAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            RangeSlider(
                value = selected.startMs.toFloat().coerceIn(0f, totalMs)..selected.endMs.toFloat().coerceIn(0f, totalMs),
                onValueChange = { r ->
                    val s = r.start.toLong().coerceAtLeast(0L)
                    val e = r.endInclusive.toLong().coerceAtLeast(s + 400L)
                    onUpdateSelectedText { it.copy(startMs = s, endMs = e) }
                },
                valueRange = 0f..totalMs,
                colors = SliderDefaults.colors(thumbColor = PanelGold, activeTrackColor = PanelAccent)
            )
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioPillChip("Seluruh Video", selected.startMs == 0L && selected.endMs >= totalMs.toLong() - 50L) {
                    onUpdateSelectedText { it.copy(startMs = 0L, endMs = totalMs.toLong()) }
                }
                StudioPillChip("3 dtk", (selected.endMs - selected.startMs) in 2800L..3200L) {
                    onUpdateSelectedText { it.copy(endMs = (it.startMs + 3000L).coerceAtMost(totalMs.toLong())) }
                }
                StudioPillChip("5 dtk", (selected.endMs - selected.startMs) in 4800L..5200L) {
                    onUpdateSelectedText { it.copy(endMs = (it.startMs + 5000L).coerceAtMost(totalMs.toLong())) }
                }
            }
            Text("Geser teks langsung di layar pratinjau untuk mengatur posisinya.", color = PanelMuted, fontSize = 10.sp)
        }
    }
}

@Composable
internal fun StudioStickerPanel(
    project: StudioProjectState,
    onAddSticker: (EditorStickerPreset) -> Unit,
    onUpdateSelectedSticker: ((com.example.media.EditorStickerOverlay) -> com.example.media.EditorStickerOverlay) -> Unit,
    onDeleteSticker: (String) -> Unit,
    onDuplicateSticker: (String) -> Unit = {}
) {
    val selected = project.stickerOverlays.firstOrNull { it.id == project.selectedStickerId }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Badge Premium", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioPresets.stickers.filter { it.isBadge }.forEach { preset ->
                Surface(
                    color = preset.badgeBgHex.toComposeColor(),
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(99.dp)).clickable { onAddSticker(preset) }
                ) {
                    Text(
                        preset.content,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
        Text("Stiker & Emoji", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioPresets.stickers.filter { !it.isBadge }.forEach { preset ->
                Surface(
                    color = PanelCard,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).clickable { onAddSticker(preset) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(preset.content, fontSize = 24.sp)
                    }
                }
            }
        }
        if (selected != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    StudioLabeledSlider("Ukuran (${String.format(java.util.Locale.US, "%.1f", selected.scale)}x)", selected.scale, 0.5f..2.6f) { v ->
                        onUpdateSelectedSticker { it.copy(scale = v) }
                    }
                }
                Box(Modifier.weight(1f)) {
                    StudioLabeledSlider("Opasitas (${(selected.opacity * 100).toInt()}%)", selected.opacity, 0.2f..1f) { v ->
                        onUpdateSelectedSticker { it.copy(opacity = v) }
                    }
                }
                IconButton(onClick = { onDeleteSticker(selected.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Hapus stiker", tint = Color(0xFFFF595E))
                }
            }
            StudioLabeledSlider("Rotasi (${selected.rotationDeg.toInt()}°)", selected.rotationDeg, -60f..60f) { v ->
                onUpdateSelectedSticker { it.copy(rotationDeg = v) }
            }
            val totalMs = project.totalDurationMs.coerceAtLeast(1000L).toFloat()
            Text(
                "Durasi Tampil: ${formatStudioTimecode(selected.startMs)} → ${formatStudioTimecode(selected.endMs.coerceAtMost(totalMs.toLong()))}",
                color = PanelAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            RangeSlider(
                value = selected.startMs.toFloat().coerceIn(0f, totalMs)..selected.endMs.toFloat().coerceIn(0f, totalMs),
                onValueChange = { r ->
                    val s = r.start.toLong().coerceAtLeast(0L)
                    val e = r.endInclusive.toLong().coerceAtLeast(s + 400L)
                    onUpdateSelectedSticker { it.copy(startMs = s, endMs = e) }
                },
                valueRange = 0f..totalMs,
                colors = SliderDefaults.colors(thumbColor = PanelGold, activeTrackColor = PanelAccent)
            )
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioPillChip("Seluruh Video", selected.startMs == 0L && selected.endMs >= totalMs.toLong() - 50L) {
                    onUpdateSelectedSticker { it.copy(startMs = 0L, endMs = totalMs.toLong()) }
                }
                StudioPillChip("3 dtk", (selected.endMs - selected.startMs) in 2800L..3200L) {
                    onUpdateSelectedSticker { it.copy(endMs = (it.startMs + 3000L).coerceAtMost(totalMs.toLong())) }
                }
                StudioPillChip("5 dtk", (selected.endMs - selected.startMs) in 4800L..5200L) {
                    onUpdateSelectedSticker { it.copy(endMs = (it.startMs + 5000L).coerceAtMost(totalMs.toLong())) }
                }
            }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioPillChip(if (selected.flipH) "Flip H ✓" else "Flip H", selected.flipH) {
                    onUpdateSelectedSticker { it.copy(flipH = !it.flipH) }
                }
                StudioPillChip("Duplikat", false) { onDuplicateSticker(selected.id) }
                StudioPillChip("Tengah", false) { onUpdateSelectedSticker { it.copy(xFraction = 0.5f, yFraction = 0.5f) } }
                StudioPillChip("Pojok Atas", false) { onUpdateSelectedSticker { it.copy(xFraction = 0.82f, yFraction = 0.18f) } }
                StudioPillChip("Reset Rotasi", false) { onUpdateSelectedSticker { it.copy(rotationDeg = 0f, scale = 1f, flipH = false) } }
            }
        }
    }
}

@Composable
internal fun StudioFilterPanel(
    selectedFilterId: String,
    intensity: Float,
    onSelectFilter: (String) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onApplyAutoEnhance: (com.example.media.EditorAutoEnhancePreset) -> Unit
) {
    var category by remember { mutableStateOf(EditorFilterCategory.ALL) }
    val filtered = remember(category) {
        if (category == EditorFilterCategory.ALL) StudioPresets.filters
        else StudioPresets.filters.filter { it.id == "normal" || it.category == category }
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // 1-Tap Auto Enhance Pro Bar
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("AUTO PRO:", color = PanelGold, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
            if (selectedFilterId != "normal") {
                StudioPillChip("Reset Filter", false, false) { onSelectFilter("normal") }
            }
            com.example.media.EditorAutoEnhancePreset.entries.forEach { preset ->
                StudioPillChip(preset.label, selectedFilterId == preset.filterId, true) {
                    onApplyAutoEnhance(preset)
                }
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EditorFilterCategory.entries.forEach { cat ->
                StudioPillChip(cat.label, category == cat, false) { category = cat }
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            filtered.forEach { preset ->
                val active = preset.id == selectedFilterId
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(68.dp).clickable { onSelectFilter(preset.id) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(preset.previewColor.toComposeColor(), preset.previewColor.toComposeColor().copy(alpha = 0.55f))
                                )
                            )
                            .border(
                                width = if (active) 2.5.dp else 1.dp,
                                color = if (active) PanelGold else Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(preset.name.take(2).uppercase(), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        if (preset.isPremium) {
                            Surface(color = PanelGold, shape = RoundedCornerShape(4.dp), modifier = Modifier.align(Alignment.TopEnd).padding(3.dp)) {
                                Text("PRO", color = Color.Black, fontSize = 6.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 2.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(preset.name, color = if (active) PanelGold else Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (selectedFilterId != "normal") {
            StudioLabeledSlider("Intensitas Filter (${(intensity * 100).toInt()}%)", intensity, 0f..1f, onIntensityChange)
        }
    }
}

@Composable
internal fun StudioAdjustPanel(
    adjustments: EditorAdjustments,
    onChange: (EditorAdjustments) -> Unit,
    selectedLutId: String = "none",
    customLutName: String? = null,
    onSelectLut: (String) -> Unit = {},
    onImportCubeLut: () -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Pewarnaan & LUT Pro", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                "Ulang Semua",
                color = PanelAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable {
                        onChange(EditorAdjustments())
                        onSelectLut("none")
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
        Text("LUT Sinematik & File .CUBE", color = PanelGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            StudioPillChip("+ Impor .cube", selectedLutId == "custom", true) {
                onImportCubeLut()
            }
            if (customLutName != null) {
                StudioPillChip("LUT: ${customLutName.take(12)}", selectedLutId == "custom", true) {
                    onSelectLut("custom")
                }
            }
            com.example.media.EditorLutPreset.entries.forEach { lut ->
                StudioPillChip(lut.label, selectedLutId == lut.id, lut != com.example.media.EditorLutPreset.NONE) {
                    onSelectLut(lut.id)
                }
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioPillChip("Netral", adjustments == EditorAdjustments(), false) {
                onChange(EditorAdjustments())
            }
            StudioPillChip("Hangat", adjustments.warmth > 0.25f && adjustments.contrast > 0.05f, false) {
                onChange(adjustments.copy(warmth = 0.35f, saturation = 0.14f, contrast = 0.10f, highlights = -0.06f))
            }
            StudioPillChip("Sejuk", adjustments.warmth < -0.2f, false) {
                onChange(adjustments.copy(warmth = -0.32f, tint = -0.08f, contrast = 0.12f, shadows = 0.08f))
            }
            StudioPillChip("Kontras HD", adjustments.contrast > 0.25f && adjustments.sharpen > 0.2f, true) {
                onChange(adjustments.copy(contrast = 0.30f, vibrance = 0.24f, sharpen = 0.32f, vignette = 0.18f))
            }
        }
        Text("Nuansa Warna Terpisah", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            com.example.media.EditorSplitTonePreset.entries.forEach { st ->
                StudioPillChip(st.label, adjustments.splitTone == st, st != com.example.media.EditorSplitTonePreset.NEUTRAL) {
                    onChange(adjustments.copy(splitTone = st))
                }
            }
        }
        StudioLabeledSlider("Exposure (${(adjustments.exposure * 100).toInt()})", adjustments.exposure, -0.8f..0.8f) { onChange(adjustments.copy(exposure = it)) }
        StudioLabeledSlider("Kecerahan (${(adjustments.brightness * 100).toInt()})", adjustments.brightness, -0.7f..0.7f) { onChange(adjustments.copy(brightness = it)) }
        StudioLabeledSlider("Kontras (${(adjustments.contrast * 100).toInt()})", adjustments.contrast, -0.6f..0.8f) { onChange(adjustments.copy(contrast = it)) }
        StudioLabeledSlider("Saturasi (${(adjustments.saturation * 100).toInt()})", adjustments.saturation, -1f..1f) { onChange(adjustments.copy(saturation = it)) }
        StudioLabeledSlider("Vibrance (${(adjustments.vibrance * 100).toInt()})", adjustments.vibrance, -1f..1f) { onChange(adjustments.copy(vibrance = it)) }
        StudioLabeledSlider("Suhu / Kehangatan (${(adjustments.warmth * 100).toInt()})", adjustments.warmth, -1f..1f) { onChange(adjustments.copy(warmth = it)) }
        StudioLabeledSlider("Tint (${(adjustments.tint * 100).toInt()})", adjustments.tint, -1f..1f) { onChange(adjustments.copy(tint = it)) }
        StudioLabeledSlider("Highlight (${(adjustments.highlights * 100).toInt()})", adjustments.highlights, -1f..1f) { onChange(adjustments.copy(highlights = it)) }
        StudioLabeledSlider("Shadow (${(adjustments.shadows * 100).toInt()})", adjustments.shadows, -1f..1f) { onChange(adjustments.copy(shadows = it)) }
        StudioLabeledSlider("Sharpen (${(adjustments.sharpen * 100).toInt()}%)", adjustments.sharpen, 0f..1f) { onChange(adjustments.copy(sharpen = it)) }
        StudioLabeledSlider("Fade (${(adjustments.fade * 100).toInt()}%)", adjustments.fade, 0f..1f) { onChange(adjustments.copy(fade = it)) }
        StudioLabeledSlider("Vignette (${(adjustments.vignette * 100).toInt()}%)", adjustments.vignette, 0f..1f) { onChange(adjustments.copy(vignette = it)) }
    }
}

@Composable
internal fun StudioLabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Text(label, color = Color(0xFFE2E8F0), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = PanelGold,
                activeTrackColor = PanelAccent,
                inactiveTrackColor = Color(0xFF233044)
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}

@Composable
internal fun StudioPillChip(
    label: String,
    selected: Boolean,
    isPro: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (selected) PanelAccent else PanelCard,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(RoundedCornerShape(99.dp))
            .border(1.dp, if (selected) PanelAccent else Color.White.copy(alpha = 0.14f), RoundedCornerShape(99.dp))
            .clickable { onClick() }
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = if (selected) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            if (isPro) {
                Text("★", color = if (selected) Color(0xFF5A3E00) else PanelGold, fontSize = 10.sp)
            }
        }
    }
}

@Composable
internal fun StudioSmallActionButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        color = PanelCard,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, contentDescription = label, tint = PanelAccent, modifier = Modifier.size(16.dp))
            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun EmptyPanelHint(message: String, buttonLabel: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(message, color = PanelMuted, fontSize = 11.sp)
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = PanelAccent, contentColor = Color.Black),
            modifier = Modifier.height(48.dp)
        ) {
            Text(buttonLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SpeedCurveGraphCard(curve: EditorSpeedCurve) {
    Surface(
        color = PanelCard,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, PanelGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Grafik Kurva: ${curve.label}", color = PanelGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("0.3× — 3.2×", color = PanelMuted, fontSize = 9.sp)
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
                val w = size.width
                val h = size.height
                val baseY = h - ((1.0f - 0.3f) / 2.9f) * h
                drawLine(
                    color = Color.White.copy(alpha = 0.16f),
                    start = Offset(0f, baseY),
                    end = Offset(w, baseY),
                    strokeWidth = 1.dp.toPx()
                )
                val path = Path()
                val steps = 28
                for (i in 0..steps) {
                    val p = i / steps.toFloat()
                    val spd = evaluateSpeedCurve(curve, p).coerceIn(0.3f, 3.2f)
                    val x = p * w
                    val y = h - ((spd - 0.3f) / 2.9f) * (h - 8f) - 4f
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = PanelAccent,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
                listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { kp ->
                    val spd = evaluateSpeedCurve(curve, kp).coerceIn(0.3f, 3.2f)
                    val x = kp * w
                    val y = h - ((spd - 0.3f) / 2.9f) * (h - 8f) - 4f
                    drawCircle(color = PanelGold, radius = 3.5.dp.toPx(), center = Offset(x, y))
                }
            }
        }
    }
}
