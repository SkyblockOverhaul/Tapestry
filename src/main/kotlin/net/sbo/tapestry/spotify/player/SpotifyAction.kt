package net.sbo.tapestry.spotify.player

/** Everything a key can do. The [key] is part of the stored keybind, so it must never change. */
internal enum class SpotifyAction(val key: String, val title: String) {
    TOGGLE("toggle", "Play or pause"),
    NEXT("next", "Next song"),
    PREVIOUS("previous", "Previous song"),
    FORWARD("forward", "Forward 10 seconds"),
    BACK("back", "Back 10 seconds"),
    SHUFFLE("shuffle", "Shuffle"),
    REPEAT("repeat", "Repeat"),
    LOUDER("louder", "Volume up"),
    QUIETER("quieter", "Volume down"),
    MUTE("mute", "Mute");

    val changesVolume get() = this == LOUDER || this == QUIETER || this == MUTE
}
