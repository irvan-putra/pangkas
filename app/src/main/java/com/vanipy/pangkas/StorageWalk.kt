package com.vanipy.pangkas

import java.io.File
import java.nio.file.Files

/**
 * One traversal of a storage root, shared by the size scan and the Marie Kondo walk so the two
 * cannot drift apart on what they look at or what they skip.
 */
object StorageWalk {
    fun visit(
        root: File,
        skipDirectory: (String) -> Boolean = ::skipSystemDirectory,
        onFile: (File) -> Unit,
        onUnreadable: (File) -> Unit = {},
    ) {
        val pending = ArrayDeque<File>()
        pending.addLast(root)
        while (pending.isNotEmpty()) {
            val directory = pending.removeLast()
            val listing = directory.listFiles()
            if (listing == null) {
                if (directory != root) onUnreadable(directory)
                continue
            }
            for (child in listing) {
                when {
                    child.isDirectory -> {
                        if (!skipDirectory(child.absolutePath) && !Files.isSymbolicLink(child.toPath())) {
                            pending.addLast(child)
                        }
                    }
                    child.isFile -> onFile(child)
                }
            }
        }
    }
}
