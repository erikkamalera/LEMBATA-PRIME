package com.example.ui.screens.videoeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiTranslateUiState
import com.example.ai.AiVideoPlan
import com.example.ai.VideoAiParsers
import com.example.ai.VideoAiViewModel
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import com.example.media.EditorAspectRatio
import com.example.media.EditorSfxPreset
import com.example.media.formatStudioTimecode
import com.example.ui.screens.aimusic.AiStudioColors
import com.example.ui.screens.aimusic.StudioCard
import com.example.ui.screens.aimusic.StudioInfoBanner
import com.example.ui.screens.aimusic.StudioLabeledSlider
import com.example.ui.screens.aimusic.StudioPillButton
import com.example.ui.screens.aimusic.StudioSectionHeader
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun VideoTimelineTab(
    state: VideoEditorStudioState,
    onNewProject: () -> Unit,
    onAddClip: () -> Unit,
    onAddOverlay: () -> Unit,
    onSelectClip: (Int) -> Unit,
    onSplitClip: () -> Unit,
    onDuplicateClip: () -> Unit,
    onDeleteClip: () -> Unit,
    onReplaceClip: () -> Unit,
    onFreezeClip: () -> Unit,
    onUpdateClip: ((VideoStudioClip) -> VideoStudioClip) -> Unit,
    onUpdateRatio: (EditorAspectRatio) -> Unit,
    onJumpToAudio: () -> Unit,
    onJumpToText: () -> Unit,
    onOpenFullEngine: () -> Unit
) {
    val active = state.activeClip

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader(
                title = "Timeline & Klip",
                subtitle = "${state.clips.size} klip • ${state.texts.size} teks • ${state.overlayCount} overlay • ${formatStudioTimecode(state.totalDurationMs)}",
                accent = AiStudioColors.Cyan
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = "Proyek Baru",
                    onClick = onNewProject,
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ve_new_project_btn"
                )
                PremiumButton(
                    text = "Tambah Klip",
                    onClick = onAddClip,
                    tier = PremiumButtonTier.PRIMARY,
                    leadingIcon = Icons.Default.Add,
                    accentColor = AiStudioColors.Cyan,
                    contentColor = Color(0xFF040720),
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ve_add_clip_btn"
                )
            }
            PremiumButton(
                text = "Buka Layar Penuh Timeline & Ekspor Video",
                onClick = onOpenFullEngine,
                tier = PremiumButtonTier.PRIMARY,
                leadingIcon = Icons.Default.PlayArrow,
                accentColor = AiStudioColors.Magenta,
                contentColor = Color.White,
                fontSize = 12.sp,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "ve_open_full_engine_btn"
            )

            // Multi-track strip overview
            if (state.clips.isEmpty()) {
                Text("Timeline kosong. Tambahkan klip video atau foto.", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
            } else {
                Text("Jalur Video / Foto", fontSize = 11.sp, color = AiStudioColors.Cyan, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.clips.forEachIndexed { idx, clip ->
                        val selected = idx == state.selectedClipIdx
                        Column(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .width(124.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) AiStudioColors.Cyan.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                                    RoundedCornerShape(10.dp)
                                )
                                .border(1.dp, if (selected) AiStudioColors.Cyan else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                .clickable { onSelectClip(idx) }
                                .padding(8.dp)
                        ) {
                            Text(clip.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${formatStudioTimecode(clip.activeDurationMs)}${if (clip.reversed) " • BALIK" else ""}${if (clip.isFreeze) " • BEKU" else ""}",
                                color = AiStudioColors.Gold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioPillButton("Overlay (${state.overlayCount})", state.overlayCount > 0, AiStudioColors.Blue) { onAddOverlay() }
                    StudioPillButton("Audio: ${state.audioTitle.ifBlank { "Kosong" }}", state.audioTitle.isNotBlank(), AiStudioColors.Green) { onJumpToAudio() }
                    StudioPillButton("Teks: ${state.texts.size} layer", state.texts.isNotEmpty(), AiStudioColors.Magenta) { onJumpToText() }
                }
            }
        }

        // Resize / Format
        StudioCard(accent = AiStudioColors.Gold) {
            StudioSectionHeader("Ukuran & Rasio Kanvas", accent = AiStudioColors.Gold, badge = state.ratio.label)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorAspectRatio.entries.forEach { r ->
                    StudioPillButton("${r.label} ${r.badge}", state.ratio == r, AiStudioColors.Gold) { onUpdateRatio(r) }
                }
            }
        }

        if (active != null) {
            StudioCard(accent = AiStudioColors.Magenta) {
                StudioSectionHeader("Aksi Klip: ${active.name}", accent = AiStudioColors.Magenta)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PremiumButton(
                        text = "Potong",
                        onClick = onSplitClip,
                        tier = PremiumButtonTier.SECONDARY,
                        leadingIcon = Icons.Default.ContentCut,
                        contentColor = Color.White,
                        fontSize = 11.5.sp,
                        cornerRadius = 11.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    )
                    PremiumButton(
                        text = "Gandakan",
                        onClick = onDuplicateClip,
                        tier = PremiumButtonTier.SECONDARY,
                        leadingIcon = Icons.Default.ContentCopy,
                        contentColor = Color.White,
                        fontSize = 11.5.sp,
                        cornerRadius = 11.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    )
                    PremiumButton(
                        text = "Ganti",
                        onClick = onReplaceClip,
                        tier = PremiumButtonTier.SECONDARY,
                        leadingIcon = Icons.Default.SwapHoriz,
                        contentColor = Color.White,
                        fontSize = 11.5.sp,
                        cornerRadius = 11.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    )
                    PremiumButton(
                        text = "Bekukan",
                        onClick = onFreezeClip,
                        tier = PremiumButtonTier.SECONDARY,
                        accentColor = AiStudioColors.Cyan,
                        contentColor = AiStudioColors.Cyan,
                        fontSize = 11.5.sp,
                        cornerRadius = 11.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    )
                    PremiumButton(
                        text = "Hapus",
                        onClick = onDeleteClip,
                        tier = PremiumButtonTier.DANGER,
                        leadingIcon = Icons.Default.Delete,
                        accentColor = AiStudioColors.Red,
                        contentColor = Color.White,
                        fontSize = 11.5.sp,
                        cornerRadius = 11.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                // Trim (strictly guarded so start <= end on every frame)
                val maxDur = active.durationMs.coerceAtLeast(1000L).toFloat()
                val safeStart = active.trimStartMs.toFloat().coerceIn(0f, maxDur)
                val safeEnd = active.trimEndMs.toFloat().coerceIn(safeStart, maxDur)
                Text("Potong Awal / Akhir", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                RangeSlider(
                    value = safeStart..safeEnd,
                    onValueChange = { r ->
                        val s = r.start.toLong().coerceIn(0L, maxDur.toLong())
                        val e = r.endInclusive.toLong().coerceIn((s + 300L).coerceAtMost(maxDur.toLong()), maxDur.toLong())
                        onUpdateClip { it.copy(trimStartMs = s, trimEndMs = e) }
                    },
                    valueRange = 0f..maxDur
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatStudioTimecode(active.trimStartMs), color = AiStudioColors.Gold, fontSize = 11.sp)
                    Text(formatStudioTimecode(active.trimEndMs), color = AiStudioColors.Gold, fontSize = 11.sp)
                }

                // Crop, Rotate, Flip, Reverse, Stabilize
                StudioLabeledSlider("Pangkas / Perbesar", "${String.format(Locale.US, "%.2fx", active.cropZoom)}", active.cropZoom, 1f..2.5f, AiStudioColors.Cyan, { z -> onUpdateClip { it.copy(cropZoom = z) } })
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioPillButton("Putar ${active.rotationDeg}°", active.rotationDeg != 0, AiStudioColors.Cyan) {
                        onUpdateClip { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) }
                    }
                    StudioPillButton("Balik H", active.flipH, AiStudioColors.Cyan) { onUpdateClip { it.copy(flipH = !it.flipH) } }
                    StudioPillButton("Balik V", active.flipV, AiStudioColors.Cyan) { onUpdateClip { it.copy(flipV = !it.flipV) } }
                    StudioPillButton("Mundur", active.reversed, AiStudioColors.Magenta) { onUpdateClip { it.copy(reversed = !it.reversed) } }
                    StudioPillButton("Stabilisasi", active.stabilized, AiStudioColors.Green) { onUpdateClip { it.copy(stabilized = !it.stabilized) } }
                    val isModified = active.cropZoom > 1.02f || active.rotationDeg != 0 || active.flipH || active.flipV || active.reversed || active.stabilized
                    if (isModified) {
                        StudioPillButton("Ulang Klip", false, AiStudioColors.Amber, "ve_edit_reset_clip_btn") {
                            onUpdateClip {
                                it.copy(cropZoom = 1f, rotationDeg = 0, flipH = false, flipV = false, reversed = false, stabilized = false)
                            }
                        }
                    }
                }

                // Mask & Blend
                Text("Bentuk Potongan", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MaskShape.entries.forEach { m ->
                        StudioPillButton(m.label, active.maskShape == m, AiStudioColors.Gold) { onUpdateClip { it.copy(maskShape = m) } }
                    }
                }
                Text("Paduan Gambar", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BlendModePreset.entries.forEach { b ->
                        StudioPillButton(b.label, active.blendMode == b, AiStudioColors.Blue) { onUpdateClip { it.copy(blendMode = b) } }
                    }
                }

                // Chroma Key
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Hapus Latar Hijau", color = Color.White, fontSize = 12.sp)
                    Switch(checked = active.chromaKeyEnabled, onCheckedChange = { en -> onUpdateClip { it.copy(chromaKeyEnabled = en) } })
                }
                if (active.chromaKeyEnabled) {
                    StudioLabeledSlider("Toleransi Warna", "${(active.chromaKeyTolerance * 100).toInt()}%", active.chromaKeyTolerance, 0.05f..0.75f, AiStudioColors.Green, { t -> onUpdateClip { it.copy(chromaKeyTolerance = t) } })
                }
            }
        }
    }
}

