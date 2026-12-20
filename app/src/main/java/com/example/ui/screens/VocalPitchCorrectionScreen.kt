package com.example.ui.screens

import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.AudioPcmDecoder
import com.example.media.BeatGridDivision
import com.example.media.BeatGridResult
import com.example.media.BeatQuantizeSummary
import com.example.media.PitchCorrectionSettings
import com.example.media.PitchNoteSegment
import com.example.media.PitchScalePreset
import com.example.media.STUDIO_SAMPLE_RATE
import com.example.media.StudioPcmPreviewPlayer
import com.example.media.StudioSessionCodec
import com.example.media.VocalBeatDrift
import com.example.media.VocalPitchCorrectionEngine
import com.example.media.VocalTakeRecord
import com.example.media.VocalTimingQuantizerEngine
import com.example.media.detectBestPitchScale
import com.example.media.midiToNoteName
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt

private val PcBg = Color(0xFF0A0F17)
private val PcPanel = Color(0xFF151D29)
private val PcCard = Color(0xFF1C2534)
private val PcAccent = Color(0xFF28D7B4)
private val PcGold = Color(0xFFFFC857)
private val PcPurple = Color(0xFFA97BFF)
private val PcCoral = Color(0xFFFF6B6B)
private val PcMuted = Color(0xFF94A3B8)

