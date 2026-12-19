package com.example.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

enum class FlChannelType(val label: String, val shortLabel: String, val isMelodic: Boolean, val colorHex: Long) {
    KICK("Kick 808", "KICK", false, 0xFFE5534B),
    SNARE("Snare Tight", "SNAR", false, 0xFFF0883E),
    CLAP("Clap Studio", "CLAP", false, 0xFFE3B341),
    HIHAT("Hi-Hat Crisp", "HHAT", false, 0xFF3FB950),
    PERC("Perc Rim", "PERC", false, 0xFF56D4DD),
    BASS("Sub Bass", "BASS", true, 0xFF388BFD),
    LEAD("Super Lead", "LEAD", true, 0xFFA371F7),
    PAD("Warm Pad", "PAD ", true, 0xFFDB61A2)
}

data class FlChannelMix(
    val volume: Float = 0.85f,     // 0..1.2
    val pan: Float = 0f,           // -1..1
    val muted: Boolean = false,
    val solo: Boolean = false,
    val reverbSend: Float = 0.12f, // 0..1
    val delaySend: Float = 0.08f,  // 0..1
    val drive: Float = 0.0f        // 0..1
)

data class FlNote(
    val step: Int,          // 0..15
    val midiNote: Int,      // 48 (C3) .. 72 (C5)
    val lengthSteps: Int = 1,
    val velocity: Float = 0.88f
)

data class FlPattern(
    val index: Int,
    val name: String,
    /** 8 channels × 16 steps boolean grid */
    val steps: List<List<Boolean>>,
    /** 8 channels × 16 steps velocity (0.2..1.0) */
    val velocities: List<List<Float>>,
    /** Piano roll melodic notes per channel index (5=BASS, 6=LEAD, 7=PAD) */
    val pianoRoll: Map<Int, List<FlNote>>
)

data class FlStudioProject(
    val bpm: Float = 128f,
    val swing: Float = 0.08f, // 0..0.60
    val masterVolume: Float = 0.90f,
    val masterEqLow: Float = 0f,  // -6..+6 dB
    val masterEqMid: Float = 0f,  // -6..+6 dB
    val masterEqHigh: Float = 0f, // -6..+6 dB
    val songMode: Boolean = false,
    /** 8 bars playlist arrangement; value is pattern index 0..3 or -1 (mute) */
    val playlist: List<Int> = listOf(0, 0, 1, 1, 2, 2, 3, 1),
    val mixer: List<FlChannelMix> = defaultMixer(),
    val patterns: List<FlPattern> = FlStudioPresets.edmClub().patterns
) {
    companion object {
        fun defaultMixer(): List<FlChannelMix> = listOf(
            FlChannelMix(volume = 0.96f, pan = 0f, reverbSend = 0.04f, delaySend = 0f, drive = 0.14f), // KICK
            FlChannelMix(volume = 0.78f, pan = -0.05f, reverbSend = 0.18f, delaySend = 0.05f, drive = 0.08f), // SNARE
            FlChannelMix(volume = 0.72f, pan = 0.08f, reverbSend = 0.24f, delaySend = 0.08f, drive = 0.04f), // CLAP
            FlChannelMix(volume = 0.56f, pan = 0.22f, reverbSend = 0.14f, delaySend = 0.16f, drive = 0f), // HIHAT
            FlChannelMix(volume = 0.62f, pan = -0.24f, reverbSend = 0.18f, delaySend = 0.20f, drive = 0.05f), // PERC
            FlChannelMix(volume = 0.82f, pan = 0f, reverbSend = 0.05f, delaySend = 0.04f, drive = 0.18f), // BASS
            FlChannelMix(volume = 0.64f, pan = -0.10f, reverbSend = 0.30f, delaySend = 0.34f, drive = 0.08f), // LEAD
            FlChannelMix(volume = 0.54f, pan = 0.04f, reverbSend = 0.48f, delaySend = 0.18f, drive = 0f) // PAD
        )
    }
}

object FlStudioPresets {

    private fun grid(vararg rows: String): List<List<Boolean>> =
        rows.map { r -> r.replace(" ", "").take(16).padEnd(16, '.').map { it == 'x' || it == 'X' } }

    private fun vels(vararg rows: String): List<List<Float>> =
        rows.map { r -> r.replace(" ", "").take(16).padEnd(16, '.').map { if (it == 'X') 1.0f else if (it == 'x') 0.74f else 0.78f } }

    fun emptyPattern(index: Int): FlPattern = FlPattern(
        index = index,
        name = "Pattern ${index + 1}",
        steps = List(8) { List(16) { false } },
        velocities = List(8) { List(16) { 0.82f } },
        pianoRoll = emptyMap()
    )

