package com.example.media

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class StudioToolTab(val label: String, val badge: String? = null) {
    EDIT("Edit"),
    AUDIO("Audio"),
    TEXT("Teks"),
    STICKER("Stiker"),
    FILTER("Filter", "PRO"),
    ADJUST("Sesuaikan"),
    EFFECT("Efek", "PRO"),
    ANIMATION("Animasi", "NEW"),
    TRANSITION("Transisi"),
    RATIO("Rasio"),
    OVERLAY("Overlay"),
    EXPORT("Ekspor")
}

enum class EditorFilterCategory(val label: String) {
    ALL("Semua"),
    CINEMATIC("Sinematik"),
    VINTAGE("Vintage"),
    PORTRAIT("Potret"),
    VIBRANT("Cerah"),
    MOODY("Moody"),
    OCEAN("Ocean"),
    BW("B&W")
}

data class EditorFilterPreset(
    val id: String,
    val name: String,
    val category: EditorFilterCategory,
    val isPremium: Boolean = false,
    val brightness: Float = 0f,     // -1..1
    val contrast: Float = 1f,       // 0.4..2.0
    val saturation: Float = 1f,     // 0..2.2
    val warmth: Float = 0f,         // -1..1 (R+ B-)
    val tint: Float = 0f,           // -1..1 (G-)
    val fade: Float = 0f,           // 0..0.4
    val previewColor: Long = 0xFF0A84FF,
    val overlayTintHex: Long = 0x00000000
)

enum class EditorAnimationType(val label: String) {
    IN("Masuk"),
    OUT("Keluar"),
    COMBO("Combo")
}

data class EditorAnimationPreset(
    val id: String,
    val name: String,
    val type: EditorAnimationType,
    val isPremium: Boolean = false
)

data class EditorTransitionPreset(
    val id: String,
    val name: String,
    val isPremium: Boolean = false
)

data class EditorVisualEffectPreset(
    val id: String,
    val name: String,
    val isPremium: Boolean = false,
    val previewHex: Long = 0xFF00B4D8
)

enum class EditorAspectRatio(val label: String, val ratio: Float?, val badge: String) {
    ORIGINAL("Asli", null, "FIT"),
    TIKTOK_9_16("9:16", 9f / 16f, "TikTok"),
    YOUTUBE_16_9("16:9", 16f / 9f, "YouTube"),
    INSTAGRAM_1_1("1:1", 1f, "Feed"),
    PORTRAIT_4_5("4:5", 4f / 5f, "IG"),
    CINEMA_21_9("21:9", 21f / 9f, "Cinema")
}

enum class EditorCanvasBg(val label: String, val startHex: Long, val endHex: Long) {
    BLACK("Hitam", 0xFF070B12, 0xFF070B12),
    WHITE("Putih", 0xFFF8FBFF, 0xFFEAF2FA),
    BLUR("Blur Gelap", 0xFF10243A, 0xFF06101B),
    OCEAN("Ocean", 0xFF023E8A, 0xFF00B4D8),
    SUNSET("Sunset", 0xFF4A154B, 0xFFFF6B35),
    NEON("Neon", 0xFF1A0533, 0xFF00D2FF),
    GOLD("Royal Gold", 0xFF2C1F04, 0xFFC59B27),
    EMERALD("Zamrud", 0xFF032D26, 0xFF00A896)
}

enum class EditorFramePreset(val label: String, val isPremium: Boolean = false) {
    NONE("Tanpa Bingkai"),
    CINEMA_BARS("Cinema 2.35", false),
    POLAROID("Polaroid", true),
    FILM_STRIP("Film Strip", true),
    GOLD_FRAME("Gold Frame", true),
    NEON_FRAME("Neon Glow", true),
    SOFT_ROUND("Soft Frame", false)
}

enum class EditorKeyframeEasing(val label: String) {
    LINEAR("Linear"),
    EASE_IN_OUT("Smooth"),
    BOUNCE("Bounce")
}

fun applyKeyframeEasing(easing: EditorKeyframeEasing, progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return when (easing) {
        EditorKeyframeEasing.LINEAR -> p
        EditorKeyframeEasing.EASE_IN_OUT -> p * p * (3f - 2f * p)
        EditorKeyframeEasing.BOUNCE -> {
            val inv = 1f - p
            (1f - kotlin.math.cos(p * Math.PI * 2.5).toFloat() * inv * 0.22f * p).coerceIn(0f, 1.15f)
        }
    }
}

enum class EditorPipMask(val label: String) {
    ROUNDED("Kotak"),
    CIRCLE("Lingkaran"),
    CAPSULE("Kapsul"),
    DIAMOND("Belah Ketupat"),
    SPLIT_HALF("Split")
}

enum class EditorPipBlendMode(val label: String) {
    NORMAL("Normal"),
    SCREEN("Terang"),
    MULTIPLY("Gelap")
}

enum class EditorChromaColorPreset(val label: String, val swatchHex: Long) {
    GREEN("Hijau", 0xFF00C853),
    BLUE("Biru", 0xFF2979FF),
    BLACK("Hitam", 0xFF1A1A22)
}

enum class EditorSfxPreset(val id: String, val label: String, val durationMs: Int) {
    WHOOSH("whoosh", "Whoosh", 650),
    POP("pop", "Pop", 180),
    DING("ding", "Ding", 900),
    BASS_DROP("bass_drop", "Bass Drop", 1200),
    SHUTTER("shutter", "Kamera", 260),
    SWEEP("sweep", "Riser", 1300),
    CLICK("click", "Klik UI", 120),
    CHIME("chime", "Chime", 1000)
}

enum class EditorSpeedCurve(val label: String, val isPremium: Boolean = false, val avgMultiplier: Float = 1f) {
    NORMAL("Normal", false, 1f),
    MONTAGE("Montage", true, 1.35f),
    HERO("Hero", true, 0.75f),
    BULLET("Bullet", true, 0.6f),
    JUMP_CUT("Jump Cut", true, 1.6f),
    FLASH_IN("Flash In", true, 1.2f),
    FLASH_OUT("Flash Out", true, 1.15f)
}

fun evaluateSpeedCurve(curve: EditorSpeedCurve, progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return when (curve) {
        EditorSpeedCurve.NORMAL -> 1.0f
        EditorSpeedCurve.MONTAGE -> when {
            p < 0.25f -> 0.85f + p * 2.6f
            p < 0.65f -> 1.5f + (0.4f - kotlin.math.abs(p - 0.45f)) * 2.0f
            else -> 1.9f - (p - 0.65f) * 2.8f
        }.coerceIn(0.45f, 3.0f)
        EditorSpeedCurve.HERO -> when {
            p < 0.25f -> 1.8f - p * 4.8f
            p < 0.75f -> 0.50f
            else -> 0.50f + (p - 0.75f) * 5.2f
        }.coerceIn(0.35f, 2.8f)
        EditorSpeedCurve.BULLET -> when {
            p < 0.2f -> 2.4f - p * 9.5f
            p < 0.8f -> 0.35f
            else -> 0.35f + (p - 0.8f) * 9.0f
        }.coerceIn(0.3f, 3.0f)
        EditorSpeedCurve.JUMP_CUT -> if (((p * 6f).toInt() % 2) == 0) 2.2f else 0.75f
        EditorSpeedCurve.FLASH_IN -> (3.2f - p * 2.3f).coerceIn(0.7f, 3.2f)
        EditorSpeedCurve.FLASH_OUT -> (0.85f + p * 2.35f).coerceIn(0.7f, 3.2f)
    }
}

enum class EditorTextAnimPreset(val id: String, val label: String) {
    NONE("none", "Statis"),
    FADE("in_fade", "Fade"),
    SLIDE_UP("in_slide_up", "Naik"),
    POP("in_pop", "Pop"),
    BOUNCE("in_bounce", "Mantul"),
    TYPEWRITER("in_typewriter", "Ketik"),
    GLOW("in_glow", "Kilau")
}

