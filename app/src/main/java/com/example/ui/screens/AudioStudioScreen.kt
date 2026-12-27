package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.MediaItemEntity
import com.example.media.VocalTakeRecord
import com.example.media.VocalTakeSessionStore
import com.example.ui.components.premiumPressFx
import com.example.ui.screens.aimusic.AiMusicStudioScreen
import com.example.ui.theme.LocalLembataColors
import kotlinx.coroutines.launch

enum class AudioStudioTool {
    HUB,
    AI_MUSIC_STUDIO,
    VOCAL_RECORDER,
    PITCH_CORRECTION,
    VOCAL_MIXING,
    AUDIO_MASTERING
}

@Composable
fun AudioStudioScreen(
    audioTracks: List<MediaItemEntity>,
    initialTrack: MediaItemEntity? = null,
    onBack: () -> Unit,
    onPauseMainPlayer: () -> Unit,
    onPlayExportedAudio: (uri: String, fileName: String, album: String) -> Unit,
    onMediaLibraryUpdated: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTool by remember { mutableStateOf(AudioStudioTool.HUB) }
    var pitchBackTool by remember { mutableStateOf(AudioStudioTool.HUB) }
    var activeVocalTake by remember { mutableStateOf<VocalTakeRecord?>(null) }
    var recorderRefreshKey by remember { mutableIntStateOf(0) }

    val directPitchAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val fileName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Vokal_Impor.wav"
        val durationMs = runCatching {
            android.media.MediaMetadataRetriever().use { mmr ->
                mmr.setDataSource(context, uri)
                mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            }
        }.getOrNull() ?: 0L
        val record = VocalTakeRecord(
            id = "import_${System.currentTimeMillis()}",
            vocalUri = uri.toString(),
            vocalFileName = fileName,
            durationMs = durationMs,
            modeLabel = "Impor Langsung"
        )
        scope.launch {
            VocalTakeSessionStore.upsert(context, record)
            recorderRefreshKey++
            onPauseMainPlayer()
            pitchBackTool = AudioStudioTool.HUB
            activeVocalTake = record
            activeTool = AudioStudioTool.PITCH_CORRECTION
        }
    }

    when (activeTool) {
        AudioStudioTool.AI_MUSIC_STUDIO -> AiMusicStudioScreen(
            audioTracks = audioTracks,
            initialTrack = initialTrack,
            onBack = { activeTool = AudioStudioTool.HUB },
            onPauseMainPlayer = onPauseMainPlayer,
            onOpenVoiceRecorder = {
                onPauseMainPlayer()
                activeTool = AudioStudioTool.VOCAL_RECORDER
            },
            onOpenPitchCorrection = { record ->
                onPauseMainPlayer()
                pitchBackTool = AudioStudioTool.AI_MUSIC_STUDIO
                activeVocalTake = record
                recorderRefreshKey++
                activeTool = AudioStudioTool.PITCH_CORRECTION
            },
            onMediaLibraryUpdated = onMediaLibraryUpdated,
            onShowMessage = onShowMessage
        )

        AudioStudioTool.VOCAL_RECORDER -> VocalRecorderScreen(
            audioTracks = audioTracks,
            refreshKey = recorderRefreshKey,
            onBack = { activeTool = AudioStudioTool.HUB },
            onStopBeatPlayback = onPauseMainPlayer,
            onVocalSaved = { _, fileName ->
                onMediaLibraryUpdated()
                onShowMessage("Tersimpan di Music/LEMBATA_VOCALS/: $fileName")
            },
            onPlayVocal = { uri, fileName ->
                onPlayExportedAudio(uri, fileName, "LEMBATA VOCALS")
            },
            onOpenPitchCorrection = { record ->
                onPauseMainPlayer()
                pitchBackTool = AudioStudioTool.VOCAL_RECORDER
                activeVocalTake = record
                activeTool = AudioStudioTool.PITCH_CORRECTION
            },
            onOpenVocalMixing = { record ->
                onPauseMainPlayer()
                activeVocalTake = record
                activeTool = AudioStudioTool.VOCAL_MIXING
            },
            onOpenAudioMastering = { record ->
                onPauseMainPlayer()
                activeVocalTake = record
                activeTool = AudioStudioTool.AUDIO_MASTERING
            },
            onShowMessage = onShowMessage
        )

        AudioStudioTool.PITCH_CORRECTION -> {
            val take = activeVocalTake
            if (take == null) {
                activeTool = pitchBackTool
            } else {
                VocalPitchCorrectionScreen(
                    take = take,
                    onBack = { activeTool = pitchBackTool },
                    onSaved = { updated, goToMixing ->
                        scope.launch {
                            VocalTakeSessionStore.upsert(context, updated)
                            recorderRefreshKey++
                            onMediaLibraryUpdated()
                            activeVocalTake = updated
                            activeTool = if (goToMixing) {
                                AudioStudioTool.VOCAL_MIXING
                            } else {
                                pitchBackTool
                            }
                        }
                    },
                    onSelectStage = { stage ->
                        activeTool = when (stage) {
                            2 -> AudioStudioTool.VOCAL_MIXING
                            3 -> AudioStudioTool.AUDIO_MASTERING
                            else -> AudioStudioTool.PITCH_CORRECTION
                        }
                    },
                    onShowMessage = onShowMessage
                )
            }
        }

        AudioStudioTool.VOCAL_MIXING -> {
            val take = activeVocalTake
            if (take == null) {
                activeTool = AudioStudioTool.VOCAL_RECORDER
            } else {
                VocalMixingScreen(
                    take = take,
                    onBack = { activeTool = AudioStudioTool.VOCAL_RECORDER },
                    onSaved = { updated, goToMastering ->
                        scope.launch {
                            VocalTakeSessionStore.upsert(context, updated)
                            recorderRefreshKey++
                            onMediaLibraryUpdated()
                            activeVocalTake = updated
                            activeTool = if (goToMastering) {
                                AudioStudioTool.AUDIO_MASTERING
                            } else {
                                AudioStudioTool.VOCAL_RECORDER
                            }
                        }
                    },
                    onSelectStage = { stage ->
                        activeTool = when (stage) {
                            1 -> AudioStudioTool.PITCH_CORRECTION
                            3 -> AudioStudioTool.AUDIO_MASTERING
                            else -> AudioStudioTool.VOCAL_MIXING
                        }
                    },
                    onShowMessage = onShowMessage
                )
            }
        }

        AudioStudioTool.AUDIO_MASTERING -> {
            val take = activeVocalTake
            if (take == null) {
                activeTool = AudioStudioTool.VOCAL_RECORDER
            } else {
                AudioMasteringScreen(
                    take = take,
                    onBack = { activeTool = AudioStudioTool.VOCAL_RECORDER },
                    onSaved = { updated ->
                        scope.launch {
                            VocalTakeSessionStore.upsert(context, updated)
                            recorderRefreshKey++
                            onMediaLibraryUpdated()
                            activeVocalTake = updated
                            activeTool = AudioStudioTool.VOCAL_RECORDER
                        }
                    },
                    onSelectStage = { stage ->
                        activeTool = when (stage) {
                            1 -> AudioStudioTool.PITCH_CORRECTION
                            2 -> AudioStudioTool.VOCAL_MIXING
                            else -> AudioStudioTool.AUDIO_MASTERING
                        }
                    },
                    onShowMessage = onShowMessage
                )
            }
        }

        AudioStudioTool.HUB -> {
            BackHandler(onBack = onBack)
            AudioStudioHubContent(
                tracksCount = audioTracks.size,
                initialTrackName = initialTrack?.displayName,
                onBack = onBack,
                onOpenTool = { tool ->
                    if (tool == AudioStudioTool.PITCH_CORRECTION) {
                        scope.launch {
                            val latestTake = VocalTakeSessionStore.loadAll(context).firstOrNull()
                            if (latestTake != null) {
                                onPauseMainPlayer()
                                pitchBackTool = AudioStudioTool.HUB
                                activeVocalTake = latestTake
                                activeTool = AudioStudioTool.PITCH_CORRECTION
                            } else if (initialTrack != null) {
                                val rec = VocalTakeRecord(
                                    id = "track_${System.currentTimeMillis()}",
                                    vocalUri = initialTrack.uri,
                                    vocalFileName = initialTrack.displayName,
                                    durationMs = initialTrack.durationMs,
                                    modeLabel = "Lagu Aktif"
                                )
                                VocalTakeSessionStore.upsert(context, rec)
                                onPauseMainPlayer()
                                pitchBackTool = AudioStudioTool.HUB
                                activeVocalTake = rec
                                activeTool = AudioStudioTool.PITCH_CORRECTION
                            } else {
                                onShowMessage("Pilih file audio vokal untuk dibuka di Koreksi Nada & Harmoni Otomatis.")
                                directPitchAudioPicker.launch(arrayOf("audio/*"))
                            }
                        }
                    } else {
                        if (tool == AudioStudioTool.VOCAL_RECORDER || tool == AudioStudioTool.AI_MUSIC_STUDIO) {
                            onPauseMainPlayer()
                        }
                        activeTool = tool
                    }
                }
            )
        }
    }
}

