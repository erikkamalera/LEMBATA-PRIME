package com.example.ui.screens.aimusic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.AiMusicTab
import com.example.media.ChordEvent
import com.example.media.LyricLine
import com.example.media.MusicTheoryUtil
import com.example.media.SongSection
import com.example.media.formatStudioTimecode
import com.example.ui.components.premiumGlassSurface
import com.example.ui.components.premiumPressFx
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush

internal object MoisesPalette {
    val Bg = Color(0xFF0B0C10)
    val TopBar = Color(0xFF0F1117)
    val Surface = Color(0xFF161922)
    val RowBg = Color(0xFF1B1E29)
    val Hairline = Color(0xFF252938)
    val Master = Color(0xFF00E5B0)
    val Vocals = Color(0xFFC084FC)
    val Drums = Color(0xFFF59E0B)
    val Bass = Color(0xFF38BDF8)
    val Other = Color(0xFF22C55E)
    val Gold = Color(0xFFF5B942)
    val Muted = Color(0xFF9AA1B2)
}

@Composable
internal fun MoisesTopBar(
    activeTitle: String,
    keyLabel: String,
    semitoneShift: Int,
    bpm: Float,
    speedPercent: Int = 100,
    onBack: () -> Unit,
    onPickTrack: () -> Unit,
    onJumpAnalyzer: () -> Unit,
    onJumpTempo: () -> Unit,
    onImportAudio: () -> Unit,
    onOpenLiveMode: () -> Unit
) {
    val displayedKey = MusicTheoryUtil.transposeKeyLabel(keyLabel, semitoneShift)
    val effectiveBpm = (bpm * (speedPercent / 100f)).toInt().coerceAtLeast(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MoisesPalette.TopBar)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("ai_music_studio_back")
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onPickTrack)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                text = activeTitle.ifBlank { "Pilih lagu..." },
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val keyPillInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onJumpAnalyzer,
                    interactionSource = keyPillInt,
                    color = if (semitoneShift != 0) MoisesPalette.Vocals.copy(alpha = 0.2f) else MoisesPalette.RowBg,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .border(0.75.dp, if (semitoneShift != 0) MoisesPalette.Vocals.copy(alpha = 0.55f) else MoisesPalette.Master.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                        .premiumPressFx(keyPillInt, RoundedCornerShape(6.dp), accentGlow = if (semitoneShift != 0) MoisesPalette.Vocals else MoisesPalette.Master, isDark = true)
                        .testTag("ai_top_key_pill")
                ) {
                    Text(
                        text = if (displayedKey == "-") "Kunci —" else "Kunci $displayedKey",
                        color = if (semitoneShift != 0) MoisesPalette.Vocals else MoisesPalette.Master,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                val bpmPillInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onJumpTempo,
                    interactionSource = bpmPillInt,
                    color = if (speedPercent != 100) MoisesPalette.Drums.copy(alpha = 0.2f) else MoisesPalette.RowBg,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .border(0.75.dp, if (speedPercent != 100) MoisesPalette.Drums.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                        .premiumPressFx(bpmPillInt, RoundedCornerShape(6.dp), accentGlow = if (speedPercent != 100) MoisesPalette.Drums else null, isDark = true)
                        .testTag("ai_top_bpm_pill")
                ) {
                    Text(
                        text = "$effectiveBpm BPM",
                        color = if (speedPercent != 100) MoisesPalette.Drums else Color.White.copy(alpha = 0.88f),
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }
        val livePillInt = remember { MutableInteractionSource() }
        Surface(
            onClick = onOpenLiveMode,
            interactionSource = livePillInt,
            color = MoisesPalette.Master.copy(alpha = 0.14f),
            shape = RoundedCornerShape(9.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(9.dp))
                .border(0.8.dp, MoisesPalette.Master.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                .premiumPressFx(livePillInt, RoundedCornerShape(9.dp), accentGlow = MoisesPalette.Master, isDark = true)
                .testTag("ai_open_live_mode_icon")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.LiveTv, contentDescription = "Mode Panggung", tint = MoisesPalette.Master, modifier = Modifier.size(16.dp))
                Text("Panggung", color = MoisesPalette.Master, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        IconButton(
            onClick = onPickTrack,
            modifier = Modifier.testTag("ai_pick_track_btn")
        ) {
            Icon(Icons.Default.LibraryMusic, contentDescription = "Pustaka Lagu", tint = Color.White)
        }
        IconButton(
            onClick = onImportAudio,
            modifier = Modifier.testTag("ai_import_audio_btn")
        ) {
            Icon(Icons.Default.UploadFile, contentDescription = "Impor Audio", tint = MoisesPalette.Bass)
        }
    }
}

@Composable
internal fun MoisesWaveformStrip(
    waveform: FloatArray,
    playheadFraction: Float,
    currentPosMs: Long,
    durationMs: Long,
    metronomeRunning: Boolean,
    beatsPerBar: Int,
    currentBeatIndex: Int,
    hasStems: Boolean,
    loopEnabled: Boolean,
    loopStartFrac: Float,
    loopEndFrac: Float,
    chords: List<ChordEvent>,
    lyrics: List<LyricLine> = emptyList(),
    semitoneShift: Int,
    sections: List<SongSection>,
    onSeekFraction: (Float) -> Unit,
    onJumpSection: (SongSection) -> Unit,
    onClearLoop: () -> Unit = {},
    onSetLoopA: () -> Unit = {},
    onSetLoopB: () -> Unit = {},
    onSeekRelativeMs: (Long) -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MoisesPalette.Surface)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Live Transposed Chord Ticker (prev | ACTIVE | next)
        if (chords.isNotEmpty()) {
            val activeIdx = chords.indexOfFirst { currentPosMs in it.startMs..it.endMs }
                .let { if (it >= 0) it else chords.indexOfFirst { c -> c.startMs >= currentPosMs }.coerceAtLeast(0) }
            val prevChord = chords.getOrNull(activeIdx - 1)
            val nowChord = chords.getOrNull(activeIdx)
            val nextChord = chords.getOrNull(activeIdx + 1)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MoisesPalette.RowBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = prevChord?.transposedLabel(semitoneShift) ?: "—",
                    color = MoisesPalette.Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = MoisesPalette.Vocals.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.border(1.dp, MoisesPalette.Vocals.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                ) {
                    Text(
                        text = nowChord?.transposedLabel(semitoneShift) ?: "—",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = nextChord?.transposedLabel(semitoneShift) ?: "—",
                    color = MoisesPalette.Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                )
            }
        }

        // Live Synced Lyric Line Preview (dual Chords + Lyrics view)
        if (lyrics.isNotEmpty()) {
            val activeLyric = lyrics.sortedBy { it.startMs }.lastOrNull { currentPosMs >= it.startMs }
                ?: lyrics.minByOrNull { it.startMs }
            if (activeLyric != null) {
                Text(
                    text = activeLyric.text,
                    color = MoisesPalette.Master,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Interactive tap/drag-seekable Waveform (48.dp touch target)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (size.width > 0) {
                            onSeekFraction((offset.x / size.width.toFloat()).coerceIn(0f, 0.99f))
                        }
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        if (size.width > 0) {
                            onSeekFraction((change.position.x / size.width.toFloat()).coerceIn(0f, 0.99f))
                        }
                    }
                }
                .testTag("ai_waveform_scrubber"),
            contentAlignment = Alignment.Center
        ) {
            StudioWaveformCanvas(
                waveform = waveform,
                playheadFraction = playheadFraction,
                loopStartFrac = loopStartFrac,
                loopEndFrac = loopEndFrac,
                showLoopRange = loopEnabled,
                accent = if (hasStems) MoisesPalette.Master else MoisesPalette.Vocals,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            )
        }

        // Timecodes + Status + Live Count-in / Beat Dots
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatStudioTimecode(currentPosMs),
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )

            if (metronomeRunning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    repeat(beatsPerBar.coerceIn(2, 8)) { idx ->
                        val active = idx == (currentBeatIndex % beatsPerBar.coerceAtLeast(1))
                        val isDownbeat = idx == 0
                        Box(
                            modifier = Modifier
                                .size(if (active) 9.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        active && isDownbeat -> MoisesPalette.Gold
                                        active -> MoisesPalette.Master
                                        else -> Color.White.copy(alpha = 0.18f)
                                    }
                                )
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "${(currentBeatIndex % beatsPerBar.coerceAtLeast(1)) + 1}/$beatsPerBar",
                        color = MoisesPalette.Master,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Text(
                    text = when {
                        hasStems && loopEnabled -> "4 Jalur • Ulang Aktif"
                        hasStems -> "4 Jalur Siap"
                        loopEnabled -> "Ulang A–B Aktif"
                        else -> "Ketuk gelombang untuk lompat"
                    },
                    color = if (hasStems || loopEnabled) MoisesPalette.Master else MoisesPalette.Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = formatStudioTimecode(durationMs),
                color = MoisesPalette.Muted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        // Quick Moises-style Practice Controls: -5d | Set A | Set B | +5d + Song Section Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (durationMs > 0L) {
                val back5Int = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onSeekRelativeMs(-5000L) },
                    interactionSource = back5Int,
                    color = MoisesPalette.RowBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(back5Int, RoundedCornerShape(7.dp), accentGlow = null, isDark = true)
                        .border(0.8.dp, MoisesPalette.Hairline, RoundedCornerShape(7.dp))
                        .testTag("ai_seek_back_5s_btn")
                ) {
                    Text(
                        "-5d",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                val loopAInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onSetLoopA,
                    interactionSource = loopAInt,
                    color = if (loopEnabled) MoisesPalette.Gold.copy(alpha = 0.16f) else MoisesPalette.RowBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(loopAInt, RoundedCornerShape(7.dp), accentGlow = if (loopEnabled) MoisesPalette.Gold else null, isDark = true)
                        .border(0.8.dp, if (loopEnabled) MoisesPalette.Gold.copy(alpha = 0.65f) else MoisesPalette.Hairline, RoundedCornerShape(7.dp))
                        .testTag("ai_set_loop_a_btn")
                ) {
                    Text(
                        "A",
                        color = if (loopEnabled) MoisesPalette.Gold else Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                val loopBInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onSetLoopB,
                    interactionSource = loopBInt,
                    color = if (loopEnabled) MoisesPalette.Gold.copy(alpha = 0.16f) else MoisesPalette.RowBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(loopBInt, RoundedCornerShape(7.dp), accentGlow = if (loopEnabled) MoisesPalette.Gold else null, isDark = true)
                        .border(0.8.dp, if (loopEnabled) MoisesPalette.Gold.copy(alpha = 0.65f) else MoisesPalette.Hairline, RoundedCornerShape(7.dp))
                        .testTag("ai_set_loop_b_btn")
                ) {
                    Text(
                        "B",
                        color = if (loopEnabled) MoisesPalette.Gold else Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                val fwd5Int = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onSeekRelativeMs(5000L) },
                    interactionSource = fwd5Int,
                    color = MoisesPalette.RowBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(fwd5Int, RoundedCornerShape(7.dp), accentGlow = null, isDark = true)
                        .border(0.8.dp, MoisesPalette.Hairline, RoundedCornerShape(7.dp))
                        .testTag("ai_seek_fwd_5s_btn")
                ) {
                    Text(
                        "+5d",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            if (loopEnabled) {
                val loopRangeLabel = if (durationMs > 0L) {
                    "${formatStudioTimecode((loopStartFrac * durationMs).toLong())}–${formatStudioTimecode((loopEndFrac * durationMs).toLong())} ×"
                } else "× Ulang"
                val clearLoopInt = remember { MutableInteractionSource() }
                Surface(
                    onClick = onClearLoop,
                    interactionSource = clearLoopInt,
                    color = MoisesPalette.Gold.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(clearLoopInt, RoundedCornerShape(7.dp), accentGlow = MoisesPalette.Gold, isDark = true)
                        .border(1.dp, MoisesPalette.Gold, RoundedCornerShape(7.dp))
                        .testTag("ai_clear_loop_chip")
                ) {
                    Text(
                        text = loopRangeLabel,
                        color = MoisesPalette.Gold,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            sections.forEach { sec ->
                val isCurrent = currentPosMs in sec.startMs..sec.endMs
                val secChipInt = remember(sec.name, sec.startMs) { MutableInteractionSource() }
                Surface(
                    onClick = { onJumpSection(sec) },
                    interactionSource = secChipInt,
                    color = if (isCurrent) MoisesPalette.Master.copy(alpha = 0.2f) else MoisesPalette.RowBg,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .premiumPressFx(secChipInt, RoundedCornerShape(7.dp), accentGlow = if (isCurrent) MoisesPalette.Master else null, isDark = true)
                        .border(
                            1.dp,
                            if (isCurrent) MoisesPalette.Master else MoisesPalette.Hairline,
                            RoundedCornerShape(7.dp)
                        )
                ) {
                    Text(
                        text = sec.name,
                        color = if (isCurrent) MoisesPalette.Master else Color.White.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun MoisesBottomDeck(
    activeTab: AiMusicTab,
    isPlaying: Boolean,
    metronomeBpm: Float,
    metronomeRunning: Boolean,
    countInEnabled: Boolean = false,
    beatsPerBar: Int = 4,
    loopEnabled: Boolean,
    semitoneShift: Int,
    speedPercent: Int,
    onTogglePlay: () -> Unit,
    onToggleMetronome: () -> Unit,
    onToggleCountIn: () -> Unit = {},
    onToggleLoop: () -> Unit,
    onShiftSemitone: (Int) -> Unit,
    onResetSemitone: () -> Unit = {},
    onJumpTempo: () -> Unit,
    onOpenLiveMode: () -> Unit,
    onSelectTab: (AiMusicTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MoisesPalette.TopBar)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = MoisesPalette.Hairline, thickness = 0.8.dp)

        // Row 1: Quick Transport & BPM / Count-In / Key / Play / Speed / Loop Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            // Metronome BPM pill
            val metroInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = onToggleMetronome,
                interactionSource = metroInteraction,
                color = if (metronomeRunning) MoisesPalette.Master.copy(alpha = 0.18f) else MoisesPalette.RowBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .premiumPressFx(metroInteraction, RoundedCornerShape(10.dp), accentGlow = if (metronomeRunning) MoisesPalette.Master else null, isDark = true)
                    .border(
                        1.dp,
                        if (metronomeRunning) MoisesPalette.Master else MoisesPalette.Hairline,
                        RoundedCornerShape(10.dp)
                    )
                    .testTag("ai_quick_metronome_btn")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (metronomeRunning) MoisesPalette.Master else MoisesPalette.Muted)
                        )
                        Text(
                            text = "${metronomeBpm.toInt()}",
                            color = if (metronomeRunning) MoisesPalette.Master else Color.White,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "BPM",
                        color = if (metronomeRunning) MoisesPalette.Master.copy(alpha = 0.85f) else MoisesPalette.Muted,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Moises Count-In toggle pill (1-4)
            val countInInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = onToggleCountIn,
                interactionSource = countInInteraction,
                color = if (countInEnabled) MoisesPalette.Gold.copy(alpha = 0.18f) else MoisesPalette.RowBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .premiumPressFx(countInInteraction, RoundedCornerShape(10.dp), accentGlow = if (countInEnabled) MoisesPalette.Gold else null, isDark = true)
                    .border(
                        1.dp,
                        if (countInEnabled) MoisesPalette.Gold else MoisesPalette.Hairline,
                        RoundedCornerShape(10.dp)
                    )
                    .testTag("ai_quick_countin_btn")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = "1-$beatsPerBar",
                        color = if (countInEnabled) MoisesPalette.Gold else Color.White.copy(alpha = 0.82f),
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "Hitung",
                        color = if (countInEnabled) MoisesPalette.Gold.copy(alpha = 0.85f) else MoisesPalette.Muted,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Key / Semitone compact stepper
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MoisesPalette.RowBg)
                        .border(
                            1.dp,
                            if (semitoneShift != 0) MoisesPalette.Vocals.copy(alpha = 0.65f) else MoisesPalette.Hairline,
                            RoundedCornerShape(10.dp)
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(width = 28.dp, height = 32.dp)
                            .clickable { onShiftSemitone(-1) }
                            .testTag("ai_key_down_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("-", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = semitoneShift != 0, onClick = onResetSemitone)
                            .padding(horizontal = 4.dp, vertical = 5.dp)
                            .testTag("ai_key_reset_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (semitoneShift > 0) "+$semitoneShift" else "$semitoneShift",
                            color = if (semitoneShift == 0) Color.White else MoisesPalette.Vocals,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(width = 28.dp, height = 32.dp)
                            .clickable { onShiftSemitone(1) }
                            .testTag("ai_key_up_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = "Kunci",
                    color = if (semitoneShift != 0) MoisesPalette.Vocals else MoisesPalette.Muted,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Central big Play/Pause 3D Glass Orb
            val playInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .premiumPressFx(
                        interactionSource = playInteraction,
                        shape = CircleShape,
                        accentGlow = MoisesPalette.Master,
                        isDark = true
                    )
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF4CFFD1), MoisesPalette.Master, Color(0xFF00B389))
                        ),
                        CircleShape
                    )
                    .border(
                        1.2.dp,
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), MoisesPalette.Master)),
                        CircleShape
                    )
                    .clickable(interactionSource = playInteraction, indication = null, onClick = onTogglePlay)
                    .testTag("ai_mini_play_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Berhenti" else "Putar",
                    tint = Color(0xFF041510),
                    modifier = Modifier.size(28.dp)
                )
            }

            // Speed % quick pill
            val speedInt = remember { MutableInteractionSource() }
            Surface(
                onClick = onJumpTempo,
                interactionSource = speedInt,
                color = if (speedPercent != 100) MoisesPalette.Drums.copy(alpha = 0.16f) else MoisesPalette.RowBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .premiumPressFx(speedInt, RoundedCornerShape(10.dp), accentGlow = if (speedPercent != 100) MoisesPalette.Drums else null, isDark = true)
                    .border(
                        1.dp,
                        if (speedPercent != 100) MoisesPalette.Drums else MoisesPalette.Hairline,
                        RoundedCornerShape(10.dp)
                    )
                    .testTag("ai_speed_pill_btn")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = "$speedPercent%",
                        color = if (speedPercent != 100) MoisesPalette.Drums else Color.White,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Kecep.",
                        color = if (speedPercent != 100) MoisesPalette.Drums.copy(alpha = 0.85f) else MoisesPalette.Muted,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Quick Loop A-B toggle pill
            val loopInt = remember { MutableInteractionSource() }
            Surface(
                onClick = onToggleLoop,
                interactionSource = loopInt,
                color = if (loopEnabled) MoisesPalette.Gold.copy(alpha = 0.16f) else MoisesPalette.RowBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .premiumPressFx(loopInt, RoundedCornerShape(10.dp), accentGlow = if (loopEnabled) MoisesPalette.Gold else null, isDark = true)
                    .border(
                        1.dp,
                        if (loopEnabled) MoisesPalette.Gold else MoisesPalette.Hairline,
                        RoundedCornerShape(10.dp)
                    )
                    .testTag("ai_quick_loop_btn")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Icon(
                        Icons.Default.Loop,
                        contentDescription = if (loopEnabled) "Matikan Ulang" else "Aktifkan Ulang",
                        tint = if (loopEnabled) MoisesPalette.Gold else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Ulang",
                        color = if (loopEnabled) MoisesPalette.Gold else MoisesPalette.Muted,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        HorizontalDivider(color = MoisesPalette.Hairline.copy(alpha = 0.65f), thickness = 0.6.dp)

        // Row 2: Moises Bottom Icon + Label Navigation Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AiMusicTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val accent = when (tab) {
                    AiMusicTab.SEPARATOR -> MoisesPalette.Master
                    AiMusicTab.ANALYZER -> MoisesPalette.Bass
                    AiMusicTab.PITCH_TEMPO -> MoisesPalette.Drums
                    AiMusicTab.LYRICS -> MoisesPalette.Other
                    AiMusicTab.EDITOR_FX -> MoisesPalette.Vocals
                    AiMusicTab.PRACTICE -> MoisesPalette.Master
                    AiMusicTab.PROJECTS -> MoisesPalette.Bass
                }
                val tabInteraction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .widthIn(min = 58.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .premiumPressFx(tabInteraction, RoundedCornerShape(10.dp), accentGlow = if (selected) accent else null, isDark = true)
                        .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable(interactionSource = tabInteraction, indication = null) { onSelectTab(tab) }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("ai_tab_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = aiTabIcon(tab),
                        contentDescription = tab.title,
                        tint = if (selected) accent else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = aiTabShortLabel(tab),
                        color = if (selected) accent else Color.White.copy(alpha = 0.68f),
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun aiTabIcon(tab: AiMusicTab): ImageVector = when (tab) {
    AiMusicTab.SEPARATOR -> Icons.Default.Tune
    AiMusicTab.ANALYZER -> Icons.Default.Analytics
    AiMusicTab.PITCH_TEMPO -> Icons.Default.Speed
    AiMusicTab.LYRICS -> Icons.Default.Subtitles
    AiMusicTab.EDITOR_FX -> Icons.Default.Equalizer
    AiMusicTab.PRACTICE -> Icons.Default.MusicNote
    AiMusicTab.PROJECTS -> Icons.Default.Folder
}

private fun aiTabShortLabel(tab: AiMusicTab): String = when (tab) {
    AiMusicTab.SEPARATOR -> "Campur"
    AiMusicTab.ANALYZER -> "Akor"
    AiMusicTab.PITCH_TEMPO -> "Tempo"
    AiMusicTab.LYRICS -> "Lirik"
    AiMusicTab.EDITOR_FX -> "Ubah"
    AiMusicTab.PRACTICE -> "Latihan"
    AiMusicTab.PROJECTS -> "Proyek"
}
