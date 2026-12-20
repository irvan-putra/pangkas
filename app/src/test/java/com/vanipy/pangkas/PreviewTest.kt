package com.vanipy.pangkas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewTest {
    @Test
    fun `only photos and videos get a preview`() {
        assertTrue(PreviewLoader.wantsPreview(FileKind.IMAGE))
        assertTrue(PreviewLoader.wantsPreview(FileKind.VIDEO))
        assertFalse(PreviewLoader.wantsPreview(FileKind.AUDIO))
        assertFalse(PreviewLoader.wantsPreview(FileKind.DOCUMENT))
        assertFalse(PreviewLoader.wantsPreview(FileKind.APK))
        assertFalse(PreviewLoader.wantsPreview(FileKind.OTHER))
    }

    @Test
    fun `a small picture is decoded as it is`() {
        assertEquals(1, PreviewLoader.sampleSize(800, 600, 1080))
    }

    @Test
    fun `a big picture is subsampled to fit the screen budget`() {
        assertEquals(4, PreviewLoader.sampleSize(4000, 3000, 1080))
        assertEquals(8, PreviewLoader.sampleSize(8000, 6000, 1080))
    }

    @Test
    fun `the long side decides, whichever way the picture is turned`() {
        assertEquals(4, PreviewLoader.sampleSize(3000, 4000, 1080))
    }

    @Test
    fun `nonsense dimensions never produce a zero sample`() {
        assertEquals(1, PreviewLoader.sampleSize(0, 0, 1080))
        assertEquals(1, PreviewLoader.sampleSize(-5, 10, 1080))
        assertEquals(1, PreviewLoader.sampleSize(4000, 3000, 0))
    }
}
