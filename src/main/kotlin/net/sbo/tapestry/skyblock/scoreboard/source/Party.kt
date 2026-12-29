package net.sbo.tapestry.skyblock.scoreboard.source

import net.minecraft.client.Minecraft

/**
 * The members of the party, from the messages in the chat. After a start of the game nothing is known until somebody joins or the player
 * runs `/pl`.
 */
internal object Party {
    private const val NAME = """(?:\[[^]]+] )?(\w{1,16})"""

    /** @property offline True after a disconnect, until the player comes back or Hypixel removes them. */
    data class Member(val name: String, val offline: Boolean = false)

    private val joinedOther = Regex("""You have joined $NAME's? party!""")
    private val joined = Regex("""$NAME joined the party\.""")
    private val finder = Regex("""Party Finder > $NAME joined the .+""")
    private val partying = Regex("""You'll be partying with: (.+)""")
    private val gone = listOf(
        Regex("""$NAME has left the party\."""), Regex("""$NAME has been removed from the party\."""),
        Regex("""Kicked $NAME because they were offline\."""), Regex("""$NAME was removed from your party because they disconnected\.""")
    )
    private val handedOver = Regex("""The party was transferred to $NAME (?:by|because) $NAME( left)?.*""")
    private val listed = Regex("""Party (Leader|Moderators|Members): (.+)""")
    private val lost = Regex("""(?:The party leader, )?$NAME has disconnected, they have .+ to rejoin .+""", RegexOption.IGNORE_CASE)
    private val back = Regex("""(?:The party leader )?$NAME has rejoined\.""", RegexOption.IGNORE_CASE)
    private val names = Regex(NAME + """(?: \S)?(?=\s|,|$)""")
    private val disbanded = Regex("""$NAME has disbanded the party!""")
    private val over = listOf(
        "You have been kicked from the party", "You left the party.", "The party was disbanded because",
        "You are not currently in a party.", "You are not in a party."
    )

    var leader: String? = null
        private set
    private val everyone = LinkedHashMap<String, Member>()
    val members get() = everyone.values.toList()

    private fun own() = Minecraft.getInstance().user.name

    private fun put(name: String, offline: Boolean = false) {
        everyone[name] = Member(name, offline)
    }

    fun clear() {
        everyone.clear()
        leader = null
    }

    /** Takes a chat line without codes. Returns true when the party changed. [me] is the own name. */
    fun chat(line: String, me: () -> String = ::own): Boolean {
        if ("party" !in line && "Party" !in line && "rejoin" !in line) return false
        if (over.any(line::startsWith) || disbanded.matches(line)) return everyone.isNotEmpty().also { clear() }
        joinedOther.matchEntire(line)?.let {
            clear()
            leader = it.groupValues[1]
            put(it.groupValues[1])
            put(me())
            return true
        }
        (joined.matchEntire(line) ?: finder.matchEntire(line))?.let {
            if (everyone.isEmpty()) {
                leader = me()
                put(me())
            }
            put(it.groupValues[1])
            return true
        }
        partying.matchEntire(line)?.let { match ->
            names.findAll(match.groupValues[1]).forEach { put(it.groupValues[1]) }
            return true
        }
        gone.firstNotNullOfOrNull { it.matchEntire(line) }?.let {
            everyone.remove(it.groupValues[1])
            return true
        }
        handedOver.matchEntire(line)?.let {
            leader = it.groupValues[1]
            if (it.groupValues[3].isNotEmpty()) everyone.remove(it.groupValues[2])
            return true
        }
        listed.matchEntire(line)?.let {
            list(it.groupValues[1], it.groupValues[2], me)
            return true
        }
        lost.matchEntire(line)?.let {
            put(it.groupValues[1], offline = true)
            return true
        }
        back.matchEntire(line)?.let {
            put(it.groupValues[1])
            return true
        }
        return false
    }

    /** `/pl` names the leader first, so that line starts the list again. */
    private fun list(role: String, text: String, me: () -> String) {
        if (role == "Leader") clear()
        val found = names.findAll(text).map { it.groupValues[1] }.toList()
        if (role == "Leader") leader = found.firstOrNull()
        found.forEach { put(it) }
        if (everyone.isEmpty()) put(me())
    }
}
