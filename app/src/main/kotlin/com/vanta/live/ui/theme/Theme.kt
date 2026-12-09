package com.vanta.live.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Re-export design tokens for convenience
export VantaColors.*
export VantaTypography.*
export VantaSpacing.*
export VantaRadius.*
export VantaElevation.*
export VantaTouchTarget.*
export VantaMotion.*

// ──────────────────────────────────────────────
// Material 3 ColorScheme (for M3 components)
// ──────────────────────────────────────────────

private val VantaColorScheme = darkColorScheme(
    primary = PurpleElectric,
    onPrimary = Color(0xFF12061F),
    primaryContainer = Color(0xFF2A1650),
    onPrimaryContainer = Color(0xFFEADFFF),
    secondary = Cyan,
    onSecondary = Color(0xFF00201F),
    secondaryContainer = Color(0xFF0A3A40),
    onSecondaryContainer = Color(0xFFB8FBFC),
    tertiary = Color(0xFFF472B6),
    onTertiary = Color(0xFF2A0715),
    background = Background,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = Border,
    outlineVariant = BorderStrong,
    error = Live,
    onError = Color(0xFF2A0606),
    surfaceBright = SurfaceHover,
    surfaceDim = BackgroundSecondary,
    inverseSurface = Color(0xFFF8FAFC),
    inverseOnSurface = Background,
    inversePrimary = PurpleDeep,
)

// ──────────────────────────────────────────────
// Material 3 Typography (maps to our tokens)
// ──────────────────────────────────────────────

private val VantaM3Typography = Typography(
    displayLarge = textStyle(displayLarge),
    displayMedium = textStyle(displayMedium),
    displaySmall = textStyle(displaySmall),
    headlineLarge = textStyle(headlineLarge),
    headlineMedium = textStyle(headlineMedium),
    headlineSmall = textStyle(headlineSmall),
    titleLarge = textStyle(titleLarge),
    titleMedium = textStyle(titleMedium),
    titleSmall = textStyle(titleSmall),
    bodyLarge = textStyle(bodyLarge),
    bodyMedium = textStyle(bodyMedium),
    bodySmall = textStyle(bodySmall),
    labelLarge = textStyle(labelLarge),
    labelMedium = textStyle(labelMedium),
    labelSmall = textStyle(labelSmall),
)

private fun textStyle(t: TextToken): TextStyle = TextStyle(
    fontFamily = t.fontFamily,
    fontWeight = t.weight,
    fontSize = t.size,
    lineHeight = t.lineHeight,
    letterSpacing = t.letterSpacing,
)

// ──────────────────────────────────────────────
// Material 3 Shapes
// ──────────────────────────────────────────────

private val VantaM3Shapes = Shapes(
    extraSmall = RoundedCornerShape(xs),
    small = RoundedCornerShape(sm),
    medium = RoundedCornerShape(md),
    large = RoundedCornerShape(lg),
    extraLarge = RoundedCornerShape(xl),
)

// ──────────────────────────────────────────────
// Theme Entry Point
// ──────────────────────────────────────────────

@Composable
fun VantaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VantaColorScheme,
        typography = VantaM3Typography,
        shapes = VantaM3Shapes,
        content = content,
    )
}