package com.vanta.live.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanta.live.model.Scene
import com.vanta.live.model.SourceConfig
import com.vanta.live.model.SourceType
import com.vanta.live.ui.components.*
import com.vanta.live.ui.theme.*
import kotlin.math.roundToInt

private data class SourceCategory(
    val type: SourceType,
    val title: String,
    val body: String,
    val available: Boolean,
)

private val sourceCategories = listOf(
    SourceCategory(SourceType.SCREEN, "Screen", "Program canvas", true),
    SourceCategory(SourceType.TEXT, "Text", "Titles and alerts", true),
    SourceCategory(SourceType.IMAGE, "Image", "Photo or graphic", true),
    SourceCategory(SourceType.COLOR, "Color", "Solid fill", true),
    SourceCategory(SourceType.SHAPE, "Shape", "Rectangle or ellipse", true),
    SourceCategory(SourceType.CAMERA, "Camera", "Front or rear", false),
    SourceCategory(SourceType.REMOTE_CAMERA, "Remote", "Second phone", false),
    SourceCategory(SourceType.VIDEO, "Video", "Local clip", false),
    SourceCategory(SourceType.GIF, "GIF", "Animated image", false),
    SourceCategory(SourceType.BROWSER, "Browser", "Web overlay", false),
    SourceCategory(SourceType.OVERLAY, "Overlay", "Image overlay", false),
    SourceCategory(SourceType.AUDIO, "Audio", "Extra input", false),
)

@Composable
fun SourcesScreen(
    vm: StudioViewModel,
    selectedSourceId: String?,
    onSelectSource: (String?) -> Unit,
) {
    val project by vm.project.collectAsStateWithLifecycle()
    val scene = project.activeScene
    var showAddSheet by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SourceConfig?>(null) }
    var imageTargetId by remember { mutableStateOf<String?>(null) }

    val pickImage = rememberImagePicker { path ->
        val target = imageTargetId
        if (target != null) {
            vm.setSourceImage(target, path)
        } else {
            vm.addImageSource(path, asOverlay = false)
        }
        imageTargetId = null
    }

    val selectedSource = scene?.sources?.firstOrNull { it.id == selectedSourceId }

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
                title = "Sources",
                subtitle = scene?.let { "Active scene: ${it.name}" } ?: "No active scene",
                trailing = {
                    VantaButton(
                        text = "Add",
                        onClick = { showAddSheet = true },
                        variant = ButtonVariant.Primary,
                        size = ButtonSize.Small,
                        leadingIcon = { VantaIcon(Glyph.ADD, Modifier.size(16.dp), TextInverse) },
                    )
                },
            )
        }

        item {
            VantaSection(
                title = "Source Library",
                subtitle = "Tap to add a layer to the active scene",
            ) {
                sourceCategories.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(inlineSm),
                    ) {
                        row.forEach { category ->
                            SourceCategoryTile(
                                category = category,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    when {
                                        category.type == SourceType.SCREEN -> Unit
                                        category.type == SourceType.IMAGE -> {
                                            imageTargetId = null
                                            pickImage()
                                        }
                                        category.available -> vm.addSource(category.type)
                                    }
                                },
                            )
                        }
                        repeat(3 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(group))
                }
                VantaText(
                    text = "Planned categories are disabled until their capture pipeline ships.",
                    style = labelSmall,
                    color = TextDisabled,
                )
            }
        }

        item {
            VantaSection(
                title = scene?.let { "Layers in ${it.name}" } ?: "Layers",
                trailing = {
                    (scene?.sources?.count { !it.type.isCanvas } ?: 0).let { count ->
                        VantaChip(text = "$count overlays", variant = ChipVariant.Default)
                    }
                },
            ) {
                if (scene == null) {
                    EmptyState(
                        icon = { VantaIcon(Glyph.SCENES, Modifier.size(24.dp), Purple) },
                        title = "No active scene",
                        body = "Create a scene from the Scenes tab first.",
                    )
                } else {
                    LayerManager(
                        scene = scene,
                        selectedSourceId = selectedSourceId,
                        onSelect = onSelectSource,
                        onToggleVisible = vm::setSourceVisible,
                        onToggleLock = vm::setSourceLocked,
                        onMove = vm::moveSourceDisplay,
                        onDelete = { deleteTarget = it },
                    )
                }
            }
        }

        item {
            InfoBanner(
                message = "Tap a layer to edit its transform, crop and properties. Reordering here is the same z-order used on the program stage.",
                variant = InfoVariant.Info,
            )
        }
    }

    if (showAddSheet) {
        AddSourceSheet(
            onDismiss = { showAddSheet = false },
            onAdd = { type ->
                vm.addSource(type)
                showAddSheet = false
            },
            onAddImage = {
                showAddSheet = false
                imageTargetId = null
                pickImage()
            },
        )
    }

    if (selectedSource != null) {
        SourceEditorSheet(
            source = selectedSource,
            onUpdate = { update -> vm.updateSource(selectedSource.id, update) },
            onPickImage = {
                imageTargetId = selectedSource.id
                pickImage()
            },
            onDuplicate = {
                vm.duplicateSource(selectedSource.id)
                onSelectSource(null)
            },
            onDelete = {
                onSelectSource(null)
                deleteTarget = selectedSource
            },
            onDismiss = { onSelectSource(null) },
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Delete ${target.name}?",
            message = "The layer is removed from this scene. This cannot be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                vm.removeSource(target.id)
                deleteTarget = null
                onSelectSource(null)
            },
            onDismiss = { deleteTarget = null },
            destructive = true,
        )
    }
}

