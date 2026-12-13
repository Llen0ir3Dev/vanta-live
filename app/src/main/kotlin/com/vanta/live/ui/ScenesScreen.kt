package com.vanta.live.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanta.live.auth.StreamAspect
import com.vanta.live.model.Scene
import com.vanta.live.model.StudioProject
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.scenes.SceneEditorBody
import com.vanta.live.ui.scenes.SceneStage
import com.vanta.live.ui.scenes.reorderScenes
import com.vanta.live.ui.theme.Vanta
import com.vanta.live.ui.theme.VantaDisplay
import kotlin.math.roundToInt

private val SceneRowHeight = 64.dp
private val SceneRowGap = 8.dp

/**
 * Program scenes tab.
 *
 * The stage mirrors the currently live scene at the chosen broadcast aspect;
 * one scene is live at a time, and each row below the stage activates a scene.
 * All mutations go through [StudioViewModel] so the existing project store keeps
 * everything persistent.
 */
@Composable
fun ScenesScreen(
    vm: StudioViewModel,
    aspect: StreamAspect,
    onAspectChange: (StreamAspect) -> Unit,
    onEditScene: (sceneId: String) -> Unit,
    onSelectSource: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val project by vm.project.collectAsStateWithLifecycle()
    val colors = Vanta.colors

    var showNewScene by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Scene?>(null) }
    var duplicateTarget by remember { mutableStateOf<Scene?>(null) }
    var deleteTarget by remember { mutableStateOf<Scene?>(null) }
    var showFullPreview by remember { mutableStateOf(false) }

    val active = project.activeScene

    fun openEditor(scene: Scene) {
        vm.setActiveScene(scene.id)
        onSelectSource(scene.sources.firstOrNull { !it.type.isCanvas }?.id)
        onEditScene(scene.id)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            ScenesHeader(
                activeName = active?.name,
                sceneCount = project.scenes.size,
                onPreview = { if (active != null) showFullPreview = true },
                onAddScene = { showNewScene = true },
            )
        }
        item {
            if (active != null) {
                SceneStage(
                    scene = active,
                    aspect = aspect,
                    maxHeight = 320.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PreviewEditButton(
                        onClick = { openEditor(active) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp),
                    )
                }
            } else {
                NoScenePreview()
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RatioPill(
                    aspect = StreamAspect.LANDSCAPE,
                    selected = aspect == StreamAspect.LANDSCAPE,
                    onClick = { onAspectChange(StreamAspect.LANDSCAPE) },
                )
                Spacer(Modifier.width(10.dp))
                RatioPill(
                    aspect = StreamAspect.PORTRAIT,
                    selected = aspect == StreamAspect.PORTRAIT,
                    onClick = { onAspectChange(StreamAspect.PORTRAIT) },
                )
            }
        }
        item {
            SceneListPanel(
                project = project,
                onSelect = vm::setActiveScene,
                onEdit = ::openEditor,
                onRename = { renameTarget = it },
                onDuplicate = { duplicateTarget = it },
                onDelete = { deleteTarget = it },
                onAddScene = { showNewScene = true },
                onMove = { from, to -> vm.reorderScenes(from, to) },
            )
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

    if (showFullPreview && active != null) {
        FullScenePreview(
            scene = active,
            aspect = aspect,
            onClose = { showFullPreview = false },
            onEdit = {
                showFullPreview = false
                openEditor(active)
            },
        )
    }
}

@Composable
private fun ScenesHeader(
    activeName: String?,
    sceneCount: Int,
    onPreview: () -> Unit,
    onAddScene: () -> Unit,
) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (activeName != null) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(colors.surface)
                    .border(1.dp, colors.borderStrong, CircleShape)
                    .clickable(onClick = onPreview),
                contentAlignment = Alignment.Center,
            ) {
                VantaIcon(Glyph.FULLSCREEN, Modifier.size(20.dp), colors.textPrimary)
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = "SCENES",
                style = VantaDisplay.section,
                color = colors.textTertiary,
            )
            Text(
                text = activeName ?: "My Scene",
                style = VantaDisplay.title,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (sceneCount == 1) "1 scene" else "$sceneCount scenes",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
        }
        Spacer(Modifier.width(10.dp))
        ScenePillButton(
            text = "New scene",
            glyph = Glyph.ADD,
            onClick = onAddScene,
            primary = true,
        )
    }
}

