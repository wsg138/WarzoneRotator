package org.example.warzonerotator

import me.clip.placeholderapi.expansion.PlaceholderExpansion
import org.bukkit.OfflinePlayer

class WarzoneExpansion(private val plugin: WarzoneRotator) : PlaceholderExpansion() {
    override fun getIdentifier() = "warzone"
    override fun getAuthor() = plugin.description.authors.joinToString(", ").ifEmpty { "Unknown" }
    override fun getVersion() = plugin.description.version ?: "1.0.0"
    override fun persist() = true

    override fun onRequest(player: OfflinePlayer?, params: String): String? {
        if (plugin.activeRotation == null) return "None"
        val secondsLeft = plugin.getTimeRemainingSeconds()
        val hours = secondsLeft / 3600
        val minutes = (secondsLeft % 3600) / 60
        val seconds = secondsLeft % 60
        return when (params.lowercase()) {
            "current_meta" -> plugin.activeRotation?.displayName
            "time_left" -> if (hours > 0) String.format("%02d:%02d:%02d", hours, minutes, seconds) else String.format("%02d:%02d", minutes, seconds)
            "time_left_words" -> buildString {
                if (hours > 0) append("${hours}h ")
                if (minutes > 0 || hours > 0) append("${minutes}m ")
                append("${seconds}s")
            }.trim()
            "time_left_seconds" -> secondsLeft.toString()
            else -> null
        }
    }
}
