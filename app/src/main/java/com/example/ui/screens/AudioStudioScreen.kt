package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Speed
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
import com.example.ui.theme.LocalLembataColors
import kotlinx.coroutines.launch

enum class AudioStudioTool {
    HUB,
    TEMPO_DETECTOR,
    VOCAL_SEPARATOR,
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
    var activeVocalTake by remember { mutableStateOf<VocalTakeRecord?>(null) }
    var recorderRefreshKey by remember { mutableIntStateOf(0) }

    when (activeTool) {
        AudioStudioTool.TEMPO_DETECTOR -> TempoDetectorScreen(
            audioTracks = audioTracks,
            initialTrack = initialTrack,
            onBack = { activeTool = AudioStudioTool.HUB },
            onSendBpmToStudio = { bpm ->
                onShowMessage("BPM ${String.format("%.1f", bpm)} siap dipakai di metronom & Video Editor.")
            },
            onShowMessage = onShowMessage
        )

        AudioStudioTool.VOCAL_SEPARATOR -> VocalSeparatorScreen(
            audioTracks = audioTracks,
            initialTrack = initialTrack,
            onBack = { activeTool = AudioStudioTool.HUB },
            onStemsExported = { vocName, instName ->
                onMediaLibraryUpdated()
                onShowMessage("Stem tersimpan: $vocName & $instName di Music/LEMBATA_STEMS/")
            },
            onPlayExportedFile = { uri, fileName ->
                onPlayExportedAudio(uri, fileName, "LEMBATA STEMS")
            },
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
                activeTool = AudioStudioTool.VOCAL_RECORDER
            } else {
                VocalPitchCorrectionScreen(
                    take = take,
                    onBack = { activeTool = AudioStudioTool.VOCAL_RECORDER },
                    onSaved = { updated, goToMixing ->
                        scope.launch {
                            VocalTakeSessionStore.upsert(context, updated)
                            recorderRefreshKey++
                            onMediaLibraryUpdated()
                            activeVocalTake = updated
                            activeTool = if (goToMixing) {
                                AudioStudioTool.VOCAL_MIXING
                            } else {
                                AudioStudioTool.VOCAL_RECORDER
                            }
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
                    if (tool == AudioStudioTool.VOCAL_RECORDER || tool == AudioStudioTool.VOCAL_SEPARATOR) {
                        onPauseMainPlayer()
                    }
                    activeTool = tool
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
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF060B32), Color(0xFF0B1752), Color(0xFF040720))
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("vocal_recorder_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Rekam Vokal 1 m",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                Text(
                    "Karaoke • Pitch Correction • Mixing • Mastering",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.goldAccent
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
                    listOf(Color(0xFF060B32), Color(0xFF0B1752), Color(0xFF040720))
                )
            )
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
                    "Audio Studio",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                Text(
                    "Alat Audio Profesional • $tracksCount Audio Siap",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.goldAccent
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(ext.goldAccent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = ext.goldAccent)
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
                    color = ext.goldAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Lagu terpilih siap diproses: $initialTrackName",
                        color = ext.goldAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // 1. Deteksi Tempo Musik
            AudioStudioFeatureCard(
                numberBadge = "01",
                title = "Deteksi Tempo Musik",
                subtitle = "Analisis BPM akurat (presisi 0.1 BPM) dengan comb-filter autocorrelation, peta transien, Tap Tempo, metronom klik & hitungan waktu delay/bar.",
                badges = listOf("Akurasi Tinggi", "Metronom", "Tap Tempo"),
                icon = Icons.Default.Speed,
                accentColor = Color(0xFF22E6FF),
                testTag = "audio_studio_tempo_card",
                onClick = { onOpenTool(AudioStudioTool.TEMPO_DETECTOR) }
            )

            // 2. Pemisah Vokal dengan Musik
            AudioStudioFeatureCard(
                numberBadge = "02",
                title = "Pemisah Vokal dengan Musik",
                subtitle = "Pisahkan vokal & instrumen presisi studio (STFT Spectral FFT 2048-pt + phase coherence), pratinjau A/B real-time, lalu ekspor 2 file WAV 44.1 kHz.",
                badges = listOf("Vokal + Karaoke", "A/B Mixer", "WAV 44.1kHz"),
                icon = Icons.Default.GraphicEq,
                accentColor = Color(0xFFD83AFF),
                testTag = "audio_studio_vocal_card",
                onClick = { onOpenTool(AudioStudioTool.VOCAL_SEPARATOR) }
            )

            // 3. Rekam Vokal Jarak 1 m (Standalone + Karaoke)
            AudioStudioFeatureCard(
                numberBadge = "03",
                title = "Rekam Vokal Jarak 1 m",
                subtitle = "Rekam vokal jarak ±1 meter dengan auto-gain & normalisasi pintar agar suara besar & jelas, plus karaoke anti-bocor.",
                badges = listOf("Auto-Gain 1m", "Vokal + Mix", "WAV 44.1kHz"),
                icon = Icons.Default.Mic,
                accentColor = Color(0xFF1DB8FF),
                testTag = "audio_studio_recorder_card",
                onClick = { onOpenTool(AudioStudioTool.VOCAL_RECORDER) }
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
    Surface(
        onClick = onClick,
        color = Color(0xDD0D1750),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                Brush.linearGradient(listOf(accentColor.copy(alpha = 0.65f), Color(0xFF283E99).copy(alpha = 0.5f))),
                RoundedCornerShape(22.dp)
            )
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(accentColor.copy(alpha = 0.22f), Color(0xFF0A1448).copy(alpha = 0.35f), Color.Transparent)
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
