package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.MediaItemEntity
import com.example.media.StudioMetronome
import com.example.media.TempoAnalysisResult
import com.example.media.TempoDetectorEngine
import com.example.ui.theme.LocalLembataColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val DeckBg = Color(0xFF0A0F16)
private val RackBg = Color(0xFF131B26)
private val RackElevated = Color(0xFF1B2635)
private val TealPulse = Color(0xFF28D7B4)
private val AmberAccent = Color(0xFFFF9F43)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TempoDetectorScreen(
    audioTracks: List<MediaItemEntity>,
    initialTrack: MediaItemEntity?,
    onBack: () -> Unit,
    onSendBpmToStudio: (Float) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalLembataColors.current

    var selectedTitle by remember { mutableStateOf(initialTrack?.displayName ?: "") }
    var selectedUri by remember { mutableStateOf(initialTrack?.uri ?: "") }
    var isAnalyzing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var progressLabel by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<TempoAnalysisResult?>(null) }
    var activeBpm by remember { mutableFloatStateOf(120f) }
    var scaleMode by remember { mutableIntStateOf(0) } // -1 half, 0 base, 1 double
    var showPicker by remember { mutableStateOf(false) }
    var analysisJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val history = remember { mutableStateListOf<TempoAnalysisResult>() }

    // Tap tempo timestamps
    val tapTimes = remember { mutableStateListOf<Long>() }
    var tapBpm by remember { mutableFloatStateOf(0f) }

    // Live metronome preview
    val metronome = remember { StudioMetronome() }
    var metronomeRunning by remember { mutableStateOf(false) }
    var activeBeat by remember { mutableIntStateOf(-1) }

    DisposableEffect(Unit) {
        onDispose { metronome.stop() }
    }

    val runAnalysis: (String, String) -> Unit = { uri, title ->
        selectedUri = uri
        selectedTitle = title
        metronome.stop()
        metronomeRunning = false
        activeBeat = -1
        isAnalyzing = true
        progress = 0.02f
        progressLabel = "Memulai analisis DSP..."
        analysisJob?.cancel()
        analysisJob = scope.launch {
            val res = TempoDetectorEngine.analyze(context, uri, title) { p, label ->
                progress = p
                progressLabel = label
            }
            isAnalyzing = false
            analysisJob = null
            res.onSuccess { analysis ->
                result = analysis
                scaleMode = 0
                activeBpm = analysis.bpm
                history.removeAll { it.uri == analysis.uri }
                history.add(0, analysis)
                if (history.size > 5) history.removeAt(history.lastIndex)
                onShowMessage("BPM terdeteksi: ${formatBpm(analysis.bpm)} (${(analysis.confidence * 100).roundToInt()}% akurasi)")
            }.onFailure { err ->
                if (err.message != "Dibatalkan") {
                    onShowMessage(err.message ?: "Gagal mendeteksi tempo audio.")
                }
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            var name = "Audio Pilihan"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) name = c.getString(0) ?: name
            }
            runAnalysis(uri.toString(), name)
        }
    }

    val toggleMetronome: () -> Unit = {
        if (metronomeRunning) {
            metronome.stop()
            metronomeRunning = false
            activeBeat = -1
        } else {
            val target = if (result != null) activeBpm else if (tapBpm > 0f) tapBpm else 120f
            metronomeRunning = true
            metronome.start(scope, target) { b -> activeBeat = b }
        }
    }

    val onTapTempo: () -> Unit = {
        val now = System.currentTimeMillis()
        if (tapTimes.isNotEmpty() && now - tapTimes.last() > 2200L) {
            tapTimes.clear()
        }
        tapTimes.add(now)
        if (tapTimes.size > 8) tapTimes.removeAt(0)
        if (tapTimes.size >= 2) {
            val diffs = (1 until tapTimes.size).map { tapTimes[it] - tapTimes[it - 1] }
            val avg = diffs.average()
            if (avg > 180.0) {
                val computed = ((60_000.0 / avg) * 10.0).roundToInt() / 10f
                tapBpm = computed.coerceIn(40f, 220f)
                if (result == null) activeBpm = tapBpm
                if (metronomeRunning) metronome.setBpm(tapBpm)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF070C12), DeckBg, Color(0xFF0D1520)))
            )
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    metronome.stop()
                    onBack()
                },
                modifier = Modifier.testTag("tempo_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Deteksi Tempo Musik",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    "Comb-Filter Autocorrelation • Presisi 0.1 BPM",
                    style = MaterialTheme.typography.labelSmall,
                    color = TealPulse
                )
            }
            IconButton(
                onClick = { filePicker.launch(arrayOf("audio/*", "video/*")) },
                modifier = Modifier.testTag("tempo_pick_file_button")
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = "Pilih file dari HP", tint = ext.goldAccent)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Source selector card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = RackBg,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TealPulse.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AudioFile, contentDescription = null, tint = TealPulse)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (selectedTitle.isNotBlank()) selectedTitle else "Pilih Lagu atau Audio",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            result?.let { r ->
                                "Durasi ${formatMs(r.durationMs)} • Segmen ${formatMs(r.analyzedStartMs)}"
                            } ?: "Mendukung MP3, WAV, M4A, FLAC & Video",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                    Button(
                        onClick = { showPicker = true },
                        enabled = !isAnalyzing,
                        colors = ButtonDefaults.buttonColors(containerColor = TealPulse, contentColor = Color(0xFF041410)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("tempo_select_track_button")
                    ) {
                        Text("Pilih", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Progress banner when analyzing
            if (isAnalyzing) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = RackElevated,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = TealPulse)
                            Text(progressLabel, color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            OutlinedButton(
                                onClick = {
                                    analysisJob?.cancel()
                                    analysisJob = null
                                    isAnalyzing = false
                                    onShowMessage("Analisis BPM dibatalkan.")
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Batal", color = Color(0xFFFF6B6B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = TealPulse,
                            trackColor = Color.White.copy(alpha = 0.12f)
                        )
                    }
                }
            }

            // Recent Analysis History strip for instant tempo comparison
            if (history.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    history.forEach { h ->
                        val active = result?.uri == h.uri
                        Surface(
                            onClick = {
                                result = h
                                selectedUri = h.uri
                                selectedTitle = h.title
                                scaleMode = 0
                                activeBpm = h.bpm
                                if (metronomeRunning) metronome.setBpm(h.bpm)
                            },
                            color = if (active) TealPulse.copy(alpha = 0.2f) else RackBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    "${h.title.take(14)} • ${formatBpm(h.bpm)}",
                                    color = if (active) TealPulse else Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Hero BPM Display Deck
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, TealPulse.copy(alpha = if (result != null) 0.45f else 0.16f), RoundedCornerShape(24.dp)),
                color = RackBg,
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 4-beat LED indicators
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        for (b in 0..3) {
                            val lit = metronomeRunning && activeBeat == b
                            val color by animateColorAsState(
                                if (lit) (if (b == 0) AmberAccent else TealPulse) else Color.White.copy(alpha = 0.14f),
                                label = "beat_led"
                            )
                            val scale by animateFloatAsState(if (lit) 1.28f else 1f, spring(), label = "beat_scale")
                            Box(
                                modifier = Modifier
                                    .scale(scale)
                                    .size(if (b == 0) 14.dp else 11.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                        }
                    }

                    val displayedBpm = if (result != null) activeBpm else if (tapBpm > 0f) tapBpm else 0f
                    Text(
                        text = if (displayedBpm > 0f) formatBpm(displayedBpm) else "--.-",
                        fontSize = 64.sp,
                        fontWeight = FontWeight.Black,
                        color = if (displayedBpm > 0f) Color.White else Color.White.copy(alpha = 0.35f),
                        letterSpacing = (-1.5).sp
                    )
                    Text(
                        text = when {
                            result != null -> "${TempoDetectorEngine.classifyTempo(activeBpm)} • Akurasi ${(result!!.confidence * 100).roundToInt()}%"
                            tapBpm > 0f -> "Tempo Manual (Tap Tempo) • ${TempoDetectorEngine.classifyTempo(tapBpm)}"
                            else -> "Pilih lagu di atas untuk deteksi BPM otomatis akurat"
                        },
                        color = if (result != null) TealPulse else Color.White.copy(alpha = 0.65f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )

                    // Octave toggle: Half / Base / Double + Fine-tune ±0.5 BPM
                    if (result != null) {
                        val r = result!!
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                Triple(-1, "÷2 (${formatBpm(r.halfBpm)})", r.halfBpm),
                                Triple(0, "Asli (${formatBpm(r.bpm)})", r.bpm),
                                Triple(1, "×2 (${formatBpm(r.doubleBpm)})", r.doubleBpm)
                            ).forEach { (mode, label, value) ->
                                val selected = scaleMode == mode
                                Surface(
                                    onClick = {
                                        scaleMode = mode
                                        activeBpm = value.coerceIn(40f, 220f)
                                        if (metronomeRunning) metronome.setBpm(activeBpm)
                                    },
                                    color = if (selected) TealPulse else RackElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color(0xFF041410) else Color.White
                                        )
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = {
                                    activeBpm = (activeBpm - 0.5f).coerceAtLeast(40f)
                                    if (metronomeRunning) metronome.setBpm(activeBpm)
                                },
                                color = RackElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                    Text("−0.5 BPM", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Surface(
                                onClick = {
                                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    cm.setPrimaryClip(android.content.ClipData.newPlainText("BPM", formatBpm(activeBpm)))
                                    onShowMessage("BPM ${formatBpm(activeBpm)} disalin ke clipboard.")
                                },
                                color = TealPulse.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                    Text("Salin BPM", color = TealPulse, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Surface(
                                onClick = {
                                    activeBpm = (activeBpm + 0.5f).coerceAtMost(220f)
                                    if (metronomeRunning) metronome.setBpm(activeBpm)
                                },
                                color = RackElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                    Text("+0.5 BPM", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    if (displayedBpm > 0f) {
                        val beatMs = 60_000f / displayedBpm
                        val sixteenthMs = beatMs / 4f
                        val barSec = (beatMs * 4f) / 1000f
                        Surface(
                            color = RackElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("1 Beat", fontSize = 10.sp, color = Color.White.copy(alpha = 0.55f))
                                    Text("${beatMs.roundToInt()} ms", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TealPulse)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("1/16 Delay", fontSize = 10.sp, color = Color.White.copy(alpha = 0.55f))
                                    Text("${sixteenthMs.roundToInt()} ms", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AmberAccent)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("1 Bar (4/4)", fontSize = 10.sp, color = Color.White.copy(alpha = 0.55f))
                                    Text("${String.format("%.2f", barSec)} dtk", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    // Action Row: Metronome + Tap Tempo + Send to Audio Studio
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = toggleMetronome,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (metronomeRunning) Color(0xFFE5534B) else RackElevated,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(50.dp).testTag("tempo_metronome_button")
                        ) {
                            Icon(if (metronomeRunning) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (metronomeRunning) "Stop Klik" else "Metronom", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onTapTempo,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberAccent, contentColor = Color(0xFF1F1202)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(50.dp).testTag("tempo_tap_button")
                        ) {
                            Icon(Icons.Default.TouchApp, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Tap Tempo", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (displayedBpm > 0f) {
                        OutlinedButton(
                            onClick = {
                                metronome.stop()
                                metronomeRunning = false
                                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("BPM", formatBpm(displayedBpm)))
                                onSendBpmToStudio(displayedBpm)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("tempo_send_studio_button")
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = ext.goldAccent)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Salin ${formatBpm(displayedBpm)} BPM (Video Editor)",
                                color = ext.goldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Detailed analytics when available
            result?.let { r ->
                // Onset waveform with beat markers
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = RackBg,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Peta Transien & Grid Ketukan (10 Detik)",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0A1018))
                        ) {
                            val w = size.width
                            val h = size.height
                            val midY = h / 2f
                            // Beat grid vertical lines
                            r.beatMarkers.forEachIndexed { idx, frac ->
                                val x = frac * w
                                drawLine(
                                    color = if (idx % 4 == 0) AmberAccent.copy(alpha = 0.85f) else TealPulse.copy(alpha = 0.35f),
                                    start = Offset(x, 0f),
                                    end = Offset(x, h),
                                    strokeWidth = if (idx % 4 == 0) 2.5f else 1.2f
                                )
                            }
                            // Onset bars
                            val barW = w / r.onsetEnvelope.size
                            r.onsetEnvelope.forEachIndexed { i, v ->
                                val barH = v * (h * 0.80f)
                                drawRoundRect(
                                    color = TealPulse.copy(alpha = 0.85f),
                                    topLeft = Offset(i * barW + 1f, midY - barH / 2f),
                                    size = Size((barW - 2f).coerceAtLeast(2f), barH.coerceAtLeast(4f)),
                                    cornerRadius = CornerRadius(3f, 3f)
                                )
                            }
                        }
                    }
                }

                // BPM Confidence Histogram (60..190 BPM)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = RackBg,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Spektrum Korelasi Tempo (60–190 BPM)",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0A1018))
                        ) {
                            val w = size.width
                            val h = size.height
                            val path = Path()
                            r.bpmHistogram.forEachIndexed { idx, v ->
                                val x = idx.toFloat() / (r.bpmHistogram.size - 1) * w
                                val y = h - 8f - v * (h - 18f)
                                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(path, color = AmberAccent, style = Stroke(width = 3f, cap = StrokeCap.Round))
                            val peakX = ((r.bpm - 60f) / 130f).coerceIn(0f, 1f) * w
                            drawLine(TealPulse, Offset(peakX, 0f), Offset(peakX, h), strokeWidth = 2.5f)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            listOf("60", "90", "120", "150", "190").forEach { lbl ->
                                Text(lbl, fontSize = 11.sp, color = Color.White.copy(alpha = 0.55f))
                            }
                        }
                    }
                }

                // Summary stat tiles
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TempoStatCard("Energi", r.energyLevel, Modifier.weight(1f))
                    TempoStatCard("Est. Beat", "${r.beatCountEstimate}", Modifier.weight(1f))
                    TempoStatCard("Channel", if (r.isStereo) "Stereo" else "Mono", Modifier.weight(1f))
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showPicker) {
        ModalBottomSheet(
            onDismissRequest = { showPicker = false },
            containerColor = RackBg
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Pilih Lagu dari Perangkat", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Surface(
                        onClick = {
                            showPicker = false
                            filePicker.launch(arrayOf("audio/*", "video/*"))
                        },
                        color = TealPulse.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = TealPulse, modifier = Modifier.size(18.dp))
                            Text("File Lain", color = TealPulse, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }
                }

                if (audioTracks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                        Text("Belum ada lagu terindeks. Ketuk 'File Lain' untuk memilih dari penyimpanan.", color = Color.White.copy(alpha = 0.65f))
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(360.dp)) {
                        items(audioTracks, key = { it.uri }) { tr ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showPicker = false
                                        runAnalysis(tr.uri, tr.displayName)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = TealPulse)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tr.displayName, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${tr.artist ?: "Unknown"} • ${formatMs(tr.durationMs)}",
                                        color = Color.White.copy(alpha = 0.55f),
                                        fontSize = 11.sp
                                    )
                                }
                                if (tr.uri == selectedUri) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Dipilih", tint = TealPulse)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun TempoStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = RackElevated, shape = RoundedCornerShape(14.dp)) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
            Spacer(Modifier.height(2.dp))
            Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
        }
    }
}

private fun formatBpm(bpm: Float): String = String.format("%.1f", bpm)

private fun formatMs(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    return String.format("%d:%02d", sec / 60L, sec % 60L)
}
