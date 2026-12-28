package net.sbo.tapestry.element

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.minecraft.client.DeltaTracker
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.element.free.FreeLayers
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.mods.DrawnElement
import net.sbo.tapestry.mods.ModHud
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.spotify.SpotifyHud
import net.sbo.tapestry.twitch.frame.TwitchFrame
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.VanillaLayer
import net.sbo.tapestry.vanilla.hudElement
import org.joml.Matrix3x2f

/**
 * Draws the HUD in the order of the layers the user chose. Minecraft fixes when each of its parts draws, so with any layer besides 0 every
 * part only gets in line and all of them draw sorted once the last one is there. Without one everything draws at once and a frame only
 * compares a few numbers. The screen effects always stay at the very bottom.
 */
internal object HudOrder {
    val RANGE = -9..9

    /** One part in line. [original] is only there for a part of Minecraft. The objects are used again in the next frame. */
    private class Entry {
        var piece: HudPiece? = null
        var original: HudElement? = null
        var delta: DeltaTracker? = null
        val pose = Matrix3x2f()
        val layer get() = piece?.layer ?: 0
    }

    private val entries = ArrayList<Entry>()
    private var count = 0
    private var waiting = false

    /** Another mod stops the player list, and the line would never be drawn. */
    private var broken = false

    /** True from the moment the line was drawn until the next frame. What usually draws after it was part of it. */
    var drawn = false
        private set

    fun install() = HudElementRegistry.attachElementAfter(VanillaHudElements.PLAYER_LIST, Identifier.parse("tapestry:layers"), hudElement { ctx, _ -> draw(ctx) })

    /** Starts a frame, before anything else of the HUD. */
    fun begin() {
        if (waiting && !broken) {
            broken = true
            logger.warn("Another mod stops the player list of Minecraft. Tapestry draws without layers from now on.")
        }
        count = 0
        drawn = false
        waiting = !broken && Tapestry.enabled && VanillaHud.inUse() && used()
    }

    private fun used() = VanillaHud.layers.layered() || SkyBlockHud.board?.layer ?: 0 != 0 || SkyBlockHud.layered() ||
        TwitchFrame.element?.layer ?: 0 != 0 || SpotifyHud.element?.layer ?: 0 != 0 || FreeLayers.layered() || ModHud.elements.layered()

    fun show(ctx: GuiGraphicsExtractor, element: PlacedElement) {
        if (waiting) line(ctx, element) else paint(ctx, element)
    }

    fun show(ctx: GuiGraphicsExtractor, layer: VanillaLayer, original: HudElement, delta: DeltaTracker) {
        if (!waiting || layer === VanillaHud.effects) return layer.extract(original, ctx, delta)
        val entry = line(ctx, layer)
        entry.original = original
        entry.delta = delta
    }

    private fun line(ctx: GuiGraphicsExtractor, piece: HudPiece): Entry {
        if (count == entries.size) entries += Entry()
        val entry = entries[count++]
        entry.piece = piece
        entry.pose.set(ctx.pose())
        return entry
    }

    private fun paint(ctx: GuiGraphicsExtractor, element: PlacedElement) = when (element) {
        is WeaveUIElement -> element.draw(ctx)
        is DrawnElement -> ModHud.frame(ctx, element)
        else -> Unit
    }

    private fun draw(ctx: GuiGraphicsExtractor) {
        if (!waiting) return
        ModHud.draw(ctx)
        FreeLayers.drawTexts(ctx)
        waiting = false
        drawn = true
        sort()
        val pose = ctx.pose()
        var last = Int.MIN_VALUE
        for (i in 0 until count) {
            val entry = entries[i]
            val piece = entry.piece ?: continue
            if (piece.layer != last) ctx.nextStratum()
            last = piece.layer
            pose.pushMatrix()
            try {
                pose.set(entry.pose)
                val original = entry.original
                val delta = entry.delta
                if (piece is PlacedElement) paint(ctx, piece)
                else if (piece is VanillaLayer && original != null && delta != null) piece.extract(original, ctx, delta)
            } finally {
                pose.popMatrix()
                entry.piece = null
                entry.original = null
                entry.delta = null
            }
        }
        ctx.nextStratum()
        count = 0
        ModHud.dropBroken()
    }

    /** Sorts in place and keeps the order within a layer. The line is short and almost sorted. */
    private fun sort() {
        for (i in 1 until count) {
            val entry = entries[i]
            var at = i
            while (at > 0 && entry.layer < entries[at - 1].layer) {
                entries[at] = entries[at - 1]
                at--
            }
            entries[at] = entry
        }
    }
}

/** True when an element of the list is on another layer than the usual one. */
internal fun List<*>.layered(): Boolean {
    for (i in indices) if ((this[i] as? HudPiece)?.layer ?: 0 != 0) return true
    return false
}
