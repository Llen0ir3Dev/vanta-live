package com.vanta.live.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.StatFs
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanta.live.data.RecordingEntry
import com.vanta.live.ui.components.EmptyState
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.MiniChip
import com.vanta.live.ui.components.ScreenHeader
import com.vanta.live.ui.components.StatPill
import com.vanta.live.ui.components.VantaButton
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.components.VantaIconButton
import com.vanta.live.ui.components.VantaPanel
import com.vanta.live.ui.components.formatBytes
import com.vanta.live.ui.components.formatDuration
import com.vanta.live.ui.theme.VantaBorder
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaFaint
import com.vanta.live.ui.theme.VantaGradients
import com.vanta.live.ui.theme.VantaLive
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaSurface
import com.vanta.live.ui.theme.VantaText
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
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenHeader(
                title = "Library",
                subtitle = "Movies/VANTA Live • ${entries.size} recordings",
                trailing = {
                    VantaButton(
                        text = "Refresh",
                        onClick = { vm.refreshRecordings() },
                        primary = false,
                        glyph = Glyph.STORAGE,
                    )
                },
            )
        }
        item {
            VantaPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatPill(label = "Clips", value = entries.size.toString(), accent = VantaCyan)
                    StatPill(label = "Used", value = formatBytes(totalBytes))
                    StatPill(label = "Free", value = formatBytes(freeBytes))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Recordings are saved to your gallery as MP4 (H.264 + AAC). " +
                        "Deleting here also removes the gallery file.",
                    color = VantaMuted,
                    fontSize = 10.sp,
                )
            }
        }
        if (entries.isEmpty()) {
            item {
                VantaPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                    EmptyState(
                        glyph = Glyph.RECORDINGS,
                        title = "No recordings yet",
                        body = "Record your screen from the Studio. Clips appear here and in your gallery.",
                        action = {
                            VantaButton(
                                text = "Open Studio",
                                onClick = onGoToStudio,
                                glyph = Glyph.STUDIO,
                            )
                        },
                    )
                }
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                RecordingCard(
                    entry = entry,
                    dateLabel = dateFormat.format(Date(entry.createdAtMs)),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    onPlay = { openRecording(context, entry) },
                    onShare = { shareRecording(context, entry) },
                    onDelete = { deleteTarget = entry },
                )
            }
        }
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Delete ${target.displayName}?",
            message = "The MP4 is removed from VANTA Live and from your gallery. This cannot be undone.",
            onConfirm = {
                vm.deleteRecording(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun RecordingCard(
    entry: RecordingEntry,
    dateLabel: String,
    modifier: Modifier = Modifier,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    VantaPanel(modifier = modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(112.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(VantaGradients.screen))
                    .border(1.dp, VantaBorder, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                VantaIcon(Glyph.PLAY, Modifier.size(22.dp), VantaCyan)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(VantaSurface.copy(alpha = 0.85f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = formatDuration(entry.durationMs),
                        color = VantaText,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = entry.displayName,
                    color = VantaText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val spec = if (entry.width > 0 && entry.height > 0) {
                    "${entry.width}×${entry.height}"
                } else {
                    "MP4"
                }
                Text(
                    text = "$spec • ${entry.frameRate} fps • ${if (entry.audioEnabled) "AAC" else "muted"}",
                    color = VantaMuted,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$dateLabel • ${formatBytes(entry.sizeBytes)}",
                    color = VantaFaint,
                    fontSize = 9.sp,
                    maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    VantaIconButton(
                        glyph = Glyph.PLAY,
                        contentDescription = "Play ${entry.displayName}",
                        onClick = onPlay,
                        size = 30.dp,
                        tint = VantaCyan,
                    )
                    VantaIconButton(
                        glyph = Glyph.SHARE,
                        contentDescription = "Share ${entry.displayName}",
                        onClick = onShare,
                        size = 30.dp,
                    )
                    VantaIconButton(
                        glyph = Glyph.DELETE,
                        contentDescription = "Delete ${entry.displayName}",
                        onClick = onDelete,
                        size = 30.dp,
                        tint = VantaLive,
                    )
                    Spacer(Modifier.weight(1f))
                    if (entry.audioEnabled) {
                        MiniChip(text = "Audio", color = VantaCyan)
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
