package com.example.media

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

/**
 * Persistent metadata linking a recorded vocal take to its karaoke backing track
 * and post-production stages (Manual Pitch Correction -> Vocal Mixing -> Audio Mastering).
 */
data class VocalTakeRecord(
    val id: String,
    val vocalUri: String,
    val vocalFileName: String,
    val durationMs: Long,
    val modeLabel: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val karaokeUri: String? = null,
    val karaokeTitle: String? = null,
    val karaokeStartFrame: Int = 0,
    val recommendedOffsetMs: Int = -55,
    val mixPreviewUri: String? = null,
    val mixPreviewFileName: String? = null,
    val pitchCorrectedUri: String? = null,
    val pitchCorrectedFileName: String? = null,
    val proMixedUri: String? = null,
    val proMixedFileName: String? = null,
    val masteredUri: String? = null,
    val masteredFileName: String? = null,
    val appliedMixPreset: String? = null,
    val appliedMasterPreset: String? = null,
    val pitchSessionJson: String? = null,
    val mixParamsJson: String? = null,
    val masterParamsJson: String? = null
) {
    val bestVocalForMixingUri: String get() = pitchCorrectedUri ?: vocalUri
    val bestVocalForMixingName: String get() = pitchCorrectedFileName ?: vocalFileName
    val isVocalPitchCorrected: Boolean get() = !pitchCorrectedUri.isNullOrBlank()

    val bestAudioForMasteringUri: String get() = proMixedUri ?: mixPreviewUri ?: pitchCorrectedUri ?: vocalUri
    val bestAudioForMasteringName: String get() = proMixedFileName ?: mixPreviewFileName ?: pitchCorrectedFileName ?: vocalFileName
    val hasMixedSong: Boolean get() = !proMixedUri.isNullOrBlank() || !mixPreviewUri.isNullOrBlank()

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("vocalUri", vocalUri)
        put("vocalFileName", vocalFileName)
        put("durationMs", durationMs)
        put("modeLabel", modeLabel)
        put("createdAtMs", createdAtMs)
        if (!karaokeUri.isNullOrBlank()) put("karaokeUri", karaokeUri)
        if (!karaokeTitle.isNullOrBlank()) put("karaokeTitle", karaokeTitle)
        put("karaokeStartFrame", karaokeStartFrame)
        put("recommendedOffsetMs", recommendedOffsetMs)
        if (!mixPreviewUri.isNullOrBlank()) put("mixPreviewUri", mixPreviewUri)
        if (!mixPreviewFileName.isNullOrBlank()) put("mixPreviewFileName", mixPreviewFileName)
        if (!pitchCorrectedUri.isNullOrBlank()) put("pitchCorrectedUri", pitchCorrectedUri)
        if (!pitchCorrectedFileName.isNullOrBlank()) put("pitchCorrectedFileName", pitchCorrectedFileName)
        if (!proMixedUri.isNullOrBlank()) put("proMixedUri", proMixedUri)
        if (!proMixedFileName.isNullOrBlank()) put("proMixedFileName", proMixedFileName)
        if (!masteredUri.isNullOrBlank()) put("masteredUri", masteredUri)
        if (!masteredFileName.isNullOrBlank()) put("masteredFileName", masteredFileName)
        if (!appliedMixPreset.isNullOrBlank()) put("appliedMixPreset", appliedMixPreset)
        if (!appliedMasterPreset.isNullOrBlank()) put("appliedMasterPreset", appliedMasterPreset)
        if (!pitchSessionJson.isNullOrBlank()) put("pitchSessionJson", pitchSessionJson)
        if (!mixParamsJson.isNullOrBlank()) put("mixParamsJson", mixParamsJson)
        if (!masterParamsJson.isNullOrBlank()) put("masterParamsJson", masterParamsJson)
    }

    companion object {
        fun fromJson(o: JSONObject): VocalTakeRecord? {
            val uri = o.optString("vocalUri")
            if (uri.isBlank()) return null
            return VocalTakeRecord(
                id = o.optString("id", uri),
                vocalUri = uri,
                vocalFileName = o.optString("vocalFileName", "Vokal.wav"),
                durationMs = o.optLong("durationMs", 0L),
                modeLabel = o.optString("modeLabel", "1 m"),
                createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                karaokeUri = o.optString("karaokeUri").takeIf { it.isNotBlank() },
                karaokeTitle = o.optString("karaokeTitle").takeIf { it.isNotBlank() },
                karaokeStartFrame = o.optInt("karaokeStartFrame", 0),
                recommendedOffsetMs = o.optInt("recommendedOffsetMs", -55),
                mixPreviewUri = o.optString("mixPreviewUri").takeIf { it.isNotBlank() },
                mixPreviewFileName = o.optString("mixPreviewFileName").takeIf { it.isNotBlank() },
                pitchCorrectedUri = o.optString("pitchCorrectedUri").takeIf { it.isNotBlank() },
                pitchCorrectedFileName = o.optString("pitchCorrectedFileName").takeIf { it.isNotBlank() },
                proMixedUri = o.optString("proMixedUri").takeIf { it.isNotBlank() },
                proMixedFileName = o.optString("proMixedFileName").takeIf { it.isNotBlank() },
                masteredUri = o.optString("masteredUri").takeIf { it.isNotBlank() },
                masteredFileName = o.optString("masteredFileName").takeIf { it.isNotBlank() },
                appliedMixPreset = o.optString("appliedMixPreset").takeIf { it.isNotBlank() },
                appliedMasterPreset = o.optString("appliedMasterPreset").takeIf { it.isNotBlank() },
                pitchSessionJson = o.optString("pitchSessionJson").takeIf { it.isNotBlank() },
                mixParamsJson = o.optString("mixParamsJson").takeIf { it.isNotBlank() },
                masterParamsJson = o.optString("masterParamsJson").takeIf { it.isNotBlank() }
            )
        }
    }
}

object VocalTakeSessionStore {
    private const val FILE_NAME = "vocal_take_sessions.json"

    private fun storeFile(context: Context): File = File(context.filesDir, FILE_NAME)

