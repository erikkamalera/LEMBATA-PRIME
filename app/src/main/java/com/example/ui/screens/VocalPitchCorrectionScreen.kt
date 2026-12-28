package com.example.ui.screens

import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fullscreen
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
import com.example.media.DetectedChordSpan
import com.example.media.DevicePerformanceEngine
import com.example.media.BeatGridDivision
import com.example.media.BeatGridResult
import com.example.media.BeatQuantizeSummary
import com.example.media.HarmonyStackPreset
import com.example.media.HarmonyVoiceType
import com.example.media.MusicKeyDetectionResult
import com.example.media.PitchBusTelemetry
import com.example.media.PitchCorrectionSettings
import com.example.media.PitchNoteSegment
import com.example.media.PitchScalePreset
import com.example.media.STUDIO_SAMPLE_RATE
import com.example.media.StudioPcmPreviewPlayer
import com.example.media.StudioSessionCodec
import com.example.media.VocalBeatDrift
import com.example.media.VocalHarmonyEngine
import com.example.media.VocalHarmonyTrack
import com.example.media.PitchStylePreset
import com.example.media.VocalPitchCorrectionEngine
import com.example.media.VocalTakeRecord
import com.example.media.VocalTimingQuantizerEngine
import com.example.media.detectBestPitchScale
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.example.media.midiToNoteName
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import com.example.ui.components.premiumPressFx
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt

private val PcBg = Color(0xFF040720)
private val PcPanel = Color(0xFF091347)
private val PcCard = Color(0xFF0F1C5E)
private val PcAccent = Color(0xFF22E6FF)
private val PcGold = Color(0xFF38E4FF)
private val PcPurple = Color(0xFFD83AFF)
private val PcCoral = Color(0xFFFF4D7E)
private val PcMuted = Color(0xFF9DB0EA)

private data class PitchEditorSnapshot(
    val segments: List<PitchNoteSegment>,
    val harmonyTracks: List<VocalHarmonyTrack>
)

