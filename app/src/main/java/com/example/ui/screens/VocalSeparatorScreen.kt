package com.example.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.LembataPrimeApp
import com.example.core.database.MediaItemEntity
import com.example.core.database.StemProjectEntity
import com.example.media.DualStemAuditionPlayer
import com.example.media.QuadSeparationResult
import com.example.media.QuadStemAuditionPlayer
import com.example.media.QuadStemChannelMix
import com.example.media.SeparationMode
import com.example.media.SeparationResult
import com.example.media.VocalSeparatorEngine
import com.example.media.exportSingleStemWav
import com.example.media.formatStudioTimecode
import com.example.media.separate4StemOnDevice
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val SepBg = Color(0xFF040720)
private val SepCard = Color(0xFF091347)
private val SepElevated = Color(0xFF0F1C5E)
private val VocalViolet = Color(0xFFD83AFF)
private val InstCyan = Color(0xFF22E6FF)
private val DrumGold = Color(0xFFFFC857)
private val BassEmerald = Color(0xFF00F5D4)
private val SepMuted = Color(0xFF9DB0EA)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VocalSeparatorScreen(
    audioTracks: List<MediaItemEntity>,
    initialTrack: MediaItemEntity?,
    onBack: () -> Unit,
    onStemsExported: (String, String) -> Unit,
    onPlayExportedFile: (String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val historyRepo = remember(context) {
        (context.applicationContext as? LembataPrimeApp)?.studioHistoryRepository
    }
    val savedStems by remember(historyRepo) {
        historyRepo?.stemProjects ?: emptyFlow()
    }.collectAsStateWithLifecycle(initialValue = emptyList<StemProjectEntity>())

    var isProMode by remember { mutableStateOf(true) }
    var use4StemMode by remember { mutableStateOf(true) }

    var selectedTitle by remember { mutableStateOf(initialTrack?.displayName ?: "") }
    var selectedUri by remember { mutableStateOf(initialTrack?.uri ?: "") }
    var mode2Stem by remember { mutableStateOf(SeparationMode.STUDIO_BALANCED) }
    var strength by remember { mutableFloatStateOf(0.84f) }
    var airPreserve by remember { mutableFloatStateOf(0.35f) }
    var vocalCleaner by remember { mutableFloatStateOf(0.20f) }
    var vocalDeReverb by remember { mutableFloatStateOf(0.15f) }
    var vocalEnhance by remember { mutableFloatStateOf(0.25f) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var progressLabel by remember { mutableStateOf("") }
    var ramHint by remember { mutableStateOf("") }
    var result2Stem by remember { mutableStateOf<SeparationResult?>(null) }
    var result4Stem by remember { mutableStateOf<QuadSeparationResult?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var processingJob by remember { mutableStateOf<Job?>(null) }

    // 2-Stem audition
    val dualPlayer = remember { DualStemAuditionPlayer() }
    var dualPlaying by remember { mutableStateOf(false) }
    var dualPos by remember { mutableFloatStateOf(0f) }
    var vocalGain2 by remember { mutableFloatStateOf(1f) }
    var instGain2 by remember { mutableFloatStateOf(1f) }
    var listenOrig2 by remember { mutableStateOf(false) }

    // 4-Stem Pro Mixer
    val quadPlayer = remember { QuadStemAuditionPlayer() }
    var quadPlaying by remember { mutableStateOf(false) }
    var quadPos by remember { mutableFloatStateOf(0f) }
    var quadMode by remember { mutableStateOf("MIX") } // "ORIG", "MIX", "vocals", "drums", "bass", "other"
    var masterGain by remember { mutableFloatStateOf(1f) }
    var vocalsMix by remember { mutableStateOf(QuadStemChannelMix()) }
    var drumsMix by remember { mutableStateOf(QuadStemChannelMix()) }
    var bassMix by remember { mutableStateOf(QuadStemChannelMix()) }
    var otherMix by remember { mutableStateOf(QuadStemChannelMix()) }

    fun pushQuadMix() {
        quadPlayer.updateMix(vocalsMix, drumsMix, bassMix, otherMix, masterGain, quadMode)
    }

    fun readRamText(): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return ""
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val availMb = mi.availMem / (1024L * 1024L)
        return "RAM bebas: ${availMb} MB"
    }

    DisposableEffect(Unit) {
        onDispose {
            processingJob?.cancel()
            dualPlayer.stop()
            quadPlayer.stop()
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            var name = "Audio Pilihan"
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) name = c.getString(0) ?: name
                }
            }
            selectedUri = uri.toString()
            selectedTitle = name
            onShowMessage("Dipilih: $name")
        }
    }

    fun startSeparation() {
        if (selectedUri.isBlank()) {
            onShowMessage("Pilih lagu terlebih dahulu.")
            return
        }
        dualPlayer.stop(); dualPlaying = false
        quadPlayer.stop(); quadPlaying = false
        processingJob?.cancel()
        isProcessing = true
        progress = 0.04f
        progressLabel = "Menyiapkan pipeline DSP..."
        ramHint = readRamText()
        processingJob = scope.launch {
            if (use4StemMode) {
                val res = separate4StemOnDevice(
                    context = context,
                    uriString = selectedUri,
                    title = selectedTitle,
                    isolationStrength = strength,
                    vocalCleaner = vocalCleaner,
                    vocalDeReverb = vocalDeReverb,
                    vocalEnhance = vocalEnhance,
                    onProgress = { p, lbl ->
                        progress = p
                        progressLabel = lbl
                        if (p > 0.2f && ((p * 10).toInt() % 2 == 0)) ramHint = readRamText()
                    }
                )
                isProcessing = false
                res.onSuccess { q ->
                    result4Stem = q
                    result2Stem = null
                    quadMode = "MIX"
                    vocalsMix = QuadStemChannelMix(); drumsMix = QuadStemChannelMix()
                    bassMix = QuadStemChannelMix(); otherMix = QuadStemChannelMix()
                    pushQuadMix()
                    onShowMessage("4-Stem selesai dalam ${String.format("%.1f", q.processingTimeMs / 1000f)} detik!")
                }.onFailure { err ->
                    onShowMessage(err.message ?: "Gagal memisahkan 4-stem.")
                }
            } else {
                val res = VocalSeparatorEngine.separate(
                    context = context,
                    uriString = selectedUri,
                    title = selectedTitle,
                    mode = mode2Stem,
                    isolationStrength = strength,
                    airPreserve = airPreserve,
                    onProgress = { p, lbl ->
                        progress = p
                        progressLabel = lbl
                    }
                )
                isProcessing = false
                res.onSuccess { s ->
                    result2Stem = s
                    result4Stem = null
                    historyRepo?.saveStemExport(
                        sourceUri = s.sourceUri,
                        sourceTitle = s.sourceTitle,
                        modeLabel = "2-Stem (${s.mode.label})",
                        stemLabel = "VOCAL",
                        outputUri = s.vocalUri,
                        outputFileName = s.vocalFileName,
                        durationMs = s.durationMs,
                        processingTimeMs = 0L
                    )
                    historyRepo?.saveStemExport(
                        sourceUri = s.sourceUri,
                        sourceTitle = s.sourceTitle,
                        modeLabel = "2-Stem (${s.mode.label})",
                        stemLabel = "INSTRUMENTAL",
                        outputUri = s.instrumentalUri,
                        outputFileName = s.instrumentalFileName,
                        durationMs = s.durationMs,
                        processingTimeMs = 0L
                    )
                    onStemsExported(s.vocalFileName, s.instrumentalFileName)
                    onShowMessage("Vokal & Instrumental disimpan di Music/LEMBATA_STEMS/")
                }.onFailure { err ->
                    onShowMessage(err.message ?: "Gagal memisahkan vokal.")
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SepBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().background(SepCard).padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("sep_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text("Pemisah Vokal & Stem", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                Text("2-Stem & 4-Stem DSP (STFT + HPSS)", color = SepMuted, fontSize = 10.sp)
            }
            Surface(
                color = if (isProMode) VocalViolet.copy(alpha = 0.24f) else InstCyan.copy(alpha = 0.2f),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { isProMode = !isProMode }
                    .border(1.dp, if (isProMode) VocalViolet else InstCyan, RoundedCornerShape(99.dp))
                    .testTag("sep_mode_toggle")
            ) {
                Text(
                    if (isProMode) "PRO" else "EASY",
                    color = if (isProMode) VocalViolet else InstCyan,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Honest engine capability notice
            Surface(
                color = Color(0xFF141D52),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().border(0.8.dp, DrumGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            ) {
                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = DrumGold, modifier = Modifier.size(16.dp))
                    Text(
                        "Engine On-Device: DSP STFT + HPSS (tanpa unggah cloud). Model Deep Learning Demucs/ONNX untuk pemisahan Lead/Backing Vocal, Piano, Guitar, Strings & Synth belum dibundel di build ini.",
                        color = Color(0xFFE2E8F0),
                        fontSize = 10.sp
                    )
                }
            }

            // File Selector
            Surface(color = SepCard, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.AudioFile, contentDescription = null, tint = InstCyan, modifier = Modifier.size(24.dp))
                    Column(Modifier.weight(1f)) {
                        Text(selectedTitle.ifBlank { "Pilih lagu untuk dipisahkan" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("MP3 • WAV • FLAC • M4A • AAC • OGG", color = SepMuted, fontSize = 9.5.sp)
                    }
                    OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.height(42.dp)) {
                        Text("Pustaka", color = Color.White, fontSize = 11.sp)
                    }
                    Button(
                        onClick = { filePicker.launch(arrayOf("audio/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = InstCyan, contentColor = Color.Black),
                        modifier = Modifier.height(42.dp).testTag("sep_pick_file_btn")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("SAF", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }

            // Mode Selection (2-Stem vs 4-Stem)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SepModePill("2-Stem (Cepat)", !use4StemMode, InstCyan, Modifier.weight(1f)) { use4StemMode = false }
                SepModePill("4-Stem Pro (HPSS)", use4StemMode, VocalViolet, Modifier.weight(1f)) { use4StemMode = true }
            }

            if (!use4StemMode) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SeparationMode.entries.forEach { m ->
                        SepChip(m.label, mode2Stem == m, InstCyan) { mode2Stem = m }
                    }
                }
            }

            // PRO DSP Controls
            if (isProMode) {
                Surface(color = SepCard, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Kontrol DSP Vokal & Isolasi", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        SepLabeledSlider("Kekuatan Isolasi Vokal (${(strength * 100).roundToInt()}%)", strength, 0.4f..1f, VocalViolet) { strength = it }
                        if (use4StemMode) {
                            SepLabeledSlider("Vocal Cleaner / Noise Gate (${(vocalCleaner * 100).roundToInt()}%)", vocalCleaner, 0f..1f, InstCyan) { vocalCleaner = it }
                            SepLabeledSlider("De-Reverb Halus (${(vocalDeReverb * 100).roundToInt()}%)", vocalDeReverb, 0f..1f, DrumGold) { vocalDeReverb = it }
                            SepLabeledSlider("Vocal Enhancement 3 kHz (${(vocalEnhance * 100).roundToInt()}%)", vocalEnhance, 0f..1f, BassEmerald) { vocalEnhance = it }
                        } else {
                            SepLabeledSlider("Jaga Konsonan / Air (${(airPreserve * 100).roundToInt()}%)", airPreserve, 0f..1f, InstCyan) { airPreserve = it }
                        }
                    }
                }
            }

            // Start / Progress / Cancel
            if (isProcessing) {
                Surface(color = SepCard, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(progressLabel, color = DrumGold, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                if (ramHint.isNotBlank()) Text(ramHint, color = SepMuted, fontSize = 9.5.sp)
                            }
                            IconButton(onClick = { processingJob?.cancel(); isProcessing = false; progressLabel = "Dibatalkan." }) {
                                Icon(Icons.Default.Cancel, contentDescription = "Batalkan", tint = Color(0xFFFF6B6B))
                            }
                        }
                        LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp), color = VocalViolet)
                    }
                }
            } else {
                Button(
                    onClick = { startSeparation() },
                    enabled = selectedUri.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(Brush.horizontalGradient(listOf(InstCyan, VocalViolet)), RoundedCornerShape(12.dp))
                        .testTag("sep_start_btn")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (use4StemMode) "Pisahkan 4-Stem (Vocals/Drums/Bass/Other)" else "Pisahkan Vokal & Instrumental",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.5.sp
                    )
                }
            }

            // 4-STEM PRO MIXER & A/B COMPARISON
            result4Stem?.let { q ->
                Surface(color = SepCard, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Mixer 4-Stem (${formatStudioTimecode(q.durationMs)})", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                                Text("Sinkronisasi sample-akurat • ${q.sampleRate / 1000.0} kHz • ${q.processingTimeMs / 1000.0} dtk", color = SepMuted, fontSize = 9.5.sp)
                            }
                            Button(
                                onClick = {
                                    if (quadPlaying) {
                                        quadPlayer.stop()
                                        quadPlaying = false
                                    } else {
                                        pushQuadMix()
                                        quadPlaying = true
                                        quadPlayer.start(scope, q) { frac, playing ->
                                            quadPos = frac
                                            quadPlaying = playing
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = if (quadPlaying) Color(0xFFFF595E) else InstCyan, contentColor = Color.Black),
                                modifier = Modifier.height(42.dp).testTag("sep_quad_play_btn")
                            ) {
                                Icon(if (quadPlaying) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (quadPlaying) "Stop" else "Putar", fontWeight = FontWeight.Bold)
                            }
                        }

                        // A/B Comparison Switch
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("ORIG" to "Asli (A)", "MIX" to "Mix 4-Stem (B)", "vocals" to "Vocals", "drums" to "Drums", "bass" to "Bass", "other" to "Other").forEach { (id, lbl) ->
                                SepChip(lbl, quadMode == id, if (id == "ORIG") DrumGold else InstCyan) {
                                    quadMode = id
                                    pushQuadMix()
                                }
                            }
                        }

                        // Playback progress scrub bar
                        Slider(
                            value = quadPos,
                            onValueChange = { f ->
                                quadPos = f
                                quadPlayer.seekToFraction(f, q.totalFrames)
                            },
                            colors = SliderDefaults.colors(thumbColor = DrumGold, activeTrackColor = InstCyan)
                        )

                        // Individual Stem Channels
                        StemChannelCard("Vocals", q.vocalsWave, VocalViolet, vocalsMix, isProMode, {
                            vocalsMix = it; pushQuadMix()
                        }) {
                            scope.launch {
                                exportSingleStemWav(context, q, "vocals", "VOCALS")
                                    .onSuccess { (u, n) ->
                                        historyRepo?.saveStemExport(q.sourceUri, q.sourceTitle, "4-Stem HPSS", "VOCALS", u, n, q.durationMs, q.processingTimeMs)
                                        onShowMessage("Tersimpan: $n"); onPlayExportedFile(u, n)
                                    }
                                    .onFailure { onShowMessage(it.message ?: "Gagal ekspor Vocals.") }
                            }
                        }
                        StemChannelCard("Drums", q.drumsWave, DrumGold, drumsMix, isProMode, {
                            drumsMix = it; pushQuadMix()
                        }) {
                            scope.launch {
                                exportSingleStemWav(context, q, "drums", "DRUMS")
                                    .onSuccess { (u, n) ->
                                        historyRepo?.saveStemExport(q.sourceUri, q.sourceTitle, "4-Stem HPSS", "DRUMS", u, n, q.durationMs, q.processingTimeMs)
                                        onShowMessage("Tersimpan: $n")
                                    }
                                    .onFailure { onShowMessage(it.message ?: "Gagal ekspor Drums.") }
                            }
                        }
                        StemChannelCard("Bass", q.bassWave, BassEmerald, bassMix, isProMode, {
                            bassMix = it; pushQuadMix()
                        }) {
                            scope.launch {
                                exportSingleStemWav(context, q, "bass", "BASS")
                                    .onSuccess { (u, n) ->
                                        historyRepo?.saveStemExport(q.sourceUri, q.sourceTitle, "4-Stem HPSS", "BASS", u, n, q.durationMs, q.processingTimeMs)
                                        onShowMessage("Tersimpan: $n")
                                    }
                                    .onFailure { onShowMessage(it.message ?: "Gagal ekspor Bass.") }
                            }
                        }
                        StemChannelCard("Other Instruments", q.otherWave, InstCyan, otherMix, isProMode, {
                            otherMix = it; pushQuadMix()
                        }) {
                            scope.launch {
                                exportSingleStemWav(context, q, "other", "OTHER")
                                    .onSuccess { (u, n) ->
                                        historyRepo?.saveStemExport(q.sourceUri, q.sourceTitle, "4-Stem HPSS", "OTHER", u, n, q.durationMs, q.processingTimeMs)
                                        onShowMessage("Tersimpan: $n")
                                    }
                                    .onFailure { onShowMessage(it.message ?: "Gagal ekspor Other.") }
                            }
                        }

                        SepLabeledSlider("Master Volume (${(masterGain * 100).roundToInt()}%)", masterGain, 0f..1.4f, DrumGold) {
                            masterGain = it; pushQuadMix()
                        }
                    }
                }
            }

            // 2-STEM QUICK MIXER
            result2Stem?.let { s ->
                Surface(color = SepCard, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Hasil 2-Stem (${s.mode.label})", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (dualPlaying) {
                                        dualPlayer.stop(); dualPlaying = false
                                    } else {
                                        dualPlayer.setMix(vocalGain2, instGain2, listenOrig2)
                                        dualPlaying = true
                                        dualPlayer.start(scope, s) { frac, pl -> dualPos = frac; dualPlaying = pl }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = if (dualPlaying) Color(0xFFFF595E) else InstCyan, contentColor = Color.Black),
                                modifier = Modifier.height(42.dp)
                            ) {
                                Icon(if (dualPlaying) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (dualPlaying) "Stop" else "Putar", fontWeight = FontWeight.Bold)
                            }
                            SepChip("Asli (A)", listenOrig2, DrumGold) {
                                listenOrig2 = true; dualPlayer.setMix(vocalGain2, instGain2, true)
                            }
                            SepChip("Hasil (B)", !listenOrig2, InstCyan) {
                                listenOrig2 = false; dualPlayer.setMix(vocalGain2, instGain2, false)
                            }
                        }
                        SepLabeledSlider("Volume Vokal (${(vocalGain2 * 100).roundToInt()}%)", vocalGain2, 0f..1.3f, VocalViolet) {
                            vocalGain2 = it; dualPlayer.setMix(vocalGain2, instGain2, listenOrig2)
                        }
                        SepLabeledSlider("Volume Instrumental (${(instGain2 * 100).roundToInt()}%)", instGain2, 0f..1.3f, InstCyan) {
                            instGain2 = it; dualPlayer.setMix(vocalGain2, instGain2, listenOrig2)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onPlayExportedFile(s.vocalUri, s.vocalFileName) }, modifier = Modifier.weight(1f).height(42.dp)) {
                                Text("Buka Vokal", color = VocalViolet, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { onPlayExportedFile(s.instrumentalUri, s.instrumentalFileName) }, modifier = Modifier.weight(1f).height(42.dp)) {
                                Text("Buka Musik", color = InstCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("Tersimpan di Music/LEMBATA_STEMS/\n• ${s.vocalFileName}\n• ${s.instrumentalFileName}", color = SepMuted, fontSize = 9.5.sp)
                    }
                }
            }

            // Saved Stem Export History from Room DB
            if (savedStems.isNotEmpty()) {
                Surface(color = SepCard, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.History, contentDescription = null, tint = DrumGold, modifier = Modifier.size(16.dp))
                            Text("Riwayat Ekspor Stem (${savedStems.size})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        savedStems.take(12).forEach { stem ->
                            Surface(color = SepElevated, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${stem.stemLabel} • ${stem.sourceTitle}",
                                            color = Color.White,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${stem.modeLabel} • ${formatStudioTimecode(stem.durationMs)}",
                                            color = InstCyan,
                                            fontSize = 10.sp
                                        )
                                    }
                                    IconButton(onClick = { onPlayExportedFile(stem.outputUri, stem.outputFileName) }) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "Putar stem", tint = InstCyan)
                                    }
                                    IconButton(onClick = { scope.launch { historyRepo?.deleteStemProject(stem.id) } }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus riwayat", tint = SepMuted, modifier = Modifier.size(18.dp))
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
        ModalBottomSheet(onDismissRequest = { showPicker = false }, containerColor = SepCard) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pilih Lagu dari Pustaka", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                if (audioTracks.isEmpty()) {
                    Text("Belum ada lagu. Gunakan tombol SAF di atas.", color = SepMuted, fontSize = 12.sp)
                } else {
                    LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(audioTracks, key = { it.uri }) { tr ->
                            Surface(
                                color = SepElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    selectedUri = tr.uri; selectedTitle = tr.displayName; showPicker = false
                                }
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VocalViolet)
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
private fun StemChannelCard(
    label: String,
    wave: FloatArray,
    accent: Color,
    mix: QuadStemChannelMix,
    showPan: Boolean,
    onMixChange: (QuadStemChannelMix) -> Unit,
    onExportWav: () -> Unit
) {
    Surface(color = SepElevated, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(label, color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Surface(
                    color = if (mix.solo) DrumGold else Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().clickable { onMixChange(mix.copy(solo = !mix.solo)) }
                ) {
                    Text("S", color = if (mix.solo) Color.Black else Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
                Surface(
                    color = if (mix.muted) Color(0xFFFF595E) else Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().clickable { onMixChange(mix.copy(muted = !mix.muted)) }
                ) {
                    Text("M", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
                IconButton(onClick = onExportWav) {
                    Icon(Icons.Default.Save, contentDescription = "Ekspor $label WAV", tint = accent, modifier = Modifier.size(18.dp))
                }
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(4.dp)).background(SepBg)) {
                val w = size.width; val h = size.height
                val step = w / wave.size.coerceAtLeast(1)
                wave.forEachIndexed { i, v ->
                    val bh = (v * h * 0.9f).coerceAtLeast(2f)
                    drawRoundRect(
                        color = if (mix.muted) Color.Gray.copy(alpha = 0.35f) else accent.copy(alpha = 0.8f),
                        topLeft = Offset(i * step + 0.5f, (h - bh) / 2f),
                        size = Size((step - 1f).coerceAtLeast(1.5f), bh),
                        cornerRadius = CornerRadius(1.5f, 1.5f)
                    )
                }
            }
            Slider(
                value = mix.gain,
                onValueChange = { onMixChange(mix.copy(gain = it)) },
                valueRange = 0f..1.4f,
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
            )
            if (showPan) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pan ${if (mix.pan < -0.05f) "L${(-mix.pan * 100).toInt()}" else if (mix.pan > 0.05f) "R${(mix.pan * 100).toInt()}" else "C"}", color = SepMuted, fontSize = 9.5.sp, modifier = Modifier.width(56.dp))
                    Slider(
                        value = mix.pan,
                        onValueChange = { onMixChange(mix.copy(pan = it)) },
                        valueRange = -1f..1f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = accent)
                    )
                }
            }
        }
    }
}

@Composable
private fun SepModePill(label: String, selected: Boolean, accent: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.22f) else SepElevated,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, if (selected) accent else Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
            Text(label, color = if (selected) accent else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SepChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.22f) else SepElevated,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, if (selected) accent else Color.White.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            label,
            color = if (selected) accent else Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun SepLabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, accent: Color, onChange: (Float) -> Unit) {
    Column {
        Text(label, color = SepMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
    }
}
