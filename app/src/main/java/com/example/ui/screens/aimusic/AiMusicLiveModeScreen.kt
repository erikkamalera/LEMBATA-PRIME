package com.example.ui.screens.aimusic

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.ChordEvent
import com.example.media.LyricLine
import com.example.media.MusicTheoryUtil
import com.example.media.QuadStemChannelMix
import com.example.media.SetlistItem
import com.example.media.SongSection
import com.example.media.formatStudioTimecode
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun AiMusicLiveModeScreen(
    trackTitle: String,
    bpm: Float,
    keyLabel: String,
    semitoneShift: Int,
    speedPercent: Int,
    hasStems: Boolean,
    vocalsMix: QuadStemChannelMix,
    drumsMix: QuadStemChannelMix,
    bassMix: QuadStemChannelMix,
    otherMix: QuadStemChannelMix,
    isPlaying: Boolean,
    metronomeRunning: Boolean,
    setlist: List<SetlistItem>,
    onTogglePlay: () -> Unit,
    onToggleMetronome: () -> Unit,
    onUpdateStemMix: (QuadStemChannelMix, QuadStemChannelMix, QuadStemChannelMix, QuadStemChannelMix) -> Unit,
    onSelectSetlistItem: (SetlistItem) -> Unit,
    onBack: () -> Unit,
    beatsPerBar: Int = 4,
    currentPosMs: Long = 0L,
    durationMs: Long = 0L,
    chords: List<ChordEvent> = emptyList(),
    lyrics: List<LyricLine> = emptyList(),
    sections: List<SongSection> = emptyList(),
    onJumpSection: (SongSection) -> Unit = {},
    onShiftSemitone: (Int) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    // Keep screen awake during live performance
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var beatNum by remember { mutableIntStateOf(0) }
    var flashOn by remember { mutableStateOf(false) }
    var currentSetIdx by remember { mutableIntStateOf(0) }
    val safeBarLen = beatsPerBar.coerceIn(2, 8)

    LaunchedEffect(metronomeRunning, bpm, safeBarLen) {
        if (!metronomeRunning) {
            beatNum = 0; flashOn = false; return@LaunchedEffect
        }
        val period = MusicTheoryUtil.bpmToBeatMs(bpm)
        var b = 0
        while (true) {
            beatNum = (b % safeBarLen) + 1
            flashOn = true
            delay(90L)
            flashOn = false
            delay((period - 90L).coerceAtLeast(30L))
            b++
        }
    }

    val flashColor by animateColorAsState(
        targetValue = if (flashOn) {
            if (beatNum == 1) MoisesPalette.Gold else MoisesPalette.Master
        } else MoisesPalette.Surface,
        label = "live_beat_flash"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MoisesPalette.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("ai_live_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Keluar Mode Panggung", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("MODE PANGGUNG • ${formatStudioTimecode(currentPosMs)} / ${formatStudioTimecode(durationMs)}", fontSize = 10.sp, fontWeight = FontWeight.Black, color = MoisesPalette.Master, letterSpacing = 1.sp)
                Text(trackTitle.ifBlank { "Belum ada lagu" }, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (setlist.size > 1) {
                IconButton(
                    onClick = {
                        val prev = (currentSetIdx - 1 + setlist.size) % setlist.size
                        currentSetIdx = prev
                        onSelectSetlistItem(setlist[prev])
                    },
                    modifier = Modifier.testTag("ai_live_top_prev_btn")
                ) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Lagu sebelumnya", tint = Color.White)
                }
                IconButton(
                    onClick = {
                        val next = (currentSetIdx + 1) % setlist.size
                        currentSetIdx = next
                        onSelectSetlistItem(setlist[next])
                    },
                    modifier = Modifier.testTag("ai_live_top_next_btn")
                ) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Lagu berikutnya", tint = MoisesPalette.Gold)
                }
            }
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(flashColor)
                    .border(2.dp, if (beatNum == 1 && metronomeRunning) MoisesPalette.Gold else MoisesPalette.Master, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (beatNum > 0) "$beatNum" else "•",
                        color = if (flashOn) Color(0xFF041510) else Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 18.sp
                    )
                    Text(
                        "${bpm.roundToInt()}",
                        color = if (flashOn) Color(0xFF041510).copy(alpha = 0.78f) else MoisesPalette.Master,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 600.dp
            if (isWide) {
                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LiveTeleprompterPanel(chords, lyrics, sections, semitoneShift, currentPosMs, onJumpSection)
                        LiveTransportPanel(bpm, keyLabel, semitoneShift, speedPercent, isPlaying, metronomeRunning, onTogglePlay, onToggleMetronome, onShiftSemitone)
                    }
                    Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LiveStemMixerPanel(hasStems, vocalsMix, drumsMix, bassMix, otherMix, onUpdateStemMix)
                        LiveSetlistPanel(setlist, currentSetIdx) { idx, item ->
                            currentSetIdx = idx
                            onSelectSetlistItem(item)
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LiveTeleprompterPanel(chords, lyrics, sections, semitoneShift, currentPosMs, onJumpSection)
                    LiveTransportPanel(bpm, keyLabel, semitoneShift, speedPercent, isPlaying, metronomeRunning, onTogglePlay, onToggleMetronome, onShiftSemitone)
                    LiveStemMixerPanel(hasStems, vocalsMix, drumsMix, bassMix, otherMix, onUpdateStemMix)
                    LiveSetlistPanel(setlist, currentSetIdx) { idx, item ->
                        currentSetIdx = idx
                        onSelectSetlistItem(item)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTeleprompterPanel(
    chords: List<ChordEvent>,
    lyrics: List<LyricLine>,
    sections: List<SongSection>,
    semitoneShift: Int,
    currentPosMs: Long,
    onJumpSection: (SongSection) -> Unit
) {
    if (chords.isEmpty() && lyrics.isEmpty() && sections.isEmpty()) return

    Surface(
        color = MoisesPalette.Surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MoisesPalette.Vocals.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (chords.isNotEmpty()) {
                val activeIdx = chords.indexOfFirst { currentPosMs in it.startMs..it.endMs }
                    .let { if (it >= 0) it else chords.indexOfFirst { c -> c.startMs >= currentPosMs }.coerceAtLeast(0) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Text(
                        chords.getOrNull(activeIdx - 1)?.transposedLabel(semitoneShift) ?: "—",
                        color = MoisesPalette.Muted,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = MoisesPalette.Vocals.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.border(1.5.dp, MoisesPalette.Vocals, RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            chords.getOrNull(activeIdx)?.transposedLabel(semitoneShift) ?: "—",
                            color = Color.White,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("SELANJUTNYA", color = MoisesPalette.Muted.copy(alpha = 0.7f), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Text(
                            chords.getOrNull(activeIdx + 1)?.transposedLabel(semitoneShift) ?: "—",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (lyrics.isNotEmpty()) {
                val sortedLyrics = remember(lyrics) { lyrics.sortedBy { it.startMs } }
                val lIdx = sortedLyrics.indexOfLast { currentPosMs >= it.startMs }.coerceAtLeast(0)
                val curLine = sortedLyrics.getOrNull(lIdx)
                val nextLine = sortedLyrics.getOrNull(lIdx + 1)
                if (curLine != null) {
                    Text(
                        curLine.text,
                        color = MoisesPalette.Master,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        lineHeight = 24.sp
                    )
                }
                if (nextLine != null) {
                    Text(
                        nextLine.text,
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (sections.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sections.forEach { sec ->
                        val active = currentPosMs in sec.startMs..sec.endMs
                        StudioPillButton(sec.name, active, MoisesPalette.Master) { onJumpSection(sec) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTransportPanel(
    bpm: Float,
    keyLabel: String,
    semitoneShift: Int,
    speedPercent: Int,
    isPlaying: Boolean,
    metronomeRunning: Boolean,
    onTogglePlay: () -> Unit,
    onToggleMetronome: () -> Unit,
    onShiftSemitone: (Int) -> Unit
) {
    Surface(
        color = MoisesPalette.Surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, MoisesPalette.Hairline, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricChip("BPM", "${bpm.roundToInt()}", MoisesPalette.Bass, Modifier.weight(1f))
                MetricChip("KUNCI", MusicTheoryUtil.transposeKeyLabel(keyLabel, semitoneShift), MoisesPalette.Vocals, Modifier.weight(1f))
                MetricChip("LAJU", "$speedPercent%", MoisesPalette.Gold, Modifier.weight(1f))
            }
            // Live Key Stepper
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PremiumButton(
                    text = "Kunci -1",
                    onClick = { onShiftSemitone(-1) },
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    if (semitoneShift > 0) "+$semitoneShift st" else "$semitoneShift st",
                    color = MoisesPalette.Vocals,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp
                )
                PremiumButton(
                    text = "Kunci +1",
                    onClick = { onShiftSemitone(1) },
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PremiumButton(
                    text = if (isPlaying) "BERHENTI" else "PUTAR",
                    onClick = onTogglePlay,
                    tier = if (isPlaying) PremiumButtonTier.DANGER else PremiumButtonTier.PRIMARY,
                    leadingIcon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    accentColor = if (isPlaying) AiStudioColors.Red else MoisesPalette.Master,
                    contentColor = if (isPlaying) Color.White else Color(0xFF041510),
                    fontSize = 17.sp,
                    cornerRadius = 16.dp,
                    minHeight = 62.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ai_live_play_btn"
                )
                PremiumButton(
                    text = if (metronomeRunning) "KLIK AKTIF" else "KLIK MATI",
                    onClick = onToggleMetronome,
                    tier = if (metronomeRunning) PremiumButtonTier.PRIMARY else PremiumButtonTier.SECONDARY,
                    accentColor = if (metronomeRunning) MoisesPalette.Gold else MoisesPalette.RowBg,
                    contentColor = if (metronomeRunning) Color(0xFF1A1202) else Color.White,
                    fontSize = 15.sp,
                    cornerRadius = 16.dp,
                    minHeight = 62.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ai_live_metro_btn"
                )
            }
        }
    }
}

@Composable
private fun LiveStemMixerPanel(
    hasStems: Boolean,
    vocalsMix: QuadStemChannelMix,
    drumsMix: QuadStemChannelMix,
    bassMix: QuadStemChannelMix,
    otherMix: QuadStemChannelMix,
    onUpdateStemMix: (QuadStemChannelMix, QuadStemChannelMix, QuadStemChannelMix, QuadStemChannelMix) -> Unit
) {
    Surface(
        color = MoisesPalette.Surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, MoisesPalette.Hairline, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioSectionHeader("Pengatur Jalur Panggung", subtitle = "Layar tetap menyala otomatis selama tampil", accent = MoisesPalette.Master)
            if (!hasStems) {
                Text("Pisahkan jalur instrumen di tab Campur terlebih dahulu untuk mengatur volume secara langsung.", color = MoisesPalette.Muted, fontSize = 12.sp)
            } else {
                // Quick 1-Tap Stage Mix Presets
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioPillButton("Semua", false, MoisesPalette.Master) {
                        onUpdateStemMix(
                            vocalsMix.copy(gain = 1f, muted = false, solo = false),
                            drumsMix.copy(gain = 1f, muted = false, solo = false),
                            bassMix.copy(gain = 1f, muted = false, solo = false),
                            otherMix.copy(gain = 1f, muted = false, solo = false)
                        )
                    }
                    StudioPillButton("Karaoke", vocalsMix.muted, MoisesPalette.Vocals) {
                        onUpdateStemMix(vocalsMix.copy(muted = true, solo = false), drumsMix.copy(muted = false), bassMix.copy(muted = false), otherMix.copy(muted = false))
                    }
                    StudioPillButton("Vokal Saja", vocalsMix.solo, MoisesPalette.Vocals) {
                        onUpdateStemMix(vocalsMix.copy(muted = false, solo = true), drumsMix.copy(solo = false), bassMix.copy(solo = false), otherMix.copy(solo = false))
                    }
                    StudioPillButton("Tanpa Drum", drumsMix.muted, MoisesPalette.Drums) {
                        onUpdateStemMix(vocalsMix.copy(muted = false), drumsMix.copy(muted = true, solo = false), bassMix.copy(muted = false), otherMix.copy(muted = false))
                    }
                    StudioPillButton("Tanpa Bass", bassMix.muted, MoisesPalette.Bass) {
                        onUpdateStemMix(vocalsMix.copy(muted = false), drumsMix.copy(muted = false), bassMix.copy(muted = true, solo = false), otherMix.copy(muted = false))
                    }
                }
                StudioLabeledSlider("Vokal", "${(vocalsMix.gain * 100).toInt()}%", vocalsMix.gain, 0f..1.4f, MoisesPalette.Vocals,
                    { onUpdateStemMix(vocalsMix.copy(gain = it), drumsMix, bassMix, otherMix) })
                StudioLabeledSlider("Drum", "${(drumsMix.gain * 100).toInt()}%", drumsMix.gain, 0f..1.4f, MoisesPalette.Drums,
                    { onUpdateStemMix(vocalsMix, drumsMix.copy(gain = it), bassMix, otherMix) })
                StudioLabeledSlider("Bass", "${(bassMix.gain * 100).toInt()}%", bassMix.gain, 0f..1.4f, MoisesPalette.Bass,
                    { onUpdateStemMix(vocalsMix, drumsMix, bassMix.copy(gain = it), otherMix) })
                StudioLabeledSlider("Instrumen Lain", "${(otherMix.gain * 100).toInt()}%", otherMix.gain, 0f..1.4f, MoisesPalette.Other,
                    { onUpdateStemMix(vocalsMix, drumsMix, bassMix, otherMix.copy(gain = it)) })
            }
        }
    }
}

@Composable
private fun LiveSetlistPanel(
    setlist: List<SetlistItem>,
    currentIdx: Int,
    onPick: (Int, SetlistItem) -> Unit
) {
    Surface(
        color = MoisesPalette.Surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, MoisesPalette.Hairline, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("DAFTAR LAGU PANGGUNG (${setlist.size})", color = MoisesPalette.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                if (setlist.size > 1) {
                    Row {
                        IconButton(onClick = {
                            val prev = (currentIdx - 1 + setlist.size) % setlist.size
                            onPick(prev, setlist[prev])
                        }) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Lagu sebelumnya", tint = Color.White)
                        }
                        IconButton(onClick = {
                            val next = (currentIdx + 1) % setlist.size
                            onPick(next, setlist[next])
                        }) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Lagu berikutnya", tint = MoisesPalette.Gold)
                        }
                    }
                }
            }
            if (setlist.isEmpty()) {
                Text("Tambahkan lagu ke Daftar Lagu di tab Latihan.", color = MoisesPalette.Muted, fontSize = 12.sp)
            } else {
                setlist.forEachIndexed { idx, item ->
                    val active = idx == currentIdx
                    Surface(
                        onClick = { onPick(idx, item) },
                        color = if (active) MoisesPalette.Gold.copy(alpha = 0.2f) else MoisesPalette.RowBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, if (active) MoisesPalette.Gold else Color.Transparent, RoundedCornerShape(12.dp))
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${idx + 1}. ${item.title}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${item.bpm.roundToInt()} BPM • ${MusicTheoryUtil.transposeKeyLabel(item.keyLabel, item.semitoneShift)} • ${item.speedPercent}%",
                                    color = MoisesPalette.Master,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Icon(Icons.Default.SkipNext, contentDescription = "Muat lagu", tint = MoisesPalette.Gold)
                        }
                    }
                }
            }
        }
    }
}
