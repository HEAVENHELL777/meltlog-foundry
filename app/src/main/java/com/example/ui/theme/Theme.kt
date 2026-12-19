package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ForgeOrange,
    onPrimary = OnForgeOrange,
    primaryContainer = ForgeOrangeContainer,
    onPrimaryContainer = OnForgeOrangeContainer,
    secondary = CrucibleSlate,
    onSecondary = OnCrucibleSlate,
    secondaryContainer = CrucibleSlateContainer,
    onSecondaryContainer = OnCrucibleSlateContainer,
    tertiary = AlloyAmber,
    onTertiary = OnAlloyAmber,
    tertiaryContainer = AlloyAmberContainer,
    onTertiaryContainer = OnAlloyAmberContainer,
    background = SteelLightBg,
    onBackground = SteelLightOnBg,
    surface = SteelLightSurface,
    onSurface = SteelLightOnBg,
    surfaceVariant = SteelLightSurfaceVariant,
    onSurfaceVariant = SteelLightOnSurfaceMuted,
    surfaceContainerLowest = SteelLightSurface,
    surfaceContainerLow = SteelLightBg,
    surfaceContainer = SteelLightSurfaceVariant,
    surfaceContainerHigh = SteelLightSurfaceHigh,
    surfaceContainerHighest = SteelLightOutline,
    outline = SteelLightOutlineStrong,
    outlineVariant = SteelLightOutline,
    error = StatusCritical,
    errorContainer = StatusCriticalContainerLight,
    onErrorContainer = StatusCritical,
)

private val DarkColorScheme = darkColorScheme(
    primary = ForgeOrangeDark,
    onPrimary = OnForgeOrangeDark,
    primaryContainer = ForgeOrangeContainerDark,
    onPrimaryContainer = OnForgeOrangeContainerDark,
    secondary = CrucibleSlateDark,
    onSecondary = OnCrucibleSlateDark,
    secondaryContainer = CrucibleSlateContainerDark,
    onSecondaryContainer = OnCrucibleSlateContainerDark,
    tertiary = AlloyAmberDark,
    onTertiary = OnAlloyAmberDark,
    tertiaryContainer = AlloyAmberContainerDark,
    onTertiaryContainer = OnAlloyAmberContainerDark,
    background = SteelDarkBg,
    onBackground = SteelDarkOnBg,
    surface = SteelDarkSurface,
    onSurface = SteelDarkOnBg,
    surfaceVariant = SteelDarkSurfaceVariant,
    onSurfaceVariant = SteelDarkOnSurfaceMuted,
    surfaceContainerLowest = SteelDarkBg,
    surfaceContainerLow = SteelDarkSurface,
    surfaceContainer = SteelDarkSurfaceVariant,
    surfaceContainerHigh = SteelDarkSurfaceHigh,
    surfaceContainerHighest = SteelDarkOutlineStrong,
    outline = SteelDarkOutlineStrong,
    outlineVariant = SteelDarkOutline,
    error = StatusCritical,
    errorContainer = StatusCriticalContainerDark,
    onErrorContainer = SteelDarkOnBg,
)

val MeltLogShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun MeltLogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = MeltLogShapes,
        content = content,
    )
}
