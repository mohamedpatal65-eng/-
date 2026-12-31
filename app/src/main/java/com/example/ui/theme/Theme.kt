package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = NileNavy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6F2),
    onPrimaryContainer = NileNavyDark,
    secondary = AcademicTeal,
    onSecondary = Color.White,
    secondaryContainer = AcademicTealSoft,
    onSecondaryContainer = Color(0xFF073B3A),
    tertiary = WarmGold,
    onTertiary = Color.White,
    tertiaryContainer = WarmGoldSoft,
    onTertiaryContainer = Color(0xFF5A3706),
    background = ParchmentBackground,
    onBackground = InkDark,
    surface = WarmSurface,
    onSurface = InkDark,
    surfaceVariant = SoftPaperVariant,
    onSurfaceVariant = InkMuted,
    outline = OutlineStone,
    outlineVariant = Color(0xFFE7E2D8),
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorCrimsonSoft,
    onErrorContainer = Color(0xFF5C110A),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF9AC0E8),
    onPrimary = NileNavyDark,
    primaryContainer = Color(0xFF1E3E5E),
    onPrimaryContainer = Color(0xFFDCE9F7),
    secondary = AcademicTealLight,
    onSecondary = Color(0xFF052B2A),
    secondaryContainer = Color(0xFF134B4A),
    onSecondaryContainer = Color(0xFFC5ECEB),
    tertiary = WarmGoldLight,
    onTertiary = Color(0xFF3E2402),
    tertiaryContainer = Color(0xFF5A3B12),
    onTertiaryContainer = Color(0xFFFDE8C7),
    background = NightCanvas,
    onBackground = NightTextPrimary,
    surface = NightSurface,
    onSurface = NightTextPrimary,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightTextSecondary,
    outline = NightOutline,
    outlineVariant = Color(0xFF283A4E),
    error = Color(0xFFF97066),
    onError = Color(0xFF470804),
    errorContainer = Color(0xFF6B1A13),
    onErrorContainer = Color(0xFFFEE4E2),
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun OstazyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