@Composable
private fun SourceCategoryTile(
    category: SourceCategory,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val accent = sourceAccent(category.type)
    Column(
        modifier = modifier
            .alpha(if (category.available) 1f else 0.45f)
            .clip(RoundedCornerShape(card))
            .background(Surface)
            .border(
                1.dp,
                if (category.available) accent.copy(alpha = 0.2f) else Border,
                RoundedCornerShape(card),
            )
            .clickable(enabled = category.available && category.type != SourceType.SCREEN, onClick = onClick)
            .padding(group),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SourceTypeBadge(category.type, size = 36.dp)
            if (!category.available) {
                Spacer(Modifier.weight(1f))
                VantaIcon(Glyph.LOCK, Modifier.size(14.dp), TextDisabled)
            }
        }
        Spacer(Modifier.height(group))
        VantaText(
            text = category.title,
            style = labelLarge,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        VantaText(
            text = when {
                category.type == SourceType.SCREEN -> "Always on"
                category.available -> category.body
                else -> "Planned"
            },
            style = labelSmall,
            color = if (category.available) TextSecondary else TextDisabled,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LayerManager(
    scene: Scene,
    selectedSourceId: String?,
    onSelect: (String?) -> Unit,
    onToggleVisible: (String, Boolean) -> Unit,
    onToggleLock: (String, Boolean) -> Unit,
    onMove: (Int, Int) -> Unit,
    onDelete: (SourceConfig) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(xs),
    ) {
        scene.sources.firstOrNull { it.type.isCanvas }?.let { canvas ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceTypeBadge(canvas.type, size = 28.dp)
                Spacer(Modifier.width(inlineSm))
                Column(modifier = Modifier.weight(1f)) {
                    VantaText(text = "Screen Capture", style = labelLarge, color = TextPrimary)
                    VantaText(text = "Fixed program canvas", style = labelSmall, color = TextTertiary)
                }
                VantaChip(text = "Locked", variant = ChipVariant.Default)
            }
            Divider(color = Border.copy(alpha = 0.5f))
        }

        val display = scene.sources.filterNot { it.type.isCanvas }.reversed()
        if (display.isEmpty()) {
            VantaText(
                text = "No overlay layers yet. Add a source above.",
                style = bodySmall,
                color = TextTertiary,
                modifier = Modifier.padding(vertical = group).fillMaxWidth(),
            )
        }

        display.forEachIndexed { displayIndex, source ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(md))
                    .background(if (source.id == selectedSourceId) Purple.copy(alpha = 0.1f) else Color.Transparent)
                    .clickable { onSelect(source.id) }
                    .padding(vertical = xs, horizontal = xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VantaIcon(Glyph.DRAG, Modifier.size(14.dp), TextDisabled)
                Spacer(Modifier.width(inlineSm))
                SourceTypeBadge(source.type, size = 28.dp)
                Spacer(Modifier.width(inlineSm))
                Column(modifier = Modifier.weight(1f)) {
                    VantaText(
                        text = source.name,
                        style = labelMedium,
                        color = if (source.visible) TextPrimary else TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    VantaText(text = source.type.title, style = labelSmall, color = TextDisabled)
                }
                VantaIconButton(
                    onClick = { onToggleVisible(source.id, !source.visible) },
                    variant = if (source.visible) IconButtonVariant.Tonal else IconButtonVariant.Ghost,
                    contentDescription = if (source.visible) "Hide layer" else "Show layer",
                ) {
                    VantaIcon(
                        if (source.visible) Glyph.EYE else Glyph.EYE_OFF,
                        Modifier.size(18.dp),
                        if (source.visible) Cyan else TextTertiary,
                    )
                }
                VantaIconButton(
                    onClick = { onToggleLock(source.id, !source.locked) },
                    variant = if (source.locked) IconButtonVariant.Tonal else IconButtonVariant.Ghost,
                    contentDescription = if (source.locked) "Unlock layer" else "Lock layer",
                ) {
                    VantaIcon(
                        if (source.locked) Glyph.LOCK else Glyph.UNLOCK,
                        Modifier.size(18.dp),
                        if (source.locked) Cyan else TextTertiary,
                    )
                }
                VantaIconButton(
                    onClick = { onMove(displayIndex, displayIndex - 1) },
                    enabled = displayIndex > 0,
                    variant = IconButtonVariant.Standard,
                    contentDescription = "Move layer up",
                ) {
                    VantaIcon(Glyph.ARROW_UP, Modifier.size(16.dp), TextSecondary)
                }
                VantaIconButton(
                    onClick = { onMove(displayIndex, displayIndex + 1) },
                    enabled = displayIndex < display.lastIndex,
                    variant = IconButtonVariant.Standard,
                    contentDescription = "Move layer down",
                ) {
                    VantaIcon(Glyph.ARROW_DOWN, Modifier.size(16.dp), TextSecondary)
                }
                VantaIconButton(
                    onClick = { onDelete(source) },
                    variant = IconButtonVariant.Destructive,
                    contentDescription = "Delete layer",
                ) {
                    VantaIcon(Glyph.DELETE, Modifier.size(18.dp), Live)
                }
            }
        }
    }
}