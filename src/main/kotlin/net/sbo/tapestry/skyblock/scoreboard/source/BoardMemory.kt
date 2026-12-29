package net.sbo.tapestry.skyblock.scoreboard.source

/** Values of one SkyBlock profile that Hypixel shows only in menus or in the chat. They are saved as JSON, so never rename one. */
internal class BoardMemory {
    var power: String? = null
    var accessoryPower: String? = null

    /** Like `30❁`, in the order of the menu. */
    var tunings: List<String> = emptyList()
    var arrow: String? = null
    var arrows = 0

    /** The currency of the Harvest Feast. The scoreboard does not always have it. */
    var kernels: Long? = null

    /** The XP and the RNG meter by the name of a [SlayerKind]. */
    val slayerXp = HashMap<String, Long>()
    val slayerMeter = HashMap<String, Long>()

    /** What went into the skill trees, by the first word of the currency like `Mithril`. */
    val spent = HashMap<String, Long>()
}
