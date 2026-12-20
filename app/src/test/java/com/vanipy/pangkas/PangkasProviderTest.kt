package com.vanipy.pangkas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PangkasProviderTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a file inside the folder resolves`() {
        val root = folder.newFolder("Pangkas")
        val file = File(root, "photo.jpg").apply { writeBytes(ByteArray(4)) }
        assertEquals(file.canonicalFile, PangkasProvider.inside(root, file))
    }

    @Test
    fun `a path that climbs out is refused`() {
        val root = folder.newFolder("Pangkas")
        File(root.parentFile, "secret.txt").writeBytes(ByteArray(2))
        assertNull(PangkasProvider.inside(root, File(root, "../secret.txt")))
    }

    @Test
    fun `a directory is not a shareable file`() {
        val root = folder.newFolder("Pangkas")
        val directory = File(root, "DCIM").apply { mkdirs() }
        assertNull(PangkasProvider.inside(root, directory))
    }

    @Test
    fun `something that is not there is refused`() {
        val root = folder.newFolder("Pangkas")
        assertNull(PangkasProvider.inside(root, File(root, "gone.jpg")))
    }
}
