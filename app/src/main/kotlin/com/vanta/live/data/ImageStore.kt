package com.vanta.live.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.UUID

/**
 * Imports picked images into app storage so a scene keeps working after a
 * restart (the photo picker only grants temporary read access).
 */
object ImageStore {

    private const val TAG = "VantaImageStore"
    private const val SOURCE_DIR = "source_images"

    /** Guards against filling storage from a single runaway import. */
    private const val MAX_IMAGE_BYTES = 64L * 1024L * 1024L

    fun import(context: Context, uri: Uri): String? {
        var temp: File? = null
        var target: File? = null
        return runCatching {
            val resolver = context.contentResolver
            val declaredMime = resolver.getType(uri)
            val directory = File(context.filesDir, SOURCE_DIR)
            check(directory.isDirectory || directory.mkdirs()) { "Could not create the image directory" }

            val id = UUID.randomUUID().toString()
            val tempFile = File(directory, "$id.tmp")
            temp = tempFile

            val input = resolver.openInputStream(uri)
                ?: throw IOException("The selected image could not be opened")
            input.use { source ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val read = source.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_IMAGE_BYTES) {
                            throw IOException("The selected image is too large")
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }

            // Validate the bytes before keeping them and derive the extension
            // from the real format rather than trusting the provider MIME type.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
            check(bounds.outWidth > 0 && bounds.outHeight > 0) {
                "The selected file is not a readable image"
            }
            val outputFile = File(directory, "$id.${extensionFor(bounds.outMimeType ?: declaredMime)}")
            target = outputFile
            check(tempFile.renameTo(outputFile)) { "Could not finalize the imported image" }
            temp = null
            outputFile.absolutePath
        }.onFailure {
            temp?.delete()
            target?.delete()
            Log.w(TAG, "Could not import image", it)
        }.getOrNull()
    }

    /** Removes the backing file for a source image if it belongs to this app. */
    fun delete(context: Context, path: String) {
        if (path.isBlank()) return
        runCatching {
            val imagesDir = File(context.filesDir, SOURCE_DIR).canonicalFile
            val file = File(path).canonicalFile
            if (file.parentFile == imagesDir && file.isFile) file.delete()
        }.onFailure {
            Log.w(TAG, "Could not delete image", it)
        }
    }

    private fun extensionFor(mime: String?): String {
        val normalized = mime?.substringBefore(';')?.trim()?.lowercase(Locale.US)
        val candidate = normalized
            ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            ?.lowercase(Locale.US)
            ?: return "jpg"
        return when (candidate) {
            "jpeg" -> "jpg"
            "png", "webp", "gif", "bmp", "heic", "heif", "avif" -> candidate
            else -> "jpg"
        }
    }
}
