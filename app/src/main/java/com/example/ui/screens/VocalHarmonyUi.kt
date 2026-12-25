package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.media.HarmonyStackPreset
import com.example.media.HarmonyVoiceType
import com.example.media.MusicKeyDetectionResult
import com.example.media.PitchNoteSegment
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.example.media.PitchScalePreset
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import com.example.ui.components.premiumPressFx
import com.example.media.VocalHarmonyTrack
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
                            Text("Gandakan Vocal (Harmony)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black)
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
                Text("PILIH ARAH SUARA HARMONY", color = HmMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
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
                        "MODE HARMONISASI PINTAR",
                        color = HmMuted,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = useChordSmart,
                            onClick = { useChordSmart = true },
                            label = { Text("Chord Pintar (Musik)", fontSize = 10.sp, fontWeight = FontWeight.Black) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HmLead,
                                selectedLabelColor = Color.Black,
                                labelColor = Color.White
                            ),
                            modifier = Modifier.weight(1f).testTag("harmony_mode_chord_chip")
                        )
                        FilterChip(
                            selected = !useChordSmart,
                            onClick = { useChordSmart = false },
                            label = { Text("Diatonis Tangga Nada", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HmGold,
                                selectedLabelColor = Color.Black,
                                labelColor = Color.White
                            ),
                            modifier = Modifier.weight(1f).testTag("harmony_mode_diatonic_chip")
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
                                    Text(preset.shortLabel, color = Color.White.copy(alpha = 0.85f), fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }

                if (existingCount >= 4) {
                    Text(
                        "Maksimal 4 track harmony agar suara tetap bersih & ringan di proses.",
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
                        text = "Buat Track Harmony",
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
        FilterChip(
            selected = isLead,
            onClick = onSelectLead,
            label = { Text("Vokal Utama", fontSize = 10.5.sp, fontWeight = FontWeight.Black) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = HmLead,
                selectedLabelColor = Color.Black,
                labelColor = Color.White
            )
        )
        harmonyTracks.forEach { h ->
            val col = harmonyTrackColor(h.voiceType.isHigh)
            val sel = editingHarmonyId == h.id
            FilterChip(
                selected = sel,
                onClick = { onSelectHarmony(h.id) },
                label = {
                    val muteTag = if (h.isMuted) " (M)" else ""
                    Text("${h.voiceType.shortLabel}$muteTag", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = col,
                    selectedLabelColor = Color.Black,
                    labelColor = if (h.isMuted) HmMuted else col
                )
            )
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
    onReharmonizeChord: (String) -> Unit = {},
    onApplyCharacterPreset: (String) -> Unit = {},
    onAutoSpreadPan: () -> Unit = {},
    onSelectLead: () -> Unit = {},
    onToggleMuteAll: () -> Unit = {},
    hasKaraoke: Boolean = false
) {
    var expandedTrackId by remember { mutableStateOf<String?>(null) }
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
                        "TRACK HARMONY VOCAL (${harmonyTracks.size}/4)",
                        color = HmGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp
                    )
                    val activeCount = harmonyTracks.count { !it.isMuted }
                    Text(
                        "$activeCount aktif • Ketuk track untuk edit nada manual",
                        color = HmMuted,
                        fontSize = 10.sp
                    )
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
                                contentDescription = if (allMuted) "Aktifkan semua harmony" else "Bisukan semua harmony",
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
                                Icon(Icons.Default.Add, contentDescription = "Tambah harmony", tint = HmGold, modifier = Modifier.size(14.dp))
                                Text("Tambah", color = HmGold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }

            // Direct Link back to Lead Vocal Pitch Correction whenever editing harmony
            if (editingHarmonyId != null) {
                PremiumButton(
                    text = "Kembali ke Pitch Correction (Vokal Utama)",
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
                        Text("Deteksi Ulang Kunci", color = HmLead, fontSize = 9.5.sp, fontWeight = FontWeight.Black, maxLines = 1)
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
                        Text("Selaraskan Semua", color = HmGold, fontSize = 9.5.sp, fontWeight = FontWeight.Black, maxLines = 1)
                    }
                }
            }

            // 1-Tap Harmony Character Presets & Symmetric Stereo Spread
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
                val spreadInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onAutoSpreadPan,
                    interactionSource = spreadInteraction,
                    color = HmLead.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .premiumPressFx(spreadInteraction, RoundedCornerShape(7.dp), accentGlow = HmLead, isDark = true)
                        .border(0.75.dp, HmLead.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                        .testTag("harmony_auto_spread_btn")
                ) {
                    Text(
                        text = "Sebar L/R",
                        color = HmLead,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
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
                                    val avgStr = String.format("%+.1f st", avgInt)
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
                                StudioLabeledSlider(
                                    label = "Volume ${(track.volume * 100).roundToInt()}%",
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
                                            .premiumPressFx(panInteraction, RoundedCornerShape(6.dp), accentGlow = if (pSel) col else null, isDark = true)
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
                                    .premiumPressFx(fxInteraction, RoundedCornerShape(8.dp), accentGlow = if (isFxOpen) HmGold else null, isDark = true)
                                    .border(0.75.dp, if (isFxOpen) HmGold else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                    .minimumInteractiveComponentSize()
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
                                    .premiumPressFx(editInteraction, RoundedCornerShape(8.dp), accentGlow = col, isDark = true)
                                    .border(0.75.dp, if (isEditing) Color.White.copy(alpha = 0.45f) else col.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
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
                                            if (track.isChordAware) "KARAKTER STUDIO • MODE CHORD PINTAR" else "KARAKTER STUDIO • MODE DIATONIS",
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
                                                    Icon(Icons.Default.Refresh, contentDescription = "Reset karakter", tint = col, modifier = Modifier.size(11.dp))
                                                    Text("Reset FX", color = col, fontSize = 8.5.sp, fontWeight = FontWeight.Black)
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
                                                    Text("Chord Pintar", color = HmLead, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                                                }
                                            }
                                        }
                                    }
                                    val panPct = (track.pan * 100f).roundToInt()
                                    val panLabel = when {
                                        panPct < -3 -> "Panning ${-panPct}% Kiri"
                                        panPct > 3 -> "Panning ${panPct}% Kanan"
                                        else -> "Panning Tengah (C)"
                                    }
                                    StudioLabeledSlider(
                                        label = panLabel,
                                        value = track.pan,
                                        range = -1f..1f,
                                        onValueChange = { v -> onPanChange(track.id, v) }
                                    )
                                    StudioLabeledSlider(
                                        label = "Formant ${String.format("%+.1f", track.formantShift)} st (Tebal ↔ Cerah)",
                                        value = track.formantShift,
                                        range = -4f..4f,
                                        onValueChange = { v -> onUpdateTrack(track.id) { it.copy(formantShift = v) } }
                                    )
                                    StudioLabeledSlider(
                                        label = "Humanize ${(track.humanize * 100).roundToInt()}% (Ketat ↔ Paduan Suara)",
                                        value = track.humanize,
                                        range = 0f..1f,
                                        onValueChange = { v -> onUpdateTrack(track.id) { it.copy(humanize = v) } }
                                    )
                                    StudioLabeledSlider(
                                        label = "Kehangatan EQ ${(track.warmth * 100).roundToInt()}% (Jaga Vokal Utama)",
                                        value = track.warmth,
                                        range = 0f..1f,
                                        onValueChange = { v -> onUpdateTrack(track.id) { it.copy(warmth = v) } }
                                    )
                                    StudioLabeledSlider(
                                        label = "Ruang Stereo ${(track.reverbSend * 100).roundToInt()}% (Kedalaman 3D)",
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
