package com.vanipy.pangkas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PangkasFolderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun setAside(): PangkasFolder = PangkasFolder(File(folder.root, PangkasFolder.FOLDER_NAME))

    private fun source(name: String = "photo.jpg", bytes: Int = 10): File {
        val file = File(folder.root, "storage/$name")
        file.parentFile.mkdirs()
        file.writeBytes(ByteArray(bytes) { 1 })
        return file
    }

    @Test
    fun `a move takes the file out of where it was and puts it in the folder`() {
        val pangkas = setAside()
        val original = source()
        val moved = pangkas.move(original)

        assertFalse(original.exists())
        assertTrue(moved.exists())
        assertEquals(File(folder.root, "Pangkas"), moved.parentFile)
    }

    @Test
    fun `the folder lists what is in it, biggest first, with its size`() {
        val pangkas = setAside()
        pangkas.move(source("small.txt", 5))
        pangkas.move(source("big.mp4", 500))

        val entries = pangkas.entries()
        assertEquals(listOf("big.mp4", "small.txt"), entries.map { it.file.name })
        assertEquals(505, pangkas.sizeBytes())
    }

    @Test
    fun `a name already in the folder is kept, not overwritten`() {
        val pangkas = setAside()
        val first = pangkas.move(source("photo.jpg", 10))
        val second = pangkas.move(source("photo.jpg", 20))

        assertEquals("photo.jpg", first.name)
        assertEquals("photo (2).jpg", second.name)
        assertEquals(30, pangkas.sizeBytes())
    }

    @Test
    fun `a third copy counts up again`() {
        val pangkas = setAside()
        pangkas.move(source("photo.jpg", 1))
        pangkas.move(source("photo.jpg", 1))
        assertEquals("photo (3).jpg", pangkas.move(source("photo.jpg", 1)).name)
    }

    @Test
    fun `a folder keeps its whole name when it is renamed`() {
        val pangkas = setAside()
        val first = File(folder.root, "storage/DCIM").apply { mkdirs(); resolve("a.jpg").writeBytes(ByteArray(3)) }
        assertEquals("DCIM", pangkas.move(first).name)

        val second = File(folder.root, "storage/DCIM").apply { mkdirs(); resolve("b.jpg").writeBytes(ByteArray(4)) }
        assertEquals("DCIM (2)", pangkas.move(second).name)
    }

    @Test
    fun `a whole folder moves with everything under it`() {
        val pangkas = setAside()
        val directory = File(folder.root, "storage/DCIM").apply { mkdirs() }
        File(directory, "one.jpg").writeBytes(ByteArray(30))
        File(directory, "two.jpg").writeBytes(ByteArray(20))

        val moved = pangkas.move(directory)
        assertFalse(directory.exists())
        assertEquals(2, moved.listFiles()!!.size)
        assertEquals(50, pangkas.sizeBytes())
    }

    @Test
    fun `an empty folder has nothing in it`() {
        val pangkas = setAside()
        assertFalse(pangkas.exists())
        assertTrue(pangkas.entries().isEmpty())
        assertEquals(0, pangkas.sizeBytes())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `moving something that is not there is refused`() {
        setAside().move(File(folder.root, "nothing.jpg"))
    }
}
