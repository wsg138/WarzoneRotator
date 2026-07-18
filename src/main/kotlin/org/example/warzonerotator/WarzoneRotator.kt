package org.example.warzonerotator

import org.bukkit.Bukkit
import org.bukkit.ChatColor
import org.bukkit.Material
import org.bukkit.plugin.java.JavaPlugin

class WarzoneRotator : JavaPlugin() {
    var targetRegion: String = "warzone"
        private set

    private val rotations = mutableListOf<Rotation>()
    private var currentRotationIndex = 0
    private var ticksElapsed = 0

    var activeRotation: Rotation? = null
        private set

    override fun onEnable() {
        saveDefaultConfig()
        loadConfigData()

        server.pluginManager.registerEvents(WarzoneListener(this), this)

        getCommand("warzone")?.let { command ->
            val handler = WarzoneCommand(this)
            command.setExecutor(handler)
            command.tabCompleter = handler
        } ?: logger.warning("The warzone command is missing from plugin.yml")

        if (server.pluginManager.isPluginEnabled("PlaceholderAPI")) {
            WarzoneExpansion(this).register()
        }

        startRotationTask()
        logger.info("WarzoneRotator enabled with ${rotations.size} configured rotation(s).")
    }

    fun loadConfigData() {
        targetRegion = config.getString("target-region", "warzone") ?: "warzone"
        val section = config.getConfigurationSection("rotations") ?: return

        for (key in section.getKeys(false)) {
            val rotSec = section.getConfigurationSection(key) ?: continue
            val displayName = rotSec.getString("display-name", "&cUnknown Meta") ?: "&cUnknown Meta"
            val duration = rotSec.getInt("duration", 3600)
            val disabledMaterials = rotSec.getStringList("disabled-items").mapNotNull { item ->
                try {
                    Material.valueOf(item.uppercase())
                } catch (_: IllegalArgumentException) {
                    logger.warning("Invalid Material in config: $item")
                    null
                }
            }.toSet()
            val message = rotSec.getString("message", "&cNew rotation started!") ?: "&cNew rotation started!"
            rotations.add(Rotation(ChatColor.translateAlternateColorCodes('&', displayName), duration, disabledMaterials, message))
        }

        if (rotations.isNotEmpty()) activeRotation = rotations[0]
    }

    private fun startRotationTask() {
        if (rotations.isEmpty()) return
        Bukkit.getScheduler().runTaskTimer(this, Runnable {
            val rotation = activeRotation ?: return@Runnable
            ticksElapsed += 20
            if (ticksElapsed >= rotation.duration * 20) forceNextRotation()
        }, 20L, 20L)
    }

    fun forceNextRotation() {
        if (rotations.isEmpty()) return
        ticksElapsed = 0
        currentRotationIndex = (currentRotationIndex + 1) % rotations.size
        activeRotation = rotations[currentRotationIndex]
        Bukkit.broadcastMessage(ChatColor.translateAlternateColorCodes('&', activeRotation?.message ?: return))
    }

    fun reloadPluginConfig() {
        reloadConfig()
        rotations.clear()
        ticksElapsed = 0
        currentRotationIndex = 0
        activeRotation = null
        loadConfigData()
    }

    fun getTimeRemainingSeconds(): Int {
        val rotation = activeRotation ?: return 0
        return ((rotation.duration * 20 - ticksElapsed) / 20).coerceAtLeast(0)
    }
}
