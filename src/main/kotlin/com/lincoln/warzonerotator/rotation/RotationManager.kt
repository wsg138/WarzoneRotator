package com.lincoln.warzonerotator.rotation

import com.lincoln.warzonerotator.config.PluginConfig
import com.lincoln.warzonerotator.config.Rotation
import java.time.Clock
import java.time.Duration

class RotationManager(
    initialConfig: PluginConfig,
    private val store: RotationStateStore,
    private val clock: Clock,
    private val transition: (Rotation, Rotation, Boolean) -> Unit,
    private val warning: (Rotation, Duration) -> Unit,
) {
    @Volatile var config = initialConfig
        private set

    @Volatile var state: RotationState = restore(store.load().rotation, initialConfig)
        private set

    init {
        store.updateRotation(state)
    }

    val active: Rotation get() = requireNotNull(config.rotationsById[state.activeRotationId])
    val next: Rotation get() = requireNotNull(config.rotationsById[state.nextRotationId])
    val remaining: Duration get() = Duration.ofMillis((state.endsAtMillis - clock.millis()).coerceAtLeast(0))

    fun tick() {
        val now = clock.millis()
        if (now >= state.endsAtMillis) {
            advanceElapsed(now, announce = true)
            return
        }
        val remainingMillis = state.endsAtMillis - now
        val threshold =
            config.warningTimes
                .filter { it < active.duration && it.toMillis() >= remainingMillis }
                .minByOrNull { it.toMillis() }
        if (threshold != null && threshold.seconds !in state.emittedWarningsSeconds) {
            state = state.copy(emittedWarningsSeconds = state.emittedWarningsSeconds + threshold.seconds)
            store.updateRotation(state)
            warning(active, threshold)
        }
    }

    fun skip(): Boolean = activate(next.id, true)

    fun activate(
        id: String,
        announce: Boolean = true,
    ): Boolean {
        val target = config.rotationsById[id] ?: return false
        if (target.id == active.id) return false
        val previous = active
        val now = clock.millis()
        state = stateFor(target, now)
        store.updateRotation(state)
        transition(previous, target, announce)
        return true
    }

    fun extend(duration: Duration): Boolean {
        if (duration.isZero || duration.isNegative) return false
        state =
            state.copy(
                endsAtMillis = Math.addExact(state.endsAtMillis, duration.toMillis()),
                emittedWarningsSeconds = emptySet(),
            )
        store.updateRotation(state)
        return true
    }

    fun applyConfig(proposed: PluginConfig): String? {
        val oldActiveId = state.activeRotationId
        config = proposed
        if (oldActiveId in proposed.rotationsById) {
            state = state.copy(nextRotationId = nextId(oldActiveId))
            store.updateRotation(state)
            return null
        }
        val replacement = proposed.rotations.first()
        state = stateFor(replacement, clock.millis())
        store.updateRotation(state)
        return replacement.id
    }

    private fun restore(
        stored: RotationState?,
        source: PluginConfig,
    ): RotationState {
        if (stored == null || stored.activeRotationId !in source.rotationsById) {
            return stateFor(source.rotations.first(), clock.millis())
        }
        var restored = stored.copy(nextRotationId = nextId(stored.activeRotationId, source))
        val now = clock.millis()
        while (now >= restored.endsAtMillis) {
            val target = requireNotNull(source.rotationsById[restored.nextRotationId])
            val start = restored.endsAtMillis
            restored =
                RotationState(
                    target.id,
                    start,
                    Math.addExact(start, target.duration.toMillis()),
                    nextId(target.id, source),
                )
        }
        return restored
    }

    private fun advanceElapsed(
        now: Long,
        announce: Boolean,
    ) {
        val previous = active
        var advanced = false
        while (now >= state.endsAtMillis) {
            val target = next
            val start = state.endsAtMillis
            state = stateFor(target, start)
            advanced = true
        }
        store.updateRotation(state)
        if (advanced && announce) transition(previous, active, true)
    }

    private fun stateFor(
        rotation: Rotation,
        start: Long,
    ): RotationState =
        RotationState(
            rotation.id,
            start,
            Math.addExact(start, rotation.duration.toMillis()),
            nextId(rotation.id),
            emptySet(),
        )

    private fun nextId(
        id: String,
        source: PluginConfig = config,
    ): String {
        val index = source.rotations.indexOfFirst { it.id == id }.coerceAtLeast(0)
        return source.rotations[(index + 1) % source.rotations.size].id
    }
}
