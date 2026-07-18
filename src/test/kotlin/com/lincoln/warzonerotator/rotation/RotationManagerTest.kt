package com.lincoln.warzonerotator.rotation

import com.lincoln.warzonerotator.config.Audience
import com.lincoln.warzonerotator.config.CobwebConfig
import com.lincoln.warzonerotator.config.MessageConfig
import com.lincoln.warzonerotator.config.PluginConfig
import com.lincoln.warzonerotator.config.RegionConfig
import com.lincoln.warzonerotator.config.Rotation
import org.assertj.core.api.Assertions.assertThat
import org.bukkit.Material
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.logging.Logger

class RotationManagerTest {
    @TempDir lateinit var directory: Path

    @Test fun `remaining time is timestamp based and restart preserves end`() {
        val clock = MutableClock(1_000_000)
        val store = store()
        val manager = manager(config(), store, clock)
        val end = manager.state.endsAtMillis
        clock.advance(Duration.ofSeconds(12))
        assertThat(manager.remaining).isEqualTo(Duration.ofSeconds(48))
        assertThat(
            manager(manager.config, RotationStateStore(directory.resolve("state.yml").toFile(), LOGGER), clock).state.endsAtMillis,
        ).isEqualTo(end)
    }

    @Test fun `offline time advances through multiple rotations without changing authority`() {
        val clock = MutableClock(2_000_000)
        val store = store()
        val first = manager(config(), store, clock)
        clock.advance(Duration.ofSeconds(135))
        val restored = manager(first.config, RotationStateStore(directory.resolve("state.yml").toFile(), LOGGER), clock)
        assertThat(restored.active.id).isEqualTo("a")
        assertThat(restored.remaining).isEqualTo(Duration.ofSeconds(45))
    }

    @Test fun `skip set and extend mutate exactly once`() {
        val clock = MutableClock(3_000_000)
        val manager = manager(config(), store(), clock)
        assertThat(manager.skip()).isTrue()
        assertThat(manager.active.id).isEqualTo("b")
        assertThat(manager.activate("a")).isTrue()
        val oldEnd = manager.state.endsAtMillis
        assertThat(manager.extend(Duration.ofMinutes(5))).isTrue()
        assertThat(manager.state.endsAtMillis).isEqualTo(oldEnd + 300_000)
        assertThat(manager.activate("missing")).isFalse()
        assertThat(manager.extend(Duration.ZERO)).isFalse()
    }

    @Test fun `missing active rotation falls back safely`() {
        val clock = MutableClock(4_000_000)
        val store = store()
        store.updateRotation(RotationState("removed", 3_999_000, 4_060_000, "removed"))
        assertThat(manager(config(), RotationStateStore(directory.resolve("state.yml").toFile(), LOGGER), clock).active.id).isEqualTo("a")
    }

    @Test fun `warning emits once across repeated ticks and reload construction`() {
        val clock = MutableClock(5_000_000)
        val warnings = mutableListOf<Duration>()
        val manager = manager(config(listOf(Duration.ofSeconds(10))), store(), clock, warnings)
        clock.advance(Duration.ofSeconds(51))
        repeat(3) { manager.tick() }
        assertThat(warnings).containsExactly(Duration.ofSeconds(10))
    }

    private fun manager(
        config: PluginConfig,
        store: RotationStateStore,
        clock: Clock,
        warnings: MutableList<Duration> = mutableListOf(),
    ) = RotationManager(config, store, clock, { _, _, _ -> }, { _, duration -> warnings += duration })

    private fun store() = RotationStateStore(directory.resolve("state.yml").toFile(), LOGGER)

    private fun config(warnings: List<Duration> = emptyList()): PluginConfig {
        fun rotation(id: String) = Rotation(id, id, "", Duration.ofSeconds(60), true, setOf(Material.MACE), "", null)
        return PluginConfig(
            2,
            RegionConfig("world", "warzone"),
            warnings,
            MessageConfig(Duration.ofSeconds(2), Audience.GLOBAL, Audience.GLOBAL),
            CobwebConfig(Duration.ofSeconds(60), true, true),
            listOf(rotation("a"), rotation("b")),
        )
    }

    private class MutableClock(private var value: Long) : Clock() {
        override fun getZone(): ZoneId = ZoneId.of("UTC")

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(value)

        fun advance(duration: Duration) {
            value += duration.toMillis()
        }
    }

    companion object {
        private val LOGGER: Logger = Logger.getLogger("test")
    }
}
