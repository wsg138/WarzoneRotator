package com.lincoln.warzonerotator.restriction

import com.lincoln.warzonerotator.config.Rotation
import org.assertj.core.api.Assertions.assertThat
import org.bukkit.Material
import org.junit.jupiter.api.Test
import java.time.Duration

class RestrictionServiceTest {
    private val rotation =
        Rotation(
            "test",
            "Test",
            "",
            Duration.ofHours(1),
            false,
            setOf(
                Material.MACE,
                Material.ENDER_PEARL,
                Material.WIND_CHARGE,
                Material.BOW,
                Material.CROSSBOW,
                Material.TRIDENT,
                Material.IRON_SPEAR,
            ),
            "",
            null,
        )
    private val service = RestrictionService { rotation }

    @Test fun `disabled item is denied only inside without bypass`() {
        assertThat(service.isDisabled(Material.MACE, false, true)).isTrue()
        assertThat(service.isDisabled(Material.MACE, false, false)).isFalse()
        assertThat(service.isDisabled(Material.MACE, true, true)).isFalse()
    }

    @Test fun `actual material decision ignores unrelated offhand inventory`() =
        assertThat(
            service.isDisabled(Material.DIAMOND_SWORD, false, true),
        ).isFalse()

    @Test fun `disabled item is denied when an outside player targets the warzone`() =
        assertThat(service.isDisabled(Material.MACE, false, inside = false, targetInside = true)).isTrue()

    @Test fun `projectile and spear materials are denied`() {
        listOf(Material.ENDER_PEARL, Material.WIND_CHARGE, Material.BOW, Material.CROSSBOW, Material.TRIDENT, Material.IRON_SPEAR)
            .forEach { assertThat(service.isDisabled(it, false, true)).isTrue() }
    }

    @Test fun `cobweb capability is region and bypass aware`() {
        assertThat(service.canPlaceCobweb(false, true)).isFalse()
        assertThat(service.canPlaceCobweb(false, false)).isTrue()
        assertThat(service.canPlaceCobweb(true, true)).isTrue()
    }
}
