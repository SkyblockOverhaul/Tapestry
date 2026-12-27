package net.sbo.tapestry.mods

import java.util.function.BooleanSupplier
import java.util.function.Consumer
import java.util.function.DoubleSupplier
import java.util.function.IntSupplier
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.plugin.TapestryElement
import net.sbo.tapestry.api.plugin.TapestryMove
import net.sbo.tapestry.data.SCALES
import net.sbo.tapestry.io.logger

/** What a mod said about one element. Every call into the mod is guarded, so an error only drops this element. */
internal class ModSpec(val mod: ModSource, name: String, val label: String) : TapestryElement {
    val id = mod.id + ":" + name
    private var width: IntSupplier? = null
    private var height: IntSupplier? = null
    private var x: DoubleSupplier? = null
    private var y: DoubleSupplier? = null
    private var scale: DoubleSupplier? = null
    private var move: TapestryMove? = null
    private var hidden: BooleanSupplier? = null
    private var hide: Consumer<Boolean>? = null
    private var draw: Consumer<GuiGraphicsExtractor>? = null
    private var example: Consumer<GuiGraphicsExtractor>? = null
    private var managed: Consumer<Boolean>? = null
    private var visible: BooleanSupplier? = null

    var broken = false
        private set

    val linked get() = move != null
    val hideable get() = hide != null
    val hasExample get() = example != null
    val hasStart get() = x != null

    override fun size(width: IntSupplier, height: IntSupplier) = apply {
        this.width = width
        this.height = height
    }

    override fun position(x: DoubleSupplier, y: DoubleSupplier, scale: DoubleSupplier, move: TapestryMove) = apply {
        start(x, y, scale)
        this.move = move
    }

    override fun hideable(hidden: BooleanSupplier, hide: Consumer<Boolean>) = apply {
        this.hidden = hidden
        this.hide = hide
    }

    override fun draw(draw: Consumer<GuiGraphicsExtractor>) = apply { this.draw = draw }

    override fun start(x: DoubleSupplier, y: DoubleSupplier, scale: DoubleSupplier) = apply {
        this.x = x
        this.y = y
        this.scale = scale
    }

    override fun managed(managed: Consumer<Boolean>) = apply { this.managed = managed }
    override fun visible(visible: BooleanSupplier) = apply { this.visible = visible }
    override fun example(draw: Consumer<GuiGraphicsExtractor>) = apply { example = draw }

    /** The mistake in the calls of the mod as text for its author, or null when the element can be used. */
    fun problem(): String? = when {
        !ID.matches(id) -> "the id may only contain a-z, 0-9, _, -, . and /"
        width == null -> "size(...) is missing"
        draw == null && move == null -> "it needs draw(...) or position(...)"
        draw != null && move != null -> "draw(...) and position(...) exclude each other"
        linked && (managed != null || example != null) -> "managed(...) and example(...) only work with draw(...)"
        !linked && hide != null -> "hideable(...) only works with position(...), Tapestry hides drawn elements itself"
        else -> null
    }

    fun x() = guard(0f) { finite(x, 0f) }

    fun y() = guard(0f) { finite(y, 0f) }

    fun scale() = guard(1f) { finite(scale, 1f).coerceIn(MIN_SCALE, MAX_SCALE) }

    fun width() = guard(0) { width?.asInt?.coerceAtLeast(0) ?: 0 }

    fun height() = guard(0) { height?.asInt?.coerceAtLeast(0) ?: 0 }

    fun hidden() = guard(false) { hidden?.asBoolean == true }

    fun visible() = guard(false) { visible?.asBoolean ?: (width() > 0 && height() > 0) }

    fun move(x: Float, y: Float, scale: Float) = guard(Unit) { move?.move(x, y, scale) ?: Unit }

    fun hide(value: Boolean) = guard(Unit) { hide?.accept(value) ?: Unit }

    fun draw(ctx: GuiGraphicsExtractor) = guard(Unit) { draw?.accept(ctx) ?: Unit }

    fun example(ctx: GuiGraphicsExtractor) = guard(Unit) { example?.accept(ctx) ?: Unit }

    /** Also reaches a broken element, so the mod gets to draw on its own again. */
    fun managed(value: Boolean) {
        try {
            managed?.accept(value)
        } catch (error: Exception) {
            fail(error)
        } catch (error: LinkageError) {
            fail(error)
        }
    }

    private fun finite(value: DoubleSupplier?, fallback: Float): Float {
        val number = value?.asDouble?.toFloat() ?: return fallback
        return if (number.isFinite()) number else fallback
    }

    /** Runs [call] into the mod. An error breaks the element, then this and every later call gives [fallback]. */
    private inline fun <T> guard(fallback: T, call: () -> T): T {
        if (broken) return fallback
        return try {
            call()
        } catch (error: Exception) {
            fail(error)
            fallback
        } catch (error: LinkageError) {
            fail(error)
            fallback
        }
    }

    /** Where the mod shows the element right now. A scale the layout file does not allow becomes the closest one that it does. */
    fun place(): HudLayout {
        val window = Minecraft.getInstance().window
        return HudLayout().moved(x(), y(), scale().coerceIn(SCALES), window.guiScaledWidth, window.guiScaledHeight)
    }

    fun reject(problem: String) {
        logger.error("The HUD element {} of {} is left out: {}", id, mod.name, problem)
        broken = true
    }

    private fun fail(error: Throwable) {
        if (!broken) logger.error("The HUD element {} of {} failed and is dropped until the next start", id, mod.name, error)
        broken = true
    }

    private companion object {
        val ID = Regex("[a-z0-9_.-]+:[a-z0-9_./-]+")
        const val MIN_SCALE = 0.1f
        const val MAX_SCALE = 10f
    }
}
