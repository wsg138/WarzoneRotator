package com.lincoln.warzonerotator.cobweb

import com.lincoln.warzonerotator.rotation.BlockPosition
import com.lincoln.warzonerotator.rotation.RotationStateStore
import com.lincoln.warzonerotator.rotation.TemporaryCobweb
import org.bukkit.Bukkit
import org.bukkit.Material
import java.time.Clock
import java.time.Duration
import java.util.logging.Logger

class TemporaryCobwebService(
    private val store: RotationStateStore,
    private val clock: Clock,
    private val logger: Logger,
) {
    private var index = CobwebExpiryIndex()
    private val warnedWorlds = mutableSetOf<String>()

    fun restore() {
        index = CobwebExpiryIndex(store.snapshot().cobwebs)
        processExpired()
    }

    fun track(
        position: BlockPosition,
        lifetime: Duration,
    ) {
        val web = TemporaryCobweb(position, Math.addExact(clock.millis(), lifetime.toMillis()))
        index.track(web)
        persist()
    }

    fun forget(position: BlockPosition): Boolean {
        val changed = index.forget(position)
        if (changed) persist()
        return changed
    }

    fun processExpired() {
        var changed = false
        for (candidate in index.expired(clock.millis())) {
            val block = block(candidate.position)
            if (block == null) {
                if (warnedWorlds.add(
                        candidate.position.world,
                    )
                ) {
                    logger.warning("Cannot clean temporary cobwebs: world '${candidate.position.world}' is not loaded.")
                }
                index.track(candidate)
                continue
            }
            if (block.type == Material.COBWEB) block.setType(Material.AIR, false)
            changed = true
        }
        if (changed) persist()
    }

    fun clearAll() {
        index.values().map(TemporaryCobweb::position).forEach { position ->
            val block = block(position) ?: return@forEach
            if (block.type == Material.COBWEB) block.setType(Material.AIR, false)
            index.forget(position)
        }
        persist()
    }

    fun discardStale() {
        val stale =
            index.values().map(TemporaryCobweb::position).filter {
                block(it)?.type?.let {
                        type ->
                    type != Material.COBWEB
                } == true
            }
        stale.forEach(index::forget)
        if (stale.isNotEmpty()) persist()
    }

    val size: Int get() = index.size

    fun snapshot(): List<TemporaryCobweb> = index.values()

    private fun persist() = store.updateCobwebs(index.values())

    private fun block(position: BlockPosition) = Bukkit.getWorld(position.world)?.getBlockAt(position.x, position.y, position.z)
}