    fun edmClub(): FlStudioProject {
        val pat1 = FlPattern(
            index = 0, name = "Main Drop",
            steps = grid(
                "X... X... X... X...", // KICK
                ".... X... .... X...", // SNARE
                ".... x... .... x...", // CLAP
                "..x. ..x. ..x. ..x.", // HIHAT
                "..x. ...x ..x. .x..", // PERC
                "X.x. ..x. X.x. ..x.", // BASS
                "x... x.x. ..x. x...", // LEAD
                "x... .... x... ...."  // PAD
            ),
            velocities = vels(
                "X... X... X... X...",
                ".... X... .... X...",
                ".... x... .... x...",
                "..x. ..x. ..x. ..x.",
                "..x. ...x ..x. .x..",
                "X.x. ..x. X.x. ..x.",
                "x... x.x. ..x. x...",
                "x... .... x... ...."
            ),
            pianoRoll = mapOf(
                5 to listOf(
                    FlNote(0, 45, 2, 0.95f), FlNote(2, 45, 1, 0.72f), FlNote(6, 48, 2, 0.85f),
                    FlNote(8, 41, 2, 0.95f), FlNote(10, 41, 1, 0.75f), FlNote(14, 43, 2, 0.88f)
                ),
                6 to listOf(
                    FlNote(0, 69, 2, 0.85f), FlNote(4, 72, 2, 0.92f), FlNote(6, 71, 2, 0.78f),
                    FlNote(10, 67, 2, 0.88f), FlNote(12, 64, 3, 0.82f)
                ),
                7 to listOf(
                    FlNote(0, 57, 8, 0.65f), FlNote(0, 60, 8, 0.58f), FlNote(0, 64, 8, 0.55f),
                    FlNote(8, 53, 8, 0.65f), FlNote(8, 57, 8, 0.58f), FlNote(8, 60, 8, 0.55f)
                )
            )
        )
        val pat2 = pat1.copy(
            index = 1, name = "Peak Lead",
            steps = grid(
                "X... X... X... X...",
                ".... X... .... X..x",
                ".... X... .... X...",
                "x.x. x.x. x.x. x.x.",
                "...x ..x. .x.. ..x.",
                "X.x. ..x. X.x. .x.x",
                "x.x. x.x. x.x. x.x.",
                "x... .... x... ...."
            ),
            pianoRoll = mapOf(
                5 to listOf(
                    FlNote(0, 45, 2, 1f), FlNote(2, 52, 1, 0.75f), FlNote(6, 48, 2, 0.9f),
                    FlNote(8, 43, 2, 1f), FlNote(10, 50, 1, 0.75f), FlNote(13, 45, 1, 0.75f), FlNote(15, 48, 1, 0.8f)
                ),
                6 to listOf(
                    FlNote(0, 69, 2, 0.9f), FlNote(2, 72, 1, 0.8f), FlNote(4, 71, 2, 0.88f), FlNote(6, 69, 2, 0.8f),
                    FlNote(8, 67, 2, 0.9f), FlNote(10, 69, 2, 0.85f), FlNote(12, 72, 2, 0.95f), FlNote(14, 71, 2, 0.8f)
                ),
                7 to pat1.pianoRoll[7].orEmpty()
            )
        )
        val pat3 = emptyPattern(2).copy(
            name = "Break Pad",
            steps = grid(
                "x... .... .... ....",
                ".... .... .... ....",
                ".... .... .... ..x.",
                "..x. ..x. ..x. ..x.",
                "...x .... ...x ....",
                "x... .... x... ....",
                "x... ..x. .... x...",
                "x... .... x... ...."
            ),
            pianoRoll = mapOf(
                5 to listOf(FlNote(0, 45, 6, 0.7f), FlNote(8, 41, 6, 0.7f)),
                6 to listOf(FlNote(0, 64, 4, 0.72f), FlNote(6, 67, 4, 0.70f), FlNote(12, 69, 4, 0.75f)),
                7 to pat1.pianoRoll[7].orEmpty()
            )
        )
        val pat4 = emptyPattern(3).copy(
            name = "Build Fill",
            steps = grid(
                "X... X... X.X. XXXX",
                ".... X... X.x. xxxx",
                ".... .... X... XXXX",
                "x.x. x.x. xxxx xxxx",
                ".... ..x. ..x. x.x.",
                "X.x. X.x. X.x. X...",
                "x... x... x.x. x.x.",
                "x... .... .... ...."
            ),
            pianoRoll = pat1.pianoRoll
        )
        return FlStudioProject(bpm = 128f, swing = 0.04f, patterns = listOf(pat1, pat2, pat3, pat4))
    }

