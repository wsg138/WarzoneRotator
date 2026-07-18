package com.lincoln.warzonerotator

import com.lincoln.warzonerotator.cobweb.CobwebListener
import com.lincoln.warzonerotator.cobweb.TemporaryCobwebService
import com.lincoln.warzonerotator.command.WarzoneCommand
import com.lincoln.warzonerotator.config.ConfigLoader
import com.lincoln.warzonerotator.config.PluginConfig
import com.lincoln.warzonerotator.integration.WarzonePlaceholderExpansion
import com.lincoln.warzonerotator.message.MessageService
import com.lincoln.warzonerotator.region.CobwebRegionFlag
import com.lincoln.warzonerotator.region.WarzoneRegionService
import com.lincoln.warzonerotator.restriction.ItemRestrictionListener
import com.lincoln.warzonerotator.restriction.RestrictionService
import com.lincoln.warzonerotator.rotation.RotationManager
import com.lincoln.warzonerotator.rotation.RotationStateStore
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.block.Block
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.scheduler.BukkitTask
import java.io.File
import java.time.Clock

class WarzoneRotatorPlugin : JavaPlugin() {
    private val clock = Clock.systemUTC()
    private val loader = ConfigLoader()
    private var clockTask: BukkitTask? = null
    private lateinit var liveConfig: PluginConfig
    private val cobwebRegionFlag = CobwebRegionFlag()

    lateinit var rotations: RotationManager
        private set
    lateinit var region: WarzoneRegionService
        private set
    lateinit var cobwebs: TemporaryCobwebService
        private set
    lateinit var messages: MessageService
        private set
    var placeholderActive = false
        private set
    val clockTaskActive: Boolean get() = clockTask?.isCancelled == false

    override fun onLoad() {
        cobwebRegionFlag.register()
    }

    override fun onEnable() {
        saveDefaultConfig()
        saveResourceIfMissing("messages.yml")
        val result = loader.load(File(dataFolder, "config.yml"))
        result.warnings.forEach(logger::warning)
        if (!result.valid) {
            result.errors.forEach(logger::severe)
            server.pluginManager.disablePlugin(this)
            return
        }
        liveConfig = requireNotNull(result.config)
        region = WarzoneRegionService(liveConfig.region)
        if (!region.refresh()) {
            logger.warning(
                "WorldGuard region '${liveConfig.region.id}' in world '${liveConfig.region.world}' is not currently available.",
            )
        }
        messages = MessageService(File(dataFolder, "messages.yml"), clock, region).also { it.apply(liveConfig) }
        val store = RotationStateStore(File(dataFolder, "state.yml"), logger)
        rotations = RotationManager(liveConfig, store, clock, ::onTransition, ::onWarning)
        messages.currentRotation = {
            MessageService.RotationMessageState(
                rotations.active,
                rotations.next,
                rotations.remaining,
                rotations.state.endsAtMillis,
            )
        }
        cobwebs =
            TemporaryCobwebService(store, clock, logger).also {
                it.restore()
                it.discardStale()
            }
        val restrictions = RestrictionService { rotations.active }
        server.pluginManager.registerEvents(ItemRestrictionListener(restrictions, region, messages), this)
        server.pluginManager.registerEvents(CobwebListener(this, { liveConfig }, restrictions, region, cobwebs, messages), this)
        val handler = WarzoneCommand(this)
        requireNotNull(getCommand("warzone")) { "warzone command missing from plugin.yml" }.also {
            it.setExecutor(handler)
            it.tabCompleter = handler
        }
        if (server.pluginManager.isPluginEnabled(
                "PlaceholderAPI",
            )
        ) {
            placeholderActive = WarzonePlaceholderExpansion(this, rotations, messages).register()
        }
        clockTask =
            server.scheduler.runTaskTimer(
                this,
                Runnable {
                    rotations.tick()
                    cobwebs.processExpired()
                },
                CLOCK_PERIOD_TICKS,
                CLOCK_PERIOD_TICKS,
            )
        logger.info("Enabled with ${liveConfig.rotations.size} rotations; active rotation is '${rotations.active.id}'.")
    }

