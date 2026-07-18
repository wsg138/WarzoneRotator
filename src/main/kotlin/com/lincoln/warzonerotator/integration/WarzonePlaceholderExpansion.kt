package com.lincoln.warzonerotator.integration

import com.lincoln.warzonerotator.message.MessageService
import com.lincoln.warzonerotator.rotation.RotationManager
import com.lincoln.warzonerotator.util.DurationFormatter
import me.clip.placeholderapi.expansion.PlaceholderExpansion
import org.bukkit.OfflinePlayer
import org.bukkit.plugin.Plugin

class WarzonePlaceholderExpansion(
    private val plugin: Plugin,
    private val rotations: RotationManager,
    private val messages: MessageService,
) : PlaceholderExpansion() {
    override fun getIdentifier() = "warzone"

    override fun getAuthor() = "P2wn"

    override fun getVersion() = plugin.pluginMeta.version

    override fun persist() = true

    override fun onRequest(
        player: OfflinePlayer?,
        params: String,
    ): String? {
        val active = rotations.active
        val next = rotations.next
        val remaining = rotations.remaining
        return when (params.lowercase()) {
            "current_meta" -> messages.plain(active.displayName)
            "current_meta_id" -> active.id
            "description" -> messages.plain(active.description)
            "time_left" -> DurationFormatter.clock(remaining)
            "time_left_words" -> DurationFormatter.words(remaining)
            "time_left_seconds" -> remaining.seconds.coerceAtLeast(0).toString()
            "changes_at" -> messages.formatInstant(rotations.state.endsAtMillis)
            "next_meta" -> messages.plain(next.displayName)
            "next_meta_id" -> next.id
            "disabled_items" -> active.disabledMaterials.joinToString(", ") { MessageService.friendly(it) }.ifEmpty { "None" }
            "disabled_items_count" -> active.disabledMaterials.size.toString()
            "cobwebs_allowed" -> active.cobwebsAllowed.toString()
            "cobweb_clear_time" -> DurationFormatter.words(rotations.config.cobwebs.clearAfter)
            else -> null
        }
    }
}
