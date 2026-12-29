package net.sbo.tapestry.element

import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudBounds
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.hud.HudSource
import net.sbo.tapestry.skyblock.area.AreaRules

/**
 * The place of one element that Tapestry draws. Subclasses report their size with [measured] and draw at [renderX] and [renderY].
 * Positions and drawn sizes are in GUI pixels.
 */
internal abstract class PlacedElement(
    final override val id: String,
    private val title: String,
    private val initial: HudLayout
) : EditorTarget, HudSource, HudPiece {
    /** The name the user gave it, or null. */
    var alias: String? = null
    final override val label get() = alias ?: title
    final override val editorId get() = id
    final override val displayName get() = label
    final override val ownsPosition get() = true

    protected val size = HudBounds()

    /** The size of the content without rounding. A rounded one would put the middle of the element next to the center line. */
    private var exactWidth = 0f
    private var exactHeight = 0f
    private var base = initial
    private var layout = initial
    private var context = HudContext.GAME
    private var width = -1
    private var height = -1

    /** The unscaled size the stored position belongs to. An older save has none, then the first measured size counts. */
    private var placedWidth = 0f
    private var placedHeight = 0f

    /** True between a move and its commit, so a new size never pulls the element from the mouse. */
    private var moving = false

    var dirty = false
        private set
    final override var renderX = 0f
        private set
    final override var renderY = 0f
        private set
    final override val scale get() = layout.scale
    final override val hidden get() = layout.hidden
    final override val locked get() = layout.locked
    final override val layer get() = base.layer

    /** True outside SkyBlock for an element that only shows there. The editor then treats it like one of another area. */
    var offstage = false
    override val inactive get() = offstage || AreaRules.hides(id)
    final override val drawnWidth get() = exactWidth * scale
    final override val drawnHeight get() = exactHeight * scale

    /** Reads the stored layout and registers the element. Call it once after creating it. */
    fun load() {
        base = Tapestry.layout(id) ?: initial
        width = -1
        dirty = false
        Tapestry.register(this)
    }

    protected fun forgetSize() {
        size.width = 0
        size.height = 0
        exactWidth = 0f
        exactHeight = 0f
    }

    /** Finds the place for a context and a screen size in GUI pixels. Call it every frame before drawing. Without a change it only compares. */
    fun resolve(next: HudContext, w: Int, h: Int) {
        if (width == w && height == h && context == next) return
        context = next
        width = w
        height = h
        layout = base.inContext(next)
        placedWidth = if (layout.width > 0f) layout.width else exactWidth
        placedHeight = if (layout.height > 0f) layout.height else exactHeight
        moving = false
        settle()
    }

    /** The sides the user chose to stay in place, see [Growth]. */
    private var keptX: String? = null
    private var keptY: String? = null

    /** A change in the editor starts from where the element is now, so it never jumps. */
    protected fun keep(x: String?, y: String?, editing: Boolean) {
        if (x == keptX && y == keptY) return
        val convert = editing && !moving && width > 0 && exactWidth > 0f
        if (convert) base = Growth.rebase(base, exactWidth, exactHeight, width, height, keptX, keptY)
        keptX = x
        keptY = y
        if (!convert) return
        dirty = true
        val screen = width
        width = -1
        resolve(context, screen, height)
    }

    val growsLeft get() = !moving && Growth.toLeft(layout.x(width), placedWidth * scale, width, keptX)

    private fun settle() = put(
        Growth.left(layout.x(width), placedWidth * scale, drawnWidth, width, keptX),
        Growth.top(layout.y(height), placedHeight * scale, drawnHeight, height, keptY)
    )

    /** Takes over the size at scale 1 and lets the element grow. Runs every frame and without a change only compares two numbers. */
    protected fun measured(w: Float, h: Float) {
        if (exactWidth == w && exactHeight == h) return
        exactWidth = w
        exactHeight = h
        size.width = w.roundToInt()
        size.height = h.roundToInt()
        if (placedWidth <= 0f) placedWidth = w
        if (placedHeight <= 0f) placedHeight = h
        if (moving) put(renderX, renderY) else settle()
    }

    /** Takes over a style the element has not drawn with yet. Everything that reads the place to store it runs this first. */
    protected open fun catchUp() = Unit

    override fun snapshot(): HudLayout {
        catchUp()
        return base
    }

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
        moving = true
        put(x, y)
    }

    private fun put(x: Float, y: Float) {
        renderX = x.coerceIn(0f, (width - drawnWidth).coerceAtLeast(0f))
        renderY = y.coerceIn(0f, (height - drawnHeight).coerceAtLeast(0f))
    }

    private fun placed(scale: Float): HudLayout {
        val anchor = Anchor.around(renderX, renderY, exactWidth * scale, exactHeight * scale, width, height)
        return layout.moved(anchor, renderX, renderY, scale, width, height).copy(width = exactWidth, height = exactHeight)
    }

    override fun commitPosition() {
        catchUp()
        change(placed(scale))
    }

    override fun scaleTo(value: Float) {
        catchUp()
        change(placed(value))
    }

    override fun visibility(hidden: Boolean) {
        catchUp()
        change(layout.copy(hidden = hidden))
    }

    override fun lock(locked: Boolean) {
        catchUp()
        change(layout.copy(locked = locked))
    }

    override fun reset() {
        catchUp()
        change(initial)
    }

    override fun layerTo(value: Int) {
        catchUp()
        restore(base.copy(layer = value))
    }
}
