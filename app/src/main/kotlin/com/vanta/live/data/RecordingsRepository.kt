package com.vanta.live.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream

@Serializable
data class RecordingEntry(
    val id: String,
    val uri: String,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val createdAtMs: Long,
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val audioEnabled: Boolean,
)

@Serializable
private data class RecordingIndex(
    val entries: List<RecordingEntry> = emptyList(),
)

/**
 * Index of recordings created by VANTA.
 *
 * The MP4 files live in MediaStore (Movies/VANTA Live) so they are visible in
 * the gallery. This index only stores metadata and the content URI, which means
 * no storage permission is required on Android 10+.
 */
class RecordingsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val resolver: ContentResolver = appContext.contentResolver
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val indexFile = File(appContext.filesDir, "vanta_recordings.json")
    private val writeLock = Any()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<RecordingEntry>> = _entries.asStateFlow()

    fun add(entry: RecordingEntry) {
        _entries.update { current ->
            (listOf(entry) + current.filterNot { it.id == entry.id })
                .sortedByDescending { it.createdAtMs }
        }
        persist()
    }

    fun remove(id: String) {
        _entries.update { current -> current.filterNot { it.id == id } }
        persist()
    }

    fun delete(entry: RecordingEntry) {
        scope.launch {
            runCatching {
                resolver.delete(Uri.parse(entry.uri), null, null)
            }.onFailure { Log.w(TAG, "Could not delete ${entry.uri}", it) }
            remove(entry.id)
        }
    }

    /** Drops index rows whose MediaStore item has disappeared. */
    fun refresh() {
        scope.launch {
            val current = _entries.value
            val alive = current.filter { entry ->
                runCatching {
                    resolver.query(
                        Uri.parse(entry.uri),
                        arrayOf(MediaStore.Video.Media._ID),
                        null,
                        null,
                        null,
                    )?.use { it.count > 0 } ?: true
                }.getOrDefault(true)
            }
            if (alive.size != current.size) {
                _entries.value = alive
                persist()
            }
        }
    }

    private fun load(): List<RecordingEntry> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString(RecordingIndex.serializer(), indexFile.readText()).entries
        }.getOrElse {
            Log.w(TAG, "Recording index was unreadable", it)
            emptyList()
        }
    }

    private fun persist() {
        val snapshot = _entries.value
        val text = json.encodeToString(
            RecordingIndex.serializer(),
            RecordingIndex(entries = snapshot),
        )
        scope.launch {
            synchronized(writeLock) {
                runCatching {
                    val temp = File(appContext.filesDir, "vanta_recordings.tmp")
                    FileOutputStream(temp).use { output ->
                        output.write(text.toByteArray(Charsets.UTF_8))
                        output.flush()
                        output.fd.sync()
                    }
                    if (!temp.renameTo(indexFile)) {
                        indexFile.delete()
                        check(temp.renameTo(indexFile)) { "Could not replace recordings index" }
                    }
                }.onFailure { Log.e(TAG, "Could not save recording index", it) }
            }
        }
    }

    private companion object {
        const val TAG = "VantaRecordings"
    }
}
