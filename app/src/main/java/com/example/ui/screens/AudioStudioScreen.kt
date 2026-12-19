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
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.MediaItemEntity
import com.example.ui.theme.LocalLembataColors

enum class AudioStudioTool {
    HUB,
    TEMPO_DETECTOR,
    VOCAL_SEPARATOR,
    FL_STUDIO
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
    var activeTool by remember { mutableStateOf(AudioStudioTool.HUB) }
    var studioBpm by remember { mutableStateOf<Float?>(null) }

    when (activeTool) {
        AudioStudioTool.TEMPO_DETECTOR -> TempoDetectorScreen(
            audioTracks = audioTracks,
            initialTrack = initialTrack,
            onBack = { activeTool = AudioStudioTool.HUB },
            onSendBpmToStudio = { bpm ->
                studioBpm = bpm
                onPauseMainPlayer()
                activeTool = AudioStudioTool.FL_STUDIO
                onShowMessage("BPM ${String.format("%.1f", bpm)} dikirim ke Audio Studio (FL).")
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

        AudioStudioTool.FL_STUDIO -> FlStudioScreen(
            initialBpm = studioBpm,
            onBack = { activeTool = AudioStudioTool.HUB },
            onExported = { uri, fileName ->
                onMediaLibraryUpdated()
                onShowMessage("Audio Studio tersimpan: Music/LEMBATA_STUDIO/$fileName")
                onPlayExportedAudio(uri, fileName, "LEMBATA STUDIO")
            },
            onShowMessage = onShowMessage
        )

        AudioStudioTool.HUB -> {
            BackHandler(onBack = onBack)
            AudioStudioHubContent(
                tracksCount = audioTracks.size,
                initialTrackName = initialTrack?.displayName,
                onBack = onBack,
                onOpenTool = { tool ->
                    if (tool == AudioStudioTool.FL_STUDIO || tool == AudioStudioTool.VOCAL_SEPARATOR) {
                        onPauseMainPlayer()
                    }
                    activeTool = tool
                }
            )
        }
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
                    listOf(Color(0xFF0A0F17), Color(0xFF101722), Color(0xFF0B111A))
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
                    "Suite Produksi Musik Profesional • $tracksCount Audio Siap",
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
                subtitle = "Analisis BPM sangat akurat (presisi 0.1 BPM) dengan comb-filter autocorrelation, peta transien, spektrum korelasi, Tap Tempo & metronom klik.",
                badges = listOf("Akurasi Tinggi", "Metronom", "Tap Tempo"),
                icon = Icons.Default.Speed,
                accentColor = Color(0xFF28D7B4),
                testTag = "audio_studio_tempo_card",
                onClick = { onOpenTool(AudioStudioTool.TEMPO_DETECTOR) }
            )

            // 2. Pemisah Vokal dengan Musik
            AudioStudioFeatureCard(
                numberBadge = "02",
                title = "Pemisah Vokal dengan Musik",
                subtitle = "Pisahkan vokal & instrumen kualitas studio (Mid/Side + 4th-order crossover), pratinjau A/B real-time, lalu ekspor 2 file WAV 44.1 kHz.",
                badges = listOf("Vokal + Karaoke", "A/B Mixer", "WAV 44.1kHz"),
                icon = Icons.Default.Mic,
                accentColor = Color(0xFFA97BFF),
                testTag = "audio_studio_vocal_card",
                onClick = { onOpenTool(AudioStudioTool.VOCAL_SEPARATOR) }
            )

            // 3. Audio Studio (FL Studio Style)
            AudioStudioFeatureCard(
                numberBadge = "03",
                title = "Audio Studio",
                subtitle = "Workstation musik bergaya FL Studio lengkap: Channel Rack 16-step, 8 instrumen synth, Piano Roll, Mixer + FX (Reverb/Delay/Drive), 8-Bar Playlist & ekspor WAV.",
                badges = listOf("Channel Rack", "Piano Roll", "Mixer & Playlist"),
                icon = Icons.Default.Piano,
                accentColor = Color(0xFFFF7A2F),
                testTag = "audio_studio_fl_card",
                onClick = { onOpenTool(AudioStudioTool.FL_STUDIO) }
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
        color = Color(0xFF141C28),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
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
                            .background(accentColor.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(30.dp))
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
                            .background(accentColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Buka $title",
                            tint = Color(0xFF0A0D12),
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
