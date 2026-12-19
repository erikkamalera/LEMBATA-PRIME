package com.example.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class SeparationMode(val label: String, val desc: String) {
    STUDIO_BALANCED(
        "Studio Seimbang",
        "Vokal jernih alami, instrumen stereo utuh & bass tetap nendang"
    ),
    VOCAL_FOCUS(
        "Fokus Vokal",
        "Isolasi vokal lebih ketat untuk acapella, cover, atau remix"
    ),
    KARAOKE_PRO(
        "Karaoke Pro",
        "Redam vokal tengah maksimal untuk bernyanyi dengan musik stereo"
    )
}

data class SeparationResult(
    val sourceTitle: String,
    val sourceUri: String,
    val durationMs: Long,
    val mode: SeparationMode,
    val isStereoSource: Boolean,
    val vocalUri: String,
    val vocalFileName: String,
    val instrumentalUri: String,
    val instrumentalFileName: String,
    val originalPcm: ShortArray,
    val vocalPcm: ShortArray,
    val instrumentalPcm: ShortArray,
    val totalFrames: Int,
    val vocalWaveform: FloatArray,
    val instrumentalWaveform: FloatArray
) {
    override fun equals(other: Any?): Boolean = other is SeparationResult && vocalUri == other.vocalUri && instrumentalUri == other.instrumentalUri
    override fun hashCode(): Int = vocalUri.hashCode() * 31 + instrumentalUri.hashCode()
}

/**
 * High-quality on-device Vocal / Instrumental Separator using stereo Mid/Side decomposition,
 * 4th-order Butterworth crossover biquads (170 Hz sub-bass / 4.6 kHz air), and adaptive
 * center-coherence soft-masking with peak normalization (-1 dBFS) and dual WAV export.
 */
object VocalSeparatorEngine {

    private class Biquad(
        var b0: Double = 1.0,
        var b1: Double = 0.0,
        var b2: Double = 0.0,
        var a1: Double = 0.0,
        var a2: Double = 0.0
    ) {
        private var z1 = 0.0
        private var z2 = 0.0

        fun process(x: Double): Double {
            val out = b0 * x + z1
            z1 = b1 * x - a1 * out + z2
            z2 = b2 * x - a2 * out
            return out
        }

        companion object {
            fun lowPass(freq: Double, sr: Double, q: Double = 0.7071): Biquad {
                val w0 = 2.0 * PI * freq / sr
                val cw = cos(w0)
                val sw = sin(w0)
                val alpha = sw / (2.0 * q)
                val a0 = 1.0 + alpha
                return Biquad(
                    b0 = ((1.0 - cw) / 2.0) / a0,
                    b1 = (1.0 - cw) / a0,
                    b2 = ((1.0 - cw) / 2.0) / a0,
                    a1 = (-2.0 * cw) / a0,
                    a2 = (1.0 - alpha) / a0
                )
            }

            fun highPass(freq: Double, sr: Double, q: Double = 0.7071): Biquad {
                val w0 = 2.0 * PI * freq / sr
                val cw = cos(w0)
                val sw = sin(w0)
                val alpha = sw / (2.0 * q)
                val a0 = 1.0 + alpha
                return Biquad(
                    b0 = ((1.0 + cw) / 2.0) / a0,
                    b1 = (-(1.0 + cw)) / a0,
                    b2 = ((1.0 + cw) / 2.0) / a0,
                    a1 = (-2.0 * cw) / a0,
                    a2 = (1.0 - alpha) / a0
                )
            }

            fun peaking(freq: Double, sr: Double, gainDb: Double, q: Double = 1.1): Biquad {
                val a = Math.pow(10.0, gainDb / 40.0)
                val w0 = 2.0 * PI * freq / sr
                val cw = cos(w0)
                val sw = sin(w0)
                val alpha = sw / (2.0 * q)
                val a0 = 1.0 + alpha / a
                return Biquad(
                    b0 = (1.0 + alpha * a) / a0,
                    b1 = (-2.0 * cw) / a0,
                    b2 = (1.0 - alpha * a) / a0,
                    a1 = (-2.0 * cw) / a0,
                    a2 = (1.0 - alpha / a) / a0
                )
            }
        }
    }

