package com.vanipy.pangkas

/** How much space one installed app takes, from Android's own per-app measurement. */
data class AppUsage(
    val packageName: String,
    val label: String,
    val dataBytes: Long,
    val cacheBytes: Long,
    val apkBytes: Long,
) {
    val totalBytes: Long get() = dataBytes + apkBytes
}

/** What the per-app measurement could and could not read. */
data class AppUsageResult(
    val apps: List<AppUsage>,
    val unreadable: Int,
) {
    val totalBytes: Long get() = apps.sumOf { it.totalBytes }
}

object AppUsageSummary {
    fun sorted(apps: List<AppUsage>): List<AppUsage> =
        apps.sortedWith(compareByDescending<AppUsage> { it.totalBytes }.thenBy { it.label.lowercase() })

    fun result(apps: List<AppUsage>, unreadable: Int): AppUsageResult =
        AppUsageResult(sorted(apps), unreadable)
}
