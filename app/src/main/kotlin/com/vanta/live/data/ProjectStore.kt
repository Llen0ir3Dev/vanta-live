package com.vanta.live.data

import android.content.Context
import android.util.Log
import com.vanta.live.model.ProjectCodec
import com.vanta.live.model.ProjectEditor
import com.vanta.live.model.StudioProject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Small, dependency-free project store.
 *
 * A JSON file is deliberately used instead of a database: scenes are tiny,
 * atomic saves are simple, and the file is easy to back up or inspect.
 */
class ProjectStore(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val projectFile = File(appContext.filesDir, "vanta_project.json")
    private val corruptFile = File(appContext.filesDir, "vanta_project.corrupt.json")
    private val writeLock = Any()
    private val dirty = AtomicBoolean(false)

    private val _project = MutableStateFlow(load())
    val project: StateFlow<StudioProject> = _project.asStateFlow()

    private var saveJob: Job? = null

    fun update(transform: (StudioProject) -> StudioProject) {
        val next = ProjectEditor.normalize(transform(_project.value))
        _project.value = next
        dirty.set(true)
        scheduleSave()
    }

    fun flush() {
        scope.launch { persist() }
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(SAVE_DEBOUNCE_MS)
            persist()
        }
    }

    private fun persist() {
        if (!dirty.compareAndSet(true, false)) return
        val text = ProjectCodec.encode(_project.value)
        synchronized(writeLock) {
            runCatching {
                val temp = File(appContext.filesDir, "vanta_project.tmp")
                FileOutputStream(temp).use { output ->
                    output.write(text.toByteArray(Charsets.UTF_8))
                    output.flush()
                    output.fd.sync()
                }
                if (!temp.renameTo(projectFile)) {
                    projectFile.delete()
                    check(temp.renameTo(projectFile)) { "Could not replace the project file" }
                }
            }.onFailure { error ->
                dirty.set(true)
                Log.e(TAG, "Project save failed", error)
            }
        }
    }

    private fun load(): StudioProject {
        if (!projectFile.exists()) return StudioProject.createDefault()
        val decoded = runCatching { ProjectCodec.decodeOrNull(projectFile.readText()) }.getOrNull()
        if (decoded != null) return decoded

        runCatching { projectFile.copyTo(corruptFile, overwrite = true) }
        projectFile.delete()
        return StudioProject.createDefault()
    }

    private companion object {
        const val TAG = "VantaProjectStore"
        const val SAVE_DEBOUNCE_MS = 300L
    }
}