    fun lofiChill(): FlStudioProject {
        val pat1 = FlPattern(
            index = 0, name = "Lo-Fi Loop",
            steps = grid(
                "X... ..x. ..X. ....",
                ".... X... .... X...",
                ".... x... .... x...",
                "x.x. x.x. x.x. x.x.",
                "...x .... ..x. ....",
                "x... .... x... ..x.",
                "x... ..x. .... x...",
                "x... .... x... ...."
            ),
            velocities = vels(
                "X... ..x. ..X. ....",
                ".... X... .... X...",
                ".... x... .... x...",
                "x.x. x.x. x.x. x.x.",
                "...x .... ..x. ....",
                "x... .... x... ..x.",
                "x... ..x. .... x...",
                "x... .... x... ...."
            ),
            pianoRoll = mapOf(
                5 to listOf(FlNote(0, 48, 6, 0.85f), FlNote(8, 45, 5, 0.8f), FlNote(14, 43, 2, 0.72f)),
                6 to listOf(FlNote(0, 64, 3, 0.65f), FlNote(6, 67, 3, 0.60f), FlNote(12, 62, 4, 0.65f)),
                7 to listOf(
                    FlNote(0, 55, 8, 0.55f), FlNote(0, 59, 8, 0.52f), FlNote(0, 64, 8, 0.52f),
                    FlNote(8, 53, 8, 0.55f), FlNote(8, 57, 8, 0.52f), FlNote(8, 60, 8, 0.52f)
                )
            )
        )
        return FlStudioProject(
            bpm = 86f,
            swing = 0.28f,
            playlist = listOf(0, 0, 1, 0, 2, 0, 1, 0),
            patterns = listOf(pat1, pat1.copy(index = 1, name = "Lo-Fi B"), pat1.copy(index = 2, name = "Dusty Break"), pat1.copy(index = 3, name = "Outro"))
        )
    }

    fun trap808(): FlStudioProject {
        val pat1 = FlPattern(
            index = 0, name = "Trap Hard",
            steps = grid(
                "X... ..x. ..X. .x..",
                ".... .... X... ....",
                ".... .... X... ..x.",
                "x.xx xxx. x.xx xxxx",
                "...x .... ..x. ....",
                "X... ..x. ..X. .x..",
                "x... x... ..x. x...",
                "x... .... .... ...."
            ),
            velocities = vels(
                "X... ..x. ..X. .x..",
                ".... .... X... ....",
                ".... .... X... ..x.",
                "x.xx xxx. x.xx xxxx",
                "...x .... ..x. ....",
                "X... ..x. ..X. .x..",
                "x... x... ..x. x...",
                "x... .... .... ...."
            ),
            pianoRoll = mapOf(
                5 to listOf(FlNote(0, 36, 4, 1f), FlNote(6, 36, 2, 0.8f), FlNote(10, 41, 3, 0.96f), FlNote(13, 39, 3, 0.85f)),
                6 to listOf(FlNote(0, 60, 2, 0.82f), FlNote(4, 63, 2, 0.82f), FlNote(10, 62, 2, 0.78f), FlNote(12, 60, 2, 0.86f)),
                7 to listOf(FlNote(0, 48, 16, 0.55f), FlNote(0, 51, 16, 0.50f), FlNote(0, 55, 16, 0.50f))
            )
        )
        return FlStudioProject(
            bpm = 140f,
            swing = 0.08f,
            playlist = listOf(0, 0, 1, 0, 2, 0, 1, 3),
            patterns = listOf(pat1, pat1.copy(index = 1, name = "808 Slide"), pat1.copy(index = 2, name = "Half Break"), pat1.copy(index = 3, name = "Drop Fill"))
        )
    }

