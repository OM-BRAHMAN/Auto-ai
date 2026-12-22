package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ClaudeLightColorScheme = lightColorScheme(
    primary = ClaudeTerracotta,
    onPrimary = OnCyanDark,
    primaryContainer = ClaudeTerracottaSoft,
    onPrimaryContainer = ClaudeTerracottaDeep,
    secondary = ClaudeInk,
    onSecondary = ClaudePureWhite,
    secondaryContainer = ClaudeWarmSurface,
    onSecondaryContainer = ClaudeInk,
    tertiary = NeuralIndigo,
    onTertiary = ClaudePureWhite,
    tertiaryContainer = IndigoContainer,
    onTertiaryContainer = ClaudeInk,
    background = ClaudeCream,
    onBackground = ClaudeInk,
    surface = ClaudePureWhite,
    onSurface = ClaudeInk,
    surfaceVariant = ClaudeWarmSurface,
    onSurfaceVariant = ClaudeStone,
    surfaceContainerLowest = ClaudePureWhite,
    surfaceContainerLow = ClaudeCream,
    surfaceContainer = ClaudeWarmSurface,
    surfaceContainerHigh = ClaudeElevatedWarm,
    surfaceContainerHighest = ClaudeHairline,
    outline = ClaudeHairline,
    outlineVariant = ClaudeHairline,
    error = StatusCrimson,
    onError = ClaudePureWhite
)

val OmShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OmVideoManagerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ClaudeLightColorScheme,
        typography = AppTypography,
        shapes = OmShapes,
        content = content
    )
}
