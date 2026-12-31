package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.JoinInner
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.BeatGridDivision
import com.example.media.BeatGridResult
import com.example.media.DetectedChordSpan
import com.example.media.PitchCorrectionSettings
import com.example.media.PitchNoteSegment
import com.example.media.VocalBeatDrift
import com.example.media.VocalHarmonyTrack
import com.example.media.midiToHz
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.example.media.midiToNoteName
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import com.example.ui.components.premiumPressFx
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// Modern Executive Obsidian + Authentic Melodyne Studio 5 Palette
internal val MelCanvasBg = Color(0xFF040720)
internal val MelPanelBg = Color(0xFF091347)
internal val MelCardBg = Color(0xFF0F1C5E)
internal val MelElevated = Color(0xFF182A7E)
internal val MelAmber = Color(0xFFF59E42)
internal val MelAmberBright = Color(0xFFFFC575)
internal val MelAmberDeep = Color(0xFFC86416)
internal val MelTraceRed = Color(0xFFFF4D6D)
internal val MelTeal = Color(0xFF22E6FF)
internal val MelGold = Color(0xFF38E4FF)
internal val MelPurple = Color(0xFFD83AFF)
internal val MelMuted = Color(0xFF9DB0EA)

internal enum class MelodyneTool(val label: String, val icon: ImageVector) {
    PITCH("Nada", Icons.Default.Tune),
    DRIFT("Goyang", Icons.Default.Waves),
    FORMANT("Karakter", Icons.Default.LinearScale),
    AMP("Volume", Icons.Default.GraphicEq),
    TIMING("Ketukan", Icons.Default.OpenWith),
    SPLIT("Potong/Gabung", Icons.Default.CallSplit),
    ERASE("Bisu Harm.", Icons.Default.VolumeOff)
}

