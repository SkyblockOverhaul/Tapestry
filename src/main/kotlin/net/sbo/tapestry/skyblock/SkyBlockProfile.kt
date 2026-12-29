package net.sbo.tapestry.skyblock

/**
 * The name of the active SkyBlock profile. The chat says it after every join and every switch, the player list only while its Profile widget
 * is on.
 */
internal object SkyBlockProfile {
    private val starts = listOf("You are playing on profile:", "Your profile was changed to:")
    private var account = ""

    /** The last name of the player list. It stays there for a moment after a switch and must not undo what the chat said. */
    private var listed = ""

    /** Empty while unknown. */
    var name = ""
        private set

    /** Another account forgets everything. Returns true then. */
    fun follow(own: String): Boolean {
        if (account == own) return false
        account = own
        listed = ""
        name = ""
        return true
    }

    /** Takes a chat line without codes. */
    fun chat(line: String) {
        val start = starts.firstOrNull(line::startsWith) ?: return
        letters(line.substring(start.length)).ifEmpty { null }?.let { name = it }
    }

    /** @param value What stands behind the label in the player list. */
    fun tab(value: String) {
        val next = letters(value)
        if (next.isEmpty() || next == listed) return
        listed = next
        name = next
    }

    private fun letters(text: String) = text.trim().takeWhile(Char::isLetter)
}
