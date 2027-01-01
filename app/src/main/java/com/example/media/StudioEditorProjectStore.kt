package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

data class StudioDraftSummary(
    val id: String,
    val title: String,
    val clipCount: Int,
    val updatedAtMs: Long,
    val durationMs: Long
)

data class StudioSnapshotResult(
    val uri: String,
    val fileName: String,
    val folderLabel: String
)

object StudioEditorProjectStore {
    private fun draftsDir(context: Context): File {
        val dir = File(context.filesDir, "studio_drafts")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun saveDraft(context: Context, project: StudioProjectState): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(draftsDir(context), "${project.id}.json")
            file.writeText(project.toJson(), Charsets.UTF_8)
            true
        }.getOrDefault(false)
    }

    suspend fun listDrafts(context: Context): List<StudioDraftSummary> = withContext(Dispatchers.IO) {
        draftsDir(context).listFiles()
            ?.filter { it.isFile && it.extension == "json" }
            ?.mapNotNull { file ->
                runCatching {
                    val state = StudioProjectState.fromJson(file.readText(Charsets.UTF_8)) ?: return@runCatching null
                    StudioDraftSummary(
                        id = state.id,
                        title = state.title,
                        clipCount = state.clips.size,
                        updatedAtMs = state.updatedAtMs,
                        durationMs = state.totalDurationMs
                    )
                }.getOrNull()
            }
            ?.sortedByDescending { it.updatedAtMs }
            ?: emptyList()
    }

    suspend fun loadDraft(context: Context, id: String): StudioProjectState? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(draftsDir(context), "$id.json")
            if (!file.exists()) return@runCatching null
            StudioProjectState.fromJson(file.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    suspend fun deleteDraft(context: Context, id: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(draftsDir(context), "$id.json")
            if (file.exists()) file.delete() else false
        }.getOrDefault(false)
    }

    suspend fun renameDraft(context: Context, id: String, newTitle: String): Boolean = withContext(Dispatchers.IO) {
        val cleaned = newTitle.trim().take(48)
        if (cleaned.isEmpty()) return@withContext false
        runCatching {
            val file = File(draftsDir(context), "$id.json")
            if (!file.exists()) return@runCatching false
            val state = StudioProjectState.fromJson(file.readText(Charsets.UTF_8)) ?: return@runCatching false
            val updated = state.copy(title = cleaned, updatedAtMs = System.currentTimeMillis())
            file.writeText(updated.toJson(), Charsets.UTF_8)
            true
        }.getOrDefault(false)
    }

    suspend fun duplicateDraft(context: Context, id: String): StudioProjectState? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(draftsDir(context), "$id.json")
            if (!file.exists()) return@runCatching null
            val state = StudioProjectState.fromJson(file.readText(Charsets.UTF_8)) ?: return@runCatching null
            val copy = state.copy(
                id = java.util.UUID.randomUUID().toString(),
                title = "${state.title.ifBlank { "Draf" }} (Salinan)".take(48),
                updatedAtMs = System.currentTimeMillis()
            )
            val copyFile = File(draftsDir(context), "${copy.id}.json")
            copyFile.writeText(copy.toJson(), Charsets.UTF_8)
            copy
        }.getOrNull()
    }

    private fun recoveryFile(context: Context): File =
        File(context.filesDir, "studio_autosave_recovery.json")

    suspend fun saveRecoverySnapshot(context: Context, project: StudioProjectState): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (project.clips.isEmpty() && project.audioTrack == null && project.textOverlays.isEmpty()) {
                return@runCatching false
            }
            val tmp = File(context.filesDir, "studio_autosave_recovery.tmp")
            tmp.writeText(project.toJson(), Charsets.UTF_8)
            val target = recoveryFile(context)
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }.getOrDefault(false)
    }

    suspend fun loadRecoverySnapshot(context: Context): StudioProjectState? = withContext(Dispatchers.IO) {
        runCatching {
            val file = recoveryFile(context)
            if (!file.exists()) return@runCatching null
            StudioProjectState.fromJson(file.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    suspend fun clearRecoverySnapshot(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            val file = recoveryFile(context)
            if (file.exists()) file.delete()
        }
    }

    data class MissingMediaItem(
        val id: String,
        val kind: String, // "CLIP", "AUDIO", "PIP"
        val name: String,
        val oldUri: String
    )

    /**
     * Verifies whether every media reference inside [project] is still readable via SAF / File.
     * Supports zero-permission Media Relinking when files are moved or renamed on Android.
     */
    suspend fun findMissingMedia(context: Context, project: StudioProjectState): List<MissingMediaItem> =
        withContext(Dispatchers.IO) {
            val missing = mutableListOf<MissingMediaItem>()
            fun isReadable(uriStr: String, freezePath: String? = null): Boolean {
                if (!freezePath.isNullOrBlank()) return File(freezePath).exists()
                if (uriStr.isBlank()) return false
                val uri = Uri.parse(uriStr)
                if (uri.scheme == "file") {
                    return uri.path?.let { File(it).exists() } == true
                }
                return runCatching {
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
                }.getOrDefault(false)
            }
            project.clips.forEach { clip ->
                if (!isReadable(clip.uri, if (clip.isFreezeFrame) clip.freezeImagePath else null)) {
                    missing.add(MissingMediaItem(clip.id, "CLIP", clip.name, clip.uri))
                }
            }
            project.audioTrack?.let { audio ->
                if (!isReadable(audio.uri)) {
                    missing.add(MissingMediaItem("audio_main", "AUDIO", audio.name, audio.uri))
                }
            }
            project.pipOverlays.forEach { pip ->
                if (!isReadable(pip.uri)) {
                    missing.add(MissingMediaItem(pip.id, "PIP", pip.name, pip.uri))
                }
            }
            missing
        }

    fun relinkMedia(
        project: StudioProjectState,
        item: MissingMediaItem,
        newUri: String,
        newName: String? = null
    ): StudioProjectState = when (item.kind) {
        "CLIP" -> project.copy(
            clips = project.clips.map {
                if (it.id == item.id) it.copy(uri = newUri, name = newName ?: it.name) else it
            }
        )
        "AUDIO" -> project.copy(
            audioTrack = project.audioTrack?.copy(uri = newUri, name = newName ?: project.audioTrack.name)
        )
        "PIP" -> project.copy(
            pipOverlays = project.pipOverlays.map {
                if (it.id == item.id) it.copy(uri = newUri, name = newName ?: it.name) else it
            }
        )
        else -> project
    }

    /**
     * Captures the video frame at [positionMs] into app-private storage so a CapCut-style
     * Freeze Frame clip can be inserted onto the timeline and persisted in drafts.
     */
    suspend fun captureFreezeFramePng(
        context: Context,
        clip: EditorClip,
        positionMs: Long
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "studio_freeze").apply { if (!exists()) mkdirs() }
            val outFile = File(dir, "freeze_${System.currentTimeMillis()}.png")
            val frame: Bitmap? = if (clip.isFreezeFrame && !clip.freezeImagePath.isNullOrBlank()) {
                android.graphics.BitmapFactory.decodeFile(clip.freezeImagePath)
            } else {
                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(context, Uri.parse(clip.uri))
                    mmr.getFrameAtTime(
                        (positionMs.coerceAtLeast(0L) * 1000L),
                        MediaMetadataRetriever.OPTION_CLOSEST
                    ) ?: mmr.getFrameAtTime(
                        (positionMs.coerceAtLeast(0L) * 1000L),
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    )
                } finally {
                    runCatching { mmr.release() }
                }
            }
            if (frame == null) return@runCatching null
            FileOutputStream(outFile).use { fos ->
                frame.compress(Bitmap.CompressFormat.PNG, 92, fos)
            }
            frame.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    /**
     * Parses standard .SRT subtitle files into timed [EditorTextOverlay] layers.
     */
    fun parseSrtSubtitles(srtContent: String): List<EditorTextOverlay> {
        val timeRegex = Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})""")
        fun toMs(h: String, m: String, s: String, ms: String): Long =
            h.toLong() * 3_600_000L + m.toLong() * 60_000L + s.toLong() * 1_000L + ms.toLong()

        val blocks = srtContent.replace("\r\n", "\n").split(Regex("\n\n+"))
        return blocks.mapNotNull { block ->
            val lines = block.lines().map { it.trim() }.filter { it.isNotBlank() }
            val timeIdx = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
            if (timeIdx < 0) return@mapNotNull null
            val match = timeRegex.find(lines[timeIdx]) ?: return@mapNotNull null
            val startMs = toMs(match.groupValues[1], match.groupValues[2], match.groupValues[3], match.groupValues[4])
            val endMs = toMs(match.groupValues[5], match.groupValues[6], match.groupValues[7], match.groupValues[8])
            val caption = lines.drop(timeIdx + 1).joinToString(" ").trim()
            if (caption.isBlank()) return@mapNotNull null
            EditorTextOverlay(
                text = caption,
                style = EditorTextStyle.PILL_DARK,
                colorHex = 0xFFFFFFFF,
                bgHex = 0xCC070C2E,
                fontSizeSp = 18f,
                xFraction = 0.5f,
                yFraction = 0.84f,
                startMs = startMs.coerceAtLeast(0L),
                endMs = endMs.coerceAtLeast(startMs + 500L),
                animId = "in_fade"
            )
        }
    }

    /**
     * CapCut-style Auto Caption splitter: divides pasted script/lyrics lines evenly across the project duration.
     */
    fun generateAutoCaptionsFromScript(
        script: String,
        totalDurationMs: Long,
        template: EditorSubtitleTemplate = EditorSubtitleTemplate.KARAOKE_GOLD
    ): List<EditorTextOverlay> {
        val rawLines = script.lines()
            .flatMap { it.split(Regex("(?<=[.!?])\\s+")) }
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (rawLines.isEmpty()) return emptyList()
        val safeTotal = totalDurationMs.coerceAtLeast(rawLines.size * 1200L)
        val segMs = (safeTotal / rawLines.size).coerceAtLeast(900L)
        return rawLines.mapIndexed { idx, line ->
            val start = idx * segMs
            val end = if (idx == rawLines.lastIndex) safeTotal else ((idx + 1) * segMs - 60L).coerceAtLeast(start + 500L)
            EditorTextOverlay(
                text = line.take(64),
                style = template.style,
                colorHex = template.colorHex,
                bgHex = template.bgHex,
                fontSizeSp = template.fontSizeSp,
                xFraction = 0.5f,
                yFraction = template.yFraction,
                startMs = start,
                endMs = end,
                animId = template.animId
            )
        }
    }

    /**
     * Renders the active clip frame at [positionMs] with aspect ratio canvas background,
     * ColorMatrix filter & adjustments, FX tint/vignette, frame preset, watermark,
     * and all text & sticker overlays directly into an HD PNG saved under Pictures/LEMBATA_EDIT.
     */
    suspend fun exportRenderedSnapshotPng(
        context: Context,
        project: StudioProjectState,
        clip: EditorClip,
        positionMs: Long,
        outputBaseName: String
    ): StudioSnapshotResult = withContext(Dispatchers.IO) {
        val rawFrame: Bitmap? = runCatching {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(context, Uri.parse(clip.uri))
                val frame = mmr.getFrameAtTime(
                    (positionMs.coerceAtLeast(0L) * 1000L),
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
                frame
            } finally {
                runCatching { mmr.release() }
            }
        }.getOrNull()

        val targetLongEdge = when (project.resolution) {
            EditorExportResolution.HD_720 -> 1280
            EditorExportResolution.FHD_1080 -> 1920
            EditorExportResolution.UHD_4K -> 2560
        }
        val aspect = project.aspectRatio.ratio ?: run {
            if (rawFrame != null && rawFrame.height > 0) rawFrame.width.toFloat() / rawFrame.height.toFloat()
            else 16f / 9f
        }
        val outW: Int
        val outH: Int
        if (aspect >= 1f) {
            outW = targetLongEdge
            outH = (targetLongEdge / aspect).roundToInt().coerceAtLeast(320)
        } else {
            outH = targetLongEdge
            outW = (targetLongEdge * aspect).roundToInt().coerceAtLeast(320)
        }

        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Canvas background gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, outW.toFloat(), outH.toFloat(),
                project.canvasBg.startHex.toInt(),
                project.canvasBg.endHex.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), bgPaint)

        // 2. Draw filtered video frame (respecting per-clip filter override, LUT, opacity, stabilization, and cropZoom)
        val effectiveFilterId = clip.filterIdOverride ?: project.filterId
        val filterMatrix = buildStudioColorMatrix(
            effectiveFilterId,
            project.filterIntensity,
            project.adjustments,
            project.lutPresetId,
            project.customLutMatrix
        )
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(filterMatrix)
            alpha = (clip.opacity.coerceIn(0.1f, 1f) * 255).toInt()
        }
        if (rawFrame != null) {
            canvas.save()
            canvas.translate(outW / 2f, outH / 2f)
            canvas.rotate(clip.rotationDeg)
            val stabZoom = 1f + clip.stabilizeLevel.coerceIn(0f, 1f) * 0.14f
            val zoom = project.fitFillScale * clip.cropZoom.coerceIn(1f, 2.5f) * stabZoom
            val sx = (if (clip.flipH) -1f else 1f) * zoom
            val sy = (if (clip.flipV) -1f else 1f) * zoom
            canvas.scale(sx, sy)
            val frameAspect = rawFrame.width.toFloat() / rawFrame.height.coerceAtLeast(1).toFloat()
            val canvasAspect = outW.toFloat() / outH.toFloat()
            val drawW: Float
            val drawH: Float
            if (frameAspect > canvasAspect) {
                drawW = outW.toFloat()
                drawH = outW / frameAspect
            } else {
                drawH = outH.toFloat()
                drawW = outH * frameAspect
            }
            val dst = RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f)
            canvas.drawBitmap(rawFrame, Rect(0, 0, rawFrame.width, rawFrame.height), dst, framePaint)
            canvas.restore()
            rawFrame.recycle()
        }

        // 3. Preset overlay tint
        val preset = StudioPresets.filterById(project.filterId)
        val tintAlpha = ((preset.overlayTintHex ushr 24) and 0xFF).toInt()
        if (tintAlpha > 0) {
            val tintPaint = Paint().apply {
                color = preset.overlayTintHex.toInt()
                alpha = (tintAlpha * project.filterIntensity).roundToInt().coerceIn(0, 255)
            }
            canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), tintPaint)
        }

        // 3b. Split-Tone grading overlay
        val stPreset = project.adjustments.splitTone
        if (stPreset != EditorSplitTonePreset.NEUTRAL) {
            val stPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, outH.toFloat(),
                    stPreset.highlightHex.toInt(),
                    stPreset.shadowHex.toInt(),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), stPaint)
        }

        // 4. Vignette
        if (project.adjustments.vignette > 0.01f) {
            val r = maxOf(outW, outH) * 0.72f
            val vigPaint = Paint().apply {
                shader = RadialGradient(
                    outW / 2f, outH / 2f, r,
                    intArrayOf(0x00000000, android.graphics.Color.argb((project.adjustments.vignette * 210).toInt(), 0, 0, 0)),
                    floatArrayOf(0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), vigPaint)
        }

        // 5. Frame overlay
        drawFrameOverlay(canvas, outW, outH, project.framePreset)

        // 5b. Picture-in-Picture (PiP) image overlays with real pixel Chroma Key
        project.pipOverlays.forEach { pip ->
            if (!pip.isVideo) {
                runCatching {
                    val pipUri = Uri.parse(pip.uri)
                    val maxDim = maxOf(outW, outH).coerceAtLeast(512)
                    val boundsOpts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(pipUri)?.use {
                        android.graphics.BitmapFactory.decodeStream(it, null, boundsOpts)
                    }
                    var sample = 1
                    while ((boundsOpts.outWidth / sample) > maxDim || (boundsOpts.outHeight / sample) > maxDim) {
                        sample *= 2
                    }
                    val decodeOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                    val rawBmp = context.contentResolver.openInputStream(pipUri)?.use {
                        android.graphics.BitmapFactory.decodeStream(it, null, decodeOpts)
                    }
                    if (rawBmp != null) {
                        var processed: android.graphics.Bitmap = rawBmp
                        try {
                            if (pip.chromaEnabled) {
                                processed = applyChromaKeyToBitmap(rawBmp, pip.chromaColor, pip.chromaSensitivity)
                            }
                            val targetW = (outW * pip.scale.coerceIn(0.18f, 0.85f))
                            val aspect = (processed.height.toFloat() / processed.width.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 1.8f)
                            val targetH = targetW * aspect
                            val cx = pip.xFraction * outW
                            val cy = pip.yFraction * outH
                            canvas.save()
                            canvas.translate(cx, cy)
                            canvas.rotate(pip.rotationDeg)
                            val dst = RectF(-targetW / 2f, -targetH / 2f, targetW / 2f, targetH / 2f)
                            val pipPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                alpha = (pip.opacity.coerceIn(0.2f, 1f) * 255).toInt()
                            }
                            canvas.drawBitmap(processed, null, dst, pipPaint)
                            canvas.restore()
                        } finally {
                            if (processed !== rawBmp && !processed.isRecycled) processed.recycle()
                            if (!rawBmp.isRecycled) rawBmp.recycle()
                        }
                    }
                }
            }
        }

        // 6. Stickers & badges
        val baseUnit = min(outW, outH).toFloat()
        project.stickerOverlays.forEach { st ->
            canvas.save()
            val px = st.xFraction * outW
            val py = st.yFraction * outH
            canvas.translate(px, py)
            canvas.rotate(st.rotationDeg)
            if (st.flipH) canvas.scale(-1f, 1f)
            val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = baseUnit * (if (st.isBadge) 0.038f else 0.09f) * st.scale
                color = android.graphics.Color.WHITE
                alpha = (st.opacity.coerceIn(0.1f, 1f) * 255).toInt()
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            if (st.isBadge) {
                val tw = txtPaint.measureText(st.content)
                val padX = baseUnit * 0.028f * st.scale
                val padY = baseUnit * 0.016f * st.scale
                val rect = RectF(-tw / 2f - padX, txtPaint.ascent() - padY, tw / 2f + padX, txtPaint.descent() + padY)
                val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.badgeBgHex.toInt()
                    alpha = (st.opacity.coerceIn(0.1f, 1f) * 255).toInt()
                }
                canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, bgP)
            }
            canvas.drawText(st.content, 0f, 0f, txtPaint)
            canvas.restore()
        }

        // 7. Text overlays
        project.textOverlays.forEach { tx ->
            canvas.save()
            val px = tx.xFraction * outW
            val py = tx.yFraction * outH
            canvas.translate(px, py)
            canvas.rotate(tx.rotationDeg)
            val txtSize = baseUnit * (tx.fontSizeSp / 340f)
            val tAlpha = (tx.opacity.coerceIn(0.1f, 1f) * 255).toInt()
            val tfStyle = when {
                tx.isBold && tx.isItalic -> Typeface.BOLD_ITALIC
                tx.isBold -> Typeface.BOLD
                tx.isItalic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = txtSize
                color = tx.colorHex.toInt()
                alpha = tAlpha
                letterSpacing = (tx.letterSpacingSp / 16f).coerceIn(0f, 0.5f)
                typeface = Typeface.create(Typeface.DEFAULT, tfStyle)
                if (tx.style == EditorTextStyle.OUTLINE || tx.style == EditorTextStyle.CINEMA) {
                    setShadowLayer(txtSize * 0.16f, 0f, 2f, android.graphics.Color.BLACK)
                }
            }
            if (tx.style == EditorTextStyle.PILL_DARK || tx.style == EditorTextStyle.PILL_OCEAN || tx.style == EditorTextStyle.PILL_GOLD) {
                val tw = tPaint.measureText(tx.text)
                val padX = txtSize * 0.6f
                val padY = txtSize * 0.35f
                val pillColor = when (tx.style) {
                    EditorTextStyle.PILL_OCEAN -> 0xDD0077B6.toInt()
                    EditorTextStyle.PILL_GOLD -> 0xE6C59B27.toInt()
                    else -> tx.bgHex.toInt()
                }
                val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = pillColor
                    alpha = (android.graphics.Color.alpha(pillColor) * tx.backgroundAlpha.coerceIn(0.1f, 1f) * tx.opacity.coerceIn(0.1f, 1f)).toInt()
                }
                val rect = RectF(-tw / 2f - padX, tPaint.ascent() - padY, tw / 2f + padX, tPaint.descent() + padY)
                canvas.drawRoundRect(rect, rect.height() * 0.42f, rect.height() * 0.42f, bgP)
            }
            if (tx.hasStroke || tx.style == EditorTextStyle.OUTLINE) {
                val strokeP = Paint(tPaint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (txtSize * 0.09f).coerceAtLeast(2f)
                    color = tx.strokeColorHex.toInt()
                }
                canvas.drawText(tx.text, 0f, 0f, strokeP)
            }
            canvas.drawText(tx.text, 0f, 0f, tPaint)
            canvas.restore()
        }

        // 8. Watermark
        if (project.showWatermark && project.watermarkText.isNotBlank()) {
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.RIGHT
                textSize = baseUnit * 0.026f
                color = android.graphics.Color.argb(185, 255, 255, 255)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(6f, 0f, 2f, android.graphics.Color.argb(160, 0, 0, 0))
            }
            canvas.drawText(project.watermarkText, outW - baseUnit * 0.04f, baseUnit * 0.06f, wmPaint)
        }

        val cleanName = outputBaseName.trim()
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .ifBlank { "lembata_frame_${System.currentTimeMillis()}" }
        val fileName = if (cleanName.endsWith(".png", true)) cleanName else "$cleanName.png"

        val savedUri = saveBitmapToPictures(context, bitmap, fileName)
        bitmap.recycle()
        StudioSnapshotResult(
            uri = savedUri,
            fileName = fileName,
            folderLabel = "Pictures/LEMBATA_EDIT"
        )
    }

    private fun drawFrameOverlay(canvas: Canvas, w: Int, h: Int, frame: EditorFramePreset) {
        when (frame) {
            EditorFramePreset.NONE -> Unit
            EditorFramePreset.CINEMA_BARS -> {
                val p = Paint().apply { color = android.graphics.Color.BLACK }
                val barH = h * 0.11f
                canvas.drawRect(0f, 0f, w.toFloat(), barH, p)
                canvas.drawRect(0f, h - barH, w.toFloat(), h.toFloat(), p)
            }
            EditorFramePreset.POLAROID -> {
                val p = Paint().apply { color = android.graphics.Color.WHITE }
                val side = min(w, h) * 0.04f
                val bottom = h * 0.14f
                canvas.drawRect(0f, 0f, w.toFloat(), side, p)
                canvas.drawRect(0f, 0f, side, h.toFloat(), p)
                canvas.drawRect(w - side, 0f, w.toFloat(), h.toFloat(), p)
                canvas.drawRect(0f, h - bottom, w.toFloat(), h.toFloat(), p)
            }
            EditorFramePreset.FILM_STRIP -> {
                val p = Paint().apply { color = android.graphics.Color.BLACK }
                val barW = w * 0.06f
                canvas.drawRect(0f, 0f, barW, h.toFloat(), p)
                canvas.drawRect(w - barW, 0f, w.toFloat(), h.toFloat(), p)
                val hole = Paint().apply { color = android.graphics.Color.argb(210, 235, 240, 248) }
                val step = h / 9f
                val hw = barW * 0.48f
                val hh = step * 0.44f
                for (i in 0..8) {
                    val y = i * step + step * 0.28f
                    canvas.drawRoundRect(RectF(barW * 0.26f, y, barW * 0.26f + hw, y + hh), 6f, 6f, hole)
                    canvas.drawRoundRect(RectF(w - barW * 0.74f, y, w - barW * 0.74f + hw, y + hh), 6f, 6f, hole)
                }
            }
            EditorFramePreset.GOLD_FRAME -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = min(w, h) * 0.022f
                    color = 0xFFE6BE53.toInt()
                }
                val inset = p.strokeWidth * 1.1f
                canvas.drawRect(inset, inset, w - inset, h - inset, p)
            }
            EditorFramePreset.NEON_FRAME -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = min(w, h) * 0.018f
                    color = 0xFF00E5FF.toInt()
                }
                val inset = p.strokeWidth * 1.4f
                canvas.drawRoundRect(RectF(inset, inset, w - inset, h - inset), 36f, 36f, p)
            }
            EditorFramePreset.SOFT_ROUND -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = min(w, h) * 0.025f
                    color = android.graphics.Color.argb(180, 255, 255, 255)
                }
                canvas.drawRoundRect(RectF(12f, 12f, w - 12f, h - 12f), 42f, 42f, p)
            }
        }
    }

    private fun saveBitmapToPictures(context: Context, bitmap: Bitmap, fileName: String): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LEMBATA_EDIT")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal membuat file gambar di Pictures/LEMBATA_EDIT")
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: throw IllegalStateException("Gagal menulis PNG")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri.toString()
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "LEMBATA_EDIT")
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            Uri.fromFile(outFile).toString()
        }
    }
}