@Composable
internal fun MelodyneToolStrip(
    activeTool: MelodyneTool,
    onSelectTool: (MelodyneTool) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF060B32))
            .border(0.85.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .horizontalScroll(rememberScrollState())
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        MelodyneTool.entries.forEach { tool ->
            val selected = tool == activeTool
            val tint = if (selected) Color(0xFF140D02) else Color.White.copy(alpha = 0.80f)
            val toolInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = { onSelectTool(tool) },
                interactionSource = toolInteraction,
                color = if (selected) MelAmber else Color(0xFF0F1C5E),
                shape = RoundedCornerShape(9.dp),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .premiumPressFx(toolInteraction, RoundedCornerShape(9.dp), accentGlow = if (selected) MelAmber else null, isDark = true)
                    .border(
                        width = if (selected) 1.dp else 0.75.dp,
                        color = if (selected) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(9.dp)
                    )
                    .testTag("melodyne_tool_${tool.name.lowercase()}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 11.dp)
                ) {
                    Icon(tool.icon, contentDescription = tool.label, tint = tint, modifier = Modifier.size(15.dp))
                    Text(
                        tool.label,
                        color = tint,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun MelodyneNoteReadoutBar(
    seg: PitchNoteSegment?,
    editingHarmony: VocalHarmonyTrack?,
    activeMidi: Float?,
    settings: PitchCorrectionSettings,
    onToggleSnapGrid: () -> Unit,
    onOpenMacro: () -> Unit,
    activeChordLabel: String? = null
) {
    Surface(
        color = Color(0xFF060B32),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(0.75.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (seg != null && activeMidi != null) {
                val note = midiToNoteName(activeMidi)
                val hz = midiToHz(activeMidi)
                val ampDb = (20.0 * ln(seg.amplitudeGain.toDouble().coerceAtLeast(0.05)) / ln(10.0))
                val fmtSign = if (seg.formantShift > 0f) "+" else ""
                val isHarmErased = editingHarmony != null && seg.id in editingHarmony.mutedNoteIds
                val isMutedNow = seg.isMuted || isHarmErased
                val nearestTarget = settings.scale.nearestMidiNote(activeMidi)
                val devCents = ((activeMidi - nearestTarget) * 100f).roundToInt()
                val devColor = when {
                    abs(devCents) <= 15 -> Color(0xFF00F5D4)
                    abs(devCents) <= 30 -> Color(0xFFFFC857)
                    else -> Color(0xFFFF6B6B)
                }
                val devText = if (abs(devCents) <= 8) "Pas" else "${if (devCents > 0) "+" else ""}${devCents}¢"
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = when {
                                isHarmErased -> "$note (Bisu)"
                                seg.isMuted -> "$note (Bisu)"
                                else -> "$note  ${String.format(java.util.Locale.US, "%.1f", hz)} Hz"
                            },
                            color = if (isMutedNow) MelTraceRed else MelAmberBright,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                        if (!isMutedNow) {
                            Text(
                                text = devText,
                                color = devColor,
                                fontSize = 8.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(devColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                            Text(
                                text = "M${activeMidi.roundToInt()}",
                                color = MelTeal,
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MelTeal.copy(alpha = 0.14f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                            if (!activeChordLabel.isNullOrBlank()) {
                                Text(
                                    text = activeChordLabel,
                                    color = Color(0xFFF3D4FF),
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MelPurple.copy(alpha = 0.24f))
                                        .border(0.5.dp, MelPurple.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    if (!isMutedNow) {
                        val normDev = ((devCents.coerceIn(-50, 50) + 50f) / 100f)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(4.dp)
                        ) {
                            val trackH = size.height
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.14f),
                                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                            )
                            // Center target notch
                            val cx = size.width * 0.5f
                            drawLine(
                                color = MelTeal.copy(alpha = 0.7f),
                                start = Offset(cx, 0f),
                                end = Offset(cx, trackH),
                                strokeWidth = 1.4.dp.toPx()
                            )
                            val dotX = (normDev * size.width).coerceIn(2.dp.toPx(), size.width - 2.dp.toPx())
                            drawCircle(
                                color = devColor,
                                radius = 2.4.dp.toPx(),
                                center = Offset(dotX, trackH * 0.5f)
                            )
                        }
                    }
                    Text(
                        text = if (editingHarmony != null) "Harmoni • Seret ↑↓ geser nada • Bisu Harm. = bisukan"
                        else "Melodi • Getar ${(seg.vibratoScale * 100).roundToInt()}% • Vol ${String.format(java.util.Locale.US, "%+.1f", ampDb)} dB • Karakter $fmtSign${String.format(java.util.Locale.US, "%.1f", seg.formantShift)}",
                        color = MelMuted.copy(alpha = 0.85f),
                        fontSize = 8.8.sp,
                        maxLines = 1
                    )
                }
            } else {
                Text("Ketuk potongan nada di bawah untuk melihat detail nada & ketukan.", color = MelMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val snapInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onToggleSnapGrid,
                    interactionSource = snapInt,
                    color = if (settings.snapToScaleGrid) MelTeal.copy(alpha = 0.18f) else MelCardBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(snapInt, RoundedCornerShape(7.dp), accentGlow = if (settings.snapToScaleGrid) MelTeal else null, isDark = true)
                        .border(0.75.dp, if (settings.snapToScaleGrid) MelTeal.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(7.dp))
                        .minimumInteractiveComponentSize()
                        .testTag("melodyne_snap_grid_toggle")
                ) {
                    Text(
                        if (settings.snapToScaleGrid) "Kunci On" else "Bebas",
                        color = if (settings.snapToScaleGrid) MelTeal else MelMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
                val macroInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onOpenMacro,
                    interactionSource = macroInt,
                    color = MelGold.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(macroInt, RoundedCornerShape(7.dp), accentGlow = MelGold, isDark = true)
                        .border(0.75.dp, MelGold.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                        .minimumInteractiveComponentSize()
                        .testTag("melodyne_macro_btn")
                ) {
                    Text(
                        "Otomatis",
                        color = MelGold,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun MelodyneMacroControls(
    activeTool: MelodyneTool,
    settings: PitchCorrectionSettings,
    selectedSeg: PitchNoteSegment?,
    editingHarmony: VocalHarmonyTrack?,
    canMergeNext: Boolean,
    onSettingsChange: (PitchCorrectionSettings) -> Unit,
    onUpdateSelectedNote: ((PitchNoteSegment) -> PitchNoteSegment) -> Unit,
    onSplitSelected: () -> Unit,
    onMergeSelected: () -> Unit,
    onToggleHarmonyNoteMuted: (Int) -> Unit = {},
    onRestoreAllHarmonyNotes: () -> Unit = {},
    onNudgeTiming: (Int) -> Unit = {},
    onSnapToBeat: () -> Unit = {},
    canSnapToBeat: Boolean = false
) {
    Surface(
        color = Color(0xFF060B32),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(0.75.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(10.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            when (activeTool) {
                MelodyneTool.PITCH -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pusat Nada", color = MelAmberBright, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectedSeg != null && editingHarmony == null) {
                                val fineDownInt = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = { onUpdateSelectedNote { it.copy(shiftSemitones = (it.shiftSemitones - 0.1f).coerceIn(-6f, 6f)) } },
                                    interactionSource = fineDownInt,
                                    color = MelCardBg,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .premiumPressFx(fineDownInt, RoundedCornerShape(6.dp), accentGlow = MelAmber, isDark = true)
                                        .border(0.7.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                        .testTag("melodyne_fine_minus10c_btn")
                                ) {
                                    Text(
                                        "-10¢",
                                        color = MelAmberBright,
                                        fontSize = 8.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                                val fineUpInt = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = { onUpdateSelectedNote { it.copy(shiftSemitones = (it.shiftSemitones + 0.1f).coerceIn(-6f, 6f)) } },
                                    interactionSource = fineUpInt,
                                    color = MelCardBg,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .premiumPressFx(fineUpInt, RoundedCornerShape(6.dp), accentGlow = MelAmber, isDark = true)
                                        .border(0.7.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                        .testTag("melodyne_fine_plus10c_btn")
                                ) {
                                    Text(
                                        "+10¢",
                                        color = MelAmberBright,
                                        fontSize = 8.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            if (selectedSeg != null && editingHarmony == null && abs(selectedSeg.shiftSemitones) > 0.05f) {
                                val rstNoteInt = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = { onUpdateSelectedNote { it.copy(shiftSemitones = 0f) } },
                                    interactionSource = rstNoteInt,
                                    color = MelTeal.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .premiumPressFx(rstNoteInt, RoundedCornerShape(6.dp), accentGlow = MelTeal, isDark = true)
                                        .border(0.75.dp, MelTeal.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                        .testTag("melodyne_reset_selected_pitch_btn")
                                ) {
                                    Text(
                                        "Ulang 0 st",
                                        color = MelTeal,
                                        fontSize = 8.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text("${(settings.strength * 100).roundToInt()}%", color = Color.White, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                    Slider(
                        value = settings.strength,
                        onValueChange = { onSettingsChange(settings.copy(strength = it)) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = MelAmber, activeTrackColor = MelAmber, inactiveTrackColor = Color.White.copy(alpha = 0.14f))
                    )
                }
                MelodyneTool.DRIFT -> {
                    val driftVal = if (editingHarmony == null && selectedSeg != null) selectedSeg.driftAmount else settings.pitchDriftSmooth
                    val vibVal = if (editingHarmony == null && selectedSeg != null) selectedSeg.vibratoScale else settings.vibratoScale
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (selectedSeg != null && editingHarmony == null) "Goyangan Nada (Blok #${selectedSeg.id + 1})" else "Goyangan Nada Global",
                            color = MelTraceRed,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("${(driftVal * 100).roundToInt()}%", color = Color.White, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                    }
                    Slider(
                        value = driftVal,
                        onValueChange = { v ->
                            if (selectedSeg != null && editingHarmony == null) {
                                onUpdateSelectedNote { it.copy(driftAmount = v) }
                            } else {
                                onSettingsChange(settings.copy(pitchDriftSmooth = v))
                            }
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = MelTraceRed, activeTrackColor = MelTraceRed, inactiveTrackColor = Color.White.copy(alpha = 0.14f))
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (selectedSeg != null && editingHarmony == null) "Getaran / Vibrato (Blok #${selectedSeg.id + 1})" else "Vibrato Global",
                            color = MelAmberBright,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("${(vibVal * 100).roundToInt()}%", color = Color.White, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                    }
                    Slider(
                        value = vibVal,
                        onValueChange = { v ->
                            if (selectedSeg != null && editingHarmony == null) {
                                onUpdateSelectedNote { it.copy(vibratoScale = v) }
                            } else {
                                onSettingsChange(settings.copy(vibratoScale = v))
                            }
                        },
                        valueRange = 0f..2f,
                        colors = SliderDefaults.colors(thumbColor = MelAmberBright, activeTrackColor = MelAmberBright, inactiveTrackColor = Color.White.copy(alpha = 0.14f))
                    )
                }
                MelodyneTool.FORMANT -> {
                    val fmt = selectedSeg?.formantShift ?: 0f
                    if (selectedSeg != null && editingHarmony == null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Karakter Suara #${selectedSeg.id + 1} (Tebal ↔ Cerah)", color = MelTeal, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            Text("${if (fmt >= 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", fmt)} st", color = Color.White, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                        }
                        Slider(
                            value = fmt,
                            onValueChange = { v -> onUpdateSelectedNote { it.copy(formantShift = v) } },
                            valueRange = -6f..6f,
                            colors = SliderDefaults.colors(thumbColor = MelTeal, activeTrackColor = MelTeal, inactiveTrackColor = Color.White.copy(alpha = 0.14f))
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Jaga Karakter Suara & Haluskan (${(settings.smoothing * 100).roundToInt()}%)", color = MelGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("${(settings.formantPreserve * 100).roundToInt()}%", color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                    Slider(
                        value = settings.formantPreserve,
                        onValueChange = { onSettingsChange(settings.copy(formantPreserve = it)) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = MelGold, activeTrackColor = MelGold, inactiveTrackColor = Color.White.copy(alpha = 0.14f))
                    )
                }
                MelodyneTool.AMP -> {
                    val amp = selectedSeg?.amplitudeGain ?: 1f
                    val muted = selectedSeg?.isMuted == true
                    val db = 20.0 * ln(amp.toDouble().coerceAtLeast(0.05)) / ln(10.0)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (selectedSeg != null) "Volume Nada #${selectedSeg.id + 1}" else "Volume Vokal",
                            color = MelAmberBright,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (muted) "MUTED" else "${if (db >= 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", db)} dB",
                                color = if (muted) MelTraceRed else Color.White,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Surface(
                                onClick = { if (selectedSeg != null && editingHarmony == null) onUpdateSelectedNote { it.copy(isMuted = !it.isMuted) } },
                                color = if (muted) MelTraceRed.copy(alpha = 0.25f) else MelCardBg,
                                shape = RoundedCornerShape(7.dp),
                                modifier = Modifier
                                    .border(0.75.dp, if (muted) MelTraceRed else Color.White.copy(alpha = 0.14f), RoundedCornerShape(7.dp))
                                    .minimumInteractiveComponentSize()
                                    .testTag("melodyne_mute_blob_btn")
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        if (muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                        contentDescription = "Bisukan nada",
                                        tint = if (muted) MelTraceRed else Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(if (muted) "Bunyikan" else "Bisukan", color = if (muted) MelTraceRed else Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    Slider(
                        value = amp,
                        onValueChange = { v -> if (selectedSeg != null && editingHarmony == null) onUpdateSelectedNote { it.copy(amplitudeGain = v, isMuted = false) } },
                        valueRange = 0.25f..2.0f,
                        enabled = selectedSeg != null && editingHarmony == null,
                        colors = SliderDefaults.colors(thumbColor = MelAmberBright, activeTrackColor = MelAmberBright, inactiveTrackColor = Color.White.copy(alpha = 0.14f))
                    )
                }
                MelodyneTool.TIMING -> {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(
                            "Mode Ketukan: geser nada di kanvas atau pakai koreksi presisi di bawah.",
                            color = MelPurple,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PremiumButton(
                                text = "-35 ms",
                                onClick = { onNudgeTiming(-35) },
                                enabled = selectedSeg != null,
                                tier = PremiumButtonTier.SECONDARY,
                                accentColor = MelPurple,
                                contentColor = MelPurple,
                                fontSize = 10.5.sp,
                                cornerRadius = 9.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "melodyne_tool_nudge_left_btn"
                            )
                            PremiumButton(
                                text = "Pas Ketukan",
                                onClick = onSnapToBeat,
                                enabled = selectedSeg != null && canSnapToBeat,
                                tier = PremiumButtonTier.ACTION,
                                accentColor = MelPurple,
                                contentColor = Color.White,
                                fontSize = 10.5.sp,
                                cornerRadius = 9.dp,
                                modifier = Modifier.weight(1.25f),
                                testTag = "melodyne_tool_snap_beat_btn"
                            )
                            PremiumButton(
                                text = "+35 ms",
                                onClick = { onNudgeTiming(35) },
                                enabled = selectedSeg != null,
                                tier = PremiumButtonTier.SECONDARY,
                                accentColor = MelPurple,
                                contentColor = MelPurple,
                                fontSize = 10.5.sp,
                                cornerRadius = 9.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "melodyne_tool_nudge_right_btn"
                            )
                        }
                    }
                }
                MelodyneTool.SPLIT -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PremiumButton(
                            text = "Potong Nada",
                            onClick = onSplitSelected,
                            enabled = selectedSeg != null && (selectedSeg.endMs - selectedSeg.startMs) >= 110L && editingHarmony == null,
                            tier = PremiumButtonTier.PRIMARY,
                            leadingIcon = Icons.Default.CallSplit,
                            accentColor = MelAmber,
                            contentColor = Color(0xFF140D02),
                            fontSize = 11.sp,
                            cornerRadius = 10.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "melodyne_split_blob_btn"
                        )
                        PremiumButton(
                            text = "Gabung Nada",
                            onClick = onMergeSelected,
                            enabled = canMergeNext && editingHarmony == null,
                            tier = PremiumButtonTier.SECONDARY,
                            leadingIcon = Icons.Default.JoinInner,
                            accentColor = MelTeal,
                            contentColor = MelTeal,
                            fontSize = 10.5.sp,
                            cornerRadius = 10.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "melodyne_merge_blob_btn"
                        )
                    }
                }
                MelodyneTool.ERASE -> {
                    val harm = editingHarmony
                    val erasedNow = harm != null && selectedSeg != null && selectedSeg.id in harm.mutedNoteIds
                    if (harm == null) {
                        Text(
                            "Pilih salah satu jalur Harmoni di atas kanvas terlebih dahulu, lalu ketuk potongan nada yang ingin dibisukan.",
                            color = MelTraceRed,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Mode Hapus Harmoni aktif pada ${harm.name}: ketuk atau sapu blob di piano roll untuk menghapus/memulihkan bagian tertentu (${harm.mutedNoteIds.size} not dihapus).",
                                color = MelTraceRed,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremiumButton(
                                    text = if (erasedNow) "Pulihkan Not Ini" else "Hapus Not Ini",
                                    onClick = { if (selectedSeg != null) onToggleHarmonyNoteMuted(selectedSeg.id) },
                                    enabled = selectedSeg != null,
                                    tier = if (erasedNow) PremiumButtonTier.SUCCESS else PremiumButtonTier.DANGER,
                                    accentColor = if (erasedNow) MelTeal else MelTraceRed,
                                    contentColor = Color.Black,
                                    fontSize = 11.sp,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.weight(1f),
                                    testTag = "melodyne_erase_selected_harm_btn"
                                )
                                PremiumButton(
                                    text = "Pulihkan Semua",
                                    onClick = onRestoreAllHarmonyNotes,
                                    enabled = harm.mutedNoteIds.isNotEmpty(),
                                    tier = PremiumButtonTier.SECONDARY,
                                    accentColor = MelTeal,
                                    contentColor = if (harm.mutedNoteIds.isNotEmpty()) MelTeal else MelMuted,
                                    fontSize = 10.5.sp,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.weight(1f),
                                    testTag = "melodyne_restore_all_harm_btn"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MelodyneCorrectPitchMacroDialog(
    settings: PitchCorrectionSettings,
    scaleLabel: String,
    onDismiss: () -> Unit,
    onApply: (pitchCenter: Float, pitchDrift: Float, vibratoScale: Float, snapAll: Boolean, preserveManual: Boolean) -> Unit
) {
    var center by remember { mutableFloatStateOf(settings.strength) }
    var drift by remember { mutableFloatStateOf(settings.pitchDriftSmooth) }
    var vib by remember { mutableFloatStateOf(settings.vibratoScale) }
    var snapAll by remember { mutableStateOf(true) }
    var preserveManual by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF091347),
        title = {
            Text(
                "Koreksi Nada Otomatis",
                color = MelAmberBright,
                fontWeight = FontWeight.Black,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Ratakan pusat nada dan goyangan vokal secara presisi pada tangga nada $scaleLabel.",
                    color = MelMuted,
                    fontSize = 11.5.sp
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Pusat Nada", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("${(center * 100).roundToInt()}%", color = MelAmberBright, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
                Slider(
                    value = center,
                    onValueChange = { center = it },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = MelAmber, activeTrackColor = MelAmber)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Ratakan Goyangan Nada", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("${(drift * 100).roundToInt()}%", color = MelTraceRed, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
                Slider(
                    value = drift,
                    onValueChange = { drift = it },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = MelTraceRed, activeTrackColor = MelTraceRed)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Getaran / Vibrato", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("${(vib * 100).roundToInt()}%", color = MelTeal, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
                Slider(
                    value = vib,
                    onValueChange = { vib = it },
                    valueRange = 0f..2f,
                    colors = SliderDefaults.colors(thumbColor = MelTeal, activeTrackColor = MelTeal)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val snapInt = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { snapAll = !snapAll },
                        interactionSource = snapInt,
                        color = if (snapAll) MelTeal.copy(alpha = 0.2f) else MelCardBg,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(9.dp))
                            .premiumPressFx(snapInt, RoundedCornerShape(9.dp), accentGlow = if (snapAll) MelTeal else null, isDark = true)
                            .border(0.85.dp, if (snapAll) MelTeal else Color.White.copy(alpha = 0.16f), RoundedCornerShape(9.dp))
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)) {
                            Text(
                                text = if (snapAll) "Pas: $scaleLabel" else "Posisi Bebas",
                                color = if (snapAll) MelTeal else Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                    val keepInt = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { preserveManual = !preserveManual },
                        interactionSource = keepInt,
                        color = if (preserveManual) MelAmber.copy(alpha = 0.2f) else MelCardBg,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(9.dp))
                            .premiumPressFx(keepInt, RoundedCornerShape(9.dp), accentGlow = if (preserveManual) MelAmber else null, isDark = true)
                            .border(0.85.dp, if (preserveManual) MelAmber else Color.White.copy(alpha = 0.16f), RoundedCornerShape(9.dp))
                            .testTag("melodyne_macro_preserve_manual_chip")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)) {
                            Text(
                                text = if (preserveManual) "Lindungi Manual ✓" else "Timpa Semua",
                                color = if (preserveManual) MelAmberBright else Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            PremiumButton(
                text = "Terapkan",
                onClick = { onApply(center, drift, vib, snapAll, preserveManual) },
                tier = PremiumButtonTier.PRIMARY,
                accentColor = MelAmber,
                contentColor = Color(0xFF140D02),
                fontSize = 12.sp,
                cornerRadius = 10.dp,
                testTag = "melodyne_macro_apply_btn"
            )
        },
        dismissButton = {
            PremiumButton(
                text = "Batal",
                onClick = onDismiss,
                tier = PremiumButtonTier.SECONDARY,
                contentColor = MelMuted,
                fontSize = 12.sp,
                cornerRadius = 10.dp
            )
        }
    )
}

@Composable
internal fun MelodyneEditorView(
    segments: List<PitchNoteSegment>,
    selectedSegIndex: Int,
    settings: PitchCorrectionSettings,
    editingHarmony: VocalHarmonyTrack?,
    beatGrid: BeatGridResult?,
    beatDrifts: List<VocalBeatDrift>,
    beatDivision: BeatGridDivision,
    activeOffsetMs: Int,
    zoomLevel: Float,
    playheadMs: Long,
    isPlaying: Boolean,
    activeTool: MelodyneTool,
    sharedScroll: ScrollState,
    minMidi: Float,
    maxMidi: Float,
    getHarmonyShiftFor: (VocalHarmonyTrack, PitchNoteSegment) -> Float,
    onSelectSegment: (Int) -> Unit,
    onPushUndo: () -> Unit,
    onShiftSelected: (Float) -> Unit,
    onDoubleTapSnap: (Int) -> Unit,
    onDragModVibrato: (Int, Float) -> Unit,
    onDragFormant: (Int, Float) -> Unit,
    onDragAmp: (Int, Float) -> Unit,
    onNudgeTiming: (Int) -> Unit,
    onSeekMs: (Long) -> Unit,
    onToggleHarmonyNoteMuted: (Int) -> Unit = {},
    previewHarmonies: List<VocalHarmonyTrack> = emptyList(),
    detectedChords: List<DetectedChordSpan> = emptyList(),
    fillAvailableHeight: Boolean = false,
    isFullScreen: Boolean = false,
    onAuditionPianoKey: (Int) -> Unit = {},
    onZoomChange: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val blockWidthDp = 44f * zoomLevel
    val canvasWidthDp = max(340f, segments.size * blockWidthDp)
    val span = (maxMidi - minMidi).coerceAtLeast(10f)
    val totalMs = segments.lastOrNull()?.endMs?.coerceAtLeast(1L) ?: 1L
    val hasChordStrip = detectedChords.isNotEmpty()
    val rulerHeight = if (hasChordStrip) 42.dp else 26.dp
    val musicHeight = if (beatGrid != null) (if (isFullScreen) 48.dp else 42.dp) else 0.dp
    val keyboardHeight = 280.dp
    val sidebarWidth = if (isFullScreen) 56.dp else 48.dp
    val selectedNoteMidi = segments.getOrNull(selectedSegIndex)?.let { seg ->
        if (editingHarmony != null) seg.detectedMidi + getHarmonyShiftFor(editingHarmony, seg)
        else seg.targetMidi
    }?.roundToInt()

    val haptic = LocalHapticFeedback.current
    var isDraggingBlob by remember { mutableStateOf(false) }
    var lastHapticMidi by remember { mutableIntStateOf(-1) }
    var pressedPianoMidi by remember { mutableIntStateOf(-1) }
    var pressedPianoToken by remember { mutableIntStateOf(0) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapSegIdx by remember { mutableStateOf(-1) }

    LaunchedEffect(pressedPianoToken) {
        if (pressedPianoToken > 0) {
            delay(280L)
            pressedPianoMidi = -1
        }
    }

    val latestSegments by rememberUpdatedState(segments)
    val latestSelectedIdx by rememberUpdatedState(selectedSegIndex)
    val latestSettings by rememberUpdatedState(settings)
    val latestEditingHarmony by rememberUpdatedState(editingHarmony)
    val latestActiveTool by rememberUpdatedState(activeTool)
    val latestMinMidi by rememberUpdatedState(minMidi)
    val latestMaxMidi by rememberUpdatedState(maxMidi)
    val latestTotalMs by rememberUpdatedState(totalMs)
    val latestZoomLevel by rememberUpdatedState(zoomLevel)
    val latestGetHarmonyShiftFor by rememberUpdatedState(getHarmonyShiftFor)
    val latestOnSelectSegment by rememberUpdatedState(onSelectSegment)
    val latestOnPushUndo by rememberUpdatedState(onPushUndo)
    val latestOnShiftSelected by rememberUpdatedState(onShiftSelected)
    val latestOnDoubleTapSnap by rememberUpdatedState(onDoubleTapSnap)
    val latestOnDragModVibrato by rememberUpdatedState(onDragModVibrato)
    val latestOnDragFormant by rememberUpdatedState(onDragFormant)
    val latestOnDragAmp by rememberUpdatedState(onDragAmp)
    val latestOnNudgeTiming by rememberUpdatedState(onNudgeTiming)
    val latestOnSeekMs by rememberUpdatedState(onSeekMs)
    val latestOnToggleHarmonyNoteMuted by rememberUpdatedState(onToggleHarmonyNoteMuted)
    val latestOnAuditionPianoKey by rememberUpdatedState(onAuditionPianoKey)
    val latestOnZoomChange by rememberUpdatedState(onZoomChange)

    val isBlackKey = { m: Int ->
        val pc = ((m % 12) + 12) % 12
        pc == 1 || pc == 3 || pc == 6 || pc == 8 || pc == 10
    }

    fun findSegmentAtPos(
        pos: Offset,
        widthPx: Float,
        heightPx: Float,
        segs: List<PitchNoteSegment>,
        totMs: Long,
        minM: Float,
        maxM: Float,
        harm: VocalHarmonyTrack?,
        requireVerticalNear: Boolean
    ): Int {
        if (segs.isEmpty() || widthPx <= 1f || heightPx <= 1f) return -1
        val curSpan = (maxM - minM).coerceAtLeast(10f)
        val timeMs = ((pos.x / widthPx).coerceIn(0f, 1f) * totMs).toLong()
        val xIdx = segs.indexOfFirst { timeMs in it.startMs..it.endMs }.let { found ->
            if (found >= 0) found else segs.indices.minByOrNull { i ->
                val mid = (segs[i].startMs + segs[i].endMs) / 2L
                abs(mid - timeMs)
            } ?: -1
        }
        if (xIdx !in segs.indices) return -1
        if (!requireVerticalNear) return xIdx
        val seg = segs[xIdx]
        if (!seg.isVoiced) return -1
        val blobMidi = if (harm != null) {
            seg.detectedMidi + latestGetHarmonyShiftFor(harm, seg)
        } else seg.targetMidi
        val blobY = heightPx - ((blobMidi - minM) / curSpan) * heightPx
        val distY = abs(pos.y - blobY)
        // Generous vertical grab halo (~2.4 semitones or >= 38px) so fingers grab blobs effortlessly
        val maxGrabPx = max(40f, (heightPx / curSpan) * 2.5f)
        return if (distY <= maxGrabPx) xIdx else -1
    }

    val scaleRootPc = settings.scale.pitchClasses.firstOrNull() ?: -1
    val activePlaySeg = remember(segments, playheadMs, isPlaying) {
        if (isPlaying || playheadMs > 0L) segments.firstOrNull { it.isVoiced && playheadMs in it.startMs..it.endMs } else null
    }
    val playingNoteMidi = remember(activePlaySeg, editingHarmony, getHarmonyShiftFor) {
        activePlaySeg?.let { seg ->
            if (editingHarmony != null) seg.detectedMidi + getHarmonyShiftFor(editingHarmony, seg)
            else seg.targetMidi
        }?.roundToInt()
    }
    val activeChordPcs = remember(detectedChords, playheadMs, selectedSegIndex, segments) {
        val refMs = if (playheadMs > 0L) playheadMs else segments.getOrNull(selectedSegIndex)?.let { (it.startMs + it.endMs) / 2L } ?: 0L
        detectedChords.firstOrNull { refMs in it.startMs..it.endMs }?.chordPitchClasses ?: emptySet()
    }
    val miniMapScope = rememberCoroutineScope()
    val showMiniMap = segments.size >= 4
    val miniMapH = if (showMiniMap) 26.dp else 0.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (fillAvailableHeight) Modifier.fillMaxHeight() else Modifier.height(rulerHeight + keyboardHeight + musicHeight + miniMapH))
            .clip(RoundedCornerShape(if (isFullScreen) 10.dp else 12.dp))
            .border(0.9.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(if (isFullScreen) 10.dp else 12.dp))
    ) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (fillAvailableHeight) Modifier.weight(1f) else Modifier.height(rulerHeight + keyboardHeight + musicHeight))
    ) {
        // Left authentic Piano Keyboard Sidebar (aligned 1:1 with pitch grid)
        Column(modifier = Modifier.width(sidebarWidth).fillMaxHeight().background(Color(0xFF06090D))) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rulerHeight)
                    .background(Color(0xFF121822))
                    .border(0.5.dp, Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Nada", color = MelGold, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                    if (hasChordStrip) {
                        Text("Akor", color = MelPurple, fontSize = 6.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fillAvailableHeight) Modifier.weight(1f) else Modifier.height(keyboardHeight))
                    .pointerInput(Unit) {
                        detectTapGestures { pos ->
                            val h = size.height.toFloat()
                            if (h <= 1f) return@detectTapGestures
                            val minM = latestMinMidi
                            val maxM = latestMaxMidi
                            val curSpan = (maxM - minM).coerceAtLeast(10f)
                            val midiHit = (minM + ((h - pos.y) / h) * curSpan)
                                .roundToInt()
                                .coerceIn(minM.toInt(), maxM.toInt())
                            pressedPianoMidi = midiHit
                            pressedPianoToken++
                            latestOnAuditionPianoKey(midiHit)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val low = minMidi.toInt()
                val high = maxMidi.toInt()
                val keyCount = (high - low + 1).coerceAtLeast(1)
                val keyH = h / span

                val textPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    textSize = 9.dp.toPx()
                    typeface = android.graphics.Typeface.MONOSPACE
                }

                for (m in low..high) {
                    val yCenter = h - ((m - minMidi) / span) * h
                    val top = yCenter - keyH * 0.5f
                    val black = isBlackKey(m)
                    val pc = ((m % 12) + 12) % 12
                    val inScale = pc in settings.scale.pitchClasses
                    val isRoot = pc == scaleRootPc && scaleRootPc >= 0
                    val isChordTone = pc in activeChordPcs
                    val isSelKey = selectedNoteMidi == m
                    val isPlayingKey = isPlaying && playingNoteMidi == m
                    val isPressedKey = pressedPianoMidi == m
                    val isC = pc == 0

                    val keyBg = when {
                        isPressedKey -> MelTeal
                        isPlayingKey -> Color(0xFF4BE0C4)
                        isSelKey -> MelAmber
                        black && isChordTone -> Color(0xFF33264F)
                        black && inScale -> Color(0xFF1E293B)
                        black -> Color(0xFF10141C)
                        isChordTone -> Color(0xFFECE2FF)
                        inScale -> Color(0xFFE7ECF4)
                        else -> Color(0xFFB5C0D0)
                    }

                    drawRect(
                        color = keyBg,
                        topLeft = Offset(0f, top),
                        size = Size(if (black) w * 0.68f else w, keyH.coerceAtLeast(2f))
                    )
                    if (black) {
                        drawRect(
                            color = Color(0xFF040720),
                            topLeft = Offset(w * 0.68f, top),
                            size = Size(w * 0.32f, keyH.coerceAtLeast(2f))
                        )
                    }
                    drawLine(
                        color = Color(0xFF080B10).copy(alpha = 0.55f),
                        start = Offset(0f, top + keyH),
                        end = Offset(w, top + keyH),
                        strokeWidth = 0.9f
                    )
                    if (isRoot && !isSelKey && !isPressedKey && !isPlayingKey) {
                        drawCircle(
                            color = MelGold,
                            radius = 2.8.dp.toPx(),
                            center = Offset(5.5.dp.toPx(), yCenter)
                        )
                    } else if (isChordTone && !isSelKey && !isPressedKey && !isPlayingKey) {
                        drawCircle(
                            color = MelPurple,
                            radius = 2.2.dp.toPx(),
                            center = Offset(5.dp.toPx(), yCenter)
                        )
                    } else if (inScale && !isSelKey && !isPressedKey && !isPlayingKey) {
                        drawCircle(
                            color = MelTeal,
                            radius = 1.9.dp.toPx(),
                            center = Offset(5.dp.toPx(), yCenter)
                        )
                    }
                    if (isC || isSelKey || isPressedKey || isPlayingKey || isRoot || (isFullScreen && !black && keyH >= 13f) || (keyCount <= 18 && !black && keyH >= 14f)) {
                        textPaint.color = if (isPressedKey || isPlayingKey || isSelKey || !black) Color(0xFF0C1118).toArgb() else Color.White.toArgb()
                        textPaint.isFakeBoldText = isC || isSelKey || isPressedKey || isPlayingKey || isRoot
                        val lbl = midiToNoteName(m.toFloat())
                        val textY = (yCenter + 3.dp.toPx()).coerceIn(9.dp.toPx(), h - 3.dp.toPx())
                        val labelOffsetX = if (isFullScreen) 24.dp.toPx() else 21.dp.toPx()
                        drawContext.canvas.nativeCanvas.drawText(lbl, w - labelOffsetX, textY, textPaint)
                    }
                }
            }

            if (beatGrid != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(musicHeight)
                        .background(Color(0xFF151026)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Musik", color = MelPurple, fontSize = 8.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        // Right horizontally scrollable Melodyne canvas (Ruler + Blobs + Locked Karaoke Track)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(MelCanvasBg)
                .horizontalScroll(sharedScroll)
        ) {
            // 1. Time & Bar Ruler
            Canvas(
                modifier = Modifier
                    .width(canvasWidthDp.dp)
                    .height(rulerHeight)
                    .background(Color(0xFF121822))
                    .pointerInput(Unit) {
                        detectTapGestures { pos ->
                            if (size.width > 1) {
                                val frac = (pos.x / size.width).coerceIn(0f, 1f)
                                latestOnSeekMs((frac * latestTotalMs).toLong())
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            if (size.width > 1) {
                                change.consume()
                                val frac = (change.position.x / size.width).coerceIn(0f, 1f)
                                latestOnSeekMs((frac * latestTotalMs).toLong())
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, h - 1f), Offset(w, h - 1f), strokeWidth = 1f)

                val rulerPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = Color(0xFFD0DCEB).toArgb()
                    textSize = 8.5.dp.toPx()
                    typeface = android.graphics.Typeface.MONOSPACE
                }
                val barPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = MelTeal.toArgb()
                    textSize = 8.5.dp.toPx()
                    isFakeBoldText = true
                    typeface = android.graphics.Typeface.MONOSPACE
                }

                val timeBandH = if (hasChordStrip) 24.dp.toPx() else h
                val stepMs = if (zoomLevel >= 1.5f) 1000L else 2000L
                var tMs = 0L
                while (tMs <= totalMs) {
                    val x = (tMs.toFloat() / totalMs.toFloat()) * w
                    drawLine(Color.White.copy(alpha = 0.35f), Offset(x, timeBandH * 0.55f), Offset(x, timeBandH), strokeWidth = 1f)
                    val sec = tMs / 1000L
                    val lbl = String.format(java.util.Locale.US, "%d:%02d", sec / 60L, sec % 60L)
                    drawContext.canvas.nativeCanvas.drawText(lbl, x + 3f, timeBandH * 0.52f, rulerPaint)
                    tMs += stepMs
                }

                beatGrid?.beatTimesMs?.forEachIndexed { bi, bm ->
                    if (bi % 4 == 0) {
                        val bx = ((bm - activeOffsetMs).toFloat() / totalMs.toFloat()) * w
                        if (bx in 0f..w) {
                            drawLine(MelTeal.copy(alpha = 0.85f), Offset(bx, 0f), Offset(bx, timeBandH), strokeWidth = 1.6f)
                            drawContext.canvas.nativeCanvas.drawText("B${bi / 4 + 1}", bx + 3f, timeBandH - 3f, barPaint)
                        }
                    }
                }

                // Detected music chord strip aligned 1:1 with audio timeline
                if (hasChordStrip) {
                    drawRect(
                        color = Color(0xFF140D2A),
                        topLeft = Offset(0f, timeBandH),
                        size = Size(w, h - timeBandH)
                    )
                    val chordPaint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        color = Color(0xFFF3D4FF).toArgb()
                        textSize = 8.5.dp.toPx()
                        isFakeBoldText = true
                        typeface = android.graphics.Typeface.MONOSPACE
                    }
                    detectedChords.forEach { ch ->
                        val cx0 = (ch.startMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                        val cx1 = (ch.endMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                        val cw = (cx1 - cx0).coerceAtLeast(1f)
                        val isPlayChord = playheadMs in ch.startMs..ch.endMs
                        drawRect(
                            color = if (isPlayChord) MelPurple.copy(alpha = 0.36f) else MelPurple.copy(alpha = 0.14f),
                            topLeft = Offset(cx0, timeBandH + 1f),
                            size = Size((cw - 1.5f).coerceAtLeast(1f), (h - timeBandH - 2f).coerceAtLeast(1f))
                        )
                        drawLine(
                            color = MelPurple.copy(alpha = 0.55f),
                            start = Offset(cx0, timeBandH),
                            end = Offset(cx0, h),
                            strokeWidth = 1f
                        )
                        if (cw >= 24f) {
                            drawContext.canvas.nativeCanvas.drawText(ch.label, cx0 + 4f, h - 4.dp.toPx(), chordPaint)
                        }
                    }
                }

                if (isPlaying || playheadMs > 0L) {
                    val px = (playheadMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                    drawPath(
                        Path().apply {
                            moveTo(px - 5f, 0f)
                            lineTo(px + 5f, 0f)
                            lineTo(px, 9f)
                            close()
                        },
                        color = Color.White
                    )
                }
            }

            // 2. Main Melodyne Note-Blob Pitch Roll
            // IMPORTANT: Keyed on Unit so mutating segments during a vertical pitch drag NEVER cancels the gesture!
            Canvas(
                modifier = Modifier
                    .width(canvasWidthDp.dp)
                    .then(if (fillAvailableHeight) Modifier.weight(1f) else Modifier.height(keyboardHeight))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val segsNow = latestSegments
                            val harmNow = latestEditingHarmony
                            val toolNow = latestActiveTool
                            val minM = latestMinMidi
                            val maxM = latestMaxMidi
                            val curSpan = (maxM - minM).coerceAtLeast(10f)
                            val totMs = latestTotalMs

                            // Check if finger landed directly on a note blob (generous grab halo)
                            val grabbedIdx = findSegmentAtPos(
                                pos = down.position,
                                widthPx = w,
                                heightPx = h,
                                segs = segsNow,
                                totMs = totMs,
                                minM = minM,
                                maxM = maxM,
                                harm = harmNow,
                                requireVerticalNear = true
                            )
                            val fallbackIdx = findSegmentAtPos(
                                pos = down.position,
                                widthPx = w,
                                heightPx = h,
                                segs = segsNow,
                                totMs = totMs,
                                minM = minM,
                                maxM = maxM,
                                harm = harmNow,
                                requireVerticalNear = false
                            )

                            val targetIdx = if (grabbedIdx in segsNow.indices) grabbedIdx else -1

                            // If touching a note blob, claim pointer immediately so parent vertical/horizontal scroll won't steal drag!
                            if (targetIdx in segsNow.indices) {
                                val startSeg = segsNow[targetIdx]
                                val dragStartShift = if (harmNow != null) {
                                    latestGetHarmonyShiftFor(harmNow, startSeg)
                                } else {
                                    startSeg.shiftSemitones
                                }
                                var dragAccumY = 0f
                                var accumDragX = 0f
                                var moved = false
                                var pushedUndo = false
                                val erasedDuringStroke = HashSet<Int>()

                                if (toolNow == MelodyneTool.ERASE && harmNow != null) {
                                    down.consume()
                                    latestOnSelectSegment(targetIdx)
                                    latestOnToggleHarmonyNoteMuted(startSeg.id)
                                    erasedDuringStroke.add(startSeg.id)
                                }

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        isDraggingBlob = false
                                        if (!moved && toolNow != MelodyneTool.ERASE) {
                                            val nowMs = System.currentTimeMillis()
                                            if (nowMs - lastTapTimeMs <= 320L && lastTapSegIdx == targetIdx) {
                                                latestOnSelectSegment(targetIdx)
                                                latestOnDoubleTapSnap(targetIdx)
                                                lastTapTimeMs = 0L
                                            } else {
                                                latestOnSelectSegment(targetIdx)
                                                latestOnSeekMs(startSeg.startMs)
                                                lastTapTimeMs = nowMs
                                                lastTapSegIdx = targetIdx
                                            }
                                        }
                                        break
                                    }
                                    val delta = change.positionChange()
                                    if (abs(delta.x) > 0.5f || abs(delta.y) > 0.5f) {
                                        if (toolNow == MelodyneTool.ERASE && harmNow != null) {
                                            change.consume()
                                            val hoverIdx = findSegmentAtPos(
                                                pos = change.position,
                                                widthPx = w,
                                                heightPx = h,
                                                segs = latestSegments,
                                                totMs = latestTotalMs,
                                                minM = latestMinMidi,
                                                maxM = latestMaxMidi,
                                                harm = latestEditingHarmony,
                                                requireVerticalNear = true
                                            )
                                            val hoverSeg = latestSegments.getOrNull(hoverIdx)
                                            if (hoverSeg != null && hoverSeg.id !in erasedDuringStroke) {
                                                latestOnSelectSegment(hoverIdx)
                                                latestOnToggleHarmonyNoteMuted(hoverSeg.id)
                                                erasedDuringStroke.add(hoverSeg.id)
                                            }
                                            continue
                                        }

                                        if (!moved && (abs(delta.y) > 3f || abs(delta.x) > 3f)) {
                                            moved = true
                                            isDraggingBlob = true
                                            latestOnSelectSegment(targetIdx)
                                            if (!pushedUndo) {
                                                latestOnPushUndo()
                                                pushedUndo = true
                                            }
                                        }
                                        if (moved) {
                                            change.consume()
                                            val curSeg = latestSegments.getOrNull(targetIdx) ?: continue
                                            val curSettings = latestSettings
                                            val curHarm = latestEditingHarmony
                                            when (latestActiveTool) {
                                                MelodyneTool.TIMING -> {
                                                    accumDragX += delta.x
                                                    if (abs(accumDragX) >= 38f) {
                                                        val dMs = if (accumDragX > 0) 25 else -25
                                                        accumDragX = 0f
                                                        latestOnNudgeTiming(dMs)
                                                    }
                                                }
                                                MelodyneTool.DRIFT -> {
                                                    if (curHarm == null) {
                                                        val dVib = (-delta.y / h) * 2.4f
                                                        latestOnDragModVibrato(targetIdx, (curSeg.vibratoScale + dVib).coerceIn(0f, 2f))
                                                    }
                                                }
                                                MelodyneTool.FORMANT -> {
                                                    if (curHarm == null) {
                                                        val dFmt = (-delta.y / h) * 10f
                                                        latestOnDragFormant(targetIdx, (curSeg.formantShift + dFmt).coerceIn(-6f, 6f))
                                                    }
                                                }
                                                MelodyneTool.AMP -> {
                                                    if (curHarm == null) {
                                                        val dAmp = (-delta.y / h) * 2.2f
                                                        latestOnDragAmp(targetIdx, (curSeg.amplitudeGain + dAmp).coerceIn(0.25f, 2.0f))
                                                    }
                                                }
                                                else -> {
                                                    // Authentic Melodyne smooth UP/DOWN pitch drag
                                                    dragAccumY += delta.y
                                                    val rawNewShift = dragStartShift + (-dragAccumY / h) * curSpan
                                                    val clampedShift = if (curHarm != null) {
                                                        if (curSettings.snapToScaleGrid) {
                                                            val desiredMidi = curSeg.detectedMidi + rawNewShift
                                                            val snappedMidi = curSettings.scale.nearestMidiNote(desiredMidi)
                                                            (snappedMidi - curSeg.detectedMidi).coerceIn(-12f, 12f)
                                                        } else {
                                                            rawNewShift.coerceIn(-12f, 12f)
                                                        }
                                                    } else {
                                                        if (curSettings.snapToScaleGrid) {
                                                            val desiredMidi = curSeg.detectedMidi + rawNewShift
                                                            val snappedMidi = curSettings.scale.nearestMidiNote(desiredMidi)
                                                            (snappedMidi - curSeg.detectedMidi).coerceIn(-6f, 6f)
                                                        } else {
                                                            rawNewShift.coerceIn(-6f, 6f)
                                                        }
                                                    }
                                                    val snappedRound = (curSeg.detectedMidi + clampedShift).roundToInt()
                                                    if (snappedRound != lastHapticMidi) {
                                                        lastHapticMidi = snappedRound
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    latestOnShiftSelected(clampedShift)
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Touched empty space: allow scrolling freely; select note only on quick stationary tap
                                var movedEmpty = false
                                var lastPinchDist = -1f
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressedChanges = event.changes.filter { it.pressed }
                                    if (pressedChanges.size >= 2 && latestOnZoomChange != null) {
                                        val dx = pressedChanges[0].position.x - pressedChanges[1].position.x
                                        val dy = pressedChanges[0].position.y - pressedChanges[1].position.y
                                        val dist = sqrt(dx * dx + dy * dy)
                                        if (lastPinchDist > 12f && dist > 12f) {
                                            val ratio = dist / lastPinchDist
                                            if (abs(ratio - 1f) > 0.025f) {
                                                val nextZoom = (latestZoomLevel * ratio).coerceIn(1f, 4f)
                                                latestOnZoomChange?.invoke(nextZoom)
                                                lastPinchDist = dist
                                                pressedChanges.forEach { it.consume() }
                                            }
                                        } else {
                                            lastPinchDist = dist
                                        }
                                        movedEmpty = true
                                        continue
                                    } else {
                                        lastPinchDist = -1f
                                    }
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        if (!movedEmpty && fallbackIdx in segsNow.indices) {
                                            latestOnSelectSegment(fallbackIdx)
                                            latestOnSeekMs(segsNow[fallbackIdx].startMs)
                                        }
                                        break
                                    }
                                    val d = change.positionChange()
                                    if (abs(d.x) > 8f || abs(d.y) > 8f) {
                                        movedEmpty = true
                                    }
                                }
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val keyH = h / span

                // Zebra-striped pitch grid lanes
                for (m in minMidi.toInt()..maxMidi.toInt()) {
                    val yCenter = h - ((m - minMidi) / span) * h
                    val top = yCenter - keyH * 0.5f
                    val black = isBlackKey(m)
                    val pc = ((m % 12) + 12) % 12
                    val inScale = pc in settings.scale.pitchClasses
                    drawRect(
                        color = when {
                            inScale && !black -> Color(0xFF121822)
                            black -> Color(0xFF090C12)
                            else -> Color(0xFF0D121A)
                        },
                        topLeft = Offset(0f, top),
                        size = Size(w, keyH)
                    )
                    drawLine(
                        color = if (pc == 0) MelGold.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.045f),
                        start = Offset(0f, yCenter),
                        end = Offset(w, yCenter),
                        strokeWidth = if (pc == 0) 1.3f else 0.7f
                    )
                }

                // Vertical synchronized music beat grid
                beatGrid?.let { g ->
                    if (beatDivision == BeatGridDivision.EIGHTH) {
                        g.halfBeatTimesMs.forEach { bm ->
                            val bx = ((bm - activeOffsetMs).toFloat() / totalMs.toFloat()) * w
                            if (bx in 0f..w) {
                                drawLine(MelPurple.copy(alpha = 0.11f), Offset(bx, 0f), Offset(bx, h), strokeWidth = 1f)
                            }
                        }
                    }
                    g.beatTimesMs.forEachIndexed { bi, bm ->
                        val bx = ((bm - activeOffsetMs).toFloat() / totalMs.toFloat()) * w
                        if (bx in 0f..w) {
                            val isBar = bi % 4 == 0
                            drawLine(
                                color = MelTeal.copy(alpha = if (isBar) 0.36f else 0.14f),
                                start = Offset(bx, 0f),
                                end = Offset(bx, h),
                                strokeWidth = if (isBar) 2.0f else 1.0f
                            )
                        }
                    }
                }

                // Subtle chord change dividers + chord-tone lane highlights aligned with detected music chords
                if (hasChordStrip) {
                    detectedChords.forEach { ch ->
                        val cx0 = (ch.startMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                        val cx1 = (ch.endMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                        val cw = (cx1 - cx0).coerceAtLeast(1f)
                        val rootNorm = ((ch.rootPc % 12) + 12) % 12
                        val chordPcs = ch.chordPitchClasses
                        for (m in minMidi.toInt()..maxMidi.toInt()) {
                            val pc = ((m % 12) + 12) % 12
                            if (pc in chordPcs) {
                                val yCenter = h - ((m - minMidi) / span) * h
                                val top = yCenter - keyH * 0.5f
                                val isRoot = pc == rootNorm
                                drawRect(
                                    color = if (isRoot) MelPurple.copy(alpha = 0.14f) else MelTeal.copy(alpha = 0.065f),
                                    topLeft = Offset(cx0, top),
                                    size = Size(cw, keyH)
                                )
                            }
                        }
                        if (cx0 in 1f..w) {
                            drawLine(
                                color = MelPurple.copy(alpha = 0.28f),
                                start = Offset(cx0, 0f),
                                end = Offset(cx0, h),
                                strokeWidth = 1.2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))
                            )
                        }
                        if (cw >= 34f) {
                            val wmPaint = android.graphics.Paint().apply {
                                isAntiAlias = true
                                color = MelPurple.copy(alpha = 0.42f).toArgb()
                                textSize = 10.dp.toPx()
                                isFakeBoldText = true
                                typeface = android.graphics.Typeface.MONOSPACE
                            }
                            drawContext.canvas.nativeCanvas.drawText(ch.label, cx0 + 5.dp.toPx(), 18.dp.toPx(), wmPaint)
                        }
                    }
                }

                // Selected note vertical spotlight + horizontal target-pitch reference line
                segments.getOrNull(selectedSegIndex)?.let { sel ->
                    val sx = (sel.startMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                    val ex = (sel.endMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                    drawRect(
                        color = MelAmber.copy(alpha = 0.09f),
                        topLeft = Offset(sx, 0f),
                        size = Size((ex - sx).coerceAtLeast(8f), h)
                    )
                    val guideMidi = if (editingHarmony != null) {
                        sel.detectedMidi + getHarmonyShiftFor(editingHarmony, sel)
                    } else sel.targetMidi
                    val gy = (h - ((guideMidi - minMidi) / span) * h).coerceIn(4f, h - 4f)
                    drawLine(
                        color = (if (editingHarmony != null) harmonyTrackColor(editingHarmony.voiceType.isHigh) else MelAmberBright).copy(alpha = 0.42f),
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    )
                }

                // Auditioned piano key horizontal flash lane
                if (pressedPianoMidi in minMidi.toInt()..maxMidi.toInt()) {
                    val pyCenter = h - ((pressedPianoMidi - minMidi) / span) * h
                    drawRect(
                        color = MelTeal.copy(alpha = 0.14f),
                        topLeft = Offset(0f, pyCenter - keyH * 0.5f),
                        size = Size(w, keyH)
                    )
                }

                // Timing drift whiskers at top lane
                beatDrifts.forEach { d ->
                    val dx = (d.onsetMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                    if (d.isOffBeat) {
                        val tx = ((d.targetGridMs - activeOffsetMs).toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                        drawLine(MelTraceRed.copy(alpha = 0.72f), Offset(dx, 6f), Offset(tx, 6f), strokeWidth = 2f)
                        drawCircle(MelTeal, radius = 2f, center = Offset(tx, 6f))
                    }
                    drawCircle(
                        color = if (d.isOffBeat) MelTraceRed else Color(0xFF47D16C).copy(alpha = 0.75f),
                        radius = if (d.isOffBeat) 3.4f else 2f,
                        center = Offset(dx, 6f)
                    )
                }

                val labelPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = Color(0xFF1A1002).toArgb()
                    textSize = 8.5.dp.toPx()
                    isFakeBoldText = true
                    typeface = android.graphics.Typeface.MONOSPACE
                }

                // Pass 1: Continuous Melodyne pitch-ribbon connecting consecutive voiced notes
                val melodyPath = Path()
                var hasMove = false
                segments.forEach { seg ->
                    if (!seg.isVoiced || seg.isMuted) {
                        hasMove = false
                        return@forEach
                    }
                    val cx = (((seg.startMs + seg.endMs) * 0.5f) / totalMs.toFloat()) * w
                    val m = if (editingHarmony != null) seg.detectedMidi + getHarmonyShiftFor(editingHarmony, seg) else seg.targetMidi
                    val cy = (h - ((m - minMidi) / span) * h).coerceIn(10f, h - 10f)
                    if (!hasMove) {
                        melodyPath.moveTo(cx, cy)
                        hasMove = true
                    } else {
                        melodyPath.lineTo(cx, cy)
                    }
                }
                drawPath(
                    path = melodyPath,
                    color = if (editingHarmony != null) MelPurple.copy(alpha = 0.45f) else MelTraceRed.copy(alpha = 0.35f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Pass 2: Proportional Melodyne pitch blobs + real wavy pitch-trace curves!
                segments.forEachIndexed { idx, seg ->
                    if (!seg.isVoiced) return@forEachIndexed
                    val xStart = (seg.startMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w + 2f
                    val xEnd = (seg.endMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w - 2f
                    val blobW = (xEnd - xStart).coerceAtLeast(10f)
                    val isSel = idx == selectedSegIndex

                    // Blob thickness visibly scales with energy * per-note Amplitude Gain!
                    val visualEnergy = (seg.energy.coerceIn(0.22f, 1.0f) * seg.amplitudeGain.coerceIn(0.35f, 1.75f)).coerceIn(0.25f, 1.7f)
                    val blobH = (keyH * (0.85f + visualEnergy * 0.65f)).coerceIn(15f, 44f)

                    if (editingHarmony != null) {
                        val isErased = seg.id in editingHarmony.mutedNoteIds
                        val leadY = h - ((seg.targetMidi - minMidi) / span) * h
                        drawRoundRect(
                            color = MelTeal.copy(alpha = 0.22f),
                            topLeft = Offset(xStart, (leadY - 7f).coerceIn(6f, h - 16f)),
                            size = Size(blobW, 14f),
                            cornerRadius = CornerRadius(7f, 7f)
                        )
                        val harmShift = getHarmonyShiftFor(editingHarmony, seg)
                        val harmMidi = seg.detectedMidi + harmShift
                        val harmY = (h - ((harmMidi - minMidi) / span) * h).coerceIn(12f, h - 12f)
                        val hColor = harmonyTrackColor(editingHarmony.voiceType.isHigh)
                        drawLine(
                            color = if (isErased) MelTraceRed.copy(alpha = 0.25f) else hColor.copy(alpha = 0.42f),
                            start = Offset(xStart + blobW / 2f, leadY),
                            end = Offset(xStart + blobW / 2f, harmY),
                            strokeWidth = 1.4f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f))
                        )
                        val topY = (harmY - blobH / 2f).coerceIn(4f, h - blobH - 4f)
                        if (isErased) {
                            // Visually distinct erased/deleted harmony blob: dashed hollow outline + diagonal slash
                            drawRoundRect(
                                color = Color(0xFF1A0F18).copy(alpha = 0.55f),
                                topLeft = Offset(xStart, topY),
                                size = Size(blobW, blobH),
                                cornerRadius = CornerRadius(blobH * 0.48f, blobH * 0.48f)
                            )
                            drawRoundRect(
                                color = if (isSel) Color.White else MelTraceRed.copy(alpha = 0.72f),
                                topLeft = Offset(xStart, topY),
                                size = Size(blobW, blobH),
                                cornerRadius = CornerRadius(blobH * 0.48f, blobH * 0.48f),
                                style = Stroke(
                                    width = if (isSel) 2.2f else 1.4f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                                )
                            )
                            drawLine(
                                color = MelTraceRed.copy(alpha = 0.8f),
                                start = Offset(xStart + 5f, topY + 4f),
                                end = Offset(xStart + blobW - 5f, topY + blobH - 4f),
                                strokeWidth = 1.5f
                            )
                            if (blobW >= 30f) {
                                labelPaint.color = MelTraceRed.toArgb()
                                drawContext.canvas.nativeCanvas.drawText(
                                    "HAPUS",
                                    xStart + 4.dp.toPx(),
                                    topY + blobH * 0.66f,
                                    labelPaint
                                )
                            }
                            return@forEachIndexed
                        }
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(
                                    if (isSel) MelGold else hColor.copy(alpha = 0.95f),
                                    if (isSel) MelAmberDeep else hColor.copy(alpha = 0.65f)
                                ),
                                startY = topY,
                                endY = topY + blobH
                            ),
                            topLeft = Offset(xStart, topY),
                            size = Size(blobW, blobH),
                            cornerRadius = CornerRadius(blobH * 0.48f, blobH * 0.48f)
                        )
                        drawRoundRect(
                            color = if (isSel) Color.White else Color.White.copy(alpha = 0.45f),
                            topLeft = Offset(xStart, topY),
                            size = Size(blobW, blobH),
                            cornerRadius = CornerRadius(blobH * 0.48f, blobH * 0.48f),
                            style = Stroke(width = if (isSel) 2.2f else 1f)
                        )
                        // Authentic Melodyne pitch-trace curve inside harmony blob
                        if (seg.contourOffsets.size >= 3 && !seg.isMuted) {
                            val traceScale = (0.32f + editingHarmony.humanize.coerceIn(0f, 1f) * 0.45f)
                            val hTrace = Path()
                            seg.contourOffsets.forEachIndexed { pi, offsetSemi ->
                                val frac = if (seg.contourOffsets.size > 1) pi.toFloat() / (seg.contourOffsets.size - 1) else 0.5f
                                val px = xStart + 3f + frac * (blobW - 6f).coerceAtLeast(2f)
                                val py = (harmY - (offsetSemi * traceScale) * keyH).coerceIn(topY + 3f, topY + blobH - 3f)
                                if (pi == 0) hTrace.moveTo(px, py) else hTrace.lineTo(px, py)
                            }
                            drawPath(
                                path = hTrace,
                                color = if (isSel) Color.White else Color(0xCC0A0F17),
                                style = Stroke(width = if (isSel) 2.0f else 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        if (blobW >= 26f) {
                            val intSemi = (harmShift - seg.shiftSemitones).roundToInt()
                            val intLbl = if (blobW >= 54f) "${midiToNoteName(harmMidi)} ${if (intSemi >= 0) "+" else ""}$intSemi" else midiToNoteName(harmMidi)
                            labelPaint.color = Color(0xFF0A0F17).toArgb()
                            drawContext.canvas.nativeCanvas.drawText(
                                intLbl,
                                xStart + 4.dp.toPx(),
                                topY + blobH * 0.66f,
                                labelPaint
                            )
                        }
                        return@forEachIndexed
                    }

                    // Polyphonic preview: show active (non-muted, non-erased) harmony ghost pills while editing Lead!
                    if (previewHarmonies.isNotEmpty()) {
                        previewHarmonies.forEach { ph ->
                            if (!ph.isMuted && seg.id !in ph.mutedNoteIds) {
                                val hs = getHarmonyShiftFor(ph, seg)
                                val hy = (h - ((seg.detectedMidi + hs - minMidi) / span) * h).coerceIn(8f, h - 8f)
                                val pColor = harmonyTrackColor(ph.voiceType.isHigh)
                                drawRoundRect(
                                    color = pColor.copy(alpha = 0.24f),
                                    topLeft = Offset(xStart, (hy - 5f).coerceIn(4f, h - 12f)),
                                    size = Size(blobW, 10f),
                                    cornerRadius = CornerRadius(5f, 5f)
                                )
                            }
                        }
                    }

                    val origY = h - ((seg.detectedMidi - minMidi) / span) * h
                    val targY = (h - ((seg.targetMidi - minMidi) / span) * h).coerceIn(12f, h - 12f)
                    val shifted = abs(seg.shiftSemitones) > 0.04f
                    val nearest = settings.scale.nearestMidiNote(seg.targetMidi)
                    val offKey = !seg.isMuted && abs(seg.targetMidi - nearest) > 0.25f

                    if (shifted) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.30f),
                            start = Offset(xStart, origY),
                            end = Offset(xStart + blobW, origY),
                            strokeWidth = 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                        )
                        drawLine(
                            color = MelGold.copy(alpha = 0.72f),
                            start = Offset(xStart + blobW / 2f, origY),
                            end = Offset(xStart + blobW / 2f, targY),
                            strokeWidth = 1.8f
                        )
                    }

                    val blobTop = (targY - blobH / 2f).coerceIn(4f, h - blobH - 4f)
                    if (shifted) {
                        val ghostTop = (origY - blobH / 2f).coerceIn(4f, h - blobH - 4f)
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.22f),
                            topLeft = Offset(xStart, ghostTop),
                            size = Size(blobW, blobH),
                            cornerRadius = CornerRadius(blobH * 0.48f, blobH * 0.48f),
                            style = Stroke(
                                width = 1.2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))
                            )
                        )
                    }
                    val topColor = when {
                        seg.isMuted -> Color(0xFF28303D)
                        isSel -> MelAmberBright
                        offKey -> Color(0xFFFF7A6B)
                        shifted -> Color(0xFFF6A74F)
                        else -> MelAmber
                    }
                    val botColor = when {
                        seg.isMuted -> Color(0xFF151B24)
                        isSel -> MelAmberDeep
                        offKey -> Color(0xFFC43D32)
                        shifted -> Color(0xFFB35E14)
                        else -> Color(0xFFC66B18)
                    }

                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(topColor, botColor), startY = blobTop, endY = blobTop + blobH),
                        topLeft = Offset(xStart, blobTop),
                        size = Size(blobW, blobH),
                        cornerRadius = CornerRadius(blobH * 0.48f, blobH * 0.48f)
                    )
                    if (seg.isMuted && blobW >= 18f) {
                        val step = 9f
                        var sx = xStart + 4f
                        while (sx < xStart + blobW - 4f) {
                            drawLine(
                                color = MelTraceRed.copy(alpha = 0.35f),
                                start = Offset(sx, blobTop + blobH - 3f),
                                end = Offset((sx + 7f).coerceAtMost(xStart + blobW - 3f), blobTop + 3f),
                                strokeWidth = 1.1f
                            )
                            sx += step
                        }
                    }
                    drawRoundRect(
                        color = when {
                            isSel -> Color.White
                            seg.isMuted -> MelTraceRed.copy(alpha = 0.55f)
                            abs(seg.formantShift) > 0.2f -> MelTeal.copy(alpha = 0.85f)
                            else -> Color.White.copy(alpha = 0.36f)
                        },
                        topLeft = Offset(xStart, blobTop),
                        size = Size(blobW, blobH),
                        cornerRadius = CornerRadius(blobH * 0.48f, blobH * 0.48f),
                        style = Stroke(width = if (isSel) 2.3f else if (abs(seg.formantShift) > 0.2f) 1.7f else 1f)
                    )

                    // Real Melodyne wavy pitch-trace scaled by per-note driftAmount & vibratoScale!
                    if (!seg.isMuted) {
                        val effectiveDrift = max(seg.driftAmount, settings.pitchDriftSmooth * 0.55f).coerceIn(0f, 1f)
                        val effectiveVib = (seg.vibratoScale * settings.vibratoScale).coerceIn(0f, 2f)
                        val traceScale = (1f - effectiveDrift * 0.88f) * effectiveVib

                        val tracePath = Path()
                        val pts = if (seg.contourOffsets.size >= 3) {
                            seg.contourOffsets
                        } else {
                            listOf(0f, 0.14f * sin(idx * 1.7f), -0.10f * sin(idx * 2.1f), 0.12f * sin(idx * 1.3f), 0f)
                        }
                        pts.forEachIndexed { pi, offsetSemi ->
                            val frac = if (pts.size > 1) pi.toFloat() / (pts.size - 1) else 0.5f
                            val px = xStart + 3f + frac * (blobW - 6f).coerceAtLeast(2f)
                            val py = (targY - (offsetSemi * traceScale) * keyH).coerceIn(blobTop + 3f, blobTop + blobH - 3f)
                            if (pi == 0) tracePath.moveTo(px, py) else tracePath.lineTo(px, py)
                        }
                        drawPath(
                            path = tracePath,
                            color = if (isSel) Color.White else Color(0xFFFF2424),
                            style = Stroke(width = if (isSel) 2.2f else 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    } else {
                        // Diagonal mute slash indicator
                        drawLine(
                            color = MelTraceRed.copy(alpha = 0.7f),
                            start = Offset(xStart + 6f, blobTop + 4f),
                            end = Offset(xStart + blobW - 6f, blobTop + blobH - 4f),
                            strokeWidth = 1.6f
                        )
                    }

                    // Formant indicator dot on top rim when per-note formant is adjusted
                    if (abs(seg.formantShift) > 0.25f) {
                        drawCircle(
                            color = if (seg.formantShift > 0f) MelTeal else MelPurple,
                            radius = 3.dp.toPx(),
                            center = Offset(xStart + blobW - 6.dp.toPx(), blobTop + 5.dp.toPx())
                        )
                    }

                    if (blobW >= 28f) {
                        labelPaint.color = when {
                            seg.isMuted -> MelTraceRed.toArgb()
                            offKey -> Color.White.toArgb()
                            else -> Color(0xFF1F1202).toArgb()
                        }
                        val noteLbl = if (seg.isMuted) {
                            "Bisu"
                        } else if (blobW >= 62f) {
                            val devCt = ((seg.targetMidi - nearest) * 100f).roundToInt()
                            if (abs(devCt) <= 8) "${midiToNoteName(seg.targetMidi)} ✓"
                            else "${midiToNoteName(seg.targetMidi)} ${if (devCt > 0) "+" else ""}${devCt}¢"
                        } else {
                            midiToNoteName(seg.targetMidi)
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            noteLbl,
                            xStart + 4.dp.toPx(),
                            blobTop + blobH * 0.68f,
                            labelPaint
                        )
                    }
                }

                // Floating live Note + Cents readout pill above the currently selected blob
                segments.getOrNull(selectedSegIndex)?.let { sel ->
                    if (sel.isVoiced) {
                        val sx = (sel.startMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w + 2f
                        val ex = (sel.endMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w - 2f
                        val cx = ((sx + ex) * 0.5f).coerceIn(38f, (w - 38f).coerceAtLeast(38f))
                        val dispMidi = if (editingHarmony != null) {
                            sel.detectedMidi + getHarmonyShiftFor(editingHarmony, sel)
                        } else sel.targetMidi
                        val nearest = settings.scale.nearestMidiNote(dispMidi)
                        val ct = ((dispMidi - nearest) * 100f).roundToInt()
                        val ctStr = when {
                            sel.isMuted -> "MUTE"
                            ct == 0 -> "0¢"
                            ct > 0 -> "+$ct¢"
                            else -> "$ct¢"
                        }
                        val isHarmErased = editingHarmony != null && sel.id in editingHarmony.mutedNoteIds
                        val selMidMs = (sel.startMs + sel.endMs) / 2L
                        val selChord = if (hasChordStrip) detectedChords.firstOrNull { selMidMs in it.startMs..it.endMs } else null
                        val inChordTone = selChord != null && (((dispMidi.roundToInt() % 12) + 12) % 12) in selChord.chordPitchClasses
                        val chordSuffix = if (inChordTone && !sel.isMuted && !isHarmErased) " ♪" else ""
                        val badgeText = when {
                            isHarmErased -> "DIHAPUS"
                            sel.isMuted -> "MUTED"
                            isDraggingBlob && activeTool == MelodyneTool.DRIFT && editingHarmony == null ->
                                "Getar ${(sel.vibratoScale * 100f).roundToInt()}%"
                            isDraggingBlob && activeTool == MelodyneTool.FORMANT && editingHarmony == null ->
                                "Fmt ${if (sel.formantShift >= 0f) "+" else ""}${String.format(java.util.Locale.US, "%.1f", sel.formantShift)} st"
                            isDraggingBlob && activeTool == MelodyneTool.AMP && editingHarmony == null -> {
                                val dbVal = 20.0 * ln(sel.amplitudeGain.toDouble().coerceAtLeast(0.05)) / ln(10.0)
                                "Vol ${if (dbVal >= 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", dbVal)} dB"
                            }
                            isDraggingBlob && activeTool == MelodyneTool.TIMING ->
                                "↔ Geser Ketukan"
                            isDraggingBlob -> {
                                val hzVal = com.example.media.VocalPitchCorrectionEngine.midiToHz(dispMidi).roundToInt()
                                "↕ ${midiToNoteName(dispMidi)} $ctStr · ${hzVal}Hz$chordSuffix"
                            }
                            else -> "${midiToNoteName(dispMidi)} $ctStr$chordSuffix"
                        }
                        val targY = (h - ((dispMidi - minMidi) / span) * h).coerceIn(18f, h - 18f)
                        val extraW = (if (chordSuffix.isNotEmpty()) 14.dp.toPx() else 0f) +
                            (if (isDraggingBlob && activeTool != MelodyneTool.PITCH) 22.dp.toPx() else 0f) +
                            (if (isDraggingBlob && activeTool == MelodyneTool.PITCH) 36.dp.toPx() else 0f)
                        val pillW = (if (isDraggingBlob) 88.dp.toPx() else 68.dp.toPx()) + extraW
                        val pillH = if (isDraggingBlob) 22.dp.toPx() else 18.dp.toPx()
                        val placeBelow = targY < 46.dp.toPx()
                        val pillTop = if (placeBelow) (targY + 20.dp.toPx()).coerceAtMost(h - pillH - 2f) else (targY - 38.dp.toPx()).coerceAtLeast(2f)
                        val pillLeft = (cx - pillW * 0.5f).coerceIn(2f, (w - pillW - 2f).coerceAtLeast(2f))
                        val borderCol = when {
                            sel.isMuted || isHarmErased -> MelTraceRed
                            isDraggingBlob && activeTool == MelodyneTool.AMP -> MelAmberBright
                            isDraggingBlob && activeTool == MelodyneTool.FORMANT -> MelTeal
                            isDraggingBlob && activeTool == MelodyneTool.DRIFT -> MelTraceRed
                            isDraggingBlob && activeTool == MelodyneTool.TIMING -> MelPurple
                            inChordTone && isDraggingBlob -> MelPurple
                            isDraggingBlob -> MelAmberBright
                            inChordTone -> MelPurple.copy(alpha = 0.9f)
                            editingHarmony != null -> harmonyTrackColor(editingHarmony.voiceType.isHigh)
                            abs(ct) <= 10 -> MelTeal
                            else -> MelAmberBright
                        }
                        drawRoundRect(
                            color = Color(0xEE0B1018),
                            topLeft = Offset(pillLeft, pillTop),
                            size = Size(pillW, pillH),
                            cornerRadius = CornerRadius(pillH * 0.45f, pillH * 0.45f)
                        )
                        drawRoundRect(
                            color = borderCol,
                            topLeft = Offset(pillLeft, pillTop),
                            size = Size(pillW, pillH),
                            cornerRadius = CornerRadius(pillH * 0.45f, pillH * 0.45f),
                            style = Stroke(width = 1.4f)
                        )
                        val pillPaint = android.graphics.Paint().apply {
                            isAntiAlias = true
                            color = Color.White.toArgb()
                            textSize = 9.dp.toPx()
                            isFakeBoldText = true
                            textAlign = android.graphics.Paint.Align.CENTER
                            typeface = android.graphics.Typeface.MONOSPACE
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            badgeText,
                            pillLeft + pillW * 0.5f,
                            pillTop + pillH * 0.68f,
                            pillPaint
                        )
                    }
                }

                // Live Playhead line
                if (isPlaying || playheadMs > 0L) {
                    val px = (playheadMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                    drawLine(
                        color = if (isPlaying) Color.White else Color.White.copy(alpha = 0.6f),
                        start = Offset(px, 0f),
                        end = Offset(px, h),
                        strokeWidth = if (isPlaying) 2.5f else 1.5f
                    )
                }
            }

            // 3. Locked Karaoke Backing Track Waveform
            beatGrid?.let { g ->
                Canvas(
                    modifier = Modifier
                        .width(canvasWidthDp.dp)
                        .height(musicHeight)
                        .background(Color(0xFF120E22))
                        .pointerInput(totalMs) {
                            detectTapGestures { pos ->
                                if (size.width > 1) {
                                    val frac = (pos.x / size.width).coerceIn(0f, 1f)
                                    onSeekMs((frac * totalMs).toLong())
                                }
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    val mid = h * 0.5f
                    val shiftPx = -(activeOffsetMs.toFloat() / totalMs.toFloat()) * w
                    drawLine(MelPurple.copy(alpha = 0.35f), Offset(0f, 0f), Offset(w, 0f), strokeWidth = 1f)
                    if (g.musicWaveform.isNotEmpty()) {
                        val step = w / g.musicWaveform.size.toFloat()
                        g.musicWaveform.forEachIndexed { idx, amp ->
                            val x = idx * step + step * 0.5f + shiftPx
                            if (x in -step..(w + step)) {
                                val half = (amp * h * 0.42f).coerceAtLeast(1.5f)
                                drawLine(
                                    color = MelPurple.copy(alpha = 0.65f),
                                    start = Offset(x, mid - half),
                                    end = Offset(x, mid + half),
                                    strokeWidth = (step * 0.60f).coerceIn(1.5f, 4f)
                                )
                            }
                        }
                    }
                    segments.getOrNull(selectedSegIndex)?.let { sel ->
                        val sx = (sel.startMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                        val ex = (sel.endMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                        drawRect(
                            color = MelAmber.copy(alpha = 0.16f),
                            topLeft = Offset(sx, 0f),
                            size = Size((ex - sx).coerceAtLeast(6f), h)
                        )
                    }
                    g.beatTimesMs.forEachIndexed { bi, bm ->
                        val bx = ((bm - activeOffsetMs).toFloat() / totalMs.toFloat()) * w
                        if (bx in 0f..w) {
                            val isBar = bi % 4 == 0
                            drawLine(
                                MelTeal.copy(alpha = if (isBar) 0.80f else 0.35f),
                                Offset(bx, 0f),
                                Offset(bx, h),
                                strokeWidth = if (isBar) 2.2f else 1.1f
                            )
                        }
                    }
                    if (isPlaying || playheadMs > 0L) {
                        val px = (playheadMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                        drawLine(Color.White, Offset(px, 0f), Offset(px, h), strokeWidth = 2f)
                    }
                }
            }
        }
    }

    // 4. Interactive Song Overview Mini-Map Scrubber (entire song contour, off-key ticks, live viewport)
    if (showMiniMap) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(miniMapH)
                .background(Color(0xFF070C14))
                .pointerInput(totalMs) {
                    detectTapGestures { pos ->
                        if (size.width > 1) {
                            val frac = (pos.x / size.width).coerceIn(0f, 1f)
                            val targetMs = (frac * totalMs).toLong()
                            latestOnSeekMs(targetMs)
                            val maxScr = sharedScroll.maxValue
                            if (maxScr > 0) {
                                val targetPx = (frac * maxScr).roundToInt().coerceIn(0, maxScr)
                                miniMapScope.launch { sharedScroll.animateScrollTo(targetPx) }
                            }
                        }
                    }
                }
                .pointerInput(totalMs) {
                    detectHorizontalDragGestures { change, _ ->
                        if (size.width > 1) {
                            change.consume()
                            val frac = (change.position.x / size.width).coerceIn(0f, 1f)
                            latestOnSeekMs((frac * totalMs).toLong())
                            val maxScr = sharedScroll.maxValue
                            if (maxScr > 0) {
                                val targetPx = (frac * maxScr).roundToInt().coerceIn(0, maxScr)
                                miniMapScope.launch { sharedScroll.scrollTo(targetPx) }
                            }
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, 0f), Offset(w, 0f), strokeWidth = 1f)

            // Draw mini note ticks across the full vocal timeline
            segments.forEachIndexed { i, seg ->
                if (!seg.isVoiced) return@forEachIndexed
                val x0 = (seg.startMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                val x1 = (seg.endMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                val m = if (editingHarmony != null) seg.detectedMidi + getHarmonyShiftFor(editingHarmony, seg) else seg.targetMidi
                val ny = (h - ((m - minMidi) / span) * (h - 6f) - 3f).coerceIn(3f, h - 3f)
                val nearest = settings.scale.nearestMidiNote(seg.targetMidi)
                val offKey = !seg.isMuted && abs(seg.targetMidi - nearest) > 0.25f
                val edited = abs(seg.shiftSemitones) > 0.04f
                val col = when {
                    i == selectedSegIndex -> Color.White
                    seg.isMuted -> Color(0xFF475569)
                    editingHarmony != null -> harmonyTrackColor(editingHarmony.voiceType.isHigh)
                    offKey -> MelTraceRed
                    edited -> MelTeal
                    else -> MelAmber.copy(alpha = 0.78f)
                }
                drawLine(
                    color = col,
                    start = Offset(x0, ny),
                    end = Offset(max(x0 + 2f, x1), ny),
                    strokeWidth = if (i == selectedSegIndex) 3.4f else 2.2f,
                    cap = StrokeCap.Round
                )
            }

            // Viewport indicator box synced with sharedScroll
            val maxScr = sharedScroll.maxValue
            val vpRatio = if (maxScr > 0) (w / (w + maxScr)).coerceIn(0.08f, 1f) else 1f
            val vpW = (w * vpRatio).coerceAtLeast(18f)
            val vpLeft = if (maxScr > 0) {
                (sharedScroll.value.toFloat() / maxScr.toFloat()).coerceIn(0f, 1f) * (w - vpW)
            } else 0f
            drawRect(
                color = MelTeal.copy(alpha = 0.14f),
                topLeft = Offset(vpLeft, 1f),
                size = Size(vpW, h - 2f)
            )
            drawRect(
                color = MelTeal.copy(alpha = 0.72f),
                topLeft = Offset(vpLeft, 1f),
                size = Size(vpW, h - 2f),
                style = Stroke(width = 1.2f)
            )

            // Playhead needle
            if (isPlaying || playheadMs > 0L) {
                val px = (playheadMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                drawLine(Color.White, Offset(px, 0f), Offset(px, h), strokeWidth = 2f)
            }
        }
    }
    }
}