@Composable
fun VocalPitchCorrectionScreen(
    take: VocalTakeRecord,
    onBack: () -> Unit,
    onSaved: (updated: VocalTakeRecord, goToMixing: Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val previewPlayer = remember { StudioPcmPreviewPlayer() }

    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var originalMonoVocal by remember { mutableStateOf<ShortArray?>(null) }
    var rawMonoVocal by remember { mutableStateOf<ShortArray?>(null) }
    var karaokeStereo by remember { mutableStateOf<ShortArray?>(null) }
    var activeKaraokeUri by remember { mutableStateOf(take.karaokeUri) }
    var activeKaraokeTitle by remember { mutableStateOf(take.karaokeTitle) }
    var activeKaraokeStartFrame by remember { mutableIntStateOf(take.karaokeStartFrame) }
    var activeOffsetMs by remember { mutableIntStateOf(take.recommendedOffsetMs) }
    var musicGuideVolume by remember { mutableFloatStateOf(0.58f) }
    var withKaraokeAudition by remember { mutableStateOf(!take.karaokeUri.isNullOrBlank()) }
    var beatGrid by remember { mutableStateOf<BeatGridResult?>(null) }
    var beatDrifts by remember { mutableStateOf<List<VocalBeatDrift>>(emptyList()) }
    var beatDivision by remember { mutableStateOf(BeatGridDivision.EIGHTH) }
    var quantizeStrength by remember { mutableFloatStateOf(0.75f) }
    var timingSummary by remember { mutableStateOf<BeatQuantizeSummary?>(null) }
    var isTimingModified by remember { mutableStateOf(false) }

    var segments by remember { mutableStateOf<List<PitchNoteSegment>>(emptyList()) }
    val undoStack = remember { mutableStateListOf<List<PitchNoteSegment>>() }
    val redoStack = remember { mutableStateListOf<List<PitchNoteSegment>>() }
    var selectedSegIndex by remember { mutableIntStateOf(-1) }
    var settings by remember { mutableStateOf(PitchCorrectionSettings()) }
    var detectedKeyHint by remember { mutableStateOf<PitchScalePreset?>(null) }
    var zoomLevel by remember { mutableFloatStateOf(1f) }
    val sharedScroll = rememberScrollState()

    var isPlaying by remember { mutableStateOf(false) }
    var isPreviewCorrected by remember { mutableStateOf(true) }
    var playheadMs by remember { mutableLongStateOf(0L) }
    var isBusy by remember { mutableStateOf(false) }

    suspend fun refreshBeatAnalysis(vocalMono: ShortArray, kStereo: ShortArray?, offsetMs: Int, division: BeatGridDivision) {
        if (kStereo == null || kStereo.size < 4) {
            beatGrid = null
            beatDrifts = emptyList()
            return
        }
        val grid = VocalTimingQuantizerEngine.detectBeatGrid(
            karaokeStereo = kStereo,
            karaokeStartFrame = activeKaraokeStartFrame,
            vocalLengthFrames = vocalMono.size
        )
        beatGrid = grid
        if (grid != null) {
            beatDrifts = VocalTimingQuantizerEngine.detectVocalOnsetsAndDrifts(
                monoVocal = vocalMono,
                grid = grid,
                offsetMs = offsetMs,
                division = division
            )
        } else {
            beatDrifts = emptyList()
        }
    }

    val musicPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            var resolved = uri.lastPathSegment?.substringAfterLast('/') ?: "Musik Panduan"
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) resolved = c.getString(idx) ?: resolved
                    }
                }
            }
            isBusy = true
            scope.launch {
                AudioPcmDecoder.decodeTrack(context, uri.toString(), resolved, maxSeconds = 180)
                    .onSuccess { kd ->
                        karaokeStereo = kd.pcm
                        activeKaraokeUri = uri.toString()
                        activeKaraokeTitle = resolved
                        activeKaraokeStartFrame = 0
                        withKaraokeAudition = true
                        timingSummary = null
                        rawMonoVocal?.let { voc ->
                            refreshBeatAnalysis(voc, kd.pcm, activeOffsetMs, beatDivision)
                        }
                        onShowMessage("Musik panduan terpasang: $resolved")
                    }
                    .onFailure { err ->
                        onShowMessage(err.message ?: "Gagal membaca file musik panduan.")
                    }
                isBusy = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { previewPlayer.stop() }
    }

    LaunchedEffect(take.vocalUri, take.karaokeUri) {
        isLoading = true
        loadError = null
        val decoded = AudioPcmDecoder.decodeTrack(
            context = context,
            uriString = take.vocalUri,
            title = take.vocalFileName,
            maxSeconds = 180
        )
        decoded.onSuccess { d ->
            val mono = VocalPitchCorrectionEngine.extractMonoFromStereo(d.pcm)
            originalMonoVocal = mono
            rawMonoVocal = mono
            activeOffsetMs = take.recommendedOffsetMs
            val analyzed = VocalPitchCorrectionEngine.analyzeVocalNotes(mono)
            val bestKey = detectBestPitchScale(analyzed)
            detectedKeyHint = bestKey
            val restored = StudioSessionCodec.decodePitchSession(take.pitchSessionJson)
            if (restored != null) {
                val (restoredSettings, shiftMap) = restored
                settings = restoredSettings
                segments = analyzed.map { seg ->
                    val savedShift = shiftMap[seg.id]
                    if (savedShift != null) seg.copy(shiftSemitones = savedShift) else seg
                }
                if (shiftMap.isNotEmpty()) {
                    onShowMessage("${shiftMap.size} koreksi not sebelumnya dipulihkan.")
                }
            } else {
                settings = settings.copy(scale = bestKey)
                segments = analyzed
            }
            selectedSegIndex = segments.indexOfFirst { it.isVoiced }.takeIf { it >= 0 } ?: 0

            val kUri = take.karaokeUri
            if (!kUri.isNullOrBlank()) {
                AudioPcmDecoder.decodeTrack(
                    context = context,
                    uriString = kUri,
                    title = take.karaokeTitle ?: "Karaoke",
                    maxSeconds = 180
                ).onSuccess { kd ->
                    karaokeStereo = kd.pcm
                    withKaraokeAudition = true
                    refreshBeatAnalysis(mono, kd.pcm, activeOffsetMs, beatDivision)
                }
            }
            isLoading = false
        }.onFailure { err ->
            loadError = err.message ?: "Gagal memuat audio vokal."
            isLoading = false
        }
    }

    val voicedMidis = remember(segments) { segments.filter { it.isVoiced }.map { it.detectedMidi } }
    val minMidi = remember(voicedMidis) { ((voicedMidis.minOrNull() ?: 52f) - 5f).coerceIn(36f, 65f) }
    val maxMidi = remember(voicedMidis) { ((voicedMidis.maxOrNull() ?: 67f) + 5f).coerceIn(minMidi + 12f, 84f) }

    fun pushUndo() {
        undoStack.add(segments)
        if (undoStack.size > 20) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun updateSelectedShift(newShift: Float, recordUndo: Boolean = false) {
        if (selectedSegIndex !in segments.indices) return
        if (recordUndo) pushUndo()
        val clamped = newShift.coerceIn(-6f, 6f)
        segments = segments.mapIndexed { i, seg ->
            if (i == selectedSegIndex) seg.copy(shiftSemitones = clamped) else seg
        }
    }

    fun buildStereoWithOptionalKaraoke(vocalMono: ShortArray): ShortArray {
        val k = karaokeStereo
        if (!withKaraokeAudition || k == null || k.size < 4) {
            return ShortArray(vocalMono.size * 2).also { st ->
                for (i in vocalMono.indices) {
                    st[i * 2] = vocalMono[i]
                    st[i * 2 + 1] = vocalMono[i]
                }
            }
        }
        val offsetFrames = ((activeOffsetMs.toLong() * STUDIO_SAMPLE_RATE.toLong()) / 1000L).toInt()
        val kTotal = k.size / 2
        val kStart = activeKaraokeStartFrame.coerceIn(0, max(0, kTotal - 1))
        val mVol = musicGuideVolume.coerceIn(0f, 1.2f).toDouble()
        val out = ShortArray(vocalMono.size * 2)
        for (i in vocalMono.indices) {
            val vIdx = i - offsetFrames
            val v = if (vIdx in vocalMono.indices) (vocalMono[vIdx] / 32768.0) * 1.1 else 0.0
            val kIdx = kStart + i
            val mL = if (kIdx in 0 until kTotal) (k[kIdx * 2] / 32768.0) * mVol else 0.0
            val mR = if (kIdx in 0 until kTotal) (k[kIdx * 2 + 1] / 32768.0) * mVol else 0.0
            out[i * 2] = AudioPcmDecoder.softLimit(v + mL)
            out[i * 2 + 1] = AudioPcmDecoder.softLimit(v + mR)
        }
        return out
    }

    fun auditionSelectedNote(corrected: Boolean = true) {
        val mono = rawMonoVocal ?: return
        val seg = segments.getOrNull(selectedSegIndex) ?: return
        scope.launch {
            val slice = VocalPitchCorrectionEngine.renderNotePreviewSlice(
                monoVocal = mono,
                segments = segments,
                segIndex = selectedSegIndex,
                settings = settings,
                corrected = corrected
            )
            if (slice.isEmpty()) return@launch
            // 5 ms cosine edge fade-in/out to prevent clicks/pops on rapid note taps
            val fadeFrames = ((STUDIO_SAMPLE_RATE * 5) / 1000).coerceAtMost(slice.size / 4)
            val faded = slice.copyOf()
            for (i in 0 until fadeFrames) {
                val g = (0.5 * (1.0 - cos(PI * i / fadeFrames.coerceAtLeast(1)))).toFloat()
                faded[i] = (faded[i] * g).roundToInt().coerceIn(-32767, 32767).toShort()
                val tail = faded.size - 1 - i
                faded[tail] = (faded[tail] * g).roundToInt().coerceIn(-32767, 32767).toShort()
            }
            val k = karaokeStereo
            if (withKaraokeAudition && k != null && k.size >= 4) {
                // Mix exact aligned karaoke music slice beneath the selected note for accurate tuning by ear!
                val sr = STUDIO_SAMPLE_RATE
                val startFrame = (((seg.startMs - 240L).coerceAtLeast(0L) * sr) / 1000L).toInt()
                val offsetFrames = ((activeOffsetMs.toLong() * sr.toLong()) / 1000L).toInt()
                val kTotal = k.size / 2
                val kStart = activeKaraokeStartFrame.coerceIn(0, max(0, kTotal - 1))
                val mVol = (musicGuideVolume.coerceIn(0f, 1.2f) * 0.9f).toDouble()
                val st = ShortArray(faded.size * 2)
                for (i in faded.indices) {
                    val v = (faded[i] / 32768.0) * 1.12
                    val songFrame = startFrame + i + offsetFrames
                    val kIdx = kStart + songFrame
                    val mL = if (kIdx in 0 until kTotal) (k[kIdx * 2] / 32768.0) * mVol else 0.0
                    val mR = if (kIdx in 0 until kTotal) (k[kIdx * 2 + 1] / 32768.0) * mVol else 0.0
                    st[i * 2] = AudioPcmDecoder.softLimit(v + mL)
                    st[i * 2 + 1] = AudioPcmDecoder.softLimit(v + mR)
                }
                previewPlayer.playStereo(scope = scope, stereoPcm = st, startMs = 0L, onFinished = {})
            } else {
                previewPlayer.playMono(scope = scope, monoPcm = faded, onFinished = {})
            }
        }
    }

    fun nudgeSelectedRegion(deltaMs: Int) {
        val voc = rawMonoVocal ?: return
        val g = beatGrid ?: return
        val seg = segments.getOrNull(selectedSegIndex) ?: return
        if (deltaMs == 0) return
        val clamped = deltaMs.coerceIn(-120, 120)
        isBusy = true
        scope.launch {
            pushUndo()
            val shiftById = segments.associate { it.id to it.shiftSemitones }
            val nudged = VocalTimingQuantizerEngine.nudgeVocalRegionMs(
                monoVocal = voc,
                centerMs = seg.startMs,
                shiftMs = clamped
            )
            rawMonoVocal = nudged
            val reAnalyzed = VocalPitchCorrectionEngine.analyzeVocalNotes(nudged).map { s ->
                s.copy(shiftSemitones = shiftById[s.id] ?: 0f)
            }
            segments = reAnalyzed
            selectedSegIndex = selectedSegIndex.coerceIn(0, (reAnalyzed.size - 1).coerceAtLeast(0))
            beatDrifts = VocalTimingQuantizerEngine.detectVocalOnsetsAndDrifts(
                monoVocal = nudged,
                grid = g,
                offsetMs = activeOffsetMs,
                division = beatDivision
            )
            isTimingModified = true
            isBusy = false
            onShowMessage("Frasa #${seg.id + 1} digeser ${if (clamped > 0) "+" else ""}$clamped ms.")
        }
    }

    fun scrollTimelineToMs(targetMs: Long) {
        val total = segments.lastOrNull()?.endMs?.coerceAtLeast(1L) ?: 1L
        if (sharedScroll.maxValue > 0 && total > 1L) {
            val frac = (targetMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            val px = (frac * sharedScroll.maxValue).toInt()
            scope.launch { sharedScroll.animateScrollTo(px) }
        }
    }

    fun jumpOffKey(forward: Boolean) {
        if (segments.isEmpty()) return
        val start = if (selectedSegIndex in segments.indices) selectedSegIndex else 0
        val count = segments.size
        for (step in 1..count) {
            val idx = if (forward) (start + step) % count else ((start - step) % count + count) % count
            val seg = segments[idx]
            if (seg.isVoiced && abs(seg.targetMidi - settings.scale.nearestMidiNote(seg.targetMidi)) > 0.25f) {
                selectedSegIndex = idx
                playheadMs = seg.startMs
                scrollTimelineToMs(seg.startMs)
                auditionSelectedNote(true)
                return
            }
        }
        onShowMessage("Semua nada sudah tepat pada ${settings.scale.label}!")
    }

    fun jumpOffBeat(forward: Boolean) {
        val offBeats = beatDrifts.filter { it.isOffBeat }
        if (offBeats.isEmpty()) {
            onShowMessage("Tidak ada ketukan lari saat ini.")
            return
        }
        val target = if (forward) {
            offBeats.firstOrNull { it.onsetMs > playheadMs + 30L } ?: offBeats.first()
        } else {
            offBeats.lastOrNull { it.onsetMs < playheadMs - 30L } ?: offBeats.last()
        }
        playheadMs = target.onsetMs
        val bestIdx = segments.indices.minByOrNull { i ->
            val seg = segments[i]
            val dist = abs(seg.startMs - target.onsetMs)
            if (seg.isVoiced) dist else dist + 180L
        } ?: -1
        if (bestIdx in segments.indices) {
            selectedSegIndex = bestIdx
            auditionSelectedNote(true)
        }
        scrollTimelineToMs(target.onsetMs)
        val sign = if (target.shiftMs > 0) "+" else ""
        onShowMessage("Ketukan lari $sign${target.shiftMs} ms (${formatKaraokeTime(target.onsetMs)})")
    }

    fun startAudition(corrected: Boolean) {
        val mono = rawMonoVocal ?: return
        isPreviewCorrected = corrected
        isBusy = true
        scope.launch {
            val audio = if (corrected) {
                VocalPitchCorrectionEngine.renderCorrectedVocal(mono, segments, settings)
            } else mono
            val playStereo = buildStereoWithOptionalKaraoke(audio)
            val totalMs = segments.lastOrNull()?.endMs ?: 0L
            val resumeMs = if (playheadMs in 1L until (totalMs - 300L).coerceAtLeast(1L)) playheadMs else 0L
            isBusy = false
            isPlaying = true
            previewPlayer.playStereo(
                scope = scope,
                stereoPcm = playStereo,
                startMs = resumeMs,
                onPositionMs = { playheadMs = it },
                onFinished = { isPlaying = false }
            )
        }
    }

    fun saveAndProceed(goToMixing: Boolean) {
        val mono = rawMonoVocal ?: return
        previewPlayer.stop()
        isPlaying = false
        isBusy = true
        val sessionJson = StudioSessionCodec.encodePitchSession(settings, segments)
        scope.launch {
            val rendered = VocalPitchCorrectionEngine.renderCorrectedVocal(mono, segments, settings)
            val saved = VocalPitchCorrectionEngine.savePitchCorrectedWav(context, rendered, take.vocalFileName)
            isBusy = false
            saved.onSuccess { (uri, fileName) ->
                val updatedMixJson = if (activeOffsetMs != take.recommendedOffsetMs && !take.mixParamsJson.isNullOrBlank()) {
                    StudioSessionCodec.decodeMixParams(take.mixParamsJson)
                        ?.copy(vocalOffsetMs = activeOffsetMs)
                        ?.let { StudioSessionCodec.encodeMixParams(it) }
                        ?: take.mixParamsJson
                } else take.mixParamsJson
                val updated = take.copy(
                    karaokeUri = activeKaraokeUri,
                    karaokeTitle = activeKaraokeTitle,
                    karaokeStartFrame = activeKaraokeStartFrame,
                    recommendedOffsetMs = activeOffsetMs,
                    pitchCorrectedUri = uri,
                    pitchCorrectedFileName = fileName,
                    pitchSessionJson = sessionJson,
                    mixParamsJson = updatedMixJson
                )
                onShowMessage("Pitch & timing tersimpan: $fileName")
                onSaved(updated, goToMixing)
            }.onFailure { err ->
                onShowMessage(err.message ?: "Gagal menyimpan hasil Pitch Correction.")
            }
        }
    }

    val selectedSeg = segments.getOrNull(selectedSegIndex)
    val offKeyCount = remember(segments, settings.scale) {
        segments.count { seg ->
            if (!seg.isVoiced) false else {
                val nearest = settings.scale.nearestMidiNote(seg.targetMidi)
                abs(seg.targetMidi - nearest) > 0.25f
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(PcBg, Color(0xFF101826), PcBg)))
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { previewPlayer.stop(); onBack() }, modifier = Modifier.testTag("pitch_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Pitch Correction Manual", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Text(
                    "${take.vocalFileName} • YIN Presisi <2 ct",
                    color = PcAccent,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = {
                    if (undoStack.isNotEmpty()) {
                        redoStack.add(segments)
                        segments = undoStack.removeAt(undoStack.lastIndex)
                        onShowMessage("Perubahan nada dibatalkan.")
                    }
                },
                enabled = undoStack.isNotEmpty(),
                modifier = Modifier.testTag("pitch_undo_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo koreksi nada",
                    tint = if (undoStack.isNotEmpty()) PcGold else Color.White.copy(alpha = 0.28f)
                )
            }
            IconButton(
                onClick = {
                    if (redoStack.isNotEmpty()) {
                        undoStack.add(segments)
                        segments = redoStack.removeAt(redoStack.lastIndex)
                        onShowMessage("Perubahan nada diulangi.")
                    }
                },
                enabled = redoStack.isNotEmpty(),
                modifier = Modifier.testTag("pitch_redo_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo koreksi nada",
                    tint = if (redoStack.isNotEmpty()) PcAccent else Color.White.copy(alpha = 0.28f)
                )
            }
            Icon(Icons.Default.Tune, contentDescription = null, tint = PcAccent, modifier = Modifier.padding(end = 10.dp))
        }
        VocalPipelineStepper(
            activeStage = 1,
            pitchDone = take.isVocalPitchCorrected,
            mixDone = !take.proMixedUri.isNullOrBlank(),
            masterDone = !take.masteredUri.isNullOrBlank()
        )

        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinearProgressIndicator(color = PcAccent, modifier = Modifier.width(190.dp))
                    Text("Menganalisis nada vokal (YIN CMNDF)...", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                }
            }
            return@Column
        }
        if (loadError != null) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(loadError!!, color = PcCoral, fontSize = 13.sp)
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Interactive Piano-Roll Pitch Canvas
            Surface(
                color = PcPanel,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, PcAccent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PIANO ROLL NADA (Geser Naik/Turun)", color = PcAccent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
                            Text(
                                "${segments.count { it.isVoiced }} nada • $offKeyCount perlu dirapikan",
                                color = if (offKeyCount > 0) PcCoral else PcMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf(1f to "1x", 1.5f to "1.5x", 2f to "2x").forEach { (z, lbl) ->
                                Surface(
                                    onClick = { zoomLevel = z },
                                    color = if (zoomLevel == z) PcAccent else PcCard,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        lbl,
                                        color = if (zoomLevel == z) Color.Black else Color.White.copy(alpha = 0.78f),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    val blockWidthDp = 32f * zoomLevel
                    val canvasWidthDp = max(320f, segments.size * blockWidthDp)
                    val span = (maxMidi - minMidi).coerceAtLeast(10f)
                    val totalMs = segments.lastOrNull()?.endMs?.coerceAtLeast(1L) ?: 1L

                    LaunchedEffect(playheadMs, isPlaying, canvasWidthDp) {
                        if (isPlaying && sharedScroll.maxValue > 0 && totalMs > 1L) {
                            val frac = (playheadMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                            val targetPx = (frac * sharedScroll.maxValue).toInt()
                            if (abs(targetPx - sharedScroll.value) > 28) {
                                sharedScroll.scrollTo(targetPx)
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth().height(if (beatGrid != null) 254.dp else 216.dp)) {
                        // Left note ruler + music guide label
                        Column(modifier = Modifier.width(34.dp).fillMaxSize()) {
                            Column(
                                modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(midiToNoteName(maxMidi), color = PcMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                Text(midiToNoteName((minMidi + maxMidi) / 2f), color = PcAccent, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                Text(midiToNoteName(minMidi), color = PcMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                            }
                            if (beatGrid != null) {
                                Box(modifier = Modifier.height(38.dp).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                    Text("BEAT", color = PcPurple, fontSize = 7.5.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0C121D))
                                .horizontalScroll(sharedScroll)
                        ) {
                            // TRACK 1: Vocal Piano Roll with vertical music beat grid & onset drift markers
                            Canvas(
                                modifier = Modifier
                                    .width(canvasWidthDp.dp)
                                    .weight(1f)
                                    .pointerInput(segments, minMidi, maxMidi) {
                                        detectTapGestures { pos ->
                                            if (segments.isNotEmpty()) {
                                                val idx = ((pos.x / size.width) * segments.size).toInt().coerceIn(0, segments.lastIndex)
                                                selectedSegIndex = idx
                                                playheadMs = segments[idx].startMs
                                            }
                                        }
                                    }
                                    .pointerInput(segments, minMidi, maxMidi) {
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                if (segments.isNotEmpty()) {
                                                    pushUndo()
                                                    val idx = ((start.x / size.width) * segments.size).toInt().coerceIn(0, segments.lastIndex)
                                                    selectedSegIndex = idx
                                                    playheadMs = segments[idx].startMs
                                                }
                                            },
                                            onDrag = { change, drag ->
                                                change.consume()
                                                if (selectedSegIndex in segments.indices && size.height > 1) {
                                                    val deltaSemi = -(drag.y / size.height) * span
                                                    val cur = segments[selectedSegIndex].shiftSemitones
                                                    updateSelectedShift(cur + deltaSemi, recordUndo = false)
                                                }
                                            }
                                        )
                                    }
                            ) {
                                val w = size.width
                                val h = size.height

                                // Vertical synchronized music beat grid lines
                                beatGrid?.let { g ->
                                    if (beatDivision == BeatGridDivision.EIGHTH) {
                                        g.halfBeatTimesMs.forEach { bm ->
                                            val bx = ((bm - activeOffsetMs).toFloat() / totalMs.toFloat()) * w
                                            if (bx in 0f..w) {
                                                drawLine(
                                                    color = PcPurple.copy(alpha = 0.08f),
                                                    start = Offset(bx, 0f),
                                                    end = Offset(bx, h),
                                                    strokeWidth = 1f
                                                )
                                            }
                                        }
                                    }
                                    g.beatTimesMs.forEachIndexed { bi, bm ->
                                        val bx = ((bm - activeOffsetMs).toFloat() / totalMs.toFloat()) * w
                                        if (bx in 0f..w) {
                                            val isBar = bi % 4 == 0
                                            drawLine(
                                                color = PcAccent.copy(alpha = if (isBar) 0.34f else 0.14f),
                                                start = Offset(bx, 0f),
                                                end = Offset(bx, h),
                                                strokeWidth = if (isBar) 2.2f else 1.2f
                                            )
                                        }
                                    }
                                }

                                // Subtle vertical time-band highlight for selected note
                                segments.getOrNull(selectedSegIndex)?.let { sel ->
                                    val sx = (sel.startMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                                    val ex = (sel.endMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                                    drawRect(
                                        color = PcGold.copy(alpha = 0.08f),
                                        topLeft = Offset(sx, 0f),
                                        size = Size((ex - sx).coerceAtLeast(6f), h)
                                    )
                                }

                                // Horizontal note lines
                                for (m in minMidi.toInt()..maxMidi.toInt()) {
                                    val y = h - ((m - minMidi) / span) * h
                                    val pc = ((m % 12) + 12) % 12
                                    val inScale = pc in settings.scale.pitchClasses
                                    val isC = pc == 0
                                    drawLine(
                                        color = when {
                                            isC -> Color.White.copy(alpha = 0.25f)
                                            inScale -> PcAccent.copy(alpha = 0.08f)
                                            else -> Color.White.copy(alpha = 0.03f)
                                        },
                                        start = Offset(0f, y),
                                        end = Offset(w, y),
                                        strokeWidth = if (isC) 1.5f else 1f
                                    )
                                }

                                // Vocal onset timing-drift markers + horizontal connector whiskers to nearest beat line
                                beatDrifts.forEach { d ->
                                    val dx = (d.onsetMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                                    if (d.isOffBeat) {
                                        val tx = ((d.targetGridMs - activeOffsetMs).toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                                        drawLine(
                                            color = PcCoral.copy(alpha = 0.72f),
                                            start = Offset(dx, 5f),
                                            end = Offset(tx, 5f),
                                            strokeWidth = 2f
                                        )
                                        drawCircle(
                                            color = PcAccent.copy(alpha = 0.85f),
                                            radius = 1.8f,
                                            center = Offset(tx, 5f)
                                        )
                                    }
                                    drawCircle(
                                        color = if (d.isOffBeat) PcCoral else Color(0xFF47D16C).copy(alpha = 0.65f),
                                        radius = if (d.isOffBeat) 3.6f else 2f,
                                        center = Offset(dx, 5f)
                                    )
                                }

                                val cellW = if (segments.isNotEmpty()) w / segments.size else w
                                segments.forEachIndexed { idx, seg ->
                                    val x = idx * cellW + 2f
                                    val barW = (cellW - 4f).coerceAtLeast(4f)
                                    if (!seg.isVoiced) return@forEachIndexed
                                    val origY = h - ((seg.detectedMidi - minMidi) / span) * h
                                    val targY = h - ((seg.targetMidi - minMidi) / span) * h
                                    val isSel = idx == selectedSegIndex
                                    val shifted = abs(seg.shiftSemitones) > 0.04f
                                    val nearest = settings.scale.nearestMidiNote(seg.targetMidi)
                                    val offKey = abs(seg.targetMidi - nearest) > 0.25f

                                    if (shifted) {
                                        drawLine(
                                            color = Color.White.copy(alpha = 0.35f),
                                            start = Offset(x, origY),
                                            end = Offset(x + barW, origY),
                                            strokeWidth = 3f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                                        )
                                        drawLine(
                                            color = PcGold.copy(alpha = 0.65f),
                                            start = Offset(x + barW / 2f, origY),
                                            end = Offset(x + barW / 2f, targY),
                                            strokeWidth = 2f
                                        )
                                    }

                                    val barColor = when {
                                        isSel -> PcGold
                                        shifted -> PcPurple
                                        offKey -> PcCoral.copy(alpha = 0.9f)
                                        else -> PcAccent
                                    }
                                    val topY = (targY - 8f).coerceIn(8f, h - 18f)
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(x, topY),
                                        size = Size(barW, 16f),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                    if (isSel) {
                                        drawRoundRect(
                                            color = Color.White,
                                            topLeft = Offset(x - 1f, topY - 1f),
                                            size = Size(barW + 2f, 18f),
                                            cornerRadius = CornerRadius(7f, 7f),
                                            style = Stroke(width = 2f)
                                        )
                                    }
                                }

                                if (isPlaying || playheadMs > 0L) {
                                    val px = (playheadMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                                    drawLine(
                                        color = if (isPlaying) Color.White else Color.White.copy(alpha = 0.55f),
                                        start = Offset(px, 0f),
                                        end = Offset(px, h),
                                        strokeWidth = if (isPlaying) 2.5f else 1.5f
                                    )
                                }
                            }

                            // TRACK 2: Locked Karaoke Guide Waveform (shifted by -activeOffsetMs + tap-to-seek!)
                            beatGrid?.let { g ->
                                Canvas(
                                    modifier = Modifier
                                        .width(canvasWidthDp.dp)
                                        .height(38.dp)
                                        .background(Color(0xFF141126))
                                        .pointerInput(totalMs) {
                                            detectTapGestures { pos ->
                                                if (size.width > 1) {
                                                    val frac = (pos.x / size.width).coerceIn(0f, 1f)
                                                    playheadMs = (frac * totalMs).toLong()
                                                }
                                            }
                                        }
                                ) {
                                    val w = size.width
                                    val h = size.height
                                    val mid = h * 0.5f
                                    val shiftPx = -(activeOffsetMs.toFloat() / totalMs.toFloat()) * w
                                    drawLine(PcPurple.copy(alpha = 0.35f), Offset(0f, 0f), Offset(w, 0f), strokeWidth = 1f)
                                    if (g.musicWaveform.isNotEmpty()) {
                                        val step = w / g.musicWaveform.size.toFloat()
                                        g.musicWaveform.forEachIndexed { idx, amp ->
                                            val x = idx * step + step * 0.5f + shiftPx
                                            if (x in -step..(w + step)) {
                                                val half = (amp * h * 0.44f).coerceAtLeast(1.5f)
                                                drawLine(
                                                    color = PcPurple.copy(alpha = 0.62f),
                                                    start = Offset(x, mid - half),
                                                    end = Offset(x, mid + half),
                                                    strokeWidth = (step * 0.62f).coerceIn(1.5f, 4f)
                                                )
                                            }
                                        }
                                    }
                                    // Subtle vertical band mirroring selected note time range on music waveform
                                    segments.getOrNull(selectedSegIndex)?.let { sel ->
                                        val sx = (sel.startMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                                        val ex = (sel.endMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                                        drawRect(
                                            color = PcGold.copy(alpha = 0.16f),
                                            topLeft = Offset(sx, 0f),
                                            size = Size((ex - sx).coerceAtLeast(6f), h)
                                        )
                                    }
                                    g.beatTimesMs.forEachIndexed { bi, bm ->
                                        val bx = ((bm - activeOffsetMs).toFloat() / totalMs.toFloat()) * w
                                        if (bx in 0f..w) {
                                            val isBar = bi % 4 == 0
                                            drawLine(
                                                PcAccent.copy(alpha = if (isBar) 0.78f else 0.36f),
                                                Offset(bx, 0f),
                                                Offset(bx, h),
                                                strokeWidth = if (isBar) 2.2f else 1.1f
                                            )
                                        }
                                    }
                                    if (isPlaying || playheadMs > 0L) {
                                        val px = (playheadMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                                        drawLine(Color.White, Offset(px, 0f), Offset(px, h), strokeWidth = 2f)
                                    }
                                }
                            }
                        }
                    }

                    // Color legend + quick rewind to 00:00
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LegendDot(PcAccent, "Tepat")
                            LegendDot(PcCoral, "Meleset")
                            LegendDot(PcPurple, "Dikoreksi")
                            LegendDot(PcGold, "Terpilih")
                        }
                        Surface(
                            onClick = { playheadMs = 0L; scrollTimelineToMs(0L) },
                            color = PcCard,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                "⏮ ${formatKaraokeTime(playheadMs)}",
                                color = PcAccent,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Selected note manual editor card (DAW Inspector)
            if (selectedSeg != null) {
                Surface(color = PcPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val cents = (selectedSeg.shiftSemitones * 100f).roundToInt()
                        val nearestTarget = settings.scale.nearestMidiNote(selectedSeg.targetMidi)
                        val devCents = ((selectedSeg.targetMidi - nearestTarget) * 100f).roundToInt()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Nada #${selectedSeg.id + 1} • ${formatKaraokeTime(selectedSeg.startMs)}",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${midiToNoteName(selectedSeg.detectedMidi)} → ${midiToNoteName(selectedSeg.targetMidi)} (${if (cents >= 0) "+" else ""}$cents ct) • Akurasi ${(selectedSeg.confidence * 100).roundToInt()}%",
                                    color = PcGold,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(onClick = { jumpOffKey(false) }, modifier = Modifier.testTag("pitch_prev_offkey_btn")) {
                                    Icon(Icons.Default.ChevronLeft, contentDescription = "Nada meleset sebelumnya", tint = PcCoral)
                                }
                                IconButton(onClick = { jumpOffKey(true) }, modifier = Modifier.testTag("pitch_next_offkey_btn")) {
                                    Icon(Icons.Default.ChevronRight, contentDescription = "Nada meleset berikutnya", tint = PcCoral)
                                }
                            }
                        }

                        // Real-time visual tuning needle (-50 .. 0 .. +50 ct)
                        PitchCentsGauge(centsDeviation = devCents)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { updateSelectedShift(selectedSeg.shiftSemitones - 1f, true) }, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text("-1 st", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { updateSelectedShift(selectedSeg.shiftSemitones - 0.1f, true) }, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text("-10ct", fontSize = 11.sp, color = PcAccent, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { updateSelectedShift(selectedSeg.shiftSemitones + 0.1f, true) }, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text("+10ct", fontSize = 11.sp, color = PcAccent, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { updateSelectedShift(selectedSeg.shiftSemitones + 1f, true) }, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text("+1 st", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { auditionSelectedNote(false) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Asli Not", fontSize = 10.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { auditionSelectedNote(true) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.GraphicEq, contentDescription = "Dengar nada koreksi", tint = PcAccent, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Koreksi", fontSize = 10.5.sp, color = PcAccent, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { updateSelectedShift(0f, true) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("0", fontSize = 11.sp, color = PcMuted, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    val snapped = settings.scale.nearestMidiNote(selectedSeg.detectedMidi)
                                    updateSelectedShift((snapped - selectedSeg.detectedMidi).coerceIn(-6f, 6f), true)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PcCard, contentColor = PcGold),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Snap", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (beatGrid != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { nudgeSelectedRegion(-35) },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("pitch_nudge_left_btn")
                                ) {
                                    Text("-35 ms", fontSize = 10.5.sp, color = PcPurple, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {
                                        val nearestDrift = beatDrifts.minByOrNull { abs(it.onsetMs - selectedSeg.startMs) }
                                        val delta = if (nearestDrift != null && abs(nearestDrift.onsetMs - selectedSeg.startMs) <= 220L) {
                                            nearestDrift.shiftMs
                                        } else {
                                            val g = beatGrid ?: return@Button
                                            val targets = if (beatDivision == BeatGridDivision.QUARTER) g.beatTimesMs else g.halfBeatTimesMs
                                            val songMs = selectedSeg.startMs + activeOffsetMs
                                            val nearestBeat = targets.minByOrNull { abs(it - songMs) } ?: return@Button
                                            (nearestBeat - songMs).toInt()
                                        }
                                        if (abs(delta) < 10) {
                                            onShowMessage("Frasa ini sudah pas pada ketukan.")
                                        } else {
                                            nudgeSelectedRegion(delta)
                                        }
                                    },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = PcPurple.copy(alpha = 0.22f), contentColor = PcPurple),
                                    modifier = Modifier.weight(1.15f).height(48.dp).testTag("pitch_nudge_snap_beat_btn")
                                ) {
                                    Text("Pas Beat", fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                                }
                                OutlinedButton(
                                    onClick = { nudgeSelectedRegion(35) },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("pitch_nudge_right_btn")
                                ) {
                                    Text("+35 ms", fontSize = 10.5.sp, color = PcPurple, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Scale / Key preset & Auto-Detect Key
            Surface(color = PcPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("TANGGA NADA (KEY / SCALE)", color = PcMuted, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                            detectedKeyHint?.let {
                                Text("Rekomendasi deteksi vokal: ${it.label}", color = PcAccent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Surface(
                            onClick = {
                                val detected = detectBestPitchScale(segments)
                                detectedKeyHint = detected
                                settings = settings.copy(scale = detected)
                                onShowMessage("Kunci terdeteksi: ${detected.label}")
                            },
                            color = PcAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                "Auto Key",
                                color = PcAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PitchScalePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.scale == preset,
                                onClick = { settings = settings.copy(scale = preset) },
                                label = { Text(preset.label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PcAccent,
                                    selectedLabelColor = Color.Black,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                pushUndo()
                                var fixed = 0
                                segments = segments.map { seg ->
                                    if (!seg.isVoiced) seg else {
                                        val snap = settings.scale.nearestMidiNote(seg.detectedMidi)
                                        val diff = snap - seg.detectedMidi
                                        if (abs(diff) > 0.25f) {
                                            fixed++
                                            seg.copy(shiftSemitones = diff.coerceIn(-3f, 3f))
                                        } else seg
                                    }
                                }
                                onShowMessage("$fixed nada meleset dirapikan ke ${settings.scale.label}.")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PcAccent, contentColor = Color.Black),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pitch_snap_offkey_btn")
                        ) {
                            Text("Snap Meleset", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        Button(
                            onClick = {
                                pushUndo()
                                segments = segments.map { seg ->
                                    if (!seg.isVoiced) seg else {
                                        val snap = settings.scale.nearestMidiNote(seg.detectedMidi)
                                        seg.copy(shiftSemitones = (snap - seg.detectedMidi).coerceIn(-3f, 3f))
                                    }
                                }
                                onShowMessage("Semua nada dirapikan ke ${settings.scale.label}.")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PcPurple, contentColor = Color.Black),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pitch_snap_all_btn")
                        ) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Semua", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                pushUndo()
                                segments = segments.map { it.copy(shiftSemitones = it.shiftSemitones * 0.65f) }
                                onShowMessage("Koreksi dihaluskan agar vokal tetap alami.")
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pitch_soften_btn")
                        ) {
                            Text("Haluskan 65%", color = PcGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                pushUndo()
                                segments = segments.map { it.copy(shiftSemitones = 0f) }
                                onShowMessage("Semua koreksi nada direset.")
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset semua", tint = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset Semua", color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
            }

            // Locked Karaoke Guide & Auto-Beat Quantize Panel
            PitchBeatSyncPanel(
                karaokeTitle = activeKaraokeTitle,
                hasKaraoke = karaokeStereo != null,
                recordedOffsetMs = take.recommendedOffsetMs,
                activeOffsetMs = activeOffsetMs,
                musicGuideVolume = musicGuideVolume,
                beatGrid = beatGrid,
                drifts = beatDrifts,
                division = beatDivision,
                quantizeStrength = quantizeStrength,
                lastSummary = timingSummary,
                isTimingModified = isTimingModified,
                isBusy = isBusy,
                onPickMusic = { musicPickerLauncher.launch(arrayOf("audio/*")) },
                onMusicVolumeChange = { musicGuideVolume = it },
                onDivisionChange = { newDiv ->
                    beatDivision = newDiv
                    val voc = rawMonoVocal
                    val k = karaokeStereo
                    if (voc != null && k != null) {
                        scope.launch { refreshBeatAnalysis(voc, k, activeOffsetMs, newDiv) }
                    }
                },
                onStrengthChange = { quantizeStrength = it },
                onDetectBeats = {
                    val voc = rawMonoVocal ?: return@PitchBeatSyncPanel
                    val k = karaokeStereo ?: return@PitchBeatSyncPanel
                    isBusy = true
                    scope.launch {
                        refreshBeatAnalysis(voc, k, activeOffsetMs, beatDivision)
                        isBusy = false
                        val g = beatGrid
                        val off = beatDrifts.count { it.isOffBeat }
                        if (g != null) {
                            onShowMessage("Terdeteksi ${String.format("%.1f", g.bpm)} BPM • $off ketukan vokal lari.")
                        } else {
                            onShowMessage("Audio musik terlalu pendek untuk deteksi ketukan.")
                        }
                    }
                },
                onAutoQuantize = {
                    val voc = rawMonoVocal ?: return@PitchBeatSyncPanel
                    val g = beatGrid ?: return@PitchBeatSyncPanel
                    isBusy = true
                    scope.launch {
                        val driftsNow = VocalTimingQuantizerEngine.detectVocalOnsetsAndDrifts(
                            monoVocal = voc,
                            grid = g,
                            offsetMs = activeOffsetMs,
                            division = beatDivision
                        )
                        val (warped, summary) = VocalTimingQuantizerEngine.quantizeVocalToBeatGrid(
                            monoVocal = voc,
                            drifts = driftsNow,
                            strength = quantizeStrength
                        )
                        // Preserve manual pitch shifts by segment ID when re-analyzing warped vocal
                        pushUndo()
                        val shiftById = segments.associate { it.id to it.shiftSemitones }
                        rawMonoVocal = warped
                        val reAnalyzed = VocalPitchCorrectionEngine.analyzeVocalNotes(warped).map { seg ->
                            val s = shiftById[seg.id] ?: 0f
                            seg.copy(shiftSemitones = s)
                        }
                        segments = reAnalyzed
                        selectedSegIndex = selectedSegIndex.coerceIn(0, (reAnalyzed.size - 1).coerceAtLeast(0))
                        beatDrifts = VocalTimingQuantizerEngine.detectVocalOnsetsAndDrifts(
                            monoVocal = warped,
                            grid = g,
                            offsetMs = activeOffsetMs,
                            division = beatDivision
                        )
                        timingSummary = summary.copy(bpm = g.bpm)
                        isTimingModified = summary.fixedCount > 0 || isTimingModified
                        isBusy = false
                        if (summary.fixedCount > 0) {
                            onShowMessage("${summary.fixedCount} ketukan dirapikan (${summary.avgDriftBeforeMs} → ${summary.avgDriftAfterMs} ms)!")
                        } else {
                            onShowMessage("Ketukan vokal sudah rapi mengikuti musik.")
                        }
                    }
                },
                onOffsetChange = { newOff ->
                    activeOffsetMs = newOff.coerceIn(-250, 250)
                    val voc = rawMonoVocal
                    val g = beatGrid
                    if (voc != null && g != null) {
                        scope.launch {
                            beatDrifts = VocalTimingQuantizerEngine.detectVocalOnsetsAndDrifts(
                                monoVocal = voc,
                                grid = g,
                                offsetMs = activeOffsetMs,
                                division = beatDivision
                            )
                        }
                    }
                },
                onAutoAlignGlobalOffset = {
                    val delta = timingSummary?.recommendedGlobalOffsetDeltaMs ?: 0
                    if (delta == 0) {
                        onShowMessage("Offset musik sudah optimal.")
                        return@PitchBeatSyncPanel
                    }
                    val updatedOff = (activeOffsetMs + delta).coerceIn(-250, 250)
                    activeOffsetMs = updatedOff
                    val voc = rawMonoVocal
                    val g = beatGrid
                    if (voc != null && g != null) {
                        scope.launch {
                            beatDrifts = VocalTimingQuantizerEngine.detectVocalOnsetsAndDrifts(
                                monoVocal = voc,
                                grid = g,
                                offsetMs = updatedOff,
                                division = beatDivision
                            )
                            timingSummary = timingSummary?.copy(recommendedGlobalOffsetDeltaMs = 0)
                            onShowMessage("Offset musik diselaraskan otomatis ke ${if (updatedOff > 0) "+" else ""}$updatedOff ms.")
                        }
                    } else {
                        timingSummary = timingSummary?.copy(recommendedGlobalOffsetDeltaMs = 0)
                        onShowMessage("Offset musik diselaraskan otomatis ke ${if (updatedOff > 0) "+" else ""}$updatedOff ms.")
                    }
                },
                onJumpOffBeat = { forward -> jumpOffBeat(forward) },
                onLockRecordedOffset = {
                    activeOffsetMs = take.recommendedOffsetMs
                    val voc = rawMonoVocal
                    val g = beatGrid
                    if (voc != null && g != null) {
                        scope.launch {
                            beatDrifts = VocalTimingQuantizerEngine.detectVocalOnsetsAndDrifts(
                                monoVocal = voc,
                                grid = g,
                                offsetMs = activeOffsetMs,
                                division = beatDivision
                            )
                        }
                    }
                    onShowMessage("Posisi musik dikunci kembali ke titik rekaman (${take.recommendedOffsetMs} ms).")
                },
                onResetTiming = {
                    val orig = originalMonoVocal ?: return@PitchBeatSyncPanel
                    isBusy = true
                    scope.launch {
                        val shiftById = segments.associate { it.id to it.shiftSemitones }
                        rawMonoVocal = orig
                        activeOffsetMs = take.recommendedOffsetMs
                        segments = VocalPitchCorrectionEngine.analyzeVocalNotes(orig).map { seg ->
                            seg.copy(shiftSemitones = shiftById[seg.id] ?: 0f)
                        }
                        selectedSegIndex = selectedSegIndex.coerceIn(0, (segments.size - 1).coerceAtLeast(0))
                        timingSummary = null
                        isTimingModified = false
                        refreshBeatAnalysis(orig, karaokeStereo, activeOffsetMs, beatDivision)
                        isBusy = false
                        onShowMessage("Timing vokal dikembalikan ke rekaman asli.")
                    }
                }
            )

            // Global natural tuning sliders
            Surface(color = PcPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StudioLabeledSlider("Kekuatan Koreksi (${(settings.strength * 100).roundToInt()}%)", settings.strength, 0f..1f) {
                        settings = settings.copy(strength = it)
                    }
                    StudioLabeledSlider("Kehalusan Transisi (${(settings.smoothing * 100).roundToInt()}%)", settings.smoothing, 0f..1f) {
                        settings = settings.copy(smoothing = it)
                    }
                    StudioLabeledSlider("Jaga Formant Natural (${(settings.formantPreserve * 100).roundToInt()}%)", settings.formantPreserve, 0f..1f) {
                        settings = settings.copy(formantPreserve = it)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
        }

        // Bottom audition & save bar
        Surface(color = Color(0xFF0E1521), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (karaokeStereo != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = PcPurple, modifier = Modifier.size(14.dp))
                            Text("Referensi Karaoke saat Pratinjau", color = PcMuted, fontSize = 10.5.sp)
                        }
                        FilterChip(
                            selected = withKaraokeAudition,
                            onClick = { withKaraokeAudition = !withKaraokeAudition },
                            label = { Text(if (withKaraokeAudition) "Musik ON" else "Vokal Saja", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PcPurple,
                                selectedLabelColor = Color.Black,
                                labelColor = Color.White
                            )
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { if (isPlaying && !isPreviewCorrected) { previewPlayer.stop(); isPlaying = false } else startAudition(false) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(if (isPlaying && !isPreviewCorrected) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text("Asli", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { if (isPlaying && isPreviewCorrected) { previewPlayer.stop(); isPlaying = false } else startAudition(true) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = PcAccent, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pitch_audition_corrected_btn")
                    ) {
                        Icon(if (isPlaying && isPreviewCorrected) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Koreksi", fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { saveAndProceed(false) },
                        enabled = !isBusy,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, tint = PcAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Simpan", color = PcAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { saveAndProceed(true) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = PcGold, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pitch_save_next_mix_btn")
                    ) {
                        Text(if (isBusy) "Memproses..." else "Simpan & Lanjut Mixing", fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
        Text(label, color = PcMuted, fontSize = 9.5.sp)
    }
}
