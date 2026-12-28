package net.sbo.tapestry.spotify.player

/** The volume of one app in the mixer of the system, in percent. The volume of the whole system and of the game stays as it is. */
internal interface MusicMixer {
    /** Null while the app plays no sound or the system does not tell. */
    fun read(): Int?

    fun set(level: Int)
}
