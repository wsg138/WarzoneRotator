package com.lincoln.warzonerotator.region

import com.sk89q.worldedit.bukkit.BukkitAdapter
import com.sk89q.worldguard.WorldGuard
import com.sk89q.worldguard.protection.flags.StateFlag
import com.sk89q.worldguard.protection.flags.registry.FlagConflictException
import org.bukkit.Location

class CobwebRegionFlag {
    private lateinit var flag: StateFlag

    fun register() {
        val requested = StateFlag("warzonerotator-cobwebs", true)
        val registry = WorldGuard.getInstance().flagRegistry
        flag =
            try {
                registry.register(requested)
                requested
            } catch (_: FlagConflictException) {
                registry.get("warzonerotator-cobwebs") as? StateFlag
                    ?: error("WorldGuard flag warzonerotator-cobwebs exists with an incompatible type")
            }
    }

    fun allows(location: Location): Boolean {
        val world = location.world ?: return false
        val manager = WorldGuard.getInstance().platform.regionContainer[BukkitAdapter.adapt(world)] ?: return false
        return manager.getApplicableRegions(BukkitAdapter.asBlockVector(location)).queryState(null, flag) != StateFlag.State.DENY
    }
}
