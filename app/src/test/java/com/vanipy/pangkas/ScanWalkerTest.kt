package com.vanipy.pangkas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions

class ScanWalkerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun write(path: String, bytes: Int): File {
        val file = File(folder.root, path)
        file.parentFile.mkdirs()
        file.writeBytes(ByteArray(bytes) { 7 })
        return file
    }

    @Test
    fun `counts files and their bytes`() {
        write("a.txt", 10)
        write("dcim/b.jpg", 20)
        write("dcim/sub/c.mp4", 30)
        val outcome = ScanWalker(now = { 0L }).scan(folder.root)
        assertEquals(60, outcome.tree.totalBytes)
        assertEquals(3, outcome.tree.fileCount)
        assertEquals(30, outcome.tree.folder(File(folder.root, "dcim/sub").absolutePath)!!.totalBytes)
        assertTrue(outcome.unreadable.isEmpty())
    }

    @Test
    fun `leaves other apps' private folders alone`() {
        write("Android/data/com.other/cache.bin", 500)
        write("Android/obb/com.game/pack.obb", 400)
        write("keep.txt", 5)
        val outcome = ScanWalker(now = { 0L }).scan(folder.root)
        assertEquals(5, outcome.tree.totalBytes)
        assertEquals(1, outcome.tree.fileCount)
    }

    @Test
    fun `reports a directory it is not allowed to read`() {
        val locked = File(folder.root, "locked").apply { mkdirs() }
        write("locked/hidden.bin", 3)
        Files.setPosixFilePermissions(locked.toPath(), PosixFilePermissions.fromString("---------"))
        try {
            assumeFalse("running as root: permissions do not apply", Files.isReadable(locked.toPath()) && locked.listFiles() != null)
            val outcome = ScanWalker(now = { 0L }).scan(folder.root)
            assertEquals(listOf(locked.absolutePath), outcome.unreadable)
            assertEquals(0, outcome.tree.totalBytes)
        } finally {
            Files.setPosixFilePermissions(locked.toPath(), PosixFilePermissions.fromString("rwxr-xr-x"))
        }
    }

    @Test
    fun `does not follow a symbolic link into a directory twice`() {
        write("dcim/b.jpg", 40)
        Files.createSymbolicLink(File(folder.root, "link").toPath(), File(folder.root, "dcim").toPath())
        val outcome = ScanWalker(now = { 0L }).scan(folder.root)
        assertEquals(40, outcome.tree.totalBytes)
        assertEquals(1, outcome.tree.fileCount)
    }

    @Test
    fun `reports progress as it goes and how long it took`() {
        write("a.bin", 10)
        write("b.bin", 10)
        val seen = ArrayList<Pair<Int, Long>>()
        val outcome = ScanWalker(
            now = object : () -> Long {
                private var calls = 0
                override fun invoke(): Long = (calls++ * 1000).toLong()
            },
            progressEvery = 1,
            onProgress = { files, bytes -> seen.add(files to bytes) },
        ).scan(folder.root)
        assertEquals(listOf(1 to 10L, 2 to 20L), seen)
        assertEquals(1000, outcome.elapsedMillis)
    }

    @Test
    fun `skips system directories at any depth`() {
        assertTrue(skipSystemDirectory("/storage/emulated/0/Android/data"))
        assertTrue(skipSystemDirectory("/storage/emulated/0/Android/obb/com.game"))
        assertFalse(skipSystemDirectory("/storage/emulated/0/Android/media"))
        assertFalse(skipSystemDirectory("/storage/emulated/0/DCIM"))
        assertTrue(skipSystemDirectory("Android/data"))
    }

    @Test
    fun `names the volume a path sits on`() {
        assertEquals("/storage/emulated/0", volumeRoot("/storage/emulated/0/DCIM/Camera"))
        assertEquals("/storage/1A2B-3C4D", volumeRoot("/storage/1A2B-3C4D/Music"))
        assertEquals("/", volumeRoot("/data/local/tmp"))
        assertEquals("/", volumeRoot("/storage"))
    }
}
