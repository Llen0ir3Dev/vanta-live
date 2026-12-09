package com.vanta.live.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.model.SourceType
import com.vanta.live.ui.theme.VantaColors.Background
import com.vanta.live.ui.theme.VantaColors.BackgroundSecondary
import com.vanta.live.ui.theme.VantaColors.BackgroundTertiary
import com.vanta.live.ui.theme.VantaColors.Border
import com.vanta.live.ui.theme.VantaColors.BorderStrong
import com.vanta.live.ui.theme.VantaColors.BorderSubtle
import com.vanta.live.ui.theme.VantaColors.Cyan
import com.vanta.live.ui.theme.VantaColors.CyanSoft
import com.vanta.live.ui.theme.VantaColors.Error
import com.vanta.live.ui.theme.VantaColors.ErrorSoft
import com.vanta.live.ui.theme.VantaColors.Live
import com.vanta.live.ui.theme.VantaColors.LiveSoft
import com.vanta.live.ui.theme.VantaColors.OverlayScrim
import com.vanta.live.ui.theme.VantaColors.Purple
import com.vanta.live.ui.theme.VantaColors.PurpleDeep
import com.vanta.live.ui.theme.VantaColors.PurpleElectric
import com.vanta.live.ui.theme.VantaColors.Success
import com.vanta.live.ui.theme.VantaColors.SuccessSoft
import com.vanta.live.ui.theme.VantaColors.Surface
import com.vanta.live.ui.theme.VantaColors.SurfaceActive
import com.vanta.live.ui.theme.VantaColors.SurfaceElevated
import com.vanta.live.ui.theme.VantaColors.SurfaceHover
import com.vanta.live.ui.theme.VantaColors.SurfaceOverlay
import com.vanta.live.ui.theme.VantaColors.TextDisabled
import com.vanta.live.ui.theme.VantaColors.TextInverse
import com.vanta.live.ui.theme.VantaColors.TextPrimary
import com.vanta.live.ui.theme.VantaColors.TextSecondary
import com.vanta.live.ui.theme.VantaColors.TextTertiary
import com.vanta.live.ui.theme.VantaColors.Warning
import com.vanta.live.ui.theme.VantaColors.WarningSoft
import com.vanta.live.ui.theme.VantaElevation.high
import com.vanta.live.ui.theme.VantaElevation.low
import com.vanta.live.ui.theme.VantaElevation.medium
import com.vanta.live.ui.theme.VantaMotion.easingStandard
import com.vanta.live.ui.theme.VantaMotion.fast
import com.vanta.live.ui.theme.VantaMotion.normal
import com.vanta.live.ui.theme.VantaRadius.button
import com.vanta.live.ui.theme.VantaRadius.card
import com.vanta.live.ui.theme.VantaRadius.chip
import com.vanta.live.ui.theme.VantaRadius.input
import com.vanta.live.ui.theme.VantaRadius.md
import com.vanta.live.ui.theme.VantaRadius.pill
import com.vanta.live.ui.theme.VantaSpacing.group
import com.vanta.live.ui.theme.VantaSpacing.huge
import com.vanta.live.ui.theme.VantaSpacing.inline
import com.vanta.live.ui.theme.VantaSpacing.inlineSm
import com.vanta.live.ui.theme.VantaSpacing.inset
import com.vanta.live.ui.theme.VantaSpacing.insetSm
import com.vanta.live.ui.theme.VantaSpacing.section
import com.vanta.live.ui.theme.VantaSpacing.screen
import com.vanta.live.ui.theme.VantaSpacing.xl
import com.vanta.live.ui.theme.VantaTouchTarget.comfortable
import com.vanta.live.ui.theme.VantaTouchTarget.generous
import com.vanta.live.ui.theme.VantaTouchTarget.min
import com.vanta.live.ui.theme.VantaTypography.*
import java.util.Locale
import kotlin.math.roundToInt

// ═══════════════════════════════════════════════
// CORE SURFACES
// ═══════════════════════════════════════════════

@Composable
fun VantaSurface(
    modifier: Modifier = Modifier,
    variant: SurfaceVariant = SurfaceVariant.Default,
    content: @Composable ColumnScope.() -> Unit,
) {
    val (bg, borderColor, borderWidth) = when (variant) {
        SurfaceVariant.Default -> Surface to Border to 1.dp
        SurfaceVariant.Hover -> SurfaceHover to Border to 1.dp
        SurfaceVariant.Active -> SurfaceActive to BorderStrong to 1.dp
        SurfaceVariant.Elevated -> SurfaceElevated to Border to 1.dp
        SurfaceVariant.Overlay -> SurfaceOverlay to BorderStrong to 1.dp
        SurfaceVariant.Subtle -> BackgroundSecondary to BorderSubtle to 1.dp
        SurfaceVariant.None -> Background to Color.Transparent to 0.dp
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(card))
            .background(bg)
            .border(borderWidth, borderColor, RoundedCornerShape(card)),
        content = content,
    )
}

enum class SurfaceVariant { Default, Hover, Active, Elevated, Overlay, Subtle, None }

@Composable
fun VantaCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(card))
            .background(if (elevated) SurfaceElevated else Surface)
            .border(1.dp, Border, RoundedCornerShape(card)),
        content = content,
    )
}

// ═══════════════════════════════════════════════
// TEXT COMPONENTS
// ═══════════════════════════════════════════════

@Composable
fun VantaText(
    text: String,
    style: TextToken = bodyMedium,
    color: Color = TextPrimary,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: androidx.compose.ui.text.style.TextAlign = androidx.compose.ui.text.style.TextAlign.Start,
) {
    Text(
        text = text,
        color = color,
        fontSize = style.size,
        fontWeight = style.weight,
        fontFamily = style.fontFamily,
        lineHeight = style.lineHeight,
        letterSpacing = style.letterSpacing,
        modifier = modifier,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
    )
}

