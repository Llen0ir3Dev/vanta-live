package com.vanta.live.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.model.SourceType
import com.vanta.live.ui.components.*
import com.vanta.live.ui.theme.*

private data class AddOption(
    val type: SourceType,
    val glyph: Glyph,
    val title: String,
    val body: String,
    val planned: Boolean,
)

private val addOptions = listOf(
    AddOption(SourceType.TEXT, Glyph.TEXT, "Text", "Titles, lower thirds and alerts", false),
    AddOption(SourceType.IMAGE, Glyph.IMAGE, "Image", "PNG, JPG or WebP overlay", false),
    AddOption(SourceType.COLOR, Glyph.COLOR, "Color", "Solid colour fill", false),
    AddOption(SourceType.SHAPE, Glyph.SHAPE, "Shape", "Rectangle or ellipse", false),
    AddOption(SourceType.CAMERA, Glyph.CAMERA, "Camera", "Front or rear camera", true),
    AddOption(SourceType.REMOTE_CAMERA, Glyph.REMOTE, "Remote Camera", "Pair a second phone over WebRTC", true),
    AddOption(SourceType.VIDEO, Glyph.PLAY, "Video", "Local video playback source", true),
    AddOption(SourceType.GIF, Glyph.IMAGE, "GIF", "Animated image overlays", true),
    AddOption(SourceType.BROWSER, Glyph.LINK, "Browser", "Web overlay source", true),
    AddOption(SourceType.AUDIO, Glyph.VOLUME, "Audio", "Extra audio input", true),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSourceSheet(
    onDismiss: () -> Unit,
    onAdd: (SourceType) -> Unit,
    onAddImage: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = screen, vertical = group),
            verticalArrangement = Arrangement.spacedBy(group),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    VantaText(text = "Add Source", style = headlineSmall, color = TextPrimary)
                    VantaText(text = "Screen capture is always the program canvas.", style = bodySmall, color = TextTertiary)
                }
                VantaChip(text = "V1 Ready", variant = ChipVariant.Info)
            }

            // Screen capture row
            VantaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SourceTypeBadge(SourceType.SCREEN)
                    Spacer(Modifier.width(inline))
                    Column(modifier = Modifier.weight(1f)) {
                        VantaText(text = "Screen Capture", style = labelLarge, color = TextPrimary)
                        VantaText(text = "Built in — mirrors your display while recording", style = labelSmall, color = TextTertiary)
                    }
                    VantaChip(text = "Always On", variant = ChipVariant.Info)
                }
            }

            // Add options grid
            addOptions.chunked(2).forEach { rowOptions ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(inlineSm),
                ) {
                    rowOptions.forEach { option ->
                        AddOptionTile(
                            option = option,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                when {
                                    option.planned -> Unit
                                    option.type == SourceType.IMAGE -> onAddImage()
                                    else -> onAdd(option.type)
                                }
                            },
                        )
                    }
                    if (rowOptions.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            VantaText(
                text = "Planned sources are visible for transparency and are disabled until their capture pipeline ships.",
                style = labelSmall,
                color = TextDisabled,
                modifier = Modifier.padding(vertical = xs),
            )
        }
    }
}

@Composable
private fun AddOptionTile(
    option: AddOption,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    VantaCard(
        modifier = modifier
            .alpha(if (option.planned) 0.45f else 1f)
            .clickable(enabled = !option.planned, onClick = onClick)
            .padding(group),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(card))
                    .background(if (option.planned) SurfaceHover else Cyan.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                VantaIcon(
                    glyph = option.glyph,
                    modifier = Modifier.size(18.dp),
                    tint = if (option.planned) TextDisabled else Cyan,
                )
            }
            Spacer(Modifier.width(inline))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VantaText(
                        text = option.title,
                        style = labelMedium,
                        color = if (option.planned) TextDisabled else TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (option.planned) {
                        Spacer(Modifier.width(inlineSm))
                        VantaChip(text = "Planned", variant = ChipVariant.Default)
                    }
                }
                VantaText(text = option.body, style = labelSmall, color = TextTertiary, maxLines = 2)
            }
        }
    }
}