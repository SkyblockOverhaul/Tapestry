package net.sbo.tapestry.vanilla

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.StylePart
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.skyblock.ElementLook
import net.sbo.tapestry.skyblock.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.fabric.WeaveUIHud
import kotlin.math.roundToInt

/**
 * Shared constants and helpers for the custom Experience bar and Experience level layers.
 */
internal object ExperienceStyle {
    const val XP_COLOR = "#7ae848ff"
    const val LEVEL_COLOR = "#80ff20ff"
    const val ICON = "tapestry:icons/stat/xp.svg"
    const val ICON_OUTLINED = "tapestry:icons/stat/xp-outline.svg"
    const val ICON_SHADOW = " filter: drop-shadow(1px 1px 0px rgba(0, 0, 0, 0.75));"
    val STYLES = listOf("tapestry:skyblock.css")

    fun MutableMap<StyleProp, String>.withFrameImage() = apply {
        this[StyleProp.IMAGE] = ""
        this[StyleProp.IMAGE_MODE] = "stretch"
        this[StyleProp.IMAGE_X] = StyleProp.CENTER.toString()
        this[StyleProp.IMAGE_Y] = StyleProp.CENTER.toString()
        this[StyleProp.SLICE] = StyleProp.DEFAULT_SLICE.toString()
        this[StyleProp.EDGE] = ""
        this[StyleProp.SLICE_FILL] = "true"
        this[StyleProp.SMOOTH] = "false"
    }

    fun length(look: ElementLook, part: String, prop: StyleProp) =
        look.value(part, prop)?.toIntOrNull()?.coerceIn(prop.min, prop.max)

    fun iconCss(look: ElementLook, iconPart: String, textPart: String, size: Int, defaultFontSize: Int, besideText: Boolean): String {
        val minecraft = besideText && look.value(textPart, StyleProp.FONT) == "minecraft"
        val font = if (minecraft) length(look, textPart, StyleProp.SIZE) ?: defaultFontSize else 0
        val above = (size / 2f + font / 16f).roundToInt()
        val out = StringBuilder("width: ").append(size).append("px; height: ").append(size).append("px; margin-top: -")
            .append(above).append("px; margin-bottom: ").append(above - size).append("px;")
        if (look.value(iconPart, StyleProp.SHADOW) == "true") out.append(ICON_SHADOW)
        return out.toString()
    }
}

/**
 * Custom replacement for the vanilla experience bar.
 * Supports frame styling, solid or gradient fill, custom bar textures, optional XP orb icon and percentage label.
 * Rebuilds the WeaveUI document only when the quantized progress or style changes.
 */
internal object ExperienceBar : LayerReplacement {
    private const val SCALE = 1000
    private const val DEFAULT_WIDTH = 182
    private const val DEFAULT_PADDING = 2
    private const val DEFAULT_GAP = 3
    private const val DEFAULT_HEIGHT = 5
    private const val DEFAULT_RADIUS = 2
    private const val DEFAULT_TEXT_SIZE = 7
    private const val PANEL = "#0e0e10c7"
    private const val OUTLINE = "#ffffff59"
    private const val PREVIEW_FILL = 680

    override val parts = listOf(
        StylePart(Looks.FRAME, "Frame", linkedMapOf(
            StyleProp.WIDTH to DEFAULT_WIDTH.toString(), StyleProp.FRAME_HEIGHT to "",
            StyleProp.PADDING to DEFAULT_PADDING.toString(), StyleProp.GAP to DEFAULT_GAP.toString(),
            StyleProp.RADIUS to "4", StyleProp.BACKGROUND to PANEL,
            StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE,
            StyleProp.ALIGN to "center"
        ).let { with(ExperienceStyle) { it.withFrameImage() } }),
        StylePart(Looks.BAR, "Bar", linkedMapOf(
            StyleProp.WIDTH to (DEFAULT_WIDTH - DEFAULT_PADDING * 2).toString(),
            StyleProp.HEIGHT to DEFAULT_HEIGHT.toString(), StyleProp.RADIUS to DEFAULT_RADIUS.toString(),
            StyleProp.BACKGROUND to Looks.TRACK_COLOR, StyleProp.FILL_MODE to "solid",
            StyleProp.FILL to ExperienceStyle.XP_COLOR, StyleProp.FILL_END to "",
            StyleProp.RING_WIDTH to "0", StyleProp.RING_COLOR to OUTLINE,
            StyleProp.DROP to "0", StyleProp.DROP_COLOR to "#00000099",
            StyleProp.FILL_IMAGE to "", StyleProp.TRACK_IMAGE to "", StyleProp.SMOOTH to "false"
        )),
        StylePart(Looks.NAME, "Label", linkedMapOf(
            StyleProp.XP_LABEL to "off", StyleProp.ICON_SIZE to Looks.ICON_SIZE.toString(),
            StyleProp.ICON_OUTLINE to "false", StyleProp.FONT to Looks.FONT,
            StyleProp.COLOR to ExperienceStyle.XP_COLOR, StyleProp.SIZE to DEFAULT_TEXT_SIZE.toString(),
            StyleProp.SHADOW to "false"
        ))
    )

