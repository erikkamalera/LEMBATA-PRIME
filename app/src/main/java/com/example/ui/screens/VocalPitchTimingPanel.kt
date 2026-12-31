package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.BeatGridDivision
import com.example.media.BeatGridResult
import com.example.media.BeatQuantizeSummary
import com.example.media.VocalBeatDrift
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import com.example.ui.components.premiumPressFx
import kotlin.math.roundToInt

private val PtPanel = Color(0xFF151D29)
private val PtCard = Color(0xFF1C2534)
private val PtAccent = Color(0xFF28D7B4)
private val PtPurple = Color(0xFFA97BFF)
private val PtGold = Color(0xFFFFC857)
private val PtCoral = Color(0xFFFF6B6B)
private val PtGreen = Color(0xFF47D16C)
private val PtMuted = Color(0xFF94A3B8)

/**
 * Companion DAW control card inside Manual Pitch Correction:
 * - Displays locked karaoke guide track status & volume control
 * - Runs Auto Beat Detection & vocal-to-beat drift analysis
 * - Applies natural WSOLA Auto-Quantize + manual global timing offset nudge
 */
@Composable
fun PitchBeatSyncPanel(
    karaokeTitle: String?,
    hasKaraoke: Boolean,
    recordedOffsetMs: Int,
    activeOffsetMs: Int,
    musicGuideVolume: Float,
    beatGrid: BeatGridResult?,
    drifts: List<VocalBeatDrift>,
    division: BeatGridDivision,
    quantizeStrength: Float,
    lastSummary: BeatQuantizeSummary?,
    isTimingModified: Boolean,
    isBusy: Boolean,
    onPickMusic: () -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onDivisionChange: (BeatGridDivision) -> Unit,
    onStrengthChange: (Float) -> Unit,
    onDetectBeats: () -> Unit,
    onAutoQuantize: () -> Unit,
    onOffsetChange: (Int) -> Unit,
    onAutoAlignGlobalOffset: () -> Unit,
    onJumpOffBeat: (forward: Boolean) -> Unit,
    onLockRecordedOffset: () -> Unit,
    onResetTiming: () -> Unit
) {
    val offBeatCount = drifts.count { it.isOffBeat }
    val isLockedToRecord = activeOffsetMs == recordedOffsetMs

    Surface(
        color = PtPanel,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, (if (hasKaraoke) PtPurple else PtGold).copy(alpha = 0.35f), RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Header: locked music guide status + picker
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        if (hasKaraoke) Icons.Default.Lock else Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = if (hasKaraoke) PtGreen else PtGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (hasKaraoke) "MUSIK PANDUAN (TERKUNCI)" else "MUSIK PANDUAN BELUM ADA",
                            color = if (hasKaraoke) PtGreen else PtGold,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            karaokeTitle ?: if (hasKaraoke) "Audio Karaoke Rekaman" else "Pilih musik rekaman agar pitch & ketukan pas",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                val pickMusicInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onPickMusic,
                    interactionSource = pickMusicInt,
                    color = PtPurple.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .border(0.75.dp, PtPurple.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .premiumPressFx(pickMusicInt, RoundedCornerShape(8.dp), accentGlow = PtPurple)
                        .testTag("pitch_pick_music_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Pilih musik panduan", tint = PtPurple, modifier = Modifier.size(13.dp))
                        Text(if (hasKaraoke) "Ganti" else "Pilih", color = PtPurple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (hasKaraoke) {
                // Live sync telemetry pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val startLabel = if (beatGrid != null && beatGrid.karaokeStartMs >= 1000L) {
                        " • Mulai ${formatKaraokeTime(beatGrid.karaokeStartMs)}"
                    } else ""
                    DawStatusPill(
                        text = if (isLockedToRecord) "Posisi Rekaman$startLabel ✓" else "Offset ${activeOffsetMs} ms",
                        color = if (isLockedToRecord) PtGreen else PtGold
                    )
                    if (beatGrid != null) {
                        DawStatusPill(
                            text = "${String.format(java.util.Locale.US, "%.1f", beatGrid.bpm)} BPM • ${(beatGrid.confidence * 100).roundToInt()}%",
                            color = PtAccent
                        )
                        DawStatusPill(
                            text = if (offBeatCount > 0) "$offBeatCount Lari" else "Ketukan Pas ✓",
                            color = if (offBeatCount > 0) PtCoral else PtGreen
                        )
                    }
                }

                // Music guide volume
                StudioLabeledSlider(
                    "Volume Musik Panduan (${(musicGuideVolume * 100).roundToInt()}%)",
                    musicGuideVolume,
                    0f..1.2f,
                    onValueChange = onMusicVolumeChange
                )

                // Grid division + Auto-Detect + Auto-Quantize
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PtCard, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = PtAccent, modifier = Modifier.size(14.dp))
                            Text("Deteksi & Rapikan Ketukan", color = PtAccent, fontSize = 9.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.2.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BeatGridDivision.entries.forEach { div ->
                            FilterChip(
                                selected = division == div,
                                onClick = { onDivisionChange(div) },
                                label = { Text(div.label, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PtAccent,
                                    selectedLabelColor = Color.Black,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }

                    StudioLabeledSlider(
                        "Kekuatan Rapikan Ketukan (${(quantizeStrength * 100).roundToInt()}%)",
                        quantizeStrength,
                        0.25f..1.0f,
                        onValueChange = onStrengthChange
                    )

                    if (lastSummary != null) {
                        Surface(
                            color = (if (lastSummary.fixedCount > 0) PtGreen else PtGold).copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val text = if (lastSummary.fixedCount > 0) {
                                "${lastSummary.fixedCount} ketukan dirapikan • Rata-rata lari ${lastSummary.avgDriftBeforeMs} ms → ${lastSummary.avgDriftAfterMs} ms"
                            } else {
                                "Ketukan vokal sudah cukup rapi (rata-rata ${lastSummary.avgDriftBeforeMs} ms dari grid)"
                            }
                            Text(
                                text,
                                color = if (lastSummary.fixedCount > 0) PtGreen else PtGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PremiumButton(
                            text = "Cari Ketukan",
                            onClick = onDetectBeats,
                            enabled = !isBusy,
                            tier = PremiumButtonTier.SECONDARY,
                            leadingIcon = Icons.Default.Timer,
                            accentColor = PtAccent,
                            contentColor = PtAccent,
                            fontSize = 10.5.sp,
                            cornerRadius = 11.dp,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f),
                            testTag = "pitch_detect_beat_btn"
                        )
                        PremiumButton(
                            text = "Rapikan Auto",
                            onClick = onAutoQuantize,
                            enabled = !isBusy && beatGrid != null,
                            tier = PremiumButtonTier.PRIMARY,
                            leadingIcon = Icons.Default.AutoFixHigh,
                            accentColor = PtAccent,
                            contentColor = Color.Black,
                            fontSize = 10.5.sp,
                            cornerRadius = 11.dp,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f),
                            testTag = "pitch_auto_quantize_btn"
                        )
                    }

                    if (beatGrid != null && offBeatCount > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PremiumButton(
                                text = "Lari Sblm",
                                onClick = { onJumpOffBeat(false) },
                                enabled = !isBusy,
                                tier = PremiumButtonTier.SECONDARY,
                                leadingIcon = Icons.Default.ChevronLeft,
                                accentColor = PtCoral,
                                contentColor = PtCoral,
                                fontSize = 10.sp,
                                cornerRadius = 11.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f),
                                testTag = "pitch_prev_offbeat_btn"
                            )
                            PremiumButton(
                                text = "Lari Brkt",
                                onClick = { onJumpOffBeat(true) },
                                enabled = !isBusy,
                                tier = PremiumButtonTier.SECONDARY,
                                leadingIcon = Icons.Default.ChevronRight,
                                accentColor = PtCoral,
                                contentColor = PtCoral,
                                fontSize = 10.sp,
                                cornerRadius = 11.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f),
                                testTag = "pitch_next_offbeat_btn"
                            )
                        }
                    }

                    // Manual global offset adjustment + 1-tap restore recorded lock
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            StudioLabeledSlider(
                                "Geser Timing Manual ($activeOffsetMs ms)",
                                activeOffsetMs.toFloat(),
                                -250f..250f,
                                onValueChange = { onOffsetChange(it.roundToInt()) }
                            )
                        }
                        if (!isLockedToRecord) {
                            val lockInt = remember { MutableInteractionSource() }
                            Surface(
                                onClick = onLockRecordedOffset,
                                interactionSource = lockInt,
                                color = PtGreen.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(0.75.dp, PtGreen.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                    .premiumPressFx(lockInt, RoundedCornerShape(6.dp), accentGlow = PtGreen)
                            ) {
                                Text(
                                    "Asli",
                                    color = PtGreen,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    if (isTimingModified) {
                        PremiumButton(
                            text = "Kembalikan Timing Rekaman Asli",
                            onClick = onResetTiming,
                            enabled = !isBusy,
                            tier = PremiumButtonTier.SECONDARY,
                            leadingIcon = Icons.Default.Refresh,
                            accentColor = PtMuted,
                            contentColor = PtMuted,
                            fontSize = 10.5.sp,
                            cornerRadius = 11.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (lastSummary != null && kotlin.math.abs(lastSummary.recommendedGlobalOffsetDeltaMs) >= 22) {
                        val autoOffInt = remember { MutableInteractionSource() }
                        Surface(
                            onClick = onAutoAlignGlobalOffset,
                            interactionSource = autoOffInt,
                            color = PtGold.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .border(0.75.dp, PtGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .premiumPressFx(autoOffInt, RoundedCornerShape(8.dp), accentGlow = PtGold)
                                .testTag("pitch_auto_offset_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Selaraskan jeda vokal otomatis (${if (lastSummary.recommendedGlobalOffsetDeltaMs >= 0) "+" else ""}${lastSummary.recommendedGlobalOffsetDeltaMs} ms)",
                                    color = PtGold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text("Pas Otomatis", color = PtGold, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        }
    }
}