enum class EditorSubtitleTemplate(
    val label: String,
    val sampleText: String,
    val style: EditorTextStyle,
    val colorHex: Long,
    val bgHex: Long,
    val fontSizeSp: Float,
    val yFraction: Float,
    val animId: String
) {
    KARAOKE_GOLD("Karaoke Gold", "Lirik / Subtitle", EditorTextStyle.PILL_GOLD, 0xFF14110A, 0xEEFFC857, 20f, 0.82f, "in_pop"),
    REEL_BOLD("Reel Bold", "JUDUL MENARIK", EditorTextStyle.OUTLINE, 0xFFFFFFFF, 0x00000000, 26f, 0.50f, "in_bounce"),
    NEWS_BAR("News Bar", "Breaking Story • HD", EditorTextStyle.PILL_OCEAN, 0xFFFFFFFF, 0xEE0077B6, 17f, 0.86f, "in_slide_up"),
    NEON_POP("Neon Pop", "VIBES MALAM", EditorTextStyle.NEON, 0xFF00F5D4, 0xAA07131E, 23f, 0.76f, "in_glow"),
    CINEMA_LOWER("Cinema Title", "Chapter I • Lembata", EditorTextStyle.CINEMA, 0xFFF8FAFC, 0x88000000, 19f, 0.84f, "in_fade"),
    TYPEWRITER_RETRO("Retro Ketik", "Catatan Perjalanan...", EditorTextStyle.TYPEWRITER, 0xFFE2E8F0, 0xCC111827, 18f, 0.78f, "in_typewriter")
}

enum class EditorTextStyle(val label: String) {
    CLEAN("Bersih"),
    PILL_DARK("Pill Gelap"),
    PILL_OCEAN("Pill Ocean"),
    PILL_GOLD("Pill Gold"),
    OUTLINE("Outline"),
    NEON("Neon Glow"),
    CINEMA("Sinematik"),
    TYPEWRITER("Retro")
}

enum class EditorVoicePreset(val label: String) {
    ORIGINAL("Asli"),
    STUDIO("Studio HD"),
    BASS("Deep Bass"),
    PODCAST("Podcast"),
    RADIO("Radio Vintage"),
    HALL("Concert Hall"),
    CLARITY("Vokal Jernih")
}

enum class EditorSplitTonePreset(val label: String, val highlightHex: Long, val shadowHex: Long) {
    NEUTRAL("Netral", 0x00000000, 0x00000000),
    WARM_FILM("Warm Film", 0x24FFB703, 0x1E1D3557),
    COOL_TEAL("Teal Shadow", 0x1AFFD6A5, 0x260077B6),
    ROSE_MATTE("Rose Matte", 0x20FF8FAB, 0x1E3D2C4D),
    GOLDEN("Golden Hour", 0x28FF9F1C, 0x185F370E),
    CYBER("Cyber Split", 0x2400F5D4, 0x24B5179E)
}

enum class EditorAutoEnhancePreset(val label: String, val adjustments: EditorAdjustments, val filterId: String) {
    CINEMA("Sinematik", EditorAdjustments(contrast = 0.28f, saturation = 0.14f, highlights = -0.1f, shadows = 0.12f, vignette = 0.26f), "teal_orange"),
    PORTRAIT("Potret", EditorAdjustments(brightness = 0.08f, contrast = 0.1f, saturation = 0.08f, warmth = 0.12f, fade = 0.08f), "peach_soft"),
    OCEAN("Laut/Alam", EditorAdjustments(contrast = 0.2f, saturation = 0.3f, vibrance = 0.22f, highlights = 0.08f, warmth = -0.08f), "lembata_blue"),
    NIGHT("Malam Pro", EditorAdjustments(brightness = 0.18f, contrast = 0.24f, shadows = 0.35f, saturation = 0.12f, vignette = 0.2f), "midnight_mood"),
    VLOG("Vlog Cerah", EditorAdjustments(brightness = 0.1f, contrast = 0.14f, saturation = 0.22f, warmth = 0.08f), "vivid_pop")
}

enum class EditorGridOverlay(val label: String) {
    OFF("Off"),
    THIRDS("3×3 Grid"),
    REELS_SAFE("Safe Reels/TikTok"),
    CENTER("Crosshair")
}

enum class EditorExportResolution(val label: String, val shortLabel: String) {
    HD_720("720p HD", "720p"),
    FHD_1080("1080p Full HD", "1080p"),
    UHD_4K("4K Ultra HD", "4K")
}

data class EditorAdjustments(
    val exposure: Float = 0f,     // -1..1
    val brightness: Float = 0f,   // -1..1
    val contrast: Float = 0f,     // -1..1 (mapped to 0.5..1.8)
    val saturation: Float = 0f,   // -1..1 (mapped to 0..2.0)
    val vibrance: Float = 0f,     // -1..1
    val warmth: Float = 0f,       // -1..1
    val tint: Float = 0f,         // -1..1
    val fade: Float = 0f,         // 0..1
    val vignette: Float = 0f,     // 0..1
    val highlights: Float = 0f,   // -1..1
    val shadows: Float = 0f,      // -1..1
    val sharpen: Float = 0f,      // 0..1
    val splitTone: EditorSplitTonePreset = EditorSplitTonePreset.NEUTRAL
) {
    val isDefault: Boolean
        get() = exposure == 0f && brightness == 0f && contrast == 0f && saturation == 0f &&
            vibrance == 0f && warmth == 0f && tint == 0f && fade == 0f && vignette == 0f &&
            highlights == 0f && shadows == 0f && sharpen == 0f &&
            splitTone == EditorSplitTonePreset.NEUTRAL

    fun toJson(): JSONObject = JSONObject().apply {
        put("exposure", exposure)
        put("brightness", brightness)
        put("contrast", contrast)
        put("saturation", saturation)
        put("vibrance", vibrance)
        put("warmth", warmth)
        put("tint", tint)
        put("fade", fade)
        put("vignette", vignette)
        put("highlights", highlights)
        put("shadows", shadows)
        put("sharpen", sharpen)
        put("splitTone", splitTone.name)
    }

    companion object {
        fun fromJson(o: JSONObject?): EditorAdjustments = if (o == null) EditorAdjustments() else EditorAdjustments(
            exposure = o.optDouble("exposure", 0.0).toFloat(),
            brightness = o.optDouble("brightness", 0.0).toFloat(),
            contrast = o.optDouble("contrast", 0.0).toFloat(),
            saturation = o.optDouble("saturation", 0.0).toFloat(),
            vibrance = o.optDouble("vibrance", 0.0).toFloat(),
            warmth = o.optDouble("warmth", 0.0).toFloat(),
            tint = o.optDouble("tint", 0.0).toFloat(),
            fade = o.optDouble("fade", 0.0).toFloat(),
            vignette = o.optDouble("vignette", 0.0).toFloat(),
            highlights = o.optDouble("highlights", 0.0).toFloat(),
            shadows = o.optDouble("shadows", 0.0).toFloat(),
            sharpen = o.optDouble("sharpen", 0.0).toFloat(),
            splitTone = runCatching { EditorSplitTonePreset.valueOf(o.optString("splitTone")) }.getOrDefault(EditorSplitTonePreset.NEUTRAL)
        )
    }
}

data class EditorTextOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val style: EditorTextStyle = EditorTextStyle.PILL_DARK,
    val colorHex: Long = 0xFFFFFFFF,
    val bgHex: Long = 0xAA07131E,
    val fontSizeSp: Float = 20f,
    val opacity: Float = 1f,
    val letterSpacingSp: Float = 0.5f,
    val xFraction: Float = 0.5f,  // 0..1 relative to preview canvas
    val yFraction: Float = 0.78f,
    val rotationDeg: Float = 0f,
    val startMs: Long = 0L,
    val endMs: Long = 60_000L,
    val animId: String = "in_fade",
    val animOutId: String = "none",
    val isBold: Boolean = true,
    val isItalic: Boolean = false,
    val hasStroke: Boolean = false,
    val strokeColorHex: Long = 0xFF000000,
    val backgroundAlpha: Float = 0.78f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("text", text)
        put("style", style.name)
        put("colorHex", colorHex)
        put("bgHex", bgHex)
        put("fontSizeSp", fontSizeSp)
        put("opacity", opacity)
        put("letterSpacingSp", letterSpacingSp)
        put("xFraction", xFraction)
        put("yFraction", yFraction)
        put("rotationDeg", rotationDeg)
        put("startMs", startMs)
        put("endMs", endMs)
        put("animId", animId)
        put("animOutId", animOutId)
        put("isBold", isBold)
        put("isItalic", isItalic)
        put("hasStroke", hasStroke)
        put("strokeColorHex", strokeColorHex)
        put("backgroundAlpha", backgroundAlpha)
    }

    companion object {
        fun fromJson(o: JSONObject): EditorTextOverlay = EditorTextOverlay(
            id = o.optString("id", UUID.randomUUID().toString()),
            text = o.optString("text", ""),
            style = runCatching { EditorTextStyle.valueOf(o.optString("style")) }.getOrDefault(EditorTextStyle.PILL_DARK),
            colorHex = o.optLong("colorHex", 0xFFFFFFFF),
            bgHex = o.optLong("bgHex", 0xAA07131E),
            fontSizeSp = o.optDouble("fontSizeSp", 20.0).toFloat(),
            opacity = o.optDouble("opacity", 1.0).toFloat(),
            letterSpacingSp = o.optDouble("letterSpacingSp", 0.5).toFloat(),
            xFraction = o.optDouble("xFraction", 0.5).toFloat(),
            yFraction = o.optDouble("yFraction", 0.78).toFloat(),
            rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
            startMs = o.optLong("startMs", 0L),
            endMs = o.optLong("endMs", 60_000L),
            animId = o.optString("animId", "in_fade"),
            animOutId = o.optString("animOutId", "none"),
            isBold = o.optBoolean("isBold", true),
            isItalic = o.optBoolean("isItalic", false),
            hasStroke = o.optBoolean("hasStroke", false),
            strokeColorHex = o.optLong("strokeColorHex", 0xFF000000),
            backgroundAlpha = o.optDouble("backgroundAlpha", 0.78).toFloat()
        )
    }
}

