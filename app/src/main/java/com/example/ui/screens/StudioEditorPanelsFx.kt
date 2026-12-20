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
        StudioLabeledSlider("Durasi Animasi (${String.format("%.1f", clip.animDurationMs / 1000f)}d)", clip.animDurationMs.toFloat(), 300f..2200f) { v ->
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
        StudioLabeledSlider("Durasi Transisi (${String.format("%.1f", clip.transitionDurationMs / 1000f)}d)", clip.transitionDurationMs.toFloat(), 200f..1500f) { v ->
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
        Text("Layer Overlay / Picture-in-Picture (PiP)", color = PanelGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
        }

        Text("Bingkai & Overlay Sinematik", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EditorFramePreset.entries.forEach { fr ->
                StudioPillChip(fr.label, project.framePreset == fr, fr.isPremium) { onChangeFrame(fr) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Watermark Brand", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                label = { Text("Teks Watermark", fontSize = 11.sp) },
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
    onPlayLastResult: () -> Unit,
    onExportVideo: () -> Unit,
    onExportAudioWav: () -> Unit,
    onExportFramePng: () -> Unit,
    onSaveDraft: () -> Unit,
    onOpenDrafts: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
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
                modifier = Modifier.weight(1f).height(46.dp).testTag("studio_export_video_btn")
            ) {
                Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (project.clips.size > 1) "Gabung MP4" else "Potong MP4", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onExportFramePng,
                enabled = !isProcessing && project.clips.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = PanelGold, contentColor = Color.Black),
                modifier = Modifier.weight(1f).height(46.dp).testTag("studio_export_frame_btn")
            ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Frame HD", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onExportAudioWav,
                enabled = !isProcessing && (project.audioTrack != null || project.mergeAudioTracks.size >= 2),
                modifier = Modifier.weight(1f).height(42.dp).testTag("studio_export_audio_btn")
            ) {
                Icon(Icons.Default.AudioFile, contentDescription = null, tint = PanelAccent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Audio WAV", color = Color.White, fontSize = 11.sp)
            }
            OutlinedButton(onClick = onSaveDraft, modifier = Modifier.weight(1f).height(42.dp)) {
                Icon(Icons.Default.Save, contentDescription = null, tint = PanelGold, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Simpan Draft", color = Color.White, fontSize = 11.sp)
            }
            OutlinedButton(onClick = onOpenDrafts, modifier = Modifier.height(42.dp)) {
                Icon(Icons.Default.FolderOpen, contentDescription = "Buka Draft", tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        Text(
            "MP4 diekspor cepat tanpa kehilangan kualitas (Potong/Gabung). Frame HD PNG menyertakan filter, warna, efek, bingkai, teks & stiker.",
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
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Proyek / Draft Studio") },
        text = {
            if (drafts.isEmpty()) {
                Text("Belum ada draft tersimpan. Gunakan tombol Simpan Draft untuk menyimpan progres edit Anda.")
            } else {
                LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                IconButton(onClick = { onDelete(d.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus draft", tint = Color(0xFFFF595E))
                                }
                            }
                        }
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
                Text("Frame Rate (FPS)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(24, 30, 60).forEach { fps ->
                        StudioPillChip("${fps} fps", project.fps == fps, fps == 60) {
                            onSelectFps(fps)
                        }
                    }
                }
                val bitrateMbps = when (project.resolution) {
                    EditorExportResolution.HD_720 -> 5f
                    EditorExportResolution.FHD_1080 -> 10f
                    EditorExportResolution.UHD_4K -> 24f
                } * (project.fps / 30f).coerceAtLeast(0.8f)
                val estMb = ((project.totalDurationMs / 1000f) * bitrateMbps / 8f).coerceAtLeast(0.5f)
                Surface(color = Color(0xFF182233), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Ringkasan Proyek: ${project.clips.size} klip • ${formatStudioTimecode(project.totalDurationMs)}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Filter: ${StudioPresets.filterById(project.filterId).name} • Teks: ${project.textOverlays.size} • Stiker: ${project.stickerOverlays.size}",
                            color = PanelMuted,
                            fontSize = 10.sp
                        )
                        Text(
                            "Estimasi Ukuran Video: ~${String.format("%.1f", estMb)} MB (${project.resolution.shortLabel} ${project.fps}fps)",
                            color = PanelAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    "Pilih ekspor cepat MP4 (Potong/Gabung Lossless), Frame HD PNG (termasuk filter/efek/teks/stiker), atau Audio WAV.",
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
