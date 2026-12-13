package com.vanta.live.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test

class SceneLayoutsTest {

    private fun project(): StudioProject = StudioProject.createDefault()

    private fun textSource(name: String = "Text", portrait: Boolean = false): SourceConfig {
        return SourceFactory.create(
            type = SourceType.TEXT,
            name = name,
        ).copy(transform = if (portrait) SourceTransform(x = 0.9f) else SourceTransform(x = 0.1f))
    }

    private fun sceneWithText(portrait: Boolean = false): Scene {
        return Scene.create("Layout scene", "scene-layout").copy(
            sources = listOf(
                SourceFactory.screenCapture("canvas"),
                textSource("Hello", portrait),
            ),
        )
    }

    @Test
    fun transformForInheritsBaseWhenPortraitIsNull() {
        val source = SourceFactory.create(type = SourceType.TEXT)
        assertEquals(source.transform, source.transformFor(portrait = true))
        assertEquals(source.transform, source.transformFor(portrait = false))
    }

    @Test
    fun transformForUsesPortraitWhenSet() {
        val portraitT = SourceTransform(x = 0.5f, y = 0.5f)
        val source = SourceFactory.create(type = SourceType.TEXT).copy(portraitTransform = portraitT)
        assertSame(portraitT, source.transformFor(portrait = true))
        assertSame(source.transform, source.transformFor(portrait = false))
    }

    @Test
    fun defaultPortraitTransformDiffersFromLandscapeForText() {
        val landscape = SourceFactory.defaultTransformFor(SourceType.TEXT, portrait = false)
        val portrait = SourceFactory.defaultTransformFor(SourceType.TEXT, portrait = true)
        assertNotEquals(landscape.x, portrait.x)
        assertNotEquals(landscape.y, portrait.y)
    }

    @Test
    fun defaultPortraitTransformIsFullCanvasForScreen() {
        assertEquals(
            SourceTransform.FullCanvas,
            SourceFactory.defaultTransformFor(SourceType.SCREEN, portrait = true),
        )
    }

    @Test
    fun applyLayoutPresetMovesTextLayers() {
        val scene = sceneWithText(portrait = false)
        val updated = scene.applyLayoutPreset(SceneLayoutPreset.LOWER_THIRD, portrait = false)
        val text = updated.sources.first { it.type == SourceType.TEXT }
        assertEquals(0.06f, text.transform.x, 0.0001f)
        assertEquals(0.74f, text.transform.y, 0.0001f)
    }

    @Test
    fun applyLayoutPresetPreservesLockedLayers() {
        val scene = sceneWithText(portrait = false)
        val locked = scene.sources.first { it.type == SourceType.TEXT }.copy(locked = true)
        val lockedScene = scene.copy(sources = listOf(scene.sources.first(), locked))
        val updated = lockedScene.applyLayoutPreset(SceneLayoutPreset.LOWER_THIRD, portrait = false)
        val stillLocked = updated.sources.first { it.id == locked.id }
        assertEquals(locked.transform, stillLocked.transform)
    }

    @Test
    fun applyLayoutPresetDoesNotTouchOtherOrientation() {
        val scene = sceneWithText(portrait = false).copy(
            sources = sceneWithText(portrait = false).sources.map { source ->
                source.copy(portraitTransform = SourceTransform(x = 0.9f))
            },
        )
        val updated = scene.applyLayoutPreset(SceneLayoutPreset.RESET, portrait = false)
        val text = updated.sources.first { it.type == SourceType.TEXT }
        assertEquals(0.9f, text.portraitTransform!!.x, 0.0001f)
    }

    @Test
    fun resetRestoresDefaultTransform() {
        val scene = sceneWithText(portrait = false)
        val wild = scene.copy(
            sources = scene.sources.map { source ->
                source.updateTransformFor(portrait = false) { t ->
                    t.copy(x = 99f, width = 0.02f)
                }
            },
        )
        val updated = wild.applyLayoutPreset(SceneLayoutPreset.RESET, portrait = false)
        val text = updated.sources.first { it.type == SourceType.TEXT }
        assertEquals(
            SourceFactory.defaultTransformFor(SourceType.TEXT, portrait = false).x,
            text.transform.x,
            0.0001f,
        )
    }
}