@Composable
private fun VocalRecorderScreen(
    audioTracks: List<MediaItemEntity>,
    refreshKey: Int,
    onBack: () -> Unit,
    onStopBeatPlayback: () -> Unit,
    onVocalSaved: (uri: String, fileName: String) -> Unit,
    onPlayVocal: (uri: String, fileName: String) -> Unit,
    onOpenPitchCorrection: (VocalTakeRecord) -> Unit,
    onOpenVocalMixing: (VocalTakeRecord) -> Unit,
    onOpenAudioMastering: (VocalTakeRecord) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val ext = LocalLembataColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0C10))
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0F1117))
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("vocal_recorder_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Rekam Vokal 1 m",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    "Panduan 3 Langkah: Persiapan • Rekam • Simpan",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF00E5B0)
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF22E6FF).copy(alpha = 0.18f))
                    .border(1.dp, Color(0xFF22E6FF).copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = Color(0xFF22E6FF))
            }
            Spacer(Modifier.width(8.dp))
        }

        VocalRecorderPanel(
            audioTracks = audioTracks,
            refreshKey = refreshKey,
            onStopBeatPlayback = onStopBeatPlayback,
            onVocalSaved = onVocalSaved,
            onPlayVocal = onPlayVocal,
            onOpenPitchCorrection = onOpenPitchCorrection,
            onOpenVocalMixing = onOpenVocalMixing,
            onOpenAudioMastering = onOpenAudioMastering,
            onShowMessage = onShowMessage
        )
    }
}

