package com.example.ui.screens.aimusic

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.example.media.MetronomeSound
import com.example.media.MusicTheoryUtil
import com.example.media.SongSection
import com.example.media.formatStudioTimecode
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AiMusicPitchTempoTab(
    hasActiveTrack: Boolean,
    detectedBpm: Float,
    detectedKeyLabel: String,
    durationMs: Long,
    semitoneShift: Int,
    centsShift: Int,
    preserveFormant: Boolean,
    speedPercent: Int,
    compareOriginalAB: Boolean,
    isRendering: Boolean,
    loopEnabled: Boolean,
    loopStartFrac: Float,
    loopEndFrac: Float,
    loopRepeats: Int,
    sections: List<SongSection>,
    metronomeBpm: Float,
    beatsPerBar: Int,
    accentFirstBeat: Boolean,
    countInEnabled: Boolean,
    flashEnabled: Boolean,
    metronomeSound: MetronomeSound,
    metronomeVolume: Float,
    metronomeRunning: Boolean,
    onSemitoneChange: (Int) -> Unit,
    onCentsChange: (Int) -> Unit,
    onPreserveFormantChange: (Boolean) -> Unit,
    onSpeedPercentChange: (Int) -> Unit,
    onCompareABChange: (Boolean) -> Unit,
    onResetPitchTempo: () -> Unit,
    onRenderPreviewPitchTempo: () -> Unit,
    onExportPitchTempo: () -> Unit,
    onLoopChange: (enabled: Boolean, start: Float, end: Float, repeats: Int) -> Unit,
    onSelectSectionLoop: (SongSection) -> Unit,
    onMetronomeBpmChange: (Float) -> Unit,
    onBeatsPerBarChange: (Int) -> Unit,
    onAccentChange: (Boolean) -> Unit,
    onCountInChange: (Boolean) -> Unit,
    onFlashChange: (Boolean) -> Unit,
    onSoundChange: (MetronomeSound) -> Unit,
    onMetronomeVolumeChange: (Float) -> Unit,
    onToggleMetronome: () -> Unit,
    onExportClickTrack: () -> Unit
) {
    val tapTimes = remember { mutableStateListOf<Long>() }
    var visualBeat by remember { mutableIntStateOf(0) }
    var isFlashOn by remember { mutableStateOf(false) }
    var lastTapReset by remember { mutableLongStateOf(0L) }

    LaunchedEffect(metronomeRunning, metronomeBpm, beatsPerBar) {
        if (!metronomeRunning) {
            visualBeat = 0
            isFlashOn = false
            return@LaunchedEffect
        }
        val period = MusicTheoryUtil.bpmToBeatMs(metronomeBpm)
        var b = 0
        while (true) {
            visualBeat = (b % beatsPerBar.coerceIn(1, 12)) + 1
            isFlashOn = true
            delay(85L)
            isFlashOn = false
            delay((period - 85L).coerceAtLeast(30L))
            b++
        }
    }

    val flashColor by animateColorAsState(
        targetValue = when {
            isFlashOn && flashEnabled && visualBeat == 1 -> AiStudioColors.Gold
            isFlashOn && flashEnabled -> AiStudioColors.Cyan
            else -> Color.White.copy(alpha = 0.08f)
        },
        label = "metro_flash"
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Pitch & Key Changer
        StudioCard(accent = AiStudioColors.Magenta) {
            StudioSectionHeader(
                title = "Pengubah Nada & Kunci",
                subtitle = "Geser nada tanpa mengubah tempo + jaga karakter suara",
                accent = AiStudioColors.Magenta,
                badge = "${if (semitoneShift > 0) "+$semitoneShift" else "$semitoneShift"} st"
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricChip("Kunci Asli", detectedKeyLabel, AiStudioColors.Cyan, Modifier.weight(1f))
                MetricChip("Kunci Baru", MusicTheoryUtil.transposeKeyLabel(detectedKeyLabel, semitoneShift), AiStudioColors.Magenta, Modifier.weight(1f))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = "−1 Nada",
                    onClick = { onSemitoneChange((semitoneShift - 1).coerceIn(-12, 12)) },
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 10.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ai_pitch_down_btn"
                )
                PremiumButton(
                    text = "0 st",
                    onClick = { onSemitoneChange(0); onCentsChange(0) },
                    enabled = semitoneShift != 0 || centsShift != 0,
                    tier = PremiumButtonTier.SECONDARY,
                    accentColor = AiStudioColors.Magenta,
                    contentColor = if (semitoneShift != 0 || centsShift != 0) AiStudioColors.Magenta else Color.White.copy(alpha = 0.45f),
                    fontSize = 11.5.sp,
                    cornerRadius = 10.dp,
                    modifier = Modifier.weight(0.68f),
                    testTag = "ai_pitch_reset_btn"
                )
                PremiumButton(
                    text = "+1 Nada",
                    onClick = { onSemitoneChange((semitoneShift + 1).coerceIn(-12, 12)) },
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 10.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ai_pitch_up_btn"
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(-4, -3, -2, -1, 0, 1, 2, 3, 4).forEach { st ->
                    StudioPillButton(
                        text = if (st > 0) "+$st" else "$st",
                        selected = semitoneShift == st,
                        accent = AiStudioColors.Magenta,
                        testTag = "ai_quick_semi_${if (st >= 0) "p$st" else "m${-st}"}"
                    ) { onSemitoneChange(st) }
                }
            }
            if (semitoneShift > 0) {
                Text(
                    "Saran Gitar: pasang Capo di fret $semitoneShift untuk bermain dengan bentuk akor asli.",
                    color = MoisesPalette.Gold,
                    fontSize = 11.sp
                )
            } else if (semitoneShift < 0) {
                Text(
                    "Turun ${-semitoneShift} semitone: cocok untuk vokal lebih santai atau setelan gitar lebih rendah.",
                    color = AiStudioColors.Cyan,
                    fontSize = 11.sp
                )
            }

            StudioLabeledSlider("Geser Nada (-12..+12)", "${if (semitoneShift > 0) "+" else ""}$semitoneShift st", semitoneShift.toFloat(), -12f..12f, AiStudioColors.Magenta, { onSemitoneChange(it.roundToInt()) })
            StudioLabeledSlider("Penyesuaian Halus (Sen)", "${if (centsShift > 0) "+" else ""}$centsShift ¢", centsShift.toFloat(), -50f..50f, AiStudioColors.Cyan, { onCentsChange(it.roundToInt()) })

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Jaga Karakter Suara Asli", color = Color.White, fontSize = 12.sp)
                Switch(checked = preserveFormant, onCheckedChange = onPreserveFormantChange)
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Bandingkan Asli & Hasil", color = Color.White, fontSize = 12.sp)
                Switch(checked = compareOriginalAB, onCheckedChange = onCompareABChange)
            }
        }

        // Tempo & Speed Changer
        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader(
                title = "Pengubah Tempo & Kecepatan",
                subtitle = "Ubah kecepatan lagu tanpa mengubah nada",
                accent = AiStudioColors.Cyan,
                badge = "$speedPercent%"
            )

            val effectiveBpm = detectedBpm * (speedPercent / 100f)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricChip("BPM Asli", String.format(Locale.US, "%.1f", detectedBpm), Color.White.copy(alpha = 0.8f), Modifier.weight(1f))
                MetricChip("BPM Baru", String.format(Locale.US, "%.1f", effectiveBpm), AiStudioColors.Cyan, Modifier.weight(1f))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = "−5% Lambat",
                    onClick = { onSpeedPercentChange((speedPercent - 5).coerceIn(50, 200)) },
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 10.dp,
                    modifier = Modifier.weight(1f)
                )
                PremiumButton(
                    text = "+5% Cepat",
                    onClick = { onSpeedPercentChange((speedPercent + 5).coerceIn(50, 200)) },
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 10.dp,
                    modifier = Modifier.weight(1f)
                )
            }

            StudioLabeledSlider("Kecepatan Latihan (%)", "$speedPercent%", speedPercent.toFloat(), 50f..200f, AiStudioColors.Cyan, { onSpeedPercentChange(it.roundToInt()) })

            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60, 75, 85, 100, 115, 125, 150).forEach { pct ->
                    StudioPillButton("$pct%", speedPercent == pct, AiStudioColors.Cyan) { onSpeedPercentChange(pct) }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = if (isRendering) "Merender..." else "Terapkan & Putar",
                    onClick = onRenderPreviewPitchTempo,
                    enabled = hasActiveTrack && !isRendering,
                    isLoading = isRendering,
                    tier = PremiumButtonTier.PRIMARY,
                    accentColor = AiStudioColors.Magenta,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ai_render_pitch_tempo_btn"
                )
                PremiumButton(
                    text = "Simpan",
                    onClick = onExportPitchTempo,
                    enabled = hasActiveTrack && !isRendering,
                    tier = PremiumButtonTier.SUCCESS,
                    leadingIcon = Icons.Default.Download,
                    accentColor = AiStudioColors.Cyan,
                    contentColor = Color(0xFF041510),
                    fontSize = 11.sp,
                    cornerRadius = 12.dp,
                    testTag = "ai_export_pitch_tempo_btn"
                )
                PremiumButton(
                    text = "Ulang",
                    onClick = onResetPitchTempo,
                    tier = PremiumButtonTier.SECONDARY,
                    accentColor = AiStudioColors.Gold,
                    contentColor = AiStudioColors.Gold,
                    fontSize = 11.sp,
                    cornerRadius = 12.dp,
                    testTag = "ai_reset_pitch_tempo_btn"
                )
            }
        }

        // Song Sections & A-B Loop Practice
        StudioCard(accent = AiStudioColors.Gold) {
            StudioSectionHeader(
                title = "Latihan Ulang (A–B) & Bagian Lagu",
                subtitle = "Ulangi rentang waktu atau bagian tertentu saat berlatih",
                accent = AiStudioColors.Gold
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Ulangi Bagian (A–B)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Switch(checked = loopEnabled, onCheckedChange = { onLoopChange(it, loopStartFrac, loopEndFrac, loopRepeats) })
            }
            RangeSlider(
                value = loopStartFrac..loopEndFrac,
                onValueChange = { r -> onLoopChange(loopEnabled, r.start, (r.endInclusive).coerceAtLeast(r.start + 0.02f), loopRepeats) },
                valueRange = 0f..1f
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("A: ${formatStudioTimecode((loopStartFrac * durationMs).toLong())}", color = AiStudioColors.Gold, fontSize = 11.sp)
                Text("Ulang: ${if (loopRepeats == 0) "∞" else "${loopRepeats}x"}", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                Text("B: ${formatStudioTimecode((loopEndFrac * durationMs).toLong())}", color = AiStudioColors.Gold, fontSize = 11.sp)
            }
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Tak Terbatas", 2 to "2x", 4 to "4x", 8 to "8x").forEach { (rep, lbl) ->
                    StudioPillButton(lbl, loopRepeats == rep, AiStudioColors.Gold) { onLoopChange(loopEnabled, loopStartFrac, loopEndFrac, rep) }
                }
            }
            if (sections.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sections.forEach { sec ->
                        val secStart = if (durationMs > 0L) (sec.startMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                        val secEnd = if (durationMs > 0L) (sec.endMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                        val isSelected = loopEnabled && kotlin.math.abs(loopStartFrac - secStart) < 0.03f && kotlin.math.abs(loopEndFrac - secEnd) < 0.03f
                        val secDurSec = ((sec.endMs - sec.startMs).coerceAtLeast(0L) / 1000L)
                        StudioPillButton(
                            text = if (secDurSec > 0L) "${sec.name} · ${secDurSec}d" else sec.name,
                            selected = isSelected,
                            accent = AiStudioColors.Green,
                            testTag = "ai_loop_section_${sec.name.lowercase().replace(" ", "_")}"
                        ) { onSelectSectionLoop(sec) }
                    }
                }
            }
        }

        // Smart Metronome
        StudioCard(accent = AiStudioColors.Green) {
            StudioSectionHeader(
                title = "Metronom Pintar",
                subtitle = "Ikuti tempo lagu, Ketuk Tempo, Hitung Awal & Ekspor Ketukan WAV",
                accent = AiStudioColors.Green,
                badge = "${String.format(Locale.US, "%.0f", metronomeBpm)} BPM"
            )

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(flashColor)
                        .border(2.dp, if (visualBeat == 1 && metronomeRunning) AiStudioColors.Gold else AiStudioColors.Green, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (metronomeRunning && visualBeat > 0) "$visualBeat" else "•",
                        color = if (isFlashOn && flashEnabled) Color(0xFF040720) else Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PremiumButton(
                            text = if (metronomeRunning) "Berhenti" else "Mulai",
                            onClick = onToggleMetronome,
                            tier = if (metronomeRunning) PremiumButtonTier.DANGER else PremiumButtonTier.SUCCESS,
                            leadingIcon = if (metronomeRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                            accentColor = if (metronomeRunning) AiStudioColors.Red else AiStudioColors.Green,
                            contentColor = if (metronomeRunning) Color.White else Color(0xFF040720),
                            fontSize = 12.5.sp,
                            cornerRadius = 12.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "ai_metronome_toggle_btn"
                        )
                        PremiumButton(
                            text = "Ketuk",
                            onClick = {
                                val now = System.currentTimeMillis()
                                if (now - lastTapReset > 2500L) tapTimes.clear()
                                lastTapReset = now
                                tapTimes.add(now)
                                if (tapTimes.size > 6) tapTimes.removeAt(0)
                                if (tapTimes.size >= 2) {
                                    val diffs = (1 until tapTimes.size).map { tapTimes[it] - tapTimes[it - 1] }.filter { it in 200L..2000L }
                                    if (diffs.isNotEmpty()) {
                                        val avg = diffs.average()
                                        onMetronomeBpmChange((60_000.0 / avg).toFloat().coerceIn(40f, 240f))
                                    }
                                }
                            },
                            tier = PremiumButtonTier.SECONDARY,
                            leadingIcon = Icons.Default.TouchApp,
                            accentColor = AiStudioColors.Gold,
                            contentColor = Color.White,
                            fontSize = 12.sp,
                            cornerRadius = 12.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            testTag = "ai_tap_tempo_btn"
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(2, 3, 4, 5, 6).forEach { b ->
                            StudioPillButton("$b/4", beatsPerBar == b, AiStudioColors.Green) { onBeatsPerBarChange(b) }
                        }
                        StudioPillButton("0.5×", false, AiStudioColors.Cyan, "ai_metro_half_btn") {
                            onMetronomeBpmChange((metronomeBpm * 0.5f).coerceIn(40f, 240f))
                        }
                        StudioPillButton("2×", false, AiStudioColors.Cyan, "ai_metro_double_btn") {
                            onMetronomeBpmChange((metronomeBpm * 2f).coerceIn(40f, 240f))
                        }
                        if (detectedBpm >= 40f && kotlin.math.abs(metronomeBpm - detectedBpm) >= 1f) {
                            StudioPillButton("Ikuti ${detectedBpm.roundToInt()}", false, AiStudioColors.Gold, "ai_metro_sync_song_btn") {
                                onMetronomeBpmChange(detectedBpm.coerceIn(40f, 240f))
                            }
                        }
                    }
                }
            }

            StudioLabeledSlider("Tempo Manual", "${metronomeBpm.roundToInt()} BPM", metronomeBpm, 40f..240f, AiStudioColors.Green, onMetronomeBpmChange)
            StudioLabeledSlider("Volume Klik", "${(metronomeVolume * 100).toInt()}%", metronomeVolume, 0f..1f, AiStudioColors.Cyan, onMetronomeVolumeChange)

            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetronomeSound.entries.forEach { s ->
                    StudioPillButton(s.label, metronomeSound == s, AiStudioColors.Green) { onSoundChange(s) }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Aksen Ketukan 1", color = Color.White, fontSize = 12.sp)
                Switch(checked = accentFirstBeat, onCheckedChange = onAccentChange)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Hitung Awal 1 Birama", color = Color.White, fontSize = 12.sp)
                Switch(checked = countInEnabled, onCheckedChange = onCountInChange)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Kilat Layar Saat Ketukan", color = Color.White, fontSize = 12.sp)
                Switch(checked = flashEnabled, onCheckedChange = onFlashChange)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = "Ikut Tempo Lagu",
                    onClick = { onMetronomeBpmChange(detectedBpm.coerceIn(40f, 240f)) },
                    tier = PremiumButtonTier.SECONDARY,
                    contentColor = Color.White,
                    fontSize = 11.5.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                )
                PremiumButton(
                    text = "Simpan Ketukan",
                    onClick = onExportClickTrack,
                    tier = PremiumButtonTier.PRIMARY,
                    leadingIcon = Icons.Default.Download,
                    accentColor = AiStudioColors.Gold,
                    contentColor = Color(0xFF040720),
                    fontSize = 11.5.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                    testTag = "ai_export_click_btn"
                )
            }
        }
    }
}
