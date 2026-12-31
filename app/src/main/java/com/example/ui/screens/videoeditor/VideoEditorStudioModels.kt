package com.example.ui.screens.videoeditor

import androidx.compose.ui.graphics.Color
import com.example.media.EditorAspectRatio
import java.util.UUID

enum class VideoStudioSection(val shortLabel: String, val fullTitle: String, val number: String) {
    TIMELINE("Timeline", "Video Editor & Timeline", "01"),
    AI_VIDEO("AI Video", "AI Video & Otomatisasi", "02"),
    AUDIO("Audio", "Audio & Musik", "03"),
    TEXT_LYRICS("Teks/Lirik", "Teks, Subtitle & Lirik", "04"),
    EFFECTS("Efek/Filter", "Efek, Filter & Transisi", "05"),
    ANIMATION("Animasi", "Animasi & Gerakan", "06"),
    PHOTO("Foto", "Photo Editor & Gambar", "07"),
    TEMPLATES("Template", "Template & Konten", "08"),
    EXPORT("Ekspor", "Ekspor, Simpan & Bagikan", "09")
}

enum class MaskShape(val label: String) {
    NONE("Tanpa Mask"), CIRCLE("Lingkaran"), RECT("Kotak"), HEART("Bintang/Fokus"), SPLIT("Linear Split")
}

enum class BlendModePreset(val label: String) {
    NORMAL("Normal"), SCREEN("Screen"), MULTIPLY("Multiply"), OVERLAY("Overlay"), LIGHTEN("Lighten")
}

enum class VoiceChangerPreset(val label: String) {
    NATURAL("Natural"), DEEP("Deep / Bass"), BRIGHT("Bright / Tinggi"), RADIO("Radio Vintage"), ECHO("Hall Echo")
}

enum class ChromaKeyColor(val label: String, val colorHex: Long) {
    GREEN("Hijau", 0xFF00C853),
    BLUE("Biru", 0xFF2979FF),
    BLACK("Hitam", 0xFF1A1A1A),
    WHITE("Putih", 0xFFFAFAFA)
}

enum class CanvasBgPreset(val label: String, val startHex: Long, val endHex: Long, val isBlur: Boolean = false) {
    BLACK("Hitam", 0xFF000000, 0xFF000000),
    BLUR("Blur", 0xFF10131C, 0xFF10131C, isBlur = true),
    WHITE("Putih", 0xFFF5F7FA, 0xFFE6EAF0),
    MIDNIGHT("Malam", 0xFF090D1F, 0xFF161D3F),
    CYAN_GLOW("Cyan", 0xFF042B30, 0xFF00838F),
    SUNSET("Senja", 0xFF3E1833, 0xFF8C3B2B),
    EMERALD("Zamrud", 0xFF08291F, 0xFF0F6B50),
    SLATE("Abu", 0xFF1F242D, 0xFF353C4A)
}

enum class SpeedCurvePreset(val label: String, val points: List<Float>) {
    NORMAL("Normal 1×", listOf(1f, 1f, 1f, 1f, 1f)),
    MONTAGE("Montage", listOf(1.2f, 2.0f, 0.5f, 1.8f, 1.0f)),
    HERO("Hero Moment", listOf(1.4f, 1.0f, 0.35f, 1.0f, 1.4f)),
    BULLET("Bullet Time", listOf(2.0f, 0.4f, 0.3f, 0.4f, 2.0f)),
    JUMP_CUT("Jump Cut", listOf(1.0f, 2.5f, 1.0f, 2.5f, 1.0f))
}

data class ClipKeyframe(
    val timeFraction: Float, // 0f..1f within clip active duration
    val zoom: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f
)

data class VideoStudioClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val name: String,
    val isVideo: Boolean = true,
    val durationMs: Long = 5000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 5000L,
    val rotationDeg: Int = 0,
    val fineRotationDeg: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val cropZoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val reversed: Boolean = false,
    val isFreeze: Boolean = false,
    val stabilized: Boolean = false,
    val chromaKeyEnabled: Boolean = false,
    val chromaKeyTolerance: Float = 0.28f,
    val chromaKeyColor: ChromaKeyColor = ChromaKeyColor.GREEN,
    val maskShape: MaskShape = MaskShape.NONE,
    val maskFeather: Float = 0f,
    val maskInvert: Boolean = false,
    val blendMode: BlendModePreset = BlendModePreset.NORMAL,
    val volume: Float = 1f,
    val audioFadeInMs: Long = 0L,
    val audioFadeOutMs: Long = 0L,
    val speed: Float = 1f,
    val opacity: Float = 1f,
    val transitionOut: String = "Cut",
    val transitionOutDurationMs: Long = 600L,
    val keyframes: List<ClipKeyframe> = emptyList()
) {
    val activeDurationMs: Long
        get() = ((trimEndMs - trimStartMs).coerceAtLeast(300L) / speed.coerceIn(0.25f, 4f))
            .toLong()
            .coerceAtLeast(300L)
}

