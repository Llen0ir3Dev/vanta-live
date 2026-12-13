package com.vanta.live.ui

import com.vanta.live.ui.components.formatBytes
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM-only tests for the storage helpers used by the Settings screen. These
 * use temporary directories rather than any Android storage API.
 */
class SettingsStorageTest {

    private val tempDirs = mutableListOf<File>()

    private fun tempDir(prefix: String): File =
        Files.createTempDirectory(prefix).toFile().also { tempDirs += it }

    @After
    fun cleanUp() {
        tempDirs.forEach { it.deleteRecursively() }
    }

    @Test
    fun directorySize_sumsNestedFiles() {
        val root = tempDir("vanta-settings-size")
        assertEquals(0L, directorySize(root))

        val scenes = File(root, "scenes").apply { mkdirs() }
        File(root, "settings.json").writeBytes(ByteArray(10))
        File(scenes, "scene-1.json").writeBytes(ByteArray(32))

        assertEquals(42L, directorySize(root))
    }

    @Test
    fun directorySize_missingDirectoryIsZero() {
        val missing = File(tempDir("vanta-settings-missing"), "does-not-exist")
        assertEquals(0L, directorySize(missing))
    }

    @Test
    fun clearDirectory_removesContentsButKeepsRoot() {
        val root = tempDir("vanta-settings-clear")
        val nested = File(root, "nested").apply { mkdirs() }
        File(root, "image.png").writeBytes(ByteArray(4))
        File(nested, "thumb.png").writeBytes(ByteArray(4))

        assertTrue(directorySize(root) > 0L)
        clearDirectory(root)

        assertTrue(root.exists())
        assertEquals(0L, directorySize(root))
        assertFalse(File(root, "image.png").exists())
        assertFalse(nested.exists())
    }

    @Test
    fun clearDirectory_isNoOpWhenEmpty() {
        val root = tempDir("vanta-settings-empty")
        clearDirectory(root)
        assertTrue(root.exists())
        assertEquals(0L, directorySize(root))
    }

    @Test
    fun formatBytes_isReadable() {
        assertEquals("0 B", formatBytes(0L))
        assertEquals("512 B", formatBytes(512L))
        assertEquals("1 KB", formatBytes(1024L))
        assertEquals("1.5 MB", formatBytes(1024L * 1024L * 3L / 2L))
    }
}
