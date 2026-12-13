package com.vanta.live.ui.live

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.auth.CreatedBroadcast
import com.vanta.live.auth.LiveStreamDraft
import com.vanta.live.auth.StreamAspect
import com.vanta.live.auth.StreamPrivacy
import com.vanta.live.model.Scene
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.theme.Vanta
import com.vanta.live.ui.theme.VantaDisplay

/**
 * Real livestream creation form. It only exposes fields YouTube actually
 * accepts; the resulting broadcast is created through the Data API by the
 * caller. Validation is local and honest.
 */
@Composable
fun NewLivestreamScreen(
    scenes: List<Scene>,
    activeSceneId: String?,
    defaultPrivacy: StreamPrivacy,
    defaultAspect: StreamAspect,
    creating: Boolean,
    error: String?,
    onBack: () -> Unit,
    onCreate: (LiveStreamDraft) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Vanta.colors
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var privacy by rememberSaveable { mutableStateOf(defaultPrivacy) }
    var aspect by rememberSaveable { mutableStateOf(defaultAspect) }
    var sceneId by rememberSaveable(activeSceneId) { mutableStateOf(activeSceneId) }
    var madeForKids by rememberSaveable { mutableStateOf(false) }

    val titleValid = title.trim().length in 1..100
    val canCreate = titleValid && !creating

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        LiveTopBar(title = "New Livestream", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            FormLabel("Stream details")
            LiveTextField(
                value = title,
                onValueChange = { if (it.length <= 100) title = it },
                label = "Title",
                placeholder = "What are you streaming today?",
                singleLine = true,
                supporting = "${title.length}/100 · shown on YouTube",
            )
            LiveTextField(
                value = description,
                onValueChange = { if (it.length <= 5000) description = it },
                label = "Description",
                placeholder = "Tell viewers what to expect",
                singleLine = false,
                minLines = 3,
            )

            FormLabel("Visibility")
            SegmentedRow(
                options = StreamPrivacy.entries.map { it.label() to it },
                selected = privacy,
                onSelect = { privacy = it },
            )
            Hint("Unlisted keeps the broadcast reachable by link only. Private is visible only to you.")

            FormLabel("Format")
            SegmentedRow(
                options = StreamAspect.entries.map { it.label to it },
                selected = aspect,
                onSelect = { aspect = it },
            )
            Hint(
                if (aspect == StreamAspect.PORTRAIT) {
                    "9:16 portrait is best for Shorts and mobile-first audiences."
                } else {
                    "16:9 landscape matches standard YouTube live players."
                },
            )

            FormLabel("Scene")
            if (scenes.isEmpty()) {
                EmptyInline("No scenes yet. Create one from the Scenes tab first.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    scenes.forEach { scene ->
                        SceneChoice(
                            name = scene.name,
                            selected = scene.id == sceneId,
                            onClick = { sceneId = scene.id },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { madeForKids = !madeForKids }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, colors.borderStrong, RoundedCornerShape(6.dp))
                        .background(if (madeForKids) colors.accent else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    if (madeForKids) {
                        VantaIcon(
                            glyph = Glyph.CHECK,
                            modifier = Modifier.size(14.dp),
                            tint = colors.onAccent,
                            strokeWidth = 2.dp,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Made for kids",
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            if (error != null) {
                ErrorInline(error)
            }

            PrimaryButton(
                text = if (creating) "Creating broadcast…" else "Create broadcast",
                enabled = canCreate,
                loading = creating,
                onClick = {
                    onCreate(
                        LiveStreamDraft(
                            title = title.trim(),
                            description = description.trim(),
                            privacy = privacy,
                            aspect = aspect,
                            sceneId = sceneId,
                            madeForKids = madeForKids,
                        ),
                    )
                },
            )
            Hint("VANTA creates the broadcast and stream on your channel, then shows you the RTMP details.")
            Spacer(Modifier.height(12.dp))
        }
    }
}

/**
 * Post-creation control surface. It shows the real RTMP endpoint and key and
 * can end the broadcast through the API. It deliberately does not claim to
 * encode video on-device: external encoders can use these details today.
 */
@Composable
fun LiveControlScreen(
    broadcast: CreatedBroadcast,
    ending: Boolean,
    endError: String?,
    onEnd: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Vanta.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var keyVisible by rememberSaveable { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        LiveTopBar(title = "Broadcast", onBack = onBack)
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(colors.live),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "READY TO GO LIVE",
                    color = colors.live,
                    style = VantaDisplay.section,
                )
            }
            Text(
                text = broadcast.title,
                color = colors.textPrimary,
                style = VantaDisplay.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Created on YouTube in ${broadcast.aspect.label}. Copy the server URL and stream key into your encoder, or wait for on-device streaming to be enabled.",
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )

            SectionCard {
                CopyRow(
                    label = "Stream URL",
                    value = broadcast.rtmpUrl,
                    onCopy = {
                        clipboard.setText(AnnotatedString(broadcast.rtmpUrl))
                    },
                )
                HorizontalDivider(color = colors.border)
                CopyRow(
                    label = "Stream key",
                    value = if (keyVisible) broadcast.streamKey else "•".repeat(24),
                    onCopy = {
                        clipboard.setText(AnnotatedString(broadcast.streamKey))
                    },
                    trailing = {
                        Text(
                            text = if (keyVisible) "Hide" else "Show",
                            color = colors.accent,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { keyVisible = !keyVisible }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    },
                )
                if (broadcast.watchUrl != null) {
                    HorizontalDivider(color = colors.border)
                    CopyRow(
                        label = "Watch page",
                        value = broadcast.watchUrl,
                        onCopy = { clipboard.setText(AnnotatedString(broadcast.watchUrl)) },
                        trailing = {
                            Text(
                                text = "Open",
                                color = colors.accent,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(broadcast.watchUrl)),
                                            )
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        },
                    )
                }
            }

            Hint("Keep the stream key private. Anyone with it can broadcast to your channel.")

            SectionCard {
                Text(
                    text = "On-device streaming",
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "This build creates the YouTube broadcast and prepares the stream, but the camera encoder is not connected yet. Use OBS or another encoder with the details above until it ships.",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            if (endError != null) ErrorInline(endError)

            PrimaryButton(
                text = if (ending) "Ending…" else "End broadcast",
                enabled = !ending,
                loading = ending,
                destructive = true,
                onClick = { confirmEnd = true },
            )
            TextButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Done", color = colors.textSecondary)
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            containerColor = colors.surfaceElevated,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("End broadcast?") },
            text = { Text("This transitions the YouTube broadcast to complete. You can start a new one from your profile.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmEnd = false
                        onEnd()
                    },
                ) { Text("End", color = colors.live) }
            },
            dismissButton = {
                TextButton(onClick = { confirmEnd = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Local building blocks (kept here so new screens share one coherent style)
// ---------------------------------------------------------------------------

@Composable
private fun LiveTopBar(title: String, onBack: () -> Unit) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.surface)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            VantaIcon(
                glyph = Glyph.CHEVRON_RIGHT,
                modifier = Modifier.size(20.dp).rotate(180f),
                tint = colors.textPrimary,
                strokeWidth = 2.dp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            color = colors.textPrimary,
            style = VantaDisplay.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FormLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = Vanta.colors.textTertiary,
        style = VantaDisplay.section,
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        color = Vanta.colors.textTertiary,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun LiveTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    singleLine: Boolean,
    minLines: Int = 1,
    supporting: String? = null,
) {
    val colors = Vanta.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = { Text(placeholder, color = colors.textTertiary) },
        singleLine = singleLine,
        minLines = minLines,
        supportingText = supporting?.let { { Text(it, color = colors.textTertiary) } },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
        ),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.border,
            focusedLabelColor = colors.accent,
            unfocusedLabelColor = colors.textSecondary,
            cursorColor = colors.accent,
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface,
        ),
    )
}

@Composable
private fun <T> SegmentedRow(
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (label, value) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) colors.accent else colors.surface)
                    .border(
                        width = if (isSelected) 0.dp else 1.dp,
                        color = if (isSelected) Color.Transparent else colors.border,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable { onSelect(value) }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (isSelected) colors.onAccent else colors.textSecondary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun SceneChoice(name: String, selected: Boolean, onClick: () -> Unit) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.surfaceStrong else colors.surface)
            .border(
                1.dp,
                if (selected) colors.accent else colors.border,
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            color = colors.textPrimary,
            style = VantaDisplay.sceneName,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            VantaIcon(
                glyph = Glyph.CHECK,
                modifier = Modifier.size(18.dp),
                tint = colors.accent,
                strokeWidth = 2.dp,
            )
        }
    }
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = Vanta.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 6.dp),
        content = content,
    )
}

