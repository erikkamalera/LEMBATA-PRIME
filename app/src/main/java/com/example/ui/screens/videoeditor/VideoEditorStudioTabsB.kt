package com.example.ui.screens.videoeditor

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.DevicePerformanceReport
import com.example.ui.screens.aimusic.AiStudioColors
import com.example.ui.screens.aimusic.StudioCard
import com.example.ui.screens.aimusic.StudioInfoBanner
import com.example.ui.screens.aimusic.StudioLabeledSlider
import com.example.ui.screens.aimusic.StudioPillButton
import com.example.ui.screens.aimusic.StudioSectionHeader
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

@Composable
fun VideoEffectsTab(
    state: VideoEditorStudioState,
    onUpdateState: ((VideoEditorStudioState) -> VideoEditorStudioState) -> Unit
) {
    val categories = VideoEditorCatalogs.EFFECT_GROUPS.keys.toList()
    var selectedGroup by remember { mutableStateOf(categories.first()) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(accent = AiStudioColors.Magenta) {
            StudioSectionHeader("Efek Visual", accent = AiStudioColors.Magenta, badge = state.activeEffect)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                categories.forEach { cat ->
                    StudioPillButton(cat, selectedGroup == cat, AiStudioColors.Magenta) { selectedGroup = cat }
                }
            }
            val items = VideoEditorCatalogs.EFFECT_GROUPS[selectedGroup].orEmpty()
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { ef ->
                    StudioPillButton(ef, state.activeEffect == ef, AiStudioColors.Cyan) { onUpdateState { it.copy(activeEffect = ef) } }
                }
            }
        }

        StudioCard(accent = AiStudioColors.Gold) {
            StudioSectionHeader("Filter Warna & Film Vintage", accent = AiStudioColors.Gold, badge = state.activeFilter)
            Text("Filter Warna", fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoEditorCatalogs.COLOR_FILTERS.forEach { f ->
                    StudioPillButton(f, state.activeFilter == f, AiStudioColors.Gold) { onUpdateState { it.copy(activeFilter = f) } }
                }
            }
            Text("Filter Film / Vintage", fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoEditorCatalogs.FILM_FILTERS.forEach { f ->
                    StudioPillButton(f, state.activeFilter == f, AiStudioColors.Amber) { onUpdateState { it.copy(activeFilter = f) } }
                }
            }
        }

        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader("Efek Transisi Antar-Klip", accent = AiStudioColors.Cyan, badge = state.activeTransition)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoEditorCatalogs.TRANSITIONS.forEach { tr ->
                    StudioPillButton(tr, state.activeTransition == tr, AiStudioColors.Cyan) { onUpdateState { it.copy(activeTransition = tr) } }
                }
            }
        }
    }
}

