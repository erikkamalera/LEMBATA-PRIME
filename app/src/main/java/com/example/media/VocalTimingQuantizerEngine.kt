package com.example.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class BeatGridDivision(val label: String, val subdiv: Int) {
    QUARTER("1/4 Ketukan", 1),
    EIGHTH("1/8 Rapat", 2)
}

data class BeatGridResult(
    val bpm: Float,
    val beatPeriodMs: Float,
    val firstBeatMs: Long,
    val confidence: Float,
    val beatTimesMs: List<Long>,
    val halfBeatTimesMs: List<Long>,
    val musicWaveform: FloatArray,
    val karaokeStartMs: Long = 0L
)

data class VocalBeatDrift(
    val onsetMs: Long,
    val targetGridMs: Long,
    /** Positive = vocal too early (shift later); Negative = vocal too late (shift earlier). */
    val shiftMs: Int,
    val isOffBeat: Boolean,
    val energy: Float
)

data class BeatQuantizeSummary(
    val bpm: Float,
    val fixedCount: Int,
    val totalOnsets: Int,
    val avgDriftBeforeMs: Int,
    val avgDriftAfterMs: Int,
    val recommendedGlobalOffsetDeltaMs: Int
)

/**
 * Sample-accurate vocal beat detection & natural WSOLA timing quantizer:
 * 1) Extracts the aligned karaoke music slice (starting at exact karaokeStartFrame)
 *    and computes BPM, phase, and beat grid markers using dual-band spectral flux.
 * 2) Computes the aligned music waveform for direct display inside the Pitch Correction canvas.
 * 3) Detects vocal syllable/phrase onsets and measures ms drift against the music beat grid.
 * 4) Smoothly warps drifting vocal syllables onto the grid via pitch-preserving WSOLA
 *    (strictly bounded 0.82x..1.22x local tempo stretch so singing stays natural).
 */
object VocalTimingQuantizerEngine {

    private const val FRAME_SIZE = 1024
    private const val HOP_SIZE = 512 // ~11.6 ms @ 44.1 kHz
    private const val MIN_BPM = 60f
    private const val MAX_BPM = 190f

    /**
     * Extracts a normalized waveform for the exact karaoke backing segment aligned to the vocal take.
     */
    fun buildAlignedMusicWaveform(
        karaokeStereo: ShortArray,
        karaokeStartFrame: Int,
        vocalLengthFrames: Int,
        bins: Int = 180
    ): FloatArray {
        val kTotal = karaokeStereo.size / 2
        if (kTotal < 64 || vocalLengthFrames < 64 || bins <= 0) return FloatArray(0)
        val kStart = karaokeStartFrame.coerceIn(0, max(0, kTotal - 1))
        val out = FloatArray(bins)
        val framesPerBin = max(1, vocalLengthFrames / bins)
        var maxAmp = 1e-4f
        for (b in 0 until bins) {
            val s = kStart + b * framesPerBin
            val e = min(kTotal, s + framesPerBin)
            var peak = 0f
            val step = max(1, (e - s) / 160)
            var i = s
            while (i < e) {
                val l = abs(karaokeStereo[i * 2] / 32768f)
                val r = abs(karaokeStereo[i * 2 + 1] / 32768f)
                val m = (l + r) * 0.5f
                if (m > peak) peak = m
                i += step
            }
            out[b] = peak
            if (peak > maxAmp) maxAmp = peak
        }
        for (b in 0 until bins) {
            out[b] = (out[b] / maxAmp).coerceIn(0.05f, 1f)
        }
        return out
    }

