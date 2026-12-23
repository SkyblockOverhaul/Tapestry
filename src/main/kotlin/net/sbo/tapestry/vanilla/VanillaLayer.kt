package net.sbo.tapestry.vanilla

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.minecraft.client.DeltaTracker
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.sbo.tapestry.api.Anchor
import net.sbo.tapestry.api.EditorTarget
import net.sbo.tapestry.api.HudBounds
import net.sbo.tapestry.api.HudContext
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.HudLayout
import net.sbo.tapestry.api.HudSource
import net.sbo.tapestry.api.StylePart
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.vanilla.chat.ChatLook
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.fabric.WeaveUIHud
import kotlin.math.roundToInt

/** Native elements draw once in Fabric order. Only an edited transform needs a pose push. */
internal class VanillaLayer(
    override val id: String,
    override val label: String,
    anchor: Anchor,
    x: Int,
    y: Int,
    private val width: Int,
    private val height: Int
) : HudSource, EditorTarget {
    override val editorId get() = id

    /** The custom version of this layer, if Tapestry has one. */
    var replacement: LayerReplacement? = null

    /** Only a layer with a custom version has style parts, and only while that version is on. */
    override val styleParts: List<StylePart>
        get() = replacement?.takeIf { it.enabled }?.parts.orEmpty()
    val fullScreen get() = width == 0 && height == 0
    override val displayName get() = label
    override val ownsPosition = false
    private val initial = HudLayout(anchor, x.toFloat(), y.toFloat())
    var base = initial
        private set
    var dirty = false
    private var context = HudContext.GAME
    var layout = initial
        private set
    private var screenWidth = -1
    private var screenHeight = -1
    private var originX = 0f
    private var originY = 0f
    private var targetX = 0f
    private var targetY = 0f
    var transformed = false
        private set

    fun push(ctx: GuiGraphicsExtractor) {
        val pose = ctx.pose()
        pose.pushMatrix()
        pose.translate(targetX, targetY)
        pose.scale(scale, scale)
        pose.translate(-originX, -originY)
    }

    fun localX(x: Int) = if (hidden) Int.MIN_VALUE else ((x - targetX) / scale + originX).toInt()
    fun localY(y: Int) = if (hidden) Int.MIN_VALUE else ((y - targetY) / scale + originY).toInt()
    fun screenX(x: Float) = targetX + (x - originX) * scale
    fun screenY(y: Float) = targetY + (y - originY) * scale

    private var left = Int.MAX_VALUE
    private var top = Int.MAX_VALUE
    private var right = Int.MIN_VALUE
    private var bottom = Int.MIN_VALUE
    private val size = HudBounds()
    private var placeholder: WeaveUIHud? = null
    private var placeholderWidth = 0
    private var placeholderHeight = 0
    private var measuredContext: HudContext? = null
    private var measuredWidth = 0
    private var measuredHeight = 0
    private var insetX = 0f
    private var insetY = 0f
    private var extentX = 0f
    private var extentY = 0f

    override var renderX = 0f
        private set
    override var renderY = 0f
        private set
    override var drawnWidth = 0f
        private set
    override var drawnHeight = 0f
        private set
    override val scale get() = layout.scale
    override val hidden get() = layout.hidden
    override val locked get() = layout.locked
    var visible = false
        private set

    fun load() {
        measuredContext = null
        base = Tapestry.layout(id) ?: initial
        screenWidth = -1
    }

    fun clear() {
        releasePreview()
        base = initial
        layout = initial
        dirty = false
        screenWidth = -1
    }

    fun releasePreview() {
        placeholder?.unmount()
        placeholder = null
        visible = false
        resetBounds()
    }

    private fun resetBounds() {
        left = Int.MAX_VALUE
        top = Int.MAX_VALUE
        right = Int.MIN_VALUE
        bottom = Int.MIN_VALUE
    }

    /** The mixin passes existing GUI rectangles through unchanged. Four integer comparisons per submission in the editor. */
    fun include(rect: ScreenRectangle) {
        left = minOf(left, rect.left())
        top = minOf(top, rect.top())
        right = maxOf(right, rect.right())
        bottom = maxOf(bottom, rect.bottom())
    }

    /**
     * Keeps a moved layer on the screen. A custom version has another size than vanilla, so it is only limited once it was measured.
     */
    fun resolve(next: HudContext, w: Int, h: Int) {
        if (screenWidth == w && screenHeight == h && context == next) return
        context = next
        layout = base.inContext(next)
        screenWidth = w
        screenHeight = h
        originX = initial.x(w)
        originY = initial.y(h)
        targetX = layout.x(w)
        targetY = layout.y(h)
        transformed = scale != 1f || originX != targetX || originY != targetY
        val measured = measuredContext == next && measuredWidth == w && measuredHeight == h
        if (transformed && (measured || replacement?.enabled != true)) {
            val dx = if (measured) insetX * scale else 0f
            val dy = if (measured) insetY * scale else 0f
            val spanX = if (measured) extentX * scale else width * scale
            val spanY = if (measured) extentY * scale else height * scale
            targetX = (targetX + dx).coerceIn(0f, (w - spanX).coerceAtLeast(0f)) - dx
            targetY = (targetY + dy).coerceIn(0f, (h - spanY).coerceAtLeast(0f)) - dy
        }
    }

    fun extract(original: HudElement, ctx: GuiGraphicsExtractor, delta: DeltaTracker) {
        val mc = Minecraft.getInstance()
        val screen = mc.gui.screen()
        val editor = screen as? HudEditorScreen
        if (editor == null && !VanillaHud.inSkyBlock()) {
            original.extractRenderState(ctx, delta)
            return
        }
        if (editor != null && editor.selected === this) editor.updateDrag()
        val next = when (screen) {
            is HudEditorScreen -> screen.context
            is ChatScreen -> HudContext.CHAT
            is InventoryScreen -> HudContext.INVENTORY
            else -> HudContext.GAME
        }
        resolve(next, mc.window.guiScaledWidth, mc.window.guiScaledHeight)
        if (hidden) return
        val content = when {
            editor != null && this === VanillaHud.chat && (next == HudContext.CHAT || ChatLook.enabled && editor.selected === this) -> focusedChat
            this === VanillaHud.hotbar && Hotbar.enabled -> Hotbar.element
            this === VanillaHud.experienceBar && ExperienceBar.enabled -> ExperienceBar.element
            this === VanillaHud.experienceLevel && ExperienceLevel.enabled -> ExperienceLevel.element
            this === VanillaHud.playerList && TabList.enabled -> TabList.element
            this === VanillaHud.heldItem && HeldItemName.enabled -> HeldItemName.element
            this === VanillaHud.actionBar && ActionBarText.enabled -> ActionBarText.element
            else -> original
        }
        if (editor != null) VanillaHud.measuring = this
        try {
            if (!transformed) {
                content.extractRenderState(ctx, delta)
                return
            }
            push(ctx)
            try {
                content.extractRenderState(ctx, delta)
            } finally {
                ctx.pose().popMatrix()
            }
        } finally {
            if (editor != null) VanillaHud.measuring = null
        }
    }

    fun preview(next: HudContext, w: Int, h: Int) {
        resolve(next, w, h)
        visible = right > left && bottom > top
        renderX = if (visible) left.toFloat() else targetX
        renderY = if (visible) top.toFloat() else targetY
        drawnWidth = if (visible) (right - left).toFloat() else (if (width == 0) w else width) * scale
        drawnHeight = if (visible) (bottom - top).toFloat() else (if (height == 0) h else height) * scale
        if (this === VanillaHud.crosshair) aim(w, h)
        measuredContext = if (visible) next else null
        if (visible) {
            measuredWidth = w
            measuredHeight = h
            insetX = (renderX - targetX) / scale
            insetY = (renderY - targetY) / scale
            extentX = drawnWidth / scale
            extentY = drawnHeight / scale
        }
        resetBounds()
    }

    /** The box of the crosshair without rounding and without the attack indicator, so centering it in the editor is exact. */
    private fun aim(w: Int, h: Int) {
        val own = Crosshair.enabled && Crosshair.width > 0f
        renderX = screenX(if (own) Crosshair.left else ((w - width) / 2).toFloat())
        renderY = screenY(if (own) Crosshair.top else ((h - height) / 2).toFloat())
        drawnWidth = (if (own) Crosshair.width else width.toFloat()) * scale
        drawnHeight = (if (own) Crosshair.height else height.toFloat()) * scale
    }

    /** The custom crosshair always has its own preview, so it never counts as inactive. */
    override val inactive get() = !visible && !hidden && !(Crosshair.enabled && this === VanillaHud.crosshair)

    /**
     * An inactive vanilla layer has nothing to draw. Only the selected one shows its labeled placeholder.
     * The custom tab list is closed most of the time but can always draw its entries.
     */
    override val livePreview get() = TabList.enabled && this === VanillaHud.playerList

    override fun bounds(): HudBounds? {
        if (!visible) return null
        size.width = (drawnWidth / scale).roundToInt()
        size.height = (drawnHeight / scale).roundToInt()
        return size
    }

    /**
     * Fabric already drew live content. A missing preview fills its whole box with a centered label.
     * Vanilla draws no crosshair behind a screen, so the custom crosshair draws its own preview in the box instead.
     * The WeaveUI document is cached and rebuilt only when the unscaled box size changes.
     */
    override fun render(ctx: GuiGraphicsExtractor, layout: HudLayout, mouseX: Double, mouseY: Double) {
        if (visible || hidden) return
        if (this === VanillaHud.crosshair) {
            push(ctx)
            try {
                if (Crosshair.draw(ctx)) return
            } finally {
                ctx.pose().popMatrix()
            }
        }
        val w = maxOf(1, (drawnWidth / scale).roundToInt())
        val h = maxOf(1, (drawnHeight / scale).roundToInt())
        val hud = placeholder?.takeIf { w == placeholderWidth && h == placeholderHeight } ?: WeaveUIHud(PLACEHOLDER_STYLES).also {
            placeholder?.unmount()
            placeholderWidth = w
            placeholderHeight = h
            it.render { div(className = "inactive-preview", style = "width: ${w}px; height: ${h}px;") { +label } }
            placeholder = it
        }
        hud.draw(ctx, renderX, renderY, layout.scale)
    }

    override fun snapshot() = base

    private fun change(value: HudLayout) = restore(base.replace(context, value))

    override fun restore(saved: HudLayout) {
        base = saved
        dirty = true
        val window = Minecraft.getInstance().window
        screenWidth = -1
        resolve(context, window.guiScaledWidth, window.guiScaledHeight)
    }

    override fun moveTo(x: Float, y: Float) {
        targetX += x - renderX
        targetY += y - renderY
        transformed = true
        renderX = x
        renderY = y
    }

    override fun commitPosition() = change(layout.moved(targetX, targetY, scale, screenWidth, screenHeight))

    override fun scaleTo(value: Float) {
        val factor = value / scale
        val x = renderX - (renderX - targetX) * factor
        val y = renderY - (renderY - targetY) * factor
        drawnWidth *= factor
        drawnHeight *= factor
        change(layout.moved(x, y, value, screenWidth, screenHeight))
    }
    override fun reset() = change(initial)
    override fun visibility(hidden: Boolean) = change(layout.copy(hidden = hidden))
    override fun lock(locked: Boolean) = change(layout.copy(locked = locked))

    private companion object {
        val PLACEHOLDER_STYLES = listOf("tapestry:skyblock.css")
        val focusedChat = HudElement { ctx, _ ->
            val mc = Minecraft.getInstance()
            val hud = mc.gui.hud
            ctx.nextStratum()
            hud.chat.extractRenderState(ctx, mc.font, hud.guiTicks, -1, -1, ChatComponent.DisplayMode.FOREGROUND, false)
        }
    }
}