    suspend fun separate(
        context: Context,
        uriString: String,
        title: String,
        mode: SeparationMode,
        isolationStrength: Float = 0.82f, // 0.4..1.0
        airPreserve: Float = 0.35f,       // 0.0..1.0 sibilance/consonant clarity
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<SeparationResult> = withContext(Dispatchers.Default) {
        try {
            onProgress(0.04f, "Mendekode audio asli...")
            val decoded = AudioPcmDecoder.decodeTrack(
                context = context,
                uriString = uriString,
                title = title,
                maxSeconds = 240,
                onProgress = { p -> onProgress(0.04f + p * 0.34f, "Mendekode waveform stereo...") }
            ).getOrElse { return@withContext Result.failure(it) }

            val sr = decoded.sampleRate.toDouble()
            val totalFrames = decoded.totalFrames
            val src = decoded.pcm
            val strength = isolationStrength.coerceIn(0.35f, 1.0f).toDouble()
            val air = airPreserve.coerceIn(0f, 1f).toDouble()

            val vocalFloatL = FloatArray(totalFrames)
            val vocalFloatR = FloatArray(totalFrames)
            val instFloatL = FloatArray(totalFrames)
            val instFloatR = FloatArray(totalFrames)

            val lowCutFreq = when (mode) {
                SeparationMode.STUDIO_BALANCED -> 165.0
                SeparationMode.VOCAL_FOCUS -> 205.0
                SeparationMode.KARAOKE_PRO -> 145.0
            }
            val highCutFreq = when (mode) {
                SeparationMode.STUDIO_BALANCED -> 4600.0
                SeparationMode.VOCAL_FOCUS -> 4200.0
                SeparationMode.KARAOKE_PRO -> 5200.0
            }

            // 4th-order cascaded crossover biquads on Mid & Side for phase-clean separation
            val midLow1 = Biquad.lowPass(lowCutFreq, sr)
            val midLow2 = Biquad.lowPass(lowCutFreq, sr)
            val midHigh1 = Biquad.highPass(highCutFreq, sr)
            val midHigh2 = Biquad.highPass(highCutFreq, sr)

            val sideBandHp = Biquad.highPass(lowCutFreq, sr)
            val sideBandLp = Biquad.lowPass(highCutFreq, sr)

            // Vocal presence polish (subtle warmth/clarity)
            val vocPresence = Biquad.peaking(2400.0, sr, gainDb = if (mode == SeparationMode.VOCAL_FOCUS) 2.2 else 1.2, q = 0.9)
            val vocRumble = Biquad.highPass(if (mode == SeparationMode.VOCAL_FOCUS) 115.0 else 90.0, sr)
            val vocDeEss = Biquad.lowPass(8200.0, sr)

            // Smooth center-coherence envelope followers
            val attackCoeff = Math.exp(-1.0 / (sr * 0.005))
            val releaseCoeff = Math.exp(-1.0 / (sr * 0.065))
            var envMid = 0.0
            var envSide = 0.0
            var smoothMask = 0.5

            val maskPower = when (mode) {
                SeparationMode.STUDIO_BALANCED -> 1.35 + strength * 0.65
                SeparationMode.VOCAL_FOCUS -> 1.85 + strength * 1.15
                SeparationMode.KARAOKE_PRO -> 1.15 + strength * 0.70
            }
            val instMidAtten = when (mode) {
                SeparationMode.STUDIO_BALANCED -> 0.88 * strength
                SeparationMode.VOCAL_FOCUS -> 0.78 * strength
                SeparationMode.KARAOKE_PRO -> 0.98 * strength
            }

            var vocPeak = 0.0001
            var instPeak = 0.0001
            val reportInterval = max(1, totalFrames / 40)

            onProgress(0.40f, if (decoded.isStereoSource) "Memisahkan vokal Mid/Side & crossover..." else "Mengisolasi pita vokal (sumber mono)...")

            for (i in 0 until totalFrames) {
                if (i % reportInterval == 0) {
                    if (!currentCoroutineContext().isActive) {
                        return@withContext Result.failure(IllegalStateException("Dibatalkan"))
                    }
                    onProgress(0.40f + (i.toFloat() / totalFrames) * 0.42f, "Memproses stem vokal & instrumen...")
                }

                val l = src[i * 2] / 32768.0
                val r = src[i * 2 + 1] / 32768.0

                val mid = 0.5 * (l + r)
                val side = 0.5 * (l - r)

                // Split Mid into sub-bass (<170Hz), vocal band, and air (>4.6kHz)
                val midLow = midLow2.process(midLow1.process(mid))
                val midAir = midHigh2.process(midHigh1.process(mid))
                val midVocBand = mid - midLow - midAir

                val vocSampleL: Double
                val vocSampleR: Double
                val instSampleL: Double
                val instSampleR: Double

                if (decoded.isStereoSource) {
                    val sideBand = sideBandLp.process(sideBandHp.process(side))
                    val absM = abs(midVocBand)
                    val absS = abs(sideBand)
                    envMid = if (absM > envMid) attackCoeff * envMid + (1 - attackCoeff) * absM else releaseCoeff * envMid + (1 - releaseCoeff) * absM
                    envSide = if (absS > envSide) attackCoeff * envSide + (1 - attackCoeff) * absS else releaseCoeff * envSide + (1 - releaseCoeff) * absS

                    // Wiener-like center coherence mask: 1 = dead center vocal, 0 = panned stereo instruments
                    val denom = envMid * envMid + envSide * envSide + 1e-9
                    val coherence = ((envMid * envMid - 0.65 * envSide * envSide) / denom).coerceIn(0.0, 1.0)
                    val rawMask = Math.pow(coherence, maskPower).coerceIn(0.0, 1.0)
                    smoothMask = 0.96 * smoothMask + 0.04 * rawMask

                    // Vocal stem: center-isolated vocal band + optional subtle consonant air
                    val airSend = midAir * smoothMask * air * 0.65
                    val vocMonoRaw = midVocBand * smoothMask + airSend
                    val vocPolished = vocDeEss.process(vocPresence.process(vocRumble.process(vocMonoRaw)))
                    // Slight stereo micro-ambience from side keeps voice natural, not dry/robotic
                    val vocHalo = sideBand * (if (mode == SeparationMode.VOCAL_FOCUS) 0.02 else 0.06)
                    vocSampleL = vocPolished + vocHalo
                    vocSampleR = vocPolished - vocHalo

                    // Instrumental stem: full intact sub-bass + intact stereo sides + attenuated vocal center + air
                    val remainingMid = midVocBand * (1.0 - smoothMask * instMidAtten)
                    val remainingAir = midAir * (1.0 - smoothMask * air * 0.45)
                    val instMidOut = midLow + remainingMid + remainingAir
                    // Gentle stereo widening keeps backing full in karaoke mode
                    val sideGain = if (mode == SeparationMode.KARAOKE_PRO) 1.12 else 1.04
                    instSampleL = instMidOut + side * sideGain
                    instSampleR = instMidOut - side * sideGain
                } else {
                    // Mono fallback: crisp formant band-pass vs complementary residual
                    val vocMono = vocDeEss.process(vocPresence.process(vocRumble.process(midVocBand * 0.95 + midAir * air * 0.35)))
                    vocSampleL = vocMono
                    vocSampleR = vocMono
                    val instMono = midLow + midAir * (1.0 - air * 0.25) + midVocBand * (1.0 - 0.72 * strength)
                    instSampleL = instMono
                    instSampleR = instMono
                }

                vocalFloatL[i] = vocSampleL.toFloat()
                vocalFloatR[i] = vocSampleR.toFloat()
                instFloatL[i] = instSampleL.toFloat()
                instFloatR[i] = instSampleR.toFloat()

                val vp = max(abs(vocSampleL), abs(vocSampleR))
                if (vp > vocPeak) vocPeak = vp
                val ip = max(abs(instSampleL), abs(instSampleR))
                if (ip > instPeak) instPeak = ip
            }

            onProgress(0.84f, "Normalisasi -1 dBFS & ekspor WAV...")
            // Normalize each stem cleanly to -1 dBFS (0.891) without excessive boost of silence
            val vocGain = (0.891 / vocPeak).coerceIn(0.4, 3.2)
            val instGain = (0.891 / instPeak).coerceIn(0.4, 2.2)

            val vocalPcm = ShortArray(totalFrames * 2)
            val instPcm = ShortArray(totalFrames * 2)
            for (i in 0 until totalFrames) {
                vocalPcm[i * 2] = AudioPcmDecoder.softLimit(vocalFloatL[i] * vocGain)
                vocalPcm[i * 2 + 1] = AudioPcmDecoder.softLimit(vocalFloatR[i] * vocGain)
                instPcm[i * 2] = AudioPcmDecoder.softLimit(instFloatL[i] * instGain)
                instPcm[i * 2 + 1] = AudioPcmDecoder.softLimit(instFloatR[i] * instGain)
            }

            val baseClean = title
                .substringBeforeLast('.')
                .replace(Regex("[^a-zA-Z0-9_\\- ]"), "")
                .trim()
                .replace(Regex("\\s+"), "_")
                .ifBlank { "LEMBATA_TRACK" }
                .take(36)
            val stamp = (System.currentTimeMillis() / 1000L) % 10000L

            onProgress(0.90f, "Menyimpan file Vokal & Instrumental...")
            val (vocalUri, vocalName) = AudioPcmDecoder.saveStereoWav(
                context = context,
                pcmInterleaved = vocalPcm,
                totalFrames = totalFrames,
                fileName = "${baseClean}_${stamp}_VOCAL.wav",
                subFolder = "LEMBATA_STEMS",
                artist = "LEMBATA PRIME Vocal Stem",
                album = "LEMBATA STEMS"
            ).getOrElse { return@withContext Result.failure(it) }

            val (instUri, instName) = AudioPcmDecoder.saveStereoWav(
                context = context,
                pcmInterleaved = instPcm,
                totalFrames = totalFrames,
                fileName = "${baseClean}_${stamp}_INSTRUMENTAL.wav",
                subFolder = "LEMBATA_STEMS",
                artist = "LEMBATA PRIME Instrumental Stem",
                album = "LEMBATA STEMS"
            ).getOrElse { return@withContext Result.failure(it) }

            onProgress(1f, "Pemisahan stem selesai!")
            Result.success(
                SeparationResult(
                    sourceTitle = title,
                    sourceUri = uriString,
                    durationMs = decoded.durationMs,
                    mode = mode,
                    isStereoSource = decoded.isStereoSource,
                    vocalUri = vocalUri,
                    vocalFileName = vocalName,
                    instrumentalUri = instUri,
                    instrumentalFileName = instName,
                    originalPcm = src,
                    vocalPcm = vocalPcm,
                    instrumentalPcm = instPcm,
                    totalFrames = totalFrames,
                    vocalWaveform = AudioPcmDecoder.buildWaveform(vocalPcm, totalFrames, 64),
                    instrumentalWaveform = AudioPcmDecoder.buildWaveform(instPcm, totalFrames, 64)
                )
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}

/**
 * Sample-accurate dual-stem audition mixer so users can seamlessly blend/solo/compare
 * Vocal vs Instrumental (or original) in real time with zero sync drift.
 */
class DualStemAuditionPlayer {
    private var job: Job? = null
    @Volatile private var vocalGain = 1f
    @Volatile private var instGain = 1f
    @Volatile private var useOriginal = false
    @Volatile private var currentFrame = 0
    @Volatile private var isPlayingFlag = false

    val isPlaying: Boolean get() = isPlayingFlag

    fun setMix(vocal: Float, instrumental: Float, original: Boolean) {
        vocalGain = vocal.coerceIn(0f, 1.3f)
        instGain = instrumental.coerceIn(0f, 1.3f)
        useOriginal = original
    }

    fun seekToFraction(fraction: Float, totalFrames: Int) {
        currentFrame = (fraction.coerceIn(0f, 0.99f) * totalFrames).toInt()
    }

    fun start(
        scope: CoroutineScope,
        result: SeparationResult,
        startFrame: Int = currentFrame,
        onProgress: (Float, Boolean) -> Unit
    ) {
        stop()
        currentFrame = startFrame.coerceIn(0, (result.totalFrames - 1).coerceAtLeast(0))
        isPlayingFlag = true

        job = scope.launch(Dispatchers.Default) {
            val sr = STUDIO_SAMPLE_RATE
            val minBuf = AudioTrack.getMinBufferSize(
                sr,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(8192)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sr)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minBuf)
                .build()

            try {
                track.play()
                val framesPerChunk = 1024
                val outBuf = ShortArray(framesPerChunk * 2)
                var reportCounter = 0

                while (isActive && currentFrame < result.totalFrames) {
                    val count = min(framesPerChunk, result.totalFrames - currentFrame)
                    val vg = vocalGain.toDouble()
                    val ig = instGain.toDouble()
                    val orig = useOriginal
                    val base = currentFrame

                    for (i in 0 until count) {
                        val idx = (base + i) * 2
                        if (orig) {
                            outBuf[i * 2] = result.originalPcm[idx]
                            outBuf[i * 2 + 1] = result.originalPcm[idx + 1]
                        } else {
                            val l = (result.vocalPcm[idx] * vg + result.instrumentalPcm[idx] * ig) / 32768.0
                            val r = (result.vocalPcm[idx + 1] * vg + result.instrumentalPcm[idx + 1] * ig) / 32768.0
                            outBuf[i * 2] = AudioPcmDecoder.softLimit(l)
                            outBuf[i * 2 + 1] = AudioPcmDecoder.softLimit(r)
                        }
                    }

                    track.write(outBuf, 0, count * 2)
                    currentFrame += count
                    reportCounter++
                    if (reportCounter >= 3) {
                        reportCounter = 0
                        onProgress(currentFrame.toFloat() / max(1, result.totalFrames), true)
                    }
                }
                if (currentFrame >= result.totalFrames) {
                    currentFrame = 0
                    onProgress(0f, false)
                }
            } finally {
                isPlayingFlag = false
                runCatching { track.stop() }
                runCatching { track.release() }
                onProgress(currentFrame.toFloat() / max(1, result.totalFrames), false)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        isPlayingFlag = false
    }
}
