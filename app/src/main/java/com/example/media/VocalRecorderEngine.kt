package com.example.media

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class VocalRecordMode(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    FAR_1M(
        label = "Jarak 1 m (Fokus Vokal Jernih)",
        shortLabel = "1 m",
        description = "Khusus vokal ≤1 meter. HPF 24 dB/okt, notch dengung 50/60 Hz, Wiener STFT anti-bising, kalibrasi ruangan & gate lookahead untuk menolak suara luar jarak."
    ),
    STUDIO_RAW(
        label = "Studio Murni (Unprocessed)",
        shortLabel = "Studio",
        description = "Suara murni tanpa warna berlebih (mode UNPROCESSED bila didukung HP/mic USB). Ideal untuk mic kondensor & olah nada/mixing profesional."
    ),
    NORMAL(
        label = "Normal (Ruangan)",
        shortLabel = "Normal",
        description = "Rekaman standar untuk menangkap suasana ruangan dan vokal pada jarak wajar."
    )
}

enum class VocalProximityStatus(val label: String) {
    STANDBY("Siap Merekam"),
    TOO_FAR("Terlalu Jauh / Pelan"),
    IDEAL_1M("Jarak Ideal ±1 m"),
    TOO_CLOSE("Terlalu Dekat / Keras")
}

data class VocalTakeQualityReport(
    val score: Int, // 0..100
    val ratingLabel: String, // "Sangat Baik" / "Baik" / "Perlu Ulang"
    val peakDb: Float,
    val rmsDb: Float,
    val estimatedSnrDb: Float,
    val clippedSamples: Int,
    val durationMs: Long,
    val activeMicLabel: String,
    val recommendation: String
)

data class VocalRecordTelemetry(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val isMicChecking: Boolean = false,
    val durationMs: Long = 0L,
    val rmsDb: Float = -60f,
    val peakLevel: Float = 0f,
    val isClipping: Boolean = false,
    val clippedSamples: Int = 0,
    val gateOpen: Boolean = false,
    val noiseSuppressed: Boolean = false,
    val echoSuppressed: Boolean = false,
    val usingHeadset: Boolean = false,
    val karaokeActive: Boolean = false,
    val karaokePositionMs: Long = 0L,
    val karaokeDurationMs: Long = 0L,
    val status: VocalProximityStatus = VocalProximityStatus.STANDBY,
    val waveform: List<Float> = emptyList(),
    val snrDb: Float = 0f,
    val distanceRejected: Boolean = false,
    val distancePresetLabel: String = VocalDistancePreset.IDEAL_1M.shortLabel,
    val noiseFloorDb: Float? = null,
    val activeMicLabel: String = "Mic HP Bawaan",
    val usingHeadsetMic: Boolean = false,
    val inputGain: Float = 1.0f,
    val humNotchHz: Int = 50
)

data class SavedVocalTake(
    val uri: String,
    val fileName: String,
    val durationMs: Long,
    val modeLabel: String,
    val kind: String = "VOCAL" // "VOCAL" or "MIX"
)

/**
 * Native 44.1 kHz AudioRecord vocal capture engine with:
 * - Dedicated 1 m far-field vocal DSP chain (4th-order HPF, 50/60 Hz hum notch, DC blocker, LPF, Wiener STFT, proximity gate, bounded leveler)
 * - Studio Raw (UNPROCESSED) mode for clean USB/condenser microphones
 * - Real-time pre-recording Mic Check / Sound Check meter
 * - Pause / Resume mid-take recording with synchronized karaoke cursor
 * - Post-take quality report (peak dBFS, RMS dBFS, SNR, clipping count, recommendation)
 * - Optional sample-accurate Karaoke backing track playback via AudioTrack
 * - Dual acoustic echo cancellation (Hardware AEC + software NLMS with double-talk freeze)
 * - Saves BOTH isolated vocal WAV and studio-aligned Vocal+Karaoke Mix WAV
 */
class VocalRecorderEngine {

    private var recordJob: Job? = null
    private var karaokeJob: Job? = null
    private var micCheckJob: Job? = null
    private var previewJob: Job? = null
    private val pcmLock = Any()
    @Volatile private var activePcmStream: ByteArrayOutputStream? = null
    @Volatile private var activeTotalSamplesRef: java.util.concurrent.atomic.AtomicLong? = null
    @Volatile private var activeKaraokeCursorRef: AtomicInteger? = null
    @Volatile private var previewPlayingFlag: Boolean = false
    @Volatile private var recordingFlag: Boolean = false
    @Volatile private var pausedFlag: Boolean = false
    @Volatile private var micCheckFlag: Boolean = false
    @Volatile private var gateSensitivity: Float = VocalDistancePreset.IDEAL_1M.sensitivity
    @Volatile private var distancePreset: VocalDistancePreset = VocalDistancePreset.IDEAL_1M
    @Volatile private var noiseCalibration: RoomNoiseCalibration? = null
    @Volatile private var karaokeMonitorVolume: Float = 0.72f // 0 .. 1f
    @Volatile private var inputGain: Float = 1.0f // 0.5 .. 2.5f
    @Volatile private var humNotchHz: Int = 50 // 50, 60, or 0 (off)

    private var lastMode: VocalRecordMode = VocalRecordMode.FAR_1M
    private var lastActiveMicLabel: String = "Mic HP Bawaan"
    private var lastClippedCount: Int = 0
    private var capturedSamples: ShortArray = ShortArray(0)
    private var capturedDurationMs: Long = 0L
    private var lastTakeQuality: VocalTakeQualityReport? = null

    private var lastKaraoke: KaraokeTrackInfo? = null
    private var lastKaraokeStartFrame: Int = 0
    private var lastUsedHeadset: Boolean = false

    fun setGateSensitivity(value: Float) {
        gateSensitivity = value.coerceIn(0f, 1f)
    }

    fun setDistancePreset(preset: VocalDistancePreset) {
        distancePreset = preset
        gateSensitivity = preset.sensitivity
    }

    fun setInputGain(gain: Float) {
        inputGain = gain.coerceIn(0.5f, 2.5f)
    }

    fun setHumNotchHz(hz: Int) {
        humNotchHz = when (hz) {
            50, 60 -> hz
            else -> 0
        }
    }

    fun pauseRecording() {
        if (recordingFlag) pausedFlag = true
    }

    fun resumeRecording() {
        if (recordingFlag) pausedFlag = false
    }

    val isPaused: Boolean get() = pausedFlag && recordingFlag
    val isRecordingActive: Boolean get() = recordingFlag
    val takeQualityReport: VocalTakeQualityReport? get() = lastTakeQuality

    fun clearNoiseCalibration() {
        noiseCalibration = null
    }

    val currentNoiseCalibration: RoomNoiseCalibration? get() = noiseCalibration

