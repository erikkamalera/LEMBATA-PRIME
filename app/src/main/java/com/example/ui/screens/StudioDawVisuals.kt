package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.BiquadFilter
import com.example.media.STUDIO_SAMPLE_RATE
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

private val DawCardBg = Color(0xFF0C121D)
private val DawMuted = Color(0xFF94A3B8)

/**
 * Real-time mathematical EQ frequency response curve (20 Hz .. 20 kHz, log scale).
 * Evaluates the exact same RBJ biquad transfer functions used by the DSP engines.
 */
@Composable
internal fun EqCurveVisualizer(
    title: String,
    accentColor: Color,
    filters: List<BiquadFilter>,
    modifier: Modifier = Modifier,
    minDb: Float = -12f,
    maxDb: Float = 12f
) {
    val sr = STUDIO_SAMPLE_RATE.toDouble()
    val curveDb = remember(filters) {
        val bins = 72
        FloatArray(bins) { idx ->
            val t = idx.toDouble() / (bins - 1)
            val freq = 20.0 * (1000.0).pow(t) // 20 Hz .. 20 kHz log
            var totalDb = 0.0
            for (f in filters) {
                totalDb += f.magnitudeDb(freq, sr)
            }
            totalDb.toFloat().coerceIn(minDb - 2f, maxDb + 2f)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DawCardBg)
            .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                color = accentColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.6.sp
            )
            Text(
                "+${maxDb.toInt()} / 0 / ${minDb.toInt()} dB",
                color = DawMuted.copy(alpha = 0.8f),
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val span = (maxDb - minDb).coerceAtLeast(1f)

                // Vertical log-frequency grid lines: 100, 300, 1k, 3k, 10k
                listOf(100.0, 300.0, 1000.0, 3000.0, 10000.0).forEach { freq ->
                    val frac = (log10(freq / 20.0) / 3.0).toFloat()
                    val x = frac * w
                    drawLine(
                        color = Color.White.copy(alpha = 0.06f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1f
                    )
                }

                // Horizontal dB lines (+6, 0, -6)
                listOf(-6f, 0f, 6f).forEach { db ->
                    val y = h - ((db - minDb) / span) * h
                    drawLine(
                        color = if (db == 0f) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = if (db == 0f) 1.5f else 1f
                    )
                }

                val zeroY = (h - ((0f - minDb) / span) * h).coerceIn(0f, h)
                val linePath = Path()
                val fillPath = Path()
                val step = w / (curveDb.size - 1).coerceAtLeast(1)
                curveDb.forEachIndexed { idx, db ->
                    val x = idx * step
                    val y = (h - ((db - minDb) / span) * h).coerceIn(2f, h - 2f)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, zeroY)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, zeroY)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.28f),
                            accentColor.copy(alpha = 0.04f)
                        )
                    )
                )
                drawPath(
                    path = linePath,
                    color = accentColor,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("20Hz", "100", "300", "1k", "3k", "10k", "20k").forEach { lbl ->
                Text(lbl, color = DawMuted.copy(alpha = 0.72f), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

/**
 * 5-band real energy balance bars (Sub / Low / Mid / High / Air) + Stereo Phase Correlation meter.
 */
@Composable
fun SpectrumAndPhasePanel(
    bandEnergies: List<Float>,
    correlation: Float,
    modifier: Modifier = Modifier
) {
    val labels = listOf("SUB", "LOW", "MID", "HIGH", "AIR")
    val colors = listOf(
        Color(0xFFA97BFF),
        Color(0xFF00B4D8),
        Color(0xFF47D16C),
        Color(0xFFFFC857),
        Color(0xFFFF7A2F)
    )
    val corrSafe = correlation.coerceIn(-1f, 1f)
    val corrColor = when {
        corrSafe >= 0.35f -> Color(0xFF47D16C)
        corrSafe >= 0.0f -> Color(0xFFFFC857)
        else -> Color(0xFFFF595E)
    }
    val corrStatus = when {
        corrSafe >= 0.35f -> "Mono Aman"
        corrSafe >= 0.0f -> "Lebar"
        else -> "Waspada Fase"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DawCardBg)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("SPEKTRUM KESEIMBANGAN 5-BAND", color = Color(0xFF00B4D8), fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
            Text(
                "Korelasi ${String.format(java.util.Locale.US, "%.2f", corrSafe)} • $corrStatus",
                color = corrColor,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(52.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            labels.forEachIndexed { idx, lbl ->
                val value = bandEnergies.getOrElse(idx) { 0f }.coerceIn(0.05f, 1f)
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.White.copy(alpha = 0.05f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(value)
                                .clip(RoundedCornerShape(5.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(colors[idx], colors[idx].copy(alpha = 0.45f))
                                    )
                                )
                        )
                    }
                    Text(
                        lbl,
                        color = DawMuted,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
        }
        // Stereo Phase Correlation Bar (-1 .. 0 .. +1)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("-1", color = Color(0xFFFF595E), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
            Box(modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.08f))) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val mid = size.width * 0.5f
                    val pos = ((corrSafe + 1f) * 0.5f) * size.width
                    drawLine(Color.White.copy(alpha = 0.35f), Offset(mid, 0f), Offset(mid, size.height), strokeWidth = 1.5f)
                    val left = minOf(mid, pos)
                    val width = abs(pos - mid).coerceAtLeast(3f)
                    drawRoundRect(
                        color = corrColor,
                        topLeft = Offset(left, 0f),
                        size = Size(width, size.height),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawCircle(Color.White, radius = 4f, center = Offset(pos, size.height / 2f))
                }
            }
            Text("+1", color = Color(0xFF47D16C), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

/**
 * Horizontal tuning deviation needle (-50 ct .. 0 ct .. +50 ct) for Pitch Correction.
 */
@Composable
fun PitchCentsGauge(
    centsDeviation: Int,
    modifier: Modifier = Modifier
) {
    val clamped = centsDeviation.coerceIn(-50, 50)
    val inTune = abs(clamped) <= 12
    val nearTune = abs(clamped) <= 25
    val indicatorColor = when {
        inTune -> Color(0xFF28D7B4)
        nearTune -> Color(0xFFFFC857)
        else -> Color(0xFFFF6B6B)
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(DawCardBg)
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(7.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val mid = w / 2f
                // Green sweet-spot center zone (-12..+12 ct)
                val zoneW = w * 0.24f
                drawRoundRect(
                    color = Color(0xFF28D7B4).copy(alpha = 0.18f),
                    topLeft = Offset(mid - zoneW / 2f, 2f),
                    size = Size(zoneW, h - 4f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawLine(Color.White.copy(alpha = 0.45f), Offset(mid, 0f), Offset(mid, h), strokeWidth = 1.5f)
                val x = ((clamped + 50f) / 100f) * w
                drawRoundRect(
                    color = indicatorColor,
                    topLeft = Offset((x - 4f).coerceIn(1f, w - 9f), 1f),
                    size = Size(8f, h - 2f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("-50 ct", color = DawMuted.copy(alpha = 0.7f), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
            Text(
                when {
                    inTune -> "Tepat Nada (${if (clamped >= 0) "+" else ""}$clamped ct)"
                    clamped < 0 -> "Terlalu Rendah ($clamped ct)"
                    else -> "Terlalu Tinggi (+$clamped ct)"
                },
                color = indicatorColor,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold
            )
            Text("+50 ct", color = DawMuted.copy(alpha = 0.7f), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

/**
 * Compact segmented horizontal VU / Gain Reduction meter bar.
 */
@Composable
fun StudioLevelBar(
    normalized: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val safe = normalized.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color.White.copy(alpha = 0.08f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(safe)
                .fillMaxHeight()
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
    }
}

/**
 * Small crisp studio badge pill used across DAW consoles.
 */
@Composable
fun DawStatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
