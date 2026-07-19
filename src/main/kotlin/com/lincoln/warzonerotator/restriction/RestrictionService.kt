package com.lincoln.warzonerotator.restriction

import com.lincoln.warzonerotator.config.Rotation
import org.bukkit.Material

class RestrictionService(private val activeRotation: () -> Rotation) {
    fun isDisabled(
        material: Material,
        bypass: Boolean,
        inside: Boolean,
        targetInside: Boolean = false,
    ): Boolean = (inside || targetInside) && !bypass && material in activeRotation().disabledMaterials

    fun canPlaceCobweb(
        bypass: Boolean,
        inside: Boolean,
    ): Boolean = !inside || bypass || activeRotation().cobwebsAllowed
}
