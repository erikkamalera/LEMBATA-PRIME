package com.example.ui.screens.aimusic

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.media.AiMusicDspEngine
import com.example.media.MusicTheoryUtil
import com.example.media.PracticeLogEntry
import com.example.media.SetlistItem
import com.example.media.TunerReading
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AiMusicPracticeTab(
    activeTrackTitle: String,
    activeTrackUri: String,
    detectedBpm: Float,
    detectedKeyLabel: String,
    semitoneShift: Int,
    speedPercent: Int,
    practiceLogs: List<PracticeLogEntry>,
    setlist: List<SetlistItem>,
    onSavePracticeLog: (label: String, durationSec: Long, bpm: Float) -> Unit,
    onAddCurrentToSetlist: () -> Unit,
    onRemoveSetlistItem: (String) -> Unit,
    onLaunchLiveMode: () -> Unit,
    onShowMessage: (String) -> Unit,
    onMoveSetlistItem: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onLoadSetlistItem: (SetlistItem) -> Unit = {}
) {
    val context = LocalContext.current
    var tunerActive by remember { mutableStateOf(false) }
    var tunerMode by remember { mutableStateOf("Guitar") } // Guitar, Bass, Vocal
    var reading by remember { mutableStateOf<TunerReading?>(null) }
    var vocalMinMidi by remember { mutableIntStateOf(999) }
    var vocalMaxMidi by remember { mutableIntStateOf(0) }

    var selectedChord by remember { mutableStateOf(MusicTheoryUtil.CHORD_LIBRARY.first()) }
    var selectedScaleRoot by remember { mutableIntStateOf(0) }
    var selectedScaleIdx by remember { mutableIntStateOf(0) }

    var timerRunning by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableLongStateOf(0L) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            tunerActive = true
        } else {
            onShowMessage("Izin mikrofon diperlukan untuk Tuner & Vocal Range Finder.")
        }
    }

    LaunchedEffect(tunerActive, tunerMode) {
        if (!tunerActive) return@LaunchedEffect
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) {
            tunerActive = false
            return@LaunchedEffect
        }
        runMicTunerLoop(
            minHz = if (tunerMode == "Bass") 38f else 70f,
            maxHz = if (tunerMode == "Bass") 320f else 1050f,
            onReading = { r ->
                reading = r
                if (r != null && tunerMode == "Vocal" && r.confidence > 0.7f) {
                    val m = r.midiNote.roundToInt()
                    if (m in 36..84) {
                        if (m < vocalMinMidi) vocalMinMidi = m
                        if (m > vocalMaxMidi) vocalMaxMidi = m
                    }
                }
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose { tunerActive = false }
    }

    LaunchedEffect(timerRunning) {
        while (timerRunning) {
            delay(1000L)
            elapsedSec++
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Tuner & Vocal Range Finder
        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader(
                title = "Tuner Gitar/Bass & Vocal Range Finder",
                subtitle = "Deteksi nada real-time dari mikrofon menggunakan autocorrelation",
                accent = AiStudioColors.Cyan,
                badge = if (tunerActive) "LIVE MIC" else "OFF"
            )
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Guitar", "Bass", "Vocal").forEach { m ->
                    StudioPillButton(m, tunerMode == m, AiStudioColors.Cyan) { tunerMode = m }
                }
            }
            val tuningRef = when (tunerMode) {
                "Bass" -> MusicTheoryUtil.BASS_TUNING.joinToString(" • ") { it.first }
                "Guitar" -> MusicTheoryUtil.GUITAR_TUNING.joinToString(" • ") { it.first }
                else -> "Rentang vokal terdeteksi otomatis saat bernyanyi"
            }
            Text("Referensi: $tuningRef", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)

            Surface(
                color = MoisesPalette.Bg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        when {
                            reading == null -> MoisesPalette.Hairline
                            reading!!.isInTune -> MoisesPalette.Master
                            else -> MoisesPalette.Gold
                        },
                        RoundedCornerShape(14.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        reading?.fullNote ?: "--",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Black,
                        color = if (reading?.isInTune == true) MoisesPalette.Master else Color.White
                    )
                    val curReading = reading
                    if (curReading != null) {
                        val cOff = curReading.centsOff.roundToInt()
                        val tuneLabel = when {
                            curReading.isInTune -> "PAS • ${String.format(Locale.US, "%.1f", curReading.frequencyHz)} Hz"
                            cOff < 0 -> "Terlalu rendah $cOff ct • ${String.format(Locale.US, "%.1f", curReading.frequencyHz)} Hz"
                            else -> "Terlalu tinggi +$cOff ct • ${String.format(Locale.US, "%.1f", curReading.frequencyHz)} Hz"
                        }
                        Text(
                            text = tuneLabel,
                            color = if (curReading.isInTune) MoisesPalette.Master else MoisesPalette.Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = "Aktifkan mikrofon lalu bunyikan senar / nada vokal",
                            color = MoisesPalette.Muted,
                            fontSize = 10.5.sp
                        )
                    }
                    // Visual Cents Needle Meter (-50 .. 0 .. +50)
                    val centsFrac = ((reading?.centsOff ?: 0f) / 50f).coerceIn(-1f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(5.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(10.dp)
                                .background(MoisesPalette.Master.copy(alpha = 0.7f))
                        )
                        if (reading != null) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                val bias = ((centsFrac + 1f) * 0.5f).coerceIn(0.03f, 0.97f)
                                Spacer(Modifier.weight(bias))
                                Box(
                                    modifier = Modifier
                                        .width(8.dp)
                                        .height(10.dp)
                                        .background(
                                            if (reading!!.isInTune) MoisesPalette.Master else MoisesPalette.Gold,
                                            RoundedCornerShape(4.dp)
                                        )
                                )
                                Spacer(Modifier.weight((1f - bias).coerceAtLeast(0.01f)))
                            }
                        }
                    }
                    Text(
                        if (reading != null) {
                            "${String.format(Locale.US, "%.1f", reading!!.frequencyHz)} Hz • ${String.format(Locale.US, "%+.0f", reading!!.centsOff)} cents"
                        } else {
                            "Aktifkan mikrofon lalu petik senar / bernyanyi"
                        },
                        fontSize = 12.sp,
                        color = if (reading?.isInTune == true) MoisesPalette.Master else MoisesPalette.Bass
                    )
                    if (tunerMode == "Vocal" && vocalMaxMidi >= vocalMinMidi) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Rentang Vokal: ${MusicTheoryUtil.midiToNoteLabel(vocalMinMidi)} – ${MusicTheoryUtil.midiToNoteLabel(vocalMaxMidi)}",
                                color = MoisesPalette.Gold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            StudioPillButton("Reset", false, MoisesPalette.Muted) {
                                vocalMinMidi = 999
                                vocalMaxMidi = 0
                            }
                        }
                    }
                }
            }

            PremiumButton(
                text = if (tunerActive) "Matikan Tuner" else "Aktifkan Tuner Mikrofon",
                onClick = {
                    if (tunerActive) {
                        tunerActive = false
                    } else {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (granted) tunerActive = true else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                tier = if (tunerActive) PremiumButtonTier.DANGER else PremiumButtonTier.PRIMARY,
                leadingIcon = if (tunerActive) Icons.Default.Stop else Icons.Default.GraphicEq,
                accentColor = if (tunerActive) AiStudioColors.Red else AiStudioColors.Cyan,
                contentColor = if (tunerActive) Color.White else Color(0xFF040720),
                fontSize = 13.sp,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "ai_tuner_toggle_btn"
            )
        }

        // Chord Library + Diagrams
        StudioCard(accent = AiStudioColors.Magenta) {
            StudioSectionHeader("Chord Library (Gitar & Piano)", accent = AiStudioColors.Magenta, badge = selectedChord.name)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MusicTheoryUtil.CHORD_LIBRARY.forEach { ch ->
                    StudioPillButton(ch.name, selectedChord.name == ch.name, AiStudioColors.Magenta) { selectedChord = ch }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                GuitarChordCanvas(diagram = selectedChord, accent = AiStudioColors.Cyan)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${selectedChord.name} (${selectedChord.quality})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "Nada: ${selectedChord.pianoOffsets.joinToString(" – ") { MusicTheoryUtil.NOTE_NAMES[it % 12] }}",
                        color = AiStudioColors.Gold,
                        fontSize = 12.sp
                    )
                    PianoChordCanvas(activePitchClasses = selectedChord.pianoOffsets.map { it % 12 }.toSet(), accent = AiStudioColors.Magenta)
                }
            }
        }

        // Scale Library & Progressions
        StudioCard(accent = AiStudioColors.Gold) {
            StudioSectionHeader("Scale Library & Progresi Akor", accent = AiStudioColors.Gold)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MusicTheoryUtil.NOTE_NAMES.forEachIndexed { idx, n ->
                    StudioPillButton(n, selectedScaleRoot == idx, AiStudioColors.Gold) { selectedScaleRoot = idx }
                }
            }
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MusicTheoryUtil.SCALE_LIBRARY.forEachIndexed { idx, s ->
                    StudioPillButton(s.name, selectedScaleIdx == idx, AiStudioColors.Cyan) { selectedScaleIdx = idx }
                }
            }
            val scale = MusicTheoryUtil.SCALE_LIBRARY[selectedScaleIdx]
            Text(
                MusicTheoryUtil.scaleNotes(selectedScaleRoot, scale.intervals).joinToString("  •  "),
                color = AiStudioColors.Gold,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp
            )
            Text(scale.description, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
            Spacer(Modifier.height(4.dp))
            MusicTheoryUtil.COMMON_PROGRESSIONS.forEach { (title, prog) ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(title, color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
                    Text(prog, color = AiStudioColors.Cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }

        // Practice Timer & History
        StudioCard(accent = AiStudioColors.Green) {
            StudioSectionHeader("Practice Timer & Riwayat Latihan", accent = AiStudioColors.Green)
            val mins = elapsedSec / 60L
            val secs = elapsedSec % 60L
            Text(String.format(Locale.US, "%02d:%02d", mins, secs), fontSize = 28.sp, fontWeight = FontWeight.Black, color = AiStudioColors.Green)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = if (timerRunning) "Jeda" else "Mulai",
                    onClick = { timerRunning = !timerRunning },
                    tier = if (timerRunning) PremiumButtonTier.ACTION else PremiumButtonTier.SUCCESS,
                    leadingIcon = if (timerRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                    accentColor = if (timerRunning) AiStudioColors.Gold else AiStudioColors.Green,
                    contentColor = Color(0xFF040720),
                    fontSize = 12.5.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f)
                )
                PremiumButton(
                    text = "Simpan",
                    onClick = {
                        if (elapsedSec > 0L) {
                            onSavePracticeLog(activeTrackTitle.ifBlank { "Sesi Latihan" }, elapsedSec, detectedBpm)
                            elapsedSec = 0L
                            timerRunning = false
                        }
                    },
                    enabled = elapsedSec > 0L,
                    tier = PremiumButtonTier.SECONDARY,
                    leadingIcon = Icons.Default.Timer,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                )
                if (elapsedSec > 0L && !timerRunning) {
                    PremiumButton(
                        text = "Reset",
                        onClick = { elapsedSec = 0L },
                        tier = PremiumButtonTier.SECONDARY,
                        leadingIcon = Icons.Default.Refresh,
                        accentColor = AiStudioColors.Gold,
                        contentColor = AiStudioColors.Gold,
                        fontSize = 11.5.sp,
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        testTag = "ai_practice_timer_reset_btn"
                    )
                }
            }
            practiceLogs.take(5).forEach { log ->
                Text(
                    "• ${log.label} — ${log.durationSec / 60}m ${log.durationSec % 60}d (${log.bpm.roundToInt()} BPM)",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 11.sp
                )
            }
        }

        // Setlist Manager
        StudioCard(accent = AiStudioColors.Blue) {
            StudioSectionHeader("Setlist Manager (Latihan & Panggung)", accent = AiStudioColors.Blue, badge = "${setlist.size} lagu")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = "Tambah Lagu Aktif",
                    onClick = onAddCurrentToSetlist,
                    enabled = activeTrackUri.isNotBlank(),
                    tier = PremiumButtonTier.SECONDARY,
                    leadingIcon = Icons.Default.Add,
                    contentColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                )
                PremiumButton(
                    text = "Mode Panggung",
                    onClick = onLaunchLiveMode,
                    tier = PremiumButtonTier.PRIMARY,
                    accentColor = AiStudioColors.Blue,
                    contentColor = Color(0xFF040720),
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    testTag = "ai_practice_live_mode_btn"
                )
            }
            setlist.forEachIndexed { idx, item ->
                Surface(
                    onClick = { onLoadSetlistItem(item) },
                    color = MoisesPalette.RowBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${idx + 1}.", color = MoisesPalette.Gold, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(
                                "${item.bpm.roundToInt()} BPM • ${MusicTheoryUtil.transposeKeyLabel(item.keyLabel, item.semitoneShift)} • ${item.speedPercent}%",
                                color = MoisesPalette.Master,
                                fontSize = 10.sp
                            )
                        }
                        if (idx > 0) {
                            IconButton(onClick = { onMoveSetlistItem(idx, idx - 1) }) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Naikkan urutan", tint = Color.White.copy(alpha = 0.78f))
                            }
                        }
                        if (idx < setlist.lastIndex) {
                            IconButton(onClick = { onMoveSetlistItem(idx, idx + 1) }) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Turunkan urutan", tint = Color.White.copy(alpha = 0.78f))
                            }
                        }
                        IconButton(onClick = { onRemoveSetlistItem(item.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus setlist", tint = AiStudioColors.Red)
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
private suspend fun runMicTunerLoop(
    minHz: Float,
    maxHz: Float,
    onReading: (TunerReading?) -> Unit
) = withContext(Dispatchers.IO) {
    val sr = 44100
    val bufSize = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(4096)
    val recorder = runCatching {
        AudioRecord(MediaRecorder.AudioSource.MIC, sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize)
    }.getOrNull() ?: return@withContext
    val samples = ShortArray(2048)
    try {
        recorder.startRecording()
        while (isActive) {
            val read = recorder.read(samples, 0, samples.size)
            if (read >= 1024) {
                val res = AiMusicDspEngine.detectPitchHz(samples, read, sr, minHz, maxHz)
                withContext(Dispatchers.Main) { onReading(res) }
            }
            delay(65L)
        }
    } finally {
        runCatching { recorder.stop() }
        runCatching { recorder.release() }
        withContext(Dispatchers.Main) { onReading(null) }
    }
}
