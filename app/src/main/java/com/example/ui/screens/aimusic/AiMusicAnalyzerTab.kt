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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.AiMusicAnalysisResult
import com.example.media.MusicTheoryUtil
import com.example.media.SongSection
import com.example.media.formatStudioTimecode
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import com.example.ui.components.premiumPressFx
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
    var chordDiagramMode by remember { mutableStateOf("GITAR") } // GITAR, PIANO, OFF
    var chordChartMode by remember { mutableStateOf("TICKER") } // TICKER, GRID
    var capoFret by remember { mutableIntStateOf(0) }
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

            PremiumButton(
                text = if (analysis == null) "Analisis Lagu Lengkap" else "Analisis Ulang",
                onClick = onStartAnalyze,
                enabled = hasActiveTrack && !isAnalyzing,
                isLoading = isAnalyzing,
                tier = PremiumButtonTier.PRIMARY,
                leadingIcon = Icons.Default.Analytics,
                accentColor = AiStudioColors.Cyan,
                contentColor = Color(0xFF040720),
                fontSize = 13.sp,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "ai_studio_analyze_btn"
            )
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
                    val effectiveShift = semitoneShift - capoFret
                    val activeLabel = activeChord.transposedLabel(semitoneShift)
                    val shapeLabel = activeChord.transposedLabel(effectiveShift)
                    val matchedDiagram = remember(shapeLabel) {
                        MusicTheoryUtil.CHORD_LIBRARY.firstOrNull { it.name.equals(shapeLabel, ignoreCase = true) }
                    }
                    val activePitchClasses = remember(activeChord, effectiveShift) {
                        val rootPc = ((activeChord.rootIndex + effectiveShift) % 12 + 12) % 12
                        val third = if (activeChord.isMinor) 3 else 4
                        setOf(rootPc, (rootPc + third) % 12, (rootPc + 7) % 12)
                    }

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
                            Column {
                                Text("AKOR SAAT INI", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                if (capoFret > 0) {
                                    Text("Bentuk: $shapeLabel (Capo $capoFret)", color = MoisesPalette.Gold, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Text(
                                activeLabel,
                                color = Color.White,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(formatStudioTimecode(activeChord.startMs), color = AiStudioColors.Cyan, fontSize = 12.sp)
                        }
                    }

                    // Instrument diagram mode switcher (Moises Smart Chord View)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StudioPillButton("Gitar", chordDiagramMode == "GITAR", MoisesPalette.Master, "ai_chord_mode_guitar") { chordDiagramMode = "GITAR" }
                        StudioPillButton("Piano", chordDiagramMode == "PIANO", MoisesPalette.Bass, "ai_chord_mode_piano") { chordDiagramMode = "PIANO" }
                        StudioPillButton("Sembunyikan", chordDiagramMode == "OFF", MoisesPalette.Muted) { chordDiagramMode = "OFF" }
                        StudioPillButton(
                            if (chordChartMode == "GRID") "Tampilan: Grid" else "Tampilan: Ticker",
                            chordChartMode == "GRID",
                            AiStudioColors.Magenta,
                            "ai_chord_chart_view_toggle"
                        ) {
                            chordChartMode = if (chordChartMode == "GRID") "TICKER" else "GRID"
                        }
                    }

                    if (chordDiagramMode == "GITAR") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (matchedDiagram != null) {
                                GuitarChordCanvas(diagram = matchedDiagram, accent = MoisesPalette.Master)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = if (matchedDiagram != null) "Diagram Fret • ${matchedDiagram.name} (${matchedDiagram.quality})" else "Diagram $shapeLabel tidak tersedia di pustaka dasar",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Saran Capo (Fret $capoFret):", color = MoisesPalette.Muted, fontSize = 10.5.sp)
                                    val openChords = remember { setOf("C", "D", "E", "G", "A", "Am", "Dm", "Em") }
                                    val autoCapoInt = remember { MutableInteractionSource() }
                                    Surface(
                                        onClick = {
                                            val bestFret = (0..7).maxByOrNull { fret ->
                                                analysis.chords.count { ch ->
                                                    ch.transposedLabel(semitoneShift - fret) in openChords
                                                }
                                            } ?: 0
                                            capoFret = bestFret
                                        },
                                        interactionSource = autoCapoInt,
                                        color = MoisesPalette.Master.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(6.dp))
                                            .premiumPressFx(autoCapoInt, RoundedCornerShape(6.dp), accentGlow = MoisesPalette.Master, isDark = true)
                                            .border(0.75.dp, MoisesPalette.Master.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                            .testTag("ai_auto_capo_btn")
                                    ) {
                                        Text(
                                            text = "Auto Capo Mudah",
                                            color = MoisesPalette.Master,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                    if (capoFret > 0) {
                                        val rstCapoInt = remember { MutableInteractionSource() }
                                        Surface(
                                            onClick = { capoFret = 0 },
                                            interactionSource = rstCapoInt,
                                            color = Color.White.copy(alpha = 0.08f),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(6.dp))
                                                .premiumPressFx(rstCapoInt, RoundedCornerShape(6.dp), accentGlow = MoisesPalette.Gold, isDark = true)
                                                .border(0.7.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                                                .testTag("ai_reset_capo_btn")
                                        ) {
                                            Text(
                                                text = "Reset",
                                                color = MoisesPalette.Gold,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    (0..7).forEach { fret ->
                                        StudioPillButton(
                                            text = if (fret == 0) "Tanpa" else "$fret",
                                            selected = capoFret == fret,
                                            accent = MoisesPalette.Gold
                                        ) { capoFret = fret }
                                    }
                                }
                            }
                        }
                    } else if (chordDiagramMode == "PIANO") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Tuts Piano • $shapeLabel (${activePitchClasses.joinToString(", ") { MusicTheoryUtil.NOTE_NAMES[it] }})",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            PianoChordCanvas(activePitchClasses = activePitchClasses, accent = MoisesPalette.Bass)
                        }
                    }
                }
                if (chordChartMode == "GRID") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        analysis.chords.chunked(4).forEach { rowChords ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowChords.forEach { chord ->
                                    val isNow = chord == activeChord
                                    val chordInt = remember(chord.startMs, chord.rootIndex, "grid") { MutableInteractionSource() }
                                    Surface(
                                        onClick = { onJumpToMs(chord.startMs) },
                                        interactionSource = chordInt,
                                        color = if (isNow) AiStudioColors.Magenta.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.06f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .premiumPressFx(chordInt, RoundedCornerShape(10.dp), accentGlow = if (isNow) AiStudioColors.Magenta else null, isDark = true)
                                            .border(1.dp, if (isNow) AiStudioColors.Magenta else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(chord.transposedLabel(semitoneShift - capoFret), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text(formatStudioTimecode(chord.startMs), color = Color.White.copy(alpha = 0.6f), fontSize = 9.sp)
                                        }
                                    }
                                }
                                repeat(4 - rowChords.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        analysis.chords.forEach { chord ->
                            val isNow = chord == activeChord
                            val chordInt = remember(chord.startMs, chord.rootIndex) { MutableInteractionSource() }
                            Surface(
                                onClick = { onJumpToMs(chord.startMs) },
                                interactionSource = chordInt,
                                color = if (isNow) AiStudioColors.Magenta.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.06f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .premiumPressFx(chordInt, RoundedCornerShape(10.dp), accentGlow = if (isNow) AiStudioColors.Magenta else null, isDark = true)
                                    .border(1.dp, if (isNow) AiStudioColors.Magenta else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(chord.transposedLabel(semitoneShift - capoFret), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(formatStudioTimecode(chord.startMs), color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                }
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
                    PremiumButton(
                        text = "Unduh CSV",
                        onClick = onExportCsv,
                        tier = PremiumButtonTier.ACTION,
                        leadingIcon = Icons.Default.Download,
                        accentColor = AiStudioColors.Blue,
                        contentColor = Color(0xFF040720),
                        fontSize = 12.5.sp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.weight(1f),
                        testTag = "ai_export_csv_btn"
                    )
                    PremiumButton(
                        text = "Unduh PDF",
                        onClick = onExportPdf,
                        tier = PremiumButtonTier.SECONDARY,
                        leadingIcon = Icons.Default.Download,
                        contentColor = Color.White,
                        fontSize = 12.5.sp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.weight(1f),
                        testTag = "ai_export_pdf_btn"
                    )
                }
            }
        }
    }
}
