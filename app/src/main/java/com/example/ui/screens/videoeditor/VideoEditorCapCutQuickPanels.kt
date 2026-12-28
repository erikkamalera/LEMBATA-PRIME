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
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    onChangeSpeed: (Float) -> Unit,
    onDone: () -> Unit
) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.Speed,
                        contentDescription = null,
                        tint = CapCutPalette.Accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Kecepatan Klip",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = CapCutPalette.TrackBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${String.format(Locale.US, "%.2f", clip.speed)}× • ${String.format(Locale.US, "%.1f", clip.activeDurationMs / 1000f)}d",
                            color = CapCutPalette.Accent,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDone,
                    modifier = Modifier.testTag("ve_quick_speed_done")
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Selesai atur kecepatan",
                        tint = CapCutPalette.Accent
                    )
                }
            }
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
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                speedPresets.forEach { preset ->
                    val selected = abs(clip.speed - preset) < 0.04f
                    val label = if (preset == preset.toInt().toFloat()) "${preset.toInt()}×" else "${preset}×"
                    Surface(
                        color = if (selected) CapCutPalette.Accent.copy(alpha = 0.2f) else CapCutPalette.TrackBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                0.8.dp,
                                if (selected) CapCutPalette.Accent else CapCutPalette.Hairline,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onChangeSpeed(preset) }
                    ) {
                        Text(
                            text = label,
                            color = if (selected) CapCutPalette.Accent else Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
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
    onDone: () -> Unit
) {
    val isMuted = clip.volume <= 0.02f
    val presets = listOf(0f to "Bisu", 0.5f to "50%", 1.0f to "100%")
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = null,
                        tint = if (isMuted) CapCutPalette.Danger else CapCutPalette.Accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Volume Klip",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = CapCutPalette.TrackBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isMuted) "Bisu" else "${(clip.volume * 100).toInt()}%",
                            color = if (isMuted) CapCutPalette.Danger else CapCutPalette.Accent,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDone,
                    modifier = Modifier.testTag("ve_quick_volume_done")
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Selesai atur volume",
                        tint = CapCutPalette.Accent
                    )
                }
            }
            Slider(
                value = clip.volume.coerceIn(0f, 1f),
                onValueChange = { onChangeVolume(it.coerceIn(0f, 1f)) },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = if (isMuted) CapCutPalette.Danger else CapCutPalette.Accent,
                    inactiveTrackColor = CapCutPalette.TrackBg
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (vol, label) ->
                    val selected = abs(clip.volume - vol) < 0.04f
                    val tint = if (vol == 0f) CapCutPalette.Danger else CapCutPalette.Accent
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
                            .clickable { onChangeVolume(vol) }
                    ) {
                        Text(
                            text = label,
                            color = if (selected) tint else Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
