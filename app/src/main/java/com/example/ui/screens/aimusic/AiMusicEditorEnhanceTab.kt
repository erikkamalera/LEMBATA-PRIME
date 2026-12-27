package com.example.ui.screens.aimusic

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.AudioEditState
import com.example.media.AudioEnhanceParams
import com.example.media.formatStudioTimecode
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AiMusicEditorEnhanceTab(
    hasActiveTrack: Boolean,
    waveform: FloatArray,
    durationMs: Long,
    playheadFraction: Float,
    editState: AudioEditState,
    canUndo: Boolean,
    canRedo: Boolean,
    enhanceParams: AudioEnhanceParams,
    isProcessing: Boolean,
    onUpdateEdit: (AudioEditState) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onAddMarker: () -> Unit,
    onUpdateEnhance: (AudioEnhanceParams) -> Unit,
    onApplyAndPreview: () -> Unit,
    onExportEdited: () -> Unit,
    onOpenVoiceRecorder: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Non-destructive audio editor
        StudioCard(accent = AiStudioColors.Cyan) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    StudioSectionHeader(
                        title = "Editor Audio Profesional",
                        subtitle = "Aman (file asli terjaga) • Potong, Halus, Mundur, Gerbang Bising",
                        accent = AiStudioColors.Cyan
                    )
                }
                IconButton(onClick = onUndo, enabled = canUndo) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Urungkan", tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.25f))
                }
                IconButton(onClick = onRedo, enabled = canRedo) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Ulangi", tint = if (canRedo) Color.White else Color.White.copy(alpha = 0.25f))
                }
            }

            StudioWaveformCanvas(
                waveform = if (waveform.isNotEmpty()) waveform else FloatArray(32) { 0.15f },
                playheadFraction = playheadFraction,
                loopStartFrac = editState.trimStartFrac,
                loopEndFrac = editState.trimEndFrac,
                showLoopRange = true,
                accent = AiStudioColors.Cyan,
                modifier = Modifier.fillMaxWidth().height(72.dp)
            )

            Text("Potong Rentang Aktif", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            RangeSlider(
                value = editState.trimStartFrac..editState.trimEndFrac,
                onValueChange = { r ->
                    onUpdateEdit(editState.copy(trimStartFrac = r.start, trimEndFrac = r.endInclusive.coerceAtLeast(r.start + 0.02f)))
                },
                valueRange = 0f..1f
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Mulai: ${formatStudioTimecode((editState.trimStartFrac * durationMs).toLong())}", color = AiStudioColors.Gold, fontSize = 11.sp)
                Text("Akhir: ${formatStudioTimecode((editState.trimEndFrac * durationMs).toLong())}", color = AiStudioColors.Gold, fontSize = 11.sp)
            }

            StudioLabeledSlider("Penguat Suara", "${String.format(Locale.US, "%+.1f", editState.gainDb)} dB", editState.gainDb, -18f..12f, AiStudioColors.Cyan, { onUpdateEdit(editState.copy(gainDb = it)) })
            StudioLabeledSlider("Muncul Pelan", "${editState.fadeInMs} ms", editState.fadeInMs.toFloat(), 0f..5000f, AiStudioColors.Green, { onUpdateEdit(editState.copy(fadeInMs = it.roundToInt().toLong())) })
            StudioLabeledSlider("Hilang Pelan", "${editState.fadeOutMs} ms", editState.fadeOutMs.toFloat(), 0f..5000f, AiStudioColors.Green, { onUpdateEdit(editState.copy(fadeOutMs = it.roundToInt().toLong())) })
            StudioLabeledSlider("Gerbang Bising Dasar", "${(editState.noiseGateLevel * 100).toInt()}%", editState.noiseGateLevel, 0f..1f, AiStudioColors.Amber, { onUpdateEdit(editState.copy(noiseGateLevel = it)) })

            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StudioPillButton("Normalisasi", editState.normalized, AiStudioColors.Green) { onUpdateEdit(editState.copy(normalized = !editState.normalized)) }
                StudioPillButton("Mundur", editState.reversed, AiStudioColors.Magenta) { onUpdateEdit(editState.copy(reversed = !editState.reversed)) }
                StudioPillButton("Hapus Hening", editState.silenceRemoved, AiStudioColors.Amber) { onUpdateEdit(editState.copy(silenceRemoved = !editState.silenceRemoved)) }
                PremiumButton(
                    text = "Penanda (${editState.markersMs.size})",
                    onClick = onAddMarker,
                    tier = PremiumButtonTier.SECONDARY,
                    leadingIcon = Icons.Default.BookmarkAdd,
                    accentColor = AiStudioColors.Gold,
                    contentColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                )
                val editModified = editState.trimStartFrac > 0.005f ||
                    editState.trimEndFrac < 0.995f ||
                    kotlin.math.abs(editState.gainDb) > 0.1f ||
                    editState.fadeInMs > 0L ||
                    editState.fadeOutMs > 0L ||
                    editState.noiseGateLevel > 0.01f ||
                    editState.normalized ||
                    editState.reversed ||
                    editState.silenceRemoved
                if (editModified) {
                    PremiumButton(
                        text = "Ulang Sunting",
                        onClick = { onUpdateEdit(AudioEditState(markersMs = editState.markersMs)) },
                        tier = PremiumButtonTier.SECONDARY,
                        leadingIcon = Icons.Default.Refresh,
                        accentColor = AiStudioColors.Red,
                        contentColor = AiStudioColors.Red,
                        fontSize = 11.sp,
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        testTag = "ai_editor_reset_btn"
                    )
                }
            }
            if (editState.markersMs.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Penanda: ${editState.markersMs.joinToString(" • ") { formatStudioTimecode(it) }}",
                        color = AiStudioColors.Gold,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    StudioPillButton(
                        text = "Hapus",
                        selected = false,
                        accent = AiStudioColors.Red,
                        testTag = "ai_editor_clear_markers_btn"
                    ) {
                        onUpdateEdit(editState.copy(markersMs = emptyList()))
                    }
                }
            }
        }

        // AI Audio Enhancement
        StudioCard(accent = AiStudioColors.Magenta) {
            StudioSectionHeader(
                title = "Peningkat Suara AI (Langsung di Perangkat)",
                subtitle = "Perjernih vokal, redam bising & dengung 60/80 Hz, bandingkan hasil",
                accent = AiStudioColors.Magenta,
                badge = if (enhanceParams.wetDryMix < 0.05f) "Asli" else "${(enhanceParams.wetDryMix * 100).toInt()}% Efek"
            )
            // 1-Tap Moises-style Enhancement Presets
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val isClearVocal = kotlin.math.abs(enhanceParams.noiseReduction - 0.55f) < 0.03f &&
                    kotlin.math.abs(enhanceParams.vocalClarity - 0.65f) < 0.03f
                val isPodcast = kotlin.math.abs(enhanceParams.noiseReduction - 0.72f) < 0.03f &&
                    enhanceParams.humRemovalHz == 60
                val isSoftStudio = kotlin.math.abs(enhanceParams.noiseReduction - 0.32f) < 0.03f &&
                    kotlin.math.abs(enhanceParams.deReverb - 0.2f) < 0.03f
                StudioPillButton("Vokal Jernih", isClearVocal, AiStudioColors.Magenta) {
                    onUpdateEnhance(
                        AudioEnhanceParams(
                            noiseReduction = 0.55f,
                            humRemovalHz = 80,
                            vocalClarity = 0.65f,
                            deEsser = 0.35f,
                            deReverb = 0.35f,
                            normalizeLoudness = true,
                            wetDryMix = 0.9f
                        )
                    )
                }
                StudioPillButton("Podcast", isPodcast, AiStudioColors.Cyan) {
                    onUpdateEnhance(
                        AudioEnhanceParams(
                            noiseReduction = 0.72f,
                            humRemovalHz = 60,
                            vocalClarity = 0.5f,
                            deEsser = 0.45f,
                            deReverb = 0.55f,
                            normalizeLoudness = true,
                            wetDryMix = 1f
                        )
                    )
                }
                StudioPillButton("Studio Halus", isSoftStudio, AiStudioColors.Green) {
                    onUpdateEnhance(
                        AudioEnhanceParams(
                            noiseReduction = 0.32f,
                            humRemovalHz = 80,
                            vocalClarity = 0.4f,
                            deEsser = 0.25f,
                            deReverb = 0.2f,
                            normalizeLoudness = true,
                            wetDryMix = 0.7f
                        )
                    )
                }
                StudioPillButton("Ulang Efek", false, AiStudioColors.Gold) {
                    onUpdateEnhance(AudioEnhanceParams())
                }
            }
            StudioLabeledSlider("Kurangi Bising", "${(enhanceParams.noiseReduction * 100).toInt()}%", enhanceParams.noiseReduction, 0f..1f, AiStudioColors.Cyan, { onUpdateEnhance(enhanceParams.copy(noiseReduction = it)) })
            StudioLabeledSlider("Kejernihan Vokal", "${(enhanceParams.vocalClarity * 100).toInt()}%", enhanceParams.vocalClarity, 0f..1f, AiStudioColors.Magenta, { onUpdateEnhance(enhanceParams.copy(vocalClarity = it)) })
            StudioLabeledSlider("Peredam Desis ('S')", "${(enhanceParams.deEsser * 100).toInt()}%", enhanceParams.deEsser, 0f..1f, AiStudioColors.Amber, { onUpdateEnhance(enhanceParams.copy(deEsser = it)) })
            StudioLabeledSlider("Kurangi Gema", "${(enhanceParams.deReverb * 100).toInt()}%", enhanceParams.deReverb, 0f..1f, AiStudioColors.Blue, { onUpdateEnhance(enhanceParams.copy(deReverb = it)) })
            StudioLabeledSlider("Intensitas Efek (Sebelum ↔ Sesudah)", "${(enhanceParams.wetDryMix * 100).toInt()}%", enhanceParams.wetDryMix, 0f..1f, AiStudioColors.Green, { onUpdateEnhance(enhanceParams.copy(wetDryMix = it)) })

            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Dengung Mati", 60 to "Saring 60 Hz", 80 to "Saring 80 Hz").forEach { (hz, lbl) ->
                    StudioPillButton(lbl, enhanceParams.humRemovalHz == hz, AiStudioColors.Cyan) { onUpdateEnhance(enhanceParams.copy(humRemovalHz = hz)) }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Ratakan Kenyaringan (-1 dBFS)", color = Color.White, fontSize = 12.sp)
                Switch(checked = enhanceParams.normalizeLoudness, onCheckedChange = { onUpdateEnhance(enhanceParams.copy(normalizeLoudness = it)) })
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = if (isProcessing) "Memproses..." else "Terapkan & Putar",
                    onClick = onApplyAndPreview,
                    enabled = hasActiveTrack && !isProcessing,
                    isLoading = isProcessing,
                    tier = PremiumButtonTier.PRIMARY,
                    leadingIcon = Icons.Default.AutoFixHigh,
                    accentColor = AiStudioColors.Magenta,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1.2f),
                    testTag = "ai_editor_apply_preview_btn"
                )
                PremiumButton(
                    text = "Ekspor",
                    onClick = onExportEdited,
                    enabled = hasActiveTrack && !isProcessing,
                    tier = PremiumButtonTier.SECONDARY,
                    leadingIcon = Icons.Default.Download,
                    accentColor = AiStudioColors.Cyan,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        // Voice Studio & Recording Launcher
        StudioCard(accent = AiStudioColors.Blue) {
            StudioSectionHeader(
                title = "Studio Rekam Vokal",
                subtitle = "Buka studio vokal lengkap: Rekam, Koreksi Nada, Campur & Poles Akhir",
                accent = AiStudioColors.Blue
            )
            PremiumButton(
                text = "Buka Studio Rekam, Nada & Poles Akhir",
                onClick = onOpenVoiceRecorder,
                tier = PremiumButtonTier.PRIMARY,
                leadingIcon = Icons.Default.Mic,
                accentColor = AiStudioColors.Blue,
                contentColor = Color(0xFF040720),
                fontSize = 12.sp,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "ai_open_voice_studio_btn"
            )
        }
    }
}