data class EditorStickerPreset(
    val id: String,
    val label: String,
    val content: String,
    val category: String,
    val isBadge: Boolean = false,
    val badgeBgHex: Long = 0xFF0A84FF
)

data class EditorStickerOverlay(
    val id: String = UUID.randomUUID().toString(),
    val content: String,
    val isBadge: Boolean = false,
    val badgeBgHex: Long = 0xFF0A84FF,
    val scale: Float = 1f,
    val opacity: Float = 1f,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.3f,
    val rotationDeg: Float = 0f,
    val flipH: Boolean = false,
    val startMs: Long = 0L,
    val endMs: Long = 60_000L
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("content", content)
        put("isBadge", isBadge)
        put("badgeBgHex", badgeBgHex)
        put("scale", scale)
        put("opacity", opacity)
        put("xFraction", xFraction)
        put("yFraction", yFraction)
        put("rotationDeg", rotationDeg)
        put("flipH", flipH)
        put("startMs", startMs)
        put("endMs", endMs)
    }

    companion object {
        fun fromJson(o: JSONObject): EditorStickerOverlay = EditorStickerOverlay(
            id = o.optString("id", UUID.randomUUID().toString()),
            content = o.optString("content", "✨"),
            isBadge = o.optBoolean("isBadge", false),
            badgeBgHex = o.optLong("badgeBgHex", 0xFF0A84FF),
            scale = o.optDouble("scale", 1.0).toFloat(),
            opacity = o.optDouble("opacity", 1.0).toFloat(),
            xFraction = o.optDouble("xFraction", 0.5).toFloat(),
            yFraction = o.optDouble("yFraction", 0.3).toFloat(),
            rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
            flipH = o.optBoolean("flipH", false),
            startMs = o.optLong("startMs", 0L),
            endMs = o.optLong("endMs", 60_000L)
        )
    }
}

data class EditorPipOverlay(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val name: String,
    val isVideo: Boolean = true,
    val scale: Float = 0.36f,          // fraction of canvas width (0.18..0.85)
    val opacity: Float = 1f,           // 0.2..1f
    val cornerRadiusDp: Float = 12f,   // 0..32f
    val rotationDeg: Float = 0f,       // -45..45f
    val borderColorHex: Long = 0xFFFFFFFF,
    val xFraction: Float = 0.76f,
    val yFraction: Float = 0.24f,
    val startMs: Long = 0L,
    val endMs: Long = 60_000L,
    val maskShape: EditorPipMask = EditorPipMask.ROUNDED,
    val blendMode: EditorPipBlendMode = EditorPipBlendMode.NORMAL,
    val chromaEnabled: Boolean = false,
    val chromaSensitivity: Float = 0.35f,
    val chromaColor: EditorChromaColorPreset = EditorChromaColorPreset.GREEN
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("uri", uri)
        put("name", name)
        put("isVideo", isVideo)
        put("scale", scale)
        put("opacity", opacity)
        put("cornerRadiusDp", cornerRadiusDp)
        put("rotationDeg", rotationDeg)
        put("borderColorHex", borderColorHex)
        put("xFraction", xFraction)
        put("yFraction", yFraction)
        put("startMs", startMs)
        put("endMs", endMs)
        put("maskShape", maskShape.name)
        put("blendMode", blendMode.name)
        put("chromaEnabled", chromaEnabled)
        put("chromaSensitivity", chromaSensitivity)
        put("chromaColor", chromaColor.name)
    }

    companion object {
        fun fromJson(o: JSONObject): EditorPipOverlay = EditorPipOverlay(
            id = o.optString("id", UUID.randomUUID().toString()),
            uri = o.optString("uri", ""),
            name = o.optString("name", "Overlay"),
            isVideo = o.optBoolean("isVideo", true),
            scale = o.optDouble("scale", 0.36).toFloat(),
            opacity = o.optDouble("opacity", 1.0).toFloat(),
            cornerRadiusDp = o.optDouble("cornerRadiusDp", 12.0).toFloat(),
            rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
            borderColorHex = o.optLong("borderColorHex", 0xFFFFFFFF),
            xFraction = o.optDouble("xFraction", 0.76).toFloat(),
            yFraction = o.optDouble("yFraction", 0.24).toFloat(),
            startMs = o.optLong("startMs", 0L),
            endMs = o.optLong("endMs", 60_000L),
            maskShape = runCatching { EditorPipMask.valueOf(o.optString("maskShape")) }.getOrDefault(EditorPipMask.ROUNDED),
            blendMode = runCatching { EditorPipBlendMode.valueOf(o.optString("blendMode")) }.getOrDefault(EditorPipBlendMode.NORMAL),
            chromaEnabled = o.optBoolean("chromaEnabled", false),
            chromaSensitivity = o.optDouble("chromaSensitivity", 0.35).toFloat(),
            chromaColor = runCatching { EditorChromaColorPreset.valueOf(o.optString("chromaColor")) }.getOrDefault(EditorChromaColorPreset.GREEN)
        )
    }
}

