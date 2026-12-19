package com.example.media

import android.content.ContentValues
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat as Media3AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

const val MIX_SAMPLE_RATE = 44_100
private const val MAX_DECODE_SECONDS = 240 // Safe ceiling (4 min stereo @ 44.1kHz)

data class DecodedAudioTrack(
    val uri: String,
    val title: String,
    val sampleRate: Int,
    val totalFrames: Int,
    /** Interleaved stereo 16-bit PCM (L, R, L, R...) at MIX_SAMPLE_RATE */
    val pcm: ShortArray,
    /** Normalized waveform envelope (96 bins, 0f..1f) */
    val waveform: FloatArray
) {
    val durationMs: Long get() = (totalFrames * 1000L) / sampleRate
}

data class MixPreset(
    val name: String,
    val bandGainsDb: List<Float>,
    val bassBoostDb: Float,
    val stereoWidth: Float,
    val reverbMix: Float,
    val masterGain: Float
)

val STUDIO_MIX_PRESETS = listOf(
    MixPreset("Studio Flat", listOf(0f, 0f, 0f, 0f, 0f), 0f, 1.0f, 0f, 1.0f),
    MixPreset("Club Bass", listOf(5.5f, 2.5f, -1.0f, 2.0f, 3.0f), 5.0f, 1.3f, 0.14f, 1.05f),
    MixPreset("Warm Vocal", listOf(-1.5f, 1.5f, 4.0f, 2.5f, 1.0f), 1.0f, 1.1f, 0.18f, 1.05f),
    MixPreset("EDM Master", listOf(4.5f, 1.0f, -0.5f, 3.5f, 4.5f), 4.0f, 1.45f, 0.22f, 1.05f),
    MixPreset("Acoustic Air", listOf(1.5f, 1.0f, 1.5f, 3.0f, 4.0f), 1.5f, 1.25f, 0.24f, 1.0f),
    MixPreset("Dangdut Live", listOf(4.0f, 3.0f, 1.5f, 2.5f, 3.5f), 4.5f, 1.2f, 0.20f, 1.05f),
    MixPreset("Podcast Clear", listOf(-3.0f, 0.5f, 4.5f, 3.5f, 1.0f), 0f, 0.95f, 0.05f, 1.1f)
)

data class MixParams(
    val gainA: Float = 1.0f,
    val gainB: Float = 1.0f,
    /** 0f = Deck A only, 0.5f = equal-power mix, 1f = Deck B only */
    val crossfade: Float = 0.5f,
    /** Delay in seconds before Deck B enters */
    val offsetBSec: Float = 0f,
    val trimStartRatio: Float = 0f,
    val trimEndRatio: Float = 1f,
    val speed: Float = 1.0f,
    /** 5-band mastering EQ in dB: 60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz */
    val bandGainsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val bassBoostDb: Float = 0f,
    /** 1.0 = normal stereo, >1.0 = wider 3D soundstage */
    val stereoWidth: Float = 1.0f,
    /** 0f = dry, up to 0.55f = lush studio room */
    val reverbMix: Float = 0f,
    val fadeInSec: Float = 0f,
    val fadeOutSec: Float = 0f,
    val masterGain: Float = 1.0f,
    val limiterEnabled: Boolean = true
) {
    /** True when all live DSP controls are at their unmodified flat/original defaults. */
    fun isIdentity(): Boolean {
        val bandsFlat = bandGainsDb.all { abs(it) < 0.05f }
        return bandsFlat &&
            abs(bassBoostDb) < 0.05f &&
            abs(stereoWidth - 1.0f) < 0.01f &&
            reverbMix < 0.005f &&
            abs(masterGain - 1.0f) < 0.01f &&
            abs(speed - 1.0f) < 0.01f
    }
}

/**
 * RBJ Audio EQ Cookbook Biquad Filter (Double precision coefficients for crystal-clear audio).
 */