    /**
     * Captures a 2-second ambient room noise print so Wiener spectral subtraction can reject
     * stationary AC/fan/traffic/distant sounds even WHILE the singer is actively singing.
     */
    @SuppressLint("MissingPermission")
    suspend fun calibrateRoomNoise(
        context: Context,
        durationMs: Long = 2000L,
        micInputMode: VocalMicInputMode = VocalMicInputMode.AUTO
    ): Result<RoomNoiseCalibration> = withContext(Dispatchers.IO) {
        val route = resolvePreferredInputRoute(context, micInputMode)
        val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val prevMode = audioManager?.mode ?: AudioManager.MODE_NORMAL
        @Suppress("DEPRECATION")
        val prevSpeakerOn = audioManager?.isSpeakerphoneOn ?: false
        val useBtSco = route.isBluetoothSco
        if (useBtSco && audioManager != null) {
            engageBluetoothScoRouting(audioManager, route.device)
        }

        val candidateSources = if (useBtSco) {
            listOf(MediaRecorder.AudioSource.VOICE_COMMUNICATION, MediaRecorder.AudioSource.MIC)
        } else {
            listOf(MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.VOICE_COMMUNICATION)
        }
        val opened = openBestAudioRecord(candidateSources, route.device)
        if (opened == null) {
            if (useBtSco && audioManager != null) {
                restoreAudioRouting(audioManager, prevMode, prevSpeakerOn, btScoStarted = true)
            }
            return@withContext Result.failure(IllegalStateException("Gagal mengakses mikrofon untuk kalibrasi."))
        }
        val (recorder, actualSr) = opened
        var agc: AutomaticGainControl? = null
        runCatching {
            if (AutomaticGainControl.isAvailable()) {
                agc = AutomaticGainControl.create(recorder.audioSessionId)?.apply { enabled = false }
            }
        }
        val targetSamples = ((actualSr * durationMs) / 1000L).toInt().coerceIn(actualSr / 2, actualSr * 4)
        val collected = ShortArray(targetSamples)
        var offset = 0
        val tmp = ShortArray(1024)
        try {
            recorder.startRecording()
            while (offset < targetSamples) {
                val nRead = recorder.read(tmp, 0, min(tmp.size, targetSamples - offset))
                if (nRead <= 0) break
                System.arraycopy(tmp, 0, collected, offset, nRead)
                offset += nRead
            }
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
            runCatching { agc?.release() }
            if (useBtSco && audioManager != null) {
                restoreAudioRouting(audioManager, prevMode, prevSpeakerOn, btScoStarted = true)
            }
        }
        if (offset < actualSr / 3) {
            return@withContext Result.failure(IllegalStateException("Sampel kalibrasi terlalu pendek."))
        }
        val trimmed = if (offset == collected.size) collected else collected.copyOf(offset)
        val resampled = if (actualSr == STUDIO_SAMPLE_RATE) trimmed else resampleCubic(trimmed, actualSr, STUDIO_SAMPLE_RATE)
        val cal = CleanSpectralSuppressor512.buildCalibrationFromPcm(resampled, STUDIO_SAMPLE_RATE)
        noiseCalibration = cal
        Result.success(cal)
    }