    fun popHouse(): FlStudioProject {
        val pat1 = FlPattern(
            index = 0, name = "House Groove",
            steps = grid(
                "X... X... X... X...",
                ".... X... .... X...",
                ".... x... .... x..x",
                "..X. ..X. ..X. ..X.",
                ".x.. ..x. .x.. ..x.",
                "X..x ..x. X..x ..x.",
                "x.x. ..x. x... ..x.",
                "x... .... x... ...."
            ),
            velocities = vels(
                "X... X... X... X...",
                ".... X... .... X...",
                ".... x... .... x..x",
                "..X. ..X. ..X. ..X.",
                ".x.. ..x. .x.. ..x.",
                "X..x ..x. X..x ..x.",
                "x.x. ..x. x... ..x.",
                "x... .... x... ...."
            ),
            pianoRoll = mapOf(
                5 to listOf(FlNote(0, 48, 2, 0.9f), FlNote(3, 52, 2, 0.78f), FlNote(6, 55, 2, 0.85f), FlNote(8, 45, 2, 0.9f), FlNote(11, 48, 2, 0.78f), FlNote(14, 50, 2, 0.85f)),
                6 to listOf(FlNote(0, 67, 2, 0.8f), FlNote(2, 72, 2, 0.85f), FlNote(6, 71, 2, 0.78f), FlNote(8, 69, 3, 0.82f), FlNote(14, 67, 2, 0.75f)),
                7 to listOf(FlNote(0, 60, 8, 0.6f), FlNote(0, 64, 8, 0.55f), FlNote(8, 57, 8, 0.6f), FlNote(8, 60, 8, 0.55f))
            )
        )
        return FlStudioProject(
            bpm = 122f,
            swing = 0.14f,
            playlist = listOf(0, 0, 1, 1, 2, 0, 1, 0),
            patterns = listOf(pat1, pat1.copy(index = 1, name = "Chorus"), pat1.copy(index = 2, name = "Breakdown"), pat1.copy(index = 3, name = "Turnaround"))
        )
    }

    fun koploDangdut(): FlStudioProject {
        val pat1 = FlPattern(
            index = 0, name = "Kendang Beat",
            steps = grid(
                "X... X.x. X... X.x.",
                "..x. X... ..x. X..x",
                ".... X... .... X...",
                "x.x. x.x. x.x. x.x.",
                "x..x .x.x x..x .x.x",
                "X..x ..x. X..x ..x.",
                "x.x. x... ..x. x.x.",
                "x... .... x... ...."
            ),
            velocities = vels(
                "X... X.x. X... X.x.",
                "..x. X... ..x. X..x",
                ".... X... .... X...",
                "x.x. x.x. x.x. x.x.",
                "x..x .x.x x..x .x.x",
                "X..x ..x. X..x ..x.",
                "x.x. x... ..x. x.x.",
                "x... .... x... ...."
            ),
            pianoRoll = mapOf(
                5 to listOf(FlNote(0, 45, 2, 0.95f), FlNote(3, 45, 2, 0.78f), FlNote(6, 48, 2, 0.85f), FlNote(8, 43, 2, 0.95f), FlNote(11, 43, 2, 0.78f), FlNote(14, 40, 2, 0.85f)),
                6 to listOf(FlNote(0, 69, 2, 0.86f), FlNote(2, 72, 2, 0.82f), FlNote(4, 71, 2, 0.80f), FlNote(10, 67, 2, 0.84f), FlNote(12, 69, 2, 0.88f), FlNote(14, 72, 2, 0.82f)),
                7 to listOf(FlNote(0, 57, 8, 0.56f), FlNote(0, 60, 8, 0.52f), FlNote(8, 55, 8, 0.56f), FlNote(8, 59, 8, 0.52f))
            )
        )
        return FlStudioProject(
            bpm = 132f,
            swing = 0.06f,
            playlist = listOf(0, 0, 1, 0, 2, 0, 1, 0),
            patterns = listOf(pat1, pat1.copy(index = 1, name = "Koplo Drop"), pat1.copy(index = 2, name = "Suling Solo"), pat1.copy(index = 3, name = "Fill"))
        )
    }

    val all: List<Pair<String, () -> FlStudioProject>> = listOf(
        "EDM Club" to ::edmClub,
        "Lo-Fi Chill" to ::lofiChill,
        "Trap 808" to ::trap808,
        "Pop House" to ::popHouse,
        "Koplo" to ::koploDangdut
    )
}

/**
 * Pure-Kotlin real-time FL Studio-style 8-channel synthesizer, DSP mixer, stereo reverb/delay,
 * master 3-band EQ, soft limiter, and offline WAV renderer.
 */
class FlStudioAudioEngine {

    private class Voice(
        val channel: Int,
        val freq: Double,
        val velocity: Double,
        val totalSamples: Int,
        var age: Int = 0,
        var phase: Double = 0.0,
        var phase2: Double = 0.0,
        var filterState: Double = 0.0
    ) {
        val isAlive: Boolean get() = age < totalSamples
    }

    private class MasterEq {
        var lpState = 0.0
        var hpState = 0.0
        var lpStateR = 0.0
        var hpStateR = 0.0

