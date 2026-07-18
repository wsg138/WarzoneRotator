package com.lincoln.warzonerotator.region

import com.lincoln.warzonerotator.config.RegionConfig
import com.sk89q.worldedit.bukkit.BukkitAdapter
import com.sk89q.worldguard.WorldGuard
import com.sk89q.worldguard.protection.managers.RegionManager
import com.sk89q.worldguard.protection.regions.ProtectedRegion
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.World

class WarzoneRegionService(initial: RegionConfig) {
    @Volatile private var settings = initial

    @Volatile private var cachedWorld: World? = null

    @Volatile private var cachedManager: RegionManager? = null

    @Volatile private var cachedRegion: ProtectedRegion? = null

    fun apply(settings: RegionConfig) {
        this.settings = settings
        refresh()
    }

    fun refresh(): Boolean {
        val world = Bukkit.getWorld(settings.world)
        val manager = world?.let { WorldGuard.getInstance().platform.regionContainer[BukkitAdapter.adapt(it)] }
        cachedWorld = world
        cachedManager = manager
        cachedRegion = manager?.getRegion(settings.id)
        return cachedRegion != null
    }

    fun contains(location: Location): Boolean {
        val world = cachedWorld
        val region = cachedRegion
        if (world == null || region == null || location.world?.uid != world.uid) return false
        return region.contains(location.blockX, location.blockY, location.blockZ)
    }

    val worldLoaded: Boolean get() = cachedWorld != null
    val regionResolved: Boolean get() = cachedRegion != null
    val worldName: String get() = settings.world
    val regionId: String get() = settings.id
}
