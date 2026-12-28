package net.sbo.tapestry.twitch.message

import net.sbo.tapestry.twitch.emote.TwitchEmotes

/**
 * A piece of a message.
 * @param emote The key of the emote for [TwitchEmotes], or null for plain text.
 * @param over True for an emote that lies on top of the one before it.
 */
internal data class TwitchPart(val text: String, val emote: String? = null, val over: Boolean = false)