@Composable
private fun PreviewEditButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.62f))
            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        VantaIcon(Glyph.EDIT, Modifier.size(14.dp), Color.White)
        Text(
            text = "EDIT",
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            letterSpacing = 1.2.sp,
        )
    }
}

@Composable
private fun RatioPill(
    aspect: StreamAspect,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = Vanta.colors
    val background = when {
        selected && colors.dark -> colors.backgroundSecondary
        selected -> colors.surfaceStrong
        else -> colors.surface
    }
    val borderColor = if (selected) colors.borderStrong else colors.border
    Box(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = aspect.label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.textPrimary else colors.textSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun NoScenePreview() {
    val colors = Vanta.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.scenePreview)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "No scene selected",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun SceneListPanel(
    project: StudioProject,
    onSelect: (String) -> Unit,
    onEdit: (Scene) -> Unit,
    onRename: (Scene) -> Unit,
    onDuplicate: (Scene) -> Unit,
    onDelete: (Scene) -> Unit,
    onAddScene: () -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    val colors = Vanta.colors
    val scenes = project.scenes
    val density = LocalDensity.current
    val rowStepPx = with(density) { (SceneRowHeight + SceneRowGap).toPx() }

    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragFromIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "SCENES",
                style = VantaDisplay.section,
                color = colors.textTertiary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (scenes.size == 1) "1" else "${scenes.size}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textTertiary,
            )
            Spacer(Modifier.width(8.dp))
            SceneIconButton(
                glyph = Glyph.ADD,
                contentDescription = "Add scene",
                onClick = onAddScene,
                tint = colors.textPrimary,
                size = 34.dp,
            )
        }
        Spacer(Modifier.height(10.dp))

        if (scenes.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VantaIcon(Glyph.SCENES, Modifier.size(26.dp), colors.textTertiary)
                Text(
                    text = "No scenes yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Text(
                    text = "Create a scene to start building your program.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                ScenePillButton(text = "Add scene", glyph = Glyph.ADD, onClick = onAddScene)
            }
            return@Column
        }

        scenes.forEachIndexed { index, scene ->
            key(scene.id) {
                val dragging = draggingId == scene.id
                SceneRow(
                    scene = scene,
                    selected = scene.id == project.activeSceneId,
                    canDelete = scenes.size > 1,
                    canMoveUp = index > 0,
                    canMoveDown = index < scenes.lastIndex,
                    dragging = dragging,
                    onClick = { onSelect(scene.id) },
                    onEdit = { onEdit(scene) },
                    onRename = { onRename(scene) },
                    onDuplicate = { onDuplicate(scene) },
                    onDelete = { onDelete(scene) },
                    onMoveUp = {
                        if (index > 0) onMove(index, index - 1)
                    },
                    onMoveDown = {
                        if (index < scenes.lastIndex) onMove(index, index + 1)
                    },
                    dragModifier = Modifier.pointerInput(scene.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggingId = scene.id
                                dragFromIndex = index
                                dragOffset = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffset += dragAmount.y
                            },
                            onDragEnd = {
                                val steps = (dragOffset / rowStepPx).roundToInt()
                                val target = (dragFromIndex + steps)
                                    .coerceIn(0, scenes.lastIndex)
                                if (target != dragFromIndex) onMove(dragFromIndex, target)
                                draggingId = null
                                dragFromIndex = -1
                                dragOffset = 0f
                            },
                            onDragCancel = {
                                draggingId = null
                                dragFromIndex = -1
                                dragOffset = 0f
                            },
                        )
                    },
                    modifier = Modifier
                        .graphicsLayer {
                            translationY = if (dragging) dragOffset else 0f
                        }
                        .zIndex(if (dragging) 1f else 0f),
                )
            }
            if (index != scenes.lastIndex) {
                Spacer(Modifier.height(SceneRowGap))
            }
        }
    }
}

