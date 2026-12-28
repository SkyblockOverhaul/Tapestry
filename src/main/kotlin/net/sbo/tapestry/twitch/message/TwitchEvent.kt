package net.sbo.tapestry.twitch.message

internal sealed interface TwitchEvent {
    class Said(val message: TwitchMessage) : TwitchEvent

    class Deleted(val id: String) : TwitchEvent

    /** A moderator removed everything of one user, or the whole chat without a [userId]. */
    class Cleared(val userId: String?) : TwitchEvent

    /** Something the server says about the channel or the connection. [id] is its kind, like `msg_channel_suspended`. */
    class Notice(val id: String, val text: String) : TwitchEvent

    /** The server wants its [payload] back, else it closes the connection. */
    class Ping(val payload: String) : TwitchEvent

    /** The channel exists and its messages arrive from now on. [room] is its Twitch id. */
    class Joined(val room: String) : TwitchEvent

    data object Reconnect : TwitchEvent
}
