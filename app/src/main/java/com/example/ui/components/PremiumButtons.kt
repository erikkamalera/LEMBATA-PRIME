package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalLembataColors

/**
 * Hierarki tombol ULTRA PREMIUM 2026:
 * - PRIMARY   : dominan, bevel 3D, kilau kaca metalik, bayangan ambient lembut
 * - SECONDARY : kaca tipis transparan dengan bingkai metalik halus
 * - ACTION    : modern berikon simetris dengan depth ringan
 * - DANGER    : tegas, profesional, kilau tepi merah halus tanpa norak
 * - SUCCESS   : bersih, meyakinkan, aksen segar bercahaya lembut
 * - ICON      : presisi simetris, target sentuh minimum 48.dp
 * - DROPDOWN  : elegan dengan rotasi panah halus saat terbuka
 */
enum class PremiumButtonTier {
    PRIMARY,
    SECONDARY,
    ACTION,
    DANGER,
    SUCCESS,
    ICON,
    DROPDOWN
}

/**
 * Modifier 3D glassmorphic mewah yang bisa dipasang pada tombol/Surface/Box apa pun
 * tanpa mengubah warna tema utama maupun warna teks yang sudah ada.
 */
fun Modifier.premiumGlassSurface(
    cornerRadius: Dp = 14.dp,
    accentColor: Color = Color(0xFF1E96FF),
    glowEnabled: Boolean = true,
    pressed: Boolean = false,
    hovered: Boolean = false,
    focused: Boolean = false,
    isDark: Boolean = true
): Modifier = composed {
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.962f
            hovered -> 1.016f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "premium_btn_scale"
    )
    val shadowElev by animateDpAsState(
        targetValue = when {
            pressed -> 2.dp
            hovered || focused -> 12.dp
            glowEnabled -> 8.dp
            else -> 4.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "premium_btn_elev"
    )
    val shape = RoundedCornerShape(cornerRadius)
    val sheenAlpha = when {
        pressed -> 0.10f
        hovered || focused -> 0.28f
        isDark -> 0.22f
        else -> 0.34f
    }
    val rimAlpha = when {
        focused -> 0.90f
        hovered -> 0.72f
        pressed -> 0.42f
        else -> 0.56f
    }

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .shadow(
            elevation = shadowElev,
            shape = shape,
            ambientColor = if (glowEnabled) accentColor.copy(alpha = 0.42f) else Color.Black.copy(alpha = 0.28f),
            spotColor = if (glowEnabled) accentColor.copy(alpha = 0.48f) else Color.Black.copy(alpha = 0.32f)
        )
        .clip(shape)
        .drawWithContent {
            drawContent()
            // Top glass specular sheen (3D convex illusion)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = sheenAlpha),
                        Color.White.copy(alpha = sheenAlpha * 0.22f),
                        Color.Transparent,
                        Color.Black.copy(alpha = if (pressed) 0.20f else 0.12f)
                    )
                )
            )
            // Crisp upper metallic inner highlight line
            val inset = 1.dp.toPx()
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = rimAlpha),
                        Color.Transparent
                    )
                ),
                start = Offset(cornerRadius.toPx() * 0.55f, inset),
                end = Offset(size.width - cornerRadius.toPx() * 0.55f, inset),
                strokeWidth = 1.2.dp.toPx()
            )
            // Subtle bottom inner bevel
            drawLine(
                color = Color.Black.copy(alpha = 0.26f),
                start = Offset(cornerRadius.toPx() * 0.45f, size.height - inset),
                end = Offset(size.width - cornerRadius.toPx() * 0.45f, size.height - inset),
                strokeWidth = 1.dp.toPx()
            )
        }
}

/**
 * Efek interaktif mikro (scale spring + kilau halus) untuk tombol/Surface yang sudah memiliki
 * warna & border sendiri — menjaga 100% warna asli namun terasa 3D eksklusif saat disentuh.
 */
