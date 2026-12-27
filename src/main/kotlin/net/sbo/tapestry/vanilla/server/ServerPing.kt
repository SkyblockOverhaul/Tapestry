package net.sbo.tapestry.vanilla.server

import net.minecraft.client.Minecraft
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket
import net.minecraft.util.Util

/**
 * Measures the ping like the network chart of the debug screen. The player list cannot tell it because Hypixel writes 1 for everyone.
 * Nothing is sent while no text shows the ping, also not for a hidden text or with F1.
 */
object ServerPing {
    private const val INTERVAL = 1000L
    private const val TIMEOUT = 5000L

    /** The time inside the last request. Only the answer with the same time counts, because other mods may ask too. */
    @Volatile
    private var sent = 0L

    @Volatile
    private var waiting = false

    @Volatile
    private var millis = -1L

    /** The ping in milliseconds, or null before the first answer. Asks the server again when the last answer is old. */
    internal fun read(): Long? {
        val mc = Minecraft.getInstance()
        val connection = mc.connection ?: return null
        val now = Util.getMillis()
        if (!mc.gui.hud.isHidden && now - sent >= if (waiting) TIMEOUT else INTERVAL) {
            sent = now
            waiting = true
            connection.send(ServerboundPingRequestPacket(now))
        }
        return millis.takeIf { it >= 0 }
    }

    /** Called by the mixin on the network thread, so a slow frame does not add to the ping. [time] comes from the request. */
    @JvmStatic
    fun receive(time: Long) {
        if (!waiting || time != sent) return
        millis = Util.getMillis() - time
        waiting = false
    }

    /** The old server never answers any more, so the new one is asked without the [TIMEOUT]. */
    @JvmStatic
    fun serverChanged() {
        waiting = false
    }
}
