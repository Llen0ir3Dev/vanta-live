package com.vanta.live.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.vanta.live.model.Scene
import com.vanta.live.model.SourceConfig
import com.vanta.live.model.SourceType
import com.vanta.live.ui.components.*
import com.vanta.live.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun ScenesScreen(
    vm: StudioViewModel,
    onEditScene: () -> Unit,
    onSelectSource: (String?) -> Unit,
) {
    val project by vm.project.collectAsStateWithLifecycle()
    var showNewScene by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Scene?>(null) }
    var deleteTarget by remember { mutableStateOf<Scene?>(null) }
    var duplicateTarget by remember { mutableStateOf<Scene?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            bottom = huge,
            start = screen,
            end = screen,
        ),
        verticalArrangement = Arrangement.spacedBy(group),
    ) {
        item {
            ScreenHeader(
                title = "Scenes",
                subtitle = "${project.scenes.size} scenes • tap to switch",
                trailing = {
                    VantaButton(
                        text = "New",
                        onClick = { showNewScene = true },
                        variant = ButtonVariant.Primary,
                        size = ButtonSize.Small,
                        leadingIcon = { VantaIcon(Glyph.ADD, Modifier.size(16.dp), TextInverse) },
                    )
                },
            )
        }

        item {
            VantaRow(modifier = Modifier.padding(horizontal = 0.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    VantaText(text = "Program scenes", style = titleSmall, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    VantaText(text = "Each scene owns its own layer stack and transforms.", style = bodySmall, color = TextTertiary)
                }
                VantaChip(text = "Synced", variant = ChipVariant.Info)
            }
        }

        items(project.scenes, key = { it.id }) { scene ->
            item {
                SceneCard(
                    scene = scene,
                    active = scene.id == project.activeSceneId,
                    canDelete = project.scenes.size > 1,
                    onActivate = { vm.setActiveScene(scene.id) },
                    onEdit = {
                        vm.setActiveScene(scene.id)
                        onSelectSource(scene.sources.firstOrNull { !it.type.isCanvas }?.id)
                        onEditScene()
                    },
                    onRename = { renameTarget = scene },
                    onDuplicate = { duplicateTarget = scene },
                    onDelete = { deleteTarget = scene },
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
            }
        }

        item {
            Box(modifier = Modifier.padding(horizontal = 0.dp)) {
                EmptyState(
                    icon = { VantaIcon(Glyph.SCENES, Modifier.size(24.dp), Purple) },
                    title = "Need another angle?",
                    body = "Create unlimited scenes. Only one scene is live at a time in V1.",
                    action = {
                        VantaButton(
                            text = "Add scene",
                            onClick = { showNewScene = true },
                            variant = ButtonVariant.Primary,
                            size = ButtonSize.Medium,
                            leadingIcon = { VantaIcon(Glyph.ADD, Modifier.size(16.dp), TextInverse) },
                        )
                    },
                )
            }
        }
    }

    if (showNewScene) {
        TextPromptDialog(
            title = "New scene",
            initial = "Scene ${project.scenes.size + 1}",
            confirmLabel = "Create",
            onConfirm = { name ->
                vm.createScene(name)
                showNewScene = false
            },
            onDismiss = { showNewScene = false },
        )
    }
    renameTarget?.let { target ->
        TextPromptDialog(
            title = "Rename scene",
            initial = target.name,
            onConfirm = { name ->
                vm.renameScene(target.id, name)
                renameTarget = null
            },
            onDismiss = { renameTarget = null },
        )
    }
    duplicateTarget?.let { target ->
        ConfirmDialog(
            title = "Duplicate ${target.name}?",
            message = "A copy is created with the same layers and becomes the active scene.",
            confirmLabel = "Duplicate",
            onConfirm = {
                vm.duplicateScene(target.id)
                duplicateTarget = null
            },
            onDismiss = { duplicateTarget = null },
        )
    }
    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Delete ${target.name}?",
            message = "This removes the scene and its layers. At least one scene is always kept.",
            confirmLabel = "Delete",
            onConfirm = {
                vm.deleteScene(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
            destructive = true,
        )
    }
}

@Composable
private fun SceneCard(
    scene: Scene,
    active: Boolean,
    canDelete: Boolean,
    onActivate: () -> Unit,
    onEdit: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VantaCard(elevated = false) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StagePreview(
                scene = scene,
                modifier = Modifier.width(136.dp),
            )
            Spacer(Modifier.width(group))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VantaText(
                        text = scene.name,
                        style = titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (active) {
                        Spacer(Modifier.width(inlineSm))
                        VantaStatusChip(text = "Active", state = StatusState.Connected)
                    }
                }

                VantaText(
                    text = "${scene.sources.count { !it.type.isCanvas }} layers • ${scene.sources.count { it.type == SourceType.TEXT }} text",
                    style = labelSmall,
                    color = TextTertiary,
                )

                Spacer(Modifier.height(inline))

                Row(horizontalArrangement = Arrangement.spacedBy(xs)) {
                    VantaIconButton(
                        onClick = onEdit,
                        variant = IconButtonVariant.Tonal,
                        contentDescription = "Edit ${scene.name}",
                    ) {
                        VantaIcon(Glyph.EDIT, Modifier.size(18.dp), Cyan)
                    }
                    VantaIconButton(
                        onClick = onRename,
                        variant = IconButtonVariant.Standard,
                        contentDescription = "Rename ${scene.name}",
                    ) {
                        VantaIcon(Glyph.TEXT, Modifier.size(18.dp), TextSecondary)
                    }
                    VantaIconButton(
                        onClick = onDuplicate,
                        variant = IconButtonVariant.Standard,
                        contentDescription = "Duplicate ${scene.name}",
                    ) {
                        VantaIcon(Glyph.LAYERS, Modifier.size(18.dp), TextSecondary)
                    }
                    VantaIconButton(
                        onClick = onDelete,
                        enabled = canDelete,
                        variant = IconButtonVariant.Destructive,
                        contentDescription = "Delete ${scene.name}",
                    ) {
                        VantaIcon(Glyph.DELETE, Modifier.size(18.dp), Live)
                    }
                }
            }
        }
    }
}