@Composable
private fun SceneRow(
    scene: Scene,
    selected: Boolean,
    canDelete: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    dragging: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    dragModifier: Modifier,
    modifier: Modifier = Modifier,
) {
    val colors = Vanta.colors
    var menuOpen by remember(scene.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val background = when {
        selected && colors.dark -> colors.background
        selected -> colors.accent.copy(alpha = 0.16f)
        else -> colors.surfaceElevated
    }
    val borderColor = when {
        selected && colors.dark -> colors.borderStrong
        selected -> colors.accent.copy(alpha = 0.55f)
        dragging -> colors.borderStrong
        else -> colors.border
    }
    val layerCount = scene.sources.count { !it.type.isCanvas }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(SceneRowHeight)
            .clip(shape)
            .background(background)
            .border(if (selected || dragging) 1.5.dp else 1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(start = 13.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.accentElectric),
            )
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = scene.name,
                style = VantaDisplay.sceneName,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (selected) {
                    "Active · " + layerSummary(layerCount)
                } else {
                    layerSummary(layerCount)
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.textSecondary else colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = dragModifier
                .size(38.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            DragHandleLines(
                tint = if (dragging) colors.accentElectric else colors.textTertiary,
            )
        }
        Box {
            SceneIconButton(
                glyph = Glyph.MORE,
                contentDescription = "Scene actions",
                onClick = { menuOpen = true },
                tint = colors.textSecondary,
                size = 34.dp,
            )
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
            DropdownMenuItem(
                text = { Text("Open editor", color = colors.textPrimary) },
                leadingIcon = {
                    VantaIcon(Glyph.EDIT, Modifier.size(18.dp), colors.cyan)
                },
                onClick = {
                    menuOpen = false
                    onEdit()
                },
            )
            DropdownMenuItem(
                text = { Text("Rename", color = colors.textPrimary) },
                leadingIcon = {
                    VantaIcon(Glyph.TEXT, Modifier.size(18.dp), colors.textSecondary)
                },
                onClick = {
                    menuOpen = false
                    onRename()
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
                text = { Text("Delete", color = colors.live) },
                leadingIcon = {
                    VantaIcon(Glyph.DELETE, Modifier.size(18.dp), colors.live)
                },
                enabled = canDelete,
                onClick = {
                    menuOpen = false
                    onDelete()
                },
            )
            }
        }
    }
}

private fun layerSummary(layerCount: Int): String =
    if (layerCount == 1) "1 layer" else "$layerCount layers"

@Composable
private fun DragHandleLines(tint: Color) {
    Canvas(Modifier.size(18.dp)) {
        repeat(3) { index ->
            val y = size.height * (0.28f + index * 0.22f)
            drawLine(
                color = tint,
                start = Offset(size.width * 0.16f, y),
                end = Offset(size.width * 0.84f, y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun SceneIconButton(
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
private fun ScenePillButton(
    text: String,
    glyph: Glyph? = null,
    onClick: () -> Unit,
    primary: Boolean = false,
) {
    val colors = Vanta.colors
    val background = if (primary) colors.accent else colors.surfaceElevated
    val content = if (primary) colors.onAccent else colors.textPrimary
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(background)
            .border(
                1.dp,
                if (primary) colors.accentElectric.copy(alpha = 0.6f) else colors.border,
                shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (glyph != null) {
            VantaIcon(glyph, Modifier.size(15.dp), content)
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

@Composable
private fun FullScenePreview(
    scene: Scene,
    aspect: StreamAspect,
    onClose: () -> Unit,
    onEdit: () -> Unit,
) {
    val colors = Vanta.colors
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "SCENE PREVIEW",
                            style = VantaDisplay.section,
                            color = colors.textTertiary,
                        )
                        Text(
                            text = scene.name,
                            style = VantaDisplay.title,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    SceneIconButton(
                        glyph = Glyph.CLOSE,
                        contentDescription = "Close preview",
                        onClick = onClose,
                        tint = colors.textPrimary,
                        size = 44.dp,
                    )
                }
                Spacer(Modifier.height(16.dp))
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    val cap = (maxHeight - 24.dp).coerceAtLeast(160.dp)
                    SceneStage(
                        scene = scene,
                        aspect = aspect,
                        maxHeight = cap,
                    ) {
                        PreviewEditButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Scene editor entry point. The implementation lives in
 * [com.vanta.live.ui.scenes.SceneEditorBody] so the Scenes tab and editor share
 * the same preview/design primitives.
 */
@Composable
fun SceneEditorScreen(
    vm: StudioViewModel,
    aspect: StreamAspect,
    onAspectChange: (StreamAspect) -> Unit,
    selectedSourceId: String?,
    onSelectSource: (String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SceneEditorBody(
        vm = vm,
        aspect = aspect,
        onAspectChange = onAspectChange,
        selectedSourceId = selectedSourceId,
        onSelectSource = onSelectSource,
        onBack = onBack,
        modifier = modifier,
    )
}
