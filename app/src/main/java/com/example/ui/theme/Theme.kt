package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorJoyLightColorScheme = lightColorScheme(
    primary = LeoOrange,
    onPrimary = WarmCocoa,
    primaryContainer = SunbeamGoldLight,
    onPrimaryContainer = WarmCocoa,
    secondary = ForestLeafGreen,
    onSecondary = WarmCocoa,
    secondaryContainer = MintMeadowLight,
    onSecondaryContainer = ForestCanopyDark,
    tertiary = LavenderDream,
    onTertiary = WarmCocoa,
    tertiaryContainer = LavenderDreamLight,
    onTertiaryContainer = WarmCocoa,
    background = CreamCloud,
    onBackground = WarmCocoa,
    surface = CreamCloud,
    onSurface = WarmCocoa,
    surfaceVariant = SoftParchment,
    onSurfaceVariant = WarmCocoaMuted,
    error = BerryCoral,
    onError = WarmCocoa
)

val ColorJoyShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun ColorJoyTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ColorJoyLightColorScheme,
        typography = ColorJoyTypography,
        shapes = ColorJoyShapes,
        content = content
    )
}
