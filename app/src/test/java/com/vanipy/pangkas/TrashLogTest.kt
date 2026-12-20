package com.vanipy.pangkas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TrashLogTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun log() = TrashLog(File(folder.root, "trash.log"))

    private fun entry(name: String = "a.jpg") = TrashEntry(
        originalPath = "/sdcard/DCIM/$name",
        trashPath = "/sdcard/Android/data/com.vanipy.pangkas/files/trash/1-$name",
        sizeBytes = 1234,
        kind = FileKind.IMAGE,
        trashedAtMillis = 1_700_000_000_000,
    )

    @Test
    fun `an absent log is an empty list`() {
        assertTrue(log().load().isEmpty())
    }

    @Test
    fun `writes a line and reads it back`() {
        val log = log()
        log.append(entry())
        assertEquals(listOf(entry()), log.load())
    }

    @Test
    fun `survives a tab or a newline in a file name`() {
        val odd = entry("weird\tname\nwith breaks.jpg")
        val log = log()
        log.append(odd)
        assertEquals(listOf(odd), log.load())
    }

    @Test
    fun `removes one entry and keeps the rest`() {
        val log = log()
        log.append(entry("a.jpg"))
        log.append(entry("b.jpg"))
        log.remove(entry("a.jpg"))
        assertEquals(listOf(entry("b.jpg")), log.load())
    }

    @Test
    fun `rewrites the whole file`() {
        val log = log()
        log.append(entry("a.jpg"))
        log.writeAll(listOf(entry("c.jpg"), entry("d.jpg")))
        assertEquals(listOf("c.jpg", "d.jpg"), log.load().map { File(it.originalPath).name })
    }

    @Test
    fun `ignores a line it cannot read instead of failing the screen`() {
        val file = File(folder.root, "trash.log")
        file.writeText("broken line\n\n" + "x\ty\t12\tIMAGE\t99\n")
        assertEquals(1, log().load().size)
    }

    @Test
    fun `ignores a line with an unknown kind or a bad number`() {
        val file = File(folder.root, "trash.log")
        file.writeText("a\tb\tnot-a-number\tIMAGE\t1\nc\td\t5\tNOT_A_KIND\t1\n")
        assertTrue(log().load().isEmpty())
    }
}
