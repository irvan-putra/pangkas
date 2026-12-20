package com.vanipy.pangkas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WalkTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun candidate(name: String, size: Long, kind: FileKind = FileKind.of(name)) =
        WalkCandidate("/sdcard/$name", name, kind, size, 0L)

    @Test
    fun `walks one item at a time and counts both answers`() {
        val walk = Walk(listOf(candidate("a.jpg", 10), candidate("b.jpg", 20), candidate("c.jpg", 30)))
        assertEquals("a.jpg", walk.current()!!.name)
        walk.keep()
        assertEquals("b.jpg", walk.current()!!.name)
        walk.letGo()
        assertEquals("c.jpg", walk.current()!!.name)
        walk.letGo()
        assertTrue(walk.finished)
        assertNull(walk.current())
        assertEquals(1, walk.keptCount)
        assertEquals(2, walk.letGoCount)
        assertEquals(50, walk.letGoBytes)
    }

    @Test
    fun `a move that failed is not counted as let go`() {
        val walk = Walk(listOf(candidate("a.jpg", 10)))
        walk.letGo(moved = false)
        assertTrue(walk.finished)
        assertEquals(0, walk.letGoCount)
        assertEquals(0, walk.letGoBytes)
    }

    @Test
    fun `an empty walk is over before it starts`() {
        val walk = Walk(emptyList())
        assertTrue(walk.finished)
        assertNull(walk.current())
        assertEquals(0, walk.total)
    }

    @Test(expected = IllegalStateException::class)
    fun `answering after the end is refused`() {
        Walk(emptyList()).keep()
    }

    @Test
    fun `size order is biggest first`() {
        val arranged = Walk.arrange(
            listOf(candidate("small.jpg", 1), candidate("big.mp4", 900), candidate("mid.txt", 50)),
            WalkOrder.SIZE,
        )
        assertEquals(listOf("big.mp4", "mid.txt", "small.jpg"), arranged.map { it.name })
    }

    @Test
    fun `kind order puts photos, then videos, then audio, then documents`() {
        val arranged = Walk.arrange(
            listOf(
                candidate("notes.txt", 900),
                candidate("song.mp3", 800),
                candidate("clip.mp4", 700),
                candidate("photo.jpg", 10),
                candidate("archive.zip", 5),
            ),
            WalkOrder.KIND,
        )
        assertEquals(listOf("photo.jpg", "clip.mp4", "song.mp3", "notes.txt", "archive.zip"), arranged.map { it.name })
    }

    @Test
    fun `collect keeps the biggest of each kind and drops the rest`() {
        val root = folder.newFolder("storage")
        fun put(path: String, bytes: Int) {
            val file = File(root, path)
            file.parentFile.mkdirs()
            file.writeBytes(ByteArray(bytes))
        }
        put("photos/small.jpg", 1)
        put("photos/big.jpg", 100)
        put("photos/mid.jpg", 50)
        put("videos/clip.mp4", 70)

        val collected = Walk.collect(root, capPerKind = 2)
        assertEquals(3, collected.size)
        assertFalse(collected.any { it.name == "small.jpg" })
        assertTrue(collected.any { it.name == "big.jpg" })
        assertTrue(collected.any { it.name == "mid.jpg" })
        assertTrue(collected.any { it.name == "clip.mp4" })
    }

    @Test
    fun `collect leaves other apps' private folders alone`() {
        val root = folder.newFolder("storage2")
        File(root, "Android/data/com.other").mkdirs()
        File(root, "Android/data/com.other/cache.bin").writeBytes(ByteArray(10))
        File(root, "keep.txt").writeBytes(ByteArray(4))

        assertEquals(listOf("keep.txt"), Walk.collect(root).map { it.name })
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a cap of zero is refused`() {
        Walk.collect(folder.root, capPerKind = 0)
    }
}
