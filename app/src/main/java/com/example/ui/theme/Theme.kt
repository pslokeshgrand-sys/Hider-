package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val cardFillTop: Color,
    val cardFillBottom: Color,
    val cardFillElevated: Color,
    val borderTopLeft: Color,
    val borderBottomRight: Color,
    val subtleDivider: Color,
    val navBarFill: Color,
    val navActivePill: Color,
    val accentGlow: Color,
    val scrimOverlay: Color,
    val chipFill: Color,
    val statusGood: Color,
    val statusWarn: Color,
    val statusError: Color,
    val onGlassPrimary: Color,
    val onGlassSecondary: Color
)

private val DarkGlassPalette = GlassPalette(
    isDark = true,
    cardFillTop = Color.White.copy(alpha = 0.14f),
    cardFillBottom = Color(0xFF0E333D).copy(alpha = 0.56f),
    cardFillElevated = Color.White.copy(alpha = 0.19f),
    borderTopLeft = Color.White.copy(alpha = 0.42f),
    borderBottomRight = AquaGlow400.copy(alpha = 0.18f),
    subtleDivider = Color.White.copy(alpha = 0.12f),
    navBarFill = Color(0xFF092229).copy(alpha = 0.78f),
    navActivePill = AquaGlow400.copy(alpha = 0.22f),
    accentGlow = AquaGlow400,
    scrimOverlay = DeepTeal950.copy(alpha = 0.34f),
    chipFill = Color.White.copy(alpha = 0.10f),
    statusGood = EmeraldSuccess,
    statusWarn = AmberWarning,
    statusError = CoralDanger,
    onGlassPrimary = FrostWhite,
    onGlassSecondary = Slate400
)

private val LightGlassPalette = GlassPalette(
    isDark = false,
    cardFillTop = Color.White.copy(alpha = 0.80f),
    cardFillBottom = MistGrey100.copy(alpha = 0.62f),
    cardFillElevated = Color.White.copy(alpha = 0.90f),
    borderTopLeft = Color.White.copy(alpha = 0.95f),
    borderBottomRight = SeaTeal600.copy(alpha = 0.18f),
    subtleDivider = InkTeal950.copy(alpha = 0.08f),
    navBarFill = Color.White.copy(alpha = 0.82f),
    navActivePill = SeaTeal600.copy(alpha = 0.14f),
    accentGlow = SeaTeal600,
    scrimOverlay = Color.White.copy(alpha = 0.20f),
    chipFill = SeaTeal600.copy(alpha = 0.08f),
    statusGood = Color(0xFF059669),
    statusWarn = Color(0xFFD97706),
    statusError = Color(0xFFE11D48),
    onGlassPrimary = InkTeal950,
    onGlassSecondary = Slate600
)

val LocalGlassPalette = staticCompositionLocalOf { DarkGlassPalette }

private val DarkColorScheme = darkColorScheme(
    primary = AquaGlow400,
    onPrimary = DeepTeal950,
    primaryContainer = OceanTeal700,
    onPrimaryContainer = IceCyan100,
    secondary = AquaGlow300,
    onSecondary = DeepTeal950,
    background = DeepTeal900,
    onBackground = FrostWhite,
    surface = OceanTeal800,
    onSurface = FrostWhite,
    surfaceVariant = Color(0xFF123B46),
    onSurfaceVariant = Slate400,
    error = CoralDanger,
    onError = DeepTeal950,
    outline = Color.White.copy(alpha = 0.24f)
)

private val LightColorScheme = lightColorScheme(
    primary = SeaTeal600,
    onPrimary = Color.White,
    primaryContainer = IceCyan100,
    onPrimaryContainer = InkTeal950,
    secondary = OceanTeal700,
    onSecondary = Color.White,
    background = FrostWhite,
    onBackground = InkTeal950,
    surface = Color.White,
    onSurface = InkTeal950,
    surfaceVariant = MistGrey100,
    onSurfaceVariant = Slate600,
    error = Color(0xFFE11D48),
    onError = Color.White,
    outline = SeaTeal600.copy(alpha = 0.22f)
)

val GlassShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun GlassVaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val glassPalette = if (darkTheme) DarkGlassPalette else LightGlassPalette

    CompositionLocalProvider(LocalGlassPalette provides glassPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = GlassShapes,
            content = content
        )
    }
}
