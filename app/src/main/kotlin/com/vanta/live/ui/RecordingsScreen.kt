package com.vanta.live.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.StatFs
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanta.live.data.RecordingEntry
import com.vanta.live.ui.components.*
import com.vanta.live.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecordingsScreen(
    vm: StudioViewModel,
    onGoToStudio: () -> Unit,
) {
    val entries by vm.recordings.collectAsStateWithLifecycle()
    val recording by vm.recording.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var deleteTarget by remember { mutableStateOf<RecordingEntry?>(null) }

    LaunchedEffect(recording.savedUri, entries.size) {
        vm.refreshRecordings()
    }

    val totalBytes = entries.sumOf { it.sizeBytes }
    val freeBytes = remember(entries.size) { freeStorageBytes(context) }
    val dateFormat = remember { SimpleDateFormat("d MMM yyyy • HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            bottom = huge,
            start = screen,
            end = screen,
        ),
        verticalArrangement = Arrangement.spacedBy(section),
    ) {
        item {
            ScreenHeader(
                title = "Library",
                subtitle = "Movies/VANTA Live • ${entries.size} recordings",
                trailing = {
                    VantaButton(
                        text = "Refresh",
                        onClick = { vm.refreshRecordings() },
                        variant = ButtonVariant.Secondary,
                        size = ButtonSize.Small,
                        leadingIcon = { VantaIcon(Glyph.STORAGE, Modifier.size(16.dp), TextPrimary) },
                    )
                },
            )
        }

        item {
            VantaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(inlineSm),
                ) {
                    StatPill(label = "Clips", value = entries.size.toString(), accent = Cyan, variant = StatVariant.Subtle)
                    StatPill(label = "Used", value = formatBytes(totalBytes), variant = StatVariant.Subtle)
                    StatPill(label = "Free", value = formatBytes(freeBytes), variant = StatVariant.Subtle)
                }
                Spacer(Modifier.height(group))
                VantaText(
                    text = "Recordings are saved to your gallery as MP4 (H.264 + AAC). Deleting here also removes the gallery file.",
                    style = bodySmall,
                    color = TextTertiary,
                )
            }
        }

        if (entries.isEmpty()) {
            item {
                EmptyState(
                    icon = { VantaIcon(Glyph.RECORDINGS, Modifier.size(28.dp), Purple) },
                    title = "No recordings yet",
                    body = "Record your screen from the Studio. Clips appear here and in your gallery.",
                    action = {
                        VantaButton(
                            text = "Open Studio",
                            onClick = onGoToStudio,
                            variant = ButtonVariant.Primary,
                            size = ButtonSize.Medium,
                            leadingIcon = { VantaIcon(Glyph.STUDIO, Modifier.size(16.dp), TextInverse) },
                        )
                    },
                )
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                item {
                    RecordingCard(
                        entry = entry,
                        dateLabel = dateFormat.format(Date(entry.createdAtMs)),
                        onPlay = { openRecording(context, entry) },
                        onShare = { shareRecording(context, entry) },
                        onDelete = { deleteTarget = entry },
                    )
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Delete ${target.displayName}?",
            message = "The MP4 is removed from VANTA Live and from your gallery. This cannot be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                vm.deleteRecording(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
            destructive = true,
        )
    }
}

@Composable
private fun RecordingCard(
    entry: RecordingEntry,
    dateLabel: String,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    VantaCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(card))
                    .background(Brush.linearGradient(listOf(BackgroundSecondary, Background)))
                    .border(1.dp, Border, RoundedCornerShape(card)),
                contentAlignment = Alignment.Center,
            ) {
                VantaIcon(Glyph.PLAY, Modifier.size(24.dp), Cyan)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(xs)
                        .clip(RoundedCornerShape(sm))
                        .background(SurfaceOverlay.copy(alpha = 0.9f))
                        .padding(horizontal = inlineSm, vertical = xxs),
                ) {
                    VantaText(text = formatDuration(entry.durationMs), style = monoTiny, color = TextPrimary)
                }
            }
            Spacer(Modifier.width(group))
            Column(modifier = Modifier.weight(1f)) {
                VantaText(
                    text = entry.displayName,
                    style = labelLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val spec = if (entry.width > 0 && entry.height > 0) {
                    "${entry.width}×${entry.height}"
                } else {
                    "MP4"
                }
                VantaText(
                    text = "$spec • ${entry.frameRate} fps • ${if (entry.audioEnabled) "AAC" else "muted"}",
                    style = labelSmall,
                    color = TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                VantaText(
                    text = "$dateLabel • ${formatBytes(entry.sizeBytes)}",
                    style = labelSmall,
                    color = TextDisabled,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(xs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(xs),
                ) {
                    VantaIconButton(
                        onClick = onPlay,
                        variant = IconButtonVariant.Tonal,
                        contentDescription = "Play ${entry.displayName}",
                    ) {
                        VantaIcon(Glyph.PLAY, Modifier.size(18.dp), Cyan)
                    }
                    VantaIconButton(
                        onClick = onShare,
                        variant = IconButtonVariant.Standard,
                        contentDescription = "Share ${entry.displayName}",
                    ) {
                        VantaIcon(Glyph.SHARE, Modifier.size(18.dp), TextSecondary)
                    }
                    VantaIconButton(
                        onClick = onDelete,
                        variant = IconButtonVariant.Destructive,
                        contentDescription = "Delete ${entry.displayName}",
                    ) {
                        VantaIcon(Glyph.DELETE, Modifier.size(18.dp), Live)
                    }
                    Spacer(Modifier.weight(1f))
                    if (entry.audioEnabled) {
                        VantaChip(text = "Audio", variant = ChipVariant.Info)
                    }
                }
            }
        }
    }
}

private fun openRecording(context: Context, entry: RecordingEntry) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(entry.uri), "video/mp4")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(intent) }
        .onFailure {
            Toast.makeText(context, "No video player is installed.", Toast.LENGTH_SHORT).show()
        }
}

private fun shareRecording(context: Context, entry: RecordingEntry) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, Uri.parse(entry.uri))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(send, "Share recording"))
    }.onFailure {
        Toast.makeText(context, "Could not open a share target.", Toast.LENGTH_SHORT).show()
    }
}

private fun freeStorageBytes(context: Context): Long = runCatching {
    val directory = context.getExternalFilesDir(null) ?: context.filesDir
    StatFs(directory.absolutePath).availableBytes
}.getOrDefault(0L)