data class VideoStudioTextItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val template: String = "Bold Modern",
    val animation: String = "Fade In",
    val effect: String = "Shadow",
    val startMs: Long = 0L,
    val endMs: Long = 3000L,
    val karaokeHighlight: Boolean = false,
    val colorHex: Long = 0xFFFFFFFF,
    val fontScale: Float = 1f,
    val yOffsetFrac: Float = 0f
)

data class VideoStudioStickerItem(
    val id: String = UUID.randomUUID().toString(),
    val content: String,
    val isBadge: Boolean = false,
    val startMs: Long = 0L,
    val endMs: Long = 3000L,
    val scale: Float = 1f,
    val xFraction: Float = 0.78f,
    val yFraction: Float = 0.26f
)

data class VideoTemplateItem(
    val id: String,
    val category: String,
    val title: String,
    val subtitle: String,
    val ratio: EditorAspectRatio,
    val filterName: String,
    val transitionName: String,
    val speedCurve: SpeedCurvePreset,
    val sampleText: String,
    val beatSync: Boolean,
    val accentHex: Long
)

data class VideoEditorStudioState(
    val projectName: String = "Proyek Baru",
    val clips: List<VideoStudioClip> = emptyList(),
    val selectedClipIdx: Int = 0,
    val overlayCount: Int = 0,
    val ratio: EditorAspectRatio = EditorAspectRatio.TIKTOK_9_16,
    val canvasBg: CanvasBgPreset = CanvasBgPreset.BLACK,
    val filterCategory: String = "Semua",
    val activeFilter: String = "Original",
    val activeEffect: String = "Tanpa Efek",
    val activeTransition: String = "Cut",
    val inAnimation: String = "None",
    val outAnimation: String = "None",
    val comboAnimation: String = "None",
    val animDurationMs: Long = 600L,
    val keyframeZoomStart: Float = 1f,
    val keyframeZoomEnd: Float = 1.15f,
    val keyframeRotEnd: Float = 0f,
    val keyframeOpacityEnd: Float = 1f,
    val motionBlur: Boolean = false,
    val speedCurve: SpeedCurvePreset = SpeedCurvePreset.NORMAL,
    val audioUri: String = "",
    val audioTitle: String = "",
    val audioVolume: Float = 0.85f,
    val audioFadeInMs: Long = 0L,
    val audioFadeOutMs: Long = 0L,
    val noiseReduction: Float = 0f,
    val voiceEnhance: Float = 0f,
    val voiceChanger: VoiceChangerPreset = VoiceChangerPreset.NATURAL,
    val detectedBpm: Float = 0f,
    val beatSyncEnabled: Boolean = false,
    val importedFontName: String = "Default Sans",
    val texts: List<VideoStudioTextItem> = emptyList(),
    val selectedTextId: String? = null,
    val stickers: List<VideoStudioStickerItem> = emptyList(),
    val photoBrightness: Float = 0f,
    val photoContrast: Float = 1f,
    val photoSaturation: Float = 1f,
    val photoWarmth: Float = 0f,
    val photoVignette: Float = 0f,
    val photoSharpen: Float = 0f,
    val exportResolution: String = "1080p",
    val exportFps: Int = 30,
    val exportBitrateMbps: Int = 12,
    val hdrEnabled: Boolean = false,
    val showWatermark: Boolean = false
) {
    val activeClip: VideoStudioClip? get() = clips.getOrNull(selectedClipIdx)
    val selectedText: VideoStudioTextItem? get() = texts.firstOrNull { it.id == selectedTextId } ?: texts.lastOrNull()
    val totalDurationMs: Long get() = clips.sumOf { it.activeDurationMs }

    fun clipStartMs(index: Int): Long {
        if (index <= 0) return 0L
        var acc = 0L
        val limit = index.coerceAtMost(clips.size)
        for (i in 0 until limit) {
            acc += clips[i].activeDurationMs
        }
        return acc
    }
}