    /**
     * Detects the BPM, beat phase, and exact beat marker positions of the aligned karaoke slice.
     */
    suspend fun detectBeatGrid(
        karaokeStereo: ShortArray,
        karaokeStartFrame: Int,
        vocalLengthFrames: Int,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): BeatGridResult? = withContext(Dispatchers.Default) {
        val kTotal = karaokeStereo.size / 2
        val kStart = karaokeStartFrame.coerceIn(0, max(0, kTotal - 1))
        val available = min(vocalLengthFrames, kTotal - kStart)
        if (available < sampleRate * 2) return@withContext null

        val waveform = buildAlignedMusicWaveform(karaokeStereo, kStart, vocalLengthFrames, bins = 220)
        val numHops = ((available - FRAME_SIZE) / HOP_SIZE).coerceAtLeast(1)
        val hann = FloatArray(FRAME_SIZE) { i -> (0.5f * (1f - cos(2.0 * PI * i / (FRAME_SIZE - 1)))).toFloat() }
        val lpfAlpha = (2.0 * PI * 185.0 / sampleRate).coerceIn(0.001, 0.5).toFloat()
        var lpState = 0f
        var prevLow = 0f
        var prevHigh = 0f

        val rawOnset = FloatArray(numHops)
        for (h in 0 until numHops) {
            val base = kStart + h * HOP_SIZE
            var eLow = 0.0
            var eHigh = 0.0
            var i = 0
            while (i < FRAME_SIZE) {
                val idx = (base + i) * 2
                val mono = (karaokeStereo[idx] + karaokeStereo[idx + 1]) * (0.5f / 32768f)
                val w = mono * hann[i]
                lpState += lpfAlpha * (mono - lpState)
                val lp = lpState * hann[i]
                val hp = w - lp
                eLow += lp * lp
                eHigh += hp * hp
                i += 2
            }
            val lowMag = ln(1.0 + 36.0 * sqrt(eLow / (FRAME_SIZE / 2))).toFloat()
            val highMag = ln(1.0 + 30.0 * sqrt(eHigh / (FRAME_SIZE / 2))).toFloat()
            val dLow = (lowMag - prevLow).coerceAtLeast(0f)
            val dHigh = (highMag - prevHigh).coerceAtLeast(0f)
            rawOnset[h] = dLow * 0.62f + dHigh * 0.38f
            prevLow = lowMag
            prevHigh = highMag
        }

        val hopRate = sampleRate.toFloat() / HOP_SIZE.toFloat()
        val normOnset = adaptiveNormalize(rawOnset, halfWin = (hopRate * 0.45f).toInt().coerceAtLeast(8))

        val minLag = max(12, (hopRate * 60f / MAX_BPM).toInt())
        val maxLag = min(numHops / 2, (hopRate * 60f / MIN_BPM).toInt() + 1)
        if (maxLag <= minLag + 2) return@withContext null

        val acfMax = min(numHops - 1, maxLag * 2 + 4)
        val acf = FloatArray(acfMax + 2)
        for (lag in minLag / 2..acfMax) {
            var sum = 0.0
            val lim = numHops - lag
            var n = 0
            while (n < lim) {
                sum += normOnset[n].toDouble() * normOnset[n + lag].toDouble()
                n++
            }
            acf[lag] = (sum / max(1, lim)).toFloat()
        }

        val scores = FloatArray(maxLag + 2)
        var bestLag = minLag
        var bestScore = -1f
        var secondScore = 0f
        for (lag in minLag..maxLag) {
            val bpm = hopRate * 60f / lag
            val c1 = acf[lag]
            val c2 = if (lag * 2 < acf.size) acf[lag * 2] else 0f
            val ch = if (lag / 2 >= 1) acf[lag / 2] else 0f
            val comb = c1 * 0.58f + c2 * 0.30f + ch * 0.12f
            val octDist = ln((bpm / 118f).toDouble()) / ln(2.0)
            val prior = exp(-(octDist * octDist) / (2.0 * 0.58 * 0.58)).toFloat()
            val s = (comb * (0.72f + 0.28f * prior)).coerceAtLeast(0f)
            scores[lag] = s
            if (s > bestScore) {
                secondScore = bestScore
                bestScore = s
                bestLag = lag
            } else if (s > secondScore && abs(lag - bestLag) > 3) {
                secondScore = s
            }
        }

        val yL = scores[(bestLag - 1).coerceAtLeast(minLag)]
        val yC = scores[bestLag]
        val yR = scores[(bestLag + 1).coerceAtMost(maxLag)]
        val denom = (yL - 2f * yC + yR)
        val delta = if (abs(denom) > 1e-6f) (0.5f * (yL - yR) / denom).coerceIn(-0.5f, 0.5f) else 0f
        val refinedLag = (bestLag + delta).coerceAtLeast(minLag.toFloat())
        val finalBpm = ((hopRate * 60f / refinedLag).coerceIn(MIN_BPM, MAX_BPM) * 10f).roundToInt() / 10f
        val beatPeriodMs = 60_000f / finalBpm

        // Find optimal downbeat phase inside the aligned karaoke slice (with parabolic sub-hop refinement)
        val periodHops = hopRate * 60f / finalBpm
        val phaseSteps = periodHops.toInt().coerceAtLeast(1)
        val phaseScores = FloatArray(phaseSteps)
        var bestPhase = 0
        var bestPhaseScore = -1f
        for (ph in 0 until phaseSteps) {
            var sum = 0f
            var cnt = 0
            var pos = ph.toFloat()
            while (pos.toInt() < numHops && cnt < 64) {
                sum += normOnset[pos.toInt()]
                pos += periodHops
                cnt++
            }
            val avg = if (cnt > 0) sum / cnt else 0f
            phaseScores[ph] = avg
            if (avg > bestPhaseScore) {
                bestPhaseScore = avg
                bestPhase = ph
            }
        }
        val pL = phaseScores[(bestPhase - 1 + phaseSteps) % phaseSteps]
        val pC = phaseScores[bestPhase]
        val pR = phaseScores[(bestPhase + 1) % phaseSteps]
        val pDenom = (pL - 2f * pC + pR)
        val pDelta = if (abs(pDenom) > 1e-6f) (0.5f * (pL - pR) / pDenom).coerceIn(-0.5f, 0.5f) else 0f
        val refinedPhase = (bestPhase + pDelta).let {
            if (it < 0f) it + phaseSteps else if (it >= phaseSteps) it - phaseSteps else it
        }

        val firstBeatMs = ((refinedPhase * 1000f) / hopRate).toLong().coerceIn(0L, beatPeriodMs.toLong())
        val totalMs = (vocalLengthFrames * 1000L) / sampleRate
        val gridEndMs = totalMs + 350L
        val beats = ArrayList<Long>()
        val halfBeats = ArrayList<Long>()
        var t = firstBeatMs.toFloat()
        while (t <= gridEndMs) {
            val tm = t.toLong()
            beats.add(tm)
            halfBeats.add(tm)
            val mid = (t + beatPeriodMs * 0.5f).toLong()
            if (mid <= gridEndMs) halfBeats.add(mid)
            t += beatPeriodMs
        }

        val meanScore = scores.slice(minLag..maxLag).average().toFloat().coerceAtLeast(1e-5f)
        val prominence = ((bestScore / meanScore - 1f) / 3.0f).coerceIn(0f, 1f)
        val margin = if (bestScore > 1e-5f) ((bestScore - secondScore) / bestScore).coerceIn(0f, 1f) else 0f
        val confidence = (prominence * 0.65f + margin * 0.35f).coerceIn(0.20f, 0.99f)

        BeatGridResult(
            bpm = finalBpm,
            beatPeriodMs = beatPeriodMs,
            firstBeatMs = firstBeatMs,
            confidence = confidence,
            beatTimesMs = beats,
            halfBeatTimesMs = halfBeats,
            musicWaveform = waveform,
            karaokeStartMs = (kStart * 1000L) / sampleRate
        )
    }

