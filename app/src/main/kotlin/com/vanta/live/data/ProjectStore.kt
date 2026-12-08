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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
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

    @Volatile
    private var saveJob: Job? = null

    fun update(transform: (StudioProject) -> StudioProject) {
        _project.update { current -> ProjectEditor.normalize(transform(current)) }
        dirty.set(true)
        scheduleSave()
    }

    fun flush() {
        // Flush runs when the app leaves the foreground, so write on the
        // calling thread instead of hoping an async save wins a process kill.
        saveJob?.cancel()
        saveJob = null
        persist()
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(SAVE_DEBOUNCE_MS)
            persist()
        }
    }

    private fun persist() {
        synchronized(writeLock) {
            if (!dirty.compareAndSet(true, false)) return
            runCatching {
                // Read the state while holding the lock: a late writer must
                // never save an older snapshot than an earlier writer.
                val text = ProjectCodec.encode(_project.value)
                val temp = File(appContext.filesDir, "vanta_project.tmp")
                FileOutputStream(temp).use { output ->
                    output.write(text.toByteArray(Charsets.UTF_8))
                    output.flush()
                    output.fd.sync()
                }
                replaceAtomically(temp, projectFile)
            }.onFailure { error ->
                dirty.set(true)
                Log.e(TAG, "Project save failed", error)
            }
        }
    }

    /** Replaces [target] without ever deleting it before the new copy is ready. */
    private fun replaceAtomically(temp: File, target: File) {
        try {
            Files.move(
                temp.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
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
