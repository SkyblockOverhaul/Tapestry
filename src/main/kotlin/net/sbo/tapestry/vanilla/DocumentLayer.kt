package net.sbo.tapestry.vanilla

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.element.effect.FrameEffects
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.fabric.WeaveUIHud

/** A [LayerReplacement] that draws one WeaveUI document. The document is built again only while [built] is false. */
internal abstract class DocumentLayer(private val styles: List<String> = Looks.STYLES) : LayerReplacement {
    final override var enabled = false
        private set
    private val drawn = hudElement { ctx, _ -> render(ctx) }

    /** Null in the crosshair, which draws at another place. */
    @Suppress("CanBeNonNullable")
    override val element: HudElement? get() = drawn
    protected abstract val layer: VanillaLayer
    protected val look by lazy(LazyThreadSafetyMode.NONE) { ElementLook(parts) }
    protected val effects by lazy(LazyThreadSafetyMode.NONE) { FrameEffects(look) }
    protected var hud: WeaveUIHud? = null
        private set
    protected var built = false

    protected abstract fun switched(settings: EditorSettings): Boolean

    /** Takes over the stored style. True when it changed. */
    protected open fun restyle(settings: EditorSettings) = look.update(settings.styles[layer.id].orEmpty())

    /** Runs every frame in place of the vanilla layer. */
    protected open fun render(ctx: GuiGraphicsExtractor) = Unit

    override fun configure(settings: EditorSettings) {
        enabled = switched(settings)
        if (restyle(settings)) built = false
        if (!enabled) release()
    }

    override fun release() {
        hud?.unmount()
        hud = null
        built = false
    }

    protected fun document() = hud ?: WeaveUIHud(styles).also { hud = it }

    /** Builds the document when it is not [built], its content is [stale] or a color moved. True when it did. */
    protected inline fun build(stale: Boolean, crossinline content: NodeBuilder.() -> Unit): Boolean {
        if (!look.advance() && built && !stale) return false
        built = true
        document().render { content() }
        return true
    }

    /** Draws the document in the middle of the screen, with its center [middle] pixels above the lower edge or right on the edge for null. [fresh] means it was built in this frame. */
    protected fun drawCentered(ctx: GuiGraphicsExtractor, fresh: Boolean, middle: Float?) {
        val document = document()
        if (fresh) VanillaHud.measure(ctx, document)
        val w = document.width
        val h = document.height
        val x = (ctx.guiWidth() / 2f - w / 2f).toInt().toFloat()
        val y = if (middle == null) ctx.guiHeight() - h else (ctx.guiHeight() - middle - h / 2f).toInt().toFloat()
        effects.around(ctx, x, y, w, h, 1f) { document.draw(ctx, x, y) }
        VanillaHud.cover(ctx, x, y, w, h)
    }
}
