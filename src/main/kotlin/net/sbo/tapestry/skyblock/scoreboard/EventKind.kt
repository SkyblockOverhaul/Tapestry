package net.sbo.tapestry.skyblock.scoreboard

/**
 * The kinds of event lines, in their default order. The names are stored in the layout.
 *
 * @param starts How a line of this kind can start, without its icon. The case does not matter.
 * @property follow How many lines below a [heads] line belong to it, whatever they say.
 * @param heads Starts of a line that has more lines below it.
 * @param pattern For lines that need more than their start.
 */
internal enum class EventKind(
    val title: String,
    private val starts: List<String> = emptyList(),
    private val heads: List<String> = emptyList(),
    val follow: Int = 0,
    private val pattern: Regex? = null
) {
    DUNGEONS("Dungeons", listOf("Keys:", "Time Elapsed:", "Cleared:", "Dungeon Cleared:", "Solo", "No Alive Dragons"),
        pattern = Regex("""\[[A-Z]] \w{2,16} .+|- (?:Healthy|Reinforced|Laser|Chaos)\b.*|- .+ Dragon [\d,.].*""")),
    KUUDRA("Kuudra", listOf("Kuudra", "Instance Shutdown In:", "Wave:", "Tokens:", "Submerges In:")),
    DOJO("Dojo", listOf("Challenge:", "Difficulty:", "Points:", "Time: ")),
    DAMAGE("Dragon fight", listOf("Protector HP:", "Dragon HP:", "Your Damage:", "Dragon")),
    MAGMA_BOSS("Magma Boss", listOf("Magma Boss", "Boss:", "Boss Health:", "Damage Soaked:", "Kill the Magmas:", "The boss is "),
        pattern = Regex("""▎+|[\d.]+[kM]?/10M.?""")),
    ESSENCE("Essence", pattern = Regex(""".*\bEssence: [\d,.]+""")),
    BROODMOTHER("Broodmother", listOf("Broodmother")),
    TRAPPER("Trapper", listOf("Pelts:"), listOf("Tracker Mob Location:"), 1),
    GARDEN("Garden", listOf("Pasting:", "Barn Pasting:", "Cleanup:")),
    FLIGHT_DURATION("Flight duration", listOf("Flight Duration:")),
    REDSTONE("Redstone", listOf("Redstone:")),
    JACOBS_CONTEST("Jacob's Contest", heads = listOf("Jacob's Contest", "Jacobs Contest"), follow = 3),
    JACOB_MEDALS("Jacob medals", pattern = Regex("""(?:GOLD|SILVER|BRONZE) medals: .*""")),
    FORAGING("Foraging", listOf("Forest Whispers", "Whispers:", "HOTF:", "Captured Mobs:"), listOf("Agatha's Contest", "Miria's Contest"), 2),
    MINING("Mining", listOf(
        "Event:", "Zone:", "Find tickets on the", "ground and bring them", "to the raffle box", "Tickets:", "Pool:", "Give Tasty Mithril", "Remaining:",
        "Your Tasty Mithril:", "Nearby Players:", "Kill goblins!", "Your kills:", "Not started", "Event Bonus:", "Fossil Dust:", "Mining Fiesta",
        "Mithril", "Gemstone", "Glacite"
    )),
    WINTER("Winter", listOf("Jerry's Workshop", "Season of Jerry", "Wave ", "Magma Cubes Left:", "Your Total Damage", "Your Cube Damage", "Next Wave:", "Wave 1", "Event Start:")),
    CARNIVAL("Carnival", listOf(
        "Carnival", "Catch a Fish", "Fruit Digging", "Zombie Shootout", "Fruits:", "Score:", "Catch Streak:", "Accuracy:", "Kills:"
    )),
    RIFT("Rift", listOf(
        "Effigies:", "Hot Dog Contest", "Eaten:", "Time spent sitting", "with Ävaeìkx:", "Clues:", "First Up", "Find and talk with Barry", "Talk with Barry",
        "Protestors handled:", "TIME SLICED!", "Big damage in:"
    )),
    DARK_AUCTION("Dark Auction", listOf("Dark Auction", "Starting in:", "Time Left:"), listOf("Current Item:"), 1),
    SPOOKY("Spooky Festival", listOf("Spooky Festival", "Your Candy:")),
    NEW_YEAR("New Year", listOf("New Year")),
    ANNIVERSARY("Anniversary", pattern = Regex("""\d+(?:st|nd|rd|th) Anniversary.*""")),
    VOTING("Election", listOf("Election"), pattern = Regex("""Year \d+ Votes|[|▎]{5,}.*""")),
    QUEUE("Queue", listOf("Queued:", "Tier:", "Position: #", "Waiting on party leader!")),
    SERVER_RESTART("Server restart", listOf("Server closing")),
    OTHER("Other events", listOf(
        "Next Event", "Traveling Zoo", "Hoppity", "Fishing Festival", "Mythological", "Cult of the Fallen Star", "Mayor", "Crimson", "Auto-closing in:"
    )),
    ACTIVE_TABLIST("Active event of the tab list"),
    STARTING_SOON_TABLIST("Next event of the tab list");

    private fun heads(line: String) = heads.any { line.startsWith(it, true) }

    private fun fits(line: String) = heads(line) || starts.any { line.startsWith(it, true) } || pattern?.matches(line) == true

    companion object {
        /** The two kinds that come from the player list. */
        val listed = setOf(ACTIVE_TABLIST, STARTING_SOON_TABLIST)

        /** The kind of one line, or null for a line of no event. An icon in front does not count. */
        fun of(line: String): EventKind? {
            val text = line.dropWhile { !it.isLetterOrDigit() && it != '[' && it != '-' && it != '|' && it != '▎' }
            return entries.firstOrNull { it.fits(text) }
        }

        /** How many lines below this one belong to the same event. */
        fun following(line: String): Int = entries.firstOrNull { it.heads(line.trim()) }?.follow ?: 0

        fun ordered(keys: List<String>) = (keys.mapNotNull { key -> entries.find { it.name == key } } + entries).distinct()
    }
}
