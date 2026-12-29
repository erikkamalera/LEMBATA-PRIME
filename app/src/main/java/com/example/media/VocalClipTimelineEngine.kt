package com.example.media

import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

data class VocalTakeBookmark(
    val id: String = UUID.randomUUID().toString(),
    val positionMs: Long,
    val label: String
)

data class VocalClipSegment(
    val id: String = UUID.randomUUID().toString(),
    val sourceSamples: ShortArray,
    val trimStartSample: Int = 0,
    val trimEndSample: Int = sourceSamples.size,
    val timelineStartSample: Int = 0,
    val gain: Float = 1.0f,
    val fadeInMs: Int = 10,
    val fadeOutMs: Int = 12,
    val isMuted: Boolean = false,
    val reverse: Boolean = false,
    val label: String = "Klip 1"
) {
    val activeLength: Int
        get() = (trimEndSample - trimStartSample).coerceAtLeast(0)

    val timelineEndSample: Int
        get() = timelineStartSample + activeLength

    fun startMs(sampleRate: Int = STUDIO_SAMPLE_RATE): Long =
        (timelineStartSample.toLong() * 1000L) / sampleRate.coerceAtLeast(1)

    fun endMs(sampleRate: Int = STUDIO_SAMPLE_RATE): Long =
        (timelineEndSample.toLong() * 1000L) / sampleRate.coerceAtLeast(1)

    fun durationMs(sampleRate: Int = STUDIO_SAMPLE_RATE): Long =
        (activeLength.toLong() * 1000L) / sampleRate.coerceAtLeast(1)
}

data class VocalClipTimelineState(
    val clips: List<VocalClipSegment> = emptyList(),
    val selectedClipId: String? = null,
    val playheadMs: Long = 0L,
    val bookmarks: List<VocalTakeBookmark> = emptyList()
) {
    val selectedClip: VocalClipSegment?
        get() = clips.firstOrNull { it.id == selectedClipId } ?: clips.firstOrNull()

    fun totalDurationMs(sampleRate: Int = STUDIO_SAMPLE_RATE): Long {
        val maxEnd = clips.maxOfOrNull { it.timelineEndSample } ?: 0
        return (maxEnd.toLong() * 1000L) / sampleRate.coerceAtLeast(1)
    }

    fun activeClipCount(): Int = clips.count { !it.isMuted && it.activeLength > 0 }
}

/**
 * Pure non-destructive multi-clip timeline engine for the Vocal Recorder booth.
 * Supports Split (belah), Trim Head/Tail (potong), Shift/Nudge (geser), Ripple Snap (rapatkan),
 * Duplicate, Mute, Reverse, Gain/Fade envelopes, Auto-Trim Silence, Normalize, and Undo/Redo snapshots.
 */
object VocalClipTimelineEngine {

    private const val MIN_CLIP_SAMPLES = 2205 // ~50 ms @ 44.1 kHz

    fun fromFullTake(
        samples: ShortArray,
        label: String = "Klip 1",
        bookmarks: List<VocalTakeBookmark> = emptyList()
    ): VocalClipTimelineState {
        if (samples.isEmpty()) {
            return VocalClipTimelineState(bookmarks = bookmarks)
        }
        val first = VocalClipSegment(
            sourceSamples = samples,
            trimStartSample = 0,
            trimEndSample = samples.size,
            timelineStartSample = 0,
            gain = 1.0f,
            fadeInMs = 10,
            fadeOutMs = 14,
            label = label
        )
        return VocalClipTimelineState(
            clips = listOf(first),
            selectedClipId = first.id,
            playheadMs = 0L,
            bookmarks = bookmarks
        )
    }

    fun splitAtMs(
        state: VocalClipTimelineState,
        splitMs: Long,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): Pair<VocalClipTimelineState, Boolean> {
        val splitSample = ((splitMs.coerceAtLeast(0L) * sampleRate) / 1000L).toInt()
        val target = state.clips.firstOrNull { clip ->
            splitSample > clip.timelineStartSample + MIN_CLIP_SAMPLES &&
                splitSample < clip.timelineEndSample - MIN_CLIP_SAMPLES
        } ?: return state to false

        val offsetInActive = splitSample - target.timelineStartSample
        val leftEnd = target.trimStartSample + offsetInActive
        val nextNum = state.clips.size + 1

        val left = target.copy(
            trimEndSample = leftEnd,
            fadeOutMs = target.fadeOutMs.coerceAtMost(25).coerceAtLeast(6)
        )
        val right = target.copy(
            id = UUID.randomUUID().toString(),
            trimStartSample = leftEnd,
            timelineStartSample = splitSample,
            fadeInMs = target.fadeInMs.coerceAtMost(25).coerceAtLeast(6),
            label = "Klip $nextNum"
        )
        val out = state.clips.flatMap { if (it.id == target.id) listOf(left, right) else listOf(it) }
            .sortedBy { it.timelineStartSample }
        return state.copy(clips = out, selectedClipId = right.id) to true
    }

