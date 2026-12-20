package com.vanipy.pangkas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MessagingAppsTest {
    @Test
    fun `only apps that are installed or whose folder is there are shown`() {
        val shown = MessagingApps.present(
            installed = { it == "com.whatsapp" },
            folderExists = { it == "Android/data/org.telegram.messenger" },
        )
        assertEquals(listOf("WhatsApp", "Telegram"), shown.map { it.label })
    }

    @Test
    fun `nothing installed means nothing shown`() {
        assertTrue(MessagingApps.present({ false }, { false }).isEmpty())
    }

    @Test
    fun `whatsapp is readable and telegram is not`() {
        val apps = MessagingApps.ALL.associateBy { it.label }
        assertTrue(apps.getValue("WhatsApp").readable)
        assertFalse(apps.getValue("Telegram").readable)
    }

    @Test
    fun `paths are under shared storage, not invented elsewhere`() {
        for (app in MessagingApps.ALL) {
            val path = app.mediaPath ?: continue
            assertTrue(path, path.startsWith("Android/media/") || path.startsWith("Android/data/"))
        }
    }

    @Test
    fun `a folder is resolved against the scanned root`() {
        val root = File("/storage/emulated/0")
        val whatsapp = MessagingApps.ALL.first { it.label == "WhatsApp" }
        assertEquals(File("/storage/emulated/0/Android/media/com.whatsapp"), MessagingApps.folderFor(root, whatsapp))
    }
}
