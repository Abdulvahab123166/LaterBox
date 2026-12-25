package com.abdulvahab.laterbox.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.abdulvahab.laterbox.data.model.ThemeMode

object LaterBoxColors {
    val Accent = Color(0xFFFF4A4A)
    val AccentSoftDark = Color(0xFF2B1719)
    val AccentSoftLight = Color(0xFFFDECEC)

    // True obsidian OLED dark palette
    val DarkBg = Color(0xFF0B0B0F)
    val DarkSurface = Color(0xFF131319)
    val DarkSurfaceRaised = Color(0xFF1C1C25)
    val DarkOutline = Color(0xFF262632)
    val DarkText = Color(0xFFF3F3F7)
    val DarkMuted = Color(0xFF8E8E9E)

    // Crisp airy light palette
    val LightBg = Color(0xFFF8F8FA)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceRaised = Color(0xFFF0F0F5)
    val LightOutline = Color(0xFFE2E2EA)
    val LightText = Color(0xFF121218)
    val LightMuted = Color(0xFF666678)

    val Success = Color(0xFF22C55E)
}

private val DarkColors = darkColorScheme(
    primary = LaterBoxColors.Accent,
    onPrimary = Color.White,
    primaryContainer = LaterBoxColors.AccentSoftDark,
    onPrimaryContainer = Color(0xFFFFB4B4),
    secondary = Color(0xFFCFD1DC),
    background = LaterBoxColors.DarkBg,
    onBackground = LaterBoxColors.DarkText,
    surface = LaterBoxColors.DarkSurface,
    onSurface = LaterBoxColors.DarkText,
    surfaceVariant = LaterBoxColors.DarkSurfaceRaised,
    onSurfaceVariant = LaterBoxColors.DarkMuted,
    outline = LaterBoxColors.DarkOutline
)

private val LightColors = lightColorScheme(
    primary = LaterBoxColors.Accent,
    onPrimary = Color.White,
    primaryContainer = LaterBoxColors.AccentSoftLight,
    onPrimaryContainer = Color(0xFF9E1C1C),
    secondary = Color(0xFF2E303A),
    background = LaterBoxColors.LightBg,
    onBackground = LaterBoxColors.LightText,
    surface = LaterBoxColors.LightSurface,
    onSurface = LaterBoxColors.LightText,
    surfaceVariant = LaterBoxColors.LightSurfaceRaised,
    onSurfaceVariant = LaterBoxColors.LightMuted,
    outline = LaterBoxColors.LightOutline
)

private val LaterBoxTypography = Typography(
    titleLarge = TextStyle(
        fontSize = 21.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp
    )
)

@Composable
fun LaterBoxTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    MaterialTheme(
        colorScheme = if (isDark) DarkColors else LightColors,
        typography = LaterBoxTypography,
        content = content
    )
}
