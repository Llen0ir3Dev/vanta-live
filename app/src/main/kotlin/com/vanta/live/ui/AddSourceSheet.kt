package com.vanta.live.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.MiniChip
import com.vanta.live.ui.components.SourceTypeBadge
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.theme.VantaBorder
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaSurface
import com.vanta.live.ui.theme.VantaSurfaceElevated
import com.vanta.live.ui.theme.VantaText

private data class AddOption(
    val type: SourceType,
    val glyph: Glyph,
    val title: String,
    val body: String,
    val planned: Boolean,
)

private val addOptions = listOf(
    AddOption(
        type = SourceType.TEXT,
        glyph = Glyph.TEXT,
        title = "Text",
        body = "Titles, lower thirds and alerts",
        planned = false,
    ),
    AddOption(
        type = SourceType.IMAGE,
        glyph = Glyph.IMAGE,
        title = "Image",
        body = "PNG, JPG or WebP overlay",
        planned = false,
    ),
    AddOption(
        type = SourceType.COLOR,
        glyph = Glyph.COLOR,
        title = "Color",
        body = "Solid colour fill",
        planned = false,
    ),
    AddOption(
        type = SourceType.SHAPE,
        glyph = Glyph.SHAPE,
        title = "Shape",
        body = "Rectangle or ellipse",
        planned = false,
    ),
    AddOption(
        type = SourceType.CAMERA,
        glyph = Glyph.CAMERA,
        title = "Camera",
        body = "Front or rear camera",
        planned = true,
    ),
    AddOption(
        type = SourceType.REMOTE_CAMERA,
        glyph = Glyph.REMOTE,
        title = "Remote camera",
        body = "Pair a second phone over WebRTC",
        planned = true,
    ),
    AddOption(
        type = SourceType.VIDEO,
        glyph = Glyph.PLAY,
        title = "Video",
        body = "Local video playback source",
        planned = true,
    ),
    AddOption(
        type = SourceType.GIF,
        glyph = Glyph.IMAGE,
        title = "GIF",
        body = "Animated image overlays",
        planned = true,
    ),
    AddOption(
        type = SourceType.BROWSER,
        glyph = Glyph.LINK,
        title = "Browser",
        body = "Web overlay source",
        planned = true,
    ),
    AddOption(
        type = SourceType.AUDIO,
        glyph = Glyph.VOLUME,
        title = "Audio",
        body = "Extra audio input",
        planned = true,
    ),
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
        containerColor = VantaSurfaceElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Add source",
                        color = VantaText,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Screen capture is always the program canvas.",
                        color = VantaMuted,
                        fontSize = 11.sp,
                    )
                }
                MiniChip(
                    text = "V1 READY",
                    color = VantaCyan,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VantaSurface)
                    .border(1.dp, VantaBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceTypeBadge(SourceType.SCREEN)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Screen capture", color = VantaText, fontSize = 13.sp)
                    Text(
                        "Built in — mirrors your display while recording",
                        color = VantaMuted,
                        fontSize = 10.sp,
                    )
                }
                MiniChip(text = "Always on", color = VantaCyan)
            }

            addOptions.chunked(2).forEach { rowOptions ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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
            Text(
                text = "Planned sources are visible for transparency and are disabled until their capture pipeline ships.",
                color = VantaMuted,
                fontSize = 10.sp,
                modifier = Modifier.padding(vertical = 4.dp),
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AddOptionTile(
    option: AddOption,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .alpha(if (option.planned) 0.55f else 1f)
            .clip(RoundedCornerShape(14.dp))
            .background(VantaSurface)
            .border(
                1.dp,
                if (option.planned) VantaBorder else VantaCyan.copy(alpha = 0.24f),
                RoundedCornerShape(14.dp),
            )
            .clickable(enabled = !option.planned, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (option.planned) VantaSurfaceElevated else VantaCyan.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            VantaIcon(
                glyph = option.glyph,
                modifier = Modifier.size(17.dp),
                tint = if (option.planned) VantaMuted else VantaCyan,
            )
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = option.title,
                    color = if (option.planned) VantaMuted else VantaText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (option.planned) {
                    Spacer(Modifier.width(5.dp))
                    MiniChip(text = "Planned", color = VantaMuted)
                }
            }
            Text(
                text = option.body,
                color = VantaMuted,
                fontSize = 9.sp,
                maxLines = 2,
            )
        }
    }
}
