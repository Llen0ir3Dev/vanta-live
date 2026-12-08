package com.vanta.live.model

import java.util.UUID

/**
 * Pure project mutations. Keeping these as deterministic functions makes scene
 * and source management easy to unit test without an Android device.
 */
object ProjectEditor {

    fun normalize(project: StudioProject): StudioProject {
        val seenScenes = HashSet<String>()
        val scenes = project.scenes
            .map { it.normalized() }
            .filter { seenScenes.add(it.id) }
            .ifEmpty { listOf(Scene.create("Scene 1")) }
        val activeId = if (scenes.any { it.id == project.activeSceneId }) {
            project.activeSceneId
        } else {
            scenes.first().id
        }
        return project.copy(
            schemaVersion = 1,
            scenes = scenes,
            activeSceneId = activeId,
            settings = project.settings.sanitized(),
        )
    }

    fun updateScene(project: StudioProject, sceneId: String, block: (Scene) -> Scene): StudioProject =
        normalize(project.copy(scenes = project.scenes.map { if (it.id == sceneId) block(it) else it }))

    fun addScene(project: StudioProject, requestedName: String, id: String = UUID.randomUUID().toString()): StudioProject {
        val scene = Scene.create(uniqueSceneName(requestedName.ifBlank { "Scene" }, project.scenes), id)
        return normalize(project.copy(scenes = project.scenes + scene, activeSceneId = scene.id))
    }

    fun renameScene(project: StudioProject, sceneId: String, requestedName: String): StudioProject {
        val trimmed = requestedName.trim()
        if (trimmed.isEmpty()) return project
        val name = uniqueSceneName(trimmed, project.scenes.filterNot { it.id == sceneId })
        return normalize(project.copy(scenes = project.scenes.map { if (it.id == sceneId) it.copy(name = name) else it }))
    }

    fun duplicateScene(
        project: StudioProject,
        sceneId: String,
        newSceneId: String = UUID.randomUUID().toString(),
    ): StudioProject {
        val original = project.scenes.firstOrNull { it.id == sceneId } ?: return project
        val duplicate = original.copy(
            id = newSceneId,
            name = uniqueSceneName("${original.name} copy", project.scenes),
            sources = original.sources.map { source ->
                source.copy(id = UUID.randomUUID().toString())
            },
        )
        val insertion = project.scenes.indexOf(original) + 1
        val updated = project.scenes.toMutableList().apply { add(insertion, duplicate) }
        return normalize(project.copy(scenes = updated, activeSceneId = duplicate.id))
    }

    fun deleteScene(project: StudioProject, sceneId: String): StudioProject {
        if (project.scenes.size <= 1) return project
        val index = project.scenes.indexOfFirst { it.id == sceneId }
        if (index < 0) return project
        val remaining = project.scenes.filterNot { it.id == sceneId }
        val active = if (project.activeSceneId == sceneId) {
            remaining[index.coerceAtMost(remaining.lastIndex)].id
        } else {
            project.activeSceneId
        }
        return normalize(project.copy(scenes = remaining, activeSceneId = active))
    }

    fun activateScene(project: StudioProject, sceneId: String): StudioProject =
        if (project.scenes.any { it.id == sceneId }) project.copy(activeSceneId = sceneId) else project

    fun updateSettings(project: StudioProject, settings: RecordingSettings): StudioProject =
        project.copy(settings = settings.sanitized())

    fun addSource(project: StudioProject, sceneId: String, source: SourceConfig): StudioProject =
        updateScene(project, sceneId) { scene ->
            val name = uniqueSourceName(source.name, scene.sources)
            scene.copy(sources = scene.sources + source.copy(name = name))
        }

    fun addSource(project: StudioProject, sceneId: String, type: SourceType): StudioProject {
        val scene = project.scenes.firstOrNull { it.id == sceneId } ?: return project
        val name = uniqueSourceName(type.title, scene.sources)
        return addSource(project, sceneId, SourceFactory.create(type = type, name = name))
    }

