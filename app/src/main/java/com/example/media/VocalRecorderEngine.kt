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
    CLOSE_15CM(
        label = "Jarak 15 cm (Anti Bising)",
        shortLabel = "15 cm",
        description = "Khusus vokal dekat (±15 cm). Memotong suara jauh, angin, dan bising ruangan agar vokal jernih."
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
    IDEAL_15CM("Jarak Ideal ±15 cm"),
    TOO_CLOSE("Terlalu Dekat / Keras")
}

data class VocalRecordTelemetry(
    val isRecording: Boolean = false,
    val durationMs: Long = 0L,
    val rmsDb: Float = -60f,
    val peakLevel: Float = 0f,
    val gateOpen: Boolean = false,
    val noiseSuppressed: Boolean = false,
    val echoSuppressed: Boolean = false,
    val usingHeadset: Boolean = false,
    val karaokeActive: Boolean = false,
    val karaokePositionMs: Long = 0L,
    val karaokeDurationMs: Long = 0L,
    val status: VocalProximityStatus = VocalProximityStatus.STANDBY,
    val waveform: List<Float> = emptyList()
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
 * - Dedicated 15 cm close-mic DSP chain (95 Hz cascaded HPF, proximity noise gate, presence lift)
 * - Optional sample-accurate Karaoke backing track playback via AudioTrack
 * - Dual acoustic echo cancellation (Hardware AEC + software NLMS with double-talk freeze)
 * - Automatic headset vs. speakerphone anti-bleed routing (MODE_IN_COMMUNICATION on speaker,
 *   full hi-fi stereo USAGE_MEDIA on wired/BT/USB headset)
 * - Saves BOTH isolated vocal WAV and studio-aligned Vocal+Karaoke Mix WAV
 */
class VocalRecorderEngine {

    private var recordJob: Job? = null
    private var karaokeJob: Job? = null
    @Volatile private var recordingFlag: Boolean = false
    @Volatile private var gateSensitivity: Float = 0.55f // 0 (halus) .. 1 (ketat)
    @Volatile private var karaokeMonitorVolume: Float = 0.72f // 0 .. 1f

    private var lastMode: VocalRecordMode = VocalRecordMode.CLOSE_15CM
    private var capturedSamples: ShortArray = ShortArray(0)
    private var capturedDurationMs: Long = 0L

    private var lastKaraoke: KaraokeTrackInfo? = null
    private var lastKaraokeStartFrame: Int = 0
    private var lastUsedHeadset: Boolean = false

    fun setGateSensitivity(value: Float) {
        gateSensitivity = value.coerceIn(0f, 1f)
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

    fun clearCapturedTake() {
        capturedSamples = ShortArray(0)
        capturedDurationMs = 0L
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
        onTelemetry: (VocalRecordTelemetry) -> Unit,
        onError: (String) -> Unit
    ) {
        stopRecording()
        lastMode = mode
        lastKaraoke = karaoke
        recordingFlag = true

        val sr = STUDIO_SAMPLE_RATE
        val startFrame = if (karaoke != null) {
            ((karaokeStartMs.coerceAtLeast(0L) * sr) / 1000L).toInt()
                .coerceIn(0, max(0, karaoke.totalFrames - 1))
        } else 0
        lastKaraokeStartFrame = startFrame

        val usingHeadset = isHeadsetOutputConnected(context)
        lastUsedHeadset = usingHeadset
        val speakerKaraokeMode = karaoke != null && !usingHeadset

        val appContext = context.applicationContext
        val karaokeCursor = AtomicInteger(startFrame)

        recordJob = scope.launch(Dispatchers.Default) {
            val minBuf = AudioRecord.getMinBufferSize(
                sr,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                recordingFlag = false
                withContext(Dispatchers.Main) {
                    onError("Perangkat tidak mendukung perekaman audio 44.1 kHz.")
                }
                return@launch
            }
            val bufBytes = max(minBuf * 2, 8192)
            // Always prefer VOICE_COMMUNICATION when recording 15cm OR karaoke so hardware AEC engages!
            val preferredSources = if (mode == VocalRecordMode.CLOSE_15CM || karaoke != null) {
                listOf(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    MediaRecorder.AudioSource.MIC
                )
            } else {
                listOf(MediaRecorder.AudioSource.MIC)
            }

            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val previousAudioMode = audioManager?.mode ?: AudioManager.MODE_NORMAL
            @Suppress("DEPRECATION")
            val previousSpeakerOn = audioManager?.isSpeakerphoneOn ?: false

            // Engage MODE_IN_COMMUNICATION for speaker karaoke anti-bleed so Android DSP runs true AEC
            if (speakerKaraokeMode && audioManager != null) {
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

            var recorder: AudioRecord? = null
            for (src in preferredSources) {
                val candidate = runCatching {
                    AudioRecord(
                        src,
                        sr,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufBytes
                    )
                }.getOrNull()
                if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                    recorder = candidate
                    break
                } else {
                    runCatching { candidate?.release() }
                }
            }

            if (recorder == null) {
                if (speakerKaraokeMode && audioManager != null) {
                    restoreAudioRouting(audioManager, previousAudioMode, previousSpeakerOn)
                }
                recordingFlag = false
                withContext(Dispatchers.Main) {
                    onError("Gagal menginisialisasi mikrofon. Periksa izin mikrofon aplikasi.")
                }
                return@launch
            }

            var ns: NoiseSuppressor? = null
            var aec: AcousticEchoCanceler? = null
            var agc: AutomaticGainControl? = null
            var hwNsActive = false
            var hwAecActive = false
            val sessionId = recorder.audioSessionId

            if (mode == VocalRecordMode.CLOSE_15CM || karaoke != null) {
                runCatching {
                    if (NoiseSuppressor.isAvailable()) {
                        ns = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
                        hwNsActive = ns?.enabled == true
                    }
                }
                runCatching {
                    if (AcousticEchoCanceler.isAvailable()) {
                        aec = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
                        hwAecActive = aec?.enabled == true
                    }
                }
                // Disable AGC so speaker bleed & room noise are NOT boosted during pauses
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
            val waveHistory = ArrayDeque<Float>(64)

            // DSP filter states (cascaded 1-pole high-pass + presence)
            val hpCutoff = if (mode == VocalRecordMode.CLOSE_15CM) 95.0 else 50.0
            val hpAlpha = run {
                val rc = 1.0 / (2.0 * PI * hpCutoff)
                val dt = 1.0 / sr
                (rc / (rc + dt))
            }
            var prevIn1 = 0.0; var hp1 = 0.0
            var prevIn2 = 0.0; var hp2 = 0.0
            var presLp = 0.0
            var gateGain = if (mode == VocalRecordMode.CLOSE_15CM) 0.08 else 1.0
            var gateHoldSamples = 0
            var totalSamples = 0L
            var lastUiMs = 0L
            var uiPeak = 0f

            // Software NLMS echo canceller runs whenever karaoke is playing (stronger on speaker)
            val nlms = if (karaoke != null) {
                EchoCancellerNlms(taps = if (speakerKaraokeMode) 112 else 64, mu = if (speakerKaraokeMode) 0.16 else 0.07)
            } else null

            try {
                recorder.startRecording()
                while (isActive && recordingFlag) {
                    val read = recorder.read(rawBuf, 0, rawBuf.size)
                    if (read <= 0) continue

                    val sens = gateSensitivity
                    val baseOpenThreshold = if (mode == VocalRecordMode.CLOSE_15CM) {
                        0.022 + sens * 0.048
                    } else 0.0
                    val holdLimit = (sr * 0.14).toInt()
                    val kCurFrame = karaokeCursor.get()
                    val kTotal = karaoke?.totalFrames ?: 0
                    val kPcm = karaoke?.pcm

                    var sumSq = 0.0
                    var refBlockSumSq = 0.0
                    for (i in 0 until read) {
                        val rawMic = rawBuf[i] / 32768.0

                        // Fetch aligned karaoke playback reference sample for echo cancellation
                        val refSample = if (kPcm != null && kTotal > 0) {
                            val idx = (kCurFrame - read + i).coerceIn(0, kTotal - 1)
                            val monoRef = ((kPcm[idx * 2].toInt() + kPcm[idx * 2 + 1].toInt()) * 0.5) / 32768.0
                            monoRef * karaokeMonitorVolume.toDouble()
                        } else 0.0
                        refBlockSumSq += refSample * refSample

                        // Stage 0: Adaptive NLMS echo subtraction (eliminates speaker music bleed)
                        val echoCleaned = if (nlms != null && kPcm != null) {
                            val cancelOut = nlms.processSample(
                                micSample = rawMic,
                                rawRefSample = refSample,
                                adaptEnabled = true
                            )
                            // Blend strongly on speakerphone; gentler on headset to preserve pure voice
                            if (speakerKaraokeMode) cancelOut else (rawMic * 0.65 + cancelOut * 0.35)
                        } else {
                            rawMic
                        }

                        // Stage 1: Cascaded high-pass removes low speaker rumble, AC hum & wind
                        hp1 = hpAlpha * (hp1 + echoCleaned - prevIn1)
                        prevIn1 = echoCleaned
                        hp2 = hpAlpha * (hp2 + hp1 - prevIn2)
                        prevIn2 = hp1

                        // Reference-aware dynamic threshold: raise floor slightly during loud speaker music
                        // so residual speaker bleed never opens the vocal gate during singing pauses
                        val refBoost = if (speakerKaraokeMode) abs(refSample) * (0.14 + sens * 0.12) else 0.0
                        val openThreshold = baseOpenThreshold + refBoost
                        val closeThreshold = openThreshold * 0.62

                        val absHp = abs(hp2)
                        val processed = if (mode == VocalRecordMode.CLOSE_15CM || speakerKaraokeMode) {
                            if (absHp >= openThreshold) {
                                gateHoldSamples = holdLimit
                            } else if (absHp >= closeThreshold && gateHoldSamples > 0) {
                                gateHoldSamples = max(gateHoldSamples, holdLimit / 2)
                            }
                            val targetGain = if (gateHoldSamples > 0) {
                                gateHoldSamples--
                                1.0
                            } else {
                                if (speakerKaraokeMode) {
                                    // Extra-tight bleed floor in speaker karaoke mode
                                    (0.035 - sens * 0.025).coerceAtLeast(0.008)
                                } else {
                                    (0.08 - sens * 0.06).coerceAtLeast(0.015)
                                }
                            }
                            val coeff = if (targetGain > gateGain) 0.065 else 0.0028
                            gateGain += coeff * (targetGain - gateGain)

                            // Gentle vocal presence lift (~2.6 kHz high-shelf)
                            presLp += 0.24 * (hp2 - presLp)
                            val presence = hp2 + (hp2 - presLp) * 0.30
                            presence * gateGain * 1.18
                        } else {
                            hp2 * 1.05
                        }

                        val limited = AudioPcmDecoder.softLimit(processed)
                        val limNorm = abs(limited.toInt()) / 32768f
                        if (limNorm > uiPeak) uiPeak = limNorm
                        sumSq += (limited / 32768.0) * (limited / 32768.0)

                        pcmOut.write(limited.toInt() and 0xFF)
                        pcmOut.write((limited.toInt() shr 8) and 0xFF)
                    }

                    totalSamples += read
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastUiMs >= 65L) {
                        lastUiMs = now
                        val rms = sqrt(sumSq / read.coerceAtLeast(1)).toFloat()
                        val refRms = sqrt(refBlockSumSq / read.coerceAtLeast(1)).toFloat()
                        val db = if (rms > 1e-5f) (20f * log10(rms)).coerceIn(-60f, 0f) else -60f
                        val isOpen = (mode != VocalRecordMode.CLOSE_15CM && !speakerKaraokeMode) || gateGain > 0.35

                        val status = when {
                            uiPeak > 0.88f -> VocalProximityStatus.TOO_CLOSE
                            (mode == VocalRecordMode.CLOSE_15CM || speakerKaraokeMode) && (!isOpen || db < -30f) ->
                                VocalProximityStatus.TOO_FAR
                            mode == VocalRecordMode.CLOSE_15CM -> VocalProximityStatus.IDEAL_15CM
                            db < -42f -> VocalProximityStatus.TOO_FAR
                            else -> VocalProximityStatus.IDEAL_15CM
                        }

                        if (waveHistory.size >= 48) waveHistory.removeFirst()
                        waveHistory.addLast(uiPeak.coerceIn(0.04f, 1f))
                        val snapWave = waveHistory.toList()
                        val peakCopy = uiPeak
                        uiPeak = 0f
                        val durMs = (totalSamples * 1000L) / sr
                        val kPosMs = if (karaoke != null) (karaokeCursor.get().toLong() * 1000L) / sr else 0L

                        onTelemetry(
                            VocalRecordTelemetry(
                                isRecording = true,
                                durationMs = durMs,
                                rmsDb = db,
                                peakLevel = peakCopy,
                                gateOpen = isOpen,
                                noiseSuppressed = hwNsActive || mode == VocalRecordMode.CLOSE_15CM,
                                echoSuppressed = karaoke != null && (hwAecActive || refRms > 0.01f),
                                usingHeadset = usingHeadset,
                                karaokeActive = karaoke != null,
                                karaokePositionMs = kPosMs,
                                karaokeDurationMs = karaoke?.durationMs ?: 0L,
                                status = status,
                                waveform = snapWave
                            )
                        )
                    }
                }
            } finally {
                recordingFlag = false
                karaokeJob?.cancel()
                karaokeJob = null
                val bytes = pcmOut.toByteArray()
                if (bytes.size >= 200) {
                    val frameCount = bytes.size / 2
                    val mono = ShortArray(frameCount)
                    ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(mono)
                    capturedSamples = mono
                    capturedDurationMs = (frameCount * 1000L) / sr
                }
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                runCatching { ns?.release() }
                runCatching { aec?.release() }
                runCatching { agc?.release() }
                if (speakerKaraokeMode && audioManager != null) {
                    restoreAudioRouting(audioManager, previousAudioMode, previousSpeakerOn)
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
                val count = min(chunkFrames, total - posFrame)
                val vol = karaokeMonitorVolume
                val srcBase = posFrame * 2
                for (i in 0 until count * 2) {
                    val s = (karaoke.pcm[srcBase + i] * vol).toInt().coerceIn(-32768, 32767)
                    chunk[i] = s.toShort()
                }
                val written = track.write(chunk, 0, count * 2)
                if (written <= 0) break
                posFrame += count
                cursor.set(posFrame)
            }
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    private fun restoreAudioRouting(
        audioManager: AudioManager,
        previousMode: Int,
        previousSpeakerOn: Boolean
    ) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = previousSpeakerOn
            }
            audioManager.mode = previousMode
        }
    }

    fun stopRecording() {
        recordingFlag = false
        karaokeJob?.cancel()
        karaokeJob = null
        recordJob?.cancel()
        recordJob = null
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
