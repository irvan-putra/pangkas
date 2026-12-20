package com.vanipy.pangkas

import java.io.File
import java.util.PriorityQueue

/** One file offered to the walk, with what the screen shows about it. */
data class WalkCandidate(
    val path: String,
    val name: String,
    val kind: FileKind,
    val sizeBytes: Long,
    val modifiedAtMillis: Long,
)

/** How the walk is ordered. Both are supported; which one the app starts with is one constant. */
enum class WalkOrder {
    /** Biggest first, whatever the kind. */
    SIZE,

    /** Photos, then videos, then audio, then documents, then everything else, biggest first. */
    KIND,
}

/**
 * The walk itself: one item at a time, keep it or let it go.
 *
 * It holds no files and does nothing to them. The screen moves a file when the answer is "let it
 * go" and tells the walk what happened, so the counting and the ending can be tested without a
 * disk.
 */
class Walk(val items: List<WalkCandidate>) {
    private var index = 0
    var keptCount = 0
        private set
    var letGoCount = 0
        private set
    var letGoBytes = 0L
        private set

    val position: Int get() = index
    val finished: Boolean get() = index >= items.size
    val total: Int get() = items.size

    fun current(): WalkCandidate? = if (finished) null else items[index]

    fun keep() {
        check(!finished) { "the walk is over" }
        keptCount++
        index++
    }

    fun letGo(moved: Boolean = true) {
        check(!finished) { "the walk is over" }
        if (moved) {
            letGoCount++
            letGoBytes += items[index].sizeBytes
        }
        index++
    }

    companion object {
        /**
         * Picks what the walk offers. Each kind keeps its biggest [capPerKind] files, so the list
         * is bounded on a phone with 200,000 files and the walk still starts at the top.
         */
        fun collect(
            root: File,
            capPerKind: Int = 300,
            skipDirectory: (String) -> Boolean = ::skipSystemDirectory,
        ): List<WalkCandidate> {
            require(capPerKind > 0) { "cap must be positive: $capPerKind" }
            val byKind = HashMap<FileKind, PriorityQueue<WalkCandidate>>()
            StorageWalk.visit(
                root = root,
                skipDirectory = skipDirectory,
                onFile = { file ->
                    val candidate = WalkCandidate(
                        path = file.absolutePath,
                        name = file.name,
                        kind = FileKind.of(file.name),
                        sizeBytes = file.length(),
                        modifiedAtMillis = file.lastModified(),
                    )
                    val heap = byKind.getOrPut(candidate.kind) {
                        PriorityQueue(compareBy<WalkCandidate> { it.sizeBytes }.thenBy { it.path })
                    }
                    heap.add(candidate)
                    if (heap.size > capPerKind) heap.poll()
                },
            )
            return byKind.values.flatMap { it.toList() }
        }

        fun arrange(candidates: List<WalkCandidate>, order: WalkOrder): List<WalkCandidate> = when (order) {
            WalkOrder.SIZE -> candidates.sortedWith(BIGGEST_FIRST)
            WalkOrder.KIND -> candidates.sortedWith(compareBy<WalkCandidate> { rank(it.kind) }.then(BIGGEST_FIRST))
        }

        private val BIGGEST_FIRST: Comparator<WalkCandidate> =
            compareByDescending<WalkCandidate> { it.sizeBytes }.thenBy { it.path }

        /** Marie Kondo's order, applied to a phone: photos, then videos, then audio, then files. */
        private fun rank(kind: FileKind): Int = when (kind) {
            FileKind.IMAGE -> 0
            FileKind.VIDEO -> 1
            FileKind.AUDIO -> 2
            FileKind.DOCUMENT -> 3
            FileKind.ARCHIVE -> 4
            FileKind.APK -> 4
            FileKind.OTHER -> 5
        }
    }
}