    /**
     * Detects vocal syllable/phrase attacks and calculates timing drift against the music grid.
     */
    suspend fun detectVocalOnsetsAndDrifts(
        monoVocal: ShortArray,
        grid: BeatGridResult,
        offsetMs: Int,
        division: BeatGridDivision = BeatGridDivision.EIGHTH,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): List<VocalBeatDrift> = withContext(Dispatchers.Default) {
        if (monoVocal.size < sampleRate / 2) return@withContext emptyList()
        val hop = (sampleRate * 0.010).toInt().coerceAtLeast(128) // 10 ms frame step
        val numFrames = monoVocal.size / hop
        if (numFrames < 20) return@withContext emptyList()

        val rms = FloatArray(numFrames)
        var maxRms = 1e-4f
        for (f in 0 until numFrames) {
            val s = f * hop
            var acc = 0.0
            for (k in 0 until hop) {
                val v = monoVocal[s + k] / 32768.0
                acc += v * v
            }
            val r = sqrt(acc / hop).toFloat()
            rms[f] = r
            if (r > maxRms) maxRms = r
        }

        // Compute log-energy rise flux (catches vocal entries right after breaths/consonants)
        val flux = FloatArray(numFrames)
        val floor = max(0.014f, maxRms * 0.06f)
        for (f in 2 until numFrames) {
            val prev = (rms[f - 1] + rms[f - 2]) * 0.5f
            val rise = ln(1.0 + 28.0 * rms[f]).toFloat() - ln(1.0 + 28.0 * prev).toFloat()
            flux[f] = if (rms[f] > floor && rise > 0f) rise else 0f
        }

        // Adaptive peak picking with minimum 190 ms separation
        val minGapFrames = 19
        val candidates = ArrayList<VocalBeatDrift>()
        var lastPicked = -minGapFrames
        val targetGrid = if (division == BeatGridDivision.QUARTER) grid.beatTimesMs else grid.halfBeatTimesMs
        if (targetGrid.isEmpty()) return@withContext emptyList()

        for (f in 3 until numFrames - 3) {
            val valCur = flux[f]
            if (valCur < 0.16f) continue
            if (f - lastPicked < minGapFrames) continue
            if (valCur >= flux[f - 1] && valCur >= flux[f + 1] && valCur >= flux[f - 2] && valCur >= flux[f + 2]) {
                // Convert vocal sample time to aligned song time (matches VocalKaraokeMixer: vIdx = i - offsetFrames)
                val vocalMs = (f * hop * 1000L) / sampleRate
                val songMs = vocalMs + offsetMs
                val nearest = findNearestLong(targetGrid, songMs)
                val shiftMs = (nearest - songMs).toInt().coerceIn(-220, 220)
                val maxAllowedShift = (grid.beatPeriodMs * (if (division == BeatGridDivision.QUARTER) 0.44f else 0.24f)).toInt().coerceIn(85, 185)
                val isOff = abs(shiftMs) in 26..maxAllowedShift
                candidates.add(
                    VocalBeatDrift(
                        onsetMs = vocalMs,
                        targetGridMs = nearest,
                        shiftMs = shiftMs,
                        isOffBeat = isOff,
                        energy = (rms[f] / maxRms).coerceIn(0f, 1f)
                    )
                )
                lastPicked = f
            }
        }
        candidates
    }

