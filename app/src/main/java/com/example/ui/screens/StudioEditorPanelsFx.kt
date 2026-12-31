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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.example.media.EditorPipBlendMode
import com.example.media.EditorPipMask
import com.example.media.EditorSubtitleTemplate
import com.example.media.EditorAnimationType
import com.example.media.EditorAspectRatio
import com.example.media.EditorCanvasBg
import com.example.media.EditorClip
import com.example.media.EditorExportResolution
import com.example.media.EditorFramePreset
import com.example.media.EditorPipOverlay
import com.example.media.StudioDraftSummary
import com.example.media.StudioPresets
import com.example.media.StudioProjectState
import com.example.media.formatStudioTimecode
import com.example.media.toComposeColor
import com.example.ui.theme.EmeraldGreen
import kotlinx.coroutines.delay
import java.io.File

@Composable
internal fun StudioEffectPanel(
    effectId: String,
    intensity: Float,
    onSelectEffect: (String) -> Unit,
    onIntensityChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Efek Visual Premium", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioPresets.effects.forEach { fx ->
                val active = fx.id == effectId
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(72.dp).clickable { onSelectEffect(fx.id) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(fx.previewHex.toComposeColor().copy(alpha = 0.25f))
                            .border(
                                width = if (active) 2.2.dp else 1.dp,
                                color = if (active) PanelGold else fx.previewHex.toComposeColor().copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = fx.name, tint = fx.previewHex.toComposeColor(), modifier = Modifier.size(22.dp))
                        if (fx.isPremium) {
                            Surface(color = PanelGold, shape = RoundedCornerShape(4.dp), modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)) {
                                Text("PRO", color = Color.Black, fontSize = 6.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 2.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(fx.name, color = if (active) PanelGold else Color.White, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (effectId != "none") {
            StudioLabeledSlider("Kekuatan Efek (${(intensity * 100).toInt()}%)", intensity, 0.1f..1f, onIntensityChange)
        }
    }
}

@Composable
internal fun StudioAnimationPanel(
    clip: EditorClip?,
    onUpdateClip: ((EditorClip) -> EditorClip) -> Unit,
    onReplayPreview: () -> Unit
) {
    if (clip == null) {
        EmptyPanelHint("Tambahkan klip untuk memilih animasi Masuk / Keluar / Combo.", "OK") {}
        return
    }
    var animType by remember { mutableStateOf(EditorAnimationType.IN) }
    val items = remember(animType) { StudioPresets.animations.filter { it.type == animType } }
    Column(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            EditorAnimationType.entries.forEach { t ->
                StudioPillChip(t.label, animType == t, false) { animType = t }
            }
            Spacer(Modifier.weight(1f))
            Text(
                "Uji Putar",
                color = PanelGold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onReplayPreview() }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { preset ->
                val active = when (animType) {
                    EditorAnimationType.IN -> clip.animInId == preset.id
                    EditorAnimationType.OUT -> clip.animOutId == preset.id
                    EditorAnimationType.COMBO -> clip.animComboId == preset.id
                }
                StudioPillChip(preset.name, active, preset.isPremium) {
                    onUpdateClip {
                        when (animType) {
                            EditorAnimationType.IN -> it.copy(animInId = preset.id)
                            EditorAnimationType.OUT -> it.copy(animOutId = preset.id)
                            EditorAnimationType.COMBO -> it.copy(animComboId = preset.id)
                        }
                    }
                    onReplayPreview()
                }
            }
        }
        StudioLabeledSlider("Durasi Animasi (${String.format(java.util.Locale.US, "%.1f", clip.animDurationMs / 1000f)}d)", clip.animDurationMs.toFloat(), 300f..2200f) { v ->
            onUpdateClip { it.copy(animDurationMs = v.toLong()) }
        }
    }
}

@Composable
internal fun StudioTransitionPanel(
    clip: EditorClip?,
    hasNextClip: Boolean,
    onUpdateClip: ((EditorClip) -> EditorClip) -> Unit,
    onApplyAll: (String) -> Unit
) {
    if (clip == null || !hasNextClip) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Transisi Antar Klip", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Tambahkan minimal 2 klip di timeline untuk menerapkan efek transisi Dissolve, Flash, Slide, Zoom, atau Ocean Wipe.", color = PanelMuted, fontSize = 11.sp)
        }
        return
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Transisi Klip Ini → Berikutnya", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Hapus Semua",
                    color = Color(0xFFFF6B6B),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onApplyAll("none") }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )
                Text(
                    "Terapkan Semua",
                    color = PanelAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onApplyAll(clip.transitionToNextId) }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioPresets.transitions.forEach { tr ->
                StudioPillChip(tr.name, clip.transitionToNextId == tr.id, tr.isPremium) {
                    onUpdateClip { it.copy(transitionToNextId = tr.id) }
                }
            }
        }
        StudioLabeledSlider("Durasi Transisi (${String.format(java.util.Locale.US, "%.1f", clip.transitionDurationMs / 1000f)}d)", clip.transitionDurationMs.toFloat(), 200f..1500f) { v ->
            onUpdateClip { it.copy(transitionDurationMs = v.toLong()) }
        }
    }
}