    /** Splits clips cleanly at every pinned live bookmark timestamp in one tap. */
    fun splitAtAllBookmarks(
        state: VocalClipTimelineState,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): Pair<VocalClipTimelineState, Int> {
        if (state.bookmarks.isEmpty() || state.clips.isEmpty()) return state to 0
        var cur = state
        var splits = 0
        val sortedTimes = state.bookmarks.map { it.positionMs }.distinct().sorted()
        for (ms in sortedTimes) {
            val (next, ok) = splitAtMs(cur, ms, sampleRate)
            if (ok) {
                cur = next
                splits++
            }
        }
        return cur to splits
    }

    /** Applies gentle click-free cosine fades across every clip on the timeline. */
    fun smoothFadeAllClips(
        state: VocalClipTimelineState,
        fadeInMs: Int = 16,
        fadeOutMs: Int = 22
    ): VocalClipTimelineState {
        return state.copy(
            clips = state.clips.map { clip ->
                clip.copy(
                    fadeInMs = clip.fadeInMs.coerceAtLeast(fadeInMs),
                    fadeOutMs = clip.fadeOutMs.coerceAtLeast(fadeOutMs)
                )
            }
        )
    }

    fun trimHeadToPlayhead(
        state: VocalClipTimelineState,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): Pair<VocalClipTimelineState, Boolean> {
        val clip = state.selectedClip ?: return state to false
        val splitSample = ((state.playheadMs.coerceAtLeast(0L) * sampleRate) / 1000L).toInt()
        if (splitSample <= clip.timelineStartSample + 200 ||
            splitSample >= clip.timelineEndSample - MIN_CLIP_SAMPLES
        ) {
            return state to false
        }
        val delta = splitSample - clip.timelineStartSample
        val updated = clip.copy(
            trimStartSample = clip.trimStartSample + delta,
            timelineStartSample = splitSample,
            fadeInMs = clip.fadeInMs.coerceAtLeast(8)
        )
        return state.copy(
            clips = state.clips.map { if (it.id == clip.id) updated else it }
        ) to true
    }

    fun trimTailToPlayhead(
        state: VocalClipTimelineState,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): Pair<VocalClipTimelineState, Boolean> {
        val clip = state.selectedClip ?: return state to false
        val splitSample = ((state.playheadMs.coerceAtLeast(0L) * sampleRate) / 1000L).toInt()
        if (splitSample <= clip.timelineStartSample + MIN_CLIP_SAMPLES ||
            splitSample >= clip.timelineEndSample - 200
        ) {
            return state to false
        }
        val newLength = splitSample - clip.timelineStartSample
        val updated = clip.copy(
            trimEndSample = clip.trimStartSample + newLength,
            fadeOutMs = clip.fadeOutMs.coerceAtLeast(8)
        )
        return state.copy(
            clips = state.clips.map { if (it.id == clip.id) updated else it }
        ) to true
    }

    fun trimEdgeBySamples(
        state: VocalClipTimelineState,
        clipId: String,
        trimStartDelta: Int,
        trimEndDelta: Int
    ): VocalClipTimelineState {
        val out = state.clips.map { clip ->
            if (clip.id != clipId) return@map clip
            val newTrimStart = (clip.trimStartSample + trimStartDelta)
                .coerceIn(0, (clip.trimEndSample - MIN_CLIP_SAMPLES).coerceAtLeast(0))
            val actualStartDelta = newTrimStart - clip.trimStartSample
            val newTrimEnd = (clip.trimEndSample + trimEndDelta)
                .coerceIn((newTrimStart + MIN_CLIP_SAMPLES).coerceAtMost(clip.sourceSamples.size), clip.sourceSamples.size)
            val newTimelineStart = (clip.timelineStartSample + actualStartDelta).coerceAtLeast(0)
            clip.copy(
                trimStartSample = newTrimStart,
                trimEndSample = newTrimEnd,
                timelineStartSample = newTimelineStart
            )
        }.sortedBy { it.timelineStartSample }
        return state.copy(clips = out)
    }

