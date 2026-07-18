package org.example.warzonerotator

import org.bukkit.ChatColor
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.util.StringUtil
import java.util.Collections

class WarzoneCommand(private val plugin: WarzoneRotator) : CommandExecutor, TabCompleter {
    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (args.isEmpty()) { sendHelpMessage(sender); return true }
        when (args[0].lowercase()) {
            "info" -> {
                if (!sender.hasPermission("warzonerotator.command.info")) {
                    sender.sendMessage("${ChatColor.RED}You lack permission to view meta info."); return true
                }
                val active = plugin.activeRotation
                if (active == null) { sender.sendMessage("${ChatColor.RED}No active rotation loaded."); return true }
                val secondsLeft = plugin.getTimeRemainingSeconds()
                val timeStr = String.format("%02d:%02d", secondsLeft / 60, secondsLeft % 60)
                val items = active.disabledMaterials.joinToString(", ") { it.name }
                sender.sendMessage("${ChatColor.GOLD}=== Current Meta Rotation ===")
                sender.sendMessage("${ChatColor.YELLOW}Active Meta: ${active.displayName}")
                sender.sendMessage("${ChatColor.YELLOW}Time Remaining: ${ChatColor.WHITE}$timeStr")
                sender.sendMessage("${ChatColor.YELLOW}Disabled Items: ${ChatColor.RED}${items.ifEmpty { "None" }}")
            }
            "force" -> {
                if (!sender.hasPermission("warzonerotator.command.force")) sender.sendMessage("${ChatColor.RED}You lack permission to force rotations.")
                else { plugin.forceNextRotation(); sender.sendMessage("${ChatColor.GREEN}Successfully forced rotation to the next meta!") }
            }
            "reload" -> {
                if (!sender.hasPermission("warzonerotator.command.reload")) sender.sendMessage("${ChatColor.RED}You lack permission to reload the config.")
                else { plugin.reloadPluginConfig(); sender.sendMessage("${ChatColor.GREEN}WarzoneRotator configuration reloaded successfully!") }
            }
            else -> sendHelpMessage(sender)
        }
        return true
    }

    private fun sendHelpMessage(sender: CommandSender) {
        sender.sendMessage("${ChatColor.GOLD}=== WarzoneRotator Commands ===")
        if (sender.hasPermission("warzonerotator.command.info")) sender.sendMessage("${ChatColor.YELLOW}/warzone info ${ChatColor.GRAY}- View current meta details")
        if (sender.hasPermission("warzonerotator.command.force")) sender.sendMessage("${ChatColor.YELLOW}/warzone force ${ChatColor.GRAY}- Force transition to next rotation")
        if (sender.hasPermission("warzonerotator.command.reload")) sender.sendMessage("${ChatColor.YELLOW}/warzone reload ${ChatColor.GRAY}- Reload plugin configuration")
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): List<String> {
        if (args.size != 1) return emptyList()
        val subcommands = buildList {
            if (sender.hasPermission("warzonerotator.command.info")) add("info")
            if (sender.hasPermission("warzonerotator.command.force")) add("force")
            if (sender.hasPermission("warzonerotator.command.reload")) add("reload")
        }
        val completions = mutableListOf<String>()
        StringUtil.copyPartialMatches(args[0], subcommands, completions)
        Collections.sort(completions)
        return completions
    }
}