    suspend fun loadAll(context: Context): List<VocalTakeRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val f = storeFile(context)
            if (!f.exists()) return@runCatching emptyList()
            val arr = JSONArray(f.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { VocalTakeRecord.fromJson(it) }?.let { add(it) }
                }
            }.sortedByDescending { it.createdAtMs }
        }.getOrDefault(emptyList())
    }

    suspend fun upsert(context: Context, record: VocalTakeRecord): List<VocalTakeRecord> = withContext(Dispatchers.IO) {
        val current = loadAll(context).filterNot { it.id == record.id }
        val updated = (listOf(record) + current).take(40)
        runCatching {
            val arr = JSONArray()
            updated.forEach { arr.put(it.toJson()) }
            storeFile(context).writeText(arr.toString(), Charsets.UTF_8)
        }
        updated
    }

    suspend fun delete(context: Context, id: String): List<VocalTakeRecord> = withContext(Dispatchers.IO) {
        val updated = loadAll(context).filterNot { it.id == id }
        runCatching {
            val arr = JSONArray()
            updated.forEach { arr.put(it.toJson()) }
            storeFile(context).writeText(arr.toString(), Charsets.UTF_8)
        }
        updated
    }
}

// =====================================================================
// STAGE 1: MANUAL PITCH CORRECTION MODELS
// =====================================================================

enum class PitchScalePreset(val label: String, val pitchClasses: Set<Int>) {
    CHROMATIC("Kromatik", setOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11)),
    C_MAJOR("C Mayor", setOf(0, 2, 4, 5, 7, 9, 11)),
    D_MAJOR("D Mayor", setOf(2, 4, 6, 7, 9, 11, 1)),
    E_MAJOR("E Mayor", setOf(4, 6, 8, 9, 11, 1, 3)),
    F_MAJOR("F Mayor", setOf(5, 7, 9, 10, 0, 2, 4)),
    G_MAJOR("G Mayor", setOf(7, 9, 11, 0, 2, 4, 6)),
    A_MAJOR("A Mayor", setOf(9, 11, 1, 2, 4, 6, 8)),
    A_MINOR("A Minor", setOf(9, 11, 0, 2, 4, 5, 7)),
    D_MINOR("D Minor", setOf(2, 4, 5, 7, 9, 10, 0)),
    E_MINOR("E Minor", setOf(4, 6, 7, 9, 11, 0, 2)),
    G_MINOR("G Minor", setOf(7, 9, 10, 0, 2, 3, 5)),
    C_MINOR("C Minor", setOf(0, 2, 3, 5, 7, 8, 10)),
    B_FLAT_MAJOR("Bb Mayor", setOf(10, 0, 2, 3, 5, 7, 9)),
    E_FLAT_MAJOR("Eb Mayor", setOf(3, 5, 7, 8, 10, 0, 2)),
    B_MAJOR("B Mayor", setOf(11, 1, 3, 4, 6, 8, 10)),
    F_SHARP_MAJOR("F# Mayor", setOf(6, 8, 10, 11, 1, 3, 5)),
    D_FLAT_MAJOR("Db Mayor", setOf(1, 3, 5, 6, 8, 10, 0)),
    A_FLAT_MAJOR("Ab Mayor", setOf(8, 10, 0, 1, 3, 5, 7)),
    B_MINOR("B Minor", setOf(11, 1, 2, 4, 6, 7, 9)),
    F_SHARP_MINOR("F# Minor", setOf(6, 8, 9, 11, 1, 2, 4)),
    C_SHARP_MINOR("C# Minor", setOf(1, 3, 4, 6, 8, 9, 11)),
    G_SHARP_MINOR("G# Minor", setOf(8, 10, 11, 1, 3, 4, 6)),
    F_MINOR("F Minor", setOf(5, 7, 8, 10, 0, 1, 3)),
    B_FLAT_MINOR("Bb Minor", setOf(10, 0, 1, 3, 5, 6, 8)),
    E_FLAT_MINOR("Eb Minor", setOf(3, 5, 6, 8, 10, 11, 1));

    fun nearestMidiNote(midi: Float): Float {
        val base = midi.roundToInt()
        var best = base
        var bestDist = 999f
        for (delta in -6..6) {
            val cand = base + delta
            val pc = ((cand % 12) + 12) % 12
            if (pc in pitchClasses) {
                val dist = kotlin.math.abs(midi - cand)
                if (dist < bestDist) {
                    bestDist = dist
                    best = cand
                }
            }
        }
        return best.toFloat()
    }
}

/**
 * Finds the diatonic key/scale that best fits the sung vocal notes using
 * Krumhansl-Schmuckler major/minor profile correlation weighted by note duration,
 * energy, and pitch confidence (accurately distinguishing relative major/minor pairs
 * such as C Major vs A Minor).
 */
fun detectBestPitchScale(segments: List<PitchNoteSegment>): PitchScalePreset {
    val voiced = segments.filter { it.isVoiced && it.confidence >= 0.40f }
    if (voiced.size < 3) return PitchScalePreset.C_MAJOR

    val majorProfile = doubleArrayOf(6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88)
    val minorProfile = doubleArrayOf(6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17)
    val candidates = listOf(
        Triple(0, false, PitchScalePreset.C_MAJOR),
        Triple(1, false, PitchScalePreset.D_FLAT_MAJOR),
        Triple(2, false, PitchScalePreset.D_MAJOR),
        Triple(3, false, PitchScalePreset.E_FLAT_MAJOR),
        Triple(4, false, PitchScalePreset.E_MAJOR),
        Triple(5, false, PitchScalePreset.F_MAJOR),
        Triple(6, false, PitchScalePreset.F_SHARP_MAJOR),
        Triple(7, false, PitchScalePreset.G_MAJOR),
        Triple(8, false, PitchScalePreset.A_FLAT_MAJOR),
        Triple(9, false, PitchScalePreset.A_MAJOR),
        Triple(10, false, PitchScalePreset.B_FLAT_MAJOR),
        Triple(11, false, PitchScalePreset.B_MAJOR),
        Triple(0, true, PitchScalePreset.C_MINOR),
        Triple(1, true, PitchScalePreset.C_SHARP_MINOR),
        Triple(2, true, PitchScalePreset.D_MINOR),
        Triple(3, true, PitchScalePreset.E_FLAT_MINOR),
        Triple(4, true, PitchScalePreset.E_MINOR),
        Triple(5, true, PitchScalePreset.F_MINOR),
        Triple(6, true, PitchScalePreset.F_SHARP_MINOR),
        Triple(7, true, PitchScalePreset.G_MINOR),
        Triple(8, true, PitchScalePreset.G_SHARP_MINOR),
        Triple(9, true, PitchScalePreset.A_MINOR),
        Triple(10, true, PitchScalePreset.B_FLAT_MINOR),
        Triple(11, true, PitchScalePreset.B_MINOR)
    )

    val histogram = DoubleArray(12)
    voiced.forEach { seg ->
        val durSec = ((seg.endMs - seg.startMs).coerceAtLeast(40L)) / 1000.0
        val weight = durSec * (0.4 + seg.energy.toDouble()) * (0.5 + seg.confidence.toDouble())
        val pc = ((seg.targetMidi.roundToInt() % 12) + 12) % 12
        histogram[pc] += weight
    }
    val totalW = histogram.sum()
    if (totalW <= 1e-6) return PitchScalePreset.C_MAJOR
    for (i in 0 until 12) histogram[i] /= totalW

    // Slight tonal cadence hint: ending note of a vocal phrase strongly biases tonic/dominant resolution
    val lastPc = ((voiced.last().targetMidi.roundToInt() % 12) + 12) % 12
    val histMean = histogram.average()

    var bestScale = PitchScalePreset.C_MAJOR
    var bestScore = -2.0
    for ((rootPc, isMinor, scale) in candidates) {
        val prof = if (isMinor) minorProfile else majorProfile
        val pMean = prof.average()
        var num = 0.0
        var dA = 0.0
        var dB = 0.0
        for (pc in 0 until 12) {
            val a = histogram[(pc + rootPc) % 12] - histMean
            val b = prof[pc] - pMean
            num += a * b
            dA += a * a
            dB += b * b
        }
        val corr = if (dA > 1e-12 && dB > 1e-12) num / kotlin.math.sqrt(dA * dB) else 0.0
        val cadenceBonus = if (lastPc == rootPc) 0.04 else 0.0
        val score = corr + cadenceBonus
        if (score > bestScore) {
            bestScore = score
            bestScale = scale
        }
    }
    return bestScale
}

