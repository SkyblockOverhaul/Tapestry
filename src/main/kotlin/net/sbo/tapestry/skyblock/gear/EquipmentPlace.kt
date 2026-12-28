package net.sbo.tapestry.skyblock.gear

import net.sbo.tapestry.skyblock.area.Area

/**
 * The parts of SkyBlock with own equipment. What the player wears in one of them never shows in another.
 *
 * @property prefix The start of the keys in the saved file. Never change it.
 */
internal enum class EquipmentPlace(private val prefix: String) {
    USUAL(""),
    RIFT("rift."),
    SAFARI("safari.");

    fun key(piece: Int) = prefix + piece

    companion object {
        fun of(area: Area?) = when (area) {
            Area.RIFT -> RIFT
            Area.SAFARI -> SAFARI
            else -> USUAL
        }
    }
}
