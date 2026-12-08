package com.vanta.live.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// VANTA Live V1 approved palette.
val VantaBg = Color(0xFF070710)
val VantaBgSecondary = Color(0xFF0D0D1B)
val VantaSurface = Color(0xFF141426)
val VantaSurfaceElevated = Color(0xFF1B1B31)
val VantaBorder = Color(0xFF292941)
val VantaBorderStrong = Color(0xFF3A3A58)

val VantaPurple = Color(0xFF7C3AED)
val VantaPurpleElectric = Color(0xFFA855F7)
val VantaCyan = Color(0xFF22D3EE)
val VantaText = Color(0xFFF8FAFC)
val VantaTextSecondary = Color(0xFFA1A1B5)
val VantaLive = Color(0xFFFF1744)
val VantaSuccess = Color(0xFF10B981)
val VantaWarning = Color(0xFFFBBF24)
val VantaPink = Color(0xFFF472B6)

// Compatibility aliases used across the UI layer.
val VantaBgRaised = VantaBgSecondary
val VantaSurfaceHigh = VantaSurfaceElevated
val VantaMuted = VantaTextSecondary
val VantaFaint = Color(0xFF6E6E85)
val VantaOutline = VantaBorder
val VantaOutlineStrong = VantaBorderStrong
val VantaPurpleDeep = Color(0xFF5B21B6)
val VantaDanger = VantaLive

val VantaGradients = object {
    val brand: List<Color> = listOf(VantaPurpleElectric, VantaPurple, VantaCyan)
    val action: List<Color> = listOf(VantaPurple, VantaPurpleElectric, VantaCyan)
    val live: List<Color> = listOf(Color(0xFFFF1744), Color(0xFFFF5470))
    val panel: List<Color> = listOf(Color(0xFF17172A), Color(0xFF0F0F1D))
    val screen: List<Color> = listOf(Color(0xFF12122A), Color(0xFF0A0A18))
}

val VantaBrandBrush: Brush
    get() = Brush.horizontalGradient(VantaGradients.action)

val VantaGlowBrush: Brush
    get() = Brush.radialGradient(
        colors = listOf(VantaPurple.copy(alpha = 0.35f), Color.Transparent),
    )

private val VantaColorScheme = darkColorScheme(
    primary = VantaPurpleElectric,
    onPrimary = Color(0xFF12061F),
    primaryContainer = Color(0xFF2A1650),
    onPrimaryContainer = Color(0xFFEADFFF),
    secondary = VantaCyan,
    onSecondary = Color(0xFF00201F),
    secondaryContainer = Color(0xFF0A3A40),
    onSecondaryContainer = Color(0xFFB8FBFC),
    tertiary = VantaPink,
    onTertiary = Color(0xFF2A0715),
    background = VantaBg,
    onBackground = VantaText,
    surface = VantaSurface,
    onSurface = VantaText,
    surfaceVariant = VantaSurfaceElevated,
    onSurfaceVariant = VantaTextSecondary,
    outline = VantaBorder,
    outlineVariant = VantaBorderStrong,
    error = VantaLive,
    onError = Color(0xFF2A0606),
)

val VantaTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-1.2).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 9.sp,
        lineHeight = 12.sp,
        letterSpacing = 1.1.sp,
    ),
)

private val VantaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

object VantaSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 28.dp
}

object VantaRadius {
    val sm = 10.dp
    val md = 14.dp
    val lg = 18.dp
    val xl = 24.dp
    val pill = 50.dp
}

@Composable
fun VantaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VantaColorScheme,
        typography = VantaTypography,
        shapes = VantaShapes,
        content = content,
    )
}