data class PitchNoteSegment(
    val id: Int,
    val startMs: Long,
    val endMs: Long,
    val detectedMidi: Float,
    val confidence: Float,
    val energy: Float,
    val isVoiced: Boolean,
    /** Manual user correction in semitones (-6.0f .. +6.0f) */
    val shiftSemitones: Float = 0f,
    /** Real sub-frame micro-pitch contour relative to detectedMidi (in semitones) for Melodyne-style pitch trace */
    val contourOffsets: List<Float> = emptyList(),
    /** Per-note Melodyne Pitch Drift smoothing (0f = original drift, 1f = flattened pitch center) */
    val driftAmount: Float = 0f,
    /** Per-note Melodyne Pitch Modulation / Vibrato scale (0f = straight, 1f = natural, 2f = exaggerated) */
    val vibratoScale: Float = 1f,
    /** Per-note Melodyne Formant shift in semitones (-6f..+6f: negative = darker/deeper, positive = brighter) */
    val formantShift: Float = 0f,
    /** Per-note Melodyne Amplitude multiplier (0.25f..2.0f) */
    val amplitudeGain: Float = 1f,
    /** Silence noisy breaths/coughs/glitches per blob without cutting audio timeline */
    val isMuted: Boolean = false
) {
    val targetMidi: Float get() = detectedMidi + shiftSemitones
    val hasMelodyneMod: Boolean
        get() = kotlin.math.abs(shiftSemitones) > 0.01f ||
            driftAmount > 0.02f ||
            kotlin.math.abs(vibratoScale - 1f) > 0.03f ||
            kotlin.math.abs(formantShift) > 0.05f ||
            kotlin.math.abs(amplitudeGain - 1f) > 0.03f ||
            isMuted
}

data class PitchCorrectionSettings(
    val scale: PitchScalePreset = PitchScalePreset.C_MAJOR,
    val strength: Float = 0.85f,         // 0..1f Pitch Center blend
    val smoothing: Float = 0.45f,        // 0..1f transition glide between segments
    val formantPreserve: Float = 0.7f,   // 0..1f prevents chipmunk/deep artifact
    val pitchDriftSmooth: Float = 0.25f, // 0..1f Melodyne-style pitch drift flattening
    val vibratoScale: Float = 1.0f,      // 0..2f Melodyne global pitch modulation scale
    val snapToScaleGrid: Boolean = true, // true = snap drags to active scale, false = free microtonal
    val adaptiveBlobs: Boolean = false   // true = variable-length natural syllable blobs
)

private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

fun midiToNoteName(midi: Float): String {
    val m = midi.roundToInt().coerceIn(24, 96)
    val octave = (m / 12) - 1
    val pc = ((m % 12) + 12) % 12
    return "${NOTE_NAMES[pc]}$octave"
}

fun midiToHz(midi: Float): Float =
    (440.0 * Math.pow(2.0, ((midi - 69.0) / 12.0))).toFloat()

// =====================================================================
// HARMONY VOCAL TRACK MODELS (DUPLICATE / AUTO VOICE SPLIT)
// =====================================================================

enum class HarmonyVoiceType(
    val shortLabel: String,
    val title: String,
    val description: String,
    val isHigh: Boolean,
    val diatonicStep: Int,
    val chromaticFallback: Float
) {
    HIGH_THIRD(
        shortLabel = "Tinggi +3",
        title = "Suara Tinggi (+3 Diatonis)",
        description = "Harmony klasik Pop, Ballad & Dangdut (manis & menyatu).",
        isHigh = true,
        diatonicStep = 2,
        chromaticFallback = 4f
    ),
    HIGH_FIFTH(
        shortLabel = "Tinggi +5",
        title = "Suara Tinggi (+5 Diatonis)",
        description = "Harmony lebar & bertenaga untuk bagian reff/klimaks.",
        isHigh = true,
        diatonicStep = 4,
        chromaticFallback = 7f
    ),
    HIGH_OCTAVE(
        shortLabel = "Tinggi +8",
        title = "Suara Tinggi (+1 Oktaf)",
        description = "Tambahan warna suara cerah seperti paduan suara.",
        isHigh = true,
        diatonicStep = 7,
        chromaticFallback = 12f
    ),
    LOW_THIRD(
        shortLabel = "Rendah -3",
        title = "Suara Rendah (-3 Diatonis)",
        description = "Harmony duet hangat & natural di bawah vokal asli.",
        isHigh = false,
        diatonicStep = -2,
        chromaticFallback = -3f
    ),
    LOW_FIFTH(
        shortLabel = "Rendah -5",
        title = "Suara Rendah (-5 Diatonis)",
        description = "Memberi dimensi dalam & megah pada vokal utama.",
        isHigh = false,
        diatonicStep = -4,
        chromaticFallback = -7f
    ),
    LOW_OCTAVE(
        shortLabel = "Rendah -8",
        title = "Suara Rendah (-1 Oktaf)",
        description = "Suara bariton tebal untuk memperkokoh tubuh vokal.",
        isHigh = false,
        diatonicStep = -7,
        chromaticFallback = -12f
    )
}

