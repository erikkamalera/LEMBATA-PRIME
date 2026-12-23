package com.example.ui.screens.aimusic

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.BackingTrackPreset
import com.example.media.CustomBackingPreset
import com.example.media.QuadSeparationResult
import com.example.media.QuadStemChannelMix

@Composable
fun AiMusicSeparatorTab(
    hasActiveTrack: Boolean,
    activeTrackTitle: String,
    isSeparating: Boolean,
    progress: Float,
    progressMessage: String,
    errorMessage: String?,
    quadResult: QuadSeparationResult?,
    vocalsMix: QuadStemChannelMix,
    drumsMix: QuadStemChannelMix,
    bassMix: QuadStemChannelMix,
    otherMix: QuadStemChannelMix,
    masterGain: Float,
    stereoWidth: Float,
    auditionMode: String,
    isPlaying: Boolean,
    playheadFraction: Float,
    isolationStrength: Float,
    vocalCleaner: Float,
    vocalDeReverb: Float,
    vocalEnhance: Float,
    customPresets: List<CustomBackingPreset>,
    onIsolationChange: (Float) -> Unit,
    onCleanerChange: (Float) -> Unit,
    onDeReverbChange: (Float) -> Unit,
    onEnhanceChange: (Float) -> Unit,
    onStartSeparate: () -> Unit,
    onUpdateMix: (QuadStemChannelMix, QuadStemChannelMix, QuadStemChannelMix, QuadStemChannelMix, Float, Float, String) -> Unit,
    onApplyPreset: (BackingTrackPreset) -> Unit,
    onApplyCustomPreset: (CustomBackingPreset) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onTogglePlay: () -> Unit,
    onExportStem: (stemId: String, label: String) -> Unit,
    onExportAllStems: () -> Unit,
    onExportCustomMix: () -> Unit
) {
    var presetName by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioInfoBanner(
            text = "Mode on-device memisahkan 4 stem nyata (Vokal, Drum, Bass, Instrumen Lain) dengan STFT + HPSS. Stem lanjutan seperti Lead/Backing Vocal, Electric/Acoustic Guitar & Strings memerlukan model AI cloud (Demucs/ONNX server).",
            accent = AiStudioColors.Cyan
        )

        StudioCard(accent = AiStudioColors.Magenta) {
            StudioSectionHeader(
                title = "AI Vocal & Instrument Separator",
                subtitle = if (hasActiveTrack) "Sumber: $activeTrackTitle" else "Pilih atau impor lagu terlebih dahulu",
                accent = AiStudioColors.Magenta,
                badge = "4-Stem DSP"
            )

            StudioLabeledSlider("Kekuatan Isolasi Vokal", "${(isolationStrength * 100).toInt()}%", isolationStrength, 0.4f..1f, AiStudioColors.Magenta, onIsolationChange)
            StudioLabeledSlider("Vocal Cleaner / Gate", "${(vocalCleaner * 100).toInt()}%", vocalCleaner, 0f..1f, AiStudioColors.Cyan, onCleanerChange)
            StudioLabeledSlider("De-Reverb Vokal", "${(vocalDeReverb * 100).toInt()}%", vocalDeReverb, 0f..1f, AiStudioColors.Blue, onDeReverbChange)
            StudioLabeledSlider("Kejernihan Vokal", "${(vocalEnhance * 100).toInt()}%", vocalEnhance, 0f..1f, AiStudioColors.Green, onEnhanceChange)

            if (isSeparating) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = AiStudioColors.Magenta,
                    trackColor = Color.White.copy(alpha = 0.12f)
                )
                Text(progressMessage, color = AiStudioColors.Cyan, fontSize = 12.sp)
            }

            if (!errorMessage.isNullOrBlank()) {
                StudioInfoBanner(text = "Pemrosesan gagal: $errorMessage", accent = AiStudioColors.Red)
            }

            Button(
                onClick = onStartSeparate,
                enabled = hasActiveTrack && !isSeparating,
                colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Magenta),
                modifier = Modifier.fillMaxWidth().testTag("ai_studio_separate_btn")
            ) {
                Icon(Icons.Default.GraphicEq, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (quadResult == null) "Pisahkan 4 Stem Sekarang" else "Proses Ulang 4 Stem")
            }
        }

        if (quadResult != null) {
            StudioCard(accent = AiStudioColors.Cyan) {
                StudioSectionHeader(
                    title = "Mixer Stem & Pratinjau A/B",
                    subtitle = "${quadResult.engineLabel} • ${quadResult.processingTimeMs / 1000.0}d",
                    accent = AiStudioColors.Cyan
                )

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("MIX" to "Custom Mix", "ORIG" to "Asli", "vocals" to "Vokal", "drums" to "Drum", "bass" to "Bass", "other" to "Lainnya").forEach { (id, lbl) ->
                        StudioPillButton(
                            text = lbl,
                            selected = auditionMode == id,
                            accent = AiStudioColors.Cyan,
                            testTag = "ai_stem_mode_$id",
                            onClick = { onUpdateMix(vocalsMix, drumsMix, bassMix, otherMix, masterGain, stereoWidth, id) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onTogglePlay,
                        colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Cyan, contentColor = Color(0xFF040720)),
                        modifier = Modifier.testTag("ai_stem_play_btn")
                    ) {
                        Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isPlaying) "Stop" else "Putar", fontWeight = FontWeight.Bold)
                    }
                    StudioWaveformCanvas(
                        waveform = when (auditionMode) {
                            "vocals" -> quadResult.vocalsWave
                            "drums" -> quadResult.drumsWave
                            "bass" -> quadResult.bassWave
                            else -> quadResult.otherWave
                        },
                        playheadFraction = playheadFraction,
                        accent = AiStudioColors.Cyan,
                        modifier = Modifier.weight(1f).height(52.dp)
                    )
                }

                StemChannelRow("Vokal", AiStudioColors.Magenta, vocalsMix, quadResult.vocalsWave,
                    onChange = { onUpdateMix(it, drumsMix, bassMix, otherMix, masterGain, stereoWidth, auditionMode) },
                    onExport = { onExportStem("vocals", "Vocal") }
                )
                StemChannelRow("Drum / Perkusi", AiStudioColors.Gold, drumsMix, quadResult.drumsWave,
                    onChange = { onUpdateMix(vocalsMix, it, bassMix, otherMix, masterGain, stereoWidth, auditionMode) },
                    onExport = { onExportStem("drums", "Drums") }
                )
                StemChannelRow("Bass", AiStudioColors.Blue, bassMix, quadResult.bassWave,
                    onChange = { onUpdateMix(vocalsMix, drumsMix, it, otherMix, masterGain, stereoWidth, auditionMode) },
                    onExport = { onExportStem("bass", "Bass") }
                )
                StemChannelRow("Gitar / Keys / Lainnya", AiStudioColors.Green, otherMix, quadResult.otherWave,
                    onChange = { onUpdateMix(vocalsMix, drumsMix, bassMix, it, masterGain, stereoWidth, auditionMode) },
                    onExport = { onExportStem("other", "Other") }
                )

                StudioLabeledSlider("Master Volume", "${(masterGain * 100).toInt()}%", masterGain, 0f..1.5f, AiStudioColors.Cyan,
                    { onUpdateMix(vocalsMix, drumsMix, bassMix, otherMix, it, stereoWidth, auditionMode) })
                StudioLabeledSlider("Stereo Width", "${(stereoWidth * 100).toInt()}%", stereoWidth, 0f..1.5f, AiStudioColors.Gold,
                    { onUpdateMix(vocalsMix, drumsMix, bassMix, otherMix, masterGain, it, auditionMode) })

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onExportCustomMix,
                        colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Green, contentColor = Color(0xFF040720)),
                        modifier = Modifier.weight(1f).testTag("ai_export_custom_mix_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Ekspor Mix", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onExportAllStems,
                        modifier = Modifier.weight(1f).testTag("ai_export_all_stems_btn")
                    ) {
                        Text("Ekspor 4 Stem", fontSize = 12.sp, color = Color.White)
                    }
                }
            }

            StudioCard(accent = AiStudioColors.Gold) {
                StudioSectionHeader(
                    title = "Backing Track Creator",
                    subtitle = "1-tap karaoke, tanpa drum/bass, acapella & simpan preset komposisi",
                    accent = AiStudioColors.Gold
                )

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BackingTrackPreset.entries.forEach { preset ->
                        StudioPillButton(
                            text = preset.label,
                            selected = false,
                            accent = AiStudioColors.Gold,
                            onClick = { onApplyPreset(preset) }
                        )
                    }
                }

                if (customPresets.isNotEmpty()) {
                    Text("Preset Tersimpan:", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        customPresets.forEach { cp ->
                            StudioPillButton(
                                text = cp.name,
                                selected = false,
                                accent = AiStudioColors.Green,
                                onClick = { onApplyCustomPreset(cp) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = presetName,
                        onValueChange = { presetName = it },
                        label = { Text("Nama preset baru", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (presetName.isNotBlank()) {
                                onSaveCustomPreset(presetName.trim())
                                presetName = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Gold, contentColor = Color(0xFF040720))
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "Simpan Preset")
                    }
                }
            }
        }
    }
}