    private val look = ElementLook(parts)
    val trackWidth get() = look.track

    override var enabled = false
        private set
    private var hud: WeaveUIHud? = null
    private var built = false
    private var lastFill = -1
    private var expectedWidth = DEFAULT_WIDTH.toFloat()
    private var expectedHeight = (DEFAULT_HEIGHT + DEFAULT_PADDING * 2).toFloat()

    /** Drawn by the experience bar layer in place of vanilla. Allocated once. */
    val element = HudElement { ctx, _ -> draw(ctx) }

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customExperienceBar = on)

    override fun configure(settings: EditorSettings) {
        enabled = settings.customExperienceBar
        if (look.update(settings.styles[VanillaHud.experienceBar.id].orEmpty())) built = false
        if (!enabled) release()
    }

    override fun release() {
        hud?.unmount()
        hud = null
        built = false
        lastFill = -1
    }

    private fun draw(ctx: GuiGraphicsExtractor) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        val inEditor = mc.gui.screen() is HudEditorScreen
        if (!inEditor && player.isSpectator) return
        val raw = (player.experienceProgress * SCALE).roundToInt().coerceIn(0, SCALE)
        val fill = if (inEditor && raw == 0 && player.experienceLevel == 0) PREVIEW_FILL else raw
        val document = hud ?: WeaveUIHud(ExperienceStyle.STYLES).also { hud = it }
        val changed = !built || fill != lastFill
        if (changed) {
            built = true
            lastFill = fill
            document.render { content(fill) }
        }
        val w = if (!changed && document.width > 0f) document.width else expectedWidth
        val h = if (!changed && document.height > 0f) document.height else expectedHeight
        val x = (ctx.guiWidth() / 2f - w / 2f).toInt().toFloat()
        val y = (ctx.guiHeight() - 29f + (5f - h) / 2f).toInt().toFloat()
        document.draw(ctx, x, y)
    }

    private fun NodeBuilder.content(fill: Int) {
        val labelMode = look.value(Looks.NAME, StyleProp.XP_LABEL) ?: "off"
        val showIcon = labelMode == "icon" || labelMode == "both"
        val showPercent = labelMode == "percent" || labelMode == "both"
        val iconSize = ExperienceStyle.length(look, Looks.NAME, StyleProp.ICON_SIZE) ?: Looks.ICON_SIZE
        val gap = ExperienceStyle.length(look, Looks.FRAME, StyleProp.GAP) ?: DEFAULT_GAP
        val padding = ExperienceStyle.length(look, Looks.FRAME, StyleProp.PADDING) ?: DEFAULT_PADDING
        val border = ExperienceStyle.length(look, Looks.FRAME, StyleProp.BORDER_WIDTH) ?: 0
        val beside = if (showIcon && !showPercent) iconSize + gap else 0
        val frameWidth = ExperienceStyle.length(look, Looks.FRAME, StyleProp.WIDTH) ?: DEFAULT_WIDTH
        val room = (padding + border) * 2 + beside
        look.track = ExperienceStyle.length(look, Looks.BAR, StyleProp.WIDTH) ?: (frameWidth - room).coerceAtLeast(StyleProp.WIDTH.min)
        val totalWidth = maxOf(frameWidth, look.track + room)
        val barHeight = ExperienceStyle.length(look, Looks.BAR, StyleProp.HEIGHT) ?: DEFAULT_HEIGHT
        expectedWidth = totalWidth.toFloat()
        expectedHeight = (barHeight + (padding + border) * 2).toFloat()
        val frameCss = "color: ${ExperienceStyle.XP_COLOR}; padding: ${padding}px; gap: ${gap}px; " +
            look.css(Looks.FRAME) + "width: ${totalWidth}px;"
        val labelCss = "color: ${ExperienceStyle.XP_COLOR}; " + look.css(Looks.NAME)
        val iconSrc = if (look.value(Looks.NAME, StyleProp.ICON_OUTLINE) == "true") ExperienceStyle.ICON_OUTLINED else ExperienceStyle.ICON
        div(className = "stat", style = frameCss, key = look.revision) {
            if (showPercent) {
                div(className = "stat-line", style = "gap: ${gap}px;") {
                    if (showIcon) {
                        img(iconSrc, className = "stat-icon", alt = "XP",
                            style = labelCss + ExperienceStyle.iconCss(look, Looks.NAME, Looks.NAME, iconSize, DEFAULT_TEXT_SIZE, true))
                    }
                    div(className = "stat-name", style = labelCss) { +("${(fill + 5) / 10}%") }
                }
                track(fill)
            } else if (showIcon) {
                div(className = "stat-line", style = "gap: ${gap}px;") {
                    img(iconSrc, className = "stat-icon", alt = "XP",
                        style = labelCss + ExperienceStyle.iconCss(look, Looks.NAME, Looks.NAME, iconSize, DEFAULT_TEXT_SIZE, false))
                    track(fill)
                }
            } else {
                track(fill)
            }
        }
    }

    private fun NodeBuilder.track(fill: Int) {
        val linked = look.value(Looks.BAR, StyleProp.WIDTH) == null
        val base = look.css(Looks.BAR) + if (StyleProp.ring(look.source[Looks.BAR]) > 0) "" else "background-color: transparent;"
        val style = if (linked) base + "width: " + look.track + "px;" else base
        val empty = StyleProp.rgba(look.color(Looks.BAR, StyleProp.BACKGROUND) ?: Looks.TRACK_COLOR) ?: "rgba(63, 65, 71, 1)"
        val fillImage = StyleProp.image(look.source[Looks.BAR], StyleProp.FILL_IMAGE)
        val emptyImage = StyleProp.image(look.source[Looks.BAR], StyleProp.TRACK_IMAGE)?.let {
            " background-image: " + StyleProp.url(it) + "; background-size: " + look.track + "px 100%; background-position: 100% 0; background-repeat: no-repeat;"
        }.orEmpty()
        div(className = "stat-track", style = style) {
            val partial = fill in 1 until SCALE
            val radius = minOf(
                ExperienceStyle.length(look, Looks.BAR, StyleProp.RADIUS) ?: DEFAULT_RADIUS,
                (ExperienceStyle.length(look, Looks.BAR, StyleProp.HEIGHT) ?: DEFAULT_HEIGHT) / 2
            )
            if (fill < SCALE) {
                val rest = look.track * (SCALE - fill) / SCALE.toFloat() + if (partial) radius else 0
                div(className = "stat-empty", style = "width: " + tenths(minOf(rest, look.track.toFloat())) + "px; background: $empty;" + emptyImage)
            }
            if (fill > 0) {
                val color = fillColor()
                val end = if (partial && radius > 0) " border-top-right-radius: ${radius}px; border-bottom-right-radius: ${radius}px;" else ""
                val image = fillImage?.let {
                    " background-image: " + StyleProp.url(it) + "; background-size: " + look.track + "px 100%; background-position: 0 0; background-repeat: no-repeat;"
                }.orEmpty()
                div(className = "stat-part", style = "width: " + percent(fill) + "; background: $color;" + end + image)
            }
        }
    }

    private fun fillColor(): String {
        val base = look.color(Looks.BAR, StyleProp.FILL) ?: ExperienceStyle.XP_COLOR
        val start = StyleProp.rgba(base) ?: ExperienceStyle.XP_COLOR
        if (look.value(Looks.BAR, StyleProp.FILL_MODE) != "gradient") return start
        val end = look.color(Looks.BAR, StyleProp.FILL_END)?.let(StyleProp::rgba)
            ?: StyleProp.argb(base)?.let { StyleProp.rgba(StyleProp.color(Looks.shade(it))) }
            ?: return start
        return "linear-gradient(90deg, $start, $end)"
    }

    private fun percent(steps: Int) = (steps / 10).toString() + "." + steps % 10 + "%"

    private fun tenths(value: Float): String {
        val steps = (value * 10f).roundToInt()
        return (steps / 10).toString() + "." + steps % 10
    }
}