@Composable
fun VantaLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = TextTertiary,
) {
    Text(
        text = text.uppercase(Locale.ROOT),
        color = color,
        fontSize = labelSmall.size,
        fontWeight = labelSmall.weight,
        letterSpacing = labelSmall.letterSpacing,
        lineHeight = labelSmall.lineHeight,
        modifier = modifier,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

// ═══════════════════════════════════════════════
// BUTTONS
// ═══════════════════════════════════════════════

@Composable
fun VantaButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: ButtonVariant = ButtonVariant.Primary,
    size: ButtonSize = ButtonSize.Medium,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val (bgColor, contentColor, borderColor) = when (variant) {
        ButtonVariant.Primary -> PurpleElectric to TextInverse to Color.Transparent
        ButtonVariant.Secondary -> SurfaceHover to TextPrimary to Border
        ButtonVariant.Ghost -> Color.Transparent to TextSecondary to Color.Transparent
        ButtonVariant.Destructive -> Live to TextInverse to Color.Transparent
        ButtonVariant.Success -> Success to TextInverse to Color.Transparent
    }

    val (hPad, vPad, textStyle, minHeight) = when (size) {
        ButtonSize.Small -> insetSm to inlineSm to labelLarge to min
        ButtonSize.Medium -> inset to inline to labelLarge to comfortable
        ButtonSize.Large -> xl to group to labelLarge to generous
    }

    val shape = RoundedCornerShape(button)
    val alpha = if (enabled) 1f else 0.38f

    Row(
        modifier = modifier
            .alpha(alpha)
            .clip(shape)
            .background(bgColor)
            .border(if (variant == ButtonVariant.Secondary) 1.dp else 0.dp, borderColor, shape)
            .heightIn(min = minHeight)
            .padding(horizontal = hPad, vertical = vPad)
            .clickable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(inlineSm),
    ) {
        leadingIcon?.invoke()
        Text(
            text = text,
            color = contentColor,
            fontSize = textStyle.size,
            fontWeight = textStyle.weight,
            letterSpacing = textStyle.letterSpacing,
            lineHeight = textStyle.lineHeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailingIcon?.invoke()
    }
}

enum class ButtonVariant { Primary, Secondary, Ghost, Destructive, Success }
enum class ButtonSize { Small, Medium, Large }

@Composable
fun VantaIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: IconButtonVariant = IconButtonVariant.Standard,
    size: IconButtonSize = IconButtonSize.Medium,
    content: @Composable () -> Unit,
) {
    val (bgColor, iconColor, borderColor) = when (variant) {
        IconButtonVariant.Standard -> SurfaceHover to TextSecondary to Border
        IconButtonVariant.Filled -> PurpleElectric to TextInverse to Color.Transparent
        IconButtonVariant.Tonal -> Purple.copy(alpha = 0.16f) to PurpleElectric to Color.Transparent
        IconButtonVariant.Ghost -> Color.Transparent to TextSecondary to Color.Transparent
        IconButtonVariant.Destructive -> Live.copy(alpha = 0.16f) to Live to Color.Transparent
    }

    val (btnSize, iconSize, minTouch) = when (size) {
        IconButtonSize.Small -> 32.dp to 16.dp to min
        IconButtonSize.Medium -> 40.dp to 20.dp to comfortable
        IconButtonSize.Large -> 48.dp to 24.dp to generous
    }

    val shape = RoundedCornerShape(pill)

    Box(
        modifier = modifier
            .size(btnSize)
            .clip(shape)
            .background(bgColor)
            .border(if (variant == IconButtonVariant.Standard) 1.dp else 0.dp, borderColor, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

enum class IconButtonVariant { Standard, Filled, Tonal, Ghost, Destructive }
enum class IconButtonSize { Small, Medium, Large }

// ═══════════════════════════════════════════════
// CHIPS & BADGES
// ═══════════════════════════════════════════════

@Composable
fun VantaChip(
    text: String,
    modifier: Modifier = Modifier,
    variant: ChipVariant = ChipVariant.Default,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val (bg, textColor, borderColor) = when {
        variant == ChipVariant.Selected || selected -> Purple.copy(alpha = 0.16f) to PurpleElectric to Purple
        variant == ChipVariant.Destructive -> Live.copy(alpha = 0.12f) to Live to Live.copy(alpha = 0.35f)
        variant == ChipVariant.Success -> Success.copy(alpha = 0.12f) to Success to Success.copy(alpha = 0.35f)
        variant == ChipVariant.Warning -> Warning.copy(alpha = 0.12f) to Warning to Warning.copy(alpha = 0.35f)
        variant == ChipVariant.Info -> Cyan.copy(alpha = 0.12f) to Cyan to Cyan.copy(alpha = 0.35f)
        else -> SurfaceHover to TextSecondary to Border
    }

    val clickable = onClick != null

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(chip))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(chip))
            .padding(horizontal = group, vertical = xs)
            .clickable(enabled = clickable, onClick = onClick ?: {}),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(inlineSm),
    ) {
        leadingIcon?.invoke()
        Text(
            text = text,
            color = textColor,
            fontSize = labelSmall.size,
            fontWeight = labelSmall.weight,
            letterSpacing = labelSmall.letterSpacing,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

enum class ChipVariant { Default, Selected, Destructive, Success, Warning, Info }

@Composable
fun VantaStatusChip(
    text: String,
    state: StatusState,
    modifier: Modifier = Modifier,
) {
    val (bg, dotColor, textColor) = when (state) {
        StatusState.Live -> Live.copy(alpha = 0.12f) to Live to Live
        StatusState.Recording -> Live.copy(alpha = 0.12f) to Live to Live
        StatusState.Connected -> Cyan.copy(alpha = 0.12f) to Cyan to Cyan
        StatusState.Connecting -> Warning.copy(alpha = 0.12f) to Warning to Warning
        StatusState.Disconnected -> SurfaceHover to TextTertiary to TextTertiary
        StatusState.Error -> Error.copy(alpha = 0.12f) to Error to Error
        StatusState.Warning -> Warning.copy(alpha = 0.12f) to Warning to Warning
        StatusState.Success -> Success.copy(alpha = 0.12f) to Success to Success
        StatusState.Idle -> SurfaceHover to TextTertiary to TextTertiary
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(chip))
            .background(bg)
            .padding(horizontal = group, vertical = xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(inlineSm),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = text,
            color = textColor,
            fontSize = labelSmall.size,
            fontWeight = labelSmall.weight,
            letterSpacing = labelSmall.letterSpacing,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

enum class StatusState { Live, Recording, Connected, Connecting, Disconnected, Error, Warning, Success, Idle }

// ═══════════════════════════════════════════════
// INPUT COMPONENTS
// ═══════════════════════════════════════════════

@Composable
fun VantaSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueLabel: String? = null,
    steps: Int = 0,
    accentColor: Color = PurpleElectric,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VantaText(text = label, style = labelMedium, color = TextSecondary, modifier = Modifier.weight(1f))
            valueLabel?.let {
                VantaText(text = it, style = labelLarge, color = TextPrimary)
            }
        }
        Spacer(Modifier.height(xs))
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor.copy(alpha = 0.8f),
                inactiveTrackColor = SurfaceHover,
                disabledThumbColor = TextDisabled,
                disabledActiveTrackColor = TextDisabled,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(comfortable)
                .padding(horizontal = -insetSm),
        )
    }
}

@Composable
fun VantaToggle(
    label: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = PurpleElectric,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            VantaText(text = label, style = titleSmall, color = TextPrimary)
            description?.let {
                VantaText(text = it, style = bodySmall, color = TextTertiary)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = accentColor,
                checkedTrackColor = accentColor.copy(alpha = 0.55f),
                uncheckedThumbColor = TextTertiary,
                uncheckedTrackColor = SurfaceHover,
                disabledCheckedThumbColor = TextDisabled.copy(alpha = 0.5f),
                disabledCheckedTrackColor = TextDisabled.copy(alpha = 0.2f),
                disabledUncheckedThumbColor = TextDisabled,
                disabledUncheckedTrackColor = TextDisabled.copy(alpha = 0.1f),
            ),
            modifier = Modifier.padding(start = group),
        )
    }
}

