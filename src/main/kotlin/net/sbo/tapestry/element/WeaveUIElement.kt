package net.sbo.tapestry.element

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.currentEditor
import net.sbo.tapestry.element.effect.FrameEffects
import net.sbo.tapestry.skyblock.ServerIcons
import net.sbo.tapestry.skyblock.ServerIcons.serverText
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.IconStyle
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.fabric.WeaveUIHud

/** An element drawn by a WeaveUI document. The document is built only when the content changes. */
internal class WeaveUIElement(
    id: String,
    label: String,
    initial: HudLayout,
    private val parts: List<StylePart> = emptyList()
) : PlacedElement(id, label, initial) {
    val look = ElementLook(parts)
    private val effects = FrameEffects(look)

    /** A part the element does not use right now, like the bar while Health shows hearts. Its tab is left out. */
    var hiddenPart: String? = null
        set(value) {
            if (field == value) return
            field = value
            shownParts = if (value == null) parts else parts.filter { it.key != value }
        }
    private var shownParts = parts
    override val styleParts get() = shownParts
    private var hud: WeaveUIHud? = null

    /** The revision of the style [follow] saw last. */
    private var styled = -1

    /** True from a build until the new size is known. */
    private var fresh = false

    var present = false
        private set

    override val editorBox: Element?
        get() {
            val wrapper = hud?.root?.document?.body?.children?.firstOrNull() as? Element
            return wrapper?.children?.singleOrNull() as? Element
        }

    fun clear() {
        present = false
        hud?.unmount()
        hud = null
        forgetSize()
    }

    /** Takes the element off the HUD for good. Its place is lost when nobody saved it before. */
    fun remove() {
        Tapestry.unregister(this)
        clear()
    }

    /** Shows lines of server text, with the icons of the server where the font has none. */
    fun lines(lines: List<String>, frame: String = look.css(Looks.FRAME)) {
        val css = look.css(Looks.TEXT)
        val color = look.value(Looks.TEXT, StyleProp.COLOR)
        val smooth = ServerIcons.smooth(null, look.value(Looks.TEXT, StyleProp.FONT))
        val shadow = IconStyle.shades(look.value(Looks.TEXT, StyleProp.SHADOW))
        update {
            div(className = "extra tab-widget", style = frame, key = look.revision) {
                for (line in lines) div(style = css) { serverText(line, smooth, shadow, color) }
            }
        }
    }

    /** Builds the document. This is the expensive step, so call it only after a change. [editorBox] needs a single outer box. */
    fun update(content: NodeBuilder.() -> Unit) {
        val document = hud ?: WeaveUIHud(Looks.STYLES).also { hud = it }
        document.render(content)
        fresh = true
        present = true
    }

    /** Draws and measures the document. Runs once per frame after [resolve]. A new document is measured first, so it never shows at the place of the old size. */
    fun draw(ctx: GuiGraphicsExtractor) {
        if (!present || hidden) return
        val document = hud ?: return
        catchUp()
        if (inactive) {
            val editor = currentEditor ?: return
            if (!editor.showsInFull(this)) return measure(ctx, document)
        }
        if (fresh) {
            fresh = false
            VanillaHud.measure(ctx, document, scale)
            measured(document.width, document.height)
        }
        effects.around(ctx, renderX, renderY, document, scale) { document.draw(ctx, renderX, renderY, scale) }
        measured(document.width, document.height)
    }

    /** The first style belongs to the stored place. Every later one comes from the editor. */
    private fun follow() {
        val editing = styled >= 0 && currentEditor != null
        styled = look.revision
        keep(look.value(Looks.FRAME, StyleProp.GROW_X), look.value(Looks.FRAME, StyleProp.GROW_Y), editing)
    }

    override fun catchUp() {
        if (styled != look.revision) follow()
    }

    /** The new place belongs to the newest style, so the sides that stay have to be known before. */
    override fun restore(saved: HudLayout) {
        catchUp()
        super.restore(saved)
    }

    /** Lays the content out without showing it, so the outline of an inactive element has the right size. */
    private fun measure(ctx: GuiGraphicsExtractor, document: WeaveUIHud) {
        ctx.enableScissor(0, 0, 0, 0)
        document.draw(ctx, renderX, renderY, scale)
        ctx.disableScissor()
        measured(document.width, document.height)
    }

    override fun bounds() = if (present) size else null
    override fun render(ctx: GuiGraphicsExtractor, layout: HudLayout, mouseX: Double, mouseY: Double) = draw(ctx)
}
