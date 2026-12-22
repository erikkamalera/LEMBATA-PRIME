package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.LembataPrimeApp
import com.example.core.database.MediaItemEntity
import com.example.core.database.TempoProfileEntity
import com.example.media.StudioMetronome
import com.example.media.TempoAnalysisResult
import com.example.media.TempoBatchExportHelper
import com.example.media.TempoDetectorEngine
import com.example.media.formatStudioTimecode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val TempoBg = Color(0xFF040720)
private val TempoCard = Color(0xFF091347)
private val TempoElevated = Color(0xFF0F1C5E)
private val TempoCyan = Color(0xFF22E6FF)
private val TempoViolet = Color(0xFFD83AFF)
private val TempoGold = Color(0xFFFFC857)
private val TempoMuted = Color(0xFF9DB0EA)

private enum class BatchSortMode(val label: String) {
    BPM("BPM"), NAME("Nama"), DURATION("Durasi")
}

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
    val historyRepo = remember(context) {
        (context.applicationContext as? LembataPrimeApp)?.studioHistoryRepository
    }
    val savedProfiles by remember(historyRepo) {
        historyRepo?.tempoProfiles ?: emptyFlow()
    }.collectAsStateWithLifecycle(initialValue = emptyList<TempoProfileEntity>())

    var isProMode by remember { mutableStateOf(true) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Tunggal, 1 = Batch

    var selectedTitle by remember { mutableStateOf(initialTrack?.displayName ?: "") }
    var selectedUri by remember { mutableStateOf(initialTrack?.uri ?: "") }
    var minBpmConfig by remember { mutableFloatStateOf(40f) }
    var maxBpmConfig by remember { mutableFloatStateOf(240f) }

    var isAnalyzing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var progressLabel by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<TempoAnalysisResult?>(null) }
    var activeBpm by remember { mutableFloatStateOf(120f) }
    var timeSigOverride by remember { mutableStateOf("4/4") }
    var beatOffsetShift by remember { mutableFloatStateOf(0f) }
    var waveformZoom by remember { mutableFloatStateOf(1f) }
    var showPicker by remember { mutableStateOf(false) }
    var analysisJob by remember { mutableStateOf<Job?>(null) }

    // Batch analyzer state
    val batchResults = remember { mutableStateListOf<TempoAnalysisResult>() }
    var batchSort by remember { mutableStateOf(BatchSortMode.BPM) }
    var isBatchRunning by remember { mutableStateOf(false) }
    var batchStatus by remember { mutableStateOf("") }
    var batchJob by remember { mutableStateOf<Job?>(null) }

    // Tap tempo state
    val tapTimes = remember { mutableStateListOf<Long>() }
    var tapBpm by remember { mutableFloatStateOf(0f) }

    // Live metronome state
    val metronome = remember { StudioMetronome() }
    var isMetronomePlaying by remember { mutableStateOf(false) }
    var beatTick by remember { mutableIntStateOf(-1) }

    fun beatsPerBarOf(sig: String): Int = when (sig) {
        "3/4" -> 3
        "2/4" -> 2
        "6/8" -> 6
        else -> 4
    }

    fun resolveDisplayName(uri: Uri): String {
        var name = "Audio"
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) name = c.getString(0) ?: name
            }
        }
        return name
    }

    fun runAnalyzeSingle(uri: String, title: String) {
        if (uri.isBlank()) {
            onShowMessage("Pilih file audio terlebih dahulu.")
            return
        }
        analysisJob?.cancel()
        isAnalyzing = true
        progress = 0.04f
        progressLabel = "Memulai analisis..."
        analysisJob = scope.launch {
            val res = TempoDetectorEngine.analyze(
                context = context,
                uriString = uri,
                title = title,
                minBpm = minBpmConfig,
                maxBpm = maxBpmConfig,
                onProgress = { p, lbl ->
                    progress = p
                    progressLabel = lbl
                }
            )
            isAnalyzing = false
            res.onSuccess { r ->
                result = r
                activeBpm = r.bpm
                timeSigOverride = r.timeSignature
                beatOffsetShift = 0f
                if (isMetronomePlaying) {
                    metronome.setBpm(activeBpm)
                    metronome.setBeatsPerBar(beatsPerBarOf(timeSigOverride))
                }
                if (batchResults.none { it.uri == r.uri }) batchResults.add(0, r)
                onShowMessage("BPM terdeteksi: ${String.format("%.2f", r.bpm)} BPM (${r.timeSignature})")
            }.onFailure { err ->
                onShowMessage(err.message ?: "Gagal menganalisis tempo.")
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            analysisJob?.cancel()
            batchJob?.cancel()
            metronome.stop()
        }
    }

    val singleFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val name = resolveDisplayName(uri)
            selectedUri = uri.toString()
            selectedTitle = name
            runAnalyzeSingle(selectedUri, selectedTitle)
        }
    }

    val batchFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            batchJob?.cancel()
            isBatchRunning = true
            batchJob = scope.launch {
                uris.forEachIndexed { idx, uri ->
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val name = resolveDisplayName(uri)
                    batchStatus = "Menganalisis ${idx + 1}/${uris.size}: $name..."
                    val res = TempoDetectorEngine.analyze(
                        context = context,
                        uriString = uri.toString(),
                        title = name,
                        minBpm = minBpmConfig,
                        maxBpm = maxBpmConfig
                    )
                    res.onSuccess { r ->
                        batchResults.removeAll { it.uri == r.uri }
                        batchResults.add(r)
                    }
                }
                isBatchRunning = false
                batchStatus = "Selesai menganalisis ${uris.size} file."
                onShowMessage("Batch selesai: ${batchResults.size} lagu teranalisis.")
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val csv = TempoBatchExportHelper.buildCsv(batchResults.toList())
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(csv) } != null
                    }.getOrDefault(false)
                }
                onShowMessage(if (ok) "Laporan BPM CSV berhasil diekspor!" else "Gagal mengekspor CSV.")
            }
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            TempoBatchExportHelper.writePdf(out, batchResults.toList())
                        } != null
                    }.getOrDefault(false)
                }
                onShowMessage(if (ok) "Laporan BPM PDF berhasil diekspor!" else "Gagal mengekspor PDF.")
            }
        }
    }

    val beatScale by animateFloatAsState(
        targetValue = if (isMetronomePlaying && beatTick == 0) 1.09f else if (isMetronomePlaying && beatTick > 0) 1.03f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 420f),
        label = "beat_pulse"
    )
    val ringColor by animateColorAsState(
        targetValue = if (isMetronomePlaying && beatTick == 0) TempoGold else if (isMetronomePlaying) TempoCyan else TempoViolet.copy(alpha = 0.55f),
        label = "ring_color"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TempoBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().background(TempoCard).padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("tempo_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Deteksi Tempo Pro", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                Text("Onset + Spectral Flux + Comb ACF (40–240 BPM)", color = TempoMuted, fontSize = 10.sp)
            }
            Surface(
                color = if (isProMode) TempoViolet.copy(alpha = 0.24f) else TempoCyan.copy(alpha = 0.2f),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { isProMode = !isProMode }
                    .border(1.dp, if (isProMode) TempoViolet else TempoCyan, RoundedCornerShape(99.dp))
                    .testTag("tempo_mode_toggle")
            ) {
                Text(
                    if (isProMode) "PRO" else "EASY",
                    color = if (isProMode) TempoViolet else TempoCyan,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
        }

        // Mode Tabs (Single vs Batch)
        if (isProMode) {
            Row(
                modifier = Modifier.fillMaxWidth().background(TempoCard).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TempoTabPill("Analisis Tunggal", activeTab == 0, Modifier.weight(1f)) { activeTab = 0 }
                TempoTabPill("Batch (${batchResults.size})", activeTab == 1, Modifier.weight(1f)) { activeTab = 1 }
            }
        }

        if (activeTab == 1 && isProMode) {
            // Batch BPM Analyzer Tab
            Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { batchFilePicker.launch(arrayOf("audio/*")) },
                        enabled = !isBatchRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = TempoCyan, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).height(46.dp).testTag("tempo_batch_pick_btn")
                    ) {
                        Icon(Icons.Default.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pilih Banyak Lagu", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    if (isBatchRunning) {
                        OutlinedButton(
                            onClick = { batchJob?.cancel(); isBatchRunning = false; batchStatus = "Dibatalkan." },
                            modifier = Modifier.height(46.dp)
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = "Batal", tint = Color(0xFFFF6B6B))
                        }
                    }
                }
                if (batchStatus.isNotBlank()) {
                    Text(batchStatus, color = TempoGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Urut:", color = TempoMuted, fontSize = 11.sp)
                    BatchSortMode.entries.forEach { sm ->
                        TempoChip(sm.label, batchSort == sm) { batchSort = sm }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { exportCsvLauncher.launch("Laporan_BPM_Lembata.csv") },
                        enabled = batchResults.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(44.dp).testTag("tempo_export_csv_btn")
                    ) {
                        Text("Ekspor CSV", color = TempoCyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { exportPdfLauncher.launch("Laporan_BPM_Lembata.pdf") },
                        enabled = batchResults.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(44.dp).testTag("tempo_export_pdf_btn")
                    ) {
                        Text("Ekspor PDF", color = TempoViolet, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                val sorted = remember(batchResults.toList(), batchSort) {
                    when (batchSort) {
                        BatchSortMode.BPM -> batchResults.sortedByDescending { it.bpm }
                        BatchSortMode.NAME -> batchResults.sortedBy { it.title.lowercase() }
                        BatchSortMode.DURATION -> batchResults.sortedByDescending { it.durationMs }
                    }
                }
                if (sorted.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("Belum ada lagu di batch. Pilih beberapa file audio sekaligus (MP3/WAV/FLAC/M4A/OGG/AAC).", color = TempoMuted, fontSize = 12.sp)
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sorted, key = { it.uri }) { item ->
                            Surface(
                                color = TempoCard,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    result = item
                                    activeBpm = item.bpm
                                    selectedTitle = item.title
                                    selectedUri = item.uri
                                    timeSigOverride = item.timeSignature
                                    activeTab = 0
                                }
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${item.timeSignature} • ${formatStudioTimecode(item.durationMs)} • Conf ${String.format("%.2f", item.confidence)} • ${if (item.isVariableTempo) "Tempo Berubah" else "Stabil"}",
                                            color = TempoMuted, fontSize = 10.sp
                                        )
                                    }
                                    Text(
                                        String.format("%.2f", item.bpm),
                                        color = TempoCyan,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Single Analyzer View
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // File Picker Row
                Surface(color = TempoCard, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.AudioFile, contentDescription = null, tint = TempoCyan, modifier = Modifier.size(24.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                selectedTitle.ifBlank { "Pilih lagu untuk analisis BPM" },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            result?.let { r ->
                                Text(
                                    "${formatStudioTimecode(r.durationMs)} • ${r.sampleRate / 1000.0} kHz • ${if (r.isStereo) "Stereo" else "Mono"} • ${r.analysisDurationMs} ms",
                                    color = TempoMuted,
                                    fontSize = 9.5.sp
                                )
                            }
                        }
                        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.height(42.dp)) {
                            Text("Pustaka", color = Color.White, fontSize = 11.sp)
                        }
                        Button(
                            onClick = { singleFilePicker.launch(arrayOf("audio/*")) },
                            colors = ButtonDefaults.buttonColors(containerColor = TempoCyan, contentColor = Color.Black),
                            modifier = Modifier.height(42.dp).testTag("tempo_pick_file_btn")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("SAF", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }

                // BPM Hero Gauge
                Surface(
                    color = TempoCard,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ringColor.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(134.dp)
                                .scale(beatScale)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(ringColor.copy(alpha = 0.25f), TempoElevated)
                                    )
                                )
                                .border(3.dp, ringColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    String.format("%.2f", activeBpm),
                                    color = Color.White,
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text("BPM • $timeSigOverride", color = TempoCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Live Beat Indicator Dots
                        val bpb = beatsPerBarOf(timeSigOverride)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (i in 0 until bpb) {
                                val lit = isMetronomePlaying && beatTick == i
                                Box(
                                    modifier = Modifier
                                        .size(if (i == 0) 14.dp else 10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                lit && i == 0 -> TempoGold
                                                lit -> TempoCyan
                                                else -> Color.White.copy(alpha = 0.16f)
                                            }
                                        )
                                )
                            }
                        }

                        if (isAnalyzing) {
                            LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp), color = TempoCyan)
                            Text(progressLabel, color = TempoGold, fontSize = 11.sp)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (isMetronomePlaying) {
                                        metronome.stop()
                                        isMetronomePlaying = false
                                        beatTick = -1
                                    } else {
                                        isMetronomePlaying = true
                                        metronome.start(scope, activeBpm, beatsPerBarOf(timeSigOverride)) { b -> beatTick = b }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isMetronomePlaying) Color(0xFFFF595E) else TempoCyan,
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier.height(44.dp).testTag("tempo_metronome_btn")
                            ) {
                                Icon(if (isMetronomePlaying) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isMetronomePlaying) "Stop" else "Metronom", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val now = System.currentTimeMillis()
                                    if (tapTimes.isNotEmpty() && now - tapTimes.last() > 2600L) tapTimes.clear()
                                    tapTimes.add(now)
                                    if (tapTimes.size > 8) tapTimes.removeAt(0)
                                    if (tapTimes.size >= 2) {
                                        val intervals = (1 until tapTimes.size).map { tapTimes[it] - tapTimes[it - 1] }
                                        val avgMs = intervals.average()
                                        if (avgMs > 180.0) {
                                            tapBpm = ((60_000.0 / avgMs) * 100.0).roundToInt() / 100f
                                            activeBpm = tapBpm.coerceIn(40f, 240f)
                                            if (isMetronomePlaying) metronome.setBpm(activeBpm)
                                        }
                                    }
                                },
                                modifier = Modifier.height(44.dp).testTag("tempo_tap_btn")
                            ) {
                                Icon(Icons.Default.TouchApp, contentDescription = null, tint = TempoGold, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (tapBpm > 0f) "Tap (${String.format("%.1f", tapBpm)})" else "Tap", color = Color.White)
                            }
                            OutlinedButton(
                                onClick = { runAnalyzeSingle(selectedUri, selectedTitle) },
                                enabled = !isAnalyzing && selectedUri.isNotBlank(),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Analisis Ulang", tint = TempoCyan)
                            }
                        }
                    }
                }

                // Confidence & Quality Card (explicitly honest)
                result?.let { r ->
                    Surface(color = TempoCard, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Skor Konsistensi Sinyal", color = TempoMuted, fontSize = 11.sp)
                                Text("${String.format("%.2f", r.confidence)} (${r.detectionQuality})", color = TempoGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Stabilitas Tempo", color = TempoMuted, fontSize = 11.sp)
                                Text(
                                    "${(r.tempoStability * 100).toInt()}% • ${if (r.isVariableTempo) "Variabel / Berubah" else "Cenderung Stabil"}",
                                    color = if (r.isVariableTempo) TempoGold else TempoCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Perkiraan Genre / Nuansa", color = TempoMuted, fontSize = 11.sp)
                                Text(r.genreHint, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                "Catatan: Confidence adalah konsistensi algoritma ACF/flux, bukan jaminan akurasi mutlak.",
                                color = TempoMuted,
                                fontSize = 9.5.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { onSendBpmToStudio(activeBpm) },
                                    colors = ButtonDefaults.buttonColors(containerColor = TempoViolet, contentColor = Color.White),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("tempo_send_studio_btn")
                                ) {
                                    Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ke Studio", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val repo = historyRepo
                                        if (repo == null) {
                                            onShowMessage("Penyimpanan lokal belum siap.")
                                        } else {
                                            scope.launch {
                                                repo.saveTempoProfile(
                                                    mediaUri = r.uri,
                                                    title = r.title,
                                                    bpm = activeBpm,
                                                    timeSignature = timeSigOverride,
                                                    confidence = r.confidence,
                                                    tempoStability = r.tempoStability,
                                                    isVariableTempo = r.isVariableTempo,
                                                    genreHint = r.genreHint,
                                                    durationMs = r.durationMs,
                                                    beatOffsetShift = beatOffsetShift
                                                )
                                                onShowMessage("Profil tempo disimpan (${String.format("%.2f", activeBpm)} BPM)")
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("tempo_save_profile_btn")
                                ) {
                                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, tint = TempoCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Simpan Profil", color = TempoCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Waveform + Zoomable Beat & Downbeat Grid
                    Surface(color = TempoCard, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Waveform & Beat Grid", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                IconButton(onClick = { waveformZoom = (waveformZoom - 0.35f).coerceAtLeast(1f) }) {
                                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out", tint = TempoCyan)
                                }
                                IconButton(onClick = { waveformZoom = (waveformZoom + 0.35f).coerceAtMost(3.5f) }) {
                                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in", tint = TempoCyan)
                                }
                            }
                            val hScroll = rememberScrollState()
                            Box(modifier = Modifier.fillMaxWidth().horizontalScroll(hScroll)) {
                                Canvas(
                                    modifier = Modifier
                                        .width((320 * waveformZoom).dp)
                                        .height(84.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(TempoElevated)
                                ) {
                                    val w = size.width
                                    val h = size.height
                                    val env = r.onsetEnvelope
                                    val step = w / env.size.coerceAtLeast(1)
                                    env.forEachIndexed { idx, v ->
                                        val barH = v * h * 0.78f
                                        drawRoundRect(
                                            color = TempoCyan.copy(alpha = 0.55f),
                                            topLeft = Offset(idx * step + 1f, h - barH),
                                            size = Size((step - 2f).coerceAtLeast(2f), barH),
                                            cornerRadius = CornerRadius(2f, 2f)
                                        )
                                    }
                                    r.beatMarkers.forEach { m ->
                                        val x = ((m + beatOffsetShift).coerceIn(0f, 1f)) * w
                                        drawLine(Color.White.copy(alpha = 0.35f), Offset(x, 0f), Offset(x, h), strokeWidth = 1.2f)
                                    }
                                    r.downbeatMarkers.forEach { dm ->
                                        val x = ((dm + beatOffsetShift).coerceIn(0f, 1f)) * w
                                        drawLine(TempoGold, Offset(x, 0f), Offset(x, h), strokeWidth = 2.5f)
                                    }
                                }
                            }
                            if (isProMode) {
                                Text("Geser Beat Grid (Set First Beat)", color = TempoMuted, fontSize = 9.5.sp)
                                Slider(
                                    value = beatOffsetShift,
                                    onValueChange = { beatOffsetShift = it },
                                    valueRange = -0.15f..0.15f,
                                    colors = SliderDefaults.colors(thumbColor = TempoGold, activeTrackColor = TempoCyan)
                                )
                            }
                        }
                    }

                    // PRO Editing & Local Tempo Timeline
                    if (isProMode) {
                        Surface(color = TempoCard, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Koreksi Manual Tempo & Birama", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TempoChip("-1 BPM", false) { activeBpm = (activeBpm - 1f).coerceIn(40f, 240f); metronome.setBpm(activeBpm) }
                                    TempoChip("-0.1", false) { activeBpm = (activeBpm - 0.1f).coerceIn(40f, 240f); metronome.setBpm(activeBpm) }
                                    TempoChip("+0.1", false) { activeBpm = (activeBpm + 0.1f).coerceIn(40f, 240f); metronome.setBpm(activeBpm) }
                                    TempoChip("+1 BPM", false) { activeBpm = (activeBpm + 1f).coerceIn(40f, 240f); metronome.setBpm(activeBpm) }
                                    TempoChip("½× (${String.format("%.1f", r.halfBpm)})", false) { activeBpm = r.halfBpm.coerceIn(40f, 240f); metronome.setBpm(activeBpm) }
                                    TempoChip("2× (${String.format("%.1f", r.doubleBpm)})", false) { activeBpm = r.doubleBpm.coerceIn(40f, 240f); metronome.setBpm(activeBpm) }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Birama:", color = TempoMuted, fontSize = 10.5.sp)
                                    listOf("4/4", "3/4", "2/4", "6/8").forEach { sig ->
                                        TempoChip(sig, timeSigOverride == sig) {
                                            timeSigOverride = sig
                                            metronome.setBeatsPerBar(beatsPerBarOf(sig))
                                        }
                                    }
                                }
                                if (r.alternativeCandidates.isNotEmpty()) {
                                    Text("Kandidat Tempo Alternatif", color = TempoMuted, fontSize = 10.5.sp)
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        r.alternativeCandidates.forEach { cand ->
                                            TempoChip("${String.format("%.2f", cand.bpm)} (${(cand.score * 100).toInt()}%)", false) {
                                                activeBpm = cand.bpm
                                                if (isMetronomePlaying) metronome.setBpm(activeBpm)
                                            }
                                        }
                                    }
                                }
                                if (r.localTempoTimeline.size >= 2) {
                                    Text("Grafik Tempo Lokal (Seluruh Lagu)", color = TempoMuted, fontSize = 10.5.sp)
                                    Canvas(modifier = Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(8.dp)).background(TempoElevated)) {
                                        val pts = r.localTempoTimeline
                                        val minV = (pts.minOrNull() ?: 60f) - 4f
                                        val maxV = (pts.maxOrNull() ?: 180f) + 4f
                                        val span = (maxV - minV).coerceAtLeast(8f)
                                        val path = Path()
                                        pts.forEachIndexed { idx, v ->
                                            val x = (idx.toFloat() / (pts.size - 1).coerceAtLeast(1)) * size.width
                                            val y = size.height - ((v - minV) / span) * size.height * 0.8f - size.height * 0.1f
                                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                            drawCircle(TempoGold, radius = 4f, center = Offset(x, y))
                                        }
                                        drawPath(path, color = TempoCyan, style = Stroke(width = 3f, cap = StrokeCap.Round))
                                    }
                                }
                            }
                        }
                    }
                }

                // Saved Tempo Profiles from Room DB
                if (savedProfiles.isNotEmpty()) {
                    Surface(color = TempoCard, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.History, contentDescription = null, tint = TempoGold, modifier = Modifier.size(16.dp))
                                Text("Profil Tempo Tersimpan (${savedProfiles.size})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            savedProfiles.take(12).forEach { profile ->
                                Surface(
                                    color = TempoElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedUri = profile.mediaUri
                                            selectedTitle = profile.title
                                            activeBpm = profile.bpm
                                            timeSigOverride = profile.timeSignature
                                            beatOffsetShift = profile.beatOffsetShift
                                            if (isMetronomePlaying) {
                                                metronome.setBpm(activeBpm)
                                                metronome.setBeatsPerBar(beatsPerBarOf(timeSigOverride))
                                            }
                                            onShowMessage("Profil dimuat: ${profile.title} (${String.format("%.2f", profile.bpm)} BPM)")
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(profile.title, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${String.format("%.2f", profile.bpm)} BPM • ${profile.timeSignature} • ${formatStudioTimecode(profile.durationMs)}",
                                                color = TempoCyan,
                                                fontSize = 10.sp
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                scope.launch { historyRepo?.deleteTempoProfile(profile.id) }
                                            }
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Hapus profil", tint = TempoMuted, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPicker) {
        ModalBottomSheet(onDismissRequest = { showPicker = false }, containerColor = TempoCard) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pilih Audio dari Pustaka", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                if (audioTracks.isEmpty()) {
                    Text("Belum ada lagu terindeks. Gunakan tombol SAF di atas.", color = TempoMuted, fontSize = 12.sp)
                } else {
                    LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(audioTracks, key = { it.uri }) { tr ->
                            Surface(
                                color = TempoElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    selectedUri = tr.uri
                                    selectedTitle = tr.displayName
                                    showPicker = false
                                    runAnalyzeSingle(tr.uri, tr.displayName)
                                }
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = TempoCyan)
                                    Spacer(Modifier.width(10.dp))
                                    Text(tr.displayName, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.5.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun TempoTabPill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        color = if (selected) TempoCyan.copy(alpha = 0.22f) else TempoElevated,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, if (selected) TempoCyan else Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
            Text(label, color = if (selected) TempoCyan else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TempoChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) TempoCyan.copy(alpha = 0.22f) else TempoElevated,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, if (selected) TempoCyan else Color.White.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            label,
            color = if (selected) TempoCyan else Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
