package com.lincoln.warzonerotator.message

import org.assertj.core.api.Assertions.assertThat
import org.bukkit.Material
import org.junit.jupiter.api.Test
import java.time.Duration
import java.util.UUID

class DenialCooldownTest {
    @Test
    fun `duplicate callbacks produce one notification per player and material`() {
        val cooldown = DenialCooldown()
        val player = UUID.randomUUID()
        assertThat(cooldown.acquire(player, Material.WIND_CHARGE, 1_000, Duration.ofSeconds(2))).isTrue()
        assertThat(cooldown.acquire(player, Material.WIND_CHARGE, 1_001, Duration.ofSeconds(2))).isFalse()
        assertThat(cooldown.acquire(player, Material.ENDER_PEARL, 1_001, Duration.ofSeconds(2))).isTrue()
        assertThat(cooldown.acquire(player, Material.WIND_CHARGE, 3_000, Duration.ofSeconds(2))).isTrue()
    }
}
