package com.example.ui.screens.videoeditor

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.MediaItemEntity
import com.example.media.AiMusicExportHelper
import com.example.media.DevicePerformanceEngine
import com.example.media.EditorAspectRatio
import com.example.media.EditorClip
import com.example.media.MediaEditorEngine
import com.example.media.StudioDraftSummary
import com.example.media.StudioEditorProjectStore
import com.example.media.StudioProjectState
import com.example.media.TempoDetectorEngine
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.VideoAiViewModel
import com.example.ui.screens.MediaEditorScreen
import com.example.ui.screens.aimusic.AiStudioColors
import com.example.ui.screens.aimusic.StudioPillButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * Overhauled 9-section Video Editor Studio combining:
 * 1. Video Editor & Timeline    2. AI Video & Automation   3. Audio & Music (+ TTS & Beat Sync)
 * 4. Text, Subtitle & Lyrics    5. Effects/Filters/Trans.  6. Animation & Speed Curve
 * 7. Photo Editor/Collage/Poster 8. 10 Templates           9. Export, Save & Direct Share
 *
 * Bridges directly into the existing real ExoPlayer / Media3 MediaEditorScreen engine for
 * live video preview, frame-accurate editing, and hardware MP4 rendering.
 */
@Composable
fun VideoEditorStudioScreen(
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
    val deviceReport = remember(context) { DevicePerformanceEngine.inspect(context) }
    // 0 = Off, 1 = Kisi 3x3 (Rule of Thirds), 2 = Zona Aman (Reels / TikTok / Shorts)
    var previewGuideMode by remember { mutableStateOf(0) }
    val aiViewModel: VideoAiViewModel = viewModel()

    var showFullRenderEngine by remember { mutableStateOf(false) }
    var showProjectHub by remember { mutableStateOf(initialMedia == null) }
    var showExportSheet by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var timelineZoomLevel by remember { mutableStateOf(1.0f) }
    var transitionPulse by remember { mutableStateOf(0f) }
    var isClipSelectedMode by remember { mutableStateOf(false) }
    var isDrawerExpanded by remember { mutableStateOf(true) }
    var savedDrafts by remember { mutableStateOf<List<StudioDraftSummary>>(emptyList()) }
    var fullEngineMode by remember { mutableStateOf(initialMode) }
    var activeSection by remember { mutableStateOf(VideoStudioSection.TIMELINE) }
    var selectedPhotos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var customTypeface by remember { mutableStateOf<Typeface?>(null) }
    var previewThumb by remember { mutableStateOf<Bitmap?>(null) }
    var isDetectingBeat by remember { mutableStateOf(false) }

    LaunchedEffect(showProjectHub) {
        if (showProjectHub) {
            savedDrafts = StudioEditorProjectStore.listDrafts(context)
        }
    }

    var state by remember {
        val seedClips = when {
            initialMedia != null && initialMedia.mimeType.startsWith("video/", true) -> listOf(
                VideoStudioClip(
                    uri = initialMedia.uri,
                    name = initialMedia.displayName,
                    isVideo = true,
                    durationMs = initialMedia.durationMs.coerceAtLeast(3000L),
                    trimEndMs = initialMedia.durationMs.coerceAtLeast(3000L)
                )
            )
            videos.isNotEmpty() -> {
                val v = videos.first()
                listOf(
                    VideoStudioClip(
                        uri = v.uri,
                        name = v.displayName,
                        isVideo = true,
                        durationMs = v.durationMs.coerceAtLeast(3000L),
                        trimEndMs = v.durationMs.coerceAtLeast(3000L)
                    )
                )
            }
            else -> emptyList()
        }
        val initialAudio = initialMedia?.takeIf { it.mimeType.startsWith("audio/", true) }
        mutableStateOf(
            VideoEditorStudioState(
                projectName = initialMedia?.displayName?.substringBeforeLast('.')?.take(22) ?: "Lembata Studio",
                clips = seedClips,
                audioUri = initialAudio?.uri.orEmpty(),
                audioTitle = initialAudio?.displayName.orEmpty()
            )
        )
    }

    // Load real preview frame for the active video/photo clip cleanly off main thread
    val activePreviewUri = state.activeClip?.uri
    val activePreviewIsVideo = state.activeClip?.isVideo ?: true
    LaunchedEffect(activePreviewUri, activePreviewIsVideo) {
        if (activePreviewUri.isNullOrBlank()) {
            previewThumb = null
            return@LaunchedEffect
        }
        val bmp = withContext(Dispatchers.IO) {
            loadPreviewThumbnail(context, Uri.parse(activePreviewUri), activePreviewIsVideo)
        }
        previewThumb = bmp
    }

    val undoStack = remember { mutableStateListOf<VideoEditorStudioState>() }
    val redoStack = remember { mutableStateListOf<VideoEditorStudioState>() }

    fun pushState(transform: (VideoEditorStudioState) -> VideoEditorStudioState) {
        undoStack.add(state)
        if (undoStack.size > 20) undoStack.removeAt(0)
        redoStack.clear()
        state = transform(state)
    }

    // Real Android TextToSpeech engine with main-thread state updates & clean disposal
    var ttsReady by remember { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val idRes = instance?.setLanguage(Locale.forLanguageTag("id-ID"))
                if (idRes == TextToSpeech.LANG_MISSING_DATA || idRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                    instance?.language = Locale.US
                }
                mainHandler.post { ttsReady = true }
            }
        }
        instance
    }
    DisposableEffect(tts) {
        onDispose {
            runCatching { tts.stop() }
            runCatching { tts.shutdown() }
        }
    }

    fun speakTts(text: String) {
        if (!ttsReady) {
            onShowMessage("Mesin Text-to-Speech sedang disiapkan...")
            return
        }
        val pitch = when (state.voiceChanger) {
            VoiceChangerPreset.DEEP -> 0.72f
            VoiceChangerPreset.BRIGHT -> 1.28f
            VoiceChangerPreset.RADIO -> 1.05f
            else -> 1.0f
        }
        tts.setPitch(pitch)
        val res = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ve_tts_${System.currentTimeMillis()}")
        if (res == TextToSpeech.ERROR) {
            onShowMessage("Gagal memutar suara Text-to-Speech di perangkat ini.")
        } else {
            onShowMessage("Memutar narasi TTS (${state.voiceChanger.label})...")
        }
    }

    // SAF / Photo Picker launchers (zero broad storage permissions) with real duration probing
    val addMediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val isVid = context.contentResolver.getType(uri)?.startsWith("video/") != false
            scope.launch {
                val (name, durMs) = withContext(Dispatchers.IO) {
                    val nm = queryDisplayName(context, uri) ?: if (isVid) "Klip Video" else "Foto"
                    val d = if (isVid) probeMediaDurationMs(context, uri) else 4000L
                    nm to d
                }
                pushState { st ->
                    val clip = VideoStudioClip(
                        uri = uri.toString(),
                        name = name,
                        isVideo = isVid,
                        durationMs = durMs,
                        trimStartMs = 0L,
                        trimEndMs = durMs
                    )
                    st.copy(clips = st.clips + clip, selectedClipIdx = st.clips.size)
                }
                onShowMessage("Ditambahkan ke timeline: $name")
            }
        }
    }

    val replaceMediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null && state.activeClip != null) {
            val isVid = context.contentResolver.getType(uri)?.startsWith("video/") != false
            scope.launch {
                val (name, durMs) = withContext(Dispatchers.IO) {
                    val nm = queryDisplayName(context, uri) ?: "Media Baru"
                    val d = if (isVid) probeMediaDurationMs(context, uri) else 4000L
                    nm to d
                }
                pushState { st ->
                    if (st.selectedClipIdx !in st.clips.indices) return@pushState st
                    val list = st.clips.toMutableList()
                    list[st.selectedClipIdx] = list[st.selectedClipIdx].copy(
                        uri = uri.toString(),
                        name = name,
                        isVideo = isVid,
                        durationMs = durMs,
                        trimStartMs = 0L,
                        trimEndMs = durMs,
                        isFreeze = false
                    )
                    st.copy(clips = list)
                }
                onShowMessage("Klip diganti dengan: $name")
            }
        }
    }

    val musicPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = queryDisplayName(context, uri) ?: "Musik"
            pushState { it.copy(audioUri = uri.toString(), audioTitle = name, detectedBpm = 0f) }
            onShowMessage("Musik dipasang: $name")
        }
    }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    val rawName = queryDisplayName(context, uri) ?: "CustomFont.ttf"
                    val lower = rawName.lowercase(Locale.US)
                    if (!lower.endsWith(".ttf") && !lower.endsWith(".otf")) {
                        return@withContext null
                    }
                    val fontDir = File(context.cacheDir, "fonts").apply { mkdirs() }
                    val outFile = File(fontDir, "imported_${System.currentTimeMillis()}.${lower.substringAfterLast('.')}")
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            outFile.outputStream().use { output -> input.copyTo(output) }
                        } ?: return@withContext null
                        val tf = Typeface.createFromFile(outFile)
                        rawName to tf
                    }.getOrNull()
                }
                if (result != null) {
                    customTypeface = result.second
                    pushState { it.copy(importedFontName = result.first) }
                    onShowMessage("Font berhasil dimuat: ${result.first}")
                } else {
                    onShowMessage("Pilih file font .ttf atau .otf yang valid.")
                }
            }
        }
    }

    val srtPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty() }.getOrDefault("")
                val lines = AiMusicExportHelper.parseImportedLyrics(raw)
                withContext(Dispatchers.Main) {
                    if (lines.isNotEmpty()) {
                        pushState { st ->
                            st.copy(texts = st.texts + lines.map { VideoStudioTextItem(text = it.text, template = "Subtitle Film", startMs = it.startMs, endMs = it.endMs, karaokeHighlight = true) })
                        }
                        onShowMessage("${lines.size} baris subtitle/lirik diimpor.")
                    } else onShowMessage("File SRT/LRC kosong atau tidak terbaca.")
                }
            }
        }
    }

    val photoMultiPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedPhotos = uris
            onShowMessage("${uris.size} foto siap untuk Kolase & Poster.")
        }
    }

    if (showFullRenderEngine) {
        MediaEditorScreen(
            videos = videos,
            audios = audios,
            initialMode = fullEngineMode,
            initialMedia = state.activeClip?.let { clip ->
                videos.firstOrNull { it.uri == clip.uri } ?: initialMedia
            } ?: initialMedia,
            onBack = { showFullRenderEngine = false },
            onPauseMainPlayer = onPauseMainPlayer,
            onMediaSaved = onMediaSaved,
            onPlayResult = onPlayResult,
            onShowMessage = onShowMessage
        )
        return
    }

    val totalTimelineMs = remember(state.clips) {
        state.clips.sumOf { it.activeDurationMs }.coerceAtLeast(5000L)
    }
    val timelineScrollState = rememberScrollState()
    val density = LocalDensity.current
    val effectiveDpPerSec = TIMELINE_DP_PER_SEC * timelineZoomLevel
    val pxPerSec = remember(density, effectiveDpPerSec) { with(density) { effectiveDpPerSec.dp.toPx() }.coerceAtLeast(1f) }
    val playheadMs by remember(totalTimelineMs, pxPerSec) {
        derivedStateOf {
            ((timelineScrollState.value / pxPerSec) * 1000f).toLong().coerceIn(0L, totalTimelineMs)
        }
    }

    // Keep preview monitor & clip toolbar synced with the clip under the playhead during manual scrubbing
    LaunchedEffect(playheadMs, state.clips, isPlaying) {
        if (!isPlaying && state.clips.size > 1) {
            var acc = 0L
            for (i in state.clips.indices) {
                acc += state.clips[i].activeDurationMs
                if (playheadMs < acc || i == state.clips.lastIndex) {
                    if (state.selectedClipIdx != i) {
                        state = state.copy(selectedClipIdx = i)
                    }
                    break
                }
            }
        }
    }

    fun splitActiveClipAtPlayhead() {
        val c = state.activeClip ?: return
        var clipStartOnTimeline = 0L
        for (i in 0 until state.selectedClipIdx) {
            clipStartOnTimeline += state.clips.getOrNull(i)?.activeDurationMs ?: 0L
        }
        val offsetInClip = playheadMs - clipStartOnTimeline
        val splitPoint = if (offsetInClip in 350L..(c.activeDurationMs - 350L)) {
            c.trimStartMs + offsetInClip
        } else {
            (c.trimStartMs + c.trimEndMs) / 2L
        }
        if (splitPoint - c.trimStartMs < 350L || c.trimEndMs - splitPoint < 350L) {
            onShowMessage("Klip terlalu pendek untuk dibagi.")
            return
        }
        pushState { st ->
            val list = st.clips.toMutableList()
            list[st.selectedClipIdx] = c.copy(trimEndMs = splitPoint)
            list.add(st.selectedClipIdx + 1, c.copy(id = UUID.randomUUID().toString(), trimStartMs = splitPoint))
            st.copy(clips = list, selectedClipIdx = st.selectedClipIdx + 1)
        }
        onShowMessage("Klip dibagi menjadi 2 bagian.")
    }

    fun duplicateActiveClip() {
        val c = state.activeClip ?: return
        pushState { st ->
            val list = st.clips.toMutableList()
            list.add(st.selectedClipIdx + 1, c.copy(id = UUID.randomUUID().toString()))
            st.copy(clips = list, selectedClipIdx = st.selectedClipIdx + 1)
        }
        onShowMessage("Klip disalin.")
    }

    fun deleteActiveClip() {
        if (state.activeClip == null) return
        val willBeEmpty = state.clips.size <= 1
        pushState { st ->
            val list = st.clips.toMutableList()
            list.removeAt(st.selectedClipIdx)
            st.copy(clips = list, selectedClipIdx = st.selectedClipIdx.coerceAtMost((list.size - 1).coerceAtLeast(0)))
        }
        if (willBeEmpty) isClipSelectedMode = false
        onShowMessage("Klip dihapus dari timeline.")
    }

    // Real inline timeline playback advancing playhead, auto-scrolling & syncing active clip
    LaunchedEffect(isPlaying, totalTimelineMs, pxPerSec) {
        if (!isPlaying) return@LaunchedEffect
        val maxScrollPx = ((totalTimelineMs / 1000f) * pxPerSec).toInt().coerceAtLeast(1)
        if (timelineScrollState.value >= maxScrollPx - 2) {
            timelineScrollState.scrollTo(0)
        }
        var lastTickMs = System.currentTimeMillis()
        while (isPlaying) {
            delay(32L)
            val now = System.currentTimeMillis()
            val dtSec = ((now - lastTickMs).coerceIn(1L, 120L)) / 1000f
            lastTickMs = now
            val nextPx = (timelineScrollState.value + (dtSec * pxPerSec)).toInt()
            if (nextPx >= maxScrollPx) {
                timelineScrollState.scrollTo(maxScrollPx)
                isPlaying = false
                break
            }
            timelineScrollState.scrollTo(nextPx)
            val curMs = ((nextPx / pxPerSec) * 1000f).toLong()
            var acc = 0L
            for (i in state.clips.indices) {
                acc += state.clips[i].activeDurationMs
                if (curMs < acc) {
                    if (state.selectedClipIdx != i) {
                        state = state.copy(selectedClipIdx = i)
                        if (state.activeTransition != "Cut") transitionPulse = 0.72f
                    }
                    break
                }
            }
            if (transitionPulse > 0.01f) {
                transitionPulse = (transitionPulse - 0.12f).coerceAtLeast(0f)
            }
        }
    }

    fun freezeActiveClip() {
        val c = state.activeClip ?: return
        pushState { st ->
            val frz = c.copy(
                id = UUID.randomUUID().toString(),
                name = "Freeze_${c.name.take(10)}",
                isVideo = false,
                isFreeze = true,
                trimStartMs = 0L,
                trimEndMs = 3000L,
                durationMs = 3000L
            )
            val list = st.clips.toMutableList()
            list.add(st.selectedClipIdx + 1, frz)
            st.copy(clips = list, selectedClipIdx = st.selectedClipIdx + 1)
        }
        onShowMessage("Freeze frame 3.0d disisipkan.")
    }

    fun saveCurrentDraft() {
        scope.launch {
            val draft = StudioProjectState(
                title = state.projectName,
                clips = state.clips.map { c ->
                    EditorClip(
                        id = c.id, uri = c.uri, name = c.name, isVideo = c.isVideo,
                        originalDurationMs = c.durationMs, trimStartMs = c.trimStartMs, trimEndMs = c.trimEndMs
                    )
                }
            )
            val ok = StudioEditorProjectStore.saveDraft(context, draft)
            if (ok) {
                savedDrafts = StudioEditorProjectStore.listDrafts(context)
            }
            onShowMessage(if (ok) "Draf '${state.projectName}' tersimpan di perangkat." else "Gagal menyimpan draf.")
        }
    }

    fun shareCurrentProject() {
        val shareUri = state.activeClip?.uri
        val parsed = shareUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val canStream = parsed != null && (parsed.scheme == "content" || parsed.scheme == "file")
        val intent = Intent(Intent.ACTION_SEND).apply {
            if (canStream) {
                type = if (state.activeClip?.isVideo == false) "image/*" else "video/*"
                putExtra(Intent.EXTRA_STREAM, parsed)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Proyek ${state.projectName} dibuat dengan LEMBATA PRIME Video Editor Studio.")
            }
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Bagikan Proyek")) }
            .onFailure { onShowMessage("Tidak ada aplikasi berbagi yang tersedia.") }
    }

    if (showProjectHub) {
        VideoEditorProjectHubScreen(
            activeState = state,
            drafts = savedDrafts,
            onBack = onBack,
            onCreateNewProject = {
                pushState { VideoEditorStudioState(projectName = "Proyek ${System.currentTimeMillis() % 1000}") }
                isClipSelectedMode = false
                showProjectHub = false
                activeSection = VideoStudioSection.TIMELINE
                addMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            },
            onResumeActiveEditor = { showProjectHub = false },
            onOpenSection = { sec ->
                activeSection = sec
                isDrawerExpanded = true
                showProjectHub = false
            },
            onOpenFullRenderEngine = {
                onPauseMainPlayer()
                fullEngineMode = "TRIM_VIDEO"
                showProjectHub = false
                showFullRenderEngine = true
            },
            onLoadDraft = { draftId ->
                scope.launch {
                    val loaded = StudioEditorProjectStore.loadDraft(context, draftId)
                    if (loaded != null) {
                        pushState {
                            VideoEditorStudioState(
                                projectName = loaded.title.ifBlank { "Draf" },
                                clips = loaded.clips.map { c ->
                                    VideoStudioClip(
                                        id = c.id,
                                        uri = c.uri,
                                        name = c.name,
                                        isVideo = c.isVideo,
                                        durationMs = c.originalDurationMs.coerceAtLeast(1000L),
                                        trimStartMs = c.trimStartMs,
                                        trimEndMs = c.trimEndMs.coerceAtLeast(c.trimStartMs + 300L)
                                    )
                                }
                            )
                        }
                        showProjectHub = false
                        activeSection = VideoStudioSection.TIMELINE
                        onShowMessage("Draf '${loaded.title}' berhasil dimuat.")
                    } else {
                        onShowMessage("Gagal memuat draf.")
                    }
                }
            },
            onDeleteDraft = { draftId ->
                scope.launch {
                    StudioEditorProjectStore.deleteDraft(context, draftId)
                    savedDrafts = StudioEditorProjectStore.listDrafts(context)
                    onShowMessage("Draf dihapus.")
                }
            },
            onApplyTemplate = { tpl ->
                pushState { st ->
                    st.copy(
                        ratio = tpl.ratio,
                        activeFilter = tpl.filterName,
                        activeTransition = tpl.transitionName,
                        speedCurve = tpl.speedCurve,
                        beatSyncEnabled = tpl.beatSync,
                        texts = st.texts + VideoStudioTextItem(
                            text = tpl.sampleText,
                            template = tpl.category,
                            karaokeHighlight = tpl.category == "Lyric Video"
                        )
                    )
                }
                showProjectHub = false
                activeSection = VideoStudioSection.TIMELINE
                onShowMessage("Template '${tpl.title}' diterapkan!")
            }
        )
        return
    }

    BackHandler {
        when {
            showExportSheet -> showExportSheet = false
            isClipSelectedMode -> isClipSelectedMode = false
            else -> onBack()
        }
    }
    val previewRatio = (state.ratio.ratio ?: (16f / 9f)).coerceIn(0.6f, 2.35f)
    val previewColorFilter = remember(
        state.photoBrightness, state.photoContrast, state.photoSaturation, state.photoWarmth, state.activeFilter
    ) {
        ColorFilter.colorMatrix(
            ColorMatrix(
                VideoEditorCatalogs.buildColorMatrixValues(
                    state.photoBrightness, state.photoContrast, state.photoSaturation, state.photoWarmth, state.activeFilter
                )
            )
        )
    }
    val activeMaskShape = when (state.activeClip?.maskShape ?: MaskShape.NONE) {
        MaskShape.CIRCLE -> CircleShape
        MaskShape.RECT -> RoundedCornerShape(2.dp)
        MaskShape.HEART -> CutCornerShape(24.dp)
        MaskShape.SPLIT -> RoundedCornerShape(topStart = 28.dp, bottomEnd = 28.dp)
        MaskShape.NONE -> RoundedCornerShape(8.dp)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CapCutPalette.Bg)
            .statusBarsPadding()
    ) {
        // CapCut-style Compact Top Bar
        CapCutTopBar(
            projectName = state.projectName,
            resolutionLabel = "${state.exportResolution} • ${state.exportFps}fps",
            ratioLabel = state.ratio.label,
            onBack = onBack,
            onOpenHome = {
                isPlaying = false
                showProjectHub = true
            },
            onResolutionClick = {
                isPlaying = false
                showExportSheet = true
            },
            onExportClick = {
                isPlaying = false
                showExportSheet = true
            }
        )

        // Full-bleed Pure Black Preview Monitor (tap background to exit clip edit mode like CapCut)
        val playProgress = (playheadMs.toFloat() / totalTimelineMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
        val keyframeZoom = if (state.keyframeZoomEnd > 1.01f) {
            state.keyframeZoomStart + (state.keyframeZoomEnd - state.keyframeZoomStart) * playProgress
        } else 1f
        val activeOverlayText = remember(state.texts, playheadMs) {
            state.texts.firstOrNull { playheadMs in it.startMs..it.endMs } ?: state.texts.lastOrNull()
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isDrawerExpanded) Modifier.height(166.dp) else Modifier.weight(1f))
                .background(CapCutPalette.CanvasBg)
                .pointerInput(state.selectedClipIdx, state.clips.isNotEmpty()) {
                    awaitEachGesture {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.size >= 2) {
                                val zoomFactor = event.calculateZoom()
                                if (kotlin.math.abs(zoomFactor - 1f) > 0.015f) {
                                    val idx = state.selectedClipIdx
                                    val cur = state.clips.getOrNull(idx)
                                    if (cur != null) {
                                        val nextZoom = (cur.cropZoom * zoomFactor).coerceIn(1f, 2.5f)
                                        val list = state.clips.toMutableList()
                                        list[idx] = cur.copy(cropZoom = nextZoom)
                                        state = state.copy(clips = list)
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } else if (event.changes.none { it.pressed }) {
                                break
                            }
                        }
                    }
                }
                .clickable(enabled = isClipSelectedMode) { isClipSelectedMode = false },
            contentAlignment = Alignment.Center
        ) {
            val active = state.activeClip
            Box(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .fillMaxHeight(if (isDrawerExpanded) 0.94f else 0.92f)
                    .aspectRatio(previewRatio, matchHeightConstraintsFirst = true)
                    .clip(activeMaskShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF1A1D26), Color(0xFF11131A), Color(0xFF0A0B0F))
                        )
                    )
                    .graphicsLayer {
                        if (active != null) {
                            alpha = active.opacity.coerceIn(0.15f, 1f)
                            rotationZ = active.rotationDeg.toFloat()
                            val combinedZoom = active.cropZoom * keyframeZoom
                            scaleX = combinedZoom * (if (active.flipH) -1f else 1f)
                            scaleY = combinedZoom * (if (active.flipV) -1f else 1f)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val thumb = previewThumb
                if (thumb != null && !thumb.isRecycled) {
                    Image(
                        bitmap = thumb.asImageBitmap(),
                        contentDescription = active?.name ?: "Pratinjau media",
                        contentScale = ContentScale.Crop,
                        colorFilter = previewColorFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.2f)))
                }
                Box(modifier = Modifier.fillMaxSize().background(VideoEditorCatalogs.filterTint(state.activeFilter)))
                if (transitionPulse > 0.01f) {
                    val pulseColor = when (state.activeTransition) {
                        "Flash White" -> Color.White
                        "Black Dip" -> Color.Black
                        else -> CapCutPalette.Accent
                    }
                    Box(modifier = Modifier.fillMaxSize().background(pulseColor.copy(alpha = transitionPulse * 0.65f)))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(8.dp)) {
                    if (thumb == null) {
                        Icon(Icons.Default.Movie, contentDescription = null, tint = CapCutPalette.Accent)
                        Text(
                            active?.name ?: "Belum ada media",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    activeOverlayText?.let { latestText ->
                        Text(
                            latestText.text,
                            color = if (latestText.karaokeHighlight) CapCutPalette.TextTrack else Color.White,
                            fontFamily = customTypeface?.let { FontFamily(it) } ?: FontFamily.Default,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                if (active?.chromaKeyEnabled == true) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    ) {
                        Text(
                            "CHROMA",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            color = AiStudioColors.Green,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
                if (state.showWatermark) {
                    Text(
                        "LEMBATA",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                    )
                }
                if (previewGuideMode > 0) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (previewGuideMode == 1) {
                            val gridColor = Color.White.copy(alpha = 0.42f)
                            val strokeW = 1.dp.toPx()
                            drawLine(gridColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), strokeW)
                            drawLine(gridColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), strokeW)
                            drawLine(gridColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), strokeW)
                            drawLine(gridColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), strokeW)
                            drawCircle(CapCutPalette.Accent.copy(alpha = 0.65f), radius = 3.dp.toPx(), center = Offset(size.width / 2f, size.height / 2f))
                        } else {
                            // Vertical/social safe-zone frame (avoids top status bar, bottom caption & right action icons)
                            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            val left = size.width * 0.08f
                            val top = size.height * 0.12f
                            val safeW = size.width * 0.78f
                            val safeH = size.height * 0.66f
                            drawRect(
                                color = CapCutPalette.Accent.copy(alpha = 0.72f),
                                topLeft = Offset(left, top),
                                size = Size(safeW, safeH),
                                style = Stroke(width = 1.4.dp.toPx(), pathEffect = dash)
                            )
                        }
                    }
                }
            }
            if (active != null && (active.cropZoom > 1.02f || active.rotationDeg != 0)) {
                Surface(
                    onClick = {
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            if (st.selectedClipIdx in list.indices) {
                                list[st.selectedClipIdx] = list[st.selectedClipIdx].copy(cropZoom = 1f, rotationDeg = 0)
                            }
                            st.copy(clips = list)
                        }
                        onShowMessage("Zoom & rotasi klip direset (1× / 0°).")
                    },
                    color = Color.Black.copy(alpha = 0.68f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 8.dp)
                        .minimumInteractiveComponentSize()
                        .border(0.75.dp, CapCutPalette.Accent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .testTag("ve_preview_reset_transform_btn")
                ) {
                    Text(
                        text = "${String.format(Locale.US, "%.2f", active.cropZoom)}×${if (active.rotationDeg != 0) " • ${active.rotationDeg}°" else ""} ↺",
                        color = CapCutPalette.Accent,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            // Subtle floating clickable ratio & framing guide chips in top-left of preview monitor
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = {
                        val ratios = EditorAspectRatio.entries
                        val next = ratios[(ratios.indexOf(state.ratio) + 1) % ratios.size]
                        pushState { it.copy(ratio = next) }
                        onShowMessage("Rasio kanvas: ${next.label}")
                    },
                    color = Color.Black.copy(alpha = 0.58f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ve_preview_ratio_chip")
                ) {
                    Text(
                        text = state.ratio.label,
                        color = CapCutPalette.Accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    onClick = {
                        previewGuideMode = (previewGuideMode + 1) % 3
                        val msg = when (previewGuideMode) {
                            1 -> "Panduan bingkai: Kisi 3×3 aktif."
                            2 -> "Panduan bingkai: Zona Aman Reels/TikTok aktif."
                            else -> "Panduan bingkai disembunyikan."
                        }
                        onShowMessage(msg)
                    },
                    color = if (previewGuideMode > 0) CapCutPalette.Accent.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.58f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(
                            0.7.dp,
                            if (previewGuideMode > 0) CapCutPalette.Accent.copy(alpha = 0.7f) else Color.Transparent,
                            RoundedCornerShape(6.dp)
                        )
                        .testTag("ve_preview_grid_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Default.GridOn,
                            contentDescription = "Ganti panduan bingkai",
                            tint = if (previewGuideMode > 0) CapCutPalette.Accent else Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = when (previewGuideMode) {
                                1 -> "3×3"
                                2 -> "Aman"
                                else -> "Kisi"
                            },
                            color = if (previewGuideMode > 0) CapCutPalette.Accent else Color.White.copy(alpha = 0.8f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            // Subtle floating filter/transition status badge
            Surface(
                color = Color.Black.copy(alpha = 0.58f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "${state.activeFilter} • ${state.activeTransition}" +
                        if (state.activeEffect != "Tanpa Efek") " • ${state.activeEffect}" else "",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            IconButton(
                onClick = {
                    isPlaying = false
                    onPauseMainPlayer()
                    fullEngineMode = "TRIM_VIDEO"
                    showFullRenderEngine = true
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp)
            ) {
                Icon(
                    Icons.Default.Fullscreen,
                    contentDescription = "Buka mesin render penuh",
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // CapCut Transport Row (Live Timecode | Inline Play/Pause | Keyframe/Undo/Redo/Fullscreen)
        CapCutTransportRow(
            playheadMs = playheadMs,
            totalDurationMs = totalTimelineMs,
            isPlaying = isPlaying,
            keyframeActive = state.keyframeZoomEnd > 1.01f,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            hasActiveClip = state.clips.isNotEmpty(),
            clipCount = state.clips.size,
            selectedClipIdx = state.selectedClipIdx,
            beatSyncActive = state.beatSyncEnabled && state.detectedBpm > 30f,
            onPlayPause = {
                if (state.clips.isEmpty()) {
                    onShowMessage("Tambahkan klip media terlebih dahulu.")
                } else {
                    isPlaying = !isPlaying
                }
            },
            onSeekStepMs = { deltaMs ->
                isPlaying = false
                val targetMs = (playheadMs + deltaMs).coerceIn(0L, totalTimelineMs.coerceAtLeast(0L))
                val pxPerMs = (effectiveDpPerSec * density.density) / 1000f
                val targetPx = (targetMs * pxPerMs).toInt().coerceIn(0, timelineScrollState.maxValue)
                scope.launch { timelineScrollState.animateScrollTo(targetPx) }
            },
            onJumpStart = {
                isPlaying = false
                scope.launch { timelineScrollState.animateScrollTo(0) }
                onShowMessage("Kembali ke awal video.")
            },
            onJumpNextBeat = {
                if (state.detectedBpm > 30f) {
                    isPlaying = false
                    val beatMs = (60_000f / state.detectedBpm).toLong().coerceAtLeast(250L)
                    val nextBeatIdx = (playheadMs / beatMs) + 1L
                    val targetMs = (nextBeatIdx * beatMs).coerceIn(0L, totalTimelineMs.coerceAtLeast(0L))
                    val pxPerMs = (effectiveDpPerSec * density.density) / 1000f
                    val targetPx = (targetMs * pxPerMs).toInt().coerceIn(0, timelineScrollState.maxValue)
                    scope.launch { timelineScrollState.animateScrollTo(targetPx) }
                    onShowMessage("Lompat ke beat #${nextBeatIdx + 1} (${state.detectedBpm.toInt()} BPM).")
                }
            },
            onPrevClip = {
                val targetIdx = (state.selectedClipIdx - 1).coerceAtLeast(0)
                if (targetIdx != state.selectedClipIdx && targetIdx in state.clips.indices) {
                    isPlaying = false
                    state = state.copy(selectedClipIdx = targetIdx)
                    isClipSelectedMode = true
                    val startMs = state.clips.take(targetIdx).sumOf { it.activeDurationMs }
                    val pxPerMs = (effectiveDpPerSec * density.density) / 1000f
                    val targetPx = (startMs * pxPerMs).toInt().coerceIn(0, timelineScrollState.maxValue)
                    scope.launch { timelineScrollState.animateScrollTo(targetPx) }
                }
            },
            onNextClip = {
                val targetIdx = (state.selectedClipIdx + 1).coerceAtMost((state.clips.size - 1).coerceAtLeast(0))
                if (targetIdx != state.selectedClipIdx && targetIdx in state.clips.indices) {
                    isPlaying = false
                    state = state.copy(selectedClipIdx = targetIdx)
                    isClipSelectedMode = true
                    val startMs = state.clips.take(targetIdx).sumOf { it.activeDurationMs }
                    val pxPerMs = (effectiveDpPerSec * density.density) / 1000f
                    val targetPx = (startMs * pxPerMs).toInt().coerceIn(0, timelineScrollState.maxValue)
                    scope.launch { timelineScrollState.animateScrollTo(targetPx) }
                }
            },
            onQuickSplit = { splitActiveClipAtPlayhead() },
            onToggleKeyframe = {
                val activeKf = state.keyframeZoomEnd > 1.01f
                pushState { it.copy(keyframeZoomStart = 1f, keyframeZoomEnd = if (activeKf) 1f else 1.22f) }
                onShowMessage(if (activeKf) "Keyframe zoom dinonaktifkan." else "Keyframe zoom 1.0× → 1.22× ditambahkan!")
            },
            onUndo = {
                if (undoStack.isNotEmpty()) {
                    isPlaying = false
                    redoStack.add(state)
                    state = undoStack.removeAt(undoStack.lastIndex)
                }
            },
            onRedo = {
                if (redoStack.isNotEmpty()) {
                    isPlaying = false
                    undoStack.add(state)
                    state = redoStack.removeAt(redoStack.lastIndex)
                }
            },
            onFullscreen = {
                isPlaying = false
                onPauseMainPlayer()
                fullEngineMode = "TRIM_VIDEO"
                showFullRenderEngine = true
            }
        )

        // CapCut Scrubbable Multi-Track Timeline Strip with Ruler, Drag-Trim Handles & Transition Diamonds
        CapCutMultiTrackTimeline(
            state = state,
            previewThumb = previewThumb,
            isClipSelectedMode = isClipSelectedMode,
            timelineScrollState = timelineScrollState,
            dpPerSec = effectiveDpPerSec,
            zoomLabel = String.format(Locale.US, "%.1f×", timelineZoomLevel).replace(".0×", "×"),
            onCycleZoom = {
                val levels = listOf(0.7f, 1.0f, 1.5f, 2.0f)
                val next = levels[(levels.indexOfFirst { kotlin.math.abs(it - timelineZoomLevel) < 0.08f } + 1) % levels.size]
                timelineZoomLevel = next
                onShowMessage("Zoom timeline: ${next}×")
            },
            onPinchZoomScale = { factor ->
                timelineZoomLevel = (timelineZoomLevel * factor).coerceIn(0.6f, 2.5f)
            },
            onSelectClip = { idx ->
                isPlaying = false
                state = state.copy(selectedClipIdx = idx)
                isClipSelectedMode = true
            },
            onTrimClipEdge = { deltaStartMs, deltaEndMs ->
                isPlaying = false
                val idx = state.selectedClipIdx
                val c = state.clips.getOrNull(idx) ?: return@CapCutMultiTrackTimeline
                val maxDur = c.durationMs.coerceAtLeast(1000L)
                val nextStart = (c.trimStartMs + deltaStartMs).coerceIn(0L, (c.trimEndMs - 400L).coerceAtLeast(0L))
                val nextEnd = (c.trimEndMs + deltaEndMs).coerceIn((nextStart + 400L).coerceAtMost(maxDur), maxDur)
                if (nextStart != c.trimStartMs || nextEnd != c.trimEndMs) {
                    val list = state.clips.toMutableList()
                    list[idx] = c.copy(trimStartMs = nextStart, trimEndMs = nextEnd)
                    state = state.copy(clips = list)
                }
            },
            onTransitionClick = { idx ->
                isPlaying = false
                state = state.copy(selectedClipIdx = idx)
                isClipSelectedMode = false
                activeSection = VideoStudioSection.EFFECTS
                isDrawerExpanded = true
                onShowMessage("Pilih efek transisi antar klip.")
            },
            onCoverClick = {
                isPlaying = false
                isClipSelectedMode = false
                activeSection = VideoStudioSection.PHOTO
                isDrawerExpanded = true
                onShowMessage("Atur Sampul / Thumbnail di tab Foto.")
            },
            onToggleMute = {
                val c = state.activeClip ?: return@CapCutMultiTrackTimeline
                val nextVol = if (c.volume <= 0.05f) 1f else 0f
                pushState { st ->
                    val list = st.clips.toMutableList()
                    if (st.selectedClipIdx in list.indices) {
                        list[st.selectedClipIdx] = list[st.selectedClipIdx].copy(volume = nextVol)
                    }
                    st.copy(clips = list)
                }
                onShowMessage(if (nextVol == 0f) "Audio klip dibisukan." else "Audio klip diaktifkan.")
            },
            onAddClip = { addMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
            onAddOverlay = {
                pushState { it.copy(overlayCount = it.overlayCount + 1) }
                onShowMessage("Layer overlay ditambahkan (${state.overlayCount + 1}).")
            },
            onClearOverlay = {
                if (state.overlayCount > 0) {
                    val nextCount = (state.overlayCount - 1).coerceAtLeast(0)
                    pushState { it.copy(overlayCount = nextCount) }
                    onShowMessage(if (nextCount == 0) "Semua layer overlay dihapus." else "Overlay dikurangi ($nextCount tersisa).")
                }
            },
            onJumpToAudio = {
                isClipSelectedMode = false
                activeSection = VideoStudioSection.AUDIO
                isDrawerExpanded = true
            },
            onJumpToText = {
                isClipSelectedMode = false
                activeSection = VideoStudioSection.TEXT_LYRICS
                isDrawerExpanded = true
            },
            onSelectTextMs = { textStartMs ->
                isPlaying = false
                isClipSelectedMode = false
                activeSection = VideoStudioSection.TEXT_LYRICS
                isDrawerExpanded = true
                val pxPerMs = (effectiveDpPerSec * density.density) / 1000f
                val targetPx = (textStartMs.coerceIn(0L, totalTimelineMs) * pxPerMs).toInt().coerceIn(0, timelineScrollState.maxValue)
                scope.launch { timelineScrollState.animateScrollTo(targetPx) }
            }
        )

        // Contextual Rounded Tool Drawer (collapsible for wide canvas editing)
        Column(
            modifier = Modifier
                .then(if (isDrawerExpanded) Modifier.weight(1f) else Modifier.height(44.dp))
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(CapCutPalette.Surface)
                .border(
                    width = 0.8.dp,
                    color = CapCutPalette.Hairline,
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { isDrawerExpanded = !isDrawerExpanded }
                    .padding(horizontal = 14.dp, vertical = 5.dp)
                    .testTag("ve_drawer_toggle_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isClipSelectedMode && state.activeClip != null) "Edit Klip • ${state.activeClip?.name}" else activeSection.fullTitle,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.clips.isNotEmpty()) {
                        val totalDurSec = state.clips.sumOf { it.activeDurationMs } / 1000.0
                        Text(
                            text = "${state.clips.size} klip • ${String.format(Locale.US, "%.1fd", totalDurSec)}" +
                                if (state.overlayCount > 0) " • ${state.overlayCount} PIP" else "",
                            color = CapCutPalette.Muted,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.25f))
                )
                Row(
                    modifier = Modifier.weight(0.55f),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${activeSection.number}/09",
                        color = CapCutPalette.Accent,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        if (isDrawerExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                        contentDescription = if (isDrawerExpanded) "Tutup panel alat" else "Buka panel alat",
                        tint = CapCutPalette.Muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (isDrawerExpanded) {
            HorizontalDivider(color = CapCutPalette.Hairline.copy(alpha = 0.65f), thickness = 0.6.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeSection) {
                VideoStudioSection.TIMELINE -> VideoTimelineTab(
                    state = state,
                    onNewProject = {
                        pushState { VideoEditorStudioState(projectName = "Proyek ${System.currentTimeMillis() % 1000}") }
                        onShowMessage("Proyek baru dibuat.")
                    },
                    onAddClip = { addMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    onAddOverlay = {
                        pushState { it.copy(overlayCount = it.overlayCount + 1) }
                        onShowMessage("Layer overlay ditambahkan (${state.overlayCount + 1}).")
                    },
                    onSelectClip = { idx ->
                        state = state.copy(selectedClipIdx = idx)
                        isClipSelectedMode = true
                    },
                    onSplitClip = { splitActiveClipAtPlayhead() },
                    onDuplicateClip = { duplicateActiveClip() },
                    onDeleteClip = { deleteActiveClip() },
                    onReplaceClip = { replaceMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    onFreezeClip = { freezeActiveClip() },
                    onUpdateClip = { fn ->
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            if (st.selectedClipIdx in list.indices) list[st.selectedClipIdx] = fn(list[st.selectedClipIdx])
                            st.copy(clips = list)
                        }
                    },
                    onUpdateRatio = { r -> pushState { it.copy(ratio = r) } },
                    onJumpToAudio = { activeSection = VideoStudioSection.AUDIO },
                    onJumpToText = { activeSection = VideoStudioSection.TEXT_LYRICS },
                    onOpenFullEngine = {
                        onPauseMainPlayer()
                        fullEngineMode = "TRIM_VIDEO"
                        showFullRenderEngine = true
                    }
                )

                VideoStudioSection.AI_VIDEO -> VideoAiAutomationTab(
                    state = state,
                    aiViewModel = aiViewModel,
                    onRunAutoCutBeat = {
                        val beatMs = if (state.detectedBpm > 30f) (60_000.0 / state.detectedBpm * 4.0).toLong().coerceIn(800L, 4500L) else 2000L
                        pushState { st ->
                            val updated = st.clips.map { c ->
                                val end = (c.trimStartMs + beatMs).coerceAtMost(c.durationMs)
                                c.copy(trimEndMs = end.coerceAtLeast(c.trimStartMs + 400L))
                            }
                            st.copy(clips = updated, beatSyncEnabled = true)
                        }
                        onShowMessage("AutoCut menyelaraskan semua klip ke ${beatMs / 1000.0}d/potongan!")
                    },
                    onAutoReframe = { r ->
                        pushState { st ->
                            val list = st.clips.map { it.copy(cropZoom = if (r.ratio != null && r.ratio < 1f) 1.18f else 1.0f) }
                            st.copy(ratio = r, clips = list)
                        }
                        onShowMessage("Auto Reframe diatur ke ${r.label}.")
                    },
                    onGenerateShortClipCut = {
                        pushState { st ->
                            var budget = 15_000L
                            val kept = mutableListOf<VideoStudioClip>()
                            for (c in st.clips) {
                                if (budget <= 0L) break
                                val take = c.activeDurationMs.coerceAtMost(budget)
                                kept.add(c.copy(trimEndMs = c.trimStartMs + take))
                                budget -= take
                            }
                            st.copy(clips = kept, selectedClipIdx = 0)
                        }
                        onShowMessage("Highlight klip pendek ≤15 detik selesai disusun!")
                    },
                    onApplyPlanCaptions = { plan ->
                        pushState { st ->
                            var cursor = 0L
                            val newTexts = plan.scenes.mapNotNull { sc ->
                                val textVal = sc.overlayText.ifBlank { sc.narration }.trim()
                                if (textVal.isEmpty()) return@mapNotNull null
                                val start = cursor
                                val end = start + sc.durationSec * 1000L
                                cursor = end
                                VideoStudioTextItem(
                                    text = textVal,
                                    template = "Subtitle Film",
                                    animation = "Fade In",
                                    startMs = start,
                                    endMs = end,
                                    karaokeHighlight = true
                                )
                            }
                            st.copy(projectName = plan.title.take(24), texts = newTexts)
                        }
                        onShowMessage("Subtitle storyboard AI (${plan.scenes.size} adegan) dipasang ke timeline.")
                    },
                    onSpeakHook = { speakTts(it) },
                    onAddImageClipToTimeline = { uriStr, label, durationSec ->
                        val durMs = (durationSec.coerceIn(2, 10) * 1000L)
                        pushState { st ->
                            val clip = VideoStudioClip(
                                uri = uriStr,
                                name = label,
                                isVideo = false,
                                durationMs = durMs,
                                trimStartMs = 0L,
                                trimEndMs = durMs
                            )
                            st.copy(clips = st.clips + clip, selectedClipIdx = st.clips.size)
                        }
                        onShowMessage("Gambar AI ditambahkan ke timeline ($label).")
                    },
                    onMediaSaved = onMediaSaved,
                    onPlayVideo = { uriStr, fileName -> onPlayResult(uriStr, fileName, true) }
                )

                VideoStudioSection.AUDIO -> VideoAudioMusicTab(
                    state = state,
                    isDetectingBeat = isDetectingBeat,
                    onAddMusic = { musicPickerLauncher.launch(arrayOf("audio/*")) },
                    onExtractAudio = {
                        onPauseMainPlayer()
                        fullEngineMode = "TRIM_AUDIO"
                        showFullRenderEngine = true
                    },
                    onOpenVoiceover = {
                        onPauseMainPlayer()
                        fullEngineMode = "TRIM_AUDIO"
                        showFullRenderEngine = true
                    },
                    onApplySfx = { sfx ->
                        scope.launch {
                            MediaEditorEngine.generateSfxWav(context, sfx).onSuccess { (uri, _) ->
                                pushState { it.copy(audioUri = uri, audioTitle = "SFX_${sfx.label}.wav", detectedBpm = 0f, beatSyncEnabled = false) }
                                onShowMessage("SFX '${sfx.label}' ditambahkan!")
                            }.onFailure { onShowMessage(it.message ?: "Gagal membuat SFX.") }
                        }
                    },
                    onUpdateState = { fn -> pushState(fn) },
                    onDetectBeat = {
                        if (state.audioUri.isBlank()) {
                            onShowMessage("Tambahkan musik terlebih dahulu untuk deteksi BPM.")
                            return@VideoAudioMusicTab
                        }
                        isDetectingBeat = true
                        scope.launch {
                            val res = TempoDetectorEngine.analyze(context, state.audioUri, state.audioTitle)
                            isDetectingBeat = false
                            res.onSuccess { t ->
                                pushState { it.copy(detectedBpm = t.bpm, beatSyncEnabled = true) }
                                onShowMessage("BPM terdeteksi: ${String.format(Locale.US, "%.1f", t.bpm)} BPM")
                            }.onFailure { onShowMessage("Gagal deteksi BPM: ${it.message}") }
                        }
                    },
                    onSpeakTts = { speakTts(it) }
                )

                VideoStudioSection.TEXT_LYRICS -> VideoTextLyricsTab(
                    state = state,
                    aiViewModel = aiViewModel,
                    onAddText = { txt, tpl, anim, eff, kar ->
                        pushState { it.copy(texts = it.texts + VideoStudioTextItem(text = txt, template = tpl, animation = anim, effect = eff, karaokeHighlight = kar)) }
                        onShowMessage("Teks ditambahkan ke layer.")
                    },
                    onDeleteText = { id -> pushState { st -> st.copy(texts = st.texts.filterNot { it.id == id }) } },
                    onAutoCaptionFromScript = { script ->
                        val lines = script.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        pushState { st ->
                            val newItems = lines.mapIndexed { idx, line ->
                                VideoStudioTextItem(text = line, template = "Subtitle Film", startMs = idx * 2500L, endMs = (idx + 1) * 2500L, karaokeHighlight = true)
                            }
                            st.copy(texts = st.texts + newItems)
                        }
                        onShowMessage("${lines.size} baris Auto Caption dibuat.")
                    },
                    onApplyTranslatedSubtitles = { translated ->
                        pushState { st ->
                            val updated = st.texts.mapIndexed { idx, item ->
                                val repl = translated.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: item.text
                                item.copy(text = repl)
                            }
                            st.copy(texts = updated)
                        }
                        onShowMessage("Subtitle di timeline diperbarui dengan hasil terjemahan AI.")
                    },
                    onImportFont = { fontPickerLauncher.launch(arrayOf("*/*")) },
                    onImportSrt = { srtPickerLauncher.launch(arrayOf("text/*", "application/x-subrip", "*/*")) },
                    onSpeakTts = { speakTts(it) }
                )

                VideoStudioSection.EFFECTS -> VideoEffectsTab(state = state, onUpdateState = { pushState(it) })
                VideoStudioSection.ANIMATION -> VideoAnimationMotionTab(state = state, onUpdateState = { pushState(it) })
                VideoStudioSection.PHOTO -> VideoPhotoEditorTab(
                    state = state,
                    selectedPhotos = selectedPhotos,
                    customTypeface = customTypeface,
                    onPickPhotos = { photoMultiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onUpdateState = { pushState(it) },
                    onMediaSaved = onMediaSaved,
                    onShowMessage = onShowMessage
                )
                VideoStudioSection.TEMPLATES -> VideoTemplatesTab { tpl ->
                    pushState { st ->
                        st.copy(
                            ratio = tpl.ratio,
                            activeFilter = tpl.filterName,
                            activeTransition = tpl.transitionName,
                            speedCurve = tpl.speedCurve,
                            beatSyncEnabled = tpl.beatSync,
                            texts = st.texts + VideoStudioTextItem(text = tpl.sampleText, template = tpl.category, karaokeHighlight = tpl.category == "Lyric Video")
                        )
                    }
                    activeSection = VideoStudioSection.TIMELINE
                    onShowMessage("Template '${tpl.title}' diterapkan!")
                }
                VideoStudioSection.EXPORT -> VideoExportShareTab(
                    state = state,
                    deviceReport = deviceReport,
                    onUpdateState = { pushState(it) },
                    onSaveDraft = { saveCurrentDraft() },
                    onOpenRenderExport = {
                        onPauseMainPlayer()
                        fullEngineMode = "TRIM_VIDEO"
                        showFullRenderEngine = true
                    },
                    onDirectShare = { shareCurrentProject() }
                )
                }
                Spacer(Modifier.height(18.dp))
            }
            }
        }

        // Dual-mode Sticky CapCut Bottom Toolbar (Top-level <-> Contextual Clip Actions)
        CapCutBottomToolbar(
            activeSection = activeSection,
            isClipSelectedMode = isClipSelectedMode,
            hasActiveClip = state.activeClip != null,
            onSelectSection = { sec ->
                activeSection = sec
                isDrawerExpanded = true
            },
            onExitClipMode = { isClipSelectedMode = false },
            onClipAction = { action ->
                when (action) {
                    CapCutClipAction.SPLIT -> splitActiveClipAtPlayhead()
                    CapCutClipAction.SPEED -> {
                        val speeds = listOf(0.5f, 1.0f, 1.5f, 2.0f)
                        val cur = state.activeClip?.speed ?: 1f
                        val next = speeds[(speeds.indexOfFirst { kotlin.math.abs(it - cur) < 0.05f } + 1) % speeds.size]
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            if (st.selectedClipIdx in list.indices) list[st.selectedClipIdx] = list[st.selectedClipIdx].copy(speed = next)
                            st.copy(clips = list)
                        }
                        onShowMessage("Kecepatan klip: ${next}×")
                    }
                    CapCutClipAction.VOLUME -> {
                        val cur = state.activeClip?.volume ?: 1f
                        val next = when {
                            cur <= 0.05f -> 0.5f
                            cur <= 0.6f -> 1.0f
                            else -> 0f
                        }
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            if (st.selectedClipIdx in list.indices) list[st.selectedClipIdx] = list[st.selectedClipIdx].copy(volume = next)
                            st.copy(clips = list)
                        }
                        onShowMessage("Volume klip: ${(next * 100).toInt()}%")
                    }
                    CapCutClipAction.ANIMATION -> {
                        isClipSelectedMode = false
                        activeSection = VideoStudioSection.ANIMATION
                        isDrawerExpanded = true
                    }
                    CapCutClipAction.DELETE -> deleteActiveClip()
                    CapCutClipAction.DUPLICATE -> duplicateActiveClip()
                    CapCutClipAction.REPLACE -> replaceMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    CapCutClipAction.ROTATE -> {
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            if (st.selectedClipIdx in list.indices) {
                                val c = list[st.selectedClipIdx]
                                list[st.selectedClipIdx] = c.copy(rotationDeg = (c.rotationDeg + 90) % 360)
                            }
                            st.copy(clips = list)
                        }
                        onShowMessage("Klip diputar 90°.")
                    }
                    CapCutClipAction.FLIP -> {
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            if (st.selectedClipIdx in list.indices) {
                                val c = list[st.selectedClipIdx]
                                list[st.selectedClipIdx] = c.copy(flipH = !c.flipH)
                            }
                            st.copy(clips = list)
                        }
                        onShowMessage("Flip horizontal diperbarui.")
                    }
                    CapCutClipAction.CROP -> {
                        val zooms = listOf(1.0f, 1.25f, 1.5f)
                        val cur = state.activeClip?.cropZoom ?: 1f
                        val next = zooms[(zooms.indexOfFirst { kotlin.math.abs(it - cur) < 0.08f } + 1) % zooms.size]
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            if (st.selectedClipIdx in list.indices) list[st.selectedClipIdx] = list[st.selectedClipIdx].copy(cropZoom = next)
                            st.copy(clips = list)
                        }
                        onShowMessage("Crop zoom: ${next}×")
                    }
                    CapCutClipAction.MASK -> {
                        val masks = MaskShape.entries
                        val cur = state.activeClip?.maskShape ?: MaskShape.NONE
                        val next = masks[(masks.indexOf(cur) + 1) % masks.size]
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            if (st.selectedClipIdx in list.indices) list[st.selectedClipIdx] = list[st.selectedClipIdx].copy(maskShape = next)
                            st.copy(clips = list)
                        }
                        onShowMessage("Mask klip: ${next.label}")
                    }
                    CapCutClipAction.CHROMA -> {
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            if (st.selectedClipIdx in list.indices) {
                                val c = list[st.selectedClipIdx]
                                list[st.selectedClipIdx] = c.copy(chromaKeyEnabled = !c.chromaKeyEnabled)
                            }
                            st.copy(clips = list)
                        }
                        onShowMessage("Chroma Key diperbarui.")
                    }
                    CapCutClipAction.FREEZE -> freezeActiveClip()
                    CapCutClipAction.REVERSE -> {
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            if (st.selectedClipIdx in list.indices) {
                                val c = list[st.selectedClipIdx]
                                list[st.selectedClipIdx] = c.copy(reversed = !c.reversed)
                            }
                            st.copy(clips = list)
                        }
                        onShowMessage("Mode putar mundur diperbarui.")
                    }
                    CapCutClipAction.STABILIZE -> {
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            if (st.selectedClipIdx in list.indices) {
                                val c = list[st.selectedClipIdx]
                                list[st.selectedClipIdx] = c.copy(stabilized = !c.stabilized)
                            }
                            st.copy(clips = list)
                        }
                        onShowMessage("Stabilisasi klip diperbarui.")
                    }
                    CapCutClipAction.BLEND -> {
                        val blends = BlendModePreset.entries
                        val cur = state.activeClip?.blendMode ?: BlendModePreset.NORMAL
                        val next = blends[(blends.indexOf(cur) + 1) % blends.size]
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            if (st.selectedClipIdx in list.indices) list[st.selectedClipIdx] = list[st.selectedClipIdx].copy(blendMode = next)
                            st.copy(clips = list)
                        }
                        onShowMessage("Blend mode: ${next.label}")
                    }
                }
            }
        )
    }

    if (showExportSheet) {
        VideoEditorCapCutExportSheet(
            state = state,
            deviceReport = deviceReport,
            onDismiss = { showExportSheet = false },
            onUpdateState = { pushState(it) },
            onSaveDraft = { saveCurrentDraft() },
            onOpenCloudSyncTab = {
                isClipSelectedMode = false
                activeSection = VideoStudioSection.EXPORT
                isDrawerExpanded = true
            },
            onDirectShare = { shareCurrentProject() },
            onRenderMp4 = {
                onPauseMainPlayer()
                fullEngineMode = "TRIM_VIDEO"
                showFullRenderEngine = true
            }
        )
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()

private fun probeMediaDurationMs(context: android.content.Context, uri: Uri): Long {
    val mmr = MediaMetadataRetriever()
    return try {
        mmr.setDataSource(context, uri)
        val raw = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        (raw ?: 8000L).coerceAtLeast(1000L)
    } catch (_: Exception) {
        8000L
    } finally {
        runCatching { mmr.release() }
    }
}

private fun loadPreviewThumbnail(context: android.content.Context, uri: Uri, isVideo: Boolean): Bitmap? = runCatching {
    if (isVideo) {
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            val raw = mmr.getFrameAtTime(200_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return null
            val scale = minOf(640f / raw.width.coerceAtLeast(1), 360f / raw.height.coerceAtLeast(1), 1f)
            if (scale < 1f) {
                val scaled = Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt().coerceAtLeast(1), (raw.height * scale).toInt().coerceAtLeast(1), true)
                if (scaled !== raw) raw.recycle()
                scaled
            } else raw
        } finally {
            runCatching { mmr.release() }
        }
    } else {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while ((opts.outWidth / sample) > 640 || (opts.outHeight / sample) > 360) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    }
}.getOrNull()
