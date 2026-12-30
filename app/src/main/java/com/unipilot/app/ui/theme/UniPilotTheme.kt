package com.unipilot.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object HudColors {
    val Background = Color(0xFF0B0F17)
    val Surface = Color(0xFF121927)
    val SurfaceVariant = Color(0xFF1A2438)
    val Border = Color(0xFF273552)

    val CyanPrimary = Color(0xFF00E5FF)
    val CyanMuted = Color(0xFF083A47)
    val GreenHealthy = Color(0xFF22C55E)
    val GreenContainer = Color(0xFF103824)
    val AmberWarning = Color(0xFFF59E0B)
    val AmberContainer = Color(0xFF3E2A0B)
    val RedCritical = Color(0xFFEF4444)
    val RedContainer = Color(0xFF421419)
    val VioletBoss = Color(0xFFA855F7)
    val VioletContainer = Color(0xFF2F1747)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val UniPilotDarkColorScheme = darkColorScheme(
    primary = HudColors.CyanPrimary,
    onPrimary = Color(0xFF041318),
    primaryContainer = HudColors.CyanMuted,
    onPrimaryContainer = HudColors.CyanPrimary,
    secondary = HudColors.VioletBoss,
    onSecondary = Color.White,
    secondaryContainer = HudColors.VioletContainer,
    onSecondaryContainer = Color(0xFFE9D5FF),
    tertiary = HudColors.GreenHealthy,
    onTertiary = Color(0xFF041B0D),
    tertiaryContainer = HudColors.GreenContainer,
    onTertiaryContainer = HudColors.GreenHealthy,
    background = HudColors.Background,
    onBackground = HudColors.TextPrimary,
    surface = HudColors.Surface,
    onSurface = HudColors.TextPrimary,
    surfaceVariant = HudColors.SurfaceVariant,
    onSurfaceVariant = HudColors.TextSecondary,
    outline = HudColors.Border,
    error = HudColors.RedCritical,
    onError = Color.White,
    errorContainer = HudColors.RedContainer,
    onErrorContainer = Color(0xFFFCA5A5)
)

private val UniPilotTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 48.sp,
        lineHeight = 52.sp,
        letterSpacing = (-0.5).sp
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 36.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 0.6.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp
    )
)

@Composable
fun UniPilotTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = UniPilotDarkColorScheme,
        typography = UniPilotTypography,
        content = content
    )
}
