package com.vanipy.pangkas

/** One directory in a scan: its own files, and everything under it. */
class Folder internal constructor(
    val path: String,
    val name: String,
    val ownBytes: Long,
    val totalBytes: Long,
    val fileCount: Int,
    val children: List<Folder>,
)

/**
 * The result of a scan, as a tree of directories.
 *
 * Bytes are accumulated while walking, not kept per file: a phone with 200,000 files would not
 * fit a per-file list in memory, and the app runs on a phone that is short of space. File names
 * are read from disk only when a folder is opened.
 */
class DirectoryTree internal constructor(
    val root: Folder,
    val typeTotals: Map<FileKind, Long>,
    val totalBytes: Long,
    val fileCount: Int,
) {
    fun folder(path: String): Folder? = find(root, path)

    fun topLevel(): List<Folder> = root.children.sortedWith(LARGEST_FIRST)

    private fun find(from: Folder, path: String): Folder? {
        if (from.path == path) return from
        for (child in from.children) find(child, path)?.let { return it }
        return null
    }

    private companion object {
        val LARGEST_FIRST: Comparator<Folder> =
            compareByDescending<Folder> { it.totalBytes }.thenBy { it.path }
    }
}

/** Accumulates a scan without holding a record per file. */
class DirectoryTreeBuilder(rootPath: String) {
    val rootPath: String = normalize(rootPath)

    private val ownBytes = HashMap<String, Long>()
    private val ownCounts = HashMap<String, Int>()
    private val typeTotals = HashMap<FileKind, Long>()
    private var total = 0L
    private var files = 0

    val scannedBytes: Long get() = total
    val scannedFiles: Int get() = files

    fun add(filePath: String, size: Long, kind: FileKind) {
        require(size >= 0) { "size cannot be negative: $size for $filePath" }
        val path = normalize(filePath)
        require(path.startsWith("$rootPath/")) { "$path is not inside $rootPath" }
        val directory = path.substringBeforeLast('/')
        var cursor = directory
        while (true) {
            ownBytes.putIfAbsent(cursor, 0L)
            ownCounts.putIfAbsent(cursor, 0)
            if (cursor == rootPath) break
            val parent = cursor.substringBeforeLast('/')
            if (parent.length < rootPath.length) break
            cursor = parent
        }
        ownBytes[directory] = ownBytes.getValue(directory) + size
        ownCounts[directory] = ownCounts.getValue(directory) + 1
        typeTotals[kind] = (typeTotals[kind] ?: 0L) + size
        total += size
        files++
    }

    fun build(): DirectoryTree {
        val totals = HashMap<String, Long>()
        val counts = HashMap<String, Int>()
        for ((directory, bytes) in ownBytes) {
            for (ancestor in ancestorsOf(directory)) totals[ancestor] = (totals[ancestor] ?: 0L) + bytes
        }
        for ((directory, count) in ownCounts) {
            for (ancestor in ancestorsOf(directory)) counts[ancestor] = (counts[ancestor] ?: 0) + count
        }
        val root = buildFolder(rootPath, totals, counts)
        return DirectoryTree(root, typeTotals.toMap(), total, files)
    }

    private fun buildFolder(path: String, totals: Map<String, Long>, counts: Map<String, Int>): Folder {
        val children = ownBytes.keys
            .filter { parentOf(it) == path }
            .sorted()
            .map { buildFolder(it, totals, counts) }
        return Folder(
            path = path,
            name = if (path == rootPath) path else path.substringAfterLast('/'),
            ownBytes = ownBytes[path] ?: 0L,
            totalBytes = totals[path] ?: 0L,
            fileCount = counts[path] ?: 0,
            children = children,
        )
    }

    private fun ancestorsOf(directory: String): List<String> {
        val chain = ArrayList<String>()
        var cursor = directory
        while (true) {
            chain.add(cursor)
            if (cursor == rootPath) break
            val parent = cursor.substringBeforeLast('/')
            if (parent.length < rootPath.length) break
            cursor = parent
        }
        return chain
    }

    private fun parentOf(directory: String): String? {
        if (directory == rootPath) return null
        val parent = directory.substringBeforeLast('/')
        return if (parent.length < rootPath.length) null else parent
    }

    private fun normalize(path: String): String = path.replace('\\', '/').trimEnd('/')
}