// ═══════════════════════════════════════════════
// LAYOUT HELPERS
// ═══════════════════════════════════════════════

@Composable
fun VantaSection(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = group),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VantaLabel(text = title, modifier = Modifier.weight(1f))
            trailing?.invoke()
        }
        subtitle?.let {
            VantaText(text = it, style = bodySmall, color = TextTertiary, modifier = Modifier.padding(bottom = group))
        }
        content()
    }
}

@Composable
fun VantaRow(
    modifier: Modifier = Modifier,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier,
        verticalAlignment = verticalAlignment,
        horizontalArrangement = horizontalArrangement,
        content = content,
    )
}

@Composable
fun VantaColumn(
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

@Composable
fun Divider(
    modifier: Modifier = Modifier,
    color: Color = Border,
    thickness: Dp = 1.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness)
            .background(color),
    )
}

@Composable
fun SpacerSmall() = Spacer(Modifier.height(xs))
@Composable
fun SpacerMedium() = Spacer(Modifier.height(group))
@Composable
fun SpacerLarge() = Spacer(Modifier.height(section))

// ═══════════════════════════════════════════════
// METRICS / STATS
// ═══════════════════════════════════════════════

@Composable
fun StatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = TextPrimary,
    variant: StatVariant = StatVariant.Default,
) {
    val (bg, borderColor) = when (variant) {
        StatVariant.Default -> SurfaceHover to Border
        StatVariant.Subtle -> BackgroundSecondary to BorderSubtle
        StatVariant.Elevated -> SurfaceElevated to Border
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(pill))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(pill))
            .padding(horizontal = group, vertical = xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(xs),
    ) {
        VantaLabel(text = label, color = TextTertiary)
        VantaText(text = value, style = monoMedium, color = accent)
    }
}

enum class StatVariant { Default, Subtle, Elevated }

@Composable
fun AudioMeter(
    level: Float,
    modifier: Modifier = Modifier,
    segments: Int = 20,
    peakHoldMs: Int = 500,
) {
    val safe = level.coerceIn(0f, 1f)
    Row(
        modifier = modifier.height(20.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        repeat(segments) { index ->
            val threshold = (index + 1f) / segments
            val lit = safe >= threshold * 0.9f
            val zone = when {
                index < segments * 0.6f -> Success
                index < segments * 0.85f -> Warning
                else -> Cyan
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (index >= segments * 0.6f) 16.dp else 12.dp)
                    .clip(RoundedCornerShape(xs))
                    .background(if (lit) zone else SurfaceHover)
                    .animateContentSize(),
            )
        }
    }
}

// ═══════════════════════════════════════════════
// EMPTY & INFO STATES
// ═══════════════════════════════════════════════

