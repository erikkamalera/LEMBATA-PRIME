package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AppThemeMode(val labelId: String, val labelEn: String) {
    DARK("Neon Royal", "Neon Royal"),
    LIGHT("Ice Sapphire", "Ice Sapphire"),
    SYSTEM("Ikuti Sistem", "System Default")
}

// Keep enum entry names unchanged for DataStore backward compatibility
enum class AppAccent(val label: String, val primaryDark: Color, val primaryLight: Color, val containerDark: Color) {
    ROYAL_GOLD("Electric Sapphire", RoyalGold, LightGold, GoldTint),
    ELECTRIC_BLUE("Neon Cyan", ElectricBlue, OceanSapphire, ElectricBlueTint),
    EMERALD("Magenta Pulse", NeonMagenta, Color(0xFF8A1EDB), Color(0x28D83AFF)),
    CHAMPAGNE("Crimson Glow", CrimsonAlert, Color(0xFFD61A34), Color(0x28FF334B))
}

data class LembataExtendedColors(
    val borderSubtle: Color,
    val goldAccent: Color,
    val champagne: Color,
    val obsidian: Color,
    val emerald: Color,
    val electricBlue: Color,
    val onAccent: Color,
    val isDark: Boolean,
    val neonMagenta: Color = NeonMagenta,
    val neonPurple: Color = NeonPurple,
    val neonPink: Color = NeonPink,
    val neonAmber: Color = NeonAmber,
    val youtubeRed: Color = CrimsonAlert
)

val LocalLembataColors = staticCompositionLocalOf {
    LembataExtendedColors(
        borderSubtle = NavyBorder,
        goldAccent = RoyalGold,
        champagne = ChampagneGold,
        obsidian = ObsidianBlack,
        emerald = EmeraldGreen,
        electricBlue = ElectricBlue,
        onAccent = Color.White,
        isDark = true
    )
}

private fun darkPalette(accent: AppAccent): ColorScheme = darkColorScheme(
    primary = accent.primaryDark,
    onPrimary = Color.White,
    primaryContainer = accent.containerDark,
    onPrimaryContainer = SoftWhite,
    secondary = NeonMagenta,
    onSecondary = Color.White,
    secondaryContainer = Color(0x2C9D2BFF),
    onSecondaryContainer = SoftWhite,
    tertiary = EmeraldGreen,
    onTertiary = ObsidianBlack,
    tertiaryContainer = EmeraldTint,
    onTertiaryContainer = SoftWhite,
    background = ObsidianBlack,
    onBackground = SoftWhite,
    surface = DeepNavy,
    onSurface = SoftWhite,
    surfaceVariant = NavySurface,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = Color(0xFF060B2A),
    surfaceContainer = DeepNavy,
    surfaceContainerHigh = NavySurface,
    surfaceContainerHighest = NavyElevated,
    outline = NavyBorder,
    outlineVariant = Color(0xFF1A296B),
    error = CrimsonAlert,
    onError = Color.White
)

private fun lightPalette(accent: AppAccent): ColorScheme = lightColorScheme(
    primary = accent.primaryLight,
    onPrimary = Color.White,
    primaryContainer = LightGoldContainer,
    onPrimaryContainer = LightInk,
    secondary = Color(0xFF8B2BFF),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE2FF),
    onSecondaryContainer = Color(0xFF28065C),
    tertiary = Color(0xFF0091B8),
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = Color(0xFF003B4D),
    background = PearlWhite,
    onBackground = LightInk,
    surface = IvorySurface,
    onSurface = LightInk,
    surfaceVariant = IvoryElevated,
    onSurfaceVariant = LightInkMuted,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F8FF),
    surfaceContainer = IvoryElevated,
    surfaceContainerHigh = IvoryHigh,
    surfaceContainerHighest = Color(0xFFC8DAFF),
    outline = LightBorder,
    outlineVariant = Color(0xFFD6E2FF),
    error = Color(0xFFD61A34),
    onError = Color.White
)

val LembataShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun LembataPrimeTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    accent: AppAccent = AppAccent.ROYAL_GOLD,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) darkPalette(accent) else lightPalette(accent)
    val extended = LembataExtendedColors(
        borderSubtle = if (isDark) NavyBorder else LightBorder,
        goldAccent = if (isDark) accent.primaryDark else accent.primaryLight,
        champagne = if (isDark) ChampagneGold else Color(0xFF0088C2),
        obsidian = if (isDark) ObsidianBlack else PearlWhite,
        emerald = EmeraldGreen,
        electricBlue = if (isDark) ElectricBlue else OceanSapphire,
        onAccent = if (isDark) Color.White else Color.White,
        isDark = isDark,
        neonMagenta = if (isDark) NeonMagenta else Color(0xFF9E1DF0),
        neonPurple = NeonPurple,
        neonPink = NeonPink,
        neonAmber = NeonAmber,
        youtubeRed = CrimsonAlert
    )
    CompositionLocalProvider(LocalLembataColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LembataTypography,
            shapes = LembataShapes,
            content = content
        )
    }
}