private class Biquad {
    private var b0 = 1.0; private var b1 = 0.0; private var b2 = 0.0
    private var a1 = 0.0; private var a2 = 0.0
    private var z1L = 0.0; private var z2L = 0.0
    private var z1R = 0.0; private var z2R = 0.0

    fun reset() {
        z1L = 0.0; z2L = 0.0; z1R = 0.0; z2R = 0.0
    }

    fun setPeaking(freq: Double, q: Double, gainDb: Double, fs: Double = MIX_SAMPLE_RATE.toDouble()) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / fs
        val alpha = sin(w0) / (2.0 * q)
        val cosW0 = cos(w0)
        val a0 = 1.0 + alpha / a
        b0 = (1.0 + alpha * a) / a0
        b1 = (-2.0 * cosW0) / a0
        b2 = (1.0 - alpha * a) / a0
        a1 = (-2.0 * cosW0) / a0
        a2 = (1.0 - alpha / a) / a0
    }

    fun setLowShelf(freq: Double, gainDb: Double, fs: Double = MIX_SAMPLE_RATE.toDouble()) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val sqrtA2 = 2.0 * sqrt(a) * (sinW0 / 2.0 * sqrt(2.0))
        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + sqrtA2
        b0 = (a * ((a + 1.0) - (a - 1.0) * cosW0 + sqrtA2)) / a0
        b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
        b2 = (a * ((a + 1.0) - (a - 1.0) * cosW0 - sqrtA2)) / a0
        a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
        a2 = ((a + 1.0) + (a - 1.0) * cosW0 - sqrtA2) / a0
    }

    fun setHighShelf(freq: Double, gainDb: Double, fs: Double = MIX_SAMPLE_RATE.toDouble()) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val sqrtA2 = 2.0 * sqrt(a) * (sinW0 / 2.0 * sqrt(2.0))
        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + sqrtA2
        b0 = (a * ((a + 1.0) + (a - 1.0) * cosW0 + sqrtA2)) / a0
        b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
        b2 = (a * ((a + 1.0) + (a - 1.0) * cosW0 - sqrtA2)) / a0
        a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
        a2 = ((a + 1.0) - (a - 1.0) * cosW0 - sqrtA2) / a0
    }

    fun processLeft(x: Float): Float {
        val y = b0 * x + z1L
        z1L = b1 * x - a1 * y + z2L
        z2L = b2 * x - a2 * y
        return y.toFloat()
    }

    fun processRight(x: Float): Float {
        val y = b0 * x + z1R
        z1R = b1 * x - a1 * y + z2R
        z2R = b2 * x - a2 * y
        return y.toFloat()
    }
}

/**
 * Lush stereo feedback comb reverb (4 damped comb lines per channel) for warm studio ambience.
 */
private class StereoReverb {
    private val delaysL = intArrayOf(1116, 1188, 1277, 1356)
    private val delaysR = intArrayOf(1139, 1211, 1300, 1379)
    private val bufL = Array(4) { FloatArray(delaysL[it]) }
    private val bufR = Array(4) { FloatArray(delaysR[it]) }
    private val idxL = IntArray(4)
    private val idxR = IntArray(4)
    private val lpL = FloatArray(4)
    private val lpR = FloatArray(4)

    fun reset() {
        for (i in 0 until 4) {
            bufL[i].fill(0f)
            bufR[i].fill(0f)
            idxL[i] = 0
            idxR[i] = 0
            lpL[i] = 0f
            lpR[i] = 0f
        }
    }

    fun processLeft(x: Float): Float {
        var acc = 0f
        for (i in 0 until 4) {
            val idx = idxL[i]
            val out = bufL[i][idx]
            lpL[i] = out * 0.65f + lpL[i] * 0.35f
            bufL[i][idx] = x + lpL[i] * 0.72f
            idxL[i] = (idx + 1) % bufL[i].size
            acc += out
        }
        return acc * 0.25f
    }

