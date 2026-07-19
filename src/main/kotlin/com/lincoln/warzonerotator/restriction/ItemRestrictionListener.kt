package com.lincoln.warzonerotator.restriction

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent
import com.lincoln.warzonerotator.message.MessageService
import com.lincoln.warzonerotator.region.WarzoneRegionService
import io.papermc.paper.event.player.PlayerArmSwingEvent
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent
import org.bukkit.Material
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.AbstractArrow
import org.bukkit.entity.EnderPearl
import org.bukkit.entity.Player
import org.bukkit.entity.Trident
import org.bukkit.entity.WindCharge
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot

class ItemRestrictionListener(
    private val restrictions: RestrictionService,
    private val region: WarzoneRegionService,
    private val messages: MessageService,
) : Listener {
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onInteract(event: PlayerInteractEvent) {
        if (event.action != Action.RIGHT_CLICK_AIR && event.action != Action.RIGHT_CLICK_BLOCK) return
        val material = event.item?.type ?: return
        if (material == Material.COBWEB) return
        if (denied(event.player, material)) {
            event.isCancelled = true
            messages.denial(event.player, material)
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onDirectDamage(event: EntityDamageByEntityEvent) {
        val player = event.damager as? Player ?: return
        val material = player.inventory.itemInMainHand.type
        if (denied(player, material, event.entity.location)) {
            event.isCancelled = true
            messages.denial(player, material)
        }
    }

    /** Cancels the vanilla jab before it can apply Lunge against a warzone target. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onPreAttack(event: PrePlayerAttackEntityEvent) {
        if (!event.willAttack()) return
        val player = event.player
        val material = player.inventory.itemInMainHand.type
        if (denied(player, material, event.attacked.location)) {
            event.isCancelled = true
            messages.denial(player, material)
        }
    }

    /** Cancels free-air spear jabs, which trigger the vanilla Lunge enchantment. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onSpearArmSwing(event: PlayerArmSwingEvent) {
        if (event.hand != EquipmentSlot.HAND) return
        val player = event.player
        val spear = player.inventory.itemInMainHand
        if (!spear.type.name.endsWith("_SPEAR") || !spear.containsEnchantment(Enchantment.LUNGE)) return
        if (denied(player, spear.type)) {
            event.isCancelled = true
            messages.denial(player, spear.type)
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onPlayerLaunch(event: PlayerLaunchProjectileEvent) {
        val material = event.itemStack.type
        if (denied(event.player, material)) {
            event.isCancelled = true
            event.setShouldConsume(false)
            messages.denial(event.player, material)
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onBow(event: EntityShootBowEvent) {
        val player = event.entity as? Player ?: return
        val material = event.bow?.type ?: return
        if (denied(player, material)) {
            event.isCancelled = true
            messages.denial(player, material)
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onDefensiveLaunch(event: ProjectileLaunchEvent) {
        val projectile = event.entity
        val player = projectile.shooter as? Player ?: return
        val material =
            when (projectile) {
                is EnderPearl -> Material.ENDER_PEARL
                is WindCharge -> Material.WIND_CHARGE
                is Trident -> Material.TRIDENT
                is AbstractArrow -> return
                else -> return
            }
        if (denied(player, material)) {
            event.isCancelled = true
            messages.denial(player, material)
        }
    }

    private fun denied(
        player: Player,
        material: Material,
        target: org.bukkit.Location? = null,
    ): Boolean =
        restrictions.isDisabled(
            material,
            player.hasPermission("warzonerotator.bypass"),
            region.contains(player.location),
            target?.let(region::contains) == true,
        )
}