    fun shiftClipMs(
        state: VocalClipTimelineState,
        clipId: String,
        deltaMs: Long,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): VocalClipTimelineState {
        val deltaSamples = ((deltaMs * sampleRate) / 1000L).toInt()
        if (deltaSamples == 0) return state
        val out = state.clips.map { clip ->
            if (clip.id != clipId) clip
            else clip.copy(timelineStartSample = (clip.timelineStartSample + deltaSamples).coerceAtLeast(0))
        }.sortedBy { it.timelineStartSample }
        return state.copy(clips = out)
    }

    fun rippleCloseGap(
        state: VocalClipTimelineState,
        clipId: String
    ): Pair<VocalClipTimelineState, Boolean> {
        val sorted = state.clips.sortedBy { it.timelineStartSample }
        val idx = sorted.indexOfFirst { it.id == clipId }
        if (idx < 0) return state to false
        val targetStart = if (idx == 0) 0 else sorted[idx - 1].timelineEndSample
        val cur = sorted[idx]
        if (cur.timelineStartSample == targetStart) return state to false
        val out = sorted.mapIndexed { i, c ->
            if (i == idx) c.copy(timelineStartSample = targetStart) else c
        }
        return state.copy(clips = out) to true
    }

    fun ripplePackAll(state: VocalClipTimelineState): Pair<VocalClipTimelineState, Boolean> {
        val sorted = state.clips.sortedBy { it.timelineStartSample }
        var cursor = 0
        var changed = false
        val out = sorted.map { clip ->
            if (clip.timelineStartSample != cursor) changed = true
            val shifted = clip.copy(timelineStartSample = cursor)
            cursor += shifted.activeLength
            shifted
        }
        return state.copy(clips = out) to changed
    }

    fun duplicateClip(
        state: VocalClipTimelineState,
        clipId: String
    ): VocalClipTimelineState {
        val src = state.clips.firstOrNull { it.id == clipId } ?: return state
        val copy = src.copy(
            id = UUID.randomUUID().toString(),
            timelineStartSample = src.timelineEndSample,
            label = "${src.label} (2)"
        )
        val out = (state.clips + copy).sortedBy { it.timelineStartSample }
        return state.copy(clips = out, selectedClipId = copy.id)
    }

    fun deleteClip(
        state: VocalClipTimelineState,
        clipId: String
    ): VocalClipTimelineState {
        val remaining = state.clips.filterNot { it.id == clipId }.sortedBy { it.timelineStartSample }
        val nextSel = if (state.selectedClipId == clipId) remaining.firstOrNull()?.id else state.selectedClipId
        return state.copy(clips = remaining, selectedClipId = nextSel)
    }

    fun toggleMuteClip(state: VocalClipTimelineState, clipId: String): VocalClipTimelineState {
        return state.copy(
            clips = state.clips.map { if (it.id == clipId) it.copy(isMuted = !it.isMuted) else it }
        )
    }

    fun toggleReverseClip(state: VocalClipTimelineState, clipId: String): VocalClipTimelineState {
        return state.copy(
            clips = state.clips.map { if (it.id == clipId) it.copy(reverse = !it.reverse) else it }
        )
    }

    fun updateClipMix(
        state: VocalClipTimelineState,
        clipId: String,
        gain: Float? = null,
        fadeInMs: Int? = null,
        fadeOutMs: Int? = null
    ): VocalClipTimelineState {
        return state.copy(
            clips = state.clips.map { clip ->
                if (clip.id != clipId) clip
                else clip.copy(
                    gain = (gain ?: clip.gain).coerceIn(0.2f, 2.5f),
                    fadeInMs = (fadeInMs ?: clip.fadeInMs).coerceIn(0, 600),
                    fadeOutMs = (fadeOutMs ?: clip.fadeOutMs).coerceIn(0, 600)
                )
            }
        )
    }

    fun normalizeClipGain(
        state: VocalClipTimelineState,
        clipId: String,
        targetPeakDb: Float = -1.5f
    ): Pair<VocalClipTimelineState, Float?> {
        val clip = state.clips.firstOrNull { it.id == clipId } ?: return state to null
        if (clip.activeLength == 0) return state to null
        var peak = 0
        for (i in clip.trimStartSample until clip.trimEndSample.coerceAtMost(clip.sourceSamples.size)) {
            val a = abs(clip.sourceSamples[i].toInt())
            if (a > peak) peak = a
        }
        if (peak < 200) return state to null
        val targetNorm = 10.0.pow(targetPeakDb / 20.0).toFloat()
        val curNorm = peak / 32768f
        val newGain = (targetNorm / curNorm).coerceIn(0.35f, 2.5f)
        val next = state.copy(
            clips = state.clips.map { if (it.id == clipId) it.copy(gain = newGain) else it }
        )
        return next to newGain
    }

