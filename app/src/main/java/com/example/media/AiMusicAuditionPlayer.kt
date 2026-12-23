package com.example.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.min

/**
 * Reusable PCM stereo audition player with A-B loop range, repeat count, and live position callback.
 */
class AiMusicAuditionPlayer {
    private var job: Job? = null
    private val playToken = AtomicInteger(0)
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var currentFrame = 0
    @Volatile private var isPlayingFlag = false
    @Volatile private var loopStartFrac = 0f
    @Volatile private var loopEndFrac = 1f
    @Volatile private var loopEnabled = false
    @Volatile private var maxRepeats = 0 // 0 = infinite
    @Volatile private var gain = 1f

    val isPlaying: Boolean get() = isPlayingFlag

    fun setLoop(enabled: Boolean, startFrac: Float, endFrac: Float, repeats: Int = 0) {
        loopEnabled = enabled
        loopStartFrac = startFrac.coerceIn(0f, 0.98f)
        loopEndFrac = endFrac.coerceIn(loopStartFrac + 0.02f, 1f)
        maxRepeats = repeats.coerceAtLeast(0)
    }

    fun setGain(level: Float) {
        gain = level.coerceIn(0f, 1.5f)
    }

    fun seekToFraction(fraction: Float, totalFrames: Int) {
        currentFrame = (fraction.coerceIn(0f, 0.99f) * totalFrames.coerceAtLeast(1)).toInt()
    }

    fun start(
        scope: CoroutineScope,
        pcm: ShortArray,
        totalFrames: Int,
        sampleRate: Int = STUDIO_SAMPLE_RATE,
        onProgress: (fraction: Float, playing: Boolean) -> Unit
    ) {
        stop()
        val safeFrames = min(totalFrames, pcm.size / 2)
        if (safeFrames <= 0) return
        if (currentFrame >= safeFrames || currentFrame < 0) currentFrame = 0
        val myToken = playToken.incrementAndGet()
        isPlayingFlag = true

        fun postProgress(fraction: Float, playing: Boolean) {
            if (playToken.get() != myToken) return
            mainHandler.post {
                if (playToken.get() == myToken) onProgress(fraction, playing)
            }
        }

        job = scope.launch(Dispatchers.Default) {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                if (playToken.get() == myToken) isPlayingFlag = false
                postProgress(currentFrame.toFloat() / safeFrames.coerceAtLeast(1), false)
                return@launch
            }
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf.coerceAtLeast(8192))
                    .build()
            }.getOrNull()

            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { track?.release() }
                if (playToken.get() == myToken) isPlayingFlag = false
                postProgress(currentFrame.toFloat() / safeFrames.coerceAtLeast(1), false)
                return@launch
            }

            try {
                track.play()
                val chunkFrames = 1024
                val outBuf = ShortArray(chunkFrames * 2)
                var report = 0
                var repeatCount = 0

                while (isActive && playToken.get() == myToken && currentFrame < safeFrames) {
                    val loopStart = if (loopEnabled) (loopStartFrac * safeFrames).toInt() else 0
                    val loopEnd = if (loopEnabled) (loopEndFrac * safeFrames).toInt().coerceAtMost(safeFrames) else safeFrames
                    val endLimit = if (loopEnabled) loopEnd else safeFrames
                    val count = min(chunkFrames, (endLimit - currentFrame).coerceAtLeast(0))
                    if (count <= 0) {
                        if (loopEnabled && (maxRepeats == 0 || repeatCount < maxRepeats)) {
                            repeatCount++
                            currentFrame = loopStart
                            continue
                        } else break
                    }

                    val g = gain
                    val base = currentFrame * 2
                    if (kotlin.math.abs(g - 1f) < 0.01f) {
                        System.arraycopy(pcm, base, outBuf, 0, count * 2)
                    } else {
                        for (i in 0 until count * 2) {
                            outBuf[i] = AudioPcmDecoder.softLimit((pcm[base + i] / 32768.0) * g)
                        }
                    }
                    val written = track.write(outBuf, 0, count * 2)
                    if (written <= 0) break
                    currentFrame += written / 2

                    if (loopEnabled && currentFrame >= loopEnd && (maxRepeats == 0 || repeatCount < maxRepeats)) {
                        repeatCount++
                        currentFrame = loopStart
                    }
                    report++
                    if (report >= 3) {
                        report = 0
                        postProgress(currentFrame.toFloat() / safeFrames.coerceAtLeast(1), true)
                    }
                }
                if (currentFrame >= safeFrames) currentFrame = 0
            } finally {
                if (playToken.get() == myToken) isPlayingFlag = false
                runCatching { track.stop() }
                runCatching { track.release() }
                postProgress(currentFrame.toFloat() / safeFrames.coerceAtLeast(1), false)
            }
        }
    }

    fun stop() {
        playToken.incrementAndGet()
        job?.cancel()
        job = null
        isPlayingFlag = false
    }
}
