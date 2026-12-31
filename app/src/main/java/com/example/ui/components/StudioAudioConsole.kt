package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.AudioGenres
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Palette closely matched to reference 3.jpg (Brushed Plum-Charcoal, Neon Cyan, Rainbow Spectrum)
private val DeckOuter = Color(0xFF1A161F)
private val DeckTop = Color(0xFF2B2231)
private val DeckMid = Color(0xFF1D1722)
private val DeckBottom = Color(0xFF120F16)
private val DeckRim = Color(0xFF4B4254)
private val NeonCyan = Color(0xFF00E5FF)
private val NeonGreen = Color(0xFF00FF44)
private val NeonYellow = Color(0xFFFFD600)
private val NeonRed = Color(0xFFFF2436)
private val NeonMagenta = Color(0xFFFF2BD6)
private val RainbowSweep = listOf(
    Color(0xFFFF2E4C),
    Color(0xFFFF9100),
    Color(0xFFFFEA00),
    Color(0xFF00E676),
    Color(0xFF00E5FF),
    Color(0xFF2979FF),
    Color(0xFFD500F9),
    Color(0xFFFF2E4C)
)

/**
 * Pro Studio Equalizer & DJ Console modeled faithfully after attachment 3.jpg:
 * - Symmetrical neon rainbow dot-pixel waveform spectrum window
 * - Dual chunky 2-column stereo LED VU blocks (green / yellow / red)
 * - 5 brushed-chrome vertical EQ faders with glowing electric cyan tracks
 * - Brushed transport strip (Prev / glowing cyan Play / Pause / Stop / Next)
 * - Dual large rainbow-halo rotary dials (BASS & EFFECT/Loudness)
 * - 4 mini brushed-silver rotary knobs (3D, VOL, SPEED, PITCH)
 * - Stacked tactile preset buttons (NORMAL, HIP-HOP, JAZZ) + full scrollable genre bar
 */
