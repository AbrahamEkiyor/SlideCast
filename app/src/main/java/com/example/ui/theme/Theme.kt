package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ObsidianColorScheme = darkColorScheme(
    primary = SignalOrange,
    onPrimary = Color.White,
    primaryContainer = SignalOrangeContainer,
    onPrimaryContainer = Color(0xFFFFB599),
    secondary = PhosphorEmerald,
    onSecondary = Color(0xFF042117),
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = Color(0xFF6EE7B7),
    tertiary = AmberSignal,
    onTertiary = Color(0xFF261900),
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = Color(0xFFFCD34D),
    background = ObsidianBg,
    onBackground = SilverText,
    surface = GraphiteSurface,
    onSurface = SilverText,
    surfaceVariant = KeycapSurface,
    onSurfaceVariant = SlateText,
    surfaceContainerHigh = KeycapElevated,
    outline = SteelBorder,
    outlineVariant = Color(0xFF232834),
    error = CrimsonSignal,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = Color(0xFFFCA5A5)
)

private val StudioLightColorScheme = lightColorScheme(
    primary = SignalOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE1D6),
    onPrimaryContainer = Color(0xFF5C1900),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    background = StudioBg,
    onBackground = StudioInk,
    surface = StudioSurface,
    onSurface = StudioInk,
    surfaceVariant = StudioKeycap,
    onSurfaceVariant = StudioMutedInk,
    surfaceContainerHigh = Color(0xFFE0E5EC),
    outline = StudioBorder,
    outlineVariant = Color(0xFFE6EAF0),
    error = Color(0xFFDC2626),
    onError = Color.White
)

val SlideCastShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SlideCastTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ObsidianColorScheme else StudioLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = SlideCastShapes,
        content = content
    )
}
