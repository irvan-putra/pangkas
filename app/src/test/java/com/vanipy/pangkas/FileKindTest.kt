package com.vanipy.pangkas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileKindTest {
    @Test
    fun `reads the extension whatever its case`() {
        assertEquals(FileKind.IMAGE, FileKind.of("IMG_0001.JPG"))
        assertEquals(FileKind.IMAGE, FileKind.of("holiday.heic"))
        assertEquals(FileKind.VIDEO, FileKind.of("clip.MP4"))
        assertEquals(FileKind.AUDIO, FileKind.of("voice.opus"))
        assertEquals(FileKind.DOCUMENT, FileKind.of("lease.pdf"))
        assertEquals(FileKind.ARCHIVE, FileKind.of("backup.tar.gz"))
        assertEquals(FileKind.APK, FileKind.of("pangkas-0.1.0.apk"))
    }

    @Test
    fun `anything without a usable extension is other`() {
        assertEquals(FileKind.OTHER, FileKind.of("no-extension"))
        assertEquals(FileKind.OTHER, FileKind.of("trailing."))
        assertEquals(FileKind.OTHER, FileKind.of("weird.zzz"))
    }

    @Test
    fun `only media can ever go to a system trash`() {
        assertTrue(FileKind.IMAGE.media)
        assertTrue(FileKind.VIDEO.media)
        assertTrue(FileKind.AUDIO.media)
        assertFalse(FileKind.DOCUMENT.media)
        assertFalse(FileKind.ARCHIVE.media)
        assertFalse(FileKind.APK.media)
        assertFalse(FileKind.OTHER.media)
    }
}
