package com.vanta.live.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.model.SourceConfig
import com.vanta.live.model.SourceProps
import com.vanta.live.model.SourceType
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.InfoNote
import com.vanta.live.ui.components.SectionLabel
import com.vanta.live.ui.components.SourceTypeBadge
import com.vanta.live.ui.components.VantaButton
import com.vanta.live.ui.components.VantaIconButton
import com.vanta.live.ui.components.VantaSlider
import com.vanta.live.ui.components.parseHexColor
import com.vanta.live.ui.components.percentString
import com.vanta.live.ui.theme.VantaBorder
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaLive
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaPurple
import com.vanta.live.ui.theme.VantaSurface
import com.vanta.live.ui.theme.VantaSurfaceElevated
import com.vanta.live.ui.theme.VantaText
import java.io.File
import kotlin.math.roundToInt

private val SourcePalette = listOf(
    "#FFFFFFFF",
    "#FF22D3EE",
    "#FFA855F7",
    "#FF7C3AED",
    "#FFFF5C9A",
    "#FFFBBF24",
    "#FF10B981",
    "#FF000000",
    "#00000000",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceEditorSheet(
    source: SourceConfig,
    onUpdate: ((SourceConfig) -> SourceConfig) -> Unit,
    onPickImage: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VantaSurfaceElevated,
    ) {
        SourceEditorContent(
            source = source,
            onUpdate = onUpdate,
            onPickImage = onPickImage,
            onDuplicate = onDuplicate,
            onDelete = onDelete,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
fun SourceEditorContent(
    source: SourceConfig,
    onUpdate: ((SourceConfig) -> SourceConfig) -> Unit,
    onPickImage: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var nameDraft by remember(source.id) { mutableStateOf(source.name) }
    val transform = source.transform

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SourceTypeBadge(source.type)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = source.type.title,
                    color = VantaText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                )
                Text(
                    text = "Layer ${if (source.locked) "locked" else "editable"}",
                    color = VantaMuted,
                    fontSize = 11.sp,
                )
            }
            VantaIconButton(
                glyph = Glyph.LAYERS,
                contentDescription = "Duplicate source",
                onClick = onDuplicate,
                enabled = !source.type.isCanvas,
            )
            VantaIconButton(
                glyph = Glyph.DELETE,
                contentDescription = "Delete source",
                onClick = onDelete,
                tint = VantaLive,
                enabled = !source.type.isCanvas,
            )
        }

        OutlinedTextField(
            value = nameDraft,
            onValueChange = { draft ->
                nameDraft = draft
                if (draft.isNotBlank()) {
                    onUpdate { it.copy(name = draft.trim()) }
                }
            },
            singleLine = true,
            label = { Text("Source name") },
            modifier = Modifier.fillMaxWidth(),
        )

        if (source.type.isCanvas) {
            InfoNote(
                text = "The device display is the fixed program canvas. Its size and position are locked; overlays move on top of it.",
            )
            return@Column
        }

        SectionLabel("Layer")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TogglePill(
                label = if (source.visible) "Visible" else "Hidden",
                active = source.visible,
                glyph = if (source.visible) Glyph.EYE else Glyph.EYE_OFF,
                accent = VantaCyan,
                onClick = { onUpdate { it.copy(visible = !it.visible) } },
            )
            TogglePill(
                label = if (source.locked) "Locked" else "Unlocked",
                active = source.locked,
                glyph = if (source.locked) Glyph.LOCK else Glyph.UNLOCK,
                accent = VantaPurple,
                onClick = { onUpdate { it.copy(locked = !it.locked) } },
            )
        }

        SectionLabel("Transform")
        TransformSlider(
            label = "Position X",
            value = transform.x,
            range = -0.5f..1.5f,
            valueLabel = percentString(transform.x),
        ) { value -> onUpdate { it.copy(transform = it.transform.copy(x = value).sanitized()) } }
        TransformSlider(
            label = "Position Y",
            value = transform.y,
            range = -0.5f..1.5f,
            valueLabel = percentString(transform.y),
        ) { value -> onUpdate { it.copy(transform = it.transform.copy(y = value).sanitized()) } }
        TransformSlider(
            label = "Width",
            value = transform.width,
            range = 0.05f..1.5f,
            valueLabel = percentString(transform.width),
        ) { value -> onUpdate { it.copy(transform = it.transform.copy(width = value).sanitized()) } }
        TransformSlider(
            label = "Height",
            value = transform.height,
            range = 0.05f..1.5f,
            valueLabel = percentString(transform.height),
        ) { value -> onUpdate { it.copy(transform = it.transform.copy(height = value).sanitized()) } }
        TransformSlider(
            label = "Rotation",
            value = transform.rotationDeg,
            range = 0f..360f,
            valueLabel = "${transform.rotationDeg.roundToInt()}°",
        ) { value -> onUpdate { it.copy(transform = it.transform.copy(rotationDeg = value).sanitized()) } }
        TransformSlider(
            label = "Opacity",
            value = transform.opacity,
            range = 0f..1f,
            valueLabel = percentString(transform.opacity),
        ) { value -> onUpdate { it.copy(transform = it.transform.copy(opacity = value).sanitized()) } }

        SectionLabel("Crop")
        TransformSlider(
            label = "Crop left",
            value = transform.cropLeft,
            range = 0f..0.45f,
            valueLabel = percentString(transform.cropLeft),
        ) { value -> onUpdate { it.copy(transform = it.transform.copy(cropLeft = value).sanitized()) } }
        TransformSlider(
            label = "Crop top",
            value = transform.cropTop,
            range = 0f..0.45f,
            valueLabel = percentString(transform.cropTop),
        ) { value -> onUpdate { it.copy(transform = it.transform.copy(cropTop = value).sanitized()) } }
        TransformSlider(
            label = "Crop right",
            value = transform.cropRight,
            range = 0f..0.45f,
            valueLabel = percentString(transform.cropRight),
        ) { value -> onUpdate { it.copy(transform = it.transform.copy(cropRight = value).sanitized()) } }
        TransformSlider(
            label = "Crop bottom",
            value = transform.cropBottom,
            range = 0f..0.45f,
            valueLabel = percentString(transform.cropBottom),
        ) { value -> onUpdate { it.copy(transform = it.transform.copy(cropBottom = value).sanitized()) } }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VantaButton(
                text = "Reset transform",
                onClick = {
                    onUpdate {
                        it.copy(
                            transform = com.vanta.live.model.SourceFactory.defaultTransform(it.type),
                        )
                    }
                },
                primary = false,
            )
            VantaButton(
                text = "Reset crop",
                onClick = {
                    onUpdate {
                        it.copy(
                            transform = it.transform.copy(
                                cropLeft = 0f,
                                cropTop = 0f,
                                cropRight = 0f,
                                cropBottom = 0f,
                            ),
                        )
                    }
                },
                primary = false,
            )
        }

        when (source.type) {
            SourceType.TEXT -> {
                SectionLabel("Text")
                OutlinedTextField(
                    value = source.property(SourceProps.TEXT),
                    onValueChange = { value ->
                        onUpdate { it.copy(properties = it.properties + (SourceProps.TEXT to value)) }
                    },
                    label = { Text("Content") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                TransformSlider(
                    label = "Font size",
                    value = (source.property(SourceProps.FONT_SIZE, "64").toFloatOrNull() ?: 64f)
                        .coerceIn(12f, 160f),
                    range = 12f..160f,
                    valueLabel = "${(source.property(SourceProps.FONT_SIZE, "64").toFloatOrNull() ?: 64f).roundToInt()} pt",
                ) { value ->
                    onUpdate {
                        it.copy(
                            properties = it.properties + (
                                SourceProps.FONT_SIZE to value.roundToInt().toString()
                                ),
                        )
                    }
                }
                SectionLabel("Alignment")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlignChip("Left", SourceProps.ALIGN_START, source, onUpdate)
                    AlignChip("Center", SourceProps.ALIGN_CENTER, source, onUpdate)
                    AlignChip("Right", SourceProps.ALIGN_END, source, onUpdate)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip(
                        label = "Bold",
                        selected = source.property(SourceProps.FONT_WEIGHT, SourceProps.WEIGHT_NORMAL) ==
                            SourceProps.WEIGHT_BOLD,
                        onClick = {
                            val bold = source.property(
                                SourceProps.FONT_WEIGHT,
                                SourceProps.WEIGHT_NORMAL,
                            ) == SourceProps.WEIGHT_BOLD
                            onUpdate {
                                it.copy(
                                    properties = it.properties + (
                                        SourceProps.FONT_WEIGHT to if (bold) {
                                            SourceProps.WEIGHT_NORMAL
                                        } else {
                                            SourceProps.WEIGHT_BOLD
                                        }
                                        ),
                                )
                            }
                        },
                    )
                }
                SectionLabel("Text colour")
                PaletteRow(
                    selected = source.property(SourceProps.TEXT_COLOR, "#FFFFFFFF"),
                    includeTransparent = false,
                ) { hex ->
                    onUpdate {
                        it.copy(properties = it.properties + (SourceProps.TEXT_COLOR to hex))
                    }
                }
                SectionLabel("Background")
                PaletteRow(
                    selected = source.property(
                        SourceProps.BACKGROUND_COLOR,
                        SourceProps.TRANSPARENT,
                    ),
                    includeTransparent = true,
                ) { hex ->
                    onUpdate {
                        it.copy(properties = it.properties + (SourceProps.BACKGROUND_COLOR to hex))
                    }
                }
            }

            SourceType.COLOR -> {
                SectionLabel("Colour")
                PaletteRow(
                    selected = source.property(SourceProps.COLOR, "#FF7C3AED"),
                    includeTransparent = false,
                ) { hex ->
                    onUpdate { it.copy(properties = it.properties + (SourceProps.COLOR to hex)) }
                }
            }

            SourceType.SHAPE -> {
                SectionLabel("Shape")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip(
                        label = "Rectangle",
                        selected = source.property(SourceProps.SHAPE, SourceProps.SHAPE_RECTANGLE) ==
                            SourceProps.SHAPE_RECTANGLE,
                        onClick = {
                            onUpdate {
                                it.copy(
                                    properties = it.properties + (
                                        SourceProps.SHAPE to SourceProps.SHAPE_RECTANGLE
                                        ),
                                )
                            }
                        },
                    )
                    SelectChip(
                        label = "Ellipse",
                        selected = source.property(SourceProps.SHAPE, SourceProps.SHAPE_RECTANGLE) ==
                            SourceProps.SHAPE_ELLIPSE,
                        onClick = {
                            onUpdate {
                                it.copy(
                                    properties = it.properties + (
                                        SourceProps.SHAPE to SourceProps.SHAPE_ELLIPSE
                                        ),
                                )
                            }
                        },
                    )
                }
                SectionLabel("Colour")
                PaletteRow(
                    selected = source.property(SourceProps.COLOR, "#FF22D3EE"),
                    includeTransparent = false,
                ) { hex ->
                    onUpdate { it.copy(properties = it.properties + (SourceProps.COLOR to hex)) }
                }
                TransformSlider(
                    label = "Corner radius",
                    value = (source.property(SourceProps.CORNER_RADIUS, "0").toFloatOrNull() ?: 0f)
                        .coerceIn(0f, 0.5f),
                    range = 0f..0.5f,
                    valueLabel = percentString(
                        source.property(SourceProps.CORNER_RADIUS, "0").toFloatOrNull() ?: 0f,
                    ),
                ) { value ->
                    onUpdate {
                        it.copy(
                            properties = it.properties + (
                                SourceProps.CORNER_RADIUS to value.toString()
                                ),
                        )
                    }
                }
                TransformSlider(
                    label = "Outline width",
                    value = (source.property(SourceProps.STROKE_WIDTH, "0").toFloatOrNull() ?: 0f)
                        .coerceIn(0f, 16f),
                    range = 0f..16f,
                    valueLabel = "${(source.property(SourceProps.STROKE_WIDTH, "0").toFloatOrNull() ?: 0f).roundToInt()}",
                ) { value ->
                    onUpdate {
                        it.copy(
                            properties = it.properties + (
                                SourceProps.STROKE_WIDTH to value.roundToInt().toString()
                                ),
                        )
                    }
                }
            }

            SourceType.IMAGE, SourceType.OVERLAY -> {
                SectionLabel("Image")
                val path = source.property(SourceProps.IMAGE_URI)
                InfoNote(
                    text = if (path.isBlank()) {
                        "No image selected yet. Images are copied into VANTA storage so scenes survive a restart."
                    } else {
                        "Stored in VANTA: ${File(path).name}"
                    },
                )
                VantaButton(
                    text = if (path.isBlank()) "Choose image" else "Replace image",
                    onClick = onPickImage,
                    glyph = Glyph.IMAGE,
                )
            }

            else -> {
                InfoNote(
                    text = "${source.type.title} sources are not active in this build. They are marked as planned on the Sources screen.",
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VantaButton(
                text = "Duplicate layer",
                onClick = onDuplicate,
                glyph = Glyph.LAYERS,
                primary = false,
            )
            TextButton(onClick = onDelete) {
                Text("Delete layer", color = VantaLive)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun TransformSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
) {
    VantaSlider(
        label = label,
        value = value.coerceIn(range.start, range.endInclusive),
        valueRange = range,
        onValueChange = onValueChange,
        valueLabel = valueLabel,
    )
}

@Composable
private fun TogglePill(
    label: String,
    active: Boolean,
    glyph: Glyph,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) accent.copy(alpha = 0.14f) else VantaSurface)
            .border(
                1.dp,
                if (active) accent.copy(alpha = 0.5f) else VantaBorder,
                RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        com.vanta.live.ui.components.VantaIcon(
            glyph = glyph,
            modifier = Modifier.size(14.dp),
            tint = if (active) accent else VantaMuted,
        )
        Text(
            text = label,
            color = if (active) accent else VantaMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SelectChip(label: String, selected: Boolean, onClick: () -> Unit) {
    com.vanta.live.ui.components.ChoiceChip(
        label = label,
        selected = selected,
        onClick = onClick,
    )
}

@Composable
private fun AlignChip(
    label: String,
    value: String,
    source: SourceConfig,
    onUpdate: ((SourceConfig) -> SourceConfig) -> Unit,
) {
    SelectChip(
        label = label,
        selected = source.property(SourceProps.TEXT_ALIGN, SourceProps.ALIGN_START) == value,
        onClick = {
            onUpdate { it.copy(properties = it.properties + (SourceProps.TEXT_ALIGN to value)) }
        },
    )
}

@Composable
private fun PaletteRow(
    selected: String,
    includeTransparent: Boolean,
    onSelect: (String) -> Unit,
) {
    val colors = if (includeTransparent) SourcePalette else SourcePalette.filterNot { it == "#00000000" }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        colors.forEach { hex ->
            val color = parseHexColor(hex, Color.Transparent)
            val isSelected = selected.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (color.alpha == 0f) VantaSurface else color)
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) VantaCyan else VantaBorder,
                        shape = CircleShape,
                    )
                    .clickable { onSelect(hex) },
                contentAlignment = Alignment.Center,
            ) {
                if (color.alpha == 0f) {
                    Canvas(Modifier.size(30.dp)) {
                        drawLine(
                            color = VantaLive.copy(alpha = 0.8f),
                            start = Offset(size.width * 0.2f, size.height * 0.8f),
                            end = Offset(size.width * 0.8f, size.height * 0.2f),
                            strokeWidth = 2f,
                        )
                        drawCircle(
                            color = VantaBorder,
                            radius = size.minDimension / 2f - 1f,
                            style = Stroke(width = 1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ColorSwatchRow(
    selected: String,
    onSelect: (String) -> Unit,
) {
    PaletteRow(selected = selected, includeTransparent = true, onSelect = onSelect)
}
