package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val LightColorScheme = lightColorScheme(
    primary = AtlasIndigo,
    onPrimary = Color.White,
    primaryContainer = AtlasIndigoContainer,
    onPrimaryContainer = AtlasOnIndigoContainer,
    secondary = AtlasBrass,
    onSecondary = Color.White,
    secondaryContainer = AtlasBrassContainer,
    onSecondaryContainer = AtlasOnBrassContainer,
    tertiary = AtlasSage,
    onTertiary = Color.White,
    tertiaryContainer = AtlasSageContainer,
    onTertiaryContainer = AtlasOnSageContainer,
    background = AtlasPaper,
    onBackground = AtlasInk,
    surface = AtlasCardSurface,
    onSurface = AtlasInk,
    surfaceVariant = AtlasSurfaceVariant,
    onSurfaceVariant = AtlasInkMuted,
    surfaceContainerLowest = AtlasCardSurface,
    surfaceContainerLow = AtlasPaper,
    surfaceContainer = AtlasSurfaceVariant,
    surfaceContainerHigh = AtlasSurfaceDim,
    outline = AtlasOutline,
    outlineVariant = AtlasOutlineStrong,
    error = AtlasCoralError,
    onError = Color.White,
    errorContainer = AtlasCoralErrorContainer,
    onErrorContainer = AtlasOnCoralErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = AtlasDarkIndigo,
    onPrimary = Color(0xFF0E2038),
    primaryContainer = AtlasDarkIndigoContainer,
    onPrimaryContainer = Color(0xFFD8E6FA),
    secondary = AtlasDarkBrass,
    onSecondary = Color(0xFF2D2108),
    secondaryContainer = AtlasDarkBrassContainer,
    onSecondaryContainer = Color(0xFFF7E4BC),
    tertiary = AtlasDarkSage,
    onTertiary = Color(0xFF0C2E22),
    tertiaryContainer = AtlasDarkSageContainer,
    onTertiaryContainer = Color(0xFFCDEEE1),
    background = AtlasDarkBackground,
    onBackground = AtlasDarkInk,
    surface = AtlasDarkSurface,
    onSurface = AtlasDarkInk,
    surfaceVariant = AtlasDarkSurfaceVariant,
    onSurfaceVariant = AtlasDarkInkMuted,
    surfaceContainerLowest = Color(0xFF101318),
    surfaceContainerLow = AtlasDarkBackground,
    surfaceContainer = AtlasDarkSurface,
    surfaceContainerHigh = AtlasDarkSurfaceVariant,
    outline = AtlasDarkOutline,
    outlineVariant = Color(0xFF495160),
    error = Color(0xFFF28B82),
    onError = Color(0xFF470D09),
    errorContainer = Color(0xFF5C1E1A),
    onErrorContainer = Color(0xFFFCDAD7)
)

val AtlasShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AtlasPrawaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AtlasShapes,
            content = content
        )
    }
}
