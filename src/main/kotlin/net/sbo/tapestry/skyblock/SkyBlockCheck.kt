package net.sbo.tapestry.skyblock

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.Objective
import net.sbo.tapestry.skyblock.scoreboard.LineFormat

/**
 * SkyBlock detection without a host. The Hypixel location event decides when there is one.
 * Elsewhere the sidebar title does, because SkyBlock shows SKYBLOCK there.
 */
internal object SkyBlockCheck {
    private var inSkyBlock = false
    private var objective: Objective? = null
    private var title: Component? = null

    fun install() {
        HypixelLocation.install()
        ClientTickEvents.END_CLIENT_TICK.register(::read)
    }

    fun current() = HypixelLocation.skyBlock ?: inSkyBlock

    /** Runs every tick, so it reads the text only when the objective or its title is another object. */
    private fun read(mc: Minecraft) {
        val next = mc.level?.scoreboard?.getDisplayObjective(DisplaySlot.SIDEBAR)
        val name = next?.displayName
        if (next === objective && name === title) return
        objective = next
        title = name
        inSkyBlock = name != null && "SKYBLOCK" in LineFormat.stripFormatting(name.string)
    }
}
