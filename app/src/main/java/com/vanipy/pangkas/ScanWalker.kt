package com.vanipy.pangkas

import java.io.File
import java.nio.file.Files

/** What one walk of a storage root found, and what it was not allowed to look at. */
data class ScanOutcome(
    val tree: DirectoryTree,
    val unreadable: List<String>,
    val elapsedMillis: Long,
)

/**
 * Walks a storage root once and accumulates sizes.
 *
 * Two directories are skipped on purpose, not by accident: `Android/data` and `Android/obb`
 * of other apps are unreadable on Android 11 and later even with all-files access, so asking
 * for them only produces permission noise. Their size is shown by the per-app measurement
 * instead (see AppUsage), which is the only API that can see them.
 */
class ScanWalker(
    private val skipDirectory: (String) -> Boolean = ::skipSystemDirectory,
    private val now: () -> Long = System::currentTimeMillis,
    private val progressEvery: Int = 400,
    private val onProgress: (files: Int, bytes: Long) -> Unit = { _, _ -> },
) {
    fun scan(root: File): ScanOutcome {
        val started = now()
        val builder = DirectoryTreeBuilder(root.absolutePath)
        val unreadable = ArrayList<String>()
        val pending = ArrayDeque<File>()
        pending.addLast(root)
        var seen = 0
        while (pending.isNotEmpty()) {
            val directory = pending.removeLast()
            val listing = directory.listFiles()
            if (listing == null) {
                // null, not empty: the directory exists and we may not read it.
                if (directory != root) unreadable.add(directory.absolutePath)
                continue
            }
            for (child in listing) {
                when {
                    child.isDirectory -> {
                        if (!skipDirectory(child.absolutePath) && !isSymbolicLink(child)) pending.addLast(child)
                    }
                    child.isFile -> {
                        builder.add(child.absolutePath, child.length(), FileKind.of(child.name))
                        seen++
                        if (progressEvery > 0 && seen % progressEvery == 0) {
                            onProgress(seen, builder.scannedBytes)
                        }
                    }
                }
            }
        }
        return ScanOutcome(builder.build(), unreadable.sorted(), now() - started)
    }

    private fun isSymbolicLink(file: File): Boolean = Files.isSymbolicLink(file.toPath())
}

/** True for any `Android/data` or `Android/obb` directory, at any depth. */
fun skipSystemDirectory(path: String): Boolean {
    val parts = path.replace('\\', '/').split('/')
    for (index in 0 until parts.size - 1) {
        if (parts[index] == "Android" && (parts[index + 1] == "data" || parts[index + 1] == "obb")) return true
    }
    return false
}

/** The volume a path sits on: `/storage/emulated/0`, `/storage/1A2B-3C4D`, or `/`. */
fun volumeRoot(path: String): String {
    val parts = path.replace('\\', '/').split('/').filter { it.isNotEmpty() }
    if (parts.size < 2 || parts[0] != "storage") return "/"
    if (parts[1] == "emulated" && parts.size >= 3) return "/storage/emulated/${parts[2]}"
    return "/storage/${parts[1]}"
}
