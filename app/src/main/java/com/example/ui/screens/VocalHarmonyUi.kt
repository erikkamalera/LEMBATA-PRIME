package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.media.DetectedChordSpan
import com.example.media.HarmonyBlendReport
import com.example.media.HarmonyStackPreset
import com.example.media.HarmonyVoiceType
import com.example.media.MusicKeyDetectionResult
import com.example.media.PitchNoteSegment
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.example.media.PitchScalePreset
import com.example.media.VocalHarmonyEngine
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import com.example.ui.components.premiumPressFx
import com.example.media.VocalHarmonyTrack
import com.example.media.midiToNoteName
import kotlin.math.abs
import kotlin.math.roundToInt

private val HmPanel = Color(0xFF091347)
private val HmCard = Color(0xFF0F1C5E)
private val HmHigh = Color(0xFFFF6EDB) // Vibrant neon magenta-pink for high harmony
private val HmLow = Color(0xFF3FA8FF)  // Electric sky-blue for low harmony
private val HmLead = Color(0xFF22E6FF) // Lead vocal neon cyan
private val HmGold = Color(0xFF38E4FF) // Bright cyan highlight
private val HmMuted = Color(0xFF9DB0EA)
private val HmDanger = Color(0xFFFF4D6D)

fun harmonyTrackColor(isHigh: Boolean): Color = if (isHigh) HmHigh else HmLow

/**
 * Popup modal shown when the user taps "Gandakan" on the vocal track to generate
 * a musical High or Low harmony track locked to the auto-detected music key.
 */
