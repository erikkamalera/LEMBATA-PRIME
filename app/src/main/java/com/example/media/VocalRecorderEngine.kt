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
        description = "Khusus vokal ≤1 meter. HPF 130 Hz anti-angin, LPF 9.2 kHz anti-desis, noise gate vokal pintar & tanpa AGC yang memompa suara jauh."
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
 * - Dedicated 1 m far-field vocal DSP chain (3-stage 130 Hz HPF, 9.2 kHz LPF, 110 Hz wind-burst detector, hardware AGC disabled, vocal-band proximity gate, bounded leveler, 2.6x capped normalization)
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
    @Volatile private var gateSensitivity: Float = 0.62f // 0 (sensitif/jauh) .. 1 (ketat ≤1m)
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
            // Prefer VOICE_COMMUNICATION or MIC (avoid VOICE_RECOGNITION which disables noise reduction & boosts distant sounds)
            val preferredSources = when {
                speakerKaraokeMode -> listOf(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    MediaRecorder.AudioSource.MIC
                )
                mode == VocalRecordMode.FAR_1M -> listOf(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    MediaRecorder.AudioSource.MIC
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
                // Keep hardware AGC DISABLED in 1 m mode: hardware AGC pumps up wind, AC hiss & distant >1m sounds!
                // Our vocal-band proximity gate + bounded leveler handles loudness cleanly without boosting noise.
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

            // Studio-tight 1 m proximity DSP filter coefficients:
            // - 3-stage cascaded HPF @ 130 Hz (kills wind turbulence, breath pops, AC/fan rumble & floor vibrations)
            // - 1-pole LPF @ 9.2 kHz (rolls off white hiss, wind rush & mic self-noise above vocal air)
            // - Vocal formant detector band-pass (220 Hz..3.2 kHz) so wind/distant rumble NEVER opens the gate!
            val hpCutoff = if (mode == VocalRecordMode.FAR_1M) 130.0 else 65.0
            val hpAlpha = (1.0 / (1.0 + (2.0 * PI * hpCutoff / sr))).coerceIn(0.90, 0.999)
            val rumbleLpAlpha = (2.0 * PI * 110.0 / sr).coerceIn(0.005, 0.08)
            val lpAlpha = (2.0 * PI * 9200.0 / sr).coerceIn(0.10, 0.88)
            val bandLoAlpha = (2.0 * PI * 220.0 / sr).coerceIn(0.01, 0.35)
            val bandHiAlpha = (2.0 * PI * 3200.0 / sr).coerceIn(0.05, 0.70)
            val presLoAlpha = (2.0 * PI * 1900.0 / sr).coerceIn(0.05, 0.65)
            val presHiAlpha = (2.0 * PI * 4200.0 / sr).coerceIn(0.08, 0.78)
            val deEssAlpha = (2.0 * PI * 6000.0 / sr).coerceIn(0.12, 0.85)

            var prevIn1 = 0.0; var hp1 = 0.0
            var prevIn2 = 0.0; var hp2 = 0.0
            var prevIn3 = 0.0; var hp3 = 0.0
            var rumbleLp = 0.0
            var lpHiss = 0.0
            var bandLo = 0.0; var bandHi = 0.0
            var presLo = 0.0; var presHi = 0.0
            var warmthLp = 0.0
            var deEssLp = 0.0

            // Adaptive room noise-floor estimator & vocal proximity gate state
            var noiseFloor = 0.008
            var vocalBandEnv = 0.0
            var rumbleEnv = 0.0
            var gateGain = if (mode == VocalRecordMode.FAR_1M) 0.025 else 1.0
            var gateHoldSamples = 0
            var voiceEnv = 0.05
            var autoGain = if (mode == VocalRecordMode.FAR_1M) 1.35 else 1.1
            var totalSamples = 0L
            var lastUiMs = 0L
            var uiPeak = 0f
            var readErrCount = 0

            // Software NLMS echo canceller runs whenever karaoke is playing (stronger on speaker)
            val nlms = if (karaoke != null) {
                EchoCancellerNlms(taps = if (speakerKaraokeMode) 112 else 64, mu = if (speakerKaraokeMode) 0.16 else 0.07)
            } else null

            try {
                recorder.startRecording()
                while (isActive && recordingFlag) {
                    val read = recorder.read(rawBuf, 0, rawBuf.size)
                    if (read < 0) {
                        readErrCount++
                        if (readErrCount > 8) break
                        continue
                    }
                    if (read == 0) continue
                    readErrCount = 0

                    val sens = gateSensitivity
                    // Tight 1 m proximity floor: ignores faint sounds > 1 m while cleanly catching singing/speaking at <= 1 m
                    val baseMinThresh = if (mode == VocalRecordMode.FAR_1M) {
                        0.020 + sens * 0.038
                    } else 0.0
                    val holdLimit = (sr * 0.18).toInt()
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
                            if (speakerKaraokeMode) cancelOut else (rawMic * 0.65 + cancelOut * 0.35)
                        } else {
                            rawMic
                        }

                        // Stage 1: 3-stage cascaded HPF removes wind, breath rumble, fan/AC hum
                        hp1 = hpAlpha * (hp1 + echoCleaned - prevIn1); prevIn1 = echoCleaned
                        hp2 = hpAlpha * (hp2 + hp1 - prevIn2); prevIn2 = hp1
                        hp3 = hpAlpha * (hp3 + hp2 - prevIn3); prevIn3 = hp2

                        // Measure true low-frequency wind/rumble energy (< 110 Hz LPF) with zero phase-cancellation artifact
                        rumbleLp += rumbleLpAlpha * (echoCleaned - rumbleLp)
                        val rumbleInst = abs(rumbleLp)
                        rumbleEnv += (rumbleInst - rumbleEnv) * (if (rumbleInst > rumbleEnv) 0.025 else 0.002)

                        // Stage 2: Gentle 9.2 kHz LPF rolls off wind rush & mic self-noise hiss
                        lpHiss += lpAlpha * (hp3 - lpHiss)
                        val clean = if (mode == VocalRecordMode.FAR_1M) lpHiss else hp3

                        // Stage 3: Vocal-formant band detector (220 Hz - 3.2 kHz)
                        bandLo += bandLoAlpha * (clean - bandLo)
                        bandHi += bandHiAlpha * (clean - bandHi)
                        val vocalBandSample = abs(bandHi - bandLo)
                        vocalBandEnv += (vocalBandSample - vocalBandEnv) * (if (vocalBandSample > vocalBandEnv) 0.06 else 0.0035)

                        // Track ambient room noise floor slowly during low-energy moments only
                        if (vocalBandEnv < max(noiseFloor * 1.65, baseMinThresh * 0.95)) {
                            noiseFloor += 0.00035 * (vocalBandEnv - noiseFloor)
                            noiseFloor = noiseFloor.coerceIn(0.003, 0.045)
                        }

                        // Reference-aware dynamic threshold + noise-floor margin (never opens on hiss or distant >1m sound)
                        val refBoost = if (speakerKaraokeMode) abs(refSample) * (0.12 + sens * 0.12) else 0.0
                        val noiseMargin = noiseFloor * (2.6 + sens * 1.4)
                        val openThreshold = max(baseMinThresh, noiseMargin) + refBoost
                        val closeThreshold = openThreshold * 0.62

                        // Reject wind bursts where low rumble dominates vocal formant energy
                        val isWindBurst = rumbleEnv > vocalBandEnv * 1.35 && rumbleEnv > 0.03

                        val processed = if (mode == VocalRecordMode.FAR_1M || speakerKaraokeMode) {
                            if (vocalBandEnv >= openThreshold && !isWindBurst) {
                                gateHoldSamples = holdLimit
                            } else if (vocalBandEnv >= closeThreshold && gateHoldSamples > 0 && !isWindBurst) {
                                gateHoldSamples = max(gateHoldSamples, holdLimit / 3)
                            }
                            val gateOpenNow = gateHoldSamples > 0
                            val targetGain = if (gateOpenNow) {
                                gateHoldSamples--
                                1.0
                            } else {
                                // Deep attenuation (-28 to -36 dB) kills distant >1m noise & room hiss cleanly
                                if (speakerKaraokeMode) {
                                    (0.025 - sens * 0.015).coerceAtLeast(0.008)
                                } else {
                                    (0.038 - sens * 0.022).coerceAtLeast(0.012)
                                }
                            }
                            val coeff = if (targetGain > gateGain) 0.11 else 0.0042
                            gateGain += coeff * (targetGain - gateGain)

                            // Bounded leveler: boosts ONLY genuine close/1m voice, NEVER pumps quiet noise
                            if (gateOpenNow && vocalBandEnv > openThreshold * 0.85) {
                                val envCoeff = if (vocalBandEnv > voiceEnv) 0.015 else 0.0007
                                voiceEnv += envCoeff * (vocalBandEnv - voiceEnv)
                                val desiredGain = (0.24 / max(voiceEnv, 0.068)).coerceIn(1.0, 2.85)
                                val gCoeff = if (desiredGain < autoGain) 0.022 else 0.0022
                                autoGain += gCoeff * (desiredGain - autoGain)
                            } else {
                                // Gently return gain toward unity (1.0x) during silence so noise is NEVER amplified!
                                autoGain += 0.0008 * (1.0 - autoGain)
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
                        } else {
                            clean * 1.25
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
                    // Clean post-capture noise polish & bounded normalization (never amplifies noise floor aggressively!)
                    if (mode == VocalRecordMode.FAR_1M) {
                        var activeSum = 0.0
                        var activeCnt = 0
                        for (s in mono) {
                            val a = abs(s.toInt())
                            if (a > 2400) {
                                activeSum += a.toDouble()
                                activeCnt++
                            }
                        }
                        if (activeCnt > sr / 10) {
                            val maxAbs = mono.maxOfOrNull { abs(it.toInt()) } ?: 0
                            // Cap boost strictly at 2.6x (+8.3 dB) so quiet room hiss never roars up!
                            if (maxAbs in 1800 until 24500) {
                                val normGain = (26800.0 / maxAbs.toDouble()).coerceIn(1.0, 2.6)
                                for (i in mono.indices) {
                                    mono[i] = AudioPcmDecoder.softLimit((mono[i] / 32768.0) * normGain)
                                }
                            }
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
