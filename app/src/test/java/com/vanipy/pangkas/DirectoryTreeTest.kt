package com.vanipy.pangkas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectoryTreeTest {
    private fun tree(): DirectoryTree {
        val builder = DirectoryTreeBuilder("/r")
        builder.add("/r/a.txt", 100, FileKind.DOCUMENT)
        builder.add("/r/dcim/b.jpg", 200, FileKind.IMAGE)
        builder.add("/r/dcim/sub/c.mp4", 300, FileKind.VIDEO)
        return builder.build()
    }

    @Test
    fun `totals add up across the whole tree`() {
        val tree = tree()
        assertEquals(600, tree.totalBytes)
        assertEquals(3, tree.fileCount)
        assertEquals(200L, tree.typeTotals[FileKind.IMAGE])
        assertEquals(300L, tree.typeTotals[FileKind.VIDEO])
        assertEquals(100L, tree.typeTotals[FileKind.DOCUMENT])
    }

    @Test
    fun `a folder holds its own files and everything under it`() {
        val dcim = tree().folder("/r/dcim")!!
        assertEquals(200, dcim.ownBytes)
        assertEquals(500, dcim.totalBytes)
        assertEquals(2, dcim.fileCount)
        assertEquals("dcim", dcim.name)
    }

    @Test
    fun `a nested folder is found by path`() {
        assertEquals(300, tree().folder("/r/dcim/sub")!!.totalBytes)
        assertNull(tree().folder("/r/nowhere"))
    }

    @Test
    fun `top level is the root's own children, largest first`() {
        val builder = DirectoryTreeBuilder("/r")
        builder.add("/r/small/a.txt", 10, FileKind.OTHER)
        builder.add("/r/big/b.mp4", 900, FileKind.VIDEO)
        assertEquals(listOf("/r/big", "/r/small"), builder.build().topLevel().map { it.path })
    }

    @Test
    fun `an empty scan is a valid tree`() {
        val empty = DirectoryTreeBuilder("/r").build()
        assertEquals(0, empty.totalBytes)
        assertEquals(0, empty.fileCount)
        assertTrue(empty.topLevel().isEmpty())

    }

    @Test(expected = IllegalArgumentException::class)
    fun `a file outside the scanned root is refused`() {
        DirectoryTreeBuilder("/r").add("/elsewhere/a.txt", 1, FileKind.OTHER)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a negative size is refused`() {
        DirectoryTreeBuilder("/r").add("/r/a.txt", -1, FileKind.OTHER)
    }

    @Test
    fun `running totals are visible while scanning`() {
        val builder = DirectoryTreeBuilder("/r")
        builder.add("/r/a.txt", 10, FileKind.OTHER)
        builder.add("/r/b.txt", 5, FileKind.OTHER)
        assertEquals(15, builder.scannedBytes)
        assertEquals(2, builder.scannedFiles)
    }
}
