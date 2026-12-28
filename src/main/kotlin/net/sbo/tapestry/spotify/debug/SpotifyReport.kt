package net.sbo.tapestry.spotify.debug

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.spotify.SpotifyHud
import net.sbo.tapestry.spotify.SpotifyLink
import net.sbo.tapestry.spotify.player.SpotifyAction

/** The text of `/tapestry debug spotify`. It names the song and the system but not the user. */
internal object SpotifyReport {
    const val FILE = "spotify-debug.txt"
    const val VOLUME = "Set volume"

    /** Starts to record, or ends the record and puts the report into the clipboard and into a file. Returns what to tell the user. */
    fun toggle(): String {
        if (!SpotifyDebug.on) {
            SpotifyDebug.start()
            SpotifyLink.stop()
            return "Spotify debug is on. Play a song, use the buttons, the keys and the volume, and let the next song start. " +
                "Then run /tapestry debug spotify again."
        }
        val text = clean(text(SpotifyDebug.finish()), System.getProperty("user.home"), System.getProperty("user.name"))
        Minecraft.getInstance().keyboardHandler.clipboard = text
        try {
            TapestryFiles.replace(TapestryFiles.config(FILE)) { Files.writeString(it, text) }
        } catch (error: IOException) {
            logger.warn("Cannot save the Spotify report", error)
            return "Spotify report copied."
        }
        return "Spotify report copied. It is also in config/tapestry/$FILE. It contains the songs you played."
    }

    private fun text(record: SpotifyDebug.Record) = buildString {
        fun line(name: String, value: Any?) {
            append(name).append(": ").append(value ?: "-").append('\n')
        }
        append("Tapestry Spotify report\n\n")
        line("Tapestry", version("tapestry"))
        line("Minecraft", version("minecraft"))
        line("System", listOf("os.name", "os.version", "os.arch").joinToString(" ") { System.getProperty(it) })
        line("Java", System.getProperty("java.vm.version"))
        if ("linux" in System.getProperty("os.name").lowercase()) linux(::line)
        append("\nNow\n")
        line("Status", SpotifyHud.status)
        line("Song", SpotifyLink.playback)
        line("Volume", SpotifyLink.volume)
        line("Element", SpotifyHud.describe())
        append("\nTried\n")
        for (name in SpotifyAction.entries.map { it.title } + VOLUME) line(name, record.tried[name] ?: "not tried")
        append("\nLog\n")
        record.lines.forEach { append(it).append('\n') }
    }

    private fun linux(line: (String, Any?) -> Unit) {
        line("Distribution", try {
            Files.readAllLines(Path.of("/etc/os-release")).firstOrNull { it.startsWith("PRETTY_NAME=") }?.substringAfter('=')?.trim('"')
        } catch (_: IOException) {
            null
        })
        for (name in listOf("XDG_CURRENT_DESKTOP", "XDG_SESSION_TYPE", "DBUS_SESSION_BUS_ADDRESS", "XDG_RUNTIME_DIR")) line(name, System.getenv(name))
        line("Sandbox", if (Files.exists(Path.of("/.flatpak-info"))) "Flatpak" else if (System.getenv("SNAP") != null) "Snap" else "none")
    }

    private fun version(mod: String) = FabricLoader.getInstance().getModContainer(mod).map { it.metadata.version.friendlyString }.orElse("?")

    /** Error messages can hold paths, so the name of the user goes out everywhere. A very short name could be part of any word. */
    fun clean(text: String, home: String, user: String): String {
        val open = if (home.length > 1) text.replace(home, "~") else text
        return if (user.length < 3) open else open.split(user).joinToString("<user>")
    }
}