data class EditorClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val name: String,
    val isVideo: Boolean = true,
    val originalDurationMs: Long = 10_000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 10_000L,
    val speed: Float = 1f,
    val speedCurve: EditorSpeedCurve = EditorSpeedCurve.NORMAL,
    val volume: Float = 1f,          // 0..2f
    val isMuted: Boolean = false,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val rotationDeg: Float = 0f,
    val animInId: String = "none",
    val animOutId: String = "none",
    val animComboId: String = "none",
    val animDurationMs: Long = 700L,
    val transitionToNextId: String = "none",
    val transitionDurationMs: Long = 500L,
    val keyframeEnabled: Boolean = false,
    val kfStartScale: Float = 1.0f,
    val kfEndScale: Float = 1.18f,
    val kfStartOffsetX: Float = 0f,
    val kfEndOffsetX: Float = 0f,
    val kfStartAlpha: Float = 1f,
    val kfEndAlpha: Float = 1f,
    val isFreezeFrame: Boolean = false,
    val freezeImagePath: String? = null,
    val opacity: Float = 1f,
    val cropZoom: Float = 1f,
    val kfEasing: EditorKeyframeEasing = EditorKeyframeEasing.LINEAR,
    val reversePreview: Boolean = false,
    val filterIdOverride: String? = null,
    val stabilizeLevel: Float = 0f
) {
    val trimmedDurationMs: Long
        get() = ((trimEndMs - trimStartMs).coerceAtLeast(300L) / speed.coerceIn(0.2f, 4f)).toLong()

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("uri", uri)
        put("name", name)
        put("isVideo", isVideo)
        put("originalDurationMs", originalDurationMs)
        put("trimStartMs", trimStartMs)
        put("trimEndMs", trimEndMs)
        put("speed", speed)
        put("speedCurve", speedCurve.name)
        put("volume", volume)
        put("isMuted", isMuted)
        put("flipH", flipH)
        put("flipV", flipV)
        put("rotationDeg", rotationDeg)
        put("animInId", animInId)
        put("animOutId", animOutId)
        put("animComboId", animComboId)
        put("animDurationMs", animDurationMs)
        put("transitionToNextId", transitionToNextId)
        put("transitionDurationMs", transitionDurationMs)
        put("keyframeEnabled", keyframeEnabled)
        put("kfStartScale", kfStartScale)
        put("kfEndScale", kfEndScale)
        put("kfStartOffsetX", kfStartOffsetX)
        put("kfEndOffsetX", kfEndOffsetX)
        put("kfStartAlpha", kfStartAlpha)
        put("kfEndAlpha", kfEndAlpha)
        put("isFreezeFrame", isFreezeFrame)
        if (!freezeImagePath.isNullOrBlank()) put("freezeImagePath", freezeImagePath)
        put("opacity", opacity)
        put("cropZoom", cropZoom)
        put("kfEasing", kfEasing.name)
        put("reversePreview", reversePreview)
        if (!filterIdOverride.isNullOrBlank()) put("filterIdOverride", filterIdOverride)
        put("stabilizeLevel", stabilizeLevel)
    }

    companion object {
        fun fromJson(o: JSONObject): EditorClip = EditorClip(
            id = o.optString("id", UUID.randomUUID().toString()),
            uri = o.optString("uri", ""),
            name = o.optString("name", "Clip"),
            isVideo = o.optBoolean("isVideo", true),
            originalDurationMs = o.optLong("originalDurationMs", 10_000L),
            trimStartMs = o.optLong("trimStartMs", 0L),
            trimEndMs = o.optLong("trimEndMs", 10_000L),
            speed = o.optDouble("speed", 1.0).toFloat(),
            speedCurve = runCatching { EditorSpeedCurve.valueOf(o.optString("speedCurve")) }.getOrDefault(EditorSpeedCurve.NORMAL),
            volume = o.optDouble("volume", 1.0).toFloat(),
            isMuted = o.optBoolean("isMuted", false),
            flipH = o.optBoolean("flipH", false),
            flipV = o.optBoolean("flipV", false),
            rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
            animInId = o.optString("animInId", "none"),
            animOutId = o.optString("animOutId", "none"),
            animComboId = o.optString("animComboId", "none"),
            animDurationMs = o.optLong("animDurationMs", 700L),
            transitionToNextId = o.optString("transitionToNextId", "none"),
            transitionDurationMs = o.optLong("transitionDurationMs", 500L),
            keyframeEnabled = o.optBoolean("keyframeEnabled", false),
            kfStartScale = o.optDouble("kfStartScale", 1.0).toFloat(),
            kfEndScale = o.optDouble("kfEndScale", 1.18).toFloat(),
            kfStartOffsetX = o.optDouble("kfStartOffsetX", 0.0).toFloat(),
            kfEndOffsetX = o.optDouble("kfEndOffsetX", 0.0).toFloat(),
            kfStartAlpha = o.optDouble("kfStartAlpha", 1.0).toFloat(),
            kfEndAlpha = o.optDouble("kfEndAlpha", 1.0).toFloat(),
            isFreezeFrame = o.optBoolean("isFreezeFrame", false),
            freezeImagePath = o.optString("freezeImagePath", "").takeIf { it.isNotBlank() },
            opacity = o.optDouble("opacity", 1.0).toFloat(),
            cropZoom = o.optDouble("cropZoom", 1.0).toFloat(),
            kfEasing = runCatching { EditorKeyframeEasing.valueOf(o.optString("kfEasing")) }.getOrDefault(EditorKeyframeEasing.LINEAR),
            reversePreview = o.optBoolean("reversePreview", false),
            filterIdOverride = o.optString("filterIdOverride", "").takeIf { it.isNotBlank() },
            stabilizeLevel = o.optDouble("stabilizeLevel", 0.0).toFloat().coerceIn(0f, 1f)
        )
    }
}

data class EditorAudioTrackState(
    val uri: String,
    val name: String,
    val artist: String = "",
    val originalDurationMs: Long = 10_000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 10_000L,
    val volume: Float = 0.85f,
    val fadeInSec: Float = 0.5f,
    val fadeOutSec: Float = 0.8f,
    val crossfadeSec: Float = 1.0f,
    val voicePreset: EditorVoicePreset = EditorVoicePreset.ORIGINAL,
    val voiceIsolation: Boolean = false,
    val autoDucking: Float = 0f,     // 0..0.85f reduces BGM under video audio
    val beatBpm: Int = 0,            // 0 = off, 80..160 BPM auto beat ticks
    val syncOffsetMs: Long = 0L,     // -500..+500 ms A/V lip-sync / beat offset
    val noiseReduction: Float = 0f,  // 0..1f adaptive downward gate for pauses
    val normalizeExportAudio: Boolean = false
) {
    val trimmedDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(300L)

    fun toJson(): JSONObject = JSONObject().apply {
        put("uri", uri)
        put("name", name)
        put("artist", artist)
        put("originalDurationMs", originalDurationMs)
        put("trimStartMs", trimStartMs)
        put("trimEndMs", trimEndMs)
        put("volume", volume)
        put("fadeInSec", fadeInSec)
        put("fadeOutSec", fadeOutSec)
        put("crossfadeSec", crossfadeSec)
        put("voicePreset", voicePreset.name)
        put("voiceIsolation", voiceIsolation)
        put("autoDucking", autoDucking)
        put("beatBpm", beatBpm)
        put("syncOffsetMs", syncOffsetMs)
        put("noiseReduction", noiseReduction)
        put("normalizeExportAudio", normalizeExportAudio)
    }

    companion object {
        fun fromJson(o: JSONObject?): EditorAudioTrackState? {
            if (o == null || o.optString("uri").isBlank()) return null
            return EditorAudioTrackState(
                uri = o.optString("uri"),
                name = o.optString("name", "Audio"),
                artist = o.optString("artist", ""),
                originalDurationMs = o.optLong("originalDurationMs", 10_000L),
                trimStartMs = o.optLong("trimStartMs", 0L),
                trimEndMs = o.optLong("trimEndMs", 10_000L),
                volume = o.optDouble("volume", 0.85).toFloat(),
                fadeInSec = o.optDouble("fadeInSec", 0.5).toFloat(),
                fadeOutSec = o.optDouble("fadeOutSec", 0.8).toFloat(),
                crossfadeSec = o.optDouble("crossfadeSec", 1.0).toFloat(),
                voicePreset = runCatching { EditorVoicePreset.valueOf(o.optString("voicePreset")) }.getOrDefault(EditorVoicePreset.ORIGINAL),
                voiceIsolation = o.optBoolean("voiceIsolation", false),
                autoDucking = o.optDouble("autoDucking", 0.0).toFloat(),
                beatBpm = o.optInt("beatBpm", 0),
                syncOffsetMs = o.optLong("syncOffsetMs", 0L).coerceIn(-1000L, 1000L),
                noiseReduction = o.optDouble("noiseReduction", 0.0).toFloat().coerceIn(0f, 1f),
                normalizeExportAudio = o.optBoolean("normalizeExportAudio", false)
            )
        }
    }
}

