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
        label = "Jarak 1 m (Vokal Besar & Jelas)",
        shortLabel = "1 m",
        description = "Khusus vokal jarak ±1 meter. Dilengkapi auto-leveler (+12 dB), peredam bising halus, dan penguat kejernihan agar suara besar & jelas."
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
 * - Dedicated 1 m far-field vocal DSP chain (80 Hz cascaded HPF, gentle gate, AGC + soft auto-leveler, presence lift, auto-normalization)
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
    @Volatile private var gateSensitivity: Float = 0.42f // 0 (sensitif/jauh) .. 1 (ketat)
    @Volatile private var karaokeMonitorVolume: Float = 0.72f // 0 .. 1f

    private var lastMode: VocalRecordMode = VocalRecordMode.FAR_1M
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
            // Use VOICE_COMMUNICATION for speaker karaoke anti-bleed; prefer MIC/VOICE_RECOGNITION for lush loud 1 m capture
            val preferredSources = when {
                speakerKaraokeMode -> listOf(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    MediaRecorder.AudioSource.MIC
                )
                mode == VocalRecordMode.FAR_1M -> listOf(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    MediaRecorder.AudioSource.MIC,
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION
                )
                else -> listOf(MediaRecorder.AudioSource.MIC)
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

            if (mode == VocalRecordMode.FAR_1M || karaoke != null) {
                runCatching {
                    if (NoiseSuppressor.isAvailable()) {
                        ns = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
                        hwNsActive = ns?.enabled == true
                    }
                }
                if (speakerKaraokeMode || karaoke != null) {
                    runCatching {
                        if (AcousticEchoCanceler.isAvailable()) {
                            aec = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
                            hwAecActive = aec?.enabled == true
                        }
                    }
                }
                // Engage hardware AGC for 1 m far-field loudness unless speaker karaoke bleed needs tight suppression
                runCatching {
                    if (AutomaticGainControl.isAvailable()) {
                        agc = AutomaticGainControl.create(sessionId)?.apply {
                            enabled = (mode == VocalRecordMode.FAR_1M && !speakerKaraokeMode)
                        }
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

            // DSP filter states (cascaded 1-pole high-pass + presence + far-field auto-leveler)
            val hpCutoff = if (mode == VocalRecordMode.FAR_1M) 80.0 else 50.0
            val hpAlpha = run {
                val rc = 1.0 / (2.0 * PI * hpCutoff)
                val dt = 1.0 / sr
                (rc / (rc + dt))
            }
            var prevIn1 = 0.0; var hp1 = 0.0
            var prevIn2 = 0.0; var hp2 = 0.0
            var presLp = 0.0
            var warmthLp = 0.0
            var gateGain = if (mode == VocalRecordMode.FAR_1M) 0.18 else 1.0
            var gateHoldSamples = 0
            var voiceEnv = 0.02
            var autoGain = if (mode == VocalRecordMode.FAR_1M) 2.2 else 1.15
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
                    // Far-field 1 m tuned gate: opens easily for singing/speaking at 1 m while still suppressing room hiss
                    val baseOpenThreshold = if (mode == VocalRecordMode.FAR_1M) {
                        0.005 + sens * 0.017
                    } else 0.0
                    val holdLimit = (sr * 0.28).toInt()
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

                        // Reference-aware dynamic threshold: raise floor modestly during loud speaker music
                        val refBoost = if (speakerKaraokeMode) abs(refSample) * (0.09 + sens * 0.09) else 0.0
                        val openThreshold = baseOpenThreshold + refBoost
                        val closeThreshold = openThreshold * 0.55

                        val absHp = abs(hp2)
                        val processed = if (mode == VocalRecordMode.FAR_1M || speakerKaraokeMode) {
                            if (absHp >= openThreshold) {
                                gateHoldSamples = holdLimit
                            } else if (absHp >= closeThreshold && gateHoldSamples > 0) {
                                gateHoldSamples = max(gateHoldSamples, holdLimit / 2)
                            }
                            val gateOpenNow = gateHoldSamples > 0
                            val targetGain = if (gateOpenNow) {
                                gateHoldSamples--
                                1.0
                            } else {
                                if (speakerKaraokeMode) {
                                    (0.055 - sens * 0.035).coerceAtLeast(0.015)
                                } else {
                                    (0.16 - sens * 0.10).coerceAtLeast(0.04)
                                }
                            }
                            val coeff = if (targetGain > gateGain) 0.08 else 0.0022
                            gateGain += coeff * (targetGain - gateGain)

                            // Far-field RMS-aware auto-leveler & soft compressor (makes 1 m vocals big, loud & consistent)
                            if (gateOpenNow) {
                                val envCoeff = if (absHp > voiceEnv) 0.012 else 0.00045
                                voiceEnv += envCoeff * (absHp - voiceEnv)
                                val desiredGain = (0.26 / max(voiceEnv, 0.038)).coerceIn(1.35, 5.2)
                                val gCoeff = if (desiredGain < autoGain) 0.015 else 0.0018
                                autoGain += gCoeff * (desiredGain - autoGain)
                            } else {
                                // Smoothly drift down slightly during silence so room hiss doesn't pump
                                autoGain += 0.00025 * (2.0 - autoGain)
                            }

                            // Subtle low-mid body warmth (~250 Hz) + vocal clarity presence (~2.8 kHz)
                            warmthLp += 0.038 * (hp2 - warmthLp)
                            presLp += 0.27 * (hp2 - presLp)
                            val shaped = hp2 + warmthLp * 0.18 + (hp2 - presLp) * 0.42
                            // Soft knee compression before final limiter
                            val leveled = shaped * autoGain * gateGain
                            val absL = abs(leveled)
                            if (absL > 0.58) {
                                val sign = if (leveled >= 0.0) 1.0 else -1.0
                                sign * (0.58 + (absL - 0.58) * 0.34)
                            } else leveled
                        } else {
                            hp2 * 1.45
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
                        val isOpen = (mode != VocalRecordMode.FAR_1M && !speakerKaraokeMode) || gateGain > 0.35

                        val status = when {
                            uiPeak > 0.92f -> VocalProximityStatus.TOO_CLOSE
                            (mode == VocalRecordMode.FAR_1M || speakerKaraokeMode) && (!isOpen || db < -40f) ->
                                VocalProximityStatus.TOO_FAR
                            mode == VocalRecordMode.FAR_1M -> VocalProximityStatus.IDEAL_1M
                            db < -46f -> VocalProximityStatus.TOO_FAR
                            else -> VocalProximityStatus.IDEAL_1M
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
                                noiseSuppressed = hwNsActive || mode == VocalRecordMode.FAR_1M,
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
                    // Guarantee loud, clear 1 m vocal playback via safe peak normalization (up to +14 dB)
                    var maxAbs = 0
                    for (s in mono) {
                        val a = abs(s.toInt())
                        if (a > maxAbs) maxAbs = a
                    }
                    if (maxAbs in 600 until 23500) {
                        val normGain = (27500.0 / maxAbs.toDouble()).coerceIn(1.0, 5.0)
                        for (i in mono.indices) {
                            mono[i] = AudioPcmDecoder.softLimit((mono[i] / 32768.0) * normGain)
                        }
                    }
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
