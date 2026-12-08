package com.vanta.live.ui.components

import android.graphics.Color.parseColor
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.model.SourceType
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaFaint
import com.vanta.live.ui.theme.VantaGradients
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaOutline
import com.vanta.live.ui.theme.VantaPink
import com.vanta.live.ui.theme.VantaPurple
import com.vanta.live.ui.theme.VantaSurfaceHigh
import com.vanta.live.ui.theme.VantaSuccess
import com.vanta.live.ui.theme.VantaText
import com.vanta.live.ui.theme.VantaWarning
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun VantaPanel(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(VantaGradients.panel))
            .border(1.dp, VantaOutline, RoundedCornerShape(20.dp))
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text.uppercase(Locale.US),
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = VantaFaint,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
fun StatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = VantaText,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(VantaSurfaceHigh.copy(alpha = 0.65f))
            .border(1.dp, VantaOutline, RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = label.uppercase(Locale.US),
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = VantaFaint,
        )
        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    pulse: Boolean = false,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (pulse) color.copy(alpha = 0.9f) else color),
        )
        Text(
            text = text.uppercase(Locale.US),
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}

@Composable
fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val border = if (selected) VantaPurple.copy(alpha = 0.65f) else VantaOutline
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(50))
            .background(if (selected) VantaPurple.copy(alpha = 0.16f) else VantaSurfaceHigh.copy(alpha = 0.55f))
            .border(1.dp, border, RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
            color = when {
                !enabled -> VantaFaint
                selected -> VantaPurple
                else -> VantaMuted
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun VantaButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
    glyph: Glyph? = null,
) {
    val shape = RoundedCornerShape(14.dp)
    val background = if (primary) {
        Brush.horizontalGradient(listOf(VantaPurple, VantaCyan))
    } else {
        Brush.horizontalGradient(listOf(VantaSurfaceHigh, VantaSurfaceHigh))
    }
    val contentColor = if (primary) Color(0xFF11081F) else VantaText
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(background)
            .then(if (primary) Modifier else Modifier.border(1.dp, VantaOutline, shape))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (glyph != null) {
            VantaIcon(glyph, modifier = Modifier.size(16.dp), tint = contentColor, strokeWidth = 1.9.dp)
        }
        Text(
            text = text,
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun VantaIconButton(
    glyph: Glyph,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    tint: Color = VantaMuted,
    size: Dp = 36.dp,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(if (active) VantaPurple.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        VantaIcon(
            glyph = glyph,
            modifier = Modifier.size(size * 0.5f),
            tint = if (active) VantaPurple else tint,
        )
    }
}

@Composable
fun VantaSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueLabel: String,
    steps: Int = 0,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                color = VantaMuted,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueLabel,
                style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                color = VantaText,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = VantaPurple,
                activeTrackColor = VantaPurple.copy(alpha = 0.75f),
                inactiveTrackColor = VantaSurfaceHigh,
            ),
            modifier = Modifier.height(30.dp),
        )
    }
}

@Composable
fun InfoNote(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = VantaCyan,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.07f))
            .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent.copy(alpha = 0.8f)),
        )
        Text(
            text = text,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = VantaMuted,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun SourceTypeBadge(type: SourceType, modifier: Modifier = Modifier) {
    val accent = sourceAccent(type)
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.13f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when (type) {
            SourceType.SCREEN -> VantaIcon(Glyph.SCREEN, Modifier.size(18.dp), accent)
            SourceType.TEXT -> Text(
                "T",
                color = accent,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
            SourceType.COLOR -> Box(
                Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            SourceType.SHAPE -> VantaIcon(Glyph.SHAPE, Modifier.size(18.dp), accent)
            SourceType.IMAGE, SourceType.OVERLAY -> VantaIcon(Glyph.IMAGE, Modifier.size(18.dp), accent)
            SourceType.CAMERA -> VantaIcon(Glyph.CAMERA, Modifier.size(18.dp), accent)
            SourceType.REMOTE_CAMERA -> VantaIcon(Glyph.REMOTE, Modifier.size(18.dp), accent)
            else -> Text(
                type.title.take(1),
                color = accent,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
        }
    }
}

fun sourceAccent(type: SourceType): Color = when (type) {
    SourceType.SCREEN -> VantaCyan
    SourceType.TEXT -> VantaPurple
    SourceType.COLOR -> VantaPink
    SourceType.SHAPE -> Color(0xFF7CE7B0)
    SourceType.IMAGE, SourceType.OVERLAY -> Color(0xFFFFB86B)
    SourceType.CAMERA -> Color(0xFF8BC8FF)
    SourceType.REMOTE_CAMERA -> Color(0xFFB594FF)
    else -> VantaMuted
}

@Composable
fun EmptyState(
    glyph: Glyph,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(VantaPurple.copy(alpha = 0.11f)),
            contentAlignment = Alignment.Center,
        ) {
            VantaIcon(glyph, Modifier.size(24.dp), VantaPurple)
        }
        Text(
            text = title,
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            color = VantaText,
        )
        Text(
            text = body,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = VantaMuted,
            modifier = Modifier.fillMaxWidth(0.9f),
        )
        if (action != null) {
            Spacer(Modifier.height(2.dp))
            action()
        }
    }
}

fun parseHexColor(value: String, fallback: Color): Color = runCatching {
    Color(parseColor(value))
}.getOrDefault(fallback)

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

fun formatStorage(bytes: Long): String = formatBytes(bytes)

fun percentString(value: Float): String = "${(value * 100f).roundToInt()}%"

@Composable
fun VerticalDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(1.dp)
            .height(24.dp)
            .background(VantaOutline),
    )
}

