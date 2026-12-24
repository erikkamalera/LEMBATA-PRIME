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
                Surface(
                    onClick = onJumpAnalyzer,
                    color = if (semitoneShift != 0) MoisesPalette.Vocals.copy(alpha = 0.2f) else MoisesPalette.RowBg,
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        text = if (displayedKey == "-") "Key —" else "Key $displayedKey",
                        color = if (semitoneShift != 0) MoisesPalette.Vocals else MoisesPalette.Master,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Surface(
                    onClick = onJumpTempo,
                    color = if (speedPercent != 100) MoisesPalette.Drums.copy(alpha = 0.2f) else MoisesPalette.RowBg,
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        text = "$effectiveBpm BPM",
                        color = if (speedPercent != 100) MoisesPalette.Drums else Color.White.copy(alpha = 0.88f),
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        IconButton(
            onClick = onOpenLiveMode,
            modifier = Modifier.testTag("ai_open_live_mode_icon")
        ) {
            Icon(Icons.Default.LiveTv, contentDescription = "Mode Panggung", tint = MoisesPalette.Master)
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
    onClearLoop: () -> Unit = {}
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
                        hasStems && loopEnabled -> "4-Stem • Loop Aktif"
                        hasStems -> "4-Stem Siap"
                        loopEnabled -> "Loop A-B Aktif"
                        else -> "Ketuk waveform untuk seek"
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

        // Smart Song Section Marker Pills (Intro / Verse / Chorus / Bridge / Outro)
        if (sections.isNotEmpty() || loopEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (loopEnabled) {
                    Surface(
                        onClick = onClearLoop,
                        color = MoisesPalette.Gold.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, MoisesPalette.Gold, RoundedCornerShape(7.dp))
                            .testTag("ai_clear_loop_chip")
                    ) {
                        Text(
                            text = "× Loop",
                            color = MoisesPalette.Gold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                sections.forEach { sec ->
                    val isCurrent = currentPosMs in sec.startMs..sec.endMs
                    Surface(
                        onClick = { onJumpSection(sec) },
                        color = if (isCurrent) MoisesPalette.Master.copy(alpha = 0.2f) else MoisesPalette.RowBg,
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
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
}

@Composable
internal fun MoisesBottomDeck(
    activeTab: AiMusicTab,
    isPlaying: Boolean,
    metronomeBpm: Float,
    metronomeRunning: Boolean,
    loopEnabled: Boolean,
    semitoneShift: Int,
    speedPercent: Int,
    onTogglePlay: () -> Unit,
    onToggleMetronome: () -> Unit,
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

        // Row 1: Quick Transport & BPM / Loop / Key / Play / Speed Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
        ) {
            // Metronome BPM pill
            Surface(
                onClick = onToggleMetronome,
                color = if (metronomeRunning) MoisesPalette.Master.copy(alpha = 0.18f) else MoisesPalette.RowBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(
                        1.dp,
                        if (metronomeRunning) MoisesPalette.Master else MoisesPalette.Hairline,
                        RoundedCornerShape(10.dp)
                    )
                    .testTag("ai_quick_metronome_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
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
            }

            // Key / Semitone compact stepper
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
                        .size(width = 28.dp, height = 34.dp)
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
                        .padding(horizontal = 4.dp, vertical = 6.dp)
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
                        .size(width = 28.dp, height = 34.dp)
                        .clickable { onShiftSemitone(1) }
                        .testTag("ai_key_up_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Central big Play/Pause button
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(MoisesPalette.Master)
                    .clickable(onClick = onTogglePlay)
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
            Surface(
                onClick = onJumpTempo,
                color = if (speedPercent != 100) MoisesPalette.Drums.copy(alpha = 0.16f) else MoisesPalette.RowBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(
                        1.dp,
                        if (speedPercent != 100) MoisesPalette.Drums else MoisesPalette.Hairline,
                        RoundedCornerShape(10.dp)
                    )
                    .testTag("ai_speed_pill_btn")
            ) {
                Text(
                    text = "$speedPercent%",
                    color = if (speedPercent != 100) MoisesPalette.Drums else Color.White,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }

            // Quick Loop A-B toggle pill
            IconButton(
                onClick = onToggleLoop,
                modifier = Modifier.testTag("ai_quick_loop_btn")
            ) {
                Icon(
                    Icons.Default.Loop,
                    contentDescription = if (loopEnabled) "Matikan Loop" else "Aktifkan Loop",
                    tint = if (loopEnabled) MoisesPalette.Gold else Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(20.dp)
                )
            }

            // Stage / Live Mode shortcut
            IconButton(
                onClick = onOpenLiveMode,
                modifier = Modifier.testTag("ai_deck_live_btn")
            ) {
                Icon(
                    Icons.Default.GraphicEq,
                    contentDescription = "Mode Panggung",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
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
                Column(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .widthIn(min = 58.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { onSelectTab(tab) }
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
    AiMusicTab.SEPARATOR -> "Mixer"
    AiMusicTab.ANALYZER -> "Chord"
    AiMusicTab.PITCH_TEMPO -> "Tempo"
    AiMusicTab.LYRICS -> "Lirik"
    AiMusicTab.EDITOR_FX -> "Editor"
    AiMusicTab.PRACTICE -> "Latihan"
    AiMusicTab.PROJECTS -> "Proyek"
}
