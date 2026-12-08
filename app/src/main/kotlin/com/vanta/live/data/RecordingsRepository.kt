package com.vanta.live.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Environment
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
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.atomic.AtomicBoolean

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
    private val corruptFile = File(appContext.filesDir, "vanta_recordings.corrupt.json")
    private val writeLock = Any()
    private val dirty = AtomicBoolean(false)
    private val refreshInProgress = AtomicBoolean(false)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<RecordingEntry>> = _entries.asStateFlow()

    fun add(entry: RecordingEntry) {
        _entries.update { current ->
            (listOf(entry) + current.filterNot { it.id == entry.id || it.uri == entry.uri })
                .sortedByDescending { it.createdAtMs }
        }
        dirty.set(true)
        persist()
    }

    fun remove(id: String) {
        _entries.update { current -> current.filterNot { it.id == id } }
        dirty.set(true)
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
        if (!refreshInProgress.compareAndSet(false, true)) return
        scope.launch {
            try {
                val current = _entries.value
                val deadIds = current
                    .filterNot { isAlive(it) }
                    .map { it.id }
                    .toSet()
                if (deadIds.isNotEmpty()) {
                    var changed = false
                    _entries.update { list ->
                        val filtered = list.filterNot { it.id in deadIds }
                        changed = filtered.size != list.size
                        filtered
                    }
                    if (changed) {
                        dirty.set(true)
                        persist()
                    }
                }
                pruneStalePending()
            } finally {
                refreshInProgress.set(false)
            }
        }
    }

    /** Waits for any queued write and persists the newest snapshot synchronously. */
    fun flush() {
        persistNow()
    }

    private fun isAlive(entry: RecordingEntry): Boolean = runCatching {
        resolver.query(
            Uri.parse(entry.uri),
            arrayOf(MediaStore.Video.Media._ID),
            null,
            null,
            null,
        )?.use { it.count > 0 } ?: true
    }.getOrDefault(true)

    /**
     * Removes MediaStore rows left in the pending state by a recording that was
     * killed before it could publish or delete its file. The age threshold
     * keeps an in-progress recording safe.
     */
    private fun pruneStalePending() {
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val cutoff = System.currentTimeMillis() - STALE_PENDING_MS
        val selection = "${MediaStore.Video.Media.IS_PENDING} = 1 AND " +
            "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ? AND " +
            "${MediaStore.Video.Media.DATE_TAKEN} < ?"
        val arguments = arrayOf(
            "${Environment.DIRECTORY_MOVIES}/VANTA Live%",
            cutoff.toString(),
        )
        runCatching {
            resolver.query(
                collection,
                arrayOf(MediaStore.Video.Media._ID),
                selection,
                arguments,
                null,
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    runCatching {
                        resolver.delete(ContentUris.withAppendedId(collection, id), null, null)
                    }
                }
            }
        }.onFailure { Log.w(TAG, "Could not clean up stale pending recordings", it) }
    }

    private fun load(): List<RecordingEntry> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString(RecordingIndex.serializer(), indexFile.readText()).entries
        }.getOrElse {
            Log.w(TAG, "Recording index was unreadable", it)
            runCatching { indexFile.copyTo(corruptFile, overwrite = true) }
            runCatching { indexFile.delete() }
            emptyList()
        }
    }

    private fun persist() {
        scope.launch { persistNow() }
    }

    private fun persistNow() {
        synchronized(writeLock) {
            if (!dirty.compareAndSet(true, false)) return
            runCatching {
                // Read inside the lock so out-of-order coroutines can never
                // overwrite the index with an older snapshot.
                val snapshot = _entries.value
                val text = json.encodeToString(
                    RecordingIndex.serializer(),
                    RecordingIndex(entries = snapshot),
                )
                val temp = File(appContext.filesDir, "vanta_recordings.tmp")
                FileOutputStream(temp).use { output ->
                    output.write(text.toByteArray(Charsets.UTF_8))
                    output.flush()
                    output.fd.sync()
                }
                replaceAtomically(temp, indexFile)
            }.onFailure {
                dirty.set(true)
                Log.e(TAG, "Could not save recording index", it)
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

    private companion object {
        const val TAG = "VantaRecordings"
        const val STALE_PENDING_MS = 24L * 60L * 60L * 1000L
    }
}
