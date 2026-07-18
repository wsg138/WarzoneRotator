package com.lincoln.warzonerotator.rotation

data class RotationState(
    val activeRotationId: String,
    val startedAtMillis: Long,
    val endsAtMillis: Long,
    val nextRotationId: String,
    val emittedWarningsSeconds: Set<Long> = emptySet(),
)

data class BlockPosition(val world: String, val x: Int, val y: Int, val z: Int)

data class TemporaryCobweb(
    val position: BlockPosition,
    val expiresAtMillis: Long,
    val originalBlockData: String = "minecraft:air",
)

data class RuntimeState(val rotation: RotationState?, val cobwebs: List<TemporaryCobweb>)
