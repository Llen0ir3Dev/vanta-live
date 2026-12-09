package com.vanta.live.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * VANTA Live — Professional Design Tokens
 *
 * Single source of truth for all visual decisions.
 * No inline colors, spacings, or sizes in components.
 */

// ──────────────────────────────────────────────
// Color Tokens (top-level for export)
// ──────────────────────────────────────────────

// Core surfaces (dark-first)
val Background = Color(0xFF070710)
val BackgroundSecondary = Color(0xFF0D0D1B)
val BackgroundTertiary = Color(0xFF10101A)

val Surface = Color(0xFF141426)
val SurfaceHover = Color(0xFF1A1A2E)
val SurfaceActive = Color(0xFF1E1E30)
val SurfaceElevated = Color(0xFF1B1B31)
val SurfaceOverlay = Color(0xFF1E1E30)

// Borders
val Border = Color(0xFF292941)
val BorderStrong = Color(0xFF3A3A58)
val BorderSubtle = Color(0xFF1E1E30)

// Text
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFFA1A1B5)
val TextTertiary = Color(0xFF6E6E85)
val TextDisabled = Color(0xFF4A4A5E)
val TextInverse = Color(0xFF070710)

// Brand (use SPARINGLY)
val Purple = Color(0xFF7C3AED)
val PurpleElectric = Color(0xFFA855F7)
val PurpleDeep = Color(0xFF5B21B6)
val Cyan = Color(0xFF22D3EE)
val CyanSoft = Color(0xFF06B6D4)

// Semantic
val Live = Color(0xFFFF1744)
val LiveSoft = Color(0xFFFF4D6A)
val Success = Color(0xFF10B981)
val SuccessSoft = Color(0xFF34D399)
val Warning = Color(0xFFFBBF24)
val WarningSoft = Color(0xFFFCD34D)
val Error = Color(0xFFEF4444)
val ErrorSoft = Color(0xFFF87171)

// Opacity helpers
val OverlayScrim = Color(0x99000000)
val OverlayLight = Color(0x33FFFFFF)

// Legacy aliases for backward compatibility
val VantaBg = Background
val VantaBgSecondary = BackgroundSecondary
val VantaSurface = Surface
val VantaSurfaceElevated = SurfaceElevated
val VantaBorder = Border
val VantaBorderStrong = BorderStrong
val VantaPurple = Purple
val VantaPurpleElectric = PurpleElectric
val VantaCyan = Cyan
val VantaText = TextPrimary
val VantaTextSecondary = TextSecondary
val VantaLive = Live
val VantaSuccess = Success
val VantaWarning = Warning
val VantaPink = Color(0xFFF472B6)
val VantaBgRaised = BackgroundSecondary
val VantaSurfaceHigh = SurfaceElevated
val VantaMuted = TextSecondary
val VantaFaint = Color(0xFF6E6E85)
val VantaOutline = Border
val VantaOutlineStrong = BorderStrong
val VantaPurpleDeep = PurpleDeep
val VantaDanger = Live

object VantaGradients {
    val brand = listOf(PurpleElectric, Purple, Cyan)
    val action = listOf(Purple, PurpleElectric, Cyan)
    val live = listOf(Live, LiveSoft)
    val panel = listOf(Color(0xFF17172A), Color(0xFF0F0F1D))
    val screen = listOf(Color(0xFF12122A), Color(0xFF0A0A18))
}

val VantaBrandBrush = androidx.compose.ui.graphics.Brush.horizontalGradient(VantaGradients.action)

val VantaGlowBrush = androidx.compose.ui.graphics.Brush.radialGradient(
    colors = listOf(Purple.copy(alpha = 0.35f), Color.Transparent),
)

// ──────────────────────────────────────────────
// Typography Scale (top-level for export)
// ──────────────────────────────────────────────

data class TextToken(
    val size: sp,
    val weight: FontWeight,
    val letterSpacing: sp,
    val lineHeight: sp,
    val fontFamily: FontFamily = FontFamily.SansSerif,
)

// Display
val displayLarge = TextToken(32.sp, FontWeight.Bold, -0.5.sp, 40.sp)
val displayMedium = TextToken(28.sp, FontWeight.Bold, -0.3.sp, 36.sp)
val displaySmall = TextToken(24.sp, FontWeight.SemiBold, -0.2.sp, 32.sp)

// Headlines
val headlineLarge = TextToken(22.sp, FontWeight.SemiBold, -0.1.sp, 28.sp)
val headlineMedium = TextToken(20.sp, FontWeight.SemiBold, 0.sp, 26.sp)
val headlineSmall = TextToken(18.sp, FontWeight.SemiBold, 0.sp, 24.sp)

// Titles
val titleLarge = TextToken(16.sp, FontWeight.SemiBold, 0.1.sp, 22.sp)
val titleMedium = TextToken(14.sp, FontWeight.Medium, 0.1.sp, 20.sp)
val titleSmall = TextToken(13.sp, FontWeight.Medium, 0.2.sp, 18.sp)

// Body
val bodyLarge = TextToken(15.sp, FontWeight.Normal, 0.1.sp, 22.sp)
val bodyMedium = TextToken(13.sp, FontWeight.Normal, 0.2.sp, 19.sp)
val bodySmall = TextToken(11.sp, FontWeight.Normal, 0.3.sp, 16.sp)

// Labels
val labelLarge = TextToken(13.sp, FontWeight.Medium, 0.1.sp, 18.sp)
val labelMedium = TextToken(11.sp, FontWeight.Medium, 0.3.sp, 15.sp)
val labelSmall = TextToken(10.sp, FontWeight.Medium, 0.5.sp, 13.sp)