    fun autoTrimSilence(
        state: VocalClipTimelineState,
        sampleRate: Int = STUDIO_SAMPLE_RATE,
        thresholdDb: Float = -38f
    ): Pair<VocalClipTimelineState, Int> {
        val thresholdAbs = (32768.0 * 10.0.pow(thresholdDb / 20.0)).toInt().coerceAtLeast(180)
        val pad = (sampleRate * 0.04).toInt() // 40 ms breath cushion
        var trimmedCount = 0
        val out = state.clips.map { clip ->
            val src = clip.sourceSamples
            val start = clip.trimStartSample.coerceIn(0, src.size)
            val end = clip.trimEndSample.coerceIn(start, src.size)
            if (end - start <= MIN_CLIP_SAMPLES + pad * 2) return@map clip

            var firstLoud = start
            while (firstLoud < end && abs(src[firstLoud].toInt()) < thresholdAbs) firstLoud++
            var lastLoud = end - 1
            while (lastLoud > firstLoud && abs(src[lastLoud].toInt()) < thresholdAbs) lastLoud--

            if (firstLoud >= lastLoud) return@map clip
            val newStart = (firstLoud - pad).coerceIn(start, end - MIN_CLIP_SAMPLES)
            val newEnd = (lastLoud + pad).coerceIn(newStart + MIN_CLIP_SAMPLES, end)
            if (newStart - start > pad || end - newEnd > pad) {
                trimmedCount++
                val startDelta = newStart - start
                clip.copy(
                    trimStartSample = newStart,
                    trimEndSample = newEnd,
                    timelineStartSample = (clip.timelineStartSample + startDelta).coerceAtLeast(0),
                    fadeInMs = clip.fadeInMs.coerceAtLeast(10),
                    fadeOutMs = clip.fadeOutMs.coerceAtLeast(14)
                )
            } else clip
        }.sortedBy { it.timelineStartSample }
        return state.copy(clips = out) to trimmedCount
    }

    fun computeClipWaveformPeaks(
        clip: VocalClipSegment,
        barCount: Int
    ): FloatArray {
        val safeBars = barCount.coerceIn(4, 240)
        val out = FloatArray(safeBars)
        val len = clip.activeLength
        if (len <= 0) return out
        val src = clip.sourceSamples
        val baseStart = clip.trimStartSample.coerceIn(0, src.lastIndex.coerceAtLeast(0))
        val step = len.toDouble() / safeBars
        for (b in 0 until safeBars) {
            val from = (b * step).toInt()
            val to = min(len, max(from + 1, ((b + 1) * step).toInt()))
            var peak = 0
            val stride = max(1, (to - from) / 48)
            var i = from
            while (i < to) {
                val srcIdx = if (clip.reverse) {
                    (clip.trimEndSample - 1 - i).coerceIn(0, src.lastIndex)
                } else {
                    (baseStart + i).coerceIn(0, src.lastIndex)
                }
                val a = abs(src[srcIdx].toInt())
                if (a > peak) peak = a
                i += stride
            }
            out[b] = ((peak / 32768f) * clip.gain).coerceIn(0.05f, 1f)
        }
        return out
    }

    /**
     * Renders the complete edited clip timeline (non-muted clips, gain, cosine fades,
     * reverse, overlaps summed and soft-limited) into a single 44.1 kHz mono PCM buffer.
     */
    fun renderTimelinePcm(
        clips: List<VocalClipSegment>,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): ShortArray {
        val active = clips.filter { !it.isMuted && it.activeLength > 0 }
        if (active.isEmpty()) return ShortArray(0)
        val totalLen = active.maxOf { it.timelineEndSample }.coerceAtLeast(1)
        val accum = FloatArray(totalLen)

        for (clip in active) {
            val len = clip.activeLength
            val src = clip.sourceSamples
            val fadeInLen = min(len / 2, (clip.fadeInMs * sampleRate) / 1000).coerceAtLeast(0)
            val fadeOutLen = min(len / 2, (clip.fadeOutMs * sampleRate) / 1000).coerceAtLeast(0)
            val gain = clip.gain
            val tlStart = clip.timelineStartSample
            val tStart = clip.trimStartSample
            val tEnd = clip.trimEndSample

            for (i in 0 until len) {
                val dstIdx = tlStart + i
                if (dstIdx !in accum.indices) continue
                val srcIdx = if (clip.reverse) {
                    (tEnd - 1 - i).coerceIn(0, src.lastIndex)
                } else {
                    (tStart + i).coerceIn(0, src.lastIndex)
                }
                var env = gain
                if (fadeInLen > 0 && i < fadeInLen) {
                    env *= (0.5 * (1.0 - cos(PI * i / fadeInLen))).toFloat()
                }
                val fromEnd = len - 1 - i
                if (fadeOutLen > 0 && fromEnd < fadeOutLen) {
                    env *= (0.5 * (1.0 - cos(PI * fromEnd / fadeOutLen))).toFloat()
                }
                accum[dstIdx] += (src[srcIdx] / 32768f) * env
            }
        }

        return ShortArray(totalLen) { i ->
            AudioPcmDecoder.softLimit(accum[i].toDouble())
        }
    }

