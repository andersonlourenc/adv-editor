package com.ifce.adveditor.data.parser

import java.util.Locale

object AdvTime {
    private val pattern = Regex("(\\d{2,9}):(\\d{2}):(\\d{2}),(\\d{3})")

    fun parse(value: String): Long? {
        val match = pattern.matchEntire(value.trim()) ?: return null
        val (hours, minutes, seconds, milliseconds) = match.destructured
        if (minutes.toInt() > 59 || seconds.toInt() > 59) return null
        return hours.toLong() * 3_600_000 + minutes.toLong() * 60_000 +
            seconds.toLong() * 1_000 + milliseconds.toLong()
    }

    fun format(timeMs: Long): String {
        require(timeMs >= 0)
        return String.format(
            Locale.ROOT, "%02d:%02d:%02d,%03d",
            timeMs / 3_600_000, timeMs / 60_000 % 60,
            timeMs / 1_000 % 60, timeMs % 1_000,
        )
    }

    fun parseRange(value: String): LongRange? {
        val parts = value.split("-->", limit = 2)
        val start = parse(parts[0]) ?: return null
        val end = if (parts.size == 2) parse(parts[1]) ?: return null else start
        if (end < start) return null
        return start..end
    }

    fun formatRange(startTimeMs: Long, endTimeMs: Long): String {
        require(endTimeMs >= startTimeMs)
        return "${format(startTimeMs)} --> ${format(endTimeMs)}"
    }
}
