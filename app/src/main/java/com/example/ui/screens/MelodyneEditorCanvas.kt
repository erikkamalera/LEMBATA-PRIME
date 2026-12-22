package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.BeatGridDivision
import com.example.media.BeatGridResult
import com.example.media.PitchCorrectionSettings
import com.example.media.PitchNoteSegment
import com.example.media.VocalBeatDrift
import com.example.media.VocalHarmonyTrack
import com.example.media.midiToHz
import com.example.media.midiToNoteName
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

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
    PITCH("Pitch", Icons.Default.Tune),
    DRIFT("Mod/Drift", Icons.Default.Waves),
    FORMANT("Formant", Icons.Default.LinearScale),
    AMP("Amp", Icons.Default.GraphicEq),
    TIMING("Timing", Icons.Default.OpenWith),
    SPLIT("Split/Join", Icons.Default.CallSplit)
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
            Surface(
                onClick = { onSelectTool(tool) },
                color = if (selected) MelAmber else Color(0xFF0F1C5E),
                shape = RoundedCornerShape(9.dp),
                modifier = Modifier
                    .height(48.dp)
                    .border(
                        width = if (selected) 0.dp else 0.6.dp,
                        color = if (selected) Color.Transparent else Color.White.copy(alpha = 0.06f),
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
    onOpenMacro: () -> Unit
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
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (seg.isMuted) "$note (MUTE)" else "$note  ${String.format("%.1f", hz)} Hz",
                            color = if (seg.isMuted) MelTraceRed else MelAmberBright,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                        if (editingHarmony == null) {
                            Text(
                                text = "Fmt ${fmtSign}${String.format("%.1f", seg.formantShift)}st • ${if (ampDb >= 0) "+" else ""}${String.format("%.1f", ampDb)}dB",
                                color = MelMuted,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = if (editingHarmony != null) "Mode Edit Harmony • Ketuk 2× blob untuk snap kunci"
                        else "Vib ${(seg.vibratoScale * 100).roundToInt()}% • Drift ${(seg.driftAmount * 100).roundToInt()}% • Ketuk 2× blob = Snap",
                        color = MelMuted.copy(alpha = 0.85f),
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                }
            } else {
                Text("Pilih blob nada di bawah untuk inspeksi Hz & formant.", color = MelMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = onToggleSnapGrid,
                    color = if (settings.snapToScaleGrid) MelTeal.copy(alpha = 0.18f) else MelCardBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .border(0.75.dp, if (settings.snapToScaleGrid) MelTeal.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(7.dp))
                        .minimumInteractiveComponentSize()
                        .testTag("melodyne_snap_grid_toggle")
                ) {
                    Text(
                        if (settings.snapToScaleGrid) "GRID ON" else "BEBAS",
                        color = if (settings.snapToScaleGrid) MelTeal else MelMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    onClick = onOpenMacro,
                    color = MelGold.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .border(0.75.dp, MelGold.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                        .minimumInteractiveComponentSize()
                        .testTag("melodyne_macro_btn")
                ) {
                    Text(
                        "Macro",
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
    onMergeSelected: () -> Unit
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
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Pitch Center (Pusat Nada)", color = MelAmberBright, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        Text("${(settings.strength * 100).roundToInt()}%", color = Color.White, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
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
                            if (selectedSeg != null && editingHarmony == null) "Pitch Drift (Blob #${selectedSeg.id + 1})" else "Pitch Drift Global",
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
                            if (selectedSeg != null && editingHarmony == null) "Pitch Modulation / Vibrato (Blob #${selectedSeg.id + 1})" else "Vibrato Global",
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
                            Text("Formant Blob #${selectedSeg.id + 1} (Tebal ↔ Cerah)", color = MelTeal, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            Text("${if (fmt >= 0) "+" else ""}${String.format("%.1f", fmt)} st", color = Color.White, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                        }
                        Slider(
                            value = fmt,
                            onValueChange = { v -> onUpdateSelectedNote { it.copy(formantShift = v) } },
                            valueRange = -6f..6f,
                            colors = SliderDefaults.colors(thumbColor = MelTeal, activeTrackColor = MelTeal, inactiveTrackColor = Color.White.copy(alpha = 0.14f))
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Jaga Formant Global & Glide (${(settings.smoothing * 100).roundToInt()}%)", color = MelGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                            if (selectedSeg != null) "Level Blob #${selectedSeg.id + 1}" else "Level Vokal",
                            color = MelAmberBright,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (muted) "MUTED" else "${if (db >= 0) "+" else ""}${String.format("%.1f", db)} dB",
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
                                        contentDescription = "Mute blob",
                                        tint = if (muted) MelTraceRed else Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(if (muted) "Unmute" else "Mute", color = if (muted) MelTraceRed else Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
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
                    Text(
                        "Mode Timing aktif: geser blob ke kiri/kanan langsung di kanvas atau pakai tombol -35ms / Pas Beat / +35ms untuk merapikan ketukan.",
                        color = MelPurple,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 5.dp)
                    )
                }
                MelodyneTool.SPLIT -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSplitSelected,
                            enabled = selectedSeg != null && (selectedSeg.endMs - selectedSeg.startMs) >= 110L && editingHarmony == null,
                            colors = ButtonDefaults.buttonColors(containerColor = MelAmber, contentColor = Color(0xFF140D02)),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("melodyne_split_blob_btn")
                        ) {
                            Icon(Icons.Default.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Pisah Blob", fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                        OutlinedButton(
                            onClick = onMergeSelected,
                            enabled = canMergeNext && editingHarmony == null,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("melodyne_merge_blob_btn")
                        ) {
                            Icon(Icons.Default.JoinInner, contentDescription = null, tint = MelTeal, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Gabung Berikutnya", color = MelTeal, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
    onApply: (pitchCenter: Float, pitchDrift: Float, vibratoScale: Float, snapAll: Boolean) -> Unit
) {
    var center by remember { mutableFloatStateOf(settings.strength) }
    var drift by remember { mutableFloatStateOf(settings.pitchDriftSmooth) }
    var vib by remember { mutableFloatStateOf(settings.vibratoScale) }
    var snapAll by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF091347),
        title = {
            Text(
                "Correct Pitch Macro",
                color = MelAmberBright,
                fontWeight = FontWeight.Black,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Ratakan pusat nada & drift goyangan secara presisi ala Melodyne pada tangga nada $scaleLabel.",
                    color = MelMuted,
                    fontSize = 11.5.sp
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Pitch Center", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("${(center * 100).roundToInt()}%", color = MelAmberBright, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
                Slider(
                    value = center,
                    onValueChange = { center = it },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = MelAmber, activeTrackColor = MelAmber)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Pitch Drift (Ratakan Goyangan)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("${(drift * 100).roundToInt()}%", color = MelTraceRed, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
                Slider(
                    value = drift,
                    onValueChange = { drift = it },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = MelTraceRed, activeTrackColor = MelTraceRed)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Vibrato / Modulation", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("${(vib * 100).roundToInt()}%", color = MelTeal, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
                Slider(
                    value = vib,
                    onValueChange = { vib = it },
                    valueRange = 0f..2f,
                    colors = SliderDefaults.colors(thumbColor = MelTeal, activeTrackColor = MelTeal)
                )
                FilterChip(
                    selected = snapAll,
                    onClick = { snapAll = !snapAll },
                    label = { Text(if (snapAll) "Snap Semua ke $scaleLabel" else "Pertahankan Posisi Nada", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MelTeal,
                        selectedLabelColor = Color.Black,
                        labelColor = Color.White
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(center, drift, vib, snapAll) },
                colors = ButtonDefaults.buttonColors(containerColor = MelAmber, contentColor = Color(0xFF140D02)),
                modifier = Modifier.testTag("melodyne_macro_apply_btn")
            ) {
                Text("Terapkan", fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MelMuted)
            }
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
    onSeekMs: (Long) -> Unit
) {
    val blockWidthDp = 44f * zoomLevel
    val canvasWidthDp = max(340f, segments.size * blockWidthDp)
    val span = (maxMidi - minMidi).coerceAtLeast(10f)
    val totalMs = segments.lastOrNull()?.endMs?.coerceAtLeast(1L) ?: 1L
    val rulerHeight = 26.dp
    val musicHeight = if (beatGrid != null) 42.dp else 0.dp
    val keyboardHeight = 266.dp
    val selectedNoteMidi = segments.getOrNull(selectedSegIndex)?.let { seg ->
        if (editingHarmony != null) seg.detectedMidi + getHarmonyShiftFor(editingHarmony, seg)
        else seg.targetMidi
    }?.roundToInt()

    val isBlackKey = { m: Int ->
        val pc = ((m % 12) + 12) % 12
        pc == 1 || pc == 3 || pc == 6 || pc == 8 || pc == 10
    }

    fun findSegmentAtX(xPx: Float, widthPx: Float): Int {
        if (segments.isEmpty() || widthPx <= 1f) return -1
        val timeMs = ((xPx / widthPx).coerceIn(0f, 1f) * totalMs).toLong()
        val exact = segments.indexOfFirst { timeMs in it.startMs..it.endMs }
        if (exact >= 0) return exact
        return segments.indices.minByOrNull { i ->
            val mid = (segments[i].startMs + segments[i].endMs) / 2L
            abs(mid - timeMs)
        } ?: 0
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rulerHeight + keyboardHeight + musicHeight)
            .clip(RoundedCornerShape(12.dp))
            .border(0.9.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
    ) {
        // Left authentic Piano Keyboard Sidebar (aligned 1:1 with pitch grid)
        Column(modifier = Modifier.width(46.dp).fillMaxHeight().background(Color(0xFF06090D))) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rulerHeight)
                    .background(Color(0xFF121822))
                    .border(0.5.dp, Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Text("KEY", color = MelGold, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.9.sp)
            }

            Canvas(modifier = Modifier.fillMaxWidth().height(keyboardHeight)) {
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
                    val isSelKey = selectedNoteMidi == m
                    val isC = pc == 0

                    val keyBg = when {
                        isSelKey -> MelAmber
                        black && inScale -> Color(0xFF1E293B)
                        black -> Color(0xFF10141C)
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
                    if (inScale && !isSelKey) {
                        drawCircle(
                            color = MelTeal,
                            radius = 2.dp.toPx(),
                            center = Offset(5.dp.toPx(), yCenter)
                        )
                    }
                    if (isC || isSelKey || (keyCount <= 18 && !black && keyH >= 14f)) {
                        textPaint.color = if (isSelKey || !black) Color(0xFF0C1118).toArgb() else Color.White.toArgb()
                        textPaint.isFakeBoldText = isC || isSelKey
                        val lbl = midiToNoteName(m.toFloat())
                        val textY = (yCenter + 3.dp.toPx()).coerceIn(9.dp.toPx(), h - 3.dp.toPx())
                        drawContext.canvas.nativeCanvas.drawText(lbl, w - 21.dp.toPx(), textY, textPaint)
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
                    Text("MUSIK", color = MelPurple, fontSize = 7.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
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

                val stepMs = if (zoomLevel >= 1.5f) 1000L else 2000L
                var tMs = 0L
                while (tMs <= totalMs) {
                    val x = (tMs.toFloat() / totalMs.toFloat()) * w
                    drawLine(Color.White.copy(alpha = 0.35f), Offset(x, h * 0.55f), Offset(x, h), strokeWidth = 1f)
                    val sec = tMs / 1000L
                    val lbl = String.format("%d:%02d", sec / 60L, sec % 60L)
                    drawContext.canvas.nativeCanvas.drawText(lbl, x + 3f, h * 0.52f, rulerPaint)
                    tMs += stepMs
                }

                beatGrid?.beatTimesMs?.forEachIndexed { bi, bm ->
                    if (bi % 4 == 0) {
                        val bx = ((bm - activeOffsetMs).toFloat() / totalMs.toFloat()) * w
                        if (bx in 0f..w) {
                            drawLine(MelTeal.copy(alpha = 0.85f), Offset(bx, 0f), Offset(bx, h), strokeWidth = 1.6f)
                            drawContext.canvas.nativeCanvas.drawText("B${bi / 4 + 1}", bx + 3f, h - 3f, barPaint)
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

            // 2. Main Melodyne Note-Blob Pitch Roll (actual proportional startMs..endMs geometry!)
            Canvas(
                modifier = Modifier
                    .width(canvasWidthDp.dp)
                    .height(keyboardHeight)
                    .pointerInput(segments, minMidi, maxMidi, editingHarmony?.id, activeTool, totalMs) {
                        detectTapGestures(
                            onTap = { pos ->
                                val idx = findSegmentAtX(pos.x, size.width.toFloat())
                                if (idx in segments.indices) {
                                    onSelectSegment(idx)
                                    onSeekMs(segments[idx].startMs)
                                }
                            },
                            onDoubleTap = { pos ->
                                val idx = findSegmentAtX(pos.x, size.width.toFloat())
                                if (idx in segments.indices) {
                                    onSelectSegment(idx)
                                    onDoubleTapSnap(idx)
                                }
                            }
                        )
                    }
                    .pointerInput(segments, minMidi, maxMidi, editingHarmony?.id, activeTool, settings.snapToScaleGrid, totalMs) {
                        var accumDragX = 0f
                        var draggingIdx = -1
                        var dragStartShift = 0f
                        var dragAccumY = 0f
                        detectDragGestures(
                            onDragStart = { start ->
                                accumDragX = 0f
                                dragAccumY = 0f
                                val idx = findSegmentAtX(start.x, size.width.toFloat())
                                if (idx in segments.indices) {
                                    draggingIdx = idx
                                    onPushUndo()
                                    onSelectSegment(idx)
                                    onSeekMs(segments[idx].startMs)
                                    dragStartShift = if (editingHarmony != null) {
                                        getHarmonyShiftFor(editingHarmony, segments[idx])
                                    } else {
                                        segments[idx].shiftSemitones
                                    }
                                } else {
                                    draggingIdx = -1
                                }
                            },
                            onDragEnd = { draggingIdx = -1 },
                            onDragCancel = { draggingIdx = -1 },
                            onDrag = { change, drag ->
                                change.consume()
                                val targetIdx = if (draggingIdx in segments.indices) draggingIdx else selectedSegIndex
                                if (targetIdx in segments.indices && size.height > 1) {
                                    val seg = segments[targetIdx]
                                    when (activeTool) {
                                        MelodyneTool.TIMING -> {
                                            accumDragX += drag.x
                                            if (abs(accumDragX) >= 42f) {
                                                val deltaMs = if (accumDragX > 0) 25 else -25
                                                accumDragX = 0f
                                                onNudgeTiming(deltaMs)
                                            }
                                        }
                                        MelodyneTool.DRIFT -> {
                                            if (editingHarmony == null) {
                                                val deltaVib = (-drag.y / size.height) * 2.4f
                                                onDragModVibrato(targetIdx, (seg.vibratoScale + deltaVib).coerceIn(0f, 2f))
                                            }
                                        }
                                        MelodyneTool.FORMANT -> {
                                            if (editingHarmony == null) {
                                                val deltaFmt = (-drag.y / size.height) * 10f
                                                onDragFormant(targetIdx, (seg.formantShift + deltaFmt).coerceIn(-6f, 6f))
                                            }
                                        }
                                        MelodyneTool.AMP -> {
                                            if (editingHarmony == null) {
                                                val deltaAmp = (-drag.y / size.height) * 2.2f
                                                onDragAmp(targetIdx, (seg.amplitudeGain + deltaAmp).coerceIn(0.25f, 2.0f))
                                            }
                                        }
                                        else -> {
                                            dragAccumY += drag.y
                                            val rawNewShift = dragStartShift + (-dragAccumY / size.height) * span
                                            val finalShift = if (settings.snapToScaleGrid && editingHarmony == null) {
                                                val desiredMidi = seg.detectedMidi + rawNewShift
                                                val snappedMidi = settings.scale.nearestMidiNote(desiredMidi)
                                                snappedMidi - seg.detectedMidi
                                            } else {
                                                rawNewShift
                                            }
                                            onShiftSelected(finalShift)
                                        }
                                    }
                                }
                            }
                        )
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

                // Selected note vertical spotlight
                segments.getOrNull(selectedSegIndex)?.let { sel ->
                    val sx = (sel.startMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                    val ex = (sel.endMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                    drawRect(
                        color = MelAmber.copy(alpha = 0.09f),
                        topLeft = Offset(sx, 0f),
                        size = Size((ex - sx).coerceAtLeast(8f), h)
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
                            color = hColor.copy(alpha = 0.42f),
                            start = Offset(xStart + blobW / 2f, leadY),
                            end = Offset(xStart + blobW / 2f, harmY),
                            strokeWidth = 1.4f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f))
                        )
                        val topY = (harmY - blobH / 2f).coerceIn(4f, h - blobH - 4f)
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
                        // Authentic Melodyne pitch-trace curve inside harmony blob (scaled by track humanize)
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
                        drawContext.canvas.nativeCanvas.drawText(
                            if (seg.isMuted) "MUTE" else midiToNoteName(seg.targetMidi),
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
                        val badgeText = if (sel.isMuted) "MUTED" else "${midiToNoteName(dispMidi)} $ctStr"
                        val targY = (h - ((dispMidi - minMidi) / span) * h).coerceIn(18f, h - 18f)
                        val pillW = 68.dp.toPx()
                        val pillH = 18.dp.toPx()
                        val placeBelow = targY < 46.dp.toPx()
                        val pillTop = if (placeBelow) (targY + 20.dp.toPx()).coerceAtMost(h - pillH - 2f) else (targY - 38.dp.toPx()).coerceAtLeast(2f)
                        val pillLeft = (cx - pillW * 0.5f).coerceIn(2f, (w - pillW - 2f).coerceAtLeast(2f))
                        val borderCol = when {
                            sel.isMuted -> MelTraceRed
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
}
