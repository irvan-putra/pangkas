package com.vanipy.pangkas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanReportTest {
    private fun report(unreadable: List<String> = emptyList(), files: Int = 3, bytes: Long = 1_500_000) =
        ScanReport("/storage/emulated/0", files, bytes, 2_400, unreadable)

    @Test
    fun `the summary says how much, how many and how long`() {
        assertEquals("3 files in 1.5 MB, scanned in 2.4 s", report().summary)
    }

    @Test
    fun `a scan too quick to measure says so instead of showing zero`() {
        assertEquals("3 files in 1.5 MB, scanned in under 0.1 s", report().copy(durationMillis = 40).summary)
    }

    @Test
    fun `one file is not files`() {
        assertEquals("1 file in 1.5 MB, scanned in 2.4 s", report(files = 1).summary)
    }

    @Test
    fun `a clean scan says so`() {
        assertTrue(report().notes().contains("Every folder it reached opened."))
    }

    @Test
    fun `refused folders are named, with a count and the root stripped`() {
        val notes = report(listOf("/storage/emulated/0/DCIM/private", "/storage/emulated/0/Notes/secret", "/storage/emulated/0/x/y")).notes()
        assertTrue(notes.any { it == "3 folders refused to open: DCIM/private, Notes/secret and 1 more." })
    }

    @Test
    fun `what was skipped is always stated, with the reason`() {
        val notes = report().notes()
        assertTrue(notes.any { it.startsWith("Android/data and Android/obb are closed to every app") })
    }

    @Test
    fun `the root it scanned is named`() {
        assertTrue(report().notes().contains("Scanned /storage/emulated/0."))
    }
}
