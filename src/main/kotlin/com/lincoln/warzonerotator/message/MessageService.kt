package com.lincoln.warzonerotator.message

import com.lincoln.warzonerotator.config.Audience
import com.lincoln.warzonerotator.config.PluginConfig
import com.lincoln.warzonerotator.config.Rotation
import com.lincoln.warzonerotator.region.WarzoneRegionService
import com.lincoln.warzonerotator.util.DurationFormatter
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.command.CommandSender
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MessageService(private val file: File, private val clock: Clock, private val region: WarzoneRegionService) {
    private val mini = MiniMessage.miniMessage()
    private val plain = PlainTextComponentSerializer.plainText()
    private val denialCooldown = DenialCooldown()

    @Volatile private var yaml = YamlConfiguration.loadConfiguration(file)

    @Volatile private var config: PluginConfig? = null

    fun apply(config: PluginConfig) {
        this.config = config
        yaml = YamlConfiguration.loadConfiguration(file)
        denialCooldown.clear()
    }

    fun denial(
        player: Player,
        material: Material,
        cobwebUnavailable: Boolean = false,
    ) {
        val pluginConfig = config ?: return
        val now = clock.millis()
        if (!denialCooldown.acquire(player.uniqueId, material, now, pluginConfig.messages.cooldown)) return
        val path = if (cobwebUnavailable) "cobweb-unavailable" else "item-disabled"
        player.sendMessage(render(yaml.getString(path) ?: "<red><item> is unavailable during <meta>.", material))
    }

    fun broadcast(
        template: String,
        audience: Audience,
    ) {
        val component = render(template)
        Bukkit.getOnlinePlayers().filter { audience == Audience.GLOBAL || region.contains(it.location) }.forEach {
            it.sendMessage(
                component,
            )
        }
        Bukkit.getConsoleSender().sendMessage(component)
    }

    fun send(
        sender: CommandSender,
        template: String,
        material: Material? = null,
    ) = sender.sendMessage(render(template, material))

    fun render(
        template: String,
        material: Material? = null,
    ): Component {
        val pluginConfig = requireNotNull(config)
        val rotationProvider = currentRotation ?: error("rotation provider not initialized")
        val state = rotationProvider()
        val active = state.active
        val remaining = state.remaining
        return mini.deserialize(
            template,
            Placeholder.component("meta", mini.deserialize(active.displayName)),
            Placeholder.unparsed("meta_id", active.id),
            Placeholder.unparsed("item", material?.let(::friendly) ?: "item"),
            Placeholder.unparsed("time_left", DurationFormatter.words(remaining)),
            Placeholder.unparsed("changes_at", formatInstant(state.endsAtMillis)),
            Placeholder.component("next_meta", mini.deserialize(state.next.displayName)),
            Placeholder.unparsed("cobweb_clear_time", DurationFormatter.words(pluginConfig.cobwebs.clearAfter)),
        )
    }

    fun plain(text: String): String = plain.serialize(mini.deserialize(text))

    fun formatInstant(epochMillis: Long): String =
        DateTimeFormatter.ofPattern(
            "h:mm a",
        ).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(epochMillis))

    lateinit var currentRotation: () -> RotationMessageState

    data class RotationMessageState(val active: Rotation, val next: Rotation, val remaining: Duration, val endsAtMillis: Long)

    companion object {
        fun friendly(material: Material): String =
            material.name.lowercase().split('_').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
    }
}
