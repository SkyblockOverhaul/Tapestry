package net.sbo.tapestry.twitch.message

import net.sbo.tapestry.time.GameClock

/**
 * One line of the Twitch chat, ready to draw. All texts are cleaned, see [TwitchParser.clean]. An [event] is a line of Twitch itself like a
 * new sub or a raid. It has no name in front.
 * @param id The message id of Twitch. Moderators delete messages by it. Empty for lines of Tapestry itself.
 * @param color The color of the name as RGB, already light enough for a dark panel.
 * @param guest The Twitch id of the other channel when the message comes from there through a shared chat, else null.
 * @param action True for a `/me` message, which has the color of the name all over.
 */
internal class TwitchMessage(
    val id: String,
    val userId: String,
    val name: String,
    val color: Int,
    val badges: List<Badge>,
    val parts: List<TwitchPart>,
    val action: Boolean = false,
    val event: Boolean = false,
    val bot: Boolean = false,
    val guest: String? = null
) {
    val at = GameClock.now()
    var rich: List<TwitchPart>? = null
    var richRevision = 0
    val text get() = parts.joinToString("") { it.text }
    val command get() = !event && parts.firstOrNull()?.text?.startsWith("!") == true
}
