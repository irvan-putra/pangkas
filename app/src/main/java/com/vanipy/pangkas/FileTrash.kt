package com.vanipy.pangkas

import java.io.File

/** What emptying the trash actually removed. */
data class EmptyResult(
    val freedBytes: Long,
    val deletedCount: Int,
    val failed: List<String>,
)

/**
 * Pangkas's own trash: a move on the same volume, which is instant, and a record so it can be
 * put back. The bytes are still on the phone until the trash is emptied, and the app says so.
 *
 * One trash directory per volume, so an SD card item is not copied across filesystems.
 */
class FileTrash(private val trashDirs: List<File>, private val log: TrashLog) {

    fun entries(): List<TrashEntry> = log.load()

    fun trashDirFor(file: File): File {
        val volume = volumeRoot(file.absolutePath)
        return trashDirs.firstOrNull { volumeRoot(it.absolutePath) == volume } ?: trashDirs.first()
    }

    fun move(file: File, nowMillis: Long): TrashEntry {
        require(file.exists()) { "nothing at ${file.path}" }
        val size = sizeOf(file)
        val directory = trashDirFor(file)
        if (!directory.exists() && !directory.mkdirs()) error("cannot create ${directory.path}")
        val target = File(directory, "$nowMillis-${file.name}")
        if (!file.renameTo(target)) copyThenDelete(file, target)
        val entry = TrashEntry(file.absolutePath, target.absolutePath, size, FileKind.of(file.name), nowMillis)
        log.append(entry)
        return entry
    }

    /** Puts one item back where it came from. False when the copy in the trash is already gone. */
    fun restore(entry: TrashEntry): Boolean {
        val trashed = File(entry.trashPath)
        if (!trashed.exists()) {
            log.remove(entry)
            return false
        }
        val back = File(entry.originalPath)
        back.parentFile?.mkdirs()
        if (!trashed.renameTo(back)) copyThenDelete(trashed, back)
        log.remove(entry)
        return true
    }

    /** Deletes everything in the trash for good. This is the step that gives the space back. */
    fun empty(): EmptyResult {
        var freed = 0L
        var deleted = 0
        val failed = ArrayList<String>()
        val kept = ArrayList<TrashEntry>()
        for (entry in log.load()) {
            val trashed = File(entry.trashPath)
            when {
                !trashed.exists() -> Unit
                trashed.delete() -> {
                    freed += entry.sizeBytes
                    deleted++
                }
                else -> {
                    failed.add(entry.trashPath)
                    kept.add(entry)
                }
            }
        }
        log.writeAll(kept)
        return EmptyResult(freed, deleted, failed)
    }

    /** Bytes on disk for a file, or for everything under a directory. */
    fun sizeOf(file: File): Long =
        if (file.isDirectory) file.walkTopDown().filter { it.isFile }.sumOf { it.length() } else file.length()

    /**
     * Across volumes a rename cannot work, so copy then remove. A directory copy is slow exactly
     * when the phone is nearly full, which is why the trash directory is chosen per volume first.
     */
    private fun copyThenDelete(from: File, to: File) {
        if (from.isDirectory) {
            from.copyRecursively(to, overwrite = true)
            if (!from.deleteRecursively()) error("copied to ${to.path} but could not remove ${from.path}")
        } else {
            from.copyTo(to, overwrite = true)
            if (!from.delete()) error("copied to ${to.path} but could not remove ${from.path}")
        }
    }
}