@Composable
fun EmptyState(
    icon: (@Composable () -> Unit),
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = huge, horizontal = xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(group),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(lg))
                .background(Purple.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        VantaText(text = title, style = headlineSmall, color = TextPrimary)
        VantaText(
            text = body,
            style = bodyMedium,
            color = TextSecondary,
            modifier = Modifier.fillMaxWidth(0.8f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        action?.invoke()
    }
}

@Composable
fun InfoBanner(
    message: String,
    modifier: Modifier = Modifier,
    variant: InfoVariant = InfoVariant.Neutral,
    action: (@Composable () -> Unit)? = null,
) {
    val (bg, accentColor) = when (variant) {
        InfoVariant.Neutral -> Cyan.copy(alpha = 0.08f) to Cyan
        InfoVariant.Success -> Success.copy(alpha = 0.08f) to Success
        InfoVariant.Warning -> Warning.copy(alpha = 0.08f) to Warning
        InfoVariant.Error -> Error.copy(alpha = 0.08f) to Error
        InfoVariant.Info -> Purple.copy(alpha = 0.08f) to PurpleElectric
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(md))
            .background(bg)
            .border(1.dp, accentColor.copy(alpha = 0.2f), RoundedCornerShape(md))
            .padding(horizontal = group, vertical = group),
        horizontalArrangement = Arrangement.spacedBy(group),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(xs))
                .background(accentColor),
        )
        Column(modifier = Modifier.weight(1f)) {
            VantaText(text = message, style = bodySmall, color = TextSecondary)
        }
        action?.invoke()
    }
}

enum class InfoVariant { Neutral, Success, Warning, Error, Info }

// ═══════════════════════════════════════════════
// HEADER / NAVIGATION
// ═══════════════════════════════════════════════

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = screen,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = group),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            VantaText(text = title, style = headlineSmall, color = TextPrimary)
            subtitle?.let {
                VantaText(text = it, style = bodySmall, color = TextTertiary)
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun VantaTabs(
    tabs: List<TabItem>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        tabs.forEachIndexed { index, tab ->
            val selected = index == selectedIndex
            VantaButton(
                text = tab.label,
                onClick = { onTabSelected(index) },
                modifier = Modifier.weight(1f),
                variant = if (selected) ButtonVariant.Primary else ButtonVariant.Ghost,
                size = ButtonSize.Medium,
                leadingIcon = tab.icon,
            )
        }
    }
}

data class TabItem(
    val label: String,
    val icon: (@Composable () -> Unit)? = null,
)

// ═══════════════════════════════════════════════
// DIALOGS & BOTTOM SHEETS
// ═══════════════════════════════════════════════

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String = "Cancel",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            VantaButton(
                text = confirmLabel,
                onClick = { onConfirm(); onDismiss() },
                variant = if (destructive) ButtonVariant.Destructive else ButtonVariant.Primary,
                size = ButtonSize.Medium,
            )
        },
        dismissButton = {
            VantaButton(
                text = dismissLabel,
                onClick = onDismiss,
                variant = ButtonVariant.Ghost,
                size = ButtonSize.Medium,
            )
        },
        title = { VantaText(text = title, style = titleLarge, color = TextPrimary) },
        text = { VantaText(text = message, style = bodyMedium, color = TextSecondary) },
        shape = RoundedCornerShape(modal),
        containerColor = SurfaceElevated,
    )
}

@Composable
fun TextPromptDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(initial) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            VantaButton(
                text = confirmLabel,
                onClick = { onConfirm(text); onDismiss() },
                enabled = text.isNotBlank(),
                variant = ButtonVariant.Primary,
                size = ButtonSize.Medium,
            )
        },
        dismissButton = {
            VantaButton(text = "Cancel", onClick = onDismiss, variant = ButtonVariant.Ghost, size = ButtonSize.Medium)
        },
        title = { VantaText(text = title, style = titleLarge, color = TextPrimary) },
        text = {
            androidx.compose.material3.TextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                colors = androidx.compose.material3.TextFieldDefaults.colors(
                    containerColor = Surface,
                    unfocusedContainerColor = Surface,
                    focusedContainerColor = Surface,
                    cursorColor = PurpleElectric,
                    labelColor = TextTertiary,
                    placeholderColor = TextDisabled,
                    textColor = TextPrimary,
                    leadingIconColor = TextTertiary,
                    trailingIconColor = TextTertiary,
                    errorContainerColor = Error.copy(alpha = 0.1f),
                    errorLabelColor = Error,
                ),
                singleLine = true,
            )
        },
        shape = RoundedCornerShape(modal),
        containerColor = SurfaceElevated,
    )
}

// ═══════════════════════════════════════════════
// SOURCE TYPE BADGE
// ═══════════════════════════════════════════════

@Composable
fun SourceTypeBadge(
    type: SourceType,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
) {
    val accent = sourceAccent(type)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(md))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(md)),
        contentAlignment = Alignment.Center,
    ) {
        when (type) {
            SourceType.SCREEN -> VantaIcon(Glyph.SCREEN, Modifier.size(size * 0.55f), accent)
            SourceType.TEXT -> VantaText(text = "T", style = monoSmall, color = accent)
            SourceType.COLOR -> Box(Modifier.size(size * 0.35f).clip(CircleShape).background(accent))
            SourceType.SHAPE -> VantaIcon(Glyph.SHAPE, Modifier.size(size * 0.55f), accent)
            SourceType.IMAGE, SourceType.OVERLAY -> VantaIcon(Glyph.IMAGE, Modifier.size(size * 0.55f), accent)
            SourceType.CAMERA -> VantaIcon(Glyph.CAMERA, Modifier.size(size * 0.55f), accent)
            SourceType.REMOTE_CAMERA -> VantaIcon(Glyph.REMOTE, Modifier.size(size * 0.55f), accent)
            SourceType.AUDIO -> VantaIcon(Glyph.MIC, Modifier.size(size * 0.55f), accent)
            else -> VantaText(text = type.title.take(1), style = monoSmall, color = accent)
        }
    }
}

