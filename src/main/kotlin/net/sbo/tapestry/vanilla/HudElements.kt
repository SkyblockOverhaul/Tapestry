package net.sbo.tapestry.vanilla

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.minecraft.client.DeltaTracker
import net.minecraft.client.gui.GuiGraphicsExtractor

internal inline fun hudElement(crossinline draw: (GuiGraphicsExtractor, DeltaTracker) -> Unit) =
    //#if MC >= 26.4
    //$$ HudElement { ctx -> draw(ctx, ctx.deltaTracker()) }
    //#else
    HudElement { ctx, delta -> draw(ctx, delta) }
    //#endif

@Suppress("UNUSED_PARAMETER")
internal fun HudElement.extract(ctx: GuiGraphicsExtractor, delta: DeltaTracker) {
    //#if MC >= 26.4
    //$$ extractRenderState(ctx)
    //#else
    extractRenderState(ctx, delta)
    //#endif
}