@Composable
fun VideoAnimationMotionTab(
    state: VideoEditorStudioState,
    onUpdateState: ((VideoEditorStudioState) -> VideoEditorStudioState) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader("Animasi Klip", accent = AiStudioColors.Cyan)
            Text("Animasi Masuk", fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VideoEditorCatalogs.IN_ANIMATIONS.forEach { a -> StudioPillButton(a, state.inAnimation == a, AiStudioColors.Green) { onUpdateState { it.copy(inAnimation = a) } } }
            }
            Text("Animasi Keluar", fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VideoEditorCatalogs.OUT_ANIMATIONS.forEach { a -> StudioPillButton(a, state.outAnimation == a, AiStudioColors.Red) { onUpdateState { it.copy(outAnimation = a) } } }
            }
            Text("Animasi Gabungan", fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VideoEditorCatalogs.COMBO_ANIMATIONS.forEach { a -> StudioPillButton(a, state.comboAnimation == a, AiStudioColors.Magenta) { onUpdateState { it.copy(comboAnimation = a) } } }
            }
        }

        StudioCard(accent = AiStudioColors.Magenta) {
            StudioSectionHeader("Animasi Keyframe (Perbesar / Putar / Transparansi)", accent = AiStudioColors.Magenta)
            StudioLabeledSlider("Ukuran / Zoom Awal", "${String.format(Locale.US, "%.2fx", state.keyframeZoomStart)}", state.keyframeZoomStart, 0.5f..2.5f, AiStudioColors.Cyan, { z -> onUpdateState { it.copy(keyframeZoomStart = z) } })
            StudioLabeledSlider("Ukuran / Zoom Akhir", "${String.format(Locale.US, "%.2fx", state.keyframeZoomEnd)}", state.keyframeZoomEnd, 0.5f..2.5f, AiStudioColors.Magenta, { z -> onUpdateState { it.copy(keyframeZoomEnd = z) } })
            StudioLabeledSlider("Rotasi Akhir", "${state.keyframeRotEnd.toInt()}°", state.keyframeRotEnd, -180f..180f, AiStudioColors.Gold, { r -> onUpdateState { it.copy(keyframeRotEnd = r) } })
            StudioLabeledSlider("Transparansi Akhir", "${(state.keyframeOpacityEnd * 100).toInt()}%", state.keyframeOpacityEnd, 0f..1f, AiStudioColors.Green, { o -> onUpdateState { it.copy(keyframeOpacityEnd = o) } })
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Efek Gerak Kabur", color = Color.White, fontSize = 12.sp)
                Switch(checked = state.motionBlur, onCheckedChange = { b -> onUpdateState { it.copy(motionBlur = b) } })
            }
        }

        StudioCard(accent = AiStudioColors.Gold) {
            StudioSectionHeader("Kurva Kecepatan & Gerak Lambat", accent = AiStudioColors.Gold, badge = state.speedCurve.label)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpeedCurvePreset.entries.forEach { sp ->
                    StudioPillButton(sp.label, state.speedCurve == sp, AiStudioColors.Gold) { onUpdateState { it.copy(speedCurve = sp) } }
                }
            }
            ComposeCanvas(
                modifier = Modifier.fillMaxWidth().height(74.dp).background(Color(0xFF040826), RoundedCornerShape(10.dp)).padding(10.dp)
            ) {
                val pts = state.speedCurve.points
                val path = Path()
                pts.forEachIndexed { idx, v ->
                    val x = (idx.toFloat() / (pts.size - 1).coerceAtLeast(1)) * size.width
                    val y = size.height - ((v / 2.6f).coerceIn(0.05f, 0.95f) * size.height)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    drawCircle(AiStudioColors.Gold, 5f, Offset(x, y))
                }
                drawPath(path, AiStudioColors.Cyan, style = Stroke(3f))
            }
            Text("Pilih kurva untuk mengatur transisi tempo gerak lambat dan cepat.", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
        }
    }
}

