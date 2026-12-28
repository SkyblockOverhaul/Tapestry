package net.sbo.tapestry.vanilla

import kotlin.math.roundToInt
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.minecraft.client.DeltaTracker
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudBounds
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.hud.HudSource
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.element.HudPiece
import net.sbo.tapestry.skyblock.area.AreaRules
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.vanilla.chat.ChatLook
import org.joml.Matrix3x2fc

/**
 * One layer of the Minecraft HUD, like the hotbar or the chat, that the user can move, scale and hide.
 * The game calls [extract] every frame. In the editor [preview] follows and turns what was drawn into the box of the element.
 * @param id The Fabric id of the layer. The layout is stored under it.
 * @param x Distance of the left edge to [anchor] in GUI pixels, as vanilla draws it.
 * @param width Usual width, used until the layer was measured. A [width] and [height] of 0 cover the whole screen.
 */
internal class VanillaLayer(
    override val id: String,
    override val label: String,
    anchor: Anchor,
    x: Int,
    y: Int,
    private val width: Int,
    private val height: Int
) : HudSource, EditorTarget, HudPiece {
    override val editorId get() = id
    override val displayName get() = label
    override val ownsPosition = false
    val fullScreen get() = width == 0 && height == 0
    var replacement: LayerReplacement? = null

    override val styleParts: List<StylePart>
        get() = replacement?.takeIf { it.enabled }?.parts.orEmpty()

    private val initial = HudLayout(anchor, x.toFloat(), y.toFloat())

    var base = initial
        private set

    var dirty = false
    private var context = HudContext.GAME

    var layout = initial
        private set
    override val scale get() = layout.scale
    override val hidden get() = layout.hidden
    override val locked get() = layout.locked
    override val layer get() = base.layer
    private var screenWidth = -1
    private var screenHeight = -1
    private var originX = 0f
    private var originY = 0f
    private var targetX = 0f
    private var targetY = 0f

    var transformed = false
        private set

    private val drawn = DrawnBox()
    private val placeholder = LayerPlaceholder(label)
    private val size = HudBounds()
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
        placeholder.release()
        visible = false
        drawn.reset()
    }

    fun push(ctx: GuiGraphicsExtractor) {
        val pose = ctx.pose()
        pose.pushMatrix()
        pose.translate(targetX, targetY)
        pose.scale(scale, scale)
        pose.translate(-originX, -originY)
    }

    /** Turns a mouse position into the one vanilla expects for its unmoved layer. [Int.MIN_VALUE] while hidden, so nothing is hit. */
    fun localX(x: Int) = if (hidden) Int.MIN_VALUE else ((x - targetX) / scale + originX).toInt()

    fun localY(y: Int) = if (hidden) Int.MIN_VALUE else ((y - targetY) / scale + originY).toInt()

    fun screenX(x: Float) = targetX + (x - originX) * scale

    fun screenY(y: Float) = targetY + (y - originY) * scale

    fun exact(rect: ScreenRectangle, pose: Matrix3x2fc) = drawn.exact(rect, pose)

    fun include(rect: ScreenRectangle) = drawn.include(rect)

    /**
     * Runs every frame and returns at once when neither the context nor the screen size changed. Keeps a moved layer on the screen.
     * A custom version has another size than vanilla, so it is only limited once it was measured.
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

    /** Draws the layer at its place every frame. Outside SkyBlock and the editor it only passes on to vanilla. */
    fun extract(original: HudElement, ctx: GuiGraphicsExtractor, delta: DeltaTracker) {
        val mc = Minecraft.getInstance()
        val screen = mc.gui.screen()
        val editor = screen as? HudEditorScreen
        if (editor == null && !VanillaHud.inSkyBlock()) {
            original.extract(ctx, delta)
            return
        }
        if (editor != null && editor.selected === this) editor.updateDrag()
        val next = HudContext.of(screen)
        resolve(next, mc.window.guiScaledWidth, mc.window.guiScaledHeight)
        if (hidden || AreaRules.hides(id) && editor?.showsInFull(this) != true) return
        val content = when {
            editor != null && this === VanillaHud.chat && (next == HudContext.CHAT || ChatLook.enabled && editor.selected === this) -> focusedChat
            else -> replacement?.takeIf { it.enabled }?.element ?: original
        }
        if (editor != null) VanillaHud.measuring = this
        try {
            if (!transformed) {
                content.extract(ctx, delta)
                return
            }
            push(ctx)
            try {
                content.extract(ctx, delta)
            } finally {
                ctx.pose().popMatrix()
            }
        } finally {
            if (editor != null) VanillaHud.measuring = null
        }
    }

    /** Takes over the box of what [extract] just drew, so the editor can frame it. A layer that drew nothing gets its usual size. */
    fun preview(next: HudContext, w: Int, h: Int) {
        resolve(next, w, h)
        visible = drawn.filled
        renderX = if (visible) drawn.left else targetX
        renderY = if (visible) drawn.top else targetY
        drawnWidth = if (visible) drawn.right - drawn.left else (if (width == 0) w else width) * scale
        drawnHeight = if (visible) drawn.bottom - drawn.top else (if (height == 0) h else height) * scale
        if (this === VanillaHud.crosshair) aim(w, h)
        if (this === VanillaHud.hotbar && visible && !Hotbar.enabled) slots(w, h)
        measuredContext = if (visible) next else null
        if (visible) {
            measuredWidth = w
            measuredHeight = h
            insetX = (renderX - targetX) / scale
            insetY = (renderY - targetY) / scale
            extentX = drawnWidth / scale
            extentY = drawnHeight / scale
        }
        drawn.reset()
    }

    /** The box of the crosshair without rounding and without the attack indicator, so centering it in the editor is exact. */
    private fun aim(w: Int, h: Int) {
        val own = Crosshair.enabled && Crosshair.width > 0f
        renderX = screenX(if (own) Crosshair.left else ((w - width) / 2).toFloat())
        renderY = screenY(if (own) Crosshair.top else ((h - height) / 2).toFloat())
        drawnWidth = (if (own) Crosshair.width else width.toFloat()) * scale
        drawnHeight = (if (own) Crosshair.height else height.toFloat()) * scale
    }

    /**
     * The frame of the selected slot sticks out by a pixel on the left or on the right, so the measured box and its middle would change with
     * the selected slot.
     */
    private fun slots(w: Int, h: Int) {
        renderX = screenX((w / 2 - width / 2).toFloat())
        renderY = screenY((h - height).toFloat())
        drawnWidth = width * scale
        drawnHeight = height * scale
    }

    override val inactive get() = AreaRules.hides(id) || !visible && !hidden && !(Crosshair.enabled && this === VanillaHud.crosshair)
    override val livePreview get() = TabList.enabled && this === VanillaHud.playerList

    override fun bounds(): HudBounds? {
        if (!visible) return null
        size.width = (drawnWidth / scale).roundToInt()
        size.height = (drawnHeight / scale).roundToInt()
        return size
    }

    /** Fabric already drew live content. Vanilla draws no crosshair behind a screen, so the custom one draws its own preview here. */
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
        placeholder.draw(ctx, renderX, renderY, w, h, layout.scale)
    }

    override fun snapshot() = base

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

    override fun commitPosition() = place(targetX, targetY, scale)

    /** The anchor follows the box the user sees. [x] and [y] can lie beside it, because vanilla draws some layers with a margin. */
    private fun place(x: Float, y: Float, scale: Float) {
        val anchor = if (fullScreen) Anchor.nearest(x, y, screenWidth, screenHeight)
        else Anchor.around(renderX, renderY, drawnWidth, drawnHeight, screenWidth, screenHeight)
        change(layout.moved(anchor, x, y, scale, screenWidth, screenHeight))
    }

    override fun scaleTo(value: Float) {
        val factor = value / scale
        val x = renderX - (renderX - targetX) * factor
        val y = renderY - (renderY - targetY) * factor
        drawnWidth *= factor
        drawnHeight *= factor
        place(x, y, value)
    }

    override fun reset() = change(initial)
    override fun layerTo(value: Int) = restore(base.copy(layer = value))
    override fun visibility(hidden: Boolean) = change(layout.copy(hidden = hidden))
    override fun lock(locked: Boolean) = change(layout.copy(locked = locked))

    private fun change(value: HudLayout) = restore(base.replace(context, value))

    private companion object {
        val focusedChat = hudElement { ctx, _ ->
            val mc = Minecraft.getInstance()
            val hud = mc.gui.hud
            ctx.nextStratum()
            //#if MC >= 26.4
            //$$ ctx.extractWithoutMouse { hud.chat.extractRenderState(ctx, mc.font, hud.guiTicks, ChatComponent.DisplayMode.FOREGROUND, false) }
            //#else
            hud.chat.extractRenderState(ctx, mc.font, hud.guiTicks, -1, -1, ChatComponent.DisplayMode.FOREGROUND, false)
            //#endif
        }
    }
}
