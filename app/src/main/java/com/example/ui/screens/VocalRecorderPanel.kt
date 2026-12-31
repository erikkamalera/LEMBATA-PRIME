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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.media.VocalClipTimelineEngine
import com.example.media.VocalClipTimelineState
import com.example.media.VocalDistancePreset
import com.example.media.VocalMicInputMode
import com.example.media.VocalMixSettings
import com.example.media.VocalProximityStatus
import com.example.media.VocalRecordMode
import com.example.media.VocalRecordTelemetry
import com.example.media.VocalRecorderEngine
import com.example.media.VocalTakeBookmark
import com.example.media.VocalTakeQualityReport
import com.example.media.VocalTakeRecord
import com.example.media.VocalTakeSessionStore
import com.example.media.isHeadsetOutputConnected
import com.example.media.resolvePreferredInputRoute
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

private val VrPanel = Color(0xFF161922)
private val VrCard = Color(0xFF11131B)
private val VrHairline = Color(0xFF252938)
private val VrAccent = Color(0xFFFF7A2F)
private val VrGreen = Color(0xFF00E5B0)
private val VrRed = Color(0xFFFF4F5E)
private val VrCyan = Color(0xFF38BDF8)
private val VrPurple = Color(0xFFC084FC)
private val VrGold = Color(0xFFF5B942)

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

    var selectedMode by remember { mutableStateOf(VocalRecordMode.FAR_1M) }
    var distancePreset by remember { mutableStateOf(VocalDistancePreset.IDEAL_1M) }
    var gateSensitivity by remember { mutableFloatStateOf(VocalDistancePreset.IDEAL_1M.sensitivity) }
    var inputGain by remember { mutableFloatStateOf(1.0f) }
    var humNotchHz by remember { mutableIntStateOf(50) }
    var isCalibrating by remember { mutableStateOf(false) }
    var calibratedFloorDb by remember { mutableStateOf<Float?>(null) }
    var countInEnabled by remember { mutableStateOf(true) }
    var countInRemaining by remember { mutableIntStateOf(0) }
    var countInJob by remember { mutableStateOf<Job?>(null) }
    var telemetry by remember { mutableStateOf(VocalRecordTelemetry()) }
    var lastQualityReport by remember { mutableStateOf<VocalTakeQualityReport?>(null) }
    var hasPendingTake by remember { mutableStateOf(false) }
    var showModeDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showKaraokePicker by remember { mutableStateOf(false) }
    var takeNameInput by remember { mutableStateOf("Vokal_1m_${(System.currentTimeMillis() / 1000) % 10000}") }
    var isSaving by remember { mutableStateOf(false) }
    val savedTakes = remember { mutableStateListOf<SavedVocalTake>() }
    var takeRecords by remember { mutableStateOf<List<VocalTakeRecord>>(emptyList()) }

    // Non-destructive clip timeline editor state (live paused edit + post-take edit)
    var clipTimeline by remember { mutableStateOf(VocalClipTimelineState()) }
    var clipOriginalSamples by remember { mutableStateOf(ShortArray(0)) }
    val clipUndoStack = remember { mutableStateListOf<VocalClipTimelineState>() }
    val clipRedoStack = remember { mutableStateListOf<VocalClipTimelineState>() }
    val liveBookmarks = remember { mutableStateListOf<VocalTakeBookmark>() }
    var showLiveClipEditor by remember { mutableStateOf(false) }
    var isPreviewPlaying by remember { mutableStateOf(false) }

    val pushClipUndo: () -> Unit = {
        clipUndoStack.add(clipTimeline)
        if (clipUndoStack.size > 30) clipUndoStack.removeAt(0)
        clipRedoStack.clear()
    }
    val stopClipPreview: () -> Unit = {
        recorder.stopPreview()
        isPreviewPlaying = false
    }
    val toggleClipPreview: () -> Unit = {
        if (isPreviewPlaying) {
            stopClipPreview()
        } else {
            val rendered = VocalClipTimelineEngine.renderTimelinePcm(clipTimeline.clips)
            if (rendered.isEmpty()) {
                onShowMessage("Tidak ada klip aktif untuk diputar.")
            } else {
                val startAt = if (clipTimeline.playheadMs >= clipTimeline.totalDurationMs() - 120L) 0L else clipTimeline.playheadMs
                isPreviewPlaying = true
                recorder.playPreviewPcm(
                    mono = rendered,
                    startMs = startAt,
                    scope = scope,
                    onPositionMs = { pos -> clipTimeline = clipTimeline.copy(playheadMs = pos) },
                    onFinished = { isPreviewPlaying = false }
                )
            }
        }
    }
    val syncClipTimelineQuality: (VocalClipTimelineState) -> Unit = { st ->
        if (!telemetry.isRecording) {
            val rendered = VocalClipTimelineEngine.renderTimelinePcm(st.clips)
            if (rendered.isNotEmpty()) {
                lastQualityReport = VocalClipTimelineEngine.computeQualityForPcm(
                    mono = rendered,
                    activeMicLabel = telemetry.activeMicLabel,
                    noiseFloorDb = calibratedFloorDb
                )
            }
        }
    }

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
    var micInputMode by remember { mutableStateOf(VocalMicInputMode.AUTO) }
    var activeMicRoute by remember { mutableStateOf(resolvePreferredInputRoute(context, VocalMicInputMode.AUTO)) }

    // Refresh headset and microphone route detection periodically while idle
    LaunchedEffect(telemetry.isRecording, micInputMode) {
        activeMicRoute = resolvePreferredInputRoute(context, micInputMode)
        while (!telemetry.isRecording) {
            usingHeadset = isHeadsetOutputConnected(context)
            activeMicRoute = resolvePreferredInputRoute(context, micInputMode)
            delay(2000L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            countInJob?.cancel()
            recorder.stopMicCheck()
            recorder.stopRecording()
        }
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

    val launchRecordingNow: (VocalRecordMode) -> Unit = { mode ->
        selectedMode = mode
        usingHeadset = isHeadsetOutputConnected(context)
        val inputRoute = resolvePreferredInputRoute(context, micInputMode)
        activeMicRoute = inputRoute
        inputRoute.fallbackMessage?.let { onShowMessage(it) }
        recorder.stopMicCheck()
        recorder.setDistancePreset(distancePreset)
        recorder.setGateSensitivity(gateSensitivity)
        recorder.setInputGain(inputGain)
        recorder.setHumNotchHz(humNotchHz)
        recorder.setKaraokeMonitorVolume(monitorVolume)
        onStopBeatPlayback()
        stopClipPreview()
        showLiveClipEditor = false
        liveBookmarks.clear()
        clipUndoStack.clear()
        clipRedoStack.clear()
        clipTimeline = VocalClipTimelineState()
        clipOriginalSamples = ShortArray(0)
        hasPendingTake = false
        lastQualityReport = null
        telemetry = VocalRecordTelemetry(
            isRecording = true,
            status = VocalProximityStatus.STANDBY,
            usingHeadset = usingHeadset || inputRoute.isHeadsetMic,
            karaokeActive = karaokeTrack != null,
            karaokeDurationMs = karaokeTrack?.durationMs ?: 0L,
            activeMicLabel = inputRoute.label,
            usingHeadsetMic = inputRoute.isHeadsetMic,
            inputGain = inputGain,
            humNotchHz = humNotchHz
        )
        recorder.startRecording(
            context = context,
            scope = scope,
            mode = mode,
            karaoke = karaokeTrack,
            karaokeStartMs = karaokeStartMs,
            micInputMode = micInputMode,
            onTelemetry = { t -> telemetry = t },
            onError = { msg ->
                telemetry = VocalRecordTelemetry()
                onShowMessage(msg)
            }
        )
    }

    val startCapture: (VocalRecordMode) -> Unit = { mode ->
        countInJob?.cancel()
        if (countInEnabled) {
            onStopBeatPlayback()
            countInJob = scope.launch {
                for (sec in 3 downTo 1) {
                    countInRemaining = sec
                    delay(900L)
                }
                countInRemaining = 0
                launchRecordingNow(mode)
            }
        } else {
            countInRemaining = 0
            launchRecordingNow(mode)
        }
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

    val runRoomCalibration: () -> Unit = {
        if (!telemetry.isRecording && !isCalibrating) {
            isCalibrating = true
            onStopBeatPlayback()
            val calRoute = resolvePreferredInputRoute(context, micInputMode)
            activeMicRoute = calRoute
            calRoute.fallbackMessage?.let { onShowMessage(it) }
            onShowMessage("Diam sebentar (2 detik)... mengukur bising via ${calRoute.label}.")
            scope.launch {
                val res = recorder.calibrateRoomNoise(context, 2000L, micInputMode)
                isCalibrating = false
                res.onSuccess { cal ->
                    calibratedFloorDb = cal.noiseFloorDb
                    onShowMessage("Kalibrasi selesai! Lantai bising: ${cal.noiseFloorDb.roundToInt()} dBFS.")
                }.onFailure { err ->
                    onShowMessage(err.message ?: "Kalibrasi ruangan gagal.")
                }
            }
        }
    }

    val calibratePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runRoomCalibration()
        } else {
            onShowMessage("Izin mikrofon diperlukan untuk kalibrasi ruangan.")
        }
    }

    val onCalibrateClicked: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            runRoomCalibration()
        } else {
            calibratePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val runMicCheckToggle: () -> Unit = {
        if (telemetry.isMicChecking) {
            recorder.stopMicCheck()
            telemetry = VocalRecordTelemetry()
        } else if (!telemetry.isRecording && !isCalibrating) {
            onStopBeatPlayback()
            recorder.setInputGain(inputGain)
            recorder.setHumNotchHz(humNotchHz)
            recorder.startMicCheck(
                context = context,
                scope = scope,
                micInputMode = micInputMode,
                onTelemetry = { t -> telemetry = t },
                onError = { msg ->
                    telemetry = VocalRecordTelemetry()
                    onShowMessage(msg)
                }
            )
            onShowMessage("Cek Mic aktif. Coba bernyanyi untuk mengatur level & jarak ideal.")
        }
    }

    val micCheckPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) runMicCheckToggle()
        else onShowMessage("Izin mikrofon diperlukan untuk Cek Mic.")
    }

    val onMicCheckClicked: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) runMicCheckToggle()
        else micCheckPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val onStopClicked: () -> Unit = {
        scope.launch {
            stopClipPreview()
            showLiveClipEditor = false
            recorder.stopRecordingAndAwait()
            val hasTake = recorder.hasCapturedTake || telemetry.durationMs >= 250L
            lastQualityReport = if (hasTake) recorder.takeQualityReport else null
            telemetry = telemetry.copy(isRecording = false, isPaused = false, isMicChecking = false, status = VocalProximityStatus.STANDBY)
            hasPendingTake = hasTake
            if (hasTake) {
                val captured = recorder.getCapturedSamplesCopy()
                clipOriginalSamples = captured
                clipUndoStack.clear()
                clipRedoStack.clear()
                clipTimeline = VocalClipTimelineEngine.fromFullTake(
                    samples = captured,
                    label = "Klip 1",
                    bookmarks = liveBookmarks.toList()
                )
                val stamp = (System.currentTimeMillis() / 1000) % 10000
                takeNameInput = when {
                    recorder.hasKaraokeInTake -> "Karaoke_${selectedMode.shortLabel.replace(" ", "")}_$stamp"
                    selectedMode == VocalRecordMode.FAR_1M -> "Vokal_1m_$stamp"
                    selectedMode == VocalRecordMode.STUDIO_RAW -> "Vokal_Studio_$stamp"
                    else -> "Vokal_$stamp"
                }
                mixSettings = VocalMixSettings(
                    vocalGain = 1.15f,
                    musicGain = 0.80f,
                    vocalOffsetMs = recorder.recommendedOffsetMs
                )
                if (recorder.hasKaraokeInTake) {
                    onShowMessage("Rekaman selesai! Edit klip bila perlu atau langsung Simpan 2 WAV.")
                } else {
                    val q = lastQualityReport
                    val scoreTxt = if (q != null) " (Skor ${q.score}/100 - ${q.ratingLabel})" else ""
                    onShowMessage("Rekaman selesai$scoreTxt. Anda bisa belah/potong/geser klip sebelum Simpan WAV.")
                }
            }
        }
    }

    val activeStep = when {
        telemetry.isRecording -> 2
        hasPendingTake -> 3
        else -> 1
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Clear 3-Step Visual Guide Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(VrPanel)
                .border(1.dp, VrHairline, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VocalBoothStepChip("1. Persiapan", activeStep == 1, activeStep > 1, Modifier.weight(1f))
            VocalBoothStepChip("2. Rekam", activeStep == 2, activeStep > 2, Modifier.weight(1f))
            VocalBoothStepChip("3. Simpan", activeStep == 3, takeRecords.isNotEmpty() && !hasPendingTake, Modifier.weight(1f))
        }

        // LANGKAH 1 — Persiapan: Mode Jarak + Sumber Mic + Karaoke Iringan
        VocalBoothSectionHeader(
            stepNumber = "1",
            title = "Persiapan",
            subtitle = "Pilih jarak mic, sumber mic HP/headset & musik karaoke bila perlu",
            accent = VrGreen
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VocalRecordMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                val modeAccent = when (mode) {
                    VocalRecordMode.FAR_1M -> VrGreen
                    VocalRecordMode.STUDIO_RAW -> VrPurple
                    VocalRecordMode.NORMAL -> VrCyan
                }
                val modeTitle = when (mode) {
                    VocalRecordMode.FAR_1M -> "Jarak 1 m"
                    VocalRecordMode.STUDIO_RAW -> "Studio"
                    VocalRecordMode.NORMAL -> "Normal"
                }
                val modeSub = when (mode) {
                    VocalRecordMode.FAR_1M -> "Fokus vokal ≤${distancePreset.shortLabel}, tolak bising."
                    VocalRecordMode.STUDIO_RAW -> "Murni tanpa warna, cocok mic USB."
                    VocalRecordMode.NORMAL -> "Standar ruang, suasana natural."
                }
                Surface(
                    onClick = { if (!telemetry.isRecording) selectedMode = mode },
                    color = if (isSelected) modeAccent.copy(alpha = 0.14f) else VrPanel,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            width = if (isSelected) 1.6.dp else 1.dp,
                            color = if (isSelected) modeAccent else VrHairline,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .testTag("vocal_quick_mode_${mode.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                if (isSelected) Icons.Default.CheckCircle else Icons.Default.Mic,
                                contentDescription = null,
                                tint = if (isSelected) modeAccent else Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = modeTitle,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = modeSub,
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 9.5.sp,
                            lineHeight = 13.sp,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        // Sumber Mikrofon Selector: Otomatis / Mic HP / Headset
        Surface(
            color = VrPanel,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, VrHairline, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Sumber Mikrofon",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = if (activeMicRoute.isHeadsetMic) VrGreen.copy(alpha = 0.14f) else VrCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Aktif: ${activeMicRoute.label}",
                            color = if (activeMicRoute.isHeadsetMic) VrGreen else VrCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VocalMicInputMode.entries.forEach { mode ->
                        val active = micInputMode == mode
                        val accent = when (mode) {
                            VocalMicInputMode.AUTO -> VrGreen
                            VocalMicInputMode.PHONE_MIC -> VrCyan
                            VocalMicInputMode.HEADSET_MIC -> VrPurple
                        }
                        val icon = when (mode) {
                            VocalMicInputMode.AUTO -> Icons.Default.Mic
                            VocalMicInputMode.PHONE_MIC -> Icons.Default.Smartphone
                            VocalMicInputMode.HEADSET_MIC -> Icons.Default.Headset
                        }
                        Surface(
                            onClick = {
                                if (!telemetry.isRecording) {
                                    micInputMode = mode
                                    val resolved = resolvePreferredInputRoute(context, mode)
                                    activeMicRoute = resolved
                                    resolved.fallbackMessage?.let { onShowMessage(it) }
                                }
                            },
                            color = if (active) accent.copy(alpha = 0.18f) else VrCard,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .border(
                                    width = if (active) 1.4.dp else 1.dp,
                                    color = if (active) accent else VrHairline,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .testTag("vocal_mic_${mode.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = null,
                                    tint = if (active) accent else Color.White.copy(alpha = 0.6f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = mode.shortLabel,
                                    color = if (active) accent else Color.White.copy(alpha = 0.82f),
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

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

        // LANGKAH 2 — Rekam & Pantau Suara
        VocalBoothSectionHeader(
            stepNumber = "2",
            title = "Rekam & Pantau Suara",
            subtitle = "Pastikan indikator berwarna hijau saat bernyanyi atau berbicara",
            accent = VrAccent
        )

        val statusColor by animateColorAsState(
            targetValue = when (telemetry.status) {
                VocalProximityStatus.IDEAL_1M -> VrGreen
                VocalProximityStatus.TOO_CLOSE -> VrRed
                VocalProximityStatus.TOO_FAR -> VrCyan
                VocalProximityStatus.STANDBY -> Color.White.copy(alpha = 0.72f)
            },
            label = "prox_color"
        )
        Surface(
            color = VrPanel,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (telemetry.isRecording) 1.5.dp else 1.dp,
                    color = if (telemetry.isRecording) statusColor.copy(alpha = 0.85f) else VrHairline,
                    shape = RoundedCornerShape(18.dp)
                )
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val dotColor = when {
                            telemetry.isPaused -> VrGold
                            telemetry.isRecording -> VrRed
                            telemetry.isMicChecking -> VrCyan
                            else -> Color.White.copy(alpha = 0.35f)
                        }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            formatRecordDuration(telemetry.durationMs),
                            color = Color.White,
                            fontSize = 24.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black
                        )
                        if (telemetry.isPaused) {
                            Surface(color = VrGold.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    "JEDA",
                                    color = VrGold,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else if (telemetry.isMicChecking) {
                            Surface(color = VrCyan.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    "CEK MIC",
                                    color = VrCyan,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (telemetry.isClipping) {
                            Surface(color = VrRed, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    "CLIP!",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Surface(color = statusColor.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                "${telemetry.rmsDb.roundToInt()} dBFS",
                                color = statusColor,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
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
                        .height(84.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VrCard)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (countInRemaining > 0) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "$countInRemaining",
                                color = VrGold,
                                fontSize = 38.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = when (selectedMode) {
                                    VocalRecordMode.FAR_1M -> "Ambil jarak 1 m dari mikrofon..."
                                    VocalRecordMode.STUDIO_RAW -> "Bersiap... mode Studio Murni aktif"
                                    VocalRecordMode.NORMAL -> "Bersiap mulai bernyanyi..."
                                },
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else if (telemetry.waveform.isEmpty() && !telemetry.isRecording) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VrGreen.copy(alpha = 0.6f))
                            Text(
                                if (karaokeTrack != null) "Siap rekam karaoke (anti-bocor aktif)"
                                else "Ketuk tombol Mulai Rekam di bawah",
                                color = Color.White.copy(alpha = 0.58f),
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

                // Peak meter bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(telemetry.peakLevel.coerceIn(0f, 1f))
                            .height(7.dp)
                            .background(statusColor)
                    )
                }

                // Friendly Status Guidance Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        telemetry.status.label,
                        color = statusColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (telemetry.isRecording && (selectedMode == VocalRecordMode.FAR_1M || telemetry.karaokeActive)) {
                        val badgeText = when {
                            telemetry.gateOpen -> "≤${telemetry.distancePresetLabel} TERKUNCI"
                            telemetry.distanceRejected -> "LUAR JARAK DITOLAK"
                            telemetry.echoSuppressed -> "MUSIK TEREDAM"
                            else -> "BISING TERBLOKIR"
                        }
                        val badgeCol = when {
                            telemetry.gateOpen -> VrGreen
                            telemetry.distanceRejected -> VrGold
                            else -> VrCyan
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = VrCard,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    "SNR ${telemetry.snrDb.roundToInt()} dB",
                                    color = if (telemetry.snrDb >= 9f) VrGreen else Color.White.copy(alpha = 0.72f),
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                color = badgeCol.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    badgeText,
                                    color = badgeCol,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    } else {
                        Surface(
                            color = VrCard,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    if (activeMicRoute.isHeadsetMic) Icons.Default.Headset else Icons.Default.Smartphone,
                                    contentDescription = null,
                                    tint = if (activeMicRoute.isHeadsetMic) VrGreen else VrCyan,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    activeMicRoute.label,
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                if (telemetry.isRecording) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = if (telemetry.usingHeadsetMic) VrGreen.copy(alpha = 0.14f) else VrCyan.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    if (telemetry.usingHeadsetMic) Icons.Default.Headset else Icons.Default.Smartphone,
                                    contentDescription = null,
                                    tint = if (telemetry.usingHeadsetMic) VrGreen else VrCyan,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    "Merekam via ${telemetry.activeMicLabel}",
                                    color = if (telemetry.usingHeadsetMic) VrGreen else VrCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Count-in 3-2-1 toggle chip & Cek Mic shortcut while idle
                if (!telemetry.isRecording && countInRemaining == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onMicCheckClicked,
                            color = if (telemetry.isMicChecking) VrCyan.copy(alpha = 0.22f) else VrCard,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .border(
                                    0.9.dp,
                                    if (telemetry.isMicChecking) VrCyan else VrHairline,
                                    RoundedCornerShape(8.dp)
                                )
                                .testTag("vocal_mic_check_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = if (telemetry.isMicChecking) VrCyan else Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (telemetry.isMicChecking) "Hentikan Cek Mic" else "Cek Mic",
                                    color = if (telemetry.isMicChecking) VrCyan else Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            onClick = { countInEnabled = !countInEnabled },
                            color = if (countInEnabled) VrGold.copy(alpha = 0.18f) else VrCard,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(
                                    0.9.dp,
                                    if (countInEnabled) VrGold else VrHairline,
                                    RoundedCornerShape(8.dp)
                                )
                                .testTag("vocal_count_in_toggle_btn")
                        ) {
                            Text(
                                text = if (countInEnabled) "Hitung 3d ✓" else "Langsung",
                                color = if (countInEnabled) VrGold else Color.White.copy(alpha = 0.75f),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Primary Record / Pause / Resume / Cancel Count-In / Stop Controls
                if (telemetry.isRecording) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PremiumButton(
                            text = if (telemetry.isPaused) "Lanjut" else "Jeda",
                            onClick = {
                                if (telemetry.isPaused) {
                                    stopClipPreview()
                                    showLiveClipEditor = false
                                    recorder.resumeRecording()
                                } else {
                                    recorder.pauseRecording()
                                }
                            },
                            tier = PremiumButtonTier.SECONDARY,
                            leadingIcon = if (telemetry.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            accentColor = VrGold,
                            contentColor = VrGold,
                            fontSize = 13.sp,
                            cornerRadius = 99.dp,
                            minHeight = 52.dp,
                            modifier = Modifier.weight(0.95f),
                            testTag = "vocal_pause_resume_btn"
                        )
                        PremiumButton(
                            text = "Berhenti",
                            onClick = onStopClicked,
                            tier = PremiumButtonTier.DANGER,
                            leadingIcon = Icons.Default.Stop,
                            accentColor = VrRed,
                            contentColor = Color.White,
                            fontSize = 13.5.sp,
                            cornerRadius = 99.dp,
                            minHeight = 52.dp,
                            modifier = Modifier.weight(1.25f),
                            testTag = "vocal_record_toggle_btn"
                        )
                    }
                    // Live Mid-Take Studio Strip: Undo -3s, Marker Pin, & Pause-Time Clip Editor
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                val cutMs = recorder.discardLastMs(3000L)
                                if (cutMs > 0L) {
                                    liveBookmarks.removeAll { it.positionMs > (telemetry.durationMs - cutMs).coerceAtLeast(0L) }
                                    onShowMessage("Undo rekaman: ${cutMs / 1000f} detik terakhir dibuang.")
                                } else {
                                    onShowMessage("Belum ada audio untuk di-undo.")
                                }
                            },
                            color = VrCard,
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(0.85.dp, VrRed.copy(alpha = 0.5f), RoundedCornerShape(9.dp))
                                .testTag("vocal_live_undo_3s_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, tint = VrRed, modifier = Modifier.size(14.dp))
                                Text("Undo -3d", color = VrRed, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(
                            onClick = {
                                val label = "M${liveBookmarks.size + 1}"
                                liveBookmarks.add(VocalTakeBookmark(positionMs = telemetry.durationMs, label = label))
                                onShowMessage("Penanda $label dipasang di ${formatRecordDuration(telemetry.durationMs)}.")
                            },
                            color = VrCard,
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(0.85.dp, VrGold.copy(alpha = 0.5f), RoundedCornerShape(9.dp))
                                .testTag("vocal_live_marker_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Bookmark, contentDescription = null, tint = VrGold, modifier = Modifier.size(14.dp))
                                Text(
                                    if (liveBookmarks.isEmpty()) "+ Penanda" else "Penanda (${liveBookmarks.size})",
                                    color = VrGold,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Surface(
                            onClick = {
                                if (!telemetry.isPaused) {
                                    recorder.pauseRecording()
                                }
                                val snap = recorder.getLivePcmSnapshot()
                                if (snap.size < 400) {
                                    onShowMessage("Rekam minimal 0.1 detik dulu sebelum mengedit klip.")
                                } else {
                                    clipOriginalSamples = snap
                                    clipUndoStack.clear()
                                    clipRedoStack.clear()
                                    clipTimeline = VocalClipTimelineEngine.fromFullTake(
                                        samples = snap,
                                        label = "Klip 1",
                                        bookmarks = liveBookmarks.toList()
                                    )
                                    showLiveClipEditor = true
                                }
                            },
                            color = if (showLiveClipEditor) VrGold.copy(alpha = 0.22f) else VrCard,
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(0.85.dp, VrCyan.copy(alpha = 0.6f), RoundedCornerShape(9.dp))
                                .testTag("vocal_live_edit_clips_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.CallSplit, contentDescription = null, tint = VrCyan, modifier = Modifier.size(14.dp))
                                Text("Edit Klip Live", color = VrCyan, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    PremiumButton(
                        text = when {
                            countInRemaining > 0 -> "Batal Hitung Mundur ($countInRemaining)"
                            karaokeTrack != null -> "Mulai Rekam Karaoke"
                            else -> "Mulai Rekam (${selectedMode.shortLabel})"
                        },
                        onClick = {
                            when {
                                countInRemaining > 0 -> {
                                    countInJob?.cancel()
                                    countInRemaining = 0
                                }
                                else -> onStartClicked()
                            }
                        },
                        enabled = !isDecodingKaraoke,
                        tier = if (countInRemaining > 0) PremiumButtonTier.DANGER else PremiumButtonTier.PRIMARY,
                        leadingIcon = if (countInRemaining > 0) Icons.Default.Stop else Icons.Default.Mic,
                        accentColor = if (countInRemaining > 0) VrRed else VrAccent,
                        contentColor = if (countInRemaining > 0) Color.White else Color(0xFF140A02),
                        fontSize = 14.sp,
                        cornerRadius = 99.dp,
                        minHeight = 54.dp,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "vocal_record_toggle_btn"
                    )
                }
            }
        }

        // Live Pause-Time Clip Editor (Edit / Split / Trim / Shift / Undo / Redo before Resuming!)
        if (telemetry.isRecording && showLiveClipEditor && clipTimeline.clips.isNotEmpty()) {
            VocalClipTimelineEditor(
                title = "Editor Klip Live (Rekaman Dijeda)",
                isLivePausedMode = true,
                state = clipTimeline,
                canUndo = clipUndoStack.isNotEmpty(),
                canRedo = clipRedoStack.isNotEmpty(),
                undoCount = clipUndoStack.size,
                redoCount = clipRedoStack.size,
                isPlayingPreview = isPreviewPlaying,
                onStateChange = { clipTimeline = it },
                onCommitUndoSnapshot = pushClipUndo,
                onUndo = {
                    if (clipUndoStack.isNotEmpty()) {
                        clipRedoStack.add(clipTimeline)
                        clipTimeline = clipUndoStack.removeAt(clipUndoStack.lastIndex)
                    }
                },
                onRedo = {
                    if (clipRedoStack.isNotEmpty()) {
                        clipUndoStack.add(clipTimeline)
                        clipTimeline = clipRedoStack.removeAt(clipRedoStack.lastIndex)
                    }
                },
                onTogglePreview = toggleClipPreview,
                onAddMarker = {
                    val bm = VocalTakeBookmark(positionMs = clipTimeline.playheadMs, label = "M${clipTimeline.bookmarks.size + 1}")
                    liveBookmarks.add(bm)
                    clipTimeline = clipTimeline.copy(bookmarks = clipTimeline.bookmarks + bm)
                },
                onResetOriginal = {
                    clipTimeline = VocalClipTimelineEngine.fromFullTake(clipOriginalSamples, "Klip 1", liveBookmarks.toList())
                },
                onApplyLiveToRecorder = {
                    stopClipPreview()
                    val rendered = VocalClipTimelineEngine.renderTimelinePcm(clipTimeline.clips)
                    recorder.replaceLivePcm(rendered)
                    showLiveClipEditor = false
                    onShowMessage("Hasil edit klip diterapkan ke rekaman aktif! Tekan Lanjut untuk merekam sambungan.")
                },
                onCloseLiveEditor = {
                    stopClipPreview()
                    showLiveClipEditor = false
                },
                onShowMessage = onShowMessage
            )
        }

        // Studio Mic Gain & Hum Filter Card (always accessible for crisp recording!)
        Surface(
            color = VrPanel,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, VrHairline, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Penguatan Mic (Gain)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${String.format(java.util.Locale.US, "%.1f", inputGain)}×",
                        color = if (inputGain > 1.8f) VrGold else VrCyan,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black
                    )
                }
                Slider(
                    value = inputGain,
                    onValueChange = {
                        inputGain = it
                        recorder.setInputGain(it)
                    },
                    valueRange = 0.5f..2.5f,
                    colors = SliderDefaults.colors(thumbColor = VrCyan, activeTrackColor = VrCyan)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Redam Dengung Listrik", color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(50 to "50 Hz", 60 to "60 Hz", 0 to "Off").forEach { (hz, label) ->
                            val active = humNotchHz == hz
                            Surface(
                                onClick = {
                                    humNotchHz = hz
                                    recorder.setHumNotchHz(hz)
                                },
                                color = if (active) VrCyan.copy(alpha = 0.2f) else VrCard,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .border(0.8.dp, if (active) VrCyan else VrHairline, RoundedCornerShape(8.dp))
                                    .testTag("vocal_hum_notch_$hz")
                            ) {
                                Text(
                                    label,
                                    color = if (active) VrCyan else Color.White.copy(alpha = 0.72f),
                                    fontSize = 10.sp,
                                    fontWeight = if (active) FontWeight.Black else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Easy Preset Sensitivity Card for 1 m mode
        if (selectedMode == VocalRecordMode.FAR_1M) {
            Surface(
                color = VrPanel,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, VrHairline, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Penyaring Jarak Vokal", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Text(
                            distancePreset.label,
                            color = VrGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VocalDistancePreset.entries.forEach { preset ->
                            val active = distancePreset == preset
                            Surface(
                                onClick = {
                                    distancePreset = preset
                                    gateSensitivity = preset.sensitivity
                                    recorder.setDistancePreset(preset)
                                },
                                color = if (active) VrGreen.copy(alpha = 0.2f) else VrCard,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .border(1.dp, if (active) VrGreen else VrHairline, RoundedCornerShape(10.dp))
                                    .testTag("vocal_dist_${preset.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        preset.shortLabel,
                                        color = if (active) VrGreen else Color.White.copy(alpha = 0.78f),
                                        fontSize = 11.5.sp,
                                        fontWeight = if (active) FontWeight.Black else FontWeight.Medium
                                    )
                                }
                            }
                        }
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
                    // 2-Second Ambient Room Calibration Action Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PremiumButton(
                            text = if (isCalibrating) "Mengukur Bising (2d)..." else "Ukur Bising Ruangan (2d)",
                            onClick = onCalibrateClicked,
                            enabled = !telemetry.isRecording && !isCalibrating,
                            isLoading = isCalibrating,
                            tier = PremiumButtonTier.SECONDARY,
                            leadingIcon = Icons.Default.Shield,
                            accentColor = VrCyan,
                            contentColor = VrCyan,
                            fontSize = 11.sp,
                            cornerRadius = 10.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "vocal_calibrate_room_btn"
                        )
                        val floorDb = calibratedFloorDb
                        if (floorDb != null) {
                            Surface(
                                onClick = {
                                    calibratedFloorDb = null
                                    recorder.clearNoiseCalibration()
                                    onShowMessage("Profil kalibrasi ruangan direset.")
                                },
                                color = VrGreen.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .border(1.dp, VrGreen.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "${floorDb.roundToInt()} dBFS ×",
                                        color = VrGreen,
                                        fontSize = 10.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        "${distancePreset.description} Peredam derau aktif otomatis. Rekam di tempat tenang untuk hasil paling jernih.",
                        color = Color.White.copy(alpha = 0.58f),
                        fontSize = 10.sp,
                        lineHeight = 13.5.sp
                    )
                }
            }
        }

        // LANGKAH 3 — Simpan & Olah Hasil
        VocalBoothSectionHeader(
            stepNumber = "3",
            title = "Simpan & Olah Hasil",
            subtitle = "Putar hasil rekaman atau langsung olah ke Koreksi Nada, Campur & Poles Akhir",
            accent = VrGold
        )

        if (hasPendingTake && !telemetry.isRecording) {
            if (clipTimeline.clips.isNotEmpty()) {
                VocalClipTimelineEditor(
                    title = "Editor Klip Vokal",
                    isLivePausedMode = false,
                    state = clipTimeline,
                    canUndo = clipUndoStack.isNotEmpty(),
                    canRedo = clipRedoStack.isNotEmpty(),
                    undoCount = clipUndoStack.size,
                    redoCount = clipRedoStack.size,
                    isPlayingPreview = isPreviewPlaying,
                    onStateChange = {
                        clipTimeline = it
                        syncClipTimelineQuality(it)
                    },
                    onCommitUndoSnapshot = pushClipUndo,
                    onUndo = {
                        if (clipUndoStack.isNotEmpty()) {
                            clipRedoStack.add(clipTimeline)
                            val prev = clipUndoStack.removeAt(clipUndoStack.lastIndex)
                            clipTimeline = prev
                            syncClipTimelineQuality(prev)
                        }
                    },
                    onRedo = {
                        if (clipRedoStack.isNotEmpty()) {
                            clipUndoStack.add(clipTimeline)
                            val next = clipRedoStack.removeAt(clipRedoStack.lastIndex)
                            clipTimeline = next
                            syncClipTimelineQuality(next)
                        }
                    },
                    onTogglePreview = toggleClipPreview,
                    onAddMarker = {
                        val bm = VocalTakeBookmark(positionMs = clipTimeline.playheadMs, label = "M${clipTimeline.bookmarks.size + 1}")
                        clipTimeline = clipTimeline.copy(bookmarks = clipTimeline.bookmarks + bm)
                    },
                    onResetOriginal = {
                        val restored = VocalClipTimelineEngine.fromFullTake(clipOriginalSamples, "Klip 1", liveBookmarks.toList())
                        clipTimeline = restored
                        syncClipTimelineQuality(restored)
                    },
                    onShowMessage = onShowMessage
                )
            }
            lastQualityReport?.let { q ->
                val qColor = when {
                    q.score >= 82 -> VrGreen
                    q.score >= 62 -> VrGold
                    else -> VrRed
                }
                Surface(
                    color = VrPanel,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, qColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .testTag("vocal_quality_report_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Laporan Kualitas Rekaman", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Surface(color = qColor.copy(alpha = 0.2f), shape = RoundedCornerShape(7.dp)) {
                                Text(
                                    "${q.score}/100 • ${q.ratingLabel}",
                                    color = qColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QualityStatChip("Puncak", "${q.peakDb.roundToInt()} dB", if (q.peakDb > -0.8f) VrRed else VrCyan, Modifier.weight(1f))
                            QualityStatChip("Rata-rata", "${q.rmsDb.roundToInt()} dB", VrGreen, Modifier.weight(1f))
                            QualityStatChip("SNR", "${q.estimatedSnrDb.roundToInt()} dB", if (q.estimatedSnrDb >= 14f) VrGreen else VrGold, Modifier.weight(1f))
                            QualityStatChip("Klip", "${q.clippedSamples}", if (q.clippedSamples > 5) VrRed else VrGreen, Modifier.weight(1f))
                        }
                        Text(
                            q.recommendation,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
            Surface(
                color = VrGreen.copy(alpha = 0.14f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.2.dp, VrGreen.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Rekaman selesai!", color = VrGreen, fontWeight = FontWeight.Black, fontSize = 13.sp)
                        Text(
                            if (recorder.hasKaraokeInTake) "Simpan vokal terpisah & hasil mix karaoke."
                            else "Simpan sebagai file WAV jernih 44.1 kHz.",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.sp
                        )
                    }
                    PremiumButton(
                        text = if (recorder.hasKaraokeInTake) "Simpan 2" else "Simpan WAV",
                        onClick = { showSaveDialog = true },
                        enabled = !isSaving,
                        isLoading = isSaving,
                        tier = PremiumButtonTier.SUCCESS,
                        leadingIcon = Icons.Default.Save,
                        accentColor = VrGreen,
                        contentColor = Color(0xFF041410),
                        fontSize = 12.sp,
                        cornerRadius = 12.dp,
                        testTag = "vocal_save_wav_btn"
                    )
                }
            }
        }

        // Saved Vocal Sessions header + Import button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Daftar Rekaman (${takeRecords.size.coerceAtLeast(savedTakes.size)})",
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Surface(
                onClick = { importSessionLauncher.launch(arrayOf("audio/*")) },
                color = VrCyan.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .border(1.dp, VrCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .testTag("vocal_import_session_btn")
            ) {
                Text(
                    "+ Impor Audio",
                    color = VrCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
        } else if (savedTakes.isEmpty() && !hasPendingTake) {
            Surface(
                color = VrPanel,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, VrHairline, RoundedCornerShape(14.dp))
            ) {
                Text(
                    "Belum ada rekaman tersimpan. Mulai di Langkah 2 atau impor audio untuk langsung diolah.",
                    color = Color.White.copy(alpha = 0.56f),
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(14.dp)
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
                                "Karaoke aktif (${activeMicRoute.label}). Musik tidak akan bocor ke rekaman vokal."
                            } else {
                                "Karaoke aktif tanpa Headset (${activeMicRoute.label}). Mode Anti-Bocor otomatis aktif agar musik speaker tidak ikut terekam."
                            }
                        } else {
                            "Mikrofon aktif: ${activeMicRoute.label}. Pilih mode jarak sebelum mulai merekam:"
                        },
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp
                    )
                    VocalRecordMode.entries.forEach { mode ->
                        val active = selectedMode == mode
                        val accent = if (mode == VocalRecordMode.FAR_1M) VrGreen else VrCyan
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
                                        if (mode == VocalRecordMode.FAR_1M) {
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
                PremiumButton(
                    text = "Mulai Rekam (${selectedMode.shortLabel})",
                    onClick = {
                        showModeDialog = false
                        startCapture(selectedMode)
                    },
                    tier = PremiumButtonTier.PRIMARY,
                    accentColor = VrAccent,
                    contentColor = Color(0xFF140A02),
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    testTag = "vocal_confirm_start_btn"
                )
            },
            dismissButton = {
                PremiumButton(
                    text = "Batal",
                    onClick = { showModeDialog = false },
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    cornerRadius = 12.dp
                )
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
                stopClipPreview()
                val editedPcm = if (clipTimeline.clips.isNotEmpty()) {
                    VocalClipTimelineEngine.renderTimelinePcm(clipTimeline.clips)
                } else ShortArray(0)
                if (editedPcm.isNotEmpty()) recorder.replaceCapturedSamples(editedPcm)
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
                        clipTimeline = VocalClipTimelineState()
                        clipUndoStack.clear()
                        clipRedoStack.clear()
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
                stopClipPreview()
                val editedPcm = if (clipTimeline.clips.isNotEmpty()) {
                    VocalClipTimelineEngine.renderTimelinePcm(clipTimeline.clips)
                } else ShortArray(0)
                if (editedPcm.isNotEmpty()) recorder.replaceCapturedSamples(editedPcm)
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
                        clipTimeline = VocalClipTimelineState()
                        clipUndoStack.clear()
                        clipRedoStack.clear()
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
                                    Text("Perbaiki Nada Vokal", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Atur nada fals, kunci lagu & harmoni otomatis", color = Color.White.copy(alpha = 0.62f), fontSize = 10.5.sp)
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
                                    Text("Campur Vokal & Musik", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Atur bass/treble, gema & seimbangkan otomatis", color = Color.White.copy(alpha = 0.62f), fontSize = 10.5.sp)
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
                                    Text("Poles Akhir Audio", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Rapikan kenyaringan & kejelasan suara akhir", color = Color.White.copy(alpha = 0.62f), fontSize = 10.5.sp)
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
                val pitchUri = record.pitchCorrectedUri
                if (!pitchUri.isNullOrBlank()) {
                    PipelineBadge("NADA ✓", VrCyan, true) {
                        onPlay(pitchUri, record.pitchCorrectedFileName ?: "Pitch.wav")
                    }
                }
                if (!record.proMixedUri.isNullOrBlank()) {
                    PipelineBadge("CAMPUR ✓", VrAccent, true) {
                        onPlay(record.proMixedUri, record.proMixedFileName ?: "Mix_Pro.wav")
                    }
                }
                if (!record.masteredUri.isNullOrBlank()) {
                    PipelineBadge("FINAL ✓", VrGold, true) {
                        onPlay(record.masteredUri, record.masteredFileName ?: "MASTER.wav")
                    }
                }
            }
            // Direct 1-tap studio workflow buttons (no hunting in 3-dot menu!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onOpenPitchCorrection,
                    color = VrCyan.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .border(0.75.dp, VrCyan.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                        .testTag("take_quick_pitch_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = VrCyan, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Nada", color = VrCyan, fontSize = 10.sp, fontWeight = FontWeight.Black, maxLines = 1)
                    }
                }
                Surface(
                    onClick = onOpenVocalMixing,
                    color = VrAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .border(0.75.dp, VrAccent.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                        .testTag("take_quick_mix_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Equalizer, contentDescription = null, tint = VrAccent, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Campur", color = VrAccent, fontSize = 10.sp, fontWeight = FontWeight.Black, maxLines = 1)
                    }
                }
                Surface(
                    onClick = onOpenAudioMastering,
                    color = VrGold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .border(0.75.dp, VrGold.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                        .testTag("take_quick_master_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VrGold, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Poles Akhir", color = VrGold, fontSize = 10.sp, fontWeight = FontWeight.Black, maxLines = 1)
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
    return String.format(java.util.Locale.US, "%02d:%02d.%d", min, sec, tenths)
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
    masterDone: Boolean,
    onSelectStage: ((Int) -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepPill(
            label = "1. Nada",
            active = activeStage == 1,
            done = pitchDone,
            color = VrCyan,
            modifier = Modifier.weight(1f),
            testTag = "vocal_pipeline_step_1",
            onClick = if (onSelectStage != null && activeStage != 1) ({ onSelectStage(1) }) else null
        )
        StepPill(
            label = "2. Campur",
            active = activeStage == 2,
            done = mixDone,
            color = VrAccent,
            modifier = Modifier.weight(1f),
            testTag = "vocal_pipeline_step_2",
            onClick = if (onSelectStage != null && activeStage != 2) ({ onSelectStage(2) }) else null
        )
        StepPill(
            label = "3. Poles Akhir",
            active = activeStage == 3,
            done = masterDone,
            color = VrGold,
            modifier = Modifier.weight(1f),
            testTag = "vocal_pipeline_step_3",
            onClick = if (onSelectStage != null && activeStage != 3) ({ onSelectStage(3) }) else null
        )
    }
}

@Composable
private fun StepPill(
    label: String,
    active: Boolean,
    done: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    testTag: String = "",
    onClick: (() -> Unit)? = null
) {
    val baseMod = modifier
        .then(if (onClick != null) Modifier.minimumInteractiveComponentSize() else Modifier)
        .clip(RoundedCornerShape(8.dp))
        .border(
            width = if (active) 1.dp else if (onClick != null) 0.6.dp else 0.dp,
            color = if (active) color.copy(alpha = 0.65f) else Color.White.copy(alpha = if (onClick != null) 0.14f else 0f),
            shape = RoundedCornerShape(8.dp)
        )
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)

    Surface(
        color = when {
            active -> color.copy(alpha = 0.22f)
            done -> VrGreen.copy(alpha = 0.14f)
            else -> Color.White.copy(alpha = 0.05f)
        },
        shape = RoundedCornerShape(8.dp),
        modifier = baseMod
    ) {
        Text(
            text = if (done && !active) "$label ✓" else label,
            color = when {
                active -> color
                done -> VrGreen
                else -> Color.White.copy(alpha = 0.65f)
            },
            fontSize = 10.sp,
            fontWeight = if (active || done) FontWeight.Black else FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun VocalBoothStepChip(
    label: String,
    active: Boolean,
    done: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = when {
            active -> VrGreen.copy(alpha = 0.2f)
            done -> Color.White.copy(alpha = 0.08f)
            else -> Color.Transparent
        },
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (done && !active) "$label ✓" else label,
                color = when {
                    active -> VrGreen
                    done -> Color.White.copy(alpha = 0.85f)
                    else -> Color.White.copy(alpha = 0.48f)
                },
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VocalBoothSectionHeader(
    stepNumber: String,
    title: String,
    subtitle: String,
    accent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.2f))
                .border(1.dp, accent.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.58f),
                fontSize = 10.5.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun QualityStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = VrCard,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.border(0.7.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.56f),
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Text(
                text = value,
                color = accent,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }
    }
}
