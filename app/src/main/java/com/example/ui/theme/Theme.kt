package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ZainDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = OnNeonDark,
    primaryContainer = CardSlateHigh,
    onPrimaryContainer = NeonCyan,
    secondary = NeonIndigo,
    onSecondary = TextPrimary,
    secondaryContainer = CardSlateHigh,
    onSecondaryContainer = TextPrimary,
    tertiary = NeonAmber,
    onTertiary = OnNeonDark,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = DeepNavy,
    onSurface = TextPrimary,
    surfaceVariant = CardSlate,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = DeepNavy,
    surfaceContainer = CardSlate,
    surfaceContainerHigh = CardSlateHigh,
    surfaceContainerHighest = StrokeSubtle,
    outline = StrokeSubtle,
    outlineVariant = StrokeSubtle,
    error = NeonRose,
    onError = TextPrimary
)

val ZainShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ZainVoiceAITheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ZainDarkColorScheme,
        typography = AppTypography,
        shapes = ZainShapes,
        content = content
    )
}