@Composable
private fun StemChannelRow(
    name: String,
    accent: Color,
    mix: QuadStemChannelMix,
    wave: FloatArray,
    onChange: (QuadStemChannelMix) -> Unit,
    onExport: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(name, color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
            StudioPillButton("M", mix.muted, AiStudioColors.Red) { onChange(mix.copy(muted = !mix.muted)) }
            StudioPillButton("S", mix.solo, AiStudioColors.Gold) { onChange(mix.copy(solo = !mix.solo)) }
            StudioPillButton("WAV", false, accent) { onExport() }
        }
        StudioWaveformCanvas(waveform = wave, accent = accent, modifier = Modifier.fillMaxWidth().height(26.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioLabeledSlider("Vol ${(mix.gain * 100).toInt()}%", "", mix.gain, 0f..1.4f, accent, { onChange(mix.copy(gain = it)) }, Modifier.weight(1f))
            val panLabel = when {
                mix.pan < -0.1f -> "L${(-mix.pan * 100).toInt()}"
                mix.pan > 0.1f -> "R${(mix.pan * 100).toInt()}"
                else -> "C"
            }
            StudioLabeledSlider("Pan $panLabel", "", mix.pan, -1f..1f, Color.White.copy(alpha = 0.8f), { onChange(mix.copy(pan = it)) }, Modifier.weight(1f))
        }
    }
}