@Composable
fun DarkSpacer(height: Dp = 8.dp) {
    Spacer(Modifier.height(height))
}

@Composable
fun LabelValue(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = VantaMuted,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
            color = VantaText,
            maxLines = 1,
        )
    }
}

/**
 * Real segmented level meter. [level] is a measured 0..1 value from AudioRecord
 * (either the idle microphone monitor or the recording engine).
 */
@Composable
fun AudioMeter(
    level: Float,
    modifier: Modifier = Modifier,
    segments: Int = 18,
) {
    val safe = level.coerceIn(0f, 1f)
    Row(
        modifier = modifier.height(18.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(segments) { index ->
            val threshold = (index + 1f) / segments
            val lit = safe >= threshold * 0.92f
            val zone = when {
                index < segments * 0.62f -> VantaSuccess
                index < segments * 0.82f -> VantaWarning
                else -> VantaCyan
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (index >= segments * 0.62f) 14.dp else 10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (lit) zone else VantaSurfaceHigh),
            )
        }
    }
}

@Composable
fun GradientActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: Glyph? = null,
    badge: String? = null,
    enabled: Boolean = true,
    height: Dp = 52.dp,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(Brush.horizontalGradient(VantaGradients.action))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (glyph != null) {
            VantaIcon(glyph, Modifier.size(20.dp), Color(0xFF10041C), strokeWidth = 2.dp)
            Spacer(Modifier.width(9.dp))
        }
        Text(
            text = text,
            color = Color(0xFF10041C),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
        )
        if (badge != null) {
            Spacer(Modifier.width(9.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF10041C).copy(alpha = 0.22f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
                Text(
                    text = badge,
                    color = Color(0xFF10041C),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
            }
        }
    }
}

@Composable
fun ToolButton(
    glyph: Glyph,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    accent: Color = VantaPurple,
    contentDescription: String = label,
) {
    Column(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.35f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { this.contentDescription = contentDescription }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(if (active) accent.copy(alpha = 0.2f) else VantaSurfaceHigh.copy(alpha = 0.8f))
                .border(
                    1.dp,
                    if (active) accent.copy(alpha = 0.65f) else VantaOutline,
                    RoundedCornerShape(13.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            VantaIcon(
                glyph = glyph,
                modifier = Modifier.size(19.dp),
                tint = if (active) accent else VantaMuted,
            )
        }
        Text(
            text = label.uppercase(Locale.US),
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = if (active) accent else VantaFaint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MiniChip(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = VantaCyan,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text = text.uppercase(Locale.US),
            color = color,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = horizontalPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
                color = VantaText,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = VantaMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun ToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                color = VantaText,
            )
            Text(
                text = description,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = VantaMuted,
            )
        }
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = VantaCyan,
                checkedTrackColor = VantaPurple.copy(alpha = 0.55f),
                uncheckedThumbColor = VantaMuted,
                uncheckedTrackColor = VantaSurfaceHigh,
            ),
        )
    }
}

@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(VantaOutline.copy(alpha = 0.7f)),
    )
}

