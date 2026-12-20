package com.vanipy.pangkas

import org.junit.Assert.assertEquals
import org.junit.Test

class BytesTest {
    @Test
    fun `counts plain bytes below a thousand`() {
        assertEquals("0 B", Bytes.format(0))
        assertEquals("999 B", Bytes.format(999))
    }

    @Test
    fun `steps up through the units`() {
        assertEquals("1.0 KB", Bytes.format(1_000))
        assertEquals("1.5 KB", Bytes.format(1_500))
        assertEquals("1.0 MB", Bytes.format(1_000_000))
        assertEquals("1.2 GB", Bytes.format(1_234_000_000))
    }

    @Test
    fun `carries a rounded value into the next unit`() {
        assertEquals("1.0 MB", Bytes.format(999_999))
        assertEquals("1.0 GB", Bytes.format(999_999_999))
    }

    @Test
    fun `drops the decimal above a hundred so the column stays narrow`() {
        assertEquals("116 GB", Bytes.format(116_000_000_000))
        assertEquals("999 GB", Bytes.format(999_000_000_000))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `refuses a negative size`() {
        Bytes.format(-1)
    }

    @Test
    fun `fraction stays inside zero and one`() {
        assertEquals(0.5f, Bytes.fraction(50, 100), 0.0001f)
        assertEquals(0f, Bytes.fraction(10, 0), 0.0001f)
        assertEquals(1f, Bytes.fraction(200, 100), 0.0001f)
    }
}
