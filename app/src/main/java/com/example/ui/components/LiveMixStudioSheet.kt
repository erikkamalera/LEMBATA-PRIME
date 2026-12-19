package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.MediaItemEntity
import com.example.media.AudioMixerEngine
import com.example.media.LiveMixAudioProcessor
import com.example.media.MixParams
import com.example.media.STUDIO_MIX_PRESETS
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalLembataColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Reusable real-time Live Mixing Studio bottom sheet for BOTH VideoPlayerScreen and NowPlayingScreen.
 * Every adjustment is heard live immediately through the attached [liveProcessor].
 * When the user saves the mix WAV, the original audio/video is immediately restored to unmodified
 * flat sound via [onResetMix], while the saved copy keeps every change identically.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveMixStudioSheet(
    sourceMedia: MediaItemEntity,
    liveProcessor: LiveMixAudioProcessor,
    mixParams: MixParams,
    activePreset: String,
    isPlaying: Boolean,
    onParamsChange: (MixParams, String) -> Unit,
    onResetMix: () -> Unit,
    onMixSaved: (savedUri: String, fileName: String) -> Unit,
    onOpenDualDeckStudio: (() -> Unit)? = null,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalLembataColors.current

    var vuL by remember { mutableFloatStateOf(0f) }
    var vuR by remember { mutableFloatStateOf(0f) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportStage by remember { mutableStateOf("") }

    LaunchedEffect(liveProcessor, isPlaying) {
        while (true) {
            vuL = if (isPlaying) liveProcessor.peakLeft else 0f
            vuR = if (isPlaying) liveProcessor.peakRight else 0f
            delay(65L)
        }
    }

    val isModified = !mixParams.isIdentity()

    ModalBottomSheet(onDismissRequest = { if (!isExporting) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            // Header + Live VU + Reset
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(22.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Live Mixing Studio",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        if (isModified) "Efek aktif langsung • Audio asli aman" else "Asli (Original) • Geser untuk mix live",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isModified) EmeraldGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LiveSheetVuBar("L", vuL)
                LiveSheetVuBar("R", vuR)
                IconButton(
                    onClick = {
                        onResetMix()
                        onShowMessage("Audio asli dikembalikan ke pengaturan semula.")
                    },
                    modifier = Modifier.testTag("live_mix_reset_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset ke audio asli", tint = ext.goldAccent)
                }
            }

            Spacer(Modifier.height(6.dp))

            // Source label
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        sourceMedia.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (onOpenDualDeckStudio != null) {
                        TextButton(
                            onClick = {
                                onDismiss()
                                onOpenDualDeckStudio()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Deck A+B", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Scrollable Controls
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(STUDIO_MIX_PRESETS) { p ->
                            FilterChip(
                                selected = activePreset == p.name,
                                onClick = {
                                    val next = mixParams.copy(
                                        bandGainsDb = p.bandGainsDb,
                                        bassBoostDb = p.bassBoostDb,
                                        stereoWidth = p.stereoWidth,
                                        reverbMix = p.reverbMix,
                                        masterGain = p.masterGain
                                    )
                                    onParamsChange(next, p.name)
                                },
                                label = { Text(p.name, maxLines = 1) }
                            )
                        }
                    }
                }

                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(14.dp)),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("5-Band Biquad EQ (Live)", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                            }
                            val labels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
                            labels.forEachIndexed { idx, label ->
                                val g = mixParams.bandGainsDb.getOrElse(idx) { 0f }
                                LiveMixSliderRow(
                                    label = label,
                                    valueText = "${if (g >= 0) "+" else ""}${String.format("%.1f", g)} dB",
                                    value = g,
                                    range = -12f..12f,
                                    onValueChange = { v ->
                                        val nextBands = mixParams.bandGainsDb.toMutableList()
                                        while (nextBands.size <= idx) nextBands.add(0f)
                                        nextBands[idx] = v
                                        onParamsChange(mixParams.copy(bandGainsDb = nextBands), "Custom")
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(14.dp)),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Efek Mastering Live", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                            LiveMixSliderRow(
                                label = "Bass Boost (85 Hz)",
                                valueText = "+${String.format("%.1f", mixParams.bassBoostDb)} dB",
                                value = mixParams.bassBoostDb,
                                range = 0f..12f,
                                onValueChange = { onParamsChange(mixParams.copy(bassBoostDb = it), "Custom") }
                            )
                            LiveMixSliderRow(
                                label = "Lebar Stereo 3D",
                                valueText = "${(mixParams.stereoWidth * 100).roundToInt()}%",
                                value = mixParams.stereoWidth,
                                range = 0f..2f,
                                onValueChange = { onParamsChange(mixParams.copy(stereoWidth = it), activePreset) }
                            )
                            LiveMixSliderRow(
                                label = "Reverb / Ruang Studio",
                                valueText = "${(mixParams.reverbMix * 100 / 0.55f).roundToInt()}%",
                                value = mixParams.reverbMix,
                                range = 0f..0.55f,
                                onValueChange = { onParamsChange(mixParams.copy(reverbMix = it), activePreset) }
                            )
                            LiveMixSliderRow(
                                label = "Tempo / Speed",
                                valueText = "${String.format("%.2f", mixParams.speed)}x",
                                value = mixParams.speed,
                                range = 0.75f..1.5f,
                                onValueChange = { onParamsChange(mixParams.copy(speed = it), activePreset) }
                            )
                            LiveMixSliderRow(
                                label = "Master Gain",
                                valueText = "${(mixParams.masterGain * 100).roundToInt()}%",
                                value = mixParams.masterGain,
                                range = 0.2f..1.8f,
                                onValueChange = { onParamsChange(mixParams.copy(masterGain = it), activePreset) }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Soft-Clip Limiter", style = MaterialTheme.typography.labelMedium)
                                Switch(
                                    checked = mixParams.limiterEnabled,
                                    onCheckedChange = { onParamsChange(mixParams.copy(limiterEnabled = it), activePreset) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Bottom Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onResetMix()
                        onShowMessage("Audio asli kembali normal seperti semula.")
                    },
                    enabled = isModified && !isExporting,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("live_mix_restore_original")
                ) {
                    Text("Reset Asli", maxLines = 1)
                }
                Button(
                    onClick = { showSaveDialog = true },
                    enabled = !isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent, contentColor = ext.onAccent),
                    modifier = Modifier.weight(1.4f).height(48.dp).testTag("live_mix_save_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan Hasil Mix", maxLines = 1, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showSaveDialog) {
        val baseTitle = remember(sourceMedia.displayName) {
            "MIX_${sourceMedia.displayName.substringBeforeLast('.').take(26)}"
        }
        var outputName by remember(baseTitle) { mutableStateOf(baseTitle) }
        val snapshotParams = remember(showSaveDialog) { mixParams }

        AlertDialog(
            onDismissRequest = { if (!isExporting) showSaveDialog = false },
            title = { Text("Simpan Hasil Mix") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Perubahan hanya disimpan ke file WAV baru di folder Music/LEMBATA_MIX. Setelah selesai disimpan, audio asli otomatis kembali seperti semula.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = outputName,
                        onValueChange = { outputName = it },
                        label = { Text("Nama file hasil mix") },
                        singleLine = true,
                        enabled = !isExporting,
                        modifier = Modifier.fillMaxWidth().testTag("live_mix_output_name")
                    )
                    if (isExporting) {
                        LinearProgressIndicator(
                            progress = { exportProgress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                            color = ext.goldAccent
                        )
                        Text(
                            "$exportStage ${(exportProgress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.goldAccent
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isExporting && outputName.isNotBlank(),
                    onClick = {
                        isExporting = true
                        exportProgress = 0f
                        exportStage = "Membaca audio sumber..."
                        scope.launch {
                            val decodeRes = AudioMixerEngine.decodeTrack(
                                context = context,
                                uriString = sourceMedia.uri,
                                title = sourceMedia.displayName,
                                onProgress = { exportProgress = it * 0.45f }
                            )
                            decodeRes.fold(
                                onSuccess = { decoded ->
                                    exportStage = "Menyimpan hasil mix WAV..."
                                    val exportRes = AudioMixerEngine.exportMixToWav(
                                        context = context,
                                        deckA = decoded,
                                        deckB = null,
                                        params = snapshotParams,
                                        outputNameRaw = outputName,
                                        onProgress = { exportProgress = 0.45f + it * 0.55f }
                                    )
                                    isExporting = false
                                    exportRes.onSuccess { savedUri ->
                                        val finalName = if (outputName.endsWith(".wav", true)) outputName else "$outputName.wav"
                                        // Restore original playing audio/video immediately after saving!
                                        onResetMix()
                                        showSaveDialog = false
                                        onDismiss()
                                        onMixSaved(savedUri, finalName)
                                    }.onFailure { err ->
                                        onShowMessage("Gagal menyimpan hasil mix: ${err.localizedMessage ?: "kesalahan penyimpanan"}")
                                    }
                                },
                                onFailure = { err ->
                                    isExporting = false
                                    onShowMessage("Gagal membaca audio: ${err.localizedMessage ?: "format tidak didukung"}")
                                }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent, contentColor = ext.onAccent)
                ) {
                    Text(if (isExporting) "Menyimpan..." else "Simpan WAV")
                }
            },
            dismissButton = {
                if (!isExporting) {
                    TextButton(onClick = { showSaveDialog = false }) { Text("Batal") }
                }
            }
        )
    }
}

@Composable
private fun LiveMixSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val ext = LocalLembataColors.current
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(valueText, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = ext.goldAccent)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = ext.goldAccent, activeTrackColor = ext.goldAccent),
            modifier = Modifier.height(34.dp)
        )
    }
}

@Composable
private fun LiveSheetVuBar(label: String, level: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        val lit = (level * 5).roundToInt().coerceIn(0, 5)
        for (i in 4 downTo 0) {
            val active = i < lit
            val c = when {
                i >= 4 -> Color(0xFFFF3D57)
                i >= 3 -> Color(0xFFFFD600)
                else -> Color(0xFF00E676)
            }
            Box(
                modifier = Modifier
                    .width(7.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (active) c else c.copy(alpha = 0.18f))
            )
        }
        Text(label, fontSize = 7.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
    }
}
