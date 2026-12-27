package net.sbo.tapestry.skyblock.tablist

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.weaveui.fabric.WeaveUIHud

/** Shrinks the tab list when it does not fit the screen and keeps the result until the list or the screen changes. */
internal class TabFit {
    private data class Room(val width: Int, val height: Int, val pixels: Int, val scale: Float)

    private var fitted: Room? = null
    private var fit = 1f

    var width = 0f
        private set

    var height = 0f
        private set

    fun reset() {
        fitted = null
    }

    /**
     * Returns the factor the list has to shrink by. Text gets a little wider or narrower with its drawn size, so the list is laid out
     * far off screen at the final size once and keeps that result. Asking again every frame would let it jump between two sizes.
     */
    fun measure(document: WeaveUIHud, ctx: GuiGraphicsExtractor, scale: Float): Float {
        val room = Room(ctx.guiWidth(), ctx.guiHeight(), Minecraft.getInstance().window.guiScale, scale)
        if (fitted == room) return fit
        fitted = room
        fit = 1f
        repeat(FIT_PASSES) {
            VanillaHud.unmeasured { document.draw(ctx, -OFF_SCREEN, -OFF_SCREEN, fit * scale) }
            width = document.width
            height = document.height
            if (width <= 0f || height <= 0f) return fit
            val next = minOf(1f, (room.width - MARGIN) / (width * scale), (room.height - TOP - MARGIN) / (height * scale)).coerceAtLeast(MIN_FIT)
            if (next >= fit) return fit
            fit = next
        }
        return fit
    }

    companion object {
        const val TOP = 10f
        private const val MARGIN = 8f
        private const val MIN_FIT = 0.3f

        /** A new size changes the text width again, so it is measured a few times. */
        private const val FIT_PASSES = 3
        private const val OFF_SCREEN = 10_000f
    }
}
