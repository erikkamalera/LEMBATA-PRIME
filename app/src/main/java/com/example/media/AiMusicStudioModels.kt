package com.example.media

import kotlin.math.abs
import kotlin.math.roundToInt

enum class AiMusicTab(val title: String, val shortTitle: String) {
    SEPARATOR("Separator & Backing", "Stem"),
    ANALYZER("Music Analyzer", "Analisis"),
    PITCH_TEMPO("Pitch, Tempo & Metro", "Pitch/BPM"),
    LYRICS("Lyrics & Karaoke", "Lirik"),
    EDITOR_FX("Editor, FX & Vokal", "Editor/FX"),
    PRACTICE("Practice Tools", "Latihan"),
    PROJECTS("Proyek & Ekspor", "Proyek")
}

enum class StudioPerfTier(val label: String, val subtitle: String, val maxDecodeSeconds: Int, val spectrogramFrames: Int) {
    LITE("Lite", "Hemat RAM/Baterai", 90, 32),
    STANDARD("Standard", "Seimbang HD", 180, 48),
    PROFESSIONAL("Professional", "Analisis Penuh", 240, 64);

    companion object {
        fun fromReport(tier: DevicePerformanceTier): StudioPerfTier = when (tier) {
            DevicePerformanceTier.LOW_END -> LITE
            DevicePerformanceTier.MID_RANGE -> STANDARD
            DevicePerformanceTier.FLAGSHIP -> PROFESSIONAL
        }
    }
}

enum class MetronomeSound(val label: String) {
    WOOD("Kayu"),
    BEEP("Beep Digital"),
    COWBELL("Cowbell"),
    CLICK("Click Studio")
}

enum class BackingTrackPreset(
    val id: String,
    val label: String,
    val description: String,
    val vocalsGain: Float,
    val drumsGain: Float,
    val bassGain: Float,
    val otherGain: Float
) {
    KARAOKE("karaoke", "Karaoke (Tanpa Vokal)", "Hapus vokal untuk bernyanyi", 0f, 1f, 1f, 1f),
    NO_DRUMS("no_drums", "Tanpa Drum", "Latihan drummer dengan musik", 1f, 0f, 1f, 1f),
    NO_BASS("no_bass", "Tanpa Bass", "Latihan bassist dengan drum & harmoni", 1f, 1f, 0f, 1f),
    NO_OTHER("no_other", "Tanpa Instrumen Lain", "Latihan gitar/piano dengan rhythm", 1f, 1f, 1f, 0f),
    ACAPELLA("acapella", "Acapella (Vokal Saja)", "Isolasi vokal untuk analisis/remix", 1f, 0f, 0f, 0f),
    DRUM_TRACK("drum_only", "Drum Track", "Hanya jalur perkusi/drum", 0f, 1.1f, 0f, 0f),
    BASS_TRACK("bass_only", "Bass Track", "Hanya jalur bassline", 0f, 0f, 1.15f, 0f),
    OTHER_TRACK("other_only", "Gitar/Keys Backing", "Fokus instrumen harmonik/melodik", 0f, 0f, 0f, 1.1f),
    DRUM_BASS("rhythm_section", "Rhythm Section", "Drum + Bass untuk jamming", 0f, 1f, 1f, 0f),
    FULL_MIX("full_mix", "Full Mix", "Semua jalur seimbang", 1f, 1f, 1f, 1f)
}

data class CustomBackingPreset(
    val id: String,
    val name: String,
    val vocalsGain: Float,
    val drumsGain: Float,
    val bassGain: Float,
    val otherGain: Float
)

data class ChordEvent(
    val startMs: Long,
    val endMs: Long,
    val rootIndex: Int, // 0=C .. 11=B
    val isMinor: Boolean,
    val confidence: Float
) {
    val label: String get() = MusicTheoryUtil.chordName(rootIndex, isMinor)
    fun transposedLabel(semitones: Int): String {
        val shifted = ((rootIndex + semitones) % 12 + 12) % 12
        return MusicTheoryUtil.chordName(shifted, isMinor)
    }
}

data class SongSection(
    val id: Int,
    val name: String, // Intro, Verse, Chorus, Bridge, Outro
    val startMs: Long,
    val endMs: Long,
    val energy: Float,
    val isFavorite: Boolean = false
)

data class AiMusicAnalysisResult(
    val uri: String,
    val title: String,
    val durationMs: Long,
    val tempoResult: TempoAnalysisResult,
    val keyRootIndex: Int,
    val keyIsMinor: Boolean,
    val keyLabel: String,
    val keyConfidence: Float,
    val chords: List<ChordEvent>,
    val sections: List<SongSection>,
    val vocalActivityRatio: Float, // 0..1 approximate mid-center vocal presence
    val spectrumBins: FloatArray,  // 48 bins normalized 0..1 (20Hz..16kHz log)
    val spectrogram: List<FloatArray>, // time frames × 24 freq bands
    val waveform: FloatArray,
    val sampleRate: Int,
    val isStereo: Boolean
) {
    fun transposedKeyLabel(semitones: Int): String {
        val shifted = ((keyRootIndex + semitones) % 12 + 12) % 12
        val suffix = if (keyIsMinor) " Minor" else " Mayor"
        return "${MusicTheoryUtil.NOTE_NAMES[shifted]}$suffix"
    }
}

