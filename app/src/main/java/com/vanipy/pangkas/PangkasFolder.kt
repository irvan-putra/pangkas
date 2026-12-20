package com.vanipy.pangkas

import java.io.File

/** One thing that has been moved into the Pangkas folder. */
data class SetAside(
    val file: File,
    val sizeBytes: Long,
    val movedAtMillis: Long,
)

/**
 * The Pangkas folder: one visible directory at the top of shared storage that things are moved
 * into.
 *
 * Pangkas never deletes anything. Deleting happens in the system file app, on this folder, which
 * is why the folder is a plain visible directory and not app-private storage: it has to be
 * reachable from the file app and it has to survive Pangkas being uninstalled.
 *
 * A move inside one volume is a rename, so it needs no free space at all. The copy fallback is
 * only for an item on another volume, which this version does not scan.
 */
class PangkasFolder(val folder: File) {

    fun exists(): Boolean = folder.isDirectory

    fun entries(): List<SetAside> =
        folder.listFiles()
            ?.map { SetAside(it, sizeOf(it), it.lastModified()) }
            ?.sortedByDescending { it.sizeBytes }
            ?: emptyList()

    fun sizeBytes(): Long = entries().sumOf { it.sizeBytes }

    /** Moves [file] into the folder and returns where it landed. */
    fun move(file: File): File {
        require(file.exists()) { "nothing at ${file.path}" }
        if (!folder.exists() && !folder.mkdirs()) error("cannot create ${folder.path}")
        val target = freeName(file)
        if (!file.renameTo(target)) copyThenDelete(file, target)
        return target
    }

    /** Never overwrites: a name already in the folder gets a counter, the way file apps do. */
    fun freeName(file: File): File {
        val name = file.name
        var candidate = File(folder, name)
        if (!candidate.exists()) return candidate
        val dot = if (file.isFile) name.lastIndexOf('.') else -1
        val stem = if (dot > 0) name.substring(0, dot) else name
        val extension = if (dot > 0) name.substring(dot) else ""
        var counter = 2
        while (candidate.exists()) {
            candidate = File(folder, "$stem ($counter)$extension")
            counter++
        }
        return candidate
    }

    fun sizeOf(file: File): Long =
        if (file.isDirectory) file.walkTopDown().filter { it.isFile }.sumOf { it.length() } else file.length()

    private fun copyThenDelete(from: File, to: File) {
        if (from.isDirectory) {
            from.copyRecursively(to, overwrite = true)
            if (!from.deleteRecursively()) error("copied to ${to.path} but could not remove ${from.path}")
        } else {
            from.copyTo(to, overwrite = true)
            if (!from.delete()) error("copied to ${to.path} but could not remove ${from.path}")
        }
    }

    companion object {
        /** Named exactly this on the phone, so it is easy to find in a file app. */
        const val FOLDER_NAME = "Pangkas"
    }
}