    /**
     * Smoothly snaps drifting vocal onsets toward the music beat grid using pitch-preserving WSOLA.
     */
    suspend fun quantizeVocalToBeatGrid(
        monoVocal: ShortArray,
        drifts: List<VocalBeatDrift>,
        strength: Float,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): Pair<ShortArray, BeatQuantizeSummary> = withContext(Dispatchers.Default) {
        val n = monoVocal.size
        val offDrifts = drifts.filter { it.isOffBeat }
        val avgBefore = if (offDrifts.isNotEmpty()) offDrifts.map { abs(it.shiftMs) }.average().roundToInt() else 0
        val sortedShifts = drifts.map { it.shiftMs }.sorted()
        val medianShift = if (sortedShifts.size >= 3) sortedShifts[sortedShifts.size / 2].coerceIn(-160, 160) else 0

        if (n < sampleRate / 2 || offDrifts.isEmpty() || strength <= 0.02f) {
            return@withContext monoVocal.copyOf() to BeatQuantizeSummary(
                bpm = 0f,
                fixedCount = 0,
                totalOnsets = drifts.size,
                avgDriftBeforeMs = avgBefore,
                avgDriftAfterMs = avgBefore,
                recommendedGlobalOffsetDeltaMs = medianShift
            )
        }

        // Build strictly monotonic anchor map: (outSample -> srcSample)
        // If onset at srcMs needs shiftMs = +40ms (vocal was early), output places it at srcMs + 40ms
        val anchorsOut = ArrayList<Double>()
        val anchorsSrc = ArrayList<Double>()
        anchorsOut.add(0.0); anchorsSrc.add(0.0)

        var fixedCount = 0
        var sumAfter = 0.0
        for (d in drifts) {
            val srcSamp = ((d.onsetMs * sampleRate) / 1000L).toDouble().coerceIn(1.0, (n - 2).toDouble())
            val appliedShiftMs = if (d.isOffBeat) (d.shiftMs * strength.coerceIn(0f, 1f)) else 0f
            val targetOut = (srcSamp + (appliedShiftMs * sampleRate) / 1000.0).coerceIn(1.0, (n - 2).toDouble())

            val prevOut = anchorsOut.last()
            val prevSrc = anchorsSrc.last()
            val dOut = targetOut - prevOut
            val dSrc = srcSamp - prevSrc
            if (dOut < sampleRate * 0.06 || dSrc < sampleRate * 0.06) continue

            // Protect against unnatural time-stretch (> 18% speed change)
            val rate = dSrc / dOut
            val safeOut = if (rate in 0.82..1.22) targetOut else {
                val clampedRate = rate.coerceIn(0.82, 1.22)
                prevOut + dSrc / clampedRate
            }
            if (safeOut <= prevOut + sampleRate * 0.04 || safeOut >= n - 2.0) continue

            anchorsOut.add(safeOut)
            anchorsSrc.add(srcSamp)
            // Keep subsequent unedited vocal regions naturally anchored near original song position
            val relaxSamp = srcSamp + sampleRate * 0.45
            if (d.isOffBeat && relaxSamp < n - sampleRate * 0.15) {
                // Only add relaxation anchor when no other onset sits very close ahead
                val hasNearbyNext = drifts.any { nd ->
                    val ns = ((nd.onsetMs * sampleRate) / 1000L).toDouble()
                    ns > srcSamp + sampleRate * 0.08 && ns < relaxSamp + sampleRate * 0.12
                }
                if (!hasNearbyNext && relaxSamp > safeOut + sampleRate * 0.08) {
                    anchorsOut.add(relaxSamp)
                    anchorsSrc.add(relaxSamp)
                }
            }
            if (d.isOffBeat) {
                fixedCount++
                val achievedMs = ((safeOut - srcSamp) * 1000.0) / sampleRate
                sumAfter += abs(d.shiftMs - achievedMs)
            }
        }
        anchorsOut.add((n - 1).toDouble()); anchorsSrc.add((n - 1).toDouble())

        val warped = renderTimeWarpWsola(monoVocal, anchorsOut, anchorsSrc, sampleRate)
        val avgAfter = if (fixedCount > 0) (sumAfter / fixedCount).roundToInt() else avgBefore
        warped to BeatQuantizeSummary(
            bpm = 0f,
            fixedCount = fixedCount,
            totalOnsets = drifts.size,
            avgDriftBeforeMs = avgBefore,
            avgDriftAfterMs = avgAfter,
            recommendedGlobalOffsetDeltaMs = medianShift
        )
    }

