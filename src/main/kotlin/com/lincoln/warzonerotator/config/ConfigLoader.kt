package com.lincoln.warzonerotator.config

import com.lincoln.warzonerotator.util.DurationParser
import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import org.yaml.snakeyaml.error.YAMLException
import java.io.File
import java.time.Duration

class ConfigLoader {
    fun load(file: File): ConfigValidationResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        validateYamlSyntax(file, errors)
        if (errors.isNotEmpty()) return ConfigValidationResult(null, errors, warnings)
        val yaml = YamlConfiguration.loadConfiguration(file)
        val version = yaml.getInt("config-version", if (yaml.contains("target-region")) 1 else 0)
        if (version !in 1..2) errors += "Unsupported config-version $version; expected 2."
        if (version == 1) {
            warnings += "Legacy prototype configuration detected; integer durations and target-region were migrated in memory."
        }
        val world = yaml.getString("region.world", "world").orEmpty().trim()
        val regionId = yaml.getString("region.id", yaml.getString("target-region", "warzone")).orEmpty().trim()
        if (world.isBlank()) errors += "region.world must not be blank."
        if (regionId.isBlank()) errors += "region.id must not be blank."

        val rotations = parseRotations(yaml, version, errors)
        if (rotations.isEmpty()) errors += "At least one rotation must be configured."

        val clearAfter = parseDuration(yaml.get("cobwebs.clear-after") ?: "60s", "cobwebs.clear-after", errors) ?: Duration.ZERO
        if (clearAfter.isZero || clearAfter.isNegative) errors += "cobwebs.clear-after must be positive."
        val cooldown =
            parseDuration(
                yaml.get("messages.blocked-message-cooldown") ?: "2s",
                "messages.blocked-message-cooldown",
                errors,
            ) ?: Duration.ZERO
        if (cooldown.isNegative) errors += "messages.blocked-message-cooldown must not be negative."
        val warningsRaw = yaml.getList("rotation.warning-times") ?: emptyList<Any>()
        val warningTimes = warningsRaw.mapNotNull { parseDuration(it, "rotation.warning-times", errors) }
        if (warningTimes.size != warningTimes.distinct().size) {
            errors += "rotation.warning-times must not contain duplicates."
        }
        warningTimes
            .filter { it.isZero || it.isNegative }
            .forEach { errors += "rotation.warning-times entries must be positive." }

        val config =
            PluginConfig(
                version = 2,
                region = RegionConfig(world, regionId),
                warningTimes = warningTimes.distinct().sortedDescending(),
                messages =
                    MessageConfig(
                        cooldown,
                        audience(yaml.getString("messages.warning-audience"), "messages.warning-audience", errors),
                        audience(yaml.getString("messages.transition-audience"), "messages.transition-audience", errors),
                    ),
                cobwebs =
                    CobwebConfig(
                        clearAfter,
                        yaml.getBoolean("cobwebs.clear-on-meta-change", true),
                        yaml.getBoolean("cobwebs.clear-on-disable", true),
                    ),
                rotations = rotations,
            )
        rotations.forEach {
                rotation ->
            warningTimes.filter {
                it >= rotation.duration
            }.forEach {
                warnings +=
                    "Warning ${it.seconds}s is not used for rotation \"${rotation.id}\" " +
                    "because it is not shorter than its duration."
            }
        }
        return ConfigValidationResult(if (errors.isEmpty()) config else null, errors, warnings)
    }

    private fun parseRotations(
        yaml: YamlConfiguration,
        version: Int,
        errors: MutableList<String>,
    ): List<Rotation> {
        val section = yaml.getConfigurationSection("rotations")
        return section?.getKeys(false).orEmpty().mapNotNull { id ->
            val rotationSection = section?.getConfigurationSection(id) ?: return@mapNotNull null
            parseRotation(id, rotationSection, version, errors)
        }
    }

    private fun parseRotation(
        id: String,
        section: ConfigurationSection,
        version: Int,
        errors: MutableList<String>,
    ): Rotation? {
        if (!id.matches(ROTATION_ID)) {
            errors += "Rotation ID \"$id\" is malformed; use lowercase letters, numbers, '_' or '-'."
        }
        val duration = parseDuration(section.get("duration"), "Rotation \"$id\" duration", errors) ?: return null
        val materials = parseMaterials(id, section, errors)
        val cobwebsAllowed = section.getBoolean("cobwebs-allowed", false)
        if (!cobwebsAllowed && Material.ENDER_PEARL in materials) {
            errors += "Rotation \"$id\" is invalid: ENDER_PEARL cannot be disabled while cobwebs are unavailable."
        }
        if (duration.isZero || duration.isNegative) errors += "Rotation \"$id\" duration must be positive."
        val displayName = section.getString("display-name", id).orEmpty()
        val description = section.getString("description", "").orEmpty()
        val startMessage = section.getString("start-message", section.getString("message", DEFAULT_START_MESSAGE))!!
        if (displayName.isBlank()) errors += "Rotation \"$id\" display-name must not be blank."
        if (description.isBlank() && version == 2) errors += "Rotation \"$id\" description must not be blank."
        if (startMessage.isBlank()) errors += "Rotation \"$id\" start-message must not be blank."
        return Rotation(
            id,
            displayName,
            description,
            duration,
            cobwebsAllowed,
            materials,
            startMessage,
            section.getString("end-message"),
            section.getString("warning-message"),
        )
    }

    private fun parseMaterials(
        id: String,
        section: ConfigurationSection,
        errors: MutableList<String>,
    ): Set<Material> =
        buildSet {
            section.getStringList("disabled-items").forEach { raw ->
                if (raw.equals("SPEAR", ignoreCase = true)) {
                    addAll(Material.entries.filter { it.name.endsWith("_SPEAR") })
                } else {
                    val material = Material.matchMaterial(raw)
                    if (material == null) errors += "Rotation \"$id\" has invalid material \"$raw\"." else add(material)
                }
            }
        }

    private fun parseDuration(
        value: Any?,
        field: String,
        errors: MutableList<String>,
    ): Duration? =
        DurationParser.parse(value).getOrElse {
            errors += "$field is invalid: ${it.message}."
            null
        }

    private fun audience(
        raw: String?,
        field: String,
        errors: MutableList<String>,
    ): Audience =
        when (raw?.lowercase() ?: "global") {
            "global" -> Audience.GLOBAL
            "warzone" -> Audience.WARZONE
            else -> {
                errors += "$field must be 'global' or 'warzone'."
                Audience.GLOBAL
            }
        }

    private fun validateYamlSyntax(
        file: File,
        errors: MutableList<String>,
    ) {
        val options = LoaderOptions().apply { isAllowDuplicateKeys = false }
        try {
            file.reader().use { Yaml(SafeConstructor(options)).load<Any?>(it) }
        } catch (exception: YAMLException) {
            errors += "Malformed YAML or duplicate key: ${exception.message}."
        }
    }

    companion object {
        private val ROTATION_ID = Regex("[a-z0-9][a-z0-9_-]*")
        private const val DEFAULT_START_MESSAGE = "<yellow>The warzone meta changed."
    }
}
