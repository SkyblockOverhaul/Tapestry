package net.sbo.tapestry.twitch.message

/** The badges the frame draws, in the order Twitch shows them. [key] is the name Twitch uses and the name of the icon file. */
internal enum class Badge(val key: String, val title: String, val color: String) {
    BROADCASTER("broadcaster", "Streamer", "#ff6464"),
    MODERATOR("moderator", "Moderator", "#3ecf74"),
    VIP("vip", "VIP", "#f07ad8"),
    SUBSCRIBER("subscriber", "Subscriber", "#b48cff");

    val icon = "tapestry:icons/twitch/$key.svg"
}