@Composable
internal fun StudioRatioPanel(
    project: StudioProjectState,
    onChangeRatio: (EditorAspectRatio) -> Unit,
    onChangeCanvasBg: (EditorCanvasBg) -> Unit,
    onChangeScale: (Float) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Rasio Kanvas", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditorAspectRatio.entries.forEach { ar ->
                StudioPillChip("${ar.label} (${ar.badge})", project.aspectRatio == ar, false) {
                    onChangeRatio(ar)
                }
            }
        }
        Text("Latar Belakang Kanvas", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditorCanvasBg.entries.forEach { bg ->
                val active = project.canvasBg == bg
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onChangeCanvasBg(bg) }) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(listOf(bg.startHex.toComposeColor(), bg.endHex.toComposeColor())))
                            .border(if (active) 2.2.dp else 1.dp, if (active) PanelGold else Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                    )
                    Text(bg.label, color = if (active) PanelGold else Color(0xFFCBD5E1), fontSize = 9.sp)
                }
            }
        }
        StudioLabeledSlider("Zoom / Fit-Fill (${(project.fitFillScale * 100).toInt()}%)", project.fitFillScale, 0.7f..1.8f, onChangeScale)
    }
}

@Composable
internal fun StudioOverlayPanel(
    project: StudioProjectState,
    onChangeFrame: (EditorFramePreset) -> Unit,
    onToggleWatermark: (Boolean) -> Unit,
    onChangeWatermarkText: (String) -> Unit,
    onAddPipClick: () -> Unit = {},
    onSelectPip: (String) -> Unit = {},
    onUpdateSelectedPip: ((EditorPipOverlay) -> EditorPipOverlay) -> Unit = {},
    onDeletePip: (String) -> Unit = {}
) {
    val selectedPip = project.pipOverlays.firstOrNull { it.id == project.selectedPipId }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Picture-in-Picture (PiP) Overlay Section
        Text("Lapisan Tambahan / Gambar dalam Gambar", color = PanelGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onAddPipClick,
                colors = ButtonDefaults.buttonColors(containerColor = PanelAccent, contentColor = Color.Black),
                modifier = Modifier.height(42.dp).testTag("studio_add_pip_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("+ PiP Video/Foto", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                project.pipOverlays.forEach { pip ->
                    StudioPillChip(
                        label = pip.name.take(12),
                        selected = pip.id == project.selectedPipId,
                        isPro = pip.isVideo,
                        onClick = { onSelectPip(pip.id) }
                    )
                }
            }
        }
        if (selectedPip != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                StudioPillChip("Pojok Kanan", selectedPip.xFraction > 0.65f) {
                    onUpdateSelectedPip { it.copy(xFraction = 0.78f, yFraction = 0.24f) }
                }
                StudioPillChip("Pojok Kiri", selectedPip.xFraction < 0.35f) {
                    onUpdateSelectedPip { it.copy(xFraction = 0.22f, yFraction = 0.24f) }
                }
                StudioPillChip("Tengah", selectedPip.xFraction in 0.4f..0.6f) {
                    onUpdateSelectedPip { it.copy(xFraction = 0.5f, yFraction = 0.5f) }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { onDeletePip(selectedPip.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Hapus PiP", tint = Color(0xFFFF595E))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    StudioLabeledSlider("Ukuran (${(selectedPip.scale * 100).toInt()}%)", selectedPip.scale, 0.18f..0.85f) { v ->
                        onUpdateSelectedPip { it.copy(scale = v) }
                    }
                }
                Box(Modifier.weight(1f)) {
                    StudioLabeledSlider("Opasitas (${(selectedPip.opacity * 100).toInt()}%)", selectedPip.opacity, 0.2f..1f) { v ->
                        onUpdateSelectedPip { it.copy(opacity = v) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    StudioLabeledSlider("Sudut (${selectedPip.cornerRadiusDp.toInt()}dp)", selectedPip.cornerRadiusDp, 0f..28f) { v ->
                        onUpdateSelectedPip { it.copy(cornerRadiusDp = v) }
                    }
                }
                Box(Modifier.weight(1f)) {
                    StudioLabeledSlider("Rotasi (${selectedPip.rotationDeg.toInt()}°)", selectedPip.rotationDeg, -45f..45f) { v ->
                        onUpdateSelectedPip { it.copy(rotationDeg = v) }
                    }
                }
            }
            Text("Bentuk Potongan", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EditorPipMask.entries.forEach { mask ->
                    StudioPillChip(mask.label, selectedPip.maskShape == mask, mask != EditorPipMask.ROUNDED) {
                        onUpdateSelectedPip { it.copy(maskShape = mask) }
                    }
                }
            }
            Text("Paduan Gambar", color = PanelMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EditorPipBlendMode.entries.forEach { mode ->
                    StudioPillChip(mode.label, selectedPip.blendMode == mode, mode != EditorPipBlendMode.NORMAL) {
                        onUpdateSelectedPip { it.copy(blendMode = mode) }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Hapus Latar Hijau", color = Color(0xFF00F5D4), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("Hapus warna latar hijau/solid pada overlay PiP.", color = PanelMuted, fontSize = 9.5.sp)
                }
                Switch(
                    checked = selectedPip.chromaEnabled,
                    onCheckedChange = { ck -> onUpdateSelectedPip { it.copy(chromaEnabled = ck) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF00F5D4))
                )
            }
            if (selectedPip.chromaEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.example.media.EditorChromaColorPreset.entries.forEach { cp ->
                        StudioPillChip(cp.label, selectedPip.chromaColor == cp, cp == com.example.media.EditorChromaColorPreset.GREEN) {
                            onUpdateSelectedPip { it.copy(chromaColor = cp) }
                        }
                    }
                }
                StudioLabeledSlider("Sensitivitas Chroma (${(selectedPip.chromaSensitivity * 100).toInt()}%)", selectedPip.chromaSensitivity, 0.1f..0.9f) { v ->
                    onUpdateSelectedPip { it.copy(chromaSensitivity = v) }
                }
                Text(
                    if (selectedPip.isVideo) "Chroma key piksel real-time penuh aktif pada overlay gambar & ekspor Frame HD PNG."
                    else "Hapus piksel latar ${selectedPip.chromaColor.label.lowercase()} langsung di preview & Frame HD PNG.",
                    color = PanelMuted,
                    fontSize = 9.sp
                )
            }
            val totalMs = project.totalDurationMs.coerceAtLeast(1000L).toFloat()
            Text(
                "Durasi Tampil PiP: ${formatStudioTimecode(selectedPip.startMs)} → ${formatStudioTimecode(selectedPip.endMs.coerceAtMost(totalMs.toLong()))}",
                color = PanelAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            RangeSlider(
                value = selectedPip.startMs.toFloat().coerceIn(0f, totalMs)..selectedPip.endMs.toFloat().coerceIn(0f, totalMs),
                onValueChange = { r ->
                    val s = r.start.toLong().coerceAtLeast(0L)
                    val e = r.endInclusive.toLong().coerceAtLeast(s + 400L)
                    onUpdateSelectedPip { it.copy(startMs = s, endMs = e) }
                },
                valueRange = 0f..totalMs,
                colors = SliderDefaults.colors(thumbColor = PanelGold, activeTrackColor = PanelAccent)
            )
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioPillChip("Seluruh Video", selectedPip.startMs == 0L && selectedPip.endMs >= totalMs.toLong() - 50L) {
                    onUpdateSelectedPip { it.copy(startMs = 0L, endMs = totalMs.toLong()) }
                }
                StudioPillChip("3 dtk", (selectedPip.endMs - selectedPip.startMs) in 2800L..3200L) {
                    onUpdateSelectedPip { it.copy(endMs = (it.startMs + 3000L).coerceAtMost(totalMs.toLong())) }
                }
                StudioPillChip("5 dtk", (selectedPip.endMs - selectedPip.startMs) in 4800L..5200L) {
                    onUpdateSelectedPip { it.copy(endMs = (it.startMs + 5000L).coerceAtMost(totalMs.toLong())) }
                }
            }
        }

        Text("Bingkai & Overlay Sinematik", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EditorFramePreset.entries.forEach { fr ->
                StudioPillChip(fr.label, project.framePreset == fr, fr.isPremium) { onChangeFrame(fr) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Tanda Air Merek", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("Tampilkan label merek di pojok kanan atas.", color = PanelMuted, fontSize = 10.sp)
            }
            Switch(
                checked = project.showWatermark,
                onCheckedChange = onToggleWatermark,
                colors = SwitchDefaults.colors(checkedTrackColor = PanelAccent)
            )
        }
        if (project.showWatermark) {
            OutlinedTextField(
                value = project.watermarkText,
                onValueChange = onChangeWatermarkText,
                label = { Text("Teks Tanda Air", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("LEMBATA PRIME", "© Lembata Studio", "ORIGINAL HD", "DRAFT").forEach { preset ->
                    StudioPillChip(preset, project.watermarkText == preset, false) {
                        onChangeWatermarkText(preset)
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudioExportQuickPanel(
    project: StudioProjectState,
    isProcessing: Boolean,
    progress: Float,
    lastResultLabel: String?,
    mixBgmIntoMp4: Boolean = true,
    onToggleMixBgm: (Boolean) -> Unit = {},
    keepOriginalClipAudio: Boolean = true,
    onToggleKeepOriginalAudio: (Boolean) -> Unit = {},
    onPlayLastResult: () -> Unit,
    onExportVideo: () -> Unit,
    onExportBackground: () -> Unit = {},
    bgExportStatus: String? = null,
    bgExportProgress: Float = 0f,
    isBgExportRunning: Boolean = false,
    onExportAudioWav: () -> Unit,
    onExportFramePng: () -> Unit,
    onSaveDraft: () -> Unit,
    onOpenDrafts: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (project.audioTrack != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Campur Musik Latar (AAC) ke MP4", color = PanelAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Text("Masukkan musik latar, volume & pudar langsung ke hasil video.", color = PanelMuted, fontSize = 9.5.sp)
                }
                Switch(
                    checked = mixBgmIntoMp4,
                    onCheckedChange = onToggleMixBgm,
                    colors = SwitchDefaults.colors(checkedTrackColor = PanelAccent)
                )
            }
            if (mixBgmIntoMp4) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Pertahankan Audio Asli Klip", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("Gabungkan suara video (yang tidak dibisukan) dengan musik latar.", color = PanelMuted, fontSize = 9.sp)
                    }
                    Switch(
                        checked = keepOriginalClipAudio,
                        onCheckedChange = onToggleKeepOriginalAudio,
                        colors = SwitchDefaults.colors(checkedTrackColor = PanelGold)
                    )
                }
            }
        }
        if (lastResultLabel != null) {
            Surface(color = Color(0xFF0A3229), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().border(1.dp, EmeraldGreen, RoundedCornerShape(12.dp))) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(20.dp))
                    Text(lastResultLabel, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    TextButton(onClick = onPlayLastResult) { Text("Putar", color = EmeraldGreen, fontWeight = FontWeight.Bold) }
                }
            }
        }
        if (isProcessing) {
            LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp), color = PanelAccent)
            Text("Memproses ekspor... ${(progress * 100).toInt()}%", color = PanelGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onExportVideo,
                enabled = !isProcessing && project.clips.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = PanelAccent, contentColor = Color.Black),
                modifier = Modifier.weight(1f).height(48.dp).testTag("studio_export_video_btn")
            ) {
                Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (project.clips.size > 1) "Gabung MP4" else "Potong MP4", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onExportFramePng,
                enabled = !isProcessing && project.clips.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = PanelGold, contentColor = Color.Black),
                modifier = Modifier.weight(1f).height(48.dp).testTag("studio_export_frame_btn")
            ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Bingkai HD", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onExportAudioWav,
                enabled = !isProcessing && (project.audioTrack != null || project.mergeAudioTracks.size >= 2),
                modifier = Modifier.weight(1f).height(48.dp).testTag("studio_export_audio_btn")
            ) {
                Icon(Icons.Default.AudioFile, contentDescription = null, tint = PanelAccent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Audio WAV", color = Color.White, fontSize = 11.sp)
            }
            OutlinedButton(onClick = onSaveDraft, modifier = Modifier.weight(1f).height(48.dp)) {
                Icon(Icons.Default.Save, contentDescription = null, tint = PanelGold, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Simpan Draf", color = Color.White, fontSize = 11.sp)
            }
            OutlinedButton(onClick = onOpenDrafts, modifier = Modifier.height(48.dp)) {
                Icon(Icons.Default.FolderOpen, contentDescription = "Buka Draf", tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        if (isBgExportRunning || !bgExportStatus.isNullOrBlank()) {
            Surface(
                color = Color(0xFF0F1C5E),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().border(0.8.dp, PanelAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            ) {
                Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        bgExportStatus ?: "Antrean ekspor latar belakang aktif...",
                        color = if (isBgExportRunning) PanelGold else EmeraldGreen,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (isBgExportRunning) {
                        LinearProgressIndicator(
                            progress = { bgExportProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                            color = PanelAccent
                        )
                    }
                }
            }
        }
        OutlinedButton(
            onClick = onExportBackground,
            enabled = !isProcessing && !isBgExportRunning && project.clips.any { !it.isFreezeFrame },
            modifier = Modifier.fillMaxWidth().height(44.dp).testTag("studio_export_bg_btn")
        ) {
            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = PanelAccent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                if (isBgExportRunning) "Antrean Latar Belakang Berjalan..." else "Ekspor di Latar Belakang (WorkManager)",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(
            "MP4 diekspor cepat tanpa kehilangan kualitas (Potong/Gabung). Mode latar belakang tetap aman saat layar diminimalkan.",
            color = PanelMuted,
            fontSize = 10.sp
        )
    }
}

@Composable
internal fun StudioAddTextDialog(
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Teks Baru") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Masukkan teks / judul / subtitle") },
                singleLine = false,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("studio_text_dialog_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onAdd(text.trim()) },
                enabled = text.isNotBlank()
            ) { Text("Tambahkan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
internal fun StudioDraftsDialog(
    drafts: List<StudioDraftSummary>,
    onLoad: (String) -> Unit,
    onDelete: (String) -> Unit,
    onExportProjectJson: () -> Unit = {},
    onImportProjectJson: () -> Unit = {},
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Proyek / Draf Studio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onExportProjectJson,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("studio_export_project_json_btn")
                    ) {
                        Text("Cadangkan .json", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onImportProjectJson,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("studio_import_project_json_btn")
                    ) {
                        Text("Impor .json", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (drafts.isEmpty()) {
                    Text("Belum ada draf tersimpan. Gunakan tombol Simpan Draf atau Cadangkan .json untuk mengamankan proyek Anda.")
                } else {
                    var pendingDeleteDraft by remember { mutableStateOf<StudioDraftSummary?>(null) }
                    LazyColumn(modifier = Modifier.height(240.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(drafts, key = { it.id }) { d ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF182233),
                                modifier = Modifier.fillMaxWidth().clickable { onLoad(d.id) }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(d.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${d.clipCount} klip • ${formatStudioTimecode(d.durationMs)}", color = PanelMuted, fontSize = 11.sp)
                                    }
                                    IconButton(onClick = { pendingDeleteDraft = d }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus draft", tint = Color(0xFFFF595E))
                                    }
                                }
                            }
                        }
                    }
                    val draftToDelete = pendingDeleteDraft
                    if (draftToDelete != null) {
                        AlertDialog(
                            onDismissRequest = { pendingDeleteDraft = null },
                            title = { Text("Hapus draf?") },
                            text = { Text("Draf \"${draftToDelete.title}\" akan dihapus permanen.") },
                            confirmButton = {
                                TextButton(onClick = { pendingDeleteDraft = null; onDelete(draftToDelete.id) }) {
                                    Text("Hapus", color = Color(0xFFFF595E), fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { pendingDeleteDraft = null }) { Text("Batal") }
                            }
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } }
    )
}

@Composable
internal fun StudioExportSettingsDialog(
    project: StudioProjectState,
    outputName: String,
    mixBgmIntoMp4: Boolean = true,
    onToggleMixBgm: (Boolean) -> Unit = {},
    keepOriginalClipAudio: Boolean = true,
    onToggleKeepOriginalAudio: (Boolean) -> Unit = {},
    onOutputNameChange: (String) -> Unit,
    onSelectResolution: (EditorExportResolution) -> Unit,
    onSelectFps: (Int) -> Unit,
    onExportVideo: () -> Unit,
    onExportFramePng: () -> Unit,
    onExportAudioWav: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ekspor Video Editor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = outputName,
                    onValueChange = onOutputNameChange,
                    label = { Text("Nama file hasil") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Resolusi Target", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EditorExportResolution.entries.forEach { res ->
                        StudioPillChip(res.shortLabel, project.resolution == res, res == EditorExportResolution.UHD_4K) {
                            onSelectResolution(res)
                        }
                    }
                }
                Text("Laju Bingkai (FPS)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(24, 30, 60).forEach { fps ->
                        StudioPillChip("${fps} fps", project.fps == fps, fps == 60) {
                            onSelectFps(fps)
                        }
                    }
                }
                if (project.audioTrack != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("Campur Musik Latar (AAC)", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                            Text("Gabungkan musik latar + pudar ke dalam file MP4.", fontSize = 9.5.sp, color = PanelMuted)
                        }
                        Switch(checked = mixBgmIntoMp4, onCheckedChange = onToggleMixBgm)
                    }
                    if (mixBgmIntoMp4) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text("Pertahankan Audio Asli Klip", fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                Text("Padukan suara asli video di bawah BGM.", fontSize = 9.sp, color = PanelMuted)
                            }
                            Switch(checked = keepOriginalClipAudio, onCheckedChange = onToggleKeepOriginalAudio)
                        }
                    }
                }
                val freezeCount = project.clips.count { it.isFreezeFrame }
                if (freezeCount > 0) {
                    Surface(
                        color = Color(0xFF332004),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().border(0.8.dp, PanelGold.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            "Info: $freezeCount klip Bingkai Beku akan dilewati pada ekspor MP4 cepat (tetap tampil di Frame HD PNG).",
                            color = PanelGold,
                            fontSize = 9.5.sp,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                val bitrateMbps = when (project.resolution) {
                    EditorExportResolution.HD_720 -> 5f
                    EditorExportResolution.FHD_1080 -> 10f
                    EditorExportResolution.UHD_4K -> 24f
                } * (project.fps / 30f).coerceAtLeast(0.8f)
                val estMb = ((project.totalDurationMs / 1000f) * bitrateMbps / 8f).coerceAtLeast(0.5f)
                Surface(color = PanelCard, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Ringkasan Proyek: ${project.clips.size} klip • ${formatStudioTimecode(project.totalDurationMs)}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Filter: ${StudioPresets.filterById(project.filterId).name} • Teks: ${project.textOverlays.size} • Stiker: ${project.stickerOverlays.size} • PiP: ${project.pipOverlays.size}",
                            color = PanelMuted,
                            fontSize = 10.sp
                        )
                        Text(
                            "Estimasi Ukuran: ~${String.format(java.util.Locale.US, "%.1f", estMb)} MB (${project.resolution.shortLabel} ${project.fps}fps)",
                            color = PanelAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    "Multi-klip akan menghormati titik potong & status mute tiap klip. Aktifkan Campur Musik Latar untuk memasukkan audio BGM ke MP4.",
                    fontSize = 10.5.sp
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { onDismiss(); onExportFramePng() }, enabled = project.clips.isNotEmpty()) {
                    Text("Frame PNG")
                }
                if (project.audioTrack != null || project.mergeAudioTracks.size >= 2) {
                    TextButton(onClick = { onDismiss(); onExportAudioWav() }) {
                        Text("Audio WAV")
                    }
                }
                Button(onClick = { onDismiss(); onExportVideo() }, enabled = project.clips.isNotEmpty()) {
                    Text("Ekspor MP4")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
internal fun StudioEditTextDialog(
    initialText: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(initialText) { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Isi Teks") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Ubah teks / subtitle") },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("studio_edit_text_input")
            )
        },
        confirmButton = {
            Button(onClick = { if (text.isNotBlank()) onSave(text.trim()) }, enabled = text.isNotBlank()) {
                Text("Simpan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
internal fun StudioRenameProjectDialog(
    currentTitle: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(currentTitle) { mutableStateOf(currentTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Nama Proyek") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(40) },
                label = { Text("Nama proyek / draft") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("studio_rename_project_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onSave(title.trim()) },
                enabled = title.isNotBlank()
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
internal fun StudioAutoCaptionDialog(
    onGenerate: (script: String, template: EditorSubtitleTemplate) -> Unit,
    onDismiss: () -> Unit
) {
    var script by remember { mutableStateOf("") }
    var selectedTpl by remember { mutableStateOf(EditorSubtitleTemplate.KARAOKE_GOLD) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Teks Otomatis dari Naskah") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Tempel lirik atau naskah (pisahkan baris atau kalimat). Subtitle akan otomatis dibagi merata sepanjang durasi video.",
                    fontSize = 11.sp
                )
                OutlinedTextField(
                    value = script,
                    onValueChange = { script = it },
                    label = { Text("Tempel lirik / narasi di sini...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("studio_auto_caption_input")
                )
                Text("Pilih Template Subtitle", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EditorSubtitleTemplate.entries.forEach { tpl ->
                        StudioPillChip(tpl.label, selectedTpl == tpl, true) { selectedTpl = tpl }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (script.isNotBlank()) onGenerate(script.trim(), selectedTpl) },
                enabled = script.isNotBlank()
            ) { Text("Buat Subtitle") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
internal fun StudioVoiceoverRecorderDialog(
    onRecorded: (uri: String, name: String, durationMs: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableStateOf(0L) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var outFile by remember { mutableStateOf<File?>(null) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (!granted) errorMsg = "Izin mikrofon diperlukan untuk merekam voiceover."
    }

    fun stopAndFinish(deliver: Boolean) {
        val rec = recorder
        recorder = null
        isRecording = false
        runCatching { rec?.stop() }
        runCatching { rec?.release() }
        val file = outFile
        if (deliver && file != null && file.exists() && file.length() > 512L) {
            onRecorded(Uri.fromFile(file).toString(), file.name, elapsedMs.coerceAtLeast(1000L))
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(100L)
            elapsedMs += 100L
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
        }
    }

    AlertDialog(
        onDismissRequest = { stopAndFinish(false); onDismiss() },
        title = { Text("Rekam Sulih Suara Studio") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (isRecording) "Sedang Merekam..." else "Siap merekam narasi langsung ke trek audio.",
                    fontWeight = FontWeight.Bold,
                    color = if (isRecording) Color(0xFFFF595E) else Color.White
                )
                Text(formatStudioTimecode(elapsedMs), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = PanelAccent)
                val errText = errorMsg
                if (errText != null) {
                    Text(errText, color = Color(0xFFFF6B6B), fontSize = 11.sp)
                }
                if (!hasPermission) {
                    Button(onClick = { permLauncher.launch(Manifest.permission.RECORD_AUDIO) }) {
                        Text("Izinkan Mikrofon")
                    }
                } else {
                    Button(
                        onClick = {
                            if (isRecording) {
                                stopAndFinish(true)
                            } else {
                                errorMsg = null
                                elapsedMs = 0L
                                val dir = File(context.cacheDir, "studio_vo").apply { mkdirs() }
                                val target = File(dir, "Voiceover_${System.currentTimeMillis() % 100000}.m4a")
                                outFile = target
                                val created = runCatching {
                                    @Suppress("DEPRECATION")
                                    val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
                                    r.setAudioSource(MediaRecorder.AudioSource.MIC)
                                    r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                                    r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                                    r.setAudioSamplingRate(44100)
                                    r.setAudioEncodingBitRate(128000)
                                    r.setOutputFile(target.absolutePath)
                                    r.prepare()
                                    r.start()
                                    r
                                }
                                created.onSuccess { r ->
                                    recorder = r
                                    isRecording = true
                                }.onFailure { err ->
                                    errorMsg = err.localizedMessage ?: "Gagal memulai perekam suara."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) Color(0xFFFF595E) else PanelAccent,
                            contentColor = Color.Black
                        )
                    ) {
                        Icon(if (isRecording) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isRecording) "Berhenti & Gunakan" else "Mulai Rekam")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { stopAndFinish(false); onDismiss() }) { Text("Batal") } }
    )
}

@Composable
internal fun StudioDevicePerformanceDialog(
    report: com.example.media.DevicePerformanceReport,
    previewModeOverride: String = "AUTO",
    onSelectPreviewMode: (String) -> Unit = {},
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val tierColor = report.tier.badgeColorHex.toComposeColor()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF091347),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFD5E1FF),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(color = tierColor.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        report.tier.shortLabel,
                        color = tierColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(report.tier.title, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(report.statusHint, fontSize = 11.5.sp, color = Color(0xFFCBD5E1))
                Spacer(Modifier.height(4.dp))
                Text("Mode Pratinjau Adaptif", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PanelAccent)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("AUTO" to "Otomatis", "HEMAT" to "FX Hemat", "PENUH" to "FX Penuh").forEach { (key, label) ->
                        StudioPillChip(label, previewModeOverride == key, key == "HEMAT") {
                            onSelectPreviewMode(key)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                DeviceSpecRow("Perangkat", report.manufacturerModel)
                DeviceSpecRow("OS", report.androidVersionLabel)
                DeviceSpecRow("Arsitektur ABI", "${report.primaryAbi}${if (report.isArm64) " (64-bit)" else " (32-bit)"}")
                DeviceSpecRow("RAM Total / Bebas", "${report.ramGbLabel} / ${report.freeRamGbLabel}${if (report.isLowRamDevice) " • Go" else ""}")
                DeviceSpecRow("CPU Core", "${report.cpuCores} core")
                DeviceSpecRow("Baterai & Suhu", "${report.batteryPercent}% • ${String.format(java.util.Locale.US, "%.1f", report.batteryTempC)}°C (${report.thermalLevel.label})")
                DeviceSpecRow("Hemat Daya", if (report.isPowerSaveMode) "Aktif" else "Nonaktif")
                DeviceSpecRow("Pratinjau Adaptif", "${report.maxPreviewLongEdge}px • FX Berat: ${if (report.enableHeavyRealtimeFx) "Aktif" else "Hemat"}")
                DeviceSpecRow("Segmen Nada Audio", "${report.pitchAnalysisChunkSeconds} dtk/segmen • Maks ${report.recommendedAudioMaxSeconds} dtk")
                DeviceSpecRow("Encoder H.264", report.h264Encoder?.summary ?: "Tidak terdeteksi")
                DeviceSpecRow("Encoder HEVC", report.hevcEncoder?.summary ?: "Opsional")
                DeviceSpecRow("Dukungan Ekspor 4K", if (report.supports4KExport) "Didukung Perangkat" else "Rekomendasi 1080p")
                Spacer(Modifier.height(4.dp))
                Text(
                    "Penyesuaian performa hanya meringankan pratinjau sementara—resolusi hasil ekspor tetap sesuai pilihan Anda.",
                    fontSize = 10.sp,
                    color = PanelGold
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = PanelAccent, contentColor = Color.Black)
            ) { Text("Tutup", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onRefresh) { Text("Periksa Ulang", color = PanelGold) }
        }
    )
}

@Composable
private fun DeviceSpecRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 11.sp, color = PanelMuted, modifier = Modifier.weight(0.45f))
        Text(value, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.55f))
    }
}

@Composable
internal fun StudioMissingMediaRelinkDialog(
    missingItems: List<com.example.media.StudioEditorProjectStore.MissingMediaItem>,
    onRelinkItem: (com.example.media.StudioEditorProjectStore.MissingMediaItem) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF091347),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFD5E1FF),
        title = { Text("Tautkan Ulang Media (${missingItems.size})", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Beberapa file sumber tidak dapat diakses (mungkin dipindahkan atau diganti nama). Pilih ulang file melalui pemilih sistem Android tanpa perlu izin penyimpanan penuh.",
                    fontSize = 11.sp,
                    color = PanelMuted
                )
                missingItems.forEach { item ->
                    Surface(
                        color = Color(0xFF0F1C5E),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.kind, color = PanelGold, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                                Text(item.name, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = { onRelinkItem(item) },
                                colors = ButtonDefaults.buttonColors(containerColor = PanelAccent, contentColor = Color.Black),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Text("Pilih", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Nanti Saja", color = Color.White) } }
    )
}


