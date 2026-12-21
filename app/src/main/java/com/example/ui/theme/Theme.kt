package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BlueprintLightColorScheme = lightColorScheme(
    primary = BlueprintColors.InkCharcoal,
    onPrimary = BlueprintColors.PaperCream,
    primaryContainer = BlueprintColors.SlateTerrain,
    onPrimaryContainer = Color.White,
    secondary = BlueprintColors.BoulderAmber,
    onSecondary = BlueprintColors.InkCharcoal,
    secondaryContainer = BlueprintColors.BoulderAmberBright,
    onSecondaryContainer = BlueprintColors.InkCharcoal,
    tertiary = BlueprintColors.TargetCoral,
    onTertiary = Color.White,
    background = BlueprintColors.PaperCream,
    onBackground = BlueprintColors.InkCharcoal,
    surface = BlueprintColors.PaperSurface,
    onSurface = BlueprintColors.InkCharcoal,
    surfaceVariant = BlueprintColors.GridMinor,
    onSurfaceVariant = BlueprintColors.InkMuted,
    outline = BlueprintColors.InkCharcoal,
    outlineVariant = BlueprintColors.GridMajor
)

@Composable
fun EraseToAimTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BlueprintLightColorScheme,
        typography = Typography,
        content = content
    )
}
