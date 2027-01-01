package com.example.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.min

/**
 * Shared leak-free 44.1 kHz stereo/mono PCM preview player used by Pitch Correction,
 * Vocal Mixing, and Audio Mastering screens for instant A/B auditioning.
 *
 * Uses a monotonic playToken so cancelling an old track to switch A/B immediately
 * never invokes a stale onFinished() that would clobber the active UI state,
 * and reports hardware-accurate playbackHeadPosition on Dispatchers.Main.
 */
class StudioPcmPreviewPlayer {
    private var playJob: Job? = null
    private val playToken = AtomicInteger(0)
    @Volatile private var active = false

    fun playStereo(
        scope: CoroutineScope,
        stereoPcm: ShortArray,
        startMs: Long = 0L,
        sampleRate: Int = STUDIO_SAMPLE_RATE,
        onPositionMs: (Long) -> Unit = {},
        onFinished: () -> Unit = {}
    ) {
        val myToken = playToken.incrementAndGet()
        playJob?.cancel()
        if (stereoPcm.size < 4) {
            active = false
            onFinished()
            return
        }
        active = true
        val totalFrames = stereoPcm.size / 2
        val startFrame = ((startMs.coerceAtLeast(0L) * sampleRate) / 1000L).toInt()
            .coerceIn(0, (totalFrames - 1).coerceAtLeast(0))

        playJob = scope.launch(Dispatchers.Default) {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(8192)
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val fmt = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .build()
            val track = runCatching {
                AudioTrack(attrs, fmt, minBuf * 2, AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE)
            }.getOrNull()
            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { track?.release() }
                if (playToken.get() == myToken) {
                    active = false
                    withContext(Dispatchers.Main) { onFinished() }
                }
                return@launch
            }

            val chunkFrames = 2048
            var pos = startFrame
            try {
                track.play()
                while (isActive && active && playToken.get() == myToken && pos < totalFrames) {
                    val count = min(chunkFrames, totalFrames - pos)
                    var offsetShorts = pos * 2
                    val targetEndShorts = offsetShorts + count * 2
                    var writeFailed = false
                    while (isActive && active && playToken.get() == myToken && offsetShorts < targetEndShorts) {
                        val remainingShorts = targetEndShorts - offsetShorts
                        val written = track.write(stereoPcm, offsetShorts, remainingShorts)
                        if (written <= 0) {
                            writeFailed = true
                            break
                        }
                        offsetShorts += written
                    }
                    if (writeFailed) break
                    pos = (offsetShorts / 2).coerceAtMost(totalFrames)
                    val headFrames = runCatching { track.playbackHeadPosition.toLong() }.getOrDefault(0L)
                        .coerceAtLeast(0L)
                    val reportedFrame = (startFrame + headFrames).coerceIn(startFrame.toLong(), totalFrames.toLong())
                    val ms = (reportedFrame * 1000L) / sampleRate
                    withContext(Dispatchers.Main) {
                        if (playToken.get() == myToken) onPositionMs(ms)
                    }
                }
                // Wait briefly for hardware buffer tail when playing naturally to end
                if (isActive && active && playToken.get() == myToken) {
                    val finalMs = (totalFrames.toLong() * 1000L) / sampleRate
                    withContext(Dispatchers.Main) {
                        if (playToken.get() == myToken) onPositionMs(finalMs)
                    }
                }
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
                if (playToken.get() == myToken) {
                    active = false
                    withContext(Dispatchers.Main) {
                        if (playToken.get() == myToken) onFinished()
                    }
                }
            }
        }
    }

    fun playMono(
        scope: CoroutineScope,
        monoPcm: ShortArray,
        startMs: Long = 0L,
        sampleRate: Int = STUDIO_SAMPLE_RATE,
        onPositionMs: (Long) -> Unit = {},
        onFinished: () -> Unit = {}
    ) {
        val stereo = ShortArray(monoPcm.size * 2)
        for (i in monoPcm.indices) {
            val s = monoPcm[i]
            stereo[i * 2] = s
            stereo[i * 2 + 1] = s
        }
        playStereo(scope, stereo, startMs, sampleRate, onPositionMs, onFinished)
    }

    fun stop() {
        playToken.incrementAndGet()
        active = false
        playJob?.cancel()
        playJob = null
    }
}