@Composable
fun VideoAiAutomationTab(
    state: VideoEditorStudioState,
    aiViewModel: VideoAiViewModel,
    onRunAutoCutBeat: () -> Unit,
    onAutoReframe: (EditorAspectRatio) -> Unit,
    onGenerateShortClipCut: () -> Unit,
    onApplyPlanCaptions: (AiVideoPlan) -> Unit,
    onSpeakHook: (String) -> Unit,
    onAddImageClipToTimeline: (uri: String, label: String, durationSec: Int) -> Unit,
    onMediaSaved: (uri: String, fileName: String, isVideo: Boolean) -> Unit,
    onPlayVideo: (uri: String, fileName: String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioInfoBanner(
            text = "Buat storyboard, hook, skrip, terjemahan subtitle, dan gambar langsung di studio. Pembuatan video gerak penuh terhubung ke layanan awan.",
            accent = AiStudioColors.Cyan
        )

        // Stage 1 & Stage 2 AI Video Creation Studio
        VideoAiStudioSection(
            viewModel = aiViewModel,
            activeRatio = state.ratio,
            onApplyPlanCaptions = onApplyPlanCaptions,
            onSpeakHook = onSpeakHook,
            onAddImageClipToTimeline = onAddImageClipToTimeline,
            onMediaSaved = onMediaSaved,
            onPlayVideo = onPlayVideo
        )

        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader("AutoCut & Reframe", subtitle = "Otomatisasi cepat di perangkat", accent = AiStudioColors.Cyan, badge = "LOKAL")
            PremiumButton(
                text = "AutoCut Sinkron Musik (${if (state.detectedBpm > 0) "${state.detectedBpm.roundToInt()} BPM" else "4 ketukan/klip"})",
                onClick = onRunAutoCutBeat,
                enabled = state.clips.isNotEmpty(),
                tier = PremiumButtonTier.PRIMARY,
                accentColor = AiStudioColors.Cyan,
                contentColor = Color(0xFF040720),
                fontSize = 12.5.sp,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "ve_autocut_btn"
            )
            Text("AI Auto Reframe Cepat:", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(EditorAspectRatio.TIKTOK_9_16, EditorAspectRatio.YOUTUBE_16_9, EditorAspectRatio.INSTAGRAM_1_1, EditorAspectRatio.PORTRAIT_4_5).forEach { r ->
                    StudioPillButton("Reframe ${r.label}", state.ratio == r, AiStudioColors.Gold) { onAutoReframe(r) }
                }
            }
            PremiumButton(
                text = "Buat Highlight Klip Pendek (≤15 detik)",
                onClick = onGenerateShortClipCut,
                enabled = state.clips.isNotEmpty(),
                tier = PremiumButtonTier.SECONDARY,
                contentColor = Color.White,
                fontSize = 12.sp,
                cornerRadius = 12.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }

        StudioCard(accent = AiStudioColors.Magenta) {
            StudioSectionHeader("Fitur Visi Lanjutan", accent = AiStudioColors.Magenta, badge = "ONLINE")
            listOf(
                "AI Background Removal" to "Hapus latar subjek tanpa green screen (server segmentation).",
                "AI Video Enhancement" to "Upscaling & denoise neural frame-by-frame.",
                "AI Object Tracking" to "Lacak objek bergerak lintas frame.",
                "AI Face Retouch & Relight" to "Perbaikan kulit, wajah & pencahayaan subjek AI.",
                "AI Object Removal" to "Inpainting penghapus objek pada klip."
            ).forEach { (title, desc) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(desc, color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                    }
                    Text("Online", color = AiStudioColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun VideoAudioMusicTab(
    state: VideoEditorStudioState,
    isDetectingBeat: Boolean,
    onAddMusic: () -> Unit,
    onExtractAudio: () -> Unit,
    onOpenVoiceover: () -> Unit,
    onApplySfx: (EditorSfxPreset) -> Unit,
    onUpdateState: ((VideoEditorStudioState) -> VideoEditorStudioState) -> Unit,
    onDetectBeat: () -> Unit,
    onSpeakTts: (String) -> Unit
) {
    var ttsText by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(accent = AiStudioColors.Green) {
            StudioSectionHeader(
                title = "Audio & Musik",
                subtitle = if (state.audioTitle.isBlank()) "Belum ada musik latar dipilih" else "Musik: ${state.audioTitle}",
                accent = AiStudioColors.Green
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = "Tambah Musik",
                    onClick = onAddMusic,
                    tier = PremiumButtonTier.SUCCESS,
                    leadingIcon = Icons.Default.MusicNote,
                    accentColor = AiStudioColors.Green,
                    contentColor = Color(0xFF040720),
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ve_add_music_btn"
                )
                PremiumButton(
                    text = "Ambil Audio",
                    onClick = onExtractAudio,
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f)
                )
            }
            PremiumButton(
                text = "Rekam Suara / Pisah Vokal",
                onClick = onOpenVoiceover,
                tier = PremiumButtonTier.SECONDARY,
                leadingIcon = Icons.Default.RecordVoiceOver,
                accentColor = AiStudioColors.Cyan,
                contentColor = Color.White,
                fontSize = 12.sp,
                cornerRadius = 12.dp,
                modifier = Modifier.fillMaxWidth()
            )

            StudioLabeledSlider("Volume Audio", "${(state.audioVolume * 100).toInt()}%", state.audioVolume, 0f..1.5f, AiStudioColors.Green, { v -> onUpdateState { it.copy(audioVolume = v) } })
            StudioLabeledSlider("Fade In", "${state.audioFadeInMs} ms", state.audioFadeInMs.toFloat(), 0f..5000f, AiStudioColors.Cyan, { f -> onUpdateState { it.copy(audioFadeInMs = f.roundToInt().toLong()) } })
            StudioLabeledSlider("Fade Out", "${state.audioFadeOutMs} ms", state.audioFadeOutMs.toFloat(), 0f..5000f, AiStudioColors.Cyan, { f -> onUpdateState { it.copy(audioFadeOutMs = f.roundToInt().toLong()) } })
            StudioLabeledSlider("Reduksi Derau", "${(state.noiseReduction * 100).toInt()}%", state.noiseReduction, 0f..1f, AiStudioColors.Amber, { n -> onUpdateState { it.copy(noiseReduction = n) } })
            StudioLabeledSlider("Peningkatan Vokal", "${(state.voiceEnhance * 100).toInt()}%", state.voiceEnhance, 0f..1f, AiStudioColors.Magenta, { e -> onUpdateState { it.copy(voiceEnhance = e) } })

            Text("Pengubah Suara", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VoiceChangerPreset.entries.forEach { vc ->
                    StudioPillButton(vc.label, state.voiceChanger == vc, AiStudioColors.Magenta) { onUpdateState { it.copy(voiceChanger = vc) } }
                }
            }

            Text("Efek Suara", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorSfxPreset.entries.forEach { sfx ->
                    StudioPillButton(sfx.label, false, AiStudioColors.Gold) { onApplySfx(sfx) }
                }
            }
        }

        // Real Beat Detection & Beat Sync
        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader("Deteksi Ketukan & Sinkron", accent = AiStudioColors.Cyan, badge = if (state.detectedBpm > 0) "${state.detectedBpm.roundToInt()} BPM" else "-")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PremiumButton(
                    text = if (isDetectingBeat) "Mendeteksi..." else "Deteksi BPM",
                    onClick = onDetectBeat,
                    enabled = state.audioTitle.isNotBlank() && !isDetectingBeat,
                    isLoading = isDetectingBeat,
                    tier = PremiumButtonTier.PRIMARY,
                    leadingIcon = Icons.Default.GraphicEq,
                    accentColor = AiStudioColors.Cyan,
                    contentColor = Color(0xFF040720),
                    fontSize = 12.5.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ve_detect_beat_btn"
                )
                Switch(checked = state.beatSyncEnabled, onCheckedChange = { en -> onUpdateState { it.copy(beatSyncEnabled = en) } })
            }
            Text("Beat Sync menyelaraskan potongan AutoCut dengan tempo musik yang terdeteksi.", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
        }

        // Real Android TextToSpeech
        StudioCard(accent = AiStudioColors.Blue) {
            StudioSectionHeader("Teks ke Suara", accent = AiStudioColors.Blue)
            OutlinedTextField(
                value = ttsText,
                onValueChange = { ttsText = it },
                label = { Text("Tulis teks narasi untuk dibacakan...", color = Color.White.copy(alpha = 0.65f)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = AiStudioColors.Cyan,
                    focusedBorderColor = AiStudioColors.Cyan,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            PremiumButton(
                text = "Bacakan Teks (Suara)",
                onClick = { if (ttsText.isNotBlank()) onSpeakTts(ttsText.trim()) },
                tier = PremiumButtonTier.PRIMARY,
                accentColor = AiStudioColors.Blue,
                contentColor = Color(0xFF040720),
                fontSize = 12.5.sp,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "ve_tts_speak_btn"
            )
        }

        StudioInfoBanner(
            text = "Pastikan lisensi musik sesuai sebelum membagikan video ke platform publik.",
            accent = AiStudioColors.Amber
        )
    }
}

@Composable
fun VideoTextLyricsTab(
    state: VideoEditorStudioState,
    aiViewModel: VideoAiViewModel,
    onAddText: (text: String, template: String, anim: String, effect: String, karaoke: Boolean) -> Unit,
    onDeleteText: (String) -> Unit,
    onAutoCaptionFromScript: (String) -> Unit,
    onApplyTranslatedSubtitles: (List<String>) -> Unit,
    onImportFont: () -> Unit,
    onImportSrt: () -> Unit,
    onSpeakTts: (String) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var selectedTemplate by remember { mutableStateOf(VideoEditorCatalogs.TEXT_TEMPLATES.first()) }
    var selectedAnim by remember { mutableStateOf(VideoEditorCatalogs.TEXT_ANIMATIONS[2]) }
    var selectedEffect by remember { mutableStateOf(VideoEditorCatalogs.TEXT_EFFECTS[1]) }
    var karaokeMode by remember { mutableStateOf(false) }
    val langs = remember { VideoAiParsers.buildTranslationLanguages() }
    var targetLang by remember { mutableStateOf(langs.first()) }
    val translateState by aiViewModel.translateState.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(accent = AiStudioColors.Magenta) {
            StudioSectionHeader("Teks & Subtitle", subtitle = "Font aktif: ${state.importedFontName}", accent = AiStudioColors.Magenta)
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                label = { Text("Tulis teks, subtitle, atau skrip multi-baris...", color = Color.White.copy(alpha = 0.65f)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = AiStudioColors.Magenta,
                    focusedBorderColor = AiStudioColors.Magenta,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            Text("Template Teks", fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VideoEditorCatalogs.TEXT_TEMPLATES.forEach { t ->
                    StudioPillButton(t, selectedTemplate == t, AiStudioColors.Magenta) { selectedTemplate = t }
                }
            }
            Text("Animasi Teks", fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VideoEditorCatalogs.TEXT_ANIMATIONS.forEach { a ->
                    StudioPillButton(a, selectedAnim == a, AiStudioColors.Cyan) { selectedAnim = a }
                }
            }
            Text("Efek Teks", fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VideoEditorCatalogs.TEXT_EFFECTS.forEach { e ->
                    StudioPillButton(e, selectedEffect == e, AiStudioColors.Gold) { selectedEffect = e }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Mode Karaoke / Highlight Kata", color = Color.White, fontSize = 12.sp)
                Switch(checked = karaokeMode, onCheckedChange = { karaokeMode = it })
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = "Tambah Teks",
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onAddText(inputText.trim(), selectedTemplate, selectedAnim, selectedEffect, karaokeMode)
                            inputText = ""
                        }
                    },
                    tier = PremiumButtonTier.PRIMARY,
                    accentColor = AiStudioColors.Magenta,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                    testTag = "ve_add_text_btn"
                )
                PremiumButton(
                    text = "Subtitle Otomatis",
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onAutoCaptionFromScript(inputText)
                            inputText = ""
                        }
                    },
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = "Font (.ttf)",
                    onClick = onImportFont,
                    tier = PremiumButtonTier.SECONDARY,
                    leadingIcon = Icons.Default.UploadFile,
                    accentColor = AiStudioColors.Gold,
                    contentColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                )
                PremiumButton(
                    text = "Impor Lirik/Sub",
                    onClick = onImportSrt,
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            if (state.texts.isNotEmpty()) {
                state.texts.forEach { t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("${t.template} • ${t.animation}${if (t.karaokeHighlight) " • Karaoke" else ""}", color = AiStudioColors.Cyan, fontSize = 10.sp)
                        }
                        IconButton(onClick = { onSpeakTts(t.text) }) {
                            Icon(Icons.Default.RecordVoiceOver, contentDescription = "TTS", tint = AiStudioColors.Gold)
                        }
                        IconButton(onClick = { onDeleteText(t.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus teks", tint = AiStudioColors.Red)
                        }
                    }
                }
            }
        }

        // Stage 1: Real AI Subtitle Translation via Firebase AI Logic
        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader(
                title = "Terjemahan Subtitle",
                subtitle = "Terjemahkan seluruh baris subtitle secara otomatis",
                accent = AiStudioColors.Cyan,
                badge = "AI"
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                langs.forEach { lang ->
                    StudioPillButton(lang, targetLang == lang, AiStudioColors.Cyan) { targetLang = lang }
                }
            }
            val isTranslating = translateState is AiTranslateUiState.Loading
            PremiumButton(
                text = if (isTranslating) "Menerjemahkan..." else "Terjemahkan ${state.texts.size} Baris ke $targetLang",
                onClick = {
                    val lines = state.texts.map { it.text }.filter { it.isNotBlank() }
                    aiViewModel.translateSubtitleLines(lines, targetLang)
                },
                enabled = state.texts.isNotEmpty() && !isTranslating,
                isLoading = isTranslating,
                tier = PremiumButtonTier.PRIMARY,
                leadingIcon = Icons.Default.Translate,
                accentColor = AiStudioColors.Cyan,
                contentColor = Color(0xFF040720),
                fontSize = 12.5.sp,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "ve_ai_translate_btn"
            )
            when (val tr = translateState) {
                is AiTranslateUiState.Error -> Text(tr.message, color = AiStudioColors.Red, fontSize = 12.sp)
                is AiTranslateUiState.Success -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Hasil (${tr.targetLanguage}):", color = AiStudioColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        tr.lines.forEach { line ->
                            Text("• $line", color = Color.White, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        PremiumButton(
                            text = "Ganti Subtitle di Timeline",
                            onClick = {
                                onApplyTranslatedSubtitles(tr.lines)
                                aiViewModel.clearTranslateState()
                            },
                            tier = PremiumButtonTier.SUCCESS,
                            accentColor = AiStudioColors.Green,
                            contentColor = Color(0xFF040720),
                            fontSize = 12.5.sp,
                            cornerRadius = 12.dp,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "ve_ai_apply_translate_btn"
                        )
                    }
                }
                else -> Unit
            }
        }

        StudioInfoBanner(
            text = "Impor file .SRT/.LRC atau gunakan Subtitle Otomatis dan Terjemahan di atas untuk mengisi teks lebih cepat.",
            accent = AiStudioColors.Amber
        )
    }
}