    /**
     * Surgical local pitch-preserving phrase timing nudge (leaves the rest of the vocal bit-exact!).
     * Positive [shiftMs] pushes the selected phrase later; negative pulls it earlier.
     */
    suspend fun nudgeVocalRegionMs(
        monoVocal: ShortArray,
        centerMs: Long,
        shiftMs: Int,
        halfWindowMs: Long = 460L,
        sampleRate: Int = STUDIO_SAMPLE_RATE
    ): ShortArray = withContext(Dispatchers.Default) {
        val n = monoVocal.size
        if (n < sampleRate / 4 || shiftMs == 0) return@withContext monoVocal.copyOf()
        val maxShift = (halfWindowMs * 0.35f).toInt().coerceIn(25, 140)
        val clampedShift = shiftMs.coerceIn(-maxShift, maxShift)
        val centerSamp = ((centerMs.coerceAtLeast(0L) * sampleRate) / 1000L).toDouble().coerceIn(1.0, (n - 2).toDouble())
        val halfWinSamp = ((halfWindowMs * sampleRate) / 1000L).toDouble().coerceAtLeast(sampleRate * 0.18)
        val leftSamp = (centerSamp - halfWinSamp).coerceAtLeast(0.0)
        val rightSamp = (centerSamp + halfWinSamp).coerceAtMost((n - 1).toDouble())
        val shiftSamp = (clampedShift.toDouble() * sampleRate) / 1000.0
        val targetCenter = (centerSamp + shiftSamp).coerceIn(leftSamp + sampleRate * 0.08, rightSamp - sampleRate * 0.08)

        val anchorsOut = ArrayList<Double>()
        val anchorsSrc = ArrayList<Double>()
        anchorsOut.add(0.0); anchorsSrc.add(0.0)
        if (leftSamp > 16.0) {
            anchorsOut.add(leftSamp); anchorsSrc.add(leftSamp)
        }
        anchorsOut.add(targetCenter); anchorsSrc.add(centerSamp)
        if (rightSamp < n - 18.0) {
            anchorsOut.add(rightSamp); anchorsSrc.add(rightSamp)
        }
        anchorsOut.add((n - 1).toDouble()); anchorsSrc.add((n - 1).toDouble())
        renderTimeWarpWsola(monoVocal, anchorsOut, anchorsSrc, sampleRate)
    }

