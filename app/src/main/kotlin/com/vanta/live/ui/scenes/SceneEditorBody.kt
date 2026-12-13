package com.vanta.live.ui.scenes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanta.live.auth.StreamAspect
import com.vanta.live.model.Scene
import com.vanta.live.model.SceneLayoutPreset
import com.vanta.live.model.SourceConfig
import com.vanta.live.model.SourceType
import com.vanta.live.model.StudioProject
import com.vanta.live.model.applyLayoutPreset
import com.vanta.live.ui.AddSourceSheet
import com.vanta.live.ui.ConfirmDialog
import com.vanta.live.ui.SourceEditorSheet
import com.vanta.live.ui.StudioViewModel
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.SourceTypeBadge
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.components.percentString
import com.vanta.live.ui.rememberImagePicker
import com.vanta.live.ui.theme.Vanta
import com.vanta.live.ui.theme.VantaDisplay
import kotlin.math.roundToInt

/**
 * Functional scene editor: stage preview at the selected broadcast aspect, the
 * ordered layer stack, quick transforms and the full per-source property sheet.
 *
 * All mutations are real [StudioViewModel] operations, so they persist through
 * the existing project store. The shell owns Android back handling; this screen
 * only exposes an explicit back affordance.
 */
@Composable
fun SceneEditorBody(
    vm: StudioViewModel,
    aspect: StreamAspect,
    onAspectChange: (StreamAspect) -> Unit,
    selectedSourceId: String?,
    onSelectSource: (String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val project by vm.project.collectAsStateWithLifecycle()
    val colors = Vanta.colors
    val scene = project.activeScene

    var showAddSheet by remember { mutableStateOf(false) }
    var showProperties by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SourceConfig?>(null) }
    var imageTargetId by remember { mutableStateOf<String?>(null) }
    var layoutPresetOpen by remember { mutableStateOf(false) }
    var dirtySnapshot by remember { mutableStateOf<StudioProject?>(null) }

    val canUndo = vm.history.value.canUndo()
    val canRedo = vm.history.value.canRedo()

    // Auto-save is handled by ProjectStore; this tracks UI-level "has changes
    // since last acknowledgment" for the save indicator.
    var lastSeenProject by remember { mutableStateOf<StudioProject?>(null) }
    val dirty = lastSeenProject != project.value
    LaunchedEffect(project.value) {
        lastSeenProject = project.value
    }

    val pickImage = rememberImagePicker { path ->
        val target = imageTargetId
        if (target != null) {
            vm.setSourceImage(target, path)
        } else {
            vm.addImageSource(path, asOverlay = false)
        }
        imageTargetId = null
    }

    val overlays = scene?.sources?.filterNot { it.type.isCanvas }.orEmpty()
    val selected = overlays.firstOrNull { it.id == selectedSourceId } ?: overlays.firstOrNull()
    val effectiveSelectedId = selected?.id

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        EditorHeader(
            scene = scene,
            selected = selected,
            aspect = aspect,
            onAspectChange = onAspectChange,
            onBack = onBack,
            onAddSource = { showAddSheet = true },
            onUndo = { vm.undo() },
            onRedo = { vm.redo() },
            canUndo = canUndo,
            canRedo = canRedo,
            dirty = dirty,
        )

        if (scene == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VantaIcon(Glyph.SCENES, Modifier.size(28.dp), colors.textTertiary)
                Text(
                    text = "No scene selected",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Text(
                    text = "Choose a scene from the Scenes tab first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                EditorPillButton(text = "Back", onClick = onBack)
            }
            return@Column
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > maxHeight && maxWidth > 620.dp
            if (wide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.35f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StageCard(
                            scene = scene,
                            aspect = aspect,
                            selectedSourceId = effectiveSelectedId,
                            onSelect = onSelectSource,
                            vm = vm,
                            onProperties = { showProperties = true },
                            maxHeight = 280.dp,
                        )
                        LayerList(
                            scene = scene,
                            selectedSourceId = effectiveSelectedId,
                            onSelect = onSelectSource,
                            onProperties = {
                                onSelectSource(it.id)
                                showProperties = true
                            },
                            onDuplicate = { source ->
                                onSelectSource(source.id)
                                vm.duplicateSource(source.id)
                            },
                            onDelete = { deleteTarget = it },
                            onVisible = vm::setSourceVisible,
                            onLocked = vm::setSourceLocked,
                            onMoveDisplay = vm::moveSourceDisplay,
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TransformPanel(
                            source = selected,
                            onUpdate = { update ->
                                selected?.let { vm.updateSource(it.id, update) }
                            },
                            onReset = { selected?.let { vm.resetTransform(it.id) } },
                            onProperties = { showProperties = true },
                            onDuplicate = {
                                selected?.let {
                                    vm.duplicateSource(it.id)
                                    onSelectSource(null)
                                }
                            },
                            onDelete = { deleteTarget = selected },
                        )
                        EditorNote(
                            text = "Drag layers inside the stage to move them. Pinch to scale and rotate, or drag a corner handle to resize.",
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StageCard(
                        scene = scene,
                        aspect = aspect,
                        selectedSourceId = effectiveSelectedId,
                        onSelect = onSelectSource,
                        vm = vm,
                        onProperties = { showProperties = true },
                        maxHeight = 300.dp,
                    )
                    LayerList(
                        scene = scene,
                        selectedSourceId = effectiveSelectedId,
                        onSelect = onSelectSource,
                        onProperties = {
                            onSelectSource(it.id)
                            showProperties = true
                        },
                        onDuplicate = { source ->
                            onSelectSource(source.id)
                            vm.duplicateSource(source.id)
                        },
                        onDelete = { deleteTarget = it },
                        onVisible = vm::setSourceVisible,
                        onLocked = vm::setSourceLocked,
                        onMoveDisplay = vm::moveSourceDisplay,
                    )
                    TransformPanel(
                        source = selected,
                        onUpdate = { update ->
                            selected?.let { vm.updateSource(it.id, update) }
                        },
                        onReset = { selected?.let { vm.resetTransform(it.id) } },
                        onProperties = { showProperties = true },
                        onDuplicate = {
                            selected?.let {
                                vm.duplicateSource(it.id)
                                onSelectSource(null)
                            }
                        },
                        onDelete = { deleteTarget = selected },
                    )
                    EditorNote(
                        text = "Drag layers inside the stage to move them. Pinch to scale and rotate, or drag a corner handle to resize.",
                    )
                    Spacer(Modifier.height(20.dp))
                }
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

    if (showProperties && selected != null) {
        SourceEditorSheet(
            source = selected,
            onUpdate = { update -> vm.updateSource(selected.id, update) },
            onPickImage = {
                imageTargetId = selected.id
                pickImage()
            },
            onDuplicate = {
                vm.duplicateSource(selected.id)
                showProperties = false
                onSelectSource(null)
            },
            onDelete = {
                showProperties = false
                deleteTarget = selected
            },
            onDismiss = { showProperties = false },
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Delete ${target.name}?",
            message = "The layer is removed from this scene.",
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
private fun OrientationToggle(
    aspect: StreamAspect,
    onSelect: (StreamAspect) -> Unit,
) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceElevated)
            .border(1.dp, colors.border, RoundedCornerShape(50))
            .padding(horizontal = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StreamAspect.entries.forEach { a ->
            val isSelected = a == aspect
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) colors.accent else Color.Transparent)
                    .clickable(onClick = { onSelect(a) })
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = a.label,
                    color = if (isSelected) colors.onAccent else colors.textSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun LayoutPresetMenu(
    scene: Scene?,
    aspect: StreamAspect,
    onApply: (SceneLayoutPreset) -> Unit,
    isOpen: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Vanta.colors
    Box {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.border, RoundedCornerShape(50))
                .clickable(onClick = onToggle)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VantaIcon(
                    glyph = Glyph.LAYERS,
                    modifier = Modifier.size(14.dp),
                    tint = colors.textSecondary,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Layout",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                VantaIcon(
                    glyph = Glyph.CHEVRON_DOWN,
                    modifier = Modifier.size(12.dp),
                    tint = colors.textSecondary,
                )
            }
        }
        if (isOpen && scene != null) {
            DropdownMenu(
                expanded = isOpen,
                onDismissRequest = onDismiss,
            ) {
                SceneLayoutPreset.entries.forEach { preset ->
                    DropdownMenuItem(
                        text = { Text(preset.label, color = colors.textPrimary) },
                        onClick = { onApply(preset) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SaveIndicator(dirty: Boolean) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceElevated)
            .border(1.dp, colors.border, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (dirty) colors.warning else colors.success),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = if (dirty) "Saving…" else "Saved",
            color = colors.textSecondary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun EditorHeader(
    scene: Scene?,
    selected: SourceConfig?,
    aspect: StreamAspect,
    onAspectChange: (StreamAspect) -> Unit,
    onBack: () -> Unit,
    onAddSource: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    dirty: Boolean,
) {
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
                .border(1.dp, colors.borderStrong, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            VantaIcon(
                glyph = Glyph.CHEVRON_RIGHT,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(180f),
                tint = colors.textPrimary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "SCENE EDITOR",
                style = VantaDisplay.section,
                color = colors.textTertiary,
            )
            Text(
                text = scene?.name ?: "No scene",
                style = VantaDisplay.title,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            OrientationToggle(
                aspect = aspect,
                onSelect = onAspectChange,
            )
            LayoutPresetMenu(
                scene = scene,
                aspect = aspect,
                onApply = { preset ->
                    scene?.let {
                        val updated = it.applyLayoutPreset(preset, aspect == StreamAspect.PORTRAIT)
                        vm.updateScene(updated)
                    }
                    layoutPresetOpen = false
                },
                isOpen = layoutPresetOpen,
                onToggle = { layoutPresetOpen = !layoutPresetOpen },
                onDismiss = { layoutPresetOpen = false },
            )
            if (selected != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = selected.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(96.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        EditorIconButton(
            glyph = Glyph.UNDO,
            contentDescription = "Undo",
            onClick = onUndo,
            enabled = canUndo,
            tint = colors.textPrimary,
            size = 42.dp,
        )
        EditorIconButton(
            glyph = Glyph.REDO,
            contentDescription = "Redo",
            onClick = onRedo,
            enabled = canRedo,
            tint = colors.textPrimary,
            size = 42.dp,
        )
        SaveIndicator(dirty = dirty)
        Spacer(Modifier.width(8.dp))
        EditorIconButton(
            glyph = Glyph.ADD,
            contentDescription = "Add source",
            onClick = onAddSource,
            tint = colors.textPrimary,
            size = 42.dp,
        )
    }
}

@Composable
private fun AspectChip(aspect: StreamAspect) {
    val colors = Vanta.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceElevated)
            .border(1.dp, colors.border, RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = aspect.label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun StageCard(
    scene: Scene,
    aspect: StreamAspect,
    selectedSourceId: String?,
    onSelect: (String?) -> Unit,
    vm: StudioViewModel,
    onProperties: () -> Unit,
    maxHeight: androidx.compose.ui.unit.Dp,
) {
    val colors = Vanta.colors
    EditorPanel(contentPadding = PaddingValues(10.dp)) {
        SceneStage(
            scene = scene,
            aspect = aspect,
            maxHeight = maxHeight,
            selectedSourceId = selectedSourceId,
            interactive = true,
            showHandles = true,
            onSelect = { onSelect(it) },
            onTransform = vm::applyPreviewGesture,
            onResize = vm::resizeSource,
            chrome = true,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Select a layer, then drag inside the stage.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textTertiary,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            EditorPillButton(
                text = "Properties",
                glyph = Glyph.EDIT,
                onClick = onProperties,
                enabled = selectedSourceId != null,
            )
        }
    }
}

@Composable
private fun LayerList(
    scene: Scene,
    selectedSourceId: String?,
    onSelect: (String?) -> Unit,
    onProperties: (SourceConfig) -> Unit,
    onDuplicate: (SourceConfig) -> Unit,
    onDelete: (SourceConfig) -> Unit,
    onVisible: (String, Boolean) -> Unit,
    onLocked: (String, Boolean) -> Unit,
    onMoveDisplay: (Int, Int) -> Unit,
) {
    val colors = Vanta.colors
    val displayOrder = scene.sources.filterNot { it.type.isCanvas }.reversed()
    EditorPanel(contentPadding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "LAYERS",
                style = VantaDisplay.section,
                color = colors.textTertiary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (displayOrder.size == 1) "1" else "${displayOrder.size}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textTertiary,
            )
        }
        Spacer(Modifier.height(8.dp))
        if (displayOrder.isEmpty()) {
            EditorNote(text = "This scene has no overlay layers yet. Use the + button to add one.")
            Spacer(Modifier.height(4.dp))
        } else {
            displayOrder.forEachIndexed { displayIndex, source ->
                SourceRow(
                    source = source,
                    selected = source.id == selectedSourceId,
                    canMoveUp = displayIndex > 0,
                    canMoveDown = displayIndex < displayOrder.lastIndex,
                    onClick = { onSelect(source.id) },
                    onProperties = { onProperties(source) },
                    onDuplicate = { onDuplicate(source) },
                    onDelete = { onDelete(source) },
                    onVisible = { onVisible(source.id, !source.visible) },
                    onLocked = { onLocked(source.id, !source.locked) },
                    onMoveUp = {
                        if (displayIndex > 0) onMoveDisplay(displayIndex, displayIndex - 1)
                    },
                    onMoveDown = {
                        if (displayIndex < displayOrder.lastIndex) {
                            onMoveDisplay(displayIndex, displayIndex + 1)
                        }
                    },
                )
                if (displayIndex != displayOrder.lastIndex) {
                    Spacer(Modifier.height(7.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.backgroundSecondary.copy(alpha = 0.7f))
                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SourceTypeBadge(SourceType.SCREEN)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Device display",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                )
                Text(
                    text = "Program canvas · fixed",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textTertiary,
                )
            }
            VantaIcon(
                glyph = Glyph.LOCK,
                modifier = Modifier.size(14.dp),
                tint = colors.textTertiary,
            )
        }
    }
}

@Composable
private fun SourceRow(
    source: SourceConfig,
    selected: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onProperties: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onVisible: () -> Unit,
    onLocked: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val colors = Vanta.colors
    var menuOpen by remember(source.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val background = if (selected) colors.accent.copy(alpha = 0.16f) else colors.surfaceElevated
    val borderColor = if (selected) colors.accent.copy(alpha = 0.55f) else colors.border

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceTypeBadge(source.type)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = source.name,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row {
                Text(
                    text = source.type.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textTertiary,
                    maxLines = 1,
                )
                if (!source.visible) {
                    Text(
                        text = " · hidden",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.warning,
                    )
                }
                if (source.locked) {
                    Text(
                        text = " · locked",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                }
            }
        }
        EditorIconButton(
            glyph = if (source.visible) Glyph.EYE else Glyph.EYE_OFF,
            contentDescription = if (source.visible) "Hide layer" else "Show layer",
            onClick = onVisible,
            tint = if (source.visible) colors.cyan else colors.textTertiary,
            size = 30.dp,
        )
        EditorIconButton(
            glyph = if (source.locked) Glyph.LOCK else Glyph.UNLOCK,
            contentDescription = if (source.locked) "Unlock layer" else "Lock layer",
            onClick = onLocked,
            tint = if (source.locked) colors.warning else colors.textTertiary,
            size = 30.dp,
        )
        Box {
            EditorIconButton(
                glyph = Glyph.MORE,
                contentDescription = "Layer actions",
                onClick = { menuOpen = true },
                tint = colors.textSecondary,
                size = 30.dp,
            )
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Properties", color = colors.textPrimary) },
                    leadingIcon = {
                        VantaIcon(Glyph.EDIT, Modifier.size(18.dp), colors.cyan)
                    },
                    onClick = {
                        menuOpen = false
                        onProperties()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Move up", color = colors.textPrimary) },
                    leadingIcon = {
                        VantaIcon(Glyph.ARROW_UP, Modifier.size(18.dp), colors.textSecondary)
                    },
                    enabled = canMoveUp,
                    onClick = {
                        menuOpen = false
                        onMoveUp()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Move down", color = colors.textPrimary) },
                    leadingIcon = {
                        VantaIcon(Glyph.ARROW_DOWN, Modifier.size(18.dp), colors.textSecondary)
                    },
                    enabled = canMoveDown,
                    onClick = {
                        menuOpen = false
                        onMoveDown()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Duplicate", color = colors.textPrimary) },
                    leadingIcon = {
                        VantaIcon(Glyph.LAYERS, Modifier.size(18.dp), colors.textSecondary)
                    },
                    onClick = {
                        menuOpen = false
                        onDuplicate()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = colors.live) },
                    leadingIcon = {
                        VantaIcon(Glyph.DELETE, Modifier.size(18.dp), colors.live)
                    },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun TransformPanel(
    source: SourceConfig?,
    onUpdate: ((SourceConfig) -> SourceConfig) -> Unit,
    onReset: () -> Unit,
    onProperties: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = Vanta.colors
    EditorPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "TRANSFORM",
                style = VantaDisplay.section,
                color = colors.textTertiary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = source?.name ?: "No layer",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(120.dp),
            )
        }
        if (source == null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Select a layer or add one to start editing.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(4.dp))
            return@EditorPanel
        }
        if (source.locked) {
            Spacer(Modifier.height(8.dp))
            EditorNote(text = "This layer is locked. Unlock it to change its transform on the stage.", accent = colors.warning)
        }
        val t = source.transform
        TransformSlider("X", t.x, -0.5f..1.5f, percentString(t.x)) { value ->
            onUpdate { it.copy(transform = it.transform.copy(x = value).sanitized()) }
        }
        TransformSlider("Y", t.y, -0.5f..1.5f, percentString(t.y)) { value ->
            onUpdate { it.copy(transform = it.transform.copy(y = value).sanitized()) }
        }
        TransformSlider("Width", t.width, 0.05f..1.5f, percentString(t.width)) { value ->
            onUpdate { it.copy(transform = it.transform.copy(width = value).sanitized()) }
        }
        TransformSlider("Height", t.height, 0.05f..1.5f, percentString(t.height)) { value ->
            onUpdate { it.copy(transform = it.transform.copy(height = value).sanitized()) }
        }
        TransformSlider("Rotation", t.rotationDeg, 0f..360f, "${t.rotationDeg.roundToInt()}°") { value ->
            onUpdate { it.copy(transform = it.transform.copy(rotationDeg = value).sanitized()) }
        }
        TransformSlider("Opacity", t.opacity, 0f..1f, percentString(t.opacity)) { value ->
            onUpdate { it.copy(transform = it.transform.copy(opacity = value).sanitized()) }
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditorPillButton(text = "Reset", onClick = onReset, primary = false)
            EditorPillButton(text = "Properties", glyph = Glyph.EDIT, onClick = onProperties, primary = false)
            EditorPillButton(text = "Duplicate", glyph = Glyph.LAYERS, onClick = onDuplicate, primary = false)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            EditorIconButton(
                glyph = Glyph.DELETE,
                contentDescription = "Delete layer",
                onClick = onDelete,
                tint = colors.live,
                size = 32.dp,
            )
            Text(
                text = "Delete this layer",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun TransformSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onChange: (Float) -> Unit,
) {
    val colors = Vanta.colors
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = colors.accentElectric,
                activeTrackColor = colors.accent.copy(alpha = 0.8f),
                inactiveTrackColor = colors.surfaceStrong,
            ),
            modifier = Modifier.height(30.dp),
        )
    }
}

@Composable
private fun EditorPanel(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = Vanta.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
            .padding(contentPadding),
        content = content,
    )
}

@Composable
private fun EditorNote(
    text: String,
    accent: Color = Vanta.colors.cyan,
) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.09f))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent.copy(alpha = 0.8f)),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun EditorIconButton(
    glyph: Glyph,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 36.dp,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        VantaIcon(
            glyph = glyph,
            modifier = Modifier.size(size * 0.5f),
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
        )
    }
}

@Composable
private fun EditorPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: Glyph? = null,
    primary: Boolean = true,
    enabled: Boolean = true,
) {
    val colors = Vanta.colors
    val background = when {
        !enabled -> colors.surfaceElevated
        primary -> colors.accent
        else -> colors.surfaceElevated
    }
    val content = when {
        !enabled -> colors.textTertiary
        primary -> colors.onAccent
        else -> colors.textPrimary
    }
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(
                1.dp,
                if (primary && enabled) colors.accentElectric.copy(alpha = 0.6f) else colors.border,
                shape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (glyph != null) {
            VantaIcon(glyph, Modifier.size(14.dp), content)
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = content,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
