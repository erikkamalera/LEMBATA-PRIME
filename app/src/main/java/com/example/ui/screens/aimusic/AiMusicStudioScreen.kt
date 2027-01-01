package com.example.ui.screens.aimusic

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.LembataPrimeApp
import com.example.core.database.MediaItemEntity
import com.example.media.AiExportConfig
import com.example.media.AiMusicAnalysisResult
import com.example.media.AiMusicAnalyzerEngine
import com.example.media.AiMusicAuditionPlayer
import com.example.media.AiMusicDspEngine
import com.example.media.AiMusicExportHelper
import com.example.media.AiMusicStudioStore
import com.example.media.AiMusicTab
import com.example.media.AiStudioProject
import com.example.media.AudioEditState
import com.example.media.AudioEnhanceParams
import com.example.media.AudioPcmDecoder
import com.example.media.CustomBackingPreset
import com.example.media.DecodedAudioTrack
import com.example.media.DevicePerformanceEngine
import com.example.media.DualStemAuditionPlayer
import com.example.media.DualStemChannelMix
import com.example.media.LyricLine
import com.example.media.MetronomeSound
import com.example.media.PracticeLogEntry
import com.example.media.STUDIO_SAMPLE_RATE
import com.example.media.SeparationMode
import com.example.media.SeparationResult
import com.example.media.SetlistItem
import com.example.media.SongSection
import com.example.media.StudioPerfTier
import com.example.media.TempoBatchExportHelper
import com.example.media.VocalSeparatorEngine
import com.example.media.VocalTakeRecord
import com.example.media.VocalTakeSessionStore
import com.example.media.exportDualStemWav
import com.example.media.formatStudioTimecode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Composable
fun AiMusicStudioScreen(
    audioTracks: List<MediaItemEntity>,
    initialTrack: MediaItemEntity? = null,
    onBack: () -> Unit,
    onPauseMainPlayer: () -> Unit,
    onOpenVoiceRecorder: () -> Unit,
    onOpenPitchCorrection: (VocalTakeRecord) -> Unit = {},
    onMediaLibraryUpdated: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val app = remember(context) { context.applicationContext as? LembataPrimeApp }
    val deviceReport = remember(context) { DevicePerformanceEngine.inspect(context) }

    var activeTab by remember { mutableStateOf(AiMusicTab.SEPARATOR) }
    var showLiveMode by remember { mutableStateOf(false) }
    var showLibraryHub by remember { mutableStateOf(initialTrack == null) }
    var perfTier by remember { mutableStateOf(StudioPerfTier.fromReport(deviceReport.tier)) }
    var exportConfig by remember { mutableStateOf(AiExportConfig()) }

    // Active track
    var activeUri by remember { mutableStateOf(initialTrack?.uri ?: audioTracks.firstOrNull()?.uri.orEmpty()) }
    var activeTitle by remember { mutableStateOf(initialTrack?.displayName ?: audioTracks.firstOrNull()?.displayName.orEmpty()) }
    var decodedTrack by remember { mutableStateOf<DecodedAudioTrack?>(null) }
    var processedPcm by remember { mutableStateOf<ShortArray?>(null) }
    var processedFrames by remember { mutableIntStateOf(0) }
    var playheadFrac by remember { mutableFloatStateOf(0f) }
    var isTransportPlaying by remember { mutableStateOf(false) }

    // Players
    val auditionPlayer = remember { AiMusicAuditionPlayer() }
    val stemPlayer = remember { DualStemAuditionPlayer() }
    val metronomePlayer = remember { AiMusicAuditionPlayer() }

    // Focused 2-Stem Separator state (Vokal & Musik)
    var isSeparating by remember { mutableStateOf(false) }
    var separateJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var sepProgress by remember { mutableFloatStateOf(0f) }
    var sepMessage by remember { mutableStateOf("") }
    var sepError by remember { mutableStateOf<String?>(null) }
    var separationResult by remember { mutableStateOf<SeparationResult?>(null) }
    var separationMode by remember { mutableStateOf(SeparationMode.VOCAL_FOCUS) }
    var vocalMix by remember { mutableStateOf(DualStemChannelMix()) }
    var musicMix by remember { mutableStateOf(DualStemChannelMix()) }
    var masterGain by remember { mutableFloatStateOf(1f) }
    var stereoWidth by remember { mutableFloatStateOf(1f) }
    var auditionMode by remember { mutableStateOf("MIX") }
    var isStemPlaying by remember { mutableStateOf(false) }
    var stemPlayhead by remember { mutableFloatStateOf(0f) }
    var isolationStrength by remember { mutableFloatStateOf(0.96f) }
    var percussionSuppress by remember { mutableFloatStateOf(0.88f) }
    var vocalCleaner by remember { mutableFloatStateOf(0.58f) }
    var vocalDeReverb by remember { mutableFloatStateOf(0.48f) }
    var vocalEnhance by remember { mutableFloatStateOf(0.12f) }
    var customPresets by remember { mutableStateOf(AiMusicStudioStore.loadBackingPresets(context)) }
    var lastExportedAudioUri by remember { mutableStateOf<String?>(null) }
    var isSendingToPitch by remember { mutableStateOf(false) }
    var lastExportedAudioName by remember { mutableStateOf<String?>(null) }

    // Analyzer state
    var isAnalyzing by remember { mutableStateOf(false) }
    var analyzeProgress by remember { mutableFloatStateOf(0f) }
    var analyzeMsg by remember { mutableStateOf("") }
    var analysisResult by remember { mutableStateOf<AiMusicAnalysisResult?>(null) }
    var sections by remember { mutableStateOf<List<SongSection>>(emptyList()) }

    // Pitch, Tempo, Loop & Metronome
    var semitoneShift by remember { mutableIntStateOf(0) }
    var centsShift by remember { mutableIntStateOf(0) }
    var preserveFormant by remember { mutableStateOf(true) }
    var speedPercent by remember { mutableIntStateOf(100) }
    var compareOriginalAB by remember { mutableStateOf(false) }
    var isRenderingDsp by remember { mutableStateOf(false) }
    var loopEnabled by remember { mutableStateOf(false) }
    var loopStartFrac by remember { mutableFloatStateOf(0f) }
    var loopEndFrac by remember { mutableFloatStateOf(1f) }
    var loopRepeats by remember { mutableIntStateOf(0) }
    var metronomeBpm by remember { mutableFloatStateOf(120f) }
    var beatsPerBar by remember { mutableIntStateOf(4) }
    var accentFirstBeat by remember { mutableStateOf(true) }
    var countInEnabled by remember { mutableStateOf(false) }
    var flashEnabled by remember { mutableStateOf(true) }
    var metronomeSound by remember { mutableStateOf(MetronomeSound.WOOD) }
    var metronomeVolume by remember { mutableFloatStateOf(0.8f) }
    var metronomeRunning by remember { mutableStateOf(false) }
    var currentBeatIndex by remember { mutableIntStateOf(0) }
    var countInDisplayBeat by remember { mutableIntStateOf(0) }
    var countInJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    LaunchedEffect(metronomeRunning, metronomeBpm, beatsPerBar) {
        if (!metronomeRunning) {
            currentBeatIndex = 0
            return@LaunchedEffect
        }
        val safeBpm = metronomeBpm.coerceIn(40f, 240f)
        val intervalMs = (60_000f / safeBpm).toLong().coerceAtLeast(180L)
        val barLen = beatsPerBar.coerceIn(2, 8)
        var beat = 0
        while (metronomeRunning) {
            currentBeatIndex = beat % barLen
            delay(intervalMs)
            beat++
        }
    }

    // Lyrics
    var lyrics by remember { mutableStateOf(if (activeUri.isNotBlank()) AiMusicStudioStore.loadLyrics(context, activeUri) else emptyList()) }

    // Editor & Enhance with Undo/Redo
    var editState by remember { mutableStateOf(AudioEditState()) }
    val undoStack = remember { mutableStateListOf<AudioEditState>() }
    val redoStack = remember { mutableStateListOf<AudioEditState>() }
    var enhanceParams by remember { mutableStateOf(AudioEnhanceParams()) }

    // Projects, Practice, Setlist
    var projects by remember { mutableStateOf(AiMusicStudioStore.loadProjects(context)) }
    var practiceLogs by remember { mutableStateOf(AiMusicStudioStore.loadPracticeLogs(context)) }
    var setlist by remember { mutableStateOf(AiMusicStudioStore.loadSetlist(context)) }

    var lastDurationMs by remember { mutableLongStateOf(initialTrack?.durationMs ?: 0L) }
    val activeDurationMs = decodedTrack?.durationMs ?: analysisResult?.durationMs ?: separationResult?.durationMs ?: lastDurationMs
    val effectivePlayheadFrac = if (separationResult != null && (isStemPlaying || stemPlayhead > 0f)) stemPlayhead else playheadFrac
    val currentPosMs = (effectivePlayheadFrac * activeDurationMs).toLong()
    val detectedBpm = analysisResult?.tempoResult?.bpm ?: metronomeBpm
    val detectedKey = analysisResult?.keyLabel ?: "-"

    fun stopAllAudio() {
        countInJob?.cancel(); countInJob = null; countInDisplayBeat = 0
        auditionPlayer.stop(); isTransportPlaying = false
        stemPlayer.stop(); isStemPlaying = false
        metronomePlayer.stop(); metronomeRunning = false
    }

    fun startWithOptionalCountIn(onStart: () -> Unit) {
        if (!countInEnabled) {
            onStart()
            return
        }
        countInJob?.cancel()
        countInJob = scope.launch {
            val safeBpm = metronomeBpm.coerceIn(40f, 240f)
            val beatMs = (60_000f / safeBpm).toLong().coerceAtLeast(220L)
            val totalBeats = beatsPerBar.coerceIn(2, 8)
            val clickDurSec = ((beatMs * totalBeats) / 1000f).toInt().coerceIn(2, 8)
            val clickPcmPair = withContext(Dispatchers.Default) {
                AiMusicDspEngine.generateClickTrackPcm(
                    bpm = safeBpm,
                    beatsPerBar = totalBeats,
                    durationSeconds = clickDurSec,
                    accentFirstBeat = true,
                    includeCountIn = false,
                    sound = metronomeSound,
                    volume = metronomeVolume.coerceAtLeast(0.55f)
                )
            }
            metronomePlayer.stop()
            metronomePlayer.setLoop(false, 0f, 1f, 1)
            metronomePlayer.start(scope, clickPcmPair.first, clickPcmPair.second, STUDIO_SAMPLE_RATE) { _, _ -> }
            for (b in 1..totalBeats) {
                countInDisplayBeat = b
                delay(beatMs)
            }
            if (!metronomeRunning) {
                metronomePlayer.stop()
            }
            countInDisplayBeat = 0
            onStart()
        }
    }

    fun seekActiveAudio(frac: Float) {
        val clamped = frac.coerceIn(0f, 0.99f)
        playheadFrac = clamped
        stemPlayhead = clamped
        val useOrig = compareOriginalAB || processedPcm == null
        val audFrames = if (useOrig) decodedTrack?.totalFrames ?: 0 else processedFrames
        if (audFrames > 0) auditionPlayer.seekToFraction(clamped, audFrames)
        separationResult?.let { stemPlayer.seekToFraction(clamped, it.totalFrames) }
    }

    fun exportClickTrackWav() {
        scope.launch(Dispatchers.Default) {
            val (pcm, frames) = AiMusicDspEngine.generateClickTrackPcm(metronomeBpm, beatsPerBar, 30, accentFirstBeat, countInEnabled, metronomeSound, metronomeVolume)
            val fn = "CLICK_${metronomeBpm.toInt()}BPM_${beatsPerBar}x4.wav"
            val saved = AiMusicExportHelper.exportCustomWav(context, pcm, frames, STUDIO_SAMPLE_RATE, fn, exportConfig)
            withContext(Dispatchers.Main) {
                saved.onSuccess { (_, name) -> onMediaLibraryUpdated(); onShowMessage("Click track tersimpan: $name") }
                    .onFailure { onShowMessage("Gagal ekspor click track: ${it.message}") }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            separateJob?.cancel()
            separateJob = null
            stopAllAudio()
        }
    }

    suspend fun ensureDecoded(): DecodedAudioTrack? {
        decodedTrack?.let { if (it.uri == activeUri) return it }
        if (activeUri.isBlank()) return null
        val res = AudioPcmDecoder.decodeTrack(context, activeUri, activeTitle.ifBlank { "Track" }, perfTier.maxDecodeSeconds)
        return res.getOrNull()?.also {
            decodedTrack = it
            lastDurationMs = it.durationMs
        }
    }

    fun selectTrack(uri: String, title: String, durMs: Long = 0L) {
        separateJob?.cancel(); separateJob = null; isSeparating = false
        stopAllAudio()
        activeUri = uri
        activeTitle = title
        lastDurationMs = durMs
        decodedTrack = null
        processedPcm = null
        processedFrames = 0
        separationResult = null
        vocalMix = DualStemChannelMix()
        musicMix = DualStemChannelMix()
        masterGain = 1f
        stereoWidth = 1f
        auditionMode = "MIX"
        analysisResult = null
        sections = emptyList()
        playheadFrac = 0f
        stemPlayhead = 0f
        editState = AudioEditState()
        undoStack.clear(); redoStack.clear()
        lastExportedAudioUri = null
        lastExportedAudioName = null
        lyrics = AiMusicStudioStore.loadLyrics(context, uri)
    }

    fun toggleMainTransport() {
        if (isTransportPlaying) {
            auditionPlayer.stop()
            isTransportPlaying = false
            return
        }
        if (activeUri.isBlank()) {
            onShowMessage("Pilih atau impor lagu terlebih dahulu.")
            return
        }
        onPauseMainPlayer()
        stemPlayer.stop(); isStemPlaying = false
        scope.launch {
            val dec = ensureDecoded() ?: run {
                onShowMessage("Gagal mendekode file audio.")
                return@launch
            }
            val proc = processedPcm
            val useOrig = compareOriginalAB || proc == null
            val pcm = if (useOrig) dec.pcm else proc
            val frames = if (useOrig) dec.totalFrames else processedFrames
            auditionPlayer.setLoop(loopEnabled, loopStartFrac, loopEndFrac, loopRepeats)
            auditionPlayer.start(scope, pcm, frames, dec.sampleRate) { frac, playing ->
                playheadFrac = frac
                isTransportPlaying = playing
            }
            isTransportPlaying = true
        }
    }

    fun toggleMetronome() {
        if (metronomeRunning) {
            metronomePlayer.stop()
            metronomeRunning = false
            return
        }
        scope.launch(Dispatchers.Default) {
            val (pcm, frames) = AiMusicDspEngine.generateClickTrackPcm(
                bpm = metronomeBpm,
                beatsPerBar = beatsPerBar,
                durationSeconds = 60,
                accentFirstBeat = accentFirstBeat,
                includeCountIn = countInEnabled,
                sound = metronomeSound,
                volume = metronomeVolume
            )
            withContext(Dispatchers.Main) {
                metronomePlayer.setLoop(true, 0f, 1f, 0)
                metronomePlayer.start(scope, pcm, frames, STUDIO_SAMPLE_RATE) { _, playing ->
                    if (!playing) metronomeRunning = false
                }
                metronomeRunning = true
            }
        }
    }

    fun pushEdit(next: AudioEditState) {
        undoStack.add(editState)
        if (undoStack.size > 20) undoStack.removeAt(0)
        redoStack.clear()
        editState = next
    }

    val audioImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val name = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: uri.lastPathSegment ?: "Audio Impor"
            selectTrack(uri.toString(), name)
            onShowMessage("Lagu dimuat: $name")
        }
    }

    val lyricsImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null && activeUri.isNotBlank()) {
            scope.launch(Dispatchers.IO) {
                val raw = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
                val parsed = AiMusicExportHelper.parseImportedLyrics(raw)
                withContext(Dispatchers.Main) {
                    if (parsed.isNotEmpty()) {
                        lyrics = parsed
                        AiMusicStudioStore.saveLyrics(context, activeUri, parsed)
                        onShowMessage("${parsed.size} baris lirik berhasil diimpor.")
                    } else {
                        onShowMessage("File lirik kosong atau format tidak dikenali.")
                    }
                }
            }
        }
    }

    if (showLiveMode) {
        AiMusicLiveModeScreen(
            trackTitle = activeTitle,
            bpm = metronomeBpm,
            keyLabel = detectedKey,
            semitoneShift = semitoneShift,
            speedPercent = speedPercent,
            hasStems = separationResult != null,
            vocalMix = vocalMix,
            musicMix = musicMix,
            isPlaying = if (separationResult != null) isStemPlaying else isTransportPlaying,
            metronomeRunning = metronomeRunning,
            setlist = setlist,
            onTogglePlay = {
                val sr = separationResult
                if (sr != null) {
                    if (isStemPlaying) {
                        stemPlayer.stop(); isStemPlaying = false
                    } else {
                        onPauseMainPlayer()
                        stemPlayer.setLoop(loopEnabled, loopStartFrac, loopEndFrac)
                        stemPlayer.updateMix(vocalMix, musicMix, masterGain, stereoWidth, "MIX")
                        stemPlayer.start(scope, sr) { f, p -> stemPlayhead = f; isStemPlaying = p }
                        isStemPlaying = true
                    }
                } else toggleMainTransport()
            },
            onToggleMetronome = { toggleMetronome() },
            onUpdateStemMix = { v, m ->
                vocalMix = v; musicMix = m
                stemPlayer.updateMix(v, m, masterGain, stereoWidth, "MIX")
            },
            onSelectSetlistItem = { item ->
                selectTrack(item.uri, item.title)
                metronomeBpm = item.bpm
                semitoneShift = item.semitoneShift
                speedPercent = item.speedPercent
                onShowMessage("Memuat dari Setlist: ${item.title}")
            },
            onBack = { showLiveMode = false },
            beatsPerBar = beatsPerBar,
            currentPosMs = currentPosMs,
            durationMs = activeDurationMs,
            chords = analysisResult?.chords ?: emptyList(),
            lyrics = lyrics,
            sections = sections,
            onJumpSection = { sec ->
                if (activeDurationMs > 0L) {
                    val st = (sec.startMs.toFloat() / activeDurationMs).coerceIn(0f, 0.96f)
                    val ed = (sec.endMs.toFloat() / activeDurationMs).coerceIn(st + 0.02f, 1f)
                    seekActiveAudio(st)
                    loopEnabled = true; loopStartFrac = st; loopEndFrac = ed
                    auditionPlayer.setLoop(true, st, ed, loopRepeats)
                    stemPlayer.setLoop(true, st, ed)
                }
            },
            onShiftSemitone = { delta ->
                semitoneShift = (semitoneShift + delta).coerceIn(-12, 12)
            }
        )
        return
    }

    if (showLibraryHub) {
        AiMusicLibraryHub(
            audioTracks = audioTracks,
            activeUri = activeUri,
            activeTitle = activeTitle,
            activeDurationMs = activeDurationMs,
            activeKeyLabel = detectedKey,
            activeBpm = analysisResult?.tempoResult?.bpm ?: metronomeBpm,
            semitoneShift = semitoneShift,
            hasStems = separationResult != null,
            projects = projects,
            setlist = setlist,
            onBack = {
                stopAllAudio()
                onBack()
            },
            onResumeActiveTrack = {
                showLibraryHub = false
                activeTab = AiMusicTab.SEPARATOR
            },
            onSelectTrack = { item ->
                selectTrack(item.uri, item.displayName, item.durationMs)
                showLibraryHub = false
                activeTab = AiMusicTab.SEPARATOR
            },
            onOpenProject = { p ->
                selectTrack(p.sourceUri, p.sourceTitle, p.durationMs)
                semitoneShift = p.semitoneShift
                centsShift = p.centsShift
                speedPercent = p.speedPercent
                if (p.bpm > 0f) metronomeBpm = p.bpm
                showLibraryHub = false
                activeTab = AiMusicTab.SEPARATOR
                onShowMessage("Proyek dibuka: ${p.title}")
            },
            onSelectSetlistItem = { item ->
                selectTrack(item.uri, item.title)
                metronomeBpm = item.bpm
                semitoneShift = item.semitoneShift
                speedPercent = item.speedPercent
                showLibraryHub = false
                activeTab = AiMusicTab.SEPARATOR
                onShowMessage("Memuat dari Setlist: ${item.title}")
            },
            onImportAudio = {
                audioImportLauncher.launch(arrayOf("audio/*", "video/mp4", "video/quicktime"))
                showLibraryHub = false
            },
            onOpenPractice = {
                showLibraryHub = false
                activeTab = AiMusicTab.PRACTICE
            },
            onOpenLiveMode = {
                showLibraryHub = false
                showLiveMode = true
            }
        )
        return
    }

    BackHandler(onBack = {
        stopAllAudio()
        onBack()
    })

    val activeWave = remember(separationResult, decodedTrack, analysisResult) {
        decodedTrack?.waveform
            ?: analysisResult?.waveform
            ?: separationResult?.instrumentalWaveform
            ?: FloatArray(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MoisesPalette.Bg)
            .statusBarsPadding()
    ) {
        // Compact Top Bar with Live Transposed Key & BPM pills
        MoisesTopBar(
            activeTitle = activeTitle,
            keyLabel = detectedKey,
            semitoneShift = semitoneShift,
            bpm = analysisResult?.tempoResult?.bpm ?: metronomeBpm,
            speedPercent = speedPercent,
            onBack = {
                stopAllAudio()
                onBack()
            },
            onPickTrack = { showLibraryHub = true },
            onJumpAnalyzer = { activeTab = AiMusicTab.ANALYZER },
            onJumpTempo = { activeTab = AiMusicTab.PITCH_TEMPO },
            onImportAudio = { audioImportLauncher.launch(arrayOf("audio/*", "video/mp4", "video/quicktime")) },
            onOpenLiveMode = { showLiveMode = true }
        )

        // Interactive Seekable Waveform Scrubber + Live Chord Ticker + Section Pills + Beat Dots
        MoisesWaveformStrip(
            waveform = activeWave,
            playheadFraction = effectivePlayheadFrac,
            currentPosMs = currentPosMs,
            durationMs = activeDurationMs,
            metronomeRunning = metronomeRunning,
            beatsPerBar = beatsPerBar,
            currentBeatIndex = currentBeatIndex,
            hasStems = separationResult != null,
            loopEnabled = loopEnabled,
            loopStartFrac = loopStartFrac,
            loopEndFrac = loopEndFrac,
            chords = analysisResult?.chords ?: emptyList(),
            lyrics = lyrics,
            semitoneShift = semitoneShift,
            sections = sections,
            onSeekFraction = { frac -> seekActiveAudio(frac) },
            onJumpSection = { sec ->
                if (activeDurationMs > 0L) {
                    val st = (sec.startMs.toFloat() / activeDurationMs).coerceIn(0f, 0.96f)
                    val ed = (sec.endMs.toFloat() / activeDurationMs).coerceIn(st + 0.02f, 1f)
                    seekActiveAudio(st)
                    loopEnabled = true; loopStartFrac = st; loopEndFrac = ed
                    auditionPlayer.setLoop(true, st, ed, loopRepeats)
                    stemPlayer.setLoop(true, st, ed)
                    onShowMessage("Lompat & Loop: ${sec.name}")
                }
            },
            onClearLoop = {
                loopEnabled = false
                auditionPlayer.setLoop(false, loopStartFrac, loopEndFrac, loopRepeats)
                stemPlayer.setLoop(false, loopStartFrac, loopEndFrac)
                onShowMessage("Ulang A-B dimatikan.")
            },
            onSetLoopA = {
                val frac = effectivePlayheadFrac.coerceIn(0f, 0.96f)
                loopStartFrac = frac
                if (loopEndFrac <= frac + 0.02f) loopEndFrac = (frac + 0.20f).coerceAtMost(1f)
                loopEnabled = true
                auditionPlayer.setLoop(true, loopStartFrac, loopEndFrac, loopRepeats)
                stemPlayer.setLoop(true, loopStartFrac, loopEndFrac)
                onShowMessage("Titik A ulang: ${formatStudioTimecode((frac * activeDurationMs).toLong())}")
            },
            onSetLoopB = {
                val frac = effectivePlayheadFrac.coerceIn(0.02f, 1f)
                if (frac <= loopStartFrac + 0.02f) loopStartFrac = (frac - 0.20f).coerceAtLeast(0f)
                loopEndFrac = frac
                loopEnabled = true
                auditionPlayer.setLoop(true, loopStartFrac, loopEndFrac, loopRepeats)
                stemPlayer.setLoop(true, loopStartFrac, loopEndFrac)
                onShowMessage("Ulang A-B aktif: ${formatStudioTimecode((loopStartFrac * activeDurationMs).toLong())} – ${formatStudioTimecode((loopEndFrac * activeDurationMs).toLong())}")
            },
            onSeekRelativeMs = { deltaMs ->
                if (activeDurationMs > 0L) {
                    val targetMs = (currentPosMs + deltaMs).coerceIn(0L, activeDurationMs)
                    val targetFrac = (targetMs.toFloat() / activeDurationMs.toFloat()).coerceIn(0f, 0.99f)
                    seekActiveAudio(targetFrac)
                }
            }
        )

        // Live Count-In Visual Countdown Banner (1 → 2 → 3 → 4)
        if (countInDisplayBeat > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MoisesPalette.Gold.copy(alpha = 0.22f))
                    .clickable {
                        countInJob?.cancel(); countInJob = null; countInDisplayBeat = 0
                        if (!metronomeRunning) metronomePlayer.stop()
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "COUNT-IN: $countInDisplayBeat / $beatsPerBar  (ketuk untuk batal)",
                    color = MoisesPalette.Gold,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        // Inline Auto-Analysis Progress Strip (visible while analyzing in background from Mixer tab)
        if (isAnalyzing && activeTab != AiMusicTab.ANALYZER) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MoisesPalette.Bass.copy(alpha = 0.14f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = analyzeMsg.ifBlank { "Menganalisis BPM, Key & Akor..." },
                    color = MoisesPalette.Bass,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${(analyzeProgress.coerceIn(0f, 1f) * 100).toInt()}%",
                    color = MoisesPalette.Master,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Main Scrollable Studio Workspace
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                AiMusicTab.SEPARATOR -> AiMusicSeparatorTab(
                    hasActiveTrack = activeUri.isNotBlank(),
                    activeTrackTitle = activeTitle,
                    isSeparating = isSeparating,
                    progress = sepProgress,
                    progressMessage = sepMessage,
                    errorMessage = sepError,
                    separationResult = separationResult,
                    separationMode = separationMode,
                    vocalMix = vocalMix,
                    musicMix = musicMix,
                    masterGain = masterGain,
                    stereoWidth = stereoWidth,
                    auditionMode = auditionMode,
                    isPlaying = isStemPlaying,
                    playheadFraction = stemPlayhead,
                    isolationStrength = isolationStrength,
                    percussionSuppress = percussionSuppress,
                    vocalCleaner = vocalCleaner,
                    vocalDeReverb = vocalDeReverb,
                    vocalEnhance = vocalEnhance,
                    customPresets = customPresets,
                    onModeChange = { newMode ->
                        separationMode = newMode
                        when (newMode) {
                            SeparationMode.VOCAL_FOCUS -> {
                                isolationStrength = 0.96f
                                percussionSuppress = 0.88f
                                vocalCleaner = 0.58f
                                vocalDeReverb = 0.48f
                                vocalEnhance = 0.12f
                            }
                            SeparationMode.STUDIO_BALANCED -> {
                                isolationStrength = 0.88f
                                percussionSuppress = 0.60f
                                vocalCleaner = 0.25f
                                vocalDeReverb = 0.22f
                                vocalEnhance = 0.16f
                            }
                            SeparationMode.KARAOKE_PRO -> {
                                isolationStrength = 0.92f
                                percussionSuppress = 0.50f
                                vocalCleaner = 0.15f
                                vocalDeReverb = 0.10f
                                vocalEnhance = 0.15f
                            }
                        }
                    },
                    onIsolationChange = { isolationStrength = it },
                    onPercussionSuppressChange = { percussionSuppress = it },
                    onCleanerChange = { vocalCleaner = it },
                    onDeReverbChange = { vocalDeReverb = it },
                    onEnhanceChange = { vocalEnhance = it },
                    onStartSeparate = {
                        onPauseMainPlayer()
                        stopAllAudio()
                        separateJob?.cancel()
                        isSeparating = true
                        sepError = null
                        sepProgress = 0.02f
                        sepMessage = "Memulai pemisahan Vokal & Musik..."
                        separateJob = scope.launch {
                            val res = VocalSeparatorEngine.separateToMemory(
                                context = context,
                                uriString = activeUri,
                                title = activeTitle.ifBlank { "TRACK" },
                                mode = separationMode,
                                isolationStrength = isolationStrength,
                                percussionSuppress = percussionSuppress,
                                vocalCleaner = vocalCleaner,
                                vocalDeReverb = vocalDeReverb,
                                vocalEnhance = vocalEnhance,
                                maxSeconds = perfTier.maxDecodeSeconds.coerceAtLeast(180),
                                onProgress = { p, m -> sepProgress = p; sepMessage = m }
                            )
                            isSeparating = false
                            separateJob = null
                            res.onSuccess { sep ->
                                separationResult = sep
                                vocalMix = DualStemChannelMix()
                                musicMix = DualStemChannelMix()
                                auditionMode = "MIX"
                                stemPlayhead = 0f
                                stemPlayer.updateMix(vocalMix, musicMix, masterGain, stereoWidth, "MIX")
                                onShowMessage("Vokal & Musik siap (${String.format(java.util.Locale.US, "%.1f", sep.processingTimeMs / 1000.0)}d)!")
                                if (analysisResult == null && !isAnalyzing) {
                                    isAnalyzing = true; analyzeProgress = 0.08f; analyzeMsg = "Mendeteksi BPM, Key & Akor..."
                                    scope.launch {
                                        val autoRes = AiMusicAnalyzerEngine.analyzeFull(context, activeUri, activeTitle.ifBlank { "Track" }, perfTier) { p, m ->
                                            analyzeProgress = p; analyzeMsg = m
                                        }
                                        isAnalyzing = false
                                        autoRes.onSuccess { a ->
                                            analysisResult = a
                                            sections = a.sections
                                            metronomeBpm = a.tempoResult.bpm.coerceIn(40f, 240f)
                                            onShowMessage("Auto-analisis selesai: ${a.keyLabel} • ${String.format(java.util.Locale.US, "%.1f", a.tempoResult.bpm)} BPM")
                                        }
                                    }
                                }
                            }.onFailure { err ->
                                if (err !is kotlinx.coroutines.CancellationException && err.message?.contains("dibatalkan", ignoreCase = true) != true) {
                                    sepError = err.message ?: "Gagal memisahkan audio"
                                } else {
                                    onShowMessage("Pemisahan dibatalkan.")
                                }
                            }
                        }
                    },
                    onCancelSeparate = {
                        separateJob?.cancel()
                        separateJob = null
                        isSeparating = false
                        sepProgress = 0f
                        sepMessage = ""
                        onShowMessage("Pemisahan dibatalkan.")
                    },
                    onUpdateMix = { v, m, master, width, mode ->
                        vocalMix = v; musicMix = m
                        masterGain = master; stereoWidth = width; auditionMode = mode
                        stemPlayer.updateMix(v, m, master, width, mode)
                    },
                    onApplyCustomPreset = { cp ->
                        val mGain = ((cp.drumsGain + cp.bassGain + cp.otherGain) / 3f).coerceIn(0f, 1.4f)
                        vocalMix = vocalMix.copy(gain = cp.vocalsGain.coerceIn(0f, 1.4f), muted = cp.vocalsGain <= 0.001f, solo = false)
                        musicMix = musicMix.copy(gain = mGain, muted = mGain <= 0.001f, solo = false)
                        auditionMode = "MIX"
                        stemPlayer.updateMix(vocalMix, musicMix, masterGain, stereoWidth, "MIX")
                        onShowMessage("Preset '${cp.name}' diterapkan.")
                    },
                    onSaveCustomPreset = { name ->
                        val p = CustomBackingPreset(
                            UUID.randomUUID().toString(),
                            name,
                            vocalMix.gain,
                            musicMix.gain,
                            musicMix.gain,
                            musicMix.gain
                        )
                        customPresets = AiMusicStudioStore.saveBackingPreset(context, p)
                        onShowMessage("Preset '$name' tersimpan.")
                    },
                    onTogglePlay = {
                        if (countInDisplayBeat > 0) {
                            countInJob?.cancel(); countInJob = null; countInDisplayBeat = 0
                            if (!metronomeRunning) metronomePlayer.stop()
                            return@AiMusicSeparatorTab
                        }
                        val sr = separationResult ?: return@AiMusicSeparatorTab
                        if (isStemPlaying) {
                            stemPlayer.stop(); isStemPlaying = false
                        } else {
                            startWithOptionalCountIn {
                                auditionPlayer.stop(); isTransportPlaying = false
                                onPauseMainPlayer()
                                stemPlayer.setLoop(loopEnabled, loopStartFrac, loopEndFrac)
                                stemPlayer.updateMix(vocalMix, musicMix, masterGain, stereoWidth, auditionMode)
                                stemPlayer.start(scope, sr) { f, p -> stemPlayhead = f; isStemPlaying = p }
                                isStemPlaying = true
                            }
                        }
                    },
                    onExportStem = { stemId, label ->
                        val sr = separationResult ?: return@AiMusicSeparatorTab
                        scope.launch {
                            val r = exportDualStemWav(context, sr, stemId, label)
                            r.onSuccess { (uri, fileName) ->
                                lastExportedAudioUri = uri
                                lastExportedAudioName = fileName
                                onMediaLibraryUpdated()
                                app?.studioHistoryRepository?.saveStemExport(
                                    sr.sourceUri, sr.sourceTitle, "2-Stem (${sr.mode.label})", label, uri, fileName, sr.durationMs, sr.processingTimeMs
                                )
                                onShowMessage("Tersimpan: $fileName")
                            }.onFailure { onShowMessage("Gagal ekspor: ${it.message}") }
                        }
                    },
                    onExportAllStems = {
                        val sr = separationResult ?: return@AiMusicSeparatorTab
                        scope.launch {
                            var ok = 0
                            listOf("vocals" to "Vokal", "music" to "Musik").forEach { (id, lbl) ->
                                exportDualStemWav(context, sr, id, lbl).onSuccess { (uri, fileName) ->
                                    ok++
                                    lastExportedAudioUri = uri
                                    lastExportedAudioName = fileName
                                    app?.studioHistoryRepository?.saveStemExport(
                                        sr.sourceUri, sr.sourceTitle, "2-Stem (${sr.mode.label})", lbl, uri, fileName, sr.durationMs, sr.processingTimeMs
                                    )
                                }
                            }
                            onMediaLibraryUpdated()
                            onShowMessage("$ok dari 2 file (Vokal & Musik) tersimpan di Music/LEMBATA_STEMS/")
                        }
                    },
                    onExportCustomMix = {
                        val sr = separationResult ?: return@AiMusicSeparatorTab
                        scope.launch(Dispatchers.Default) {
                            val frames = sr.totalFrames
                            val mix = ShortArray(frames * 2)
                            val anySolo = vocalMix.solo || musicMix.solo
                            val vOn = !vocalMix.muted && (!anySolo || vocalMix.solo)
                            val mOn = !musicMix.muted && (!anySolo || musicMix.solo)
                            val vPanL = kotlin.math.cos(((vocalMix.pan.coerceIn(-1f, 1f) + 1f) * 0.25f * kotlin.math.PI.toFloat()).toDouble()) * 1.4142
                            val vPanR = kotlin.math.sin(((vocalMix.pan.coerceIn(-1f, 1f) + 1f) * 0.25f * kotlin.math.PI.toFloat()).toDouble()) * 1.4142
                            val mPanL = kotlin.math.cos(((musicMix.pan.coerceIn(-1f, 1f) + 1f) * 0.25f * kotlin.math.PI.toFloat()).toDouble()) * 1.4142
                            val mPanR = kotlin.math.sin(((musicMix.pan.coerceIn(-1f, 1f) + 1f) * 0.25f * kotlin.math.PI.toFloat()).toDouble()) * 1.4142
                            val w = stereoWidth.toDouble()
                            for (i in 0 until frames) {
                                val idx = i * 2
                                var l = 0.0; var r = 0.0
                                if (vOn) { l += sr.vocalPcm[idx] * vocalMix.gain * vPanL; r += sr.vocalPcm[idx + 1] * vocalMix.gain * vPanR }
                                if (mOn) { l += sr.instrumentalPcm[idx] * musicMix.gain * mPanL; r += sr.instrumentalPcm[idx + 1] * musicMix.gain * mPanR }
                                val mid = (l + r) * 0.5 / 32768.0 * masterGain
                                val side = (l - r) * 0.5 / 32768.0 * masterGain * w
                                mix[idx] = AudioPcmDecoder.softLimit(mid + side)
                                mix[idx + 1] = AudioPcmDecoder.softLimit(mid - side)
                            }
                            val name = "${activeTitle.substringBeforeLast('.').take(22)}_CAMPURAN_${System.currentTimeMillis() % 10000}.wav"
                            val saved = AiMusicExportHelper.exportCustomWav(context, mix, frames, sr.sampleRate, name, exportConfig)
                            withContext(Dispatchers.Main) {
                                saved.onSuccess { (uri, fn) ->
                                    lastExportedAudioUri = uri
                                    lastExportedAudioName = fn
                                    onMediaLibraryUpdated()
                                    onShowMessage("Campuran tersimpan: $fn")
                                }.onFailure { onShowMessage("Gagal ekspor campuran: ${it.message}") }
                            }
                        }
                    },
                    metronomeBpm = metronomeBpm,
                    beatsPerBar = beatsPerBar,
                    metronomeRunning = metronomeRunning,
                    countInEnabled = countInEnabled,
                    metronomeVolume = metronomeVolume,
                    currentBeatIndex = currentBeatIndex,
                    onToggleMetronome = { toggleMetronome() },
                    onToggleCountIn = {
                        countInEnabled = !countInEnabled
                        onShowMessage(if (countInEnabled) "Hitung masuk 1-$beatsPerBar aktif." else "Hitung masuk dimatikan.")
                    },
                    onHalveBpm = {
                        val next = (metronomeBpm * 0.5f).coerceIn(40f, 240f)
                        metronomeBpm = next
                        if (metronomeRunning) { metronomePlayer.stop(); metronomeRunning = false; toggleMetronome() }
                        onShowMessage("Tempo ketukan diubah ke ${next.toInt()} BPM (½×).")
                    },
                    onDoubleBpm = {
                        val next = (metronomeBpm * 2f).coerceIn(40f, 240f)
                        metronomeBpm = next
                        if (metronomeRunning) { metronomePlayer.stop(); metronomeRunning = false; toggleMetronome() }
                        onShowMessage("Tempo ketukan diubah ke ${next.toInt()} BPM (2×).")
                    },
                    onMetronomeVolumeChange = { metronomeVolume = it },
                    onExportClickTrack = { exportClickTrackWav() },
                    onResetMixer = {
                        vocalMix = DualStemChannelMix()
                        musicMix = DualStemChannelMix()
                        masterGain = 1f
                        stereoWidth = 1f
                        auditionMode = "MIX"
                        stemPlayer.updateMix(vocalMix, musicMix, masterGain, stereoWidth, "MIX")
                        onShowMessage("Vokal & Musik direset ke 100%.")
                    },
                    hasExportedAudio = !lastExportedAudioUri.isNullOrBlank(),
                    exportedAudioLabel = lastExportedAudioName,
                    onShareLastExport = {
                        val u = lastExportedAudioUri ?: return@AiMusicSeparatorTab
                        val parsed = runCatching { Uri.parse(u) }.getOrNull() ?: return@AiMusicSeparatorTab
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "audio/wav"
                            putExtra(Intent.EXTRA_STREAM, parsed)
                            putExtra(Intent.EXTRA_TITLE, lastExportedAudioName ?: "LEMBATA Vokal & Musik")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(shareIntent, "Bagikan audio WAV"))
                        }.onFailure {
                            onShowMessage("Tidak ada aplikasi untuk membagikan audio: ${it.message}")
                        }
                    },
                    isSendingToPitch = isSendingToPitch,
                    onSendVocalToPitchCorrection = {
                        val sr = separationResult ?: return@AiMusicSeparatorTab
                        if (isSendingToPitch) return@AiMusicSeparatorTab
                        isSendingToPitch = true
                        stopAllAudio()
                        scope.launch {
                            val r = exportDualStemWav(context, sr, "vocals", "Vokal")
                            r.onSuccess { (uri, fileName) ->
                                val record = VocalTakeRecord(
                                    id = "stem_${System.currentTimeMillis()}",
                                    vocalUri = uri,
                                    vocalFileName = fileName,
                                    durationMs = sr.durationMs,
                                    modeLabel = "Vokal AI Studio"
                                )
                                VocalTakeSessionStore.upsert(context, record)
                                onMediaLibraryUpdated()
                                isSendingToPitch = false
                                onShowMessage("Vokal siap di Koreksi Nada & Harmoni Otomatis!")
                                onOpenPitchCorrection(record)
                            }.onFailure { err ->
                                isSendingToPitch = false
                                onShowMessage("Gagal menyiapkan vokal: ${err.message}")
                            }
                        }
                    }
                )

                AiMusicTab.ANALYZER -> AiMusicAnalyzerTab(
                    hasActiveTrack = activeUri.isNotBlank(),
                    activeTrackTitle = activeTitle,
                    isAnalyzing = isAnalyzing,
                    progress = analyzeProgress,
                    progressMessage = analyzeMsg,
                    analysis = analysisResult,
                    semitoneShift = semitoneShift,
                    currentPositionMs = currentPosMs,
                    sections = sections,
                    onStartAnalyze = {
                        isAnalyzing = true; analyzeProgress = 0.05f; analyzeMsg = "Memulai analisis..."
                        scope.launch {
                            val res = AiMusicAnalyzerEngine.analyzeFull(context, activeUri, activeTitle.ifBlank { "Track" }, perfTier) { p, m ->
                                analyzeProgress = p; analyzeMsg = m
                            }
                            isAnalyzing = false
                            res.onSuccess {
                                analysisResult = it
                                sections = it.sections
                                metronomeBpm = it.tempoResult.bpm.coerceIn(40f, 240f)
                                app?.studioHistoryRepository?.saveTempoProfile(
                                    mediaUri = it.uri,
                                    title = it.title,
                                    bpm = it.tempoResult.bpm,
                                    timeSignature = it.tempoResult.timeSignature,
                                    confidence = it.tempoResult.confidence,
                                    tempoStability = it.tempoResult.tempoStability,
                                    isVariableTempo = it.tempoResult.isVariableTempo,
                                    genreHint = it.tempoResult.genreHint,
                                    durationMs = it.durationMs,
                                    beatOffsetShift = 0f
                                )
                                onShowMessage("Analisis selesai: ${it.keyLabel} • ${String.format(java.util.Locale.US, "%.1f", it.tempoResult.bpm)} BPM")
                            }.onFailure { onShowMessage("Analisis gagal: ${it.message}") }
                        }
                    },
                    onJumpToMs = { ms ->
                        val frac = if (activeDurationMs > 0) (ms.toFloat() / activeDurationMs).coerceIn(0f, 0.99f) else 0f
                        seekActiveAudio(frac)
                    },
                    onToggleFavoriteSection = { id ->
                        sections = sections.map { if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it }
                    },
                    onExportCsv = {
                        val a = analysisResult ?: return@AiMusicAnalyzerTab
                        val csv = AiMusicExportHelper.buildAnalysisCsv(a)
                        val fn = "${a.title.substringBeforeLast('.').take(20)}_ANALYSIS.csv"
                        AiMusicExportHelper.saveTextFileToDocuments(context, fn, csv, "text/csv")
                            .onSuccess { onShowMessage("CSV tersimpan di Documents/LEMBATA_AI_STUDIO/$fn") }
                            .onFailure { onShowMessage("Gagal ekspor CSV: ${it.message}") }
                    },
                    onExportPdf = {
                        val a = analysisResult ?: return@AiMusicAnalyzerTab
                        scope.launch(Dispatchers.IO) {
                            val fn = "${a.title.substringBeforeLast('.').take(20)}_REPORT.pdf"
                            val saved = runCatching {
                                val bytes = ByteArrayOutputStream().use { out ->
                                    TempoBatchExportHelper.writePdf(out, listOf(a.tempoResult))
                                    out.toByteArray()
                                }
                                AiMusicExportHelper.saveBinaryFileToDocuments(
                                    context = context,
                                    fileName = fn,
                                    bytes = bytes,
                                    mimeType = "application/pdf"
                                ).getOrThrow()
                                bytes.size
                            }
                            withContext(Dispatchers.Main) {
                                saved.onSuccess { sz ->
                                    onShowMessage("PDF tersimpan (${sz / 1024} KB): Documents/LEMBATA_AI_STUDIO/$fn")
                                }.onFailure { err ->
                                    onShowMessage("Gagal ekspor PDF: ${err.message}")
                                }
                            }
                        }
                    }
                )

                AiMusicTab.PITCH_TEMPO -> AiMusicPitchTempoTab(
                    hasActiveTrack = activeUri.isNotBlank(),
                    detectedBpm = detectedBpm,
                    detectedKeyLabel = detectedKey,
                    durationMs = activeDurationMs,
                    semitoneShift = semitoneShift,
                    centsShift = centsShift,
                    preserveFormant = preserveFormant,
                    speedPercent = speedPercent,
                    compareOriginalAB = compareOriginalAB,
                    isRendering = isRenderingDsp,
                    loopEnabled = loopEnabled,
                    loopStartFrac = loopStartFrac,
                    loopEndFrac = loopEndFrac,
                    loopRepeats = loopRepeats,
                    sections = sections,
                    metronomeBpm = metronomeBpm,
                    beatsPerBar = beatsPerBar,
                    accentFirstBeat = accentFirstBeat,
                    countInEnabled = countInEnabled,
                    flashEnabled = flashEnabled,
                    metronomeSound = metronomeSound,
                    metronomeVolume = metronomeVolume,
                    metronomeRunning = metronomeRunning,
                    onSemitoneChange = { semitoneShift = it },
                    onCentsChange = { centsShift = it },
                    onPreserveFormantChange = { preserveFormant = it },
                    onSpeedPercentChange = { speedPercent = it },
                    onCompareABChange = { compareOriginalAB = it },
                    onResetPitchTempo = { semitoneShift = 0; centsShift = 0; speedPercent = 100; processedPcm = null; processedFrames = 0 },
                    onRenderPreviewPitchTempo = {
                        isRenderingDsp = true
                        scope.launch(Dispatchers.Default) {
                            val dec = ensureDecoded()
                            if (dec != null) {
                                var curPcm = dec.pcm
                                var curFrames = dec.totalFrames
                                if (semitoneShift != 0 || centsShift != 0) {
                                    curPcm = AiMusicDspEngine.pitchShiftPreserveTempo(curPcm, curFrames, semitoneShift.toFloat(), centsShift.toFloat(), preserveFormant, dec.sampleRate)
                                }
                                if (speedPercent != 100) {
                                    val stretched = AiMusicDspEngine.timeStretchPreservePitch(curPcm, curFrames, speedPercent / 100f)
                                    curPcm = stretched.first
                                    curFrames = stretched.second
                                }
                                withContext(Dispatchers.Main) {
                                    processedPcm = curPcm; processedFrames = curFrames
                                    isRenderingDsp = false; compareOriginalAB = false
                                    auditionPlayer.setLoop(loopEnabled, loopStartFrac, loopEndFrac, loopRepeats)
                                    auditionPlayer.seekToFraction(0f, curFrames)
                                    auditionPlayer.start(scope, curPcm, curFrames, dec.sampleRate) { f, p -> playheadFrac = f; isTransportPlaying = p }
                                    isTransportPlaying = true
                                    onShowMessage("Pitch/Tempo diterapkan!")
                                }
                            } else {
                                withContext(Dispatchers.Main) { isRenderingDsp = false; onShowMessage("Gagal memuat audio.") }
                            }
                        }
                    },
                    onExportPitchTempo = {
                        val pcm = processedPcm ?: decodedTrack?.pcm ?: return@AiMusicPitchTempoTab
                        val frames = if (processedPcm != null) processedFrames else (decodedTrack?.totalFrames ?: 0)
                        scope.launch(Dispatchers.IO) {
                            val name = "${activeTitle.substringBeforeLast('.').take(18)}_P${semitoneShift}_S${speedPercent}.wav"
                            val saved = AiMusicExportHelper.exportCustomWav(context, pcm, frames, STUDIO_SAMPLE_RATE, name, exportConfig)
                            withContext(Dispatchers.Main) {
                                saved.onSuccess { (_, fn) -> onMediaLibraryUpdated(); onShowMessage("Tersimpan: $fn") }
                                    .onFailure { onShowMessage("Gagal ekspor: ${it.message}") }
                            }
                        }
                    },
                    onLoopChange = { en, st, ed, rep ->
                        loopEnabled = en; loopStartFrac = st; loopEndFrac = ed; loopRepeats = rep
                        auditionPlayer.setLoop(en, st, ed, rep)
                        stemPlayer.setLoop(en, st, ed)
                    },
                    onSelectSectionLoop = { sec ->
                        if (activeDurationMs > 0) {
                            val st = (sec.startMs.toFloat() / activeDurationMs).coerceIn(0f, 0.96f)
                            val ed = (sec.endMs.toFloat() / activeDurationMs).coerceIn(st + 0.02f, 1f)
                            loopEnabled = true; loopStartFrac = st; loopEndFrac = ed
                            auditionPlayer.setLoop(true, st, ed, loopRepeats)
                            stemPlayer.setLoop(true, st, ed)
                            seekActiveAudio(st)
                            onShowMessage("Loop diset ke ${sec.name}")
                        }
                    },
                    onMetronomeBpmChange = { metronomeBpm = it },
                    onBeatsPerBarChange = { beatsPerBar = it },
                    onAccentChange = { accentFirstBeat = it },
                    onCountInChange = { countInEnabled = it },
                    onFlashChange = { flashEnabled = it },
                    onSoundChange = { metronomeSound = it },
                    onMetronomeVolumeChange = { metronomeVolume = it },
                    onToggleMetronome = { toggleMetronome() },
                    onExportClickTrack = { exportClickTrackWav() }
                )

                AiMusicTab.LYRICS -> AiMusicLyricsTab(
                    trackTitle = activeTitle,
                    lyrics = lyrics,
                    currentPositionMs = currentPosMs,
                    onAddLine = { text, singer, ms ->
                        val next = lyrics + LyricLine(System.currentTimeMillis(), ms, ms + 3500L, text, singer)
                        lyrics = next
                        if (activeUri.isNotBlank()) AiMusicStudioStore.saveLyrics(context, activeUri, next)
                    },
                    onStampLineNow = { id ->
                        val next = lyrics.map { if (it.id == id) it.copy(startMs = currentPosMs, endMs = currentPosMs + 3500L) else it }
                        lyrics = next
                        if (activeUri.isNotBlank()) AiMusicStudioStore.saveLyrics(context, activeUri, next)
                    },
                    onDeleteLine = { id ->
                        val next = lyrics.filterNot { it.id == id }
                        lyrics = next
                        if (activeUri.isNotBlank()) AiMusicStudioStore.saveLyrics(context, activeUri, next)
                    },
                    onJumpToMs = { ms ->
                        val f = if (activeDurationMs > 0) (ms.toFloat() / activeDurationMs).coerceIn(0f, 0.99f) else 0f
                        seekActiveAudio(f)
                    },
                    onImportLyrics = { lyricsImportLauncher.launch(arrayOf("text/*", "application/x-subrip", "*/*")) },
                    onExportTxt = {
                        val txt = AiMusicExportHelper.buildTxtLyrics(lyrics, activeTitle)
                        val fn = "${activeTitle.substringBeforeLast('.').ifBlank { "LYRICS" }.take(20)}.txt"
                        AiMusicExportHelper.saveTextFileToDocuments(context, fn, txt, "text/plain")
                            .onSuccess { onShowMessage("TXT tersimpan: Documents/LEMBATA_AI_STUDIO/$fn") }
                            .onFailure { onShowMessage("Gagal ekspor TXT: ${it.message}") }
                    },
                    onExportSrt = {
                        val srt = AiMusicExportHelper.buildSrtLyrics(lyrics)
                        val fn = "${activeTitle.substringBeforeLast('.').ifBlank { "LYRICS" }.take(20)}.srt"
                        AiMusicExportHelper.saveTextFileToDocuments(context, fn, srt, "application/x-subrip")
                            .onSuccess { onShowMessage("SRT tersimpan: Documents/LEMBATA_AI_STUDIO/$fn") }
                            .onFailure { onShowMessage("Gagal ekspor SRT: ${it.message}") }
                    },
                    chords = analysisResult?.chords ?: emptyList(),
                    semitoneShift = semitoneShift
                )

                AiMusicTab.EDITOR_FX -> AiMusicEditorEnhanceTab(
                    hasActiveTrack = activeUri.isNotBlank(),
                    waveform = decodedTrack?.waveform ?: analysisResult?.waveform ?: FloatArray(0),
                    durationMs = activeDurationMs,
                    playheadFraction = playheadFrac,
                    editState = editState,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    enhanceParams = enhanceParams,
                    isProcessing = isRenderingDsp,
                    onUpdateEdit = { pushEdit(it) },
                    onUndo = {
                        if (undoStack.isNotEmpty()) {
                            redoStack.add(editState)
                            editState = undoStack.removeAt(undoStack.lastIndex)
                        }
                    },
                    onRedo = {
                        if (redoStack.isNotEmpty()) {
                            undoStack.add(editState)
                            editState = redoStack.removeAt(redoStack.lastIndex)
                        }
                    },
                    onAddMarker = {
                        pushEdit(editState.copy(markersMs = (editState.markersMs + currentPosMs).distinct().sorted()))
                        onShowMessage("Marker ditambahkan di ${formatStudioTimecode(currentPosMs)}")
                    },
                    onUpdateEnhance = { enhanceParams = it },
                    onApplyAndPreview = {
                        isRenderingDsp = true
                        scope.launch(Dispatchers.Default) {
                            val dec = ensureDecoded()
                            if (dec != null) {
                                val (edited, frames) = AiMusicDspEngine.applyAudioEdits(dec.pcm, dec.totalFrames, editState, dec.sampleRate)
                                val enhanced = AiMusicDspEngine.enhanceAudio(edited, frames, enhanceParams, dec.sampleRate)
                                withContext(Dispatchers.Main) {
                                    processedPcm = enhanced; processedFrames = frames
                                    isRenderingDsp = false; compareOriginalAB = false
                                    auditionPlayer.seekToFraction(0f, frames)
                                    auditionPlayer.start(scope, enhanced, frames, dec.sampleRate) { f, p -> playheadFrac = f; isTransportPlaying = p }
                                    isTransportPlaying = true
                                    onShowMessage("Edit & peningkatan audio diterapkan!")
                                }
                            } else {
                                withContext(Dispatchers.Main) { isRenderingDsp = false; onShowMessage("Gagal memuat audio.") }
                            }
                        }
                    },
                    onExportEdited = {
                        val pcm = processedPcm ?: decodedTrack?.pcm ?: return@AiMusicEditorEnhanceTab
                        val frames = if (processedPcm != null) processedFrames else (decodedTrack?.totalFrames ?: 0)
                        scope.launch(Dispatchers.IO) {
                            val fn = "${activeTitle.substringBeforeLast('.').take(18)}_EDITED_${System.currentTimeMillis() % 10000}.wav"
                            val saved = AiMusicExportHelper.exportCustomWav(context, pcm, frames, STUDIO_SAMPLE_RATE, fn, exportConfig)
                            withContext(Dispatchers.Main) {
                                saved.onSuccess { (_, name) -> onMediaLibraryUpdated(); onShowMessage("Hasil edit tersimpan: $name") }
                                    .onFailure { onShowMessage("Gagal ekspor: ${it.message}") }
                            }
                        }
                    },
                    onOpenVoiceRecorder = {
                        stopAllAudio()
                        onOpenVoiceRecorder()
                    }
                )

                AiMusicTab.PRACTICE -> AiMusicPracticeTab(
                    activeTrackTitle = activeTitle,
                    activeTrackUri = activeUri,
                    detectedBpm = detectedBpm,
                    detectedKeyLabel = detectedKey,
                    semitoneShift = semitoneShift,
                    speedPercent = speedPercent,
                    practiceLogs = practiceLogs,
                    setlist = setlist,
                    onSavePracticeLog = { label, sec, bpm ->
                        practiceLogs = AiMusicStudioStore.addPracticeLog(context, PracticeLogEntry(UUID.randomUUID().toString(), label, sec, bpm))
                        onShowMessage("Sesi latihan tersimpan!")
                    },
                    onAddCurrentToSetlist = {
                        val updated = setlist + SetlistItem(UUID.randomUUID().toString(), activeTitle.ifBlank { "Lagu" }, activeUri, detectedBpm, detectedKey, semitoneShift, speedPercent)
                        setlist = updated
                        AiMusicStudioStore.saveSetlist(context, updated)
                        onShowMessage("Ditambahkan ke Setlist!")
                    },
                    onRemoveSetlistItem = { id ->
                        val updated = setlist.filterNot { it.id == id }
                        setlist = updated
                        AiMusicStudioStore.saveSetlist(context, updated)
                    },
                    onLaunchLiveMode = { showLiveMode = true },
                    onShowMessage = onShowMessage,
                    onMoveSetlistItem = { from, to ->
                        if (from in setlist.indices && to in setlist.indices && from != to) {
                            val mutable = setlist.toMutableList()
                            val moved = mutable.removeAt(from)
                            mutable.add(to, moved)
                            setlist = mutable
                            AiMusicStudioStore.saveSetlist(context, mutable)
                        }
                    },
                    onLoadSetlistItem = { item ->
                        selectTrack(item.uri, item.title)
                        metronomeBpm = item.bpm
                        semitoneShift = item.semitoneShift
                        speedPercent = item.speedPercent
                        activeTab = AiMusicTab.SEPARATOR
                        onShowMessage("Memuat dari Setlist: ${item.title}")
                    }
                )

                AiMusicTab.PROJECTS -> AiMusicProjectsTab(
                    projects = projects,
                    hasActiveTrack = activeUri.isNotBlank(),
                    exportConfig = exportConfig,
                    perfTier = perfTier,
                    deviceReport = deviceReport,
                    onSaveCurrentProject = { title, folder ->
                        val p = AiStudioProject(
                            id = UUID.randomUUID().toString(),
                            title = title.ifBlank { activeTitle.ifBlank { "Proyek Baru" } },
                            sourceUri = activeUri,
                            sourceTitle = activeTitle,
                            folder = folder,
                            bpm = detectedBpm,
                            keyLabel = detectedKey,
                            durationMs = activeDurationMs,
                            semitoneShift = semitoneShift,
                            centsShift = centsShift,
                            speedPercent = speedPercent
                        )
                        projects = AiMusicStudioStore.upsertProject(context, p)
                        onShowMessage("Proyek '${p.title}' tersimpan secara lokal.")
                    },
                    onOpenProject = { p ->
                        selectTrack(p.sourceUri, p.sourceTitle, p.durationMs)
                        semitoneShift = p.semitoneShift
                        centsShift = p.centsShift
                        speedPercent = p.speedPercent
                        if (p.bpm > 0f) metronomeBpm = p.bpm
                        activeTab = AiMusicTab.SEPARATOR
                        onShowMessage("Proyek dibuka: ${p.title}")
                    },
                    onToggleFavorite = { p ->
                        projects = AiMusicStudioStore.upsertProject(context, p.copy(isFavorite = !p.isFavorite))
                    },
                    onDuplicateProject = { id ->
                        projects = AiMusicStudioStore.duplicateProject(context, id)
                    },
                    onDeleteProject = { id ->
                        projects = AiMusicStudioStore.deleteProject(context, id)
                    },
                    onExportConfigChange = { exportConfig = it },
                    onPerfTierChange = { perfTier = it; onShowMessage("Mode performa diubah ke ${it.label}") },
                    activeSnapshotHint = if (activeUri.isNotBlank()) "${detectedBpm.toInt()} BPM • $detectedKey • Geser $semitoneShift st • $speedPercent%" else ""
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        // Sticky Bottom Transport & Tool Deck
        MoisesBottomDeck(
            activeTab = activeTab,
            isPlaying = if (separationResult != null) isStemPlaying else isTransportPlaying,
            metronomeBpm = metronomeBpm,
            metronomeRunning = metronomeRunning,
            countInEnabled = countInEnabled,
            beatsPerBar = beatsPerBar,
            loopEnabled = loopEnabled,
            semitoneShift = semitoneShift,
            speedPercent = speedPercent,
            onTogglePlay = {
                if (countInDisplayBeat > 0) {
                    countInJob?.cancel(); countInJob = null; countInDisplayBeat = 0
                    if (!metronomeRunning) metronomePlayer.stop()
                    return@MoisesBottomDeck
                }
                val sr = separationResult
                if (sr != null) {
                    if (isStemPlaying) {
                        stemPlayer.stop(); isStemPlaying = false
                    } else {
                        startWithOptionalCountIn {
                            auditionPlayer.stop(); isTransportPlaying = false
                            onPauseMainPlayer()
                            stemPlayer.setLoop(loopEnabled, loopStartFrac, loopEndFrac)
                            stemPlayer.updateMix(vocalMix, musicMix, masterGain, stereoWidth, auditionMode)
                            stemPlayer.start(scope, sr) { f, p -> stemPlayhead = f; isStemPlaying = p }
                            isStemPlaying = true
                        }
                    }
                } else if (isTransportPlaying) {
                    toggleMainTransport()
                } else {
                    startWithOptionalCountIn { toggleMainTransport() }
                }
            },
            onToggleMetronome = { toggleMetronome() },
            onToggleCountIn = {
                countInEnabled = !countInEnabled
                onShowMessage(if (countInEnabled) "Hitung masuk 1-$beatsPerBar aktif." else "Hitung masuk dimatikan.")
            },
            onToggleLoop = {
                val next = !loopEnabled
                loopEnabled = next
                if (next && loopEndFrac - loopStartFrac < 0.02f) {
                    loopStartFrac = 0f
                    loopEndFrac = 1f
                }
                auditionPlayer.setLoop(next, loopStartFrac, loopEndFrac, loopRepeats)
                stemPlayer.setLoop(next, loopStartFrac, loopEndFrac)
                onShowMessage(if (next) "Ulang A-B diaktifkan." else "Ulang A-B dimatikan.")
            },
            onShiftSemitone = { delta ->
                semitoneShift = (semitoneShift + delta).coerceIn(-12, 12)
                onShowMessage("Kunci digeser ke ${if (semitoneShift > 0) "+$semitoneShift" else "$semitoneShift"} semitone (ketuk Tempo untuk render)")
            },
            onResetSemitone = {
                semitoneShift = 0
                onShowMessage("Kunci direset ke nada asli (0).")
            },
            onJumpTempo = { activeTab = AiMusicTab.PITCH_TEMPO },
            onOpenLiveMode = { showLiveMode = true },
            onSelectTab = { activeTab = it }
        )
    }
}
