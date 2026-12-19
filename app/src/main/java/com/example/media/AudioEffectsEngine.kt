package com.example.media

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import androidx.media3.common.C

data class AudioGenrePreset(
    val name: String,
    val description: String,
    val bandFactors: List<Float>, // 5-band profile (-1f..1f)
    val defaultBass: Int,         // 0..1000
    val defaultVirtualizer: Int,  // 0..1000
    val defaultLoudness: Int = 0  // 0..1000 mB
)

/**
 * Shared real-time DSP Audio Effects engine for BOTH Music and Video players.
 * Controls 5-band Equalizer, BassBoost, 3D Virtualizer, LoudnessEnhancer,
 * and Master Bypass directly on the active Media3 ExoPlayer audioSessionId.
 */
object AudioGenres {
    val ALL: List<AudioGenrePreset> = listOf(
        AudioGenrePreset("Normal", "Suara alami seimbang", listOf(0f, 0f, 0f, 0f, 0f), 0, 0, 0),
        AudioGenrePreset("Pop", "Vokal cerah & ritme seimbang", listOf(-0.10f, 0.28f, 0.55f, 0.30f, -0.05f), 250, 220, 120),
        AudioGenrePreset("Rock", "Gitar tajam & drum bertenaga", listOf(0.58f, 0.30f, -0.15f, 0.35f, 0.62f), 450, 300, 180),
        AudioGenrePreset("Jazz", "Hangat, halus, & instrumen jernih", listOf(0.42f, 0.20f, -0.18f, 0.25f, 0.45f), 220, 380, 100),
        AudioGenrePreset("Klasik", "Ruang akustik megah & detail", listOf(0.48f, 0.28f, -0.10f, 0.32f, 0.52f), 160, 500, 80),
        AudioGenrePreset("Dangdut", "Gendang mantap & cengkok jelas", listOf(0.68f, 0.35f, 0.15f, 0.42f, 0.22f), 620, 260, 220),
        AudioGenrePreset("Reggae", "Bass dalam & suasana santai", listOf(0.72f, 0.45f, -0.08f, -0.12f, 0.30f), 700, 340, 180),
        AudioGenrePreset("Akustik", "Petikan gitar & vokal natural", listOf(0.18f, 0.12f, 0.36f, 0.38f, 0.42f), 120, 280, 100),
        AudioGenrePreset("Hip-Hop", "Sub-bass tebal & beat tegas", listOf(0.80f, 0.50f, -0.10f, 0.20f, 0.42f), 780, 320, 240),
        AudioGenrePreset("EDM", "Dentuman klub & treble berkilau", listOf(0.76f, 0.42f, -0.05f, 0.45f, 0.72f), 750, 480, 280),
        AudioGenrePreset("Ballad", "Lembut, emosional, & vokal intim", listOf(0.22f, 0.18f, 0.42f, 0.30f, 0.15f), 180, 320, 90),
        AudioGenrePreset("Vocal", "Dialog & nyanyian super jernih", listOf(-0.32f, -0.12f, 0.58f, 0.54f, 0.12f), 0, 160, 200),
        AudioGenrePreset("Bass Boost", "Dentuman bass ekstra dalam", listOf(0.88f, 0.62f, 0.10f, 0.0f, 0.10f), 880, 240, 260)
    )

    val NAMES: List<String> = ALL.map { it.name }

    fun find(name: String): AudioGenrePreset =
        ALL.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: ALL.first()
}

class AudioEffectsEngine {
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var equalizer: Equalizer? = null
    private var bassBoostFx: BassBoost? = null
    private var virtualizerFx: Virtualizer? = null
    private var loudnessFx: LoudnessEnhancer? = null

    var isSupported: Boolean = false
        private set

    fun attach(
        audioSessionId: Int,
        presetName: String,
        bass: Int,
        virtualizer: Int,
        loudness: Int = 0,
        enabled: Boolean = true,
        customBands: List<Float>? = null
    ): Boolean {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return false
        if (attachedSessionId == audioSessionId && equalizer != null) {
            setEnabled(enabled)
            if (customBands != null) applyBands(customBands) else applyPreset(presetName)
            setBassBoost(bass)
            setVirtualizer(virtualizer)
            setLoudnessGain(loudness)
            return isSupported
        }
        release()
        attachedSessionId = audioSessionId
        return runCatching {
            equalizer = Equalizer(0, audioSessionId).apply { this.enabled = enabled }
            bassBoostFx = BassBoost(0, audioSessionId).apply { this.enabled = enabled }
            virtualizerFx = Virtualizer(0, audioSessionId).apply { this.enabled = enabled }
            loudnessFx = runCatching { LoudnessEnhancer(audioSessionId).apply { this.enabled = enabled } }.getOrNull()
            isSupported = true
            if (customBands != null) applyBands(customBands) else applyPreset(presetName)
            setBassBoost(bass)
            setVirtualizer(virtualizer)
            setLoudnessGain(loudness)
            true
        }.getOrElse {
            isSupported = false
            false
        }
    }

    fun setEnabled(enabled: Boolean) {
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoostFx?.enabled = enabled }
        runCatching { virtualizerFx?.enabled = enabled }
        runCatching { loudnessFx?.enabled = enabled }
    }

    fun applyPreset(presetName: String) {
        applyBands(AudioGenres.find(presetName).bandFactors)
    }

    fun applyBands(factors: List<Float>) {
        val eq = equalizer ?: return
        runCatching {
            val bands = eq.numberOfBands.toInt()
            val maxLevel = eq.bandLevelRange[1].toInt()
            for (b in 0 until bands) {
                val factor = factors.getOrElse(b) { 0f }.coerceIn(-1f, 1f)
                eq.setBandLevel(b.toShort(), (maxLevel * factor).toInt().toShort())
            }
        }
    }

    fun setBandFactor(bandIndex: Int, factor: Float) {
        val eq = equalizer ?: return
        runCatching {
            val bands = eq.numberOfBands.toInt()
            if (bandIndex in 0 until bands) {
                val maxLevel = eq.bandLevelRange[1].toInt()
                eq.setBandLevel(bandIndex.toShort(), (maxLevel * factor.coerceIn(-1f, 1f)).toInt().toShort())
            }
        }
    }

    fun setBassBoost(strength: Int) {
        runCatching { bassBoostFx?.setStrength(strength.coerceIn(0, 1000).toShort()) }
    }

    fun setVirtualizer(strength: Int) {
        runCatching { virtualizerFx?.setStrength(strength.coerceIn(0, 1000).toShort()) }
    }

    fun setLoudnessGain(gainMb: Int) {
        runCatching { loudnessFx?.setTargetGain(gainMb.coerceIn(0, 1000)) }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoostFx?.release() }
        runCatching { virtualizerFx?.release() }
        runCatching { loudnessFx?.release() }
        equalizer = null
        bassBoostFx = null
        virtualizerFx = null
        loudnessFx = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
        isSupported = false
    }
}
