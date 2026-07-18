package org.example.warzonerotator

import com.sk89q.worldedit.bukkit.BukkitAdapter
import com.sk89q.worldguard.WorldGuard
import org.bukkit.ChatColor
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.player.PlayerInteractEvent

class WarzoneListener(private val plugin: WarzoneRotator) : Listener {
    private fun isInTargetRegion(loc: Location): Boolean {
        val container = WorldGuard.getInstance().platform.regionContainer
        val set = container.createQuery().getApplicableRegions(BukkitAdapter.adapt(loc))
        return set.any { it.id.equals(plugin.targetRegion, ignoreCase = true) }
    }

    private fun isItemDisabled(mat: Material) = plugin.activeRotation?.disabledMaterials?.contains(mat) == true

    @EventHandler
    fun onPlayerInteract(event: PlayerInteractEvent) {
        val player = event.player
        if (player.hasPermission("warzonerotator.bypass")) return
        val item = event.item ?: return
        if (isItemDisabled(item.type) && isInTargetRegion(player.location)) {
            event.isCancelled = true
            player.sendMessage("${ChatColor.RED}This item is banned in the current meta rotation!")
        }
    }

    @EventHandler
    fun onEntityDamage(event: EntityDamageByEntityEvent) {
        val player = event.damager as? Player ?: return
        if (player.hasPermission("warzonerotator.bypass")) return
        val mainHand = player.inventory.itemInMainHand.type
        val offHand = player.inventory.itemInOffHand.type
        if ((isItemDisabled(mainHand) || isItemDisabled(offHand)) && isInTargetRegion(player.location)) {
            event.isCancelled = true
            player.sendMessage("${ChatColor.RED}Your equipped weapon is banned in the current meta rotation!")
        }
    }

    @EventHandler
    fun onBowShoot(event: EntityShootBowEvent) {
        val player = event.entity as? Player ?: return
        if (player.hasPermission("warzonerotator.bypass")) return
        val bow = event.bow ?: return
        if (isItemDisabled(bow.type) && isInTargetRegion(player.location)) {
            event.isCancelled = true
            player.sendMessage("${ChatColor.RED}This ranged weapon is banned in the current meta rotation!")
        }
    }
}