    fun processRight(x: Float): Float {
        var acc = 0f
        for (i in 0 until 4) {
            val idx = idxR[i]
            val out = bufR[i][idx]
            lpR[i] = out * 0.65f + lpR[i] * 0.35f
            bufR[i][idx] = x + lpR[i] * 0.72f
            idxR[i] = (idx + 1) % bufR[i].size
            acc += out
        }
        return acc * 0.25f
    }
}

/**
 * Shared stereo mastering DSP chain (6-stage RBJ Biquad EQ + Bass Shelf + Mid/Side Width + Reverb + Soft-Clip Limiter).
 * Used identically by offline WAV export, dual-deck preview, and real-time Media3 ExoPlayer audio/video playback.
 */
class StereoMasteringChain {
    private val band0 = Biquad() // 60 Hz low-shelf
    private val bassShelf = Biquad() // 85 Hz bass boost
    private val band1 = Biquad() // 230 Hz peaking
    private val band2 = Biquad() // 910 Hz peaking
    private val band3 = Biquad() // 3.6 kHz peaking
    private val band4 = Biquad() // 14 kHz high-shelf
    private val reverb = StereoReverb()

    private var lastBands: List<Float> = emptyList()
    private var lastBass = Float.NaN
    private var lastSampleRate = Double.NaN

    fun reset() {
        band0.reset()
        bassShelf.reset()
        band1.reset()
        band2.reset()
        band3.reset()
        band4.reset()
        reverb.reset()
    }

    fun syncFilters(params: MixParams, sampleRate: Double = MIX_SAMPLE_RATE.toDouble()) {
        val g = params.bandGainsDb
        val b0 = g.getOrElse(0) { 0f }
        val b1 = g.getOrElse(1) { 0f }
        val b2 = g.getOrElse(2) { 0f }
        val b3 = g.getOrElse(3) { 0f }
        val b4 = g.getOrElse(4) { 0f }
        if (lastBands != g || lastBass != params.bassBoostDb || lastSampleRate != sampleRate) {
            band0.setLowShelf(60.0, b0.toDouble(), sampleRate)
            bassShelf.setLowShelf(85.0, params.bassBoostDb.toDouble(), sampleRate)
            band1.setPeaking(230.0, 1.0, b1.toDouble(), sampleRate)
            band2.setPeaking(910.0, 1.0, b2.toDouble(), sampleRate)
            band3.setPeaking(3600.0, 1.0, b3.toDouble(), sampleRate)
            band4.setHighShelf(14000.0, b4.toDouble(), sampleRate)
            lastBands = g.toList()
            lastBass = params.bassBoostDb
            lastSampleRate = sampleRate
        }
    }

    fun processStereo(
        inL: Float,
        inR: Float,
        params: MixParams,
        envelope: Float = 1f
    ): Pair<Float, Float> {
        val wet = params.reverbMix.coerceIn(0f, 0.6f)
        val dry = 1f - wet * 0.4f
        val width = params.stereoWidth.coerceIn(0f, 2f)
        val master = params.masterGain.coerceIn(0f, 2f)

        var l = band0.processLeft(inL)
        l = bassShelf.processLeft(l)
        l = band1.processLeft(l)
        l = band2.processLeft(l)
        l = band3.processLeft(l)
        l = band4.processLeft(l)

        var r = band0.processRight(inR)
        r = bassShelf.processRight(r)
        r = band1.processRight(r)
        r = band2.processRight(r)
        r = band3.processRight(r)
        r = band4.processRight(r)

        if (abs(width - 1f) > 0.005f) {
            val mid = (l + r) * 0.5f
            val side = (l - r) * 0.5f * width
            l = mid + side
            r = mid - side
        }

        if (wet > 0.005f) {
            val revL = reverb.processLeft(l)
            val revR = reverb.processRight(r)
            l = l * dry + revL * wet
            r = r * dry + revR * wet
        }

        l *= master * envelope
        r *= master * envelope

        if (params.limiterEnabled) {
            l = softLimit(l)
            r = softLimit(r)
        } else {
            l = l.coerceIn(-1f, 1f)
            r = r.coerceIn(-1f, 1f)
        }
        return l to r
    }

