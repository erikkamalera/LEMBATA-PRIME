package com.example.ui.screens

import android.media.AudioTrack
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.MediaItemEntity
import com.example.core.util.FormatUtils
import com.example.media.AudioMixerEngine
import com.example.media.DecodedAudioTrack
import com.example.media.MIX_SAMPLE_RATE
import com.example.media.MixParams
import com.example.media.MixerDspProcessor
import com.example.media.STUDIO_MIX_PRESETS
import com.example.ui.components.LuxuryTopBar
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.OceanSapphire
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun AudioMixerScreen(
    audioTracks: List<MediaItemEntity>,
    videoTracks: List<MediaItemEntity> = emptyList(),
    initialTrack: MediaItemEntity? = null,
    onBack: () -> Unit,
    onPauseMainPlayer: () -> Unit,
    onResetMainPlayerMix: () -> Unit = {},
    onMixSaved: (savedUri: String, fileName: String) -> Unit,
    onPlaySavedMix: (savedUri: String, fileName: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalLembataColors.current

    var deckA by remember { mutableStateOf<DecodedAudioTrack?>(null) }
    var deckB by remember { mutableStateOf<DecodedAudioTrack?>(null) }
    var loadingDeck by remember { mutableStateOf<String?>(null) }
    var loadProgress by remember { mutableFloatStateOf(0f) }

    var params by remember { mutableStateOf(MixParams()) }
    var activePreset by remember { mutableStateOf("Studio Flat") }

    val latestParams by rememberUpdatedState(params)
    val latestDeckA by rememberUpdatedState(deckA)
    val latestDeckB by rememberUpdatedState(deckB)

    var isPreviewPlaying by remember { mutableStateOf(false) }
    var playheadFrame by remember { mutableIntStateOf(0) }
    var vuLeft by remember { mutableFloatStateOf(0f) }
    var vuRight by remember { mutableFloatStateOf(0f) }

    var showPickerFor by remember { mutableStateOf<String?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var lastSavedMix by remember { mutableStateOf<Pair<String, String>?>(null) }

    var playbackJob by remember { mutableStateOf<Job?>(null) }

    val totalOutFrames = remember(deckA, deckB, params.speed, params.offsetBSec, params.trimStartRatio, params.trimEndRatio) {
        AudioMixerEngine.computeTotalOutFrames(deckA, deckB, params)
    }
    val totalDurationMs = (totalOutFrames * 1000L) / MIX_SAMPLE_RATE

    val stopPreview: () -> Unit = {
        playbackJob?.cancel()
        playbackJob = null
        isPreviewPlaying = false
        vuLeft = 0f
        vuRight = 0f
    }

    val startPreviewFrom: (Int) -> Unit = { startFrame ->
        val a = latestDeckA
        val b = latestDeckB
        if (a == null && b == null) {
            onShowMessage("Pilih minimal satu lagu di Deck A untuk mulai mixing.")
        } else {
            onPauseMainPlayer()
            playbackJob?.cancel()
            isPreviewPlaying = true
            playbackJob = scope.launch(Dispatchers.IO) {
                var track: AudioTrack? = null
                try {
                    track = AudioMixerEngine.createStreamingAudioTrack()
                    track.play()
                    val processor = MixerDspProcessor()
                    val chunkFrames = 2048
                    val outBuf = ShortArray(chunkFrames * 2)
                    var pos = startFrame.coerceAtLeast(0)

                    while (isActive) {
                        val p = latestParams
                        val curA = latestDeckA
                        val curB = latestDeckB
                        val total = AudioMixerEngine.computeTotalOutFrames(curA, curB, p)
                        if (total <= 1 || pos >= total) {
                            withContext(Dispatchers.Main) {
                                playheadFrame = 0
                                isPreviewPlaying = false
                                vuLeft = 0f
                                vuRight = 0f
                            }
                            break
                        }
                        val count = min(chunkFrames, total - pos)
                        val (pkL, pkR) = processor.renderChunk(curA, curB, p, pos, count, total, outBuf)
                        val written = track.write(outBuf, 0, count * 2)
                        if (written < 0) break
                        pos += count
                        withContext(Dispatchers.Main) {
                            playheadFrame = pos
                            vuLeft = pkL.coerceIn(0f, 1f)
                            vuRight = pkR.coerceIn(0f, 1f)
                        }
                    }
                } catch (_: Throwable) {
                    // Clean shutdown
                } finally {
                    runCatching { track?.pause() }
                    runCatching { track?.flush() }
                    runCatching { track?.release() }
                }
            }
        }
    }

    val loadTrackIntoDeck: (String, MediaItemEntity) -> Unit = { deck, item ->
        stopPreview()
        loadingDeck = deck
        loadProgress = 0f
        scope.launch {
            val res = AudioMixerEngine.decodeTrack(
                context = context,
                uriString = item.uri,
                title = item.displayName,
                onProgress = { loadProgress = it }
            )
            loadingDeck = null
            res.onSuccess { decoded ->
                if (deck == "A") {
                    deckA = decoded
                    playheadFrame = 0
                } else {
                    deckB = decoded
                }
                onShowMessage("Deck $deck siap: ${decoded.title} (${FormatUtils.formatDuration(decoded.durationMs)})")
            }.onFailure { err ->
                onShowMessage("Gagal membaca audio: ${err.localizedMessage ?: "format tidak didukung"}")
            }
        }
    }

    LaunchedEffect(initialTrack?.uri) {
        if (initialTrack != null && deckA == null && loadingDeck == null) {
            loadTrackIntoDeck("A", initialTrack)
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopPreview() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(
            title = "AUDIO MIXING STUDIO",
            subtitle = "WYSIWYG DSP • Output WAV 44.1kHz Identik 100%",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = {
                        params = MixParams()
                        activePreset = "Studio Flat"
                        onShowMessage("Pengaturan mixer direset ke Flat.")
                    },
                    modifier = Modifier.testTag("mixer_reset_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset mixer", tint = ext.goldAccent)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Dual-Waveform Monitor + Real Stereo Peak VU Meters
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.goldAccent.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Monitor Gelombang & VU",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Text(
                                "${FormatUtils.formatDuration((playheadFrame * 1000L) / MIX_SAMPLE_RATE)} / ${FormatUtils.formatDuration(totalDurationMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.goldAccent
                            )
                        }

                        // Waveform Canvas + Stereo Peak Bars
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF07233B))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MixerPeakVuColumn("L", vuLeft)
                            Canvas(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            ) {
                                val w = size.width
                                val h = size.height
                                val mid = h / 2f
                                val wfA = deckA?.waveform
                                val wfB = deckB?.waveform
                                val bins = 96
                                val step = w / bins
                                val barW = (step * 0.62f).coerceAtLeast(1.5f)
                                val progress = if (totalOutFrames > 0) (playheadFrame.toFloat() / totalOutFrames).coerceIn(0f, 1f) else 0f

                                // Center axis
                                drawLine(
                                    color = Color.White.copy(alpha = 0.14f),
                                    start = Offset(0f, mid),
                                    end = Offset(w, mid),
                                    strokeWidth = 1f
                                )

                                for (i in 0 until bins) {
                                    val x = i * step
                                    val ratio = i.toFloat() / bins
                                    val ampA = wfA?.getOrNull(i) ?: 0.08f
                                    val ampB = wfB?.getOrNull(i) ?: 0f
                                    val hA = ampA * (h * 0.42f) * params.gainA.coerceIn(0.2f, 1.5f)
                                    val hB = ampB * (h * 0.34f) * params.gainB.coerceIn(0.2f, 1.5f)

                                    val passed = ratio <= progress
                                    drawRoundRect(
                                        color = if (passed) Color(0xFF29B6F6) else Color(0xFF29B6F6).copy(alpha = 0.42f),
                                        topLeft = Offset(x, mid - hA),
                                        size = Size(barW, hA.coerceAtLeast(2f)),
                                        cornerRadius = CornerRadius(2f, 2f)
                                    )
                                    if (wfB != null) {
                                        drawRoundRect(
                                            color = if (passed) ChampagneGold else ChampagneGold.copy(alpha = 0.42f),
                                            topLeft = Offset(x, mid),
                                            size = Size(barW, hB.coerceAtLeast(2f)),
                                            cornerRadius = CornerRadius(2f, 2f)
                                        )
                                    } else {
                                        drawRoundRect(
                                            color = if (passed) Color(0xFF81D4FA) else Color(0xFF81D4FA).copy(alpha = 0.32f),
                                            topLeft = Offset(x, mid),
                                            size = Size(barW, (hA * 0.8f).coerceAtLeast(2f)),
                                            cornerRadius = CornerRadius(2f, 2f)
                                        )
                                    }
                                }

                                // Playhead line
                                val px = progress * w
                                drawLine(
                                    color = Color.White,
                                    start = Offset(px, 0f),
                                    end = Offset(px, h),
                                    strokeWidth = 2.5f
                                )
                            }
                            MixerPeakVuColumn("R", vuRight)
                        }

                        if (totalOutFrames > 0) {
                            Slider(
                                value = playheadFrame.toFloat().coerceIn(0f, totalOutFrames.toFloat()),
                                onValueChange = { playheadFrame = it.toInt() },
                                onValueChangeFinished = {
                                    if (isPreviewPlaying) startPreviewFrom(playheadFrame)
                                },
                                valueRange = 0f..totalOutFrames.toFloat().coerceAtLeast(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = ext.goldAccent,
                                    activeTrackColor = ext.goldAccent
                                )
                            )
                        }

                        if (loadingDeck != null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ext.goldAccent)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Membaca audio Deck $loadingDeck... ${(loadProgress * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                                    LinearProgressIndicator(progress = { loadProgress }, modifier = Modifier.fillMaxWidth().height(3.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Deck A & Deck B Selection Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MixerDeckCard(
                        modifier = Modifier.weight(1f),
                        label = "DECK A",
                        subtitle = "Utama / Master",
                        accent = ext.goldAccent,
                        track = deckA,
                        gain = params.gainA,
                        onGainChange = { params = params.copy(gainA = it) },
                        onPick = { showPickerFor = "A" },
                        onClear = if (deckA != null) {
                            {
                                stopPreview()
                                deckA = null
                                playheadFrame = 0
                            }
                        } else null
                    )
                    MixerDeckCard(
                        modifier = Modifier.weight(1f),
                        label = "DECK B",
                        subtitle = "Layer / Mashup",
                        accent = Color(0xFFD18A00),
                        track = deckB,
                        gain = params.gainB,
                        onGainChange = { params = params.copy(gainB = it) },
                        onPick = { showPickerFor = "B" },
                        onClear = if (deckB != null) {
                            {
                                stopPreview()
                                deckB = null
                            }
                        } else null
                    )
                }
            }

            // Equal-Power Crossfader + Deck B Delay Offset
            if (deckA != null && deckB != null) {
                item {
                    MixerSectionCard(title = "Crossfader Equal-Power & Offset") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Deck A", style = MaterialTheme.typography.labelMedium, color = ext.goldAccent)
                            Text(
                                "${((1f - params.crossfade) * 100).roundToInt()}% / ${(params.crossfade * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text("Deck B", style = MaterialTheme.typography.labelMedium, color = Color(0xFFD18A00))
                        }
                        Slider(
                            value = params.crossfade,
                            onValueChange = { params = params.copy(crossfade = it) },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = ext.goldAccent,
                                activeTrackColor = Color(0xFFD18A00),
                                inactiveTrackColor = ext.goldAccent.copy(alpha = 0.45f)
                            )
                        )
                        LabeledMixSlider(
                            label = "Jeda Masuk Deck B",
                            valueText = "${String.format("%.1f", params.offsetBSec)} dtk",
                            value = params.offsetBSec,
                            range = 0f..60f,
                            onValueChange = { params = params.copy(offsetBSec = it) }
                        )
                    }
                }
            }

            // Studio Mastering Presets
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Preset Studio Profesional",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(STUDIO_MIX_PRESETS) { p ->
                            FilterChip(
                                selected = activePreset == p.name,
                                onClick = {
                                    activePreset = p.name
                                    params = params.copy(
                                        bandGainsDb = p.bandGainsDb,
                                        bassBoostDb = p.bassBoostDb,
                                        stereoWidth = p.stereoWidth,
                                        reverbMix = p.reverbMix,
                                        masterGain = p.masterGain
                                    )
                                },
                                label = { Text(p.name, maxLines = 1) }
                            )
                        }
                    }
                }
            }

            // 5-Band Parametric Biquad EQ (Real DSP — identical live & export!)
            item {
                MixerSectionCard(title = "5-Band Biquad Mastering EQ (dB)") {
                    val labels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
                    labels.forEachIndexed { idx, label ->
                        val g = params.bandGainsDb.getOrElse(idx) { 0f }
                        LabeledMixSlider(
                            label = label,
                            valueText = "${if (g >= 0) "+" else ""}${String.format("%.1f", g)} dB",
                            value = g,
                            range = -12f..12f,
                            onValueChange = { v ->
                                val next = params.bandGainsDb.toMutableList()
                                while (next.size <= idx) next.add(0f)
                                next[idx] = v
                                params = params.copy(bandGainsDb = next)
                                activePreset = "Custom"
                            }
                        )
                    }
                }
            }

            // Mastering FX Rack (Bass, 3D Width, Reverb, Speed, Fade, Limiter)
            item {
                MixerSectionCard(title = "Efek Mastering & Output Studio") {
                    LabeledMixSlider(
                        label = "Bass Boost (85 Hz)",
                        valueText = "+${String.format("%.1f", params.bassBoostDb)} dB",
                        value = params.bassBoostDb,
                        range = 0f..12f,
                        onValueChange = { params = params.copy(bassBoostDb = it); activePreset = "Custom" }
                    )
                    LabeledMixSlider(
                        label = "Lebar Stereo 3D",
                        valueText = "${(params.stereoWidth * 100).roundToInt()}%",
                        value = params.stereoWidth,
                        range = 0f..2f,
                        onValueChange = { params = params.copy(stereoWidth = it) }
                    )
                    LabeledMixSlider(
                        label = "Reverb / Ruang Studio",
                        valueText = "${(params.reverbMix * 100 / 0.55f).roundToInt()}%",
                        value = params.reverbMix,
                        range = 0f..0.55f,
                        onValueChange = { params = params.copy(reverbMix = it) }
                    )
                    LabeledMixSlider(
                        label = "Tempo / Speed",
                        valueText = "${String.format("%.2f", params.speed)}x",
                        value = params.speed,
                        range = 0.75f..1.5f,
                        onValueChange = { params = params.copy(speed = it) }
                    )
                    if (deckA != null) {
                        LabeledMixSlider(
                            label = "Potong Awal Deck A",
                            valueText = "${(params.trimStartRatio * 100).roundToInt()}%",
                            value = params.trimStartRatio,
                            range = 0f..min(0.85f, params.trimEndRatio - 0.1f).coerceAtLeast(0f),
                            onValueChange = { params = params.copy(trimStartRatio = it) }
                        )
                        LabeledMixSlider(
                            label = "Potong Akhir Deck A",
                            valueText = "${(params.trimEndRatio * 100).roundToInt()}%",
                            value = params.trimEndRatio,
                            range = max(0.15f, params.trimStartRatio + 0.1f)..1f,
                            onValueChange = { params = params.copy(trimEndRatio = it) }
                        )
                    }
                    LabeledMixSlider(
                        label = "Fade-In",
                        valueText = "${String.format("%.1f", params.fadeInSec)} dtk",
                        value = params.fadeInSec,
                        range = 0f..10f,
                        onValueChange = { params = params.copy(fadeInSec = it) }
                    )
                    LabeledMixSlider(
                        label = "Fade-Out",
                        valueText = "${String.format("%.1f", params.fadeOutSec)} dtk",
                        value = params.fadeOutSec,
                        range = 0f..10f,
                        onValueChange = { params = params.copy(fadeOutSec = it) }
                    )
                    LabeledMixSlider(
                        label = "Master Gain",
                        valueText = "${(params.masterGain * 100).roundToInt()}%",
                        value = params.masterGain,
                        range = 0.2f..1.8f,
                        onValueChange = { params = params.copy(masterGain = it) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Soft-Clip Brickwall Limiter", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Mencegah suara pecah/distorsi saat bass tinggi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = params.limiterEnabled,
                            onCheckedChange = { params = params.copy(limiterEnabled = it) }
                        )
                    }
                }
            }

            // Last Saved Mix Confirmation Card
            lastSavedMix?.let { (uri, name) ->
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, EmeraldGreen, RoundedCornerShape(16.dp)),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.AudioFile, contentDescription = null, tint = EmeraldGreen)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Hasil Mix Tersimpan!", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = { onPlaySavedMix(uri, name) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen, contentColor = Color.White)
                            ) {
                                Text("Putar")
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(10.dp)) }
        }

        // Sticky Bottom Mixing Action Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        if (isPreviewPlaying) stopPreview()
                        else startPreviewFrom(playheadFrame)
                    },
                    enabled = deckA != null || deckB != null,
                    modifier = Modifier.weight(1f).height(50.dp).testTag("mixer_preview_button")
                ) {
                    Icon(
                        if (isPreviewPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isPreviewPlaying) "Stop" else "Preview", maxLines = 1)
                }
                Button(
                    onClick = {
                        stopPreview()
                        showSaveDialog = true
                    },
                    enabled = (deckA != null || deckB != null) && !isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent, contentColor = ext.onAccent),
                    modifier = Modifier.weight(1.3f).height(50.dp).testTag("mixer_save_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan Hasil Mix", maxLines = 1, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Audio & Video Picker Dialog (extracts audio track cleanly from videos too)
    showPickerFor?.let { targetDeck ->
        var pickerFilter by remember(targetDeck) { mutableStateOf("Semua") }
        val allSources = remember(audioTracks, videoTracks, pickerFilter) {
            when (pickerFilter) {
                "Audio" -> audioTracks
                "Video" -> videoTracks
                else -> audioTracks + videoTracks
            }
        }
        AlertDialog(
            onDismissRequest = { showPickerFor = null },
            title = { Text("Pilih Audio/Video untuk Deck $targetDeck") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Semua", "Audio", "Video").forEach { f ->
                            FilterChip(
                                selected = pickerFilter == f,
                                onClick = { pickerFilter = f },
                                label = { Text(f, maxLines = 1) }
                            )
                        }
                    }
                    if (allSources.isEmpty()) {
                        Text("Belum ada file media lokal. Pindai media terlebih dahulu dari tab Beranda.")
                    } else {
                        LazyColumn(
                            modifier = Modifier.height(300.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(allSources, key = { it.uri }) { tr ->
                                val isVid = tr.mimeType.startsWith("video/", ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            loadTrackIntoDeck(targetDeck, tr)
                                            showPickerFor = null
                                        },
                                    color = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            if (isVid) Icons.Default.AudioFile else Icons.Default.MusicNote,
                                            contentDescription = null,
                                            tint = if (isVid) Color(0xFFD18A00) else ext.goldAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(tr.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${if (isVid) "VIDEO" else tr.artist.ifBlank { "Audio" }} • ${FormatUtils.formatDuration(tr.durationMs)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPickerFor = null }) { Text("Tutup") }
            }
        )
    }

    // Save Mix Export Dialog
    if (showSaveDialog) {
        val defaultName = remember(deckA, deckB) {
            val baseA = deckA?.title?.substringBeforeLast('.')?.take(22) ?: "Audio"
            val baseB = deckB?.title?.substringBeforeLast('.')?.take(14)
            if (baseB != null) "MIX_${baseA}_x_${baseB}" else "MASTER_${baseA}"
        }
        var outputName by remember(defaultName) { mutableStateOf(defaultName) }
        AlertDialog(
            onDismissRequest = { if (!isExporting) showSaveDialog = false },
            title = { Text("Simpan Hasil Mixing") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "File disimpan sebagai Lossless WAV Stereo 44.1kHz / 16-bit di folder Music/LEMBATA_MIX sehingga kualitas suara 100% sama persis dengan saat dimixing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = outputName,
                        onValueChange = { outputName = it },
                        label = { Text("Nama file hasil mix") },
                        singleLine = true,
                        enabled = !isExporting,
                        modifier = Modifier.fillMaxWidth().testTag("mixer_output_name_input")
                    )
                    if (isExporting) {
                        LinearProgressIndicator(
                            progress = { exportProgress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                            color = ext.goldAccent
                        )
                        Text("Merender audio studio... ${(exportProgress * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = ext.goldAccent)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isExporting && outputName.isNotBlank(),
                    onClick = {
                        isExporting = true
                        exportProgress = 0f
                        scope.launch {
                            val res = AudioMixerEngine.exportMixToWav(
                                context = context,
                                deckA = deckA,
                                deckB = deckB,
                                params = params,
                                outputNameRaw = outputName,
                                onProgress = { exportProgress = it }
                            )
                            isExporting = false
                            res.onSuccess { uri ->
                                val finalName = if (outputName.endsWith(".wav", true)) outputName else "$outputName.wav"
                                lastSavedMix = uri to finalName
                                // Reset mixer & original player back to unmodified flat sound after saving!
                                params = MixParams()
                                activePreset = "Studio Flat"
                                onResetMainPlayerMix()
                                showSaveDialog = false
                                onMixSaved(uri, finalName)
                            }.onFailure { err ->
                                onShowMessage("Gagal menyimpan hasil mix: ${err.localizedMessage ?: "kesalahan penyimpanan"}")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent, contentColor = ext.onAccent)
                ) { Text(if (isExporting) "Menyimpan..." else "Export WAV") }
            },
            dismissButton = {
                if (!isExporting) {
                    TextButton(onClick = { showSaveDialog = false }) { Text("Batal") }
                }
            }
        )
    }
}

@Composable
private fun MixerDeckCard(
    modifier: Modifier = Modifier,
    label: String,
    subtitle: String,
    accent: Color,
    track: DecodedAudioTrack?,
    gain: Float,
    onGainChange: (Float) -> Unit,
    onPick: () -> Unit,
    onClear: (() -> Unit)?
) {
    Surface(
        modifier = modifier
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, color = accent))
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                if (onClear != null) {
                    IconButton(onClick = onClear) {
                        Icon(Icons.Default.Close, contentDescription = "Hapus deck", modifier = Modifier.size(18.dp))
                    }
                }
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onPick),
                color = accent.copy(alpha = 0.12f)
            ) {
                Text(
                    text = track?.title ?: "+ Pilih Audio",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
            if (track != null) {
                Text(
                    FormatUtils.formatDuration(track.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Gain", style = MaterialTheme.typography.labelSmall)
                Text("${(gain * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = accent)
            }
            Slider(
                value = gain,
                onValueChange = onGainChange,
                valueRange = 0f..1.8f,
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
            )
        }
    }
}

@Composable
private fun MixerSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val ext = LocalLembataColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
            content()
        }
    }
}

@Composable
private fun LabeledMixSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val ext = LocalLembataColors.current
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(valueText, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = ext.goldAccent)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = ext.goldAccent, activeTrackColor = ext.goldAccent)
        )
    }
}

@Composable
private fun MixerPeakVuColumn(channel: String, level: Float) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val lit = (level * 7).roundToInt().coerceIn(0, 7)
        for (i in 6 downTo 0) {
            val active = i < lit
            val baseColor = when {
                i >= 6 -> Color(0xFFFF3D57)
                i >= 4 -> Color(0xFFFFD600)
                else -> Color(0xFF00E676)
            }
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (active) baseColor else baseColor.copy(alpha = 0.16f))
            )
        }
        Text(channel, fontSize = 8.sp, color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.Bold)
    }
}
