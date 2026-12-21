package net.sbo.tapestry.vanilla

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.StylePart
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.textures.TextureLibrary
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.fabric.WeaveUIHud

/**
 * The custom crosshair. A mixin hands over only the crosshair sprite of vanilla, so the vanilla rules stay: first person only,
 * the spectator check, the debug crosshair and the attack indicator below it.
 * The pieces are one cached WeaveUI document. It is built again only when the style changes. Drawing replays its commands.
 * The center pixel of the shape sits on the center pixel of the vanilla sprite, so moving and scaling the layer work as before.
 * Like the other vanilla changes it applies inside SkyBlock and in the editor.
 */
internal object Crosshair : LayerReplacement {
    const val PART = "crosshair"

    private const val DEFAULT_COLOR = "#ffffffff"
    private const val DEFAULT_OUTLINE = "#000000ff"
    private const val DEFAULT_ARM = 5
    private const val DEFAULT_THICKNESS = 1

    override val parts = listOf(StylePart(PART, "Crosshair", linkedMapOf(
        StyleProp.SHAPE to "cross", StyleProp.CROSS_COLOR to DEFAULT_COLOR, StyleProp.ARM to DEFAULT_ARM.toString(),
        StyleProp.THICKNESS to DEFAULT_THICKNESS.toString(), StyleProp.CROSS_GAP to "0", StyleProp.DOT to "false",
        StyleProp.CROSS_OUTLINE to "0", StyleProp.CROSS_OUTLINE_COLOR to DEFAULT_OUTLINE,
        StyleProp.CROSS_IMAGE to "", StyleProp.SMOOTH to "false"
    )))

    override var enabled = false
        private set
    private var values: Map<String, String>? = null
    private var hud: WeaveUIHud? = null
    private var built = false
    private var textureRevision = -1

