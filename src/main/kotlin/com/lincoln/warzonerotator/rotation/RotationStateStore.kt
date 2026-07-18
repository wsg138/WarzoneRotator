package com.lincoln.warzonerotator.rotation

import org.bukkit.configuration.InvalidConfigurationException
import org.bukkit.configuration.file.YamlConfiguration
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.util.logging.Logger

class RotationStateStore(private val file: File, private val logger: Logger) {
    @Volatile private var current = RuntimeState(null, emptyList())

    @Synchronized
    fun load(): RuntimeState {
        if (!file.exists()) return current
        current =
            try {
                val yaml = YamlConfiguration()
                yaml.load(file)
                parse(yaml)
            } catch (exception: IOException) {
                invalidState(exception)
            } catch (exception: InvalidConfigurationException) {
                invalidState(exception)
            } catch (exception: IllegalArgumentException) {
                invalidState(exception)
            } catch (exception: IllegalStateException) {
                invalidState(exception)
            }
        return current
    }

    private fun invalidState(exception: Exception): RuntimeState {
        val backup = File(file.parentFile, "state.yml.invalid-${System.currentTimeMillis()}.bak")
        runCatching { Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING) }
        logger.severe("Could not parse state.yml; preserved it as ${backup.name}: ${exception.message}")
        return RuntimeState(null, emptyList())
    }

    @Synchronized
    fun updateRotation(rotation: RotationState?) = save(current.copy(rotation = rotation))

    @Synchronized
    fun updateCobwebs(cobwebs: Collection<TemporaryCobweb>) = save(current.copy(cobwebs = cobwebs.toList()))

    @Synchronized
    fun snapshot(): RuntimeState = current

    private fun save(state: RuntimeState) {
        file.parentFile.mkdirs()
        val yaml = YamlConfiguration()
        state.rotation?.let {
            yaml.set("rotation.active-id", it.activeRotationId)
            yaml.set("rotation.started-at", it.startedAtMillis)
            yaml.set("rotation.ends-at", it.endsAtMillis)
            yaml.set("rotation.next-id", it.nextRotationId)
            yaml.set("rotation.emitted-warnings", it.emittedWarningsSeconds.sorted())
        }
        yaml.set(
            "cobwebs",
            state.cobwebs.map {
                    web ->
                mapOf(
                    "world" to web.position.world,
                    "x" to web.position.x,
                    "y" to web.position.y,
                    "z" to web.position.z,
                    "expires-at" to web.expiresAtMillis,
                    "original-block-data" to web.originalBlockData,
                )
            },
        )
        val temporary = File(file.parentFile, "${file.name}.tmp")
        FileChannel.open(
            temporary.toPath(),
            StandardOpenOption.CREATE,
            StandardOpenOption.TRUNCATE_EXISTING,
            StandardOpenOption.WRITE,
        ).use {
                channel ->
            val bytes = yaml.saveToString().toByteArray(Charsets.UTF_8)
            channel.write(ByteBuffer.wrap(bytes))
            channel.force(true)
        }
        if (file.exists()) {
            Files.copy(
                file.toPath(),
                File(file.parentFile, "${file.name}.bak").toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
        runCatching { Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING) }
            .getOrElse { Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING) }
        current = state
    }

    private fun parse(yaml: YamlConfiguration): RuntimeState {
        val rotation =
            yaml.getString("rotation.active-id")?.let { id ->
                val start = yaml.getLong("rotation.started-at")
                val end = yaml.getLong("rotation.ends-at")
                require(start > 0 && end > start) { "invalid rotation timestamps" }
                RotationState(
                    id,
                    start,
                    end,
                    yaml.getString("rotation.next-id").orEmpty(),
                    yaml.getLongList("rotation.emitted-warnings").toSet(),
                )
            }
        val cobwebs =
            yaml.getMapList("cobwebs").map { raw ->
                fun number(name: String) = (raw[name] as? Number)?.toLong() ?: error("cobweb $name is missing")
                val world = raw["world"]?.toString().orEmpty()
                require(world.isNotBlank()) { "cobweb world is blank" }
                TemporaryCobweb(
                    BlockPosition(world, number("x").toInt(), number("y").toInt(), number("z").toInt()),
                    number("expires-at"),
                    raw["original-block-data"]?.toString() ?: "minecraft:air",
                )
            }
        return RuntimeState(rotation, cobwebs)
    }
}
