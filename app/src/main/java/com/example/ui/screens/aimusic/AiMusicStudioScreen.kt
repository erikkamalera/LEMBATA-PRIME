package com.example.ui.screens.aimusic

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
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.example.media.BackingTrackPreset
import com.example.media.CustomBackingPreset
import com.example.media.DecodedAudioTrack
import com.example.media.DevicePerformanceEngine
import com.example.media.LyricLine
import com.example.media.MetronomeSound
import com.example.media.PracticeLogEntry
import com.example.media.QuadSeparationResult
import com.example.media.QuadStemAuditionPlayer
import com.example.media.QuadStemChannelMix
import com.example.media.STUDIO_SAMPLE_RATE
import com.example.media.SetlistItem
import com.example.media.SongSection
import com.example.media.StudioPerfTier
import com.example.media.TempoBatchExportHelper
import com.example.media.exportSingleStemWav
import com.example.media.formatStudioTimecode
import com.example.media.separate4StemOnDevice
import kotlinx.coroutines.Dispatchers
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
    onMediaLibraryUpdated: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val app = remember(context) { context.applicationContext as? LembataPrimeApp }
    val deviceReport = remember(context) { DevicePerformanceEngine.inspect(context) }

    var activeTab by remember { mutableStateOf(AiMusicTab.SEPARATOR) }
    var showLiveMode by remember { mutableStateOf(false) }
    var showTrackPicker by remember { mutableStateOf(false) }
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
    val stemPlayer = remember { QuadStemAuditionPlayer() }
    val metronomePlayer = remember { AiMusicAuditionPlayer() }

    // Separator state
    var isSeparating by remember { mutableStateOf(false) }
    var sepProgress by remember { mutableFloatStateOf(0f) }
    var sepMessage by remember { mutableStateOf("") }
    var sepError by remember { mutableStateOf<String?>(null) }
    var quadResult by remember { mutableStateOf<QuadSeparationResult?>(null) }
    var vocalsMix by remember { mutableStateOf(QuadStemChannelMix()) }
    var drumsMix by remember { mutableStateOf(QuadStemChannelMix()) }
    var bassMix by remember { mutableStateOf(QuadStemChannelMix()) }
    var otherMix by remember { mutableStateOf(QuadStemChannelMix()) }
    var masterGain by remember { mutableFloatStateOf(1f) }
    var stereoWidth by remember { mutableFloatStateOf(1f) }
    var auditionMode by remember { mutableStateOf("MIX") }
    var isStemPlaying by remember { mutableStateOf(false) }
    var stemPlayhead by remember { mutableFloatStateOf(0f) }
    var isolationStrength by remember { mutableFloatStateOf(0.84f) }
    var vocalCleaner by remember { mutableFloatStateOf(0.15f) }
    var vocalDeReverb by remember { mutableFloatStateOf(0.1f) }
    var vocalEnhance by remember { mutableFloatStateOf(0.2f) }
    var customPresets by remember { mutableStateOf(AiMusicStudioStore.loadBackingPresets(context)) }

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
    val activeDurationMs = decodedTrack?.durationMs ?: analysisResult?.durationMs ?: lastDurationMs
    val currentPosMs = (playheadFrac * activeDurationMs).toLong()
    val detectedBpm = analysisResult?.tempoResult?.bpm ?: metronomeBpm
    val detectedKey = analysisResult?.keyLabel ?: "-"

    fun stopAllAudio() {
        auditionPlayer.stop(); isTransportPlaying = false
        stemPlayer.stop(); isStemPlaying = false
        metronomePlayer.stop(); metronomeRunning = false
    }

    DisposableEffect(Unit) {
        onDispose { stopAllAudio() }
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
        stopAllAudio()
        activeUri = uri
        activeTitle = title
        lastDurationMs = durMs
        decodedTrack = null
        processedPcm = null
        processedFrames = 0
        quadResult = null
        analysisResult = null
        sections = emptyList()
        playheadFrac = 0f
        editState = AudioEditState()
        undoStack.clear(); redoStack.clear()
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
            val useOrig = compareOriginalAB || processedPcm == null
            val pcm = if (useOrig) dec.pcm else processedPcm!!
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
            hasStems = quadResult != null,
            vocalsMix = vocalsMix,
            drumsMix = drumsMix,
            bassMix = bassMix,
            otherMix = otherMix,
            isPlaying = if (quadResult != null) isStemPlaying else isTransportPlaying,
            metronomeRunning = metronomeRunning,
            setlist = setlist,
            onTogglePlay = {
                val qr = quadResult
                if (qr != null) {
                    if (isStemPlaying) {
                        stemPlayer.stop(); isStemPlaying = false
                    } else {
                        onPauseMainPlayer()
                        stemPlayer.updateMix(vocalsMix, drumsMix, bassMix, otherMix, masterGain, "MIX")
                        stemPlayer.start(scope, qr) { f, p -> stemPlayhead = f; isStemPlaying = p }
                        isStemPlaying = true
                    }
                } else toggleMainTransport()
            },
            onToggleMetronome = { toggleMetronome() },
            onUpdateStemMix = { v, d, b, o ->
                vocalsMix = v; drumsMix = d; bassMix = b; otherMix = o
                stemPlayer.updateMix(v, d, b, o, masterGain, "MIX")
            },
            onSelectSetlistItem = { item ->
                selectTrack(item.uri, item.title)
                metronomeBpm = item.bpm
                semitoneShift = item.semitoneShift
                speedPercent = item.speedPercent
                onShowMessage("Memuat dari Setlist: ${item.title}")
            },
            onBack = { showLiveMode = false }
        )
        return
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AiStudioColors.BgTop, AiStudioColors.BgMid, AiStudioColors.BgBottom)))
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("ai_music_studio_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("AI Music Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = Color.White)
                Text("Hybrid On-Device DSP • Mode ${perfTier.label}", fontSize = 11.sp, color = AiStudioColors.Gold)
            }
            IconButton(onClick = { showLiveMode = true }, modifier = Modifier.testTag("ai_open_live_mode_icon")) {
                Icon(Icons.Default.LiveTv, contentDescription = "Live Performance Mode", tint = AiStudioColors.Cyan)
            }
        }

        // Active track bar + Import / Pick buttons
        Surface(
            color = Color(0xFF0A1448),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .border(1.dp, AiStudioColors.Cyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = { toggleMainTransport() }, modifier = Modifier.testTag("ai_mini_play_btn")) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(AiStudioColors.Cyan),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(if (isTransportPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play/Pause", tint = Color(0xFF040720))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        activeTitle.ifBlank { "Belum ada lagu dipilih" },
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${formatStudioTimecode(currentPosMs)} / ${formatStudioTimecode(activeDurationMs)} • ${detectedKey}",
                        color = AiStudioColors.Cyan,
                        fontSize = 11.sp
                    )
                }
                IconButton(onClick = { showTrackPicker = true }, modifier = Modifier.testTag("ai_pick_track_btn")) {
                    Icon(Icons.Default.LibraryMusic, contentDescription = "Pilih dari Koleksi", tint = AiStudioColors.Gold)
                }
                IconButton(
                    onClick = { audioImportLauncher.launch(arrayOf("audio/*", "video/mp4", "video/quicktime")) },
                    modifier = Modifier.testTag("ai_import_audio_btn")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = "Impor Audio/Video", tint = AiStudioColors.Green)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Scrollable Module Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiMusicTab.entries.forEach { tab ->
                StudioPillButton(
                    text = tab.shortTitle,
                    selected = activeTab == tab,
                    accent = when (tab) {
                        AiMusicTab.SEPARATOR -> AiStudioColors.Magenta
                        AiMusicTab.ANALYZER -> AiStudioColors.Cyan
                        AiMusicTab.PITCH_TEMPO -> AiStudioColors.Gold
                        AiMusicTab.LYRICS -> AiStudioColors.Green
                        AiMusicTab.EDITOR_FX -> AiStudioColors.Blue
                        AiMusicTab.PRACTICE -> AiStudioColors.Amber
                        AiMusicTab.PROJECTS -> AiStudioColors.Cyan
                    },
                    testTag = "ai_tab_${tab.name.lowercase()}",
                    onClick = { activeTab = tab }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Tab Body
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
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
                    quadResult = quadResult,
                    vocalsMix = vocalsMix,
                    drumsMix = drumsMix,
                    bassMix = bassMix,
                    otherMix = otherMix,
                    masterGain = masterGain,
                    stereoWidth = stereoWidth,
                    auditionMode = auditionMode,
                    isPlaying = isStemPlaying,
                    playheadFraction = stemPlayhead,
                    isolationStrength = isolationStrength,
                    vocalCleaner = vocalCleaner,
                    vocalDeReverb = vocalDeReverb,
                    vocalEnhance = vocalEnhance,
                    customPresets = customPresets,
                    onIsolationChange = { isolationStrength = it },
                    onCleanerChange = { vocalCleaner = it },
                    onDeReverbChange = { vocalDeReverb = it },
                    onEnhanceChange = { vocalEnhance = it },
                    onStartSeparate = {
                        onPauseMainPlayer()
                        stopAllAudio()
                        isSeparating = true; sepError = null; sepProgress = 0.02f; sepMessage = "Memulai pemisahan 4-stem..."
                        scope.launch {
                            val res = separate4StemOnDevice(
                                context = context,
                                uriString = activeUri,
                                title = activeTitle.ifBlank { "TRACK" },
                                isolationStrength = isolationStrength,
                                vocalCleaner = vocalCleaner,
                                vocalDeReverb = vocalDeReverb,
                                vocalEnhance = vocalEnhance,
                                onProgress = { p, m -> sepProgress = p; sepMessage = m }
                            )
                            isSeparating = false
                            res.onSuccess {
                                quadResult = it
                                onShowMessage("4 stem berhasil dipisahkan (${it.processingTimeMs / 1000.0}d)!")
                            }.onFailure {
                                sepError = it.message ?: "Gagal memisahkan audio"
                            }
                        }
                    },
                    onUpdateMix = { v, d, b, o, m, w, mode ->
                        vocalsMix = v; drumsMix = d; bassMix = b; otherMix = o
                        masterGain = m; stereoWidth = w; auditionMode = mode
                        stemPlayer.updateMix(v, d, b, o, m, mode)
                    },
                    onApplyPreset = { preset ->
                        vocalsMix = vocalsMix.copy(gain = preset.vocalsGain, muted = preset.vocalsGain == 0f, solo = false)
                        drumsMix = drumsMix.copy(gain = preset.drumsGain, muted = preset.drumsGain == 0f, solo = false)
                        bassMix = bassMix.copy(gain = preset.bassGain, muted = preset.bassGain == 0f, solo = false)
                        otherMix = otherMix.copy(gain = preset.otherGain, muted = preset.otherGain == 0f, solo = false)
                        auditionMode = "MIX"
                        stemPlayer.updateMix(vocalsMix, drumsMix, bassMix, otherMix, masterGain, "MIX")
                        onShowMessage("Preset backing track diterapkan: ${preset.label}")
                    },
                    onApplyCustomPreset = { cp ->
                        vocalsMix = vocalsMix.copy(gain = cp.vocalsGain, muted = cp.vocalsGain == 0f, solo = false)
                        drumsMix = drumsMix.copy(gain = cp.drumsGain, muted = cp.drumsGain == 0f, solo = false)
                        bassMix = bassMix.copy(gain = cp.bassGain, muted = cp.bassGain == 0f, solo = false)
                        otherMix = otherMix.copy(gain = cp.otherGain, muted = cp.otherGain == 0f, solo = false)
                        auditionMode = "MIX"
                        stemPlayer.updateMix(vocalsMix, drumsMix, bassMix, otherMix, masterGain, "MIX")
                    },
                    onSaveCustomPreset = { name ->
                        val p = CustomBackingPreset(UUID.randomUUID().toString(), name, vocalsMix.gain, drumsMix.gain, bassMix.gain, otherMix.gain)
                        customPresets = AiMusicStudioStore.saveBackingPreset(context, p)
                        onShowMessage("Preset backing '$name' tersimpan.")
                    },
                    onTogglePlay = {
                        val qr = quadResult ?: return@AiMusicSeparatorTab
                        if (isStemPlaying) {
                            stemPlayer.stop(); isStemPlaying = false
                        } else {
                            auditionPlayer.stop(); isTransportPlaying = false
                            onPauseMainPlayer()
                            stemPlayer.updateMix(vocalsMix, drumsMix, bassMix, otherMix, masterGain, auditionMode)
                            stemPlayer.start(scope, qr) { f, p -> stemPlayhead = f; isStemPlaying = p }
                            isStemPlaying = true
                        }
                    },
                    onExportStem = { stemId, label ->
                        val qr = quadResult ?: return@AiMusicSeparatorTab
                        scope.launch {
                            val r = exportSingleStemWav(context, qr, stemId, label)
                            r.onSuccess { (uri, fileName) ->
                                onMediaLibraryUpdated()
                                app?.studioHistoryRepository?.saveStemExport(qr.sourceUri, qr.sourceTitle, "4-Stem DSP", label, uri, fileName, qr.durationMs, qr.processingTimeMs)
                                onShowMessage("Tersimpan: $fileName")
                            }.onFailure { onShowMessage("Gagal ekspor: ${it.message}") }
                        }
                    },
                    onExportAllStems = {
                        val qr = quadResult ?: return@AiMusicSeparatorTab
                        scope.launch {
                            var ok = 0
                            listOf("vocals" to "Vocal", "drums" to "Drums", "bass" to "Bass", "other" to "Other").forEach { (id, lbl) ->
                                exportSingleStemWav(context, qr, id, lbl).onSuccess { ok++ }
                            }
                            onMediaLibraryUpdated()
                            onShowMessage("$ok dari 4 stem tersimpan di Music/LEMBATA_STEMS/")
                        }
                    },
                    onExportCustomMix = {
                        val qr = quadResult ?: return@AiMusicSeparatorTab
                        scope.launch(Dispatchers.Default) {
                            val frames = qr.totalFrames
                            val mix = ShortArray(frames * 2)
                            val anySolo = vocalsMix.solo || drumsMix.solo || bassMix.solo || otherMix.solo
                            val vOn = !vocalsMix.muted && (!anySolo || vocalsMix.solo)
                            val dOn = !drumsMix.muted && (!anySolo || drumsMix.solo)
                            val bOn = !bassMix.muted && (!anySolo || bassMix.solo)
                            val oOn = !otherMix.muted && (!anySolo || otherMix.solo)
                            val w = stereoWidth.toDouble()
                            for (i in 0 until frames) {
                                val idx = i * 2
                                var l = 0.0; var r = 0.0
                                if (vOn) { l += qr.vocalsPcm[idx] * vocalsMix.gain; r += qr.vocalsPcm[idx + 1] * vocalsMix.gain }
                                if (dOn) { l += qr.drumsPcm[idx] * drumsMix.gain; r += qr.drumsPcm[idx + 1] * drumsMix.gain }
                                if (bOn) { l += qr.bassPcm[idx] * bassMix.gain; r += qr.bassPcm[idx + 1] * bassMix.gain }
                                if (oOn) { l += qr.otherPcm[idx] * otherMix.gain; r += qr.otherPcm[idx + 1] * otherMix.gain }
                                val mid = (l + r) * 0.5 / 32768.0 * masterGain
                                val side = (l - r) * 0.5 / 32768.0 * masterGain * w
                                mix[idx] = AudioPcmDecoder.softLimit(mid + side)
                                mix[idx + 1] = AudioPcmDecoder.softLimit(mid - side)
                            }
                            val name = "${activeTitle.substringBeforeLast('.').take(20)}_CUSTOM_MIX_${System.currentTimeMillis() % 10000}.wav"
                            val saved = AiMusicExportHelper.exportCustomWav(context, mix, frames, qr.sampleRate, name, exportConfig)
                            withContext(Dispatchers.Main) {
                                saved.onSuccess { (_, fn) ->
                                    onMediaLibraryUpdated()
                                    onShowMessage("Custom mix tersimpan: $fn")
                                }.onFailure { onShowMessage("Gagal ekspor mix: ${it.message}") }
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
                                onShowMessage("Analisis selesai: ${it.keyLabel} • ${String.format("%.1f", it.tempoResult.bpm)} BPM")
                            }.onFailure { onShowMessage("Analisis gagal: ${it.message}") }
                        }
                    },
                    onJumpToMs = { ms ->
                        val frac = if (activeDurationMs > 0) (ms.toFloat() / activeDurationMs).coerceIn(0f, 0.99f) else 0f
                        playheadFrac = frac
                        decodedTrack?.let { auditionPlayer.seekToFraction(frac, it.totalFrames) }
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
                            val bytes = ByteArrayOutputStream().use { out ->
                                TempoBatchExportHelper.writePdf(out, listOf(a.tempoResult))
                                out.toByteArray()
                            }
                            withContext(Dispatchers.Main) {
                                val fn = "${a.title.substringBeforeLast('.').take(20)}_REPORT.pdf"
                                onShowMessage("Laporan PDF siap (${bytes.size / 1024} KB). Gunakan CSV untuk berbagi cepat.")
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
                    },
                    onSelectSectionLoop = { sec ->
                        if (activeDurationMs > 0) {
                            val st = (sec.startMs.toFloat() / activeDurationMs).coerceIn(0f, 0.96f)
                            val ed = (sec.endMs.toFloat() / activeDurationMs).coerceIn(st + 0.02f, 1f)
                            loopEnabled = true; loopStartFrac = st; loopEndFrac = ed
                            auditionPlayer.setLoop(true, st, ed, loopRepeats)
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
                    onExportClickTrack = {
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
                        playheadFrac = f
                        decodedTrack?.let { auditionPlayer.seekToFraction(f, it.totalFrames) }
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
                    }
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
                                    onShowMessage("Edit & Enhancement diterapkan!")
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
                    onShowMessage = onShowMessage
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
                    onPerfTierChange = { perfTier = it; onShowMessage("Mode performa diubah ke ${it.label}") }
                )
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    if (showTrackPicker) {
        AlertDialog(
            onDismissRequest = { showTrackPicker = false },
            containerColor = Color(0xFF0A1448),
            title = { Text("Pilih Audio dari Koleksi", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                if (audioTracks.isEmpty()) {
                    Text("Belum ada audio di koleksi. Gunakan tombol Impor di kanan atas.", color = Color.White.copy(alpha = 0.75f))
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(audioTracks, key = { it.uri }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectTrack(item.uri, item.displayName, item.durationMs)
                                        showTrackPicker = false
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.AudioFile, contentDescription = null, tint = AiStudioColors.Cyan)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.displayName, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(formatStudioTimecode(item.durationMs), color = AiStudioColors.Cyan, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTrackPicker = false }) { Text("Tutup", color = AiStudioColors.Gold) }
            }
        )
    }
}