data class VocalHarmonyTrack(
    val id: String,
    val name: String,
    val voiceType: HarmonyVoiceType,
    val volume: Float = 0.56f,
    val pan: Float = 0f, // -1f (L) .. 0f (C) .. +1f (R)
    val isMuted: Boolean = false,
    val detectedKeyName: String = "C Mayor",
    /** Absolute shift in semitones relative to original lead vocal (-12f..+12f). */
    val noteShifts: Map<Int, Float> = emptyMap(),
    val isManuallyEdited: Boolean = false,
    /** Per-harmony formant character (-4f darker/deeper .. +4f brighter/lighter). */
    val formantShift: Float = 0f,
    /** Organic choir humanization (0f tight/locked .. 1f loose micro-timing & detune). */
    val humanize: Float = 0.45f,
    /** Backing-vocal EQ tucking so Lead remains clear in front (0f bright .. 1f silky warm). */
    val warmth: Float = 0.35f,
    /** Stereo space bloom so harmonies sit naturally behind Lead (0f dry .. 0.6f lush hall). */
    val reverbSend: Float = 0.18f,
    /** True when generated using karaoke chord-aware voice leading. */
    val isChordAware: Boolean = false,
    /** Segment IDs where harmony is explicitly erased/silenced on the Piano Roll. */
    val mutedNoteIds: Set<Int> = emptySet()
)

data class MelodyneNoteMod(
    val driftAmount: Float = 0f,
    val vibratoScale: Float = 1f,
    val formantShift: Float = 0f,
    val amplitudeGain: Float = 1f,
    val isMuted: Boolean = false
)

data class PitchSessionData(
    val settings: PitchCorrectionSettings,
    val shifts: Map<Int, Float>,
    val harmonies: List<VocalHarmonyTrack> = emptyList(),
    val noteMods: Map<Int, MelodyneNoteMod> = emptyMap()
)

// =====================================================================
// STAGE 2: PRO VOCAL MIXING MODELS & PRESETS
// =====================================================================

data class VocalMixFxParams(
    val presetId: String = "pop_studio",
    val vocalVolume: Float = 1.10f,      // 0..2f
    val musicVolume: Float = 0.82f,      // 0..1.5f
    val vocalOffsetMs: Int = -55,        // -250..+250 ms
    val hpfHz: Float = 90f,              // 40..220 Hz rumble cut
    val bodyGainDb: Float = 0.0f,        // -4..+5 dB @ 200 Hz chest warmth
    val mudCutDb: Float = -2.5f,         // -8..+4 dB @ 280 Hz
    val presenceDb: Float = 3.0f,        // -6..+8 dB @ 3.2 kHz
    val airShelfDb: Float = 3.5f,        // -4..+8 dB @ 10.5 kHz
    val deEsser: Float = 0.42f,          // 0..1f
    val compression: Float = 0.55f,      // 0..1f (threshold + ratio + auto makeup)
    val warmth: Float = 0.22f,           // 0..1f analog tube/tape saturation
    val pocketCarve: Float = 0.42f,      // 0..1f dips 2.5 kHz on music behind vocal
    val delayMix: Float = 0.14f,         // 0..0.55f
    val delayMs: Int = 240,              // 80..480 ms
    val delayFeedback: Float = 0.28f,    // 0..0.60f
    val reverbMix: Float = 0.20f,        // 0..0.60f
    val reverbSize: Float = 0.58f,       // 0.2..1.0f
    val reverbPreDelayMs: Int = 28,      // 10..65 ms
    val stereoDoubler: Float = 0.18f,    // 0..0.55f
    val noiseGate: Float = 0.22f,        // 0..1f soft-knee breath/hiss gate before comp & reverb
    val vocalPan: Float = 0.0f,          // -1f (L) .. 0f (C) .. +1f (R) equal-power panning
    val bpm: Int = 120                   // 60..200 BPM for tempo-synced delay
)

data class VocalMixTelemetry(
    val avgGrDb: Float = 0f,
    val peakGrDb: Float = 0f,
    val outputPeakDb: Float = -60f,
    val vocalRmsDb: Float = -60f,
    val musicRmsDb: Float = -60f
)

data class VocalMixPreset(
    val id: String,
    val name: String,
    val character: String,
    val proTip: String,
    val params: VocalMixFxParams
)