@Composable
fun VideoPhotoEditorTab(
    state: VideoEditorStudioState,
    selectedPhotos: List<Uri>,
    customTypeface: Typeface?,
    onPickPhotos: () -> Unit,
    onUpdateState: ((VideoEditorStudioState) -> VideoEditorStudioState) -> Unit,
    onMediaSaved: (uri: String, fileName: String, isVideo: Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var posterTitle by remember { mutableStateOf("LEMBATA PRIME") }
    var posterSubtitle by remember { mutableStateOf("Official Cover • Thumbnail HD") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader("Penyesuaian Warna", accent = AiStudioColors.Cyan)
            StudioLabeledSlider("Kecerahan", "${(state.photoBrightness * 100).toInt()}%", state.photoBrightness, -0.6f..0.6f, AiStudioColors.Gold, { v -> onUpdateState { it.copy(photoBrightness = v) } })
            StudioLabeledSlider("Kontras", "${String.format(Locale.US, "%.2f", state.photoContrast)}", state.photoContrast, 0.5f..1.8f, AiStudioColors.Cyan, { v -> onUpdateState { it.copy(photoContrast = v) } })
            StudioLabeledSlider("Saturasi", "${String.format(Locale.US, "%.2f", state.photoSaturation)}", state.photoSaturation, 0f..2f, AiStudioColors.Magenta, { v -> onUpdateState { it.copy(photoSaturation = v) } })
            StudioLabeledSlider("Kehangatan", "${(state.photoWarmth * 100).toInt()}%", state.photoWarmth, -1f..1f, AiStudioColors.Amber, { v -> onUpdateState { it.copy(photoWarmth = v) } })
            val colorModified = kotlin.math.abs(state.photoBrightness) > 0.01f ||
                kotlin.math.abs(state.photoContrast - 1f) > 0.01f ||
                kotlin.math.abs(state.photoSaturation - 1f) > 0.01f ||
                kotlin.math.abs(state.photoWarmth) > 0.01f
            if (colorModified) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    StudioPillButton("Reset Warna", false, AiStudioColors.Amber, "ve_photo_reset_color_btn") {
                        onUpdateState {
                            it.copy(photoBrightness = 0f, photoContrast = 1f, photoSaturation = 1f, photoWarmth = 0f)
                        }
                        onShowMessage("Penyesuaian warna dikembalikan ke awal.")
                    }
                }
            }
        }

        StudioCard(accent = AiStudioColors.Green) {
            StudioSectionHeader("Kolase Foto & Pembuat Poster/Sampul", subtitle = "${selectedPhotos.size} foto dipilih", accent = AiStudioColors.Green)
            PremiumButton(
                text = "Pilih 1–4 Foto dari Galeri",
                onClick = onPickPhotos,
                tier = PremiumButtonTier.SECONDARY,
                leadingIcon = Icons.Default.PhotoLibrary,
                accentColor = AiStudioColors.Cyan,
                contentColor = Color.White,
                fontSize = 12.sp,
                cornerRadius = 12.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "ve_pick_photos_btn"
            )
            OutlinedTextField(
                value = posterTitle,
                onValueChange = { posterTitle = it },
                label = { Text("Judul Poster / Thumbnail", color = Color.White.copy(alpha = 0.65f)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = AiStudioColors.Cyan,
                    focusedBorderColor = AiStudioColors.Cyan,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = posterSubtitle,
                onValueChange = { posterSubtitle = it },
                label = { Text("Subjudul", color = Color.White.copy(alpha = 0.65f)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = AiStudioColors.Cyan,
                    focusedBorderColor = AiStudioColors.Cyan,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = "Ekspor Kolase",
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            val saved = saveCollagePng(context, selectedPhotos, state)
                            withContext(Dispatchers.Main) {
                                if (saved != null) {
                                    onMediaSaved(saved.first.toString(), saved.second, false)
                                    onShowMessage("Kolase tersimpan: ${saved.second}")
                                } else {
                                    onShowMessage("Gagal menyimpan kolase. Pastikan foto dapat dibaca.")
                                }
                            }
                        }
                    },
                    enabled = selectedPhotos.isNotEmpty(),
                    tier = PremiumButtonTier.SUCCESS,
                    accentColor = AiStudioColors.Green,
                    contentColor = Color(0xFF040720),
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ve_save_collage_btn"
                )
                PremiumButton(
                    text = "Ekspor Poster",
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            val saved = savePosterPng(context, posterTitle, posterSubtitle, selectedPhotos.firstOrNull(), state, customTypeface)
                            withContext(Dispatchers.Main) {
                                if (saved != null) {
                                    onMediaSaved(saved.first.toString(), saved.second, false)
                                    onShowMessage("Poster/Thumbnail tersimpan: ${saved.second}")
                                } else {
                                    onShowMessage("Gagal menyimpan poster.")
                                }
                            }
                        }
                    },
                    tier = PremiumButtonTier.PRIMARY,
                    accentColor = AiStudioColors.Magenta,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ve_save_poster_btn"
                )
            }
        }

        StudioInfoBanner(
            text = "Untuk membuat atau mengubah gambar secara otomatis, buka tab Studio AI.",
            accent = AiStudioColors.Cyan
        )
    }
}