@Composable
fun HarmonyCreateDialog(
    detectedKey: MusicKeyDetectionResult,
    selectedScale: PitchScalePreset,
    existingCount: Int,
    hasKaraoke: Boolean = false,
    detectedChords: List<DetectedChordSpan> = emptyList(),
    onDismiss: () -> Unit,
    onCreate: (voiceType: HarmonyVoiceType, useScale: PitchScalePreset, useChordSmart: Boolean) -> Unit,
    onCreatePreset: (preset: HarmonyStackPreset, useScale: PitchScalePreset, useChordSmart: Boolean) -> Unit = { _, _, _ -> }
) {
    var chooseHigh by remember { mutableStateOf(true) }
    var activeType by remember { mutableStateOf(HarmonyVoiceType.HIGH_THIRD) }
    var activeScale by remember(selectedScale) { mutableStateOf(selectedScale) }
    var showKeyPicker by remember { mutableStateOf(false) }
    var useChordSmart by remember(hasKaraoke) { mutableStateOf(hasKaraoke) }

    val options = remember(chooseHigh) {
        HarmonyVoiceType.entries.filter { it.isHigh == chooseHigh }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = HmPanel,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .border(1.dp, HmGold.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(HmGold.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = HmGold, modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text("Gandakan Vokal (Harmoni)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black)
                            Text("Bagi suara otomatis mengikuti kunci musik", color = HmMuted, fontSize = 10.5.sp)
                        }
                    }
                }

                // Auto-detected music key banner
                Surface(
                    color = HmLead.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HmLead.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = HmLead, modifier = Modifier.size(17.dp))
                            Column {
                                Text(
                                    "KUNCI TERDETEKSI • ${detectedKey.sourceLabel.uppercase()}",
                                    color = HmLead,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.4.sp
                                )
                                Text(
                                    "${activeScale.label} (Akurasi ${(detectedKey.confidence * 100).roundToInt()}%)",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (activeScale != detectedKey.scale) {
                                val useKeyInt = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = { activeScale = detectedKey.scale },
                                    interactionSource = useKeyInt,
                                    color = HmLead.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .premiumPressFx(useKeyInt, RoundedCornerShape(8.dp), accentGlow = HmLead, isDark = true)
                                        .border(0.75.dp, HmLead.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                ) {
                                    Text(
                                        "Pakai ${detectedKey.scale.label}",
                                        color = HmLead,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            val changeKeyInt = remember { MutableInteractionSource() }
                            Surface(
                                onClick = { showKeyPicker = !showKeyPicker },
                                interactionSource = changeKeyInt,
                                color = HmCard,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .premiumPressFx(changeKeyInt, RoundedCornerShape(8.dp), accentGlow = HmLead, isDark = true)
                                    .border(0.75.dp, HmLead.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            ) {
                                Text(
                                    if (showKeyPicker) "Tutup" else "Ubah",
                                    color = HmLead,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                if (showKeyPicker) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PitchScalePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = activeScale == preset,
                                onClick = { activeScale = preset },
                                label = { Text(preset.label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = HmLead,
                                    selectedLabelColor = Color.Black,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                }

                // High vs Low primary selector
                Text("Pilih Arah Suara Harmoni", color = HmMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.3.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val highSelected = chooseHigh
                    val highInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = {
                            chooseHigh = true
                            activeType = HarmonyVoiceType.HIGH_THIRD
                        },
                        interactionSource = highInteraction,
                        color = if (highSelected) HmHigh.copy(alpha = 0.22f) else HmCard,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .premiumPressFx(highInteraction, RoundedCornerShape(12.dp), accentGlow = if (highSelected) HmHigh else null, isDark = true)
                            .border(1.5.dp, if (highSelected) HmHigh else Color.Transparent, RoundedCornerShape(12.dp))
                            .minimumInteractiveComponentSize()
                            .testTag("harmony_dir_high_btn")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = if (highSelected) HmHigh else HmMuted)
                            Text("Suara Tinggi", color = if (highSelected) HmHigh else Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Black)
                            Text("Di atas vokal asli", color = HmMuted, fontSize = 9.5.sp)
                        }
                    }
                    val lowSelected = !chooseHigh
                    val lowInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = {
                            chooseHigh = false
                            activeType = HarmonyVoiceType.LOW_THIRD
                        },
                        interactionSource = lowInteraction,
                        color = if (lowSelected) HmLow.copy(alpha = 0.22f) else HmCard,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .premiumPressFx(lowInteraction, RoundedCornerShape(12.dp), accentGlow = if (lowSelected) HmLow else null, isDark = true)
                            .border(1.5.dp, if (lowSelected) HmLow else Color.Transparent, RoundedCornerShape(12.dp))
                            .minimumInteractiveComponentSize()
                            .testTag("harmony_dir_low_btn")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = if (lowSelected) HmLow else HmMuted)
                            Text("Suara Rendah", color = if (lowSelected) HmLow else Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Black)
                            Text("Di bawah vokal asli", color = HmMuted, fontSize = 9.5.sp)
                        }
                    }
                }

                // Interval preset cards
                val accent = harmonyTrackColor(chooseHigh)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.forEach { vt ->
                        val isSel = activeType == vt
                        val vtInt = remember(vt) { MutableInteractionSource() }
                        Surface(
                            onClick = { activeType = vt },
                            interactionSource = vtInt,
                            color = if (isSel) accent.copy(alpha = 0.16f) else HmCard,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, if (isSel) accent else Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                                .premiumPressFx(vtInt, RoundedCornerShape(10.dp), accentGlow = if (isSel) accent else null)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(vt.title, color = if (isSel) accent else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(vt.description, color = HmMuted, fontSize = 10.sp)
                                }
                                if (isSel) {
                                    Icon(Icons.Default.Check, contentDescription = "Dipilih", tint = accent, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // Mode pembagian suara: Diatonis standar vs Chord Pintar mengikuti akor musik karaoke
                if (hasKaraoke) {
                    Text(
                        "MODE HARMONISASI PINTAR (DETEKSI AKOR MUSIK)",
                        color = HmMuted,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val smartInt = remember { MutableInteractionSource() }
                        Surface(
                            onClick = { useChordSmart = true },
                            interactionSource = smartInt,
                            color = if (useChordSmart) HmLead.copy(alpha = 0.22f) else HmCard,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1.15f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, if (useChordSmart) HmLead else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                .premiumPressFx(smartInt, RoundedCornerShape(10.dp), accentGlow = if (useChordSmart) HmLead else null, isDark = true)
                                .testTag("harmony_mode_chord_chip")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)) {
                                Text(
                                    "Akor Pintar ✓",
                                    color = if (useChordSmart) HmLead else Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1
                                )
                            }
                        }
                        val diaInt = remember { MutableInteractionSource() }
                        Surface(
                            onClick = { useChordSmart = false },
                            interactionSource = diaInt,
                            color = if (!useChordSmart) HmGold.copy(alpha = 0.22f) else HmCard,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, if (!useChordSmart) HmGold else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                .premiumPressFx(diaInt, RoundedCornerShape(10.dp), accentGlow = if (!useChordSmart) HmGold else null, isDark = true)
                                .testTag("harmony_mode_diatonic_chip")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)) {
                                Text(
                                    "Diatonis Skala",
                                    color = if (!useChordSmart) HmGold else Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (detectedChords.isNotEmpty()) {
                        val previewLabels = remember(detectedChords) {
                            detectedChords.map { it.label }.take(12)
                        }
                        val uniqueCount = remember(detectedChords) {
                            detectedChords.map { it.label }.distinct().size
                        }
                        Surface(
                            color = Color(0xFF060B32),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.75.dp, HmLead.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "AKOR TERDETEKSI ($uniqueCount UNIK • ${detectedChords.size} SEGMEN):",
                                    color = HmLead,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.4.sp
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    previewLabels.forEachIndexed { idx, lbl ->
                                        Text(
                                            text = if (idx < previewLabels.lastIndex) "$lbl →" else lbl,
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (detectedChords.size > 12) {
                                        Text("…", color = HmMuted, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        color = HmGold.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.75.dp, HmGold.copy(alpha = 0.3f), RoundedCornerShape(9.dp))
                    ) {
                        Text(
                            "Mode Diatonis aktif. Muat musik pengiring/karaoke agar Harmoni Otomatis dapat mendeteksi progresi akor otomatis.",
                            color = HmMuted,
                            fontSize = 9.5.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                // 1-Tap Studio Choir / Duet / Trio stack presets
                val slotsLeft = (4 - existingCount).coerceAtLeast(0)
                if (slotsLeft >= 2) {
                    Text(
                        "PAKET INSTAN (DUET / TRIO / CHOIR)",
                        color = HmGold,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HarmonyStackPreset.entries.forEach { preset ->
                            val presetInt = remember(preset) { MutableInteractionSource() }
                            Surface(
                                onClick = { onCreatePreset(preset, activeScale, useChordSmart) },
                                interactionSource = presetInt,
                                color = HmGold.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(0.9.dp, HmGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .premiumPressFx(presetInt, RoundedCornerShape(10.dp), accentGlow = HmGold)
                                    .testTag("harmony_preset_${preset.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(preset.title, color = HmGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                    Text(preset.shortLabel, color = Color.White.copy(alpha = 0.88f), fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
                                    Text(preset.subtitle, color = HmMuted, fontSize = 8.5.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                if (existingCount >= 4) {
                    Text(
                        "Maksimal 4 jalur harmoni agar suara tetap bersih & ringan diproses.",
                        color = HmGold,
                        fontSize = 10.sp
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PremiumButton(
                        text = "Batal",
                        onClick = onDismiss,
                        tier = PremiumButtonTier.SECONDARY,
                        contentColor = Color.White,
                        fontSize = 12.sp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.weight(0.9f)
                    )
                    PremiumButton(
                        text = "Buat Jalur Harmoni",
                        onClick = { onCreate(activeType, activeScale, useChordSmart) },
                        enabled = existingCount < 4,
                        tier = PremiumButtonTier.PRIMARY,
                        leadingIcon = Icons.Default.Add,
                        accentColor = accent,
                        contentColor = Color.Black,
                        fontSize = 12.sp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.weight(1.4f),
                        testTag = "harmony_confirm_create_btn"
                    )
                }
            }
        }
    }
}

/**
 * Horizontal track switcher directly above the Piano Roll so the user can jump seamlessly
 * between editing the Lead Vocal and any duplicated Harmony track.
 */
@Composable
fun HarmonyTrackSwitcherBar(
    harmonyTracks: List<VocalHarmonyTrack>,
    editingHarmonyId: String?,
    onSelectLead: () -> Unit,
    onSelectHarmony: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isLead = editingHarmonyId == null
        val leadInt = remember { MutableInteractionSource() }
        Surface(
            onClick = onSelectLead,
            interactionSource = leadInt,
            color = if (isLead) HmLead else HmCard,
            shape = RoundedCornerShape(9.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(9.dp))
                .premiumPressFx(leadInt, RoundedCornerShape(9.dp), accentGlow = if (isLead) HmLead else null, isDark = true)
                .border(
                    width = if (isLead) 1.dp else 0.75.dp,
                    color = if (isLead) Color.White.copy(alpha = 0.55f) else HmLead.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(9.dp)
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isLead) Color.Black else HmLead)
                )
                Text(
                    "Vokal Utama",
                    color = if (isLead) Color.Black else Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
        harmonyTracks.forEach { h ->
            val col = harmonyTrackColor(h.voiceType.isHigh)
            val sel = editingHarmonyId == h.id
            val harmInt = remember(h.id) { MutableInteractionSource() }
            Surface(
                onClick = { onSelectHarmony(h.id) },
                interactionSource = harmInt,
                color = if (sel) col else HmCard,
                shape = RoundedCornerShape(9.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(9.dp))
                    .premiumPressFx(harmInt, RoundedCornerShape(9.dp), accentGlow = if (sel) col else null, isDark = true)
                    .border(
                        width = if (sel) 1.dp else 0.75.dp,
                        color = if (sel) Color.White.copy(alpha = 0.55f) else col.copy(alpha = if (h.isMuted) 0.22f else 0.45f),
                        shape = RoundedCornerShape(9.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (sel) Color.Black else if (h.isMuted) HmMuted else col)
                    )
                    val muteTag = if (h.isMuted) " (M)" else ""
                    Text(
                        "${h.voiceType.shortLabel}$muteTag",
                        color = if (sel) Color.Black else if (h.isMuted) HmMuted else col,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black
                    )
                    if (h.isChordAware && !h.isMuted) {
                        Text(
                            "AKOR",
                            color = if (sel) Color.Black.copy(alpha = 0.85f) else HmLead,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (sel) Color.Black.copy(alpha = 0.14f) else HmLead.copy(alpha = 0.18f))
                                .padding(horizontal = 3.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Panel listing all duplicated harmony vocal tracks with miniature aligned pitch contours,
 * quick Edit, Mute, Regenerate, Delete, Volume & Stereo Pan controls.
 */
@Composable
fun HarmonyTracksPanel(
    leadSegments: List<PitchNoteSegment>,
    harmonyTracks: List<VocalHarmonyTrack>,
    editingHarmonyId: String?,
    soloHarmonyId: String?,
    onEditTrack: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onToggleSolo: (String) -> Unit,
    onVolumeChange: (String, Float) -> Unit,
    onPanChange: (String, Float) -> Unit,
    onRegenerate: (String) -> Unit,
    onDelete: (String) -> Unit,
    onOpenAddDialog: () -> Unit,
    onSyncAllKeys: () -> Unit = {},
    onRedetectKey: () -> Unit = {},
    onUpdateTrack: (String, (VocalHarmonyTrack) -> VocalHarmonyTrack) -> Unit = { _, _ -> },
    onTransposeTrack: (String, Int) -> Unit = { _, _ -> },
    onChangeVoiceType: (String, HarmonyVoiceType) -> Unit = { _, _ -> },
    onReharmonizeChord: (String) -> Unit = {},
    onApplyCharacterPreset: (String) -> Unit = {},
    onAutoSpreadPan: () -> Unit = {},
    onSelectLead: () -> Unit = {},
    onToggleMuteAll: () -> Unit = {},
    onAutoPolishHarmonies: () -> Unit = {},
    onClearAllHarmonies: () -> Unit = {},
    isChorusOnlyActive: Boolean = false,
    onChorusOnlyMode: (Boolean) -> Unit = {},
    onAuditionTrack: (String) -> Unit = {},
    onReharmonizeAll: () -> Unit = {},
    onSwapVoiceHeights: () -> Unit = {},
    onSmoothVoiceLeading: () -> Unit = {},
    onAutoHumanizeChoir: () -> Unit = {},
    selectedScale: PitchScalePreset = PitchScalePreset.C_MAJOR,
    hasKaraoke: Boolean = false,
    detectedChords: List<DetectedChordSpan> = emptyList(),
    playheadMs: Long = 0L,
    onSeekChord: (Long) -> Unit = {}
) {
    var expandedTrackId by remember { mutableStateOf<String?>(null) }
    var showAdvancedHarmony by remember { mutableStateOf(false) }
    val blendReport = remember(leadSegments, harmonyTracks, selectedScale, detectedChords) {
        VocalHarmonyEngine.analyzeHarmonyBlendReport(
            leadSegments = leadSegments,
            harmonyTracks = harmonyTracks,
            scale = selectedScale,
            detectedChords = detectedChords
        )
    }
    Surface(
        color = HmPanel,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HmGold.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "JALUR HARMONI VOKAL (${harmonyTracks.size}/4)",
                        color = HmGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp
                    )
                    val activeCount = harmonyTracks.count { !it.isMuted }
                    val chordCount = harmonyTracks.count { it.isChordAware }
                    val chordSuffix = if (chordCount > 0) " • $chordCount ikut akor" else ""
                    Text(
                        "$activeCount aktif$chordSuffix • Ketuk jalur untuk edit nada",
                        color = HmMuted,
                        fontSize = 10.sp
                    )
                    if (soloHarmonyId != null) {
                        val soloName = harmonyTracks.firstOrNull { it.id == soloHarmonyId }?.name ?: "Jalur"
                        Surface(
                            onClick = { onToggleSolo(soloHarmonyId) },
                            color = HmGold.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .minimumInteractiveComponentSize()
                                .border(0.7.dp, HmGold, RoundedCornerShape(6.dp))
                                .testTag("harmony_clear_solo_badge")
                        ) {
                            Text(
                                text = "SOLO: $soloName ×",
                                color = HmGold,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val allMuted = harmonyTracks.isNotEmpty() && harmonyTracks.all { it.isMuted }
                    val muteAllInt = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onToggleMuteAll,
                        interactionSource = muteAllInt,
                        color = if (allMuted) HmDanger.copy(alpha = 0.20f) else HmCard,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                0.75.dp,
                                if (allMuted) HmDanger.copy(alpha = 0.65f) else HmLead.copy(alpha = 0.35f),
                                RoundedCornerShape(8.dp)
                            )
                            .premiumPressFx(muteAllInt, RoundedCornerShape(8.dp), accentGlow = if (allMuted) HmDanger else HmLead, isDark = true)
                            .testTag("harmony_mute_all_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                if (allMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (allMuted) "Aktifkan semua harmoni" else "Bisukan semua harmoni",
                                tint = if (allMuted) HmDanger else HmLead,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                if (allMuted) "Aktifkan" else "Bisu A/B",
                                color = if (allMuted) HmDanger else HmLead,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                    if (harmonyTracks.size < 4) {
                        val addMoreInt = remember { MutableInteractionSource() }
                        Surface(
                            onClick = onOpenAddDialog,
                            interactionSource = addMoreInt,
                            color = HmGold.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .border(0.75.dp, HmGold.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .premiumPressFx(addMoreInt, RoundedCornerShape(8.dp), accentGlow = HmGold)
                                .testTag("harmony_add_more_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Tambah harmoni", tint = HmGold, modifier = Modifier.size(14.dp))
                                Text("Tambah", color = HmGold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }

            // Direct Link back to Lead Vocal Pitch Correction whenever editing harmony
            if (editingHarmonyId != null) {
                PremiumButton(
                    text = "Kembali ke Koreksi Nada (Vokal Utama)",
                    onClick = onSelectLead,
                    tier = PremiumButtonTier.SECONDARY,
                    leadingIcon = Icons.Default.Edit,
                    accentColor = HmLead,
                    contentColor = HmLead,
                    fontSize = 11.sp,
                    cornerRadius = 10.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "harmony_back_to_pitch_btn"
                )
            }

            // Live Detected Music Chord Progression Bar (synced to playheadMs)
            if (detectedChords.isNotEmpty()) {
                Surface(
                    color = Color(0xFF060B32),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.75.dp, HmLead.copy(alpha = 0.3f), RoundedCornerShape(9.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            "AKOR (${detectedChords.size}):",
                            color = HmLead,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.4.sp
                        )
                        detectedChords.take(24).forEachIndexed { cIdx, ch ->
                            val isNow = playheadMs in ch.startMs..ch.endMs
                            val cInt = remember(cIdx, ch.startMs) { MutableInteractionSource() }
                            Surface(
                                onClick = { onSeekChord(ch.startMs) },
                                interactionSource = cInt,
                                color = if (isNow) HmLead else Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(5.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(5.dp))
                                    .premiumPressFx(cInt, RoundedCornerShape(5.dp), accentGlow = if (isNow) HmLead else null, isDark = true)
                                    .border(0.6.dp, if (isNow) Color.White.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(5.dp))
                                    .testTag("harmony_chord_jump_$cIdx")
                            ) {
                                Text(
                                    text = ch.label,
                                    color = if (isNow) Color.Black else Color.White,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (isNow) FontWeight.Black else FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    // Live Harmony Voicing Readout synced to playhead
                    val playSeg = remember(leadSegments, playheadMs) {
                        leadSegments.firstOrNull { it.isVoiced && playheadMs in it.startMs..it.endMs }
                            ?: leadSegments.firstOrNull { it.isVoiced }
                    }
                    if (playSeg != null && harmonyTracks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0A1142))
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "SUSUNAN:",
                                color = HmMuted,
                                fontSize = 7.8.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.4.sp
                            )
                            Text(
                                "Lead ${midiToNoteName(playSeg.targetMidi)}",
                                color = HmLead,
                                fontSize = 8.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black
                            )
                            harmonyTracks.filter { !it.isMuted }.forEach { ht ->
                                val hShift = ht.noteShifts[playSeg.id] ?: (playSeg.shiftSemitones + ht.voiceType.chromaticFallback)
                                val hColor = harmonyTrackColor(ht.voiceType.isHigh)
                                val isErased = playSeg.id in ht.mutedNoteIds
                                Text(
                                    text = if (isErased) "${ht.voiceType.shortLabel}: Bisu" else "${ht.voiceType.shortLabel} ${midiToNoteName(playSeg.detectedMidi + hShift)}",
                                    color = if (isErased) HmMuted else hColor,
                                    fontSize = 8.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Quick batch actions: Re-detect key from music & sync all harmonies to current scale
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val redetectInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onRedetectKey,
                    interactionSource = redetectInt,
                    color = HmLead.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .border(0.75.dp, HmLead.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                        .premiumPressFx(redetectInt, RoundedCornerShape(8.dp), accentGlow = HmLead)
                        .testTag("harmony_redetect_key_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = HmLead, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Deteksi Kunci", color = HmLead, fontSize = 9.5.sp, fontWeight = FontWeight.Black, maxLines = 1)
                    }
                }
                val syncAllInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onSyncAllKeys,
                    interactionSource = syncAllInt,
                    color = HmGold.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .border(0.75.dp, HmGold.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                        .premiumPressFx(syncAllInt, RoundedCornerShape(8.dp), accentGlow = HmGold)
                        .testTag("harmony_sync_all_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = HmGold, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Samakan Kunci", color = HmGold, fontSize = 9.5.sp, fontWeight = FontWeight.Black, maxLines = 1)
                    }
                }
            }

            // 1-Tap Harmony Character Presets (essential) + collapsible Advanced controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    "HALUS" to "Halus",
                    "POP_STEREO" to "Pop Stereo",
                    "PADUAN" to "Paduan",
                    "REFF_TEBAL" to "Reff Tebal"
                ).forEach { (id, lbl) ->
                    val charInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { onApplyCharacterPreset(id) },
                        interactionSource = charInteraction,
                        color = HmCard,
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(7.dp))
                            .premiumPressFx(charInteraction, RoundedCornerShape(7.dp), accentGlow = HmGold, isDark = true)
                            .border(0.75.dp, HmGold.copy(alpha = 0.35f), RoundedCornerShape(7.dp))
                            .testTag("harmony_char_${id.lowercase()}")
                    ) {
                        Text(
                            text = lbl,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
                val reffInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onChorusOnlyMode(!isChorusOnlyActive) },
                    interactionSource = reffInt,
                    color = if (isChorusOnlyActive) HmGold.copy(alpha = 0.22f) else HmCard,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .border(0.8.dp, if (isChorusOnlyActive) HmGold else Color.White.copy(alpha = 0.22f), RoundedCornerShape(7.dp))
                        .premiumPressFx(reffInt, RoundedCornerShape(7.dp), accentGlow = HmGold, isDark = true)
                        .testTag("harmony_chorus_only_btn")
                ) {
                    Text(
                        text = if (isChorusOnlyActive) "Hanya Reff ✓" else "Hanya Reff",
                        color = if (isChorusOnlyActive) HmGold else Color.White.copy(alpha = 0.88f),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                val moreHarmInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = { showAdvancedHarmony = !showAdvancedHarmony },
                    interactionSource = moreHarmInt,
                    color = if (showAdvancedHarmony) HmLead.copy(alpha = 0.18f) else HmCard,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .border(0.8.dp, HmLead.copy(alpha = 0.5f), RoundedCornerShape(7.dp))
                        .premiumPressFx(moreHarmInt, RoundedCornerShape(7.dp), accentGlow = HmLead, isDark = true)
                        .testTag("harmony_more_tools_toggle")
                ) {
                    Text(
                        text = if (showAdvancedHarmony) "Tutup ▴" else "Lanjutan ▾",
                        color = HmLead,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            AnimatedVisibility(visible = showAdvancedHarmony) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val spreadInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onAutoSpreadPan,
                        interactionSource = spreadInteraction,
                        color = HmLead.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(7.dp))
                            .premiumPressFx(spreadInteraction, RoundedCornerShape(7.dp), accentGlow = HmLead, isDark = true)
                            .border(0.75.dp, HmLead.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                            .testTag("harmony_auto_spread_btn")
                    ) {
                        Text(
                            text = "Sebar Kiri/Kanan",
                            color = HmLead,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    val balanceInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = {
                            val targets = when (harmonyTracks.size) {
                                1 -> listOf(0.54f)
                                2 -> listOf(0.50f, 0.46f)
                                3 -> listOf(0.48f, 0.44f, 0.38f)
                                else -> listOf(0.44f, 0.42f, 0.36f, 0.34f)
                            }
                            harmonyTracks.forEachIndexed { idx, t ->
                                onVolumeChange(t.id, targets.getOrElse(idx) { 0.40f })
                            }
                        },
                        interactionSource = balanceInteraction,
                        color = HmGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(7.dp))
                            .premiumPressFx(balanceInteraction, RoundedCornerShape(7.dp), accentGlow = HmGold, isDark = true)
                            .border(0.75.dp, HmGold.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                            .testTag("harmony_balance_vol_btn")
                    ) {
                        Text(
                            text = "Seimbangkan Vol",
                            color = HmGold,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    listOf("Lebar" to 0.85f, "Rapat" to 0.35f).forEach { (lbl, widthPan) ->
                        val wInt = remember(lbl) { MutableInteractionSource() }
                        Surface(
                            onClick = {
                                val pattern = when (harmonyTracks.size) {
                                    1 -> listOf(0f)
                                    2 -> listOf(-widthPan, widthPan)
                                    3 -> listOf(-widthPan, 0f, widthPan)
                                    else -> listOf(-widthPan, -widthPan * 0.42f, widthPan * 0.42f, widthPan)
                                }
                                harmonyTracks.forEachIndexed { idx, t ->
                                    onPanChange(t.id, pattern.getOrElse(idx) { 0f })
                                }
                            },
                            interactionSource = wInt,
                            color = HmCard,
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(7.dp))
                                .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(7.dp))
                                .premiumPressFx(wInt, RoundedCornerShape(7.dp), accentGlow = HmLead, isDark = true)
                                .testTag("harmony_width_${lbl.lowercase()}")
                        ) {
                            Text(
                                text = "Stereo $lbl",
                                color = Color.White.copy(alpha = 0.86f),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                    if (hasKaraoke && harmonyTracks.isNotEmpty()) {
                        val reharmAllInt = remember { MutableInteractionSource() }
                        Surface(
                            onClick = onReharmonizeAll,
                            interactionSource = reharmAllInt,
                            color = HmLead.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(7.dp))
                                .border(0.8.dp, HmLead.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                                .premiumPressFx(reharmAllInt, RoundedCornerShape(7.dp), accentGlow = HmLead, isDark = true)
                                .testTag("harmony_reharmonize_all_btn")
                        ) {
                            Text(
                                text = "Pas Akor Semua",
                                color = HmLead,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                    if (harmonyTracks.isNotEmpty()) {
                        val swapInt = remember { MutableInteractionSource() }
                        Surface(
                            onClick = onSwapVoiceHeights,
                            interactionSource = swapInt,
                            color = HmCard,
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(7.dp))
                                .border(0.8.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(7.dp))
                                .premiumPressFx(swapInt, RoundedCornerShape(7.dp), accentGlow = HmGold, isDark = true)
                                .testTag("harmony_swap_heights_btn")
                        ) {
                            Text(
                                text = "Tukar Tinggi/Rendah",
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        val smoothVlInt = remember { MutableInteractionSource() }
                        Surface(
                            onClick = onSmoothVoiceLeading,
                            interactionSource = smoothVlInt,
                            color = Color(0xFF47D16C).copy(alpha = 0.14f),
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(7.dp))
                                .border(0.8.dp, Color(0xFF47D16C).copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                                .premiumPressFx(smoothVlInt, RoundedCornerShape(7.dp), accentGlow = Color(0xFF47D16C), isDark = true)
                                .testTag("harmony_smooth_voice_leading_btn")
                        ) {
                            Text(
                                text = "Haluskan Loncatan",
                                color = Color(0xFF47D16C),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        val choirHumInt = remember { MutableInteractionSource() }
                        Surface(
                            onClick = onAutoHumanizeChoir,
                            interactionSource = choirHumInt,
                            color = HmGold.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(7.dp))
                                .border(0.8.dp, HmGold.copy(alpha = 0.48f), RoundedCornerShape(7.dp))
                                .premiumPressFx(choirHumInt, RoundedCornerShape(7.dp), accentGlow = HmGold, isDark = true)
                                .testTag("harmony_humanize_all_btn")
                        ) {
                            Text(
                                text = "Suara Alami Choir",
                                color = HmGold,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                    if (harmonyTracks.size > 1) {
                        val clearInt = remember { MutableInteractionSource() }
                        Surface(
                            onClick = onClearAllHarmonies,
                            interactionSource = clearInt,
                            color = HmDanger.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(7.dp))
                                .border(0.75.dp, HmDanger.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                                .premiumPressFx(clearInt, RoundedCornerShape(7.dp), accentGlow = HmDanger, isDark = true)
                                .testTag("harmony_clear_all_btn")
                        ) {
                            Text(
                                text = "Hapus Semua",
                                color = HmDanger,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Live Auto-Harmony Blend Quality Report Card + 1-Tap Rapikan
            if (blendReport.score > 0) {
                val bColor = when {
                    blendReport.score >= 84 -> Color(0xFF00E5B0)
                    blendReport.score >= 66 -> HmGold
                    else -> HmDanger
                }
                Surface(
                    color = Color(0xFF060B32),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.9.dp, bColor.copy(alpha = 0.48f), RoundedCornerShape(10.dp))
                        .testTag("harmony_blend_report_card")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Kualitas Harmoni",
                                    color = Color.White,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(color = bColor.copy(alpha = 0.2f), shape = RoundedCornerShape(5.dp)) {
                                    Text(
                                        "${blendReport.score}/100 • ${blendReport.ratingLabel}",
                                        color = bColor,
                                        fontSize = 8.8.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (harmonyTracks.count { !it.isMuted } >= 1) {
                                val fixInt = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = onAutoPolishHarmonies,
                                    interactionSource = fixInt,
                                    color = HmLead.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(7.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(7.dp))
                                        .border(0.8.dp, HmLead.copy(alpha = 0.65f), RoundedCornerShape(7.dp))
                                        .premiumPressFx(fixInt, RoundedCornerShape(7.dp), accentGlow = HmLead, isDark = true)
                                        .testTag("harmony_auto_polish_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = HmLead, modifier = Modifier.size(11.dp))
                                        Text("Rapikan", color = HmLead, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Akor ${blendReport.chordCoveragePct}%",
                                color = if (blendReport.chordCoveragePct >= 80) Color(0xFF00E5B0) else HmGold,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Tabrak ${blendReport.clashCount}",
                                color = if (blendReport.clashCount <= 2) Color(0xFF00E5B0) else HmDanger,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Stereo: ${blendReport.stereoBalanceLabel}",
                                color = HmMuted,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            blendReport.tip,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 9.2.sp,
                            lineHeight = 12.5.sp
                        )
                        // Mini Stereo Stage Map (Lead C + every Harmony voice positioned by L/R pan & pitch lift)
                        if (harmonyTracks.isNotEmpty()) {
                            HarmonyStereoStageMap(
                                tracks = harmonyTracks,
                                soloHarmonyId = soloHarmonyId,
                                leadSegments = leadSegments
                            )
                        }
                    }
                }
            }

            harmonyTracks.forEach { track ->
                val col = harmonyTrackColor(track.voiceType.isHigh)
                val isEditing = editingHarmonyId == track.id
                val isSolo = soloHarmonyId == track.id
                Surface(
                    color = if (isEditing) col.copy(alpha = 0.11f) else HmCard,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.2.dp, if (isEditing) col else col.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .clickable { onEditTrack(track.id) }
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(col.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (track.voiceType.isHigh) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                        contentDescription = null,
                                        tint = col,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            track.name,
                                            color = if (track.isMuted) HmMuted else Color.White,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (track.isChordAware) {
                                            Text(
                                                "CHORD",
                                                color = HmLead,
                                                fontSize = 7.5.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(HmLead.copy(alpha = 0.16f))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        } else {
                                            Text(
                                                "DIATONIS",
                                                color = HmMuted,
                                                fontSize = 7.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color.White.copy(alpha = 0.08f))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                        if (track.mutedNoteIds.isNotEmpty()) {
                                            Text(
                                                "${track.mutedNoteIds.size} BISU",
                                                color = HmDanger,
                                                fontSize = 7.5.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(HmDanger.copy(alpha = 0.16f))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    val editedLbl = if (track.isManuallyEdited) " • Manual" else " • Auto"
                                    val voicedIntervals = leadSegments.filter { it.isVoiced && !it.isMuted }.map { s ->
                                        val hs = track.noteShifts[s.id] ?: (s.shiftSemitones + track.voiceType.chromaticFallback)
                                        hs - s.shiftSemitones
                                    }
                                    val avgInt = if (voicedIntervals.isNotEmpty()) voicedIntervals.average() else track.voiceType.chromaticFallback.toDouble()
                                    val avgStr = String.format(java.util.Locale.US, "%+.1f st", avgInt)
                                    Text(
                                        "Kunci ${track.detectedKeyName} • $avgStr$editedLbl",
                                        color = col,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val soloTrackInteraction = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = { onToggleSolo(track.id) },
                                    interactionSource = soloTrackInteraction,
                                    color = if (isSolo) HmGold else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .premiumPressFx(soloTrackInteraction, RoundedCornerShape(6.dp), accentGlow = if (isSolo) HmGold else null, isDark = true)
                                        .border(1.dp, if (isSolo) HmGold else HmMuted.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                ) {
                                    Text(
                                        "S",
                                        color = if (isSolo) Color.Black else HmMuted,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onAuditionTrack(track.id) },
                                    modifier = Modifier.testTag("harmony_audition_track_${track.id}")
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = "Dengar jalur harmoni ini",
                                        tint = HmLead,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(onClick = { onToggleMute(track.id) }) {
                                    Icon(
                                        if (track.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = if (track.isMuted) "Aktifkan suara harmony" else "Bisukan harmony",
                                        tint = if (track.isMuted) HmDanger else HmLead,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { onRegenerate(track.id) }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Bagi ulang otomatis", tint = col, modifier = Modifier.size(17.dp))
                                }
                                IconButton(onClick = { onDelete(track.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus track harmony", tint = HmDanger, modifier = Modifier.size(17.dp))
                                }
                            }
                        }

                        // Mini aligned pitch-contour preview (Lead faint cyan vs Harmony colored bars)
                        HarmonyMiniContourCanvas(
                            leadSegments = leadSegments,
                            track = track,
                            accentColor = col
                        )

                        // Volume + Stereo Pan L / C / R
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                val volDb = if (track.volume <= 0.01f) "-∞ dB" else {
                                    String.format(java.util.Locale.US, "%+.1f dB", 20.0 * kotlin.math.log10(track.volume.toDouble()))
                                }
                                StudioLabeledSlider(
                                    label = "Volume ${(track.volume * 100).roundToInt()}% • $volDb",
                                    value = track.volume,
                                    range = 0f..1.1f,
                                    onValueChange = { onVolumeChange(track.id, it) }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                listOf(-0.55f to "L", 0f to "C", 0.55f to "R").forEach { (p, lbl) ->
                                    val pSel = abs(track.pan - p) < 0.12f
                                    val panInteraction = remember { MutableInteractionSource() }
                                    Surface(
                                        onClick = { onPanChange(track.id, p) },
                                        interactionSource = panInteraction,
                                        color = if (pSel) col else HmPanel,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(6.dp))
                                            .premiumPressFx(panInteraction, RoundedCornerShape(6.dp), accentGlow = if (pSel) col else null, isDark = true)
                                            .border(0.8.dp, if (pSel) Color.White.copy(alpha = 0.55f) else HmMuted.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                                    ) {
                                        Text(
                                            lbl,
                                            color = if (pSel) Color.Black else HmMuted,
                                            fontSize = 9.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isFxOpen = expandedTrackId == track.id
                            val fxInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = { expandedTrackId = if (isFxOpen) null else track.id },
                                interactionSource = fxInteraction,
                                color = if (isFxOpen) HmGold.copy(alpha = 0.22f) else HmPanel,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .premiumPressFx(fxInteraction, RoundedCornerShape(8.dp), accentGlow = if (isFxOpen) HmGold else null, isDark = true)
                                    .border(0.75.dp, if (isFxOpen) HmGold else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                    .testTag("harmony_fx_toggle_${track.id}")
                            ) {
                                Text(
                                    if (isFxOpen) "Tutup Karakter" else "Karakter & Ruang",
                                    color = if (isFxOpen) HmGold else HmMuted,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                            val editInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = { onEditTrack(track.id) },
                                interactionSource = editInteraction,
                                color = if (isEditing) col else col.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .premiumPressFx(editInteraction, RoundedCornerShape(8.dp), accentGlow = col, isDark = true)
                                    .border(0.75.dp, if (isEditing) Color.White.copy(alpha = 0.45f) else col.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                    .testTag("harmony_edit_track_${track.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, tint = if (isEditing) Color.Black else col, modifier = Modifier.size(13.dp))
                                    Text(
                                        if (isEditing) "Sedang Diedit" else "Edit Nada Manual",
                                        color = if (isEditing) Color.Black else col,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }

                        // Expandable Studio Harmony Sound Shaping & Transpose Drawer
                        if (expandedTrackId == track.id) {
                            Surface(
                                color = Color(0xFF060B32),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(0.75.dp, col.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    val fxModified = abs(track.formantShift) > 0.05f ||
                                        abs(track.humanize - 0.45f) > 0.02f ||
                                        abs(track.warmth - 0.38f) > 0.02f ||
                                        abs(track.reverbSend - 0.22f) > 0.02f
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            if (track.isChordAware) "KARAKTER STUDIO • MODE AKOR PINTAR" else "KARAKTER STUDIO • MODE DIATONIS",
                                            color = col,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 0.4.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (fxModified) {
                                            val resetFxInt = remember(track.id) { MutableInteractionSource() }
                                            Surface(
                                                onClick = {
                                                    onUpdateTrack(track.id) {
                                                        it.copy(
                                                            formantShift = 0f,
                                                            humanize = 0.45f,
                                                            warmth = 0.38f,
                                                            reverbSend = 0.22f
                                                        )
                                                    }
                                                },
                                                interactionSource = resetFxInt,
                                                color = HmCard,
                                                shape = RoundedCornerShape(7.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .border(0.75.dp, col.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                                                    .premiumPressFx(resetFxInt, RoundedCornerShape(7.dp), accentGlow = col)
                                                    .testTag("harmony_reset_fx_${track.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(Icons.Default.Refresh, contentDescription = "Atur ulang karakter", tint = col, modifier = Modifier.size(11.dp))
                                                    Text("Ulang Efek", color = col, fontSize = 8.5.sp, fontWeight = FontWeight.Black)
                                                }
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        val octDownInt = remember(track.id) { MutableInteractionSource() }
                                        Surface(
                                            onClick = { onTransposeTrack(track.id, -12) },
                                            interactionSource = octDownInt,
                                            color = HmCard,
                                            shape = RoundedCornerShape(7.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(7.dp))
                                                .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(7.dp))
                                                .premiumPressFx(octDownInt, RoundedCornerShape(7.dp), accentGlow = col)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)) {
                                                Text("-1 Okt", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        val octUpInt = remember(track.id) { MutableInteractionSource() }
                                        Surface(
                                            onClick = { onTransposeTrack(track.id, 12) },
                                            interactionSource = octUpInt,
                                            color = HmCard,
                                            shape = RoundedCornerShape(7.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(7.dp))
                                                .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(7.dp))
                                                .premiumPressFx(octUpInt, RoundedCornerShape(7.dp), accentGlow = col)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)) {
                                                Text("+1 Okt", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        if (hasKaraoke) {
                                            val chordSmartInt = remember(track.id) { MutableInteractionSource() }
                                            Surface(
                                                onClick = { onReharmonizeChord(track.id) },
                                                interactionSource = chordSmartInt,
                                                color = HmLead.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(7.dp),
                                                modifier = Modifier
                                                    .weight(1.35f)
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .border(0.75.dp, HmLead.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                                                    .premiumPressFx(chordSmartInt, RoundedCornerShape(7.dp), accentGlow = HmLead)
                                            ) {
                                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 7.dp, vertical = 7.dp)) {
                                                    Text("Akor Pintar", color = HmLead, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        "Interval Suara (Ganti Instan)",
                                        color = HmMuted,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        HarmonyVoiceType.entries.forEach { vt ->
                                            val isCur = track.voiceType == vt
                                            val vtInt = remember(track.id, vt.name) { MutableInteractionSource() }
                                            val chipText = when (vt) {
                                                HarmonyVoiceType.HIGH_THIRD -> "3↑"
                                                HarmonyVoiceType.HIGH_FIFTH -> "5↑"
                                                HarmonyVoiceType.HIGH_OCTAVE -> "Okt↑"
                                                HarmonyVoiceType.LOW_THIRD -> "3↓"
                                                HarmonyVoiceType.LOW_FIFTH -> "5↓"
                                                HarmonyVoiceType.LOW_OCTAVE -> "Okt↓"
                                            }
                                            Surface(
                                                onClick = { if (!isCur) onChangeVoiceType(track.id, vt) },
                                                interactionSource = vtInt,
                                                color = if (isCur) col.copy(alpha = 0.24f) else HmCard,
                                                shape = RoundedCornerShape(7.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .border(0.8.dp, if (isCur) col else Color.White.copy(alpha = 0.16f), RoundedCornerShape(7.dp))
                                                    .premiumPressFx(vtInt, RoundedCornerShape(7.dp), accentGlow = if (isCur) col else null)
                                                    .testTag("harmony_interval_${track.id}_${vt.name.lowercase()}")
                                            ) {
                                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)) {
                                                    Text(
                                                        chipText,
                                                        color = if (isCur) col else Color.White,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Black
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        "Ketebalan Paduan Suara",
                                        color = HmMuted,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        val choirPresets = listOf(
                                            Triple("Solo 1×", 0.22f, 0.16f),
                                            Triple("Ganda 2×", 0.52f, 0.28f),
                                            Triple("Koor 4×", 0.85f, 0.46f)
                                        )
                                        choirPresets.forEach { (label, hum, rev) ->
                                            val isMatch = kotlin.math.abs(track.humanize - hum) < 0.08f
                                            val chInt = remember(track.id, label) { MutableInteractionSource() }
                                            Surface(
                                                onClick = {
                                                    onUpdateTrack(track.id) {
                                                        it.copy(
                                                            humanize = hum,
                                                            reverbSend = rev,
                                                            warmth = if (label.startsWith("Koor")) 0.56f else it.warmth
                                                        )
                                                    }
                                                },
                                                interactionSource = chInt,
                                                color = if (isMatch) HmGold.copy(alpha = 0.22f) else HmCard,
                                                shape = RoundedCornerShape(7.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .border(0.75.dp, if (isMatch) HmGold else Color.White.copy(alpha = 0.18f), RoundedCornerShape(7.dp))
                                                    .premiumPressFx(chInt, RoundedCornerShape(7.dp), accentGlow = if (isMatch) HmGold else null)
                                                    .testTag("harmony_choir_${track.id}_${label.take(4).lowercase()}")
                                            ) {
                                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                                                    Text(
                                                        label,
                                                        color = if (isMatch) HmGold else Color.White,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Black,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    val panPct = (track.pan * 100f).roundToInt()
                                    val panLabel = when {
                                        panPct < -3 -> "Posisi ${-panPct}% Kiri"
                                        panPct > 3 -> "Posisi ${panPct}% Kanan"
                                        else -> "Posisi Tengah"
                                    }
                                    StudioLabeledSlider(
                                        label = panLabel,
                                        value = track.pan,
                                        range = -1f..1f,
                                        onValueChange = { v -> onPanChange(track.id, v) }
                                    )
                                    StudioLabeledSlider(
                                        label = "Karakter ${String.format(java.util.Locale.US, "%+.1f", track.formantShift)} st (Tebal ↔ Cerah)",
                                        value = track.formantShift,
                                        range = -4f..4f,
                                        onValueChange = { v -> onUpdateTrack(track.id) { it.copy(formantShift = v) } }
                                    )
                                    StudioLabeledSlider(
                                        label = "Alami ${(track.humanize * 100).roundToInt()}% (Ketat ↔ Paduan Suara)",
                                        value = track.humanize,
                                        range = 0f..1f,
                                        onValueChange = { v -> onUpdateTrack(track.id) { it.copy(humanize = v) } }
                                    )
                                    StudioLabeledSlider(
                                        label = "Kehangatan ${(track.warmth * 100).roundToInt()}% (Jaga Vokal Utama)",
                                        value = track.warmth,
                                        range = 0f..1f,
                                        onValueChange = { v -> onUpdateTrack(track.id) { it.copy(warmth = v) } }
                                    )
                                    StudioLabeledSlider(
                                        label = "Gema Ruang ${(track.reverbSend * 100).roundToInt()}% (Kedalaman 3D)",
                                        value = track.reverbSend,
                                        range = 0f..0.6f,
                                        onValueChange = { v -> onUpdateTrack(track.id) { it.copy(reverbSend = v) } }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HarmonyMiniContourCanvas(
    leadSegments: List<PitchNoteSegment>,
    track: VocalHarmonyTrack,
    accentColor: Color
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xFF040720))
    ) {
        if (leadSegments.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val totalMs = leadSegments.lastOrNull()?.endMs?.coerceAtLeast(1L) ?: 1L

        val allMidis = ArrayList<Float>(leadSegments.size * 2)
        leadSegments.forEach { s ->
            if (s.isVoiced && !s.isMuted) {
                allMidis.add(s.targetMidi)
                val hs = track.noteShifts[s.id] ?: (s.shiftSemitones + track.voiceType.chromaticFallback)
                allMidis.add(s.detectedMidi + hs)
            }
        }
        val minM = (allMidis.minOrNull() ?: 48f) - 2f
        val maxM = (allMidis.maxOrNull() ?: 72f) + 2f
        val span = (maxM - minM).coerceAtLeast(10f)

        leadSegments.forEach { s ->
            if (!s.isVoiced) return@forEach
            val x1 = (s.startMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
            val x2 = ((s.endMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w).coerceAtLeast(x1 + 2f)
            val mutedLead = s.isMuted
            val ly = h - ((s.targetMidi - minM) / span) * h
            drawLine(
                color = if (mutedLead) HmMuted.copy(alpha = 0.2f) else HmLead.copy(alpha = 0.34f),
                start = Offset(x1, ly),
                end = Offset(x2, ly),
                strokeWidth = 2.5f
            )
            if (!mutedLead) {
                val hs = track.noteShifts[s.id] ?: (s.shiftSemitones + track.voiceType.chromaticFallback)
                val hy = h - (((s.detectedMidi + hs) - minM) / span) * h
                val erased = s.id in track.mutedNoteIds
                if (erased) {
                    drawLine(
                        color = HmMuted.copy(alpha = 0.22f),
                        start = Offset(x1, hy),
                        end = Offset(x2, hy),
                        strokeWidth = 1.5f
                    )
                } else {
                    drawLine(
                        color = if (track.isMuted) HmMuted.copy(alpha = 0.5f) else accentColor,
                        start = Offset(x1, hy),
                        end = Offset(x2, hy),
                        strokeWidth = 3.5f
                    )
                }
            }
        }
    }
}

@Composable
private fun HarmonyStereoStageMap(
    tracks: List<VocalHarmonyTrack>,
    soloHarmonyId: String?,
    leadSegments: List<PitchNoteSegment>
) {
    val labelPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.argb(215, 226, 232, 240)
            textSize = 22f
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.MONOSPACE
            isFakeBoldText = true
        }
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF050824))
            .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .testTag("harmony_stereo_stage_map")
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.54f

        // Subtle L / C / R vertical guides & horizon arc
        drawLine(Color.White.copy(alpha = 0.10f), Offset(cx, 6f), Offset(cx, h - 6f), strokeWidth = 1f)
        drawLine(Color.White.copy(alpha = 0.08f), Offset(14f, cy), Offset(w - 14f, cy), strokeWidth = 1f)

        labelPaint.textSize = 8.dp.toPx()
        labelPaint.color = Color.White.copy(alpha = 0.42f).toArgb()
        drawContext.canvas.nativeCanvas.drawText("L", 12.dp.toPx(), h - 6.dp.toPx(), labelPaint)
        drawContext.canvas.nativeCanvas.drawText("R", w - 12.dp.toPx(), h - 6.dp.toPx(), labelPaint)

        // Lead anchor pinned in center
        drawCircle(color = HmLead.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = Offset(cx, cy))
        drawCircle(color = HmLead, radius = 5.5.dp.toPx(), center = Offset(cx, cy))
        labelPaint.color = Color(0xFF04101C).toArgb()
        labelPaint.textSize = 7.dp.toPx()
        drawContext.canvas.nativeCanvas.drawText("V", cx, cy + 2.5.dp.toPx(), labelPaint)

        val voiced = leadSegments.filter { it.isVoiced && !it.isMuted }
        tracks.forEach { t ->
            val col = harmonyTrackColor(t.voiceType.isHigh)
            val isMuted = t.isMuted || (soloHarmonyId != null && soloHarmonyId != t.id)
            val avgShift = if (voiced.isNotEmpty()) {
                voiced.map { s -> (t.noteShifts[s.id] ?: (s.shiftSemitones + t.voiceType.chromaticFallback)) - s.shiftSemitones }.average()
            } else t.voiceType.chromaticFallback.toDouble()
            val x = (cx + t.pan.coerceIn(-1f, 1f) * (w * 0.40f)).coerceIn(18.dp.toPx(), w - 18.dp.toPx())
            val y = (cy - (avgShift.toFloat() / 12f) * (h * 0.34f)).coerceIn(11.dp.toPx(), h - 11.dp.toPx())
            val rad = (4.5f + t.volume.coerceIn(0.15f, 1.0f) * 3.8f).dp.toPx()

            drawLine(
                color = col.copy(alpha = if (isMuted) 0.12f else 0.32f),
                start = Offset(cx, cy),
                end = Offset(x, y),
                strokeWidth = 1.1f
            )
            drawCircle(
                color = col.copy(alpha = if (isMuted) 0.20f else 0.90f),
                radius = rad,
                center = Offset(x, y)
            )
            if (soloHarmonyId == t.id) {
                drawCircle(
                    color = HmGold,
                    radius = rad + 2.5.dp.toPx(),
                    center = Offset(x, y),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }
            labelPaint.color = Color.White.copy(alpha = if (isMuted) 0.38f else 0.96f).toArgb()
            labelPaint.textSize = 6.8.dp.toPx()
            val shortTag = t.voiceType.shortLabel.take(4)
            drawContext.canvas.nativeCanvas.drawText(shortTag, x, (y - rad - 2.dp.toPx()).coerceAtLeast(8.dp.toPx()), labelPaint)
        }
    }
}