        fun process(l: Double, r: Double, lowDb: Float, midDb: Float, highDb: Float): Pair<Double, Double> {
            val lGain = 10.0.pow(lowDb / 20.0)
            val mGain = 10.0.pow(midDb / 20.0)
            val hGain = 10.0.pow(highDb / 20.0)

            lpState += 0.032 * (l - lpState)
            val highL = l - lpState
            hpState += 0.28 * (highL - hpState)
            val midL = hpState
            val airL = highL - midL

            lpStateR += 0.032 * (r - lpStateR)
            val highR = r - lpStateR
            hpStateR += 0.28 * (highR - hpStateR)
            val midR = hpStateR
            val airR = highR - midR

            return (lpState * lGain + midL * mGain + airL * hGain) to (lpStateR * lGain + midR * mGain + airR * hGain)
        }
    }

    private class SimpleStereoFx(sr: Int) {
        private val delayBufL = FloatArray((sr * 0.85).toInt())
        private val delayBufR = FloatArray((sr * 0.85).toInt())
        private var delayIdx = 0

        // Compact Schroeder comb reverb
        private val comb1 = FloatArray((sr * 0.0297).toInt())
        private val comb2 = FloatArray((sr * 0.0371).toInt())
        private val comb3 = FloatArray((sr * 0.0411).toInt())
        private val comb4 = FloatArray((sr * 0.0437).toInt())
        private var c1 = 0; private var c2 = 0; private var c3 = 0; private var c4 = 0

        fun process(revIn: Double, delIn: Double, bpm: Float): Pair<Double, Double> {
            // Tempo-synced dotted-8th ping-pong delay
            val delaySamples = ((STUDIO_SAMPLE_RATE * 60.0 / bpm.coerceIn(50f, 200f)) * 0.75).toInt()
                .coerceIn(1024, delayBufL.size - 2)
            val readIdx = (delayIdx - delaySamples + delayBufL.size) % delayBufL.size
            val dL = delayBufL[readIdx].toDouble()
            val dR = delayBufR[readIdx].toDouble()
            delayBufL[delayIdx] = (delIn + dR * 0.42).toFloat()
            delayBufR[delayIdx] = (dL * 0.42).toFloat()
            delayIdx = (delayIdx + 1) % delayBufL.size

            // Comb reverb tank
            val r1 = comb1[c1].toDouble(); comb1[c1] = (revIn + r1 * 0.76).toFloat(); c1 = (c1 + 1) % comb1.size
            val r2 = comb2[c2].toDouble(); comb2[c2] = (revIn + r2 * 0.74).toFloat(); c2 = (c2 + 1) % comb2.size
            val r3 = comb3[c3].toDouble(); comb3[c3] = (revIn + r3 * 0.71).toFloat(); c3 = (c3 + 1) % comb3.size
            val r4 = comb4[c4].toDouble(); comb4[c4] = (revIn + r4 * 0.69).toFloat(); c4 = (c4 + 1) % comb4.size

            val revL = (r1 + r3) * 0.28
            val revR = (r2 + r4) * 0.28
            return (dL * 0.45 + revL) to (dR * 0.45 + revR)
        }
    }

    private var playJob: Job? = null
    @Volatile private var projectRef: FlStudioProject = FlStudioPresets.edmClub()
    @Volatile private var activePatternIdx: Int = 0
    @Volatile private var isPlayingFlag: Boolean = false
    private val previewVoices = ArrayList<Voice>()
    private val previewLock = Any()

    fun updateProject(project: FlStudioProject, selectedPatternIdx: Int) {
        projectRef = project
        activePatternIdx = selectedPatternIdx.coerceIn(0, project.patterns.lastIndex)
    }

    fun triggerPreviewNote(channel: Int, midiNote: Int, velocity: Float = 0.88f) {
        val sr = STUDIO_SAMPLE_RATE
        val durSamples = when (channel) {
            0 -> (sr * 0.34).toInt()
            1 -> (sr * 0.20).toInt()
            2 -> (sr * 0.24).toInt()
            3 -> (sr * 0.11).toInt()
            4 -> (sr * 0.14).toInt()
            5 -> (sr * 0.42).toInt()
            6 -> (sr * 0.48).toInt()
            else -> (sr * 0.90).toInt()
        }
        synchronized(previewLock) {
            previewVoices.add(Voice(channel, midiToFreq(midiNote), velocity.toDouble(), durSamples))
        }
    }

