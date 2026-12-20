package com.vanipy.pangkas

import java.util.Locale

/** Sizes the way Android's own storage screens show them: powers of 1000, not 1024. */
object Bytes {
    private val UNITS = arrayOf("B", "KB", "MB", "GB", "TB")

    fun format(bytes: Long): String {
        require(bytes >= 0) { "size cannot be negative: $bytes" }
        if (bytes < 1000) return "$bytes B"
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 999.95 && unit < UNITS.size - 1) {
            value /= 1000.0
            unit++
        }
        val pattern = if (value >= 99.95) "%.0f %s" else "%.1f %s"
        return String.format(Locale.ROOT, pattern, value, UNITS[unit])
    }

    /** Share of [total] taken by [part], 0..1, for the thin bars next to each row. */
    fun fraction(part: Long, total: Long): Float {
        if (total <= 0L) return 0f
        return (part.toDouble() / total.toDouble()).coerceIn(0.0, 1.0).toFloat()
    }
}