object CapCutMotionMath {
    /**
     * Interpolates per-clip keyframes smoothly at [fraction] (0f..1f).
     * Returns null when the clip has no explicit keyframes.
     */
    fun interpolateKeyframes(keyframes: List<ClipKeyframe>, fraction: Float): ClipKeyframe? {
        if (keyframes.isEmpty()) return null
        val sorted = keyframes.sortedBy { it.timeFraction }
        val f = fraction.coerceIn(0f, 1f)
        if (sorted.size == 1 || f <= sorted.first().timeFraction) return sorted.first()
        if (f >= sorted.last().timeFraction) return sorted.last()
        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (f in a.timeFraction..b.timeFraction) {
                val span = (b.timeFraction - a.timeFraction).coerceAtLeast(0.0001f)
                val t = ((f - a.timeFraction) / span).coerceIn(0f, 1f)
                // Smoothstep easing for CapCut-like fluid motion
                val s = t * t * (3f - 2f * t)
                return ClipKeyframe(
                    timeFraction = f,
                    zoom = a.zoom + (b.zoom - a.zoom) * s,
                    rotationDeg = a.rotationDeg + (b.rotationDeg - a.rotationDeg) * s,
                    opacity = a.opacity + (b.opacity - a.opacity) * s,
                    panX = a.panX + (b.panX - a.panX) * s,
                    panY = a.panY + (b.panY - a.panY) * s
                )
            }
        }
        return sorted.last()
    }

    /**
     * Toggles a keyframe near [fraction] (within ±0.05). Removes it if present, or inserts a snapshot.
     */
    fun toggleKeyframe(
        existing: List<ClipKeyframe>,
        fraction: Float,
        zoom: Float,
        rotationDeg: Float,
        opacity: Float,
        panX: Float,
        panY: Float
    ): Pair<List<ClipKeyframe>, Boolean> {
        val f = fraction.coerceIn(0f, 1f)
        val matchIdx = existing.indexOfFirst { kotlin.math.abs(it.timeFraction - f) <= 0.05f }
        return if (matchIdx >= 0) {
            existing.toMutableList().apply { removeAt(matchIdx) } to false
        } else {
            val next = (existing + ClipKeyframe(f, zoom, rotationDeg, opacity, panX, panY))
                .sortedBy { it.timeFraction }
            next to true
        }
    }

    /**
     * Applies transition name and duration to either a single clip seam or all seams.
     */
    fun applyTransition(
        clips: List<VideoStudioClip>,
        seamIndex: Int,
        transition: String,
        durationMs: Long,
        applyAll: Boolean
    ): List<VideoStudioClip> {
        val safeDur = durationMs.coerceIn(200L, 2000L)
        return clips.mapIndexed { idx, clip ->
            if (applyAll && idx < clips.lastIndex) {
                clip.copy(transitionOut = transition, transitionOutDurationMs = safeDur)
            } else if (!applyAll && idx == seamIndex) {
                clip.copy(transitionOut = transition, transitionOutDurationMs = safeDur)
            } else {
                clip
            }
        }
    }

    /**
     * Computes live preview scale multiplier from the active speed curve at [fraction].
     */
    fun sampleSpeedCurve(curve: SpeedCurvePreset, fraction: Float): Float {
        val pts = curve.points
        if (pts.isEmpty()) return 1f
        val scaled = fraction.coerceIn(0f, 1f) * (pts.size - 1)
        val i0 = scaled.toInt().coerceIn(0, pts.lastIndex)
        val i1 = (i0 + 1).coerceIn(0, pts.lastIndex)
        val t = scaled - i0
        return pts[i0] + (pts[i1] - pts[i0]) * t
    }

    val STICKER_EMOJIS = listOf("🔥", "✨", "❤️", "😂", "🎵", "⭐", "🎬", "💯", "👏", "🚀", "💥", "🥰", "🤩", "🎯", "👑", "🌈")
    val STICKER_BADGES = listOf("BARU", "VIRAL", "SUBSCRIBE", "FOLLOW", "PROMO", "HD", "4K", "TERBARU", "WOW", "TIPS")
}

