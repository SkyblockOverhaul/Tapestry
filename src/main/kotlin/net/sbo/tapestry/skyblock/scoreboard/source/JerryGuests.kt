package net.sbo.tapestry.skyblock.scoreboard.source

import net.sbo.tapestry.skyblock.Election

/**
 * While Jerry is mayor another mayor rules with him and changes every 6 hours. The API does not name that one, only the calendar menu does. The six of a
 * term come again in the same order, so each one has to be seen once. The values are saved as JSON, so never rename one.
 */
internal class JerryGuests {
    /** The start of the term [seen] belongs to. */
    var term = 0L

    /** The perks the calendar listed, by the place of the mayor in the order. */
    val seen = HashMap<String, List<String>>()

    private fun place(now: Long) = ((now - SkyBlockTime.mayorSince(now)) / TURN % PLACES).toString()

    /** @param lore The lines of the item for Jerry without codes. True when something new was in it. */
    fun read(lore: List<String>, now: Long): Boolean {
        val start = lore.indexOfFirst { it.trim() == HEAD }
        if (start < 0) return false
        val perks = lore.subList(start + 1, lore.size).map { it.trim() }.filter { it in owners }
        if (perks.isEmpty()) return false
        val current = SkyBlockTime.mayorSince(now)
        if (term != current) {
            term = current
            seen.clear()
        }
        return seen.put(place(now), perks) != perks
    }

    /** Null while nobody opened the calendar during the turn of this mayor. */
    fun current(now: Long): Election.Person? {
        if (term != SkyBlockTime.mayorSince(now)) return null
        val perks = seen[place(now)] ?: return null
        return owners[perks.firstOrNull()]?.let { name -> Election.Person(name, perks.map { Election.Perk(it, "") }) }
    }

    /** The real milliseconds until the next one. */
    fun left(now: Long) = TURN - (now - SkyBlockTime.mayorSince(now)) % TURN

    companion object {
        const val MENU = "Calendar and Events"
        const val ITEM = "Mayor Jerry"
        private const val HEAD = "Perkpocalypse Perks:"
        private const val PLACES = 6
        private const val TURN = 18 * SkyBlockTime.DAY

        private val owners = mapOf(
            "Aatrox" to listOf("SLASHED Pricing", "Slayer XP Buff", "Pathfinder"),
            "Cole" to listOf("Prospection", "Mining XP Buff", "Mining Fiesta", "Molten Forge"),
            "Diana" to listOf("Huntress' Intuition", "Mythological Ritual", "Pet XP Buff", "Frenzied Growth", "Sharing is Caring"),
            "Diaz" to listOf("Shopping Spree", "Volume Trading", "Stock Exchange", "Long Term Investment"),
            "Finnegan" to listOf("Grand Feast", "GOATed", "Blooming Business", "Pest Eradicator"),
            "Foxy" to listOf("Sweet Benevolence", "A Time for Giving", "Chivalrous Carnival", "Extra Event"),
            "Marina" to listOf("Fishing XP Buff", "Luck of the Sea 2.0", "Fishing Festival", "Double Trouble"),
            "Paul" to listOf("Marauder", "EZPZ", "Benediction")
        ).flatMap { (mayor, perks) -> perks.map { it to mayor } }.toMap()
    }
}
