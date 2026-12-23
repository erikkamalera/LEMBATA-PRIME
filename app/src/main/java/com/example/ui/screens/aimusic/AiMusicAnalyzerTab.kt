package com.example.ui.screens.aimusic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.AiMusicAnalysisResult
import com.example.media.SongSection
import com.example.media.formatStudioTimecode
import java.util.Locale

@Composable
fun AiMusicAnalyzerTab(
    hasActiveTrack: Boolean,
    activeTrackTitle: String,
    isAnalyzing: Boolean,
    progress: Float,
    progressMessage: String,
    analysis: AiMusicAnalysisResult?,
    semitoneShift: Int,
    currentPositionMs: Long,
    sections: List<SongSection>,
    onStartAnalyze: () -> Unit,
    onJumpToMs: (Long) -> Unit,
    onToggleFavoriteSection: (Int) -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader(
                title = "AI Music Analyzer",
                subtitle = if (hasActiveTrack) "Trek: $activeTrackTitle" else "Pilih atau impor audio terlebih dahulu",
                accent = AiStudioColors.Cyan,
                badge = "BPM • Key • Chord"
            )

            if (isAnalyzing) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = AiStudioColors.Cyan,
                    trackColor = Color.White.copy(alpha = 0.12f)
                )
                Text(progressMessage, color = AiStudioColors.Cyan, fontSize = 12.sp)
            }

            Button(
                onClick = onStartAnalyze,
                enabled = hasActiveTrack && !isAnalyzing,
                colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Cyan, contentColor = Color(0xFF040720)),
                modifier = Modifier.fillMaxWidth().testTag("ai_studio_analyze_btn")
            ) {
                Icon(Icons.Default.Analytics, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (analysis == null) "Analisis Lagu Lengkap" else "Analisis Ulang", fontWeight = FontWeight.Bold)
            }
        }

        if (analysis != null) {
            val tempo = analysis.tempoResult
            val activeChord = analysis.chords.firstOrNull { currentPositionMs in it.startMs..it.endMs }
                ?: analysis.chords.firstOrNull()

            StudioCard(accent = AiStudioColors.Gold) {
                StudioSectionHeader(
                    title = "Ringkasan Analisis Musik",
                    subtitle = "Kualitas deteksi: ${tempo.detectionQuality} • ${tempo.genreHint}",
                    accent = AiStudioColors.Gold
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChip("BPM", String.format(Locale.US, "%.1f", tempo.bpm), AiStudioColors.Cyan, Modifier.weight(1f))
                    MetricChip("Key Asli", analysis.keyLabel, AiStudioColors.Magenta, Modifier.weight(1f))
                    MetricChip("Birama", tempo.timeSignature, AiStudioColors.Gold, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChip(
                        "Key Transpose",
                        analysis.transposedKeyLabel(semitoneShift),
                        AiStudioColors.Green,
                        Modifier.weight(1f)
                    )
                    MetricChip(
                        "Vokal Aktif",
                        "${(analysis.vocalActivityRatio * 100).toInt()}%",
                        AiStudioColors.Blue,
                        Modifier.weight(1f)
                    )
                    MetricChip(
                        "Stabilitas",
                        if (tempo.isVariableTempo) "Dinamis" else "${(tempo.tempoStability * 100).toInt()}%",
                        AiStudioColors.Amber,
                        Modifier.weight(1f)
                    )
                }

                Text(
                    "Beat est.: ${tempo.beatCountEstimate} ketukan • Half: ${String.format(Locale.US, "%.1f", tempo.halfBpm)} • Double: ${String.format(Locale.US, "%.1f", tempo.doubleBpm)} • Confidence BPM: ${(tempo.confidence * 100).toInt()}%",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 11.sp
                )
            }

            // Real-time chord tracker
            StudioCard(accent = AiStudioColors.Magenta) {
                StudioSectionHeader(
                    title = "Progresi Akor (Real-Time Sync)",
                    subtitle = "Ketuk akor untuk melompat ke posisi waktunya",
                    accent = AiStudioColors.Magenta,
                    badge = if (semitoneShift != 0) "Shift ${if (semitoneShift > 0) "+$semitoneShift" else "$semitoneShift"} st" else "Asli"
                )
                if (activeChord != null) {
                    Surface(
                        color = AiStudioColors.Magenta.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, AiStudioColors.Magenta, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("AKOR SAAT INI", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(
                                activeChord.transposedLabel(semitoneShift),
                                color = Color.White,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(formatStudioTimecode(activeChord.startMs), color = AiStudioColors.Cyan, fontSize = 12.sp)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    analysis.chords.forEach { chord ->
                        val isNow = chord == activeChord
                        Surface(
                            color = if (isNow) AiStudioColors.Magenta.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .border(1.dp, if (isNow) AiStudioColors.Magenta else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                .clickable { onJumpToMs(chord.startMs) }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(chord.transposedLabel(semitoneShift), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(formatStudioTimecode(chord.startMs), color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                            }
                        }
                    }
                }
            }

            // Song sections
            StudioCard(accent = AiStudioColors.Green) {
                StudioSectionHeader(
                    title = "Struktur Lagu (Intro / Verse / Chorus / Bridge / Outro)",
                    subtitle = "Ketuk bagian untuk langsung memutar atau tandai favorit",
                    accent = AiStudioColors.Green
                )
                sections.forEach { sec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(10.dp))
                            .clickable { onJumpToMs(sec.startMs) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sec.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("${formatStudioTimecode(sec.startMs)} – ${formatStudioTimecode(sec.endMs)}", color = AiStudioColors.Green, fontSize = 11.sp)
                        }
                        IconButton(onClick = { onToggleFavoriteSection(sec.id) }) {
                            Icon(
                                if (sec.isFavorite) Icons.Default.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Favorit ${sec.name}",
                                tint = if (sec.isFavorite) AiStudioColors.Gold else Color.White.copy(alpha = 0.55f)
                            )
                        }
                    }
                }
            }

            // Waveform, Spectrum & Spectrogram
            StudioCard(accent = AiStudioColors.Blue) {
                StudioSectionHeader("Waveform, Frequency Spectrum & Spectrogram", accent = AiStudioColors.Blue)
                Text("Waveform Envelope", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                StudioWaveformCanvas(
                    waveform = analysis.waveform,
                    playheadFraction = if (analysis.durationMs > 0) currentPositionMs.toFloat() / analysis.durationMs else 0f,
                    accent = AiStudioColors.Cyan
                )
                Text("Frequency Spectrum (40 Hz – 14 kHz)", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                StudioSpectrumCanvas(bins = analysis.spectrumBins, accent = AiStudioColors.Magenta)
                Text("Spectrogram Energi Waktu–Frekuensi", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                StudioSpectrogramCanvas(frames = analysis.spectrogram)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onExportCsv,
                        colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Blue, contentColor = Color(0xFF040720)),
                        modifier = Modifier.weight(1f).testTag("ai_export_csv_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("CSV", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onExportPdf,
                        modifier = Modifier.weight(1f).testTag("ai_export_pdf_btn")
                    ) {
                        Text("Laporan PDF", color = Color.White)
                    }
                }
            }
        }
    }
}