object VideoEditorCatalogs {
    val EFFECT_GROUPS: Map<String, List<String>> = linkedMapOf(
        "Video Effects" to listOf("Tanpa Efek", "VHS Wave", "RGB Split", "Shake Beat", "Edge Glow"),
        "Body / Motion" to listOf("Motion Trail", "Pulse Ring", "Speed Lines", "Echo Ghost"),
        "Photo Effects" to listOf("Soft Bloom", "Bokeh Shine", "Sharpen HD", "Duotone"),
        "Trending" to listOf("Velocity Flash", "Diamond Blur", "Zoom Punch", "Aura Glow"),
        "Glitch / Blur / 3D" to listOf("Cyber Glitch", "Gaussian Blur", "Chromatic 3D", "Pixelate"),
        "Light Effects" to listOf("Sun Leak", "Lens Flare", "Neon Ray", "Golden Spark"),
        "Retro / Cinematic" to listOf("Film Grain", "Super 8", "Anamorphic Flare", "Sepia Dust"),
        "Camera / Motion" to listOf("Handheld", "Dolly Zoom", "Whip Pan", "Bounce Cam")
    )

    val COLOR_FILTERS = listOf(
        "Original", "Teal & Orange", "Cinematic Cold", "Golden Hour", "Moody Matte",
        "Vibrant Pop", "B&W Contrast", "Ocean Blue", "Neon Night"
    )

    val FILM_FILTERS = listOf("Kodak 400", "Fuji Soft", "Vintage 1988", "Classic Sepia", "Noir 35mm")

    val TRANSITIONS = listOf(
        "Cut", "Crossfade", "Slide Left", "Slide Up", "Zoom In", "Flash White",
        "Glitch Wipe", "Spin Blur", "Black Dip"
    )

    val IN_ANIMATIONS = listOf("None", "Fade In", "Pop Zoom", "Slide Up", "Spin In", "Glitch Entry")
    val OUT_ANIMATIONS = listOf("None", "Fade Out", "Zoom Out", "Slide Down", "Blur Away")
    val COMBO_ANIMATIONS = listOf("None", "Pendulum", "Bounce Pulse", "Whip Bounce", "Distort Zoom")

    val TEXT_TEMPLATES = listOf(
        "Bold Modern", "Subtitle Film", "Neon Glow", "Gold Luxury", "Minimal Clean", "Karaoke Bar"
    )
    val TEXT_ANIMATIONS = listOf("None", "Typewriter", "Fade In", "Pop Scale", "Slide Up", "Bounce")
    val TEXT_EFFECTS = listOf("None", "Shadow", "Outline", "Neon Glow", "Box Background")

    val TEMPLATES: List<VideoTemplateItem> = listOf(
        VideoTemplateItem("t1", "Video", "Vlog Sinematik", "16:9 • Color Cold • Crossfade", EditorAspectRatio.YOUTUBE_16_9, "Cinematic Cold", "Crossfade", SpeedCurvePreset.NORMAL, "TRAVEL JOURNAL", false, 0xFF22E6FF),
        VideoTemplateItem("t2", "Photo", "Album Kenangan", "4:5 • Golden Hour • Soft Fade", EditorAspectRatio.PORTRAIT_4_5, "Golden Hour", "Crossfade", SpeedCurvePreset.NORMAL, "SWEET MEMORIES", false, 0xFFFFC857),
        VideoTemplateItem("t3", "Trending", "Velocity Reels", "9:16 • Montage Curve • Flash", EditorAspectRatio.TIKTOK_9_16, "Vibrant Pop", "Flash White", SpeedCurvePreset.MONTAGE, "TRENDING NOW", true, 0xFFD83AFF),
        VideoTemplateItem("t4", "Social Media", "Story Vertical", "9:16 • Teal & Orange • Zoom", EditorAspectRatio.TIKTOK_9_16, "Teal & Orange", "Zoom In", SpeedCurvePreset.NORMAL, "NEW DROP", false, 0xFF1DB8FF),
        VideoTemplateItem("t5", "Slideshow", "Slideshow Keluarga", "16:9 • Warm • Black Dip", EditorAspectRatio.YOUTUBE_16_9, "Golden Hour", "Black Dip", SpeedCurvePreset.NORMAL, "MOMEN SPESIAL", false, 0xFF28E09B),
        VideoTemplateItem("t6", "Lyric Video", "Karaoke & Lirik", "16:9 • Moody • Sync Lirik", EditorAspectRatio.YOUTUBE_16_9, "Moody Matte", "Crossfade", SpeedCurvePreset.NORMAL, "♪ Tulis lirik lagu di sini ♪", true, 0xFFD83AFF),
        VideoTemplateItem("t7", "Cinematic", "Trailer 21:9", "21:9 • Hero Slow-Mo • Dip", EditorAspectRatio.CINEMA_21_9, "Cinematic Cold", "Black Dip", SpeedCurvePreset.HERO, "COMING SOON", false, 0xFFF59E42),
        VideoTemplateItem("t8", "Beat Sync", "Beat Drop Edit", "9:16 • Beat Snap • Glitch", EditorAspectRatio.TIKTOK_9_16, "Neon Night", "Glitch Wipe", SpeedCurvePreset.JUMP_CUT, "DROP THE BEAT", true, 0xFF22E6FF),
        VideoTemplateItem("t9", "Promotional", "Promo Produk", "1:1 • Vibrant • Slide", EditorAspectRatio.INSTAGRAM_1_1, "Vibrant Pop", "Slide Left", SpeedCurvePreset.NORMAL, "PROMO HARI INI", false, 0xFFFFC857),
        VideoTemplateItem("t10", "Custom", "Template Kosong", "9:16 • Original • Cut", EditorAspectRatio.TIKTOK_9_16, "Original", "Cut", SpeedCurvePreset.NORMAL, "JUDUL ANDA", false, 0xFF28E09B)
    )