object StudioVocalMixPresets {
    val all: List<VocalMixPreset> = listOf(
        VocalMixPreset(
            id = "pop_studio",
            name = "Pop Studio",
            character = "Jernih & Modern",
            proTip = "Potong low-end di bawah 90 Hz, beri sedikit Air 10.5 kHz, dan pakai pre-delay 28 ms agar vokal tetap maju di depan reverb.",
            params = VocalMixFxParams(
                presetId = "pop_studio", hpfHz = 90f, mudCutDb = -2.5f, presenceDb = 3.0f, airShelfDb = 3.8f,
                deEsser = 0.45f, compression = 0.56f, warmth = 0.20f, pocketCarve = 0.45f,
                delayMix = 0.14f, delayMs = 240, delayFeedback = 0.26f, reverbMix = 0.20f, reverbSize = 0.56f, reverbPreDelayMs = 28, stereoDoubler = 0.20f
            )
        ),
        VocalMixPreset(
            id = "ballad",
            name = "Ballad",
            character = "Hangat & Luas",
            proTip = "Biarkan kompresi lebih lembut agar dinamika emosi terjaga, lalu padukan Hall reverb lebih panjang dengan sedikit delay hangat.",
            params = VocalMixFxParams(
                presetId = "ballad", hpfHz = 80f, mudCutDb = -1.5f, presenceDb = 2.0f, airShelfDb = 2.6f,
                deEsser = 0.35f, compression = 0.42f, warmth = 0.30f, pocketCarve = 0.38f,
                delayMix = 0.18f, delayMs = 340, delayFeedback = 0.34f, reverbMix = 0.32f, reverbSize = 0.82f, reverbPreDelayMs = 40, stereoDoubler = 0.22f
            )
        ),
        VocalMixPreset(
            id = "dangdut_melayu",
            name = "Dangdut / Melayu",
            character = "Tajam & Slap Echo",
            proTip = "Tonjolkan kejelasan cengkok di area 3.2 kHz dan pasang slap echo 210 ms dengan high-cut agar ekor vokal terdengar khas tanpa menumpuk.",
            params = VocalMixFxParams(
                presetId = "dangdut_melayu", hpfHz = 100f, mudCutDb = -3.0f, presenceDb = 4.5f, airShelfDb = 3.5f,
                deEsser = 0.52f, compression = 0.62f, warmth = 0.26f, pocketCarve = 0.52f,
                delayMix = 0.24f, delayMs = 210, delayFeedback = 0.38f, reverbMix = 0.24f, reverbSize = 0.66f, reverbPreDelayMs = 24, stereoDoubler = 0.14f
            )
        ),
        VocalMixPreset(
            id = "rap_hiphop",
            name = "Rap / Hip-Hop",
            character = "Padat & Dekat",
            proTip = "Gunakan HPF 115 Hz dan kompresi ketat supaya setiap suku kata terdengar rapat, jaga reverb seminimal mungkin agar ritme tetap tajam.",
            params = VocalMixFxParams(
                presetId = "rap_hiphop", hpfHz = 115f, mudCutDb = -3.5f, presenceDb = 3.6f, airShelfDb = 2.8f,
                deEsser = 0.50f, compression = 0.78f, warmth = 0.32f, pocketCarve = 0.58f,
                delayMix = 0.08f, delayMs = 150, delayFeedback = 0.18f, reverbMix = 0.09f, reverbSize = 0.34f, reverbPreDelayMs = 15, stereoDoubler = 0.10f
            )
        ),
        VocalMixPreset(
            id = "podcast",
            name = "Podcast / Narasi",
            character = "Intim & Kering",
            proTip = "Hindari reverb berlebih pada narasi; fokus pada kontrol sibilance (de-esser) dan hangatnya tubuh vokal agar nyaman didengar lama.",
            params = VocalMixFxParams(
                presetId = "podcast", hpfHz = 75f, mudCutDb = -1.2f, presenceDb = 2.4f, airShelfDb = 1.6f,
                deEsser = 0.58f, compression = 0.68f, warmth = 0.28f, pocketCarve = 0.60f,
                delayMix = 0.0f, delayMs = 120, delayFeedback = 0.0f, reverbMix = 0.03f, reverbSize = 0.25f, reverbPreDelayMs = 12, stereoDoubler = 0.0f
            )
        ),
        VocalMixPreset(
            id = "rock_power",
            name = "Rock Power",
            character = "Garang & Berisi",
            proTip = "Tambahkan saturasi tube agar vokal mampu menembus gitar/musik padat tanpa harus menaikkan volume secara berlebihan.",
            params = VocalMixFxParams(
                presetId = "rock_power", hpfHz = 110f, mudCutDb = -3.2f, presenceDb = 4.2f, airShelfDb = 2.4f,
                deEsser = 0.48f, compression = 0.74f, warmth = 0.48f, pocketCarve = 0.62f,
                delayMix = 0.13f, delayMs = 190, delayFeedback = 0.25f, reverbMix = 0.17f, reverbSize = 0.48f, reverbPreDelayMs = 22, stereoDoubler = 0.24f
            )
        ),
        VocalMixPreset(
            id = "rnb_soul",
            name = "R&B / Soul",
            character = "Lembut & Lebar",
            proTip = "Gunakan doubler halus dan air shelf 4 dB untuk menciptakan nuansa vokal sutra yang menyatu indah dengan instrumen.",
            params = VocalMixFxParams(
                presetId = "rnb_soul", hpfHz = 85f, mudCutDb = -2.0f, presenceDb = 2.2f, airShelfDb = 4.2f,
                deEsser = 0.44f, compression = 0.54f, warmth = 0.34f, pocketCarve = 0.40f,
                delayMix = 0.16f, delayMs = 280, delayFeedback = 0.30f, reverbMix = 0.26f, reverbSize = 0.68f, reverbPreDelayMs = 35, stereoDoubler = 0.32f
            )
        )
    )

    fun byId(id: String): VocalMixPreset = all.firstOrNull { it.id == id } ?: all.first()
}

// =====================================================================
// STAGE 3: PRO AUDIO MASTERING MODELS & PRESETS
// =====================================================================

data class MasteringParams(
    val presetId: String = "streaming_balanced",
    val subCutHz: Float = 32f,         // 20..60 Hz sub-rumble filter
    val lowPunchDb: Float = 1.6f,      // -4..+6 dB @ 85 Hz
    val midClarityDb: Float = 0.8f,    // -3..+4 dB @ 1.6 kHz
    val airShineDb: Float = 1.8f,      // -3..+6 dB @ 11 kHz
    val multibandGlue: Float = 0.48f,  // 0..1f 3-band bus compression
    val tapeExciter: Float = 0.24f,    // 0..1f analog warmth & harmonic sheen
    val stereoWidth: Float = 1.12f,    // 0.6..1.5x (keeps <180 Hz strictly mono!)
    val targetLufs: Float = -14.0f,    // -18..-8 LUFS loudness maximizer
    val ceilingDb: Float = -1.0f,      // -2.0..-0.2 dBTP true-peak brickwall
    val fadeInMs: Int = 0,             // 0..3000 ms smooth cosine intro fade
    val fadeOutMs: Int = 0             // 0..5000 ms smooth cosine outro fade
)

data class MasteringPreset(
    val id: String,
    val name: String,
    val genreHint: String,
    val proTip: String,
    val params: MasteringParams
)

data class MasteringTelemetry(
    val lufs: Float = -24f,
    val peakDb: Float = -12f,
    val dynamicRangeDb: Float = 12f,
    val limiterGrDb: Float = 0f,
    val correlation: Float = 1.0f,
    val bandEnergies: List<Float> = listOf(0.45f, 0.58f, 0.62f, 0.50f, 0.42f)
) {
    val platformBadge: String
        get() = when {
            lufs >= -10.5f -> "Club / Radio Keras"
            lufs >= -12.8f -> "Pop Komersial"
            lufs >= -14.8f -> "Spotify / YouTube Optimal"
            lufs >= -17.0f -> "Apple Music / Akustik"
            else -> "Dinamis / Lembut"
        }
}

