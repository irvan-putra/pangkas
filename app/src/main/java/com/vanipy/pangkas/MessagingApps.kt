package com.vanipy.pangkas

import java.io.File

/**
 * The messaging apps whose files are hard to find by hand.
 *
 * Only paths that can be named with confidence are here, and each carries whether a file scan can
 * actually read it: `Android/media` is shared storage any all-files app can read, while
 * `Android/data` is closed to every app. An entry appears only when the app is installed or its
 * folder is really on the phone, so nothing is invented on screen.
 */
data class MessagingApp(
    val label: String,
    val packageName: String,
    val mediaPath: String?,
    val readable: Boolean,
)

object MessagingApps {
    val ALL = listOf(
        MessagingApp("WhatsApp", "com.whatsapp", "Android/media/com.whatsapp", readable = true),
        MessagingApp("WhatsApp Business", "com.whatsapp.w4b", "Android/media/com.whatsapp.w4b", readable = true),
        MessagingApp("Telegram", "org.telegram.messenger", "Android/data/org.telegram.messenger", readable = false),
    )

    /** The entries worth showing: installed, or their folder is there. */
    fun present(installed: (String) -> Boolean, folderExists: (String) -> Boolean): List<MessagingApp> =
        ALL.filter { app ->
            installed(app.packageName) || (app.mediaPath != null && folderExists(app.mediaPath))
        }

    fun folderFor(root: File, app: MessagingApp): File? = app.mediaPath?.let { File(root, it) }
}
