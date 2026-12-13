package com.vanta.live.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.R

// ---------------------------------------------------------------------------
// Typography
//
// Roboto is the primary UI face; Roboto Condensed is reserved for display,
// headings, stream titles, scene names and compact statistics. Both families
// are bundled under the SIL Open Font License (see docs/licenses and the
// in-app licences screen).
// ---------------------------------------------------------------------------

val RobotoFamily = FontFamily(
    Font(R.font.roboto_regular, FontWeight.Normal),
    Font(R.font.roboto_medium, FontWeight.Medium),
    Font(R.font.roboto_semibold, FontWeight.SemiBold),
    Font(R.font.roboto_bold, FontWeight.Bold),
    Font(R.font.roboto_black, FontWeight.Black),
)

val RobotoCondensedFamily = FontFamily(
    Font(R.font.roboto_condensed_medium, FontWeight.Medium),
    Font(R.font.roboto_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.roboto_condensed_bold, FontWeight.Bold),
    Font(R.font.roboto_condensed_black, FontWeight.Black),
)

/** Display styles used for large numbers, scene names and stream titles. */
object VantaDisplay {
    val hero = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.Black,
        fontSize = 48.sp,
        lineHeight = 52.sp,
        letterSpacing = (-1.0).sp,
    )
    val title = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
    )
    val statLarge = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.Black,
        fontSize = 34.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.4).sp,
    )
    val statSmall = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
    )
    val sceneName = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.2.sp,
    )
    val section = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.2.sp,
    )
}

val VantaTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.Black,
        fontSize = 46.sp,
        lineHeight = 50.sp,
        letterSpacing = (-1.0).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.6).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 25.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.1.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = RobotoFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = RobotoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = RobotoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = RobotoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = RobotoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = RobotoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = RobotoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = RobotoCondensedFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 13.sp,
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

// ---------------------------------------------------------------------------
// Palette
// ---------------------------------------------------------------------------

@Immutable
data class VantaColors(
    val dark: Boolean,
    val background: Color,
    val backgroundSecondary: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceStrong: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentElectric: Color,
    val onAccent: Color,
    val cyan: Color,
    val live: Color,
    val success: Color,
    val warning: Color,
    val sceneBackground: Color,
    val scenePreview: Color,
    val navSelected: Color,
)

val VantaDarkColors = VantaColors(
    dark = true,
    background = Color(0xFF070710),
    backgroundSecondary = Color(0xFF0D0D1B),
    surface = Color(0xFF141426),
    surfaceElevated = Color(0xFF1B1B31),
    surfaceStrong = Color(0xFF22223C),
    border = Color(0xFF292941),
    borderStrong = Color(0xFF3A3A58),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFA1A1B5),
    textTertiary = Color(0xFF6E6E85),
    accent = Color(0xFF7C3AED),
    accentElectric = Color(0xFFA855F7),
    onAccent = Color(0xFFFFFFFF),
    cyan = Color(0xFF22D3EE),
    live = Color(0xFFFF1744),
    success = Color(0xFF10B981),
    warning = Color(0xFFFBBF24),
    sceneBackground = Color(0xFF0D0D1B),
    scenePreview = Color(0xFF141426),
    navSelected = Color(0xFF1B1B31),
)

/**
 * Light palette derived from the mockups: white canvas, soft grey cards,
 * near-black type and controlled violet accents.
 */
val VantaLightColors = VantaColors(
    dark = false,
    background = Color(0xFFFFFFFF),
    backgroundSecondary = Color(0xFFF6F7F9),
    surface = Color(0xFFEFF0F3),
    surfaceElevated = Color(0xFFE5E7EB),
    surfaceStrong = Color(0xFFD9DCE1),
    border = Color(0xFFE2E4E9),
    borderStrong = Color(0xFFC7CAD1),
    textPrimary = Color(0xFF0B0B12),
    textSecondary = Color(0xFF5B6070),
    textTertiary = Color(0xFF8A8F9C),
    accent = Color(0xFF6D28D9),
    accentElectric = Color(0xFF7C3AED),
    onAccent = Color(0xFFFFFFFF),
    cyan = Color(0xFF0891B2),
    live = Color(0xFFE11D48),
    success = Color(0xFF059669),
    warning = Color(0xFFB45309),
    sceneBackground = Color(0xFFF6F7F9),
    scenePreview = Color(0xFF1C1D22),
    navSelected = Color(0xFFE5E7EB),
)

val LocalVantaColors = staticCompositionLocalOf { VantaDarkColors }

/** Primary access point for the active palette in new screens. */
object Vanta {
    val colors: VantaColors
        @Composable get() = LocalVantaColors.current
}

// ---------------------------------------------------------------------------
// Material integration
// ---------------------------------------------------------------------------

private fun VantaColors.toColorScheme(dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = accentElectric,
        onPrimary = onAccent,
        primaryContainer = Color(0xFF2A1650),
        onPrimaryContainer = Color(0xFFEADFFF),
        secondary = cyan,
        onSecondary = Color(0xFF00201F),
        secondaryContainer = Color(0xFF0A3A40),
        onSecondaryContainer = Color(0xFFB8FBFC),
        tertiary = Color(0xFFF472B6),
        background = background,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceElevated,
        onSurfaceVariant = textSecondary,
        outline = border,
        outlineVariant = borderStrong,
        error = live,
        onError = Color(0xFF2A0606),
    )
} else {
    lightColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = Color(0xFFEDE9FE),
        onPrimaryContainer = Color(0xFF2E1065),
        secondary = cyan,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE0F7FA),
        onSecondaryContainer = Color(0xFF083344),
        tertiary = Color(0xFFDB2777),
        background = background,
        onBackground = textPrimary,
        surface = background,
        onSurface = textPrimary,
        surfaceVariant = surface,
        onSurfaceVariant = textSecondary,
        outline = borderStrong,
        outlineVariant = border,
        error = live,
        onError = Color.White,
    )
}

@Composable
fun VantaTheme(
    mode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (dark) VantaDarkColors else VantaLightColors
    CompositionLocalProvider(LocalVantaColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toColorScheme(dark),
            typography = VantaTypography,
            shapes = VantaShapes,
            content = content,
        )
    }
}

// ---------------------------------------------------------------------------
// Legacy V1 tokens
//
// Older, still-compiled screens (privacy, licences, the immersive preview)
// reference these fixed dark constants. New V2 screens must use Vanta.colors
// so that light mode is honoured throughout.
// ---------------------------------------------------------------------------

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

val VantaBgRaised = VantaBgSecondary
val VantaSurfaceHigh = VantaSurfaceElevated
val VantaMuted = VantaTextSecondary
val VantaFaint = Color(0xFF6E6E85)
val VantaOutline = VantaBorder
val VantaOutlineStrong = VantaBorderStrong
val VantaPurpleDeep = Color(0xFF5B21B6)
val VantaDanger = VantaLive

object VantaGradients {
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

/** True when the running platform supports bundled variable font features. */
val supportsVariableFonts: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