fun Modifier.premiumPressFx(
    interactionSource: MutableInteractionSource,
    shape: Shape = RoundedCornerShape(12.dp),
    accentGlow: Color? = null,
    isDark: Boolean = true
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.96f
            hovered -> 1.015f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "micro_press_scale"
    )
    val rimAlpha = when {
        focused -> 0.85f
        hovered -> 0.62f
        pressed -> 0.26f
        isDark -> 0.42f
        else -> 0.55f
    }
    val glowElev by animateDpAsState(
        targetValue = when {
            pressed -> 1.dp
            hovered || focused -> 10.dp
            accentGlow != null -> 6.dp
            else -> 0.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "micro_press_elev"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .let { m ->
            if (accentGlow != null && glowElev > 0.dp) {
                m.shadow(
                    elevation = glowElev,
                    shape = shape,
                    ambientColor = accentGlow.copy(alpha = 0.36f),
                    spotColor = accentGlow.copy(alpha = 0.42f)
                )
            } else m
        }
        .drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (pressed) 0.06f else if (hovered) 0.20f else 0.13f),
                        Color.Transparent,
                        Color.Black.copy(alpha = if (pressed) 0.18f else 0.08f)
                    )
                )
            )
            if (size.height >= 20.dp.toPx() && size.width >= 28.dp.toPx()) {
                val inset = 0.8.dp.toPx()
                val pad = (size.width * 0.18f).coerceAtMost(18.dp.toPx())
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = rimAlpha),
                            Color.Transparent
                        )
                    ),
                    start = Offset(pad, inset),
                    end = Offset(size.width - pad, inset),
                    strokeWidth = 1.dp.toPx()
                )
            }
            if (focused) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.55f),
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                )
            }
        }
}