    override fun onDisable() {
        clockTask?.cancel()
        clockTask = null
        if (::cobwebs.isInitialized && ::liveConfig.isInitialized && liveConfig.cobwebs.clearOnDisable) cobwebs.clearAll()
    }

    /** Optional public bridge for MaceGuard. All conditions must permit the placement. */
    fun isCobwebPlacementAllowed(
        player: Player,
        location: Location,
    ): Boolean =
        ::rotations.isInitialized &&
            region.contains(location) &&
            cobwebRegionFlag.allows(location) &&
            (rotations.active.cobwebsAllowed || player.hasPermission("warzonerotator.bypass"))

    fun isTrackedTemporaryCobweb(block: Block): Boolean =
        ::cobwebs.isInitialized &&
            cobwebs.isTracked(
                com.lincoln.warzonerotator.rotation.BlockPosition(block.world.name, block.x, block.y, block.z),
            )

    fun onMaceGuardWarzoneReset() {
        if (::cobwebs.isInitialized) cobwebs.discardStale()
    }

    fun reloadRuntime(sender: CommandSender) {
        val result = validateProposed()
        if (!result.first) {
            messages.send(sender, "<red>Reload rejected; the current configuration and timers remain active. Check the console.")
            return
        }
        val proposed = requireNotNull(result.second)
        val previous = rotations.active
        val replacement = rotations.applyConfig(proposed)
        liveConfig = proposed
        region.apply(proposed.region)
        messages.apply(proposed)
        cobwebs.discardStale()
        if (replacement != null) {
            if (previous.cobwebsAllowed && !rotations.active.cobwebsAllowed && proposed.cobwebs.clearOnMetaChange) {
                cobwebs.clearAll()
            }
            logger.warning("Active rotation was removed; selected '$replacement' and started a new timer.")
        }
        messages.send(sender, "<green>WarzoneRotator configuration reloaded; active deadlines and cobweb timers were preserved.")
    }

    fun validateConfiguration(sender: CommandSender) {
        val validation = validateProposed()
        if (validation.first) {
            messages.send(sender, "<green>Configuration is valid (${validation.second?.rotations?.size} rotations).")
        } else {
            messages.send(sender, "<red>Configuration is invalid. Check the console for details.")
        }
    }

    private fun validateProposed(): Pair<Boolean, PluginConfig?> {
        val result = loader.load(File(dataFolder, "config.yml"))
        result.warnings.forEach(logger::warning)
        val errors = result.errors.toMutableList()
        result.config?.let { proposed ->
            val world = Bukkit.getWorld(proposed.region.world)
            if (world != null && !WarzoneRegionService(proposed.region).refresh()) {
                errors +=
                    "WorldGuard region '${proposed.region.id}' does not exist " +
                    "in loaded world '${proposed.region.world}'."
            }
        }
        errors.forEach(logger::severe)
        return (errors.isEmpty() && result.config != null) to result.config
    }

    private fun onTransition(
        previous: com.lincoln.warzonerotator.config.Rotation,
        current: com.lincoln.warzonerotator.config.Rotation,
        announce: Boolean,
    ) {
        if (previous.cobwebsAllowed && !current.cobwebsAllowed && liveConfig.cobwebs.clearOnMetaChange) cobwebs.clearAll()
        if (!announce) return
        previous.endMessage?.let { messages.broadcast(it, liveConfig.messages.transitionAudience) }
        messages.broadcast(current.startMessage, liveConfig.messages.transitionAudience)
    }

    private fun onWarning(
        rotation: com.lincoln.warzonerotator.config.Rotation,
        remaining: java.time.Duration,
    ) {
        logger.fine("Emitting ${remaining.seconds}s warning for '${rotation.id}'.")
        val template = rotation.warningMessage ?: globalWarningMessage()
        messages.broadcast(template, liveConfig.messages.warningAudience)
    }

    private fun globalWarningMessage(): String =
        org.bukkit.configuration.file.YamlConfiguration
            .loadConfiguration(File(dataFolder, "messages.yml"))
            .getString("rotation-warning")
            ?: "<yellow><meta> changes in <white><time_left><yellow>."

    private fun saveResourceIfMissing(name: String) {
        if (!File(dataFolder, name).exists()) saveResource(name, false)
    }

    companion object {
        private const val CLOCK_PERIOD_TICKS = 20L
    }
}
