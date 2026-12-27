package net.sbo.tapestry.vanilla.experience

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.ServerIcons.tinted
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.vanilla.DocumentLayer
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div

/** The custom experience level. The document is built again only when the level or the style changes. */
internal object ExperienceLevel : DocumentLayer() {
    private const val DEFAULT_PADDING = 2
    private const val DEFAULT_GAP = 3
    private const val DEFAULT_SIZE = 9
    private const val PREVIEW_LEVEL = 42

    override val parts = listOf(
        Looks.frame(
            StyleProp.FRAME_HEIGHT to "", StyleProp.PADDING to DEFAULT_PADDING.toString(), StyleProp.GAP to DEFAULT_GAP.toString(),
            background = Looks.CLEAR_PANEL
        ),
        StylePart(Looks.VALUE, "Value", linkedMapOf(
            StyleProp.FONT to Looks.FONT, StyleProp.COLOR to ExperienceStyle.LEVEL_COLOR,
            StyleProp.SIZE to DEFAULT_SIZE.toString(), StyleProp.SHADOW to "true",
            StyleProp.PREFIX to ""
        )),
        StylePart(Looks.NAME, "Icon", linkedMapOf(
            StyleProp.SHOW_ICON to "true", StyleProp.ICON_SIZE to Looks.ICON_SIZE.toString(),
            StyleProp.TEXT_ALIGN to "center", StyleProp.ICON_OUTLINE to "false", StyleProp.COLOR to ExperienceStyle.LEVEL_COLOR,
            StyleProp.SHADOW to "false"
        ))
    )

    private var lastLevel = -1
    override val layer get() = VanillaHud.experienceLevel

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customExperienceLevel = on)

    override fun switched(settings: EditorSettings) = settings.customExperienceLevel

    override fun release() {
        super.release()
        lastLevel = -1
    }

    override fun render(ctx: GuiGraphicsExtractor) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        val inEditor = mc.gui.screen() is HudEditorScreen
        if (!inEditor && (player.isSpectator || player.experienceLevel <= 0)) return
        val level = if (inEditor && player.experienceLevel <= 0) PREVIEW_LEVEL else player.experienceLevel
        val fresh = build(level != lastLevel) { content(level) }
        lastLevel = level
        drawCentered(ctx, fresh, 30.5f)
    }

    private fun NodeBuilder.content(level: Int) {
        val padding = look.length(Looks.FRAME, StyleProp.PADDING) ?: DEFAULT_PADDING
        val gap = look.length(Looks.FRAME, StyleProp.GAP) ?: DEFAULT_GAP
        val showIcon = look.value(Looks.NAME, StyleProp.SHOW_ICON) != "false"
        val iconSize = look.length(Looks.NAME, StyleProp.ICON_SIZE) ?: Looks.ICON_SIZE
        val size = look.length(Looks.VALUE, StyleProp.SIZE) ?: DEFAULT_SIZE
        val prefix = look.value(Looks.VALUE, StyleProp.PREFIX).orEmpty()
        val text = "$prefix$level"
        expectedWidth = (text.length * size * 0.65f + (if (showIcon) iconSize + gap else 0) + padding * 2).coerceAtLeast(16f)
        expectedHeight = (size + padding * 2 + 2).toFloat()
        val frameCss = "display: flex; flex-direction: row; align-items: center; justify-content: center; " +
            "padding: ${padding}px; gap: ${gap}px; background-color: transparent; border-radius: 4px; " +
            look.css(Looks.FRAME)
        val shadow = StyleProp.SHADOW.css(look.value(Looks.VALUE, StyleProp.SHADOW) ?: "true")
        val valueCss = "font-family: ${Looks.FONT}; font-size: ${DEFAULT_SIZE}px; color: ${ExperienceStyle.LEVEL_COLOR}; $shadow " +
            look.css(Looks.VALUE)
        div(style = frameCss, key = look.revision) {
            if (showIcon) with(ExperienceStyle) { icon(look, LEVEL_COLOR, Looks.VALUE, DEFAULT_SIZE) }
            div(style = valueCss) { tinted(text, look.value(Looks.VALUE, StyleProp.COLOR)) }
        }
    }
}