    /**
     * Real-time pre-recording Mic Sound Check: previews RMS dBFS, peak, clipping, waveform,
     * and active microphone routing BEFORE the singer presses Record.
     */
    @SuppressLint("MissingPermission")
    fun startMicCheck(
        context: Context,
        scope: CoroutineScope,
        micInputMode: VocalMicInputMode = VocalMicInputMode.AUTO,
        onTelemetry: (VocalRecordTelemetry) -> Unit,
        onError: (String) -> Unit
    ) {
        if (recordingFlag) return
        stopMicCheck()
        micCheckFlag = true
        val appContext = context.applicationContext
        val sr = STUDIO_SAMPLE_RATE
        micCheckJob = scope.launch(Dispatchers.Default) {
            val inputRoute = resolvePreferredInputRoute(appContext, micInputMode)
            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val prevMode = audioManager?.mode ?: AudioManager.MODE_NORMAL
            @Suppress("DEPRECATION")
            val prevSpeakerOn = audioManager?.isSpeakerphoneOn ?: false
            val useBtSco = inputRoute.isBluetoothSco
            if (useBtSco && audioManager != null) {
                engageBluetoothScoRouting(audioManager, inputRoute.device)
            }
            val sources = if (useBtSco) {
                listOf(MediaRecorder.AudioSource.VOICE_COMMUNICATION, MediaRecorder.AudioSource.MIC)
            } else {
                listOf(MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.VOICE_COMMUNICATION)
            }
            val opened = openBestAudioRecord(sources, inputRoute.device)
            if (opened == null) {
                if (useBtSco && audioManager != null) {
                    restoreAudioRouting(audioManager, prevMode, prevSpeakerOn, btScoStarted = true)
                }
                micCheckFlag = false
                withContext(Dispatchers.Main) {
                    onError("Gagal mengakses mikrofon untuk Cek Mic.")
                }
                return@launch
            }
            val (recorder, actualSr) = opened
            val rawBuf = ShortArray(1024)
            val waveHistory = ArrayDeque<Float>(48)
            var lastUiMs = 0L
            var uiPeak = 0f
            try {
                recorder.startRecording()
                while (isActive && micCheckFlag && !recordingFlag) {
                    val rawRead = recorder.read(rawBuf, 0, rawBuf.size)
                    if (rawRead <= 0) continue
                    val gain = inputGain.toDouble()
                    var sumSq = 0.0
                    var clippedNow = false
                    for (i in 0 until rawRead) {
                        val s = (rawBuf[i] / 32768.0) * gain
                        val a = abs(s).toFloat()
                        if (a > uiPeak) uiPeak = a
                        if (a >= 0.96f) clippedNow = true
                        sumSq += s * s
                    }
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastUiMs >= 65L) {
                        lastUiMs = now
                        val rms = sqrt(sumSq / rawRead.coerceAtLeast(1)).toFloat()
                        val db = if (rms > 1e-5f) (20f * log10(rms)).coerceIn(-60f, 0f) else -60f
                        if (waveHistory.size >= 48) waveHistory.removeFirst()
                        waveHistory.addLast(uiPeak.coerceIn(0.04f, 1f))
                        val peakCopy = uiPeak.coerceIn(0f, 1f)
                        uiPeak = 0f
                        val status = when {
                            clippedNow || peakCopy > 0.92f -> VocalProximityStatus.TOO_CLOSE
                            db < -38f -> VocalProximityStatus.TOO_FAR
                            else -> VocalProximityStatus.IDEAL_1M
                        }
                        onTelemetry(
                            VocalRecordTelemetry(
                                isRecording = false,
                                isMicChecking = true,
                                rmsDb = db,
                                peakLevel = peakCopy,
                                isClipping = clippedNow || peakCopy > 0.95f,
                                status = status,
                                waveform = waveHistory.toList(),
                                noiseFloorDb = noiseCalibration?.noiseFloorDb,
                                activeMicLabel = inputRoute.label,
                                usingHeadsetMic = inputRoute.isHeadsetMic,
                                inputGain = inputGain,
                                humNotchHz = humNotchHz
                            )
                        )
                    }
                }
            } finally {
                micCheckFlag = false
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                if (useBtSco && audioManager != null) {
                    restoreAudioRouting(audioManager, prevMode, prevSpeakerOn, btScoStarted = true)
                }
            }
        }
    }

    fun stopMicCheck() {
        micCheckFlag = false
        micCheckJob?.cancel()
        micCheckJob = null
    }

    fun setKaraokeMonitorVolume(value: Float) {
        karaokeMonitorVolume = value.coerceIn(0.05f, 1f)
    }

    val hasCapturedTake: Boolean get() = capturedSamples.size > 100
    val hasKaraokeInTake: Boolean get() = lastKaraoke != null && capturedSamples.size > 100
    val recommendedOffsetMs: Int get() = if (lastUsedHeadset) -35 else -70
    val karaokeStartFrameForSave: Int get() = lastKaraokeStartFrame
    val karaokeUriForSave: String? get() = lastKaraoke?.uri
    val karaokeTitleForSave: String? get() = lastKaraoke?.title

    fun getCapturedSamplesCopy(): ShortArray = capturedSamples.copyOf()

    fun replaceCapturedSamples(mono: ShortArray) {
        capturedSamples = mono.copyOf()
        capturedDurationMs = (mono.size * 1000L) / STUDIO_SAMPLE_RATE
        lastTakeQuality = if (mono.isNotEmpty()) {
            VocalClipTimelineEngine.computeQualityForPcm(
                mono = capturedSamples,
                sampleRate = STUDIO_SAMPLE_RATE,
                activeMicLabel = lastActiveMicLabel,
                noiseFloorDb = noiseCalibration?.noiseFloorDb
            )
        } else null
    }

    /** Returns a thread-safe snapshot of the audio recorded so far (ideal while Paused). */
    fun getLivePcmSnapshot(): ShortArray = synchronized(pcmLock) {
        val stream = activePcmStream ?: return@synchronized ShortArray(0)
        val bytes = stream.toByteArray()
        val count = bytes.size / 2
        if (count <= 0) return@synchronized ShortArray(0)
        val out = ShortArray(count)
        ByteBuffer.wrap(bytes, 0, count * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(out)
        out
    }

    /** Replaces the active live take buffer (used when editing clips while Paused before Resuming). */
    fun replaceLivePcm(mono: ShortArray) {
        synchronized(pcmLock) {
            val stream = activePcmStream ?: return
            val oldSamples = stream.size() / 2
            stream.reset()
            if (mono.isNotEmpty()) {
                val buf = ByteBuffer.allocate(mono.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                buf.asShortBuffer().put(mono)
                stream.write(buf.array())
            }
            activeTotalSamplesRef?.set(mono.size.toLong())
            val delta = mono.size - oldSamples
            activeKaraokeCursorRef?.let { cur ->
                val maxFrames = (lastKaraoke?.totalFrames ?: Int.MAX_VALUE) - 1
                val next = (cur.get() + delta).coerceIn(lastKaraokeStartFrame, max(lastKaraokeStartFrame, maxFrames))
                cur.set(next)
            }
        }
    }

    /**
     * Trims the last [ms] milliseconds from the live recording buffer (mid-take Undo / rewind).
     * Also rolls back the karaoke cursor so Resume re-syncs seamlessly with the backing track.
     * Returns the actual milliseconds removed.
     */
    fun discardLastMs(ms: Long): Long {
        if (!recordingFlag || ms <= 0L) return 0L
        val sr = STUDIO_SAMPLE_RATE
        val cutSamples = ((ms * sr) / 1000L).toInt().coerceAtLeast(1)
        return synchronized(pcmLock) {
            val stream = activePcmStream ?: return@synchronized 0L
            val bytes = stream.toByteArray()
            val totalSamples = bytes.size / 2
            if (totalSamples <= 0) return@synchronized 0L
            val actualCut = min(totalSamples, cutSamples)
            val remain = totalSamples - actualCut
            stream.reset()
            if (remain > 0) {
                stream.write(bytes, 0, remain * 2)
            }
            activeTotalSamplesRef?.set(remain.toLong())
            activeKaraokeCursorRef?.let { cur ->
                val rewound = (cur.get() - actualCut).coerceAtLeast(lastKaraokeStartFrame)
                cur.set(rewound)
            }
            (actualCut.toLong() * 1000L) / sr
        }
    }

    fun playPreviewPcm(
        mono: ShortArray,
        startMs: Long,
        scope: CoroutineScope,
        onPositionMs: (Long) -> Unit,
        onFinished: () -> Unit
    ) {
        stopPreview()
        if (mono.isEmpty()) {
            onFinished()
            return
        }
        val sr = STUDIO_SAMPLE_RATE
        val startFrame = ((startMs.coerceAtLeast(0L) * sr) / 1000L).toInt().coerceIn(0, mono.lastIndex)
        previewPlayingFlag = true
        previewJob = scope.launch(Dispatchers.Default) {
            val minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                .coerceAtLeast(4096)
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val fmt = AudioFormat.Builder()
                .setSampleRate(sr)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val track = runCatching {
                AudioTrack(attrs, fmt, minBuf * 2, AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE)
            }.getOrNull()
            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { track?.release() }
                previewPlayingFlag = false
                withContext(Dispatchers.Main) { onFinished() }
                return@launch
            }
            try {
                track.play()
                val chunkSize = 1024
                var pos = startFrame
                var lastEmitMs = 0L
                while (isActive && previewPlayingFlag && pos < mono.size) {
                    val count = min(chunkSize, mono.size - pos)
                    val written = track.write(mono, pos, count)
                    if (written <= 0) break
                    pos += written
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastEmitMs >= 50L) {
                        lastEmitMs = now
                        val posMs = (pos.toLong() * 1000L) / sr
                        withContext(Dispatchers.Main) { onPositionMs(posMs) }
                    }
                }
            } finally {
                previewPlayingFlag = false
                runCatching { track.stop() }
                runCatching { track.release() }
                withContext(Dispatchers.Main) { onFinished() }
            }
        }
    }

    fun stopPreview() {
        previewPlayingFlag = false
        previewJob?.cancel()
        previewJob = null
    }

    fun clearCapturedTake() {
        stopPreview()
        capturedSamples = ShortArray(0)
        capturedDurationMs = 0L
        lastTakeQuality = null
        lastClippedCount = 0
        lastKaraoke = null
        lastKaraokeStartFrame = 0
    }

    @SuppressLint("MissingPermission")
    fun startRecording(
        context: Context,
        scope: CoroutineScope,
        mode: VocalRecordMode,
        karaoke: KaraokeTrackInfo? = null,
        karaokeStartMs: Long = 0L,
        micInputMode: VocalMicInputMode = VocalMicInputMode.AUTO,
        onTelemetry: (VocalRecordTelemetry) -> Unit,
        onError: (String) -> Unit
    ) {
        stopMicCheck()
        stopRecording()
        lastMode = mode
        lastKaraoke = karaoke
        lastTakeQuality = null
        lastClippedCount = 0
        pausedFlag = false
        recordingFlag = true

        val sr = STUDIO_SAMPLE_RATE
        val startFrame = if (karaoke != null) {
            ((karaokeStartMs.coerceAtLeast(0L) * sr) / 1000L).toInt()
                .coerceIn(0, max(0, karaoke.totalFrames - 1))
        } else 0
        lastKaraokeStartFrame = startFrame

        val inputRoute = resolvePreferredInputRoute(context, micInputMode)
        lastActiveMicLabel = inputRoute.label
        val usingHeadsetOut = isHeadsetOutputConnected(context)
        val usingHeadset = usingHeadsetOut || inputRoute.isHeadsetMic
        lastUsedHeadset = usingHeadset
        val speakerKaraokeMode = karaoke != null && !usingHeadsetOut
        val useBtSco = inputRoute.isBluetoothSco

        val appContext = context.applicationContext
        val karaokeCursor = AtomicInteger(startFrame)

        recordJob = scope.launch(Dispatchers.Default) {
            // Smart AudioSource selection:
            // - UNPROCESSED first for STUDIO_RAW (when supported, else clean MIC fallback)
            // - MIC first for crisp full-band 1 m capture on phone mic or wired/USB headset
            // - VOICE_COMMUNICATION first only when speaker karaoke needs HW AEC or BT SCO uplink is required
            val preferredSources = when {
                speakerKaraokeMode || useBtSco -> listOf(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    MediaRecorder.AudioSource.MIC
                )
                mode == VocalRecordMode.STUDIO_RAW && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N -> listOf(
                    MediaRecorder.AudioSource.UNPROCESSED,
                    MediaRecorder.AudioSource.MIC
                )
                else -> listOf(
                    MediaRecorder.AudioSource.MIC,
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION
                )
            }

            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val previousAudioMode = audioManager?.mode ?: AudioManager.MODE_NORMAL
            @Suppress("DEPRECATION")
            val previousSpeakerOn = audioManager?.isSpeakerphoneOn ?: false
            var routingChanged = false

            if (audioManager != null) {
                if (useBtSco) {
                    routingChanged = true
                    engageBluetoothScoRouting(audioManager, inputRoute.device)
                } else if (speakerKaraokeMode) {
                    routingChanged = true
                    runCatching {
                        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val speaker = audioManager.availableCommunicationDevices
                                .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                            if (speaker != null) audioManager.setCommunicationDevice(speaker)
                        } else {
                            @Suppress("DEPRECATION")
                            audioManager.isSpeakerphoneOn = true
                        }
                    }
                }
            }

            val opened = openBestAudioRecord(preferredSources, inputRoute.device)
            if (opened == null) {
                if (routingChanged && audioManager != null) {
                    restoreAudioRouting(audioManager, previousAudioMode, previousSpeakerOn, btScoStarted = useBtSco)
                }
                recordingFlag = false
                withContext(Dispatchers.Main) {
                    onError("Gagal menginisialisasi mikrofon. Periksa izin mikrofon atau sambungan headset.")
                }
                return@launch
            }
            val (recorder, actualSr) = opened

            var ns: NoiseSuppressor? = null
            var aec: AcousticEchoCanceler? = null
            var agc: AutomaticGainControl? = null
            var hwNsActive = false
            var hwAecActive = false
            val sessionId = recorder.audioSessionId

            if (mode == VocalRecordMode.FAR_1M || karaoke != null) {
                // Use hardware NoiseSuppressor ONLY when speaker karaoke or BT SCO needs extra aggression,
                // because some OEM NS destroys 1 m vocal clarity when paired with our 512-pt Wiener STFT.
                if (speakerKaraokeMode || useBtSco) {
                    runCatching {
                        if (NoiseSuppressor.isAvailable()) {
                            ns = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
                            hwNsActive = ns?.enabled == true
                        }
                    }
                }
                if (speakerKaraokeMode) {
                    runCatching {
                        if (AcousticEchoCanceler.isAvailable()) {
                            aec = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
                            hwAecActive = aec?.enabled == true
                        }
                    }
                }
                // Keep hardware AGC DISABLED in 1 m mode: hardware AGC pumps up wind, AC hiss & distant >1m sounds!
                runCatching {
                    if (AutomaticGainControl.isAvailable()) {
                        agc = AutomaticGainControl.create(sessionId)?.apply { enabled = false }
                    }
                }
            }

            // Start synchronized karaoke playback using AudioTrack sharing session ID when speaker mode
            if (karaoke != null) {
                karaokeJob = scope.launch(Dispatchers.Default) {
                    playKaraokeLoop(
                        karaoke = karaoke,
                        startFrame = startFrame,
                        sharedSessionId = if (speakerKaraokeMode) sessionId else AudioManager.AUDIO_SESSION_ID_GENERATE,
                        useCommAttributes = speakerKaraokeMode,
                        cursor = karaokeCursor
                    )
                }
            }

            val rawBuf = ShortArray(1024)
            val pcmOut = ByteArrayOutputStream(sr * 2 * 12)
            val totalSamplesRef = java.util.concurrent.atomic.AtomicLong(0L)
            synchronized(pcmLock) {
                activePcmStream = pcmOut
                activeTotalSamplesRef = totalSamplesRef
                activeKaraokeCursorRef = karaokeCursor
            }
            val waveHistory = ArrayDeque<Float>(64)

            // Studio-tight 1 m proximity DSP filter cascade:
            // - DC blocker removes hardware DC offset before any nonlinear processing
            // - 4th-order Butterworth HPF (2 cascaded biquads @ preset hpCutoffHz, 24 dB/oct roll-off)
            // - Optional 50 Hz / 60 Hz AC mains hum notch
            // - 2nd-order Butterworth LPF (@ preset lpCutoffHz, cuts wind rush & mic self-noise hiss)
            // - Real-time 512-pt STFT Wiener spectral noise suppressor (suppresses noise DURING singing!)
            val activePreset = distancePreset
            val notchFreq = humNotchHz
            val hpBiquad1 = ProximityBiquad.highPass(
                when (mode) {
                    VocalRecordMode.FAR_1M -> activePreset.hpCutoffHz
                    VocalRecordMode.STUDIO_RAW -> 45.0
                    VocalRecordMode.NORMAL -> 65.0
                },
                sr
            )
            val hpBiquad2 = ProximityBiquad.highPass(if (mode == VocalRecordMode.FAR_1M) activePreset.hpCutoffHz else 65.0, sr)
            val humNotch = if (notchFreq == 50 || notchFreq == 60) {
                ProximityBiquad.notch(notchFreq.toDouble(), sr, q = 8.0)
            } else null
            val lpBiquad = ProximityBiquad.lowPass(activePreset.lpCutoffHz, sr)
            val spectralSuppressor = if (mode == VocalRecordMode.FAR_1M || speakerKaraokeMode) {
                CleanSpectralSuppressor512(sr, noiseCalibration)
            } else null
            var dcPrevX = 0.0
            var dcPrevY = 0.0
            var clippedCount = 0

            val rumbleLpAlpha = (2.0 * PI * 110.0 / sr).coerceIn(0.005, 0.08)
            val bandLoAlpha = (2.0 * PI * 220.0 / sr).coerceIn(0.01, 0.35)
            val bandHiAlpha = (2.0 * PI * 3200.0 / sr).coerceIn(0.05, 0.70)
            val presLoAlpha = (2.0 * PI * 1900.0 / sr).coerceIn(0.05, 0.65)
            val presHiAlpha = (2.0 * PI * 4200.0 / sr).coerceIn(0.08, 0.78)
            val deEssAlpha = (2.0 * PI * 6000.0 / sr).coerceIn(0.12, 0.85)

            var rumbleLp = 0.0
            var bandLo = 0.0; var bandHi = 0.0
            var presLo = 0.0; var presHi = 0.0
            var warmthLp = 0.0
            var deEssLp = 0.0

            // Adaptive room noise-floor estimator & vocal proximity gate state
            var noiseFloor = noiseCalibration?.noiseRms?.coerceIn(0.003, 0.045) ?: 0.008
            var vocalBandEnv = 0.0
            var rumbleEnv = 0.0
            var gateGain = if (mode == VocalRecordMode.FAR_1M) 0.025 else 1.0
            var gateHoldSamples = 0
            var voiceEnv = 0.05
            var autoGain = if (mode == VocalRecordMode.FAR_1M) 1.35 else 1.1
            var lastUiMs = 0L
            var uiPeak = 0f
            var readErrCount = 0

            // Software NLMS echo canceller runs ONLY in speaker karaoke mode (headsets have zero speaker bleed!)
            val nlms = if (speakerKaraokeMode && karaoke != null) {
                EchoCancellerNlms(taps = 112, mu = 0.16)
            } else null

            try {
                recorder.startRecording()
                while (isActive && recordingFlag) {
                    val rawRead = recorder.read(rawBuf, 0, rawBuf.size)
                    if (rawRead < 0) {
                        readErrCount++
                        if (readErrCount > 8) break
                        continue
                    }
                    if (rawRead == 0) continue
                    readErrCount = 0

                    // If paused mid-take, drain hardware buffer cleanly without writing PCM or advancing duration
                    if (pausedFlag) {
                        val nowP = android.os.SystemClock.elapsedRealtime()
                        if (nowP - lastUiMs >= 160L) {
                            lastUiMs = nowP
                            val durMs = (totalSamplesRef.get() * 1000L) / sr
                            val kPosMs = if (karaoke != null) (karaokeCursor.get().toLong() * 1000L) / sr else 0L
                            onTelemetry(
                                VocalRecordTelemetry(
                                    isRecording = true,
                                    isPaused = true,
                                    durationMs = durMs,
                                    rmsDb = -60f,
                                    peakLevel = 0f,
                                    isClipping = false,
                                    clippedSamples = clippedCount,
                                    gateOpen = false,
                                    noiseSuppressed = hwNsActive || mode == VocalRecordMode.FAR_1M,
                                    echoSuppressed = karaoke != null && hwAecActive,
                                    usingHeadset = usingHeadset,
                                    karaokeActive = karaoke != null,
                                    karaokePositionMs = kPosMs,
                                    karaokeDurationMs = karaoke?.durationMs ?: 0L,
                                    status = VocalProximityStatus.STANDBY,
                                    waveform = waveHistory.toList(),
                                    distancePresetLabel = activePreset.shortLabel,
                                    noiseFloorDb = noiseCalibration?.noiseFloorDb,
                                    activeMicLabel = inputRoute.label,
                                    usingHeadsetMic = inputRoute.isHeadsetMic,
                                    inputGain = inputGain,
                                    humNotchHz = notchFreq
                                )
                            )
                        }
                        continue
                    }

                    // Resample cleanly to 44.1 kHz via 4-point Catmull-Rom cubic interpolation when headset runs at 16/48 kHz
                    val procBuf: ShortArray
                    val read: Int
                    if (actualSr == sr) {
                        procBuf = rawBuf
                        read = rawRead
                    } else {
                        val trimmedIn = if (rawRead == rawBuf.size) rawBuf else rawBuf.copyOf(rawRead)
                        procBuf = resampleCubic(trimmedIn, actualSr, sr)
                        read = procBuf.size
                    }

                    val sens = gateSensitivity
                    val trimGain = inputGain.toDouble()
                    // Calibrated 1 m proximity floor: catches clear singing/speaking at <= 1 m while rejecting faint > 1 m sounds
                    val baseMinThresh = if (mode == VocalRecordMode.FAR_1M) {
                        0.011 + sens * 0.024
                    } else 0.0
                    val holdLimit = (sr * 0.20).toInt()
                    val kCurFrame = karaokeCursor.get()
                    val kTotal = karaoke?.totalFrames ?: 0
                    val kPcm = karaoke?.pcm

                    var sumSq = 0.0
                    var refBlockSumSq = 0.0
                    var blockClipped = false
                    for (i in 0 until read) {
                        val rawSample = (procBuf[i] / 32768.0) * trimGain
                        // DC blocker removes hardware DC offset before filtering & limiting
                        val rawMic = rawSample - dcPrevX + 0.995 * dcPrevY
                        dcPrevX = rawSample
                        dcPrevY = rawMic
                        if (abs(rawMic) >= 0.97) {
                            clippedCount++
                            blockClipped = true
                        }

                        // Fetch aligned karaoke playback reference sample for echo cancellation
                        val refSample = if (kPcm != null && kTotal > 0) {
                            val idx = (kCurFrame - read + i).coerceIn(0, kTotal - 1)
                            val monoRef = ((kPcm[idx * 2].toInt() + kPcm[idx * 2 + 1].toInt()) * 0.5) / 32768.0
                            monoRef * karaokeMonitorVolume.toDouble()
                        } else 0.0
                        refBlockSumSq += refSample * refSample

                        // Stage 0: Adaptive NLMS echo subtraction (speaker karaoke only; skipped for crisp headset audio!)
                        val echoCleaned = if (nlms != null && kPcm != null) {
                            nlms.processSample(
                                micSample = rawMic,
                                rawRefSample = refSample,
                                adaptEnabled = true
                            )
                        } else {
                            rawMic
                        }

                        // Stage 1: 4th-order Butterworth HPF (or gentle 45 Hz rumble cut in Studio Raw) + optional 50/60 Hz mains hum notch
                        val hpBase = when (mode) {
                            VocalRecordMode.FAR_1M -> hpBiquad2.process(hpBiquad1.process(echoCleaned))
                            VocalRecordMode.STUDIO_RAW -> hpBiquad1.process(echoCleaned)
                            VocalRecordMode.NORMAL -> hpBiquad1.process(echoCleaned)
                        }
                        val hpOut = if (humNotch != null) humNotch.process(hpBase) else hpBase

                        // Measure true low-frequency wind/rumble energy (< 110 Hz LPF)
                        rumbleLp += rumbleLpAlpha * (echoCleaned - rumbleLp)
                        val rumbleInst = abs(rumbleLp)
                        rumbleEnv += (rumbleInst - rumbleEnv) * (if (rumbleInst > rumbleEnv) 0.025 else 0.002)

                        // Stage 2: 2nd-order Butterworth LPF removes hiss & wind rush above vocal air
                        val bandLimited = if (mode == VocalRecordMode.FAR_1M) lpBiquad.process(hpOut) else hpOut

                        // Stage 2b: Real-time 512-pt STFT Wiener spectral noise suppressor (works DURING singing!)
                        val clean = if (spectralSuppressor != null) {
                            val sensAdjust = ((sens - 0.5f) * 1.1).coerceIn(-0.45, 0.55)
                            spectralSuppressor.processSample(
                                x = bandLimited,
                                alpha = (activePreset.wienerAlpha + sensAdjust).coerceIn(1.3, 3.2),
                                floorGain = (activePreset.gateFloorGain * 3.0).coerceIn(0.02, 0.09),
                                minSnrDb = (activePreset.minSnrDb + sensAdjust * 4.0).coerceIn(4.5, 16.0),
                                maxFlatness = (activePreset.maxSpectralFlatness - sensAdjust * 0.08).coerceIn(0.40, 0.76)
                            )
                        } else {
                            bandLimited
                        }

                        // Stage 3: Vocal-formant band detector (220 Hz - 3.2 kHz)
                        bandLo += bandLoAlpha * (clean - bandLo)
                        bandHi += bandHiAlpha * (clean - bandHi)
                        val vocalBandSample = abs(bandHi - bandLo)
                        vocalBandEnv += (vocalBandSample - vocalBandEnv) * (if (vocalBandSample > vocalBandEnv) 0.06 else 0.0038)

                        // Track ambient room noise floor slowly during low-energy moments only
                        if (vocalBandEnv < max(noiseFloor * 1.65, baseMinThresh * 0.95)) {
                            noiseFloor += 0.00035 * (vocalBandEnv - noiseFloor)
                            noiseFloor = noiseFloor.coerceIn(0.003, 0.045)
                        }

                        // Reference-aware dynamic threshold + noise-floor margin + STFT proximity cue!
                        val cues = spectralSuppressor?.lastCues
                        val diffuseReject = mode == VocalRecordMode.FAR_1M &&
                            cues != null &&
                            cues.spectralFlatness > activePreset.maxSpectralFlatness + 0.14 &&
                            cues.snrDb < activePreset.minSnrDb + 2.0
                        val refBoost = if (speakerKaraokeMode) abs(refSample) * (0.12 + sens * 0.12) else 0.0
                        val noiseMargin = noiseFloor * (2.6 + sens * 1.4)
                        val openThreshold = max(baseMinThresh, noiseMargin) + refBoost
                        val closeThreshold = openThreshold * 0.62

                        // Reject wind bursts where low rumble dominates vocal formant energy
                        val isWindBurst = rumbleEnv > vocalBandEnv * 1.35 && rumbleEnv > 0.03

                        val processed = if (mode == VocalRecordMode.FAR_1M || speakerKaraokeMode) {
                            if (vocalBandEnv >= openThreshold && !isWindBurst && !diffuseReject) {
                                gateHoldSamples = if (cues?.isLikelyNearFieldVoice == true) holdLimit else (holdLimit * 0.65).toInt()
                            } else if (vocalBandEnv >= closeThreshold && gateHoldSamples > 0 && !isWindBurst && !diffuseReject) {
                                gateHoldSamples = max(gateHoldSamples, holdLimit / 3)
                            }
                            val gateOpenNow = gateHoldSamples > 0
                            val targetGain = if (gateOpenNow) {
                                gateHoldSamples--
                                1.0
                            } else {
                                // Deep attenuation (-32 to -42 dB) kills distant >1m noise & room hiss cleanly
                                if (speakerKaraokeMode) {
                                    (activePreset.gateFloorGain * 0.85).coerceAtLeast(0.006)
                                } else {
                                    activePreset.gateFloorGain.coerceIn(0.008, 0.025)
                                }
                            }
                            val coeff = if (targetGain > gateGain) 0.11 else 0.0048
                            gateGain += coeff * (targetGain - gateGain)

                            // Bounded leveler: boosts ONLY genuine close/1m voice up to 3.6x, NEVER pumps quiet noise
                            if (gateOpenNow && vocalBandEnv > openThreshold * 0.85) {
                                val envCoeff = if (vocalBandEnv > voiceEnv) 0.016 else 0.0008
                                voiceEnv += envCoeff * (vocalBandEnv - voiceEnv)
                                val desiredGain = (0.26 / max(voiceEnv, 0.052)).coerceIn(1.0, 3.6)
                                val gCoeff = if (desiredGain < autoGain) 0.022 else 0.0028
                                autoGain += gCoeff * (desiredGain - autoGain)
                            } else {
                                // Gently return gain toward unity (1.0x) during silence so noise is NEVER amplified!
                                autoGain += 0.0010 * (1.0 - autoGain)
                            }

                            // Soft upward expander attenuates residual room hiss even during tails
                            val expanderGain = if (vocalBandEnv < noiseFloor * 2.1) {
                                (vocalBandEnv / max(noiseFloor * 2.1, 1e-4)).coerceIn(0.18, 1.0)
                            } else 1.0

                            // Band-LIMITED vocal presence boost (1.9 - 4.2 kHz ONLY — does NOT boost high wind/hiss!)
                            warmthLp += 0.032 * (clean - warmthLp)
                            presLo += presLoAlpha * (clean - presLo)
                            presHi += presHiAlpha * (clean - presHi)
                            val presenceBand = presHi - presLo
                            var shaped = clean + warmthLp * 0.12 + presenceBand * 0.36

                            // Gentle de-esser prevents harsh 's' / wind spikes above 6 kHz
                            deEssLp += deEssAlpha * (shaped - deEssLp)
                            val sib = shaped - deEssLp
                            if (abs(sib) > 0.07) {
                                shaped = deEssLp + sib * 0.52
                            }

                            val leveled = shaped * autoGain * gateGain * expanderGain
                            val absL = abs(leveled)
                            if (absL > 0.62) {
                                val sign = if (leveled >= 0.0) 1.0 else -1.0
                                sign * (0.62 + (absL - 0.62) * 0.32)
                            } else leveled
                        } else if (mode == VocalRecordMode.STUDIO_RAW) {
                            // Uncolored studio signal (only DC blocker, gentle 45 Hz sub cut, optional hum notch & input gain)
                            clean
                        } else {
                            clean * 1.25
                        }

                        val limited = AudioPcmDecoder.softLimit(processed)
                        val limNorm = abs(limited.toInt()) / 32768f
                        if (limNorm > uiPeak) uiPeak = limNorm
                        sumSq += (limited / 32768.0) * (limited / 32768.0)

                        synchronized(pcmLock) {
                            pcmOut.write(limited.toInt() and 0xFF)
                            pcmOut.write((limited.toInt() shr 8) and 0xFF)
                        }
                    }

                    val updatedSamples = totalSamplesRef.addAndGet(read.toLong())
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastUiMs >= 65L) {
                        lastUiMs = now
                        val rms = sqrt(sumSq / read.coerceAtLeast(1)).toFloat()
                        val refRms = sqrt(refBlockSumSq / read.coerceAtLeast(1)).toFloat()
                        val db = if (rms > 1e-5f) (20f * log10(rms)).coerceIn(-60f, 0f) else -60f
                        val isOpen = (mode != VocalRecordMode.FAR_1M && !speakerKaraokeMode) || gateGain > 0.35

                        val status = when {
                            uiPeak > 0.92f -> VocalProximityStatus.TOO_CLOSE
                            (mode == VocalRecordMode.FAR_1M || speakerKaraokeMode) && (!isOpen || db < -36f) ->
                                VocalProximityStatus.TOO_FAR
                            mode == VocalRecordMode.FAR_1M -> VocalProximityStatus.IDEAL_1M
                            db < -44f -> VocalProximityStatus.TOO_FAR
                            else -> VocalProximityStatus.IDEAL_1M
                        }

                        if (waveHistory.size >= 48) waveHistory.removeFirst()
                        waveHistory.addLast(uiPeak.coerceIn(0.04f, 1f))
                        val snapWave = waveHistory.toList()
                        val peakCopy = uiPeak
                        uiPeak = 0f
                        val durMs = (updatedSamples * 1000L) / sr
                        val kPosMs = if (karaoke != null) (karaokeCursor.get().toLong() * 1000L) / sr else 0L

                        val liveCues = spectralSuppressor?.lastCues
                        val snrDbVal = (liveCues?.snrDb ?: 0.0).toFloat()
                        val distRejected = (mode == VocalRecordMode.FAR_1M || speakerKaraokeMode) && !isOpen && peakCopy > 0.02f

                        onTelemetry(
                            VocalRecordTelemetry(
                                isRecording = true,
                                isPaused = false,
                                durationMs = durMs,
                                rmsDb = db,
                                peakLevel = peakCopy,
                                isClipping = blockClipped || peakCopy > 0.95f,
                                clippedSamples = clippedCount,
                                gateOpen = isOpen,
                                noiseSuppressed = hwNsActive || mode == VocalRecordMode.FAR_1M,
                                echoSuppressed = karaoke != null && (hwAecActive || refRms > 0.01f),
                                usingHeadset = usingHeadset,
                                karaokeActive = karaoke != null,
                                karaokePositionMs = kPosMs,
                                karaokeDurationMs = karaoke?.durationMs ?: 0L,
                                status = status,
                                waveform = snapWave,
                                snrDb = snrDbVal,
                                distanceRejected = distRejected,
                                distancePresetLabel = activePreset.shortLabel,
                                noiseFloorDb = noiseCalibration?.noiseFloorDb,
                                activeMicLabel = inputRoute.label,
                                usingHeadsetMic = inputRoute.isHeadsetMic,
                                inputGain = inputGain,
                                humNotchHz = notchFreq
                            )
                        )
                    }
                }
            } finally {
                recordingFlag = false
                pausedFlag = false
                karaokeJob?.cancel()
                karaokeJob = null
                lastClippedCount = clippedCount
                val bytes = synchronized(pcmLock) {
                    val b = pcmOut.toByteArray()
                    activePcmStream = null
                    activeTotalSamplesRef = null
                    activeKaraokeCursorRef = null
                    b
                }
                if (bytes.size >= 200) {
                    val frameCount = bytes.size / 2
                    val mono = ShortArray(frameCount)
                    ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(mono)
                    // Offline 50 ms lookahead near-field gate + bounded normalization (preserves word attacks & kills distant bleed!)
                    val finalMono = if (mode == VocalRecordMode.FAR_1M) {
                        VocalProximityPostProcessor.polishNearFieldTake(
                            mono = mono,
                            sampleRate = sr,
                            preset = distancePreset,
                            calibratedRms = noiseCalibration?.noiseRms
                        )
                    } else {
                        mono
                    }
                    capturedSamples = finalMono
                    capturedDurationMs = (finalMono.size * 1000L) / sr
                    lastTakeQuality = computeTakeQualityReport(
                        mono = finalMono,
                        sampleRate = sr,
                        clippedSamples = clippedCount,
                        activeMicLabel = lastActiveMicLabel,
                        noiseFloorDb = noiseCalibration?.noiseFloorDb
                    )
                }
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                runCatching { ns?.release() }
                runCatching { aec?.release() }
                runCatching { agc?.release() }
                if (routingChanged && audioManager != null) {
                    restoreAudioRouting(audioManager, previousAudioMode, previousSpeakerOn, btScoStarted = useBtSco)
                }
            }
        }
    }

    private fun playKaraokeLoop(
        karaoke: KaraokeTrackInfo,
        startFrame: Int,
        sharedSessionId: Int,
        useCommAttributes: Boolean,
        cursor: AtomicInteger
    ) {
        val sr = STUDIO_SAMPLE_RATE
        val minBuf = AudioTrack.getMinBufferSize(
            sr,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(8192)
        val attrs = AudioAttributes.Builder()
            .setUsage(
                if (useCommAttributes) AudioAttributes.USAGE_VOICE_COMMUNICATION
                else AudioAttributes.USAGE_MEDIA
            )
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val fmt = AudioFormat.Builder()
            .setSampleRate(sr)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()

        var track = runCatching {
            AudioTrack(attrs, fmt, minBuf * 2, AudioTrack.MODE_STREAM, sharedSessionId)
        }.getOrNull()
        if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track?.release() }
            track = runCatching {
                AudioTrack(attrs, fmt, minBuf * 2, AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE)
            }.getOrNull()
        }
        if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track?.release() }
            return
        }

        val chunkFrames = 1024
        val chunk = ShortArray(chunkFrames * 2)
        var posFrame = startFrame
        val total = karaoke.totalFrames

        try {
            track.play()
            while (recordingFlag && posFrame < total) {
                if (pausedFlag) {
                    try {
                        Thread.sleep(25L)
                    } catch (_: InterruptedException) {
                        break
                    }
                    continue
                }
                val count = min(chunkFrames, total - posFrame)
                val vol = karaokeMonitorVolume
                val srcBase = posFrame * 2
                for (i in 0 until count * 2) {
                    val s = (karaoke.pcm[srcBase + i] * vol).toInt().coerceIn(-32768, 32767)
                    chunk[i] = s.toShort()
                }
                val totalShorts = count * 2
                var written = 0
                while (written < totalShorts && recordingFlag && !pausedFlag) {
                    val w = track.write(chunk, written, totalShorts - written)
                    if (w <= 0) break
                    written += w
                }
                if (written <= 0) break
                posFrame += written / 2
                cursor.set(posFrame)
            }
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    @SuppressLint("MissingPermission")
    private fun openBestAudioRecord(
        preferredSources: List<Int>,
        preferredDevice: AudioDeviceInfo?
    ): Pair<AudioRecord, Int>? {
        val sampleRates = listOf(STUDIO_SAMPLE_RATE, 48000, 16000)
        for (srTry in sampleRates) {
            val minBuf = AudioRecord.getMinBufferSize(
                srTry,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) continue
            val bufBytes = max(minBuf * 2, 8192)
            for (src in preferredSources) {
                val candidate = runCatching {
                    AudioRecord(
                        src,
                        srTry,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufBytes
                    )
                }.getOrNull()
                if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                    if (preferredDevice != null) {
                        runCatching { candidate.setPreferredDevice(preferredDevice) }
                    }
                    return candidate to srTry
                } else {
                    runCatching { candidate?.release() }
                }
            }
        }
        return null
    }

    private fun engageBluetoothScoRouting(audioManager: AudioManager, btInputDevice: AudioDeviceInfo?) {
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val btCommDev = audioManager.availableCommunicationDevices.firstOrNull { dev ->
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                } ?: btInputDevice
                if (btCommDev != null) {
                    audioManager.setCommunicationDevice(btCommDev)
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.startBluetoothSco()
                @Suppress("DEPRECATION")
                audioManager.isBluetoothScoOn = true
            }
        }
    }

    private fun restoreAudioRouting(
        audioManager: AudioManager,
        previousMode: Int,
        previousSpeakerOn: Boolean,
        btScoStarted: Boolean = false
    ) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                if (btScoStarted) {
                    @Suppress("DEPRECATION")
                    audioManager.isBluetoothScoOn = false
                    @Suppress("DEPRECATION")
                    audioManager.stopBluetoothSco()
                }
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = previousSpeakerOn
            }
            audioManager.mode = previousMode
        }
    }

    private fun resampleCubic(input: ShortArray, fromSr: Int, toSr: Int): ShortArray {
        if (fromSr <= 0 || toSr <= 0 || input.isEmpty() || fromSr == toSr) return input
        val outLen = ((input.size.toLong() * toSr) / fromSr).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        val ratio = fromSr.toDouble() / toSr.toDouble()
        val last = input.lastIndex
        for (i in 0 until outLen) {
            val pos = i * ratio
            val i1 = pos.toInt().coerceIn(0, last)
            val t = (pos - i1).coerceIn(0.0, 1.0)
            val y0 = input[(i1 - 1).coerceAtLeast(0)].toDouble()
            val y1 = input[i1].toDouble()
            val y2 = input[(i1 + 1).coerceAtMost(last)].toDouble()
            val y3 = input[(i1 + 2).coerceAtMost(last)].toDouble()
            val c0 = y1
            val c1 = 0.5 * (y2 - y0)
            val c2 = y0 - 2.5 * y1 + 2.0 * y2 - 0.5 * y3
            val c3 = 0.5 * (y3 - y0) + 1.5 * (y1 - y2)
            val s = ((c3 * t + c2) * t + c1) * t + c0
            out[i] = s.toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }

    private fun computeTakeQualityReport(
        mono: ShortArray,
        sampleRate: Int,
        clippedSamples: Int,
        activeMicLabel: String,
        noiseFloorDb: Float?
    ): VocalTakeQualityReport {
        val durMs = (mono.size * 1000L) / sampleRate.coerceAtLeast(1)
        if (mono.isEmpty()) {
            return VocalTakeQualityReport(0, "Perlu Ulang", -60f, -60f, 0f, clippedSamples, durMs, activeMicLabel, "Rekaman kosong. Coba cek mikrofon.")
        }
        var peakAbs = 0
        var sumSq = 0.0
        val winSize = (sampleRate / 20).coerceAtLeast(256) // 50 ms frames for noise-floor percentile
        val frameRmsList = ArrayList<Double>((mono.size / winSize) + 1)
        var i = 0
        while (i < mono.size) {
            val end = min(mono.size, i + winSize)
            var wSq = 0.0
            for (j in i until end) {
                val v = mono[j].toInt()
                val av = abs(v)
                if (av > peakAbs) peakAbs = av
                val nv = v / 32768.0
                sumSq += nv * nv
                wSq += nv * nv
            }
            frameRmsList.add(sqrt(wSq / (end - i).coerceAtLeast(1)))
            i = end
        }
        val peakNorm = (peakAbs / 32768f).coerceAtLeast(1e-5f)
        val rmsNorm = sqrt(sumSq / mono.size.coerceAtLeast(1)).toFloat().coerceAtLeast(1e-5f)
        val peakDb = (20f * log10(peakNorm)).coerceIn(-60f, 0f)
        val rmsDb = (20f * log10(rmsNorm)).coerceIn(-60f, 0f)

        val sorted = frameRmsList.sorted()
        val p15 = sorted.getOrElse((sorted.size * 0.15).toInt().coerceIn(0, sorted.lastIndex)) { 0.002 }
        val p90 = sorted.getOrElse((sorted.size * 0.90).toInt().coerceIn(0, sorted.lastIndex)) { rmsNorm.toDouble() }
        val inferredNoiseDb = noiseFloorDb ?: (20f * log10(p15.coerceAtLeast(1e-5).toFloat())).coerceIn(-65f, -15f)
        val voiceDb = (20f * log10(p90.coerceAtLeast(1e-5).toFloat())).coerceIn(-60f, 0f)
        val snrDb = (voiceDb - inferredNoiseDb).coerceIn(0f, 48f)

        var score = 100
        if (clippedSamples > 30) score -= 28
        else if (clippedSamples > 5) score -= 12
        if (peakDb < -20f) score -= 18
        else if (peakDb > -0.8f) score -= 10
        if (rmsDb < -34f) score -= 14
        if (snrDb < 10f) score -= 22
        else if (snrDb < 16f) score -= 10
        score = score.coerceIn(25, 100)

        val rating = when {
            score >= 82 -> "Sangat Baik"
            score >= 62 -> "Baik"
            else -> "Perlu Ulang"
        }
        val tip = when {
            clippedSamples > 30 -> "Terdeteksi pecah ($clippedSamples sampel). Turunkan Gain Mic atau mundur sedikit."
            snrDb < 12f -> "Bising latar cukup tinggi. Coba Ukur Bising Ruangan atau rekam di tempat lebih tenang."
            peakDb < -18f -> "Volume vokal agak pelan. Naikkan Gain Mic atau bernyanyi lebih dekat ke mikrofon."
            score >= 82 -> "Dinamika bersih & jernih! Siap lanjut ke Koreksi Nada, Campur, dan Poles Akhir."
            else -> "Hasil cukup bagus. Bisa langsung disimpan atau diulang untuk detail lebih maksimal."
        }
        return VocalTakeQualityReport(
            score = score,
            ratingLabel = rating,
            peakDb = peakDb,
            rmsDb = rmsDb,
            estimatedSnrDb = snrDb,
            clippedSamples = clippedSamples,
            durationMs = durMs,
            activeMicLabel = activeMicLabel,
            recommendation = tip
        )
    }

    fun stopRecording() {
        recordingFlag = false
        pausedFlag = false
        stopPreview()
        karaokeJob?.cancel()
        karaokeJob = null
        recordJob?.cancel()
        recordJob = null
    }

    /**
     * Stops active recording and waits until the final DSP polish pass and AudioRecord release
     * finish so saving immediately after Stop never races an empty/partial buffer.
     */
    suspend fun stopRecordingAndAwait() {
        recordingFlag = false
        pausedFlag = false
        stopPreview()
        karaokeJob?.cancel()
        karaokeJob = null
        val job = recordJob
        recordJob = null
        job?.join()
    }

    suspend fun saveCapturedWav(
        context: Context,
        baseName: String
    ): Result<SavedVocalTake> = VocalKaraokeMixer.saveVocalOnly(
        context = context,
        monoVocal = capturedSamples,
        durationMs = capturedDurationMs,
        modeShortLabel = lastMode.shortLabel,
        baseName = baseName
    )

    suspend fun saveCapturedKaraokePair(
        context: Context,
        baseName: String,
        mixSettings: VocalMixSettings
    ): Result<KaraokeSavePairResult> {
        val k = lastKaraoke ?: return Result.failure(
            IllegalStateException("Tidak ada audio karaoke yang dipakai pada rekaman ini.")
        )
        return VocalKaraokeMixer.saveVocalAndKaraokeMix(
            context = context,
            monoVocal = capturedSamples,
            durationMs = capturedDurationMs,
            modeShortLabel = lastMode.shortLabel,
            karaoke = k,
            karaokeStartFrame = lastKaraokeStartFrame,
            mixSettings = mixSettings,
            baseName = baseName
        )
    }
}
