package com.example.ui.screens.videoeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun CapCutSpeedQuickPanel(
    clip: VideoStudioClip,
    speedCurve: SpeedCurvePreset = SpeedCurvePreset.NORMAL,
    onChangeSpeed: (Float) -> Unit,
    onSelectCurve: (SpeedCurvePreset) -> Unit = {},
    onOpenCurve: () -> Unit = {},
    onDone: () -> Unit
) {
    var curveMode by remember { mutableStateOf(false) }
    val speedPresets = listOf(0.5f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CapCutPalette.Surface)
            .testTag("ve_quick_speed_panel")
    ) {
        HorizontalDivider(color = CapCutPalette.Hairline, thickness = 0.8.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuickPanelHeader(
                icon = Icons.Default.Speed,
                title = "Kecepatan Klip",
                badge = if (curveMode) speedCurve.label else "${String.format(Locale.US, "%.2f", clip.speed)}× • ${String.format(Locale.US, "%.1f", clip.activeDurationMs / 1000f)}d",
                tint = CapCutPalette.Accent,
                doneTag = "ve_quick_speed_done",
                doneDescription = "Selesai atur kecepatan",
                onDone = onDone
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickChip(label = "Normal", selected = !curveMode, tint = CapCutPalette.Accent) { curveMode = false }
                QuickChip(label = "Kurva", selected = curveMode, tint = Color(0xFFF5B942)) { curveMode = true }
            }
            if (!curveMode) {
                Slider(
                    value = clip.speed.coerceIn(0.25f, 4f),
                    onValueChange = { raw ->
                        val snapped = (raw * 20f).toInt() / 20f
                        onChangeSpeed(snapped.coerceIn(0.25f, 4f))
                    },
                    valueRange = 0.25f..4.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = CapCutPalette.Accent,
                        inactiveTrackColor = CapCutPalette.TrackBg
                    )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    speedPresets.forEach { preset ->
                        val selected = abs(clip.speed - preset) < 0.04f
                        val label = if (preset == preset.toInt().toFloat()) "${preset.toInt()}×" else "${preset}×"
                        QuickChip(label = label, selected = selected, tint = CapCutPalette.Accent, monospace = true) {
                            onChangeSpeed(preset)
                        }
                    }
                    Surface(
                        color = CapCutPalette.TrackBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .border(0.8.dp, Color(0xFFF5B942).copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenCurve)
                            .testTag("ve_quick_speed_curve_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.ShowChart, contentDescription = null, tint = Color(0xFFF5B942), modifier = Modifier.size(14.dp))
                            Text("Detail", color = Color(0xFFF5B942), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                CapCutSpeedCurveMiniGraph(curve = speedCurve)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SpeedCurvePreset.entries.forEach { preset ->
                        QuickChip(label = preset.label, selected = speedCurve == preset, tint = Color(0xFFF5B942)) {
                            onSelectCurve(preset)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CapCutVolumeQuickPanel(
    clip: VideoStudioClip,
    onChangeVolume: (Float) -> Unit,
    onChangeFade: (fadeInMs: Long, fadeOutMs: Long) -> Unit = { _, _ -> },
    onDone: () -> Unit
) {
    val isMuted = clip.volume <= 0.02f
    val presets = listOf(0f to "Bisu", 0.5f to "50%", 1.0f to "100%", 1.5f to "150%")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CapCutPalette.Surface)
            .testTag("ve_quick_volume_panel")
    ) {
        HorizontalDivider(color = CapCutPalette.Hairline, thickness = 0.8.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuickPanelHeader(
                icon = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                title = "Volume & Fade",
                badge = if (isMuted) "Bisu" else "${(clip.volume * 100).toInt()}%",
                tint = if (isMuted) CapCutPalette.Danger else CapCutPalette.Accent,
                doneTag = "ve_quick_volume_done",
                doneDescription = "Selesai atur volume",
                onDone = onDone
            )
            Slider(
                value = clip.volume.coerceIn(0f, 1.5f),
                onValueChange = { onChangeVolume(it.coerceIn(0f, 1.5f)) },
                valueRange = 0f..1.5f,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = if (isMuted) CapCutPalette.Danger else CapCutPalette.Accent,
                    inactiveTrackColor = CapCutPalette.TrackBg
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (vol, label) ->
                    val selected = abs(clip.volume - vol) < 0.05f
                    val tint = if (vol == 0f) CapCutPalette.Danger else CapCutPalette.Accent
                    QuickChip(label = label, selected = selected, tint = tint) {
                        onChangeVolume(vol)
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Fade In", color = CapCutPalette.Muted, fontSize = 10.sp)
                        Text("${String.format(Locale.US, "%.1f", clip.audioFadeInMs / 1000f)}d", color = CapCutPalette.Accent, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                    Slider(
                        value = clip.audioFadeInMs.toFloat().coerceIn(0f, 3000f),
                        onValueChange = { onChangeFade(((it / 100f).toInt() * 100L).coerceIn(0L, 3000L), clip.audioFadeOutMs) },
                        valueRange = 0f..3000f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = CapCutPalette.AudioTrack,
                            inactiveTrackColor = CapCutPalette.TrackBg
                        )
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Fade Out", color = CapCutPalette.Muted, fontSize = 10.sp)
                        Text("${String.format(Locale.US, "%.1f", clip.audioFadeOutMs / 1000f)}d", color = CapCutPalette.Accent, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                    Slider(
                        value = clip.audioFadeOutMs.toFloat().coerceIn(0f, 3000f),
                        onValueChange = { onChangeFade(clip.audioFadeInMs, ((it / 100f).toInt() * 100L).coerceIn(0L, 3000L)) },
                        valueRange = 0f..3000f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = CapCutPalette.AudioTrack,
                            inactiveTrackColor = CapCutPalette.TrackBg
                        )
                    )
                }
            }
        }
    }
}

@Composable
internal fun CapCutOpacityQuickPanel(
    clip: VideoStudioClip,
    onChangeOpacity: (Float) -> Unit,
    onDone: () -> Unit
) {
    val presets = listOf(0.25f to "25%", 0.5f to "50%", 0.75f to "75%", 1.0f to "100%")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CapCutPalette.Surface)
            .testTag("ve_quick_opacity_panel")
    ) {
        HorizontalDivider(color = CapCutPalette.Hairline, thickness = 0.8.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuickPanelHeader(
                icon = Icons.Default.Opacity,
                title = "Opasitas Klip",
                badge = "${(clip.opacity * 100).toInt()}%",
                tint = CapCutPalette.Accent,
                doneTag = "ve_quick_opacity_done",
                doneDescription = "Selesai atur opasitas",
                onDone = onDone
            )
            Slider(
                value = clip.opacity.coerceIn(0.15f, 1f),
                onValueChange = { onChangeOpacity(it.coerceIn(0.15f, 1f)) },
                valueRange = 0.15f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = CapCutPalette.Accent,
                    inactiveTrackColor = CapCutPalette.TrackBg
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (op, label) ->
                    QuickChip(label = label, selected = abs(clip.opacity - op) < 0.04f, tint = CapCutPalette.Accent, monospace = true) {
                        onChangeOpacity(op)
                    }
                }
            }
        }
    }
}

@Composable
internal fun CapCutMaskQuickPanel(
    clip: VideoStudioClip,
    onSelectMask: (MaskShape) -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CapCutPalette.Surface)
            .testTag("ve_quick_mask_panel")
    ) {
        HorizontalDivider(color = CapCutPalette.Hairline, thickness = 0.8.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickPanelHeader(
                icon = Icons.Default.FilterBAndW,
                title = "Topeng Klip",
                badge = clip.maskShape.label,
                tint = CapCutPalette.Accent,
                doneTag = "ve_quick_mask_done",
                doneDescription = "Selesai pilih topeng",
                onDone = onDone
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MaskShape.entries.forEach { shape ->
                    QuickChip(label = shape.label, selected = clip.maskShape == shape, tint = CapCutPalette.Accent) {
                        onSelectMask(shape)
                    }
                }
            }
        }
    }
}

@Composable
internal fun CapCutBlendQuickPanel(
    clip: VideoStudioClip,
    onSelectBlend: (BlendModePreset) -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CapCutPalette.Surface)
            .testTag("ve_quick_blend_panel")
    ) {
        HorizontalDivider(color = CapCutPalette.Hairline, thickness = 0.8.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickPanelHeader(
                icon = Icons.Default.BlurOn,
                title = "Mode Paduan",
                badge = clip.blendMode.label,
                tint = CapCutPalette.Accent,
                doneTag = "ve_quick_blend_done",
                doneDescription = "Selesai pilih mode paduan",
                onDone = onDone
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BlendModePreset.entries.forEach { mode ->
                    QuickChip(label = mode.label, selected = clip.blendMode == mode, tint = CapCutPalette.Accent) {
                        onSelectBlend(mode)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPanelHeader(
    icon: ImageVector,
    title: String,
    badge: String,
    tint: Color,
    doneTag: String,
    doneDescription: String,
    onDone: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Text(text = title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Surface(color = CapCutPalette.TrackBg, shape = RoundedCornerShape(6.dp)) {
                Text(
                    text = badge,
                    color = tint,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        IconButton(onClick = onDone, modifier = Modifier.testTag(doneTag)) {
            Icon(Icons.Default.Check, contentDescription = doneDescription, tint = CapCutPalette.Accent)
        }
    }
}

@Composable
private fun QuickChip(
    label: String,
    selected: Boolean,
    tint: Color,
    monospace: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) tint.copy(alpha = 0.2f) else CapCutPalette.TrackBg,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .border(
                0.8.dp,
                if (selected) tint else CapCutPalette.Hairline,
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) tint else Color.White.copy(alpha = 0.85f),
            fontSize = 11.sp,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
