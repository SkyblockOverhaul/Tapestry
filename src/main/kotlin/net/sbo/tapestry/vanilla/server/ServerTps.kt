package net.sbo.tapestry.vanilla.server

import net.minecraft.client.Minecraft

/** The ticks per second of the server the player is on. It only listens to the time packets, so it never sends anything. */
object ServerTps {
    private val rate = TickRate()
    private var shown = -1
    private var text: String? = null

    /** One decimal like `19.8`, or null in the first seconds on a server. A new text is only made when the value changed. */
    internal fun read(): String? {
        val tenths = rate.tenths(System.nanoTime())
        if (tenths != shown) {
            shown = tenths
            text = if (tenths < 0) null else "${tenths / 10}.${tenths % 10}"
        }
        return text
    }

    /**
     * Takes a time packet. Minecraft handles every packet twice, first on the network thread and then in the game. Only the first one counts
     * because it is not delayed by a slow frame.
     */
    @JvmStatic
    fun receive(gameTime: Long) {
        if (!Minecraft.getInstance().isSameThread) rate.add(gameTime, System.nanoTime())
    }

    @JvmStatic
    fun reset() = rate.reset()
}