@Composable
fun SceneEditorScreen(
    vm: StudioViewModel,
    selectedSourceId: String?,
    onSelectSource: (String?) -> Unit,
    onBack: () -> Unit,
) {
    val project by vm.project.collectAsStateWithLifecycle()
    val scene = project.activeScene
    var showProperties by remember { mutableStateOf(false) }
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

    val overlays = scene?.sources?.filterNot { it.type.isCanvas }.orEmpty()
    val effectiveSelectedId = selectedSourceId ?: overlays.firstOrNull()?.id
    val selected = overlays.firstOrNull { it.id == effectiveSelectedId }
    var showAddSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = group, vertical = group),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VantaIconButton(
                onClick = onBack,
                variant = IconButtonVariant.Standard,
                contentDescription = "Back",
            ) {
                VantaIcon(Glyph.CHEVRON_RIGHT, Modifier.size(20.dp).rotate(180f), TextSecondary)
            }

            Column(modifier = Modifier.weight(1f).padding(horizontal = inline)) {
                VantaText(text = "Scene Editor", style = headlineSmall, color = TextPrimary)
                VantaText(text = scene?.name ?: "No scene", style = bodySmall, color = TextTertiary)
            }

            if (selected != null) {
                VantaChip(text = selected.name, variant = ChipVariant.Selected)
                Spacer(Modifier.width(inlineSm))
            }

            VantaIconButton(
                onClick = { showAddSheet = true },
                variant = IconButtonVariant.Filled,
                contentDescription = "Add source",
            ) {
                VantaIcon(Glyph.ADD, Modifier.size(20.dp), TextInverse)
            }
        }

        if (scene == null) {
            EmptyState(
                modifier = Modifier.fillMaxSize(),
                icon = { VantaIcon(Glyph.SCENES, Modifier.size(28.dp), Purple) },
                title = "No scene selected",
                body = "Choose a scene from the Scenes tab.",
                action = {
                    VantaButton(text = "Back", onClick = onBack, variant = ButtonVariant.Ghost)
                },
            )
            return@Column
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > maxHeight && maxWidth > 620.dp
            if (wide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = group, vertical = inline),
                    horizontalArrangement = Arrangement.spacedBy(group),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.4f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(group),
                    ) {
                        EditorStage(
                            scene = scene,
                            selectedSourceId = effectiveSelectedId,
                            onSelect = onSelectSource,
                            vm = vm,
                            onProperties = { showProperties = true },
                        )
                        LayerStrip(
                            scene = scene,
                            selectedSourceId = effectiveSelectedId,
                            onSelect = onSelectSource,
                            onVisible = vm::setSourceVisible,
                            onLock = vm::setSourceLocked,
                        )
                        Spacer(Modifier.height(xxl))
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(group),
                    ) {
                        EditorTransformPanel(
                            source = selected,
                            onUpdate = { update -> selected?.let { vm.updateSource(it.id, update) } },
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
                        InfoBanner(
                            message = "Drag layers to move. Pinch to scale and rotate, or drag a corner handle to resize.",
                            variant = InfoVariant.Info,
                        )
                        Spacer(Modifier.height(xxl))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = group, vertical = inline),
                    verticalArrangement = Arrangement.spacedBy(group),
                ) {
                    EditorStage(
                        scene = scene,
                        selectedSourceId = effectiveSelectedId,
                        onSelect = onSelectSource,
                        vm = vm,
                        onProperties = { showProperties = true },
                    )
                    LayerStrip(
                        scene = scene,
                        selectedSourceId = effectiveSelectedId,
                        onSelect = onSelectSource,
                        onVisible = vm::setSourceVisible,
                        onLock = vm::setSourceLocked,
                    )
                    EditorTransformPanel(
                        source = selected,
                        onUpdate = { update -> selected?.let { vm.updateSource(it.id, update) } },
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
                    InfoBanner(
                        message = "Drag layers to move. Pinch to scale and rotate, or drag a corner handle to resize.",
                        variant = InfoVariant.Info,
                    )
                    Spacer(Modifier.height(huge))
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
private fun EditorStage(
    scene: Scene,
    selectedSourceId: String?,
    onSelect: (String?) -> Unit,
    vm: StudioViewModel,
    onProperties: () -> Unit,
) {
    VantaCard {
        StagePreview(
            scene = scene,
            modifier = Modifier.fillMaxWidth(),
            selectedSourceId = selectedSourceId,
            interactive = true,
            showHandles = true,
            onSelect = onSelect,
            onTransform = vm::applyPreviewGesture,
            onResize = vm::resizeSource,
            chrome = true,
        )
        Spacer(Modifier.height(group))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VantaText(
                text = "Select a layer, then drag inside the stage.",
                style = labelSmall,
                color = TextDisabled,
                modifier = Modifier.weight(1f),
            )
            VantaButton(
                text = "Properties",
                onClick = onProperties,
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
                leadingIcon = { VantaIcon(Glyph.EDIT, Modifier.size(16.dp), TextPrimary) },
            )
        }
    }
}

@Composable
private fun LayerStrip(
    scene: Scene,
    selectedSourceId: String?,
    onSelect: (String?) -> Unit,
    onVisible: (String, Boolean) -> Unit,
    onLock: (String, Boolean) -> Unit,
) {
    val display = scene.sources.filterNot { it.type.isCanvas }.reversed()
    if (display.isEmpty()) {
        InfoBanner(
            message = "This scene has no overlay layers. Add one with the + button above.",
            variant = InfoVariant.Neutral,
        )
        return
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(inlineSm)) {
        items(display, key = { it.id }) { source ->
            val selected = source.id == selectedSourceId
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(card))
                    .background(if (selected) Purple.copy(alpha = 0.16f) else SurfaceElevated)
                    .border(
                        1.dp,
                        if (selected) Purple else Border,
                        RoundedCornerShape(card),
                    )
                    .clickable { onSelect(source.id) }
                    .padding(inline),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceTypeBadge(source.type, size = 28.dp)
                Spacer(Modifier.width(inlineSm))
                VantaText(
                    text = source.name,
                    style = labelMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(72.dp),
                )
                VantaIconButton(
                    onClick = { onVisible(source.id, !source.visible) },
                    variant = if (source.visible) IconButtonVariant.Tonal else IconButtonVariant.Ghost,
                    contentDescription = "Toggle visibility",
                ) {
                    VantaIcon(
                        if (source.visible) Glyph.EYE else Glyph.EYE_OFF,
                        Modifier.size(18.dp),
                        if (source.visible) Cyan else TextTertiary,
                    )
                }
                VantaIconButton(
                    onClick = { onLock(source.id, !source.locked) },
                    variant = if (source.locked) IconButtonVariant.Tonal else IconButtonVariant.Ghost,
                    contentDescription = "Toggle lock",
                ) {
                    VantaIcon(
                        if (source.locked) Glyph.LOCK else Glyph.UNLOCK,
                        Modifier.size(18.dp),
                        if (source.locked) Cyan else TextTertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorTransformPanel(
    source: SourceConfig?,
    onUpdate: ((SourceConfig) -> SourceConfig) -> Unit,
    onReset: () -> Unit,
    onProperties: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    VantaSection(
        title = "Transform",
        trailing = { VantaChip(text = source?.name ?: "No layer", variant = ChipVariant.Default) },
    ) {
        if (source == null) {
            Spacer(Modifier.height(group))
            VantaText(
                text = "Tap a layer or add one to start editing.",
                style = bodyMedium,
                color = TextTertiary,
            )
            return@VantaSection
        }

        if (source.locked) {
            Spacer(Modifier.height(group))
            InfoBanner(
                message = "This layer is locked. Unlock it to change its transform.",
                variant = InfoVariant.Warning,
            )
        }

        val t = source.transform
        TransformSliderRow("X", t.x, -0.5f..1.5f, percentString(t.x)) { value ->
            onUpdate { it.copy(transform = it.transform.copy(x = value).sanitized()) }
        }
        TransformSliderRow("Y", t.y, -0.5f..1.5f, percentString(t.y)) { value ->
            onUpdate { it.copy(transform = it.transform.copy(y = value).sanitized()) }
        }
        TransformSliderRow("Width", t.width, 0.05f..1.5f, percentString(t.width)) { value ->
            onUpdate { it.copy(transform = it.transform.copy(width = value).sanitized()) }
        }
        TransformSliderRow("Height", t.height, 0.05f..1.5f, percentString(t.height)) { value ->
            onUpdate { it.copy(transform = it.transform.copy(height = value).sanitized()) }
        }
        TransformSliderRow("Rotation", t.rotationDeg, 0f..360f, "${t.rotationDeg.roundToInt()}°") { value ->
            onUpdate { it.copy(transform = it.transform.copy(rotationDeg = value).sanitized()) }
        }
        TransformSliderRow("Opacity", t.opacity, 0f..1f, percentString(t.opacity)) { value ->
            onUpdate { it.copy(transform = it.transform.copy(opacity = value).sanitized()) }
        }
        Spacer(Modifier.height(group))
        Row(horizontalArrangement = Arrangement.spacedBy(inlineSm)) {
            VantaButton(text = "Reset", onClick = onReset, variant = ButtonVariant.Secondary, size = ButtonSize.Small)
            VantaButton(text = "Properties", onClick = onProperties, variant = ButtonVariant.Secondary, size = ButtonSize.Small, leadingIcon = { VantaIcon(Glyph.EDIT, Modifier.size(14.dp), TextPrimary) })
            VantaButton(text = "Duplicate", onClick = onDuplicate, variant = ButtonVariant.Secondary, size = ButtonSize.Small, leadingIcon = { VantaIcon(Glyph.LAYERS, Modifier.size(14.dp), TextPrimary) })
        }
        Spacer(Modifier.height(group))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
        ) {
            VantaIconButton(
                onClick = onDelete,
                variant = IconButtonVariant.Destructive,
                contentDescription = "Delete layer",
            ) {
                VantaIcon(Glyph.DELETE, Modifier.size(18.dp), Live)
            }
            Spacer(Modifier.width(inlineSm))
            VantaText(text = "Delete this layer", style = labelMedium, color = TextTertiary)
        }
    }
}

@Composable
private fun TransformSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onChange: (Float) -> Unit,
) {
    VantaSlider(
        label = label,
        value = value.coerceIn(range.start, range.endInclusive),
        valueRange = range,
        onValueChange = onChange,
        valueLabel = valueLabel,
        accentColor = PurpleElectric,
    )
}