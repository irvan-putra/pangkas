package com.vanipy.pangkas

import org.junit.Assert.assertEquals
import org.junit.Test

class AppUsageTest {
    private fun app(packageName: String, label: String, data: Long, cache: Long = 0, apk: Long = 0) =
        AppUsage(packageName, label, data, cache, apk)

    @Test
    fun `total is data plus the installed apk`() {
        assertEquals(150, app("a", "A", data = 100, cache = 40, apk = 50).totalBytes)
    }

    @Test
    fun `sorts largest first, then by name`() {
        val sorted = AppUsageSummary.sorted(
            listOf(
                app("b", "Bravo", data = 10),
                app("a", "Alpha", data = 90),
                app("c", "Charlie", data = 10),
            ),
        )
        assertEquals(listOf("Alpha", "Bravo", "Charlie"), sorted.map { it.label })
    }

    @Test
    fun `result keeps the unreadable count and the total`() {
        val result = AppUsageSummary.result(listOf(app("a", "A", data = 100), app("b", "B", data = 25)), unreadable = 2)
        assertEquals(2, result.unreadable)
        assertEquals(125, result.totalBytes)
        assertEquals(listOf("A", "B"), result.apps.map { it.label })
    }
}
