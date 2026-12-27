package net.sbo.tapestry.api.hud

import net.minecraft.client.gui.GuiGraphicsExtractor

/**
 * A HUD element with a stored layout. A host registers one per overlay with [net.sbo.tapestry.api.Tapestry.register] while it activates.
 * Mods without a host use a [net.sbo.tapestry.api.plugin.TapestryPlugin] instead.
 */
interface HudSource {
    /** The key of the layout, `namespace:name`. It has to be unique and must never change. Templates tell the mods apart by the namespace. */
    val id: String

    val displayName: String

    /** True when the place comes only from the layout of Tapestry, false when Minecraft or another mod decides where the element starts. */
    val ownsPosition: Boolean

    /** The unscaled size right now, or null while there is nothing to show. The object is reused, so do not keep it. */
    fun bounds(): HudBounds?

    /** Tapestry only calls it for its own elements. A host draws its sources in its own HUD pass. The mouse is in GUI pixels. */
    fun render(ctx: GuiGraphicsExtractor, layout: HudLayout, mouseX: Double, mouseY: Double)
}
