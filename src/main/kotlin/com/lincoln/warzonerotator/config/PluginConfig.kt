package com.lincoln.warzonerotator.config

import org.bukkit.Material
import java.time.Duration

data class Rotation(
    val id: String,
    val displayName: String,
    val description: String,
    val duration: Duration,
    val cobwebsAllowed: Boolean,
    val disabledMaterials: Set<Material>,
    val startMessage: String,
    val endMessage: String?,
    val warningMessage: String? = null,
)

data class RegionConfig(val world: String, val id: String)

data class CobwebConfig(val clearAfter: Duration, val clearOnMetaChange: Boolean, val clearOnDisable: Boolean)

data class MessageConfig(val cooldown: Duration, val warningAudience: Audience, val transitionAudience: Audience)

enum class Audience { GLOBAL, WARZONE }

data class PluginConfig(
    val version: Int,
    val region: RegionConfig,
    val warningTimes: List<Duration>,
    val messages: MessageConfig,
    val cobwebs: CobwebConfig,
    val rotations: List<Rotation>,
) {
    val rotationsById = rotations.associateBy(Rotation::id)
}

data class ConfigValidationResult(val config: PluginConfig?, val errors: List<String>, val warnings: List<String>) {
    val valid: Boolean get() = config != null && errors.isEmpty()
}
