package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RunFlowDarkColorScheme = darkColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = PrimaryBlueContainer,
    onPrimaryContainer = OnPrimaryBlueContainer,
    secondary = SecondaryEmerald,
    onSecondary = Color(0xFF061510),
    secondaryContainer = SecondaryEmeraldContainer,
    onSecondaryContainer = OnSecondaryEmeraldContainer,
    tertiary = TertiaryCoral,
    onTertiary = Color.White,
    tertiaryContainer = TertiaryCoralContainer,
    onTertiaryContainer = OnTertiaryCoralContainer,
    background = AppBackground,
    onBackground = TextPrimary,
    surface = AppSurface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceContainer,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Color(0xFF070B14),
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = SurfaceContainer,
    surfaceContainerHigh = SurfaceContainerHigh,
    surfaceContainerHighest = OutlineLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnTertiaryCoralContainer,
)

val DomyosShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DomyosRunTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = RunFlowDarkColorScheme,
        typography = Typography,
        shapes = DomyosShapes,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides RunFlowDarkColorScheme.onBackground,
            content = content,
        )
    }
}
