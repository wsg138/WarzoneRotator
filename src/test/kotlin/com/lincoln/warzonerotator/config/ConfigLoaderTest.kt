package com.lincoln.warzonerotator.config

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class ConfigLoaderTest {
    @TempDir lateinit var directory: Path
    private val loader = ConfigLoader()

    @Test fun `valid configuration loads`() {
        val result = load(rotation("MACE", "1h", true))
        assertThat(result.valid).isTrue()
        assertThat(result.config?.rotations).hasSize(1)
    }

    @Test fun `invalid material includes rotation id`() {
        assertThat(load(rotation("NOT_A_MATERIAL", "1h", true)).errors).anyMatch { it.contains("alpha") && it.contains("NOT_A_MATERIAL") }
    }

    @Test fun `zero and negative durations are rejected`() {
        assertThat(load(rotation("MACE", "0s", true)).valid).isFalse()
        assertThat(load(rotation("MACE", -1, true)).valid).isFalse()
    }

    @Test fun `invalid human duration is rejected`() = assertThat(load(rotation("MACE", "soon", true)).valid).isFalse()

    @Test fun `empty rotations are rejected`() =
        assertThat(
            load("config-version: 2\nregion: {world: world, id: warzone}\nrotations: {}\n").errors,
        ).contains("At least one rotation must be configured.")

    @Test fun `legacy integer duration is accepted`() = assertThat(load(rotation("MACE", 60, true)).valid).isTrue()

    @Test
    fun `duplicate yaml key is rejected`() {
        val duplicate = rotation("MACE", "1h", true).replace("duration: 1h", "duration: 1h\n    duration: 2h")
        assertThat(load(duplicate).errors).anyMatch { it.contains("duplicate", ignoreCase = true) }
    }

    @Test fun `pearl cobweb invariant accepts three safe combinations`() {
        assertThat(load(rotation("MACE", "1h", false)).valid).isTrue()
        assertThat(load(rotation("ENDER_PEARL", "1h", true)).valid).isTrue()
        assertThat(load(rotation("MACE", "1h", true)).valid).isTrue()
    }

    @Test fun `pearl cobweb invariant rejects lockout exactly`() {
        assertThat(load(rotation("ENDER_PEARL", "1h", false)).errors)
            .contains("Rotation \"alpha\" is invalid: ENDER_PEARL cannot be disabled while cobwebs are unavailable.")
    }

    private fun load(text: String): ConfigValidationResult {
        val file = directory.resolve("config-${System.nanoTime()}.yml")
        Files.writeString(file, text)
        return loader.load(file.toFile())
    }

    private fun rotation(
        material: String,
        duration: Any,
        webs: Boolean,
    ) = """
        config-version: 2
        region: { world: world, id: warzone }
        cobwebs: { clear-after: 60s }
        rotations:
          alpha:
            display-name: Alpha
            description: Alpha description
            duration: $duration
            cobwebs-allowed: $webs
            disabled-items: [$material]
            start-message: Started
        """.trimIndent()
}