fun sourceAccent(type: SourceType): Color = when (type) {
    SourceType.SCREEN -> Cyan
    SourceType.TEXT -> Purple
    SourceType.COLOR -> Color(0xFFF472B6)
    SourceType.SHAPE -> Color(0xFF7CE7B0)
    SourceType.IMAGE, SourceType.OVERLAY -> Color(0xFFFFB86B)
    SourceType.CAMERA -> Color(0xFF8BC8FF)
    SourceType.REMOTE_CAMERA -> Color(0xFFB594FF)
    SourceType.AUDIO -> Color(0xFF60A5FA)
    else -> TextTertiary
}

// ═══════════════════════════════════════════════
// ICONS
// ═══════════════════════════════════════════════

@Composable
fun VantaIcon(
    glyph: Glyph,
    modifier: Modifier = Modifier.size(20.dp),
    tint: Color = TextSecondary,
    strokeWidth: Dp = 1.7.dp,
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = size.minDimension
        val stroke = androidx.compose.ui.graphics.Stroke(
            width = strokeWidth.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
        val fill = androidx.compose.ui.graphics.Fill
        fun p(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(w * x, h * y)

        when (glyph) {
            Glyph.STUDIO -> {
                // Monitor with play
                drawRoundRect(stroke, color = tint, topLeft = p(0.15f, 0.15f), bottomRight = p(0.85f, 0.85f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(2.dp))
                drawLine(stroke, color = tint, start = p(0.5f, 0.85f), end = p(0.5f, 0.95f), strokeWidth = strokeWidth)
                drawLine(stroke, color = tint, start = p(0.35f, 0.95f), end = p(0.65f, 0.95f), strokeWidth = strokeWidth)
                // Play triangle
                val cx = w * 0.5f; val cy = h * 0.5f; val r = s * 0.18f
                drawPath(stroke, color = tint) {
                    moveTo(p(0.5f - r * 0.6f, 0.5f - r))
                    lineTo(p(0.5f - r * 0.6f, 0.5f + r))
                    lineTo(p(0.5f + r, 0.5f))
                    close()
                }
            }
            Glyph.SCENES -> {
                // Stack of 3 rectangles
                drawRoundRect(stroke, color = tint, topLeft = p(0.2f, 0.2f), bottomRight = p(0.8f, 0.5f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
                drawRoundRect(stroke, color = tint, topLeft = p(0.25f, 0.35f), bottomRight = p(0.85f, 0.65f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
                drawRoundRect(stroke, color = tint, topLeft = p(0.3f, 0.5f), bottomRight = p(0.9f, 0.8f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
            }
            Glyph.SOURCES -> {
                // Three shapes: square, circle, triangle
                drawRoundRect(stroke, color = tint, topLeft = p(0.1f, 0.15f), bottomRight = p(0.4f, 0.45f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
                drawCircle(stroke, color = tint, center = p(0.75f, 0.3f), radius = s * 0.15f)
                drawPath(stroke, color = tint) {
                    moveTo(p(0.5f, 0.65f))
                    lineTo(p(0.35f, 0.9f))
                    lineTo(p(0.65f, 0.9f))
                    close()
                }
            }
            Glyph.REMOTE -> {
                // Phone with signal
                drawRoundRect(stroke, color = tint, topLeft = p(0.3f, 0.1f), bottomRight = p(0.7f, 0.9f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(4.dp))
                drawPath(stroke, color = tint) {
                    moveTo(p(0.75f, 0.3f))
                    lineTo(p(0.9f, 0.2f))
                    moveTo(p(0.75f, 0.4f))
                    lineTo(p(0.9f, 0.25f))
                    moveTo(p(0.75f, 0.5f))
                    lineTo(p(0.9f, 0.3f))
                }
            }
            Glyph.RECORDINGS -> {
                // File with play
                drawPath(stroke, color = tint) {
                    moveTo(p(0.25f, 0.15f))
                    lineTo(p(0.55f, 0.15f))
                    lineTo(p(0.75f, 0.3f))
                    lineTo(p(0.75f, 0.85f))
                    lineTo(p(0.25f, 0.85f))
                    close()
                }
                val cx = w * 0.5f; val cy = h * 0.5f; val r = s * 0.15f
                drawPath(stroke, color = tint) {
                    moveTo(p(0.5f - r * 0.6f, 0.5f - r))
                    lineTo(p(0.5f - r * 0.6f, 0.5f + r))
                    lineTo(p(0.5f + r, 0.5f))
                    close()
                }
            }
            Glyph.SETTINGS -> {
                // Gear
                val cx = w * 0.5f; val cy = h * 0.5f; val r = s * 0.3f
                drawCircle(stroke, color = tint, center = p(0.5f, 0.5f), radius = r)
                drawCircle(stroke, color = tint, center = p(0.5f, 0.5f), radius = r * 0.4f)
                repeat(8) { i ->
                    val angle = (i * 45f) * androidx.compose.ui.unit.math.PI / 180f
                    val x1 = cx + (r * 0.5f) * androidx.compose.ui.unit.math.cos(angle)
                    val y1 = cy + (r * 0.5f) * androidx.compose.ui.unit.math.sin(angle)
                    val x2 = cx + r * androidx.compose.ui.unit.math.cos(angle)
                    val y2 = cy + r * androidx.compose.ui.unit.math.sin(angle)
                    drawLine(stroke, color = tint, start = androidx.compose.ui.geometry.Offset(x1, y1), end = androidx.compose.ui.geometry.Offset(x2, y2), strokeWidth = strokeWidth)
                }
            }
            Glyph.EYE -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.5f, 0.1f))
                    cubicTo(p(0.85f, 0.1f), p(0.9f, 0.5f), p(0.5f, 0.9f))
                    cubicTo(p(0.1f, 0.9f), p(0.15f, 0.5f), p(0.5f, 0.1f))
                }
                drawCircle(stroke, color = tint, center = p(0.5f, 0.5f), radius = s * 0.18f)
            }
            Glyph.EYE_OFF -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.5f, 0.1f))
                    cubicTo(p(0.85f, 0.1f), p(0.9f, 0.5f), p(0.5f, 0.9f))
                    cubicTo(p(0.1f, 0.9f), p(0.15f, 0.5f), p(0.5f, 0.1f))
                }
                drawCircle(stroke, color = tint, center = p(0.5f, 0.5f), radius = s * 0.18f)
                drawLine(stroke, color = tint, start = p(0.2f, 0.2f), end = p(0.8f, 0.8f), strokeWidth = strokeWidth)
            }
            Glyph.LOCK -> {
                drawRoundRect(stroke, color = tint, topLeft = p(0.3f, 0.45f), bottomRight = p(0.7f, 0.85f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
                drawPath(stroke, color = tint) {
                    moveTo(p(0.35f, 0.45f))
                    lineTo(p(0.35f, 0.3f))
                    quadraticBezierTo(p(0.35f, 0.2f), p(0.5f, 0.2f))
                    quadraticBezierTo(p(0.65f, 0.2f), p(0.65f, 0.3f))
                    lineTo(p(0.65f, 0.45f))
                }
            }
            Glyph.UNLOCK -> {
                drawRoundRect(stroke, color = tint, topLeft = p(0.3f, 0.45f), bottomRight = p(0.7f, 0.85f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
                drawPath(stroke, color = tint) {
                    moveTo(p(0.5f, 0.3f))
                    lineTo(p(0.5f, 0.45f))
                }
                drawPath(stroke, color = tint) {
                    moveTo(p(0.35f, 0.45f))
                    lineTo(p(0.35f, 0.3f))
                    quadraticBezierTo(p(0.35f, 0.2f), p(0.5f, 0.2f))
                    quadraticBezierTo(p(0.65f, 0.2f), p(0.65f, 0.3f))
                    lineTo(p(0.65f, 0.45f))
                }
                drawLine(stroke, color = tint, start = p(0.3f, 0.3f), end = p(0.7f, 0.3f), strokeWidth = strokeWidth)
            }
            Glyph.DRAG -> {
                repeat(3) { i ->
                    val y = 0.25f + i * 0.25f
                    drawCircle(stroke, color = tint, center = p(0.3f, y), radius = s * 0.06f)
                    drawCircle(stroke, color = tint, center = p(0.7f, y), radius = s * 0.06f)
                }
            }
            Glyph.MIC -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.5f, 0.15f))
                    lineTo(p(0.5f, 0.55f))
                    quadraticBezierTo(p(0.5f, 0.7f), p(0.35f, 0.8f))
                    lineTo(p(0.35f, 0.85f))
                    lineTo(p(0.65f, 0.85f))
                    lineTo(p(0.65f, 0.8f))
                    quadraticBezierTo(p(0.5f, 0.7f), p(0.5f, 0.55f))
                }
                drawLine(stroke, color = tint, start = p(0.35f, 0.8f), end = p(0.35f, 0.9f), strokeWidth = strokeWidth)
                drawLine(stroke, color = tint, start = p(0.65f, 0.8f), end = p(0.65f, 0.9f), strokeWidth = strokeWidth)
            }
            Glyph.MIC_OFF -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.5f, 0.15f))
                    lineTo(p(0.5f, 0.55f))
                    quadraticBezierTo(p(0.5f, 0.7f), p(0.35f, 0.8f))
                    lineTo(p(0.35f, 0.85f))
                    lineTo(p(0.65f, 0.85f))
                    lineTo(p(0.65f, 0.8f))
                    quadraticBezierTo(p(0.5f, 0.7f), p(0.5f, 0.55f))
                }
                drawLine(stroke, color = tint, start = p(0.35f, 0.8f), end = p(0.35f, 0.9f), strokeWidth = strokeWidth)
                drawLine(stroke, color = tint, start = p(0.65f, 0.8f), end = p(0.65f, 0.9f), strokeWidth = strokeWidth)
                drawLine(stroke, color = tint, start = p(0.2f, 0.2f), end = p(0.8f, 0.8f), strokeWidth = strokeWidth)
            }
            Glyph.PAUSE -> {
                drawRoundRect(fill, color = tint, topLeft = p(0.25f, 0.2f), bottomRight = p(0.45f, 0.8f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
                drawRoundRect(fill, color = tint, topLeft = p(0.55f, 0.2f), bottomRight = p(0.75f, 0.8f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
            }
            Glyph.STOP -> {
                drawRoundRect(fill, color = tint, topLeft = p(0.3f, 0.3f), bottomRight = p(0.7f, 0.7f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.5.dp))
            }
            Glyph.RECORD -> {
                drawCircle(fill, color = tint, center = p(0.5f, 0.5f), radius = s * 0.3f)
            }
            Glyph.PLAY -> {
                val cx = w * 0.5f; val cy = h * 0.5f; val r = s * 0.25f
                drawPath(fill, color = tint) {
                    moveTo(p(0.5f - r * 0.6f, 0.5f - r))
                    lineTo(p(0.5f - r * 0.6f, 0.5f + r))
                    lineTo(p(0.5f + r, 0.5f))
                    close()
                }
            }
            Glyph.SCREEN -> {
                drawRoundRect(stroke, color = tint, topLeft = p(0.15f, 0.15f), bottomRight = p(0.85f, 0.85f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(2.dp))
                drawLine(stroke, color = tint, start = p(0.5f, 0.85f), end = p(0.5f, 0.95f), strokeWidth = strokeWidth)
                drawLine(stroke, color = tint, start = p(0.35f, 0.95f), end = p(0.65f, 0.95f), strokeWidth = strokeWidth)
            }
            Glyph.TEXT -> {
                val cx = w * 0.5f; val cy = h * 0.5f
                drawPath(stroke, color = tint) {
                    moveTo(p(0.2f, 0.2f))
                    lineTo(p(0.8f, 0.2f))
                    moveTo(p(0.2f, 0.5f))
                    lineTo(p(0.6f, 0.5f))
                    moveTo(p(0.2f, 0.8f))
                    lineTo(p(0.7f, 0.8f))
                }
            }
            Glyph.IMAGE -> {
                drawRoundRect(stroke, color = tint, topLeft = p(0.2f, 0.2f), bottomRight = p(0.8f, 0.8f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
                drawPath(stroke, color = tint) {
                    moveTo(p(0.3f, 0.4f))
                    lineTo(p(0.45f, 0.25f))
                    lineTo(p(0.55f, 0.5f))
                    lineTo(p(0.7f, 0.35f))
                }
                drawCircle(stroke, color = tint, center = p(0.7f, 0.3f), radius = s * 0.08f)
            }
            Glyph.SHAPE -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.5f, 0.15f))
                    lineTo(p(0.85f, 0.5f))
                    lineTo(p(0.5f, 0.85f))
                    lineTo(p(0.15f, 0.5f))
                    close()
                }
            }
            Glyph.COLOR -> {
                drawCircle(stroke, color = tint, center = p(0.5f, 0.5f), radius = s * 0.3f)
                drawPath(stroke, color = tint) {
                    moveTo(p(0.3f, 0.5f))
                    lineTo(p(0.7f, 0.5f))
                }
            }
            Glyph.CHEVRON_DOWN -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.2f, 0.35f))
                    lineTo(p(0.5f, 0.65f))
                    lineTo(p(0.8f, 0.35f))
                }
            }
            Glyph.CHEVRON_RIGHT -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.35f, 0.2f))
                    lineTo(p(0.65f, 0.5f))
                    lineTo(p(0.35f, 0.8f))
                }
            }
            Glyph.CLOSE -> {
                drawLine(stroke, color = tint, start = p(0.2f, 0.2f), end = p(0.8f, 0.8f), strokeWidth = strokeWidth)
                drawLine(stroke, color = tint, start = p(0.8f, 0.2f), end = p(0.2f, 0.8f), strokeWidth = strokeWidth)
            }
            Glyph.ADD -> {
                drawLine(stroke, color = tint, start = p(0.5f, 0.2f), end = p(0.5f, 0.8f), strokeWidth = strokeWidth)
                drawLine(stroke, color = tint, start = p(0.2f, 0.5f), end = p(0.8f, 0.5f), strokeWidth = strokeWidth)
            }
            Glyph.EDIT -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.7f, 0.15f))
                    lineTo(p(0.85f, 0.3f))
                    lineTo(p(0.3f, 0.85f))
                    lineTo(p(0.15f, 0.7f))
                    close()
                }
                drawLine(stroke, color = tint, start = p(0.2f, 0.8f), end = p(0.35f, 0.65f), strokeWidth = strokeWidth)
            }
            Glyph.DELETE -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.25f, 0.25f))
                    lineTo(p(0.35f, 0.15f))
                    lineTo(p(0.65f, 0.15f))
                    lineTo(p(0.75f, 0.25f))
                    lineTo(p(0.75f, 0.85f))
                    lineTo(p(0.25f, 0.85f))
                    close()
                }
                drawLine(stroke, color = tint, start = p(0.4f, 0.15f), end = p(0.4f, 0.75f), strokeWidth = strokeWidth)
                drawLine(stroke, color = tint, start = p(0.6f, 0.15f), end = p(0.6f, 0.75f), strokeWidth = strokeWidth)
            }
            Glyph.LAYERS -> {
                drawRoundRect(stroke, color = tint, topLeft = p(0.15f, 0.1f), bottomRight = p(0.5f, 0.5f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
                drawRoundRect(stroke, color = tint, topLeft = p(0.5f, 0.5f), bottomRight = p(0.85f, 0.9f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
            }
            Glyph.FULLSCREEN -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.2f, 0.2f))
                    lineTo(p(0.2f, 0.4f))
                    lineTo(p(0.4f, 0.4f))
                    moveTo(p(0.8f, 0.2f))
                    lineTo(p(0.6f, 0.2f))
                    lineTo(p(0.6f, 0.4f))
                    moveTo(p(0.2f, 0.8f))
                    lineTo(p(0.2f, 0.6f))
                    lineTo(p(0.4f, 0.6f))
                    moveTo(p(0.8f, 0.8f))
                    lineTo(p(0.6f, 0.8f))
                    lineTo(p(0.6f, 0.6f))
                }
            }
            Glyph.BATTERY -> {
                drawRoundRect(stroke, color = tint, topLeft = p(0.15f, 0.3f), bottomRight = p(0.85f, 0.7f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
                drawRect(stroke, color = tint, topLeft = p(0.85f, 0.4f), bottomRight = p(0.9f, 0.6f))
            }
            Glyph.WIFI -> {
                repeat(3) { i ->
                    val inset = i * 0.15f
                    drawPath(stroke, color = tint) {
                        moveTo(p(0.5f - 0.3f + inset, 0.7f))
                        quadraticBezierTo(p(0.5f, 0.3f - inset), p(0.5f + 0.3f - inset, 0.7f))
                    }
                }
                drawCircle(fill, color = tint, center = p(0.5f, 0.7f), radius = s * 0.05f)
            }
            Glyph.VOLUME -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.2f, 0.6f))
                    lineTo(p(0.4f, 0.3f))
                    lineTo(p(0.7f, 0.3f))
                    lineTo(p(0.85f, 0.6f))
                }
                drawPath(stroke, color = tint) {
                    moveTo(p(0.85f, 0.3f))
                    quadraticBezierTo(p(0.95f, 0.45f), p(0.85f, 0.6f))
                }
                drawPath(stroke, color = tint) {
                    moveTo(p(0.85f, 0.45f))
                    quadraticBezierTo(p(1.0f, 0.5f), p(0.85f, 0.55f))
                }
            }
            Glyph.LINK -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.25f, 0.5f))
                    cubicTo(p(0.25f, 0.25f), p(0.5f, 0.25f), p(0.5f, 0.5f))
                }
                drawPath(stroke, color = tint) {
                    moveTo(p(0.75f, 0.5f))
                    cubicTo(p(0.75f, 0.75f), p(0.5f, 0.75f), p(0.5f, 0.5f))
                }
                drawCircle(fill, color = tint, center = p(0.25f, 0.5f), radius = s * 0.06f)
                drawCircle(fill, color = tint, center = p(0.75f, 0.5f), radius = s * 0.06f)
            }
            Glyph.QR -> {
                drawRoundRect(stroke, color = tint, topLeft = p(0.2f, 0.2f), bottomRight = p(0.8f, 0.8f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
                drawRect(fill, color = tint, topLeft = p(0.25f, 0.25f), bottomRight = p(0.4f, 0.4f))
                drawRect(fill, color = tint, topLeft = p(0.6f, 0.25f), bottomRight = p(0.75f, 0.4f))
                drawRect(fill, color = tint, topLeft = p(0.25f, 0.6f), bottomRight = p(0.4f, 0.75f))
                drawRect(fill, color = tint, topLeft = p(0.35f, 0.35f), bottomRight = p(0.45f, 0.45f))
            }
            Glyph.CHECK -> {
                drawPath(stroke, color = tint, strokeWidth = strokeWidth * 1.5f) {
                    moveTo(p(0.2f, 0.5f))
                    lineTo(p(0.45f, 0.7f))
                    lineTo(p(0.8f, 0.3f))
                }
            }
            Glyph.ARROW_UP -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.5f, 0.2f))
                    lineTo(p(0.8f, 0.5f))
                    lineTo(p(0.2f, 0.5f))
                    close()
                }
            }
            Glyph.ARROW_DOWN -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.5f, 0.8f))
                    lineTo(p(0.8f, 0.5f))
                    lineTo(p(0.2f, 0.5f))
                    close()
                }
            }
            Glyph.MORE -> {
                repeat(3) { i ->
                    val y = 0.3f + i * 0.2f
                    drawCircle(fill, color = tint, center = p(0.5f, y), radius = s * 0.07f)
                }
            }
            Glyph.SHARE -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.5f, 0.15f))
                    lineTo(p(0.85f, 0.5f))
                    lineTo(p(0.5f, 0.85f))
                }
                drawCircle(stroke, color = tint, center = p(0.25f, 0.3f), radius = s * 0.08f)
                drawCircle(stroke, color = tint, center = p(0.25f, 0.7f), radius = s * 0.08f)
                drawLine(stroke, color = tint, start = p(0.17f, 0.3f), end = p(0.17f, 0.7f), strokeWidth = strokeWidth)
            }
            Glyph.CAMERA -> {
                drawRoundRect(stroke, color = tint, topLeft = p(0.2f, 0.3f), bottomRight = p(0.8f, 0.85f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(2.dp))
                drawCircle(stroke, color = tint, center = p(0.5f, 0.55f), radius = s * 0.2f)
                drawCircle(fill, color = tint, center = p(0.5f, 0.55f), radius = s * 0.08f)
            }
            Glyph.SIGNAL -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.3f, 0.7f))
                    lineTo(p(0.5f, 0.3f))
                    lineTo(p(0.7f, 0.7f))
                }
                drawCircle(fill, color = tint, center = p(0.5f, 0.7f), radius = s * 0.07f)
            }
            Glyph.STORAGE -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.2f, 0.3f))
                    lineTo(p(0.2f, 0.8f))
                    lineTo(p(0.8f, 0.8f))
                    lineTo(p(0.8f, 0.3f))
                    close()
                }
                drawLine(stroke, color = tint, start = p(0.2f, 0.45f), end = p(0.8f, 0.45f), strokeWidth = strokeWidth)
            }
            Glyph.SPEED -> {
                drawPath(stroke, color = tint) {
                    moveTo(p(0.5f, 0.15f))
                    lineTo(p(0.85f, 0.5f))
                    lineTo(p(0.5f, 0.85f))
                    lineTo(p(0.15f, 0.5f))
                    close()
                }
            }
            Glyph.MEMORY -> {
                drawRoundRect(stroke, color = tint, topLeft = p(0.25f, 0.2f), bottomRight = p(0.75f, 0.8f), cornerRadius = androidx.compose.ui.graphics.CornerRadius(1.dp))
                drawRect(stroke, color = tint, topLeft = p(0.25f, 0.1f), bottomRight = p(0.75f, 0.25f))
                drawLine(stroke, color = tint, start = p(0.4f, 0.4f), end = p(0.4f, 0.7f), strokeWidth = strokeWidth)
                drawLine(stroke, color = tint, start = p(0.6f, 0.4f), end = p(0.6f, 0.7f), strokeWidth = strokeWidth)
            }
        }
    }
}

// ═══════════════════════════════════════════════
// UTILITIES
// ═══════════════════════════════════════════════

fun formatDuration(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    val decimals = if (index >= 2 && value < 10.0) 1 else 0
    return String.format(Locale.US, "%.${decimals}f %s", value, units[index])
}

fun percentString(value: Float): String = "${(value * 100f).roundToInt()}%"