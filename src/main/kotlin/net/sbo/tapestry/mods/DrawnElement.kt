package net.sbo.tapestry.mods

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.PlacedElement
import net.sbo.tapestry.skyblock.area.AreaRules
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.fabric.WeaveUIHud

/**
 * Tapestry places this element and the mod draws its content. The frame is one WeaveUI box, which exists only while the user styles it and
 * is built again only for a new size or style.
 */
internal class DrawnElement(override val spec: ModSpec, initial: HudLayout) : PlacedElement(spec.id, spec.label, initial), ModTarget {
    private val look = ElementLook(Looks.foreign)
    private var box: WeaveUIHud? = null
    private var boxWidth = 0
    private var boxHeight = 0
    private var boxRevision = -1
    private var inset = 0
    private var shows = false
    override val styleParts get() = Looks.foreign
    override val inactive get() = !shows || AreaRules.hides(id)
    override val livePreview get() = shows || spec.hasExample

    fun restyle(style: ElementStyle) {
        if (!look.update(style)) return
        inset = if (style.isEmpty()) 0 else pixels(StyleProp.PADDING, Looks.FOREIGN_PADDING) + pixels(StyleProp.BORDER_WIDTH, 0)
        if (style.isEmpty()) release()
    }

    private fun pixels(prop: StyleProp, fallback: Int) = look.length(Looks.FRAME, prop) ?: fallback

    fun release() {
        box?.unmount()
        box = null
        boxRevision = -1
    }

    override fun bounds() = if (shows) size else null

    /** Does nothing because [frame] already drew the element. */
    override fun render(ctx: GuiGraphicsExtractor, layout: HudLayout, mouseX: Double, mouseY: Double) = Unit

    /**
     * Asks the mod for its size and draws the element. Runs once per frame. The open editor also shows the example and measures an element
     * that is not visible.
     */
    fun frame(ctx: GuiGraphicsExtractor, context: HudContext, width: Int, height: Int, editor: HudEditorScreen?) {
        shows = spec.visible()
        if (editor == null && inactive) return
        resolve(context, width, height)
        if (hidden) return
        val w = spec.width()
        val h = spec.height()
        if (w <= 0 || h <= 0) {
            shows = false
            if (editor != null) measured(ModTarget.EMPTY_WIDTH.toFloat(), ModTarget.EMPTY_HEIGHT.toFloat())
            return
        }
        measured((w + 2 * inset).toFloat(), (h + 2 * inset).toFloat())
        if (editor != null && !editor.showsInFull(this) || !shows && !spec.hasExample) return
        if (look.source.isNotEmpty()) drawBox(ctx, w, h)
        val pose = ctx.pose()
        pose.pushMatrix()
        pose.translate(renderX, renderY)
        pose.scale(scale, scale)
        pose.translate(inset.toFloat(), inset.toFloat())
        if (shows) spec.draw(ctx) else spec.example(ctx)
        pose.popMatrix()
    }

    /** [width] and [height] are the size of the content without [inset]. */
    private fun drawBox(ctx: GuiGraphicsExtractor, width: Int, height: Int) {
        val moved = look.advance()
        val current = box
        val document = current ?: WeaveUIHud().also { box = it }
        if (current == null || moved || width != boxWidth || height != boxHeight || boxRevision != look.revision) {
            boxWidth = width
            boxHeight = height
            boxRevision = look.revision
            val css = look.css(Looks.FRAME)
            document.render { div(style = "width: ${width + 2 * inset}px; height: ${height + 2 * inset}px; box-sizing: border-box; $css", key = look.revision) }
        }
        document.draw(ctx, renderX, renderY, scale)
    }
}