data class StudioProjectState(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Proyek Lembata",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val resolution: EditorExportResolution = EditorExportResolution.FHD_1080,
    val fps: Int = 30,
    val clips: List<EditorClip> = emptyList(),
    val selectedClipIndex: Int = 0,
    val audioTrack: EditorAudioTrackState? = null,
    val mergeAudioTracks: List<EditorAudioTrackState> = emptyList(),
    val textOverlays: List<EditorTextOverlay> = emptyList(),
    val selectedTextId: String? = null,
    val stickerOverlays: List<EditorStickerOverlay> = emptyList(),
    val selectedStickerId: String? = null,
    val pipOverlays: List<EditorPipOverlay> = emptyList(),
    val selectedPipId: String? = null,
    val filterId: String = "normal",
    val filterIntensity: Float = 0.85f,
    val adjustments: EditorAdjustments = EditorAdjustments(),
    val effectId: String = "none",
    val effectIntensity: Float = 0.7f,
    val aspectRatio: EditorAspectRatio = EditorAspectRatio.ORIGINAL,
    val canvasBg: EditorCanvasBg = EditorCanvasBg.BLACK,
    val fitFillScale: Float = 1f,
    val framePreset: EditorFramePreset = EditorFramePreset.NONE,
    val showWatermark: Boolean = true,
    val watermarkText: String = "LEMBATA PRIME",
    val lutPresetId: String = "none",
    val customLutName: String? = null,
    val customLutMatrix: List<Float>? = null
) {
    val selectedClip: EditorClip?
        get() = clips.getOrNull(selectedClipIndex.coerceIn(0, (clips.size - 1).coerceAtLeast(0)))

    val totalDurationMs: Long
        get() = clips.sumOf { it.trimmedDurationMs }.coerceAtLeast(0L)

    val hasVisualGrades: Boolean
        get() = filterId != "normal" || !adjustments.isDefault || effectId != "none" ||
            textOverlays.isNotEmpty() || stickerOverlays.isNotEmpty() || pipOverlays.isNotEmpty() ||
            framePreset != EditorFramePreset.NONE || aspectRatio != EditorAspectRatio.ORIGINAL ||
            lutPresetId != "none" || customLutMatrix != null

    fun toJson(): String = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("updatedAtMs", System.currentTimeMillis())
        put("resolution", resolution.name)
        put("fps", fps)
        put("clips", JSONArray().apply { clips.forEach { put(it.toJson()) } })
        put("selectedClipIndex", selectedClipIndex)
        if (audioTrack != null) put("audioTrack", audioTrack.toJson())
        put("mergeAudioTracks", JSONArray().apply { mergeAudioTracks.forEach { put(it.toJson()) } })
        put("textOverlays", JSONArray().apply { textOverlays.forEach { put(it.toJson()) } })
        put("stickerOverlays", JSONArray().apply { stickerOverlays.forEach { put(it.toJson()) } })
        put("pipOverlays", JSONArray().apply { pipOverlays.forEach { put(it.toJson()) } })
        put("filterId", filterId)
        put("filterIntensity", filterIntensity)
        put("adjustments", adjustments.toJson())
        put("effectId", effectId)
        put("effectIntensity", effectIntensity)
        put("aspectRatio", aspectRatio.name)
        put("canvasBg", canvasBg.name)
        put("fitFillScale", fitFillScale)
        put("framePreset", framePreset.name)
        put("showWatermark", showWatermark)
        put("watermarkText", watermarkText)
        put("lutPresetId", lutPresetId)
        if (!customLutName.isNullOrBlank()) put("customLutName", customLutName)
        if (customLutMatrix != null && customLutMatrix.size == 20) {
            put("customLutMatrix", JSONArray().apply { customLutMatrix.forEach { put(it.toDouble()) } })
        }
    }.toString()

    companion object {
        fun fromJson(json: String): StudioProjectState? = runCatching {
            val o = JSONObject(json)
            val clipsArr = o.optJSONArray("clips") ?: JSONArray()
            val clips = buildList {
                for (i in 0 until clipsArr.length()) add(EditorClip.fromJson(clipsArr.getJSONObject(i)))
            }
            val audioArr = o.optJSONArray("mergeAudioTracks") ?: JSONArray()
            val mergeAudios = buildList {
                for (i in 0 until audioArr.length()) {
                    EditorAudioTrackState.fromJson(audioArr.getJSONObject(i))?.let(::add)
                }
            }
            val textsArr = o.optJSONArray("textOverlays") ?: JSONArray()
            val texts = buildList {
                for (i in 0 until textsArr.length()) add(EditorTextOverlay.fromJson(textsArr.getJSONObject(i)))
            }
            val stickersArr = o.optJSONArray("stickerOverlays") ?: JSONArray()
            val stickers = buildList {
                for (i in 0 until stickersArr.length()) add(EditorStickerOverlay.fromJson(stickersArr.getJSONObject(i)))
            }
            val pipsArr = o.optJSONArray("pipOverlays") ?: JSONArray()
            val pips = buildList {
                for (i in 0 until pipsArr.length()) add(EditorPipOverlay.fromJson(pipsArr.getJSONObject(i)))
            }
            StudioProjectState(
                id = o.optString("id", UUID.randomUUID().toString()),
                title = o.optString("title", "Proyek Lembata"),
                updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis()),
                resolution = runCatching { EditorExportResolution.valueOf(o.optString("resolution")) }.getOrDefault(EditorExportResolution.FHD_1080),
                fps = o.optInt("fps", 30),
                clips = clips,
                selectedClipIndex = o.optInt("selectedClipIndex", 0),
                audioTrack = EditorAudioTrackState.fromJson(o.optJSONObject("audioTrack")),
                mergeAudioTracks = mergeAudios,
                textOverlays = texts,
                stickerOverlays = stickers,
                pipOverlays = pips,
                filterId = o.optString("filterId", "normal"),
                filterIntensity = o.optDouble("filterIntensity", 0.85).toFloat(),
                adjustments = EditorAdjustments.fromJson(o.optJSONObject("adjustments")),
                effectId = o.optString("effectId", "none"),
                effectIntensity = o.optDouble("effectIntensity", 0.7).toFloat(),
                aspectRatio = runCatching { EditorAspectRatio.valueOf(o.optString("aspectRatio")) }.getOrDefault(EditorAspectRatio.ORIGINAL),
                canvasBg = runCatching { EditorCanvasBg.valueOf(o.optString("canvasBg")) }.getOrDefault(EditorCanvasBg.BLACK),
                fitFillScale = o.optDouble("fitFillScale", 1.0).toFloat(),
                framePreset = runCatching { EditorFramePreset.valueOf(o.optString("framePreset")) }.getOrDefault(EditorFramePreset.NONE),
                showWatermark = o.optBoolean("showWatermark", true),
                watermarkText = o.optString("watermarkText", "LEMBATA PRIME"),
                lutPresetId = o.optString("lutPresetId", "none"),
                customLutName = o.optString("customLutName", "").takeIf { it.isNotBlank() },
                customLutMatrix = o.optJSONArray("customLutMatrix")?.let { arr ->
                    if (arr.length() == 20) List(20) { idx -> arr.optDouble(idx, 0.0).toFloat() } else null
                }
            )
        }.getOrNull()
    }
}

