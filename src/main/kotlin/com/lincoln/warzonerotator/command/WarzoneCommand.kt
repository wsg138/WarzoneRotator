package com.lincoln.warzonerotator.command

import com.lincoln.warzonerotator.WarzoneRotatorPlugin
import com.lincoln.warzonerotator.message.MessageService
import com.lincoln.warzonerotator.util.DurationFormatter
import com.lincoln.warzonerotator.util.DurationParser
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabExecutor
import org.bukkit.entity.Player
import org.bukkit.util.StringUtil

class WarzoneCommand(private val plugin: WarzoneRotatorPlugin) : TabExecutor {
    override fun onCommand(
        sender: CommandSender,
        command: Command,
        label: String,
        args: Array<out String>,
    ): Boolean {
        val subcommand = args.firstOrNull()?.lowercase() ?: "info"
        when (subcommand) {
            "info" -> ifPermitted(sender, "info") { info(sender) }
            "items" -> ifPermitted(sender, "items") { items(sender) }
            "next" -> ifPermitted(sender, "next") { next(sender) }
            "skip", "force" -> ifPermitted(sender, subcommand) { skip(sender) }
            "set" -> ifPermitted(sender, "set") { set(sender, args.getOrNull(1)) }
            "extend" -> ifPermitted(sender, "extend") { extend(sender, args.drop(1).joinToString(" ")) }
            "reload" -> ifPermitted(sender, "reload") { plugin.reloadRuntime(sender) }
            "validate" -> ifPermitted(sender, "validate") { plugin.validateConfiguration(sender) }
            "debug" -> ifPermitted(sender, "debug") { debug(sender) }
            else -> plugin.messages.send(sender, "<red>Unknown subcommand. Use <white>/warzone info<red>.")
        }
        return true
    }

    private fun info(sender: CommandSender) {
        val rotation = plugin.rotations.active
        val disabled = rotation.disabledMaterials.joinToString(", ") { MessageService.friendly(it) }.ifEmpty { "None" }
        plugin.messages.send(sender, "<gold>Warzone Meta: <meta>")
        if (rotation.description.isNotBlank()) plugin.messages.send(sender, rotation.description)
        plugin.messages.send(sender, "<yellow>Changes in: <white><time_left>")
        plugin.messages.send(sender, "<yellow>Changes at: <white><changes_at>")
        plugin.messages.send(sender, "<yellow>Next meta: <next_meta>")
        plugin.messages.send(sender, "<yellow>Disabled: <red>$disabled")
        val cobweb = if (rotation.cobwebsAllowed) "<green>Enabled <gray>— clear after <cobweb_clear_time>" else "<red>Unavailable"
        plugin.messages.send(sender, "<yellow>Cobwebs: $cobweb")
    }

    private fun items(sender: CommandSender) {
        val rotation = plugin.rotations.active
        val disabled = rotation.disabledMaterials.joinToString(", ") { MessageService.friendly(it) }.ifEmpty { "None" }
        plugin.messages.send(sender, "<yellow>Disabled items: <red>$disabled")
        plugin.messages.send(
            sender,
            if (rotation.cobwebsAllowed) "<yellow>Cobwebs: <green>Enabled" else "<yellow>Cobwebs: <red>Unavailable",
        )
    }

    private fun next(sender: CommandSender) =
        plugin.messages.send(
            sender,
            "<yellow>Next meta: <next_meta><gray>, at <white><changes_at><gray>.",
        )

    private fun skip(sender: CommandSender) {
        if (!plugin.rotations.skip()) {
            plugin.messages.send(sender, "<red>The rotation did not change.")
        } else {
            plugin.messages.send(sender, "<green>Advanced to <meta><green>.")
        }
    }

    private fun set(
        sender: CommandSender,
        id: String?,
    ) {
        if (id == null) return plugin.messages.send(sender, "<red>Usage: /warzone set <rotation-id>")
        if (id !in plugin.rotations.config.rotationsById) return plugin.messages.send(sender, "<red>Unknown rotation ID '<white>$id<red>'.")
        if (!plugin.rotations.activate(id)) {
            plugin.messages.send(sender, "<red>Rotation '<white>$id<red>' is already active.")
        } else {
            plugin.messages.send(sender, "<green>Activated <meta><green>.")
        }
    }

    private fun extend(
        sender: CommandSender,
        raw: String,
    ) {
        val duration = DurationParser.parse(raw).getOrNull()
        if (duration == null || duration.isZero || duration.isNegative) {
            plugin.messages.send(sender, "<red>Enter a positive duration, for example <white>30m<red> or <white>1h 30m<red>.")
            return
        }
        if (plugin.rotations.extend(
                duration,
            )
        ) {
            plugin.messages.send(sender, "<green>Extended the current meta by <white>${DurationFormatter.words(duration)}<green>.")
        }
    }

    private fun debug(sender: CommandSender) {
        val state = plugin.rotations.state
        val playerInside = (sender as? Player)?.let { plugin.region.contains(it.location) }
        listOf(
            "<gold>WarzoneRotator debug",
            "<yellow>World loaded: <white>${plugin.region.worldLoaded}",
            "<yellow>Region resolved: <white>${plugin.region.regionResolved}",
            "<yellow>Rotation: <white>${state.activeRotationId}",
            "<yellow>Started/ends: <white>${state.startedAtMillis} / ${state.endsAtMillis}",
            "<yellow>Remaining: <white>${DurationFormatter.words(plugin.rotations.remaining)}",
            "<yellow>Next: <white>${state.nextRotationId}",
            "<yellow>Tracked cobwebs: <white>${plugin.cobwebs.size}",
            "<yellow>Clock task active: <white>${plugin.clockTaskActive}",
            "<yellow>PlaceholderAPI: <white>${plugin.placeholderActive}",
            "<yellow>You are inside: <white>${playerInside ?: "not a player"}",
        ).forEach { plugin.messages.send(sender, it) }
    }

    private inline fun ifPermitted(
        sender: CommandSender,
        node: String,
        action: () -> Unit,
    ) {
        if (sender.hasPermission(
                "warzonerotator.command.$node",
            )
        ) {
            action()
        } else {
            plugin.messages.send(sender, "<red>You do not have permission.")
        }
    }

    override fun onTabComplete(
        sender: CommandSender,
        command: Command,
        alias: String,
        args: Array<out String>,
    ): List<String> {
        if (args.size == 1) {
            val allowed = SUBCOMMANDS.filter { sender.hasPermission("warzonerotator.command.$it") }
            return StringUtil.copyPartialMatches(args[0], allowed, mutableListOf()).sorted()
        }
        if (args.size == 2 && args[0].equals("set", true) && sender.hasPermission("warzonerotator.command.set")) {
            return StringUtil.copyPartialMatches(args[1], plugin.rotations.config.rotationsById.keys, mutableListOf()).sorted()
        }
        if (args.size == 2 && args[0].equals("extend", true)) return listOf("30m", "1h", "1h 30m").filter { it.startsWith(args[1]) }
        return emptyList()
    }

    companion object {
        private val SUBCOMMANDS = listOf("info", "items", "next", "skip", "force", "set", "extend", "reload", "validate", "debug")
    }
}