    fun filterTint(name: String): Color = when (name) {
        "Teal & Orange" -> Color(0xFF0EA5E9).copy(alpha = 0.16f)
        "Cinematic Cold" -> Color(0xFF3B82F6).copy(alpha = 0.22f)
        "Golden Hour" -> Color(0xFFF59E0B).copy(alpha = 0.22f)
        "Moody Matte" -> Color(0xFF334155).copy(alpha = 0.28f)
        "Vibrant Pop" -> Color(0xFFD946EF).copy(alpha = 0.14f)
        "B&W Contrast" -> Color(0xFF0F172A).copy(alpha = 0.42f)
        "Ocean Blue" -> Color(0xFF0284C7).copy(alpha = 0.24f)
        "Neon Night" -> Color(0xFFA855F7).copy(alpha = 0.24f)
        "Vintage 1988", "Classic Sepia" -> Color(0xFFB45309).copy(alpha = 0.26f)
        else -> Color.Transparent
    }

    /**
     * Builds a 4x5 Android/Compose-compatible ColorMatrix float array (20 values)
     * combining brightness, contrast, saturation, warmth, and active filter tint.
     */
    fun buildColorMatrixValues(
        brightness: Float,
        contrast: Float,
        saturation: Float,
        warmth: Float,
        activeFilter: String = "Original"
    ): FloatArray {
        val b = (brightness * 120f).coerceIn(-120f, 120f)
        val c = contrast.coerceIn(0.4f, 2.0f)
        val t = (-0.5f * c + 0.5f) * 255f + b
        val s = if (activeFilter == "B&W Contrast" || activeFilter == "Noir 35mm") 0f else saturation.coerceIn(0f, 2.2f)
        val invS = 1f - s
        val rW = 0.2126f * invS
        val gW = 0.7152f * invS
        val bW = 0.0722f * invS

        val warmR = (1f + warmth * 0.18f).coerceIn(0.7f, 1.3f)
        val warmB = (1f - warmth * 0.18f).coerceIn(0.7f, 1.3f)

        val filterR = when (activeFilter) {
            "Golden Hour", "Vintage 1988", "Classic Sepia" -> 1.12f
            "Cinematic Cold", "Ocean Blue" -> 0.92f
            else -> 1f
        }
        val filterB = when (activeFilter) {
            "Cinematic Cold", "Ocean Blue", "Neon Night" -> 1.14f
            "Golden Hour", "Vintage 1988", "Classic Sepia" -> 0.88f
            else -> 1f
        }

        val sr = c * warmR * filterR
        val sg = c
        val sb = c * warmB * filterB

        return floatArrayOf(
            (rW + s) * sr, gW * sr, bW * sr, 0f, t,
            rW * sg, (gW + s) * sg, bW * sg, 0f, t,
            rW * sb, gW * sb, (bW + s) * sb, 0f, t,
            0f, 0f, 0f, 1f, 0f
        )
    }
}