/**
 * Custom replacement for the vanilla experience level number.
 * Supports custom fonts, colors, shadows, optional prefix text, frame styling and a crisp XP orb icon.
 * Rebuilds the WeaveUI document only when the level or style changes.
 */
internal object ExperienceLevel : LayerReplacement {
    private const val DEFAULT_PADDING = 2
    private const val DEFAULT_GAP = 3
    private const val DEFAULT_SIZE = 9
    private const val CLEAR_PANEL = "#0e0e1000"
    private const val OUTLINE = "#ffffff59"
    private const val PREVIEW_LEVEL = 42

    override val parts = listOf(
        StylePart(Looks.FRAME, "Frame", linkedMapOf(
            StyleProp.FRAME_HEIGHT to "", StyleProp.PADDING to DEFAULT_PADDING.toString(),
            StyleProp.GAP to DEFAULT_GAP.toString(), StyleProp.RADIUS to "4",
            StyleProp.BACKGROUND to CLEAR_PANEL, StyleProp.BORDER_WIDTH to "0",
            StyleProp.BORDER_COLOR to OUTLINE
        ).let { with(ExperienceStyle) { it.withFrameImage() } }),
        StylePart(Looks.VALUE, "Value", linkedMapOf(
            StyleProp.FONT to Looks.FONT, StyleProp.COLOR to ExperienceStyle.LEVEL_COLOR,
            StyleProp.SIZE to DEFAULT_SIZE.toString(), StyleProp.SHADOW to "true",
            StyleProp.PREFIX to ""
        )),
        StylePart(Looks.NAME, "Icon", linkedMapOf(
            StyleProp.SHOW_ICON to "true", StyleProp.ICON_SIZE to Looks.ICON_SIZE.toString(),
            StyleProp.ICON_OUTLINE to "false", StyleProp.COLOR to ExperienceStyle.LEVEL_COLOR,
            StyleProp.SHADOW to "false"
        ))
    )

