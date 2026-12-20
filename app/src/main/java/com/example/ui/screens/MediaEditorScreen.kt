package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.core.database.MediaItemEntity
import com.example.core.database.MediaType
import com.example.media.EditorAudioTrackState
import com.example.media.EditorClip
import com.example.media.EditorPipOverlay
import com.example.media.EditorSpeedCurve
import com.example.media.EditorStickerOverlay
import com.example.media.EditorTextOverlay
import com.example.media.MediaEditorEngine
import com.example.media.StudioDraftSummary
import com.example.media.StudioEditorProjectStore
import com.example.media.StudioProjectState
import com.example.media.StudioToolTab
import com.example.media.evaluateSpeedCurve
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

private val StudioHeaderBg = Color(0xFF0A0F18)
private val StudioCyan = Color(0xFF00B4D8)
private val StudioGold = Color(0xFFFFC857)

@Composable
fun MediaEditorScreen(
    videos: List<MediaItemEntity>,
    audios: List<MediaItemEntity>,
    initialMode: String = "TRIM_VIDEO",
    initialMedia: MediaItemEntity? = null,
    onBack: () -> Unit,
    onPauseMainPlayer: () -> Unit,
    onMediaSaved: (uri: String, fileName: String, isVideo: Boolean) -> Unit,
    onPlayResult: (uri: String, fileName: String, isVideo: Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler { onBack() }

    // Initial project state seeded from passed media or first local video
    var project by remember {
        val initialClip = when {
            initialMedia != null && initialMedia.mimeType.startsWith("video/", true) -> EditorClip(
                uri = initialMedia.uri,
                name = initialMedia.displayName,
                isVideo = true,
                originalDurationMs = initialMedia.durationMs.coerceAtLeast(1000L),
                trimStartMs = 0L,
                trimEndMs = initialMedia.durationMs.coerceAtLeast(1000L)
            )
            videos.isNotEmpty() -> {
                val v = videos.first()
                EditorClip(
                    uri = v.uri,
                    name = v.displayName,
                    isVideo = true,
                    originalDurationMs = v.durationMs.coerceAtLeast(1000L),
                    trimStartMs = 0L,
                    trimEndMs = v.durationMs.coerceAtLeast(1000L)
                )
            }
            else -> null
        }
        val initialAudio = if (initialMedia != null && initialMedia.mimeType.startsWith("audio/", true)) {
            EditorAudioTrackState(
                uri = initialMedia.uri,
                name = initialMedia.displayName,
                artist = initialMedia.artist,
                originalDurationMs = initialMedia.durationMs.coerceAtLeast(1000L),
                trimStartMs = 0L,
                trimEndMs = initialMedia.durationMs.coerceAtLeast(1000L)
            )
        } else null

        mutableStateOf(
            StudioProjectState(
                title = initialMedia?.displayName?.substringBeforeLast('.')?.take(22) ?: "Lembata Studio",
                clips = listOfNotNull(initialClip),
                audioTrack = initialAudio
            )
        )
    }

    var undoStack by remember { mutableStateOf<List<StudioProjectState>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<StudioProjectState>>(emptyList()) }

    fun mutateProject(recordHistory: Boolean = true, transform: (StudioProjectState) -> StudioProjectState) {
        val next = transform(project)
        if (next != project) {
            if (recordHistory) {
                undoStack = (undoStack + project).takeLast(25)
                redoStack = emptyList()
            }
            project = next
        }
    }

    var selectedTab by remember {
        mutableStateOf(
            when (initialMode) {
                "TRIM_AUDIO", "MERGE_AUDIO" -> StudioToolTab.AUDIO
                else -> StudioToolTab.EDIT
            }
        )
    }

    var isPlaying by remember { mutableStateOf(false) }
    var clipPositionMs by remember { mutableLongStateOf(0L) }
    var gridMode by remember { mutableStateOf(com.example.media.EditorGridOverlay.OFF) }
    var compareOriginal by remember { mutableStateOf(false) }
    var isFullscreenPreview by remember { mutableStateOf(false) }
    var beatSnapEnabled by remember { mutableStateOf(false) }

    // Dialog states
    var showVideoPicker by remember { mutableStateOf(false) }
    var showAudioPicker by remember { mutableStateOf(false) }
    var showMergeAudioPicker by remember { mutableStateOf(false) }
    var showAddTextDialog by remember { mutableStateOf(false) }
    var showDraftsDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var draftsList by remember { mutableStateOf<List<StudioDraftSummary>>(emptyList()) }

    // Export state
    var exportName by remember {
        mutableStateOf("Lembata_Studio_${System.currentTimeMillis() % 10000}")
    }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableStateOf(0f) }
    var lastSavedUri by remember { mutableStateOf<String?>(null) }
    var lastSavedName by remember { mutableStateOf<String?>(null) }
    var lastSavedIsVideo by remember { mutableStateOf(true) }

    val activeClip = project.selectedClip

    // Compute global playhead position across clips
    val globalPositionMs = remember(project.clips, project.selectedClipIndex, clipPositionMs) {
        var acc = 0L
        for (i in 0 until project.selectedClipIndex.coerceAtMost(project.clips.size)) {
            acc += project.clips[i].trimmedDurationMs
        }
        val curr = activeClip
        val local = if (curr != null) {
            ((clipPositionMs - curr.trimStartMs).coerceAtLeast(0L) / curr.speed.coerceIn(0.2f, 4f)).toLong()
        } else 0L
        (acc + local).coerceAtMost(project.totalDurationMs)
    }

    // Pause global app music once entering studio editor
    LaunchedEffect(Unit) { onPauseMainPlayer() }

    // Primary video ExoPlayer bound to active clip URI
    val videoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = false
        }
    }
    // Secondary background audio ExoPlayer
    val audioPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = false
        }
    }

    var loadedClipUri by remember { mutableStateOf<String?>(null) }
    var loadedAudioUri by remember { mutableStateOf<String?>(null) }
    var audioWaveform by remember { mutableStateOf<FloatArray?>(null) }

    // Zero-permission Android Photo Picker for Picture-in-Picture (PiP) image/video overlays
    val pipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val isVid = mime.startsWith("video/", ignoreCase = true)
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val name = uri.lastPathSegment?.substringAfterLast('/')?.take(20)
                ?: if (isVid) "PiP Video" else "PiP Foto"
            val newPip = EditorPipOverlay(
                uri = uri.toString(),
                name = name,
                isVideo = isVid,
                startMs = globalPositionMs,
                endMs = (globalPositionMs + 6000L).coerceAtMost(project.totalDurationMs.coerceAtLeast(6000L))
            )
            mutateProject { st ->
                st.copy(
                    pipOverlays = st.pipOverlays + newPip,
                    selectedPipId = newPip.id,
                    selectedTextId = null,
                    selectedStickerId = null
                )
            }
            onShowMessage("Layer PiP '${newPip.name}' ditambahkan. Geser langsung di layar preview!")
        }
    }

    LaunchedEffect(activeClip?.uri, activeClip?.isFreezeFrame) {
        val clip = activeClip
        if (clip == null) {
            videoPlayer.stop()
            loadedClipUri = null
        } else if (clip.isFreezeFrame) {
            videoPlayer.pause()
            clipPositionMs = clip.trimStartMs
        } else if (clip.uri != loadedClipUri) {
            loadedClipUri = clip.uri
            videoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(clip.uri)))
            videoPlayer.prepare()
            videoPlayer.seekTo(clip.trimStartMs)
            clipPositionMs = clip.trimStartMs
        }
    }

    LaunchedEffect(activeClip?.speed, activeClip?.volume, activeClip?.isMuted, activeClip?.isFreezeFrame) {
        val clip = activeClip ?: return@LaunchedEffect
        if (!clip.isFreezeFrame) {
            videoPlayer.playbackParameters = PlaybackParameters(clip.speed.coerceIn(0.25f, 4f))
            videoPlayer.volume = if (clip.isMuted) 0f else clip.volume.coerceIn(0f, 1.5f)
        }
    }

    LaunchedEffect(project.audioTrack?.uri) {
        val audio = project.audioTrack
        if (audio == null) {
            audioPlayer.stop()
            loadedAudioUri = null
            audioWaveform = null
        } else if (audio.uri != loadedAudioUri) {
            loadedAudioUri = audio.uri
            audioPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(audio.uri)))
            audioPlayer.prepare()
            audioPlayer.seekTo(audio.trimStartMs)
            audioWaveform = null
            runCatching {
                com.example.media.AudioPcmDecoder.decodeTrack(
                    context = context,
                    uriString = audio.uri,
                    title = audio.name,
                    maxSeconds = 45
                ).getOrNull()?.waveform
            }.onSuccess { wf ->
                if (audio.uri == loadedAudioUri) audioWaveform = wf
            }
        }
    }

    LaunchedEffect(project.audioTrack?.volume, project.audioTrack?.autoDucking, project.audioTrack?.voicePreset, activeClip?.isMuted, activeClip?.volume) {
        val audio = project.audioTrack ?: return@LaunchedEffect
        val clipAudible = activeClip != null && !activeClip.isMuted && activeClip.volume > 0.05f
        val duckFactor = if (clipAudible) (1f - audio.autoDucking.coerceIn(0f, 0.85f)) else 1f
        audioPlayer.volume = (audio.volume * duckFactor).coerceIn(0f, 1.5f)
        val (spd, ptch) = when (audio.voicePreset) {
            com.example.media.EditorVoicePreset.ORIGINAL -> 1.0f to 1.0f
            com.example.media.EditorVoicePreset.STUDIO -> 1.0f to 1.03f
            com.example.media.EditorVoicePreset.BASS -> 0.97f to 0.86f
            com.example.media.EditorVoicePreset.PODCAST -> 1.0f to 0.96f
            com.example.media.EditorVoicePreset.RADIO -> 1.02f to 1.10f
            com.example.media.EditorVoicePreset.HALL -> 0.95f to 0.98f
            com.example.media.EditorVoicePreset.CLARITY -> 1.0f to 1.06f
        }
        audioPlayer.playbackParameters = PlaybackParameters(spd, ptch)
    }

    // Play/Pause synchronization
    LaunchedEffect(isPlaying, activeClip?.id, activeClip?.isFreezeFrame, project.audioTrack?.uri) {
        if (isPlaying && activeClip != null) {
            if (activeClip.isFreezeFrame) {
                videoPlayer.pause()
                if (clipPositionMs < activeClip.trimStartMs || clipPositionMs >= activeClip.trimEndMs - 100L) {
                    clipPositionMs = activeClip.trimStartMs
                }
            } else {
                val pos = videoPlayer.currentPosition
                if (pos < activeClip.trimStartMs || pos >= activeClip.trimEndMs - 150L) {
                    videoPlayer.seekTo(activeClip.trimStartMs)
                }
                videoPlayer.play()
            }
            if (project.audioTrack != null) audioPlayer.play()
        } else {
            videoPlayer.pause()
            audioPlayer.pause()
        }
    }

    // Playhead polling + dynamic speed curve + freeze frame timer + audio fade envelope + multi-clip advance
    LaunchedEffect(isPlaying, project.selectedClipIndex, project.clips, project.audioTrack) {
        while (true) {
            val clip = project.selectedClip
            if (clip != null) {
                val pos = if (clip.isFreezeFrame) {
                    if (isPlaying) (clipPositionMs + 80L).coerceAtMost(clip.trimEndMs) else clipPositionMs
                } else {
                    videoPlayer.currentPosition.coerceAtLeast(0L)
                }
                clipPositionMs = pos

                // Dynamic Speed Curve playback modulation
                if (isPlaying && !clip.isFreezeFrame && clip.speedCurve != EditorSpeedCurve.NORMAL) {
                    val dur = (clip.trimEndMs - clip.trimStartMs).coerceAtLeast(300L).toFloat()
                    val prog = ((pos - clip.trimStartMs).toFloat() / dur).coerceIn(0f, 1f)
                    val dynSpeed = (clip.speed * evaluateSpeedCurve(clip.speedCurve, prog)).coerceIn(0.25f, 4f)
                    if (kotlin.math.abs(videoPlayer.playbackParameters.speed - dynSpeed) > 0.04f) {
                        videoPlayer.playbackParameters = PlaybackParameters(dynSpeed)
                    }
                }

                // Real-time audio fade-in / fade-out & auto-ducking gain envelope
                project.audioTrack?.let { aud ->
                    val clipAudible = !clip.isMuted && clip.volume > 0.05f
                    val duckFactor = if (clipAudible) (1f - aud.autoDucking.coerceIn(0f, 0.85f)) else 1f
                    val totalMs = project.totalDurationMs.coerceAtLeast(1000L)
                    val gSec = (globalPositionMs / 1000f).coerceAtLeast(0f)
                    val tSec = totalMs / 1000f
                    val fadeIn = if (aud.fadeInSec > 0.05f) (gSec / aud.fadeInSec).coerceIn(0.05f, 1f) else 1f
                    val fadeOut = if (aud.fadeOutSec > 0.05f) ((tSec - gSec) / aud.fadeOutSec).coerceIn(0.05f, 1f) else 1f
                    val env = minOf(fadeIn, fadeOut)
                    audioPlayer.volume = (aud.volume * duckFactor * env).coerceIn(0f, 1.5f)
                }
                if (isPlaying && pos >= clip.trimEndMs - 80L) {
                    if (project.selectedClipIndex < project.clips.lastIndex) {
                        val nextIdx = project.selectedClipIndex + 1
                        val nextClip = project.clips[nextIdx]
                        project = project.copy(selectedClipIndex = nextIdx)
                        clipPositionMs = nextClip.trimStartMs
                        if (!nextClip.isFreezeFrame && nextClip.uri == clip.uri) {
                            videoPlayer.seekTo(nextClip.trimStartMs)
                        }
                    } else {
                        val firstClip = project.clips.first()
                        project = project.copy(selectedClipIndex = 0)
                        clipPositionMs = firstClip.trimStartMs
                        if (!firstClip.isFreezeFrame) videoPlayer.seekTo(firstClip.trimStartMs)
                        project.audioTrack?.let { audioPlayer.seekTo(it.trimStartMs) }
                    }
                }
            }
            delay(80L)
        }
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && isPlaying) {
                    isPlaying = false
                }
            }
        }
        videoPlayer.addListener(listener)
        onDispose {
            videoPlayer.removeListener(listener)
            videoPlayer.release()
            audioPlayer.release()
        }
    }

    // Real Export Actions
    fun runExportVideo() {
        val clips = project.clips
        if (clips.isEmpty()) return
        isPlaying = false
        isExporting = true
        exportProgress = 0.05f
        scope.launch {
            val result = if (clips.size == 1) {
                val c = clips.first()
                MediaEditorEngine.trimVideo(
                    context = context,
                    sourceUri = c.uri,
                    startMs = c.trimStartMs,
                    endMs = c.trimEndMs,
                    outputNameRaw = exportName,
                    onProgress = { p -> exportProgress = p }
                )
            } else {
                val entities = clips.mapIndexed { idx, c ->
                    MediaItemEntity(
                        uri = c.uri,
                        mediaStoreId = System.currentTimeMillis() + idx,
                        type = MediaType.VIDEO,
                        displayName = c.name,
                        mimeType = "video/mp4",
                        durationMs = c.originalDurationMs
                    )
                }
                MediaEditorEngine.mergeVideos(
                    context = context,
                    videos = entities,
                    outputNameRaw = exportName,
                    onProgress = { p -> exportProgress = p }
                )
            }
            isExporting = false
            result.onSuccess { (uri, fileName) ->
                exportProgress = 1f
                lastSavedUri = uri
                lastSavedName = fileName
                lastSavedIsVideo = true
                onMediaSaved(uri, fileName, true)
                onShowMessage("Video berhasil diekspor: $fileName")
            }.onFailure { err ->
                onShowMessage(err.message ?: "Gagal mengekspor video.")
            }
        }
    }

    fun runExportAudioWav() {
        isPlaying = false
        isExporting = true
        exportProgress = 0.05f
        scope.launch {
            val audio = project.audioTrack
            val mergeList = project.mergeAudioTracks
            val result = if (mergeList.size >= 2) {
                val entities = mergeList.mapIndexed { i, a ->
                    MediaItemEntity(
                        uri = a.uri,
                        mediaStoreId = System.currentTimeMillis() + i,
                        type = MediaType.AUDIO,
                        displayName = a.name,
                        mimeType = "audio/mpeg",
                        durationMs = a.originalDurationMs
                    )
                }
                MediaEditorEngine.mergeAudios(
                    context = context,
                    tracks = entities,
                    crossfadeSec = audio?.crossfadeSec ?: 1.0f,
                    outputNameRaw = exportName,
                    onProgress = { p -> exportProgress = p }
                )
            } else if (audio != null) {
                val entity = MediaItemEntity(
                    uri = audio.uri,
                    mediaStoreId = System.currentTimeMillis(),
                    type = MediaType.AUDIO,
                    displayName = audio.name,
                    mimeType = "audio/mpeg",
                    durationMs = audio.originalDurationMs
                )
                val dur = audio.originalDurationMs.coerceAtLeast(1000L).toFloat()
                MediaEditorEngine.trimAudio(
                    context = context,
                    source = entity,
                    startRatio = (audio.trimStartMs / dur).coerceIn(0f, 0.98f),
                    endRatio = (audio.trimEndMs / dur).coerceIn(0.02f, 1f),
                    fadeInSec = audio.fadeInSec,
                    fadeOutSec = audio.fadeOutSec,
                    outputNameRaw = exportName,
                    onProgress = { p -> exportProgress = p }
                )
            } else {
                Result.failure(IllegalStateException("Tambahkan minimal 1 file audio terlebih dahulu."))
            }
            isExporting = false
            result.onSuccess { (uri, fileName) ->
                lastSavedUri = uri
                lastSavedName = fileName
                lastSavedIsVideo = false
                onMediaSaved(uri, fileName, false)
                onShowMessage("Audio WAV berhasil diekspor: $fileName")
            }.onFailure { err ->
                onShowMessage(err.message ?: "Gagal mengekspor audio WAV.")
            }
        }
    }

    fun runExportFramePng() {
        val clip = activeClip ?: return
        isPlaying = false
        isExporting = true
        exportProgress = 0.25f
        scope.launch {
            runCatching {
                StudioEditorProjectStore.exportRenderedSnapshotPng(
                    context = context,
                    project = project,
                    clip = clip,
                    positionMs = clipPositionMs,
                    outputBaseName = exportName
                )
            }.onSuccess { snap ->
                exportProgress = 1f
                lastSavedUri = snap.uri
                lastSavedName = "${snap.folderLabel}/${snap.fileName}"
                onShowMessage("Frame HD tersimpan di ${snap.folderLabel}/${snap.fileName}")
            }.onFailure { err ->
                onShowMessage(err.message ?: "Gagal merender frame HD.")
            }
            isExporting = false
        }
    }

    fun saveCurrentDraft() {
        scope.launch {
            val ok = StudioEditorProjectStore.saveDraft(context, project)
            onShowMessage(if (ok) "Draft '${project.title}' tersimpan." else "Gagal menyimpan draft.")
        }
    }

    fun openDraftsSheet() {
        scope.launch {
            draftsList = StudioEditorProjectStore.listDrafts(context)
            showDraftsDialog = true
        }
    }

    // Main CapCut-style Studio Scaffold Layout
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioHeaderBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(StudioHeaderBg)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("studio_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Video Editor",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = Color(0xFF1A2436),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.clickable { showExportDialog = true }
                ) {
                    Text(
                        "${project.resolution.shortLabel} • ${project.fps}fps",
                        color = StudioCyan,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            IconButton(
                onClick = {
                    if (undoStack.isNotEmpty()) {
                        redoStack = redoStack + project
                        project = undoStack.last()
                        undoStack = undoStack.dropLast(1)
                    }
                },
                enabled = undoStack.isNotEmpty(),
                modifier = Modifier.testTag("studio_undo_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (undoStack.isNotEmpty()) Color.White else Color.Gray,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = {
                    if (redoStack.isNotEmpty()) {
                        undoStack = undoStack + project
                        project = redoStack.last()
                        redoStack = redoStack.dropLast(1)
                    }
                },
                enabled = redoStack.isNotEmpty(),
                modifier = Modifier.testTag("studio_redo_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (redoStack.isNotEmpty()) Color.White else Color.Gray,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = { openDraftsSheet() }, modifier = Modifier.testTag("studio_drafts_btn")) {
                Icon(Icons.Default.FolderOpen, contentDescription = "Draft Proyek", tint = StudioGold, modifier = Modifier.size(20.dp))
            }
            Button(
                onClick = { showExportDialog = true },
                enabled = !isExporting,
                shape = RoundedCornerShape(99.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.Black),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                modifier = Modifier
                    .height(34.dp)
                    .background(Brush.horizontalGradient(listOf(StudioCyan, StudioGold)), RoundedCornerShape(99.dp))
                    .testTag("studio_header_export_btn")
            ) {
                Text("Ekspor", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 14.dp))
            }
            Spacer(Modifier.width(4.dp))
        }

        // 2. Live Preview Section (takes generous upper canvas)
        StudioEditorPreviewSection(
            project = project,
            activeClip = activeClip,
            player = if (activeClip != null) videoPlayer else null,
            isPlaying = isPlaying,
            clipPositionMs = clipPositionMs,
            globalPositionMs = globalPositionMs,
            totalDurationMs = project.totalDurationMs,
            gridMode = gridMode,
            compareOriginal = compareOriginal,
            isFullscreenPreview = isFullscreenPreview,
            onToggleGrid = {
                val modes = com.example.media.EditorGridOverlay.entries
                gridMode = modes[(modes.indexOf(gridMode) + 1) % modes.size]
            },
            onToggleCompareOriginal = { compareOriginal = !compareOriginal },
            onToggleFullscreenPreview = { isFullscreenPreview = !isFullscreenPreview },
            onTogglePlay = { isPlaying = !isPlaying },
            onPrevClip = {
                if (project.selectedClipIndex > 0) {
                    project = project.copy(selectedClipIndex = project.selectedClipIndex - 1)
                }
            },
            onNextClip = {
                if (project.selectedClipIndex < project.clips.lastIndex) {
                    project = project.copy(selectedClipIndex = project.selectedClipIndex + 1)
                }
            },
            onToggleMuteClip = {
                mutateProject { st ->
                    val idx = st.selectedClipIndex
                    val list = st.clips.toMutableList()
                    if (idx in list.indices) list[idx] = list[idx].copy(isMuted = !list[idx].isMuted)
                    st.copy(clips = list)
                }
            },
            onAddClipClick = { showVideoPicker = true },
            onSelectText = { id -> project = project.copy(selectedTextId = id, selectedStickerId = null, selectedPipId = null) },
            onMoveText = { id, nx, ny ->
                project = project.copy(textOverlays = project.textOverlays.map { if (it.id == id) it.copy(xFraction = nx, yFraction = ny) else it })
            },
            onDeleteText = { id ->
                mutateProject { st -> st.copy(textOverlays = st.textOverlays.filterNot { it.id == id }, selectedTextId = null) }
            },
            onSelectSticker = { id -> project = project.copy(selectedStickerId = id, selectedTextId = null, selectedPipId = null) },
            onMoveSticker = { id, nx, ny ->
                project = project.copy(stickerOverlays = project.stickerOverlays.map { if (it.id == id) it.copy(xFraction = nx, yFraction = ny) else it })
            },
            onDeleteSticker = { id ->
                mutateProject { st -> st.copy(stickerOverlays = st.stickerOverlays.filterNot { it.id == id }, selectedStickerId = null) }
            },
            onSelectPip = { id -> project = project.copy(selectedPipId = id, selectedTextId = null, selectedStickerId = null) },
            onMovePip = { id, nx, ny ->
                project = project.copy(pipOverlays = project.pipOverlays.map { if (it.id == id) it.copy(xFraction = nx, yFraction = ny) else it })
            },
            onDeletePip = { id ->
                mutateProject { st -> st.copy(pipOverlays = st.pipOverlays.filterNot { it.id == id }, selectedPipId = null) }
            },
            onOpenRatioTab = { selectedTab = StudioToolTab.RATIO },
            modifier = Modifier.weight(1f)
        )

        if (!isFullscreenPreview) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            // 3. Multi-Track Timeline
            StudioEditorTimeline(
                project = project,
                globalPositionMs = globalPositionMs,
                audioWaveform = audioWaveform,
                onSeekGlobal = { targetMs ->
                    var acc = 0L
                    for ((i, c) in project.clips.withIndex()) {
                        val len = c.trimmedDurationMs.coerceAtLeast(300L)
                        if (targetMs <= acc + len || i == project.clips.lastIndex) {
                            val localMs = c.trimStartMs + (((targetMs - acc).coerceIn(0L, len)) * c.speed.coerceIn(0.25f, 4f)).toLong()
                            if (i != project.selectedClipIndex) {
                                project = project.copy(selectedClipIndex = i)
                            }
                            clipPositionMs = localMs.coerceIn(c.trimStartMs, c.trimEndMs)
                            if (c.uri == loadedClipUri) videoPlayer.seekTo(clipPositionMs)
                            project.audioTrack?.let { aud ->
                                val aPos = (aud.trimStartMs + targetMs).coerceIn(aud.trimStartMs, aud.trimEndMs)
                                audioPlayer.seekTo(aPos)
                            }
                            break
                        }
                        acc += len
                    }
                },
                onSelectClip = { idx ->
                    project = project.copy(selectedClipIndex = idx)
                    val target = project.clips.getOrNull(idx)
                    if (target != null && target.uri == loadedClipUri) {
                        videoPlayer.seekTo(target.trimStartMs)
                    }
                },
            onAddClip = { showVideoPicker = true },
            onSplitClip = {
                val clip = activeClip ?: return@StudioEditorTimeline
                val mid = if (clipPositionMs in (clip.trimStartMs + 400L)..(clip.trimEndMs - 400L)) {
                    clipPositionMs
                } else {
                    (clip.trimStartMs + clip.trimEndMs) / 2L
                }
                if (mid - clip.trimStartMs < 350L || clip.trimEndMs - mid < 350L) {
                    onShowMessage("Durasi klip terlalu pendek untuk dibagi.")
                    return@StudioEditorTimeline
                }
                mutateProject { st ->
                    val list = st.clips.toMutableList()
                    val first = clip.copy(trimEndMs = mid)
                    val second = clip.copy(id = UUID.randomUUID().toString(), trimStartMs = mid)
                    list[st.selectedClipIndex] = first
                    list.add(st.selectedClipIndex + 1, second)
                    st.copy(clips = list, selectedClipIndex = st.selectedClipIndex + 1)
                }
                onShowMessage("Klip berhasil dibagi menjadi 2 bagian.")
            },
            onDuplicateClip = {
                val clip = activeClip ?: return@StudioEditorTimeline
                mutateProject { st ->
                    val list = st.clips.toMutableList()
                    list.add(st.selectedClipIndex + 1, clip.copy(id = UUID.randomUUID().toString()))
                    st.copy(clips = list, selectedClipIndex = st.selectedClipIndex + 1)
                }
            },
            onDeleteClip = {
                if (activeClip == null) return@StudioEditorTimeline
                mutateProject { st ->
                    val list = st.clips.toMutableList()
                    list.removeAt(st.selectedClipIndex)
                    st.copy(clips = list, selectedClipIndex = st.selectedClipIndex.coerceAtMost((list.size - 1).coerceAtLeast(0)))
                }
            },
            onMoveClipLeft = {
                val idx = project.selectedClipIndex
                if (idx > 0) mutateProject { st ->
                    val list = st.clips.toMutableList()
                    val tmp = list[idx - 1]; list[idx - 1] = list[idx]; list[idx] = tmp
                    st.copy(clips = list, selectedClipIndex = idx - 1)
                }
            },
            onMoveClipRight = {
                val idx = project.selectedClipIndex
                if (idx < project.clips.lastIndex) mutateProject { st ->
                    val list = st.clips.toMutableList()
                    val tmp = list[idx + 1]; list[idx + 1] = list[idx]; list[idx] = tmp
                    st.copy(clips = list, selectedClipIndex = idx + 1)
                }
            },
            onOpenTransition = { idx ->
                project = project.copy(selectedClipIndex = idx)
                selectedTab = StudioToolTab.TRANSITION
            },
            onOpenAudioTab = { selectedTab = StudioToolTab.AUDIO },
            onOpenTextTab = { selectedTab = StudioToolTab.TEXT },
            onOpenStickerTab = { selectedTab = StudioToolTab.STICKER },
            onOpenEffectTab = { selectedTab = StudioToolTab.EFFECT },
            onOpenOverlayTab = { selectedTab = StudioToolTab.OVERLAY },
            beatSnapEnabled = beatSnapEnabled,
            onToggleBeatSnap = {
                beatSnapEnabled = !beatSnapEnabled
                onShowMessage(if (beatSnapEnabled) "Beat Snap aktif." else "Beat Snap dimatikan.")
            }
        )

        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

        // 4. Contextual Tool Panel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
                .background(PanelSurface)
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "studio_panel_switch"
            ) { tab ->
                when (tab) {
                    StudioToolTab.EDIT -> StudioEditPanel(
                        clip = activeClip,
                        playheadMs = clipPositionMs,
                        onUpdateClip = { fn ->
                            mutateProject(recordHistory = false) { st ->
                                val list = st.clips.toMutableList()
                                if (st.selectedClipIndex in list.indices) {
                                    list[st.selectedClipIndex] = fn(list[st.selectedClipIndex])
                                }
                                st.copy(clips = list)
                            }
                        },
                        onAddClip = { showVideoPicker = true },
                        onSplitClip = {
                            val clip = activeClip ?: return@StudioEditPanel
                            val splitAt = if (clipPositionMs in (clip.trimStartMs + 400L)..(clip.trimEndMs - 400L)) {
                                clipPositionMs
                            } else {
                                (clip.trimStartMs + clip.trimEndMs) / 2L
                            }
                            if (splitAt - clip.trimStartMs < 350L || clip.trimEndMs - splitAt < 350L) {
                                onShowMessage("Durasi klip terlalu pendek untuk dibagi.")
                                return@StudioEditPanel
                            }
                            mutateProject { st ->
                                val list = st.clips.toMutableList()
                                list[st.selectedClipIndex] = clip.copy(trimEndMs = splitAt)
                                list.add(st.selectedClipIndex + 1, clip.copy(id = UUID.randomUUID().toString(), trimStartMs = splitAt))
                                st.copy(clips = list, selectedClipIndex = st.selectedClipIndex + 1)
                            }
                            onShowMessage("Klip dibagi tepat di posisi playhead.")
                        },
                        onDuplicateClip = {
                            val clip = activeClip ?: return@StudioEditPanel
                            mutateProject { st ->
                                val list = st.clips.toMutableList()
                                list.add(st.selectedClipIndex + 1, clip.copy(id = UUID.randomUUID().toString()))
                                st.copy(clips = list, selectedClipIndex = st.selectedClipIndex + 1)
                            }
                        },
                        onSetTrimStartHere = {
                            val clip = activeClip ?: return@StudioEditPanel
                            val newStart = clipPositionMs.coerceIn(0L, (clip.trimEndMs - 400L).coerceAtLeast(0L))
                            mutateProject { st ->
                                val list = st.clips.toMutableList()
                                if (st.selectedClipIndex in list.indices) {
                                    list[st.selectedClipIndex] = list[st.selectedClipIndex].copy(trimStartMs = newStart)
                                }
                                st.copy(clips = list)
                            }
                            onShowMessage("Titik awal klip diatur ke playhead.")
                        },
                        onSetTrimEndHere = {
                            val clip = activeClip ?: return@StudioEditPanel
                            val newEnd = clipPositionMs.coerceIn((clip.trimStartMs + 400L).coerceAtMost(clip.originalDurationMs), clip.originalDurationMs)
                            mutateProject { st ->
                                val list = st.clips.toMutableList()
                                if (st.selectedClipIndex in list.indices) {
                                    list[st.selectedClipIndex] = list[st.selectedClipIndex].copy(trimEndMs = newEnd)
                                }
                                st.copy(clips = list)
                            }
                            onShowMessage("Titik akhir klip diatur ke playhead.")
                        },
                        onFreezeFrame = {
                            val clip = activeClip ?: return@StudioEditPanel
                            isPlaying = false
                            scope.launch {
                                val path = StudioEditorProjectStore.captureFreezeFramePng(context, clip, clipPositionMs)
                                if (path != null) {
                                    val freezeClip = EditorClip(
                                        uri = clip.uri,
                                        name = "Freeze_${clip.name.take(12)}",
                                        isVideo = false,
                                        originalDurationMs = 8000L,
                                        trimStartMs = 0L,
                                        trimEndMs = 3000L,
                                        isMuted = true,
                                        isFreezeFrame = true,
                                        freezeImagePath = path
                                    )
                                    mutateProject { st ->
                                        val list = st.clips.toMutableList()
                                        val insertIdx = (st.selectedClipIndex + 1).coerceIn(0, list.size)
                                        list.add(insertIdx, freezeClip)
                                        st.copy(clips = list, selectedClipIndex = insertIdx)
                                    }
                                    onShowMessage("Freeze Frame 3.0d disisipkan di timeline!")
                                } else {
                                    onShowMessage("Gagal menangkap frame video untuk Freeze Frame.")
                                }
                            }
                        }
                    )
                    StudioToolTab.AUDIO -> StudioAudioPanel(
                        audioTrack = project.audioTrack,
                        mergeAudioCount = project.mergeAudioTracks.size,
                        onPickBackgroundAudio = { showAudioPicker = true },
                        onRemoveAudio = { mutateProject { it.copy(audioTrack = null) } },
                        onUpdateAudio = { fn ->
                            mutateProject(recordHistory = false) { st ->
                                st.audioTrack?.let { st.copy(audioTrack = fn(it)) } ?: st
                            }
                        },
                        onAddMergeAudio = { showMergeAudioPicker = true },
                        onOpenExportAudio = { runExportAudioWav() }
                    )
                    StudioToolTab.TEXT -> StudioTextPanel(
                        project = project,
                        onAddTextClick = { showAddTextDialog = true },
                        onSelectText = { id -> project = project.copy(selectedTextId = id, selectedStickerId = null) },
                        onUpdateSelectedText = { fn ->
                            val id = project.selectedTextId ?: return@StudioTextPanel
                            mutateProject(recordHistory = false) { st ->
                                st.copy(textOverlays = st.textOverlays.map { if (it.id == id) fn(it) else it })
                            }
                        },
                        onDeleteText = { id ->
                            mutateProject { st -> st.copy(textOverlays = st.textOverlays.filterNot { it.id == id }, selectedTextId = null) }
                        }
                    )
                    StudioToolTab.STICKER -> StudioStickerPanel(
                        project = project,
                        onAddSticker = { preset ->
                            val s = EditorStickerOverlay(content = preset.content, isBadge = preset.isBadge, badgeBgHex = preset.badgeBgHex)
                            mutateProject { st -> st.copy(stickerOverlays = st.stickerOverlays + s, selectedStickerId = s.id, selectedTextId = null) }
                        },
                        onUpdateSelectedSticker = { fn ->
                            val id = project.selectedStickerId ?: return@StudioStickerPanel
                            mutateProject(recordHistory = false) { st ->
                                st.copy(stickerOverlays = st.stickerOverlays.map { if (it.id == id) fn(it) else it })
                            }
                        },
                        onDeleteSticker = { id ->
                            mutateProject { st -> st.copy(stickerOverlays = st.stickerOverlays.filterNot { it.id == id }, selectedStickerId = null) }
                        }
                    )
                    StudioToolTab.FILTER -> StudioFilterPanel(
                        selectedFilterId = project.filterId,
                        intensity = project.filterIntensity,
                        onSelectFilter = { fid -> mutateProject { it.copy(filterId = fid) } },
                        onIntensityChange = { v -> mutateProject(recordHistory = false) { it.copy(filterIntensity = v) } },
                        onApplyAutoEnhance = { preset ->
                            mutateProject {
                                it.copy(
                                    filterId = preset.filterId,
                                    filterIntensity = 0.85f,
                                    adjustments = preset.adjustments
                                )
                            }
                            onShowMessage("Auto Pro '${preset.label}' diterapkan.")
                        }
                    )
                    StudioToolTab.ADJUST -> StudioAdjustPanel(
                        adjustments = project.adjustments,
                        onChange = { adj -> mutateProject(recordHistory = false) { it.copy(adjustments = adj) } }
                    )
                    StudioToolTab.EFFECT -> StudioEffectPanel(
                        effectId = project.effectId,
                        intensity = project.effectIntensity,
                        onSelectEffect = { fx -> mutateProject { it.copy(effectId = fx) } },
                        onIntensityChange = { v -> mutateProject(recordHistory = false) { it.copy(effectIntensity = v) } }
                    )
                    StudioToolTab.ANIMATION -> StudioAnimationPanel(
                        clip = activeClip,
                        onUpdateClip = { fn ->
                            mutateProject { st ->
                                val list = st.clips.toMutableList()
                                if (st.selectedClipIndex in list.indices) list[st.selectedClipIndex] = fn(list[st.selectedClipIndex])
                                st.copy(clips = list)
                            }
                        },
                        onReplayPreview = {
                            activeClip?.let { videoPlayer.seekTo(it.trimStartMs) }
                            isPlaying = true
                        }
                    )
                    StudioToolTab.TRANSITION -> StudioTransitionPanel(
                        clip = activeClip,
                        hasNextClip = project.selectedClipIndex < project.clips.lastIndex,
                        onUpdateClip = { fn ->
                            mutateProject { st ->
                                val list = st.clips.toMutableList()
                                if (st.selectedClipIndex in list.indices) list[st.selectedClipIndex] = fn(list[st.selectedClipIndex])
                                st.copy(clips = list)
                            }
                        },
                        onApplyAll = { trId ->
                            mutateProject { st ->
                                st.copy(clips = st.clips.map { it.copy(transitionToNextId = trId) })
                            }
                            onShowMessage("Transisi diterapkan ke semua sambungan klip.")
                        }
                    )
                    StudioToolTab.RATIO -> StudioRatioPanel(
                        project = project,
                        onChangeRatio = { ar -> mutateProject { it.copy(aspectRatio = ar) } },
                        onChangeCanvasBg = { bg -> mutateProject { it.copy(canvasBg = bg) } },
                        onChangeScale = { sc -> mutateProject(recordHistory = false) { it.copy(fitFillScale = sc) } }
                    )
                    StudioToolTab.OVERLAY -> StudioOverlayPanel(
                        project = project,
                        onChangeFrame = { fr -> mutateProject { it.copy(framePreset = fr) } },
                        onToggleWatermark = { en -> mutateProject { it.copy(showWatermark = en) } },
                        onChangeWatermarkText = { txt -> mutateProject(recordHistory = false) { it.copy(watermarkText = txt) } },
                        onAddPipClick = {
                            pipPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        onSelectPip = { id -> project = project.copy(selectedPipId = id, selectedTextId = null, selectedStickerId = null) },
                        onUpdateSelectedPip = { fn ->
                            val id = project.selectedPipId ?: return@StudioOverlayPanel
                            mutateProject(recordHistory = false) { st ->
                                st.copy(pipOverlays = st.pipOverlays.map { if (it.id == id) fn(it) else it })
                            }
                        },
                        onDeletePip = { id ->
                            mutateProject { st -> st.copy(pipOverlays = st.pipOverlays.filterNot { it.id == id }, selectedPipId = null) }
                        }
                    )
                    StudioToolTab.EXPORT -> StudioExportQuickPanel(
                        project = project,
                        isProcessing = isExporting,
                        progress = exportProgress,
                        lastResultLabel = lastSavedName,
                        onPlayLastResult = {
                            val u = lastSavedUri
                            val n = lastSavedName
                            if (u != null && n != null && !n.endsWith(".png", true)) {
                                onPlayResult(u, n, lastSavedIsVideo)
                            } else {
                                onShowMessage("Frame PNG tersimpan di Galeri (Pictures/LEMBATA_EDIT).")
                            }
                        },
                        onExportVideo = { runExportVideo() },
                        onExportAudioWav = { runExportAudioWav() },
                        onExportFramePng = { runExportFramePng() },
                        onSaveDraft = { saveCurrentDraft() },
                        onOpenDrafts = { openDraftsSheet() }
                    )
                }
            }
        }

            // 5. CapCut-Style Scrollable Bottom Tool Dock
            StudioToolDock(selectedTab = selectedTab, onSelectTab = { selectedTab = it })
        }
    }

    // Modal Pickers & Dialogs
    if (showVideoPicker) {
        EditorMediaPickerDialog(
            title = "Tambah Klip Video",
            videos = videos,
            audios = audios,
            allowVideo = true,
            allowAudio = false,
            onPick = { item ->
                val clip = EditorClip(
                    uri = item.uri,
                    name = item.displayName,
                    isVideo = true,
                    originalDurationMs = item.durationMs.coerceAtLeast(1000L),
                    trimStartMs = 0L,
                    trimEndMs = item.durationMs.coerceAtLeast(1000L)
                )
                mutateProject { st ->
                    val newList = st.clips + clip
                    st.copy(clips = newList, selectedClipIndex = newList.lastIndex)
                }
            },
            onDismiss = { showVideoPicker = false }
        )
    }
    if (showAudioPicker) {
        EditorMediaPickerDialog(
            title = "Pilih Musik / Audio Latar",
            videos = videos,
            audios = audios,
            allowVideo = false,
            allowAudio = true,
            onPick = { item ->
                val track = EditorAudioTrackState(
                    uri = item.uri,
                    name = item.displayName,
                    artist = item.artist,
                    originalDurationMs = item.durationMs.coerceAtLeast(1000L),
                    trimStartMs = 0L,
                    trimEndMs = item.durationMs.coerceAtLeast(1000L)
                )
                mutateProject { it.copy(audioTrack = track) }
            },
            onDismiss = { showAudioPicker = false }
        )
    }
    if (showMergeAudioPicker) {
        EditorMediaPickerDialog(
            title = "Tambah Audio untuk Digabung",
            videos = videos,
            audios = audios,
            allowVideo = false,
            allowAudio = true,
            onPick = { item ->
                val track = EditorAudioTrackState(
                    uri = item.uri,
                    name = item.displayName,
                    artist = item.artist,
                    originalDurationMs = item.durationMs.coerceAtLeast(1000L),
                    trimStartMs = 0L,
                    trimEndMs = item.durationMs.coerceAtLeast(1000L)
                )
                mutateProject { st ->
                    val updated = st.mergeAudioTracks + track
                    st.copy(audioTrack = st.audioTrack ?: track, mergeAudioTracks = updated)
                }
                onShowMessage("Audio ditambahkan (${project.mergeAudioTracks.size + 1} trek siap digabung).")
            },
            onDismiss = { showMergeAudioPicker = false }
        )
    }
    if (showAddTextDialog) {
        StudioAddTextDialog(
            onAdd = { txt ->
                val t = EditorTextOverlay(text = txt)
                mutateProject { st -> st.copy(textOverlays = st.textOverlays + t, selectedTextId = t.id, selectedStickerId = null) }
                showAddTextDialog = false
            },
            onDismiss = { showAddTextDialog = false }
        )
    }
    if (showDraftsDialog) {
        StudioDraftsDialog(
            drafts = draftsList,
            onLoad = { id ->
                scope.launch {
                    val loaded = StudioEditorProjectStore.loadDraft(context, id)
                    if (loaded != null) {
                        project = loaded
                        undoStack = emptyList()
                        redoStack = emptyList()
                        onShowMessage("Draft '${loaded.title}' dimuat.")
                    }
                    showDraftsDialog = false
                }
            },
            onDelete = { id ->
                scope.launch {
                    StudioEditorProjectStore.deleteDraft(context, id)
                    draftsList = StudioEditorProjectStore.listDrafts(context)
                }
            },
            onDismiss = { showDraftsDialog = false }
        )
    }
    if (showExportDialog) {
        StudioExportSettingsDialog(
            project = project,
            outputName = exportName,
            onOutputNameChange = { exportName = it },
            onSelectResolution = { res -> project = project.copy(resolution = res) },
            onSelectFps = { fps -> project = project.copy(fps = fps) },
            onExportVideo = { runExportVideo() },
            onExportFramePng = { runExportFramePng() },
            onExportAudioWav = { runExportAudioWav() },
            onDismiss = { showExportDialog = false }
        )
    }
}
