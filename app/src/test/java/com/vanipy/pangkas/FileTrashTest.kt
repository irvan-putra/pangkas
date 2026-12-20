package com.vanipy.pangkas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileTrashTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun trash(): Pair<FileTrash, File> {
        val trashDir = File(folder.root, "trash").apply { mkdirs() }
        return FileTrash(listOf(trashDir), TrashLog(File(folder.root, "trash.log"))) to trashDir
    }

    private fun source(name: String = "photo.jpg", bytes: Int = 10): File {
        val file = File(folder.root, "storage/$name")
        file.parentFile.mkdirs()
        file.writeBytes(ByteArray(bytes) { 1 })
        return file
    }

    @Test
    fun `a move takes the file out of where it was and records it`() {
        val (fileTrash, trashDir) = trash()
        val original = source()
        val entry = fileTrash.move(original, nowMillis = 42)

        assertFalse(original.exists())
        assertTrue(File(entry.trashPath).exists())
        assertTrue(entry.trashPath.startsWith(trashDir.absolutePath))
        assertEquals(10, entry.sizeBytes)
        assertEquals(FileKind.IMAGE, entry.kind)
        assertEquals(listOf(entry), fileTrash.entries())
    }

    @Test
    fun `putting it back restores the file and clears the record`() {
        val (fileTrash, _) = trash()
        val original = source()
        val entry = fileTrash.move(original, 1)

        assertTrue(fileTrash.restore(entry))
        assertTrue(original.exists())
        assertEquals(10, original.length())
        assertTrue(fileTrash.entries().isEmpty())
    }

    @Test
    fun `restoring something already gone says so and forgets it`() {
        val (fileTrash, _) = trash()
        val entry = fileTrash.move(source(), 1)
        File(entry.trashPath).delete()

        assertFalse(fileTrash.restore(entry))
        assertTrue(fileTrash.entries().isEmpty())
    }

    @Test
    fun `emptying the trash is what gives the space back`() {
        val (fileTrash, _) = trash()
        fileTrash.move(source("a.jpg", 10), 1)
        fileTrash.move(source("b.mp4", 90), 2)

        val result = fileTrash.empty()
        assertEquals(100, result.freedBytes)
        assertEquals(2, result.deletedCount)
        assertTrue(result.failed.isEmpty())
        assertTrue(fileTrash.entries().isEmpty())
    }

    @Test
    fun `a file deleted behind the app's back is dropped from the record without counting as freed`() {
        val (fileTrash, _) = trash()
        val entry = fileTrash.move(source(), 1)
        File(entry.trashPath).delete()

        val result = fileTrash.empty()
        assertEquals(0, result.freedBytes)
        assertEquals(0, result.deletedCount)
        assertTrue(fileTrash.entries().isEmpty())
    }

    @Test
    fun `a whole folder can be trashed and put back`() {
        val (fileTrash, _) = trash()
        val directory = File(folder.root, "storage/DCIM").apply { mkdirs() }
        File(directory, "one.jpg").writeBytes(ByteArray(30))
        File(directory, "two.jpg").writeBytes(ByteArray(20))

        val entry = fileTrash.move(directory, 7)
        assertEquals(50, entry.sizeBytes)
        assertFalse(directory.exists())

        assertTrue(fileTrash.restore(entry))
        assertEquals(2, directory.listFiles()!!.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `moving something that is not there is refused`() {
        val (fileTrash, _) = trash()
        fileTrash.move(File(folder.root, "nothing.jpg"), 1)
    }

    @Test
    fun `picks the trash directory on the same volume, else the first`() {
        val first = File(folder.root, "trash-a").apply { mkdirs() }
        val second = File(folder.root, "trash-b").apply { mkdirs() }
        val fileTrash = FileTrash(listOf(first, second), TrashLog(File(folder.root, "trash.log")))
        // Both temporary paths sit on "/", so the first is the one that matches.
        assertEquals(first, fileTrash.trashDirFor(File(folder.root, "x.jpg")))
    }
}
