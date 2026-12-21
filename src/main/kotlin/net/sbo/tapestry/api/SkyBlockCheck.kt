package net.sbo.tapestry.api

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.Objective

/**
 * Automatic SkyBlock detection without a host. The Hypixel location event decides when Hypixel sent one.
 * Elsewhere the sidebar title decides, since SkyBlock shows SKYBLOCK there.
 * The title is read once per tick and only when the objective or its title changed.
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

    private fun read(mc: Minecraft) {
        val next = mc.level?.scoreboard?.getDisplayObjective(DisplaySlot.SIDEBAR)
        val name = next?.displayName
        if (next === objective && name === title) return
        objective = next
        title = name
        inSkyBlock = name != null && name.string.contains("SKYBLOCK")
    }
}
