package com.vanta.live.ui.scenes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vanta.live.auth.StreamAspect
import com.vanta.live.model.Scene
import com.vanta.live.ui.StagePreview

/**
 * Responsive scene preview used by the Scenes tab and the scene editor.
 *
 * The stage keeps the requested broadcast aspect (16:9 or 9:16) and is capped so
 * that both shapes fit above the scene/source lists on a phone. The preview is
 * always rendered on the dark program surface, matching the mockups in both
 * light and dark themes.
 */
@Composable
fun SceneStage(
    scene: Scene,
    aspect: StreamAspect,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 320.dp,
    selectedSourceId: String? = null,
    interactive: Boolean = false,
    showHandles: Boolean = false,
    onSelect: (String) -> Unit = {},
    onTransform: (
        sourceId: String,
        focusX: Float,
        focusY: Float,
        panX: Float,
        panY: Float,
        zoom: Float,
        rotationDeg: Float,
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onResize: (sourceId: String, dragLeft: Boolean, dragTop: Boolean, dx: Float, dy: Float) -> Unit =
        { _, _, _, _, _ -> },
    chrome: Boolean = false,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val ratio = aspect.widthRatio.toFloat() / aspect.heightRatio.toFloat()
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        var stageWidth = maxWidth
        var stageHeight = stageWidth / ratio
        if (stageHeight > maxHeight) {
            stageHeight = maxHeight
            stageWidth = stageHeight * ratio
        }
        Box(
            modifier = Modifier
                .width(stageWidth)
                .height(stageHeight),
        ) {
            StagePreview(
                scene = scene,
                modifier = Modifier.fillMaxSize(),
                selectedSourceId = selectedSourceId,
                interactive = interactive,
                showHandles = showHandles,
                onSelect = onSelect,
                onTransform = onTransform,
                onResize = onResize,
                chrome = chrome,
                aspect = ratio,
                ratioLabel = aspect.label,
                flatStage = true,
            )
            overlay()
        }
    }
}