data class LyricLine(
    val id: Long,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val singerTag: String = ""
)

data class AudioEnhanceParams(
    val noiseReduction: Float = 0.25f, // 0..1
    val humRemovalHz: Int = 0,         // 0=off, 60, 80
    val vocalClarity: Float = 0.2f,    // 0..1
    val deEsser: Float = 0.15f,        // 0..1
    val deReverb: Float = 0.1f,        // 0..1
    val normalizeLoudness: Boolean = true,
    val wetDryMix: Float = 1f          // 0=original, 1=full effect
)

data class AudioEditState(
    val trimStartFrac: Float = 0f,
    val trimEndFrac: Float = 1f,
    val gainDb: Float = 0f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val normalized: Boolean = false,
    val reversed: Boolean = false,
    val silenceRemoved: Boolean = false,
    val noiseGateLevel: Float = 0f,
    val markersMs: List<Long> = emptyList(),
    val loopStartFrac: Float = 0f,
    val loopEndFrac: Float = 1f
)

data class AiExportConfig(
    val sampleRate: Int = STUDIO_SAMPLE_RATE, // 22050, 44100, 48000
    val bitDepth: Int = 16,                   // 16 or 24
    val stereo: Boolean = true,
    val subFolder: String = "LEMBATA_AI_STUDIO"
)

data class AiStudioProject(
    val id: String,
    val title: String,
    val sourceUri: String,
    val sourceTitle: String,
    val folder: String = "Umum",
    val isFavorite: Boolean = false,
    val bpm: Float = 0f,
    val keyLabel: String = "-",
    val durationMs: Long = 0L,
    val semitoneShift: Int = 0,
    val centsShift: Int = 0,
    val speedPercent: Int = 100,
    val updatedAt: Long = System.currentTimeMillis(),
    val notes: String = ""
)

data class SetlistItem(
    val id: String,
    val title: String,
    val uri: String,
    val bpm: Float = 120f,
    val keyLabel: String = "C Mayor",
    val semitoneShift: Int = 0,
    val speedPercent: Int = 100
)

data class PracticeLogEntry(
    val id: String,
    val label: String,
    val durationSec: Long,
    val bpm: Float,
    val timestamp: Long = System.currentTimeMillis()
)

data class TunerReading(
    val frequencyHz: Float,
    val noteName: String,
    val octave: Int,
    val midiNote: Float,
    val centsOff: Float,
    val confidence: Float
) {
    val fullNote: String get() = "$noteName$octave"
    val isInTune: Boolean get() = abs(centsOff) <= 6f
}

data class GuitarChordDiagram(
    val name: String,
    val root: String,
    val quality: String,
    /** E A D G B E (-1=muted, 0=open, 1..n=fret) */
    val frets: List<Int>,
    val pianoOffsets: List<Int>
)

data class ScalePattern(
    val name: String,
    val intervals: List<Int>,
    val description: String
)

object MusicTheoryUtil {
    val NOTE_NAMES = listOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")

    fun chordName(rootIndex: Int, isMinor: Boolean): String {
        val note = NOTE_NAMES[((rootIndex % 12) + 12) % 12]
        return if (isMinor) "${note}m" else note
    }

    fun transposeKeyLabel(label: String, semitones: Int): String {
        if (label.isBlank() || label == "-") return label
        val parts = label.trim().split(" ")
        val rootStr = parts.firstOrNull() ?: return label
        val idx = NOTE_NAMES.indexOfFirst { it.equals(rootStr, ignoreCase = true) }
            .let { if (it >= 0) it else aliasToIndex(rootStr) }
        if (idx < 0) return label
        val shifted = ((idx + semitones) % 12 + 12) % 12
        val suffix = parts.drop(1).joinToString(" ")
        return if (suffix.isNotEmpty()) "${NOTE_NAMES[shifted]} $suffix" else NOTE_NAMES[shifted]
    }

    private fun aliasToIndex(name: String): Int = when (name.trim().lowercase()) {
        "db" -> 1; "d#" -> 3; "gb" -> 6; "g#" -> 8; "a#" -> 10; else -> -1
    }

    fun midiToNoteLabel(midi: Int): String {
        val note = NOTE_NAMES[((midi % 12) + 12) % 12]
        val octave = (midi / 12) - 1
        return "$note$octave"
    }

    fun frequencyToMidi(hz: Float): Float {
        if (hz <= 10f) return 0f
        return (69.0 + 12.0 * kotlin.math.ln(hz.toDouble() / 440.0) / kotlin.math.ln(2.0)).toFloat()
    }

    fun midiToFrequency(midi: Float): Float {
        return (440.0 * Math.pow(2.0, (midi - 69f) / 12.0)).toFloat()
    }

