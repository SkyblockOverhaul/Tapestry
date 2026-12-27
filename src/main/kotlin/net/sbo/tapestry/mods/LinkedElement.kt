package net.sbo.tapestry.mods

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.hud.HudBounds
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.data.SCALES

/**
 * The mod draws this element and keeps its place. Tapestry reads and writes the position of the mod and never draws,
 * so outside the editor it costs nothing. It has one place for every screen because the mod knows only one.
 */
internal class LinkedElement(override val spec: ModSpec) : ModTarget {
    override val id get() = spec.id
    override val editorId get() = spec.id
    override val label get() = spec.label
    override val displayName get() = spec.label
    override val ownsPosition get() = false
    private val size = HudBounds()
    private val start = spec.place()
    override var locked = Tapestry.layout(spec.id)?.locked == true
        private set
    override val renderX get() = spec.x()
    override val renderY get() = spec.y()
    override val scale get() = spec.scale()
    override val drawnWidth get() = (spec.width().takeIf { it > 0 } ?: ModTarget.EMPTY_WIDTH) * scale
    override val drawnHeight get() = (spec.height().takeIf { it > 0 } ?: ModTarget.EMPTY_HEIGHT) * scale
    override val hidden get() = spec.hidden()
    override val hideable get() = spec.hideable
    override val inactive get() = !spec.visible()
    override val livePreview get() = false

    override fun available(context: HudContext) = context == HudContext.GAME

    override fun bounds(): HudBounds {
        size.width = spec.width()
        size.height = spec.height()
        return size
    }

    /** The mod draws the element itself. */
    override fun render(ctx: GuiGraphicsExtractor, layout: HudLayout, mouseX: Double, mouseY: Double) = Unit

    override fun snapshot() = spec.place().copy(hidden = hidden, locked = locked)

    override fun restore(saved: HudLayout) {
        val window = Minecraft.getInstance().window
        val scale = spec.scale()
        val kept = if (saved.scale == scale.coerceIn(SCALES)) scale else saved.scale
        spec.move(saved.x(window.guiScaledWidth), saved.y(window.guiScaledHeight), kept)
        if (hideable && saved.hidden != hidden) spec.hide(saved.hidden)
        locked = saved.locked
    }

    override fun moveTo(x: Float, y: Float) {
        val window = Minecraft.getInstance().window
        spec.move(
            x.coerceIn(0f, (window.guiScaledWidth - drawnWidth).coerceAtLeast(0f)),
            y.coerceIn(0f, (window.guiScaledHeight - drawnHeight).coerceAtLeast(0f)), scale
        )
    }

    override fun commitPosition() = Unit
    override fun scaleTo(value: Float) = spec.move(renderX, renderY, value)
    override fun reset() = restore(start)
    override fun visibility(hidden: Boolean) = spec.hide(hidden)

    override fun lock(locked: Boolean) {
        this.locked = locked
    }
}
