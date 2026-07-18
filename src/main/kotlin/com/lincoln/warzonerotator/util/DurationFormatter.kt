package com.lincoln.warzonerotator.util

import java.time.Duration

object DurationFormatter {
    fun words(duration: Duration): String {
        var seconds = duration.seconds.coerceAtLeast(0)
        val days = seconds / SECONDS_PER_DAY
        seconds %= SECONDS_PER_DAY
        val hours = seconds / SECONDS_PER_HOUR
        seconds %= SECONDS_PER_HOUR
        val minutes = seconds / SECONDS_PER_MINUTE
        seconds %= SECONDS_PER_MINUTE
        return buildList {
            if (days > 0) add("${days}d")
            if (hours > 0) add("${hours}h")
            if (minutes > 0) add("${minutes}m")
            if (seconds > 0 || isEmpty()) add("${seconds}s")
        }.joinToString(" ")
    }

    fun clock(duration: Duration): String {
        val total = duration.seconds.coerceAtLeast(0)
        val hours = total / SECONDS_PER_HOUR
        val minutes = total % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
        val seconds = total % SECONDS_PER_MINUTE
        return if (hours > 0) "%02d:%02d:%02d".format(hours, minutes, seconds) else "%02d:%02d".format(minutes, seconds)
    }

    private const val SECONDS_PER_MINUTE = 60L
    private const val SECONDS_PER_HOUR = 3_600L
    private const val SECONDS_PER_DAY = 86_400L
}
