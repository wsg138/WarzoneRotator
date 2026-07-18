package com.lincoln.warzonerotator.util

import java.time.Duration

object DurationParser {
    private val token = Regex("(\\d+)\\s*([smhd])", RegexOption.IGNORE_CASE)

    fun parse(value: Any?): Result<Duration> =
        runCatching {
            if (value is Number) return@runCatching Duration.ofSeconds(value.toLong())
            val text = value?.toString()?.trim().orEmpty()
            require(text.isNotEmpty()) { "duration is blank" }
            var cursor = 0
            var seconds = 0L
            token.findAll(text).forEach { match ->
                require(text.substring(cursor, match.range.first).isBlank()) { "invalid duration '$text'" }
                val amount = match.groupValues[1].toLong()
                val multiplier =
                    when (match.groupValues[2].lowercase()) {
                        "s" -> 1L
                        "m" -> SECONDS_PER_MINUTE
                        "h" -> SECONDS_PER_HOUR
                        "d" -> SECONDS_PER_DAY
                        else -> error("unsupported duration unit")
                    }
                seconds = Math.addExact(seconds, Math.multiplyExact(amount, multiplier))
                cursor = match.range.last + 1
            }
            require(cursor > 0 && text.substring(cursor).isBlank()) { "invalid duration '$text'" }
            Duration.ofSeconds(seconds)
        }

    private const val SECONDS_PER_MINUTE = 60L
    private const val SECONDS_PER_HOUR = 3_600L
    private const val SECONDS_PER_DAY = 86_400L
}