@Composable
fun VocalPitchCorrectionScreen(
    take: VocalTakeRecord,
    onBack: () -> Unit,
    onSaved: (updated: VocalTakeRecord, goToMixing: Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    onSelectStage: ((Int) -> Unit)? = null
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
    val undoStack = remember { mutableStateListOf<PitchEditorSnapshot>() }
    val redoStack = remember { mutableStateListOf<PitchEditorSnapshot>() }
    var selectedSegIndex by remember { mutableIntStateOf(-1) }
    var settings by remember { mutableStateOf(PitchCorrectionSettings()) }
    var detectedKeyHint by remember { mutableStateOf<PitchScalePreset?>(null) }
    var detectedMusicKey by remember { mutableStateOf<MusicKeyDetectionResult?>(null) }
    var detectedMusicChords by remember { mutableStateOf<List<DetectedChordSpan>>(emptyList()) }
    var harmonyTracks by remember { mutableStateOf<List<VocalHarmonyTrack>>(emptyList()) }
    var editingHarmonyId by remember { mutableStateOf<String?>(null) }
    var soloHarmonyId by remember { mutableStateOf<String?>(null) }
    var showHarmonyDialog by remember { mutableStateOf(false) }
    var showMacroDialog by remember { mutableStateOf(false) }
    var showIntonationAuditDialog by remember { mutableStateOf(false) }
    var activeTool by remember { mutableStateOf(MelodyneTool.PITCH) }
    var zoomLevel by remember { mutableFloatStateOf(1f) }
    var isPianoRollFullScreen by remember { mutableStateOf(false) }
    var focusOctaveZoom by remember { mutableStateOf(false) }
    val sharedScroll = rememberScrollState()
    BackHandler(enabled = isPianoRollFullScreen) { isPianoRollFullScreen = false }

    var isPlaying by remember { mutableStateOf(false) }
    var isPreviewCorrected by remember { mutableStateOf(true) }
    var playheadMs by remember { mutableLongStateOf(0L) }
    var isBusy by remember { mutableStateOf(false) }
    var autoAuditionOnTap by remember { mutableStateOf(false) }
    var harmonyDuckingEnabled by remember { mutableStateOf(true) }
    var lastBusTelemetry by remember { mutableStateOf<PitchBusTelemetry?>(null) }
    val deviceReport = remember { DevicePerformanceEngine.inspect(context) }
    var analysisProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(karaokeStereo, settings.scale, activeKaraokeStartFrame, activeOffsetMs, segments.lastOrNull()?.endMs) {
        val kStereo = karaokeStereo
        val durMs = segments.lastOrNull()?.endMs ?: 0L
        if (kStereo == null || durMs < 400L) {
            detectedMusicChords = emptyList()
        } else {
            detectedMusicChords = VocalHarmonyEngine.detectChordsFromMusic(
                karaokeStereo = kStereo,
                karaokeStartFrame = activeKaraokeStartFrame,
                durationMs = durMs,
                offsetMs = activeOffsetMs,
                scale = settings.scale
            )
        }
    }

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
                            val mKey = VocalHarmonyEngine.detectKeyFromMusic(
                                karaokeStereo = kd.pcm,
                                karaokeStartFrame = 0,
                                vocalLengthFrames = voc.size,
                                fallbackSegments = segments
                            )
                            detectedMusicKey = mKey
                            detectedKeyHint = mKey.scale
                            settings = settings.copy(scale = mKey.scale)
                            if (harmonyTracks.isNotEmpty()) {
                                val updatedH = harmonyTracks.map { t ->
                                    if (t.isManuallyEdited) t else {
                                        when (t.name) {
                                            "Double L" -> t.copy(
                                                noteShifts = segments.associate { it.id to (it.shiftSemitones + 0.08f) },
                                                detectedKeyName = mKey.scale.label
                                            )
                                            "Double R" -> t.copy(
                                                noteShifts = segments.associate { it.id to (it.shiftSemitones - 0.08f) },
                                                detectedKeyName = mKey.scale.label
                                            )
                                            else -> {
                                                val sMap = VocalHarmonyEngine.generateChordAwareHarmonyShifts(
                                                    leadSegments = segments,
                                                    scale = mKey.scale,
                                                    voiceType = t.voiceType,
                                                    karaokeStereo = kd.pcm,
                                                    karaokeStartFrame = 0,
                                                    offsetMs = activeOffsetMs
                                                )
                                                t.copy(noteShifts = sMap, detectedKeyName = mKey.scale.label, isChordAware = true)
                                            }
                                        }
                                    }
                                }
                                harmonyTracks = updatedH
                            }
                        }
                        onShowMessage("Musik panduan terpasang: $resolved • Kunci diselaraskan otomatis.")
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
            maxSeconds = deviceReport.recommendedAudioMaxSeconds
        )
        decoded.onSuccess { d ->
            val mono = VocalPitchCorrectionEngine.extractMonoFromStereo(d.pcm)
            originalMonoVocal = mono
            rawMonoVocal = mono
            activeOffsetMs = take.recommendedOffsetMs
            val restored = StudioSessionCodec.decodePitchSessionFull(take.pitchSessionJson)
            val useAdaptive = restored?.settings?.adaptiveBlobs ?: false
            analysisProgress = 0.05f
            val analyzed = VocalPitchCorrectionEngine.analyzeVocalNotesSegmented(
                monoVocal = mono,
                adaptiveSyllables = useAdaptive,
                maxChunkSeconds = deviceReport.pitchAnalysisChunkSeconds,
                onProgress = { analysisProgress = it }
            )
            val bestKey = detectBestPitchScale(analyzed)
            detectedKeyHint = bestKey
            if (restored != null) {
                settings = restored.settings
                segments = analyzed.map { seg ->
                    val savedShift = restored.shifts[seg.id] ?: 0f
                    val mod = restored.noteMods[seg.id]
                    seg.copy(
                        shiftSemitones = savedShift,
                        driftAmount = mod?.driftAmount ?: 0f,
                        vibratoScale = mod?.vibratoScale ?: 1f,
                        formantShift = mod?.formantShift ?: 0f,
                        amplitudeGain = mod?.amplitudeGain ?: 1f,
                        isMuted = mod?.isMuted ?: false
                    )
                }
                harmonyTracks = restored.harmonies
                if (restored.shifts.isNotEmpty() || restored.harmonies.isNotEmpty() || restored.noteMods.isNotEmpty()) {
                    val hInfo = if (restored.harmonies.isNotEmpty()) " • ${restored.harmonies.size} harmony" else ""
                    onShowMessage("${restored.shifts.size} koreksi not dipulihkan$hInfo.")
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
                    val mKey = VocalHarmonyEngine.detectKeyFromMusic(
                        karaokeStereo = kd.pcm,
                        karaokeStartFrame = activeKaraokeStartFrame,
                        vocalLengthFrames = mono.size,
                        fallbackSegments = segments
                    )
                    detectedMusicKey = mKey
                    detectedKeyHint = mKey.scale
                    if (restored == null) {
                        settings = settings.copy(scale = mKey.scale)
                    } else if (harmonyTracks.isNotEmpty() && harmonyTracks.all { !it.isManuallyEdited && it.detectedKeyName != mKey.scale.label }) {
                        settings = settings.copy(scale = mKey.scale)
                        harmonyTracks = harmonyTracks.map { t ->
                            when (t.name) {
                                "Double L" -> t.copy(
                                    noteShifts = segments.associate { it.id to (it.shiftSemitones + 0.08f) },
                                    detectedKeyName = mKey.scale.label
                                )
                                "Double R" -> t.copy(
                                    noteShifts = segments.associate { it.id to (it.shiftSemitones - 0.08f) },
                                    detectedKeyName = mKey.scale.label
                                )
                                else -> {
                                    val sMap = VocalHarmonyEngine.generateChordAwareHarmonyShifts(
                                        leadSegments = segments,
                                        scale = mKey.scale,
                                        voiceType = t.voiceType,
                                        karaokeStereo = kd.pcm,
                                        karaokeStartFrame = activeKaraokeStartFrame,
                                        offsetMs = activeOffsetMs
                                    )
                                    t.copy(noteShifts = sMap, detectedKeyName = mKey.scale.label, isChordAware = true)
                                }
                            }
                        }
                    }
                }
            }
            isLoading = false
        }.onFailure { err ->
            loadError = err.message ?: "Gagal memuat audio vokal."
            isLoading = false
        }
    }

    val editingHarmony = remember(harmonyTracks, editingHarmonyId) {
        harmonyTracks.firstOrNull { it.id == editingHarmonyId }
    }
    val activeAccent = if (editingHarmony != null) harmonyTrackColor(editingHarmony.voiceType.isHigh) else PcAccent

    val voicedMidis = remember(segments, editingHarmony) {
        val list = ArrayList<Float>(segments.size * 2)
        segments.forEach { s ->
            if (s.isVoiced) {
                list.add(s.targetMidi)
                if (editingHarmony != null) {
                    val hs = editingHarmony.noteShifts[s.id] ?: (s.shiftSemitones + editingHarmony.voiceType.chromaticFallback)
                    list.add(s.detectedMidi + hs)
                }
            }
        }
        list
    }
    val minMidi = remember(voicedMidis) { ((voicedMidis.minOrNull() ?: 52f) - 4f).coerceIn(32f, 65f) }
    val maxMidi = remember(voicedMidis) { ((voicedMidis.maxOrNull() ?: 67f) + 4f).coerceIn(minMidi + 12f, 88f) }

    fun pushUndo() {
        undoStack.add(PitchEditorSnapshot(segments, harmonyTracks))
        if (undoStack.size > 25) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun getHarmonyShiftFor(track: VocalHarmonyTrack, seg: PitchNoteSegment): Float =
        track.noteShifts[seg.id] ?: (seg.shiftSemitones + track.voiceType.chromaticFallback)

    fun updateSelectedShift(newShift: Float, recordUndo: Boolean = false) {
        if (selectedSegIndex !in segments.indices) return
        if (recordUndo) pushUndo()
        val activeH = editingHarmony
        if (activeH != null) {
            val segId = segments[selectedSegIndex].id
            val clamped = newShift.coerceIn(-12f, 12f)
            harmonyTracks = harmonyTracks.map { t ->
                if (t.id == activeH.id) {
                    val updatedMap = HashMap(t.noteShifts).apply { put(segId, clamped) }
                    t.copy(noteShifts = updatedMap, isManuallyEdited = true)
                } else t
            }
            return
        }
        val clamped = newShift.coerceIn(-6f, 6f)
        val movedSeg = segments[selectedSegIndex].copy(shiftSemitones = clamped)
        segments = segments.mapIndexed { i, seg ->
            if (i == selectedSegIndex) movedSeg else seg
        }
        // Keep auto-generated harmony tracks harmonically locked whenever a Lead note is dragged up/down!
        if (harmonyTracks.isNotEmpty()) {
            harmonyTracks = harmonyTracks.map { t ->
                if (t.isManuallyEdited) t else {
                    val newHShift = when (t.name) {
                        "Double L" -> (clamped + 0.08f).coerceIn(-12f, 12f)
                        "Double R" -> (clamped - 0.08f).coerceIn(-12f, 12f)
                        else -> VocalHarmonyEngine.computeDiatonicShiftForNote(movedSeg, settings.scale, t.voiceType)
                    }
                    val updatedMap = HashMap(t.noteShifts).apply { put(movedSeg.id, newHShift) }
                    t.copy(noteShifts = updatedMap)
                }
            }
        }
    }

    fun toggleHarmonyNoteMuted(segId: Int) {
        val activeH = editingHarmony ?: run {
            onShowMessage("Pilih track Harmony di atas piano roll terlebih dahulu.")
            return
        }
        pushUndo()
        var nowErased = false
        harmonyTracks = harmonyTracks.map { t ->
            if (t.id == activeH.id) {
                val nextSet = if (segId in t.mutedNoteIds) {
                    nowErased = false
                    t.mutedNoteIds - segId
                } else {
                    nowErased = true
                    t.mutedNoteIds + segId
                }
                t.copy(mutedNoteIds = nextSet)
            } else t
        }
        onShowMessage(
            if (nowErased) "Bagian harmoni not #${segId + 1} dihapus (${activeH.name})."
            else "Bagian harmoni not #${segId + 1} dipulihkan (${activeH.name})."
        )
    }

    fun restoreAllHarmonyNotes() {
        val activeH = editingHarmony ?: return
        if (activeH.mutedNoteIds.isEmpty()) return
        pushUndo()
        harmonyTracks = harmonyTracks.map { t ->
            if (t.id == activeH.id) t.copy(mutedNoteIds = emptySet()) else t
        }
        onShowMessage("Semua bagian harmoni ${activeH.name} dipulihkan.")
    }

    fun updateNoteAt(index: Int, transform: (PitchNoteSegment) -> PitchNoteSegment) {
        if (index !in segments.indices) return
        segments = segments.mapIndexed { i, seg -> if (i == index) transform(seg) else seg }
    }

    fun updateSelectedNote(transform: (PitchNoteSegment) -> PitchNoteSegment) {
        updateNoteAt(selectedSegIndex, transform)
    }

    fun doubleTapSnapAt(index: Int) {
        val seg = segments.getOrNull(index) ?: return
        val activeH = editingHarmony
        if (activeH != null) {
            pushUndo()
            val curMidi = seg.detectedMidi + getHarmonyShiftFor(activeH, seg)
            val snapped = settings.scale.nearestMidiNote(curMidi)
            val newShift = (snapped - seg.detectedMidi).coerceIn(-12f, 12f)
            harmonyTracks = harmonyTracks.map { t ->
                if (t.id == activeH.id) {
                    val updatedMap = HashMap(t.noteShifts).apply { put(seg.id, newShift) }
                    t.copy(noteShifts = updatedMap, isManuallyEdited = true)
                } else t
            }
            onShowMessage("Nada harmony di-snap ke ${midiToNoteName(snapped)}.")
        } else {
            pushUndo()
            val snapped = settings.scale.nearestMidiNote(seg.targetMidi)
            val newShift = (snapped - seg.detectedMidi).coerceIn(-6f, 6f)
            updateNoteAt(index) { it.copy(shiftSemitones = newShift) }
            onShowMessage("Blob #${seg.id + 1} di-snap ke ${midiToNoteName(snapped)}.")
        }
    }

    fun splitSelectedBlob() {
        val seg = segments.getOrNull(selectedSegIndex) ?: return
        if (seg.endMs - seg.startMs < 110L) {
            onShowMessage("Blob terlalu pendek untuk dipisah.")
            return
        }
        pushUndo()
        val splitIdx = selectedSegIndex
        segments = VocalPitchCorrectionEngine.splitSegment(segments, splitIdx)
        if (harmonyTracks.isNotEmpty()) {
            harmonyTracks = harmonyTracks.map { h ->
                h.copy(
                    noteShifts = VocalHarmonyEngine.remapNoteShiftsOnSplit(h.noteShifts, splitIdx),
                    mutedNoteIds = VocalHarmonyEngine.remapMutedIdsOnSplit(h.mutedNoteIds, splitIdx)
                )
            }
        }
        onShowMessage("Blob dipisah menjadi 2 bagian (harmony ikut sinkron).")
    }

    fun mergeSelectedBlob() {
        if (selectedSegIndex !in 0 until segments.lastIndex) {
            onShowMessage("Tidak ada blob berikutnya untuk digabung.")
            return
        }
        pushUndo()
        val mergeIdx = selectedSegIndex
        segments = VocalPitchCorrectionEngine.mergeWithNext(segments, mergeIdx)
        if (harmonyTracks.isNotEmpty()) {
            harmonyTracks = harmonyTracks.map { h ->
                h.copy(
                    noteShifts = VocalHarmonyEngine.remapNoteShiftsOnMerge(h.noteShifts, mergeIdx),
                    mutedNoteIds = VocalHarmonyEngine.remapMutedIdsOnMerge(h.mutedNoteIds, mergeIdx)
                )
            }
        }
        selectedSegIndex = mergeIdx.coerceIn(0, (segments.size - 1).coerceAtLeast(0))
        onShowMessage("2 blob bersebelahan berhasil digabung (harmony ikut sinkron).")
    }

    fun defaultFormantFor(voiceType: HarmonyVoiceType): Float = when (voiceType) {
        HarmonyVoiceType.HIGH_THIRD -> -0.5f
        HarmonyVoiceType.HIGH_FIFTH -> -0.9f
        HarmonyVoiceType.HIGH_OCTAVE -> -1.4f
        HarmonyVoiceType.LOW_THIRD -> 0.4f
        HarmonyVoiceType.LOW_FIFTH -> 0.8f
        HarmonyVoiceType.LOW_OCTAVE -> 1.2f
    }

    suspend fun buildHarmonyTrackSmart(
        voiceType: HarmonyVoiceType,
        useScale: PitchScalePreset,
        slotIndex: Int,
        useChordSmart: Boolean,
        precomputedShifts: Map<Int, Float>? = null
    ): VocalHarmonyTrack {
        val shifts = precomputedShifts ?: if (useChordSmart && karaokeStereo != null) {
            VocalHarmonyEngine.generateChordAwareHarmonyShifts(
                leadSegments = segments,
                scale = useScale,
                voiceType = voiceType,
                karaokeStereo = karaokeStereo,
                karaokeStartFrame = activeKaraokeStartFrame,
                offsetMs = activeOffsetMs
            )
        } else {
            VocalHarmonyEngine.generateDiatonicNoteShifts(segments, useScale, voiceType)
        }
        val autoPan = when (slotIndex % 4) {
            0 -> if (voiceType.isHigh) -0.46f else 0.46f
            1 -> if (voiceType.isHigh) 0.46f else -0.46f
            2 -> -0.72f
            else -> 0.72f
        }
        return VocalHarmonyTrack(
            id = "harm_${System.currentTimeMillis()}_$slotIndex",
            name = "Harmony ${voiceType.shortLabel}",
            voiceType = voiceType,
            volume = 0.56f,
            pan = autoPan,
            isMuted = false,
            detectedKeyName = useScale.label,
            noteShifts = shifts,
            isManuallyEdited = false,
            formantShift = defaultFormantFor(voiceType),
            humanize = 0.45f,
            warmth = if (voiceType.isHigh) 0.36f else 0.42f,
            reverbSend = 0.20f,
            isChordAware = useChordSmart && karaokeStereo != null
        )
    }

    fun createHarmonyTrack(voiceType: HarmonyVoiceType, useScale: PitchScalePreset, useChordSmart: Boolean) {
        if (segments.isEmpty() || harmonyTracks.size >= 4) return
        isBusy = true
        showHarmonyDialog = false
        scope.launch {
            pushUndo()
            val newTrack = buildHarmonyTrackSmart(voiceType, useScale, harmonyTracks.size, useChordSmart)
            harmonyTracks = harmonyTracks + newTrack
            editingHarmonyId = newTrack.id
            settings = settings.copy(scale = useScale)
            isBusy = false
            val modeLbl = if (newTrack.isChordAware) {
                val chordSuffix = if (detectedMusicChords.isNotEmpty()) " • ${detectedMusicChords.size} segmen akor" else ""
                "Akor Pintar$chordSuffix"
            } else "Diatonis"
            onShowMessage("${newTrack.name} dibuat ($modeLbl • ${useScale.label}). Bisa diedit manual!")
        }
    }

    fun createHarmonyStackPreset(preset: HarmonyStackPreset, useScale: PitchScalePreset, useChordSmart: Boolean) {
        if (segments.isEmpty()) return
        val remaining = (4 - harmonyTracks.size).coerceAtLeast(0)
        if (remaining <= 0) {
            onShowMessage("Maksimal 4 track harmony sudah terpakai.")
            return
        }
        isBusy = true
        showHarmonyDialog = false
        scope.launch {
            pushUndo()
            val startIdx = harmonyTracks.size
            val toAdd = if (preset == HarmonyStackPreset.DOUBLE_WIDE) {
                val baseId = System.currentTimeMillis()
                val leftShifts = segments.associate { it.id to (it.shiftSemitones + 0.08f) }
                val rightShifts = segments.associate { it.id to (it.shiftSemitones - 0.08f) }
                listOf(
                    VocalHarmonyTrack(
                        id = "harm_${baseId}_dblL",
                        name = "Double L",
                        voiceType = HarmonyVoiceType.HIGH_THIRD,
                        volume = 0.42f,
                        pan = -0.64f,
                        isMuted = false,
                        detectedKeyName = useScale.label,
                        noteShifts = leftShifts,
                        isManuallyEdited = false,
                        formantShift = 0f,
                        humanize = 0.65f,
                        warmth = 0.40f,
                        reverbSend = 0.24f,
                        isChordAware = false
                    ),
                    VocalHarmonyTrack(
                        id = "harm_${baseId}_dblR",
                        name = "Double R",
                        voiceType = HarmonyVoiceType.LOW_THIRD,
                        volume = 0.42f,
                        pan = 0.64f,
                        isMuted = false,
                        detectedKeyName = useScale.label,
                        noteShifts = rightShifts,
                        isManuallyEdited = false,
                        formantShift = 0f,
                        humanize = 0.65f,
                        warmth = 0.40f,
                        reverbSend = 0.24f,
                        isChordAware = false
                    )
                ).take(remaining)
            } else {
                val targetVoices = preset.voices.take(remaining)
                val solvedStacks = VocalHarmonyEngine.generateMultiVoiceHarmonyStacks(
                    leadSegments = segments,
                    scale = useScale,
                    voiceTypes = targetVoices,
                    karaokeStereo = karaokeStereo,
                    karaokeStartFrame = activeKaraokeStartFrame,
                    offsetMs = activeOffsetMs,
                    useChordSmart = useChordSmart
                )
                targetVoices.mapIndexed { i, vt ->
                    buildHarmonyTrackSmart(vt, useScale, startIdx + i, useChordSmart, solvedStacks.getOrNull(i))
                }
            }
            harmonyTracks = harmonyTracks + toAdd
            editingHarmonyId = toAdd.firstOrNull()?.id
            settings = settings.copy(scale = useScale)
            isBusy = false
            val msg = if (preset == HarmonyStackPreset.DOUBLE_WIDE) {
                "${preset.title}: ${toAdd.size} layer stereo ±8¢ dibuat (penebal vokal studio)!"
            } else {
                val modeLbl = if (useChordSmart && karaokeStereo != null) "Akor Pintar" else "Diatonis"
                "${preset.title}: ${toAdd.size} jalur harmoni dibuat ($modeLbl • ${useScale.label})!"
            }
            onShowMessage(msg)
        }
    }

    fun regenerateHarmonyTrack(trackId: String) {
        pushUndo()
        val useScale = settings.scale
        harmonyTracks = harmonyTracks.map { t ->
            if (t.id == trackId) {
                when (t.name) {
                    "Double L" -> t.copy(
                        noteShifts = segments.associate { it.id to (it.shiftSemitones + 0.08f) },
                        detectedKeyName = useScale.label,
                        isManuallyEdited = false,
                        isChordAware = false
                    )
                    "Double R" -> t.copy(
                        noteShifts = segments.associate { it.id to (it.shiftSemitones - 0.08f) },
                        detectedKeyName = useScale.label,
                        isManuallyEdited = false,
                        isChordAware = false
                    )
                    else -> {
                        val shifts = VocalHarmonyEngine.generateDiatonicNoteShifts(segments, useScale, t.voiceType)
                        t.copy(noteShifts = shifts, detectedKeyName = useScale.label, isManuallyEdited = false, isChordAware = false)
                    }
                }
            } else t
        }
        onShowMessage("Harmony dibagi ulang otomatis mengikuti ${useScale.label}.")
    }

    fun reharmonizeTrackChordAware(trackId: String) {
        val target = harmonyTracks.firstOrNull { it.id == trackId } ?: return
        isBusy = true
        scope.launch {
            pushUndo()
            val shifts = VocalHarmonyEngine.generateChordAwareHarmonyShifts(
                leadSegments = segments,
                scale = settings.scale,
                voiceType = target.voiceType,
                karaokeStereo = karaokeStereo,
                karaokeStartFrame = activeKaraokeStartFrame,
                offsetMs = activeOffsetMs
            )
            val chords = VocalHarmonyEngine.detectChordsFromMusic(
                karaokeStereo = karaokeStereo,
                karaokeStartFrame = activeKaraokeStartFrame,
                durationMs = segments.lastOrNull()?.endMs ?: 0L,
                offsetMs = activeOffsetMs,
                scale = settings.scale
            )
            detectedMusicChords = chords
            harmonyTracks = harmonyTracks.map { t ->
                if (t.id == trackId) {
                    t.copy(noteShifts = shifts, detectedKeyName = settings.scale.label, isManuallyEdited = false, isChordAware = true)
                } else t
            }
            isBusy = false
            val chordInfo = if (chords.isNotEmpty()) " • ${chords.size} segmen kord terdeteksi" else ""
            onShowMessage("${target.name} diselaraskan dengan akor musik (${settings.scale.label}$chordInfo).")
        }
    }

    fun transposeHarmonyTrack(trackId: String, deltaSemi: Int) {
        pushUndo()
        harmonyTracks = harmonyTracks.map { t ->
            if (t.id == trackId) {
                val updated = HashMap<Int, Float>(t.noteShifts.size)
                segments.forEach { s ->
                    if (s.isVoiced) {
                        val cur = t.noteShifts[s.id] ?: (s.shiftSemitones + t.voiceType.chromaticFallback)
                        updated[s.id] = (cur + deltaSemi).coerceIn(-12f, 12f)
                    }
                }
                t.copy(noteShifts = updated, isManuallyEdited = true)
            } else t
        }
        onShowMessage("Track harmony ditranspose ${if (deltaSemi > 0) "+" else ""}$deltaSemi st.")
    }

    fun syncAllHarmonyTracksToScale(useScale: PitchScalePreset) {
        if (harmonyTracks.isEmpty()) return
        isBusy = true
        scope.launch {
            pushUndo()
            val updated = harmonyTracks.map { t ->
                when {
                    t.name == "Double L" -> t.copy(
                        noteShifts = segments.associate { it.id to (it.shiftSemitones + 0.08f) },
                        detectedKeyName = useScale.label,
                        isManuallyEdited = false
                    )
                    t.name == "Double R" -> t.copy(
                        noteShifts = segments.associate { it.id to (it.shiftSemitones - 0.08f) },
                        detectedKeyName = useScale.label,
                        isManuallyEdited = false
                    )
                    t.isChordAware && karaokeStereo != null -> {
                        val shifts = VocalHarmonyEngine.generateChordAwareHarmonyShifts(
                            leadSegments = segments,
                            scale = useScale,
                            voiceType = t.voiceType,
                            karaokeStereo = karaokeStereo,
                            karaokeStartFrame = activeKaraokeStartFrame,
                            offsetMs = activeOffsetMs
                        )
                        t.copy(noteShifts = shifts, detectedKeyName = useScale.label, isManuallyEdited = false)
                    }
                    else -> {
                        val shifts = VocalHarmonyEngine.generateDiatonicNoteShifts(segments, useScale, t.voiceType)
                        t.copy(noteShifts = shifts, detectedKeyName = useScale.label, isManuallyEdited = false)
                    }
                }
            }
            harmonyTracks = updated
            isBusy = false
            onShowMessage("Semua ${harmonyTracks.size} track harmony diselaraskan ke ${useScale.label}.")
        }
    }

    fun switchBlobSegmentationMode(adaptive: Boolean) {
        val mono = rawMonoVocal ?: return
        isBusy = true
        scope.launch {
            pushUndo()
            val newSegs = VocalPitchCorrectionEngine.analyzeVocalNotesSegmented(
                monoVocal = mono,
                adaptiveSyllables = adaptive,
                maxChunkSeconds = deviceReport.pitchAnalysisChunkSeconds,
                onProgress = { analysisProgress = it }
            )
            segments = newSegs
            selectedSegIndex = newSegs.indexOfFirst { it.isVoiced }.takeIf { it >= 0 } ?: 0
            settings = settings.copy(adaptiveBlobs = adaptive)
            // Regenerate harmony maps cleanly to match new segment boundaries
            if (harmonyTracks.isNotEmpty()) {
                harmonyTracks = harmonyTracks.map { t ->
                    val shifts = if (t.isChordAware && karaokeStereo != null) {
                        VocalHarmonyEngine.generateChordAwareHarmonyShifts(
                            leadSegments = newSegs,
                            scale = settings.scale,
                            voiceType = t.voiceType,
                            karaokeStereo = karaokeStereo,
                            karaokeStartFrame = activeKaraokeStartFrame,
                            offsetMs = activeOffsetMs
                        )
                    } else {
                        VocalHarmonyEngine.generateDiatonicNoteShifts(newSegs, settings.scale, t.voiceType)
                    }
                    t.copy(noteShifts = shifts, isManuallyEdited = false)
                }
            }
            isBusy = false
            onShowMessage(if (adaptive) "Mode Blob Alami aktif (${newSegs.size} suku kata terdeteksi)." else "Mode Grid Seragam aktif (${newSegs.size} blob).")
        }
    }

    fun redetectKeyFromMusicAndNotify() {
        val voc = rawMonoVocal ?: return
        isBusy = true
        scope.launch {
            val mKey = VocalHarmonyEngine.detectKeyFromMusic(
                karaokeStereo = karaokeStereo,
                karaokeStartFrame = activeKaraokeStartFrame,
                vocalLengthFrames = voc.size,
                fallbackSegments = segments
            )
            detectedMusicKey = mKey
            detectedKeyHint = mKey.scale
            settings = settings.copy(scale = mKey.scale)
            isBusy = false
            onShowMessage("Kunci terdeteksi ulang: ${mKey.scale.label} (${(mKey.confidence * 100).roundToInt()}% dari ${mKey.sourceLabel}).")
        }
    }

    fun auditionSelectedNote(corrected: Boolean = true) {
        val mono = rawMonoVocal ?: return
        val seg = segments.getOrNull(selectedSegIndex) ?: return
        val activeH = editingHarmony
        scope.launch {
            val sr = STUDIO_SAMPLE_RATE
            val startFrame = (((seg.startMs - 240L).coerceAtLeast(0L) * sr) / 1000L).toInt()
            val endFrame = (((seg.endMs + 240L) * sr) / 1000L).toInt().coerceAtMost(mono.size)
            if (endFrame <= startFrame + 64) return@launch

            val leadSlice = VocalPitchCorrectionEngine.renderNotePreviewSlice(
                monoVocal = mono,
                segments = segments,
                segIndex = selectedSegIndex,
                settings = settings,
                corrected = corrected
            )
            if (leadSlice.isEmpty()) return@launch

            // Optionally blend the edited harmony note slice right against the lead note
            val combinedMono = if (corrected && activeH != null) {
                val rawSlice = mono.copyOfRange(startFrame, endFrame)
                val localStartMs = (startFrame * 1000L) / sr
                val localEndMs = (endFrame * 1000L) / sr
                val localSegs = segments.filter { it.endMs > localStartMs && it.startMs < localEndMs }
                val localShiftMap = HashMap<Int, Float>()
                val localMutedIds = HashSet<Int>()
                val mappedSegs = localSegs.mapIndexed { i, s ->
                    localShiftMap[i] = getHarmonyShiftFor(activeH, s)
                    if (s.id in activeH.mutedNoteIds) localMutedIds.add(i)
                    s.copy(
                        id = i,
                        startMs = (s.startMs - localStartMs).coerceAtLeast(0L),
                        endMs = (s.endMs - localStartMs).coerceAtLeast(0L)
                    )
                }
                val tempTrack = activeH.copy(noteShifts = localShiftMap, mutedNoteIds = localMutedIds)
                val harmSlice = VocalHarmonyEngine.renderHarmonyLayer(
                    monoVocal = rawSlice,
                    leadSegments = mappedSegs,
                    harmonyTrack = tempTrack,
                    formantPreserve = settings.formantPreserve,
                    smoothing = settings.smoothing,
                    scale = settings.scale
                )
                val soloThis = soloHarmonyId == activeH.id
                ShortArray(leadSlice.size) { i ->
                    val l = if (soloThis) 0.0 else (leadSlice[i] / 32768.0)
                    val hv = if (i < harmSlice.size) (harmSlice[i] / 32768.0) * activeH.volume.coerceIn(0.25f, 1.1f) else 0.0
                    AudioPcmDecoder.softLimit(l + hv)
                }
            } else leadSlice

            // 5 ms cosine edge fade-in/out to prevent clicks/pops on rapid note taps
            val fadeFrames = ((sr * 5) / 1000).coerceAtMost(combinedMono.size / 4)
            val faded = combinedMono.copyOf()
            for (i in 0 until fadeFrames) {
                val g = (0.5 * (1.0 - cos(PI * i / fadeFrames.coerceAtLeast(1)))).toFloat()
                faded[i] = (faded[i] * g).roundToInt().coerceIn(-32767, 32767).toShort()
                val tail = faded.size - 1 - i
                faded[tail] = (faded[tail] * g).roundToInt().coerceIn(-32767, 32767).toShort()
            }
            val k = karaokeStereo
            if (withKaraokeAudition && k != null && k.size >= 4) {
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
            val reAnalyzed = VocalPitchCorrectionEngine.analyzeVocalNotes(
                nudged,
                adaptiveSyllables = settings.adaptiveBlobs
            ).map { s ->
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

    suspend fun buildLeadAndHarmoniesStereo(
        rawMono: ShortArray,
        leadRaw: DoubleArray,
        includeHarmonies: Boolean,
        soloId: String?
    ): Pair<ShortArray, PitchBusTelemetry> {
        val activeHarmonies = if (includeHarmonies) {
            if (soloId != null) harmonyTracks.filter { it.id == soloId }
            else harmonyTracks.filter { !it.isMuted && it.volume > 0.01f }
        } else emptyList()

        val harmPair = if (activeHarmonies.isNotEmpty()) {
            VocalHarmonyEngine.mixHarmonyBusStereoDoubleRaw(
                leadMono = rawMono,
                leadSegments = segments,
                harmonies = harmonyTracks,
                formantPreserve = settings.formantPreserve,
                smoothing = settings.smoothing,
                soloHarmonyId = soloId,
                scale = settings.scale
            )
        } else null

        return VocalPitchCorrectionEngine.finalizeVocalBusStereoDouble(
            leadMonoRaw = leadRaw,
            harmonyLeftRaw = harmPair?.first,
            harmonyRightRaw = harmPair?.second,
            includeLead = soloId == null,
            harmonyDucking = harmonyDuckingEnabled,
            ceilingDbtp = -1.0f
        )
    }

    fun startAudition(corrected: Boolean) {
        val mono = rawMonoVocal ?: return
        isPreviewCorrected = corrected
        isBusy = true
        scope.launch {
            val leadRaw = if (corrected) {
                VocalPitchCorrectionEngine.renderCorrectedVocalRaw(mono, segments, settings)
            } else {
                DoubleArray(mono.size) { mono[it] / 32768.0 }
            }
            val (vocStereo, telemetry) = buildLeadAndHarmoniesStereo(
                rawMono = mono,
                leadRaw = leadRaw,
                includeHarmonies = corrected && harmonyTracks.isNotEmpty(),
                soloId = if (corrected) soloHarmonyId else null
            )
            if (corrected) {
                lastBusTelemetry = telemetry
            }
            val k = karaokeStereo
            val playStereo = if (withKaraokeAudition && k != null && k.size >= 4) {
                val offsetFrames = ((activeOffsetMs.toLong() * STUDIO_SAMPLE_RATE.toLong()) / 1000L).toInt()
                val kTotal = k.size / 2
                val kStart = activeKaraokeStartFrame.coerceIn(0, max(0, kTotal - 1))
                val mVol = musicGuideVolume.coerceIn(0f, 1.2f).toDouble()
                val out = ShortArray(leadRaw.size * 2)
                for (i in leadRaw.indices) {
                    val vIdx = i - offsetFrames
                    val vL = if (vIdx in leadRaw.indices) (vocStereo[vIdx * 2] / 32768.0) * 1.06 else 0.0
                    val vR = if (vIdx in leadRaw.indices) (vocStereo[vIdx * 2 + 1] / 32768.0) * 1.06 else 0.0
                    val kIdx = kStart + i
                    val mL = if (kIdx in 0 until kTotal) (k[kIdx * 2] / 32768.0) * mVol else 0.0
                    val mR = if (kIdx in 0 until kTotal) (k[kIdx * 2 + 1] / 32768.0) * mVol else 0.0
                    out[i * 2] = AudioPcmDecoder.softLimit(vL + mL)
                    out[i * 2 + 1] = AudioPcmDecoder.softLimit(vR + mR)
                }
                out
            } else vocStereo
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
        val sessionJson = StudioSessionCodec.encodePitchSessionWithHarmonies(settings, segments, harmonyTracks)
        scope.launch {
            val leadRaw = VocalPitchCorrectionEngine.renderCorrectedVocalRaw(mono, segments, settings)
            val hasActiveHarmony = harmonyTracks.any { !it.isMuted && it.volume > 0.01f }
            val (finalStereo, telemetry) = buildLeadAndHarmoniesStereo(
                rawMono = mono,
                leadRaw = leadRaw,
                includeHarmonies = hasActiveHarmony,
                soloId = null
            )
            lastBusTelemetry = telemetry
            val saved = if (hasActiveHarmony) {
                val safe = take.vocalFileName.trim()
                    .removeSuffix(".wav").removeSuffix(".WAV")
                    .removeSuffix("_Vokal").removeSuffix("_Pitch")
                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                    .ifBlank { "Vokal" }
                    .take(36)
                AudioPcmDecoder.saveStereoWav(
                    context = context,
                    pcmInterleaved = finalStereo,
                    totalFrames = leadRaw.size,
                    fileName = "${safe}_PitchHarm.wav",
                    subFolder = "LEMBATA_VOCALS",
                    artist = "LEMBATA PRIME Audio Studio",
                    album = "LEMBATA HARMONY"
                )
            } else {
                val cleanMono = ShortArray(leadRaw.size) { i -> finalStereo[i * 2] }
                VocalPitchCorrectionEngine.savePitchCorrectedWav(context, cleanMono, take.vocalFileName)
            }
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
                val msg = if (hasActiveHarmony) "Koreksi nada & harmoni tersimpan: $fileName" else "Koreksi nada & ketukan tersimpan: $fileName"
                onShowMessage(msg)
                onSaved(updated, goToMixing)
            }.onFailure { err ->
                onShowMessage(err.message ?: "Gagal menyimpan hasil koreksi nada.")
            }
        }
    }

    val selectedSeg = segments.getOrNull(selectedSegIndex)
    val accuracyReport = remember(segments, settings.scale) {
        VocalPitchCorrectionEngine.computeAccuracyReport(segments, settings.scale)
    }
    val offKeyCount = accuracyReport.offKeyCount

    fun performUndo() {
        if (undoStack.isNotEmpty()) {
            redoStack.add(PitchEditorSnapshot(segments, harmonyTracks))
            val prev = undoStack.removeAt(undoStack.lastIndex)
            segments = prev.segments
            harmonyTracks = prev.harmonyTracks
            selectedSegIndex = selectedSegIndex.coerceIn(-1, (segments.size - 1).coerceAtLeast(-1))
            if (editingHarmonyId != null && harmonyTracks.none { it.id == editingHarmonyId }) {
                editingHarmonyId = null
            }
            if (soloHarmonyId != null && harmonyTracks.none { it.id == soloHarmonyId }) {
                soloHarmonyId = null
            }
            onShowMessage("Perubahan nada dibatalkan.")
        }
    }

    fun performRedo() {
        if (redoStack.isNotEmpty()) {
            undoStack.add(PitchEditorSnapshot(segments, harmonyTracks))
            val next = redoStack.removeAt(redoStack.lastIndex)
            segments = next.segments
            harmonyTracks = next.harmonyTracks
            selectedSegIndex = selectedSegIndex.coerceIn(-1, (segments.size - 1).coerceAtLeast(-1))
            if (editingHarmonyId != null && harmonyTracks.none { it.id == editingHarmonyId }) {
                editingHarmonyId = null
            }
            if (soloHarmonyId != null && harmonyTracks.none { it.id == soloHarmonyId }) {
                soloHarmonyId = null
            }
            onShowMessage("Perubahan nada diulangi.")
        }
    }

    fun snapSelectedSegmentToBeat() {
        val seg = selectedSeg ?: return
        val nearestDrift = beatDrifts.minByOrNull { abs(it.onsetMs - seg.startMs) }
        val delta = if (nearestDrift != null && abs(nearestDrift.onsetMs - seg.startMs) <= 220L) {
            nearestDrift.shiftMs
        } else {
            val g = beatGrid ?: return
            val targets = if (beatDivision == BeatGridDivision.QUARTER) g.beatTimesMs else g.halfBeatTimesMs
            val songMs = seg.startMs + activeOffsetMs
            val nearestBeat = targets.minByOrNull { abs(it - songMs) } ?: return
            (nearestBeat - songMs).toInt()
        }
        if (abs(delta) < 10) {
            onShowMessage("Frasa ini sudah pas pada ketukan.")
        } else {
            nudgeSelectedRegion(delta)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(PcBg, Color(0xFF091347), PcBg)))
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
                Text("Perbaiki Nada Vokal", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black)
                Text(
                    "${take.vocalFileName} • Atur Nada & Harmoni",
                    color = MelAmberBright,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = {
                    if (undoStack.isNotEmpty()) {
                        redoStack.add(PitchEditorSnapshot(segments, harmonyTracks))
                        val prev = undoStack.removeAt(undoStack.lastIndex)
                        segments = prev.segments
                        harmonyTracks = prev.harmonyTracks
                        selectedSegIndex = selectedSegIndex.coerceIn(-1, (segments.size - 1).coerceAtLeast(-1))
                        if (editingHarmonyId != null && harmonyTracks.none { it.id == editingHarmonyId }) {
                            editingHarmonyId = null
                        }
                        if (soloHarmonyId != null && harmonyTracks.none { it.id == soloHarmonyId }) {
                            soloHarmonyId = null
                        }
                        onShowMessage("Perubahan nada dibatalkan.")
                    }
                },
                enabled = undoStack.isNotEmpty(),
                modifier = Modifier.testTag("pitch_undo_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Urungkan koreksi nada",
                    tint = if (undoStack.isNotEmpty()) PcGold else Color.White.copy(alpha = 0.28f)
                )
            }
            IconButton(
                onClick = {
                    if (redoStack.isNotEmpty()) {
                        undoStack.add(PitchEditorSnapshot(segments, harmonyTracks))
                        val next = redoStack.removeAt(redoStack.lastIndex)
                        segments = next.segments
                        harmonyTracks = next.harmonyTracks
                        selectedSegIndex = selectedSegIndex.coerceIn(-1, (segments.size - 1).coerceAtLeast(-1))
                        if (editingHarmonyId != null && harmonyTracks.none { it.id == editingHarmonyId }) {
                            editingHarmonyId = null
                        }
                        if (soloHarmonyId != null && harmonyTracks.none { it.id == soloHarmonyId }) {
                            soloHarmonyId = null
                        }
                        onShowMessage("Perubahan nada diulangi.")
                    }
                },
                enabled = redoStack.isNotEmpty(),
                modifier = Modifier.testTag("pitch_redo_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Ulangi koreksi nada",
                    tint = if (redoStack.isNotEmpty()) PcAccent else Color.White.copy(alpha = 0.28f)
                )
            }
            Icon(Icons.Default.Tune, contentDescription = null, tint = PcAccent, modifier = Modifier.padding(end = 10.dp))
        }
        VocalPipelineStepper(
            activeStage = 1,
            pitchDone = take.isVocalPitchCorrected,
            mixDone = !take.proMixedUri.isNullOrBlank(),
            masterDone = !take.masteredUri.isNullOrBlank(),
            onSelectStage = onSelectStage?.let { nav -> { stage -> previewPlayer.stop(); nav(stage) } }
        )

        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (analysisProgress > 0f && analysisProgress < 1f) {
                        LinearProgressIndicator(
                            progress = { analysisProgress },
                            color = PcAccent,
                            modifier = Modifier.width(210.dp)
                        )
                        Text(
                            "Menganalisis nada vokal ${(analysisProgress * 100).toInt()}% • ${deviceReport.tier.shortLabel}",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp
                        )
                    } else {
                        LinearProgressIndicator(color = PcAccent, modifier = Modifier.width(210.dp))
                        Text(
                            "Menganalisis nada vokal • ${deviceReport.tier.shortLabel}...",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    }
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
            // Interactive Melodyne Studio Piano-Roll Pitch Editor
            Surface(
                color = MelPanelBg,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, (if (editingHarmony != null) activeAccent else MelAmber).copy(alpha = 0.42f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val titleTxt = if (editingHarmony != null) {
                                    "UBAH ${editingHarmony.name.uppercase()} • HARMONI"
                                } else {
                                    "PIANO ROLL VOKAL (Geser Naik/Turun)"
                                }
                                Text(titleTxt, color = if (editingHarmony != null) activeAccent else MelAmberBright, fontSize = 10.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val subTxt = if (editingHarmony != null) {
                                    "Kunci ${editingHarmony.detectedKeyName} • Bayangan cyan = Vokal Utama"
                                } else {
                                    "${accuracyReport.voicedCount} nada • ±${accuracyReport.avgErrorCents}ct • $offKeyCount meleset"
                                }
                                Text(
                                    subTxt,
                                    color = if (editingHarmony == null && offKeyCount > 0) MelTraceRed else MelMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val fsInt = remember { MutableInteractionSource() }
                            Surface(
                                onClick = { isPianoRollFullScreen = true },
                                interactionSource = fsInt,
                                color = MelTeal.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .premiumPressFx(fsInt, RoundedCornerShape(10.dp), accentGlow = MelTeal, isDark = true)
                                    .border(1.dp, MelTeal.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
                                    .testTag("melodyne_fullscreen_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Fullscreen,
                                        contentDescription = "Buka piano roll layar penuh",
                                        tint = MelTeal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        "Layar Penuh",
                                        color = MelTeal,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Perbesar:",
                                color = MelMuted,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            listOf(1f to "1×", 1.5f to "1.5×", 2f to "2×", 3f to "3×").forEach { (z, lbl) ->
                                val zSelected = kotlin.math.abs(zoomLevel - z) < 0.08f
                                val zInt = remember(lbl) { MutableInteractionSource() }
                                Surface(
                                    onClick = { zoomLevel = z },
                                    interactionSource = zInt,
                                    color = if (zSelected) MelAmber else MelCardBg,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .premiumPressFx(zInt, RoundedCornerShape(6.dp), accentGlow = if (zSelected) MelAmber else null, isDark = true)
                                        .border(0.75.dp, if (zSelected) Color.White.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                                        .testTag("melodyne_zoom_${lbl.replace("×", "x").replace(".", "_")}")
                                ) {
                                    Text(
                                        lbl,
                                        color = if (zSelected) Color(0xFF140D02) else Color.White.copy(alpha = 0.85f),
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Melodyne 6-Tool Selector Strip (Pitch / Mod-Drift / Formant / Amp / Timing / Split-Join)
                    MelodyneToolStrip(
                        activeTool = activeTool,
                        onSelectTool = { activeTool = it }
                    )

                    // Live Note Readout HUD (Note, Hz, Formant, dB, Grid Snap toggle, Macro button)
                    val selHudMidi = selectedSeg?.let { s ->
                        if (editingHarmony != null) s.detectedMidi + getHarmonyShiftFor(editingHarmony, s)
                        else s.targetMidi
                    }
                    val activeHudChordLabel = remember(detectedMusicChords, selectedSeg?.startMs, selectedSeg?.endMs, playheadMs) {
                        val tMs = selectedSeg?.let { (it.startMs + it.endMs) / 2L } ?: playheadMs
                        detectedMusicChords.firstOrNull { tMs in it.startMs..it.endMs }?.label
                    }
                    MelodyneNoteReadoutBar(
                        seg = selectedSeg,
                        editingHarmony = editingHarmony,
                        activeMidi = selHudMidi,
                        settings = settings,
                        onToggleSnapGrid = {
                            val next = !settings.snapToScaleGrid
                            settings = settings.copy(snapToScaleGrid = next)
                            onShowMessage(if (next) "Grid Snap ke ${settings.scale.label} aktif." else "Mode bebas (microtonal) aktif.")
                        },
                        onOpenMacro = { showMacroDialog = true },
                        activeChordLabel = activeHudChordLabel
                    )

                    // 1-Tap Vocal Tuning Style Presets + Adaptive Syllable Blob + Auto-Audition toggles
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PitchStylePreset.entries.forEach { sp ->
                            val isActive = abs(settings.strength - sp.strength) < 0.05f &&
                                abs(settings.smoothing - sp.smoothing) < 0.06f
                            val styleInt = remember(sp) { MutableInteractionSource() }
                            Surface(
                                onClick = {
                                    settings = settings.copy(
                                        strength = sp.strength,
                                        smoothing = sp.smoothing,
                                        pitchDriftSmooth = sp.driftSmooth,
                                        vibratoScale = sp.vibratoScale,
                                        formantPreserve = sp.formantPreserve
                                    )
                                    onShowMessage("Gaya koreksi: ${sp.label}")
                                },
                                interactionSource = styleInt,
                                color = if (isActive) MelGold else MelCardBg,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .premiumPressFx(styleInt, RoundedCornerShape(8.dp), accentGlow = if (isActive) MelGold else null, isDark = true)
                                    .border(
                                        width = if (isActive) 1.dp else 0.75.dp,
                                        color = if (isActive) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                            ) {
                                Text(
                                    sp.label,
                                    color = if (isActive) Color.Black else Color.White.copy(alpha = 0.88f),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                        }
                        val adaptInt = remember { MutableInteractionSource() }
                        Surface(
                            onClick = { switchBlobSegmentationMode(!settings.adaptiveBlobs) },
                            interactionSource = adaptInt,
                            enabled = !isBusy,
                            color = if (settings.adaptiveBlobs) MelTeal else MelCardBg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .premiumPressFx(adaptInt, RoundedCornerShape(8.dp), accentGlow = if (settings.adaptiveBlobs) MelTeal else null, isDark = true)
                                .border(
                                    width = if (settings.adaptiveBlobs) 1.dp else 0.75.dp,
                                    color = if (settings.adaptiveBlobs) Color.White.copy(alpha = 0.55f) else MelTeal.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .testTag("pitch_adaptive_blobs_chip")
                        ) {
                            Text(
                                if (settings.adaptiveBlobs) "Potong Alami" else "Potong Rata",
                                color = if (settings.adaptiveBlobs) Color.Black else Color.White.copy(alpha = 0.88f),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                        val audInt = remember { MutableInteractionSource() }
                        Surface(
                            onClick = { autoAuditionOnTap = !autoAuditionOnTap },
                            interactionSource = audInt,
                            color = if (autoAuditionOnTap) MelAmber else MelCardBg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .premiumPressFx(audInt, RoundedCornerShape(8.dp), accentGlow = if (autoAuditionOnTap) MelAmber else null, isDark = true)
                                .border(
                                    width = if (autoAuditionOnTap) 1.dp else 0.75.dp,
                                    color = if (autoAuditionOnTap) Color.White.copy(alpha = 0.55f) else MelAmber.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .testTag("pitch_auto_audition_chip")
                        ) {
                            Text(
                                "Dengar Otomatis",
                                color = if (autoAuditionOnTap) Color.Black else Color.White.copy(alpha = 0.88f),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Live macro control for the selected Melodyne tool (per-note DSP!)
                    MelodyneMacroControls(
                        activeTool = activeTool,
                        settings = settings,
                        selectedSeg = selectedSeg,
                        editingHarmony = editingHarmony,
                        canMergeNext = selectedSegIndex in 0 until segments.lastIndex,
                        onSettingsChange = { settings = it },
                        onUpdateSelectedNote = ::updateSelectedNote,
                        onSplitSelected = ::splitSelectedBlob,
                        onMergeSelected = ::mergeSelectedBlob,
                        onToggleHarmonyNoteMuted = ::toggleHarmonyNoteMuted,
                        onRestoreAllHarmonyNotes = ::restoreAllHarmonyNotes,
                        onNudgeTiming = { deltaMs -> nudgeSelectedRegion(deltaMs) },
                        onSnapToBeat = {
                            val seg = selectedSeg ?: return@MelodyneMacroControls
                            val nearestDrift = beatDrifts.minByOrNull { abs(it.onsetMs - seg.startMs) }
                            val delta = if (nearestDrift != null && abs(nearestDrift.onsetMs - seg.startMs) <= 220L) {
                                nearestDrift.shiftMs
                            } else {
                                val g = beatGrid ?: return@MelodyneMacroControls
                                val targets = if (beatDivision == BeatGridDivision.QUARTER) g.beatTimesMs else g.halfBeatTimesMs
                                val songMs = seg.startMs + activeOffsetMs
                                val nearestBeat = targets.minByOrNull { abs(it - songMs) } ?: return@MelodyneMacroControls
                                (nearestBeat - songMs).toInt()
                            }
                            if (abs(delta) < 10) {
                                onShowMessage("Frasa ini sudah pas pada ketukan.")
                            } else {
                                nudgeSelectedRegion(delta)
                            }
                        },
                        canSnapToBeat = beatGrid != null
                    )

                    // Vocal track toolbar split cleanly into 2 scannable rows
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Row 1: Primary Creative Actions (Auto-Tune, Pas Skala, Harmoni Otomatis, Gandakan, Pisah Not)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val autoTuneInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = {
                                    if (segments.isEmpty()) return@Surface
                                    val activeStyle = PitchStylePreset.entries.minByOrNull {
                                        abs(settings.strength - it.strength) + abs(settings.smoothing - it.smoothing)
                                    } ?: PitchStylePreset.POP_MODERN
                                    val autoRes = VocalPitchCorrectionEngine.quickAutoTuneSegments(
                                        segments = segments,
                                        scale = settings.scale,
                                        style = activeStyle
                                    )
                                    if (autoRes.notesTuned > 0) {
                                        pushUndo()
                                        segments = autoRes.segments
                                        onShowMessage(
                                            "Auto-Tune ${activeStyle.label}: ${autoRes.notesTuned} not dikunci (${autoRes.beforeAccuracyPercent}% → ${autoRes.afterAccuracyPercent}%)."
                                        )
                                    } else {
                                        onShowMessage("Semua not sudah presisi (${autoRes.afterAccuracyPercent}%) di ${settings.scale.label}.")
                                    }
                                },
                                interactionSource = autoTuneInteraction,
                                color = MelGold.copy(alpha = 0.20f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .premiumPressFx(autoTuneInteraction, RoundedCornerShape(8.dp), accentGlow = MelGold, isDark = true)
                                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), MelGold.copy(alpha = 0.72f))), RoundedCornerShape(8.dp))
                                    .minimumInteractiveComponentSize()
                                    .testTag("pitch_quick_autotune_btn")
                            ) {
                                Text(
                                    "Auto-Tune",
                                    color = MelGold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                            val snapScaleInt = remember { MutableInteractionSource() }
                            Surface(
                                onClick = {
                                    if (segments.isEmpty()) return@Surface
                                    val (snapped, count) = VocalPitchCorrectionEngine.autoSnapSegmentsExpressive(
                                        segments = segments,
                                        scale = settings.scale,
                                        preserveShortPassingNotes = true
                                    )
                                    if (count > 0) {
                                        pushUndo()
                                        segments = snapped
                                        onShowMessage("$count not diselaraskan ke ${settings.scale.label} (bend alami dipertahankan).")
                                    } else {
                                        onShowMessage("Semua not sudah selaras dengan ${settings.scale.label}.")
                                    }
                                },
                                interactionSource = snapScaleInt,
                                color = MelTeal.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .premiumPressFx(snapScaleInt, RoundedCornerShape(8.dp), accentGlow = MelTeal, isDark = true)
                                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), MelTeal.copy(alpha = 0.65f))), RoundedCornerShape(8.dp))
                                    .minimumInteractiveComponentSize()
                                    .testTag("pitch_expressive_snap_btn")
                            ) {
                                Text(
                                    "Pas Skala",
                                    color = MelTeal,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                            val autoHarmInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = {
                                    if (isBusy || segments.isEmpty()) return@Surface
                                    isBusy = true
                                    scope.launch {
                                        pushUndo()
                                        val voc = rawMonoVocal
                                        val mKey = if (voc != null) {
                                            VocalHarmonyEngine.detectKeyFromMusic(
                                                karaokeStereo = karaokeStereo,
                                                karaokeStartFrame = activeKaraokeStartFrame,
                                                vocalLengthFrames = voc.size,
                                                fallbackSegments = segments
                                            )
                                        } else {
                                            MusicKeyDetectionResult(settings.scale, 0.7f, "Analisis Vokal")
                                        }
                                        detectedMusicKey = mKey
                                        detectedKeyHint = mKey.scale
                                        val useScale = mKey.scale
                                        settings = settings.copy(scale = useScale)
                                        val (tunedLead, tunedCount) = VocalPitchCorrectionEngine.autoSnapSegmentsExpressive(
                                            segments = segments,
                                            scale = useScale,
                                            preserveShortPassingNotes = true
                                        )
                                        if (tunedCount > 0) {
                                            segments = tunedLead
                                        }
                                        val useChord = karaokeStereo != null
                                        val pairVoices = listOf(HarmonyVoiceType.HIGH_THIRD, HarmonyVoiceType.LOW_THIRD)
                                        val solvedPair = VocalHarmonyEngine.generateMultiVoiceHarmonyStacks(
                                            leadSegments = tunedLead,
                                            scale = useScale,
                                            voiceTypes = pairVoices,
                                            karaokeStereo = karaokeStereo,
                                            karaokeStartFrame = activeKaraokeStartFrame,
                                            offsetMs = activeOffsetMs,
                                            useChordSmart = useChord
                                        )
                                        val high3 = buildHarmonyTrackSmart(HarmonyVoiceType.HIGH_THIRD, useScale, 0, useChord, solvedPair.getOrNull(0))
                                            .copy(volume = 0.52f, pan = -0.52f, reverbSend = 0.24f, humanize = 0.48f)
                                        val low3 = buildHarmonyTrackSmart(HarmonyVoiceType.LOW_THIRD, useScale, 1, useChord, solvedPair.getOrNull(1))
                                            .copy(volume = 0.48f, pan = 0.52f, reverbSend = 0.26f, humanize = 0.52f)
                                        harmonyTracks = listOf(high3, low3)
                                        editingHarmonyId = null
                                        soloHarmonyId = null
                                        harmonyDuckingEnabled = true
                                        isBusy = false
                                        val modeLbl = if (useChord) "Akor Pintar Bebas Benturan" else "Diatonis Bebas Benturan"
                                        val tuneNote = if (tunedCount > 0) " • $tunedCount not dikoreksi dulu" else ""
                                        onShowMessage("Harmoni Otomatis Pro siap: Duet +3/-3 Stereo ($modeLbl • ${useScale.label}$tuneNote)!")
                                    }
                                },
                                interactionSource = autoHarmInteraction,
                                color = PcPurple.copy(alpha = 0.20f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .premiumPressFx(autoHarmInteraction, RoundedCornerShape(8.dp), accentGlow = PcPurple, isDark = true)
                                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), PcPurple.copy(alpha = 0.72f))), RoundedCornerShape(8.dp))
                                    .minimumInteractiveComponentSize()
                                    .testTag("pitch_auto_harmony_pro_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = "Harmoni otomatis 1-ketuk", tint = PcPurple, modifier = Modifier.size(14.dp))
                                    Text("Harmoni Otomatis", color = PcPurple, fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                                }
                            }
                            val dupInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = {
                                    scope.launch {
                                        if (detectedMusicKey == null) {
                                            val voc = rawMonoVocal
                                            if (voc != null) {
                                                val mKey = VocalHarmonyEngine.detectKeyFromMusic(
                                                    karaokeStereo = karaokeStereo,
                                                    karaokeStartFrame = activeKaraokeStartFrame,
                                                    vocalLengthFrames = voc.size,
                                                    fallbackSegments = segments
                                                )
                                                detectedMusicKey = mKey
                                                detectedKeyHint = mKey.scale
                                            }
                                        }
                                        showHarmonyDialog = true
                                    }
                                },
                                interactionSource = dupInteraction,
                                color = MelGold.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .premiumPressFx(dupInteraction, RoundedCornerShape(8.dp), accentGlow = MelGold, isDark = true)
                                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), MelGold.copy(alpha = 0.65f))), RoundedCornerShape(8.dp))
                                    .minimumInteractiveComponentSize()
                                    .testTag("pitch_duplicate_harmony_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Gandakan vocal harmony", tint = MelGold, modifier = Modifier.size(14.dp))
                                    Text("Gandakan", color = MelGold, fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                                }
                            }
                            val separateInt = remember { MutableInteractionSource() }
                            Surface(
                                onClick = {
                                    if (segments.isEmpty()) return@Surface
                                    val (separated, splitCount) = VocalPitchCorrectionEngine.applyAutoNoteSeparation(segments)
                                    if (splitCount > 0) {
                                        pushUndo()
                                        segments = separated
                                        onShowMessage("$splitCount not legato dipisah otomatis.")
                                    } else {
                                        onShowMessage("Semua not sudah terpisah dengan baik.")
                                    }
                                },
                                interactionSource = separateInt,
                                color = PcAccent.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .premiumPressFx(separateInt, RoundedCornerShape(8.dp), accentGlow = PcAccent, isDark = true)
                                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.4f), PcAccent.copy(alpha = 0.62f))), RoundedCornerShape(8.dp))
                                    .minimumInteractiveComponentSize()
                                    .testTag("pitch_auto_separate_btn")
                            ) {
                                Text(
                                    "Pisah Not",
                                    color = PcAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Row 2: Pitch Check, Reset & Status Pills (Akurasi, Loncat Fals, Ulang Nada, Kunci, Tier)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val intonationReport = remember(segments, settings.scale) {
                                VocalPitchCorrectionEngine.analyzeIntonationReport(segments, settings.scale)
                            }
                            if (intonationReport.voicedCount > 0) {
                                val accColor = when {
                                    intonationReport.accuracyPercent >= 80 -> Color(0xFF00F5D4)
                                    intonationReport.accuracyPercent >= 55 -> Color(0xFFFFC857)
                                    else -> Color(0xFFFF6B6B)
                                }
                                val auditInt = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = { showIntonationAuditDialog = true },
                                    interactionSource = auditInt,
                                    color = accColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .premiumPressFx(auditInt, RoundedCornerShape(8.dp), accentGlow = accColor, isDark = true)
                                        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.4f), accColor.copy(alpha = 0.65f))), RoundedCornerShape(8.dp))
                                        .minimumInteractiveComponentSize()
                                        .testTag("pitch_intonation_audit_btn")
                                ) {
                                    Text(
                                        "Akurasi ${intonationReport.accuracyPercent}%",
                                        color = accColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                    )
                                }
                                if (intonationReport.offKeyCount > 0) {
                                    val jumpWorstInteraction = remember { MutableInteractionSource() }
                                    Surface(
                                        onClick = {
                                            val worstIdx = segments.indices
                                                .filter { segments[it].isVoiced && !segments[it].isMuted }
                                                .maxByOrNull { idx ->
                                                    val m = segments[idx].targetMidi
                                                    abs(m - settings.scale.nearestMidiNote(m))
                                                }
                                            if (worstIdx != null) {
                                                selectedSegIndex = worstIdx
                                                val targetSeg = segments[worstIdx]
                                                playheadMs = targetSeg.startMs
                                                scrollTimelineToMs(targetSeg.startMs)
                                                if (autoAuditionOnTap && !isPlaying) auditionSelectedNote(true)
                                                val dev = ((targetSeg.targetMidi - settings.scale.nearestMidiNote(targetSeg.targetMidi)) * 100f).roundToInt()
                                                onShowMessage("Loncat ke nada #${worstIdx + 1} (${if (dev > 0) "+" else ""}${dev} ct dari skala).")
                                            }
                                        },
                                        interactionSource = jumpWorstInteraction,
                                        color = Color(0xFFFF6B6B).copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .premiumPressFx(jumpWorstInteraction, RoundedCornerShape(8.dp), accentGlow = Color(0xFFFF6B6B), isDark = true)
                                            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.4f), Color(0xFFFF6B6B).copy(alpha = 0.72f))), RoundedCornerShape(8.dp))
                                            .minimumInteractiveComponentSize()
                                            .testTag("pitch_jump_worst_btn")
                                    ) {
                                        Text(
                                            "Loncat Fals (${intonationReport.offKeyCount})",
                                            color = Color(0xFFFF6B6B),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            val resetAllInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = {
                                    if (segments.isEmpty()) return@Surface
                                    val hasEdits = segments.any { abs(it.shiftSemitones) > 0.01f || it.isMuted || abs(it.driftAmount) > 0.01f || abs(it.formantShift) > 0.01f }
                                    if (hasEdits) {
                                        pushUndo()
                                        segments = segments.map {
                                            it.copy(
                                                shiftSemitones = 0f,
                                                driftAmount = 0f,
                                                vibratoScale = 1f,
                                                formantShift = 0f,
                                                amplitudeGain = 1f,
                                                isMuted = false
                                            )
                                        }
                                        onShowMessage("Semua koreksi nada direset ke rekaman asli.")
                                    } else {
                                        onShowMessage("Semua nada sudah berada pada posisi asli.")
                                    }
                                },
                                interactionSource = resetAllInteraction,
                                color = Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .premiumPressFx(resetAllInteraction, RoundedCornerShape(8.dp), accentGlow = null, isDark = true)
                                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(8.dp))
                                    .minimumInteractiveComponentSize()
                                    .testTag("pitch_reset_all_btn")
                            ) {
                                Text(
                                    "Ulang Nada",
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                            detectedMusicKey?.let { mk ->
                                DawStatusPill(
                                    text = "Kunci: ${mk.scale.label}",
                                    color = MelTeal
                                )
                            }
                            DawStatusPill(
                                text = "${deviceReport.tier.shortLabel} • ${deviceReport.pitchAnalysisChunkSeconds}d",
                                color = Color(deviceReport.tier.badgeColorHex)
                            )
                        }
                    }

                    if (harmonyTracks.isNotEmpty()) {
                        HarmonyTrackSwitcherBar(
                            harmonyTracks = harmonyTracks,
                            editingHarmonyId = editingHarmonyId,
                            onSelectLead = { editingHarmonyId = null },
                            onSelectHarmony = { editingHarmonyId = it }
                        )
                    }

                    val totalMs = segments.lastOrNull()?.endMs?.coerceAtLeast(1L) ?: 1L
                    LaunchedEffect(playheadMs, isPlaying, zoomLevel) {
                        if (isPlaying && sharedScroll.maxValue > 0 && totalMs > 1L) {
                            val frac = (playheadMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                            val targetPx = (frac * sharedScroll.maxValue).toInt()
                            if (abs(targetPx - sharedScroll.value) > 28) {
                                sharedScroll.scrollTo(targetPx)
                            }
                        }
                    }

                    MelodyneEditorView(
                        segments = segments,
                        selectedSegIndex = selectedSegIndex,
                        settings = settings,
                        editingHarmony = editingHarmony,
                        beatGrid = beatGrid,
                        beatDrifts = beatDrifts,
                        beatDivision = beatDivision,
                        activeOffsetMs = activeOffsetMs,
                        zoomLevel = zoomLevel,
                        playheadMs = playheadMs,
                        isPlaying = isPlaying,
                        activeTool = activeTool,
                        sharedScroll = sharedScroll,
                        minMidi = minMidi,
                        maxMidi = maxMidi,
                        getHarmonyShiftFor = ::getHarmonyShiftFor,
                        onSelectSegment = { idx ->
                            selectedSegIndex = idx
                            if (autoAuditionOnTap && !isPlaying) auditionSelectedNote(true)
                        },
                        onPushUndo = { pushUndo() },
                        onShiftSelected = { newShift ->
                            updateSelectedShift(newShift, recordUndo = false)
                        },
                        onDoubleTapSnap = ::doubleTapSnapAt,
                        onDragModVibrato = { idx, vib -> updateNoteAt(idx) { it.copy(vibratoScale = vib) } },
                        onDragFormant = { idx, fmt -> updateNoteAt(idx) { it.copy(formantShift = fmt) } },
                        onDragAmp = { idx, amp -> updateNoteAt(idx) { it.copy(amplitudeGain = amp, isMuted = false) } },
                        onNudgeTiming = { deltaMs -> nudgeSelectedRegion(deltaMs) },
                        onSeekMs = { ms -> playheadMs = ms },
                        onToggleHarmonyNoteMuted = ::toggleHarmonyNoteMuted,
                        previewHarmonies = harmonyTracks,
                        detectedChords = detectedMusicChords
                    )

                    // Color legend + quick rewind to 00:00
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LegendDot(MelAmber, "Blok Nada")
                            LegendDot(MelTraceRed, "Garis Nada")
                            LegendDot(MelTeal, "Tangga Nada")
                            LegendDot(MelAmberBright, "Terpilih")
                        }
                        Surface(
                            onClick = { playheadMs = 0L; scrollTimelineToMs(0L) },
                            color = MelCardBg,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                "⏮ ${formatKaraokeTime(playheadMs)}",
                                color = MelAmberBright,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Duplicated Harmony Vocal Tracks Panel (shows right beneath the main vocal track!)
            if (harmonyTracks.isNotEmpty()) {
                HarmonyTracksPanel(
                    leadSegments = segments,
                    harmonyTracks = harmonyTracks,
                    editingHarmonyId = editingHarmonyId,
                    soloHarmonyId = soloHarmonyId,
                    onEditTrack = { id ->
                        editingHarmonyId = id
                    },
                    onToggleMute = { id ->
                        harmonyTracks = harmonyTracks.map { if (it.id == id) it.copy(isMuted = !it.isMuted) else it }
                    },
                    onToggleSolo = { id ->
                        soloHarmonyId = if (soloHarmonyId == id) null else id
                    },
                    onVolumeChange = { id, vol ->
                        harmonyTracks = harmonyTracks.map { if (it.id == id) it.copy(volume = vol) else it }
                    },
                    onPanChange = { id, pan ->
                        harmonyTracks = harmonyTracks.map { if (it.id == id) it.copy(pan = pan) else it }
                    },
                    onRegenerate = { id -> regenerateHarmonyTrack(id) },
                    onDelete = { id ->
                        pushUndo()
                        harmonyTracks = harmonyTracks.filterNot { it.id == id }
                        if (editingHarmonyId == id) editingHarmonyId = null
                        if (soloHarmonyId == id) soloHarmonyId = null
                        onShowMessage("Jalur harmoni dihapus.")
                    },
                    onOpenAddDialog = { showHarmonyDialog = true },
                    onSyncAllKeys = { syncAllHarmonyTracksToScale(settings.scale) },
                    onRedetectKey = { redetectKeyFromMusicAndNotify() },
                    onToggleMuteAll = {
                        val allMuted = harmonyTracks.all { it.isMuted }
                        harmonyTracks = harmonyTracks.map { it.copy(isMuted = !allMuted) }
                        if (!allMuted) soloHarmonyId = null
                        onShowMessage(
                            if (allMuted) "Semua jalur harmoni diaktifkan kembali."
                            else "Semua jalur harmoni dibisukan (A/B Vokal Utama)."
                        )
                    },
                    onUpdateTrack = { id, transform ->
                        harmonyTracks = harmonyTracks.map { if (it.id == id) transform(it) else it }
                    },
                    onTransposeTrack = { id, delta -> transposeHarmonyTrack(id, delta) },
                    onChangeVoiceType = { id, newVoice ->
                        val target = harmonyTracks.firstOrNull { it.id == id } ?: return@HarmonyTracksPanel
                        isBusy = true
                        scope.launch {
                            pushUndo()
                            val shifts = if (target.isChordAware && karaokeStereo != null) {
                                VocalHarmonyEngine.generateChordAwareHarmonyShifts(
                                    leadSegments = segments,
                                    scale = settings.scale,
                                    voiceType = newVoice,
                                    karaokeStereo = karaokeStereo,
                                    karaokeStartFrame = activeKaraokeStartFrame,
                                    offsetMs = activeOffsetMs
                                )
                            } else {
                                VocalHarmonyEngine.generateDiatonicNoteShifts(segments, settings.scale, newVoice)
                            }
                            harmonyTracks = harmonyTracks.map { t ->
                                if (t.id == id) {
                                    t.copy(
                                        voiceType = newVoice,
                                        name = newVoice.shortLabel,
                                        noteShifts = shifts,
                                        detectedKeyName = settings.scale.label,
                                        isManuallyEdited = false
                                    )
                                } else t
                            }
                            isBusy = false
                            onShowMessage("Interval suara diubah ke ${newVoice.shortLabel}.")
                        }
                    },
                    onReharmonizeChord = { id -> reharmonizeTrackChordAware(id) },
                    onApplyCharacterPreset = { presetId ->
                        pushUndo()
                        val spreads = when (harmonyTracks.size) {
                            1 -> listOf(-0.42f)
                            2 -> listOf(-0.55f, 0.55f)
                            3 -> listOf(-0.68f, 0.68f, 0.28f)
                            else -> listOf(-0.78f, 0.78f, -0.36f, 0.36f)
                        }
                        harmonyTracks = harmonyTracks.mapIndexed { idx, t ->
                            val basePan = spreads.getOrElse(idx) { 0f }
                            when (presetId) {
                                "HALUS" -> t.copy(volume = 0.34f, pan = basePan * 0.7f, reverbSend = 0.20f, humanize = 0.38f)
                                "POP_STEREO" -> t.copy(volume = 0.50f, pan = basePan, reverbSend = 0.26f, humanize = 0.48f)
                                "PADUAN" -> t.copy(volume = 0.56f, pan = basePan * 1.05f, reverbSend = 0.48f, humanize = 0.68f)
                                else -> t.copy(volume = 0.68f, pan = basePan * 1.1f, reverbSend = 0.32f, humanize = 0.55f)
                            }
                        }
                        harmonyDuckingEnabled = presetId != "REFF_TEBAL"
                        val label = when (presetId) {
                            "HALUS" -> "Halus"
                            "POP_STEREO" -> "Pop Stereo"
                            "PADUAN" -> "Paduan Suara"
                            else -> "Reff Tebal"
                        }
                        onShowMessage("Karakter harmoni diubah ke $label.")
                    },
                    onAutoSpreadPan = {
                        pushUndo()
                        val spreads = when (harmonyTracks.size) {
                            1 -> listOf(0.45f)
                            2 -> listOf(-0.58f, 0.58f)
                            3 -> listOf(-0.72f, 0.72f, 0.26f)
                            else -> listOf(-0.82f, 0.82f, -0.38f, 0.38f)
                        }
                        harmonyTracks = harmonyTracks.mapIndexed { idx, t ->
                            t.copy(pan = spreads.getOrElse(idx) { 0f })
                        }
                        onShowMessage("Posisi kiri/kanan ${harmonyTracks.size} jalur harmoni disebar seimbang.")
                    },
                    onSelectLead = { editingHarmonyId = null },
                    hasKaraoke = karaokeStereo != null,
                    detectedChords = detectedMusicChords,
                    playheadMs = playheadMs,
                    onSeekChord = { ms ->
                        playheadMs = ms
                        scrollTimelineToMs(ms)
                        val matchIdx = segments.indexOfFirst { it.isVoiced && it.endMs >= ms }
                        if (matchIdx >= 0) selectedSegIndex = matchIdx
                    }
                )
            }

            // Selected note manual editor card (DAW Inspector — supports Lead OR active Harmony track!)
            if (selectedSeg != null) {
                Surface(
                    color = PcPanel,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, activeAccent.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val activeH = editingHarmony
                        val activeShift = if (activeH != null) getHarmonyShiftFor(activeH, selectedSeg) else selectedSeg.shiftSemitones
                        val activeMidi = selectedSeg.detectedMidi + activeShift
                        val cents = (activeShift * 100f).roundToInt()
                        val nearestTarget = settings.scale.nearestMidiNote(activeMidi)
                        val devCents = ((activeMidi - nearestTarget) * 100f).roundToInt()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                val headerTitle = if (activeH != null) {
                                    "${activeH.name} • Nada #${selectedSeg.id + 1} (${formatKaraokeTime(selectedSeg.startMs)})"
                                } else {
                                    "Nada #${selectedSeg.id + 1} • ${formatKaraokeTime(selectedSeg.startMs)}"
                                }
                                Text(
                                    headerTitle,
                                    color = if (activeH != null) activeAccent else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val activeChordLabel = remember(detectedMusicChords, selectedSeg.startMs, selectedSeg.endMs) {
                                    val midMs = (selectedSeg.startMs + selectedSeg.endMs) / 2L
                                    detectedMusicChords.firstOrNull { midMs in it.startMs..it.endMs }?.label
                                }
                                val chordTag = if (activeChordLabel != null) " • Kord $activeChordLabel" else ""
                                val detailText = if (activeH != null) {
                                    "Utama ${midiToNoteName(selectedSeg.targetMidi)} → Harmony ${midiToNoteName(activeMidi)} (M${activeMidi.roundToInt()}$chordTag)"
                                } else {
                                    "${midiToNoteName(selectedSeg.detectedMidi)} → ${midiToNoteName(activeMidi)} (M${activeMidi.roundToInt()}, ${if (cents >= 0) "+" else ""}$cents ct$chordTag)"
                                }
                                Text(
                                    detailText,
                                    color = PcGold,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (activeH == null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(onClick = { jumpOffKey(false) }, modifier = Modifier.testTag("pitch_prev_offkey_btn")) {
                                        Icon(Icons.Default.ChevronLeft, contentDescription = "Nada meleset sebelumnya", tint = PcCoral)
                                    }
                                    IconButton(onClick = { jumpOffKey(true) }, modifier = Modifier.testTag("pitch_next_offkey_btn")) {
                                        Icon(Icons.Default.ChevronRight, contentDescription = "Nada meleset berikutnya", tint = PcCoral)
                                    }
                                }
                            }
                        }

                        // Real-time visual tuning needle (-50 .. 0 .. +50 ct)
                        PitchCentsGauge(centsDeviation = devCents)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PremiumButton(
                                text = "-1 st",
                                onClick = { updateSelectedShift(activeShift - 1f, true) },
                                tier = PremiumButtonTier.SECONDARY,
                                contentColor = Color.White,
                                fontSize = 11.sp,
                                cornerRadius = 10.dp,
                                modifier = Modifier.weight(1f)
                            )
                            PremiumButton(
                                text = "-10ct",
                                onClick = { updateSelectedShift(activeShift - 0.1f, true) },
                                tier = PremiumButtonTier.SECONDARY,
                                accentColor = activeAccent,
                                contentColor = activeAccent,
                                fontSize = 11.sp,
                                cornerRadius = 10.dp,
                                modifier = Modifier.weight(1f)
                            )
                            PremiumButton(
                                text = "+10ct",
                                onClick = { updateSelectedShift(activeShift + 0.1f, true) },
                                tier = PremiumButtonTier.SECONDARY,
                                accentColor = activeAccent,
                                contentColor = activeAccent,
                                fontSize = 11.sp,
                                cornerRadius = 10.dp,
                                modifier = Modifier.weight(1f)
                            )
                            PremiumButton(
                                text = "+1 st",
                                onClick = { updateSelectedShift(activeShift + 1f, true) },
                                tier = PremiumButtonTier.SECONDARY,
                                contentColor = Color.White,
                                fontSize = 11.sp,
                                cornerRadius = 10.dp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PremiumButton(
                                text = "Asli",
                                onClick = { auditionSelectedNote(false) },
                                tier = PremiumButtonTier.SECONDARY,
                                contentColor = Color.White,
                                fontSize = 10.5.sp,
                                cornerRadius = 10.dp,
                                modifier = Modifier.weight(0.85f)
                            )
                            PremiumButton(
                                text = if (activeH != null) "Dengar" else "Koreksi",
                                onClick = { auditionSelectedNote(true) },
                                tier = PremiumButtonTier.SECONDARY,
                                leadingIcon = Icons.Default.GraphicEq,
                                accentColor = activeAccent,
                                contentColor = activeAccent,
                                fontSize = 10.5.sp,
                                cornerRadius = 10.dp,
                                modifier = Modifier.weight(1.1f)
                            )
                            PremiumButton(
                                text = if (activeH != null) "Otomatis" else "Ulang",
                                onClick = {
                                    if (activeH != null) {
                                        val autoVal = when {
                                            activeH.name == "Double L" -> selectedSeg.shiftSemitones + 0.08f
                                            activeH.name == "Double R" -> selectedSeg.shiftSemitones - 0.08f
                                            else -> {
                                                val autoMap = VocalHarmonyEngine.generateDiatonicNoteShifts(listOf(selectedSeg), settings.scale, activeH.voiceType)
                                                autoMap[selectedSeg.id] ?: activeH.voiceType.chromaticFallback
                                            }
                                        }
                                        updateSelectedShift(autoVal, true)
                                    } else {
                                        pushUndo()
                                        updateSelectedNote {
                                            it.copy(
                                                shiftSemitones = 0f,
                                                driftAmount = 0f,
                                                vibratoScale = 1f,
                                                formantShift = 0f,
                                                amplitudeGain = 1f,
                                                isMuted = false
                                            )
                                        }
                                        onShowMessage("Blob #${selectedSeg.id + 1} direset ke asli.")
                                    }
                                },
                                tier = PremiumButtonTier.SECONDARY,
                                contentColor = PcMuted,
                                fontSize = 10.5.sp,
                                cornerRadius = 10.dp,
                                modifier = Modifier.weight(0.85f),
                                testTag = "pitch_reset_blob_btn"
                            )
                            PremiumButton(
                                text = "Rapi Nada",
                                onClick = {
                                    val snapped = settings.scale.nearestMidiNote(activeMidi)
                                    val clamped = (snapped - selectedSeg.detectedMidi).coerceIn(if (activeH != null) -12f else -6f, if (activeH != null) 12f else 6f)
                                    updateSelectedShift(clamped, true)
                                    if (!isPlaying) auditionSelectedNote(true)
                                },
                                tier = PremiumButtonTier.PRIMARY,
                                accentColor = PcGold,
                                contentColor = Color(0xFF140D02),
                                fontSize = 10.5.sp,
                                cornerRadius = 10.dp,
                                modifier = Modifier.weight(1.1f)
                            )
                        }
                        if (activeH != null) {
                            val erasedHere = selectedSeg.id in activeH.mutedNoteIds
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PremiumButton(
                                    text = if (erasedHere) "Pulihkan Harmoni Not Ini" else "Hapus Harmoni Not Ini",
                                    onClick = { toggleHarmonyNoteMuted(selectedSeg.id) },
                                    tier = if (erasedHere) PremiumButtonTier.SUCCESS else PremiumButtonTier.DANGER,
                                    accentColor = if (erasedHere) MelTeal else MelTraceRed,
                                    contentColor = Color.Black,
                                    fontSize = 10.5.sp,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.weight(1.3f),
                                    testTag = "inspector_toggle_harm_erase_btn"
                                )
                                if (activeH.mutedNoteIds.isNotEmpty()) {
                                    PremiumButton(
                                        text = "Pulihkan (${activeH.mutedNoteIds.size})",
                                        onClick = { restoreAllHarmonyNotes() },
                                        tier = PremiumButtonTier.SECONDARY,
                                        accentColor = MelTeal,
                                        contentColor = MelTeal,
                                        fontSize = 10.sp,
                                        cornerRadius = 10.dp,
                                        modifier = Modifier.weight(1f),
                                        testTag = "inspector_restore_all_harm_btn"
                                    )
                                }
                            }
                        }
                        if (beatGrid != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PremiumButton(
                                    text = "-35 ms",
                                    onClick = { nudgeSelectedRegion(-35) },
                                    enabled = !isBusy,
                                    tier = PremiumButtonTier.SECONDARY,
                                    accentColor = PcPurple,
                                    contentColor = PcPurple,
                                    fontSize = 10.5.sp,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.weight(1f),
                                    testTag = "pitch_nudge_left_btn"
                                )
                                PremiumButton(
                                    text = "Pas Ketukan",
                                    onClick = {
                                        val nearestDrift = beatDrifts.minByOrNull { abs(it.onsetMs - selectedSeg.startMs) }
                                        val delta = if (nearestDrift != null && abs(nearestDrift.onsetMs - selectedSeg.startMs) <= 220L) {
                                            nearestDrift.shiftMs
                                        } else {
                                            val g = beatGrid ?: return@PremiumButton
                                            val targets = if (beatDivision == BeatGridDivision.QUARTER) g.beatTimesMs else g.halfBeatTimesMs
                                            val songMs = selectedSeg.startMs + activeOffsetMs
                                            val nearestBeat = targets.minByOrNull { abs(it - songMs) } ?: return@PremiumButton
                                            (nearestBeat - songMs).toInt()
                                        }
                                        if (abs(delta) < 10) {
                                            onShowMessage("Frasa ini sudah pas pada ketukan.")
                                        } else {
                                            nudgeSelectedRegion(delta)
                                        }
                                    },
                                    enabled = !isBusy,
                                    tier = PremiumButtonTier.ACTION,
                                    accentColor = PcPurple,
                                    contentColor = Color.White,
                                    fontSize = 10.5.sp,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.weight(1.15f),
                                    testTag = "pitch_nudge_snap_beat_btn"
                                )
                                PremiumButton(
                                    text = "+35 ms",
                                    onClick = { nudgeSelectedRegion(35) },
                                    enabled = !isBusy,
                                    tier = PremiumButtonTier.SECONDARY,
                                    accentColor = PcPurple,
                                    contentColor = PcPurple,
                                    fontSize = 10.5.sp,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.weight(1f),
                                    testTag = "pitch_nudge_right_btn"
                                )
                            }
                        }
                    }
                }
            }

            // Scale / Key preset & Auto-Detect Key
            Surface(color = PcPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("TANGGA NADA (KEY / SCALE)", color = PcMuted, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                            val keyInfo = detectedMusicKey
                            if (keyInfo != null) {
                                Text(
                                    "${keyInfo.sourceLabel}: ${keyInfo.scale.label} (${(keyInfo.confidence * 100).roundToInt()}%)",
                                    color = PcAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                detectedKeyHint?.let {
                                    Text("Rekomendasi deteksi vokal: ${it.label}", color = PcAccent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            onClick = {
                                if (isBusy) return@Surface
                                isBusy = true
                                scope.launch {
                                    val result = VocalHarmonyEngine.detectKeyFromMusic(
                                        karaokeStereo = karaokeStereo,
                                        karaokeStartFrame = activeKaraokeStartFrame,
                                        vocalLengthFrames = rawMonoVocal?.size ?: 0,
                                        fallbackSegments = segments
                                    )
                                    detectedMusicKey = result
                                    detectedKeyHint = result.scale
                                    settings = settings.copy(scale = result.scale)
                                    isBusy = false
                                    onShowMessage("Kunci terdeteksi (${result.sourceLabel}): ${result.scale.label} (${(result.confidence * 100).roundToInt()}%)")
                                }
                            },
                            color = PcAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("pitch_auto_key_btn")
                        ) {
                            Text(
                                "Cari Kunci",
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
                                onClick = {
                                    settings = settings.copy(scale = preset)
                                    if (harmonyTracks.any { !it.isManuallyEdited }) {
                                        syncAllHarmonyTracksToScale(preset)
                                    }
                                },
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
                        PremiumButton(
                            text = "Rapikan Meleset",
                            onClick = {
                                val activeH = editingHarmony
                                if (activeH != null) {
                                    pushUndo()
                                    var fixed = 0
                                    val newMap = HashMap(activeH.noteShifts)
                                    segments.forEach { seg ->
                                        if (!seg.isVoiced) return@forEach
                                        val curMidi = seg.detectedMidi + getHarmonyShiftFor(activeH, seg)
                                        val snap = settings.scale.nearestMidiNote(curMidi)
                                        val diff = snap - curMidi
                                        if (abs(diff) > 0.25f) {
                                            fixed++
                                            newMap[seg.id] = (snap - seg.detectedMidi).coerceIn(-12f, 12f)
                                        }
                                    }
                                    harmonyTracks = harmonyTracks.map { if (it.id == activeH.id) it.copy(noteShifts = newMap, detectedKeyName = settings.scale.label, isManuallyEdited = true) else it }
                                    onShowMessage("$fixed nada ${activeH.name} dirapikan ke ${settings.scale.label}.")
                                } else {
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
                                }
                            },
                            tier = PremiumButtonTier.ACTION,
                            accentColor = activeAccent,
                            contentColor = Color.Black,
                            fontSize = 11.sp,
                            cornerRadius = 12.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "pitch_snap_offkey_btn"
                        )
                        PremiumButton(
                            text = if (editingHarmony != null) "Ikut Kunci" else "Rapikan Semua",
                            onClick = {
                                val activeH = editingHarmony
                                if (activeH != null) {
                                    regenerateHarmonyTrack(activeH.id)
                                } else {
                                    pushUndo()
                                    segments = segments.map { seg ->
                                        if (!seg.isVoiced) seg else {
                                            val snap = settings.scale.nearestMidiNote(seg.detectedMidi)
                                            seg.copy(shiftSemitones = (snap - seg.detectedMidi).coerceIn(-3f, 3f))
                                        }
                                    }
                                    onShowMessage("Semua nada dirapikan ke ${settings.scale.label}.")
                                }
                            },
                            tier = PremiumButtonTier.PRIMARY,
                            leadingIcon = Icons.Default.AutoFixHigh,
                            accentColor = PcPurple,
                            contentColor = Color.Black,
                            fontSize = 11.sp,
                            cornerRadius = 12.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "pitch_snap_all_btn"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PremiumButton(
                            text = "Haluskan 65%",
                            onClick = {
                                pushUndo()
                                segments = segments.map { it.copy(shiftSemitones = it.shiftSemitones * 0.65f) }
                                onShowMessage("Koreksi dihaluskan agar vokal tetap alami.")
                            },
                            tier = PremiumButtonTier.SECONDARY,
                            accentColor = PcGold,
                            contentColor = PcGold,
                            fontSize = 11.sp,
                            cornerRadius = 12.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "pitch_soften_btn"
                        )
                        PremiumButton(
                            text = if (editingHarmony != null) "Ulang Harmoni" else "Atur Ulang",
                            onClick = {
                                val activeH = editingHarmony
                                if (activeH != null) {
                                    regenerateHarmonyTrack(activeH.id)
                                } else {
                                    pushUndo()
                                    segments = segments.map {
                                        it.copy(
                                            shiftSemitones = 0f,
                                            driftAmount = 0f,
                                            vibratoScale = 1f,
                                            formantShift = 0f,
                                            amplitudeGain = 1f,
                                            isMuted = false
                                        )
                                    }
                                    onShowMessage("Semua koreksi nada diatur ulang.")
                                }
                            },
                            tier = PremiumButtonTier.SECONDARY,
                            leadingIcon = Icons.Default.Refresh,
                            contentColor = Color.White,
                            fontSize = 11.sp,
                            cornerRadius = 12.dp,
                            modifier = Modifier.weight(1f)
                        )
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
                        val reAnalyzed = VocalPitchCorrectionEngine.analyzeVocalNotes(
                            warped,
                            adaptiveSyllables = settings.adaptiveBlobs
                        ).map { seg ->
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
                        segments = VocalPitchCorrectionEngine.analyzeVocalNotesSegmented(
                            monoVocal = orig,
                            adaptiveSyllables = settings.adaptiveBlobs,
                            maxChunkSeconds = deviceReport.pitchAnalysisChunkSeconds
                        ).map { seg ->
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

            // Global natural tuning sliders (Pitch Center, Transition, Drift, Vibrato, Formant)
            Surface(color = PcPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StudioLabeledSlider("Kekuatan Koreksi / Pitch Center (${(settings.strength * 100).roundToInt()}%)", settings.strength, 0f..1f) {
                        settings = settings.copy(strength = it)
                    }
                    StudioLabeledSlider("Kehalusan Transisi Not (${(settings.smoothing * 100).roundToInt()}%)", settings.smoothing, 0f..1f) {
                        settings = settings.copy(smoothing = it)
                    }
                    StudioLabeledSlider("Redam Pitch Drift (${(settings.pitchDriftSmooth * 100).roundToInt()}%)", settings.pitchDriftSmooth, 0f..1f) {
                        settings = settings.copy(pitchDriftSmooth = it)
                    }
                    StudioLabeledSlider("Skala Vibrato Global (${String.format("%.2f", settings.vibratoScale)}x)", settings.vibratoScale, 0f..2f) {
                        settings = settings.copy(vibratoScale = it)
                    }
                    StudioLabeledSlider("Jaga Formant Natural (${(settings.formantPreserve * 100).roundToInt()}%)", settings.formantPreserve, 0f..1f) {
                        settings = settings.copy(formantPreserve = it)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
        }

        // Bottom audition & save bar
        Surface(color = Color(0xFF060B32), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Studio output mastering bus telemetry + Lead-Priority sidechain ducking
                Surface(
                    color = Color(0xFF091347),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PcGold.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "BUS OUTPUT • -1.0 dBTP LIMITER",
                                color = PcGold,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                            val tel = lastBusTelemetry
                            val telText = if (tel != null) {
                                "Peak ${String.format("%.1f", tel.peakDbtp)} dBTP • RMS ${String.format("%.1f", tel.rmsDb)} dB • GR ${String.format("%.1f", tel.limiterGrDb)} dB"
                            } else {
                                "64-bit OLA 75% • Siap pratinjau tanpa klip"
                            }
                            Text(
                                telText,
                                color = if (tel?.clippedPrevented == true) MelAmberBright else PcAccent,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (harmonyTracks.isNotEmpty()) {
                            Spacer(Modifier.width(6.dp))
                            FilterChip(
                                selected = harmonyDuckingEnabled,
                                onClick = { harmonyDuckingEnabled = !harmonyDuckingEnabled },
                                label = {
                                    Text(
                                        if (harmonyDuckingEnabled) "Redam Harmoni ON" else "Redam Harmoni OFF",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PcGold,
                                    selectedLabelColor = Color.Black,
                                    labelColor = Color.White
                                ),
                                modifier = Modifier.testTag("pitch_harmony_ducking_chip")
                            )
                        }
                    }
                }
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
                    PremiumButton(
                        text = "Asli",
                        onClick = { if (isPlaying && !isPreviewCorrected) { previewPlayer.stop(); isPlaying = false } else startAudition(false) },
                        enabled = !isBusy,
                        tier = PremiumButtonTier.SECONDARY,
                        leadingIcon = if (isPlaying && !isPreviewCorrected) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentColor = Color.White,
                        fontSize = 12.sp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f)
                    )
                    PremiumButton(
                        text = "Koreksi",
                        onClick = { if (isPlaying && isPreviewCorrected) { previewPlayer.stop(); isPlaying = false } else startAudition(true) },
                        enabled = !isBusy,
                        tier = PremiumButtonTier.ACTION,
                        leadingIcon = if (isPlaying && isPreviewCorrected) Icons.Default.Stop else Icons.Default.PlayArrow,
                        accentColor = PcAccent,
                        contentColor = Color.Black,
                        fontSize = 12.sp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f),
                        testTag = "pitch_audition_corrected_btn"
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PremiumButton(
                        text = "Simpan",
                        onClick = { saveAndProceed(false) },
                        enabled = !isBusy,
                        tier = PremiumButtonTier.SECONDARY,
                        leadingIcon = Icons.Default.Save,
                        accentColor = PcAccent,
                        contentColor = PcAccent,
                        fontSize = 12.sp,
                        cornerRadius = 14.dp
                    )
                    PremiumButton(
                        text = if (isBusy) "Memproses..." else "Simpan & Lanjut Mixing",
                        onClick = { saveAndProceed(true) },
                        enabled = !isBusy,
                        isLoading = isBusy,
                        tier = PremiumButtonTier.PRIMARY,
                        accentColor = PcGold,
                        contentColor = Color.Black,
                        fontSize = 12.sp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f),
                        testTag = "pitch_save_next_mix_btn"
                    )
                }
            }
        }
    }

    if (isPianoRollFullScreen) {
        MelodyneFullScreenOverlay(
            segments = segments,
            selectedSegIndex = selectedSegIndex,
            settings = settings,
            editingHarmony = editingHarmony,
            harmonyTracks = harmonyTracks,
            editingHarmonyId = editingHarmonyId,
            beatGrid = beatGrid,
            beatDrifts = beatDrifts,
            beatDivision = beatDivision,
            activeOffsetMs = activeOffsetMs,
            zoomLevel = zoomLevel,
            focusOctaveZoom = focusOctaveZoom,
            playheadMs = playheadMs,
            isPlaying = isPlaying,
            isBusy = isBusy,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            activeTool = activeTool,
            sharedScroll = sharedScroll,
            minMidi = minMidi,
            maxMidi = maxMidi,
            detectedChords = detectedMusicChords,
            offKeyCount = offKeyCount,
            avgErrorCents = accuracyReport.avgErrorCents,
            getHarmonyShiftFor = ::getHarmonyShiftFor,
            onExit = { isPianoRollFullScreen = false },
            onUndo = ::performUndo,
            onRedo = ::performRedo,
            onTogglePlay = {
                if (isPlaying) {
                    previewPlayer.stop()
                    isPlaying = false
                } else {
                    startAudition(isPreviewCorrected)
                }
            },
            onAuditionNote = { auditionSelectedNote(true) },
            onSelectLead = { editingHarmonyId = null },
            onSelectHarmony = { editingHarmonyId = it },
            onZoomChange = { zoomLevel = it },
            onToggleFocusOctave = { focusOctaveZoom = !focusOctaveZoom },
            onJumpOffKey = ::jumpOffKey,
            onRewind = { playheadMs = 0L; scrollTimelineToMs(0L) },
            onSelectTool = { activeTool = it },
            onToggleSnapGrid = {
                val next = !settings.snapToScaleGrid
                settings = settings.copy(snapToScaleGrid = next)
                onShowMessage(if (next) "Grid Snap ke ${settings.scale.label} aktif." else "Mode bebas (microtonal) aktif.")
            },
            onOpenMacro = { showMacroDialog = true },
            onSettingsChange = { settings = it },
            onUpdateSelectedNote = ::updateSelectedNote,
            onSelectSegment = { idx ->
                selectedSegIndex = idx
                if (autoAuditionOnTap && !isPlaying) auditionSelectedNote(true)
            },
            onPushUndo = { pushUndo() },
            onShiftSelected = { newShift -> updateSelectedShift(newShift, recordUndo = false) },
            onDoubleTapSnap = ::doubleTapSnapAt,
            onDragModVibrato = { idx, vib -> updateNoteAt(idx) { it.copy(vibratoScale = vib) } },
            onDragFormant = { idx, fmt -> updateNoteAt(idx) { it.copy(formantShift = fmt) } },
            onDragAmp = { idx, amp -> updateNoteAt(idx) { it.copy(amplitudeGain = amp, isMuted = false) } },
            onNudgeTiming = { deltaMs -> nudgeSelectedRegion(deltaMs) },
            onSeekMs = { ms -> playheadMs = ms },
            onSplitSelected = ::splitSelectedBlob,
            onMergeSelected = ::mergeSelectedBlob,
            onToggleHarmonyNoteMuted = ::toggleHarmonyNoteMuted,
            onRestoreAllHarmonyNotes = ::restoreAllHarmonyNotes,
            onSnapSelectedToBeat = ::snapSelectedSegmentToBeat,
            onSnapSelectedToScale = {
                if (selectedSegIndex in segments.indices) {
                    doubleTapSnapAt(selectedSegIndex)
                }
            }
        )
    }
    }

    if (showHarmonyDialog) {
        val keyInfo = detectedMusicKey ?: MusicKeyDetectionResult(
            scale = detectedKeyHint ?: settings.scale,
            confidence = 0.65f,
            sourceLabel = if (karaokeStereo != null) "Musik Karaoke" else "Analisis Vokal"
        )
        HarmonyCreateDialog(
            detectedKey = keyInfo,
            selectedScale = settings.scale,
            existingCount = harmonyTracks.size,
            hasKaraoke = karaokeStereo != null,
            detectedChords = detectedMusicChords,
            onDismiss = { showHarmonyDialog = false },
            onCreate = { vt, sc, chordSmart -> createHarmonyTrack(vt, sc, chordSmart) },
            onCreatePreset = { preset, sc, chordSmart -> createHarmonyStackPreset(preset, sc, chordSmart) }
        )
    }

    if (showMacroDialog) {
        MelodyneCorrectPitchMacroDialog(
            settings = settings,
            scaleLabel = settings.scale.label,
            onDismiss = { showMacroDialog = false },
            onApply = { center, drift, vib, snapAll, preserveManual ->
                pushUndo()
                settings = settings.copy(
                    strength = center,
                    pitchDriftSmooth = drift,
                    vibratoScale = vib
                )
                var keptManual = 0
                if (snapAll) {
                    segments = segments.map { seg ->
                        if (!seg.isVoiced) seg
                        else if (preserveManual && kotlin.math.abs(seg.shiftSemitones) > 0.05f) {
                            keptManual++
                            seg.copy(driftAmount = drift, vibratoScale = vib)
                        } else {
                            val snapped = settings.scale.nearestMidiNote(seg.detectedMidi)
                            val newShift = (snapped - seg.detectedMidi) * center
                            seg.copy(
                                shiftSemitones = newShift.coerceIn(-6f, 6f),
                                driftAmount = drift,
                                vibratoScale = vib
                            )
                        }
                    }
                } else {
                    segments = segments.map { seg ->
                        if (!seg.isVoiced) seg else seg.copy(driftAmount = drift, vibratoScale = vib)
                    }
                }
                showMacroDialog = false
                val keptMsg = if (preserveManual && keptManual > 0) " • $keptManual edit manual dilindungi" else ""
                onShowMessage("Correct Pitch Macro diterapkan (${(center * 100).roundToInt()}% center • ${(drift * 100).roundToInt()}% drift$keptMsg).")
            }
        )
    }
    if (showIntonationAuditDialog) {
        val rep = remember(segments, settings.scale) {
            VocalPitchCorrectionEngine.analyzeIntonationReport(segments, settings.scale)
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showIntonationAuditDialog = false },
            containerColor = Color(0xFF091347),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFD5E1FF),
            title = { Text("Cek Ketepatan Nada", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Skala Aktif: ${settings.scale.label}", color = MelTeal, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Akurasi (±25 cent)", color = PcMuted, fontSize = 11.5.sp)
                        Text("${rep.accuracyPercent}% (${rep.inTuneCount}/${rep.voicedCount} not)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Deviasi Rata-rata", color = PcMuted, fontSize = 11.5.sp)
                        Text("${String.format("%.1f", rep.avgDeviationCents)} cent", color = Color(0xFFFFC857), fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Not Fals (>30 cent)", color = PcMuted, fontSize = 11.5.sp)
                        Text("${rep.offKeyCount} not", color = if (rep.offKeyCount > 0) Color(0xFFFF6B6B) else Color(0xFF00F5D4), fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Rekomendasi Preset", color = PcMuted, fontSize = 11.5.sp)
                        Text(rep.recommendedPreset.label, color = PcAccent, fontWeight = FontWeight.ExtraBold, fontSize = 11.5.sp)
                    }
                    Surface(color = Color(0xFF0F1C5E), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(rep.advice, color = Color(0xFFE2E8F0), fontSize = 11.sp, modifier = Modifier.padding(10.dp))
                    }
                }
            },
            confirmButton = {
                PremiumButton(
                    text = "Terapkan Rekomendasi",
                    onClick = {
                        val sp = rep.recommendedPreset
                        pushUndo()
                        settings = settings.copy(
                            strength = sp.strength,
                            smoothing = sp.smoothing,
                            pitchDriftSmooth = sp.driftSmooth,
                            vibratoScale = sp.vibratoScale,
                            formantPreserve = sp.formantPreserve
                        )
                        showIntonationAuditDialog = false
                        onShowMessage("Preset '${sp.label}' diterapkan (Formant ${(sp.formantPreserve * 100).roundToInt()}%).")
                    },
                    tier = PremiumButtonTier.PRIMARY,
                    accentColor = PcAccent,
                    contentColor = Color.Black,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp
                )
            },
            dismissButton = {
                PremiumButton(
                    text = "Tutup",
                    onClick = { showIntonationAuditDialog = false },
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp
                )
            }
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
        Text(label, color = PcMuted, fontSize = 9.5.sp)
    }
}