@Composable
fun VideoTemplatesTab(
    onApplyTemplate: (VideoTemplateItem) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(accent = AiStudioColors.Gold) {
            StudioSectionHeader("Template", subtitle = "Ketuk Pakai untuk langsung mengatur rasio, filter, transisi, teks & tempo", accent = AiStudioColors.Gold)
            VideoEditorCatalogs.TEMPLATES.forEach { tpl ->
                val accent = Color(tpl.accentHex)
                Surface(
                    color = Color.White.copy(alpha = 0.05f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.width(6.dp).height(44.dp).background(accent, RoundedCornerShape(3.dp)))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${tpl.category} • ${tpl.title}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(tpl.subtitle, color = accent, fontSize = 11.sp)
                        }
                        PremiumButton(
                            text = "Pakai",
                            onClick = { onApplyTemplate(tpl) },
                            tier = PremiumButtonTier.PRIMARY,
                            accentColor = accent,
                            contentColor = Color(0xFF040720),
                            fontSize = 11.sp,
                            cornerRadius = 11.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            testTag = "ve_tpl_${tpl.id}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VideoExportShareTab(
    state: VideoEditorStudioState,
    deviceReport: DevicePerformanceReport,
    onUpdateState: ((VideoEditorStudioState) -> VideoEditorStudioState) -> Unit,
    onSaveDraft: () -> Unit,
    onOpenRenderExport: () -> Unit,
    onDirectShare: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader(
                title = "Ekspor & Berbagi",
                subtitle = "${deviceReport.manufacturerModel} • ${if (deviceReport.supports4KExport) "4K HW Didukung" else "Maks 1080p HW"}",
                accent = AiStudioColors.Cyan
            )
            Text("Resolusi", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("480p", "720p", "1080p", "2K", "4K").forEach { res ->
                    val supported = res != "4K" || deviceReport.supports4KExport
                    StudioPillButton(if (supported) res else "$res (Limit HW)", state.exportResolution == res, AiStudioColors.Cyan) {
                        onUpdateState { it.copy(exportResolution = res) }
                    }
                }
            }
            Text("Laju Bingkai (FPS)", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(24, 30, 50, 60).forEach { fps ->
                    StudioPillButton("$fps FPS", state.exportFps == fps, AiStudioColors.Gold) { onUpdateState { it.copy(exportFps = fps) } }
                }
            }
            StudioLabeledSlider("Laju Bit / Kualitas", "${state.exportBitrateMbps} Mbps", state.exportBitrateMbps.toFloat(), 4f..35f, AiStudioColors.Green, { b -> onUpdateState { it.copy(exportBitrateMbps = b.toInt()) } })
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Mode HDR (Jika Format & Layar Mendukung)", color = Color.White, fontSize = 12.sp)
                Switch(checked = state.hdrEnabled, onCheckedChange = { h -> onUpdateState { it.copy(hdrEnabled = h) } })
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Tampilkan Tanda Air LEMBATA", color = Color.White, fontSize = 12.sp)
                Switch(checked = state.showWatermark, onCheckedChange = { w -> onUpdateState { it.copy(showWatermark = w) } })
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumButton(
                    text = "Simpan Draf",
                    onClick = onSaveDraft,
                    tier = PremiumButtonTier.SECONDARY,
                    leadingIcon = Icons.Default.Save,
                    accentColor = AiStudioColors.Gold,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                )
                PremiumButton(
                    text = "Bagikan",
                    onClick = onDirectShare,
                    tier = PremiumButtonTier.ACTION,
                    leadingIcon = Icons.Default.Share,
                    accentColor = AiStudioColors.Cyan,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                    testTag = "ve_share_btn"
                )
            }
            PremiumButton(
                text = "Render & Simpan Video ke Perangkat",
                onClick = onOpenRenderExport,
                tier = PremiumButtonTier.SUCCESS,
                leadingIcon = Icons.Default.Download,
                accentColor = AiStudioColors.Green,
                contentColor = Color(0xFF040720),
                fontSize = 13.sp,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "ve_export_render_btn"
            )
        }

        com.example.cloud.CloudSyncCard(
            currentTitle = state.projectName,
            projectType = "VIDEO_EDITOR",
            aspectRatio = state.ratio.label,
            clipCount = state.clips.size,
            summary = "Filter: ${state.activeFilter} • Teks: ${state.texts.size} layer • Durasi: ${state.totalDurationMs / 1000}d"
        )
    }
}

private fun decodeSampledBitmap(context: Context, uri: Uri, reqW: Int, reqH: Int): Bitmap? = runCatching {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
    var sampleSize = 1
    while ((opts.outWidth / sampleSize) > reqW * 2 || (opts.outHeight / sampleSize) > reqH * 2) {
        sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
}.getOrNull()

private fun drawCenterCropped(canvas: Canvas, src: Bitmap, dst: Rect, paint: Paint) {
    val srcRatio = src.width.toFloat() / src.height.coerceAtLeast(1)
    val dstRatio = dst.width().toFloat() / dst.height().coerceAtLeast(1)
    val crop = if (srcRatio > dstRatio) {
        val newW = (src.height * dstRatio).toInt().coerceIn(1, src.width)
        val x = (src.width - newW) / 2
        Rect(x, 0, x + newW, src.height)
    } else {
        val newH = (src.width / dstRatio).toInt().coerceIn(1, src.height)
        val y = (src.height - newH) / 2
        Rect(0, y, src.width, y + newH)
    }
    canvas.drawBitmap(src, crop, dst, paint)
}

private fun saveCollagePng(context: Context, uris: List<Uri>, state: VideoEditorStudioState): Pair<Uri, String>? = runCatching {
    if (uris.isEmpty()) return null
    val w = 1080; val h = 1080
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(android.graphics.Color.parseColor("#060B32"))
    val cells = when (uris.size.coerceAtMost(4)) {
        1 -> listOf(Rect(24, 24, w - 24, h - 24))
        2 -> listOf(Rect(24, 24, w / 2 - 12, h - 24), Rect(w / 2 + 12, 24, w - 24, h - 24))
        3 -> listOf(Rect(24, 24, w - 24, h / 2 - 12), Rect(24, h / 2 + 12, w / 2 - 12, h - 24), Rect(w / 2 + 12, h / 2 + 12, w - 24, h - 24))
        else -> listOf(
            Rect(24, 24, w / 2 - 12, h / 2 - 12), Rect(w / 2 + 12, 24, w - 24, h / 2 - 12),
            Rect(24, h / 2 + 12, w / 2 - 12, h - 24), Rect(w / 2 + 12, h / 2 + 12, w - 24, h - 24)
        )
    }
    val matrix = ColorMatrix(
        VideoEditorCatalogs.buildColorMatrixValues(
            state.photoBrightness, state.photoContrast, state.photoSaturation, state.photoWarmth, state.activeFilter
        )
    )
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(matrix)
    }
    var drawnCount = 0
    cells.forEachIndexed { i, rect ->
        decodeSampledBitmap(context, uris[i], rect.width(), rect.height())?.let { src ->
            drawCenterCropped(canvas, src, rect, paint)
            src.recycle()
            drawnCount++
        }
    }
    if (drawnCount == 0) {
        bmp.recycle()
        return null
    }
    val fileName = "COLLAGE_${System.currentTimeMillis() % 100000}.png"
    val uri = writeBitmapToPictures(context, bmp, fileName)
    bmp.recycle()
    uri?.let { it to fileName }
}.getOrNull()

