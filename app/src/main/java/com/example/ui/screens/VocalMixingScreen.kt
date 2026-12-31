package com.example.ui.screens

import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.AudioPcmDecoder
import com.example.media.BiquadFilter
import com.example.media.STUDIO_SAMPLE_RATE
import com.example.media.StudioPcmPreviewPlayer
import com.example.media.StudioSessionCodec
import com.example.media.StudioVocalMixPresets
import com.example.media.VocalMixFxParams
import com.example.media.VocalMixTelemetry
import com.example.media.VocalMixingEngine
import com.example.media.VocalPitchCorrectionEngine
import com.example.media.VocalTakeRecord
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val MxBg = Color(0xFF0A0F17)
private val MxPanel = Color(0xFF151D29)
private val MxCard = Color(0xFF1C2534)
private val MxAccent = Color(0xFFFF7A2F)
private val MxGreen = Color(0xFF47D16C)
private val MxPurple = Color(0xFFA97BFF)
private val MxCyan = Color(0xFF28D7B4)
private val MxGold = Color(0xFFFFC857)
private val MxMuted = Color(0xFF94A3B8)

@Composable
fun VocalMixingScreen(
    take: VocalTakeRecord,
    onBack: () -> Unit,
    onSaved: (updated: VocalTakeRecord, goToMastering: Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    onSelectStage: ((Int) -> Unit)? = null
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val previewPlayer = remember { StudioPcmPreviewPlayer() }

    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var monoVocal by remember { mutableStateOf<ShortArray?>(null) }
    var karaokeStereo by remember { mutableStateOf<ShortArray?>(null) }
    var activeKaraokeUri by remember { mutableStateOf(take.karaokeUri) }
    var activeKaraokeTitle by remember { mutableStateOf(take.karaokeTitle) }
    var playheadMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(take.durationMs.coerceAtLeast(1L)) }

    var fx by remember {
        mutableStateOf(
            StudioSessionCodec.decodeMixParams(take.mixParamsJson)
                ?: StudioVocalMixPresets.byId("pop_studio").params.copy(vocalOffsetMs = take.recommendedOffsetMs)
        )
    }
    var snapshotA by remember { mutableStateOf<VocalMixFxParams?>(null) }
    var telemetry by remember { mutableStateOf(VocalMixTelemetry()) }
    var audition by remember { mutableStateOf(VocalMixingEngine.AuditionMode.FULL_MIX) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var lastAuditionedFx by remember { mutableStateOf<VocalMixFxParams?>(null) }
    val hasPendingMixChanges = lastAuditionedFx != null && lastAuditionedFx != fx
    var lastTapMs by remember { mutableLongStateOf(0L) }

    val activePreset = remember(fx.presetId) { StudioVocalMixPresets.byId(fx.presetId) }
    val eqFilters = remember(fx.hpfHz, fx.bodyGainDb, fx.mudCutDb, fx.presenceDb, fx.airShelfDb) {
        val sr = STUDIO_SAMPLE_RATE.toDouble()
        listOf(
            BiquadFilter.highPass(sr, fx.hpfHz.coerceIn(40f, 220f).toDouble()),
            BiquadFilter.peaking(sr, 165.0, 0.85, fx.bodyGainDb.toDouble()),
            BiquadFilter.peaking(sr, 300.0, 1.6, fx.mudCutDb.toDouble()),
            BiquadFilter.peaking(sr, 3200.0, 1.0, fx.presenceDb.toDouble()),
            BiquadFilter.highShelf(sr, 10500.0, fx.airShelfDb.toDouble())
        )
    }

    // Zero-permission file picker to attach or change karaoke music inside Mixing
    val musicPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            var resolved = uri.lastPathSegment?.substringAfterLast('/') ?: "Musik Karaoke"
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) resolved = c.getString(idx) ?: resolved
                    }
                }
            }
            isBusy = true
            scope.launch {
                AudioPcmDecoder.decodeTrack(context, uri.toString(), resolved, maxSeconds = 240)
                    .onSuccess { kd ->
                        karaokeStereo = kd.pcm
                        activeKaraokeUri = uri.toString()
                        activeKaraokeTitle = resolved
                        monoVocal?.let { voc ->
                            val (rv, rm) = VocalMixingEngine.computeAutoBalance(voc, kd.pcm, take.karaokeStartFrame)
                            fx = fx.copy(vocalVolume = rv, musicVolume = rm)
                        }
                        onShowMessage("Musik terpasang: $resolved")
                    }
                    .onFailure { err ->
                        onShowMessage(err.message ?: "Gagal membaca file musik.")
                    }
                isBusy = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { previewPlayer.stop() }
    }

    LaunchedEffect(take.bestVocalForMixingUri, take.karaokeUri) {
        isLoading = true
        loadError = null
        val vocRes = AudioPcmDecoder.decodeTrack(
            context = context,
            uriString = take.bestVocalForMixingUri,
            title = take.bestVocalForMixingName,
            maxSeconds = 240
        )
        vocRes.onSuccess { d ->
            val vocMono = VocalPitchCorrectionEngine.extractMonoFromStereo(d.pcm)
            monoVocal = vocMono
            totalDurationMs = ((vocMono.size * 1000L) / 44_100L).coerceAtLeast(1000L)
            val kUri = take.karaokeUri
            var kPcm: ShortArray? = null
            if (!kUri.isNullOrBlank()) {
                AudioPcmDecoder.decodeTrack(
                    context = context,
                    uriString = kUri,
                    title = take.karaokeTitle ?: "Musik Karaoke",
                    maxSeconds = 240
                ).onSuccess { kd ->
                    karaokeStereo = kd.pcm
                    kPcm = kd.pcm
                }
            }
            // Only auto-balance on first open (preserve user's saved mix levels if reopened)
            if (take.mixParamsJson.isNullOrBlank()) {
                val (recV, recM) = VocalMixingEngine.computeAutoBalance(vocMono, kPcm, take.karaokeStartFrame)
                fx = fx.copy(vocalVolume = recV, musicVolume = recM)
            } else {
                onShowMessage("Pengaturan mixing sebelumnya dipulihkan.")
            }
            isLoading = false
        }.onFailure { err ->
            loadError = err.message ?: "Gagal memuat track vokal."
            isLoading = false
        }
    }

    fun auditionMix(mode: VocalMixingEngine.AuditionMode) {
        val voc = monoVocal ?: return
        audition = mode
        isBusy = true
        scope.launch {
            val res = VocalMixingEngine.renderMixWithTelemetry(
                monoVocal = voc,
                karaokeStereo = karaokeStereo,
                karaokeStartFrame = take.karaokeStartFrame,
                fx = fx,
                audition = mode,
                addTailMs = if (mode == VocalMixingEngine.AuditionMode.FULL_MIX) 600L else 0L
            )
            telemetry = res.telemetry
            if (mode == VocalMixingEngine.AuditionMode.FULL_MIX) {
                lastAuditionedFx = fx
            }
            totalDurationMs = ((res.stereoPcm.size / 2) * 1000L / 44_100L).coerceAtLeast(1000L)
            val startAt = if (playheadMs in 1L until (totalDurationMs - 300L).coerceAtLeast(1L)) playheadMs else 0L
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

    fun saveAndProceed(goToMastering: Boolean) {
        val voc = monoVocal ?: return
        previewPlayer.stop()
        isPlaying = false
        isBusy = true
        val paramsJson = StudioSessionCodec.encodeMixParams(fx)
        scope.launch {
            val res = VocalMixingEngine.renderMixWithTelemetry(
                monoVocal = voc,
                karaokeStereo = karaokeStereo,
                karaokeStartFrame = take.karaokeStartFrame,
                fx = fx,
                audition = VocalMixingEngine.AuditionMode.FULL_MIX,
                addTailMs = 800L
            )
            telemetry = res.telemetry
            val saved = VocalMixingEngine.saveMixedWav(context, res.stereoPcm, take.vocalFileName)
            isBusy = false
            saved.onSuccess { (uri, fileName) ->
                val updated = take.copy(
                    karaokeUri = activeKaraokeUri,
                    karaokeTitle = activeKaraokeTitle,
                    proMixedUri = uri,
                    proMixedFileName = fileName,
                    appliedMixPreset = activePreset.name,
                    mixParamsJson = paramsJson
                )
                onShowMessage("Hasil Mixing (${activePreset.name}) tersimpan: $fileName")
                onSaved(updated, goToMastering)
            }.onFailure { err ->
                onShowMessage(err.message ?: "Gagal menyimpan hasil mixing.")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MxBg, Color(0xFF141824), MxBg)))
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { previewPlayer.stop(); onBack() }, modifier = Modifier.testTag("mixing_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Campur Vokal & Musik", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Text("2 Jalur • Atur Bass/Treble • Gema & Kejernihan", color = MxAccent, fontSize = 11.sp)
            }
            Icon(Icons.Default.Equalizer, contentDescription = null, tint = MxAccent, modifier = Modifier.padding(end = 12.dp))
        }
        VocalPipelineStepper(
            activeStage = 2,
            pitchDone = take.isVocalPitchCorrected,
            mixDone = !take.proMixedUri.isNullOrBlank(),
            masterDone = !take.masteredUri.isNullOrBlank(),
            onSelectStage = onSelectStage?.let { nav -> { stage -> previewPlayer.stop(); nav(stage) } }
        )

        if (isLoading) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LinearProgressIndicator(color = MxAccent, modifier = Modifier.width(190.dp))
                Spacer(Modifier.height(10.dp))
                Text("Menyiapkan & menyeimbangkan jalur musik + vokal...", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            }
            return@Column
        }
        val errMsg = loadError
        if (errMsg != null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(errMsg, color = Color(0xFFFF6B6B), fontSize = 13.sp)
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
            // Live Mix Meter Strip (GR / Peak / Vocal vs Music RMS)
            Surface(
                color = MxPanel,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, MxAccent.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MixMeterCell("VOKAL", "${String.format(java.util.Locale.US, "%.1f", telemetry.vocalRmsDb)}", "dB", MxGreen, ((telemetry.vocalRmsDb + 48f) / 48f), Modifier.weight(1f))
                    MixMeterCell("MUSIK", "${String.format(java.util.Locale.US, "%.1f", telemetry.musicRmsDb)}", "dB", MxPurple, ((telemetry.musicRmsDb + 48f) / 48f), Modifier.weight(1f))
                    MixMeterCell("KOMPR", "-${String.format(java.util.Locale.US, "%.1f", telemetry.avgGrDb)}", "dB", MxGold, (telemetry.avgGrDb / 10f), Modifier.weight(1f))
                    MixMeterCell("PUNCAK", "${String.format(java.util.Locale.US, "%.1f", telemetry.outputPeakDb)}", "dB", if (telemetry.outputPeakDb > -0.5f) Color(0xFFFF595E) else MxCyan, ((telemetry.outputPeakDb + 36f) / 36f), Modifier.weight(1f))
                }
            }

            // Dual-Track Console Card
            Surface(color = MxPanel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Pencampur Jalur", color = MxMuted, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                onClick = {
                                    val voc = monoVocal ?: return@Surface
                                    scope.launch {
                                        val (rv, rm) = VocalMixingEngine.computeAutoBalance(voc, karaokeStereo, take.karaokeStartFrame)
                                        fx = fx.copy(vocalVolume = rv, musicVolume = rm)
                                        onShowMessage("Seimbang otomatis aktif: Vokal ${(rv * 100).roundToInt()}% • Musik ${(rm * 100).roundToInt()}%")
                                    }
                                },
                                color = MxGreen.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = MxGreen, modifier = Modifier.size(12.dp))
                                    Text("Seimbangkan", color = MxGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Surface(
                                onClick = {
                                    val savedA = snapshotA
                                    if (savedA == null) {
                                        snapshotA = fx
                                        onShowMessage("Setelan A tersimpan! Ubah efek lalu ketuk A↔B untuk membandingkan.")
                                    } else {
                                        snapshotA = fx
                                        fx = savedA
                                        onShowMessage("Ditukar ke setelan pembanding A↔B.")
                                    }
                                },
                                color = if (snapshotA != null) MxCyan.copy(alpha = 0.18f) else MxCard,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.CompareArrows, contentDescription = null, tint = if (snapshotA != null) MxCyan else Color.White, modifier = Modifier.size(12.dp))
                                    Text(if (snapshotA == null) "Simpan A" else "A↔B", color = if (snapshotA != null) MxCyan else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Track 1: Karaoke Music (can attach or replace directly!)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = MxPurple, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                activeKaraokeTitle ?: if (karaokeStereo != null) "Musik Karaoke" else "Tanpa Musik Latar",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("Musik Iringan • ${(fx.musicVolume * 100).roundToInt()}%", color = MxPurple, fontSize = 10.sp)
                        }
                        Surface(
                            onClick = { musicPickerLauncher.launch(arrayOf("audio/*")) },
                            color = MxPurple.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.FolderOpen, contentDescription = "Pilih musik", tint = MxPurple, modifier = Modifier.size(13.dp))
                                Text(if (karaokeStereo == null) "Pilih" else "Ganti", color = MxPurple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        FilterChip(
                            selected = audition == VocalMixingEngine.AuditionMode.SOLO_MUSIC,
                            onClick = { auditionMix(VocalMixingEngine.AuditionMode.SOLO_MUSIC) },
                            enabled = karaokeStereo != null && !isBusy,
                            label = { Text("Solo", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                        )
                    }
                    if (karaokeStereo != null) {
                        StudioLabeledSlider("Volume Musik (${(fx.musicVolume * 100).roundToInt()}%)", fx.musicVolume, 0f..1.5f) {
                            fx = fx.copy(musicVolume = it)
                        }
                    }

                    // Track 2: Vocal (Pitch-Corrected preferred!)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Mic, contentDescription = null, tint = MxGreen, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    take.bestVocalForMixingName,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    color = (if (take.isVocalPitchCorrected) MxGreen else MxGold).copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        if (take.isVocalPitchCorrected) "NADA ✓" else "ASLI",
                                        color = if (take.isVocalPitchCorrected) MxGreen else MxGold,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text("Vokal Utama • ${(fx.vocalVolume * 100).roundToInt()}%", color = MxGreen, fontSize = 10.sp)
                        }
                        FilterChip(
                            selected = audition == VocalMixingEngine.AuditionMode.SOLO_VOCAL,
                            onClick = { auditionMix(VocalMixingEngine.AuditionMode.SOLO_VOCAL) },
                            enabled = !isBusy,
                            label = { Text("Solo", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                        )
                    }
                    StudioLabeledSlider("Volume Vokal (${(fx.vocalVolume * 100).roundToInt()}%)", fx.vocalVolume, 0.2f..2.0f) {
                        fx = fx.copy(vocalVolume = it)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val panLabel = when {
                            abs(fx.vocalPan) < 0.04f -> "Tengah (C)"
                            fx.vocalPan < 0f -> "Kiri ${(-fx.vocalPan * 100).roundToInt()}%"
                            else -> "Kanan ${(fx.vocalPan * 100).roundToInt()}%"
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            StudioLabeledSlider("Pan Vokal ($panLabel)", fx.vocalPan, -1f..1f) {
                                fx = fx.copy(vocalPan = it)
                            }
                        }
                        Surface(
                            onClick = { fx = fx.copy(vocalPan = 0f) },
                            color = MxCard,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("T", color = MxCyan, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                    }
                    if (karaokeStereo != null) {
                        StudioLabeledSlider("Sinkronisasi Vokal (${fx.vocalOffsetMs} ms)", fx.vocalOffsetMs.toFloat(), -250f..250f) {
                            fx = fx.copy(vocalOffsetMs = it.roundToInt())
                        }
                    }
                }
            }

            // 7 Pro Character Presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Preset Karakter Vokal", color = MxGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudioVocalMixPresets.all.forEach { preset ->
                        FilterChip(
                            selected = fx.presetId == preset.id,
                            onClick = {
                                fx = preset.params.copy(
                                    vocalVolume = fx.vocalVolume,
                                    musicVolume = fx.musicVolume,
                                    vocalOffsetMs = fx.vocalOffsetMs,
                                    vocalPan = fx.vocalPan,
                                    noiseGate = fx.noiseGate,
                                    bpm = fx.bpm
                                )
                            },
                            label = { Text(preset.name, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MxAccent,
                                selectedLabelColor = Color.Black,
                                labelColor = Color.White
                            )
                        )
                    }
                }
            }

            // Pro Mixing Tip Card
            Surface(
                color = MxGold.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, MxGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            ) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Lightbulb, contentDescription = null, tint = MxGold, modifier = Modifier.size(20.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Tips Campur Pro • ${activePreset.name} (${activePreset.character})", color = MxGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Text(activePreset.proTip, color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp, lineHeight = 16.sp)
                    }
                }
            }

            // 4-Band EQ & Vocal Clarity Rack with Live Mathematical Response Curve
            Surface(color = MxPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("EQ & Kejernihan Vokal", color = MxAccent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp)
                    EqCurveVisualizer(
                        title = "Kurva EQ Langsung",
                        accentColor = MxAccent,
                        filters = eqFilters
                    )
                    StudioLabeledSlider("Potong Dengung Rendah (${fx.hpfHz.roundToInt()} Hz)", fx.hpfHz, 40f..220f) { fx = fx.copy(hpfHz = it) }
                    StudioLabeledSlider("Isi / Kehangatan 165 Hz (${String.format(java.util.Locale.US, "%.1f", fx.bodyGainDb)} dB)", fx.bodyGainDb, -4f..5f) { fx = fx.copy(bodyGainDb = it) }
                    StudioLabeledSlider("Kurangi Keruh 300 Hz (${String.format(java.util.Locale.US, "%.1f", fx.mudCutDb)} dB)", fx.mudCutDb, -8f..4f) { fx = fx.copy(mudCutDb = it) }
                    StudioLabeledSlider("Kejelasan 3.2 kHz (${String.format(java.util.Locale.US, "%.1f", fx.presenceDb)} dB)", fx.presenceDb, -6f..8f) { fx = fx.copy(presenceDb = it) }
                    StudioLabeledSlider("Kilau Atas 10.5 kHz (${String.format(java.util.Locale.US, "%.1f", fx.airShelfDb)} dB)", fx.airShelfDb, -4f..8f) { fx = fx.copy(airShelfDb = it) }
                    StudioLabeledSlider("Peredam Desis 'S' (${(fx.deEsser * 100).roundToInt()}%)", fx.deEsser, 0f..1f) { fx = fx.copy(deEsser = it) }
                }
            }

            // Dynamics, Gate, Warmth & Pocket Carve
            Surface(color = MxPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("GERBANG BISING, KOMPRESOR & HANGAT", color = MxGreen, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                    StudioLabeledSlider("Gerbang Bising (${(fx.noiseGate * 100).roundToInt()}%)", fx.noiseGate, 0f..1f) { fx = fx.copy(noiseGate = it) }
                    StudioLabeledSlider("Kompresor Halus (${(fx.compression * 100).roundToInt()}%)", fx.compression, 0f..1f) { fx = fx.copy(compression = it) }
                    StudioLabeledSlider("Kehangatan Analog (${(fx.warmth * 100).roundToInt()}%)", fx.warmth, 0f..1f) { fx = fx.copy(warmth = it) }
                    if (karaokeStereo != null) {
                        StudioLabeledSlider("Ruang Vokal (${(fx.pocketCarve * 100).roundToInt()}%)", fx.pocketCarve, 0f..1f) {
                            fx = fx.copy(pocketCarve = it)
                        }
                    }
                }
            }

            // Reverb, BPM-Synced Delay & Doubler
            Surface(color = MxPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("GEMA RUANG, TUNDAAN & GANDA", color = MxPurple, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                    StudioLabeledSlider("Kadar Gema (${(fx.reverbMix * 100).roundToInt()}%)", fx.reverbMix, 0f..0.6f) { fx = fx.copy(reverbMix = it) }
                    StudioLabeledSlider("Ukuran Ruang Gema (${(fx.reverbSize * 100).roundToInt()}%)", fx.reverbSize, 0.2f..1.0f) { fx = fx.copy(reverbSize = it) }
                    StudioLabeledSlider("Jeda Awal Gema (${fx.reverbPreDelayMs} ms)", fx.reverbPreDelayMs.toFloat(), 10f..65f) { fx = fx.copy(reverbPreDelayMs = it.roundToInt()) }

                    // BPM Tap-Sync Delay Tools
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SINKRON PANTUL TEMPO: ${fx.bpm} BPM", color = MxCyan, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                        Surface(
                            onClick = {
                                val now = System.currentTimeMillis()
                                val diff = now - lastTapMs
                                lastTapMs = now
                                if (diff in 300L..1200L) {
                                    val newBpm = (60_000.0 / diff.toDouble()).roundToInt().coerceIn(60, 200)
                                    val syncMs = ((60_000.0 / newBpm) * 0.75).roundToInt().coerceIn(80, 480)
                                    fx = fx.copy(bpm = newBpm, delayMs = syncMs)
                                    onShowMessage("Tempo: $newBpm BPM • Pantul 1/8D: $syncMs ms")
                                } else {
                                    onShowMessage("Ketuk beberapa kali mengikuti irama lagu.")
                                }
                            },
                            color = MxCyan.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("mixing_tap_tempo_btn")
                        ) {
                            Text("Ketuk Tempo", color = MxCyan, fontSize = 9.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("1/16" to 0.25, "1/8" to 0.5, "1/8D" to 0.75, "1/4" to 1.0).forEach { (lbl, mult) ->
                            val targetMs = ((60_000.0 / fx.bpm.coerceIn(60, 200)) * mult).roundToInt().coerceIn(80, 480)
                            FilterChip(
                                selected = abs(fx.delayMs - targetMs) <= 4,
                                onClick = { fx = fx.copy(delayMs = targetMs) },
                                label = { Text("$lbl ($targetMs ms)", fontSize = 9.5.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MxCyan,
                                    selectedLabelColor = Color.Black,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }

                    StudioLabeledSlider("Kadar Gema Pantul (${(fx.delayMix * 100).roundToInt()}%)", fx.delayMix, 0f..0.55f) { fx = fx.copy(delayMix = it) }
                    StudioLabeledSlider("Waktu Pantul (${fx.delayMs} ms)", fx.delayMs.toFloat(), 80f..480f) { fx = fx.copy(delayMs = it.roundToInt()) }
                    StudioLabeledSlider("Umpan Balik Pantul (${(fx.delayFeedback * 100).roundToInt()}%)", fx.delayFeedback, 0f..0.6f) { fx = fx.copy(delayFeedback = it) }
                    StudioLabeledSlider("Pengganda Stereo (${(fx.stereoDoubler * 100).roundToInt()}%)", fx.stereoDoubler, 0f..0.55f) { fx = fx.copy(stereoDoubler = it) }
                }
            }

            Spacer(Modifier.height(6.dp))
        }

        // Bottom audition, playhead scrubber & save bar
        Surface(color = Color(0xFF0E1521), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hasPendingMixChanges) {
                    Surface(
                        color = MxGold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Efek berubah — ketuk Putar Hasil untuk mendengar terbaru",
                            color = MxGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(formatKaraokeTime(playheadMs), color = MxAccent, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Slider(
                        value = playheadMs.toFloat().coerceIn(0f, totalDurationMs.toFloat()),
                        onValueChange = { playheadMs = it.toLong() },
                        valueRange = 0f..totalDurationMs.toFloat(),
                        colors = SliderDefaults.colors(thumbColor = MxAccent, activeTrackColor = MxAccent, inactiveTrackColor = MxCard),
                        modifier = Modifier.weight(1f).height(24.dp)
                    )
                    Text(formatKaraokeTime(totalDurationMs), color = MxMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PremiumButton(
                        text = "Suara Asli",
                        onClick = {
                            if (isPlaying && audition == VocalMixingEngine.AuditionMode.DRY_BYPASS) {
                                previewPlayer.stop(); isPlaying = false
                            } else auditionMix(VocalMixingEngine.AuditionMode.DRY_BYPASS)
                        },
                        enabled = !isBusy,
                        tier = PremiumButtonTier.SECONDARY,
                        leadingIcon = if (isPlaying && audition == VocalMixingEngine.AuditionMode.DRY_BYPASS) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentColor = Color.White,
                        fontSize = 12.sp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f)
                    )
                    PremiumButton(
                        text = "Putar Hasil",
                        onClick = {
                            if (isPlaying && audition == VocalMixingEngine.AuditionMode.FULL_MIX) {
                                previewPlayer.stop(); isPlaying = false
                            } else auditionMix(VocalMixingEngine.AuditionMode.FULL_MIX)
                        },
                        enabled = !isBusy,
                        tier = PremiumButtonTier.ACTION,
                        leadingIcon = if (isPlaying && audition == VocalMixingEngine.AuditionMode.FULL_MIX) Icons.Default.Stop else Icons.Default.PlayArrow,
                        accentColor = MxAccent,
                        contentColor = Color.Black,
                        fontSize = 12.sp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f),
                        testTag = "mixing_audition_btn"
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PremiumButton(
                        text = "Simpan",
                        onClick = { saveAndProceed(false) },
                        enabled = !isBusy,
                        tier = PremiumButtonTier.SECONDARY,
                        leadingIcon = Icons.Default.Save,
                        accentColor = MxAccent,
                        contentColor = MxAccent,
                        fontSize = 12.sp,
                        cornerRadius = 14.dp
                    )
                    PremiumButton(
                        text = if (isBusy) "Memproses..." else "Simpan & Lanjut Poles Akhir",
                        onClick = { saveAndProceed(true) },
                        enabled = !isBusy,
                        isLoading = isBusy,
                        tier = PremiumButtonTier.PRIMARY,
                        accentColor = MxGold,
                        contentColor = Color.Black,
                        fontSize = 12.sp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f),
                        testTag = "mixing_save_next_master_btn"
                    )
                }
            }
        }
    }
}

@Composable
private fun MixMeterCell(
    label: String,
    value: String,
    unit: String,
    color: Color,
    barLevel: Float,
    modifier: Modifier = Modifier
) {
    Surface(color = MxCard, shape = RoundedCornerShape(8.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(vertical = 6.dp, horizontal = 5.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = MxMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Text(value, color = color, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black)
            StudioLevelBar(normalized = barLevel, color = color)
            Text(unit, color = color.copy(alpha = 0.72f), fontSize = 7.5.sp)
        }
    }
}
