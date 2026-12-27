package net.sbo.tapestry.skyblock.area

/**
 * The areas of SkyBlock an element can be tied to, instances first. The layout stores the enum names, so never rename one.
 *
 * @property tabName The name behind `Area:` or `Dungeon:` in the player list.
 * @property instance True for an own server of one party, like a dungeon run.
 * @property modes The names Hypixel sends in its location packet.
 */
internal enum class Area(val title: String, val tabName: String, val instance: Boolean, vararg val modes: String) {
    DUNGEONS("Dungeons", "Catacombs", true, "dungeon"),
    KUUDRA("Kuudra", "Kuudra", true, "instanced", "kuudra"),
    MINESHAFT("Mineshaft", "Mineshaft", true, "mineshaft"),
    SAFARI("Critter Safari", "Critter Safari", true, "safari"),
    HUB("Hub", "Hub", false, "hub"),
    DUNGEON_HUB("Dungeon Hub", "Dungeon Hub", false, "dungeon_hub"),
    PRIVATE_ISLAND("Private Island", "Private Island", false, "dynamic"),
    GARDEN("Garden", "Garden", false, "garden"),
    FARMING_ISLANDS("Farming Islands", "The Farming Islands", false, "farming_1"),
    PARK("The Park", "The Park", false, "foraging_1"),
    GALATEA("Galatea", "Galatea", false, "foraging_2"),
    TORRHUS_CANYON("Torrhus Canyon", "Torrhus Canyon", false, "foraging_3"),
    GOLD_MINE("Gold Mine", "Gold Mine", false, "mining_1"),
    DEEP_CAVERNS("Deep Caverns", "Deep Caverns", false, "mining_2"),
    DWARVEN_MINES("Dwarven Mines", "Dwarven Mines", false, "mining_3"),
    CRYSTAL_HOLLOWS("Crystal Hollows", "Crystal Hollows", false, "crystal_hollows"),
    SPIDERS_DEN("Spider's Den", "Spider's Den", false, "combat_1"),
    THE_END("The End", "The End", false, "combat_3"),
    CRIMSON_ISLE("Crimson Isle", "Crimson Isle", false, "crimson_isle"),
    RIFT("The Rift", "The Rift", false, "rift"),
    BACKWATER_BAYOU("Backwater Bayou", "Backwater Bayou", false, "fishing_1"),
    LOTUS_ATOLL("Lotus Atoll", "Lotus Atoll", false, "lotus_atoll"),
    JERRYS_WORKSHOP("Jerry's Workshop", "Jerry's Workshop", false, "winter"),
    DARK_AUCTION("Dark Auction", "Dark Auction", false, "dark_auction");

    companion object {
        private val byMode = entries.flatMap { area -> area.modes.map { it to area } }.toMap()

        fun ofMode(mode: String): Area? = byMode[mode.lowercase()]

        /** Takes one line of the player list without formatting codes, like `Area: Crystal Hollows` or `Dungeon: Catacombs`. */
        fun ofTabLine(line: String): Area? {
            val text = line.trim()
            val name = when {
                text.startsWith("Area:") -> text.substring(5).trim()
                text.startsWith("Dungeon:") -> return DUNGEONS
                else -> return null
            }
            return entries.firstOrNull { it.tabName.equals(name, ignoreCase = true) || it.title.equals(name, ignoreCase = true) }
        }
    }
}
