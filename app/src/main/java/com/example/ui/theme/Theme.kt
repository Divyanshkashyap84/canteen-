package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = BurntOrange,
    onPrimary = OnBurntOrange,
    primaryContainer = BurntOrangeSoft,
    onPrimaryContainer = Color(0xFF4D1C05),
    secondary = ForestPrimary,
    onSecondary = PureWhite,
    secondaryContainer = SageAccent,
    onSecondaryContainer = OnForestContainer,
    tertiary = ForestLight,
    onTertiary = PureWhite,
    tertiaryContainer = SageAccent,
    onTertiaryContainer = ForestPrimary,
    background = CreamBackground,
    onBackground = OnCream,
    surface = PureWhite,
    onSurface = OnCream,
    surfaceVariant = CreamSurfaceLow,
    onSurfaceVariant = MutedForestText,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = CreamSurfaceLow,
    surfaceContainer = CreamSurfaceMid,
    surfaceContainerHigh = Color(0xFFE3DDD0),
    surfaceContainerHighest = Color(0xFFDAD3C3),
    outline = CreamOutline,
    outlineVariant = CreamOutlineVariant,
    error = StatusSuspicious,
    onError = PureWhite,
    errorContainer = StatusSuspiciousBg,
    onErrorContainer = Color(0xFF5A0B0B),
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkOrangeAccent,
    onPrimary = Color(0xFF4A1900),
    primaryContainer = Color(0xFF6B2806),
    onPrimaryContainer = BurntOrangeSoft,
    secondary = SageAccent,
    onSecondary = ForestPrimary,
    secondaryContainer = SageDark,
    onSecondaryContainer = SageAccent,
    tertiary = Color(0xFF8FBFA7),
    onTertiary = ForestPrimary,
    tertiaryContainer = Color(0xFF214034),
    onTertiaryContainer = SageAccent,
    background = DarkForestBg,
    onBackground = OnDarkCream,
    surface = DarkForestSurface,
    onSurface = OnDarkCream,
    surfaceVariant = DarkForestContainer,
    onSurfaceVariant = OnDarkSageMuted,
    surfaceContainerLowest = Color(0xFF0A110E),
    surfaceContainerLow = DarkForestSurface,
    surfaceContainer = DarkForestContainer,
    surfaceContainerHigh = DarkForestHigh,
    surfaceContainerHighest = Color(0xFF314B3E),
    outline = DarkForestOutline,
    outlineVariant = Color(0xFF2A3D33),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

val CanteenShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SuSmartCanteenTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = CanteenShapes,
        content = content,
    )
}
