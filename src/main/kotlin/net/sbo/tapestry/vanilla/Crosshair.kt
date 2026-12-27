package net.sbo.tapestry.vanilla

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.library.TextureLibrary
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img

/**
 * The custom crosshair. A mixin hands over only the crosshair sprite, so the vanilla rules stay: first person, spectator check, debug
 * crosshair and attack indicator.
 * It sits on the exact middle of the screen, see [ScreenCenter]. The vanilla sprite is half a GUI pixel off at most sizes.
 */
internal object Crosshair : DocumentLayer(emptyList()) {
    const val PART = "crosshair"
    private const val DEFAULT_COLOR = "#ffffffff"
    private const val DEFAULT_OUTLINE = "#000000ff"
    private const val DEFAULT_ARM = 5
    private const val DEFAULT_THICKNESS = 1

    /** Far outside of the screen. An image draws there once, because its size is only known after a draw. */
    private const val OFF_SCREEN = -10_000f

    override val parts = listOf(StylePart(PART, "Crosshair", linkedMapOf(
        StyleProp.SHAPE to "cross", StyleProp.CROSS_COLOR to DEFAULT_COLOR, StyleProp.ARM to DEFAULT_ARM.toString(),
        StyleProp.THICKNESS to DEFAULT_THICKNESS.toString(), StyleProp.CROSS_GAP to "0", StyleProp.DOT to "false",
        StyleProp.CROSS_OUTLINE to "0", StyleProp.CROSS_OUTLINE_COLOR to DEFAULT_OUTLINE,
        StyleProp.CROSS_IMAGE to "", StyleProp.SMOOTH to "false"
    )))

    override val layer get() = VanillaHud.crosshair
    override val element: HudElement? get() = null
    private var textureRevision = -1
    private var edge = 0
    val width get() = if (edge > 0) edge.toFloat() else hud?.width ?: 0f
    val height get() = if (edge > 0) edge.toFloat() else hud?.height ?: 0f
    val left get() = ScreenCenter.x - width / 2f
    val top get() = ScreenCenter.y - height / 2f

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customCrosshair = on)

    override fun switched(settings: EditorSettings) = settings.customCrosshair

    /** Draws on whole pixels around the middle of the screen. Returns false when vanilla has to draw. */
    @JvmStatic
    fun draw(ctx: GuiGraphicsExtractor): Boolean {
        if (!enabled || !Tapestry.enabled) return false
        if (!VanillaHud.inUse()) return false
        val changed = look.value(PART, StyleProp.SHAPE) == "image" && textureRevision != TextureLibrary.revision
        val fresh = build(changed) { shape() }
        val document = document()
        if (fresh) {
            textureRevision = TextureLibrary.revision
            if (edge == 0) VanillaHud.unmeasured { document.draw(ctx, OFF_SCREEN, OFF_SCREEN) }
        }
        val pose = ctx.pose()
        val scaleX = pose.m00().takeIf { it > 0f } ?: 1f
        val scaleY = pose.m11().takeIf { it > 0f } ?: 1f
        val x = pose.m20() + left * scaleX
        val y = pose.m21() + top * scaleY
        document.draw(ctx, left + (ScreenCenter.snap(x) - x) / scaleX, top + (ScreenCenter.snap(y) - y) / scaleY)
        VanillaHud.cover(ctx, left, top, width, height)
        return true
    }

    private fun number(prop: StyleProp, fallback: Int) = look.length(PART, prop) ?: fallback

    private fun color(prop: StyleProp, fallback: String) = StyleProp.rgba(look.color(PART, prop) ?: fallback)

    private fun NodeBuilder.piece(x: Int, y: Int, w: Int, h: Int, color: String?, extra: String = "") {
        div(style = "position: absolute; left: ${x}px; top: ${y}px; width: ${w}px; height: ${h}px; background-color: $color;$extra")
    }

    /** Arms reach [StyleProp.ARM] px past the [StyleProp.CROSS_GAP] around the center block. */
    private fun NodeBuilder.shape() {
        val kind = look.value(PART, StyleProp.SHAPE) ?: "cross"
        if (kind == "image") {
            edge = 0
            val name = StyleProp.image(look.source[PART], StyleProp.CROSS_IMAGE) ?: return
            div(style = "display: flex;") { img(TextureLibrary.src(name), style = look.css(PART)) }
            return
        }
        val fill = color(StyleProp.CROSS_COLOR, DEFAULT_COLOR)
        val outline = number(StyleProp.CROSS_OUTLINE, 0)
        val outlineColor = color(StyleProp.CROSS_OUTLINE_COLOR, DEFAULT_OUTLINE)
        val t = number(StyleProp.THICKNESS, DEFAULT_THICKNESS)
        val arm = if (kind == "dot") 0 else number(StyleProp.ARM, DEFAULT_ARM)
        val gap = if (kind == "cross" || kind == "t") number(StyleProp.CROSS_GAP, 0) else 0
        val dot = look.value(PART, StyleProp.DOT) == "true" || kind == "dot"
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