object StudioPresets {
    val filters: List<EditorFilterPreset> = listOf(
        EditorFilterPreset("normal", "Asli", EditorFilterCategory.ALL, false, previewColor = 0xFF607D8B),
        // Cinematic
        EditorFilterPreset("teal_orange", "Teal Orange", EditorFilterCategory.CINEMATIC, true, 0.02f, 1.22f, 1.25f, 0.25f, -0.05f, 0.04f, 0xFF0077B6, 0x1600A8CC),
        EditorFilterPreset("blockbuster", "Blockbuster", EditorFilterCategory.CINEMATIC, true, -0.04f, 1.32f, 1.08f, 0.12f, -0.08f, 0.05f, 0xFF1D3557, 0x181D3557),
        EditorFilterPreset("dune_gold", "Dune Gold", EditorFilterCategory.CINEMATIC, true, 0.04f, 1.18f, 0.95f, 0.42f, 0.06f, 0.08f, 0xFFC59B27, 0x1CC59B27),
        EditorFilterPreset("cinema_noir", "Neo Noir", EditorFilterCategory.CINEMATIC, true, -0.06f, 1.38f, 0.35f, -0.15f, 0.0f, 0.06f, 0xFF2B2D42, 0x220B132B),
        // Ocean / Lembata Signature
        EditorFilterPreset("lembata_blue", "Lembata Blue", EditorFilterCategory.OCEAN, true, 0.05f, 1.16f, 1.28f, -0.22f, -0.06f, 0.02f, 0xFF0096C7, 0x1E00B4D8),
        EditorFilterPreset("deep_lagoon", "Deep Lagoon", EditorFilterCategory.OCEAN, true, -0.02f, 1.24f, 1.22f, -0.28f, 0.08f, 0.0f, 0xFF023E8A, 0x1F0077B6),
        EditorFilterPreset("lamalera_dawn", "Lamalera Dawn", EditorFilterCategory.OCEAN, true, 0.06f, 1.14f, 1.18f, 0.32f, -0.12f, 0.04f, 0xFFFF7B54, 0x1CFF8A65),
        // Vintage / Film
        EditorFilterPreset("kodak_2383", "Kodak 2383", EditorFilterCategory.VINTAGE, true, 0.02f, 1.18f, 1.12f, 0.28f, 0.04f, 0.14f, 0xFFB07D62, 0x18D4A373),
        EditorFilterPreset("retro_vhs", "Retro 90s", EditorFilterCategory.VINTAGE, false, 0.04f, 0.94f, 0.82f, 0.22f, 0.14f, 0.22f, 0xFF9C6644, 0x168A5A44),
        EditorFilterPreset("polaroid_fade", "Polaroid", EditorFilterCategory.VINTAGE, true, 0.08f, 0.96f, 0.88f, 0.16f, -0.05f, 0.24f, 0xFFDDA15E, 0x14E9C46A),
        EditorFilterPreset("super8", "Super 8", EditorFilterCategory.VINTAGE, true, 0.0f, 1.12f, 0.92f, 0.35f, 0.05f, 0.18f, 0xFFBC6C25, 0x1ABC6C25),
        // Portrait
        EditorFilterPreset("ivory_glow", "Ivory Glow", EditorFilterCategory.PORTRAIT, false, 0.08f, 1.04f, 1.06f, 0.08f, -0.04f, 0.05f, 0xFFF2CC8F, 0x10FFF3D6),
        EditorFilterPreset("peach_soft", "Peach Soft", EditorFilterCategory.PORTRAIT, true, 0.06f, 1.06f, 1.14f, 0.22f, -0.10f, 0.06f, 0xFFF4A261, 0x16F4A261),
        EditorFilterPreset("korean_clear", "Seoul Clear", EditorFilterCategory.PORTRAIT, true, 0.10f, 1.08f, 0.94f, -0.08f, -0.02f, 0.04f, 0xFF90CAF9, 0x12E3F2FD),
        EditorFilterPreset("golden_skin", "Golden Hour", EditorFilterCategory.PORTRAIT, true, 0.04f, 1.14f, 1.24f, 0.38f, -0.04f, 0.04f, 0xFFE9A825, 0x1AFFB703),
        // Vibrant / Summer
        EditorFilterPreset("vivid_pop", "Vivid Pop", EditorFilterCategory.VIBRANT, false, 0.03f, 1.18f, 1.48f, 0.05f, 0.0f, 0.0f, 0xFF00C853, 0x0C00E676),
        EditorFilterPreset("tropical_hdr", "Tropical HDR", EditorFilterCategory.VIBRANT, true, 0.05f, 1.25f, 1.42f, 0.10f, -0.05f, 0.0f, 0xFF00BFA5, 0x1400BFA5),
        EditorFilterPreset("cyber_neon", "Cyber Neon", EditorFilterCategory.VIBRANT, true, 0.0f, 1.28f, 1.55f, -0.25f, -0.28f, 0.02f, 0xFFD500F9, 0x18B388FF),
        // Moody / Dark
        EditorFilterPreset("dark_emerald", "Dark Forest", EditorFilterCategory.MOODY, true, -0.08f, 1.26f, 0.78f, -0.16f, 0.12f, 0.08f, 0xFF1B4332, 0x201B4332),
        EditorFilterPreset("midnight_mood", "Midnight", EditorFilterCategory.MOODY, true, -0.10f, 1.30f, 0.72f, -0.30f, -0.05f, 0.06f, 0xFF102A43, 0x220A192F),
        EditorFilterPreset("matte_amber", "Matte Amber", EditorFilterCategory.MOODY, true, -0.04f, 1.10f, 0.85f, 0.24f, 0.02f, 0.18f, 0xFF6C584C, 0x185A4636),
        // B&W
        EditorFilterPreset("silver_bw", "Silver B&W", EditorFilterCategory.BW, false, 0.02f, 1.22f, 0f, 0f, 0f, 0.04f, 0xFF495057, 0x00000000),
        EditorFilterPreset("drama_mono", "Drama Mono", EditorFilterCategory.BW, true, -0.06f, 1.48f, 0f, 0f, 0f, 0.02f, 0xFF212529, 0x14000000),
        // 2026 Cinema LUT & Film Stocks
        EditorFilterPreset("arri_logc", "ARRI LogC", EditorFilterCategory.CINEMATIC, true, 0.03f, 1.15f, 0.96f, 0.08f, -0.02f, 0.14f, 0xFF3A5A6D, 0x123A5A6D),
        EditorFilterPreset("leica_m11", "Leica M11", EditorFilterCategory.CINEMATIC, true, -0.02f, 1.34f, 1.06f, 0.14f, -0.04f, 0.04f, 0xFF2F3E46, 0x141F2933),
        EditorFilterPreset("fuji_400h", "Fuji 400H", EditorFilterCategory.VINTAGE, true, 0.07f, 1.02f, 1.10f, -0.10f, -0.06f, 0.16f, 0xFF52B788, 0x1274C69D),
        EditorFilterPreset("cinestill_800", "CineStill 800T", EditorFilterCategory.MOODY, true, -0.04f, 1.26f, 1.18f, -0.26f, -0.08f, 0.06f, 0xFF0096C7, 0x1E0096C7),
        EditorFilterPreset("blade_runner", "Neon 2026", EditorFilterCategory.VIBRANT, true, -0.03f, 1.32f, 1.45f, -0.32f, -0.22f, 0.02f, 0xFF7209B7, 0x1CB5179E),
        EditorFilterPreset("pastel_aesthetic", "Pastel Soft", EditorFilterCategory.PORTRAIT, true, 0.10f, 0.95f, 0.92f, 0.12f, -0.08f, 0.18f, 0xFFFFB5A7, 0x14FCD5CE),
        EditorFilterPreset("crisp_editorial", "Editorial", EditorFilterCategory.PORTRAIT, true, 0.04f, 1.20f, 0.88f, 0.06f, 0.02f, 0.08f, 0xFF8D99AE, 0x102B2D42),
        EditorFilterPreset("obsidian_hdr", "Obsidian HDR", EditorFilterCategory.OCEAN, true, -0.05f, 1.42f, 1.32f, -0.18f, 0.04f, 0.0f, 0xFF03045E, 0x1E023E8A)
    )

    val animations: List<EditorAnimationPreset> = listOf(
        // IN
        EditorAnimationPreset("none", "Tidak Ada", EditorAnimationType.IN),
        EditorAnimationPreset("in_fade", "Fade In", EditorAnimationType.IN),
        EditorAnimationPreset("in_zoom", "Zoom In", EditorAnimationType.IN, true),
        EditorAnimationPreset("in_zoom_out", "Zoom Out", EditorAnimationType.IN, true),
        EditorAnimationPreset("in_slide_left", "Slide Kiri", EditorAnimationType.IN),
        EditorAnimationPreset("in_slide_right", "Slide Kanan", EditorAnimationType.IN),
        EditorAnimationPreset("in_slide_up", "Slide Atas", EditorAnimationType.IN),
        EditorAnimationPreset("in_bounce", "Bounce", EditorAnimationType.IN, true),
        EditorAnimationPreset("in_spin", "Spin Masuk", EditorAnimationType.IN, true),
        EditorAnimationPreset("in_flash", "Flash Bang", EditorAnimationType.IN, true),
        // OUT
        EditorAnimationPreset("none", "Tidak Ada", EditorAnimationType.OUT),
        EditorAnimationPreset("out_fade", "Fade Out", EditorAnimationType.OUT),
        EditorAnimationPreset("out_zoom", "Zoom Out", EditorAnimationType.OUT, true),
        EditorAnimationPreset("out_slide_left", "Slide Kiri", EditorAnimationType.OUT),
        EditorAnimationPreset("out_slide_down", "Slide Bawah", EditorAnimationType.OUT),
        EditorAnimationPreset("out_spin", "Spin Keluar", EditorAnimationType.OUT, true),
        EditorAnimationPreset("out_flash", "Flash Putih", EditorAnimationType.OUT, true),
        // COMBO
        EditorAnimationPreset("none", "Tidak Ada", EditorAnimationType.COMBO),
        EditorAnimationPreset("combo_ken_burns", "Ken Burns", EditorAnimationType.COMBO, true),
        EditorAnimationPreset("combo_pulse", "Beat Pulse", EditorAnimationType.COMBO, true),
        EditorAnimationPreset("combo_swing", "Swing Halus", EditorAnimationType.COMBO, true),
        EditorAnimationPreset("combo_pendulum", "Pendulum", EditorAnimationType.COMBO, true),
        EditorAnimationPreset("combo_shake", "Camera Shake", EditorAnimationType.COMBO, true),
        EditorAnimationPreset("combo_drift", "Ocean Drift", EditorAnimationType.COMBO, true)
    )

    val transitions: List<EditorTransitionPreset> = listOf(
        EditorTransitionPreset("none", "Potong Langsung"),
        EditorTransitionPreset("dissolve", "Dissolve"),
        EditorTransitionPreset("flash_white", "Flash Putih", true),
        EditorTransitionPreset("flash_black", "Fade Hitam", false),
        EditorTransitionPreset("slide_left", "Slide Kiri", true),
        EditorTransitionPreset("slide_right", "Slide Kanan", true),
        EditorTransitionPreset("zoom_in", "Zoom Cut", true),
        EditorTransitionPreset("blur_cut", "Glitch Blur", true),
        EditorTransitionPreset("ocean_wipe", "Ocean Wipe", true)
    )