object StudioMasteringPresets {
    val all: List<MasteringPreset> = listOf(
        MasteringPreset(
            id = "streaming_balanced",
            name = "Streaming -14",
            genreHint = "Spotify • YouTube",
            proTip = "Standar emas platform streaming modern dengan ceiling -1.0 dBTP agar tidak terkompresi kasar oleh normalisasi otomatis.",
            params = MasteringParams(
                presetId = "streaming_balanced", subCutHz = 32f, lowPunchDb = 1.5f, midClarityDb = 0.8f,
                airShineDb = 1.6f, multibandGlue = 0.46f, tapeExciter = 0.22f, stereoWidth = 1.10f,
                targetLufs = -14.0f, ceilingDb = -1.0f
            )
        ),
        MasteringPreset(
            id = "pop_radio",
            name = "Pop Radio",
            genreHint = "Cerah & Punchy",
            proTip = "Sedikit tambahan bass 85 Hz dan kilau 11 kHz dipadukan multiband glue supaya lagu terdengar besar di speaker HP maupun mobil.",
            params = MasteringParams(
                presetId = "pop_radio", subCutHz = 35f, lowPunchDb = 2.4f, midClarityDb = 1.2f,
                airShineDb = 2.6f, multibandGlue = 0.64f, tapeExciter = 0.32f, stereoWidth = 1.18f,
                targetLufs = -11.0f, ceilingDb = -0.6f
            )
        ),
        MasteringPreset(
            id = "acoustic_ballad",
            name = "Akustik / Ballad",
            genreHint = "Dinamis & Alami",
            proTip = "Hindari limiter terlalu keras agar petikan gitar dan napas vokal tetap terasa hidup dan lebar.",
            params = MasteringParams(
                presetId = "acoustic_ballad", subCutHz = 28f, lowPunchDb = 0.8f, midClarityDb = 0.5f,
                airShineDb = 1.4f, multibandGlue = 0.32f, tapeExciter = 0.28f, stereoWidth = 1.22f,
                targetLufs = -15.2f, ceilingDb = -1.0f
            )
        ),
        MasteringPreset(
            id = "dangdut_bass",
            name = "Dangdut / Koplo",
            genreHint = "Bass Kencang",
            proTip = "Fokuskan bass di tengah (mono <180 Hz) dan jaga kendang/bass tetap padat dengan sedikit boost mid clarity untuk vokal.",
            params = MasteringParams(
                presetId = "dangdut_bass", subCutHz = 36f, lowPunchDb = 3.6f, midClarityDb = 1.6f,
                airShineDb = 2.2f, multibandGlue = 0.68f, tapeExciter = 0.34f, stereoWidth = 1.15f,
                targetLufs = -10.5f, ceilingDb = -0.5f
            )
        ),
        MasteringPreset(
            id = "hiphop_trap",
            name = "Hip-Hop / Trap",
            genreHint = "Sub Dalam",
            proTip = "Potong sub ekstrem di bawah 30 Hz agar headroom lebih lega untuk kick dan 808 yang tebal.",
            params = MasteringParams(
                presetId = "hiphop_trap", subCutHz = 30f, lowPunchDb = 3.8f, midClarityDb = 0.6f,
                airShineDb = 2.0f, multibandGlue = 0.70f, tapeExciter = 0.38f, stereoWidth = 1.12f,
                targetLufs = -10.0f, ceilingDb = -0.4f
            )
        ),
        MasteringPreset(
            id = "warm_analog",
            name = "Analog Tape",
            genreHint = "Hangat & Klasik",
            proTip = "Saturasi tape halus melembutkan frekuensi tajam sekaligus merekatkan vokal dan instrumen secara musikal.",
            params = MasteringParams(
                presetId = "warm_analog", subCutHz = 32f, lowPunchDb = 1.8f, midClarityDb = 0.4f,
                airShineDb = 0.8f, multibandGlue = 0.52f, tapeExciter = 0.55f, stereoWidth = 1.06f,
                targetLufs = -13.5f, ceilingDb = -0.9f
            )
        ),
        MasteringPreset(
            id = "club_loud",
            name = "Club / EDM",
            genreHint = "Lebar & Maksimal",
            proTip = "Stereo imaging lebih lebar pada frekuensi tinggi dengan true-peak ceiling -0.3 dBTP untuk energi maksimal.",
            params = MasteringParams(
                presetId = "club_loud", subCutHz = 34f, lowPunchDb = 3.2f, midClarityDb = 1.0f,
                airShineDb = 3.0f, multibandGlue = 0.82f, tapeExciter = 0.42f, stereoWidth = 1.32f,
                targetLufs = -9.5f, ceilingDb = -0.3f
            )
        )
    )

    fun byId(id: String): MasteringPreset = all.firstOrNull { it.id == id } ?: all.first()
}

// =====================================================================
// NON-DESTRUCTIVE SESSION SERIALIZATION HELPERS
// =====================================================================

object StudioSessionCodec {
    fun encodePitchSession(settings: PitchCorrectionSettings, segments: List<PitchNoteSegment>): String =
        encodePitchSessionWithHarmonies(settings, segments, emptyList())

    fun encodePitchSessionWithHarmonies(
        settings: PitchCorrectionSettings,
        segments: List<PitchNoteSegment>,
        harmonies: List<VocalHarmonyTrack>
    ): String {
        val o = JSONObject()
        o.put("scale", settings.scale.name)
        o.put("strength", settings.strength.toDouble())
        o.put("smoothing", settings.smoothing.toDouble())
        o.put("formant", settings.formantPreserve.toDouble())
        o.put("driftSmooth", settings.pitchDriftSmooth.toDouble())
        o.put("vibratoScale", settings.vibratoScale.toDouble())
        o.put("snapGrid", settings.snapToScaleGrid)
        o.put("adaptiveBlobs", settings.adaptiveBlobs)
        val shifts = JSONObject()
        val noteMods = JSONObject()
        segments.forEach { seg ->
            if (kotlin.math.abs(seg.shiftSemitones) > 0.01f) {
                shifts.put(seg.id.toString(), seg.shiftSemitones.toDouble())
            }
            if (seg.driftAmount > 0.02f ||
                kotlin.math.abs(seg.vibratoScale - 1f) > 0.03f ||
                kotlin.math.abs(seg.formantShift) > 0.05f ||
                kotlin.math.abs(seg.amplitudeGain - 1f) > 0.03f ||
                seg.isMuted
            ) {
                noteMods.put(seg.id.toString(), JSONObject().apply {
                    put("d", seg.driftAmount.toDouble())
                    put("v", seg.vibratoScale.toDouble())
                    put("f", seg.formantShift.toDouble())
                    put("a", seg.amplitudeGain.toDouble())
                    put("m", seg.isMuted)
                })
            }
        }
        o.put("shifts", shifts)
        if (noteMods.length() > 0) o.put("noteMods", noteMods)
        if (harmonies.isNotEmpty()) {
            val hArr = JSONArray()
            harmonies.forEach { h ->
                val ho = JSONObject().apply {
                    put("id", h.id)
                    put("name", h.name)
                    put("voiceType", h.voiceType.name)
                    put("volume", h.volume.toDouble())
                    put("pan", h.pan.toDouble())
                    put("isMuted", h.isMuted)
                    put("detectedKeyName", h.detectedKeyName)
                    put("isManuallyEdited", h.isManuallyEdited)
                    put("formantShift", h.formantShift.toDouble())
                    put("humanize", h.humanize.toDouble())
                    put("warmth", h.warmth.toDouble())
                    put("reverbSend", h.reverbSend.toDouble())
                    put("isChordAware", h.isChordAware)
                    val hShifts = JSONObject()
                    h.noteShifts.forEach { (id, sh) ->
                        if (kotlin.math.abs(sh) > 0.01f) hShifts.put(id.toString(), sh.toDouble())
                    }
                    put("noteShifts", hShifts)
                    if (h.mutedNoteIds.isNotEmpty()) {
                        val mArr = JSONArray()
                        h.mutedNoteIds.sorted().forEach { mArr.put(it) }
                        put("mutedNoteIds", mArr)
                    }
                }
                hArr.put(ho)
            }
            o.put("harmonies", hArr)
        }
        return o.toString()
    }

