package com.example.ui.screens.aimusic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import com.example.media.GuitarChordDiagram
import com.example.ui.components.premiumPressFx
import kotlin.math.max

object AiStudioColors {
    val BgTop = Color(0xFF0E1015)
    val BgMid = Color(0xFF0B0C10)
    val BgBottom = Color(0xFF08090C)
    val CardBg = Color(0xFF171922)
    val CardBorder = Color(0xFF282C3A)
    val Cyan = Color(0xFF00E5D4)
    val Magenta = Color(0xFFC084FC)
    val Gold = Color(0xFFF5B942)
    val Green = Color(0xFF1FD18A)
    val Amber = Color(0xFFF59E42)
    val Red = Color(0xFFFF5566)
    val Blue = Color(0xFF38BDF8)
}

@Composable
fun StudioCard(
    accent: Color = AiStudioColors.Cyan,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = AiStudioColors.CardBg,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                Brush.linearGradient(listOf(accent.copy(alpha = 0.55f), AiStudioColors.CardBorder)),
                RoundedCornerShape(18.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
fun StudioSectionHeader(
    title: String,
    subtitle: String? = null,
    accent: Color = AiStudioColors.Cyan,
    badge: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.65f),
                    lineHeight = 14.sp
                )
            }
        }
        if (!badge.isNullOrBlank()) {
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    badge,
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun StudioLabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color = AiStudioColors.Cyan,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontSize = 12.sp, color = Color.White.copy(alpha = 0.84f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(valueText, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f)
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun StudioPillButton(
    text: String,
    selected: Boolean,
    accent: Color = AiStudioColors.Cyan,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        color = Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .premiumPressFx(
                interactionSource = interactionSource,
                shape = RoundedCornerShape(12.dp),
                accentGlow = if (selected) accent else null,
                isDark = true
            )
            .background(
                brush = if (selected) {
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.16f))
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.03f))
                    )
                },
                shape = RoundedCornerShape(12.dp)
            )
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(
                        if (selected) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.24f),
                        if (selected) accent else Color.White.copy(alpha = 0.10f)
                    )
                ),
                RoundedCornerShape(12.dp)
            )
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.80f),
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StudioWaveformCanvas(
    waveform: FloatArray,
    playheadFraction: Float = 0f,
    loopStartFrac: Float = 0f,
    loopEndFrac: Float = 1f,
    showLoopRange: Boolean = false,
    accent: Color = AiStudioColors.Cyan,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(64.dp)
) {
    Canvas(modifier = modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF0E1016))) {
        val count = max(1, waveform.size)
        val barW = size.width / count
        if (showLoopRange && loopEndFrac > loopStartFrac) {
            val lx = loopStartFrac.coerceIn(0f, 1f) * size.width
            val rx = loopEndFrac.coerceIn(0f, 1f) * size.width
            drawRect(
                color = AiStudioColors.Gold.copy(alpha = 0.16f),
                topLeft = Offset(lx, 0f),
                size = Size((rx - lx).coerceAtLeast(2f), size.height)
            )
        }
        val midY = size.height / 2f
        for (i in 0 until count) {
            val amp = waveform.getOrElse(i) { 0.08f }.coerceIn(0.05f, 1f)
            val h = amp * size.height * 0.84f
            val x = i * barW
            val played = (i.toFloat() / count) <= playheadFraction
            drawRoundRect(
                color = if (played) accent else accent.copy(alpha = 0.35f),
                topLeft = Offset(x + 1f, midY - h / 2f),
                size = Size((barW - 2f).coerceAtLeast(1.5f), h),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
        val px = (playheadFraction.coerceIn(0f, 1f) * size.width)
        drawLine(
            color = Color.White,
            start = Offset(px, 0f),
            end = Offset(px, size.height),
            strokeWidth = 2.5f
        )
    }
}

@Composable
fun StudioSpectrumCanvas(
    bins: FloatArray,
    accent: Color = AiStudioColors.Magenta,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(78.dp)
) {
    Canvas(modifier = modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF0E1016))) {
        val count = max(1, bins.size)
        val gap = 2f
        val barW = ((size.width - gap * count) / count).coerceAtLeast(1f)
        for (i in 0 until count) {
            val v = bins[i].coerceIn(0.04f, 1f)
            val h = v * (size.height - 8f)
            val x = i * (barW + gap) + 1f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(AiStudioColors.Cyan, accent),
                    startY = size.height - h,
                    endY = size.height
                ),
                topLeft = Offset(x, size.height - h - 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }
    }
}

