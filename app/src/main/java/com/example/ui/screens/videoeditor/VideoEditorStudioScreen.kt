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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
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
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf("") }
    // Inline CapCut quick panels: SPEED, VOLUME, OPACITY, MASK, BLEND, TRANSFORM, CHROMA, ANIMATION, TRANSITION, CANVAS, ADJUST, STICKER, TEXT_QUICK
    var activeQuickPanel by remember { mutableStateOf<String?>(null) }
    var transitionSeamIdx by remember { mutableStateOf(0) }
    var showInlineFullscreen by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var timelineZoomLevel by remember { mutableStateOf(1.0f) }
    var transitionPulse by remember { mutableStateOf(0f) }
    var activeTransitionLabel by remember { mutableStateOf("Cut") }
    var isClipSelectedMode by remember { mutableStateOf(false) }
    // Match CapCut Android: large pure-black preview monitor & timeline by default; tool drawer opens when a tool tab is tapped
    var isDrawerExpanded by remember { mutableStateOf(false) }
    var savedDrafts by remember { mutableStateOf<List<StudioDraftSummary>>(emptyList()) }
    var fullEngineMode by remember { mutableStateOf(initialMode) }
    var activeSection by remember { mutableStateOf(VideoStudioSection.TIMELINE) }
    var selectedPhotos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var customTypeface by remember { mutableStateOf<Typeface?>(null) }
    var previewThumb by remember { mutableStateOf<Bitmap?>(null) }
    var clipThumbs by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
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

    // Load real preview frames for every clip in timeline cleanly off main thread (CapCut Android filmstrip parity)
    val activePreviewUri = state.activeClip?.uri
    val activePreviewIsVideo = state.activeClip?.isVideo ?: true
    val clipUriKey = remember(state.clips) { state.clips.joinToString("|") { "${it.uri}:${it.isVideo}" } }
    LaunchedEffect(clipUriKey) {
        val missing = state.clips.filter { it.uri.isNotBlank() && it.uri !in clipThumbs }.distinctBy { it.uri }
        if (missing.isEmpty()) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            missing.mapNotNull { clip ->
                val bmp = loadPreviewThumbnail(context, Uri.parse(clip.uri), clip.isVideo)
                if (bmp != null) clip.uri to bmp else null
            }.toMap()
        }
        if (loaded.isNotEmpty()) {
            clipThumbs = clipThumbs + loaded
        }
    }
    LaunchedEffect(activePreviewUri, activePreviewIsVideo, clipThumbs) {
        if (activePreviewUri.isNullOrBlank()) {
            previewThumb = null
            return@LaunchedEffect
        }
        val cached = clipThumbs[activePreviewUri]
        if (cached != null && !cached.isRecycled) {
            previewThumb = cached
            return@LaunchedEffect
        }
        val bmp = withContext(Dispatchers.IO) {
            loadPreviewThumbnail(context, Uri.parse(activePreviewUri), activePreviewIsVideo)
        }
        if (bmp != null) {
            clipThumbs = clipThumbs + (activePreviewUri to bmp)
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
        val speedFactor = c.speed.coerceIn(0.25f, 4f)
        val splitPoint = if (offsetInClip in 350L..(c.activeDurationMs - 350L)) {
            (c.trimStartMs + (offsetInClip * speedFactor).toLong()).coerceIn(c.trimStartMs + 350L, c.trimEndMs - 350L)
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
                        val prevClip = state.clips.getOrNull(state.selectedClipIdx)
                        val seamTr = prevClip?.transitionOut?.takeIf { it.isNotBlank() && it != "Cut" } ?: state.activeTransition
                        state = state.copy(selectedClipIdx = i)
                        if (seamTr != "Cut") {
                            activeTransitionLabel = seamTr
                            transitionPulse = 0.85f
                        }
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
            onRenameDraft = { draftId, newTitle ->
                scope.launch {
                    val ok = StudioEditorProjectStore.renameDraft(context, draftId, newTitle)
                    if (ok) {
                        savedDrafts = StudioEditorProjectStore.listDrafts(context)
                        onShowMessage("Nama draf diubah menjadi '$newTitle'.")
                    } else {
                        onShowMessage("Gagal mengubah nama draf.")
                    }
                }
            },
            onDuplicateDraft = { draftId ->
                scope.launch {
                    val copy = StudioEditorProjectStore.duplicateDraft(context, draftId)
                    if (copy != null) {
                        savedDrafts = StudioEditorProjectStore.listDrafts(context)
                        onShowMessage("Draf disalin: '${copy.title}'.")
                    } else {
                        onShowMessage("Gagal menyalin draf.")
                    }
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
            showInlineFullscreen -> showInlineFullscreen = false
            showRenameDialog -> showRenameDialog = false
            activeQuickPanel != null -> activeQuickPanel = null
            showExportSheet -> showExportSheet = false
            isDrawerExpanded -> isDrawerExpanded = false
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

    Box(modifier = Modifier.fillMaxSize()) {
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
            },
            onRenameProjectClick = {
                renameDraft = state.projectName
                showRenameDialog = true
            }
        )

        // Sync added background music track during both inline and fullscreen preview playback
        if (state.audioUri.isNotBlank()) {
            InlineCapCutBgMusicSync(
                uri = state.audioUri,
                playheadMs = playheadMs,
                isPlaying = isPlaying,
                volume = state.audioVolume
            )
        }

        // Full-bleed Pure Black Preview Monitor (tap background to exit clip edit mode like CapCut)
        val playProgress = (playheadMs.toFloat() / totalTimelineMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
        val activeClipObj = state.activeClip
        val activeClipStartMs = remember(state.clips, state.selectedClipIdx) { state.clipStartMs(state.selectedClipIdx) }
        val activeClipFraction = if (activeClipObj != null) {
            ((playheadMs - activeClipStartMs).toFloat() / activeClipObj.activeDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
        } else 0f
        val interpolatedKf = remember(activeClipObj?.keyframes, activeClipFraction) {
            activeClipObj?.let { CapCutMotionMath.interpolateKeyframes(it.keyframes, activeClipFraction) }
        }
        val hasClipKfAtPlayhead = activeClipObj?.keyframes?.any { kotlin.math.abs(it.timeFraction - activeClipFraction) <= 0.05f } == true
        val keyframeZoom = when {
            interpolatedKf != null -> interpolatedKf.zoom
            state.keyframeZoomEnd > 1.01f -> state.keyframeZoomStart + (state.keyframeZoomEnd - state.keyframeZoomStart) * playProgress
            else -> 1f
        }
        val keyframeRot = interpolatedKf?.rotationDeg ?: 0f
        val keyframeOpacity = interpolatedKf?.opacity ?: 1f
        val keyframePanX = interpolatedKf?.panX ?: (activeClipObj?.panX ?: 0f)
        val keyframePanY = interpolatedKf?.panY ?: (activeClipObj?.panY ?: 0f)
        val activeOverlayText = remember(state.texts, playheadMs) {
            state.texts.firstOrNull { playheadMs in it.startMs..it.endMs } ?: state.texts.lastOrNull()
        }
        val activeStickers = remember(state.stickers, playheadMs) {
            state.stickers.filter { playheadMs in it.startMs..it.endMs }.ifEmpty { state.stickers.takeLast(2) }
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
                .clickable(enabled = isClipSelectedMode || isDrawerExpanded) {
                    isClipSelectedMode = false
                    isDrawerExpanded = false
                },
            contentAlignment = Alignment.Center
        ) {
            val active = state.activeClip
            val thumbForCanvas = previewThumb
            Box(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .fillMaxHeight(if (isDrawerExpanded) 0.94f else 0.92f)
                    .aspectRatio(previewRatio, matchHeightConstraintsFirst = true)
                    .clip(activeMaskShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(state.canvasBg.startHex), Color(state.canvasBg.endHex))
                        )
                    )
                    .graphicsLayer {
                        if (active != null) {
                            alpha = (active.opacity * keyframeOpacity).coerceIn(0.1f, 1f)
                            rotationZ = active.rotationDeg.toFloat() + active.fineRotationDeg + keyframeRot
                            val combinedZoom = (active.cropZoom * keyframeZoom).coerceIn(0.5f, 3.2f)
                            scaleX = combinedZoom * (if (active.flipH) -1f else 1f)
                            scaleY = combinedZoom * (if (active.flipV) -1f else 1f)
                            translationX = keyframePanX * size.width * 0.4f
                            translationY = keyframePanY * size.height * 0.4f
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (state.canvasBg.isBlur && thumbForCanvas != null && !thumbForCanvas.isRecycled) {
                    Image(
                        bitmap = thumbForCanvas.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.35f; scaleX = 1.3f; scaleY = 1.3f }
                    )
                }
                val thumb = previewThumb
                if (active != null && active.isVideo && active.uri.isNotBlank()) {
                    var clipStartMs = 0L
                    for (i in 0 until state.selectedClipIdx) {
                        clipStartMs += state.clips.getOrNull(i)?.activeDurationMs ?: 0L
                    }
                    val targetClipPosMs = (active.trimStartMs + ((playheadMs - clipStartMs).coerceAtLeast(0L) * active.speed.coerceIn(0.25f, 4f)).toLong())
                        .coerceIn(0L, active.durationMs.coerceAtLeast(0L))
                    if (thumb != null && !thumb.isRecycled) {
                        Image(
                            bitmap = thumb.asImageBitmap(),
                            contentDescription = active.name,
                            contentScale = ContentScale.Crop,
                            colorFilter = previewColorFilter,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    InlineCapCutExoPreview(
                        uri = active.uri,
                        targetPositionMs = targetClipPosMs,
                        isPlaying = isPlaying && !showInlineFullscreen,
                        speed = active.speed,
                        volume = active.volume,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.08f)))
                } else if (thumb != null && !thumb.isRecycled) {
                    Image(
                        bitmap = thumb.asImageBitmap(),
                        contentDescription = active?.name ?: "Pratinjau media",
                        contentScale = ContentScale.Crop,
                        colorFilter = previewColorFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.16f)))
                }
                Box(modifier = Modifier.fillMaxSize().background(VideoEditorCatalogs.filterTint(state.activeFilter)))
                if (state.photoVignette > 0.02f) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(
                            Brush.radialGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = state.photoVignette.coerceIn(0f, 0.85f)))
                            )
                        )
                    )
                }
                if (transitionPulse > 0.01f) {
                    val pulseColor = when (activeTransitionLabel) {
                        "Flash White" -> Color.White
                        "Black Dip" -> Color.Black
                        "Glitch Wipe" -> Color(0xFFD83AFF)
                        else -> CapCutPalette.Accent
                    }
                    Box(modifier = Modifier.fillMaxSize().background(pulseColor.copy(alpha = transitionPulse * 0.65f)))
                }
                activeStickers.forEachIndexed { idx, stk ->
                    Box(
                        modifier = Modifier
                            .align(if (idx % 2 == 0) Alignment.TopEnd else Alignment.CenterEnd)
                            .padding(top = (10 + idx * 24).dp, end = 10.dp)
                    ) {
                        if (stk.isBadge) {
                            Surface(color = Color(0xFFF5B942), shape = RoundedCornerShape(5.dp)) {
                                Text(
                                    text = stk.content,
                                    color = Color(0xFF1A1002),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            Text(text = stk.content, fontSize = 20.sp)
                        }
                    }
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
                        val txtBg = when {
                            latestText.template == "Subtitle Film" || latestText.effect == "Box Background" -> Color.Black.copy(alpha = 0.65f)
                            latestText.template == "Karaoke Bar" -> Color(0xFF2B1B00).copy(alpha = 0.78f)
                            else -> Color.Transparent
                        }
                        val txtColor = when {
                            latestText.karaokeHighlight || latestText.template == "Gold Luxury" -> Color(0xFFFFD166)
                            latestText.template == "Neon Glow" -> CapCutPalette.Accent
                            else -> Color.White
                        }
                        Surface(
                            color = txtBg,
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Text(
                                latestText.text,
                                color = txtColor,
                                fontFamily = customTypeface?.let { FontFamily(it) } ?: FontFamily.Default,
                                fontSize = (12f * latestText.fontScale.coerceIn(0.7f, 1.8f)).sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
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
                if (state.overlayCount > 0) {
                    // Visible CapCut-style Picture-in-Picture mini layer frame
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(width = 48.dp, height = 34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(CapCutPalette.OverlayTrack.copy(alpha = 0.34f))
                            .border(1.2.dp, CapCutPalette.OverlayTrack, RoundedCornerShape(6.dp))
                            .testTag("ve_preview_pip_badge"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.overlayCount > 1) "PIP ×${state.overlayCount}" else "PIP",
                            color = Color.White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
                if (active != null && (active.speed != 1f || active.volume <= 0.05f)) {
                    Row(
                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (active.speed != 1f) {
                            Surface(color = Color.Black.copy(alpha = 0.68f), shape = RoundedCornerShape(4.dp)) {
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", active.speed)}×",
                                    color = CapCutPalette.Accent,
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (active.volume <= 0.05f) {
                            Surface(color = Color.Black.copy(alpha = 0.68f), shape = RoundedCornerShape(4.dp)) {
                                Text(
                                    text = "BISU",
                                    color = CapCutPalette.Danger,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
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
                        activeQuickPanel = if (activeQuickPanel == "CANVAS") null else "CANVAS"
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
                    showInlineFullscreen = true
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp)
            ) {
                Icon(
                    Icons.Default.Fullscreen,
                    contentDescription = "Perbesar pratinjau layar penuh",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // CapCut Transport Row (Live Timecode | Inline Play/Pause | Keyframe/Undo/Redo/Fullscreen)
        CapCutTransportRow(
            playheadMs = playheadMs,
            totalDurationMs = totalTimelineMs,
            isPlaying = isPlaying,
            keyframeActive = hasClipKfAtPlayhead || state.keyframeZoomEnd > 1.01f,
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
                val clip = state.activeClip
                if (clip == null) {
                    val activeKf = state.keyframeZoomEnd > 1.01f
                    pushState { it.copy(keyframeZoomStart = 1f, keyframeZoomEnd = if (activeKf) 1f else 1.22f) }
                    onShowMessage(if (activeKf) "Keyframe zoom dinonaktifkan." else "Keyframe zoom 1.0× → 1.22× ditambahkan!")
                } else {
                    val (updatedKfs, added) = CapCutMotionMath.toggleKeyframe(
                        existing = clip.keyframes,
                        fraction = activeClipFraction,
                        zoom = clip.cropZoom,
                        rotationDeg = clip.rotationDeg.toFloat() + clip.fineRotationDeg,
                        opacity = clip.opacity,
                        panX = clip.panX,
                        panY = clip.panY
                    )
                    pushState { st ->
                        val list = st.clips.toMutableList()
                        if (st.selectedClipIdx in list.indices) {
                            list[st.selectedClipIdx] = list[st.selectedClipIdx].copy(keyframes = updatedKfs)
                        }
                        st.copy(clips = list)
                    }
                    onShowMessage(
                        if (added) "Keyframe ◆ ditambahkan (${(activeClipFraction * 100).toInt()}%). Total: ${updatedKfs.size}"
                        else "Keyframe ◆ di posisi ini dihapus."
                    )
                }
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
                showInlineFullscreen = true
            }
        )

        // CapCut Scrubbable Multi-Track Timeline Strip with Ruler, Drag-Trim Handles & Transition Diamonds
        CapCutMultiTrackTimeline(
            state = state,
            previewThumb = previewThumb,
            clipThumbs = clipThumbs,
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
                val speedFactor = c.speed.coerceIn(0.25f, 4f)
                val scaledStartDelta = (deltaStartMs * speedFactor).toLong()
                val scaledEndDelta = (deltaEndMs * speedFactor).toLong()
                val nextStart = (c.trimStartMs + scaledStartDelta).coerceIn(0L, (c.trimEndMs - 400L).coerceAtLeast(0L))
                val nextEnd = (c.trimEndMs + scaledEndDelta).coerceIn((nextStart + 400L).coerceAtMost(maxDur), maxDur)
                if (nextStart != c.trimStartMs || nextEnd != c.trimEndMs) {
                    val list = state.clips.toMutableList()
                    list[idx] = c.copy(trimStartMs = nextStart, trimEndMs = nextEnd)
                    state = state.copy(clips = list)
                }
            },
            onTransitionClick = { idx ->
                isPlaying = false
                transitionSeamIdx = idx.coerceIn(0, (state.clips.size - 2).coerceAtLeast(0))
                state = state.copy(selectedClipIdx = idx)
                isClipSelectedMode = false
                isDrawerExpanded = false
                activeQuickPanel = if (activeQuickPanel == "TRANSITION" && transitionSeamIdx == idx) null else "TRANSITION"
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
                isDrawerExpanded = false
                activeQuickPanel = "TEXT_QUICK"
                val pxPerMs = (effectiveDpPerSec * density.density) / 1000f
                val targetPx = (textStartMs.coerceIn(0L, totalTimelineMs) * pxPerMs).toInt().coerceIn(0, timelineScrollState.maxValue)
                scope.launch { timelineScrollState.animateScrollTo(targetPx) }
            },
            onSelectTextItem = { txtId, textStartMs ->
                isPlaying = false
                isClipSelectedMode = false
                isDrawerExpanded = false
                state = state.copy(selectedTextId = txtId)
                activeQuickPanel = "TEXT_QUICK"
                val pxPerMs = (effectiveDpPerSec * density.density) / 1000f
                val targetPx = (textStartMs.coerceIn(0L, totalTimelineMs) * pxPerMs).toInt().coerceIn(0, timelineScrollState.maxValue)
                scope.launch { timelineScrollState.animateScrollTo(targetPx) }
            },
            onOpenStickers = {
                isPlaying = false
                isClipSelectedMode = false
                isDrawerExpanded = false
                activeQuickPanel = if (activeQuickPanel == "STICKER") null else "STICKER"
            },
            onToggleEnding = {
                val next = !state.showWatermark
                pushState { it.copy(showWatermark = next) }
                onShowMessage(if (next) "Label akhir LEMBATA diaktifkan." else "Label akhir disembunyikan.")
            }
        )

        // Contextual Rounded Tool Drawer (slim handle when collapsed so CapCut preview monitor dominates)
        Column(
            modifier = Modifier
                .then(if (isDrawerExpanded) Modifier.weight(1f) else Modifier.height(28.dp))
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = if (isDrawerExpanded) 18.dp else 10.dp, topEnd = if (isDrawerExpanded) 18.dp else 10.dp))
                .background(if (isDrawerExpanded) CapCutPalette.Surface else CapCutPalette.Bg)
                .border(
                    width = if (isDrawerExpanded) 0.8.dp else 0.dp,
                    color = if (isDrawerExpanded) CapCutPalette.Hairline else Color.Transparent,
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                )
        ) {
            if (!isDrawerExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { isDrawerExpanded = true }
                        .testTag("ve_drawer_toggle_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(32.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.28f))
                        )
                        Text(
                            text = "Panel ${activeSection.shortLabel}",
                            color = CapCutPalette.Muted,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { isDrawerExpanded = false }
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
                            Icons.Default.KeyboardArrowDown,
                            contentDescription = "Tutup panel alat",
                            tint = CapCutPalette.Muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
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

        // Docked CapCut-style quick adjustment panels (Clip + Seam + Canvas + Adjust + Sticker + Text)
        val quickClip = state.activeClip
        when (activeQuickPanel) {
            "SPEED" -> if (quickClip != null) CapCutSpeedQuickPanel(
                clip = quickClip,
                speedCurve = state.speedCurve,
                onChangeSpeed = { nextSpeed ->
                    val list = state.clips.toMutableList()
                    if (state.selectedClipIdx in list.indices) {
                        list[state.selectedClipIdx] = list[state.selectedClipIdx].copy(speed = nextSpeed)
                        state = state.copy(clips = list)
                    }
                },
                onSelectCurve = { nextCurve ->
                    pushState { it.copy(speedCurve = nextCurve) }
                    onShowMessage("Kurva kecepatan: ${nextCurve.label}")
                },
                onOpenCurve = {
                    activeQuickPanel = null
                    isClipSelectedMode = false
                    activeSection = VideoStudioSection.ANIMATION
                    isDrawerExpanded = true
                },
                onDone = { activeQuickPanel = null }
            )
            "VOLUME" -> if (quickClip != null) CapCutVolumeQuickPanel(
                clip = quickClip,
                onChangeVolume = { nextVol ->
                    val list = state.clips.toMutableList()
                    if (state.selectedClipIdx in list.indices) {
                        list[state.selectedClipIdx] = list[state.selectedClipIdx].copy(volume = nextVol)
                        state = state.copy(clips = list)
                    }
                },
                onChangeFade = { fadeIn, fadeOut ->
                    val list = state.clips.toMutableList()
                    if (state.selectedClipIdx in list.indices) {
                        list[state.selectedClipIdx] = list[state.selectedClipIdx].copy(audioFadeInMs = fadeIn, audioFadeOutMs = fadeOut)
                        state = state.copy(clips = list)
                    }
                },
                onDone = { activeQuickPanel = null }
            )
            "OPACITY" -> if (quickClip != null) CapCutOpacityQuickPanel(
                clip = quickClip,
                onChangeOpacity = { nextOp ->
                    val list = state.clips.toMutableList()
                    if (state.selectedClipIdx in list.indices) {
                        list[state.selectedClipIdx] = list[state.selectedClipIdx].copy(opacity = nextOp)
                        state = state.copy(clips = list)
                    }
                },
                onDone = { activeQuickPanel = null }
            )
            "MASK" -> if (quickClip != null) CapCutMaskQuickPanel(
                clip = quickClip,
                onSelectMask = { nextMask ->
                    pushState { st ->
                        val list = st.clips.toMutableList()
                        if (st.selectedClipIdx in list.indices) {
                            list[st.selectedClipIdx] = list[st.selectedClipIdx].copy(maskShape = nextMask)
                        }
                        st.copy(clips = list)
                    }
                },
                onDone = { activeQuickPanel = null }
            )
            "BLEND" -> if (quickClip != null) CapCutBlendQuickPanel(
                clip = quickClip,
                onSelectBlend = { nextBlend ->
                    pushState { st ->
                        val list = st.clips.toMutableList()
                        if (st.selectedClipIdx in list.indices) {
                            list[st.selectedClipIdx] = list[st.selectedClipIdx].copy(blendMode = nextBlend)
                        }
                        st.copy(clips = list)
                    }
                },
                onDone = { activeQuickPanel = null }
            )
            "TRANSFORM" -> if (quickClip != null) CapCutTransformQuickPanel(
                clip = quickClip,
                onUpdateClip = { fn ->
                    val list = state.clips.toMutableList()
                    if (state.selectedClipIdx in list.indices) {
                        list[state.selectedClipIdx] = fn(list[state.selectedClipIdx])
                        state = state.copy(clips = list)
                    }
                },
                onDone = { activeQuickPanel = null }
            )
            "CHROMA" -> if (quickClip != null) CapCutChromaQuickPanel(
                clip = quickClip,
                onUpdateClip = { fn ->
                    pushState { st ->
                        val list = st.clips.toMutableList()
                        if (st.selectedClipIdx in list.indices) {
                            list[st.selectedClipIdx] = fn(list[st.selectedClipIdx])
                        }
                        st.copy(clips = list)
                    }
                },
                onDone = { activeQuickPanel = null }
            )
            "ANIMATION" -> CapCutAnimationQuickPanel(
                state = state,
                onUpdateState = { pushState(it) },
                onDone = { activeQuickPanel = null }
            )
            "TRANSITION" -> {
                val safeIdx = transitionSeamIdx.coerceIn(0, (state.clips.size - 2).coerceAtLeast(0))
                val seamClip = state.clips.getOrNull(safeIdx)
                CapCutTransitionQuickPanel(
                    seamIndex = safeIdx,
                    clipCount = state.clips.size,
                    currentTransition = seamClip?.transitionOut ?: state.activeTransition,
                    durationMs = seamClip?.transitionOutDurationMs ?: 600L,
                    onSelectTransition = { nextTr ->
                        pushState { st ->
                            val updated = CapCutMotionMath.applyTransition(
                                st.clips, safeIdx, nextTr, seamClip?.transitionOutDurationMs ?: 600L, applyAll = false
                            )
                            st.copy(clips = updated, activeTransition = nextTr)
                        }
                        activeTransitionLabel = nextTr
                        if (nextTr != "Cut") transitionPulse = 0.85f
                    },
                    onChangeDurationMs = { nextDur ->
                        val updated = CapCutMotionMath.applyTransition(
                            state.clips, safeIdx, seamClip?.transitionOut ?: state.activeTransition, nextDur, applyAll = false
                        )
                        state = state.copy(clips = updated)
                    },
                    onApplyAll = {
                        val tr = seamClip?.transitionOut ?: state.activeTransition
                        val dur = seamClip?.transitionOutDurationMs ?: 600L
                        pushState { st ->
                            st.copy(
                                clips = CapCutMotionMath.applyTransition(st.clips, safeIdx, tr, dur, applyAll = true),
                                activeTransition = tr
                            )
                        }
                        onShowMessage("Transisi '$tr' diterapkan ke semua sambungan klip.")
                    },
                    onDone = { activeQuickPanel = null }
                )
            }
            "CANVAS" -> CapCutCanvasQuickPanel(
                ratio = state.ratio,
                canvasBg = state.canvasBg,
                onSelectRatio = { r -> pushState { it.copy(ratio = r) } },
                onSelectCanvasBg = { bg -> pushState { it.copy(canvasBg = bg) } },
                onDone = { activeQuickPanel = null }
            )
            "ADJUST" -> CapCutAdjustQuickPanel(
                state = state,
                onUpdateState = { pushState(it) },
                onDone = { activeQuickPanel = null }
            )
            "STICKER" -> CapCutStickerQuickPanel(
                stickers = state.stickers,
                onAddSticker = { content, isBadge ->
                    val newSticker = VideoStudioStickerItem(
                        content = content,
                        isBadge = isBadge,
                        startMs = playheadMs,
                        endMs = (playheadMs + 3000L).coerceAtMost(totalTimelineMs.coerceAtLeast(playheadMs + 1500L))
                    )
                    pushState { it.copy(stickers = it.stickers + newSticker) }
                    onShowMessage("Stiker '$content' ditambahkan.")
                },
                onDeleteLastSticker = {
                    if (state.stickers.isNotEmpty()) {
                        pushState { it.copy(stickers = it.stickers.dropLast(1)) }
                    }
                },
                onClearStickers = {
                    pushState { it.copy(stickers = emptyList()) }
                    onShowMessage("Semua stiker dihapus.")
                },
                onDone = { activeQuickPanel = null }
            )
            "TEXT_QUICK" -> {
                val selectedTxt = state.selectedText
                if (selectedTxt != null) {
                    CapCutTextQuickPanel(
                        textItem = selectedTxt,
                        onUpdateText = { fn ->
                            pushState { st ->
                                st.copy(texts = st.texts.map { if (it.id == selectedTxt.id) fn(it) else it })
                            }
                        },
                        onDuplicateText = {
                            val copy = selectedTxt.copy(id = UUID.randomUUID().toString(), startMs = selectedTxt.endMs, endMs = selectedTxt.endMs + 2500L)
                            pushState { it.copy(texts = it.texts + copy, selectedTextId = copy.id) }
                            onShowMessage("Teks disalin.")
                        },
                        onDeleteText = {
                            pushState { st ->
                                val rem = st.texts.filterNot { it.id == selectedTxt.id }
                                st.copy(texts = rem, selectedTextId = rem.lastOrNull()?.id)
                            }
                            activeQuickPanel = null
                            onShowMessage("Teks dihapus.")
                        },
                        onOpenFullTextTab = {
                            activeQuickPanel = null
                            activeSection = VideoStudioSection.TEXT_LYRICS
                            isDrawerExpanded = true
                        },
                        onDone = { activeQuickPanel = null }
                    )
                }
            }
        }

        // Dual-mode Sticky CapCut Bottom Toolbar (Top-level <-> Contextual Clip Actions)
        CapCutBottomToolbar(
            activeSection = activeSection,
            isClipSelectedMode = isClipSelectedMode,
            hasActiveClip = state.activeClip != null,
            activeClip = state.activeClip,
            ratioLabel = state.ratio.label,
            onSelectSection = { sec ->
                activeQuickPanel = null
                if (sec == VideoStudioSection.TIMELINE && state.clips.isNotEmpty() && !isDrawerExpanded) {
                    activeSection = sec
                    isClipSelectedMode = true
                } else {
                    activeSection = sec
                    isDrawerExpanded = true
                }
            },
            onQuickOverlay = {
                pushState { it.copy(overlayCount = it.overlayCount + 1) }
                onShowMessage("Layer Overlay / PIP ditambahkan (${state.overlayCount + 1}).")
            },
            onQuickStickers = {
                isDrawerExpanded = false
                activeQuickPanel = if (activeQuickPanel == "STICKER") null else "STICKER"
            },
            onQuickAdjust = {
                isDrawerExpanded = false
                activeQuickPanel = if (activeQuickPanel == "ADJUST") null else "ADJUST"
            },
            onCycleRatio = {
                isDrawerExpanded = false
                activeQuickPanel = if (activeQuickPanel == "CANVAS") null else "CANVAS"
            },
            onExitClipMode = {
                activeQuickPanel = null
                isClipSelectedMode = false
            },
            onClipAction = { action ->
                when (action) {
                    CapCutClipAction.SPLIT -> splitActiveClipAtPlayhead()
                    CapCutClipAction.SPEED -> {
                        activeQuickPanel = if (activeQuickPanel == "SPEED") null else "SPEED"
                    }
                    CapCutClipAction.VOLUME -> {
                        activeQuickPanel = if (activeQuickPanel == "VOLUME") null else "VOLUME"
                    }
                    CapCutClipAction.EXTRACT_AUDIO -> {
                        val c = state.activeClip
                        if (c != null && c.isVideo && c.uri.isNotBlank()) {
                            pushState { st ->
                                val list = st.clips.toMutableList()
                                if (st.selectedClipIdx in list.indices) {
                                    list[st.selectedClipIdx] = list[st.selectedClipIdx].copy(volume = 0f)
                                }
                                st.copy(
                                    clips = list,
                                    audioUri = c.uri,
                                    audioTitle = "Audio_${c.name.substringBeforeLast('.').take(16)}"
                                )
                            }
                            onShowMessage("Audio diekstrak ke jalur musik & suara klip dibisukan.")
                        } else {
                            onShowMessage("Pilih klip video untuk mengekstrak audio.")
                        }
                    }
                    CapCutClipAction.OPACITY -> {
                        activeQuickPanel = if (activeQuickPanel == "OPACITY") null else "OPACITY"
                    }
                    CapCutClipAction.ANIMATION -> {
                        isDrawerExpanded = false
                        activeQuickPanel = if (activeQuickPanel == "ANIMATION") null else "ANIMATION"
                    }
                    CapCutClipAction.DELETE -> deleteActiveClip()
                    CapCutClipAction.DUPLICATE -> duplicateActiveClip()
                    CapCutClipAction.REPLACE -> replaceMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    CapCutClipAction.MOVE_LEFT -> {
                        val idx = state.selectedClipIdx
                        if (idx > 0 && idx < state.clips.size) {
                            pushState { st ->
                                val list = st.clips.toMutableList()
                                val tmp = list[idx - 1]
                                list[idx - 1] = list[idx]
                                list[idx] = tmp
                                st.copy(clips = list, selectedClipIdx = idx - 1)
                            }
                            onShowMessage("Klip digeser ke kiri.")
                        } else {
                            onShowMessage("Klip sudah berada di posisi paling awal.")
                        }
                    }
                    CapCutClipAction.MOVE_RIGHT -> {
                        val idx = state.selectedClipIdx
                        if (idx >= 0 && idx < state.clips.lastIndex) {
                            pushState { st ->
                                val list = st.clips.toMutableList()
                                val tmp = list[idx + 1]
                                list[idx + 1] = list[idx]
                                list[idx] = tmp
                                st.copy(clips = list, selectedClipIdx = idx + 1)
                            }
                            onShowMessage("Klip digeser ke kanan.")
                        } else {
                            onShowMessage("Klip sudah berada di posisi paling akhir.")
                        }
                    }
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
                        activeQuickPanel = if (activeQuickPanel == "TRANSFORM") null else "TRANSFORM"
                    }
                    CapCutClipAction.MASK -> {
                        activeQuickPanel = if (activeQuickPanel == "MASK") null else "MASK"
                    }
                    CapCutClipAction.CHROMA -> {
                        activeQuickPanel = if (activeQuickPanel == "CHROMA") null else "CHROMA"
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
                        activeQuickPanel = if (activeQuickPanel == "BLEND") null else "BLEND"
                    }
                    CapCutClipAction.APPLY_ALL -> {
                        val src = state.activeClip ?: return@CapCutBottomToolbar
                        if (state.clips.size <= 1) {
                            onShowMessage("Hanya ada 1 klip di timeline.")
                        } else {
                            pushState { st ->
                                val synced = st.clips.map { c ->
                                    c.copy(
                                        speed = src.speed,
                                        volume = src.volume,
                                        opacity = src.opacity,
                                        cropZoom = src.cropZoom,
                                        maskShape = src.maskShape,
                                        blendMode = src.blendMode,
                                        stabilized = src.stabilized
                                    )
                                }
                                st.copy(clips = synced)
                            }
                            onShowMessage("Pengaturan klip diterapkan ke semua ${state.clips.size} klip.")
                        }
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

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = CapCutPalette.Surface,
            titleContentColor = Color.White,
            title = { Text("Ubah Nama Proyek", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(40) },
                    label = { Text("Nama proyek", color = CapCutPalette.Muted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = CapCutPalette.Accent,
                        focusedBorderColor = CapCutPalette.Accent,
                        unfocusedBorderColor = CapCutPalette.Hairline
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("ve_rename_project_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = renameDraft.trim()
                        if (cleaned.isNotEmpty()) {
                            pushState { it.copy(projectName = cleaned) }
                            onShowMessage("Nama proyek diperbarui: $cleaned")
                        }
                        showRenameDialog = false
                    }
                ) {
                    Text("Simpan", color = CapCutPalette.Accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Batal", color = CapCutPalette.Muted)
                }
            },
            modifier = Modifier.testTag("ve_rename_project_dialog")
        )
    }

    if (showInlineFullscreen) {
        val fsActive = state.activeClip
        val fsThumb = previewThumb
        val fsProgress = (playheadMs.toFloat() / totalTimelineMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
        val keyframeZoom = if (state.keyframeZoomEnd > 1.01f) {
            state.keyframeZoomStart + (state.keyframeZoomEnd - state.keyframeZoomStart) * fsProgress
        } else 1f
        val activeOverlayText = state.texts.firstOrNull { playheadMs in it.startMs..it.endMs } ?: state.texts.lastOrNull()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .testTag("ve_inline_fullscreen_overlay")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 56.dp, bottom = 92.dp, start = 12.dp, end = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(previewRatio, matchHeightConstraintsFirst = true)
                        .clip(activeMaskShape)
                        .background(Color(0xFF101218))
                        .graphicsLayer {
                            if (fsActive != null) {
                                alpha = fsActive.opacity.coerceIn(0.15f, 1f)
                                rotationZ = fsActive.rotationDeg.toFloat()
                                val combinedZoom = fsActive.cropZoom * keyframeZoom
                                scaleX = combinedZoom * (if (fsActive.flipH) -1f else 1f)
                                scaleY = combinedZoom * (if (fsActive.flipV) -1f else 1f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (fsActive != null && fsActive.isVideo && fsActive.uri.isNotBlank()) {
                        var fsClipStartMs = 0L
                        for (i in 0 until state.selectedClipIdx) {
                            fsClipStartMs += state.clips.getOrNull(i)?.activeDurationMs ?: 0L
                        }
                        val fsTargetClipPosMs = (fsActive.trimStartMs + ((playheadMs - fsClipStartMs).coerceAtLeast(0L) * fsActive.speed.coerceIn(0.25f, 4f)).toLong())
                            .coerceIn(0L, fsActive.durationMs.coerceAtLeast(0L))
                        if (fsThumb != null && !fsThumb.isRecycled) {
                            Image(
                                bitmap = fsThumb.asImageBitmap(),
                                contentDescription = fsActive.name,
                                contentScale = ContentScale.Crop,
                                colorFilter = previewColorFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        InlineCapCutExoPreview(
                            uri = fsActive.uri,
                            targetPositionMs = fsTargetClipPosMs,
                            isPlaying = isPlaying,
                            speed = fsActive.speed,
                            volume = fsActive.volume,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (fsThumb != null && !fsThumb.isRecycled) {
                        Image(
                            bitmap = fsThumb.asImageBitmap(),
                            contentDescription = fsActive?.name ?: "Pratinjau penuh",
                            contentScale = ContentScale.Crop,
                            colorFilter = previewColorFilter,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(modifier = Modifier.fillMaxSize().background(VideoEditorCatalogs.filterTint(state.activeFilter)))
                    activeOverlayText?.let { latestText ->
                        Text(
                            latestText.text,
                            color = if (latestText.karaokeHighlight) CapCutPalette.TextTrack else Color.White,
                            fontFamily = customTypeface?.let { FontFamily(it) } ?: FontFamily.Default,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                    if (state.overlayCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .size(width = 74.dp, height = 52.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(CapCutPalette.OverlayTrack.copy(alpha = 0.34f))
                                .border(1.5.dp, CapCutPalette.OverlayTrack, RoundedCornerShape(8.dp))
                                .testTag("ve_fullscreen_pip_badge"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (state.overlayCount > 1) "PIP ×${state.overlayCount}" else "PIP",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                    if (fsActive != null && (fsActive.speed != 1f || fsActive.volume <= 0.05f)) {
                        Row(
                            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (fsActive.speed != 1f) {
                                Surface(color = Color.Black.copy(alpha = 0.68f), shape = RoundedCornerShape(5.dp)) {
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", fsActive.speed)}×",
                                        color = CapCutPalette.Accent,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            if (fsActive.volume <= 0.05f) {
                                Surface(color = Color.Black.copy(alpha = 0.68f), shape = RoundedCornerShape(5.dp)) {
                                    Text(
                                        text = "BISU",
                                        color = CapCutPalette.Danger,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (state.showWatermark) {
                        Text(
                            "LEMBATA",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${state.projectName} • ${state.ratio.label}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { showInlineFullscreen = false },
                    modifier = Modifier.testTag("ve_inline_fullscreen_exit")
                ) {
                    Icon(Icons.Default.FullscreenExit, contentDescription = "Tutup layar penuh", tint = Color.White)
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.78f))
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Slider(
                    value = playheadMs.toFloat().coerceIn(0f, totalTimelineMs.toFloat().coerceAtLeast(1f)),
                    onValueChange = { nextMs ->
                        isPlaying = false
                        val pxPerMs = (effectiveDpPerSec * density.density) / 1000f
                        val targetPx = (nextMs * pxPerMs).toInt().coerceIn(0, timelineScrollState.maxValue)
                        scope.launch { timelineScrollState.scrollTo(targetPx) }
                    },
                    valueRange = 0f..totalTimelineMs.toFloat().coerceAtLeast(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = CapCutPalette.Accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${com.example.media.formatStudioTimecode(playheadMs)} / ${com.example.media.formatStudioTimecode(totalTimelineMs)}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    IconButton(onClick = {
                        if (state.clips.isEmpty()) onShowMessage("Tambahkan klip media terlebih dahulu.")
                        else isPlaying = !isPlaying
                    }) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Jeda" else "Putar",
                            tint = CapCutPalette.Accent,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Surface(
                        onClick = { showInlineFullscreen = false },
                        color = CapCutPalette.TrackBg,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Tutup",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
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

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun InlineCapCutExoPreview(
    uri: String,
    targetPositionMs: Long,
    isPlaying: Boolean,
    speed: Float,
    volume: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var firstFrameRendered by remember(uri) { mutableStateOf(false) }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrameRendered = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            runCatching { exoPlayer.release() }
        }
    }

    LaunchedEffect(uri) {
        firstFrameRendered = false
        runCatching {
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
            exoPlayer.prepare()
            exoPlayer.seekTo(targetPositionMs.coerceAtLeast(0L))
        }
    }

    LaunchedEffect(speed, volume) {
        runCatching {
            exoPlayer.playbackParameters = PlaybackParameters(speed.coerceIn(0.25f, 4f))
            exoPlayer.volume = volume.coerceIn(0f, 1f)
        }
    }

    LaunchedEffect(isPlaying) {
        runCatching {
            if (isPlaying && kotlin.math.abs(exoPlayer.currentPosition - targetPositionMs) > 250L) {
                exoPlayer.seekTo(targetPositionMs.coerceAtLeast(0L))
            }
            exoPlayer.playWhenReady = isPlaying
        }
    }

    // Keep paused preview frame synced when user drags the CapCut timeline
    LaunchedEffect(targetPositionMs, isPlaying) {
        if (!isPlaying) {
            runCatching {
                val cur = exoPlayer.currentPosition
                if (kotlin.math.abs(cur - targetPositionMs) > 120L) {
                    exoPlayer.seekTo(targetPositionMs.coerceAtLeast(0L))
                }
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                player = exoPlayer
            }
        },
        update = { view ->
            if (view.player !== exoPlayer) {
                view.player = exoPlayer
            }
        },
        modifier = modifier.graphicsLayer {
            alpha = if (firstFrameRendered) 1f else 0f
        }
    )
}

@Composable
private fun InlineCapCutBgMusicSync(
    uri: String,
    playheadMs: Long,
    isPlaying: Boolean,
    volume: Float
) {
    val context = LocalContext.current
    val musicPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }

    DisposableEffect(musicPlayer) {
        onDispose {
            runCatching { musicPlayer.release() }
        }
    }

    LaunchedEffect(uri) {
        runCatching {
            musicPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
            musicPlayer.prepare()
            musicPlayer.seekTo(playheadMs.coerceAtLeast(0L))
        }
    }

    LaunchedEffect(volume) {
        runCatching {
            musicPlayer.volume = volume.coerceIn(0f, 1f)
        }
    }

    LaunchedEffect(isPlaying) {
        runCatching {
            if (isPlaying && kotlin.math.abs(musicPlayer.currentPosition - playheadMs) > 250L) {
                musicPlayer.seekTo(playheadMs.coerceAtLeast(0L))
            }
            musicPlayer.playWhenReady = isPlaying
        }
    }

    LaunchedEffect(playheadMs, isPlaying) {
        if (!isPlaying) {
            runCatching {
                if (kotlin.math.abs(musicPlayer.currentPosition - playheadMs) > 200L) {
                    musicPlayer.seekTo(playheadMs.coerceAtLeast(0L))
                }
            }
        }
    }
}