    val effects: List<EditorVisualEffectPreset> = listOf(
        EditorVisualEffectPreset("none", "Normal", false, 0xFF607D8B),
        EditorVisualEffectPreset("light_leak", "Light Leak", true, 0xFFFF9F1C),
        EditorVisualEffectPreset("vhs", "VHS Retro", true, 0xFFEF476F),
        EditorVisualEffectPreset("glitch_rgb", "Glitch RGB", true, 0xFF00F5D4),
        EditorVisualEffectPreset("film_grain", "Film Grain", true, 0xFFADB5BD),
        EditorVisualEffectPreset("sparkle", "Golden Sparkle", true, 0xFFFFD166),
        EditorVisualEffectPreset("bokeh", "Bokeh Glow", true, 0xFF72EFDD),
        EditorVisualEffectPreset("rain", "Cinema Rain", true, 0xFF4CC9F0),
        EditorVisualEffectPreset("ocean_mist", "Ocean Mist", true, 0xFF00B4D8),
        EditorVisualEffectPreset("neon_edge", "Neon Pulse", true, 0xFFD500F9),
        EditorVisualEffectPreset("warm_haze", "Warm Haze", true, 0xFFFFB703),
        EditorVisualEffectPreset("shake_cam", "Beat Shake", true, 0xFFFF595E),
        EditorVisualEffectPreset("strobe", "Flash Beat", true, 0xFFFFFFFF),
        EditorVisualEffectPreset("crt_glow", "CRT Retro", true, 0xFF22E6FF),
        EditorVisualEffectPreset("lens_flare", "Lens Flare", true, 0xFFFFD166),
        EditorVisualEffectPreset("rgb_wave", "RGB Wave", true, 0xFFD83AFF),
        EditorVisualEffectPreset("mirror_split", "Dual Glow", true, 0xFF1DB8FF)
    )

    val stickers: List<EditorStickerPreset> = listOf(
        EditorStickerPreset("badge_hd", "4K UHD", "4K UHD", "Badge", true, 0xFF0A84FF),
        EditorStickerPreset("badge_sub", "SUBSCRIBE", "SUBSCRIBE", "Badge", true, 0xFFE53935),
        EditorStickerPreset("badge_live", "LIVE", "● LIVE", "Badge", true, 0xFFD50000),
        EditorStickerPreset("badge_lembata", "LEMBATA", "LEMBATA PRIME", "Badge", true, 0xFF0077B6),
        EditorStickerPreset("badge_new", "NEW REEL", "NEW REEL", "Badge", true, 0xFFFF9100),
        EditorStickerPreset("badge_vip", "VIP EDIT", "★ PRO EDIT", "Badge", true, 0xFFC59B27),
        EditorStickerPreset("badge_follow", "FOLLOW", "FOLLOW +", "Badge", true, 0xFF00A896),
        EditorStickerPreset("badge_rec", "REC", "● REC", "Badge", true, 0xFF1B1F27),
        EditorStickerPreset("em_fire", "Fire", "🔥", "Emoji"),
        EditorStickerPreset("em_spark", "Spark", "✨", "Emoji"),
        EditorStickerPreset("em_whale", "Paus", "🐋", "Emoji"),
        EditorStickerPreset("em_wave", "Ombak", "🌊", "Emoji"),
        EditorStickerPreset("em_crown", "Crown", "👑", "Emoji"),
        EditorStickerPreset("em_heart", "Heart", "❤️", "Emoji"),
        EditorStickerPreset("em_star", "Star", "⭐", "Emoji"),
        EditorStickerPreset("em_music", "Music", "🎵", "Emoji"),
        EditorStickerPreset("em_cam", "Cinema", "🎬", "Emoji"),
        EditorStickerPreset("em_boom", "Bolt", "⚡", "Emoji"),
        EditorStickerPreset("em_sun", "Sunset", "🌅", "Emoji"),
        EditorStickerPreset("em_trophy", "Award", "🏆", "Emoji")
    )

    val textColorPalette: List<Long> = listOf(
        0xFFFFFFFF, 0xFF000000, 0xFFFFD166, 0xFF00B4D8,
        0xFFFF595E, 0xFF06D6A0, 0xFFB388FF, 0xFFFF9F1C
    )

    fun filterById(id: String): EditorFilterPreset = filters.firstOrNull { it.id == id } ?: filters.first()
    fun effectById(id: String): EditorVisualEffectPreset = effects.firstOrNull { it.id == id } ?: effects.first()
    fun transitionById(id: String): EditorTransitionPreset = transitions.firstOrNull { it.id == id } ?: transitions.first()
}

/**
 * Combines selected preset filter + intensity + manual color grading sliders into an Android ColorMatrix.
 * Used both for real-time video preview (API 31+ RenderEffect) and HD snapshot PNG export.
 */
