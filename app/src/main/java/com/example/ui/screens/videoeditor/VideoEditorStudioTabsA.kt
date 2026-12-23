package com.example.ui.screens.videoeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
                title = "1. Video Editor & Multi-Track Timeline",
                subtitle = "${state.clips.size} klip • ${state.texts.size} teks • ${state.overlayCount} overlay • ${formatStudioTimecode(state.totalDurationMs)}",
                accent = AiStudioColors.Cyan
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onNewProject, modifier = Modifier.weight(1f).testTag("ve_new_project_btn")) {
                    Text("Proyek Baru", color = Color.White, fontSize = 12.sp)
                }
                Button(
                    onClick = onAddClip,
                    colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Cyan, contentColor = Color(0xFF040720)),
                    modifier = Modifier.weight(1f).testTag("ve_add_clip_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah Klip", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            Button(
                onClick = onOpenFullEngine,
                colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Magenta),
                modifier = Modifier.fillMaxWidth().testTag("ve_open_full_engine_btn")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Buka Canvas Timeline & Ekspor Video (ExoPlayer/Media3)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            // Multi-track strip overview
            if (state.clips.isEmpty()) {
                Text("Timeline kosong. Tambahkan klip video atau foto.", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
            } else {
                Text("Track Video / Foto", fontSize = 11.sp, color = AiStudioColors.Cyan, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.clips.forEachIndexed { idx, clip ->
                        val selected = idx == state.selectedClipIdx
                        Column(
                            modifier = Modifier
                                .width(124.dp)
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
                                "${formatStudioTimecode(clip.activeDurationMs)}${if (clip.reversed) " • REV" else ""}${if (clip.isFreeze) " • FRZ" else ""}",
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
            StudioSectionHeader("Resize / Format Kanvas", accent = AiStudioColors.Gold, badge = state.ratio.label)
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
                    OutlinedButton(onClick = onSplitClip) {
                        Icon(Icons.Default.ContentCut, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(4.dp)); Text("Split", color = Color.White, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = onDuplicateClip) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(4.dp)); Text("Duplicate", color = Color.White, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = onReplaceClip) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(4.dp)); Text("Replace", color = Color.White, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = onFreezeClip) {
                        Text("Freeze", color = AiStudioColors.Cyan, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = onDeleteClip) {
                        Icon(Icons.Default.Delete, contentDescription = "Hapus klip", tint = AiStudioColors.Red)
                    }
                }

                // Trim (strictly guarded so start <= end on every frame)
                val maxDur = active.durationMs.coerceAtLeast(1000L).toFloat()
                val safeStart = active.trimStartMs.toFloat().coerceIn(0f, maxDur)
                val safeEnd = active.trimEndMs.toFloat().coerceIn(safeStart, maxDur)
                Text("Trim Awal / Akhir", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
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
                StudioLabeledSlider("Crop / Zoom", "${String.format(Locale.US, "%.2fx", active.cropZoom)}", active.cropZoom, 1f..2.5f, AiStudioColors.Cyan, { z -> onUpdateClip { it.copy(cropZoom = z) } })
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioPillButton("Rotate ${active.rotationDeg}°", active.rotationDeg != 0, AiStudioColors.Cyan) {
                        onUpdateClip { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) }
                    }
                    StudioPillButton("Flip H", active.flipH, AiStudioColors.Cyan) { onUpdateClip { it.copy(flipH = !it.flipH) } }
                    StudioPillButton("Flip V", active.flipV, AiStudioColors.Cyan) { onUpdateClip { it.copy(flipV = !it.flipV) } }
                    StudioPillButton("Reverse", active.reversed, AiStudioColors.Magenta) { onUpdateClip { it.copy(reversed = !it.reversed) } }
                    StudioPillButton("Stabilisasi", active.stabilized, AiStudioColors.Green) { onUpdateClip { it.copy(stabilized = !it.stabilized) } }
                }

                // Mask & Blend
                Text("Mask Shape", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MaskShape.entries.forEach { m ->
                        StudioPillButton(m.label, active.maskShape == m, AiStudioColors.Gold) { onUpdateClip { it.copy(maskShape = m) } }
                    }
                }
                Text("Blend Mode", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BlendModePreset.entries.forEach { b ->
                        StudioPillButton(b.label, active.blendMode == b, AiStudioColors.Blue) { onUpdateClip { it.copy(blendMode = b) } }
                    }
                }

                // Chroma Key
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Chroma Key (Green Screen)", color = Color.White, fontSize = 12.sp)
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
            text = "Tahap 1 aktif lewat Firebase AI Logic (Storyboard/Hook/Skrip/Terjemahan Subtitle, Gambar AI Nano Banana [memerlukan Blaze plan], dan Rakit Video MP4 lokal H.264). Tahap 2 menyediakan klien proxy HTTPS untuk video AI gerak penuh (Veo, Runway, Kling, Replicate).",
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
            StudioSectionHeader("AutoCut, Auto Reframe & Clip Generator", subtitle = "Otomatisasi lokal di perangkat", accent = AiStudioColors.Cyan, badge = "LOKAL")
            Button(
                onClick = onRunAutoCutBeat,
                enabled = state.clips.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Cyan, contentColor = Color(0xFF040720)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ve_autocut_btn")
            ) {
                Text("AutoCut Sinkron Musik (${if (state.detectedBpm > 0) "${state.detectedBpm.roundToInt()} BPM" else "4 ketukan/klip"})", fontWeight = FontWeight.Bold)
            }
            Text("AI Auto Reframe Cepat:", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(EditorAspectRatio.TIKTOK_9_16, EditorAspectRatio.YOUTUBE_16_9, EditorAspectRatio.INSTAGRAM_1_1, EditorAspectRatio.PORTRAIT_4_5).forEach { r ->
                    StudioPillButton("Reframe ${r.label}", state.ratio == r, AiStudioColors.Gold) { onAutoReframe(r) }
                }
            }
            OutlinedButton(onClick = onGenerateShortClipCut, enabled = state.clips.isNotEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Buat Highlight Klip Pendek (≤15 detik)", color = Color.White)
            }
        }

        StudioCard(accent = AiStudioColors.Magenta) {
            StudioSectionHeader("Fitur Visi AI Berat (Server Eksternal)", accent = AiStudioColors.Magenta, badge = "PROXY")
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
                    Text("Cloud", color = AiStudioColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                title = "3. Audio, Musik & Efek Suara",
                subtitle = if (state.audioTitle.isBlank()) "Belum ada musik latar dipilih" else "Musik: ${state.audioTitle}",
                accent = AiStudioColors.Green
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onAddMusic,
                    colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Green, contentColor = Color(0xFF040720)),
                    modifier = Modifier.weight(1f).testTag("ve_add_music_btn")
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add Music", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(onClick = onExtractAudio, modifier = Modifier.weight(1f)) {
                    Text("Extract Audio", color = Color.White, fontSize = 12.sp)
                }
            }
            OutlinedButton(onClick = onOpenVoiceover, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = AiStudioColors.Cyan)
                Spacer(Modifier.width(6.dp))
                Text("Rekam Voiceover / Vocal Isolation", color = Color.White, fontSize = 12.sp)
            }

            StudioLabeledSlider("Volume Audio", "${(state.audioVolume * 100).toInt()}%", state.audioVolume, 0f..1.5f, AiStudioColors.Green, { v -> onUpdateState { it.copy(audioVolume = v) } })
            StudioLabeledSlider("Fade In", "${state.audioFadeInMs} ms", state.audioFadeInMs.toFloat(), 0f..5000f, AiStudioColors.Cyan, { f -> onUpdateState { it.copy(audioFadeInMs = f.roundToInt().toLong()) } })
            StudioLabeledSlider("Fade Out", "${state.audioFadeOutMs} ms", state.audioFadeOutMs.toFloat(), 0f..5000f, AiStudioColors.Cyan, { f -> onUpdateState { it.copy(audioFadeOutMs = f.roundToInt().toLong()) } })
            StudioLabeledSlider("Noise Reduction", "${(state.noiseReduction * 100).toInt()}%", state.noiseReduction, 0f..1f, AiStudioColors.Amber, { n -> onUpdateState { it.copy(noiseReduction = n) } })
            StudioLabeledSlider("Voice Enhancement", "${(state.voiceEnhance * 100).toInt()}%", state.voiceEnhance, 0f..1f, AiStudioColors.Magenta, { e -> onUpdateState { it.copy(voiceEnhance = e) } })

            Text("Voice Changer Preset", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VoiceChangerPreset.entries.forEach { vc ->
                    StudioPillButton(vc.label, state.voiceChanger == vc, AiStudioColors.Magenta) { onUpdateState { it.copy(voiceChanger = vc) } }
                }
            }

            Text("Sound Effects (Generator SFX Nyata)", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorSfxPreset.entries.forEach { sfx ->
                    StudioPillButton(sfx.label, false, AiStudioColors.Gold) { onApplySfx(sfx) }
                }
            }
        }

        // Real Beat Detection & Beat Sync
        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader("Beat Detection & Beat Sync", accent = AiStudioColors.Cyan, badge = if (state.detectedBpm > 0) "${state.detectedBpm.roundToInt()} BPM" else "-")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onDetectBeat,
                    enabled = state.audioTitle.isNotBlank() && !isDetectingBeat,
                    colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Cyan, contentColor = Color(0xFF040720)),
                    modifier = Modifier.weight(1f).testTag("ve_detect_beat_btn")
                ) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (isDetectingBeat) "Mendeteksi..." else "Deteksi BPM", fontWeight = FontWeight.Bold)
                }
                Switch(checked = state.beatSyncEnabled, onCheckedChange = { en -> onUpdateState { it.copy(beatSyncEnabled = en) } })
            }
            Text("Beat Sync menyelaraskan potongan AutoCut dengan tempo musik yang terdeteksi.", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
        }

        // Real Android TextToSpeech
        StudioCard(accent = AiStudioColors.Blue) {
            StudioSectionHeader("Text to Speech (TTS Perangkat)", accent = AiStudioColors.Blue)
            OutlinedTextField(
                value = ttsText,
                onValueChange = { ttsText = it },
                label = { Text("Tulis teks narasi untuk dibacakan...") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Button(
                onClick = { if (ttsText.isNotBlank()) onSpeakTts(ttsText.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Blue, contentColor = Color(0xFF040720)),
                modifier = Modifier.fillMaxWidth().testTag("ve_tts_speak_btn")
            ) {
                Text("Putar Narasi Text to Speech", fontWeight = FontWeight.Bold)
            }
        }

        StudioInfoBanner(
            text = "Copyright / Audio Check memerlukan database sidik jari musik berlisensi (Content ID API eksternal) yang belum terintegrasi pada build offline ini.",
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
            StudioSectionHeader("4. Teks, Subtitle & Lirik", subtitle = "Font aktif: ${state.importedFontName}", accent = AiStudioColors.Magenta)
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                label = { Text("Tulis teks, subtitle, atau skrip multi-baris...") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            Text("Text Template", fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VideoEditorCatalogs.TEXT_TEMPLATES.forEach { t ->
                    StudioPillButton(t, selectedTemplate == t, AiStudioColors.Magenta) { selectedTemplate = t }
                }
            }
            Text("Text Animation", fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VideoEditorCatalogs.TEXT_ANIMATIONS.forEach { a ->
                    StudioPillButton(a, selectedAnim == a, AiStudioColors.Cyan) { selectedAnim = a }
                }
            }
            Text("Text Effects", fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f))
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
                Button(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onAddText(inputText.trim(), selectedTemplate, selectedAnim, selectedEffect, karaokeMode)
                            inputText = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Magenta),
                    modifier = Modifier.weight(1f).testTag("ve_add_text_btn")
                ) { Text("Add Text", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onAutoCaptionFromScript(inputText)
                            inputText = ""
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Auto Caption", color = Color.White, fontSize = 12.sp) }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onImportFont, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, tint = AiStudioColors.Gold)
                    Spacer(Modifier.width(4.dp)); Text("Font (.ttf)", color = Color.White, fontSize = 12.sp)
                }
                OutlinedButton(onClick = onImportSrt, modifier = Modifier.weight(1f)) {
                    Text("Impor SRT/LRC", color = Color.White, fontSize = 12.sp)
                }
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
                title = "Terjemahan Subtitle AI (Aktif)",
                subtitle = "Terjemahkan seluruh layer subtitle via Firebase AI Logic",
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
            Button(
                onClick = {
                    val lines = state.texts.map { it.text }.filter { it.isNotBlank() }
                    aiViewModel.translateSubtitleLines(lines, targetLang)
                },
                enabled = state.texts.isNotEmpty() && translateState !is AiTranslateUiState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Cyan, contentColor = Color(0xFF040720)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ve_ai_translate_btn")
            ) {
                if (translateState is AiTranslateUiState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color(0xFF040720), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Menerjemahkan...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.Translate, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Terjemahkan ${state.texts.size} Baris ke $targetLang", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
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
                        Button(
                            onClick = {
                                onApplyTranslatedSubtitles(tr.lines)
                                aiViewModel.clearTranslateState()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Green, contentColor = Color(0xFF040720)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ve_ai_apply_translate_btn")
                        ) {
                            Text("Ganti Subtitle di Timeline", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                else -> Unit
            }
        }

        StudioInfoBanner(
            text = "Auto Lyrics Speech-to-Text otomatis dari audio lagu memerlukan layanan transkripsi cloud eksternal; Anda dapat mengimpor file .SRT/.LRC atau memakai fitur Auto Caption & Terjemahan AI di atas.",
            accent = AiStudioColors.Amber
        )
    }
}
