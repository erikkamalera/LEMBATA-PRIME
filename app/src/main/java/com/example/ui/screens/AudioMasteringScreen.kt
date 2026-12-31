package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.AudioMasteringEngine
import com.example.media.AudioPcmDecoder
import com.example.media.BiquadFilter
import com.example.media.MasteringTelemetry
import com.example.media.STUDIO_SAMPLE_RATE
import com.example.media.StudioMasteringPresets
import com.example.media.StudioPcmPreviewPlayer
import com.example.media.StudioSessionCodec
import com.example.media.VocalTakeRecord
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val MsBg = Color(0xFF0A0F17)
private val MsPanel = Color(0xFF151D29)
private val MsCard = Color(0xFF1C2534)
private val MsGold = Color(0xFFFFC857)
private val MsCyan = Color(0xFF00B4D8)
private val MsGreen = Color(0xFF47D16C)
private val MsPurple = Color(0xFFA97BFF)
private val MsRed = Color(0xFFFF595E)
private val MsMuted = Color(0xFF94A3B8)

@Composable
fun AudioMasteringScreen(
    take: VocalTakeRecord,
    onBack: () -> Unit,
    onSaved: (updated: VocalTakeRecord) -> Unit,
    onShowMessage: (String) -> Unit,
    onSelectStage: ((Int) -> Unit)? = null
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val previewPlayer = remember { StudioPcmPreviewPlayer() }

    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var sourceStereo by remember { mutableStateOf<ShortArray?>(null) }
    var sourceWaveform by remember { mutableStateOf(FloatArray(0)) }
    var totalDurationMs by remember { mutableLongStateOf(take.durationMs.coerceAtLeast(1000L)) }
    var playheadMs by remember { mutableLongStateOf(0L) }
    var params by remember {
        mutableStateOf(
            StudioSessionCodec.decodeMasterParams(take.masterParamsJson)
                ?: StudioMasteringPresets.byId("streaming_balanced").params
        )
    }
    var baselineTelemetry by remember { mutableStateOf(MasteringTelemetry()) }
    var telemetry by remember { mutableStateOf(MasteringTelemetry()) }

    var isPlaying by remember { mutableStateOf(false) }
    var isBypassMode by remember { mutableStateOf(false) }
    var monoCheck by remember { mutableStateOf(false) }
    var matchLoudness by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var lastAuditionedParams by remember { mutableStateOf<com.example.media.MasteringParams?>(null) }
    var lastAuditionedMono by remember { mutableStateOf(false) }
    var lastAuditionedMatch by remember { mutableStateOf(false) }
    val hasPendingMasterChanges = lastAuditionedParams != null &&
        (lastAuditionedParams != params || lastAuditionedMono != monoCheck || lastAuditionedMatch != matchLoudness)

    val activePreset = remember(params.presetId) { StudioMasteringPresets.byId(params.presetId) }
    val eqFilters = remember(params.subCutHz, params.lowPunchDb, params.midClarityDb, params.airShineDb) {
        val sr = STUDIO_SAMPLE_RATE.toDouble()
        listOf(
            BiquadFilter.highPass(sr, params.subCutHz.coerceIn(20f, 60f).toDouble()),
            BiquadFilter.lowShelf(sr, 85.0, params.lowPunchDb.toDouble()),
            BiquadFilter.peaking(sr, 1600.0, 0.75, params.midClarityDb.toDouble()),
            BiquadFilter.highShelf(sr, 11000.0, params.airShineDb.toDouble())
        )
    }

    DisposableEffect(Unit) {
        onDispose { previewPlayer.stop() }
    }

    LaunchedEffect(take.bestAudioForMasteringUri) {
        isLoading = true
        loadError = null
        val decoded = AudioPcmDecoder.decodeTrack(
            context = context,
            uriString = take.bestAudioForMasteringUri,
            title = take.bestAudioForMasteringName,
            maxSeconds = 240
        )
        decoded.onSuccess { d ->
            sourceStereo = d.pcm
            sourceWaveform = d.waveform
            totalDurationMs = d.durationMs.coerceAtLeast(1000L)
            val base = AudioMasteringEngine.measureTelemetry(d.pcm)
            baselineTelemetry = base
            telemetry = base
            if (!take.masterParamsJson.isNullOrBlank()) {
                onShowMessage("Pengaturan mastering sebelumnya dipulihkan.")
            }
            isLoading = false
        }.onFailure { err ->
            loadError = err.message ?: "Gagal memuat audio hasil mixing."
            isLoading = false
        }
    }

    fun audition(bypass: Boolean, forcedStartMs: Long? = null) {
        val src = sourceStereo ?: return
        isBypassMode = bypass
        isBusy = true
        val startAt = forcedStartMs ?: if (playheadMs in 1L until (totalDurationMs - 300L).coerceAtLeast(1L)) playheadMs else 0L
        val trimDb = if (!bypass && matchLoudness) {
            (baselineTelemetry.lufs - params.targetLufs).coerceIn(-12f, 12f)
        } else 0f
        scope.launch {
            val res = AudioMasteringEngine.renderMaster(
                inputStereo = src,
                params = params,
                bypass = bypass,
                monoCheck = monoCheck,
                matchGainDb = trimDb
            )
            telemetry = res.telemetry
            if (!bypass) {
                lastAuditionedParams = params
                lastAuditionedMono = monoCheck
                lastAuditionedMatch = matchLoudness
            }
            isBusy = false
            isPlaying = true
            previewPlayer.playStereo(
                scope = scope,
                stereoPcm = res.stereoPcm,
                startMs = startAt,
                onPositionMs = { playheadMs = it },
                onFinished = { isPlaying = false }
            )
        }
    }

    fun exportMaster() {
        val src = sourceStereo ?: return
        previewPlayer.stop()
        isPlaying = false
        isBusy = true
        val masterJson = StudioSessionCodec.encodeMasterParams(params)
        scope.launch {
            val res = AudioMasteringEngine.renderMaster(src, params, bypass = false, monoCheck = false)
            telemetry = res.telemetry
            val saved = AudioMasteringEngine.saveMasterWav(context, res.stereoPcm, take.bestAudioForMasteringName)
            isBusy = false
            saved.onSuccess { (uri, fileName) ->
                val updated = take.copy(
                    masteredUri = uri,
                    masteredFileName = fileName,
                    appliedMasterPreset = activePreset.name,
                    masterParamsJson = masterJson
                )
                onShowMessage("Master final (${activePreset.name}) tersimpan: $fileName (${String.format(java.util.Locale.US, "%.1f", res.telemetry.lufs)} LUFS)")
                onSaved(updated)
            }.onFailure { err ->
                onShowMessage(err.message ?: "Gagal mengekspor master final.")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MsBg, Color(0xFF141B29), MsBg)))
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { previewPlayer.stop(); onBack() }, modifier = Modifier.testTag("mastering_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Poles Akhir Audio", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Text(
                    "Sumber: ${take.bestAudioForMasteringName}",
                    color = MsGold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!take.masteredUri.isNullOrBlank()) {
                IconButton(
                    onClick = {
                        shareStudioAudioUri(
                            context = context,
                            uriString = take.masteredUri,
                            displayName = take.masteredFileName ?: "MASTER.wav",
                            onShowMessage = onShowMessage
                        )
                    },
                    modifier = Modifier.testTag("mastering_share_btn")
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Bagikan master", tint = MsGreen)
                }
            }
            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MsGold, modifier = Modifier.padding(end = 12.dp))
        }
        VocalPipelineStepper(
            activeStage = 3,
            pitchDone = take.isVocalPitchCorrected,
            mixDone = !take.proMixedUri.isNullOrBlank(),
            masterDone = !take.masteredUri.isNullOrBlank(),
            onSelectStage = onSelectStage?.let { nav -> { stage -> previewPlayer.stop(); nav(stage) } }
        )

        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinearProgressIndicator(color = MsGold, modifier = Modifier.width(190.dp))
                    Text("Mengukur kenyaringan & dinamika lagu...", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                }
            }
            return@Column
        }
        val errMsg = loadError
        if (errMsg != null) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(errMsg, color = MsRed, fontSize = 13.sp)
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // ITU-R BS.1770 K-Weighted Loudness / True-Peak / DR / Limiter GR Dashboard
            Surface(
                color = MsPanel,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, MsGold.copy(alpha = 0.38f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Meter Poles Akhir", color = MsGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.3.sp)
                            Text(telemetry.platformBadge, color = MsCyan, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            color = (if (take.hasMixedSong) MsGreen else MsCyan).copy(alpha = 0.18f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                if (take.hasMixedSong) "MUSIK + VOKAL ✓" else "VOKAL",
                                color = if (take.hasMixedSong) MsGreen else MsCyan,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    val spotifyDelta = -14.0f - telemetry.lufs
                    val penaltyText = when {
                        spotifyDelta < -0.5f -> "Spotify akan turunkan ${String.format(java.util.Locale.US, "%.1f", -spotifyDelta)} dB"
                        spotifyDelta > 0.5f -> "Spotify akan naikkan +${String.format(java.util.Locale.US, "%.1f", spotifyDelta)} dB"
                        else -> "Pas dengan target Spotify/YouTube!"
                    }
                    Text(penaltyText, color = MsMuted, fontSize = 9.5.sp)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MasterMeterTile(
                            label = "KENYARINGAN",
                            value = String.format(java.util.Locale.US, "%.1f", telemetry.lufs),
                            sub = "Asli ${String.format(java.util.Locale.US, "%.1f", baselineTelemetry.lufs)}",
                            unit = "LUFS",
                            color = MsGold,
                            barLevel = ((telemetry.lufs + 30f) / 24f),
                            modifier = Modifier.weight(1f)
                        )
                        MasterMeterTile(
                            label = "PUNCAK",
                            value = String.format(java.util.Locale.US, "%.1f", telemetry.peakDb),
                            sub = "Asli ${String.format(java.util.Locale.US, "%.1f", baselineTelemetry.peakDb)}",
                            unit = "dBTP",
                            color = if (telemetry.peakDb > -0.2f) MsRed else MsGreen,
                            barLevel = ((telemetry.peakDb + 24f) / 24f),
                            modifier = Modifier.weight(1f)
                        )
                        MasterMeterTile(
                            label = "DINAMIKA",
                            value = String.format(java.util.Locale.US, "%.1f", telemetry.dynamicRangeDb),
                            sub = "Asli ${String.format(java.util.Locale.US, "%.1f", baselineTelemetry.dynamicRangeDb)}",
                            unit = "DR dB",
                            color = MsCyan,
                            barLevel = (telemetry.dynamicRangeDb / 18f),
                            modifier = Modifier.weight(1f)
                        )
                        MasterMeterTile(
                            label = "BATAS",
                            value = "-${String.format(java.util.Locale.US, "%.1f", telemetry.limiterGrDb)}",
                            sub = "Reduksi Maks",
                            unit = "dB",
                            color = if (telemetry.limiterGrDb > 6.5f) MsRed else MsPurple,
                            barLevel = (telemetry.limiterGrDb / 12f),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 5-Band Spectrum Energy Balance & Stereo Phase Correlation Meter
                    SpectrumAndPhasePanel(
                        bandEnergies = telemetry.bandEnergies,
                        correlation = telemetry.correlation
                    )

                    // Interactive Combined Song Waveform (Tap anywhere to jump & audition!)
                    val playFrac = (playheadMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MsCard)
                                .pointerInput(totalDurationMs, isPlaying, isBypassMode) {
                                    detectTapGestures { offset ->
                                        val frac = (offset.x / size.width).coerceIn(0f, 1f)
                                        val targetMs = (frac * totalDurationMs).toLong()
                                        playheadMs = targetMs
                                        if (isPlaying) audition(isBypassMode, forcedStartMs = targetMs)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                if (sourceWaveform.isNotEmpty()) {
                                    val step = size.width / sourceWaveform.size.toFloat()
                                    val mid = size.height / 2f
                                    sourceWaveform.forEachIndexed { idx, amp ->
                                        val frac = idx.toFloat() / sourceWaveform.size
                                        val x = idx * step + step / 2f
                                        val half = (amp * size.height * 0.46f).coerceAtLeast(2f)
                                        val barCol = when {
                                            frac <= playFrac -> if (!isBypassMode) MsGold else Color.White.copy(alpha = 0.85f)
                                            else -> MsCyan.copy(alpha = 0.45f)
                                        }
                                        drawLine(
                                            color = barCol,
                                            start = Offset(x, mid - half),
                                            end = Offset(x, mid + half),
                                            strokeWidth = 2.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                    }
                                    val px = playFrac * size.width
                                    drawLine(Color.White, Offset(px, 0f), Offset(px, size.height), strokeWidth = 2.dp.toPx())
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ketuk gelombang untuk lompat ke reff", color = MsMuted, fontSize = 9.sp)
                            Text(
                                "${formatKaraokeTime(playheadMs)} / ${formatKaraokeTime(totalDurationMs)}",
                                color = MsGold,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 7 Pro Song Mastering Presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Preset Karakter Lagu", color = MsGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp)
                    Surface(
                        onClick = { params = StudioMasteringPresets.byId(params.presetId).params },
                        color = MsCard,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Default.Refresh, contentDescription = "Ulang preset", tint = MsMuted, modifier = Modifier.size(11.dp))
                            Text("Atur Ulang", color = MsMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudioMasteringPresets.all.forEach { preset ->
                        FilterChip(
                            selected = params.presetId == preset.id,
                            onClick = { params = preset.params.copy(fadeInMs = params.fadeInMs, fadeOutMs = params.fadeOutMs) },
                            label = { Text(preset.name, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MsGold,
                                selectedLabelColor = Color.Black,
                                labelColor = Color.White
                            )
                        )
                    }
                }
            }

            // Mastering Pro Tip Card
            Surface(
                color = MsCyan.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, MsCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            ) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Lightbulb, contentDescription = null, tint = MsCyan, modifier = Modifier.size(20.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Tips Poles Akhir • ${activePreset.name} (${activePreset.genreHint})", color = MsCyan, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Text(activePreset.proTip, color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp, lineHeight = 16.sp)
                    }
                }
            }

            // Tone & Mastering EQ Rack with Live Curve
            Surface(color = MsPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("EQ & Keseimbangan Nada", color = MsCyan, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp)
                    EqCurveVisualizer(
                        title = "Kurva Nada Langsung",
                        accentColor = MsCyan,
                        filters = eqFilters,
                        minDb = -8f,
                        maxDb = 8f
                    )
                    StudioLabeledSlider("Potong Sub-Rendah (${params.subCutHz.roundToInt()} Hz)", params.subCutHz, 20f..60f) { params = params.copy(subCutHz = it) }
                    StudioLabeledSlider("Dentum Rendah 85 Hz (${String.format(java.util.Locale.US, "%.1f", params.lowPunchDb)} dB)", params.lowPunchDb, -4f..6f) { params = params.copy(lowPunchDb = it) }
                    StudioLabeledSlider("Kejelasan Tengah 1.6 kHz (${String.format(java.util.Locale.US, "%.1f", params.midClarityDb)} dB)", params.midClarityDb, -3f..4f) { params = params.copy(midClarityDb = it) }
                    StudioLabeledSlider("Kilau Atas 11 kHz (${String.format(java.util.Locale.US, "%.1f", params.airShineDb)} dB)", params.airShineDb, -3f..6f) { params = params.copy(airShineDb = it) }
                }
            }

            // Multiband Glue, Exciter & Stereo Imager
            Surface(color = MsPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("KOMPRESI 3-JALUR, KILAU & STEREO", color = MsPurple, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                    StudioLabeledSlider("Penyatuan 3-Jalur (${(params.multibandGlue * 100).roundToInt()}%)", params.multibandGlue, 0f..1f) { params = params.copy(multibandGlue = it) }
                    StudioLabeledSlider("Pencerah Analog (${(params.tapeExciter * 100).roundToInt()}%)", params.tapeExciter, 0f..1f) { params = params.copy(tapeExciter = it) }
                    StudioLabeledSlider("Lebar Stereo (${String.format(java.util.Locale.US, "%.2f", params.stereoWidth)}x • Bas Mono <200Hz)", params.stereoWidth, 0.6f..1.5f) { params = params.copy(stereoWidth = it) }
                }
            }

            // Loudness Maximizer, Platform Targets & Fade In/Out
            Surface(color = MsPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("TARGET PLATFORM, PENGUAT & PUDAR", color = MsGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(
                            Triple("Apple -16", -16.0f, -1.0f),
                            Triple("Spotify -14", -14.0f, -1.0f),
                            Triple("Pop -11", -11.0f, -0.6f),
                            Triple("Klub -9.5", -9.5f, -0.3f)
                        ).forEach { (lbl, lufs, ceil) ->
                            FilterChip(
                                selected = kotlin.math.abs(params.targetLufs - lufs) < 0.35f,
                                onClick = { params = params.copy(targetLufs = lufs, ceilingDb = ceil) },
                                label = { Text(lbl, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MsGold,
                                    selectedLabelColor = Color.Black,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                    StudioLabeledSlider("Target Kenyaringan (${String.format(java.util.Locale.US, "%.1f", params.targetLufs)} LUFS)", params.targetLufs, -18f..-8f) { params = params.copy(targetLufs = it) }
                    StudioLabeledSlider("Batas Puncak (${String.format(java.util.Locale.US, "%.1f", params.ceilingDb)} dBTP)", params.ceilingDb, -2.0f..-0.2f) { params = params.copy(ceilingDb = it) }
                    StudioLabeledSlider("Pudar Masuk Awal (${String.format(java.util.Locale.US, "%.1f", params.fadeInMs / 1000f)} dtk)", params.fadeInMs.toFloat(), 0f..3000f) { params = params.copy(fadeInMs = it.roundToInt()) }
                    StudioLabeledSlider("Pudar Keluar Akhir (${String.format(java.util.Locale.US, "%.1f", params.fadeOutMs / 1000f)} dtk)", params.fadeOutMs.toFloat(), 0f..5000f) { params = params.copy(fadeOutMs = it.roundToInt()) }
                }
            }

            Spacer(Modifier.height(6.dp))
        }

        // Bottom A/B audition, Mono Check & export bar
        Surface(color = Color(0xFF0E1521), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasPendingMasterChanges) {
                    Surface(
                        color = MsGold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Pengaturan berubah — ketuk tombol Sesudah untuk mendengar hasil terbaru",
                            color = MsGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = matchLoudness,
                        onClick = { matchLoudness = !matchLoudness },
                        label = { Text(if (matchLoudness) "Samakan Vol ON" else "Samakan Vol", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MsGreen,
                            selectedLabelColor = Color.Black,
                            labelColor = Color.White
                        ),
                        modifier = Modifier.weight(1f).testTag("mastering_match_vol_chip")
                    )
                    FilterChip(
                        selected = monoCheck,
                        onClick = { monoCheck = !monoCheck },
                        label = { Text(if (monoCheck) "Cek Mono ON" else "Cek Mono", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MsPurple,
                            selectedLabelColor = Color.Black,
                            labelColor = Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PremiumButton(
                        text = "Sebelum",
                        onClick = { if (isPlaying && isBypassMode) { previewPlayer.stop(); isPlaying = false } else audition(true) },
                        enabled = !isBusy,
                        tier = PremiumButtonTier.SECONDARY,
                        leadingIcon = if (isPlaying && isBypassMode) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentColor = Color.White,
                        fontSize = 12.sp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f)
                    )
                    PremiumButton(
                        text = "Sesudah",
                        onClick = { if (isPlaying && !isBypassMode) { previewPlayer.stop(); isPlaying = false } else audition(false) },
                        enabled = !isBusy,
                        tier = PremiumButtonTier.ACTION,
                        leadingIcon = if (isPlaying && !isBypassMode) Icons.Default.Stop else Icons.Default.PlayArrow,
                        accentColor = MsCyan,
                        contentColor = Color.Black,
                        fontSize = 12.sp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f),
                        testTag = "mastering_audition_btn"
                    )
                }
                PremiumButton(
                    text = if (isBusy) "Memproses Hasil Akhir..." else "Simpan Hasil Akhir WAV (44.1 kHz)",
                    onClick = { exportMaster() },
                    enabled = !isBusy,
                    isLoading = isBusy,
                    tier = PremiumButtonTier.PRIMARY,
                    leadingIcon = Icons.Default.Save,
                    accentColor = MsGold,
                    contentColor = Color.Black,
                    fontSize = 13.sp,
                    cornerRadius = 14.dp,
                    minHeight = 50.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "mastering_export_btn"
                )
            }
        }
    }
}

@Composable
private fun MasterMeterTile(
    label: String,
    value: String,
    sub: String,
    unit: String,
    color: Color,
    barLevel: Float,
    modifier: Modifier = Modifier
) {
    Surface(color = MsCard, shape = RoundedCornerShape(10.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(vertical = 7.dp, horizontal = 5.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = MsMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
            Text(value, color = color, fontSize = 14.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black)
            StudioLevelBar(normalized = barLevel, color = color)
            Text(unit, color = color.copy(alpha = 0.8f), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = MsMuted.copy(alpha = 0.78f), fontSize = 7.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