fun buildStudioColorMatrix(
    filterId: String,
    filterIntensity: Float,
    adjustments: EditorAdjustments,
    lutPresetId: String = "none",
    customLutMatrix: List<Float>? = null
): ColorMatrix {
    val preset = StudioPresets.filterById(filterId)
    val k = filterIntensity.coerceIn(0f, 1f)

    val brightness = ((preset.brightness * k) + adjustments.brightness + adjustments.exposure * 0.45f + adjustments.highlights * 0.22f + adjustments.shadows * 0.18f).coerceIn(-0.95f, 0.95f)
    val contrast = ((1f + (preset.contrast - 1f) * k) * (1f + adjustments.contrast * 0.65f + adjustments.sharpen * 0.15f)).coerceIn(0.35f, 2.3f)
    val saturation = ((1f + (preset.saturation - 1f) * k) * (1f + adjustments.saturation + adjustments.vibrance * 0.55f)).coerceIn(0f, 2.5f)
    val warmth = (preset.warmth * k + adjustments.warmth).coerceIn(-1f, 1f)
    val tint = (preset.tint * k + adjustments.tint).coerceIn(-1f, 1f)
    val fade = (preset.fade * k + adjustments.fade * 0.35f).coerceIn(0f, 0.55f)

    val result = ColorMatrix()

    // 1. Saturation
    val satMat = ColorMatrix().apply { setSaturation(saturation) }
    result.postConcat(satMat)

    // 2. Warmth & Tint channel balance
    val rGain = (1f + warmth * 0.22f + tint * 0.08f).coerceIn(0.5f, 1.5f)
    val gGain = (1f - tint * 0.20f).coerceIn(0.5f, 1.5f)
    val bGain = (1f - warmth * 0.24f + tint * 0.08f).coerceIn(0.5f, 1.5f)
    val wbMat = ColorMatrix(
        floatArrayOf(
            rGain, 0f, 0f, 0f, 0f,
            0f, gGain, 0f, 0f, 0f,
            0f, 0f, bGain, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    result.postConcat(wbMat)

    // 3. Contrast + Brightness + Fade lift
    val t = (-0.5f * contrast + 0.5f + brightness) * 255f + fade * 85f
    val cScale = contrast * (1f - fade * 0.25f)
    val bcMat = ColorMatrix(
        floatArrayOf(
            cScale, 0f, 0f, 0f, t,
            0f, cScale, 0f, 0f, t,
            0f, 0f, cScale, 0f, t,
            0f, 0f, 0f, 1f, 0f
        )
    )
    result.postConcat(bcMat)

    // 4. Optional LUT 3D color-matrix transform (built-in or imported .cube LUT)
    if (lutPresetId == "custom" && customLutMatrix != null && customLutMatrix.size == 20) {
        result.postConcat(ColorMatrix(customLutMatrix.toFloatArray()))
    } else if (lutPresetId != "none") {
        val lut = EditorLutPreset.byId(lutPresetId)
        if (lut != EditorLutPreset.NONE) {
            result.postConcat(ColorMatrix(lut.matrix))
        }
    }
    return result
}

enum class EditorLutPreset(val id: String, val label: String, val matrix: FloatArray) {
    NONE("none", "Tanpa LUT", floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )),
    TEAL_ORANGE("teal_orange_lut", "Teal-Orange", floatArrayOf(
        1.14f, -0.05f, -0.04f, 0f, 6f,
        -0.02f, 1.02f, 0.04f, 0f, -2f,
        -0.08f, 0.09f, 1.12f, 0f, 8f,
        0f, 0f, 0f, 1f, 0f
    )),
    FUJI_ETERNA("fuji_eterna", "Fuji Eterna", floatArrayOf(
        0.96f, 0.04f, 0.00f, 0f, 8f,
        0.02f, 0.98f, 0.02f, 0f, 6f,
        0.00f, 0.05f, 0.94f, 0f, 10f,
        0f, 0f, 0f, 1f, 0f
    )),
    ARRI_K1S1("arri_k1s1", "ARRI K1S1", floatArrayOf(
        1.12f, 0.02f, -0.02f, 0f, -4f,
        0.01f, 1.10f, 0.01f, 0f, -2f,
        -0.03f, 0.03f, 1.08f, 0f, 2f,
        0f, 0f, 0f, 1f, 0f
    )),
    KODAK_2383("kodak_2383_lut", "Kodak 2383", floatArrayOf(
        1.16f, -0.02f, 0.00f, 0f, 4f,
        0.02f, 1.05f, -0.02f, 0f, -3f,
        -0.06f, 0.06f, 0.92f, 0f, 12f,
        0f, 0f, 0f, 1f, 0f
    )),
    LEMBATA_OCEAN("lembata_lut", "Lembata Ocean", floatArrayOf(
        0.92f, 0.00f, 0.02f, 0f, -4f,
        0.02f, 1.08f, 0.06f, 0f, 4f,
        -0.04f, 0.10f, 1.18f, 0f, 10f,
        0f, 0f, 0f, 1f, 0f
    )),
    WARM_SUNSET("warm_sunset_lut", "Golden Film", floatArrayOf(
        1.18f, 0.06f, -0.04f, 0f, 10f,
        0.04f, 1.02f, -0.02f, 0f, 2f,
        -0.06f, 0.00f, 0.88f, 0f, -6f,
        0f, 0f, 0f, 1f, 0f
    )),
    MOODY_BW("moody_bw_lut", "Noir 35mm", floatArrayOf(
        0.38f, 0.68f, 0.12f, 0f, -14f,
        0.38f, 0.68f, 0.12f, 0f, -14f,
        0.38f, 0.68f, 0.12f, 0f, -10f,
        0f, 0f, 0f, 1f, 0f
    ));

    companion object {
        fun byId(id: String): EditorLutPreset = entries.firstOrNull { it.id == id } ?: NONE
    }
}

/**
 * Parses a real Adobe .cube 3D LUT file and distills its RGB channel transfer curve
 * into a hardware-friendly 4x5 Android ColorMatrix for real-time preview and snapshot export.
 */
fun parseCubeLutToColorMatrix(content: String): Pair<List<Float>, Int>? = runCatching {
    var lutSize = 0
    val samples = ArrayList<FloatArray>()
    content.lineSequence().forEach { raw ->
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("#")) return@forEach
        if (line.startsWith("LUT_3D_SIZE", ignoreCase = true)) {
            lutSize = line.substringAfter(' ').trim().toIntOrNull() ?: 0
            return@forEach
        }
        if (line.first().isLetter()) return@forEach
        val parts = line.split(Regex("\\s+"))
        if (parts.size >= 3) {
            val r = parts[0].toFloatOrNull() ?: return@forEach
            val g = parts[1].toFloatOrNull() ?: return@forEach
            val b = parts[2].toFloatOrNull() ?: return@forEach
            samples.add(floatArrayOf(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f)))
        }
    }
    if (samples.size < 8) return@runCatching null
    val black = samples.first()
    val white = samples.last()
    val n = if (lutSize >= 2) lutSize else kotlin.math.cbrt(samples.size.toDouble()).toInt().coerceAtLeast(2)
    fun idxAt(ri: Int, gi: Int, bi: Int): Int =
        (bi.coerceIn(0, n - 1) * n * n + gi.coerceIn(0, n - 1) * n + ri.coerceIn(0, n - 1))
            .coerceIn(0, samples.lastIndex)
    val hi = n - 1
    val redCorner = samples[idxAt(hi, 0, 0)]
    val greenCorner = samples[idxAt(0, hi, 0)]
    val blueCorner = samples[idxAt(0, 0, hi)]

    val rR = (redCorner[0] - black[0]).coerceIn(0.4f, 1.6f)
    val rG = (greenCorner[0] - black[0]).coerceIn(-0.45f, 0.45f)
    val rB = (blueCorner[0] - black[0]).coerceIn(-0.45f, 0.45f)

    val gR = (redCorner[1] - black[1]).coerceIn(-0.45f, 0.45f)
    val gG = (greenCorner[1] - black[1]).coerceIn(0.4f, 1.6f)
    val gB = (blueCorner[1] - black[1]).coerceIn(-0.45f, 0.45f)

    val bR = (redCorner[2] - black[2]).coerceIn(-0.45f, 0.45f)
    val bG = (greenCorner[2] - black[2]).coerceIn(-0.45f, 0.45f)
    val bB = (blueCorner[2] - black[2]).coerceIn(0.4f, 1.6f)

    val normR = ((white[0] - black[0]) / (rR + rG + rB).coerceAtLeast(0.4f)).coerceIn(0.7f, 1.35f)
    val normG = ((white[1] - black[1]) / (gR + gG + gB).coerceAtLeast(0.4f)).coerceIn(0.7f, 1.35f)
    val normB = ((white[2] - black[2]) / (bR + bG + bB).coerceAtLeast(0.4f)).coerceIn(0.7f, 1.35f)

    val mat = listOf(
        rR * normR, rG * normR, rB * normR, 0f, black[0] * 180f,
        gR * normG, gG * normG, gB * normG, 0f, black[1] * 180f,
        bR * normB, bG * normB, bB * normB, 0f, black[2] * 180f,
        0f, 0f, 0f, 1f, 0f
    )
    mat to n
}.getOrNull()

/**
 * Real ARGB pixel-level Chroma Key compositor with smooth alpha feathering and mild color-spill suppression.
 * Removes green, blue, or near-black backgrounds honestly without changing overall subject opacity.
 */
fun applyChromaKeyToBitmap(
    source: Bitmap,
    colorPreset: EditorChromaColorPreset,
    sensitivity: Float
): Bitmap {
    val s = sensitivity.coerceIn(0.08f, 0.92f)
    val w = source.width
    val h = source.height
    if (w <= 0 || h <= 0) return source
    val pixels = IntArray(w * h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)

    val softEdge = 0.08f + s * 0.14f
    for (i in pixels.indices) {
        val c = pixels[i]
        val a = (c ushr 24) and 0xFF
        if (a == 0) continue
        var r = ((c ushr 16) and 0xFF) / 255f
        var g = ((c ushr 8) and 0xFF) / 255f
        var b = (c and 0xFF) / 255f

        val keyStrength = when (colorPreset) {
            EditorChromaColorPreset.GREEN -> {
                val maxRb = maxOf(r, b)
                val dominance = g - maxRb
                val threshold = 0.34f - s * 0.28f
                when {
                    dominance <= threshold -> 0f
                    dominance >= threshold + softEdge -> 1f
                    else -> ((dominance - threshold) / softEdge).coerceIn(0f, 1f)
                }
            }
            EditorChromaColorPreset.BLUE -> {
                val maxRg = maxOf(r, g)
                val dominance = b - maxRg
                val threshold = 0.34f - s * 0.28f
                when {
                    dominance <= threshold -> 0f
                    dominance >= threshold + softEdge -> 1f
                    else -> ((dominance - threshold) / softEdge).coerceIn(0f, 1f)
                }
            }
            EditorChromaColorPreset.BLACK -> {
                val luma = 0.299f * r + 0.587f * g + 0.114f * b
                val threshold = 0.06f + s * 0.28f
                when {
                    luma >= threshold + softEdge * 0.6f -> 0f
                    luma <= threshold * 0.45f -> 1f
                    else -> 1f - ((luma - threshold * 0.45f) / (threshold * 0.55f + softEdge * 0.6f)).coerceIn(0f, 1f)
                }
            }
        }

        if (keyStrength > 0f) {
            val outA = (a * (1f - keyStrength)).toInt().coerceIn(0, 255)
            // Mild spill suppression on semi-transparent green/blue fringe pixels
            if (outA in 1..240) {
                if (colorPreset == EditorChromaColorPreset.GREEN) {
                    g = minOf(g, maxOf(r, b) + 0.05f)
                } else if (colorPreset == EditorChromaColorPreset.BLUE) {
                    b = minOf(b, maxOf(r, g) + 0.05f)
                }
            }
            val ri = (r * 255f).toInt().coerceIn(0, 255)
            val gi = (g * 255f).toInt().coerceIn(0, 255)
            val bi = (b * 255f).toInt().coerceIn(0, 255)
            pixels[i] = (outA shl 24) or (ri shl 16) or (gi shl 8) or bi
        }
    }
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    return out
}

fun formatStudioTimecode(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val minutes = safe / 60_000L
    val seconds = (safe % 60_000L) / 1_000L
    val tenths = (safe % 1_000L) / 100L
    return "%02d:%02d.%d".format(minutes, seconds, tenths)
}

fun Long.toComposeColor(): Color = Color(this)