@Composable
fun StudioSpectrogramCanvas(
    frames: List<FloatArray>,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(84.dp)
) {
    Canvas(modifier = modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF0B0C10))) {
        if (frames.isEmpty()) return@Canvas
        val numFrames = frames.size
        val numBands = frames.first().size.coerceAtLeast(1)
        val cellW = size.width / numFrames
        val cellH = size.height / numBands
        for (f in 0 until numFrames) {
            val row = frames[f]
            for (b in 0 until numBands) {
                val energy = row.getOrElse(b) { 0f }.coerceIn(0f, 1f)
                if (energy < 0.06f) continue
                val color = when {
                    energy > 0.78f -> AiStudioColors.Gold.copy(alpha = 0.92f)
                    energy > 0.50f -> AiStudioColors.Magenta.copy(alpha = 0.85f)
                    energy > 0.25f -> AiStudioColors.Cyan.copy(alpha = 0.72f)
                    else -> Color(0xFF1F4BFF).copy(alpha = 0.55f)
                }
                val y = size.height - (b + 1) * cellH
                drawRect(color = color, topLeft = Offset(f * cellW, y), size = Size(cellW + 0.6f, cellH + 0.6f))
            }
        }
    }
}

@Composable
fun GuitarChordCanvas(
    diagram: GuitarChordDiagram,
    accent: Color = AiStudioColors.Cyan,
    modifier: Modifier = Modifier
        .width(120.dp)
        .height(126.dp)
) {
    Canvas(modifier = modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF0F1117)).padding(10.dp)) {
        val strings = 6
        val frets = 5
        val left = 8f
        val top = 16f
        val w = size.width - left * 2
        val h = size.height - top - 8f
        val sGap = w / (strings - 1)
        val fGap = h / frets

        // Nut
        drawLine(Color.White, Offset(left, top), Offset(left + w, top), strokeWidth = 4f)
        for (f in 1..frets) {
            val y = top + f * fGap
            drawLine(Color.White.copy(alpha = 0.35f), Offset(left, y), Offset(left + w, y), strokeWidth = 1.5f)
        }
        for (s in 0 until strings) {
            val x = left + s * sGap
            drawLine(Color.White.copy(alpha = 0.5f), Offset(x, top), Offset(x, top + h), strokeWidth = 1.5f)
            val fret = diagram.frets.getOrElse(s) { -1 }
            if (fret == 0) {
                drawCircle(AiStudioColors.Green, radius = 5f, center = Offset(x, top - 8f), style = Stroke(2f))
            } else if (fret < 0) {
                drawLine(AiStudioColors.Red, Offset(x - 4f, top - 12f), Offset(x + 4f, top - 4f), strokeWidth = 2f)
                drawLine(AiStudioColors.Red, Offset(x + 4f, top - 12f), Offset(x - 4f, top - 4f), strokeWidth = 2f)
            } else if (fret in 1..5) {
                val cy = top + (fret - 0.5f) * fGap
                drawCircle(accent, radius = 6.5f, center = Offset(x, cy))
            }
        }
    }
}

@Composable
fun PianoChordCanvas(
    activePitchClasses: Set<Int>,
    accent: Color = AiStudioColors.Magenta,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(66.dp)
) {
    val whiteNotes = listOf(0, 2, 4, 5, 7, 9, 11)
    val blackAfterWhite = mapOf(0 to 1, 1 to 3, 3 to 6, 4 to 8, 5 to 10)
    Canvas(modifier = modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF0F1117)).padding(4.dp)) {
        val keyW = size.width / whiteNotes.size
        whiteNotes.forEachIndexed { idx, pc ->
            val active = pc in activePitchClasses
            drawRoundRect(
                color = if (active) accent else Color(0xFFF3F6FF),
                topLeft = Offset(idx * keyW + 1f, 0f),
                size = Size(keyW - 2f, size.height),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }
        blackAfterWhite.forEach { (wIdx, pc) ->
            val active = pc in activePitchClasses
            val bx = (wIdx + 1) * keyW - keyW * 0.30f
            drawRoundRect(
                color = if (active) AiStudioColors.Cyan else Color(0xFF101638),
                topLeft = Offset(bx, 0f),
                size = Size(keyW * 0.60f, size.height * 0.62f),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }
    }
}

@Composable
fun StudioInfoBanner(
    text: String,
    accent: Color = AiStudioColors.Amber,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.13f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
    }
}

@Composable
fun MetricChip(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, fontSize = 10.sp, color = Color.White.copy(alpha = 0.62f))
            Spacer(Modifier.height(2.dp))
            Text(value, fontSize = 14.sp, fontWeight = FontWeight.Black, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