    fun centsBetween(actualHz: Float, targetHz: Float): Float {
        if (actualHz <= 10f || targetHz <= 10f) return 0f
        return (1200.0 * kotlin.math.ln(actualHz.toDouble() / targetHz.toDouble()) / kotlin.math.ln(2.0)).toFloat()
    }

    val GUITAR_TUNING = listOf(
        "E2" to 82.41f, "A2" to 110.00f, "D3" to 146.83f,
        "G3" to 196.00f, "B3" to 246.94f, "E4" to 329.63f
    )

    val BASS_TUNING = listOf(
        "E1" to 41.20f, "A1" to 55.00f, "D2" to 73.42f, "G2" to 98.00f
    )

    val CHORD_LIBRARY: List<GuitarChordDiagram> = listOf(
        GuitarChordDiagram("C", "C", "Mayor", listOf(-1, 3, 2, 0, 1, 0), listOf(0, 4, 7)),
        GuitarChordDiagram("Cm", "C", "Minor", listOf(-1, 3, 5, 5, 4, 3), listOf(0, 3, 7)),
        GuitarChordDiagram("D", "D", "Mayor", listOf(-1, -1, 0, 2, 3, 2), listOf(2, 6, 9)),
        GuitarChordDiagram("Dm", "D", "Minor", listOf(-1, -1, 0, 2, 3, 1), listOf(2, 5, 9)),
        GuitarChordDiagram("E", "E", "Mayor", listOf(0, 2, 2, 1, 0, 0), listOf(4, 8, 11)),
        GuitarChordDiagram("Em", "E", "Minor", listOf(0, 2, 2, 0, 0, 0), listOf(4, 7, 11)),
        GuitarChordDiagram("F", "F", "Mayor", listOf(1, 3, 3, 2, 1, 1), listOf(5, 9, 0)),
        GuitarChordDiagram("Fm", "F", "Minor", listOf(1, 3, 3, 1, 1, 1), listOf(5, 8, 0)),
        GuitarChordDiagram("G", "G", "Mayor", listOf(3, 2, 0, 0, 0, 3), listOf(7, 11, 2)),
        GuitarChordDiagram("Gm", "G", "Minor", listOf(3, 5, 5, 3, 3, 3), listOf(7, 10, 2)),
        GuitarChordDiagram("A", "A", "Mayor", listOf(-1, 0, 2, 2, 2, 0), listOf(9, 1, 4)),
        GuitarChordDiagram("Am", "A", "Minor", listOf(-1, 0, 2, 2, 1, 0), listOf(9, 0, 4)),
        GuitarChordDiagram("B", "B", "Mayor", listOf(-1, 2, 4, 4, 4, 2), listOf(11, 3, 6)),
        GuitarChordDiagram("Bm", "B", "Minor", listOf(-1, 2, 4, 4, 3, 2), listOf(11, 2, 6)),
        GuitarChordDiagram("C7", "C", "Dominan 7", listOf(-1, 3, 2, 3, 1, 0), listOf(0, 4, 7, 10)),
        GuitarChordDiagram("G7", "G", "Dominan 7", listOf(3, 2, 0, 0, 0, 1), listOf(7, 11, 2, 5))
    )

    val SCALE_LIBRARY: List<ScalePattern> = listOf(
        ScalePattern("Mayor (Ionian)", listOf(0, 2, 4, 5, 7, 9, 11), "Terang, pop & lagu klasik"),
        ScalePattern("Minor Alami (Aeolian)", listOf(0, 2, 3, 5, 7, 8, 10), "Emosional, ballad & rock"),
        ScalePattern("Pentatonik Mayor", listOf(0, 2, 4, 7, 9), "Solo gitar ceria & country"),
        ScalePattern("Pentatonik Minor", listOf(0, 3, 5, 7, 10), "Improvisasi blues & rock"),
        ScalePattern("Blues", listOf(0, 3, 5, 6, 7, 10), "Ekspresi soul & jazz"),
        ScalePattern("Dorian", listOf(0, 2, 3, 5, 7, 9, 10), "Groove funk & fusion")
    )

    val COMMON_PROGRESSIONS: List<Pair<String, String>> = listOf(
        "Pop Klasik (I–V–vi–IV)" to "C → G → Am → F",
        "Ballad (vi–IV–I–V)" to "Am → F → C → G",
        "50s Doo-Wop (I–vi–IV–V)" to "C → Am → F → G",
        "Jazz Standard (ii–V–I)" to "Dm → G → C",
        "Rock Anthemic (I–IV–V)" to "G → C → D"
    )

    fun scaleNotes(rootIndex: Int, intervals: List<Int>): List<String> =
        intervals.map { NOTE_NAMES[((rootIndex + it) % 12 + 12) % 12] }

    fun bpmToBeatMs(bpm: Float): Long = (60_000.0 / bpm.coerceIn(30f, 300f)).roundToInt().toLong()
}
