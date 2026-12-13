package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NoStudaDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnCyanDark,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = OnCyanContainerDark,
    secondary = IndigoGlow,
    onSecondary = OnIndigoDark,
    secondaryContainer = IndigoContainerDark,
    onSecondaryContainer = OnIndigoContainerDark,
    tertiary = EmeraldMint,
    onTertiary = OnEmeraldDark,
    tertiaryContainer = EmeraldContainerDark,
    onTertiaryContainer = OnEmeraldContainerDark,
    background = VoidMidnight,
    onBackground = TextPrimaryDark,
    surface = DeepSlate,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = VoidMidnight,
    surfaceContainerLow = DeepSlate,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceBrightDark,
    surfaceContainerHighest = SurfaceHighestDark,
    outline = OutlineSubtleDark,
    outlineVariant = Color(0xFF1F2A47),
    error = RoseAlert,
    onError = Color(0xFF3F0714),
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val NoStudaLightColorScheme = lightColorScheme(
    primary = CyanPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = OnCyanContainerLight,
    secondary = IndigoSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = IndigoContainerLight,
    onSecondaryContainer = OnIndigoContainerLight,
    tertiary = EmeraldTertiaryLight,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainerLight,
    onTertiaryContainer = OnEmeraldContainerLight,
    background = CrispSnow,
    onBackground = TextPrimaryLight,
    surface = PaperWhite,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceLightAlt,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = PaperWhite,
    surfaceContainerLow = CrispSnow,
    surfaceContainer = SurfaceLightAlt,
    surfaceContainerHigh = SurfaceLightHigh,
    surfaceContainerHighest = Color(0xFFD6DFEA),
    outline = OutlineSubtleLight,
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFE11D48),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337)
)

val NoStudaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NoStudaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NoStudaDarkColorScheme else NoStudaLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NoStudaTypography,
        shapes = NoStudaShapes,
        content = content
    )
}