    /**
     * Shared pitch-preserving Hann OLA WSOLA warper with bit-exact passthrough on unshifted spans.
     */
    private fun renderTimeWarpWsola(
        monoVocal: ShortArray,
        anchorsOut: List<Double>,
        anchorsSrc: List<Double>,
        sampleRate: Int
    ): ShortArray {
        val n = monoVocal.size
        val outAcc = DoubleArray(n)
        val winAcc = DoubleArray(n)
        val grainSize = (sampleRate * 0.032).toInt().coerceAtLeast(512)
        val hop = grainSize / 2
        val maxSearch = (sampleRate * 0.005).toInt().coerceAtLeast(32)
        val window = DoubleArray(grainSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (grainSize - 1))) }
        val prevTail = DoubleArray(hop)
        val curGrain = DoubleArray(grainSize)
        var hasPrev = false

        var anchorIdx = 0
        var outPos = 0
        while (outPos < n) {
            val outCenter = outPos + grainSize * 0.5
            while (anchorIdx < anchorsOut.size - 2 && outCenter > anchorsOut[anchorIdx + 1]) {
                anchorIdx++
            }
            val o0 = anchorsOut[anchorIdx]; val o1 = anchorsOut[anchorIdx + 1]
            val s0 = anchorsSrc[anchorIdx]; val s1 = anchorsSrc[anchorIdx + 1]
            val spanO = (o1 - o0).coerceAtLeast(1.0)
            val spanS = s1 - s0
            val t = ((outCenter - o0) / spanO).coerceIn(0.0, 1.0)
            val mappedCenter = s0 + t * spanS
            val localRate = spanS / spanO
            val isUnshifted = abs(localRate - 1.0) < 0.003 && abs(mappedCenter - outCenter) < 1.5

            var bestOff = 0
            if (!isUnshifted && hasPrev && mappedCenter > grainSize && mappedCenter + grainSize < n) {
                var bestScore = -1e18
                var cand = -maxSearch
                while (cand <= maxSearch) {
                    var score = 0.0
                    var k = 0
                    while (k < hop) {
                        val sIdx = (mappedCenter - grainSize * 0.5 + cand + k).toInt().coerceIn(0, n - 1)
                        score += prevTail[k] * (monoVocal[sIdx] / 32768.0)
                        k += 4
                    }
                    if (score > bestScore) {
                        bestScore = score
                        bestOff = cand
                    }
                    cand += 4
                }
            }

            val srcStart = mappedCenter - grainSize * 0.5 + bestOff
            for (k in 0 until grainSize) {
                val dst = outPos + k
                if (dst >= n) {
                    curGrain[k] = 0.0
                    continue
                }
                val s = if (isUnshifted) monoVocal[dst] / 32768.0 else readCubic(monoVocal, srcStart + k)
                curGrain[k] = s
                val w = window[k]
                outAcc[dst] += s * w
                winAcc[dst] += w
            }
            for (k in 0 until hop) {
                prevTail[k] = if (hop + k < grainSize) curGrain[hop + k] else 0.0
            }
            hasPrev = true
            outPos += hop
        }

        return ShortArray(n) { i ->
            val v = if (winAcc[i] > 1e-4) outAcc[i] / winAcc[i] else monoVocal[i] / 32768.0
            AudioPcmDecoder.softLimit(v)
        }
    }

    private fun readCubic(buf: ShortArray, pos: Double): Double {
        val last = buf.size - 1
        val i1 = pos.toInt().coerceIn(0, last)
        val t = (pos - i1).coerceIn(0.0, 1.0)
        val y0 = buf[(i1 - 1).coerceAtLeast(0)] / 32768.0
        val y1 = buf[i1] / 32768.0
        val y2 = buf[(i1 + 1).coerceAtMost(last)] / 32768.0
        val y3 = buf[(i1 + 2).coerceAtMost(last)] / 32768.0
        val c1 = 0.5 * (y2 - y0)
        val c2 = y0 - 2.5 * y1 + 2.0 * y2 - 0.5 * y3
        val c3 = 0.5 * (y3 - y0) + 1.5 * (y1 - y2)
        return ((c3 * t + c2) * t + c1) * t + y1
    }

    private fun findNearestLong(sorted: List<Long>, target: Long): Long {
        var lo = 0
        var hi = sorted.lastIndex
        while (lo < hi) {
            val mid = (lo + hi) / 2
            if (sorted[mid] < target) lo = mid + 1 else hi = mid
        }
        if (lo == 0) return sorted[0]
        val a = sorted[lo - 1]
        val b = sorted[lo]
        return if (abs(target - a) <= abs(b - target)) a else b
    }

    private fun adaptiveNormalize(src: FloatArray, halfWin: Int): FloatArray {
        val n = src.size
        val out = FloatArray(n)
        var maxVal = 1e-4f
        for (i in 0 until n) {
            val lo = (i - halfWin).coerceAtLeast(0)
            val hi = (i + halfWin).coerceAtMost(n - 1)
            var sum = 0f
            for (k in lo..hi) sum += src[k]
            val v = (src[i] - (sum / (hi - lo + 1)) * 0.90f).coerceAtLeast(0f)
            out[i] = v
            if (v > maxVal) maxVal = v
        }
        for (i in 0 until n) out[i] /= maxVal
        return out
    }
}