    private fun softLimit(x: Float): Float {
        val threshold = 0.85f
        val ax = abs(x)
        if (ax <= threshold) return x
        val sign = if (x >= 0f) 1f else -1f
        val excess = (ax - threshold) / (1f - threshold)
        return sign * (threshold + (1f - threshold) * tanh(excess.toDouble()).toFloat())
    }
}

/**
 * Real-time Media3 ExoPlayer AudioProcessor that applies the exact same MixParams DSP
 * directly to the currently playing AUDIO or VIDEO stream with near-zero latency.
 * When resetMix() is invoked (e.g. after saving the mix WAV), the original playback returns
 * immediately to its unmodified flat sound.
 */
@OptIn(UnstableApi::class)
class LiveMixAudioProcessor : BaseAudioProcessor() {
    @Volatile
    var params: MixParams = MixParams()

    @Volatile
    var peakLeft: Float = 0f
        private set

    @Volatile
    var peakRight: Float = 0f
        private set

    private val chain = StereoMasteringChain()
    private var sampleRateHz: Double = MIX_SAMPLE_RATE.toDouble()
    private var channelCount: Int = 2

    fun resetMix() {
        params = MixParams()
        chain.reset()
        peakLeft = 0f
        peakRight = 0f
    }

    override fun onConfigure(inputAudioFormat: Media3AudioFormat): Media3AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return Media3AudioFormat.NOT_SET
        }
        if (inputAudioFormat.channelCount != 1 && inputAudioFormat.channelCount != 2) {
            return Media3AudioFormat.NOT_SET
        }
        sampleRateHz = inputAudioFormat.sampleRate.toDouble().coerceAtLeast(8000.0)
        channelCount = inputAudioFormat.channelCount
        chain.reset()
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val p = params
        val outBuf = replaceOutputBuffer(remaining)
        outBuf.order(ByteOrder.LITTLE_ENDIAN)
        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        val bypass = p.bandGainsDb.all { abs(it) < 0.05f } &&
            abs(p.bassBoostDb) < 0.05f &&
            abs(p.stereoWidth - 1.0f) < 0.01f &&
            p.reverbMix < 0.005f &&
            abs(p.masterGain - 1.0f) < 0.01f

        val bytesPerFrame = channelCount * 2
        val frames = remaining / bytesPerFrame
        var pkL = 0f
        var pkR = 0f

        if (bypass) {
            for (i in 0 until frames) {
                val sL = inputBuffer.getShort()
                val sR = if (channelCount == 2) inputBuffer.getShort() else sL
                val fl = abs(sL / 32768f)
                val fr = abs(sR / 32768f)
                if (fl > pkL) pkL = fl
                if (fr > pkR) pkR = fr
                outBuf.putShort(sL)
                if (channelCount == 2) outBuf.putShort(sR)
            }
        } else {
            chain.syncFilters(p, sampleRateHz)
            for (i in 0 until frames) {
                val sL = inputBuffer.getShort() / 32768f
                val sR = if (channelCount == 2) inputBuffer.getShort() / 32768f else sL
                val (outL, outR) = chain.processStereo(sL, sR, p)
                val al = abs(outL)
                val ar = abs(outR)
                if (al > pkL) pkL = al
                if (ar > pkR) pkR = ar
                if (channelCount == 2) {
                    outBuf.putShort((outL * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                    outBuf.putShort((outR * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                } else {
                    val mono = ((outL + outR) * 0.5f * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    outBuf.putShort(mono)
                }
            }
        }

        // Copy any trailing bytes safely if buffer wasn't frame-aligned
        if (inputBuffer.hasRemaining()) {
            outBuf.put(inputBuffer)
        }
        peakLeft = pkL.coerceIn(0f, 1f)
        peakRight = pkR.coerceIn(0f, 1f)
        outBuf.flip()
    }

    override fun onFlush() {
        chain.reset()
        peakLeft = 0f
        peakRight = 0f
    }

    override fun onReset() {
        chain.reset()
        peakLeft = 0f
        peakRight = 0f
    }
}

/**
 * Unified WYSIWYG PCM DSP Engine.
 * BOTH live preview playback and offline WAV export invoke THIS EXACT renderChunk() implementation,
 * guaranteeing 100% identical audio output between what is heard during mixing and the saved file.
 */
class MixerDspProcessor {
    private val chain = StereoMasteringChain()

    fun reset() {
        chain.reset()
    }

    private fun syncFilters(params: MixParams) {
        chain.syncFilters(params, MIX_SAMPLE_RATE.toDouble())
    }

    private fun sampleStereo(pcm: ShortArray, totalFrames: Int, framePos: Double): Pair<Float, Float> {
        if (framePos < 0.0 || framePos >= totalFrames - 1) return 0f to 0f
        val idx = framePos.toInt()
        val frac = (framePos - idx).toFloat()
        val i0 = idx * 2
        val i1 = i0 + 2
        val l = (pcm[i0] + (pcm[i1] - pcm[i0]) * frac) / 32768f
        val r = (pcm[i0 + 1] + (pcm[i1 + 1] - pcm[i0 + 1]) * frac) / 32768f
        return l to r
    }

    /**
     * Renders [outFrames] interleaved stereo 16-bit PCM frames into [outBuffer]
     * starting at output timeline index [startOutFrame].
     * Returns pair of (peakLeft, peakRight) in 0f..1f for real-time VU metering.
     */
    fun renderChunk(
        deckA: DecodedAudioTrack?,
        deckB: DecodedAudioTrack?,
        params: MixParams,
        startOutFrame: Int,
        outFrames: Int,
        totalOutFrames: Int,
        outBuffer: ShortArray
    ): Pair<Float, Float> {
        syncFilters(params)

        val hasA = deckA != null && deckA.totalFrames > 1
        val hasB = deckB != null && deckB.totalFrames > 1
        val spd = params.speed.coerceIn(0.5f, 2.0f).toDouble()

        val startFrameA = if (hasA) (deckA!!.totalFrames * params.trimStartRatio.coerceIn(0f, 0.9f)).toDouble() else 0.0
        val endFrameA = if (hasA) (deckA!!.totalFrames * params.trimEndRatio.coerceIn(0.1f, 1f)).toDouble() else 0.0
        val offsetFramesB = (params.offsetBSec.coerceAtLeast(0f) * MIX_SAMPLE_RATE).toDouble()

        // Equal-power crossfade law (keeps perceived energy constant through the center)
        val cf = params.crossfade.coerceIn(0f, 1f)
        val cfGainA = if (hasB) cos(cf * PI * 0.5).toFloat() else 1f
        val cfGainB = if (hasA) sin(cf * PI * 0.5).toFloat() else 1f

        val fadeInFrames = (params.fadeInSec.coerceAtLeast(0f) * MIX_SAMPLE_RATE).toInt()
        val fadeOutFrames = (params.fadeOutSec.coerceAtLeast(0f) * MIX_SAMPLE_RATE).toInt()

        val wet = params.reverbMix.coerceIn(0f, 0.6f)
        val dry = 1f - wet * 0.4f
        val width = params.stereoWidth.coerceIn(0f, 2f)
        val master = params.masterGain.coerceIn(0f, 2f)

        var peakL = 0f
        var peakR = 0f

        for (i in 0 until outFrames) {
            val outIdx = startOutFrame + i
            var l = 0f
            var r = 0f

            if (hasA) {
                val posA = startFrameA + outIdx * spd
                if (posA < endFrameA) {
                    val (la, ra) = sampleStereo(deckA!!.pcm, deckA.totalFrames, posA)
                    val gA = params.gainA * cfGainA
                    l += la * gA
                    r += ra * gA
                }
            }
            if (hasB) {
                val relOut = outIdx - offsetFramesB
                if (relOut >= 0.0) {
                    val posB = relOut * spd
                    if (posB < deckB!!.totalFrames - 1) {
                        val (lb, rb) = sampleStereo(deckB.pcm, deckB.totalFrames, posB)
                        val gB = params.gainB * cfGainB
                        l += lb * gB
                        r += rb * gB
                    }
                }
            }

            // Smooth cosine Fade-In / Fade-Out envelopes
            var env = 1f
            if (fadeInFrames > 0 && outIdx < fadeInFrames) {
                env *= (0.5 - 0.5 * cos(PI * outIdx / fadeInFrames)).toFloat()
            }
            if (fadeOutFrames > 0 && outIdx > totalOutFrames - fadeOutFrames) {
                val rem = (totalOutFrames - outIdx).coerceAtLeast(0)
                env *= (0.5 - 0.5 * cos(PI * rem / fadeOutFrames)).toFloat()
            }

            val (outL, outR) = chain.processStereo(l, r, params, env)

            val al = abs(outL)
            val ar = abs(outR)
            if (al > peakL) peakL = al
            if (ar > peakR) peakR = ar

            outBuffer[i * 2] = (outL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            outBuffer[i * 2 + 1] = (outR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return peakL to peakR
    }
}

object AudioMixerEngine {

    fun computeTotalOutFrames(deckA: DecodedAudioTrack?, deckB: DecodedAudioTrack?, params: MixParams): Int {
        val spd = params.speed.coerceIn(0.5f, 2.0f).toDouble()
        val lenA = if (deckA != null && deckA.totalFrames > 1) {
            val trimmed = (deckA.totalFrames * (params.trimEndRatio - params.trimStartRatio).coerceIn(0.05f, 1f))
            (trimmed / spd).toInt()
        } else 0
        val lenB = if (deckB != null && deckB.totalFrames > 1) {
            val offsetFrames = (params.offsetBSec.coerceAtLeast(0f) * MIX_SAMPLE_RATE).toInt()
            offsetFrames + (deckB.totalFrames / spd).toInt()
        } else 0
        return max(lenA, lenB).coerceAtLeast(0)
    }

    /**
     * Decodes any local audio file (MP3, WAV, M4A, AAC, FLAC, OGG) into stereo 44.1 kHz 16-bit PCM.
     */
    suspend fun decodeTrack(
        context: Context,
        uriString: String,
        title: String,
        onProgress: (Float) -> Unit = {}
    ): Result<DecodedAudioTrack> = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            val uri = Uri.parse(uriString)
            extractor.setDataSource(context, uri, null)

            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) {
                return@withContext Result.failure(IllegalStateException("Track audio tidak ditemukan di file ini."))
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val srcSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val srcChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
            val maxSamplesPerChannel = MAX_DECODE_SECONDS * MIX_SAMPLE_RATE

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEOS = false
            var sawOutputEOS = false

            // Collect raw stereo samples at srcSampleRate into chunk list
            val estFrames = if (durationUs > 0) {
                min((durationUs * srcSampleRate / 1_000_000L).toInt() + 1024, MAX_DECODE_SECONDS * srcSampleRate)
            } else {
                srcSampleRate * 60
            }
            var rawStereo = ShortArray(min(estFrames, MAX_DECODE_SECONDS * srcSampleRate) * 2)
            var rawFrames = 0
            val maxRawFrames = MAX_DECODE_SECONDS * srcSampleRate

            while (!sawOutputEOS && rawFrames < maxRawFrames) {
                if (!currentCoroutineContext().isActive) {
                    return@withContext Result.failure(IllegalStateException("Dibatalkan"))
                }
                if (!sawInputEOS) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEOS = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)!!
                    if (bufferInfo.size > 0) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val totalShorts = shortBuf.remaining()
                        val inFrames = totalShorts / srcChannels

                        if (rawFrames + inFrames > rawStereo.size / 2) {
                            val newFrames = min(maxRawFrames, max(rawStereo.size / 2 * 2, rawFrames + inFrames + srcSampleRate * 10))
                            rawStereo = rawStereo.copyOf(newFrames * 2)
                        }

                        var f = 0
                        while (f < inFrames && rawFrames < maxRawFrames) {
                            val base = f * srcChannels
                            val l = shortBuf.get(base)
                            val r = if (srcChannels >= 2) shortBuf.get(base + 1) else l
                            rawStereo[rawFrames * 2] = l
                            rawStereo[rawFrames * 2 + 1] = r
                            rawFrames++
                            f++
                        }

                        if (durationUs > 0L) {
                            onProgress((bufferInfo.presentationTimeUs.toFloat() / durationUs).coerceIn(0f, 0.95f))
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEOS = true
                    }
                }
            }

            if (rawFrames < 2) {
                return@withContext Result.failure(IllegalStateException("File audio kosong atau tidak didukung."))
            }

            // Resample cleanly to MIX_SAMPLE_RATE (44.1 kHz) if source differs
            val finalPcm: ShortArray
            val finalFrames: Int
            if (srcSampleRate == MIX_SAMPLE_RATE) {
                finalFrames = min(rawFrames, maxSamplesPerChannel)
                finalPcm = rawStereo.copyOf(finalFrames * 2)
            } else {
                val ratio = srcSampleRate.toDouble() / MIX_SAMPLE_RATE.toDouble()
                finalFrames = min((rawFrames / ratio).toInt(), maxSamplesPerChannel)
                finalPcm = ShortArray(finalFrames * 2)
                for (i in 0 until finalFrames) {
                    val srcPos = i * ratio
                    val idx0 = srcPos.toInt().coerceIn(0, rawFrames - 1)
                    val idx1 = (idx0 + 1).coerceIn(0, rawFrames - 1)
                    val frac = (srcPos - idx0).toFloat()
                    val l0 = rawStereo[idx0 * 2]
                    val r0 = rawStereo[idx0 * 2 + 1]
                    val l1 = rawStereo[idx1 * 2]
                    val r1 = rawStereo[idx1 * 2 + 1]
                    finalPcm[i * 2] = (l0 + (l1 - l0) * frac).toInt().coerceIn(-32768, 32767).toShort()
                    finalPcm[i * 2 + 1] = (r0 + (r1 - r0) * frac).toInt().coerceIn(-32768, 32767).toShort()
                }
            }

            val waveform = buildWaveform(finalPcm, finalFrames, 96)
            onProgress(1f)
            Result.success(
                DecodedAudioTrack(
                    uri = uriString,
                    title = title,
                    sampleRate = MIX_SAMPLE_RATE,
                    totalFrames = finalFrames,
                    pcm = finalPcm,
                    waveform = waveform
                )
            )
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun buildWaveform(pcm: ShortArray, totalFrames: Int, bins: Int): FloatArray {
        val out = FloatArray(bins)
        val block = max(1, totalFrames / bins)
        var maxPeak = 0.01f
        for (b in 0 until bins) {
            val start = b * block
            val end = min(totalFrames, start + block)
            var peak = 0f
            val step = max(1, (end - start) / 128)
            var i = start
            while (i < end) {
                val sample = max(abs(pcm[i * 2].toInt()), abs(pcm[i * 2 + 1].toInt())) / 32768f
                if (sample > peak) peak = sample
                i += step
            }
            out[b] = peak
            if (peak > maxPeak) maxPeak = peak
        }
        for (b in 0 until bins) out[b] = (out[b] / maxPeak).coerceIn(0.08f, 1f)
        return out
    }

    fun createStreamingAudioTrack(): AudioTrack {
        val minBuf = AudioTrack.getMinBufferSize(
            MIX_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(MIX_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    /**
     * Renders the EXACT same DSP output heard in live preview into a lossless 44.1 kHz / 16-bit Stereo WAV
     * saved under Music/LEMBATA_MIX so it appears immediately in the Music player and device gallery.
     */
    suspend fun exportMixToWav(
        context: Context,
        deckA: DecodedAudioTrack?,
        deckB: DecodedAudioTrack?,
        params: MixParams,
        outputNameRaw: String,
        onProgress: (Float) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val totalFrames = computeTotalOutFrames(deckA, deckB, params)
        if (totalFrames < 10) {
            return@withContext Result.failure(IllegalStateException("Pilih minimal satu file audio untuk dimixing."))
        }

        val safeName = outputNameRaw.trim()
            .replace(Regex("[/\\\\:*?\"<>|]"), "_")
            .ifBlank { "LEMBATA_MIX_${System.currentTimeMillis()}" }
        val fileName = if (safeName.endsWith(".wav", true)) safeName else "$safeName.wav"

        val dataBytes = totalFrames.toLong() * 4L // 2 channels * 2 bytes/sample
        val header = buildWavHeader(dataBytes, MIX_SAMPLE_RATE, 2, 16)

        val processor = MixerDspProcessor()
        val chunkFrames = 2048
        val shortBuf = ShortArray(chunkFrames * 2)
        val byteBuf = ByteArray(chunkFrames * 4)

        var outputStream: OutputStream? = null
        var createdUri: Uri? = null
        var legacyFile: File? = null

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                    put(MediaStore.Audio.Media.TITLE, fileName.removeSuffix(".wav"))
                    put(MediaStore.Audio.Media.ARTIST, "LEMBATA PRIME Studio Mixer")
                    put(MediaStore.Audio.Media.ALBUM, "LEMBATA MIX")
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/LEMBATA_MIX")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Gagal membuat file di MediaStore."))
                createdUri = uri
                outputStream = BufferedOutputStream(context.contentResolver.openOutputStream(uri)!!, 32 * 1024)
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "LEMBATA_MIX")
                if (!dir.exists()) dir.mkdirs()
                val f = File(dir, fileName)
                legacyFile = f
                outputStream = BufferedOutputStream(FileOutputStream(f), 32 * 1024)
            }

            outputStream.write(header)

            var framePos = 0
            while (framePos < totalFrames) {
                if (!currentCoroutineContext().isActive) {
                    throw IllegalStateException("Proses simpan dibatalkan.")
                }
                val count = min(chunkFrames, totalFrames - framePos)
                processor.renderChunk(deckA, deckB, params, framePos, count, totalFrames, shortBuf)
                val bb = ByteBuffer.wrap(byteBuf, 0, count * 4).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until count * 2) {
                    bb.putShort(shortBuf[i])
                }
                outputStream.write(byteBuf, 0, count * 4)
                framePos += count
                onProgress((framePos.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f))
            }

            outputStream.flush()
            outputStream.close()
            outputStream = null

            val finalUriStr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && createdUri != null) {
                val done = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
                context.contentResolver.update(createdUri, done, null, null)
                createdUri.toString()
            } else {
                val f = legacyFile!!
                MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), arrayOf("audio/wav"), null)
                Uri.fromFile(f).toString()
            }

            Result.success(finalUriStr)
        } catch (t: Throwable) {
            runCatching { outputStream?.close() }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && createdUri != null) {
                runCatching { context.contentResolver.delete(createdUri, null, null) }
            }
            legacyFile?.let { runCatching { it.delete() } }
            Result.failure(t)
        }
    }

    private fun buildWavHeader(dataBytes: Long, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val buf = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray())
        buf.putInt((36L + dataBytes).toInt())
        buf.put("WAVE".toByteArray())
        buf.put("fmt ".toByteArray())
        buf.putInt(16) // PCM chunk size
        buf.putShort(1) // AudioFormat = 1 (PCM)
        buf.putShort(channels.toShort())
        buf.putInt(sampleRate)
        buf.putInt(byteRate)
        buf.putShort(blockAlign)
        buf.putShort(bitsPerSample.toShort())
        buf.put("data".toByteArray())
        buf.putInt(dataBytes.toInt())
        return buf.array()
    }
}