@Composable
fun PremiumButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tier: PremiumButtonTier = PremiumButtonTier.PRIMARY,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    accentColor: Color? = null,
    contentColor: Color? = null,
    fontSize: TextUnit = 13.sp,
    cornerRadius: Dp = 14.dp,
    minHeight: Dp = 48.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    testTag: String? = null
) {
    val ext = LocalLembataColors.current
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()

    val baseAccent = when (tier) {
        PremiumButtonTier.PRIMARY -> accentColor ?: cs.primary
        PremiumButtonTier.SECONDARY -> accentColor ?: ext.borderSubtle
        PremiumButtonTier.ACTION -> accentColor ?: ext.electricBlue
        PremiumButtonTier.DANGER -> accentColor ?: cs.error
        PremiumButtonTier.SUCCESS -> accentColor ?: Color(0xFF00C997)
        PremiumButtonTier.ICON -> accentColor ?: ext.borderSubtle
        PremiumButtonTier.DROPDOWN -> accentColor ?: ext.borderSubtle
    }

    val resolvedTextColor = contentColor ?: when (tier) {
        PremiumButtonTier.PRIMARY -> Color.White
        PremiumButtonTier.SECONDARY -> if (ext.isDark) Color.White else cs.onSurface
        PremiumButtonTier.ACTION -> Color.White
        PremiumButtonTier.DANGER -> Color.White
        PremiumButtonTier.SUCCESS -> Color(0xFF041A14)
        PremiumButtonTier.ICON -> Color.White
        PremiumButtonTier.DROPDOWN -> if (ext.isDark) Color.White else cs.onSurface
    }

    val topColor = when (tier) {
        PremiumButtonTier.SECONDARY, PremiumButtonTier.DROPDOWN ->
            if (ext.isDark) Color.White.copy(alpha = if (hovered) 0.14f else 0.09f)
            else Color.White.copy(alpha = 0.94f)
        else -> lerpHighlight(baseAccent, 0.24f)
    }
    val bottomColor = when (tier) {
        PremiumButtonTier.SECONDARY, PremiumButtonTier.DROPDOWN ->
            if (ext.isDark) Color(0xFF0B1442).copy(alpha = 0.85f)
            else Color(0xFFE6EEFF).copy(alpha = 0.92f)
        else -> lerpShade(baseAccent, 0.22f)
    }
    val borderBrush = when (tier) {
        PremiumButtonTier.SECONDARY, PremiumButtonTier.DROPDOWN ->
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (hovered || focused) 0.45f else 0.24f),
                    baseAccent.copy(alpha = 0.48f)
                )
            )
        else -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (hovered || focused) 0.72f else 0.44f),
                baseAccent.copy(alpha = 0.82f)
            )
        )
    }

    val shape = RoundedCornerShape(cornerRadius)
    val effectiveAlpha = if (enabled) 1f else 0.46f

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = minHeight)
            .graphicsLayer { alpha = effectiveAlpha }
            .premiumGlassSurface(
                cornerRadius = cornerRadius,
                accentColor = baseAccent,
                glowEnabled = enabled && tier != PremiumButtonTier.SECONDARY && tier != PremiumButtonTier.DROPDOWN,
                pressed = pressed && enabled,
                hovered = hovered && enabled,
                focused = focused && enabled,
                isDark = ext.isDark
            )
            .background(
                brush = Brush.verticalGradient(listOf(topColor, baseAccent.takeIf { tier != PremiumButtonTier.SECONDARY && tier != PremiumButtonTier.DROPDOWN } ?: bottomColor, bottomColor)),
                shape = shape
            )
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.28f)),
                onClick = onClick
            )
            .let { if (testTag != null) it.testTag(testTag) else it }
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = isLoading,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "premium_btn_loading"
        ) { loading ->
            if (loading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = resolvedTextColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = text,
                        color = resolvedTextColor,
                        fontSize = fontSize,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = resolvedTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = text,
                        color = resolvedTextColor,
                        fontSize = fontSize,
                        fontWeight = if (tier == PremiumButtonTier.PRIMARY || tier == PremiumButtonTier.SUCCESS) FontWeight.Black else FontWeight.Bold,
                        letterSpacing = 0.2.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun PremiumIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    accentColor: Color? = null,
    enabled: Boolean = true,
    isActive: Boolean = false,
    visualSize: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    testTag: String? = null
) {
    val ext = LocalLembataColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val glowCol = accentColor ?: if (isActive) ext.champagne else ext.electricBlue

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = 24.dp, color = glowCol.copy(alpha = 0.35f)),
                onClick = onClick
            )
            .let { if (testTag != null) it.testTag(testTag) else it },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
                .premiumGlassSurface(
                    cornerRadius = visualSize / 2,
                    accentColor = glowCol,
                    glowEnabled = isActive || hovered,
                    pressed = pressed && enabled,
                    hovered = hovered && enabled,
                    focused = focused && enabled,
                    isDark = ext.isDark
                )
                .background(
                    brush = if (isActive) {
                        Brush.verticalGradient(listOf(glowCol.copy(alpha = 0.38f), glowCol.copy(alpha = 0.16f)))
                    } else if (ext.isDark) {
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color(0xFF0A1444).copy(alpha = 0.72f)))
                    } else {
                        Brush.verticalGradient(listOf(Color.White, Color(0xFFE6EEFF)))
                    },
                    shape = CircleShape
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isActive || hovered) 0.65f else 0.28f),
                            glowCol.copy(alpha = if (isActive) 0.75f else 0.22f)
                        )
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun PremiumDropdownButton(
    text: String,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    accentColor: Color? = null,
    contentColor: Color? = null,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val ext = LocalLembataColors.current
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val rot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "dropdown_arrow_rot"
    )
    val accent = accentColor ?: ext.borderSubtle
    val ink = contentColor ?: if (ext.isDark) Color.White else cs.onSurface

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = 48.dp)
            .premiumGlassSurface(
                cornerRadius = 12.dp,
                accentColor = accent,
                glowEnabled = expanded || hovered,
                pressed = pressed && enabled,
                hovered = hovered && enabled,
                focused = focused && enabled,
                isDark = ext.isDark
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = accent.copy(alpha = 0.28f)),
                onClick = onClick
            )
            .let { if (testTag != null) it.testTag(testTag) else it },
        color = if (ext.isDark) Color(0xFF0E184C).copy(alpha = 0.88f) else Color(0xFFF3F6FF),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (expanded) accent else Color.White.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (leadingIcon != null) {
                    Icon(leadingIcon, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    color = ink,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Tutup menu" else "Buka menu",
                tint = ink.copy(alpha = 0.88f),
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = rot }
            )
        }
    }
}

private fun lerpHighlight(color: Color, factor: Float): Color = Color(
    red = (color.red + (1f - color.red) * factor).coerceIn(0f, 1f),
    green = (color.green + (1f - color.green) * factor).coerceIn(0f, 1f),
    blue = (color.blue + (1f - color.blue) * factor).coerceIn(0f, 1f),
    alpha = color.alpha
)

private fun lerpShade(color: Color, factor: Float): Color = Color(
    red = (color.red * (1f - factor)).coerceIn(0f, 1f),
    green = (color.green * (1f - factor)).coerceIn(0f, 1f),
    blue = (color.blue * (1f - factor)).coerceIn(0f, 1f),
    alpha = color.alpha
)
