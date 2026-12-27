package com.example.ui.screens.videoeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import com.example.media.DevicePerformanceReport
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import com.example.ui.components.premiumPressFx
import com.example.media.formatStudioTimecode
import java.util.Locale
import kotlin.math.roundToInt

private val RESOLUTIONS = listOf("480p", "720p", "1080p", "2K", "4K")
private val FRAME_RATES = listOf(24, 30, 50, 60)

/**
 * CapCut-style Export Settings Bottom Sheet triggered from the top-bar resolution pill
 * or Export button, keeping Cloud Sync and full render engine only one tap away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoEditorCapCutExportSheet(
    state: VideoEditorStudioState,
    deviceReport: DevicePerformanceReport,
    onDismiss: () -> Unit,
    onUpdateState: ((VideoEditorStudioState) -> VideoEditorStudioState) -> Unit,
    onSaveDraft: () -> Unit,
    onOpenCloudSyncTab: () -> Unit,
    onDirectShare: () -> Unit,
    onRenderMp4: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val resIndex = RESOLUTIONS.indexOf(state.exportResolution).takeIf { it >= 0 } ?: 2
    val fpsIndex = FRAME_RATES.indexOf(state.exportFps).takeIf { it >= 0 } ?: 1
    val durationSec = (state.totalDurationMs.coerceAtLeast(1000L) / 1000f)
    val estSizeMb = ((durationSec * state.exportBitrateMbps) / 8f).coerceAtLeast(0.5f)
    val bitrateLabel = when {
        state.exportBitrateMbps <= 7 -> "Hemat"
        state.exportBitrateMbps <= 16 -> "Direkomendasikan"
        else -> "Tinggi"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CapCutPalette.Surface,
        contentColor = Color.White,
        dragHandle = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.24f),
                    shape = RoundedCornerShape(3.dp),
                    modifier = Modifier.width(38.dp).height(4.dp)
                ) {}
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Pengaturan Ekspor", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
                    Text(
                        text = "${formatStudioTimecode(state.totalDurationMs)} • ${state.ratio.label} • " +
                            if (deviceReport.supports4KExport) "HW siap 4K" else "HW maks 1080p",
                        color = CapCutPalette.Muted,
                        fontSize = 11.sp
                    )
                }
                Surface(
                    color = CapCutPalette.TrackBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.border(0.8.dp, CapCutPalette.Accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                ) {
                    Text(
                        text = "± ${String.format(Locale.US, "%.1f", estSizeMb)} MB",
                        color = CapCutPalette.Accent,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            HorizontalDivider(color = CapCutPalette.Hairline, thickness = 0.7.dp)

            // 1-Tap CapCut-style Export Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                data class ExportPreset(val label: String, val res: String, val fps: Int, val bitrate: Int)
                val presets = listOf(
                    ExportPreset("Hemat WA", "720p", 30, 6),
                    ExportPreset("Standar HD", "1080p", 30, 12),
                    ExportPreset("Reels / TikTok", "1080p", 60, 18),
                    if (deviceReport.supports4KExport) {
                        ExportPreset("Utama 4K", "4K", 60, 28)
                    } else {
                        ExportPreset("Studio HD+", "1080p", 50, 20)
                    }
                )
                presets.forEach { preset ->
                    val selected = state.exportResolution == preset.res &&
                        state.exportFps == preset.fps &&
                        state.exportBitrateMbps == preset.bitrate
                    val presetInt = remember(preset.label) { MutableInteractionSource() }
                    Surface(
                        onClick = {
                            onUpdateState {
                                it.copy(
                                    exportResolution = preset.res,
                                    exportFps = preset.fps,
                                    exportBitrateMbps = preset.bitrate
                                )
                            }
                        },
                        interactionSource = presetInt,
                        color = if (selected) CapCutPalette.Accent.copy(alpha = 0.18f) else CapCutPalette.TrackBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                1.dp,
                                if (selected) CapCutPalette.Accent else CapCutPalette.Hairline,
                                RoundedCornerShape(10.dp)
                            )
                            .premiumPressFx(presetInt, RoundedCornerShape(10.dp), accentGlow = if (selected) CapCutPalette.Accent else null)
                    ) {
                        Text(
                            text = preset.label,
                            color = if (selected) CapCutPalette.Accent else Color.White.copy(alpha = 0.88f),
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Resolution Step Slider
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Resolusi", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    val dims = when (state.exportResolution) {
                        "480p" -> "854 × 480"
                        "720p" -> "1280 × 720"
                        "2K" -> "2560 × 1440"
                        "4K" -> "3840 × 2160"
                        else -> "1920 × 1080"
                    }
                    Text(
                        text = "${state.exportResolution} ($dims)",
                        color = CapCutPalette.Accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Slider(
                    value = resIndex.toFloat(),
                    onValueChange = { v ->
                        val next = RESOLUTIONS[v.roundToInt().coerceIn(0, RESOLUTIONS.lastIndex)]
                        onUpdateState { it.copy(exportResolution = next) }
                    },
                    valueRange = 0f..RESOLUTIONS.lastIndex.toFloat(),
                    steps = RESOLUTIONS.size - 2,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = CapCutPalette.Accent,
                        inactiveTrackColor = CapCutPalette.TrackBg
                    ),
                    modifier = Modifier.testTag("ve_sheet_res_slider")
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    RESOLUTIONS.forEach { res ->
                        val selected = state.exportResolution == res
                        Text(
                            text = res,
                            color = if (selected) CapCutPalette.Accent else CapCutPalette.Muted,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onUpdateState { it.copy(exportResolution = res) } }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Frame Rate Step Slider
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Laju Bingkai (FPS)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${state.exportFps} fps",
                        color = CapCutPalette.Accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Slider(
                    value = fpsIndex.toFloat(),
                    onValueChange = { v ->
                        val next = FRAME_RATES[v.roundToInt().coerceIn(0, FRAME_RATES.lastIndex)]
                        onUpdateState { it.copy(exportFps = next) }
                    },
                    valueRange = 0f..FRAME_RATES.lastIndex.toFloat(),
                    steps = FRAME_RATES.size - 2,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = CapCutPalette.Accent,
                        inactiveTrackColor = CapCutPalette.TrackBg
                    )
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    FRAME_RATES.forEach { fps ->
                        val selected = state.exportFps == fps
                        Text(
                            text = "${fps}fps",
                            color = if (selected) CapCutPalette.Accent else CapCutPalette.Muted,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onUpdateState { it.copy(exportFps = fps) } }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Bitrate Slider
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Laju Bit (Kualitas)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${state.exportBitrateMbps} Mbps • $bitrateLabel",
                        color = Color(0xFFF5B942),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = state.exportBitrateMbps.toFloat(),
                    onValueChange = { b -> onUpdateState { it.copy(exportBitrateMbps = b.roundToInt()) } },
                    valueRange = 4f..35f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color(0xFFF5B942),
                        inactiveTrackColor = CapCutPalette.TrackBg
                    )
                )
            }

            // Toggles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CapCutPalette.TrackBg, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("HDR Pintar", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Text("Aktif jika format & layar mendukung", color = CapCutPalette.Muted, fontSize = 10.sp)
                }
                Switch(
                    checked = state.hdrEnabled,
                    onCheckedChange = { h -> onUpdateState { it.copy(hdrEnabled = h) } }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CapCutPalette.TrackBg, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tanda Air LEMBATA", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Text("Tampilkan label studio di sudut video", color = CapCutPalette.Muted, fontSize = 10.sp)
                }
                Switch(
                    checked = state.showWatermark,
                    onCheckedChange = { w -> onUpdateState { it.copy(showWatermark = w) } }
                )
            }

            // Secondary actions
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = "Simpan Draf",
                    onClick = { onSaveDraft(); onDismiss() },
                    tier = PremiumButtonTier.SECONDARY,
                    leadingIcon = Icons.Default.Save,
                    accentColor = Color(0xFFF5B942),
                    contentColor = Color.White,
                    fontSize = 11.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                )
                PremiumButton(
                    text = "Cadangkan",
                    onClick = { onOpenCloudSyncTab(); onDismiss() },
                    tier = PremiumButtonTier.SECONDARY,
                    leadingIcon = Icons.Default.CloudUpload,
                    accentColor = CapCutPalette.Accent,
                    contentColor = Color.White,
                    fontSize = 11.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                )
                PremiumButton(
                    text = "Bagikan",
                    onClick = { onDirectShare(); onDismiss() },
                    tier = PremiumButtonTier.ACTION,
                    leadingIcon = Icons.Default.Share,
                    contentColor = Color.White,
                    fontSize = 11.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            // Primary Export CTA
            PremiumButton(
                text = "Ekspor Video ${state.exportResolution} • ${state.exportFps}fps",
                onClick = { onDismiss(); onRenderMp4() },
                tier = PremiumButtonTier.PRIMARY,
                leadingIcon = Icons.Default.Download,
                accentColor = CapCutPalette.Accent,
                contentColor = CapCutPalette.AccentInk,
                fontSize = 14.sp,
                cornerRadius = 14.dp,
                minHeight = 50.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "ve_sheet_render_mp4_btn"
            )

            Spacer(Modifier.height(6.dp))
        }
    }
}