    fun start(
        scope: CoroutineScope,
        initialProject: FlStudioProject,
        initialPatternIdx: Int,
        onStepUpdate: (barIdx: Int, stepIdx: Int, vuLevels: FloatArray) -> Unit
    ) {
        stop()
        projectRef = initialProject
        activePatternIdx = initialPatternIdx.coerceIn(0, initialProject.patterns.lastIndex)
        isPlayingFlag = true

        playJob = scope.launch(Dispatchers.Default) {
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

            val voices = ArrayList<Voice>(48)
            val fx = SimpleStereoFx(sr)
            val eq = MasterEq()
            val outBuf = ShortArray(512 * 2)
            val vuPeak = FloatArray(8)

            var stepIdx = 0
            var barIdx = 0
            var samplesUntilNextStep = 0
            var frameTick = 0

            try {
                track.play()
                while (isActive && isPlayingFlag) {
                    val proj = projectRef
                    val anySolo = proj.mixer.any { it.solo }

                    synchronized(previewLock) {
                        if (previewVoices.isNotEmpty()) {
                            voices.addAll(previewVoices)
                            previewVoices.clear()
                        }
                    }

                    val stepBaseSamples = (sr * 60.0 / (proj.bpm.coerceIn(50f, 200f) * 4.0)).toInt()

                    for (i in 0 until 512) {
                        if (samplesUntilNextStep <= 0) {
                            val patIndex = if (proj.songMode) proj.playlist.getOrElse(barIdx % proj.playlist.size) { 0 } else activePatternIdx
                            if (patIndex in proj.patterns.indices) {
                                triggerPatternStep(proj.patterns[patIndex], stepIdx, sr, stepBaseSamples, voices)
                            }
                            onStepUpdate(barIdx % proj.playlist.size, stepIdx, vuPeak.copyOf())
                            for (c in 0..7) vuPeak[c] *= 0.55f

                            // Apply shuffle/swing to even-to-odd 16th steps
                            val swingDelta = (stepBaseSamples * proj.swing * 0.45f).toInt()
                            samplesUntilNextStep = if (stepIdx % 2 == 0) stepBaseSamples + swingDelta else (stepBaseSamples - swingDelta).coerceAtLeast(256)

                            stepIdx++
                            if (stepIdx >= 16) {
                                stepIdx = 0
                                if (proj.songMode) {
                                    barIdx = (barIdx + 1) % proj.playlist.size
                                }
                            }
                        }

                        var dryL = 0.0
                        var dryR = 0.0
                        var revSend = 0.0
                        var delSend = 0.0

                        var vIdx = voices.size - 1
                        while (vIdx >= 0) {
                            val v = voices[vIdx]
                            val chMix = proj.mixer.getOrElse(v.channel) { FlChannelMix() }
                            val audible = !chMix.muted && (!anySolo || chMix.solo)
                            val raw = synthSample(v, sr)
                            if (audible) {
                                val driven = if (chMix.drive > 0.01f) tanh(raw * (1.0 + chMix.drive * 3.5)) else raw
                                val scaled = driven * chMix.volume * v.velocity
                                val a = abs(scaled).toFloat()
                                if (a > vuPeak[v.channel]) vuPeak[v.channel] = a.coerceAtMost(1f)
                                val panAngle = (chMix.pan.coerceIn(-1f, 1f) + 1f) * (PI / 4.0)
                                dryL += scaled * cos(panAngle)
                                dryR += scaled * sin(panAngle)
                                revSend += scaled * chMix.reverbSend
                                delSend += scaled * chMix.delaySend
                            }
                            v.age++
                            if (!v.isAlive) voices.removeAt(vIdx)
                            vIdx--
                        }

                        val (fxL, fxR) = fx.process(revSend, delSend, proj.bpm)
                        val (eqL, eqR) = eq.process(
                            dryL + fxL,
                            dryR + fxR,
                            proj.masterEqLow,
                            proj.masterEqMid,
                            proj.masterEqHigh
                        )
                        val mVol = proj.masterVolume.toDouble()
                        outBuf[i * 2] = AudioPcmDecoder.softLimit(eqL * mVol * 0.62)
                        outBuf[i * 2 + 1] = AudioPcmDecoder.softLimit(eqR * mVol * 0.62)
                        samplesUntilNextStep--
                        frameTick++
                    }
                    track.write(outBuf, 0, outBuf.size)
                }
            } finally {
                isPlayingFlag = false
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    fun stop() {
        isPlayingFlag = false
        playJob?.cancel()
        playJob = null
    }

    /**
     * Offline studio WAV export of either the current 16-step pattern (looped 4×)
     * or the full 8-bar Song Playlist arrangement to Music/LEMBATA_STUDIO/.
     */
    suspend fun exportToWav(
        context: Context,
        project: FlStudioProject,
        patternIdx: Int,
        exportFullSong: Boolean,
        fileName: String
    ): Result<Pair<String, String>> = withContext(Dispatchers.Default) {
        try {
            val sr = STUDIO_SAMPLE_RATE
            val stepBaseSamples = (sr * 60.0 / (project.bpm.coerceIn(50f, 200f) * 4.0)).toInt()
            val barsToRender = if (exportFullSong) project.playlist.size else 2
            val totalSamples = barsToRender * 16 * stepBaseSamples + (sr * 1.4).toInt() // reverb tail
            val out = ShortArray(totalSamples * 2)

            val voices = ArrayList<Voice>(48)
            val fx = SimpleStereoFx(sr)
            val eq = MasterEq()
            val anySolo = project.mixer.any { it.solo }

            var stepIdx = 0
            var barIdx = 0
            var samplesUntilNextStep = 0
            val activeEnd = barsToRender * 16 * stepBaseSamples

            for (i in 0 until totalSamples) {
                if (i < activeEnd && samplesUntilNextStep <= 0) {
                    val pIdx = if (exportFullSong) project.playlist.getOrElse(barIdx) { 0 } else patternIdx
                    if (pIdx in project.patterns.indices) {
                        triggerPatternStep(project.patterns[pIdx], stepIdx, sr, stepBaseSamples, voices)
                    }
                    val swingDelta = (stepBaseSamples * project.swing * 0.45f).toInt()
                    samplesUntilNextStep = if (stepIdx % 2 == 0) stepBaseSamples + swingDelta else (stepBaseSamples - swingDelta).coerceAtLeast(256)
                    stepIdx++
                    if (stepIdx >= 16) {
                        stepIdx = 0
                        barIdx++
                    }
                }

                var dryL = 0.0; var dryR = 0.0; var revSend = 0.0; var delSend = 0.0
                var vIdx = voices.size - 1
                while (vIdx >= 0) {
                    val v = voices[vIdx]
                    val chMix = project.mixer.getOrElse(v.channel) { FlChannelMix() }
                    val audible = !chMix.muted && (!anySolo || chMix.solo)
                    val raw = synthSample(v, sr)
                    if (audible) {
                        val driven = if (chMix.drive > 0.01f) tanh(raw * (1.0 + chMix.drive * 3.5)) else raw
                        val scaled = driven * chMix.volume * v.velocity
                        val panAngle = (chMix.pan.coerceIn(-1f, 1f) + 1f) * (PI / 4.0)
                        dryL += scaled * cos(panAngle)
                        dryR += scaled * sin(panAngle)
                        revSend += scaled * chMix.reverbSend
                        delSend += scaled * chMix.delaySend
                    }
                    v.age++
                    if (!v.isAlive) voices.removeAt(vIdx)
                    vIdx--
                }

                val (fxL, fxR) = fx.process(revSend, delSend, project.bpm)
                val (eqL, eqR) = eq.process(dryL + fxL, dryR + fxR, project.masterEqLow, project.masterEqMid, project.masterEqHigh)
                val mVol = project.masterVolume.toDouble()
                out[i * 2] = AudioPcmDecoder.softLimit(eqL * mVol * 0.72)
                out[i * 2 + 1] = AudioPcmDecoder.softLimit(eqR * mVol * 0.72)
                samplesUntilNextStep--
            }

            AudioPcmDecoder.saveStereoWav(
                context = context,
                pcmInterleaved = out,
                totalFrames = totalSamples,
                fileName = fileName,
                subFolder = "LEMBATA_STUDIO",
                artist = "LEMBATA PRIME FL Audio Studio",
                album = "LEMBATA STUDIO"
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun triggerPatternStep(
        pattern: FlPattern,
        stepIdx: Int,
        sr: Int,
        stepSamples: Int,
        voices: MutableList<Voice>
    ) {
        if (voices.size > 40) return
        for (ch in 0 until 8) {
            val isMelodic = FlChannelType.entries[ch].isMelodic
            if (isMelodic) {
                val notes = pattern.pianoRoll[ch].orEmpty().filter { it.step == stepIdx }
                if (notes.isNotEmpty()) {
                    for (n in notes) {
                        val len = (n.lengthSteps.coerceIn(1, 16) * stepSamples + (sr * 0.08).toInt())
                        voices.add(Voice(ch, midiToFreq(n.midiNote), n.velocity.toDouble(), len))
                    }
                } else if (pattern.steps.getOrNull(ch)?.getOrNull(stepIdx) == true) {
                    val defaultMidi = when (ch) { 5 -> 45; 6 -> 69; else -> 60 }
                    val vel = pattern.velocities.getOrNull(ch)?.getOrNull(stepIdx) ?: 0.8f
                    voices.add(Voice(ch, midiToFreq(defaultMidi), vel.toDouble(), stepSamples * 2))
                }
            } else if (pattern.steps.getOrNull(ch)?.getOrNull(stepIdx) == true) {
                val vel = pattern.velocities.getOrNull(ch)?.getOrNull(stepIdx) ?: 0.85f
                val dur = when (ch) {
                    0 -> (sr * 0.36).toInt()
                    1 -> (sr * 0.21).toInt()
                    2 -> (sr * 0.25).toInt()
                    3 -> (sr * 0.095).toInt()
                    else -> (sr * 0.13).toInt()
                }
                voices.add(Voice(ch, 1.0, vel.toDouble(), dur))
            }
        }
    }

    private fun synthSample(v: Voice, sr: Int): Double {
        val t = v.age.toDouble() / sr
        return when (v.channel) {
            0 -> { // Punchy Kick 808 / Club
                val freq = 46.0 + 135.0 * exp(-t * 28.0)
                val env = exp(-t * 8.5)
                val click = exp(-t * 190.0) * 0.45
                v.phase += 2.0 * PI * freq / sr
                (sin(v.phase) * env + click * sin(v.phase * 2.2)) * 1.15
            }
            1 -> { // Snare
                val bodyFreq = 188.0 + 90.0 * exp(-t * 36.0)
                v.phase += 2.0 * PI * bodyFreq / sr
                val body = sin(v.phase) * exp(-t * 20.0) * 0.55
                val noise = (Random.nextDouble() * 2.0 - 1.0) * exp(-t * 17.0) * 0.72
                body + noise
            }
            2 -> { // Triple-burst Clap
                val burstEnv = when {
                    t < 0.011 -> exp(-t * 220.0)
                    t < 0.022 -> exp(-(t - 0.011) * 200.0) * 0.9
                    t < 0.033 -> exp(-(t - 0.022) * 180.0) * 0.85
                    else -> exp(-(t - 0.033) * 15.0)
                }
                val rawN = Random.nextDouble() * 2.0 - 1.0
                v.filterState += 0.25 * (rawN - v.filterState)
                (rawN - v.filterState * 0.65) * burstEnv * 0.75
            }
            3 -> { // Crisp Hi-Hat
                val rawN = Random.nextDouble() * 2.0 - 1.0
                v.filterState += 0.14 * (rawN - v.filterState)
                val hp = rawN - v.filterState
                hp * exp(-t * 48.0) * 0.58
            }
            4 -> { // Tuned Perc / Rim
                v.phase += 2.0 * PI * (420.0 + 180.0 * exp(-t * 45.0)) / sr
                (sin(v.phase) + 0.35 * sin(v.phase * 2.4)) * exp(-t * 28.0) * 0.65
            }
            5 -> { // Sub/Analog Saw Bass
                val dt = v.freq / sr
                v.phase = (v.phase + dt) % 1.0
                v.phase2 = (v.phase2 + dt * 0.5) % 1.0
                val saw = (v.phase * 2.0 - 1.0) * 0.55 + sin(2.0 * PI * v.phase2) * 0.65
                val cutoff = (0.04 + 0.26 * exp(-t * 9.0)).coerceIn(0.02, 0.45)
                v.filterState += cutoff * (saw - v.filterState)
                val rel = (v.totalSamples - v.age).toDouble() / (sr * 0.045)
                val env = min(1.0, t / 0.006) * rel.coerceIn(0.0, 1.0)
                v.filterState * env * 0.85
            }
            6 -> { // Detuned Super Lead
                val dt = v.freq / sr
                v.phase = (v.phase + dt * 0.996) % 1.0
                v.phase2 = (v.phase2 + dt * 1.005) % 1.0
                val osc = ((v.phase * 2.0 - 1.0) + (v.phase2 * 2.0 - 1.0)) * 0.42
                val cutoff = (0.12 + 0.32 * exp(-t * 7.5)).coerceIn(0.05, 0.55)
                v.filterState += cutoff * (osc - v.filterState)
                val rel = (v.totalSamples - v.age).toDouble() / (sr * 0.06)
                val env = min(1.0, t / 0.008) * rel.coerceIn(0.0, 1.0)
                v.filterState * env * 0.72
            }
            else -> { // Lush Warm Pad
                val dt = v.freq / sr
                v.phase = (v.phase + dt * 0.997) % 1.0
                v.phase2 = (v.phase2 + dt * 1.003) % 1.0
                val osc = sin(2.0 * PI * v.phase) * 0.45 + sin(2.0 * PI * v.phase2) * 0.45 + sin(4.0 * PI * v.phase) * 0.12
                val rel = (v.totalSamples - v.age).toDouble() / (sr * 0.18)
                val env = min(1.0, t / 0.085) * rel.coerceIn(0.0, 1.0)
                osc * env * 0.44
            }
        }
    }

    companion object {
        fun midiToFreq(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

        fun midiToName(midi: Int): String {
            val names = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
            return "${names[midi % 12]}${(midi / 12) - 1}"
        }
    }
}
