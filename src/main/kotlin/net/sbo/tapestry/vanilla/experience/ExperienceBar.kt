package net.sbo.tapestry.vanilla.experience

import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.ServerIcons.tinted
import net.sbo.tapestry.skyblock.statbars.Reading
import net.sbo.tapestry.skyblock.statbars.StatTrack
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.vanilla.DocumentLayer
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div

/** The custom experience bar. The document is built again only when the experience reaches another step or the style changes. */
internal object ExperienceBar : DocumentLayer() {
    private const val SCALE = 1000
    private const val DEFAULT_WIDTH = 182
    private const val DEFAULT_PADDING = 2
    private const val DEFAULT_GAP = 3
    private const val DEFAULT_HEIGHT = 5
    private const val DEFAULT_TEXT_SIZE = 7
    private const val PREVIEW_FILL = 680

    override val parts = listOf(
        Looks.frame(
            StyleProp.WIDTH to DEFAULT_WIDTH.toString(), StyleProp.FRAME_HEIGHT to "",
            StyleProp.PADDING to DEFAULT_PADDING.toString(), StyleProp.GAP to DEFAULT_GAP.toString(), align = "center"
        ),
        Looks.bar(DEFAULT_WIDTH - DEFAULT_PADDING * 2, ExperienceStyle.XP_COLOR),
        StylePart(Looks.NAME, "Label", linkedMapOf(
            StyleProp.XP_LABEL to "off", StyleProp.ICON_SIZE to Looks.ICON_SIZE.toString(),
            StyleProp.TEXT_ALIGN to "center", StyleProp.ICON_OUTLINE to "false", StyleProp.FONT to Looks.FONT,
            StyleProp.COLOR to ExperienceStyle.XP_COLOR, StyleProp.SIZE to DEFAULT_TEXT_SIZE.toString(),
            StyleProp.SHADOW to "false"
        ))
    )

    val trackWidth get() = look.track

    private var lastFill = -1

    override val layer get() = VanillaHud.experienceBar

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customExperienceBar = on)

    override fun switched(settings: EditorSettings) = settings.customExperienceBar

    override fun release() {
        super.release()
        lastFill = -1
    }

    override fun render(ctx: GuiGraphicsExtractor) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        val inEditor = mc.gui.screen() is HudEditorScreen
        if (!inEditor && player.isSpectator) return
        val raw = (player.experienceProgress * SCALE).roundToInt().coerceIn(0, SCALE)
        val fill = if (inEditor && raw == 0 && player.experienceLevel == 0) PREVIEW_FILL else raw
        val fresh = build(fill != lastFill) { content(fill) }
        lastFill = fill
        drawCentered(ctx, fresh, 26.5f)
    }

    /**
     * The icon alone stands beside the bar. A percentage goes above it. Without an own width the bar takes the room the frame leaves.
     * @param fill Filled steps out of [SCALE].
     */
    private fun NodeBuilder.content(fill: Int) {
        val labelMode = look.value(Looks.NAME, StyleProp.XP_LABEL) ?: "off"
        val showIcon = labelMode == "icon" || labelMode == "both"
        val showPercent = labelMode == "percent" || labelMode == "both"
        val iconSize = look.length(Looks.NAME, StyleProp.ICON_SIZE) ?: Looks.ICON_SIZE
        val gap = look.length(Looks.FRAME, StyleProp.GAP) ?: DEFAULT_GAP
        val padding = look.length(Looks.FRAME, StyleProp.PADDING) ?: DEFAULT_PADDING
        val border = look.length(Looks.FRAME, StyleProp.BORDER_WIDTH) ?: 0
        val beside = if (showIcon && !showPercent) iconSize + gap else 0
        val frameWidth = look.length(Looks.FRAME, StyleProp.WIDTH) ?: DEFAULT_WIDTH
        val room = (padding + border) * 2 + beside
        look.track = look.length(Looks.BAR, StyleProp.WIDTH) ?: (frameWidth - room).coerceAtLeast(StyleProp.WIDTH.min)
        val totalWidth = maxOf(frameWidth, look.track + room)
        val barHeight = look.length(Looks.BAR, StyleProp.HEIGHT) ?: DEFAULT_HEIGHT
        expectedWidth = totalWidth.toFloat()
        expectedHeight = (barHeight + (padding + border) * 2).toFloat()
        val frameCss = "color: ${ExperienceStyle.XP_COLOR}; padding: ${padding}px; gap: ${gap}px; " +
            look.css(Looks.FRAME) + "width: ${totalWidth}px;"
        val labelCss = "color: ${ExperienceStyle.XP_COLOR}; " + look.css(Looks.NAME)
        div(className = "stat", style = frameCss, key = look.revision) {
            if (showIcon || showPercent) div(className = "stat-line", style = "gap: ${gap}px;") {
                if (showIcon) with(ExperienceStyle) { icon(look, XP_COLOR, Looks.NAME.takeIf { showPercent }, DEFAULT_TEXT_SIZE) }
                if (showPercent) div(className = "stat-name", style = labelCss) { tinted("${(fill + 5) / 10}%", look.value(Looks.NAME, StyleProp.COLOR)) }
                else track(fill)
            }
            if (showPercent || !showIcon) track(fill)
        }
    }

    private fun NodeBuilder.track(fill: Int) =
        with(StatTrack) { track(null, Reading("", fill.toFloat(), SCALE.toFloat()), ExperienceStyle.XP_COLOR, look) }
}