@Composable
fun StudioAudioConsole(
    modifier: Modifier = Modifier,
    title: String = "LEMBATA STUDIO EQ",
    subtitle: String = "Active Audio DSP",
    isPlaying: Boolean,
    eqEnabled: Boolean,
    activeGenre: String,
    bandFactors: List<Float>,      // 5 bands, -1f..1f
    bassBoost: Int,                // 0..1000
    virtualizer: Int,              // 0..1000
    loudnessGain: Int,             // 0..1000 mB
    volume: Float,                 // 0f..1f
    speed: Float = 1.0f,           // 0.5f..2.5f
    pitch: Float = 1.0f,           // 0.6f..1.5f
    showTransport: Boolean = true,
    onToggleEq: (Boolean) -> Unit,
    onSelectGenre: (String) -> Unit,
    onChangeBand: (Int, Float) -> Unit,
    onChangeBass: (Int) -> Unit,
    onChangeVirtualizer: (Int) -> Unit,
    onChangeLoudness: (Int) -> Unit,
    onChangeVolume: (Float) -> Unit,
    onChangeSpeed: (Float) -> Unit = {},
    onChangePitch: (Float) -> Unit = {},
    onPlayPause: () -> Unit = {},
    onPrev: () -> Unit = {},
    onNext: () -> Unit = {},
    onRewind: () -> Unit = {},
    onForward: () -> Unit = {}
) {
    val safeBands = List(5) { idx -> bandFactors.getOrElse(idx) { 0f }.coerceIn(-1f, 1f) }
    val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6k", "14k")

    val inf = rememberInfiniteTransition(label = "studio3_viz")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "viz_phase"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(Brush.verticalGradient(listOf(DeckOuter, DeckTop, DeckMid, DeckBottom)))
            .border(
                width = 2.dp,
                brush = Brush.verticalGradient(listOf(Color(0xFF5D5368), DeckRim, Color(0xFF211C26))),
                shape = RoundedCornerShape(32.dp)
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ─── 1. FULL-WIDTH MIRRORED RAINBOW DOT-PIXEL SPECTRUM WINDOW ───
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF050408))
                .border(1.5.dp, Color(0xFF3E3647), RoundedCornerShape(18.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            MirroredRainbowWaveform(
                phase = phase,
                isPlaying = isPlaying,
                eqEnabled = eqEnabled,
                bandFactors = safeBands,
                bassBoost = bassBoost,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle power/preset badge overlay
            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (eqEnabled) NeonCyan.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
                        .border(1.dp, if (eqEnabled) NeonCyan else Color(0xFF5A5266), RoundedCornerShape(6.dp))
                        .clickable { onToggleEq(!eqEnabled) }
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .testTag("studio_eq_power_badge")
                ) {
                    Text(
                        text = if (eqEnabled) "EQ ON" else "BYPASS",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (eqEnabled) NeonCyan else Color(0xFFCBD5E1)
                    )
                }
                Text(
                    text = activeGenre.uppercase(),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.85f),
                    letterSpacing = 0.8.sp
                )
            }
        }

        // ─── 2. UPPER-MIDDLE DECK: Chunky Stereo VU Blocks + 5 Cyan-Track Chrome Faders ───
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChunkyStereoVuBlock(
                level = if (isPlaying) (0.62f + 0.32f * abs(sin(phase * 1.4f))).coerceIn(0.2f, 1f) else 0.55f,
                modifier = Modifier.width(56.dp).fillMaxHeight().padding(vertical = 8.dp)
            )

            Row(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                safeBands.forEachIndexed { idx, factor ->
                    CyanChromeVerticalFader(
                        label = bandLabels[idx],
                        value = factor,
                        enabled = eqEnabled,
                        onValueChange = { onChangeBand(idx, it) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }

            ChunkyStereoVuBlock(
                level = if (isPlaying) (0.58f + 0.35f * abs(cos(phase * 1.7f))).coerceIn(0.2f, 1f) else 0.52f,
                modifier = Modifier.width(56.dp).fillMaxHeight().padding(vertical = 8.dp)
            )
        }

        // ─── 3. CENTER TRANSPORT BAR (Glowing Cyan Play Button!) ───
        if (showTransport) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 18.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1A1620))
                    .border(1.dp, Color(0xFF42394D), RoundedCornerShape(10.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioTransportBtn(onClick = onPrev, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = Color(0xFFD1D5DB), modifier = Modifier.size(20.dp))
                }
                StudioTransportDivider()
                // Highlighted electric-cyan Play key matching 3.jpg
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .background(
                            if (!isPlaying) Brush.verticalGradient(listOf(Color(0xFF3EF0FF), Color(0xFF00B8D4)))
                            else Brush.verticalGradient(listOf(Color(0xFF00B8D4).copy(alpha = 0.72f), Color(0xFF006E80)))
                        )
                        .clickable(onClick = onPlayPause)
                        .testTag("studio_play_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        tint = Color(0xFF061318),
                        modifier = Modifier.size(24.dp)
                    )
                }
                StudioTransportDivider()
                StudioTransportBtn(onClick = onPlayPause, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Pause, contentDescription = "Pause", tint = if (isPlaying) NeonCyan else Color(0xFFD1D5DB), modifier = Modifier.size(20.dp))
                }
                StudioTransportDivider()
                StudioTransportBtn(onClick = { onToggleEq(false); onRewind() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Stop, contentDescription = "Bypass dan mundur", tint = Color(0xFFD1D5DB), modifier = Modifier.size(18.dp))
                }
                StudioTransportDivider()
                StudioTransportBtn(onClick = onNext, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color(0xFFD1D5DB), modifier = Modifier.size(20.dp))
                }
            }
        }

        // ─── 4. LOWER DECK (Large Rainbow Dial • 2×2 Chrome Knobs • Preset Stack • Large Rainbow Dial) ───
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Large Rainbow Halo Dial: BASS
            RainbowHaloDial(
                label = "BASS",
                valueText = "${bassBoost / 10}%",
                value = bassBoost / 1000f,
                dialSize = 82.dp,
                onValueChange = { onChangeBass((it * 1000).toInt()) }
            )

            // Center-Left 2×2 Brushed Chrome Mini Knobs
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniChromeKnob(
                        label = "3D",
                        value = virtualizer / 1000f,
                        ringColor = NeonCyan,
                        onValueChange = { onChangeVirtualizer((it * 1000).toInt()) }
                    )
                    MiniChromeKnob(
                        label = "VOL",
                        value = volume.coerceIn(0f, 1f),
                        ringColor = Color(0xFFFF9100),
                        onValueChange = onChangeVolume
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniChromeKnob(
                        label = "SPD",
                        value = ((speed - 0.5f) / 1.5f).coerceIn(0f, 1f),
                        ringColor = NeonYellow,
                        onValueChange = { onChangeSpeed(0.5f + it * 1.5f) }
                    )
                    MiniChromeKnob(
                        label = "PTC",
                        value = ((pitch - 0.6f) / 0.9f).coerceIn(0f, 1f),
                        ringColor = NeonMagenta,
                        onValueChange = { onChangePitch(0.6f + it * 0.9f) }
                    )
                }
            }

            // Center-Right Stacked Tactile Preset Buttons (NORMAL / HIP-HOP / JAZZ matching 3.jpg)
            Column(
                modifier = Modifier.width(66.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                listOf("Normal" to "NORMAL", "Hip-Hop" to "HIP-HOP", "Jazz" to "JAZZ").forEach { (presetKey, label) ->
                    val active = activeGenre.equals(presetKey, ignoreCase = true) && eqEnabled
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (active) Brush.verticalGradient(listOf(Color(0xFF00E5FF), Color(0xFF0097A7)))
                                else Brush.verticalGradient(listOf(Color(0xFF474150), Color(0xFF28242E)))
                            )
                            .border(1.dp, if (active) Color(0xFFB2EBF2) else Color(0xFF6B6275), RoundedCornerShape(6.dp))
                            .clickable { onSelectGenre(presetKey) }
                            .testTag("studio_stack_${presetKey.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (active) Color(0xFF061318) else Color(0xFFE5E7EB),
                            maxLines = 1
                        )
                    }
                }
            }

            // Right Large Rainbow Halo Dial: EFFECT / Loudness
            RainbowHaloDial(
                label = "EFFECT",
                valueText = "${loudnessGain / 10}%",
                value = loudnessGain / 1000f,
                dialSize = 82.dp,
                onValueChange = { onChangeLoudness((it * 1000).toInt()) }
            )
        }

        // Scrollable strip for ALL 13 real music genres
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(AudioGenres.ALL, key = { it.name }) { g ->
                val selected = activeGenre.equals(g.name, ignoreCase = true) && eqEnabled
                Surface(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, if (selected) NeonCyan else DeckRim, RoundedCornerShape(8.dp))
                        .clickable { onSelectGenre(g.name) },
                    color = if (selected) NeonCyan.copy(alpha = 0.20f) else Color(0xFF19151E)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            g.name,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) NeonCyan else Color(0xFFCBD5E1),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Subtle Footer Readout
        Text(
            text = "$title • $subtitle • SPD ${String.format(java.util.Locale.US, "%.2f", speed)}x • PITCH ${String.format(java.util.Locale.US, "%.2f", pitch)}",
            fontSize = 9.5.sp,
            color = Color(0xFFA79EB3),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun StudioTransportDivider() {
    Box(modifier = Modifier.width(1.dp).height(28.dp).background(Color(0xFF3E354A)))
}

@Composable
private fun StudioTransportBtn(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun MirroredRainbowWaveform(
    phase: Float,
    isPlaying: Boolean,
    eqEnabled: Boolean,
    bandFactors: List<Float>,
    bassBoost: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val barCount = 38
        val gap = 2.dp.toPx()
        val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
        val midY = size.height / 2f
        val halfRows = 9
        val rowGap = 2.dp.toPx()
        val segH = ((midY - rowGap * halfRows) / halfRows).coerceAtLeast(2f)

        for (i in 0 until barCount) {
            val t = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            // Exact 3.jpg rainbow sweep: yellow -> lime -> green -> cyan -> blue -> violet -> hot magenta
            val hue = (48f + t * 282f) % 360f
            val baseColor = Color.hsv(hue, 0.95f, 1f)

            val bandIdx = (t * 4.99f).toInt().coerceIn(0, 4)
            val eqLift = if (eqEnabled) (bandFactors[bandIdx] + 1f) * 0.25f else 0.18f
            val bassLift = if (eqEnabled && i < 10) (bassBoost / 1000f) * 0.20f else 0f
            val envelope = 0.55f + 0.45f * abs(sin(t * PI.toFloat() * 2.2f))
            val wave = if (isPlaying) {
                0.35f * abs(sin(phase * 1.5f + i * 0.42f)) + 0.22f * abs(cos(phase * 2.3f - i * 0.28f))
            } else {
                0.18f * abs(sin(i * 0.55f))
            }
            val amp = ((eqLift + bassLift + wave) * envelope).coerceIn(0.18f, 1f)
            val litRows = (amp * halfRows).toInt().coerceIn(2, halfRows)
            val x = i * (barW + gap)

            // Draw bright core line at midY
            drawRoundRect(
                color = Color.White.copy(alpha = 0.72f),
                topLeft = Offset(x, midY - 1.dp.toPx()),
                size = Size(barW, 2.dp.toPx()),
                cornerRadius = CornerRadius(2f, 2f)
            )
            // Mirrored dot-pixel segments above & below center
            for (r in 1..litRows) {
                val alpha = (1f - (r.toFloat() / (halfRows + 2)) * 0.45f)
                val segColor = if (r <= 2) baseColor.copy(alpha = 0.98f) else baseColor.copy(alpha = alpha)
                val yUp = midY - r * (segH + rowGap)
                val yDown = midY + (r - 1) * (segH + rowGap) + rowGap
                drawRoundRect(
                    color = segColor,
                    topLeft = Offset(x, yUp),
                    size = Size(barW, segH),
                    cornerRadius = CornerRadius(1.5f, 1.5f)
                )
                drawRoundRect(
                    color = segColor,
                    topLeft = Offset(x, yDown),
                    size = Size(barW, segH),
                    cornerRadius = CornerRadius(1.5f, 1.5f)
                )
            }
        }
    }
}

@Composable
private fun ChunkyStereoVuBlock(level: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cols = 2
        val rows = 6
        val gapX = 4.dp.toPx()
        val gapY = 4.dp.toPx()
        val cellW = ((size.width - gapX * (cols - 1)) / cols).coerceAtLeast(4f)
        val cellH = ((size.height - gapY * (rows - 1)) / rows).coerceAtLeast(4f)

        for (c in 0 until cols) {
            val colLevel = (level + if (c == 0) 0.05f else -0.05f).coerceIn(0.18f, 1f)
            val litRows = (colLevel * rows).toInt().coerceIn(2, rows)
            for (r in 0 until rows) {
                val fromBottom = r
                val color = when {
                    fromBottom >= 4 -> NeonRed
                    fromBottom >= 2 -> NeonYellow
                    else -> NeonGreen
                }
                val isLit = fromBottom < litRows
                val x = c * (cellW + gapX)
                val y = size.height - (r + 1) * cellH - r * gapY
                drawRoundRect(
                    color = if (isLit) color else Color(0xFF28222F),
                    topLeft = Offset(x, y),
                    size = Size(cellW, cellH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun CyanChromeVerticalFader(
    label: String,
    value: Float, // -1f..1f
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val norm = ((value + 1f) / 2f).coerceIn(0f, 1f)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "${if (value > 0f) "+" else ""}${(value * 12).toInt()}",
            fontSize = 8.5.sp,
            color = if (enabled) NeonCyan else Color(0xFF6E667A),
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .width(44.dp)
                .padding(vertical = 2.dp)
                .pointerInput(enabled) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val newNorm = (1f - change.position.y / h).coerceIn(0f, 1f)
                        onValueChange(newNorm * 2f - 1f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackW = 14.dp.toPx()
                val trackX = (size.width - trackW) / 2f
                // Dark slot background
                drawRoundRect(
                    color = Color(0xFF0A090D),
                    topLeft = Offset(trackX, 4.dp.toPx()),
                    size = Size(trackW, size.height - 8.dp.toPx()),
                    cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                )
                // Glowing electric cyan fill track underneath cap (signature 3.jpg look!)
                val capH = 22.dp.toPx()
                val capW = 30.dp.toPx()
                val capY = ((1f - norm) * (size.height - capH)).coerceIn(0f, size.height - capH)
                val fillTop = capY + capH / 2f
                val fillH = (size.height - 4.dp.toPx() - fillTop).coerceAtLeast(0f)
                if (fillH > 0f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            if (enabled) listOf(NeonCyan, Color(0xFF00A8C6))
                            else listOf(Color(0xFF474152), Color(0xFF2D2834))
                        ),
                        topLeft = Offset(trackX + 2.dp.toPx(), fillTop),
                        size = Size(trackW - 4.dp.toPx(), fillH),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                }

                // Brushed chrome horizontal fader cap
                val capX = (size.width - capW) / 2f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFF3F4F6), Color(0xFF9CA3AF), Color(0xFF1F242D), Color(0xFFE5E7EB))
                    ),
                    topLeft = Offset(capX, capY),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                drawLine(
                    color = if (enabled) Color(0xFF111318) else Color(0xFF4B5563),
                    start = Offset(capX + 3.dp.toPx(), capY + capH / 2f),
                    end = Offset(capX + capW - 3.dp.toPx(), capY + capH / 2f),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Text(
            text = label,
            fontSize = 8.5.sp,
            color = Color(0xFFD5CEDE),
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun RainbowHaloDial(
    label: String,
    valueText: String,
    value: Float, // 0f..1f
    dialSize: Dp = 82.dp,
    onValueChange: (Float) -> Unit
) {
    val clamped = value.coerceIn(0f, 1f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(dialSize)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        onValueChange((clamped - dragAmount / 170f).coerceIn(0f, 1f))
                    }
                }
                .clickable {
                    onValueChange(if (clamped >= 0.95f) 0f else (clamped + 0.25f).coerceAtMost(1f))
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 9.dp.toPx()
                val pad = stroke / 2f + 2.dp.toPx()
                val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                val topLeft = Offset(pad, pad)

                // Dark recess ring
                drawArc(
                    color = Color(0xFF0A080D),
                    startAngle = 125f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke + 3.dp.toPx(), cap = StrokeCap.Round)
                )
                // Full-spectrum glowing rainbow halo (signature 3.jpg corner dials!)
                drawArc(
                    brush = Brush.sweepGradient(RainbowSweep),
                    startAngle = 125f,
                    sweepAngle = (290f * clamped.coerceAtLeast(0.18f)),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
                // Dark brushed metallic dial core
                val center = Offset(size.width / 2f, size.height / 2f)
                val r = (size.minDimension / 2f) - 13.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0xFF3E3846), Color(0xFF0E0C12)), center = center),
                    radius = r,
                    center = center
                )
                drawCircle(
                    color = Color(0xFFD5CEDE),
                    radius = r,
                    center = center,
                    style = Stroke(1.3.dp.toPx())
                )
                // Crisp indicator line
                val rad = ((125f + 290f * clamped) * PI / 180.0)
                drawLine(
                    color = Color.White,
                    start = Offset(center.x + (cos(rad) * r * 0.40f).toFloat(), center.y + (sin(rad) * r * 0.40f).toFloat()),
                    end = Offset(center.x + (cos(rad) * r * 0.80f).toFloat(), center.y + (sin(rad) * r * 0.80f).toFloat()),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Text(label, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, letterSpacing = 0.8.sp)
        Text(valueText, fontSize = 8.5.sp, color = NeonCyan, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MiniChromeKnob(
    label: String,
    value: Float,
    ringColor: Color,
    onValueChange: (Float) -> Unit
) {
    val clamped = value.coerceIn(0f, 1f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        onValueChange((clamped - dragAmount / 150f).coerceIn(0f, 1f))
                    }
                }
                .clickable {
                    onValueChange(if (clamped >= 0.95f) 0f else (clamped + 0.25f).coerceAtMost(1f))
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = 3.dp.toPx()
                val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                drawArc(
                    color = Color(0xFF0A090D),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = ringColor,
                    startAngle = 135f,
                    sweepAngle = (270f * clamped).coerceAtLeast(10f),
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                )
                val center = Offset(size.width / 2f, size.height / 2f)
                val r = (size.minDimension / 2f) - 6.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0xFFF3F4F6), Color(0xFF9CA3AF)), center = center),
                    radius = r,
                    center = center
                )
                val rad = ((135f + 270f * clamped) * PI / 180.0)
                drawCircle(
                    color = Color(0xFF14111A),
                    radius = 2.dp.toPx(),
                    center = Offset(
                        center.x + (cos(rad) * r * 0.6f).toFloat(),
                        center.y + (sin(rad) * r * 0.6f).toFloat()
                    )
                )
            }
        }
        Text(label, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD5CEDE))
    }
}
