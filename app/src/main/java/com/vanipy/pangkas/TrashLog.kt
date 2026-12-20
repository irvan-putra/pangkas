package com.vanipy.pangkas

import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder

/** One item Pangkas moved into its own trash, enough to put it back. */
data class TrashEntry(
    val originalPath: String,
    val trashPath: String,
    val sizeBytes: Long,
    val kind: FileKind,
    val trashedAtMillis: Long,
)

/**
 * The record of what is in Pangkas's trash, one line per item.
 *
 * Plain text on purpose: it is a few dozen lines, and when something looks wrong you can read
 * it without a tool. Paths are percent-encoded so a tab or newline in a file name cannot break
 * a line.
 */
class TrashLog(private val file: File) {
    fun load(): List<TrashEntry> {
        if (!file.exists()) return emptyList()
        return file.readLines().mapNotNull { parseLine(it) }
    }

    fun append(entry: TrashEntry) {
        file.parentFile?.mkdirs()
        file.appendText(encodeLine(entry) + "\n")
    }

    fun writeAll(entries: List<TrashEntry>) {
        file.parentFile?.mkdirs()
        file.writeText(entries.joinToString(separator = "") { encodeLine(it) + "\n" })
    }

    fun remove(entry: TrashEntry) {
        writeAll(load().filterNot { it == entry })
    }

    private fun encodeLine(entry: TrashEntry): String = listOf(
        encode(entry.originalPath),
        encode(entry.trashPath),
        entry.sizeBytes.toString(),
        entry.kind.name,
        entry.trashedAtMillis.toString(),
    ).joinToString(separator = "\t")

    private fun parseLine(line: String): TrashEntry? {
        if (line.isBlank()) return null
        val fields = line.split('\t')
        if (fields.size != 5) return null
        val size = fields[2].toLongOrNull() ?: return null
        val kind = FileKind.entries.firstOrNull { it.name == fields[3] } ?: return null
        val trashedAt = fields[4].toLongOrNull() ?: return null
        return TrashEntry(decode(fields[0]), decode(fields[1]), size, kind, trashedAt)
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun decode(value: String): String = URLDecoder.decode(value, "UTF-8")
}
