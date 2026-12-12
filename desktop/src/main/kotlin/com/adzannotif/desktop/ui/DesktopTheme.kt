package com.adzannotif.desktop.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.adzannotif.shared.domain.SharedThemeMode

object DesktopColors {
    // Light Theme (DESIGN.md 2.1)
    val LightPrimary = Color(0xFF006C4C)
    val LightOnPrimary = Color(0xFFFFFFFF)
    val LightPrimaryContainer = Color(0xFFD6F5E8)
    val LightOnPrimaryContainer = Color(0xFF002114)
    val LightSecondary = Color(0xFF7A5900)
    val LightOnSecondary = Color(0xFFFFFFFF)
    val LightSecondaryContainer = Color(0xFFFFE089)
    val LightOnSecondaryContainer = Color(0xFF261900)
    val LightBackground = Color(0xFFF6F9F7)
    val LightOnBackground = Color(0xFF191C1B)
    val LightSurface = Color(0xFFFFFFFF)
    val LightOnSurface = Color(0xFF191C1B)
    val LightSurfaceVariant = Color(0xFFE4ECE7)
    val LightOnSurfaceVariant = Color(0xFF3F4945)
    val LightOutline = Color(0xFFC0C9C3)

    // Dark Theme (DESIGN.md 2.2)
    val DarkPrimary = Color(0xFF88D6B7)
    val DarkOnPrimary = Color(0xFF003829)
    val DarkPrimaryContainer = Color(0xFF00513C)
    val DarkOnPrimaryContainer = Color(0xFFA4F2D2)
    val DarkSecondary = Color(0xFFFAC248)
    val DarkOnSecondary = Color(0xFF402D00)
    val DarkSecondaryContainer = Color(0xFF5C4300)
    val DarkOnSecondaryContainer = Color(0xFFFFE089)
    val DarkBackground = Color(0xFF0F1513)
    val DarkOnBackground = Color(0xFFE1E3DF)
    val DarkSurface = Color(0xFF131B18)
    val DarkOnSurface = Color(0xFFE1E3DF)
    val DarkSurfaceVariant = Color(0xFF22302A)
    val DarkOnSurfaceVariant = Color(0xFFBFC9C3)
    val DarkOutline = Color(0xFF3F4944)

    // Observatory Night Sky Palette (DESIGN.md 6.1)
    val AstroBackgroundDeep = Color(0xFF050A14)
    val AstroBackgroundMid = Color(0xFF0B1525)
    val AstroSurface = Color(0xFF111D30)
    val AstroBorder = Color(0xFF213350)
    val AstroStarWhite = Color(0xFFF0F4FF)
    val AstroMuted = Color(0xFF9BB3D8)
    val AstroMoonGold = Color(0xFFFAC248)
    val AstroSunAmber = Color(0xFFFF9A3C)
    val AstroGoldenHour = Color(0xFFFFB347)
    val AstroBlueHour = Color(0xFF5B8FD4)
    val AstroTwilightCivil = Color(0xFF7CA5E0)
    val AstroTwilightNautical = Color(0xFF3D6B9E)
    val AstroTwilightAstro = Color(0xFF1F3A5C)
    val AstroConstellationLine = Color(0xFF4E74A8)
    val AstroHorizon = Color(0xFF2A4A2A)
}

private val LightColorScheme = lightColorScheme(
    primary = DesktopColors.LightPrimary,
    onPrimary = DesktopColors.LightOnPrimary,
    primaryContainer = DesktopColors.LightPrimaryContainer,
    onPrimaryContainer = DesktopColors.LightOnPrimaryContainer,
    secondary = DesktopColors.LightSecondary,
    onSecondary = DesktopColors.LightOnSecondary,
    secondaryContainer = DesktopColors.LightSecondaryContainer,
    onSecondaryContainer = DesktopColors.LightOnSecondaryContainer,
    background = DesktopColors.LightBackground,
    onBackground = DesktopColors.LightOnBackground,
    surface = DesktopColors.LightSurface,
    onSurface = DesktopColors.LightOnSurface,
    surfaceVariant = DesktopColors.LightSurfaceVariant,
    onSurfaceVariant = DesktopColors.LightOnSurfaceVariant,
    outline = DesktopColors.LightOutline,
)

private val DarkColorScheme = darkColorScheme(
    primary = DesktopColors.DarkPrimary,
    onPrimary = DesktopColors.DarkOnPrimary,
    primaryContainer = DesktopColors.DarkPrimaryContainer,
    onPrimaryContainer = DesktopColors.DarkOnPrimaryContainer,
    secondary = DesktopColors.DarkSecondary,
    onSecondary = DesktopColors.DarkOnSecondary,
    secondaryContainer = DesktopColors.DarkSecondaryContainer,
    onSecondaryContainer = DesktopColors.DarkOnSecondaryContainer,
    background = DesktopColors.DarkBackground,
    onBackground = DesktopColors.DarkOnBackground,
    surface = DesktopColors.DarkSurface,
    onSurface = DesktopColors.DarkOnSurface,
    surfaceVariant = DesktopColors.DarkSurfaceVariant,
    onSurfaceVariant = DesktopColors.DarkOnSurfaceVariant,
    outline = DesktopColors.DarkOutline,
)

private val DesktopTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 52.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp),
)

@Composable
fun AdzanDesktopTheme(
    themeMode: SharedThemeMode,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        SharedThemeMode.SYSTEM -> isSystemInDarkTheme()
        SharedThemeMode.LIGHT -> false
        SharedThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (isDark) DarkColorScheme else LightColorScheme,
        typography = DesktopTypography,
        content = content,
    )
}