// Monospace (metrics)
val monoLarge = TextToken(15.sp, FontWeight.SemiBold, 0.sp, 20.sp, FontFamily.Monospace)
val monoMedium = TextToken(13.sp, FontWeight.Medium, 0.sp, 18.sp, FontFamily.Monospace)
val monoSmall = TextToken(11.sp, FontWeight.Medium, 0.sp, 16.sp, FontFamily.Monospace)
val monoTiny = TextToken(9.sp, FontWeight.Medium, 0.5.sp, 12.sp, FontFamily.Monospace)

// ──────────────────────────────────────────────
// Spacing System (4dp base unit) (top-level)
// ──────────────────────────────────────────────

val none = 0.dp
val xxxs = 1.dp
val xxs = 2.dp
val xs = 4.dp
val sm = 8.dp
val md = 12.dp
val lg = 16.dp
val xl = 20.dp
val xxl = 24.dp
val xxxl = 32.dp
val huge = 48.dp

// Semantic aliases
val inset = lg
val insetSm = md
val inline = sm
val inlineSm = xs
val group = md
val section = lg
val screen = xl

// ──────────────────────────────────────────────
// Radius System (top-level)
// ──────────────────────────────────────────────

val radiusNone = 0.dp
val radiusXs = 4.dp
val radiusSm = 8.dp
val radiusMd = 12.dp
val radiusLg = 16.dp
val radiusXl = 20.dp
val radiusXxl = 28.dp
val radiusPill = 999.dp

// Semantic aliases
val radiusButton = radiusMd
val radiusCard = radiusLg
val radiusChip = radiusPill
val radiusInput = radiusMd
val radiusModal = radiusXl

// ──────────────────────────────────────────────
// Elevation / Shadow (top-level)
// ──────────────────────────────────────────────

val elevationNone = 0.dp
val elevationLow = 1.dp
val elevationMedium = 4.dp
val elevationHigh = 8.dp
val elevationModal = 16.dp

// ──────────────────────────────────────────────
// Touch Targets (top-level)
// ──────────────────────────────────────────────

val touchTargetMin = 44.dp
val touchTargetComfortable = 48.dp
val touchTargetGenerous = 56.dp

// ──────────────────────────────────────────────
// Animation (top-level)
// ──────────────────────────────────────────────

val motionInstant = 0
val motionFast = 100
val motionNormal = 200
val motionSlow = 300
val motionSlower = 400

val easingStandard = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
val easingDecelerate = androidx.compose.animation.core.CubicBezierEasing(0.0f, 0.0f, 0.2f, 1.0f)
val easingAccelerate = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)

// ──────────────────────────────────────────────
// Backward Compatibility Aliases (for existing code)
// ──────────────────────────────────────────────

// Radius aliases (old VantaRadius object)
val VantaRadius = object {
    val sm = radiusSm
    val md = radiusMd
    val lg = radiusLg
    val xl = radiusXl
    val pill = radiusPill
}

// Spacing aliases (old VantaSpacing object)
val VantaSpacing = object {
    val xxs = xxs
    val xs = xs
    val sm = sm
    val md = md
    val lg = lg
    val xl = xl
    val xxl = xxl
}

// Easing aliases (old VantaMotion object)
val VantaMotion = object {
    val instant = motionInstant
    val fast = motionFast
    val normal = motionNormal
    val slow = motionSlow
    val slower = motionSlower
    val easingStandard = easingStandard
    val easingDecelerate = easingDecelerate
    val easingAccelerate = easingAccelerate
}

// Color aliases (old VantaColors object)
val VantaColors = object {
    val Background = Background
    val BackgroundSecondary = BackgroundSecondary
    val Surface = Surface
    val SurfaceElevated = SurfaceElevated
    val Border = Border
    val BorderStrong = BorderStrong
    val Purple = Purple
    val PurpleElectric = PurpleElectric
    val Cyan = Cyan
    val TextPrimary = TextPrimary
    val TextSecondary = TextSecondary
    val Live = Live
    val Success = Success
    val Warning = Warning
    val Pink = Color(0xFFF472B6)
    val OverlayScrim = OverlayScrim
    val OverlayLight = OverlayLight
}

// Typography aliases (old VantaTypography object)
val VantaTypography = object {
    val displayLarge = displayLarge
    val displayMedium = displayMedium
    val displaySmall = displaySmall
    val headlineLarge = headlineLarge
    val headlineMedium = headlineMedium
    val headlineSmall = headlineSmall
    val titleLarge = titleLarge
    val titleMedium = titleMedium
    val titleSmall = titleSmall
    val bodyLarge = bodyLarge
    val bodyMedium = bodyMedium
    val bodySmall = bodySmall
    val labelLarge = labelLarge
    val labelMedium = labelMedium
    val labelSmall = labelSmall
    val monoLarge = monoLarge
    val monoMedium = monoMedium
    val monoSmall = monoSmall
    val monoTiny = monoTiny
}

// Radius component aliases (old VantaRadius object properties)
val card = radiusCard
val button = radiusButton
val chip = radiusChip
val input = radiusInput
val modal = radiusModal

// Spacing component aliases (old VantaSpacing object properties)
val inset = inset
val insetSm = insetSm
val inline = inline
val inlineSm = inlineSm
val group = group
val section = section
val screen = screen

// Elevation aliases
val elevationNone = elevationNone
val elevationLow = elevationLow
val elevationMedium = elevationMedium
val elevationHigh = elevationHigh

// Touch target aliases
val touchTargetMin = touchTargetMin
val touchTargetComfortable = touchTargetComfortable
val touchTargetGenerous = touchTargetGenerous

// Motion aliases
val motionInstant = motionInstant
val motionFast = motionFast
val motionNormal = motionNormal
val motionSlow = motionSlow
val motionSlower = motionSlower