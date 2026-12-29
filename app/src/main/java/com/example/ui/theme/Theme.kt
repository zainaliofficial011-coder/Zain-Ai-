package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ZainLightColorScheme = lightColorScheme(
    primary = SapphireCyan,
    onPrimary = OnAccentWhite,
    primaryContainer = SapphireLight,
    onPrimaryContainer = SapphireCyan,
    secondary = ElectricIndigo,
    onSecondary = OnAccentWhite,
    secondaryContainer = IndigoSoft,
    onSecondaryContainer = ElectricIndigo,
    tertiary = AmberSilent,
    onTertiary = OnAccentWhite,
    background = PorcelainBg,
    onBackground = InkPrimary,
    surface = PureWhite,
    onSurface = InkPrimary,
    surfaceVariant = SoftSurface,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = PorcelainBg,
    surfaceContainer = SoftSurface,
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFCBD5E1),
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    error = RoseListening,
    onError = OnAccentWhite
)

private fun Color(value: Long) = androidx.compose.ui.graphics.Color(value)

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
        colorScheme = ZainLightColorScheme,
        typography = AppTypography,
        shapes = ZainShapes,
        content = content
    )
}