@Composable
private fun CopyRow(
    label: String,
    value: String,
    onCopy: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = Vanta.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label.uppercase(),
                color = colors.textTertiary,
                style = VantaDisplay.section,
                modifier = Modifier.weight(1f),
            )
            trailing?.invoke()
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = value,
                color = colors.textPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Copy",
                color = colors.accent,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCopy)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun PrimaryButton(
    text: String,
    enabled: Boolean,
    loading: Boolean,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = Vanta.colors
    val background = when {
        destructive -> colors.live
        enabled -> colors.accent
        else -> colors.surfaceStrong
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = if (destructive) Color.White else colors.onAccent,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = text,
            color = if (destructive || enabled) Color.White else colors.textTertiary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ErrorInline(message: String) {
    val colors = Vanta.colors
    Text(
        text = message,
        color = colors.live,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.live.copy(alpha = 0.08f))
            .padding(12.dp),
    )
}

@Composable
private fun EmptyInline(message: String) {
    Text(
        text = message,
        color = Vanta.colors.textSecondary,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Vanta.colors.surface)
            .padding(14.dp),
    )
}

private fun StreamPrivacy.label(): String = when (this) {
    StreamPrivacy.PUBLIC -> "Public"
    StreamPrivacy.UNLISTED -> "Unlisted"
    StreamPrivacy.PRIVATE -> "Private"
}
