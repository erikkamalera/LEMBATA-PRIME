package com.example.media

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Decoded 44.1 kHz stereo karaoke backing track held in memory for sample-accurate
 * synchronized playback, acoustic echo cancellation reference, and studio mixing.
 */
data class KaraokeTrackInfo(
    val uri: String,
    val title: String,
    val durationMs: Long,
    /** Interleaved stereo 16-bit PCM (L, R, L, R...) at STUDIO_SAMPLE_RATE */
    val pcm: ShortArray,
    val waveform: FloatArray
) {
    val totalFrames: Int get() = pcm.size / 2
}

data class VocalMixSettings(
    val vocalGain: Float = 1.15f,       // 0f .. 2f
    val musicGain: Float = 0.80f,       // 0f .. 1.5f
    val vocalOffsetMs: Int = -55        // -250 .. +250 ms latency alignment
)

data class KaraokeSavePairResult(
    val vocalTake: SavedVocalTake,
    val mixTake: SavedVocalTake
)

/**
 * Detects whether a wired headset, headphones, USB headset, or Bluetooth audio output
 * is currently active so we can automatically choose Hi-Fi headphone monitoring vs.
 * aggressive speakerphone anti-bleed echo cancellation.
 */
fun isHeadsetOutputConnected(context: Context): Boolean {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
    val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    return outputs.any { dev ->
        when (dev.type) {
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_USB_HEADSET -> true
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                } else {
                    false
                }
            }
        }
    }
}

/**
 * Lightweight real-time Normalized Least Mean Squares (NLMS) adaptive echo canceller
 * with double-talk freeze protection.
 *
 * Because the karaoke backing track is played directly from decoded 44.1 kHz PCM inside
 * our recorder engine, we feed the exact mono playback reference signal into this filter
 * to subtract residual speaker-to-mic acoustic bleed that escapes hardware AEC — while
 * freezing filter adaptation during loud close-mic vocal bursts so the singer's voice
 * stays natural and untouched.
 */
class EchoCancellerNlms(
    private val taps: Int = 96,
    private val mu: Double = 0.14
) {
    private val refRing = DoubleArray(taps)
    private val weights = DoubleArray(taps)
    private var ringIdx = 0
    private var refPowerSmooth = 1e-4

    // Delay line (in samples) to handle small speaker-to-mic acoustic path latency
    private val delayBuf = DoubleArray(2048)
    private var delayIdx = 0
    private val delaySamples = 960 // ~21.8 ms @ 44.1 kHz speaker-to-mic acoustic path offset

    fun reset() {
        refRing.fill(0.0)
        weights.fill(0.0)
        delayBuf.fill(0.0)
        ringIdx = 0
        delayIdx = 0
        refPowerSmooth = 1e-4
    }

    /**
     * Processes one microphone sample against the corresponding karaoke reference sample.
     * Returns the echo-cancelled microphone sample and updates adaptive weights only when
     * double-talk is not dominating.
     */
    fun processSample(micSample: Double, rawRefSample: Double, adaptEnabled: Boolean): Double {
        // Read delayed reference (~21.8 ms behind) and store new sample
        val readIdx = (delayIdx - delaySamples + delayBuf.size) % delayBuf.size
        val delayedRef = delayBuf[readIdx]
        delayBuf[delayIdx] = rawRefSample
        delayIdx = (delayIdx + 1) % delayBuf.size

        // Push delayed reference into NLMS ring buffer
        refRing[ringIdx] = delayedRef

        // Compute echo estimate y = w^T * x and signal energy ||x||^2
        var echoEst = 0.0
        var norm = 1e-4
        var idx = ringIdx
        for (k in 0 until taps) {
            val x = refRing[idx]
            echoEst += weights[k] * x
            norm += x * x
            idx--
            if (idx < 0) idx = taps - 1
        }

        val err = micSample - echoEst
        val refInstPower = norm / taps
        refPowerSmooth = 0.992 * refPowerSmooth + 0.008 * refInstPower

        // Double-talk detector: pause adaptation when mic energy far exceeds expected bleed
        // so singing voice never corrupts the echo filter weights.
        val isRefAudible = refPowerSmooth > 2e-5
        val doubleTalk = abs(micSample) > max(0.08, kotlin.math.sqrt(refPowerSmooth) * 2.4)

        if (adaptEnabled && isRefAudible && !doubleTalk) {
            val step = (mu * err) / (norm + 0.015)
            idx = ringIdx
            for (k in 0 until taps) {
                weights[k] = (weights[k] + step * refRing[idx]).coerceIn(-1.25, 1.25)
                idx--
                if (idx < 0) idx = taps - 1
            }
        }

        ringIdx = (ringIdx + 1) % taps
        return err
    }
}

/**
 * Exports either the isolated vocal WAV alone or BOTH:
 * 1) Pure isolated vocal WAV (`<name>_Vokal.wav`)
 * 2) Studio-aligned karaoke mixed WAV (`<name>_Mix_Karaoke.wav`)
 */
object VocalKaraokeMixer {

