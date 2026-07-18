package com.lincoln.warzonerotator.cobweb

import com.lincoln.warzonerotator.config.PluginConfig
import com.lincoln.warzonerotator.message.MessageService
import com.lincoln.warzonerotator.region.WarzoneRegionService
import com.lincoln.warzonerotator.restriction.RestrictionService
import com.lincoln.warzonerotator.rotation.BlockPosition
import org.bukkit.Material
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.plugin.Plugin

class CobwebListener(
    private val plugin: Plugin,
    private val config: () -> PluginConfig,
    private val restrictions: RestrictionService,
    private val region: WarzoneRegionService,
    private val service: TemporaryCobwebService,
    private val messages: MessageService,
) : Listener {
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onPlaceRestriction(event: BlockPlaceEvent) {
        val block = event.blockPlaced
        if (!region.contains(block.location)) return
        val player = event.player
        val bypass = player.hasPermission("warzonerotator.bypass")
        if (block.type == Material.COBWEB) {
            if (!restrictions.canPlaceCobweb(bypass, true)) {
                event.isCancelled = true
                messages.denial(player, Material.COBWEB, true)
            }
            return
        }
        if (restrictions.isDisabled(block.type, bypass, true)) {
            event.isCancelled = true
            messages.denial(player, block.type)
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onSuccessfulCobwebPlace(event: BlockPlaceEvent) {
        if (event.blockPlaced.type != Material.COBWEB || !region.contains(event.blockPlaced.location)) return
        if (!restrictions.canPlaceCobweb(event.player.hasPermission("warzonerotator.bypass"), true)) return
        service.track(event.blockPlaced.position(), config().cobwebs.clearAfter, event.blockReplacedState.blockData.asString)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onBreak(event: BlockBreakEvent) {
        if (event.block.type == Material.COBWEB && service.isTracked(event.block.position())) {
            val position = event.block.position()
            org.bukkit.Bukkit.getScheduler().runTask(plugin, Runnable { service.restoreAndForget(position) })
        }
    }

    private fun org.bukkit.block.Block.position() = BlockPosition(world.name, x, y, z)
}