@Composable
private fun AudioStudioHubContent(
    tracksCount: Int,
    initialTrackName: String?,
    onBack: () -> Unit,
    onOpenTool: (AudioStudioTool) -> Unit
) {
    val ext = LocalLembataColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0F1117), Color(0xFF0B0C10), Color(0xFF08090C))
                )
            )
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("audio_studio_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Studio Audio",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                Text(
                    "Pencampur Jalur & Ruang Vokal • $tracksCount Audio Siap",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF00E5B0)
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF00E5B0).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = Color(0xFF00E5B0))
            }
            Spacer(Modifier.width(8.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!initialTrackName.isNullOrBlank()) {
                Surface(
                    color = Color(0xFF171922),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFF00E5B0).copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                ) {
                    Text(
                        "Lagu aktif siap diproses: $initialTrackName",
                        color = Color(0xFF00E5B0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // 1. Studio Musik AI (unified stem mixer & audio lab)
            AudioStudioFeatureCard(
                numberBadge = "01",
                title = "Studio Musik AI",
                subtitle = "Pisahkan 4 jalur (Vokal, Drum, Bass, Lainnya) dengan pencampur & gelombang langsung, deteksi Tempo/Kunci/Akor, Nada & Kecepatan, Metronom, Lirik & Mode Panggung.",
                badges = listOf("Pencampur 4 Jalur", "Akor & Tempo", "Musik Pengiring"),
                icon = Icons.Default.AutoAwesome,
                accentColor = Color(0xFFC084FC),
                testTag = "audio_studio_ai_music_card",
                onClick = { onOpenTool(AudioStudioTool.AI_MUSIC_STUDIO) }
            )

            // 2. Rekam Vokal Jarak 1 m (Standalone + Karaoke)
            AudioStudioFeatureCard(
                numberBadge = "02",
                title = "Rekam Vokal Jarak 1 m",
                subtitle = "Panduan 3 langkah mudah: pilih mode jarak & karaoke, pantau level suara langsung dengan penguatan otomatis, lalu simpan & olah (Koreksi Nada, Campur, Poles Akhir).",
                badges = listOf("Panduan 3 Langkah", "Penguat Otomatis 1 m", "Anti-Bocor"),
                icon = Icons.Default.Mic,
                accentColor = Color(0xFF00E5B0),
                testTag = "audio_studio_recorder_card",
                onClick = { onOpenTool(AudioStudioTool.VOCAL_RECORDER) }
            )

            // 3. Koreksi Nada & Harmoni Otomatis (Direct Link)
            AudioStudioFeatureCard(
                numberBadge = "03",
                title = "Koreksi Nada & Harmoni",
                subtitle = "Editor nada presisi dengan 7 alat nada, Setel Otomatis & Pas Skala, plus Harmoni Vokal Otomatis duet/trio/koor bebas benturan dalam 1 ketuk.",
                badges = listOf("Edit Nada Presisi", "Harmoni Otomatis", "Akses Cepat"),
                icon = Icons.Default.Tune,
                accentColor = Color(0xFFF59E42),
                testTag = "audio_studio_pitch_harmony_card",
                onClick = { onOpenTool(AudioStudioTool.PITCH_CORRECTION) }
            )

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun AudioStudioFeatureCard(
    numberBadge: String,
    title: String,
    subtitle: String,
    badges: List<String>,
    icon: ImageVector,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val cardInteraction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = cardInteraction,
        color = Color(0xFF161922),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .premiumPressFx(cardInteraction, RoundedCornerShape(20.dp), accentGlow = accentColor, isDark = true)
            .border(
                1.dp,
                Brush.linearGradient(listOf(accentColor.copy(alpha = 0.6f), Color(0xFF282C3A))),
                RoundedCornerShape(20.dp)
            )
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(accentColor.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(accentColor.copy(alpha = 0.85f), accentColor.copy(alpha = 0.35f))
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "FITUR $numberBadge",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp,
                            color = accentColor
                        )
                        Text(
                            title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(accentColor, Color(0xFF126BFF))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Buka $title",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    subtitle,
                    color = Color.White.copy(alpha = 0.76f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    badges.forEach { b ->
                        Surface(
                            color = accentColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                b,
                                color = accentColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
