package com.vanta.live.ui.scenes

import com.vanta.live.VantaApplication
import com.vanta.live.ui.StudioViewModel

/**
 * Moves a scene inside the project's ordered scene list while preserving every
 * scene id and its contents.
 *
 * The current [StudioViewModel] exposes create/rename/duplicate/delete/activate
 * but no scene-reorder method. Rather than fake a drag handle, this writes
 * through the same [com.vanta.live.data.ProjectStore] that backs every VM edit,
 * so persistence and normalisation behave identically. If a real
 * `StudioViewModel.reorderScenes(...)` is added later it will take precedence
 * over this extension.
 */
fun StudioViewModel.reorderScenes(fromIndex: Int, toIndex: Int) {
    if (fromIndex == toIndex) return
    val store = getApplication<VantaApplication>().container.projectStore
    store.update { project ->
        if (fromIndex !in project.scenes.indices) return@update project
        val mutable = project.scenes.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        val target = toIndex.coerceIn(0, mutable.size)
        mutable.add(target, moved)
        project.copy(scenes = mutable)
    }
}
