package com.lincoln.warzonerotator.message

import org.bukkit.Material
import java.time.Duration
import java.util.UUID

class DenialCooldown {
    private val lastSent = mutableMapOf<Pair<UUID, Material>, Long>()

    fun acquire(
        playerId: UUID,
        material: Material,
        nowMillis: Long,
        cooldown: Duration,
    ): Boolean {
        val key = playerId to material
        val previous = lastSent[key]
        if (previous != null && nowMillis - previous < cooldown.toMillis()) return false
        lastSent[key] = nowMillis
        return true
    }

    fun clear() = lastSent.clear()
}