    fun computeQualityForPcm(
        mono: ShortArray,
        sampleRate: Int = STUDIO_SAMPLE_RATE,
        activeMicLabel: String = "Editor Klip",
        noiseFloorDb: Float? = null
    ): VocalTakeQualityReport {
        val durMs = (mono.size * 1000L) / sampleRate.coerceAtLeast(1)
        if (mono.isEmpty()) {
            return VocalTakeQualityReport(0, "Kosong", -60f, -60f, 0f, 0, 0L, activeMicLabel, "Tidak ada klip aktif.")
        }
        var peakAbs = 0
        var sumSq = 0.0
        var clipped = 0
        val winSize = (sampleRate / 20).coerceAtLeast(256)
        val frameRms = ArrayList<Double>((mono.size / winSize) + 1)
        var i = 0
        while (i < mono.size) {
            val end = min(mono.size, i + winSize)
            var wSq = 0.0
            for (j in i until end) {
                val v = mono[j].toInt()
                val av = abs(v)
                if (av > peakAbs) peakAbs = av
                if (av >= 31900) clipped++
                val nv = v / 32768.0
                sumSq += nv * nv
                wSq += nv * nv
            }
            frameRms.add(sqrt(wSq / (end - i).coerceAtLeast(1)))
            i = end
        }
        val peakDb = (20f * log10((peakAbs / 32768f).coerceAtLeast(1e-5f))).coerceIn(-60f, 0f)
        val rmsDb = (20f * log10(sqrt(sumSq / mono.size.coerceAtLeast(1)).toFloat().coerceAtLeast(1e-5f))).coerceIn(-60f, 0f)
        val sorted = frameRms.sorted()
        val p15 = sorted.getOrElse((sorted.size * 0.15).toInt().coerceIn(0, sorted.lastIndex)) { 0.002 }
        val p90 = sorted.getOrElse((sorted.size * 0.90).toInt().coerceIn(0, sorted.lastIndex)) { 0.1 }
        val floorDb = noiseFloorDb ?: (20f * log10(p15.coerceAtLeast(1e-5).toFloat())).coerceIn(-65f, -15f)
        val voiceDb = (20f * log10(p90.coerceAtLeast(1e-5).toFloat())).coerceIn(-60f, 0f)
        val snrDb = (voiceDb - floorDb).coerceIn(0f, 48f)

        var score = 100
        if (clipped > 30) score -= 24 else if (clipped > 5) score -= 10
        if (peakDb < -20f) score -= 16 else if (peakDb > -0.6f) score -= 8
        if (rmsDb < -34f) score -= 12
        if (snrDb < 10f) score -= 20 else if (snrDb < 16f) score -= 8
        score = score.coerceIn(25, 100)

        val rating = when {
            score >= 82 -> "Sangat Baik"
            score >= 62 -> "Baik"
            else -> "Perlu Cek"
        }
        val tip = when {
            clipped > 25 -> "Ada klip agak keras ($clipped sampel). Turunkan Volume Klip sedikit."
            peakDb < -18f -> "Volume masih agak pelan. Tekan Normalisasi pada klip utama."
            snrDb < 12f -> "Potong bagian hening awal/akhir agar SNR lebih bersih."
            else -> "Susunan klip rapi & jernih! Siap disimpan ke WAV atau lanjut Koreksi Nada."
        }
        return VocalTakeQualityReport(
            score = score,
            ratingLabel = rating,
            peakDb = peakDb,
            rmsDb = rmsDb,
            estimatedSnrDb = snrDb,
            clippedSamples = clipped,
            durationMs = durMs,
            activeMicLabel = activeMicLabel,
            recommendation = tip
        )
    }
}
