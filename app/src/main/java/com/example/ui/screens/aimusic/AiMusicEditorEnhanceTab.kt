package com.example.ui.screens.aimusic

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
                        title = "Audio Editor Profesional",
                        subtitle = "Non-destruktif (file asli tetap aman) • Trim, Fade, Reverse, Gate",
                        accent = AiStudioColors.Cyan
                    )
                }
                IconButton(onClick = onUndo, enabled = canUndo) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.25f))
                }
                IconButton(onClick = onRedo, enabled = canRedo) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (canRedo) Color.White else Color.White.copy(alpha = 0.25f))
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

            Text("Trim / Crop Rentang Aktif", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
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

            StudioLabeledSlider("Gain Adjustment", "${String.format(Locale.US, "%+.1f", editState.gainDb)} dB", editState.gainDb, -18f..12f, AiStudioColors.Cyan, { onUpdateEdit(editState.copy(gainDb = it)) })
            StudioLabeledSlider("Fade In", "${editState.fadeInMs} ms", editState.fadeInMs.toFloat(), 0f..5000f, AiStudioColors.Green, { onUpdateEdit(editState.copy(fadeInMs = it.roundToInt().toLong())) })
            StudioLabeledSlider("Fade Out", "${editState.fadeOutMs} ms", editState.fadeOutMs.toFloat(), 0f..5000f, AiStudioColors.Green, { onUpdateEdit(editState.copy(fadeOutMs = it.roundToInt().toLong())) })
            StudioLabeledSlider("Noise Gate Dasar", "${(editState.noiseGateLevel * 100).toInt()}%", editState.noiseGateLevel, 0f..1f, AiStudioColors.Amber, { onUpdateEdit(editState.copy(noiseGateLevel = it)) })

            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioPillButton("Normalisasi", editState.normalized, AiStudioColors.Green) { onUpdateEdit(editState.copy(normalized = !editState.normalized)) }
                StudioPillButton("Reverse", editState.reversed, AiStudioColors.Magenta) { onUpdateEdit(editState.copy(reversed = !editState.reversed)) }
                StudioPillButton("Hapus Hening", editState.silenceRemoved, AiStudioColors.Amber) { onUpdateEdit(editState.copy(silenceRemoved = !editState.silenceRemoved)) }
                OutlinedButton(onClick = onAddMarker) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = "Tambah Marker", tint = AiStudioColors.Gold)
                    Spacer(Modifier.width(4.dp))
                    Text("Marker (${editState.markersMs.size})", color = Color.White, fontSize = 12.sp)
                }
            }
            if (editState.markersMs.isNotEmpty()) {
                Text(
                    "Bookmark: ${editState.markersMs.joinToString(" • ") { formatStudioTimecode(it) }}",
                    color = AiStudioColors.Gold,
                    fontSize = 11.sp
                )
            }
        }

        // AI Audio Enhancement
        StudioCard(accent = AiStudioColors.Magenta) {
            StudioSectionHeader(
                title = "AI Audio Enhancement (On-Device DSP)",
                subtitle = "Perjernih vokal, redam noise & dengung hum 60/80 Hz, A/B preview",
                accent = AiStudioColors.Magenta,
                badge = if (enhanceParams.wetDryMix < 0.05f) "Original" else "${(enhanceParams.wetDryMix * 100).toInt()}% Wet"
            )
            StudioLabeledSlider("Noise Reduction", "${(enhanceParams.noiseReduction * 100).toInt()}%", enhanceParams.noiseReduction, 0f..1f, AiStudioColors.Cyan, { onUpdateEnhance(enhanceParams.copy(noiseReduction = it)) })
            StudioLabeledSlider("Vocal Clarity / Presence", "${(enhanceParams.vocalClarity * 100).toInt()}%", enhanceParams.vocalClarity, 0f..1f, AiStudioColors.Magenta, { onUpdateEnhance(enhanceParams.copy(vocalClarity = it)) })
            StudioLabeledSlider("De-Esser (Kurangi 'S')", "${(enhanceParams.deEsser * 100).toInt()}%", enhanceParams.deEsser, 0f..1f, AiStudioColors.Amber, { onUpdateEnhance(enhanceParams.copy(deEsser = it)) })
            StudioLabeledSlider("De-Reverb (Kurangi Gema)", "${(enhanceParams.deReverb * 100).toInt()}%", enhanceParams.deReverb, 0f..1f, AiStudioColors.Blue, { onUpdateEnhance(enhanceParams.copy(deReverb = it)) })
            StudioLabeledSlider("Intensitas Efek (Sebelum ↔ Sesudah)", "${(enhanceParams.wetDryMix * 100).toInt()}%", enhanceParams.wetDryMix, 0f..1f, AiStudioColors.Green, { onUpdateEnhance(enhanceParams.copy(wetDryMix = it)) })

            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Hum Off", 60 to "Filter 60 Hz", 80 to "Filter 80 Hz").forEach { (hz, lbl) ->
                    StudioPillButton(lbl, enhanceParams.humRemovalHz == hz, AiStudioColors.Cyan) { onUpdateEnhance(enhanceParams.copy(humRemovalHz = hz)) }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Loudness Normalization (-1 dBFS)", color = Color.White, fontSize = 12.sp)
                Switch(checked = enhanceParams.normalizeLoudness, onCheckedChange = { onUpdateEnhance(enhanceParams.copy(normalizeLoudness = it)) })
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onApplyAndPreview,
                    enabled = hasActiveTrack && !isProcessing,
                    colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Magenta),
                    modifier = Modifier.weight(1f).testTag("ai_editor_apply_preview_btn")
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (isProcessing) "Memproses..." else "Terapkan & Putar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = onExportEdited, enabled = hasActiveTrack && !isProcessing) {
                    Icon(Icons.Default.Download, contentDescription = "Ekspor Hasil Edit", tint = Color.White)
                }
            }
        }

        // Voice Studio & Recording Launcher
        StudioCard(accent = AiStudioColors.Blue) {
            StudioSectionHeader(
                title = "Voice Studio & Recording",
                subtitle = "Buka studio rekaman vokal lengkap: Multi-take, Auto-Gain, Pitch Correction (Melodyne), Mixing & Mastering",
                accent = AiStudioColors.Blue
            )
            Button(
                onClick = onOpenVoiceRecorder,
                colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Blue, contentColor = Color(0xFF040720)),
                modifier = Modifier.fillMaxWidth().testTag("ai_open_voice_studio_btn")
            ) {
                Icon(Icons.Default.Mic, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Buka Rekam Vokal, Melodyne, Mixing & Mastering", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}
