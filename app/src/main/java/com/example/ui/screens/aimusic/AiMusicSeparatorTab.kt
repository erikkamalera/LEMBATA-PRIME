package com.example.ui.screens.aimusic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.CustomBackingPreset
import com.example.media.DualStemChannelMix
import com.example.media.SeparationMode
import com.example.media.SeparationResult
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import com.example.ui.components.premiumPressFx
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10

private data class DualQuickPreset(
    val id: String,
    val label: String,
    val vocalGain: Float,
    val musicGain: Float
)

private val DUAL_QUICK_PRESETS = listOf(
    DualQuickPreset("karaoke", "Karaoke", 0f, 1f),
    DualQuickPreset("acapella", "Vokal Saja", 1f, 0f),
    DualQuickPreset("vocal_boost", "Fokus Vokal", 1.15f, 0.45f),
    DualQuickPreset("full_mix", "Vokal + Musik", 1f, 1f)
)

@Composable
fun AiMusicSeparatorTab(
    hasActiveTrack: Boolean,
    activeTrackTitle: String,
    isSeparating: Boolean,
    progress: Float,
    progressMessage: String,
    errorMessage: String?,
    separationResult: SeparationResult?,
    separationMode: SeparationMode,
    vocalMix: DualStemChannelMix,
    musicMix: DualStemChannelMix,
    masterGain: Float,
    stereoWidth: Float,
    auditionMode: String,
    isPlaying: Boolean,
    playheadFraction: Float,
    isolationStrength: Float,
    percussionSuppress: Float,
    vocalCleaner: Float,
    vocalDeReverb: Float,
    vocalEnhance: Float,
    customPresets: List<CustomBackingPreset>,
    onModeChange: (SeparationMode) -> Unit,
    onIsolationChange: (Float) -> Unit,
    onPercussionSuppressChange: (Float) -> Unit,
    onCleanerChange: (Float) -> Unit,
    onDeReverbChange: (Float) -> Unit,
    onEnhanceChange: (Float) -> Unit,
    onStartSeparate: () -> Unit,
    onCancelSeparate: () -> Unit = {},
    onUpdateMix: (DualStemChannelMix, DualStemChannelMix, Float, Float, String) -> Unit,
    onApplyCustomPreset: (CustomBackingPreset) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onTogglePlay: () -> Unit,
    onExportStem: (stemId: String, label: String) -> Unit,
    onExportAllStems: () -> Unit,
    onExportCustomMix: () -> Unit,
    metronomeBpm: Float = 120f,
    beatsPerBar: Int = 4,
    metronomeRunning: Boolean = false,
    countInEnabled: Boolean = false,
    metronomeVolume: Float = 0.8f,
    currentBeatIndex: Int = 0,
    onToggleMetronome: () -> Unit = {},
    onToggleCountIn: () -> Unit = {},
    onHalveBpm: () -> Unit = {},
    onDoubleBpm: () -> Unit = {},
    onMetronomeVolumeChange: (Float) -> Unit = {},
    onExportClickTrack: () -> Unit = {},
    onResetMixer: () -> Unit = {},
    hasExportedAudio: Boolean = false,
    exportedAudioLabel: String? = null,
    onShareLastExport: () -> Unit = {},
    isSendingToPitch: Boolean = false,
    onSendVocalToPitchCorrection: () -> Unit = {}
) {
    var presetName by remember { mutableStateOf("") }
    var showIsolationSettings by remember(separationResult == null) { mutableStateOf(separationResult == null) }
    var showMasterCard by remember { mutableStateOf(false) }
    var showPresetsCard by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Focused 2-Stem Mixer Console (Vokal & Musik)
        if (separationResult != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "MIX" to "Campur",
                        "ORIG" to "Asli",
                        "vocals" to "Vokal",
                        "music" to "Musik"
                    ).forEach { (id, lbl) ->
                        StudioPillButton(
                            text = lbl,
                            selected = auditionMode == id,
                            accent = when (id) {
                                "vocals" -> MoisesPalette.Vocals
                                "music" -> MoisesPalette.Master
                                else -> MoisesPalette.Master
                            },
                            testTag = "ai_stem_mode_$id",
                            onClick = { onUpdateMix(vocalMix, musicMix, masterGain, stereoWidth, id) }
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                val stemPlayInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onTogglePlay,
                    interactionSource = stemPlayInteraction,
                    color = Color.Transparent,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .premiumPressFx(stemPlayInteraction, CircleShape, accentGlow = MoisesPalette.Master, isDark = true)
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFF56FFD4), MoisesPalette.Master, Color(0xFF00A880))),
                            CircleShape
                        )
                        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.65f), MoisesPalette.Master)), CircleShape)
                        .testTag("ai_stem_play_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Berhenti" else "Putar Vokal & Musik",
                            tint = Color(0xFF041510),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // 1-Tap Quick Mix Presets strictly for Vokal & Musik
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DUAL_QUICK_PRESETS.forEach { preset ->
                    val isMatched = abs(vocalMix.gain - preset.vocalGain) < 0.05f &&
                        abs(musicMix.gain - preset.musicGain) < 0.05f &&
                        vocalMix.muted == (preset.vocalGain <= 0.001f) &&
                        musicMix.muted == (preset.musicGain <= 0.001f) &&
                        !vocalMix.solo && !musicMix.solo &&
                        auditionMode == "MIX"
                    StudioPillButton(
                        text = preset.label,
                        selected = isMatched,
                        accent = MoisesPalette.Gold,
                        testTag = "ai_quick_preset_${preset.id}",
                        onClick = {
                            onUpdateMix(
                                vocalMix.copy(gain = preset.vocalGain, muted = preset.vocalGain <= 0.001f, solo = false),
                                musicMix.copy(gain = preset.musicGain, muted = preset.musicGain <= 0.001f, solo = false),
                                masterGain,
                                stereoWidth,
                                "MIX"
                            )
                        }
                    )
                }
                val isMixerModified = vocalMix.muted || musicMix.muted || vocalMix.solo || musicMix.solo ||
                    abs(vocalMix.gain - 1f) > 0.03f || abs(musicMix.gain - 1f) > 0.03f ||
                    abs(vocalMix.pan) > 0.05f || abs(musicMix.pan) > 0.05f ||
                    auditionMode != "MIX"
                if (isMixerModified) {
                    StudioPillButton(
                        text = "Reset Mix",
                        selected = false,
                        accent = MoisesPalette.Drums,
                        testTag = "ai_stem_quick_reset_btn",
                        onClick = onResetMixer
                    )
                }
            }

            // Status & DSP Balance Readout Strip
            val stemsList = listOf(vocalMix, musicMix)
            val soloCount = stemsList.count { it.solo }
            val mutedCount = stemsList.count { it.muted }
            val activeStemCount = if (soloCount > 0) soloCount else stemsList.count { !it.muted }
            val masterShaped = abs(masterGain - 1f) > 0.03f || abs(stereoWidth - 1f) > 0.03f
            val timeSec = String.format(Locale.US, "%.1f", separationResult.processingTimeMs / 1000.0)
            val sourceBadge = if (separationResult.isStereoSource) "Stereo" else "Mono"
            val vocPct = (separationResult.vocalEnergyRatio * 100).toInt().coerceIn(0, 100)
            val musPct = (100 - vocPct).coerceIn(0, 100)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MoisesPalette.Surface)
                    .border(0.75.dp, MoisesPalette.Hairline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (soloCount > 0) MoisesPalette.Drums else if (mutedCount > 0) AiStudioColors.Amber else MoisesPalette.Master)
                    )
                    Text(
                        text = when {
                            soloCount > 0 -> "Mode Solo Aktif"
                            mutedCount > 0 -> "$activeStemCount/2 Aktif • $mutedCount Bisu"
                            else -> "2/2 Siap • $sourceBadge • ${timeSec}d"
                        },
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (soloCount > 0 || mutedCount > 0) {
                    Surface(
                        onClick = {
                            onUpdateMix(
                                vocalMix.copy(muted = false, solo = false),
                                musicMix.copy(muted = false, solo = false),
                                masterGain,
                                stereoWidth,
                                "MIX"
                            )
                        },
                        color = MoisesPalette.Drums.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(0.7.dp, MoisesPalette.Drums.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                            .testTag("ai_clear_mute_solo_btn")
                    ) {
                        Text(
                            text = "Buka Semua",
                            color = MoisesPalette.Drums,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else {
                    Text(
                        text = "V $vocPct% • M $musPct%",
                        color = MoisesPalette.Muted,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            // Stacked 2-Track Console: VOKAL & MUSIK ONLY
            MoisesDualStemRow(
                name = "Vokal",
                subtitleTag = "Suara Utama",
                stemId = "vokal",
                icon = Icons.Default.Mic,
                accent = MoisesPalette.Vocals,
                mix = vocalMix,
                wave = separationResult.vocalWaveform,
                playheadFraction = playheadFraction,
                onChange = { onUpdateMix(it, musicMix, masterGain, stereoWidth, auditionMode) },
                onExport = { onExportStem("vocals", "Vokal") }
            )
            MoisesDualStemRow(
                name = "Musik",
                subtitleTag = "Instrumental Stereo",
                stemId = "musik",
                icon = Icons.Default.MusicNote,
                accent = MoisesPalette.Master,
                mix = musicMix,
                wave = separationResult.instrumentalWaveform,
                playheadFraction = playheadFraction,
                onChange = { onUpdateMix(vocalMix, it, masterGain, stereoWidth, auditionMode) },
                onExport = { onExportStem("music", "Musik") }
            )

            // Direct Studio Bridge: Send isolated vocal stem straight to Pitch Correction & Auto Harmony
            PremiumButton(
                text = if (isSendingToPitch) "Menyiapkan Vokal..." else "Kirim Vokal ke Koreksi Nada & Harmoni",
                onClick = onSendVocalToPitchCorrection,
                enabled = !isSendingToPitch,
                isLoading = isSendingToPitch,
                tier = PremiumButtonTier.PRIMARY,
                leadingIcon = Icons.Default.Mic,
                accentColor = MoisesPalette.Vocals,
                contentColor = Color.White,
                fontSize = 12.sp,
                cornerRadius = 12.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "ai_send_vocal_to_pitch_btn"
            )

            // Quick Export / Reset / Master Controls
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = "Simpan Campuran",
                    onClick = onExportCustomMix,
                    tier = PremiumButtonTier.SUCCESS,
                    leadingIcon = Icons.Default.Download,
                    accentColor = MoisesPalette.Master,
                    contentColor = Color(0xFF041510),
                    fontSize = 11.5.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ai_export_custom_mix_btn"
                )
                PremiumButton(
                    text = "Simpan 2 Jalur",
                    onClick = onExportAllStems,
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ai_export_all_stems_btn"
                )
                val resetInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onResetMixer,
                    interactionSource = resetInteraction,
                    color = MoisesPalette.RowBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .premiumPressFx(resetInteraction, RoundedCornerShape(12.dp), accentGlow = null, isDark = true)
                        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), MoisesPalette.Hairline)), RoundedCornerShape(12.dp))
                        .testTag("ai_reset_mixer_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "Reset Vokal & Musik ke 100%", tint = Color.White)
                    }
                }
                val masterInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { showMasterCard = !showMasterCard },
                    interactionSource = masterInteraction,
                    color = if (showMasterCard || masterShaped) MoisesPalette.Master.copy(alpha = 0.14f) else MoisesPalette.RowBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .premiumPressFx(masterInteraction, RoundedCornerShape(12.dp), accentGlow = if (showMasterCard || masterShaped) MoisesPalette.Master else null, isDark = true)
                        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), if (showMasterCard || masterShaped) MoisesPalette.Master else MoisesPalette.Hairline)), RoundedCornerShape(12.dp))
                        .testTag("ai_master_stereo_toggle_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (showMasterCard) Icons.Default.ExpandLess else Icons.Default.Tune,
                            contentDescription = "Utama & Stereo",
                            tint = if (showMasterCard || masterShaped) MoisesPalette.Master else Color.White
                        )
                        if (masterShaped && !showMasterCard) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MoisesPalette.Master)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = hasExportedAudio) {
                Surface(
                    color = MoisesPalette.Master.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MoisesPalette.Master.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hasil ekspor siap dibagikan",
                                color = MoisesPalette.Master,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = exportedAudioLabel?.ifBlank { "Audio WAV" } ?: "Audio WAV",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        PremiumButton(
                            text = "Bagikan",
                            onClick = onShareLastExport,
                            tier = PremiumButtonTier.SUCCESS,
                            leadingIcon = Icons.Default.Share,
                            accentColor = MoisesPalette.Master,
                            contentColor = Color(0xFF041510),
                            fontSize = 12.sp,
                            cornerRadius = 10.dp,
                            testTag = "ai_share_exported_btn"
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showMasterCard) {
                StudioCard(accent = MoisesPalette.Master) {
                    StudioLabeledSlider(
                        "Volume Utama", "${(masterGain * 100).toInt()}%", masterGain, 0f..1.5f, MoisesPalette.Master,
                        { onUpdateMix(vocalMix, musicMix, it, stereoWidth, auditionMode) }
                    )
                    StudioLabeledSlider(
                        "Lebar Stereo", "${(stereoWidth * 100).toInt()}%", stereoWidth, 0f..1.5f, MoisesPalette.Gold,
                        { onUpdateMix(vocalMix, musicMix, masterGain, it, auditionMode) }
                    )
                }
            }

            // Smart Metronome Row
            SmartMetronomeMixerRow(
                bpm = metronomeBpm,
                beatsPerBar = beatsPerBar,
                isRunning = metronomeRunning,
                countInEnabled = countInEnabled,
                volume = metronomeVolume,
                currentBeatIndex = currentBeatIndex,
                onToggle = onToggleMetronome,
                onToggleCountIn = onToggleCountIn,
                onHalveBpm = onHalveBpm,
                onDoubleBpm = onDoubleBpm,
                onVolumeChange = onMetronomeVolumeChange,
                onExportClick = onExportClickTrack
            )

            // Collapsible Custom Preset Saver (Vokal & Musik balance)
            Surface(
                color = MoisesPalette.Surface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.8.dp, MoisesPalette.Hairline, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { showPresetsCard = !showPresetsCard },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Preset Keseimbangan Vokal & Musik",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (customPresets.isEmpty()) "Simpan setelan favorit Anda" else "${customPresets.size} preset tersimpan",
                                color = MoisesPalette.Muted,
                                fontSize = 10.5.sp
                            )
                        }
                        Icon(
                            if (showPresetsCard) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showPresetsCard) "Tutup preset" else "Buka preset",
                            tint = MoisesPalette.Muted
                        )
                    }
                    AnimatedVisibility(visible = showPresetsCard) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (customPresets.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    customPresets.forEach { cp ->
                                        StudioPillButton(
                                            text = cp.name,
                                            selected = false,
                                            accent = MoisesPalette.Gold,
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
                                PremiumButton(
                                    text = "Simpan",
                                    onClick = {
                                        if (presetName.isNotBlank()) {
                                            onSaveCustomPreset(presetName.trim())
                                            presetName = ""
                                        }
                                    },
                                    tier = PremiumButtonTier.PRIMARY,
                                    leadingIcon = Icons.Default.Save,
                                    accentColor = MoisesPalette.Gold,
                                    contentColor = Color(0xFF1A1202),
                                    fontSize = 11.5.sp,
                                    cornerRadius = 12.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Focused 2-Stem Separation Launcher & Mode Selector
        Surface(
            color = MoisesPalette.Surface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    if (separationResult == null) MoisesPalette.Vocals.copy(alpha = 0.55f) else MoisesPalette.Hairline,
                    RoundedCornerShape(16.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { showIsolationSettings = !showIsolationSettings },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (separationResult == null) "Pisahkan Vokal & Musik" else "Atur Ulang Pemisahan (${separationMode.label})",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (hasActiveTrack) activeTrackTitle else "Pilih atau impor lagu dari bar atas",
                            color = MoisesPalette.Muted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        if (showIsolationSettings) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (showIsolationSettings) "Tutup pengaturan" else "Buka pengaturan",
                        tint = MoisesPalette.Muted
                    )
                }

                // Clear 3-mode selector for 2-part Vocal / Music separation
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SeparationMode.entries.forEach { mode ->
                        val accent = when (mode) {
                            SeparationMode.STUDIO_BALANCED -> MoisesPalette.Master
                            SeparationMode.VOCAL_FOCUS -> MoisesPalette.Vocals
                            SeparationMode.KARAOKE_PRO -> MoisesPalette.Gold
                        }
                        StudioPillButton(
                            text = mode.label,
                            selected = separationMode == mode,
                            accent = accent,
                            testTag = "ai_sep_mode_${mode.name.lowercase()}",
                            onClick = { onModeChange(mode) }
                        )
                    }
                }
                Text(
                    text = separationMode.desc,
                    color = MoisesPalette.Muted,
                    fontSize = 10.5.sp
                )

                AnimatedVisibility(visible = showIsolationSettings || separationResult == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioLabeledSlider(
                            "Kekuatan Isolasi Vokal", "${(isolationStrength * 100).toInt()}%",
                            isolationStrength, 0.4f..1f, MoisesPalette.Vocals, onIsolationChange
                        )
                        StudioLabeledSlider(
                            "Redam Bocor Drum / Perkusi", "${(percussionSuppress * 100).toInt()}%",
                            percussionSuppress, 0f..1f, MoisesPalette.Drums, onPercussionSuppressChange
                        )
                        StudioLabeledSlider(
                            "Pembersih Sela Vokal (Gate)", "${(vocalCleaner * 100).toInt()}%",
                            vocalCleaner, 0f..1f, MoisesPalette.Bass, onCleanerChange
                        )
                        StudioLabeledSlider(
                            "Kurangi Gema Vokal", "${(vocalDeReverb * 100).toInt()}%",
                            vocalDeReverb, 0f..1f, MoisesPalette.Master, onDeReverbChange
                        )
                        StudioLabeledSlider(
                            "Kejernihan Vokal (Air)", "${(vocalEnhance * 100).toInt()}%",
                            vocalEnhance, 0f..1f, MoisesPalette.Other, onEnhanceChange
                        )
                        StudioInfoBanner(
                            text = "Mode Vokal Murni membuang musik stereo, instrumen panning, bass, simbal & pukulan drum secara ketat via DSP perangkat. Jika instrumen mono berada tepat di tengah & frekuensi sama persis dengan vokal, sedikit jejak tipis masih mungkin tersisa.",
                            accent = MoisesPalette.Master
                        )
                    }
                }

                if (isSeparating) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = progressMessage.ifBlank { "Memisahkan Vokal & Musik..." },
                            color = MoisesPalette.Master,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                        color = MoisesPalette.Master,
                        trackColor = Color.White.copy(alpha = 0.1f)
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    StudioInfoBanner(text = "Pemrosesan gagal: $errorMessage", accent = AiStudioColors.Red)
                }

                if (isSeparating) {
                    PremiumButton(
                        text = "Batal Pemisahan",
                        onClick = onCancelSeparate,
                        tier = PremiumButtonTier.DANGER,
                        leadingIcon = Icons.Default.Close,
                        accentColor = AiStudioColors.Red,
                        contentColor = Color.White,
                        fontSize = 12.5.sp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "ai_studio_separate_cancel_btn"
                    )
                } else {
                    PremiumButton(
                        text = if (separationResult == null) "Pisahkan Vokal & Musik" else "Proses Ulang Vokal & Musik",
                        onClick = onStartSeparate,
                        enabled = hasActiveTrack,
                        tier = if (separationResult == null) PremiumButtonTier.PRIMARY else PremiumButtonTier.ACTION,
                        leadingIcon = Icons.Default.GraphicEq,
                        accentColor = if (separationResult == null) MoisesPalette.Vocals else MoisesPalette.RowBg,
                        contentColor = if (separationResult == null) Color(0xFF140624) else Color.White,
                        fontSize = 13.sp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "ai_studio_separate_btn"
                    )
                }
            }
        }
    }
}

