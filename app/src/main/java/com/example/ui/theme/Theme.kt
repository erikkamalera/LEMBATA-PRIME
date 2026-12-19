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
    DARK("Mode Gelap", "Dark Mode"),
    LIGHT("Mode Terang", "Light Mode"),
    SYSTEM("Ikuti Sistem", "System Default")
}

enum class AppAccent(val label: String, val primaryDark: Color, val primaryLight: Color, val containerDark: Color) {
    ROYAL_GOLD("Royal Gold", RoyalGold, LightGold, GoldTint),
    ELECTRIC_BLUE("Electric Blue", ElectricBlue, Color(0xFF0284C7), ElectricBlueTint),
    EMERALD("Emerald Green", EmeraldGreen, Color(0xFF059669), EmeraldTint),
    CHAMPAGNE("Champagne", ChampagneGold, Color(0xFF8C6B14), Color(0x22F3D98B))
}

data class LembataExtendedColors(
    val borderSubtle: Color,
    val goldAccent: Color,
    val champagne: Color,
    val obsidian: Color,
    val emerald: Color,
    val electricBlue: Color,
    val isDark: Boolean
)

val LocalLembataColors = staticCompositionLocalOf {
    LembataExtendedColors(
        borderSubtle = NavyBorder,
        goldAccent = RoyalGold,
        champagne = ChampagneGold,
        obsidian = ObsidianBlack,
        emerald = EmeraldGreen,
        electricBlue = ElectricBlue,
        isDark = true
    )
}

private fun darkPalette(accent: AppAccent): ColorScheme = darkColorScheme(
    primary = accent.primaryDark,
    onPrimary = ObsidianBlack,
    primaryContainer = accent.containerDark,
    onPrimaryContainer = ChampagneGold,
    secondary = ElectricBlue,
    onSecondary = ObsidianBlack,
    secondaryContainer = ElectricBlueTint,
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
    surfaceContainerLow = Color(0xFF0A1424),
    surfaceContainer = DeepNavy,
    surfaceContainerHigh = NavySurface,
    surfaceContainerHighest = NavyElevated,
    outline = NavyBorder,
    outlineVariant = Color(0xFF1A2D47),
    error = CrimsonAlert,
    onError = Color.White
)

private fun lightPalette(accent: AppAccent): ColorScheme = lightColorScheme(
    primary = accent.primaryLight,
    onPrimary = Color.White,
    primaryContainer = LightGoldContainer,
    onPrimaryContainer = LightInk,
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    background = PearlWhite,
    onBackground = LightInk,
    surface = IvorySurface,
    onSurface = LightInk,
    surfaceVariant = IvoryElevated,
    onSurfaceVariant = LightInkMuted,
    surfaceContainerLowest = IvorySurface,
    surfaceContainerLow = PearlWhite,
    surfaceContainer = IvoryElevated,
    surfaceContainerHigh = Color(0xFFE4E9F2),
    surfaceContainerHighest = Color(0xFFD9E0EC),
    outline = LightBorder,
    outlineVariant = Color(0xFFE6EAF2),
    error = CrimsonAlert,
    onError = Color.White
)

val LembataShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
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
        champagne = if (isDark) ChampagneGold else LightInk,
        obsidian = if (isDark) ObsidianBlack else PearlWhite,
        emerald = EmeraldGreen,
        electricBlue = ElectricBlue,
        isDark = isDark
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
