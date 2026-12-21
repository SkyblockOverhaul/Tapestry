package net.sbo.tapestry.skyblock

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.EditorTarget
import net.sbo.tapestry.api.HudBounds
import net.sbo.tapestry.api.HudContext
import net.sbo.tapestry.api.HudLayout
import net.sbo.tapestry.api.HudSource
import net.sbo.tapestry.api.StylePart
import net.sbo.tapestry.api.Tapestry
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.fabric.WeaveUIHud
import kotlin.math.roundToInt

/** A persistent editor target with a lazily mounted WeaveUI document. Content changes on updates only. */
internal class SkyBlockElement(
    override val id: String,
    override val label: String,
    private val initial: HudLayout,
    private val parts: List<StylePart> = emptyList()
) : EditorTarget, HudSource {
    val look = ElementLook(parts)

    /** A part the element does not use right now, like the bar while Health shows hearts. Its tab is left out. */
    var hiddenPart: String? = null
        set(value) {
            if (field == value) return
            field = value
            shownParts = if (value == null) parts else parts.filter { it.key != value }
        }
    private var shownParts = parts
    override val styleParts get() = shownParts
    override val editorId get() = id
    override val displayName get() = label
    override val ownsPosition = true
    private var hud: WeaveUIHud? = null
    private val size = HudBounds()
    private var base = initial
    private var layout = initial
    private var context = HudContext.GAME
    private var width = -1
    private var height = -1
    var dirty = false
        private set
    var present = false
        private set
    override var renderX = 0f
        private set
    override var renderY = 0f
        private set
    override val scale get() = layout.scale
    override val hidden get() = layout.hidden
    override val locked get() = layout.locked
    override val drawnWidth get() = size.width * scale
    override val drawnHeight get() = size.height * scale
    override val editorBox: Element?
        get() {
            val wrapper = hud?.root?.document?.body?.children?.firstOrNull() as? Element
            return wrapper?.children?.singleOrNull() as? Element
        }

    fun load() {
        base = Tapestry.layout(id) ?: initial
        width = -1
        dirty = false
        Tapestry.register(this)
    }

    fun clear() {
        present = false
        hud?.unmount()
        hud = null
        size.width = 0
        size.height = 0
    }

    fun update(content: NodeBuilder.() -> Unit) {
        val document = hud ?: WeaveUIHud(STYLES).also { hud = it }
        document.render(content)
        present = true
    }

    fun resolve(next: HudContext, w: Int, h: Int) {
        if (width == w && height == h && context == next) return
        context = next
        width = w
        height = h
        layout = base.inContext(next)
        moveTo(layout.x(w), layout.y(h))
    }

    fun draw(ctx: GuiGraphicsExtractor) {
        if (!present || hidden) return
        val document = hud ?: return
        document.draw(ctx, renderX, renderY, scale)
        val w = document.width.roundToInt()
        val h = document.height.roundToInt()
        if (size.width != w || size.height != h) {
            size.width = w
            size.height = h
            moveTo(renderX, renderY)
        }
    }

    override fun bounds() = if (present) size else null
    override fun render(ctx: GuiGraphicsExtractor, layout: HudLayout, mouseX: Double, mouseY: Double) = draw(ctx)
    override fun snapshot() = base

    override fun restore(saved: HudLayout) {
        base = saved
        dirty = true
        width = -1
        val window = Minecraft.getInstance().window
        resolve(context, window.guiScaledWidth, window.guiScaledHeight)
    }

    fun saved() {
        dirty = false
    }

    private fun change(value: HudLayout) = restore(base.replace(context, value))

    override fun moveTo(x: Float, y: Float) {
        renderX = x.coerceIn(0f, (width - drawnWidth).coerceAtLeast(0f))
        renderY = y.coerceIn(0f, (height - drawnHeight).coerceAtLeast(0f))
    }

    override fun commitPosition() = change(layout.moved(renderX, renderY, scale, width, height))
    override fun scaleTo(value: Float) = change(layout.moved(renderX, renderY, value, width, height))
    override fun visibility(hidden: Boolean) = change(layout.copy(hidden = hidden))
    override fun lock(locked: Boolean) = change(layout.copy(locked = locked))
    override fun reset() = change(initial)

    private companion object {
        val STYLES = listOf("tapestry:skyblock.css")
    }
}