private fun savePosterPng(
    context: Context,
    title: String,
    subtitle: String,
    bgUri: Uri?,
    state: VideoEditorStudioState,
    customTypeface: Typeface?
): Pair<Uri, String>? = runCatching {
    val w = 1280; val h = 720
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(android.graphics.Color.parseColor("#091347"))
    val matrix = ColorMatrix(
        VideoEditorCatalogs.buildColorMatrixValues(
            state.photoBrightness, state.photoContrast, state.photoSaturation, state.photoWarmth, state.activeFilter
        )
    )
    if (bgUri != null) {
        decodeSampledBitmap(context, bgUri, w, h)?.let { src ->
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = 190
                colorFilter = ColorMatrixColorFilter(matrix)
            }
            drawCenterCropped(canvas, src, Rect(0, 0, w, h), bgPaint)
            src.recycle()
        }
    }
    val overlay = Paint().apply { color = android.graphics.Color.argb(120, 4, 7, 32) }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), overlay)
    val border = Paint().apply { color = android.graphics.Color.parseColor("#22E6FF"); style = Paint.Style.STROKE; strokeWidth = 10f }
    canvas.drawRect(28f, 28f, w - 28f, h - 28f, border)

    val displayTitle = title.ifBlank { "POSTER" }
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 84f
        textAlign = Paint.Align.CENTER
        typeface = customTypeface ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    // Auto-shrink title so it never clips outside the 1280px canvas
    val maxTextW = w - 120f
    while (titlePaint.measureText(displayTitle) > maxTextW && titlePaint.textSize > 28f) {
        titlePaint.textSize -= 4f
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#FFC857")
        textSize = 36f
        textAlign = Paint.Align.CENTER
        typeface = customTypeface ?: Typeface.DEFAULT
    }
    while (subPaint.measureText(subtitle) > maxTextW && subPaint.textSize > 18f) {
        subPaint.textSize -= 2f
    }
    canvas.drawText(displayTitle, w / 2f, h / 2f, titlePaint)
    canvas.drawText(subtitle, w / 2f, h / 2f + 64f, subPaint)

    val fileName = "POSTER_${System.currentTimeMillis() % 100000}.png"
    val uri = writeBitmapToPictures(context, bmp, fileName)
    bmp.recycle()
    uri?.let { it to fileName }
}.getOrNull()

private fun writeBitmapToPictures(context: Context, bmp: Bitmap, fileName: String): Uri? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val cv = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LEMBATA_STUDIO")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: return null
        val ok = runCatching {
            val os = checkNotNull(context.contentResolver.openOutputStream(uri)) { "Output stream null" }
            os.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }.isSuccess
        if (!ok) {
            runCatching { context.contentResolver.delete(uri, null, null) }
            return null
        }
        cv.clear()
        cv.put(MediaStore.Images.Media.IS_PENDING, 0)
        context.contentResolver.update(uri, cv, null, null)
        return uri
    } else {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "LEMBATA_STUDIO")
        if (!dir.exists() && !dir.mkdirs()) return null
        val file = File(dir, fileName)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file)
    }
}