    private val look = ElementLook(parts)

    override var enabled = false
        private set
    private var hud: WeaveUIHud? = null
    private var built = false
    private var lastLevel = -1
    private var expectedWidth = 28f
    private var expectedHeight = 13f

    /** Drawn by the experience level layer in place of vanilla. Allocated once. */
    val element = HudElement { ctx, _ -> draw(ctx) }

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customExperienceLevel = on)

    override fun configure(settings: EditorSettings) {
        enabled = settings.customExperienceLevel
        if (look.update(settings.styles[VanillaHud.experienceLevel.id].orEmpty())) built = false
        if (!enabled) release()
    }

    override fun release() {
        hud?.unmount()
        hud = null
        built = false
        lastLevel = -1
    }

    private fun draw(ctx: GuiGraphicsExtractor) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        val inEditor = mc.gui.screen() is HudEditorScreen
        if (!inEditor && (player.isSpectator || player.experienceLevel <= 0)) return
        val level = if (inEditor && player.experienceLevel <= 0) PREVIEW_LEVEL else player.experienceLevel
        val document = hud ?: WeaveUIHud(ExperienceStyle.STYLES).also { hud = it }
        val changed = !built || level != lastLevel
        if (changed) {
            built = true
            lastLevel = level
            document.render { content(level) }
        }
        val w = if (!changed && document.width > 0f) document.width else expectedWidth
        val h = if (!changed && document.height > 0f) document.height else expectedHeight
        val x = (ctx.guiWidth() / 2f - w / 2f).toInt().toFloat()
        val y = (ctx.guiHeight() - 35f + (9f - h) / 2f).toInt().toFloat()
        document.draw(ctx, x, y)
    }

    private fun NodeBuilder.content(level: Int) {
        val padding = ExperienceStyle.length(look, Looks.FRAME, StyleProp.PADDING) ?: DEFAULT_PADDING
        val gap = ExperienceStyle.length(look, Looks.FRAME, StyleProp.GAP) ?: DEFAULT_GAP
        val showIcon = look.value(Looks.NAME, StyleProp.SHOW_ICON) != "false"
        val iconSize = ExperienceStyle.length(look, Looks.NAME, StyleProp.ICON_SIZE) ?: Looks.ICON_SIZE
        val size = ExperienceStyle.length(look, Looks.VALUE, StyleProp.SIZE) ?: DEFAULT_SIZE
        val prefix = look.value(Looks.VALUE, StyleProp.PREFIX).orEmpty()
        val text = if (prefix.isEmpty()) level.toString() else "$prefix$level"
        expectedWidth = (text.length * size * 0.65f + (if (showIcon) iconSize + gap else 0) + padding * 2).coerceAtLeast(16f)
        expectedHeight = (size + padding * 2 + 2).toFloat()
        val frameCss = "display: flex; flex-direction: row; align-items: center; justify-content: center; " +
            "padding: ${padding}px; gap: ${gap}px; background-color: transparent; border-radius: 4px; " +
            look.css(Looks.FRAME)
        val shadow = if (look.value(Looks.VALUE, StyleProp.SHADOW) == "false") "text-shadow: none; "
        else "text-shadow: 1px 1px 0 rgba(0, 0, 0, 0.75); "
        val valueCss = "font-family: ${Looks.FONT}; font-size: ${DEFAULT_SIZE}px; color: ${ExperienceStyle.LEVEL_COLOR}; $shadow" +
            look.css(Looks.VALUE)
        val iconColor = "color: ${ExperienceStyle.LEVEL_COLOR}; " + look.css(Looks.NAME)
        val iconSrc = if (look.value(Looks.NAME, StyleProp.ICON_OUTLINE) == "true") ExperienceStyle.ICON_OUTLINED else ExperienceStyle.ICON
        div(style = frameCss, key = look.revision) {
            if (showIcon) {
                img(iconSrc, className = "stat-icon", alt = "XP",
                    style = iconColor + ExperienceStyle.iconCss(look, Looks.NAME, Looks.VALUE, iconSize, DEFAULT_SIZE, true))
            }
            div(style = valueCss) { +text }
        }
    }
}
