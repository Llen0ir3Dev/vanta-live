package com.vanta.live.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import com.vanta.live.ui.components.*
import com.vanta.live.ui.theme.*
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
        containerColor = SurfaceElevated,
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
                .padding(horizontal = screen),
        )
        Spacer(Modifier.height(xxl))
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

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(section)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SourceTypeBadge(source.type)
            Spacer(Modifier.width(group))
            Column(modifier = Modifier.weight(1f)) {
                VantaText(text = source.type.title, style = titleMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                VantaText(text = "Layer ${if (source.locked) "locked" else "editable"}", style = labelSmall, color = TextTertiary)
            }
            VantaIconButton(
                onClick = onDuplicate,
                enabled = !source.type.isCanvas,
                variant = IconButtonVariant.Standard,
                contentDescription = "Duplicate source",
            ) {
                VantaIcon(Glyph.LAYERS, Modifier.size(18.dp), TextSecondary)
            }
            VantaIconButton(
                onClick = onDelete,
                enabled = !source.type.isCanvas,
                variant = IconButtonVariant.Destructive,
                contentDescription = "Delete source",
            ) {
                VantaIcon(Glyph.DELETE, Modifier.size(18.dp), Live)
            }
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
            label = { VantaText(text = "Source Name", style = labelSmall, color = TextTertiary) },
            modifier = Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.TextFieldDefaults.textFieldColors(
                containerColor = Surface,
                unfocusedContainerColor = Surface,
                focusedContainerColor = Surface,
                cursorColor = PurpleElectric,
                labelColor = TextTertiary,
                placeholderColor = TextDisabled,
                textColor = TextPrimary,
                leadingIconColor = TextTertiary,
                trailingIconColor = TextTertiary,
                errorContainerColor = Live.copy(alpha = 0.1f),
                errorLabelColor = Live,
            ),
        )

        if (source.type.isCanvas) {
            InfoBanner(
                message = "The device display is the fixed program canvas. Its size and position are locked; overlays move on top of it.",
                variant = InfoVariant.Info,
            )
            return@Column
        }

        VantaSection(title = "Layer") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(inlineSm),
            ) {
                TogglePill(
                    label = if (source.visible) "Visible" else "Hidden",
                    active = source.visible,
                    glyph = if (source.visible) Glyph.EYE else Glyph.EYE_OFF,
                    accent = Cyan,
                    onClick = { onUpdate { it.copy(visible = !it.visible) } },
                )
                TogglePill(
                    label = if (source.locked) "Locked" else "Unlocked",
                    active = source.locked,
                    glyph = if (source.locked) Glyph.LOCK else Glyph.UNLOCK,
                    accent = Purple,
                    onClick = { onUpdate { it.copy(locked = !it.locked) } },
                )
            }
        }

        VantaSection(title = "Transform") {
            TransformSliderRow("Position X", transform.x, -0.5f..1.5f, percentString(transform.x)) { value ->
                onUpdate { it.copy(transform = it.transform.copy(x = value).sanitized()) }
            }
            TransformSliderRow("Position Y", transform.y, -0.5f..1.5f, percentString(transform.y)) { value ->
                onUpdate { it.copy(transform = it.transform.copy(y = value).sanitized()) }
            }
            TransformSliderRow("Width", transform.width, 0.05f..1.5f, percentString(transform.width)) { value ->
                onUpdate { it.copy(transform = it.transform.copy(width = value).sanitized()) }
            }
            TransformSliderRow("Height", transform.height, 0.05f..1.5f, percentString(transform.height)) { value ->
                onUpdate { it.copy(transform = it.transform.copy(height = value).sanitized()) }
            }
            TransformSliderRow("Rotation", transform.rotationDeg, 0f..360f, "${transform.rotationDeg.roundToInt()}°") { value ->
                onUpdate { it.copy(transform = it.transform.copy(rotationDeg = value).sanitized()) }
            }
            TransformSliderRow("Opacity", transform.opacity, 0f..1f, percentString(transform.opacity)) { value ->
                onUpdate { it.copy(transform = it.transform.copy(opacity = value).sanitized()) }
            }
        }

        VantaSection(title = "Crop") {
            TransformSliderRow("Crop Left", transform.cropLeft, 0f..0.45f, percentString(transform.cropLeft)) { value ->
                onUpdate { it.copy(transform = it.transform.copy(cropLeft = value).sanitized()) }
            }
            TransformSliderRow("Crop Top", transform.cropTop, 0f..0.45f, percentString(transform.cropTop)) { value ->
                onUpdate { it.copy(transform = it.transform.copy(cropTop = value).sanitized()) }
            }
            TransformSliderRow("Crop Right", transform.cropRight, 0f..0.45f, percentString(transform.cropRight)) { value ->
                onUpdate { it.copy(transform = it.transform.copy(cropRight = value).sanitized()) }
            }
            TransformSliderRow("Crop Bottom", transform.cropBottom, 0f..0.45f, percentString(transform.cropBottom)) { value ->
                onUpdate { it.copy(transform = it.transform.copy(cropBottom = value).sanitized()) }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(inlineSm)) {
            VantaButton(
                text = "Reset Transform",
                onClick = {
                    onUpdate {
                        it.copy(
                            transform = com.vanta.live.model.SourceFactory.defaultTransform(it.type),
                        )
                    }
                },
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
            )
            VantaButton(
                text = "Reset Crop",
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
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
            )
        }

        when (source.type) {
            SourceType.TEXT -> {
                VantaSection(title = "Text") {
                    OutlinedTextField(
                        value = source.property(SourceProps.TEXT),
                        onValueChange = { value ->
                            onUpdate { it.copy(properties = it.properties + (SourceProps.TEXT to value)) }
                        },
                        label = { VantaText(text = "Content", style = labelSmall, color = TextTertiary) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        colors = androidx.compose.material3.TextFieldDefaults.textFieldColors(
                            containerColor = Surface,
                            unfocusedContainerColor = Surface,
                            focusedContainerColor = Surface,
                            cursorColor = PurpleElectric,
                            labelColor = TextTertiary,
                            placeholderColor = TextDisabled,
                            textColor = TextPrimary,
                            leadingIconColor = TextTertiary,
                            trailingIconColor = TextTertiary,
                        ),
                    )

                    val fontSize = source.property(SourceProps.FONT_SIZE, "64").toFloatOrNull() ?: 64f
                    TransformSliderRow(
                        "Font Size",
                        fontSize.coerceIn(12f, 160f),
                        12f..160f,
                        "${fontSize.roundToInt()} pt",
                    ) { value ->
                        onUpdate {
                            it.copy(properties = it.properties + (SourceProps.FONT_SIZE to value.roundToInt().toString()))
                        }
                    }

                    VantaSection(title = "Alignment") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(inlineSm),
                        ) {
                            AlignChip("Left", SourceProps.ALIGN_START, source, onUpdate)
                            AlignChip("Center", SourceProps.ALIGN_CENTER, source, onUpdate)
                            AlignChip("Right", SourceProps.ALIGN_END, source, onUpdate)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(inlineSm),
                        ) {
                            SelectChip(
                                label = "Bold",
                                selected = source.property(SourceProps.FONT_WEIGHT, SourceProps.WEIGHT_NORMAL) == SourceProps.WEIGHT_BOLD,
                                onClick = {
                                    val bold = source.property(SourceProps.FONT_WEIGHT, SourceProps.WEIGHT_NORMAL) == SourceProps.WEIGHT_BOLD
                                    onUpdate {
                                        it.copy(properties = it.properties + (
                                            SourceProps.FONT_WEIGHT to if (bold) SourceProps.WEIGHT_NORMAL else SourceProps.WEIGHT_BOLD
                                        ))
                                    }
                                },
                            )
                        }
                    }

                    VantaSection(title = "Text Colour") {
                        PaletteRow(
                            selected = source.property(SourceProps.TEXT_COLOR, "#FFFFFFFF"),
                            includeTransparent = false,
                        ) { hex ->
                            onUpdate { it.copy(properties = it.properties + (SourceProps.TEXT_COLOR to hex)) }
                        }
                    }

                    VantaSection(title = "Background") {
                        PaletteRow(
                            selected = source.property(SourceProps.BACKGROUND_COLOR, SourceProps.TRANSPARENT),
                            includeTransparent = true,
                        ) { hex ->
                            onUpdate { it.copy(properties = it.properties + (SourceProps.BACKGROUND_COLOR to hex)) }
                        }
                    }
                }
            }

            SourceType.COLOR -> {
                VantaSection(title = "Colour") {
                    PaletteRow(
                        selected = source.property(SourceProps.COLOR, "#FF7C3AED"),
                        includeTransparent = false,
                    ) { hex ->
                        onUpdate { it.copy(properties = it.properties + (SourceProps.COLOR to hex)) }
                    }
                }
            }

            SourceType.SHAPE -> {
                VantaSection(title = "Shape") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(inlineSm),
                    ) {
                        SelectChip(
                            label = "Rectangle",
                            selected = source.property(SourceProps.SHAPE, SourceProps.SHAPE_RECTANGLE) == SourceProps.SHAPE_RECTANGLE,
                            onClick = {
                                onUpdate { it.copy(properties = it.properties + (SourceProps.SHAPE to SourceProps.SHAPE_RECTANGLE)) }
                            },
                        )
                        SelectChip(
                            label = "Ellipse",
                            selected = source.property(SourceProps.SHAPE, SourceProps.SHAPE_RECTANGLE) == SourceProps.SHAPE_ELLIPSE,
                            onClick = {
                                onUpdate { it.copy(properties = it.properties + (SourceProps.SHAPE to SourceProps.SHAPE_ELLIPSE)) }
                            },
                        )
                    }
                }

                VantaSection(title = "Colour") {
                    PaletteRow(
                        selected = source.property(SourceProps.COLOR, "#FF22D3EE"),
                        includeTransparent = false,
                    ) { hex ->
                        onUpdate { it.copy(properties = it.properties + (SourceProps.COLOR to hex)) }
                    }
                }

                val cornerRadius = source.property(SourceProps.CORNER_RADIUS, "0").toFloatOrNull() ?: 0f
                TransformSliderRow("Corner Radius", cornerRadius.coerceIn(0f, 0.5f), 0f..0.5f, percentString(cornerRadius)) { value ->
                    onUpdate { it.copy(properties = it.properties + (SourceProps.CORNER_RADIUS to value.toString())) }
                }

                val strokeWidth = source.property(SourceProps.STROKE_WIDTH, "0").toFloatOrNull() ?: 0f
                TransformSliderRow("Outline Width", strokeWidth.coerceIn(0f, 16f), 0f..16f, "${strokeWidth.roundToInt()}") { value ->
                    onUpdate { it.copy(properties = it.properties + (SourceProps.STROKE_WIDTH to value.roundToInt().toString())) }
                }
            }

            SourceType.IMAGE, SourceType.OVERLAY -> {
                VantaSection(title = "Image") {
                    val path = source.property(SourceProps.IMAGE_URI)
                    InfoBanner(
                        message = if (path.isBlank()) {
                            "No image selected yet. Images are copied into VANTA storage so scenes survive a restart."
                        } else {
                            "Stored in VANTA: ${File(path).name}"
                        },
                        variant = InfoVariant.Info,
                    )
                    VantaButton(
                        text = if (path.isBlank()) "Choose Image" else "Replace Image",
                        onClick = onPickImage,
                        variant = ButtonVariant.Primary,
                        size = ButtonSize.Medium,
                        leadingIcon = { VantaIcon(Glyph.IMAGE, Modifier.size(16.dp), TextInverse) },
                    )
                }
            }

            else -> {
                InfoBanner(
                    message = "${source.type.title} sources are not active in this build. They are marked as planned on the Sources screen.",
                    variant = InfoVariant.Warning,
                )
            }
        }

        Spacer(Modifier.height(group))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(inlineSm),
        ) {
            VantaButton(
                text = "Duplicate Layer",
                onClick = onDuplicate,
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Medium,
                leadingIcon = { VantaIcon(Glyph.LAYERS, Modifier.size(16.dp), TextPrimary) },
            )
            VantaButton(
                text = "Delete Layer",
                onClick = onDelete,
                variant = ButtonVariant.Destructive,
                size = ButtonSize.Medium,
            )
        }
        Spacer(Modifier.height(section))
    }
}

