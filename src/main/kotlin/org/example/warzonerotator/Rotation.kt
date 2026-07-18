package org.example.warzonerotator

import org.bukkit.Material

data class Rotation(
    val displayName: String,
    val duration: Int,
    val disabledMaterials: Set<Material>,
    val message: String
)
