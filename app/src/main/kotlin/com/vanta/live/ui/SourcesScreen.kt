package com.vanta.live.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.vanta.live.ui.components.EmptyState
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.MiniChip
import com.vanta.live.ui.components.ScreenHeader
import com.vanta.live.ui.components.SectionLabel
import com.vanta.live.ui.components.SourceTypeBadge
import com.vanta.live.ui.components.VantaButton
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.components.VantaIconButton
import com.vanta.live.ui.components.sourceAccent
import com.vanta.live.ui.theme.VantaBorder
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaFaint
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaPurple
import com.vanta.live.ui.theme.VantaSurface
import com.vanta.live.ui.theme.VantaSurfaceElevated
import com.vanta.live.ui.theme.VantaText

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
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Sources",
                subtitle = scene?.let { "Active scene: ${it.name}" } ?: "No active scene",
                trailing = {
                    VantaButton(
                        text = "Add",
                        onClick = { showAddSheet = true },
                        glyph = Glyph.ADD,
                    )
                },
            )
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionLabel(
                    text = "Source library",
                    trailing = {
                        MiniChip(
                            text = "Tap to add",
                            color = VantaCyan,
                        )
                    },
                )
                Spacer(Modifier.height(8.dp))
                sourceCategories.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                    Spacer(Modifier.height(8.dp))
                }
                Text(
                    text = "Planned categories are disabled until their capture pipeline ships.",
                    color = VantaFaint,
                    fontSize = 9.sp,
                )
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionLabel(
                    text = scene?.let { "Layers in ${it.name}" } ?: "Layers",
                    trailing = {
                        (scene?.sources?.count { !it.type.isCanvas } ?: 0).let { count ->
                            MiniChip(text = "$count overlays", color = VantaMuted)
                        }
                    },
                )
                Spacer(Modifier.height(6.dp))
                if (scene == null) {
                    EmptyState(
                        glyph = Glyph.SCENES,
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
            Column(Modifier.padding(horizontal = 16.dp)) {
                com.vanta.live.ui.components.InfoNote(
                    text = "Tap a layer to edit its transform, crop and properties. Reordering here is the same z-order used on the program stage.",
                )
            }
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
            onConfirm = {
                vm.removeSource(target.id)
                deleteTarget = null
                onSelectSource(null)
            },
            onDismiss = { deleteTarget = null },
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
            .alpha(if (category.available) 1f else 0.55f)
            .clip(RoundedCornerShape(14.dp))
            .background(VantaSurface)
            .border(
                1.dp,
                if (category.available) accent.copy(alpha = 0.22f) else VantaBorder,
                RoundedCornerShape(14.dp),
            )
            .clickable(enabled = category.available && category.type != SourceType.SCREEN, onClick = onClick)
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SourceTypeBadge(category.type)
            Spacer(Modifier.weight(1f))
            if (!category.available) {
                VantaIcon(Glyph.LOCK, Modifier.size(11.dp), VantaFaint)
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = category.title,
            color = VantaText,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = when {
                category.type == SourceType.SCREEN -> "Always on"
                category.available -> category.body
                else -> "Planned"
            },
            color = if (category.available) VantaMuted else VantaFaint,
            fontSize = 8.sp,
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
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VantaSurfaceElevated)
            .border(1.dp, VantaBorder, RoundedCornerShape(14.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        scene.sources.firstOrNull { it.type.isCanvas }?.let { canvas ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceTypeBadge(canvas.type)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Screen Capture", color = VantaText, fontSize = 12.sp)
                    Text("Fixed program canvas", color = VantaFaint, fontSize = 9.sp)
                }
                MiniChip(text = "Locked", color = VantaMuted)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(VantaBorder.copy(alpha = 0.6f)),
            )
        }
        val display = scene.sources.filterNot { it.type.isCanvas }.reversed()
        if (display.isEmpty()) {
            Text(
                text = "No overlay layers yet. Add a source above.",
                color = VantaMuted,
                fontSize = 10.sp,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }
        display.forEachIndexed { displayIndex, source ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (source.id == selectedSourceId) {
                            VantaPurple.copy(alpha = 0.16f)
                        } else {
                            androidx.compose.ui.graphics.Color.Transparent
                        },
                    )
                    .clickable { onSelect(source.id) }
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VantaIcon(Glyph.DRAG, Modifier.size(14.dp), VantaFaint)
                Spacer(Modifier.width(5.dp))
                SourceTypeBadge(source.type)
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = source.name,
                        color = if (source.visible) VantaText else VantaMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(source.type.title, color = VantaFaint, fontSize = 8.sp)
                }
                VantaIconButton(
                    glyph = if (source.visible) Glyph.EYE else Glyph.EYE_OFF,
                    contentDescription = if (source.visible) "Hide layer" else "Show layer",
                    onClick = { onToggleVisible(source.id, !source.visible) },
                    size = 28.dp,
                    active = source.visible,
                )
                VantaIconButton(
                    glyph = if (source.locked) Glyph.LOCK else Glyph.UNLOCK,
                    contentDescription = if (source.locked) "Unlock layer" else "Lock layer",
                    onClick = { onToggleLock(source.id, !source.locked) },
                    size = 28.dp,
                )
                VantaIconButton(
                    glyph = Glyph.ARROW_UP,
                    contentDescription = "Move layer up",
                    onClick = { onMove(displayIndex, displayIndex - 1) },
                    size = 26.dp,
                    enabled = displayIndex > 0,
                )
                VantaIconButton(
                    glyph = Glyph.ARROW_DOWN,
                    contentDescription = "Move layer down",
                    onClick = { onMove(displayIndex, displayIndex + 1) },
                    size = 26.dp,
                    enabled = displayIndex < display.lastIndex,
                )
                VantaIconButton(
                    glyph = Glyph.DELETE,
                    contentDescription = "Delete layer",
                    onClick = { onDelete(source) },
                    size = 26.dp,
                    tint = VantaMuted,
                )
            }
        }
    }
}
