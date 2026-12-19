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
    LIGHT("Biru Laut Cerah", "Bright Ocean"),
    DARK("Samudra Malam", "Deep Ocean"),
    SYSTEM("Ikuti Sistem", "System Default")
}

enum class AppAccent(val label: String, val primaryDark: Color, val primaryLight: Color, val containerDark: Color) {
    ROYAL_GOLD("Biru Laut", RoyalGold, LightGold, GoldTint),
    ELECTRIC_BLUE("Biru Cerah", Color(0xFF00B0FF), OceanSapphire, ElectricBlueTint),
    EMERALD("Zamrud Laut", EmeraldGreen, Color(0xFF00796B), EmeraldTint),
    CHAMPAGNE("Emas Mentari", ChampagneGold, Color(0xFFC27B00), Color(0x28F5B82E))
}

data class LembataExtendedColors(
    val borderSubtle: Color,
    val goldAccent: Color,
    val champagne: Color,
    val obsidian: Color,
    val emerald: Color,
    val electricBlue: Color,
    val onAccent: Color,
    val isDark: Boolean
)

val LocalLembataColors = staticCompositionLocalOf {
    LembataExtendedColors(
        borderSubtle = LightBorder,
        goldAccent = LightGold,
        champagne = ChampagneGold,
        obsidian = PearlWhite,
        emerald = EmeraldGreen,
        electricBlue = OceanSapphire,
        onAccent = Color.White,
        isDark = false
    )
}

private fun darkPalette(accent: AppAccent): ColorScheme = darkColorScheme(
    primary = accent.primaryDark,
    onPrimary = ObsidianBlack,
    primaryContainer = accent.containerDark,
    onPrimaryContainer = SoftWhite,
    secondary = Color(0xFF4FC3F7),
    onSecondary = ObsidianBlack,
    secondaryContainer = Color(0x264FC3F7),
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
    surfaceContainerLow = Color(0xFF0A2237),
    surfaceContainer = DeepNavy,
    surfaceContainerHigh = NavySurface,
    surfaceContainerHighest = NavyElevated,
    outline = NavyBorder,
    outlineVariant = Color(0xFF1A4364),
    error = CrimsonAlert,
    onError = Color.White
)

private fun lightPalette(accent: AppAccent): ColorScheme = lightColorScheme(
    primary = accent.primaryLight,
    onPrimary = Color.White,
    primaryContainer = LightGoldContainer,
    onPrimaryContainer = LightInk,
    secondary = OceanSapphire,
    onSecondary = Color.White,
    secondaryContainer = SapphireContainer,
    onSecondaryContainer = Color(0xFF043456),
    tertiary = Color(0xFF00796B),
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = Color(0xFF064435),
    background = PearlWhite,
    onBackground = LightInk,
    surface = IvorySurface,
    onSurface = LightInk,
    surfaceVariant = IvoryElevated,
    onSurfaceVariant = LightInkMuted,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xF5F6FBFF),
    surfaceContainer = IvoryElevated,
    surfaceContainerHigh = IvoryHigh,
    surfaceContainerHighest = Color(0xFFC7E0F4),
    outline = LightBorder,
    outlineVariant = Color(0xFFD5E6F4),
    error = Color(0xFFC62828),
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
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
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
        champagne = if (isDark) ChampagneGold else Color(0xFFD18A00),
        obsidian = if (isDark) ObsidianBlack else PearlWhite,
        emerald = EmeraldGreen,
        electricBlue = if (isDark) Color(0xFF4FC3F7) else OceanSapphire,
        onAccent = if (isDark) ObsidianBlack else Color.White,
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
