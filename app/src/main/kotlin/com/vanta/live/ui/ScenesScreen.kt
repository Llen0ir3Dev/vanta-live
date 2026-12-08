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
import com.vanta.live.ui.components.EmptyState
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.InfoNote
import com.vanta.live.ui.components.MiniChip
import com.vanta.live.ui.components.ScreenHeader
import com.vanta.live.ui.components.SectionLabel
import com.vanta.live.ui.components.SourceTypeBadge
import com.vanta.live.ui.components.StatusPill
import com.vanta.live.ui.components.VantaButton
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.components.VantaIconButton
import com.vanta.live.ui.components.VantaPanel
import com.vanta.live.ui.components.VantaSlider
import com.vanta.live.ui.components.percentString
import com.vanta.live.ui.theme.VantaBorder
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaFaint
import com.vanta.live.ui.theme.VantaLive
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaPurple
import com.vanta.live.ui.theme.VantaSurface
import com.vanta.live.ui.theme.VantaSurfaceElevated
import com.vanta.live.ui.theme.VantaText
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
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenHeader(
                title = "Scenes",
                subtitle = "${project.scenes.size} scenes • tap to switch",
                trailing = {
                    VantaButton(
                        text = "New",
                        onClick = { showNewScene = true },
                        glyph = Glyph.ADD,
                    )
                },
            )
        }
        item {
            Row(Modifier.padding(horizontal = 16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Program scenes",
                        color = VantaText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Each scene owns its own layer stack and transforms.",
                        color = VantaMuted,
                        fontSize = 10.sp,
                    )
                }
                MiniChip(text = "Synced", color = VantaCyan)
            }
        }
        items(project.scenes, key = { it.id }) { scene ->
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
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item {
            Box(Modifier.padding(horizontal = 16.dp)) {
                EmptyState(
                    glyph = Glyph.SCENES,
                    title = "Need another angle?",
                    body = "Create unlimited scenes. Only one scene is live at a time in V1.",
                    action = {
                        VantaButton(
                            text = "Add scene",
                            onClick = { showNewScene = true },
                            glyph = Glyph.ADD,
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
            onConfirm = {
                vm.deleteScene(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) VantaPurple.copy(alpha = 0.12f) else VantaSurface)
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) VantaPurple else VantaBorder,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onActivate)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StagePreview(
            scene = scene,
            modifier = Modifier.width(136.dp),
        )
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = scene.name,
                    color = VantaText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (active) {
                    Spacer(Modifier.width(6.dp))
                    StatusPill(text = "Active", color = VantaCyan)
                }
            }
            Text(
                text = "${scene.sources.count { !it.type.isCanvas }} layers • ${scene.sources.count { it.type == SourceType.TEXT }} text",
                color = VantaMuted,
                fontSize = 9.sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                VantaIconButton(
                    glyph = Glyph.EDIT,
                    contentDescription = "Edit ${scene.name}",
                    onClick = onEdit,
                    size = 30.dp,
                    tint = VantaCyan,
                )
                VantaIconButton(
                    glyph = Glyph.TEXT,
                    contentDescription = "Rename ${scene.name}",
                    onClick = onRename,
                    size = 30.dp,
                )
                VantaIconButton(
                    glyph = Glyph.LAYERS,
                    contentDescription = "Duplicate ${scene.name}",
                    onClick = onDuplicate,
                    size = 30.dp,
                )
                VantaIconButton(
                    glyph = Glyph.DELETE,
                    contentDescription = "Delete ${scene.name}",
                    onClick = onDelete,
                    size = 30.dp,
                    enabled = canDelete,
                    tint = VantaLive,
                )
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

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VantaIconButton(
                glyph = Glyph.CHEVRON_RIGHT,
                contentDescription = "Back",
                onClick = onBack,
                modifier = Modifier.rotate(180f),
            )
            Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                Text(
                    text = "Scene editor",
                    color = VantaText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = scene?.name ?: "No scene",
                    color = VantaMuted,
                    fontSize = 10.sp,
                )
            }
            if (selected != null) {
                MiniChip(text = selected.name, color = VantaCyan)
                Spacer(Modifier.width(6.dp))
            }
            VantaIconButton(
                glyph = Glyph.ADD,
                contentDescription = "Add source",
                onClick = { showAddSheet = true },
                tint = VantaCyan,
            )
        }

        if (scene == null) {
            EmptyState(
                glyph = Glyph.SCENES,
                title = "No scene selected",
                body = "Choose a scene from the Scenes tab.",
                action = { VantaButton(text = "Back", onClick = onBack, primary = false) },
            )
            return@Column
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > maxHeight && maxWidth > 620.dp
            if (wide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.4f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                        Spacer(Modifier.height(12.dp))
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                        InfoNote(
                            text = "Drag layers to move. Pinch to scale and rotate, or drag a corner handle to resize.",
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
                    InfoNote(
                        text = "Drag layers to move. Pinch to scale and rotate, or drag a corner handle to resize.",
                    )
                    Spacer(Modifier.height(18.dp))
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
private fun EditorStage(
    scene: Scene,
    selectedSourceId: String?,
    onSelect: (String?) -> Unit,
    vm: StudioViewModel,
    onProperties: () -> Unit,
) {
    VantaPanel(contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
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
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Select a layer, then drag inside the stage.",
                color = VantaFaint,
                fontSize = 9.sp,
                modifier = Modifier.weight(1f),
            )
            VantaButton(
                text = "Properties",
                onClick = onProperties,
                primary = false,
                glyph = Glyph.EDIT,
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
        InfoNote(text = "This scene has no overlay layers. Add one with the + button above.")
        return
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(display, key = { it.id }) { source ->
            val selected = source.id == selectedSourceId
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) VantaPurple.copy(alpha = 0.2f) else VantaSurfaceElevated)
                    .border(
                        1.dp,
                        if (selected) VantaPurple else VantaBorder,
                        RoundedCornerShape(12.dp),
                    )
                    .clickable { onSelect(source.id) }
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceTypeBadge(source.type)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = source.name,
                    color = VantaText,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(72.dp),
                )
                VantaIconButton(
                    glyph = if (source.visible) Glyph.EYE else Glyph.EYE_OFF,
                    contentDescription = "Toggle visibility",
                    onClick = { onVisible(source.id, !source.visible) },
                    size = 26.dp,
                    active = source.visible,
                )
                VantaIconButton(
                    glyph = if (source.locked) Glyph.LOCK else Glyph.UNLOCK,
                    contentDescription = "Toggle lock",
                    onClick = { onLock(source.id, !source.locked) },
                    size = 26.dp,
                )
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
    VantaPanel {
        SectionLabel(
            text = "Transform",
            trailing = { MiniChip(text = source?.name ?: "No layer", color = VantaMuted) },
        )
        if (source == null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Tap a layer or add one to start editing.",
                color = VantaMuted,
                fontSize = 11.sp,
            )
            return@VantaPanel
        }
        if (source.locked) {
            Spacer(Modifier.height(6.dp))
            InfoNote(text = "This layer is locked. Unlock it to change its transform.")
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
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VantaButton(text = "Reset", onClick = onReset, primary = false)
            VantaButton(text = "Properties", onClick = onProperties, primary = false, glyph = Glyph.EDIT)
            VantaButton(text = "Duplicate", onClick = onDuplicate, primary = false, glyph = Glyph.LAYERS)
        }
        Spacer(Modifier.height(4.dp))
        Row {
            VantaIconButton(
                glyph = Glyph.DELETE,
                contentDescription = "Delete layer",
                onClick = onDelete,
                tint = VantaLive,
            )
            Text(
                text = "Delete this layer",
                color = VantaMuted,
                fontSize = 10.sp,
                modifier = Modifier.padding(start = 2.dp),
            )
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
    )
}