    /** Edge of the built shape in GUI px. Zero for an image, its size comes from the last draw. */
    private var edge = 0

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customCrosshair = on)

    override fun configure(settings: EditorSettings) {
        enabled = settings.customCrosshair
        val next = settings.styles[VanillaHud.crosshair.id]?.get(PART)
        if (next != values) {
            values = next
            built = false
        }
        if (!enabled) release()
    }

    override fun release() {
        hud?.unmount()
        hud = null
        built = false
    }

    /** Draws the custom crosshair centered on the vanilla sprite box. Returns false when vanilla draws. */
    @JvmStatic
    fun draw(ctx: GuiGraphicsExtractor, x: Int, y: Int, width: Int, height: Int): Boolean {
        if (!enabled || !Tapestry.enabled) return false
        if (Minecraft.getInstance().gui.screen() !is HudEditorScreen && !VanillaHud.inSkyBlock()) return false
        val document = hud ?: WeaveUIHud().also { hud = it }
        if (values?.get(StyleProp.SHAPE.key) == "image" && textureRevision != TextureLibrary.revision) built = false
        if (!built) {
            built = true
            textureRevision = TextureLibrary.revision
            document.render { shape(values.orEmpty()) }
        }
        val w = if (edge > 0) edge else document.width.toInt()
        val h = if (edge > 0) edge else document.height.toInt()
        val left = x + width / 2 - (w - 1) / 2
        val top = y + height / 2 - (h - 1) / 2
        document.draw(ctx, left.toFloat(), top.toFloat())
        return true
    }

    /** Width of the shape in GUI px, or 0 before an image was drawn once. */
    val width get() = if (edge > 0) edge else hud?.width?.toInt() ?: 0

    /** Height of the shape in GUI px, or 0 before an image was drawn once. */
    val height get() = if (edge > 0) edge else hud?.height?.toInt() ?: 0

    /** Draws the shape into the editor box of the layer. Vanilla shows no crosshair while a screen is open. */
    fun preview(ctx: GuiGraphicsExtractor, x: Float, y: Float, scale: Float, width: Int, height: Int): Boolean {
        if (!enabled) return false
        val pose = ctx.pose()
        pose.pushMatrix()
        pose.translate(x, y)
        pose.scale(scale, scale)
        try {
            return draw(ctx, 0, 0, width, height)
        } finally {
            pose.popMatrix()
        }
    }

    private fun number(values: Map<String, String>, prop: StyleProp, fallback: Int) =
        values[prop.key]?.toIntOrNull()?.coerceIn(prop.min, prop.max) ?: fallback

    private fun color(values: Map<String, String>, prop: StyleProp, fallback: String) =
        values[prop.key]?.let(StyleProp::rgba) ?: StyleProp.rgba(fallback)

    /** One absolute piece of the shape. */
    private fun NodeBuilder.piece(x: Int, y: Int, w: Int, h: Int, color: String?, extra: String = "") {
        div(style = "position: absolute; left: ${x}px; top: ${y}px; width: ${w}px; height: ${h}px; background-color: $color;$extra")
    }

    /**
     * Builds the pieces. Arms reach [StyleProp.ARM] px past the [StyleProp.CROSS_GAP] around the center block.
     * The center block is [StyleProp.THICKNESS] px wide. An outline draws every piece grown by its width first, then the pieces.
     */
    private fun NodeBuilder.shape(values: Map<String, String>) {
        val kind = values[StyleProp.SHAPE.key] ?: "cross"
        if (kind == "image") {
            edge = 0
            val name = StyleProp.image(values, StyleProp.CROSS_IMAGE) ?: return
            val rendering = if (values[StyleProp.SMOOTH.key] == "true") "image-rendering: smooth;" else ""
            div(style = "display: flex;") { img(TextureLibrary.src(name), style = rendering) }
            return
        }
        val fill = color(values, StyleProp.CROSS_COLOR, DEFAULT_COLOR)
        val outline = number(values, StyleProp.CROSS_OUTLINE, 0)
        val outlineColor = color(values, StyleProp.CROSS_OUTLINE_COLOR, DEFAULT_OUTLINE)
        val t = number(values, StyleProp.THICKNESS, DEFAULT_THICKNESS)
        val arm = if (kind == "dot") 0 else number(values, StyleProp.ARM, DEFAULT_ARM)
        val gap = if (kind == "cross" || kind == "t") number(values, StyleProp.CROSS_GAP, 0) else 0
        val dot = values[StyleProp.DOT.key] == "true" || kind == "dot"
        val reach = gap + arm
        val size = 2 * (reach + outline) + t
        edge = size
        val c = outline + reach
        div(style = "position: relative; width: ${size}px; height: ${size}px;") {
            if (kind == "circle") {
                val d = 2 * reach + t
                if (outline > 0) {
                    val od = d + 2 * outline
                    piece(0, 0, od, od, "transparent", " border: ${t + 2 * outline}px solid $outlineColor; border-radius: ${od}px;")
                }
                piece(outline, outline, d, d, "transparent", " border: ${t}px solid $fill; border-radius: ${d}px;")
                if (dot) {
                    if (outline > 0) piece(c - outline, c - outline, t + 2 * outline, t + 2 * outline, outlineColor)
                    piece(c, c, t, t, fill)
                }
                return@div
            }
            val rects = ArrayList<IntArray>(5)
            if (arm > 0) {
                if (gap == 0) {
                    rects += intArrayOf(c - reach, c, 2 * reach + t, t)
                    if (kind != "t") rects += intArrayOf(c, c - reach, t, reach)
                    rects += intArrayOf(c, c + t, t, reach)
                } else {
                    rects += intArrayOf(c - reach, c, arm, t)
                    rects += intArrayOf(c + t + gap, c, arm, t)
                    if (kind != "t") rects += intArrayOf(c, c - reach, t, arm)
                    rects += intArrayOf(c, c + t + gap, t, arm)
                }
            }
            if (dot && (gap > 0 || arm == 0)) rects += intArrayOf(c, c, t, t)
            if (outline > 0) for (r in rects) piece(r[0] - outline, r[1] - outline, r[2] + 2 * outline, r[3] + 2 * outline, outlineColor)
            for (r in rects) piece(r[0], r[1], r[2], r[3], fill)
        }
    }
}