@Composable
internal fun TransformSliderRow(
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
        accentColor = PurpleElectric,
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
    VantaIconButton(
        onClick = onClick,
        variant = if (active) IconButtonVariant.Tonal else IconButtonVariant.Ghost,
        contentDescription = label,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = inline, vertical = xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(inlineSm),
        ) {
            VantaIcon(glyph = glyph, modifier = Modifier.size(16.dp), tint = if (active) accent else TextTertiary)
            VantaText(text = label, style = labelMedium, color = if (active) accent else TextTertiary)
        }
    }
}

@Composable
private fun SelectChip(label: String, selected: Boolean, onClick: () -> Unit) {
    VantaChip(
        text = label,
        variant = if (selected) ChipVariant.Selected else ChipVariant.Default,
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
        horizontalArrangement = Arrangement.spacedBy(inlineSm),
    ) {
        colors.forEach { hex ->
            val color = parseHexColor(hex, Color.Transparent)
            val isSelected = selected.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (color.alpha == 0f) Surface else color)
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) Cyan else Border,
                        shape = CircleShape,
                    )
                    .clickable { onSelect(hex) },
                contentAlignment = Alignment.Center,
            ) {
                if (color.alpha == 0f) {
                    Canvas(Modifier.size(32.dp)) {
                        drawLine(
                            color = Live.copy(alpha = 0.8f),
                            start = Offset(size.width * 0.2f, size.height * 0.8f),
                            end = Offset(size.width * 0.8f, size.height * 0.2f),
                            strokeWidth = 2f,
                        )
                        drawCircle(
                            color = Border,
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