    fun updateSource(
        project: StudioProject,
        sceneId: String,
        sourceId: String,
        block: (SourceConfig) -> SourceConfig,
    ): StudioProject = updateScene(project, sceneId) { scene ->
        scene.copy(
            sources = scene.sources.map { source ->
                if (source.id == sourceId) {
                    val updated = block(source)
                    updated.copy(
                        name = updated.name.trim().ifBlank { source.type.title },
                        transform = updated.transform.sanitized(),
                    )
                } else {
                    source
                }
            },
        )
    }

    fun removeSource(project: StudioProject, sceneId: String, sourceId: String): StudioProject =
        updateScene(project, sceneId) { scene ->
            val target = scene.sources.firstOrNull { it.id == sourceId }
            if (target == null || target.type.isCanvas) scene
            else scene.copy(sources = scene.sources.filterNot { it.id == sourceId })
        }

    fun setSourceVisible(project: StudioProject, sceneId: String, sourceId: String, visible: Boolean): StudioProject =
        updateSource(project, sceneId, sourceId) { source ->
            if (source.type.isCanvas) source else source.copy(visible = visible)
        }

    fun setSourceLocked(project: StudioProject, sceneId: String, sourceId: String, locked: Boolean): StudioProject =
        updateSource(project, sceneId, sourceId) { source ->
            if (source.type.isCanvas) source else source.copy(locked = locked)
        }

    fun duplicateSource(
        project: StudioProject,
        sceneId: String,
        sourceId: String,
        newSourceId: String = UUID.randomUUID().toString(),
    ): StudioProject = updateScene(project, sceneId) { scene ->
        val index = scene.sources.indexOfFirst { it.id == sourceId }
        if (index <= 0) return@updateScene scene
        val original = scene.sources[index]
        if (original.type.isCanvas) return@updateScene scene
        val copy = SourceFactory.duplicate(original, newSourceId)
            .copy(name = uniqueSourceName("${original.name} copy", scene.sources))
        val mutable = scene.sources.toMutableList().apply { add(index + 1, copy) }
        scene.copy(sources = mutable)
    }

    /**
     * Moves a source to an absolute index in the underlying list. Index 0 is the
     * fixed device canvas and therefore not a valid destination.
     */
    fun moveSource(project: StudioProject, sceneId: String, fromIndex: Int, toIndex: Int): StudioProject =
        updateScene(project, sceneId) { scene ->
            if (fromIndex !in scene.sources.indices) return@updateScene scene
            if (scene.sources[fromIndex].type.isCanvas) return@updateScene scene
            val mutable = scene.sources.toMutableList()
            val item = mutable.removeAt(fromIndex)
            val target = toIndex.coerceIn(1, mutable.size)
            mutable.add(target, item)
            scene.copy(sources = mutable)
        }

    /**
     * Moves a layer using the display order shown in the UI (0 = topmost layer).
     * The fixed canvas is pinned to the bottom and is never a legal target.
     */
    fun moveSourceDisplay(
        project: StudioProject,
        sceneId: String,
        fromDisplay: Int,
        toDisplay: Int,
    ): StudioProject {
        val scene = project.scenes.firstOrNull { it.id == sceneId } ?: return project
        val overlayCount = scene.sources.count { !it.type.isCanvas }
        if (overlayCount <= 0) return project
        if (fromDisplay !in 0 until overlayCount) return project
        val clampedTarget = toDisplay.coerceIn(0, overlayCount - 1)
        if (clampedTarget == fromDisplay) return project
        val realFrom = scene.sources.lastIndex - fromDisplay
        if (realFrom <= 0 || realFrom > scene.sources.lastIndex) return project
        val afterRemovalSize = scene.sources.size - 1
        val realTo = afterRemovalSize - clampedTarget
        return moveSource(project, sceneId, realFrom, realTo)
    }

    private fun uniqueSceneName(requested: String, existing: List<Scene>): String {
        val base = requested.trim().ifBlank { "Scene" }
        val names = existing.map { it.name }.toSet()
        if (base !in names) return base
        var counter = 2
        while ("$base $counter" in names) counter++
        return "$base $counter"
    }

    private fun uniqueSourceName(requested: String, existing: List<SourceConfig>): String {
        val base = requested.trim().ifBlank { "Source" }
        val names = existing.map { it.name }.toSet()
        if (base !in names) return base
        var counter = 2
        while ("$base $counter" in names) counter++
        return "$base $counter"
    }
}
