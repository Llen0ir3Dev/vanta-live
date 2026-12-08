package com.vanta.live.data

import android.content.Context
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Imports picked images into app storage so a scene keeps working after a
 * restart (the photo picker only grants temporary read access).
 */
object ImageStore {

    private const val TAG = "VantaImageStore"

    fun import(context: Context, uri: Uri): String? = runCatching {
        val extension = when (context.contentResolver.getType(uri)) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            else -> "jpg"
        }
        val directory = File(context.filesDir, "source_images").apply { mkdirs() }
        val target = File(directory, "${UUID.randomUUID()}.$extension")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { output ->
                input.copyTo(output, DEFAULT_BUFFER_SIZE)
                output.flush()
            }
        } ?: return null
        target.absolutePath
    }.onFailure {
        Log.w(TAG, "Could not import image", it)
    }.getOrNull()

    /** Removes the backing file for a source image if it belongs to this app. */
    fun delete(path: String) {
        if (path.isBlank()) return
        runCatching {
            val file = File(path)
            val imagesDir = file.parentFile?.absolutePath ?: return
            if (imagesDir.endsWith("source_images")) file.delete()
        }
    }
}
