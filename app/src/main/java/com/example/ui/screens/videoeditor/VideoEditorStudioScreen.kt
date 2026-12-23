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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.example.media.EditorClip
import com.example.media.MediaEditorEngine
import com.example.media.StudioEditorProjectStore
import com.example.media.StudioProjectState
import com.example.media.TempoDetectorEngine
import com.example.ui.screens.MediaEditorScreen
import com.example.ui.screens.aimusic.AiStudioColors
import com.example.ui.screens.aimusic.StudioPillButton
import kotlinx.coroutines.Dispatchers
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

    var showFullRenderEngine by remember { mutableStateOf(false) }
    var fullEngineMode by remember { mutableStateOf(initialMode) }
    var activeSection by remember { mutableStateOf(VideoStudioSection.TIMELINE) }
    var selectedPhotos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var customTypeface by remember { mutableStateOf<Typeface?>(null) }
    var previewThumb by remember { mutableStateOf<Bitmap?>(null) }
    var isDetectingBeat by remember { mutableStateOf(false) }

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("ve_studio_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Video Editor Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = Color.White)
                Text("${state.projectName} • 9 Modul Kreatif", fontSize = 11.sp, color = AiStudioColors.Gold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(
                onClick = {
                    if (undoStack.isNotEmpty()) {
                        redoStack.add(state)
                        state = undoStack.removeAt(undoStack.lastIndex)
                    }
                },
                enabled = undoStack.isNotEmpty()
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (undoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.25f))
            }
            IconButton(
                onClick = {
                    if (redoStack.isNotEmpty()) {
                        undoStack.add(state)
                        state = redoStack.removeAt(redoStack.lastIndex)
                    }
                },
                enabled = redoStack.isNotEmpty()
            ) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (redoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.25f))
            }
        }

        // Live Preview Monitor with real thumbnail frame, ColorMatrix adjustments, MaskShape, transforms & custom font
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
            MaskShape.NONE -> RoundedCornerShape(10.dp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(156.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF030519))
                .border(1.dp, AiStudioColors.Cyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            val active = state.activeClip
            Box(
                modifier = Modifier
                    .height(136.dp)
                    .aspectRatio(previewRatio)
                    .clip(activeMaskShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0F1C5E), Color(0xFF1E1348), Color(0xFF0A1448))
                        )
                    )
                    .graphicsLayer {
                        if (active != null) {
                            alpha = active.opacity.coerceIn(0.15f, 1f)
                            rotationZ = active.rotationDeg.toFloat()
                            scaleX = active.cropZoom * (if (active.flipH) -1f else 1f)
                            scaleY = active.cropZoom * (if (active.flipV) -1f else 1f)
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
                    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF040720).copy(alpha = 0.32f)))
                }
                Box(modifier = Modifier.fillMaxSize().background(VideoEditorCatalogs.filterTint(state.activeFilter)))
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(8.dp)) {
                    if (thumb == null) {
                        Icon(Icons.Default.Movie, contentDescription = null, tint = AiStudioColors.Cyan)
                    }
                    Text(
                        active?.name ?: "Belum ada media",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${state.ratio.label} • ${state.activeFilter} • ${state.activeTransition}" +
                            if (state.activeEffect != "Tanpa Efek") " • ${state.activeEffect}" else "",
                        color = AiStudioColors.Gold,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    state.texts.lastOrNull()?.let { latestText ->
                        Text(
                            latestText.text,
                            color = if (latestText.karaokeHighlight) AiStudioColors.Gold else Color.White,
                            fontFamily = customTypeface?.let { FontFamily(it) } ?: FontFamily.Default,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (active?.chromaKeyEnabled == true) {
                    Text(
                        "CHROMA KEY",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        color = AiStudioColors.Green,
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    )
                }
                if (state.showWatermark) {
                    Text(
                        "LEMBATA",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 9-Section Navigation Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VideoStudioSection.entries.forEach { sec ->
                StudioPillButton(
                    text = "${sec.number} ${sec.shortLabel}",
                    selected = activeSection == sec,
                    accent = when (sec) {
                        VideoStudioSection.TIMELINE -> AiStudioColors.Cyan
                        VideoStudioSection.AI_VIDEO -> AiStudioColors.Magenta
                        VideoStudioSection.AUDIO -> AiStudioColors.Green
                        VideoStudioSection.TEXT_LYRICS -> AiStudioColors.Gold
                        VideoStudioSection.EFFECTS -> AiStudioColors.Magenta
                        VideoStudioSection.ANIMATION -> AiStudioColors.Blue
                        VideoStudioSection.PHOTO -> AiStudioColors.Green
                        VideoStudioSection.TEMPLATES -> AiStudioColors.Gold
                        VideoStudioSection.EXPORT -> AiStudioColors.Cyan
                    },
                    testTag = "ve_tab_${sec.name.lowercase()}",
                    onClick = { activeSection = sec }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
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
                    onSelectClip = { idx -> state = state.copy(selectedClipIdx = idx) },
                    onSplitClip = {
                        val c = state.activeClip ?: return@VideoTimelineTab
                        val mid = (c.trimStartMs + c.trimEndMs) / 2L
                        if (mid - c.trimStartMs < 350L) {
                            onShowMessage("Klip terlalu pendek untuk dibagi.")
                            return@VideoTimelineTab
                        }
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            list[st.selectedClipIdx] = c.copy(trimEndMs = mid)
                            list.add(st.selectedClipIdx + 1, c.copy(id = UUID.randomUUID().toString(), trimStartMs = mid))
                            st.copy(clips = list, selectedClipIdx = st.selectedClipIdx + 1)
                        }
                        onShowMessage("Klip dibagi menjadi 2 bagian.")
                    },
                    onDuplicateClip = {
                        val c = state.activeClip ?: return@VideoTimelineTab
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            list.add(st.selectedClipIdx + 1, c.copy(id = UUID.randomUUID().toString()))
                            st.copy(clips = list, selectedClipIdx = st.selectedClipIdx + 1)
                        }
                    },
                    onDeleteClip = {
                        if (state.activeClip == null) return@VideoTimelineTab
                        pushState { st ->
                            val list = st.clips.toMutableList()
                            list.removeAt(st.selectedClipIdx)
                            st.copy(clips = list, selectedClipIdx = st.selectedClipIdx.coerceAtMost((list.size - 1).coerceAtLeast(0)))
                        }
                    },
                    onReplaceClip = { replaceMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    onFreezeClip = {
                        val c = state.activeClip ?: return@VideoTimelineTab
                        pushState { st ->
                            val frz = c.copy(id = UUID.randomUUID().toString(), name = "Freeze_${c.name.take(10)}", isVideo = false, isFreeze = true, trimStartMs = 0L, trimEndMs = 3000L, durationMs = 3000L)
                            val list = st.clips.toMutableList()
                            list.add(st.selectedClipIdx + 1, frz)
                            st.copy(clips = list, selectedClipIdx = st.selectedClipIdx + 1)
                        }
                        onShowMessage("Freeze frame 3.0d disisipkan.")
                    },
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
                    }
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
                                pushState { it.copy(audioUri = uri, audioTitle = "SFX_${sfx.label}.wav") }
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
                    onSaveDraft = {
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
                            onShowMessage(if (ok) "Draft '${state.projectName}' tersimpan di perangkat." else "Gagal menyimpan draft.")
                        }
                    },
                    onOpenRenderExport = {
                        onPauseMainPlayer()
                        fullEngineMode = "TRIM_VIDEO"
                        showFullRenderEngine = true
                    },
                    onDirectShare = {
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
                )
            }
            Spacer(Modifier.height(28.dp))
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
