package com.vanipy.pangkas

/**
 * What one scan actually managed to see, in the words the screen shows.
 *
 * The app is asked about its own honesty the first time it runs on a real phone: how long it
 * took, how much it found, and what it could not read. That belongs on the screen from the start,
 * not in a reply after someone notices a number looks low.
 */
data class ScanReport(
    val root: String,
    val files: Int,
    val bytes: Long,
    val durationMillis: Long,
    val unreadable: List<String>,
    val skipped: List<String> = DEFAULT_SKIPPED,
) {
    val summary: String
        get() = buildString {
            append(if (files == 1) "1 file" else "$files files")
            append(" in ")
            append(Bytes.format(bytes))
            append(", scanned in ")
            append(
                if (durationMillis < 100) "under 0.1 s"
                else String.format(java.util.Locale.ROOT, "%.1f s", durationMillis / 1000.0),
            )
        }

    /** The honest footnote: what was skipped, what refused to open, and what that means. */
    fun notes(): List<String> {
        val lines = ArrayList<String>()
        lines.add("Scanned $root.")
        if (unreadable.isEmpty()) {
            lines.add("Every folder it reached opened.")
        } else {
            val shown = unreadable.take(2).joinToString(", ") { shorten(it, root) }
            val more = if (unreadable.size > 2) " and ${unreadable.size - 2} more" else ""
            lines.add("${unreadable.size} folders refused to open: $shown$more.")
        }
        lines.add("${skipped.joinToString(" and ")} are closed to every app on Android 11 and up, so their size is not in these numbers; the Apps screen measures those apps instead.")
        return lines
    }

    private fun shorten(path: String, root: String): String =
        path.removePrefix("$root/").ifEmpty { path }

    companion object {
        val DEFAULT_SKIPPED = listOf("Android/data", "Android/obb")

        fun from(outcome: ScanOutcome): ScanReport = ScanReport(
            root = outcome.tree.root.path,
            files = outcome.tree.fileCount,
            bytes = outcome.tree.totalBytes,
            durationMillis = outcome.elapsedMillis,
            unreadable = outcome.unreadable,
        )
    }
}
