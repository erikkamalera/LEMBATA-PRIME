package com.example.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.JoinInner
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.BeatGridDivision
import com.example.media.BeatGridResult
import com.example.media.DetectedChordSpan
import com.example.media.PitchCorrectionSettings
import com.example.media.PitchNoteSegment
import com.example.media.VocalBeatDrift
import com.example.media.VocalHarmonyTrack
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import com.example.ui.components.premiumPressFx
import kotlin.math.abs

@Composable
internal fun MelodyneFullScreenOverlay(
    segments: List<PitchNoteSegment>,
    selectedSegIndex: Int,
    settings: PitchCorrectionSettings,
    editingHarmony: VocalHarmonyTrack?,
    harmonyTracks: List<VocalHarmonyTrack>,
    editingHarmonyId: String?,
    beatGrid: BeatGridResult?,
    beatDrifts: List<VocalBeatDrift>,
    beatDivision: BeatGridDivision,
    activeOffsetMs: Int,
    zoomLevel: Float,
    focusOctaveZoom: Boolean,
    playheadMs: Long,
    isPlaying: Boolean,
    isBusy: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    activeTool: MelodyneTool,
    sharedScroll: ScrollState,
    minMidi: Float,
    maxMidi: Float,
    detectedChords: List<DetectedChordSpan>,
    offKeyCount: Int,
    avgErrorCents: Int,
    getHarmonyShiftFor: (VocalHarmonyTrack, PitchNoteSegment) -> Float,
    onExit: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onTogglePlay: () -> Unit,
    onAuditionNote: () -> Unit,
    onSelectLead: () -> Unit,
    onSelectHarmony: (String) -> Unit,
    onZoomChange: (Float) -> Unit,
    onToggleFocusOctave: () -> Unit,
    onJumpOffKey: (Boolean) -> Unit,
    onRewind: () -> Unit,
    onSelectTool: (MelodyneTool) -> Unit,
    onToggleSnapGrid: () -> Unit,
    onOpenMacro: () -> Unit,
    onSettingsChange: (PitchCorrectionSettings) -> Unit,
    onUpdateSelectedNote: ((PitchNoteSegment) -> PitchNoteSegment) -> Unit,
    onSelectSegment: (Int) -> Unit,
    onPushUndo: () -> Unit,
    onShiftSelected: (Float) -> Unit,
    onDoubleTapSnap: (Int) -> Unit,
    onDragModVibrato: (Int, Float) -> Unit,
    onDragFormant: (Int, Float) -> Unit,
    onDragAmp: (Int, Float) -> Unit,
    onNudgeTiming: (Int) -> Unit,
    onSeekMs: (Long) -> Unit,
    onSplitSelected: () -> Unit,
    onMergeSelected: () -> Unit,
    onToggleHarmonyNoteMuted: (Int) -> Unit,
    onRestoreAllHarmonyNotes: () -> Unit,
    onSnapSelectedToBeat: () -> Unit,
    onSnapSelectedToScale: () -> Unit,
    followPlayhead: Boolean = true,
    onToggleFollowPlayhead: () -> Unit = {},
    onStepNote: (Boolean) -> Unit = {},
    onAuditionPianoKey: (Int) -> Unit = {},
    onSnapAllOffKey: () -> Unit = {}
) {
    val selectedSeg = segments.getOrNull(selectedSegIndex)
    val activeAccent = if (editingHarmony != null) harmonyTrackColor(editingHarmony.voiceType.isHigh) else MelAmber
    val selHudMidi = selectedSeg?.let { s ->
        if (editingHarmony != null) s.detectedMidi + getHarmonyShiftFor(editingHarmony, s)
        else s.targetMidi
    }
    val activeChordSpan = remember(detectedChords, selectedSeg?.startMs, selectedSeg?.endMs, playheadMs) {
        val tMs = selectedSeg?.let { (it.startMs + it.endMs) / 2L } ?: playheadMs
        detectedChords.firstOrNull { tMs in it.startMs..it.endMs }
    }
    val activeChordLabel = remember(activeChordSpan) {
        val ch = activeChordSpan ?: return@remember null
        val names = arrayOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
        val r = ((ch.rootPc % 12) + 12) % 12
        val t = (r + if (ch.isMinor) 3 else 4) % 12
        val f = (r + 7) % 12
        "${ch.label} • ${names[r]}-${names[t]}-${names[f]}"
    }
    val effMinMidi = remember(focusOctaveZoom, minMidi, maxMidi, selHudMidi) {
        if (focusOctaveZoom && selHudMidi != null) (selHudMidi - 6f).coerceIn(32f, 76f) else minMidi
    }
    val effMaxMidi = remember(focusOctaveZoom, effMinMidi, maxMidi, selHudMidi) {
        if (focusOctaveZoom && selHudMidi != null) (effMinMidi + 12f).coerceIn(effMinMidi + 10f, 88f) else maxMidi
    }
    val curShift = if (selectedSeg != null) {
        if (editingHarmony != null) getHarmonyShiftFor(editingHarmony, selectedSeg) else selectedSeg.shiftSemitones
    } else 0f

    Surface(
        color = Color(0xFF03061B),
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF03061B), Color(0xFF070F38), Color(0xFF03061B))))
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("melodyne_fullscreen_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // 1. Compact Full-Screen Header (Exit, Title/Chord, Undo/Redo, Audition, Play/Stop)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0A1444))
                    .border(0.85.dp, activeAccent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val exitInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onExit,
                    interactionSource = exitInt,
                    color = MelTeal.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 3.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .premiumPressFx(exitInt, RoundedCornerShape(8.dp), accentGlow = MelTeal, isDark = true)
                        .border(0.85.dp, MelTeal.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .testTag("melodyne_fullscreen_exit_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Default.FullscreenExit,
                            contentDescription = "Keluar layar penuh piano roll",
                            tint = MelTeal,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            "Tutup",
                            color = MelTeal,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = editingHarmony?.name ?: "Piano Roll Layar Penuh",
                            color = if (editingHarmony != null) activeAccent else MelAmberBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.2.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (activeChordLabel != null) {
                            Text(
                                text = "Akor $activeChordLabel",
                                color = Color(0xFFF3D4FF),
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MelPurple.copy(alpha = 0.28f))
                                    .border(0.6.dp, MelPurple.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "${settings.scale.label} • ±${avgErrorCents}ct • $offKeyCount fals",
                        color = if (offKeyCount > 0) MelTraceRed else MelTeal,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("melodyne_fs_undo_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Urungkan",
                        tint = if (canUndo) MelGold else Color.White.copy(alpha = 0.25f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.testTag("melodyne_fs_redo_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Ulangi",
                        tint = if (canRedo) MelTeal else Color.White.copy(alpha = 0.25f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onAuditionNote,
                    enabled = selectedSeg != null,
                    modifier = Modifier.testTag("melodyne_fs_audition_btn")
                ) {
                    Icon(
                        Icons.Default.MusicNote,
                        contentDescription = "Dengar nada terpilih",
                        tint = if (selectedSeg != null) MelAmberBright else Color.White.copy(alpha = 0.25f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onTogglePlay,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("melodyne_fs_play_btn")
                ) {
                    Icon(
                        if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Hentikan pratinjau" else "Putar pratinjau",
                        tint = if (isPlaying) MelTraceRed else MelTeal,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            // 2. Melodyne Tool Strip + Live Note Readout HUD
            MelodyneToolStrip(
                activeTool = activeTool,
                onSelectTool = onSelectTool
            )
            MelodyneNoteReadoutBar(
                seg = selectedSeg,
                editingHarmony = editingHarmony,
                activeMidi = selHudMidi,
                settings = settings,
                onToggleSnapGrid = onToggleSnapGrid,
                onOpenMacro = onOpenMacro,
                activeChordLabel = activeChordLabel
            )

            // 3. Zoom, Octave Focus, Off-Key Jump & Rewind Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val zMinusInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onZoomChange((zoomLevel - 0.5f).coerceIn(1f, 4f)) },
                    interactionSource = zMinusInt,
                    color = MelCardBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(zMinusInt, RoundedCornerShape(7.dp), accentGlow = MelAmber, isDark = true)
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(7.dp))
                        .testTag("melodyne_fs_zoom_minus_btn")
                ) {
                    Text("−", color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
                listOf(1f to "1×", 1.5f to "1.5×", 2f to "2×", 3f to "3×", 4f to "4×").forEach { (z, lbl) ->
                    val zSel = abs(zoomLevel - z) < 0.08f
                    val zInt = remember(lbl) { MutableInteractionSource() }
                    Surface(
                        onClick = { onZoomChange(z) },
                        interactionSource = zInt,
                        color = if (zSel) MelAmber else MelCardBg,
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(7.dp))
                            .premiumPressFx(zInt, RoundedCornerShape(7.dp), accentGlow = if (zSel) MelAmber else null, isDark = true)
                            .border(0.75.dp, if (zSel) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(7.dp))
                            .testTag("melodyne_fs_zoom_${lbl.replace("×", "x").replace(".", "_")}")
                    ) {
                        Text(
                            lbl,
                            color = if (zSel) Color(0xFF140D02) else Color.White.copy(alpha = 0.85f),
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
                val zPlusInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onZoomChange((zoomLevel + 0.5f).coerceIn(1f, 4f)) },
                    interactionSource = zPlusInt,
                    color = MelCardBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(zPlusInt, RoundedCornerShape(7.dp), accentGlow = MelAmber, isDark = true)
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(7.dp))
                        .testTag("melodyne_fs_zoom_plus_btn")
                ) {
                    Text("+", color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
                val fitInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        onZoomChange(1f)
                        if (focusOctaveZoom) onToggleFocusOctave()
                        onRewind()
                    },
                    interactionSource = fitInt,
                    color = MelCardBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(fitInt, RoundedCornerShape(7.dp), accentGlow = MelTeal, isDark = true)
                        .border(0.75.dp, MelTeal.copy(alpha = 0.38f), RoundedCornerShape(7.dp))
                        .testTag("melodyne_fs_fit_all_btn")
                ) {
                    Text(
                        "Pas Layar",
                        color = MelTeal,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
                val vInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onToggleFocusOctave,
                    interactionSource = vInt,
                    color = if (focusOctaveZoom) MelTeal.copy(alpha = 0.22f) else MelCardBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(vInt, RoundedCornerShape(7.dp), accentGlow = if (focusOctaveZoom) MelTeal else null, isDark = true)
                        .border(0.8.dp, if (focusOctaveZoom) MelTeal else Color.White.copy(alpha = 0.14f), RoundedCornerShape(7.dp))
                        .testTag("melodyne_fs_vertical_zoom_btn")
                ) {
                    Text(
                        if (focusOctaveZoom) "Fokus 1 Oktav ✓" else "Semua Nada",
                        color = if (focusOctaveZoom) MelTeal else Color.White.copy(alpha = 0.85f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
                val prevInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onJumpOffKey(false) },
                    interactionSource = prevInt,
                    color = MelCardBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(prevInt, RoundedCornerShape(7.dp), accentGlow = MelTraceRed, isDark = true)
                        .border(0.75.dp, if (offKeyCount > 0) MelTraceRed.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(7.dp))
                        .testTag("melodyne_fs_prev_offkey_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Nada fals sebelumnya", tint = MelTraceRed, modifier = Modifier.size(13.dp))
                        Text("Fals", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
                val nextInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onJumpOffKey(true) },
                    interactionSource = nextInt,
                    color = MelCardBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(nextInt, RoundedCornerShape(7.dp), accentGlow = MelTraceRed, isDark = true)
                        .border(0.75.dp, if (offKeyCount > 0) MelTraceRed.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(7.dp))
                        .testTag("melodyne_fs_next_offkey_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Fals", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Icon(Icons.Default.ChevronRight, contentDescription = "Nada fals berikutnya", tint = MelTraceRed, modifier = Modifier.size(13.dp))
                    }
                }
                val followInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onToggleFollowPlayhead,
                    interactionSource = followInt,
                    color = if (followPlayhead) MelGold.copy(alpha = 0.22f) else MelCardBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(followInt, RoundedCornerShape(7.dp), accentGlow = if (followPlayhead) MelGold else null, isDark = true)
                        .border(0.8.dp, if (followPlayhead) MelGold else Color.White.copy(alpha = 0.14f), RoundedCornerShape(7.dp))
                        .testTag("melodyne_fs_follow_playhead_btn")
                ) {
                    Text(
                        if (followPlayhead) "Ikuti ✓" else "Ikuti",
                        color = if (followPlayhead) MelGold else Color.White.copy(alpha = 0.85f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
                if (offKeyCount > 0) {
                    val snapAllInt = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onSnapAllOffKey,
                        interactionSource = snapAllInt,
                        color = MelTeal.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(7.dp))
                            .premiumPressFx(snapAllInt, RoundedCornerShape(7.dp), accentGlow = MelTeal, isDark = true)
                            .border(0.8.dp, MelTeal.copy(alpha = 0.7f), RoundedCornerShape(7.dp))
                            .testTag("melodyne_fs_snap_all_offkey_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = MelTeal, modifier = Modifier.size(12.dp))
                            Text("Pas Fals ($offKeyCount)", color = MelTeal, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                val rwInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onRewind,
                    interactionSource = rwInt,
                    color = MelCardBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(rwInt, RoundedCornerShape(7.dp), accentGlow = MelAmberBright, isDark = true)
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(7.dp))
                        .testTag("melodyne_fs_rewind_btn")
                ) {
                    Text(
                        "⏮ ${formatKaraokeTime(playheadMs)}",
                        color = MelAmberBright,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                    )
                }
            }

            // 4. Lead / Harmony Voice Switcher inside Full-Screen
            if (harmonyTracks.isNotEmpty()) {
                HarmonyTrackSwitcherBar(
                    harmonyTracks = harmonyTracks,
                    editingHarmonyId = editingHarmonyId,
                    onSelectLead = onSelectLead,
                    onSelectHarmony = onSelectHarmony
                )
            }

            // 5. Full-Height Interactive Melodyne Piano-Roll Canvas
            MelodyneEditorView(
                segments = segments,
                selectedSegIndex = selectedSegIndex,
                settings = settings,
                editingHarmony = editingHarmony,
                beatGrid = beatGrid,
                beatDrifts = beatDrifts,
                beatDivision = beatDivision,
                activeOffsetMs = activeOffsetMs,
                zoomLevel = zoomLevel,
                playheadMs = playheadMs,
                isPlaying = isPlaying,
                activeTool = activeTool,
                sharedScroll = sharedScroll,
                minMidi = effMinMidi,
                maxMidi = effMaxMidi,
                getHarmonyShiftFor = getHarmonyShiftFor,
                onSelectSegment = onSelectSegment,
                onPushUndo = onPushUndo,
                onShiftSelected = onShiftSelected,
                onDoubleTapSnap = onDoubleTapSnap,
                onDragModVibrato = onDragModVibrato,
                onDragFormant = onDragFormant,
                onDragAmp = onDragAmp,
                onNudgeTiming = onNudgeTiming,
                onSeekMs = onSeekMs,
                onToggleHarmonyNoteMuted = onToggleHarmonyNoteMuted,
                previewHarmonies = harmonyTracks,
                detectedChords = detectedChords,
                fillAvailableHeight = true,
                isFullScreen = true,
                onAuditionPianoKey = onAuditionPianoKey,
                onZoomChange = onZoomChange,
                modifier = Modifier.weight(1f)
            )

            // 6. Precision Manual Pitch Stepper Bar (always reachable with thumbs!)
            Surface(
                color = Color(0xFF060B32),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, activeAccent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val prevNoteInt = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { onStepNote(false) },
                        enabled = segments.isNotEmpty(),
                        interactionSource = prevNoteInt,
                        color = MelCardBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .premiumPressFx(prevNoteInt, RoundedCornerShape(8.dp), accentGlow = MelTeal, isDark = true)
                            .border(0.8.dp, MelTeal.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .testTag("melodyne_fs_prev_note_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Nada sebelumnya", tint = MelTeal, modifier = Modifier.size(18.dp))
                        }
                    }
                    val nextNoteInt = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { onStepNote(true) },
                        enabled = segments.isNotEmpty(),
                        interactionSource = nextNoteInt,
                        color = MelCardBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .premiumPressFx(nextNoteInt, RoundedCornerShape(8.dp), accentGlow = MelTeal, isDark = true)
                            .border(0.8.dp, MelTeal.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .testTag("melodyne_fs_next_note_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Nada berikutnya", tint = MelTeal, modifier = Modifier.size(18.dp))
                        }
                    }
                    val steps = listOf(
                        Triple("-1 st", -1f, "melodyne_fs_minus_1st"),
                        Triple("-10¢", -0.1f, "melodyne_fs_minus_10c"),
                        Triple("-5¢", -0.05f, "melodyne_fs_minus_5c"),
                        Triple("-1¢", -0.01f, "melodyne_fs_minus_1c"),
                        Triple("+1¢", 0.01f, "melodyne_fs_plus_1c"),
                        Triple("+5¢", 0.05f, "melodyne_fs_plus_5c"),
                        Triple("+10¢", 0.1f, "melodyne_fs_plus_10c"),
                        Triple("+1 st", 1f, "melodyne_fs_plus_1st")
                    )
                    steps.forEach { (lbl, delta, tag) ->
                        val sInt = remember(tag) { MutableInteractionSource() }
                        Surface(
                            onClick = {
                                if (selectedSeg != null) {
                                    onPushUndo()
                                    onShiftSelected(curShift + delta)
                                }
                            },
                            enabled = selectedSeg != null,
                            interactionSource = sInt,
                            color = MelCardBg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .premiumPressFx(sInt, RoundedCornerShape(8.dp), accentGlow = activeAccent, isDark = true)
                                .border(0.8.dp, activeAccent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                .testTag(tag)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    lbl,
                                    color = if (selectedSeg != null) MelAmberBright else MelMuted,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                    PremiumButton(
                        text = "Pas Kunci",
                        onClick = onSnapSelectedToScale,
                        enabled = selectedSeg != null,
                        tier = PremiumButtonTier.ACTION,
                        accentColor = MelTeal,
                        contentColor = Color.Black,
                        fontSize = 10.sp,
                        cornerRadius = 8.dp,
                        testTag = "melodyne_fs_snap_scale_btn"
                    )
                    val rstInt = remember { MutableInteractionSource() }
                    Surface(
                        onClick = {
                            if (selectedSeg != null) {
                                onPushUndo()
                                onShiftSelected(0f)
                            }
                        },
                        enabled = selectedSeg != null && abs(curShift) > 0.01f,
                        interactionSource = rstInt,
                        color = MelCardBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .premiumPressFx(rstInt, RoundedCornerShape(8.dp), accentGlow = MelTraceRed, isDark = true)
                            .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                            .testTag("melodyne_fs_reset_note_btn")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                        ) {
                            Text(
                                "0 st",
                                color = if (selectedSeg != null && abs(curShift) > 0.01f) MelTeal else MelMuted,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    val canSplit = selectedSeg != null && (selectedSeg.endMs - selectedSeg.startMs) >= 110L && editingHarmony == null
                    val splitInt = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onSplitSelected,
                        enabled = canSplit,
                        interactionSource = splitInt,
                        color = MelCardBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .premiumPressFx(splitInt, RoundedCornerShape(8.dp), accentGlow = MelAmber, isDark = true)
                            .border(0.75.dp, if (canSplit) MelAmber.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .testTag("melodyne_fs_split_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                        ) {
                            Icon(Icons.Default.CallSplit, contentDescription = "Potong nada", tint = if (canSplit) MelAmberBright else MelMuted, modifier = Modifier.size(13.dp))
                            Text("Potong", color = if (canSplit) MelAmberBright else MelMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    val canMerge = selectedSegIndex in 0 until segments.lastIndex && editingHarmony == null
                    val mergeInt = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onMergeSelected,
                        enabled = canMerge,
                        interactionSource = mergeInt,
                        color = MelCardBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .premiumPressFx(mergeInt, RoundedCornerShape(8.dp), accentGlow = MelTeal, isDark = true)
                            .border(0.75.dp, if (canMerge) MelTeal.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .testTag("melodyne_fs_merge_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                        ) {
                            Icon(Icons.Default.JoinInner, contentDescription = "Gabung nada", tint = if (canMerge) MelTeal else MelMuted, modifier = Modifier.size(13.dp))
                            Text("Gabung", color = if (canMerge) MelTeal else MelMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    val isSelectedMuted = if (editingHarmony != null && selectedSeg != null) {
                        selectedSeg.id in editingHarmony.mutedNoteIds
                    } else {
                        selectedSeg?.isMuted == true
                    }
                    val muteInt = remember { MutableInteractionSource() }
                    Surface(
                        onClick = {
                            if (selectedSeg == null) return@Surface
                            if (editingHarmony != null) {
                                onToggleHarmonyNoteMuted(selectedSeg.id)
                            } else {
                                onPushUndo()
                                onUpdateSelectedNote { it.copy(isMuted = !it.isMuted) }
                            }
                        },
                        enabled = selectedSeg != null,
                        interactionSource = muteInt,
                        color = if (isSelectedMuted) MelTraceRed.copy(alpha = 0.24f) else MelCardBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .premiumPressFx(muteInt, RoundedCornerShape(8.dp), accentGlow = MelTraceRed, isDark = true)
                            .border(0.75.dp, if (isSelectedMuted) MelTraceRed else Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                            .testTag("melodyne_fs_mute_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                if (isSelectedMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                contentDescription = if (isSelectedMuted) "Bunyikan nada" else "Bisukan nada",
                                tint = if (isSelectedMuted) MelTraceRed else Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                if (isSelectedMuted) "Bunyi" else "Bisu",
                                color = if (isSelectedMuted) MelTraceRed else Color.White,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 7. Compact Contextual Tool Controls when using non-Pitch tools (Drift/Formant/Amp/Timing/Split/Erase)
            if (activeTool != MelodyneTool.PITCH) {
                MelodyneMacroControls(
                    activeTool = activeTool,
                    settings = settings,
                    selectedSeg = selectedSeg,
                    editingHarmony = editingHarmony,
                    canMergeNext = selectedSegIndex in 0 until segments.lastIndex,
                    onSettingsChange = onSettingsChange,
                    onUpdateSelectedNote = onUpdateSelectedNote,
                    onSplitSelected = onSplitSelected,
                    onMergeSelected = onMergeSelected,
                    onToggleHarmonyNoteMuted = onToggleHarmonyNoteMuted,
                    onRestoreAllHarmonyNotes = onRestoreAllHarmonyNotes,
                    onNudgeTiming = onNudgeTiming,
                    onSnapToBeat = onSnapSelectedToBeat,
                    canSnapToBeat = beatGrid != null && beatDrifts.isNotEmpty()
                )
            }
        }
    }
}