    fun decodePitchSession(json: String?): Pair<PitchCorrectionSettings, Map<Int, Float>>? {
        val full = decodePitchSessionFull(json) ?: return null
        return full.settings to full.shifts
    }

    fun decodePitchSessionFull(json: String?): PitchSessionData? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(json)
            val scaleName = o.optString("scale", PitchScalePreset.C_MAJOR.name)
            val scale = PitchScalePreset.entries.firstOrNull { it.name == scaleName } ?: PitchScalePreset.C_MAJOR
            val settings = PitchCorrectionSettings(
                scale = scale,
                strength = o.optDouble("strength", 0.85).toFloat().coerceIn(0f, 1f),
                smoothing = o.optDouble("smoothing", 0.45).toFloat().coerceIn(0f, 1f),
                formantPreserve = o.optDouble("formant", 0.70).toFloat().coerceIn(0f, 1f),
                pitchDriftSmooth = o.optDouble("driftSmooth", 0.25).toFloat().coerceIn(0f, 1f),
                vibratoScale = o.optDouble("vibratoScale", 1.0).toFloat().coerceIn(0f, 2f),
                snapToScaleGrid = o.optBoolean("snapGrid", true),
                adaptiveBlobs = o.optBoolean("adaptiveBlobs", false)
            )
            val map = HashMap<Int, Float>()
            val shiftsObj = o.optJSONObject("shifts")
            if (shiftsObj != null) {
                val keys = shiftsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val id = k.toIntOrNull() ?: continue
                    map[id] = shiftsObj.optDouble(k, 0.0).toFloat().coerceIn(-6f, 6f)
                }
            }
            val modsMap = HashMap<Int, MelodyneNoteMod>()
            val modsObj = o.optJSONObject("noteMods")
            if (modsObj != null) {
                val mk = modsObj.keys()
                while (mk.hasNext()) {
                    val k = mk.next()
                    val id = k.toIntOrNull() ?: continue
                    val mo = modsObj.optJSONObject(k) ?: continue
                    modsMap[id] = MelodyneNoteMod(
                        driftAmount = mo.optDouble("d", 0.0).toFloat().coerceIn(0f, 1f),
                        vibratoScale = mo.optDouble("v", 1.0).toFloat().coerceIn(0f, 2f),
                        formantShift = mo.optDouble("f", 0.0).toFloat().coerceIn(-6f, 6f),
                        amplitudeGain = mo.optDouble("a", 1.0).toFloat().coerceIn(0.25f, 2f),
                        isMuted = mo.optBoolean("m", false)
                    )
                }
            }
            val harmonies = ArrayList<VocalHarmonyTrack>()
            val hArr = o.optJSONArray("harmonies")
            if (hArr != null) {
                for (i in 0 until hArr.length()) {
                    val ho = hArr.optJSONObject(i) ?: continue
                    val vtName = ho.optString("voiceType", HarmonyVoiceType.HIGH_THIRD.name)
                    val vt = HarmonyVoiceType.entries.firstOrNull { it.name == vtName } ?: HarmonyVoiceType.HIGH_THIRD
                    val hMap = HashMap<Int, Float>()
                    val hsObj = ho.optJSONObject("noteShifts")
                    if (hsObj != null) {
                        val hKeys = hsObj.keys()
                        while (hKeys.hasNext()) {
                            val k = hKeys.next()
                            val id = k.toIntOrNull() ?: continue
                            hMap[id] = hsObj.optDouble(k, 0.0).toFloat().coerceIn(-12f, 12f)
                        }
                    }
                    val mutedIds = HashSet<Int>()
                    val mArr = ho.optJSONArray("mutedNoteIds")
                    if (mArr != null) {
                        for (mi in 0 until mArr.length()) {
                            mutedIds.add(mArr.optInt(mi))
                        }
                    }
                    harmonies.add(
                        VocalHarmonyTrack(
                            id = ho.optString("id", "harm_$i"),
                            name = ho.optString("name", "Harmony ${vt.shortLabel}"),
                            voiceType = vt,
                            volume = ho.optDouble("volume", 0.56).toFloat().coerceIn(0f, 1.2f),
                            pan = ho.optDouble("pan", 0.0).toFloat().coerceIn(-1f, 1f),
                            isMuted = ho.optBoolean("isMuted", false),
                            detectedKeyName = ho.optString("detectedKeyName", scale.label),
                            noteShifts = hMap,
                            isManuallyEdited = ho.optBoolean("isManuallyEdited", false),
                            formantShift = ho.optDouble("formantShift", 0.0).toFloat().coerceIn(-4f, 4f),
                            humanize = ho.optDouble("humanize", 0.45).toFloat().coerceIn(0f, 1f),
                            warmth = ho.optDouble("warmth", 0.35).toFloat().coerceIn(0f, 1f),
                            reverbSend = ho.optDouble("reverbSend", 0.18).toFloat().coerceIn(0f, 0.6f),
                            isChordAware = ho.optBoolean("isChordAware", false),
                            mutedNoteIds = mutedIds
                        )
                    )
                }
            }
            PitchSessionData(settings = settings, shifts = map, harmonies = harmonies, noteMods = modsMap)
        }.getOrNull()
    }

    fun encodeMixParams(p: VocalMixFxParams): String = JSONObject().apply {
        put("presetId", p.presetId)
        put("vocalVolume", p.vocalVolume.toDouble())
        put("musicVolume", p.musicVolume.toDouble())
        put("vocalOffsetMs", p.vocalOffsetMs)
        put("hpfHz", p.hpfHz.toDouble())
        put("bodyGainDb", p.bodyGainDb.toDouble())
        put("mudCutDb", p.mudCutDb.toDouble())
        put("presenceDb", p.presenceDb.toDouble())
        put("airShelfDb", p.airShelfDb.toDouble())
        put("deEsser", p.deEsser.toDouble())
        put("compression", p.compression.toDouble())
        put("warmth", p.warmth.toDouble())
        put("pocketCarve", p.pocketCarve.toDouble())
        put("delayMix", p.delayMix.toDouble())
        put("delayMs", p.delayMs)
        put("delayFeedback", p.delayFeedback.toDouble())
        put("reverbMix", p.reverbMix.toDouble())
        put("reverbSize", p.reverbSize.toDouble())
        put("reverbPreDelayMs", p.reverbPreDelayMs)
        put("stereoDoubler", p.stereoDoubler.toDouble())
        put("noiseGate", p.noiseGate.toDouble())
        put("vocalPan", p.vocalPan.toDouble())
        put("bpm", p.bpm)
    }.toString()

    fun decodeMixParams(json: String?): VocalMixFxParams? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(json)
            VocalMixFxParams(
                presetId = o.optString("presetId", "pop_studio"),
                vocalVolume = o.optDouble("vocalVolume", 1.10).toFloat().coerceIn(0f, 2f),
                musicVolume = o.optDouble("musicVolume", 0.82).toFloat().coerceIn(0f, 1.5f),
                vocalOffsetMs = o.optInt("vocalOffsetMs", -55).coerceIn(-250, 250),
                hpfHz = o.optDouble("hpfHz", 90.0).toFloat().coerceIn(40f, 220f),
                bodyGainDb = o.optDouble("bodyGainDb", 0.0).toFloat().coerceIn(-4f, 5f),
                mudCutDb = o.optDouble("mudCutDb", -2.5).toFloat().coerceIn(-8f, 4f),
                presenceDb = o.optDouble("presenceDb", 3.0).toFloat().coerceIn(-6f, 8f),
                airShelfDb = o.optDouble("airShelfDb", 3.5).toFloat().coerceIn(-4f, 8f),
                deEsser = o.optDouble("deEsser", 0.42).toFloat().coerceIn(0f, 1f),
                compression = o.optDouble("compression", 0.55).toFloat().coerceIn(0f, 1f),
                warmth = o.optDouble("warmth", 0.22).toFloat().coerceIn(0f, 1f),
                pocketCarve = o.optDouble("pocketCarve", 0.42).toFloat().coerceIn(0f, 1f),
                delayMix = o.optDouble("delayMix", 0.14).toFloat().coerceIn(0f, 0.55f),
                delayMs = o.optInt("delayMs", 240).coerceIn(80, 480),
                delayFeedback = o.optDouble("delayFeedback", 0.28).toFloat().coerceIn(0f, 0.6f),
                reverbMix = o.optDouble("reverbMix", 0.20).toFloat().coerceIn(0f, 0.6f),
                reverbSize = o.optDouble("reverbSize", 0.58).toFloat().coerceIn(0.2f, 1f),
                reverbPreDelayMs = o.optInt("reverbPreDelayMs", 28).coerceIn(10, 65),
                stereoDoubler = o.optDouble("stereoDoubler", 0.18).toFloat().coerceIn(0f, 0.55f),
                noiseGate = o.optDouble("noiseGate", 0.22).toFloat().coerceIn(0f, 1f),
                vocalPan = o.optDouble("vocalPan", 0.0).toFloat().coerceIn(-1f, 1f),
                bpm = o.optInt("bpm", 120).coerceIn(60, 200)
            )
        }.getOrNull()
    }

    fun encodeMasterParams(p: MasteringParams): String = JSONObject().apply {
        put("presetId", p.presetId)
        put("subCutHz", p.subCutHz.toDouble())
        put("lowPunchDb", p.lowPunchDb.toDouble())
        put("midClarityDb", p.midClarityDb.toDouble())
        put("airShineDb", p.airShineDb.toDouble())
        put("multibandGlue", p.multibandGlue.toDouble())
        put("tapeExciter", p.tapeExciter.toDouble())
        put("stereoWidth", p.stereoWidth.toDouble())
        put("targetLufs", p.targetLufs.toDouble())
        put("ceilingDb", p.ceilingDb.toDouble())
        put("fadeInMs", p.fadeInMs)
        put("fadeOutMs", p.fadeOutMs)
    }.toString()

    fun decodeMasterParams(json: String?): MasteringParams? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(json)
            MasteringParams(
                presetId = o.optString("presetId", "streaming_balanced"),
                subCutHz = o.optDouble("subCutHz", 32.0).toFloat().coerceIn(20f, 60f),
                lowPunchDb = o.optDouble("lowPunchDb", 1.6).toFloat().coerceIn(-4f, 6f),
                midClarityDb = o.optDouble("midClarityDb", 0.8).toFloat().coerceIn(-3f, 4f),
                airShineDb = o.optDouble("airShineDb", 1.8).toFloat().coerceIn(-3f, 6f),
                multibandGlue = o.optDouble("multibandGlue", 0.48).toFloat().coerceIn(0f, 1f),
                tapeExciter = o.optDouble("tapeExciter", 0.24).toFloat().coerceIn(0f, 1f),
                stereoWidth = o.optDouble("stereoWidth", 1.12).toFloat().coerceIn(0.6f, 1.5f),
                targetLufs = o.optDouble("targetLufs", -14.0).toFloat().coerceIn(-18f, -8f),
                ceilingDb = o.optDouble("ceilingDb", -1.0).toFloat().coerceIn(-2.0f, -0.2f),
                fadeInMs = o.optInt("fadeInMs", 0).coerceIn(0, 3000),
                fadeOutMs = o.optInt("fadeOutMs", 0).coerceIn(0, 5000)
            )
        }.getOrNull()
    }
}
