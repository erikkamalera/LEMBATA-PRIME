package com.example.ui.screens.aimusic

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.MusicTheoryUtil
import com.example.media.QuadStemChannelMix
import com.example.media.SetlistItem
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
    onBack: () -> Unit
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

    LaunchedEffect(metronomeRunning, bpm) {
        if (!metronomeRunning) {
            beatNum = 0; flashOn = false; return@LaunchedEffect
        }
        val period = MusicTheoryUtil.bpmToBeatMs(bpm)
        var b = 0
        while (true) {
            beatNum = (b % 4) + 1
            flashOn = true
            delay(90L)
            flashOn = false
            delay((period - 90L).coerceAtLeast(30L))
            b++
        }
    }

    val flashColor by animateColorAsState(
        targetValue = if (flashOn) {
            if (beatNum == 1) AiStudioColors.Gold else AiStudioColors.Cyan
        } else Color(0xFF0A1448),
        label = "live_beat_flash"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF03051A), Color(0xFF07103B), Color(0xFF020412))))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("ai_live_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Keluar Live Mode", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("LIVE PERFORMANCE MODE", fontSize = 11.sp, fontWeight = FontWeight.Black, color = AiStudioColors.Gold, letterSpacing = 1.4.sp)
                Text(trackTitle.ifBlank { "Belum ada lagu" }, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
            }
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(flashColor)
                    .border(2.dp, AiStudioColors.Gold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(if (beatNum > 0) "$beatNum" else "•", color = if (flashOn) Color.Black else Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
        }

        Spacer(Modifier.height(10.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 600.dp
            if (isWide) {
                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LiveTransportPanel(bpm, keyLabel, semitoneShift, speedPercent, isPlaying, metronomeRunning, onTogglePlay, onToggleMetronome)
                        LiveSetlistPanel(setlist, currentSetIdx) { idx, item ->
                            currentSetIdx = idx
                            onSelectSetlistItem(item)
                        }
                    }
                    Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LiveStemMixerPanel(hasStems, vocalsMix, drumsMix, bassMix, otherMix, onUpdateStemMix)
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LiveTransportPanel(bpm, keyLabel, semitoneShift, speedPercent, isPlaying, metronomeRunning, onTogglePlay, onToggleMetronome)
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
private fun LiveTransportPanel(
    bpm: Float,
    keyLabel: String,
    semitoneShift: Int,
    speedPercent: Int,
    isPlaying: Boolean,
    metronomeRunning: Boolean,
    onTogglePlay: () -> Unit,
    onToggleMetronome: () -> Unit
) {
    StudioCard(accent = AiStudioColors.Gold) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricChip("BPM", "${bpm.roundToInt()}", AiStudioColors.Cyan, Modifier.weight(1f))
            MetricChip("KEY", MusicTheoryUtil.transposeKeyLabel(keyLabel, semitoneShift), AiStudioColors.Magenta, Modifier.weight(1f))
            MetricChip("SPEED", "$speedPercent%", AiStudioColors.Gold, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onTogglePlay,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPlaying) AiStudioColors.Red else AiStudioColors.Green,
                    contentColor = Color(0xFF040720)
                ),
                modifier = Modifier.weight(1f).height(64.dp).testTag("ai_live_play_btn")
            ) {
                Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isPlaying) "STOP" else "PLAY", fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
            Button(
                onClick = onToggleMetronome,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (metronomeRunning) AiStudioColors.Gold else AiStudioColors.Blue,
                    contentColor = Color(0xFF040720)
                ),
                modifier = Modifier.weight(1f).height(64.dp).testTag("ai_live_metro_btn")
            ) {
                Text(if (metronomeRunning) "METRO ON" else "METRO OFF", fontSize = 15.sp, fontWeight = FontWeight.Black)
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
    StudioCard(accent = AiStudioColors.Cyan) {
        StudioSectionHeader("Live Stem Faders", subtitle = "Layar tetap menyala otomatis selama tampil", accent = AiStudioColors.Cyan)
        if (!hasStems) {
            Text("Pisahkan stem di tab Stem terlebih dahulu untuk mengatur fader instrumen secara live.", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
        } else {
            StudioLabeledSlider("Vokal", "${(vocalsMix.gain * 100).toInt()}%", vocalsMix.gain, 0f..1.4f, AiStudioColors.Magenta,
                { onUpdateStemMix(vocalsMix.copy(gain = it), drumsMix, bassMix, otherMix) })
            StudioLabeledSlider("Drum", "${(drumsMix.gain * 100).toInt()}%", drumsMix.gain, 0f..1.4f, AiStudioColors.Gold,
                { onUpdateStemMix(vocalsMix, drumsMix.copy(gain = it), bassMix, otherMix) })
            StudioLabeledSlider("Bass", "${(bassMix.gain * 100).toInt()}%", bassMix.gain, 0f..1.4f, AiStudioColors.Blue,
                { onUpdateStemMix(vocalsMix, drumsMix, bassMix.copy(gain = it), otherMix) })
            StudioLabeledSlider("Instrumen Lain", "${(otherMix.gain * 100).toInt()}%", otherMix.gain, 0f..1.4f, AiStudioColors.Green,
                { onUpdateStemMix(vocalsMix, drumsMix, bassMix, otherMix.copy(gain = it)) })
        }
    }
}

@Composable
private fun LiveSetlistPanel(
    setlist: List<SetlistItem>,
    currentIdx: Int,
    onPick: (Int, SetlistItem) -> Unit
) {
    StudioCard(accent = AiStudioColors.Magenta) {
        StudioSectionHeader("Setlist Panggung", badge = "${setlist.size} lagu", accent = AiStudioColors.Magenta)
        if (setlist.isEmpty()) {
            Text("Tambahkan lagu ke Setlist di tab Latihan.", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
        } else {
            setlist.forEachIndexed { idx, item ->
                val active = idx == currentIdx
                Surface(
                    onClick = { onPick(idx, item) },
                    color = if (active) AiStudioColors.Magenta.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.05f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, if (active) AiStudioColors.Magenta else Color.Transparent, RoundedCornerShape(12.dp))
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${idx + 1}. ${item.title}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("${item.bpm.roundToInt()} BPM • ${item.keyLabel}", color = AiStudioColors.Cyan, fontSize = 11.sp)
                        }
                        Icon(Icons.Default.SkipNext, contentDescription = "Muat lagu", tint = AiStudioColors.Gold)
                    }
                }
            }
        }
    }
}
