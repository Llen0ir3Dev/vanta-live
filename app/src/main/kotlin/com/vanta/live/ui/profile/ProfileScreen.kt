package com.vanta.live.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.vanta.live.auth.BroadcastHistoryItem
import com.vanta.live.auth.BroadcastStatus
import com.vanta.live.auth.ChannelProfile
import com.vanta.live.auth.DashboardState
import com.vanta.live.auth.LivestreamStats
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.theme.Vanta
import com.vanta.live.ui.theme.VantaDisplay
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Teal fallback used when a channel avatar is missing or fails to load. */
private val AvatarFallbackTeal = Color(0xFF4EC9C9)

/**
 * Stateless profile dashboard. Every figure comes from [profile] or
 * [dashboard]; when the API cannot attribute a number an em dash and the
 * server-provided reason are shown instead of an invented value.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun ProfileScreen(
    profile: ChannelProfile?,
    dashboard: DashboardState,
    isRefreshing: Boolean,
    onNewLivestream: () -> Unit,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Vanta.colors
    val showProgress = isRefreshing || dashboard.loading
    val errorMessage = dashboard.error

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val profileCardHeight = maxOf(maxHeight * 0.22f, 168.dp)
        val historyMinHeight = maxOf(maxHeight * 0.30f, 180.dp)

        Column(modifier = Modifier.fillMaxSize()) {
            if (showProgress) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = colors.accent,
                    trackColor = colors.surface,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 20.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (errorMessage != null) {
                    InlineError(message = errorMessage, onRetry = onRetry)
                }

                ProfileHeaderCard(
                    profile = profile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(profileCardHeight),
                )

                StatsRow(stats = dashboard.stats)

                NewLivestreamButton(onClick = onNewLivestream)

                HistoryCard(
                    history = dashboard.history,
                    minHeight = historyMinHeight,
                )
            }
        }
    }
}

@Composable
private fun ProfileHeaderCard(
    profile: ChannelProfile?,
    modifier: Modifier = Modifier,
) {
    val colors = Vanta.colors

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surface)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (profile == null) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceStrong),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SkeletonBar(width = 132.dp, height = 20.dp)
                SkeletonBar(width = 96.dp, height = 32.dp)
                SkeletonBar(width = 60.dp, height = 12.dp)
            }
        } else {
            ProfileAvatar(profile)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.title.ifBlank { "YouTube channel" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))

                val subscriberCount = profile.subscriberCount
                when {
                    profile.subscriberCountHidden -> Text(
                        text = "Hidden",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                    )
                    subscriberCount != null -> Text(
                        text = formatCount(subscriberCount),
                        style = VantaDisplay.statLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                    )
                    else -> Text(
                        text = "—",
                        style = VantaDisplay.statLarge,
                        color = colors.textTertiary,
                    )
                }

                Text(
                    text = when {
                        profile.subscriberCountHidden -> "Subscribers hidden"
                        subscriberCount == null -> "Subscribers unavailable"
                        else -> "Subscribers"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary,
                )
            }
        }
    }
}

@Composable
private fun ProfileAvatar(profile: ChannelProfile) {
    val initial = profile.title.trim().take(1).uppercase(Locale.US).ifBlank { "?" }

    Box(
        modifier = Modifier
            .size(88.dp)
            .clip(CircleShape)
            .background(AvatarFallbackTeal)
            .semantics { contentDescription = "${profile.title} channel avatar" },
        contentAlignment = Alignment.Center,
    ) {
        // The initial remains visible until (or unless) the real avatar loads.
        Text(
            text = initial,
            color = Color.White,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
        )
        if (!profile.avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = profile.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@Composable
private fun SkeletonBar(width: Dp, height: Dp) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .background(Vanta.colors.surfaceStrong),
    )
}

@Composable
private fun StatsRow(stats: LivestreamStats) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatCard(
            label = "Views",
            value = stats.vantaViews,
            unavailableReason = stats.unavailableReason,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        StatCard(
            label = "Subs",
            value = stats.vantaSubscribersGained,
            unavailableReason = stats.unavailableReason,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun StatCard(
    label: String,
    value: Long?,
    unavailableReason: String?,
    modifier: Modifier = Modifier,
) {
    val colors = Vanta.colors

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .padding(horizontal = 14.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label.uppercase(Locale.US),
            style = VantaDisplay.section,
            color = colors.textTertiary,
            textAlign = TextAlign.Center,
        )

        if (value != null) {
            Text(
                text = formatCount(value),
                style = VantaDisplay.statLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Text(
                text = "VANTA-attributed",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textTertiary,
                textAlign = TextAlign.Center,
            )
        } else {
            Text(
                text = "—",
                style = VantaDisplay.statLarge,
                color = colors.textTertiary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = unavailableReason?.takeIf { it.isNotBlank() } ?: "Not available",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textTertiary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NewLivestreamButton(onClick: () -> Unit) {
    val colors = Vanta.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .clickable(
                role = Role.Button,
                onClickLabel = "Create a new livestream",
                onClick = onClick,
            )
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        VantaIcon(
            glyph = Glyph.ADD,
            modifier = Modifier.size(20.dp),
            tint = colors.textPrimary,
            strokeWidth = 2.dp,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "New Livestream",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
        )
    }
}

@Composable
private fun HistoryCard(
    history: List<BroadcastHistoryItem>,
    minHeight: Dp,
) {
    val colors = Vanta.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surface)
            .padding(16.dp),
    ) {
        Text(
            text = "LIVESTREAM HISTORY",
            style = VantaDisplay.section,
            color = colors.textTertiary,
        )
        Spacer(Modifier.height(12.dp))

        if (history.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = (minHeight - 78.dp).coerceAtLeast(120.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "No laststream",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Your VANTA livestreams will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                history.forEachIndexed { index, item ->
                    HistoryRow(item = item)
                    if (index != history.lastIndex) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = colors.border.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(item: BroadcastHistoryItem) {
    val colors = Vanta.colors
    val fallbackInitial = item.title.trim().take(1).uppercase(Locale.US).ifBlank { "?" }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(112.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(AvatarFallbackTeal),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = fallbackInitial,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            if (!item.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = "Thumbnail for ${item.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title.ifBlank { "Untitled livestream" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            val meta = listOfNotNull(
                formatBroadcastDate(item.startedAtIso),
                formatDurationMs(item.durationMs),
                item.viewCount?.let { "${formatCount(it)} views" },
            ).joinToString(" · ")

            if (meta.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (item.status == BroadcastStatus.LIVE) {
                Spacer(Modifier.height(6.dp))
                LiveStatusPill()
            }
        }
    }
}

@Composable
private fun LiveStatusPill(modifier: Modifier = Modifier) {
    val colors = Vanta.colors

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(colors.live.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(colors.live),
        )
        Text(
            text = "LIVE",
            style = MaterialTheme.typography.labelSmall,
            color = colors.live,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun InlineError(message: String, onRetry: () -> Unit) {
    val colors = Vanta.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.live.copy(alpha = 0.08f))
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onRetry,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = "Retry",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.live,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Formatting helpers
// ---------------------------------------------------------------------------

private val BroadcastDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

private fun formatBroadcastDate(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    val offsetDate = runCatching { OffsetDateTime.parse(iso) }.getOrNull()
    if (offsetDate != null) return offsetDate.format(BroadcastDateFormatter)
    return runCatching {
        Instant.parse(iso)
            .atZone(ZoneId.systemDefault())
            .format(BroadcastDateFormatter)
    }.getOrNull()
}

/** 1234 -> "1,234", 12_400 -> "12.4K", 100_000 -> "100K", 1_200_000 -> "1.2M". */
private fun formatCount(count: Long): String {
    if (count < 1_000L) return count.toString()
    if (count < 10_000L) return String.format(Locale.US, "%,d", count)

    val units = arrayOf("", "K", "M", "B", "T")
    var value = count.toDouble()
    var unitIndex = 0
    while (value >= 999.95 && unitIndex < units.lastIndex) {
        value /= 1_000.0
        unitIndex++
    }

    val number = String.format(Locale.US, "%.1f", value).removeSuffix(".0")
    return number + units[unitIndex]
}

private fun formatDurationMs(durationMs: Long?): String? {
    if (durationMs == null || durationMs <= 0L) return null
    val totalSeconds = durationMs / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
