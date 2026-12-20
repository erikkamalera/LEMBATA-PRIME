package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.core.database.MediaItemEntity
import com.example.media.AudioPcmDecoder
import com.example.media.KaraokeTrackInfo
import com.example.media.SavedVocalTake
import com.example.media.VocalMixSettings
import com.example.media.VocalProximityStatus
import com.example.media.VocalRecordMode
import com.example.media.VocalRecordTelemetry
import com.example.media.VocalRecorderEngine
import com.example.media.VocalTakeRecord
import com.example.media.VocalTakeSessionStore
import com.example.media.isHeadsetOutputConnected
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

private val VrPanel = Color(0xFF232A34)
private val VrCard = Color(0xFF1B212A)
private val VrAccent = Color(0xFFFF7A2F)
private val VrGreen = Color(0xFF47D16C)
private val VrRed = Color(0xFFFF4F5E)
private val VrCyan = Color(0xFF56D4DD)
private val VrPurple = Color(0xFFA97BFF)
private val VrGold = Color(0xFFFFC857)

@Composable
internal fun VocalRecorderPanel(
    audioTracks: List<MediaItemEntity> = emptyList(),
    refreshKey: Int = 0,
    onStopBeatPlayback: () -> Unit,
    onVocalSaved: (uri: String, fileName: String) -> Unit,
    onPlayVocal: (uri: String, fileName: String) -> Unit,
    onOpenPitchCorrection: (VocalTakeRecord) -> Unit = {},
    onOpenVocalMixing: (VocalTakeRecord) -> Unit = {},
    onOpenAudioMastering: (VocalTakeRecord) -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember { VocalRecorderEngine() }

    var selectedMode by remember { mutableStateOf(VocalRecordMode.CLOSE_15CM) }
    var gateSensitivity by remember { mutableFloatStateOf(0.55f) }
    var telemetry by remember { mutableStateOf(VocalRecordTelemetry()) }
    var hasPendingTake by remember { mutableStateOf(false) }
    var showModeDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showKaraokePicker by remember { mutableStateOf(false) }
    var takeNameInput by remember { mutableStateOf("Vokal_15cm_${(System.currentTimeMillis() / 1000) % 10000}") }
    var isSaving by remember { mutableStateOf(false) }
    val savedTakes = remember { mutableStateListOf<SavedVocalTake>() }
    var takeRecords by remember { mutableStateOf<List<VocalTakeRecord>>(emptyList()) }

    LaunchedEffect(refreshKey) {
        takeRecords = VocalTakeSessionStore.loadAll(context)
    }

    // Karaoke state
    var karaokeTrack by remember { mutableStateOf<KaraokeTrackInfo?>(null) }
    var isDecodingKaraoke by remember { mutableStateOf(false) }
    var decodeProgress by remember { mutableFloatStateOf(0f) }
    var karaokeStartMs by remember { mutableLongStateOf(0L) }
    var monitorVolume by remember { mutableFloatStateOf(0.72f) }
    var mixSettings by remember { mutableStateOf(VocalMixSettings()) }
    var usingHeadset by remember { mutableStateOf(isHeadsetOutputConnected(context)) }

    // Refresh headset detection periodically while idle
    LaunchedEffect(telemetry.isRecording) {
        while (!telemetry.isRecording) {
            usingHeadset = isHeadsetOutputConnected(context)
            delay(2000L)
        }
    }

    DisposableEffect(Unit) {
        onDispose { recorder.stopRecording() }
    }

    val loadKaraokeUri: (String, String) -> Unit = { uriStr, displayTitle ->
        isDecodingKaraoke = true
        decodeProgress = 0.05f
        karaokeStartMs = 0L
        scope.launch {
            val res = AudioPcmDecoder.decodeTrack(
                context = context,
                uriString = uriStr,
                title = displayTitle,
                maxSeconds = 240,
                onProgress = { p -> decodeProgress = p }
            )
            isDecodingKaraoke = false
            res.onSuccess { decoded ->
                karaokeTrack = KaraokeTrackInfo(
                    uri = decoded.uri,
                    title = decoded.title,
                    durationMs = decoded.durationMs,
                    pcm = decoded.pcm,
                    waveform = decoded.waveform
                )
                onShowMessage("Audio karaoke siap: ${decoded.title}")
            }.onFailure { err ->
                karaokeTrack = null
                onShowMessage(err.message ?: "Gagal membaca file audio karaoke.")
            }
        }
    }

    // Zero-permission file picker for karaoke audio
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            var resolvedName = uri.lastPathSegment?.substringAfterLast('/') ?: "Audio Karaoke"
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) resolvedName = c.getString(idx) ?: resolvedName
                    }
                }
            }
            loadKaraokeUri(uri.toString(), resolvedName)
        }
    }

    // Zero-permission file picker to import any existing vocal/audio into the 3-dot post-production pipeline
    val importSessionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            var resolvedName = uri.lastPathSegment?.substringAfterLast('/') ?: "Audio_Vokal.wav"
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) resolvedName = c.getString(idx) ?: resolvedName
                    }
                }
            }
            val imported = VocalTakeRecord(
                id = UUID.randomUUID().toString(),
                vocalUri = uri.toString(),
                vocalFileName = resolvedName,
                durationMs = 0L,
                modeLabel = "Impor"
            )
            scope.launch {
                takeRecords = VocalTakeSessionStore.upsert(context, imported)
                onShowMessage("Audio siap diolah via menu ⋮: $resolvedName")
            }
        }
    }

    val startCapture: (VocalRecordMode) -> Unit = { mode ->
        selectedMode = mode
        usingHeadset = isHeadsetOutputConnected(context)
        recorder.setGateSensitivity(gateSensitivity)
        recorder.setKaraokeMonitorVolume(monitorVolume)
        onStopBeatPlayback()
        hasPendingTake = false
        telemetry = VocalRecordTelemetry(
            isRecording = true,
            status = VocalProximityStatus.STANDBY,
            usingHeadset = usingHeadset,
            karaokeActive = karaokeTrack != null,
            karaokeDurationMs = karaokeTrack?.durationMs ?: 0L
        )
        recorder.startRecording(
            context = context,
            scope = scope,
            mode = mode,
            karaoke = karaokeTrack,
            karaokeStartMs = karaokeStartMs,
            onTelemetry = { t -> telemetry = t },
            onError = { msg ->
                telemetry = VocalRecordTelemetry()
                onShowMessage(msg)
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showModeDialog = true
        } else {
            onShowMessage("Izin mikrofon diperlukan untuk merekam vokal.")
        }
    }

    val onStartClicked: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            showModeDialog = true
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val onStopClicked: () -> Unit = {
        recorder.stopRecording()
        val hasTake = telemetry.durationMs >= 250L || recorder.hasCapturedTake
        telemetry = telemetry.copy(isRecording = false, status = VocalProximityStatus.STANDBY)
        hasPendingTake = hasTake
        if (hasTake) {
            val stamp = (System.currentTimeMillis() / 1000) % 10000
            takeNameInput = if (recorder.hasKaraokeInTake) {
                "Karaoke_15cm_$stamp"
            } else if (selectedMode == VocalRecordMode.CLOSE_15CM) {
                "Vokal_15cm_$stamp"
            } else {
                "Vokal_$stamp"
            }
            mixSettings = VocalMixSettings(
                vocalGain = 1.15f,
                musicGain = 0.80f,
                vocalOffsetMs = recorder.recommendedOffsetMs
            )
            if (recorder.hasKaraokeInTake) {
                showSaveDialog = true
                onShowMessage("Rekaman karaoke selesai! Simpan vokal terpisah & hasil menyatu dengan musik.")
            } else {
                onShowMessage("Rekaman selesai. Tekan Simpan WAV untuk menyimpan vokal jernih.")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    "REKAM VOKAL & KARAOKE",
                    color = VrAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp
                )
                Text(
                    "44.1 kHz • Anti bising jarak jauh & peredam musik",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp
                )
            }
            Surface(
                color = if (selectedMode == VocalRecordMode.CLOSE_15CM) VrGreen.copy(alpha = 0.18f) else VrPanel,
                shape = RoundedCornerShape(10.dp),
                onClick = { if (!telemetry.isRecording) showModeDialog = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.Shield,
                        contentDescription = "Mode jarak",
                        tint = if (selectedMode == VocalRecordMode.CLOSE_15CM) VrGreen else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        selectedMode.shortLabel,
                        color = if (selectedMode == VocalRecordMode.CLOSE_15CM) VrGreen else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Karaoke Selector & Anti-Bleed Routing Card
        KaraokeSelectorCard(
            karaokeTrack = karaokeTrack,
            isDecoding = isDecodingKaraoke,
            decodeProgress = decodeProgress,
            isRecording = telemetry.isRecording,
            usingHeadset = usingHeadset,
            startPositionMs = karaokeStartMs,
            monitorVolume = monitorVolume,
            onOpenPicker = { showKaraokePicker = true },
            onClearTrack = {
                karaokeTrack = null
                karaokeStartMs = 0L
            },
            onStartPositionChange = { karaokeStartMs = it },
            onMonitorVolumeChange = {
                monitorVolume = it
                recorder.setKaraokeMonitorVolume(it)
            }
        )

        // Live Proximity & Waveform Monitor Card
        val statusColor by animateColorAsState(
            targetValue = when (telemetry.status) {
                VocalProximityStatus.IDEAL_15CM -> VrGreen
                VocalProximityStatus.TOO_CLOSE -> VrRed
                VocalProximityStatus.TOO_FAR -> VrCyan
                VocalProximityStatus.STANDBY -> Color.White.copy(alpha = 0.7f)
            },
            label = "prox_color"
        )
        Surface(
            color = VrPanel,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, if (telemetry.isRecording) statusColor.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (telemetry.isRecording) VrRed else Color.Gray)
                        )
                        Text(
                            formatRecordDuration(telemetry.durationMs),
                            color = Color.White,
                            fontSize = 20.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Text(
                        "${telemetry.rmsDb.roundToInt()} dBFS",
                        color = statusColor,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Live Karaoke Progress Bar when recording with karaoke
                if (telemetry.isRecording && telemetry.karaokeActive && telemetry.karaokeDurationMs > 0L) {
                    val kp = (telemetry.karaokePositionMs.toFloat() / telemetry.karaokeDurationMs.toFloat()).coerceIn(0f, 1f)
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Iringan Karaoke", color = VrPurple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${formatKaraokeTime(telemetry.karaokePositionMs)} / ${formatKaraokeTime(telemetry.karaokeDurationMs)}",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        LinearProgressIndicator(
                            progress = { kp },
                            color = VkProgressColor,
                            trackColor = VrCard,
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                        )
                    }
                }

                // Live scrolling waveform
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VrCard)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (telemetry.waveform.isEmpty() && !telemetry.isRecording) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = Color.White.copy(alpha = 0.3f))
                            Text(
                                if (karaokeTrack != null) "Siap rekam karaoke (musik tidak ikut terekam)"
                                else "Tekan Mulai Rekam untuk memilih jarak 15 cm",
                                color = Color.White.copy(alpha = 0.48f),
                                fontSize = 11.5.sp
                            )
                        }
                    } else {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val bars = telemetry.waveform
                            if (bars.isNotEmpty()) {
                                val step = size.width / 48f
                                val mid = size.height / 2f
                                bars.forEachIndexed { idx, amp ->
                                    val x = idx * step + step / 2f
                                    val half = (amp * size.height * 0.48f).coerceAtLeast(3f)
                                    drawLine(
                                        color = statusColor,
                                        start = Offset(x, mid - half),
                                        end = Offset(x, mid + half),
                                        strokeWidth = 3.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                }

                // Proximity & Gate indicator pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        telemetry.status.label,
                        color = statusColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (telemetry.isRecording && (selectedMode == VocalRecordMode.CLOSE_15CM || telemetry.karaokeActive)) {
                        val badgeText = when {
                            telemetry.gateOpen -> "VOKAL AKTIF"
                            telemetry.echoSuppressed -> "MUSIK TEREDAM"
                            else -> "BISING TERBLOKIR"
                        }
                        val badgeCol = if (telemetry.gateOpen) VrGreen else VrCyan
                        Surface(
                            color = badgeCol.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                badgeText,
                                color = badgeCol,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Peak meter bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(telemetry.peakLevel.coerceIn(0f, 1f))
                            .height(8.dp)
                            .background(statusColor)
                    )
                }
            }
        }

        // Sensitivity slider for 15 cm mode
        if (selectedMode == VocalRecordMode.CLOSE_15CM) {
            Surface(color = VrPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Filter Jarak 15 cm (Blokir Bising & Bocor)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            when {
                                gateSensitivity >= 0.72f -> "Ketat"
                                gateSensitivity >= 0.40f -> "Ideal"
                                else -> "Halus"
                            },
                            color = VrGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = gateSensitivity,
                        onValueChange = {
                            gateSensitivity = it
                            recorder.setGateSensitivity(it)
                        },
                        valueRange = 0.15f..0.95f,
                        colors = SliderDefaults.colors(thumbColor = VrGreen, activeTrackColor = VrGreen)
                    )
                    Text(
                        "Geser ke kanan jika rekaman karaoke tanpa headset atau suasana ramai agar musik & bising tidak ikut masuk.",
                        color = Color.White.copy(alpha = 0.58f),
                        fontSize = 10.5.sp
                    )
                }
            }
        }

        // Primary Record / Stop / Save Buttons
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = if (telemetry.isRecording) onStopClicked else onStartClicked,
                enabled = !isDecodingKaraoke,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (telemetry.isRecording) VrRed else VrAccent,
                    contentColor = Color(0xFF140A02)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(52.dp).testTag("vocal_record_toggle_btn")
            ) {
                Icon(
                    if (telemetry.isRecording) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        telemetry.isRecording -> "Berhenti"
                        karaokeTrack != null -> "Mulai Rekam Karaoke"
                        else -> "Mulai Rekam Vokal"
                    },
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp
                )
            }
            if (hasPendingTake && !telemetry.isRecording) {
                Button(
                    onClick = { showSaveDialog = true },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = VrGreen, contentColor = Color(0xFF041410)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(52.dp).testTag("vocal_save_wav_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (recorder.hasKaraokeInTake) "Simpan 2 File" else "Simpan WAV", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Saved Vocal Sessions (persisted) — each take has a 3-dot menu for Pitch Correction, Mixing & Mastering
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "HASIL REKAMAN (Music/LEMBATA_VOCALS/)",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Tap ⋮ untuk Pitch Correction, Mixing & Mastering",
                    color = VrGold,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Surface(
                onClick = { importSessionLauncher.launch(arrayOf("audio/*")) },
                color = VrCyan.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("vocal_import_session_btn")
            ) {
                Text(
                    "+ Impor Audio",
                    color = VrCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
        }
        if (takeRecords.isNotEmpty()) {
            takeRecords.forEach { record ->
                VocalTakeRecordCard(
                    record = record,
                    onPlay = { uri, name -> onPlayVocal(uri, name) },
                    onShare = { uri, name -> shareStudioAudioUri(context, uri, name, onShowMessage) },
                    onOpenPitchCorrection = { onOpenPitchCorrection(record) },
                    onOpenVocalMixing = { onOpenVocalMixing(record) },
                    onOpenAudioMastering = { onOpenAudioMastering(record) },
                    onDeleteFromList = {
                        scope.launch {
                            takeRecords = VocalTakeSessionStore.delete(context, record.id)
                            onShowMessage("Dihapus dari daftar sesi (file WAV tetap aman di Music/LEMBATA_VOCALS/).")
                        }
                    }
                )
            }
        } else if (savedTakes.isNotEmpty()) {
            Text(
                "HASIL REKAMAN (Music/LEMBATA_VOCALS/)",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            savedTakes.forEach { take ->
                val isMix = take.kind == "MIX"
                val accent = if (isMix) VrAccent else VrGreen
                Surface(color = VrPanel, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isMix) Icons.Default.MusicNote else Icons.Default.Mic,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                take.fileName,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                formatRecordDuration(take.durationMs),
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        IconButton(onClick = { onPlayVocal(take.uri, take.fileName) }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Putar rekaman", tint = accent)
                        }
                    }
                }
            }
        }
    }

    // Karaoke picker dialog (from phone file OR app library)
    if (showKaraokePicker) {
        KaraokePickerDialog(
            audioTracks = audioTracks,
            onPickFromFile = {
                showKaraokePicker = false
                filePickerLauncher.launch(arrayOf("audio/*"))
            },
            onSelectLibraryTrack = { track ->
                showKaraokePicker = false
                loadKaraokeUri(track.uri, track.displayName)
            },
            onDismiss = { showKaraokePicker = false }
        )
    }

    // Pre-record Mode Dialog
    if (showModeDialog) {
        AlertDialog(
            onDismissRequest = { showModeDialog = false },
            containerColor = VrPanel,
            title = {
                Text("Pilih Jarak Rekam Vokal", color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (karaokeTrack != null) {
                            if (usingHeadset) {
                                "Karaoke aktif dengan Headset. Musik tidak akan bocor ke rekaman vokal."
                            } else {
                                "Karaoke aktif tanpa Headset. Mode Anti-Bocor (AEC + NLMS) akan otomatis aktif agar musik speaker tidak ikut terekam."
                            }
                        } else {
                            "Pilih mode sebelum mulai merekam untuk hasil vokal paling jernih:"
                        },
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp
                    )
                    VocalRecordMode.entries.forEach { mode ->
                        val active = selectedMode == mode
                        val accent = if (mode == VocalRecordMode.CLOSE_15CM) VrGreen else VrCyan
                        Surface(
                            color = if (active) accent.copy(alpha = 0.16f) else VrCard,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (active) 1.6.dp else 1.dp,
                                    color = if (active) accent else Color.White.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedMode = mode }
                                .testTag("vocal_mode_${mode.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    if (active) Icons.Default.CheckCircle else Icons.Default.Mic,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(mode.label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        if (mode == VocalRecordMode.CLOSE_15CM) {
                                            Surface(color = VrGreen, shape = RoundedCornerShape(4.dp)) {
                                                Text(
                                                    "REKOMENDASI",
                                                    color = Color(0xFF041410),
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(mode.description, color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showModeDialog = false
                        startCapture(selectedMode)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VrAccent, contentColor = Color(0xFF140A02)),
                    modifier = Modifier.testTag("vocal_confirm_start_btn")
                ) {
                    Text("Mulai Rekam (${selectedMode.shortLabel})", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showModeDialog = false }) {
                    Text("Batal", color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }

    // Dual Save Dialog (Separated Vocal + Mixed Karaoke)
    if (showSaveDialog) {
        SaveVocalKaraokeDialog(
            hasKaraoke = recorder.hasKaraokeInTake,
            karaokeTitle = karaokeTrack?.title,
            takeNameInput = takeNameInput,
            mixSettings = mixSettings,
            isSaving = isSaving,
            onTakeNameChange = { takeNameInput = it },
            onMixSettingsChange = { mixSettings = it },
            onSaveBoth = {
                isSaving = true
                // Capture karaoke link metadata BEFORE clearCapturedTake() resets it
                val capturedKaraokeUri = recorder.karaokeUriForSave
                val capturedKaraokeTitle = recorder.karaokeTitleForSave
                val capturedKaraokeStartFrame = recorder.karaokeStartFrameForSave
                val capturedOffsetMs = mixSettings.vocalOffsetMs
                scope.launch {
                    val res = recorder.saveCapturedKaraokePair(context, takeNameInput, mixSettings)
                    isSaving = false
                    res.onSuccess { pair ->
                        savedTakes.add(0, pair.vocalTake)
                        savedTakes.add(0, pair.mixTake)
                        val record = VocalTakeRecord(
                            id = UUID.randomUUID().toString(),
                            vocalUri = pair.vocalTake.uri,
                            vocalFileName = pair.vocalTake.fileName,
                            durationMs = pair.vocalTake.durationMs,
                            modeLabel = pair.vocalTake.modeLabel,
                            karaokeUri = capturedKaraokeUri,
                            karaokeTitle = capturedKaraokeTitle,
                            karaokeStartFrame = capturedKaraokeStartFrame,
                            recommendedOffsetMs = capturedOffsetMs,
                            mixPreviewUri = pair.mixTake.uri,
                            mixPreviewFileName = pair.mixTake.fileName
                        )
                        takeRecords = VocalTakeSessionStore.upsert(context, record)
                        hasPendingTake = false
                        recorder.clearCapturedTake()
                        showSaveDialog = false
                        onVocalSaved(pair.mixTake.uri, "${pair.mixTake.fileName} & ${pair.vocalTake.fileName}")
                    }.onFailure { err ->
                        onShowMessage(err.message ?: "Gagal menyimpan hasil rekaman karaoke.")
                    }
                }
            },
            onSaveVocalOnly = {
                isSaving = true
                val capturedKaraokeUri = recorder.karaokeUriForSave
                val capturedKaraokeTitle = recorder.karaokeTitleForSave
                val capturedKaraokeStartFrame = recorder.karaokeStartFrameForSave
                val capturedOffsetMs = recorder.recommendedOffsetMs
                scope.launch {
                    val res = recorder.saveCapturedWav(context, takeNameInput)
                    isSaving = false
                    res.onSuccess { take ->
                        savedTakes.add(0, take)
                        val record = VocalTakeRecord(
                            id = UUID.randomUUID().toString(),
                            vocalUri = take.uri,
                            vocalFileName = take.fileName,
                            durationMs = take.durationMs,
                            modeLabel = take.modeLabel,
                            karaokeUri = capturedKaraokeUri,
                            karaokeTitle = capturedKaraokeTitle,
                            karaokeStartFrame = capturedKaraokeStartFrame,
                            recommendedOffsetMs = capturedOffsetMs
                        )
                        takeRecords = VocalTakeSessionStore.upsert(context, record)
                        hasPendingTake = false
                        recorder.clearCapturedTake()
                        showSaveDialog = false
                        onVocalSaved(take.uri, take.fileName)
                    }.onFailure { err ->
                        onShowMessage(err.message ?: "Gagal menyimpan rekaman vokal.")
                    }
                }
            },
            onDismiss = { showSaveDialog = false }
        )
    }
}

@Composable
private fun VocalTakeRecordCard(
    record: VocalTakeRecord,
    onPlay: (uri: String, fileName: String) -> Unit,
    onShare: (uri: String, fileName: String) -> Unit,
    onOpenPitchCorrection: () -> Unit,
    onOpenVocalMixing: () -> Unit,
    onOpenAudioMastering: () -> Unit,
    onDeleteFromList: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val primaryUri = record.masteredUri ?: record.proMixedUri ?: record.mixPreviewUri ?: record.pitchCorrectedUri ?: record.vocalUri
    val primaryName = record.masteredFileName ?: record.proMixedFileName ?: record.mixPreviewFileName ?: record.pitchCorrectedFileName ?: record.vocalFileName
    val accent = when {
        !record.masteredUri.isNullOrBlank() -> VrGold
        !record.proMixedUri.isNullOrBlank() -> VrAccent
        !record.pitchCorrectedUri.isNullOrBlank() -> VrCyan
        else -> VrGreen
    }

    Surface(
        color = VrPanel,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (!record.karaokeUri.isNullOrBlank()) Icons.Default.MusicNote else Icons.Default.Mic,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        record.vocalFileName,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            formatRecordDuration(record.durationMs),
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        if (!record.karaokeTitle.isNullOrBlank()) {
                            Text(
                                "• ${record.karaokeTitle}",
                                color = VrPurple.copy(alpha = 0.9f),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { onPlay(primaryUri, primaryName) },
                    modifier = Modifier.testTag("vocal_take_play_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Putar rekaman", tint = accent)
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("vocal_take_more_menu_btn")
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "Menu olah vokal",
                            tint = Color.White
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = VrCard
                    ) {
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text("Pitch Correction (Manual)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("YIN <2 ct, Auto Key & piano-roll presisi", color = Color.White.copy(alpha = 0.62f), fontSize = 10.5.sp)
                                }
                            },
                            leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, tint = VrCyan) },
                            onClick = {
                                menuExpanded = false
                                onOpenPitchCorrection()
                            },
                            modifier = Modifier.testTag("menu_pitch_correction")
                        )
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text("Mixing Vokal Pro", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("4-Band EQ, Comp dB, Allpass Reverb + Auto Balance", color = Color.White.copy(alpha = 0.62f), fontSize = 10.5.sp)
                                }
                            },
                            leadingIcon = { Icon(Icons.Default.Equalizer, contentDescription = null, tint = VrAccent) },
                            onClick = {
                                menuExpanded = false
                                onOpenVocalMixing()
                            },
                            modifier = Modifier.testTag("menu_vocal_mixing")
                        )
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text("Mastering Audio Pro", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("K-Weighted LUFS, Multiband & Lookahead Limiter", color = Color.White.copy(alpha = 0.62f), fontSize = 10.5.sp)
                                }
                            },
                            leadingIcon = { Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VrGold) },
                            onClick = {
                                menuExpanded = false
                                onOpenAudioMastering()
                            },
                            modifier = Modifier.testTag("menu_audio_mastering")
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text("Bagikan Hasil Terbaik", color = VrGreen, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                    Text(primaryName, color = Color.White.copy(alpha = 0.56f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = VrGreen) },
                            onClick = {
                                menuExpanded = false
                                onShare(primaryUri, primaryName)
                            },
                            modifier = Modifier.testTag("menu_share_audio")
                        )
                        DropdownMenuItem(
                            text = { Text("Hapus dari daftar (file tetap aman)", color = VrRed, fontSize = 11.5.sp) },
                            leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = VrRed) },
                            onClick = {
                                menuExpanded = false
                                onDeleteFromList()
                            }
                        )
                    }
                }
            }

            // Pipeline status badges & quick play chips (horizontally scrollable for narrow phones)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PipelineBadge("VOKAL", VrGreen, true) { onPlay(record.vocalUri, record.vocalFileName) }
                if (!record.mixPreviewUri.isNullOrBlank()) {
                    PipelineBadge("KARAOKE", VrPurple, true) {
                        onPlay(record.mixPreviewUri, record.mixPreviewFileName ?: "Mix_Karaoke.wav")
                    }
                }
                if (record.isVocalPitchCorrected) {
                    PipelineBadge("PITCH ✓", VrCyan, true) {
                        onPlay(record.pitchCorrectedUri!!, record.pitchCorrectedFileName ?: "Pitch.wav")
                    }
                }
                if (!record.proMixedUri.isNullOrBlank()) {
                    PipelineBadge("MIX ✓", VrAccent, true) {
                        onPlay(record.proMixedUri, record.proMixedFileName ?: "Mix_Pro.wav")
                    }
                }
                if (!record.masteredUri.isNullOrBlank()) {
                    PipelineBadge("MASTER ✓", VrGold, true) {
                        onPlay(record.masteredUri, record.masteredFileName ?: "MASTER.wav")
                    }
                }
            }
            if (!record.appliedMixPreset.isNullOrBlank() || !record.appliedMasterPreset.isNullOrBlank()) {
                val summary = buildList {
                    record.appliedMixPreset?.let { add("Mix: $it") }
                    record.appliedMasterPreset?.let { add("Master: $it") }
                }.joinToString(" • ")
                Text(
                    summary,
                    color = Color.White.copy(alpha = 0.56f),
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PipelineBadge(
    label: String,
    color: Color,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (active) color.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = label,
            color = if (active) color else Color.White.copy(alpha = 0.5f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

private val VkProgressColor = VrPurple

private fun formatRecordDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    val tenths = (ms % 1000L) / 100L
    return String.format("%02d:%02d.%d", min, sec, tenths)
}

internal fun shareStudioAudioUri(
    context: Context,
    uriString: String,
    displayName: String,
    onShowMessage: (String) -> Unit
) {
    runCatching {
        val parsed = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, parsed)
            putExtra(Intent.EXTRA_SUBJECT, displayName)
            putExtra(Intent.EXTRA_TITLE, displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan $displayName"))
    }.onFailure {
        onShowMessage("Tidak dapat membagikan file audio ini di perangkat Anda.")
    }
}

@Composable
internal fun VocalPipelineStepper(
    activeStage: Int, // 1 = Pitch, 2 = Mix, 3 = Master
    pitchDone: Boolean,
    mixDone: Boolean,
    masterDone: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepPill("1. Pitch", activeStage == 1, pitchDone, VrCyan, Modifier.weight(1f))
        StepPill("2. Mixing", activeStage == 2, mixDone, VrAccent, Modifier.weight(1f))
        StepPill("3. Mastering", activeStage == 3, masterDone, VrGold, Modifier.weight(1f))
    }
}

@Composable
private fun StepPill(
    label: String,
    active: Boolean,
    done: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = when {
            active -> color.copy(alpha = 0.22f)
            done -> VrGreen.copy(alpha = 0.14f)
            else -> Color.White.copy(alpha = 0.05f)
        },
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.border(
            width = if (active) 1.dp else 0.dp,
            color = if (active) color.copy(alpha = 0.65f) else Color.Transparent,
            shape = RoundedCornerShape(8.dp)
        )
    ) {
        Text(
            text = if (done && !active) "$label ✓" else label,
            color = when {
                active -> color
                done -> VrGreen
                else -> Color.White.copy(alpha = 0.48f)
            },
            fontSize = 10.sp,
            fontWeight = if (active || done) FontWeight.Black else FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}
