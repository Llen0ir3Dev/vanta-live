package com.vanta.live.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectEditorTest {

    private fun project(): StudioProject = StudioProject.createDefault()

    @Test
    fun defaultProjectHasCanvasAndUniqueScenes() {
        val project = ProjectEditor.normalize(project())
        assertTrue(project.scenes.size >= 3)
        assertEquals(project.scenes.map { it.id }.distinct().size, project.scenes.size)
        project.scenes.forEach { scene ->
            assertEquals(SourceType.SCREEN, scene.sources.first().type)
            assertTrue(scene.sources.first().locked)
        }
        assertNotNull(project.activeScene)
        assertEquals(project.activeSceneId, project.activeScene?.id)
    }

    @Test
    fun addRenameDuplicateAndDeleteScene() {
        var project = project()
        project = ProjectEditor.addScene(project, "Intro", "scene-intro")
        assertEquals("Intro", project.activeScene?.name)

        project = ProjectEditor.renameScene(project, "scene-intro", "Opening")
        assertEquals("Opening", project.scenes.first { it.id == "scene-intro" }.name)

        val before = project.scenes.size
        project = ProjectEditor.duplicateScene(project, "scene-intro", "scene-intro-copy")
        assertEquals(before + 1, project.scenes.size)
        assertEquals("scene-intro-copy", project.activeSceneId)

        project = ProjectEditor.deleteScene(project, "scene-intro-copy")
        assertNull(project.scenes.firstOrNull { it.id == "scene-intro-copy" })
        assertNotNull(project.activeScene)
    }

    @Test
    fun lastSceneCannotBeDeleted() {
        val single = StudioProject(
            scenes = listOf(Scene.create("Only", "only")),
            activeSceneId = "only",
        )
        val result = ProjectEditor.deleteScene(single, "only")
        assertEquals(1, result.scenes.size)
        assertEquals("only", result.activeSceneId)
    }

    @Test
    fun addUpdateAndDeleteSource() {
        var project = project()
        val sceneId = "scene-brb"
        project = ProjectEditor.addSource(project, sceneId, SourceType.TEXT)
        val scene = project.scenes.first { it.id == sceneId }
        val text = scene.sources.first { it.type == SourceType.TEXT }

        project = ProjectEditor.updateSource(project, sceneId, text.id) {
            it.copy(
                name = "  Lower third  ",
                transform = it.transform.copy(x = 0.1f, y = 0.8f, width = 0.8f, height = 0.1f),
            )
        }
        val renamed = project.scenes.first { it.id == sceneId }.sources.first { it.id == text.id }
        assertEquals("Lower third", renamed.name)
        assertEquals(0.1f, renamed.transform.x, 0.0001f)

        project = ProjectEditor.removeSource(project, sceneId, text.id)
        assertFalse(project.scenes.first { it.id == sceneId }.sources.any { it.id == text.id })
    }

    @Test
    fun canvasCannotBeRemovedDuplicatedOrMoved() {
        var project = project()
        val sceneId = "scene-gaming"
        val canvasId = project.scenes.first { it.id == sceneId }.sources.first().id

        project = ProjectEditor.removeSource(project, sceneId, canvasId)
        assertTrue(project.scenes.first { it.id == sceneId }.sources.any { it.id == canvasId })

        val before = project.scenes.first { it.id == sceneId }.sources.size
        project = ProjectEditor.duplicateSource(project, sceneId, canvasId)
        assertEquals(before, project.scenes.first { it.id == sceneId }.sources.size)

        project = ProjectEditor.moveSource(project, sceneId, 0, 1)
        assertEquals(canvasId, project.scenes.first { it.id == sceneId }.sources.first().id)
    }

    @Test
    fun moveSourceDisplayReordersTopToBottom() {
        var project = project()
        val sceneId = "scene-gaming"
        project = ProjectEditor.addSource(project, sceneId, SourceType.COLOR)
        project = ProjectEditor.addSource(project, sceneId, SourceType.SHAPE)

        val displayBefore = project.scenes.first { it.id == sceneId }.sources
            .filterNot { it.type.isCanvas }
            .reversed()
        assertEquals(SourceType.SHAPE, displayBefore[0].type)
        assertEquals(SourceType.COLOR, displayBefore[1].type)
        assertEquals(SourceType.TEXT, displayBefore[2].type)

        // Move the top layer (shape) to the bottom of the layer stack.
        project = ProjectEditor.moveSourceDisplay(project, sceneId, 0, 2)
        val displayAfter = project.scenes.first { it.id == sceneId }.sources
            .filterNot { it.type.isCanvas }
            .reversed()
        assertEquals(SourceType.COLOR, displayAfter[0].type)
        assertEquals(SourceType.TEXT, displayAfter[1].type)
        assertEquals(SourceType.SHAPE, displayAfter[2].type)
    }

    @Test
    fun projectJsonRoundTrips() {
        var project = project()
        project = ProjectEditor.addSource(project, "scene-brb", SourceType.COLOR)
        project = ProjectEditor.updateSettings(
            project,
            project.settings.copy(preset = VideoPreset.P720_60, audioSource = AudioSource.INTERNAL),
        )

        val encoded = ProjectCodec.encode(project)
        val decoded = ProjectCodec.decodeOrNull(encoded)
        assertNotNull(decoded)
        assertEquals(project.activeSceneId, decoded!!.activeSceneId)
        assertEquals(VideoPreset.P720_60, decoded.settings.preset)
        assertEquals(AudioSource.INTERNAL, decoded.settings.audioSource)
        assertEquals(
            project.scenes.first { it.id == "scene-brb" }.sources.size,
            decoded.scenes.first { it.id == "scene-brb" }.sources.size,
        )
    }

    @Test
    fun corruptJsonReturnsNull() {
        assertNull(ProjectCodec.decodeOrNull("""{"scenes": "not-a-list"}"""))
    }

    @Test
    fun transformsAreClamped() {
        val wild = SourceTransform(
            x = Float.NaN,
            y = 12f,
            width = -8f,
            height = 99f,
            rotationDeg = -19f,
            opacity = 4f,
            cropLeft = 0.4f,
            cropRight = 0.4f,
            cropTop = 0.9f,
            cropBottom = 0.4f,
        ).sanitized()

        assertEquals(0f, wild.x, 0.0001f)
        assertEquals(2f, wild.y, 0.0001f)
        assertEquals(0.02f, wild.width, 0.0001f)
        assertEquals(3f, wild.height, 0.0001f)
        assertEquals(341f, wild.rotationDeg, 0.01f)
        assertEquals(1f, wild.opacity, 0.0001f)
        assertTrue(wild.cropLeft + wild.cropRight <= 0.9001f)
        assertTrue(wild.cropTop + wild.cropBottom <= 0.9001f)
    }

    @Test
    fun deletingUnknownSceneIsSafe() {
        val project = project()
        val result = ProjectEditor.deleteScene(project, "missing")
        assertEquals(project.scenes, result.scenes)
    }
}