@Composable
private fun MoisesDualStemRow(
    name: String,
    subtitleTag: String,
    stemId: String,
    icon: ImageVector,
    accent: Color,
    mix: DualStemChannelMix,
    wave: FloatArray,
    playheadFraction: Float,
    onChange: (DualStemChannelMix) -> Unit,
    onExport: () -> Unit
) {
    var showPan by remember { mutableStateOf(false) }

    Surface(
        color = MoisesPalette.RowBg,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (mix.solo) accent.copy(alpha = 0.88f) else if (mix.muted) MoisesPalette.Hairline else accent.copy(alpha = 0.30f),
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(if (showPan) 136.dp else 94.dp)
                    .background(if (mix.muted) Color.White.copy(alpha = 0.14f) else accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(accent.copy(alpha = if (mix.muted) 0.08f else 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            icon,
                            contentDescription = name,
                            tint = if (mix.muted) MoisesPalette.Muted else accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showPan = !showPan }
                            .padding(vertical = 2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = name,
                                color = if (mix.muted) MoisesPalette.Muted else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                            Text(
                                text = "• $subtitleTag",
                                color = MoisesPalette.Muted,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                if (showPan) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showPan) "Tutup geser kiri/kanan $name" else "Atur kiri/kanan $name",
                                tint = MoisesPalette.Muted.copy(alpha = 0.85f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        val dbText = if (mix.gain <= 0.01f) "-∞ dB" else {
                            val db = 20.0 * log10(mix.gain.toDouble())
                            String.format(Locale.US, "%+.1f dB", db)
                        }
                        val isGainChanged = abs(mix.gain - 1f) > 0.03f || abs(mix.pan) > 0.05f
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "${(mix.gain * 100).toInt()}% • $dbText" + when {
                                    mix.pan < -0.1f -> " • Kiri ${(-mix.pan * 100).toInt()}"
                                    mix.pan > 0.1f -> " • Kanan ${(mix.pan * 100).toInt()}"
                                    else -> ""
                                },
                                color = accent.copy(alpha = if (mix.muted) 0.45f else 0.92f),
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isGainChanged) {
                                Text(
                                    text = "0dB",
                                    color = accent,
                                    fontSize = 8.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(accent.copy(alpha = 0.16f))
                                        .clickable { onChange(mix.copy(gain = 1f, pan = 0f, muted = false)) }
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                        .testTag("ai_stem_reset_$stemId")
                                )
                            }
                        }
                    }

                    val stemKey = stemId.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                    val muteInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(32.dp)
                            .clip(CircleShape)
                            .premiumPressFx(muteInteraction, CircleShape, accentGlow = if (mix.muted) AiStudioColors.Red else null, isDark = true)
                            .background(if (mix.muted) AiStudioColors.Red else Color.White.copy(alpha = 0.08f))
                            .border(0.75.dp, if (mix.muted) Color.White.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.14f), CircleShape)
                            .clickable(interactionSource = muteInteraction, indication = null) { onChange(mix.copy(muted = !mix.muted)) }
                            .testTag("ai_stem_mute_$stemKey"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "M",
                            color = if (mix.muted) Color.White else MoisesPalette.Muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    val soloInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(32.dp)
                            .clip(CircleShape)
                            .premiumPressFx(soloInteraction, CircleShape, accentGlow = if (mix.solo) MoisesPalette.Drums else null, isDark = true)
                            .background(if (mix.solo) MoisesPalette.Drums else Color.White.copy(alpha = 0.08f))
                            .border(0.75.dp, if (mix.solo) Color.White.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.14f), CircleShape)
                            .clickable(interactionSource = soloInteraction, indication = null) { onChange(mix.copy(solo = !mix.solo)) }
                            .testTag("ai_stem_solo_$stemKey"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "S",
                            color = if (mix.solo) Color(0xFF1A1202) else MoisesPalette.Muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    IconButton(
                        onClick = onExport,
                        modifier = Modifier.testTag("ai_stem_export_$stemKey")
                    ) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = "Simpan jalur $name",
                            tint = accent.copy(alpha = 0.92f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    StudioWaveformCanvas(
                        waveform = wave,
                        playheadFraction = playheadFraction,
                        accent = if (mix.muted) Color.White.copy(alpha = 0.16f) else accent.copy(alpha = 0.48f),
                        modifier = Modifier.fillMaxWidth().height(30.dp)
                    )
                    Slider(
                        value = mix.gain.coerceIn(0f, 1.4f),
                        onValueChange = { onChange(mix.copy(gain = it)) },
                        valueRange = 0f..1.4f,
                        colors = SliderDefaults.colors(
                            thumbColor = if (mix.muted) MoisesPalette.Muted else accent,
                            activeTrackColor = if (mix.muted) MoisesPalette.Muted else accent.copy(alpha = 0.85f),
                            inactiveTrackColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                AnimatedVisibility(visible = showPan) {
                    val panLabel = when {
                        mix.pan < -0.1f -> "Kiri ${(-mix.pan * 100).toInt()}"
                        mix.pan > 0.1f -> "Kanan ${(mix.pan * 100).toInt()}"
                        else -> "Tengah"
                    }
                    StudioLabeledSlider(
                        "Geser Stereo (Kiri / Kanan)", panLabel, mix.pan, -1f..1f, Color.White.copy(alpha = 0.85f),
                        { onChange(mix.copy(pan = it)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartMetronomeMixerRow(
    bpm: Float,
    beatsPerBar: Int,
    isRunning: Boolean,
    countInEnabled: Boolean,
    volume: Float,
    currentBeatIndex: Int,
    onToggle: () -> Unit,
    onToggleCountIn: () -> Unit,
    onHalveBpm: () -> Unit = {},
    onDoubleBpm: () -> Unit = {},
    onVolumeChange: (Float) -> Unit,
    onExportClick: () -> Unit
) {
    val accent = MoisesPalette.Gold
    Surface(
        color = MoisesPalette.RowBg,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isRunning) accent.copy(alpha = 0.8f) else MoisesPalette.Hairline,
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(82.dp)
                    .background(if (isRunning) accent else Color.White.copy(alpha = 0.14f))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = if (isRunning) 0.25f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Speed,
                            contentDescription = "Metronom Pintar",
                            tint = if (isRunning) accent else MoisesPalette.Muted,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Metronom Pintar",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "${bpm.toInt()} BPM • ${beatsPerBar}/4 • ${(volume * 100).toInt()}%",
                            color = if (isRunning) accent else MoisesPalette.Muted,
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    if (isRunning) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(beatsPerBar.coerceIn(2, 6)) { idx ->
                                val lit = idx == (currentBeatIndex % beatsPerBar.coerceAtLeast(1))
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (lit) accent else Color.White.copy(alpha = 0.16f))
                                )
                            }
                        }
                    }
                    val countInInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onToggleCountIn,
                        interactionSource = countInInteraction,
                        color = if (countInEnabled) MoisesPalette.Master.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .premiumPressFx(countInInteraction, RoundedCornerShape(10.dp), accentGlow = if (countInEnabled) MoisesPalette.Master else null, isDark = true)
                            .border(
                                1.dp,
                                if (countInEnabled) MoisesPalette.Master else Color.White.copy(alpha = 0.14f),
                                RoundedCornerShape(10.dp)
                            )
                            .testTag("ai_mixer_countin_toggle")
                    ) {
                        Text(
                            text = "1-${beatsPerBar.coerceIn(2, 8)}",
                            color = if (countInEnabled) MoisesPalette.Master else MoisesPalette.Muted,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
                        )
                    }
                    val metroToggleInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onToggle,
                        interactionSource = metroToggleInteraction,
                        color = if (isRunning) accent else Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .premiumPressFx(metroToggleInteraction, RoundedCornerShape(10.dp), accentGlow = if (isRunning) accent else null, isDark = true)
                            .border(
                                1.dp,
                                if (isRunning) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f),
                                RoundedCornerShape(10.dp)
                            )
                            .testTag("ai_mixer_metronome_toggle")
                    ) {
                        Text(
                            text = if (isRunning) "AKTIF" else "MATI",
                            color = if (isRunning) Color(0xFF1A1202) else MoisesPalette.Muted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(onClick = onExportClick) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = "Unduh ketukan",
                            tint = accent.copy(alpha = 0.9f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val halfInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onHalveBpm,
                        interactionSource = halfInteraction,
                        color = Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .premiumPressFx(halfInteraction, RoundedCornerShape(8.dp), accentGlow = null, isDark = true)
                            .border(0.8.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                            .testTag("ai_mixer_bpm_half_btn")
                    ) {
                        Text(
                            text = "½×",
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    val doubleInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onDoubleBpm,
                        interactionSource = doubleInteraction,
                        color = Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .premiumPressFx(doubleInteraction, RoundedCornerShape(8.dp), accentGlow = null, isDark = true)
                            .border(0.8.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                            .testTag("ai_mixer_bpm_double_btn")
                    ) {
                        Text(
                            text = "2×",
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    Slider(
                        value = volume.coerceIn(0f, 1f),
                        onValueChange = onVolumeChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = if (isRunning) accent else MoisesPalette.Muted,
                            activeTrackColor = if (isRunning) accent else MoisesPalette.Muted,
                            inactiveTrackColor = Color.White.copy(alpha = 0.1f)
                        ),
                        modifier = Modifier.weight(1f).height(28.dp)
                    )
                }
            }
        }
    }
}