    suspend fun saveVocalOnly(
        context: Context,
        monoVocal: ShortArray,
        durationMs: Long,
        modeShortLabel: String,
        baseName: String
    ): Result<SavedVocalTake> = withContext(Dispatchers.IO) {
        try {
            if (monoVocal.size < 100) {
                return@withContext Result.failure(IllegalStateException("Belum ada rekaman vokal untuk disimpan."))
            }
            val safeBase = sanitizeTakeName(baseName)
            val fileName = "${safeBase}_Vokal.wav"
            val stereo = monoToCenteredStereo(monoVocal)
            AudioPcmDecoder.saveStereoWav(
                context = context,
                pcmInterleaved = stereo,
                totalFrames = monoVocal.size,
                fileName = fileName,
                subFolder = "LEMBATA_VOCALS",
                artist = "LEMBATA PRIME Audio Studio",
                album = "LEMBATA VOCALS"
            ).map { (uri, savedName) ->
                SavedVocalTake(
                    uri = uri,
                    fileName = savedName,
                    durationMs = durationMs,
                    modeLabel = modeShortLabel,
                    kind = "VOCAL"
                )
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun saveVocalAndKaraokeMix(
        context: Context,
        monoVocal: ShortArray,
        durationMs: Long,
        modeShortLabel: String,
        karaoke: KaraokeTrackInfo,
        karaokeStartFrame: Int,
        mixSettings: VocalMixSettings,
        baseName: String
    ): Result<KaraokeSavePairResult> = withContext(Dispatchers.IO) {
        try {
            if (monoVocal.size < 100) {
                return@withContext Result.failure(IllegalStateException("Belum ada rekaman vokal untuk disimpan."))
            }
            val safeBase = sanitizeTakeName(baseName)

            // 1. Save pure isolated vocal stem
            val vocalFileName = "${safeBase}_Vokal.wav"
            val vocalStereo = monoToCenteredStereo(monoVocal)
            val vocalSaved = AudioPcmDecoder.saveStereoWav(
                context = context,
                pcmInterleaved = vocalStereo,
                totalFrames = monoVocal.size,
                fileName = vocalFileName,
                subFolder = "LEMBATA_VOCALS",
                artist = "LEMBATA PRIME Audio Studio",
                album = "LEMBATA VOCALS"
            ).getOrThrow()

            // 2. Render aligned studio mix (karaoke backing + close-mic vocal)
            val mixFrames = monoVocal.size
            val mixStereo = ShortArray(mixFrames * 2)
            val vGain = mixSettings.vocalGain.coerceIn(0f, 2f).toDouble()
            val mGain = mixSettings.musicGain.coerceIn(0f, 1.5f).toDouble()
            val offsetFrames = ((mixSettings.vocalOffsetMs.toLong() * STUDIO_SAMPLE_RATE) / 1000L).toInt()
            val kTotal = karaoke.totalFrames
            val kStart = karaokeStartFrame.coerceIn(0, max(0, kTotal - 1))

            // Gentle vocal low-shelf/warmth + soft fade-in/out to prevent clicks
            val fadeFrames = min(mixFrames / 10, (STUDIO_SAMPLE_RATE * 0.04).toInt())
            var prevL = 0.0
            for (i in 0 until mixFrames) {
                val env = when {
                    i < fadeFrames -> i.toDouble() / fadeFrames.coerceAtLeast(1)
                    i > mixFrames - fadeFrames -> (mixFrames - i).toDouble() / fadeFrames.coerceAtLeast(1)
                    else -> 1.0
                }

                // Read latency-compensated vocal sample
                val vIdx = i - offsetFrames
                val rawV = if (vIdx in monoVocal.indices) (monoVocal[vIdx] / 32768.0) * vGain * env else 0.0
                // Slight de-harsh smoothing for cohesive blend with music
                val smoothV = rawV * 0.92 + prevL * 0.08
                prevL = rawV

                // Read aligned stereo karaoke sample
                val kIdx = kStart + i
                val kL: Double
                val kR: Double
                if (kIdx in 0 until kTotal) {
                    kL = (karaoke.pcm[kIdx * 2] / 32768.0) * mGain * env
                    kR = (karaoke.pcm[kIdx * 2 + 1] / 32768.0) * mGain * env
                } else {
                    kL = 0.0
                    kR = 0.0
                }

                // Subtle stereo mastering glue via soft limiter
                mixStereo[i * 2] = AudioPcmDecoder.softLimit((kL + smoothV) * 0.96)
                mixStereo[i * 2 + 1] = AudioPcmDecoder.softLimit((kR + smoothV) * 0.96)
            }

            val mixFileName = "${safeBase}_Mix_Karaoke.wav"
            val mixSaved = AudioPcmDecoder.saveStereoWav(
                context = context,
                pcmInterleaved = mixStereo,
                totalFrames = mixFrames,
                fileName = mixFileName,
                subFolder = "LEMBATA_VOCALS",
                artist = "LEMBATA PRIME Audio Studio",
                album = "LEMBATA KARAOKE MIX"
            ).getOrThrow()

            Result.success(
                KaraokeSavePairResult(
                    vocalTake = SavedVocalTake(
                        uri = vocalSaved.first,
                        fileName = vocalSaved.second,
                        durationMs = durationMs,
                        modeLabel = modeShortLabel,
                        kind = "VOCAL"
                    ),
                    mixTake = SavedVocalTake(
                        uri = mixSaved.first,
                        fileName = mixSaved.second,
                        durationMs = durationMs,
                        modeLabel = "$modeShortLabel + Musik",
                        kind = "MIX"
                    )
                )
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun sanitizeTakeName(raw: String): String {
        val trimmed = raw.trim()
            .removeSuffix(".wav")
            .removeSuffix(".WAV")
            .ifBlank { "Vokal_${System.currentTimeMillis() % 10000}" }
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return trimmed.take(40)
    }

    private fun monoToCenteredStereo(mono: ShortArray): ShortArray {
        val stereo = ShortArray(mono.size * 2)
        for (i in mono.indices) {
            val s = mono[i]
            stereo[i * 2] = s
            stereo[i * 2 + 1] = s
        }
        return stereo
    }
}
