package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.core.database.MediaItemEntity
import com.example.media.DualStemAuditionPlayer
import com.example.media.SeparationMode
import com.example.media.SeparationResult
import com.example.media.VocalSeparatorEngine
import com.example.ui.theme.LocalLembataColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val SepBg = Color(0xFF040720)
private val SepCard = Color(0xFF091347)
private val SepElevated = Color(0xFF0F1C5E)
private val VocalViolet = Color(0xFFD83AFF)
private val InstCyan = Color(0xFF22E6FF)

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
    val ext = LocalLembataColors.current

    var selectedTitle by remember { mutableStateOf(initialTrack?.displayName ?: "") }
    var selectedUri by remember { mutableStateOf(initialTrack?.uri ?: "") }
    var mode by remember { mutableStateOf(SeparationMode.STUDIO_BALANCED) }
    var strength by remember { mutableFloatStateOf(0.84f) }
    var airPreserve by remember { mutableFloatStateOf(0.35f) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var progressLabel by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<SeparationResult?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var processingJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    // Dual-stem live audition mixer
    val auditionPlayer = remember { DualStemAuditionPlayer() }
    var isAuditionPlaying by remember { mutableStateOf(false) }
    var auditionPos by remember { mutableFloatStateOf(0f) }
    var vocalGain by remember { mutableFloatStateOf(1f) }
    var instGain by remember { mutableFloatStateOf(1f) }
    var listenOriginal by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { auditionPlayer.stop() }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            var name = "Audio Pilihan"
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) name = c.getString(0) ?: name
                }
            }
            selectedUri = uri.toString()
            selectedTitle = name
        }
    }

    val runSeparation: () -> Unit = {
        if (selectedUri.isBlank()) {
            onShowMessage("Pilih lagu terlebih dahulu.")
        } else {
            auditionPlayer.stop()
            isAuditionPlaying = false
            isProcessing = true
            progress = 0.03f
            progressLabel = "Menyiapkan pemisahan vokal & musik..."
            processingJob?.cancel()
            processingJob = scope.launch {
                val res = VocalSeparatorEngine.separate(
                    context = context,
                    uriString = selectedUri,
                    title = selectedTitle.ifBlank { "LEMBATA_SONG" },
                    mode = mode,
                    isolationStrength = strength,
                    airPreserve = airPreserve
                ) { p, lbl ->
                    progress = p
                    progressLabel = lbl
                }
                isProcessing = false
                processingJob = null
                res.onSuccess { sep ->
                    result = sep
                    auditionPos = 0f
                    vocalGain = 1f
                    instGain = 1f
                    listenOriginal = false
                    onStemsExported(sep.vocalFileName, sep.instrumentalFileName)
                }.onFailure { err ->
                    if (err.message != "Dibatalkan") {
                        onShowMessage(err.message ?: "Gagal memisahkan vokal dan musik.")
                    }
                }
            }
        }
    }

    val applyAuditionPreset: (Float, Float, Boolean) -> Unit = { vg, ig, orig ->
        vocalGain = vg
        instGain = ig
        listenOriginal = orig
        auditionPlayer.setMix(vg, ig, orig)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF060B32), Color(0xFF0B1752), Color(0xFF040720))))
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    auditionPlayer.stop()
                    onBack()
                },
                modifier = Modifier.testTag("sep_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Pemisah Vokal dengan Musik",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    "STFT Spectral FFT 2048-pt • WAV 44.1 kHz",
                    style = MaterialTheme.typography.labelSmall,
                    color = VocalViolet
                )
            }
            IconButton(
                onClick = { filePicker.launch(arrayOf("audio/*", "video/*")) },
                modifier = Modifier.testTag("sep_pick_file_button")
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = "Pilih file", tint = ext.goldAccent)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Source card
            Surface(modifier = Modifier.fillMaxWidth(), color = SepCard, shape = RoundedCornerShape(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(VocalViolet.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AudioFile, contentDescription = null, tint = VocalViolet)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (selectedTitle.isNotBlank()) selectedTitle else "Pilih Lagu untuk Dipisahkan",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Ekspor otomatis 2 WAV ke Music/LEMBATA_STEMS/",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = { showPicker = true },
                        enabled = !isProcessing,
                        colors = ButtonDefaults.buttonColors(containerColor = VocalViolet, contentColor = Color(0xFF140928)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("sep_choose_song_button")
                    ) {
                        Text("Pilih", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Separation Mode Selector
            Surface(modifier = Modifier.fillMaxWidth(), color = SepCard, shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Mode Pemisahan Profesional", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    SeparationMode.entries.forEach { m ->
                        val selected = mode == m
                        Surface(
                            onClick = { mode = m },
                            color = if (selected) VocalViolet.copy(alpha = 0.18f) else SepElevated,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (selected) 1.5.dp else 0.dp,
                                    color = if (selected) VocalViolet else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    when (m) {
                                        SeparationMode.STUDIO_BALANCED -> Icons.Default.AutoAwesome
                                        SeparationMode.VOCAL_FOCUS -> Icons.Default.Mic
                                        SeparationMode.KARAOKE_PRO -> Icons.Default.MusicNote
                                    },
                                    contentDescription = null,
                                    tint = if (selected) VocalViolet else Color.White.copy(alpha = 0.65f)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.label, color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text(m.desc, color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                                }
                                if (selected) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Aktif", tint = VocalViolet)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(2.dp))
                    // Strength slider
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Ketajaman Isolasi", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                        Text("${(strength * 100).roundToInt()}%", color = VocalViolet, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Slider(
                        value = strength,
                        onValueChange = { strength = it },
                        valueRange = 0.4f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = VocalViolet, activeTrackColor = VocalViolet)
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Kejernihan Konsonan (Air 4.6 kHz+)", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                        Text("${(airPreserve * 100).roundToInt()}%", color = InstCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Slider(
                        value = airPreserve,
                        onValueChange = { airPreserve = it },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = InstCyan, activeTrackColor = InstCyan)
                    )
                }
            }

            // Primary Process CTA
            Button(
                onClick = runSeparation,
                enabled = !isProcessing && selectedUri.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent, contentColor = Color(0xFF1A1200)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("sep_start_button")
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp, color = Color(0xFF1A1200))
                    Spacer(Modifier.width(10.dp))
                    Text("Memproses ${(progress * 100).roundToInt()}%...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.GraphicEq, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Pisahkan Vokal & Musik Sekarang", fontWeight = FontWeight.Bold)
                }
            }

            if (isProcessing) {
                Surface(modifier = Modifier.fillMaxWidth(), color = SepElevated, shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(progressLabel, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            OutlinedButton(
                                onClick = {
                                    processingJob?.cancel()
                                    processingJob = null
                                    isProcessing = false
                                    onShowMessage("Pemisahan dibatalkan.")
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Batal", color = Color(0xFFFF6B6B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = VocalViolet,
                            trackColor = Color.White.copy(alpha = 0.12f)
                        )
                    }
                }
            }

            // Dual-Stem Audition Mixer & Exported Files
            result?.let { sep ->
                if (!sep.isStereoSource) {
                    Surface(modifier = Modifier.fillMaxWidth(), color = Color(0xFF332610), shape = RoundedCornerShape(14.dp)) {
                        Text(
                            "Catatan: File sumber terdeteksi mono. Pemisahan menggunakan filter harmonik spektral STFT (140 Hz–3.6 kHz).",
                            color = Color(0xFFFFD180),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, InstCyan.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
                    color = SepCard,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Mixer Perbandingan A/B", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            Button(
                                onClick = {
                                    if (isAuditionPlaying) {
                                        auditionPlayer.stop()
                                        isAuditionPlaying = false
                                    } else {
                                        auditionPlayer.setMix(vocalGain, instGain, listenOriginal)
                                        isAuditionPlaying = true
                                        auditionPlayer.start(scope, sep) { frac, playing ->
                                            auditionPos = frac
                                            isAuditionPlaying = playing
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isAuditionPlaying) Color(0xFFE5534B) else InstCyan,
                                    contentColor = Color(0xFF041410)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("sep_audition_play_button")
                            ) {
                                Icon(if (isAuditionPlaying) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isAuditionPlaying) "Stop" else "Putar", fontWeight = FontWeight.Bold)
                            }
                        }

                        // Dual waveforms
                        StemWaveformBar("VOKAL", sep.vocalWaveform, VocalViolet, auditionPos)
                        StemWaveformBar("MUSIK", sep.instrumentalWaveform, InstCyan, auditionPos)

                        Slider(
                            value = auditionPos,
                            onValueChange = {
                                auditionPos = it
                                auditionPlayer.seekToFraction(it, sep.totalFrames)
                            },
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = ext.goldAccent)
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            val curMs = (auditionPos * sep.durationMs).toLong()
                            val curSec = (curMs / 1000L).coerceAtLeast(0L)
                            val totSec = (sep.durationMs / 1000L).coerceAtLeast(0L)
                            Text(String.format("%d:%02d", curSec / 60L, curSec % 60L), fontSize = 11.sp, color = Color.White.copy(alpha = 0.72f))
                            Text(String.format("%d:%02d", totSec / 60L, totSec % 60L), fontSize = 11.sp, color = Color.White.copy(alpha = 0.72f))
                        }

                        // Quick A/B preset pills
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuickMixPill("Asli", listenOriginal, Color(0xFFFFB74D), Modifier.weight(1f)) {
                                applyAuditionPreset(1f, 1f, true)
                            }
                            QuickMixPill("Vokal", !listenOriginal && vocalGain > 0.5f && instGain < 0.1f, VocalViolet, Modifier.weight(1f)) {
                                applyAuditionPreset(1f, 0f, false)
                            }
                            QuickMixPill("Karaoke", !listenOriginal && instGain > 0.5f && vocalGain < 0.1f, InstCyan, Modifier.weight(1f)) {
                                applyAuditionPreset(0f, 1f, false)
                            }
                            QuickMixPill("Mix", !listenOriginal && vocalGain > 0.4f && instGain > 0.4f, ext.goldAccent, Modifier.weight(1f)) {
                                applyAuditionPreset(1f, 1f, false)
                            }
                        }

                        // Independent Vocal / Instrumental gain faders
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Volume Vokal", color = VocalViolet, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("${(vocalGain * 100).roundToInt()}%", color = Color.White, fontSize = 12.sp)
                            }
                            Slider(
                                value = vocalGain,
                                onValueChange = {
                                    vocalGain = it
                                    listenOriginal = false
                                    auditionPlayer.setMix(it, instGain, false)
                                },
                                valueRange = 0f..1.25f,
                                colors = SliderDefaults.colors(thumbColor = VocalViolet, activeTrackColor = VocalViolet)
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Volume Musik / Instrumental", color = InstCyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("${(instGain * 100).roundToInt()}%", color = Color.White, fontSize = 12.sp)
                            }
                            Slider(
                                value = instGain,
                                onValueChange = {
                                    instGain = it
                                    listenOriginal = false
                                    auditionPlayer.setMix(vocalGain, it, false)
                                },
                                valueRange = 0f..1.25f,
                                colors = SliderDefaults.colors(thumbColor = InstCyan, activeTrackColor = InstCyan)
                            )
                            val totalG = (vocalGain + instGain).coerceAtLeast(0.01f)
                            val vocRatio = (vocalGain / totalG).coerceIn(0f, 1f)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(InstCyan.copy(alpha = 0.85f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(vocRatio)
                                            .height(8.dp)
                                            .background(VocalViolet)
                                    )
                                }
                                Surface(
                                    onClick = { applyAuditionPreset(1f, 1f, false) },
                                    color = SepElevated,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                        Text("Reset Mix", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Open saved stems directly in music player
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    auditionPlayer.stop()
                                    isAuditionPlaying = false
                                    onPlayExportedFile(sep.vocalUri, sep.vocalFileName)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("sep_open_vocal_button")
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = null, tint = VocalViolet, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Buka Vokal", color = VocalViolet, maxLines = 1, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    auditionPlayer.stop()
                                    isAuditionPlaying = false
                                    onPlayExportedFile(sep.instrumentalUri, sep.instrumentalFileName)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("sep_open_inst_button")
                            ) {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = InstCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Buka Musik", color = InstCyan, maxLines = 1, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Text(
                            "Tersimpan di Music/LEMBATA_STEMS/\n• ${sep.vocalFileName}\n• ${sep.instrumentalFileName}",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showPicker) {
        ModalBottomSheet(onDismissRequest = { showPicker = false }, containerColor = SepCard) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Pilih Lagu", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Surface(
                        onClick = {
                            showPicker = false
                            filePicker.launch(arrayOf("audio/*", "video/*"))
                        },
                        color = VocalViolet.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = VocalViolet, modifier = Modifier.size(18.dp))
                            Text("File Lain", color = VocalViolet, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }
                }
                if (audioTracks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                        Text("Belum ada lagu. Pilih 'File Lain' dari penyimpanan HP.", color = Color.White.copy(alpha = 0.65f))
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(360.dp)) {
                        items(audioTracks, key = { it.uri }) { tr ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedUri = tr.uri
                                        selectedTitle = tr.displayName
                                        showPicker = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = VocalViolet)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tr.displayName, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(tr.artist ?: "Unknown", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
                                }
                                if (tr.uri == selectedUri) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Dipilih", tint = VocalViolet)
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
private fun StemWaveformBar(label: String, wave: FloatArray, color: Color, playhead: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color, letterSpacing = 1.sp)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0A0F18))
        ) {
            val w = size.width
            val h = size.height
            val mid = h / 2f
            val bw = w / wave.size
            wave.forEachIndexed { i, v ->
                val active = i.toFloat() / wave.size <= playhead
                val bh = (v * h * 0.82f).coerceAtLeast(3f)
                drawRoundRect(
                    color = if (active) color else color.copy(alpha = 0.34f),
                    topLeft = Offset(i * bw + 1f, mid - bh / 2f),
                    size = Size((bw - 2f).coerceAtLeast(1.5f), bh),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
            val px = playhead.coerceIn(0f, 1f) * w
            drawLine(Color.White, Offset(px, 0f), Offset(px, h), strokeWidth = 2f)
        }
    }
}

@Composable
private fun QuickMixPill(label: String, selected: Boolean, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = if (selected) color else SepElevated,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                color = if (selected) Color(0xFF0B0E14) else Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
}
