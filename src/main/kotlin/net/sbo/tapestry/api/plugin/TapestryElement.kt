package net.sbo.tapestry.api.plugin

import java.util.function.BooleanSupplier
import java.util.function.Consumer
import java.util.function.DoubleSupplier
import java.util.function.IntSupplier
import net.minecraft.client.gui.GuiGraphicsExtractor

/**
 * One HUD element. It needs [size] and one of these two:
 * - [position]: the mod keeps drawing and keeps its own config. Tapestry only moves and scales the element there.
 * - [draw]: Tapestry places the element and calls the mod to draw it. This adds hiding, profiles, own places for chat and inventory and a
 *   frame with background, border and image.
 *
 * Every method returns the element. All calls into the mod come on the client thread. Suppliers are asked every frame while they are
 * needed, so they should only read a field. An element that throws is logged and dropped until the next start, it never takes the game
 * down.
 */
interface TapestryElement {
    /** The size in GUI pixels at scale 1. Zero while there is nothing to show. */
    fun size(width: IntSupplier, height: IntSupplier): TapestryElement

    /**
     * For mods that draw on their own. The suppliers read the left and upper edge in GUI pixels and the scale, where 1 is normal.
     *
     * @param move Takes over a new place. It runs for every step of a drag, so do not write a file there.
     */
    fun position(x: DoubleSupplier, y: DoubleSupplier, scale: DoubleSupplier, move: TapestryMove): TapestryElement

    /**
     * Only with [position]: lets the user hide the element in Tapestry. Without it the editor offers no hiding.
     *
     * @param hidden Whether the element is hidden right now.
     * @param hide Hides the element for true and shows it for false.
     */
    fun hideable(hidden: BooleanSupplier, hide: Consumer<Boolean>): TapestryElement

    /**
     * Lets Tapestry place the element while the mod draws it.
     *
     * @param draw Draws the element with its top left corner at 0, 0 and at scale 1. Tapestry already moved and scaled the pose.
     */
    fun draw(draw: Consumer<GuiGraphicsExtractor>): TapestryElement

    /**
     * Only with [draw]: where the element starts before the user moves it, usually the old position of the mod. It is read when Tapestry
     * turns on. A stored place wins over it and a reset returns to it. Without it the element starts at 10, 10.
     */
    fun start(x: DoubleSupplier, y: DoubleSupplier, scale: DoubleSupplier): TapestryElement

    /**
     * Only with [draw]: tells the mod who draws the element.
     *
     * @param managed Gets true once Tapestry draws the element and false when it stops. The mod skips its own drawing while it is true.
     */
    fun managed(managed: Consumer<Boolean>): TapestryElement

    /** False while the element does not show in the game, for example on the wrong island. Without it a size above zero decides. */
    fun visible(visible: BooleanSupplier): TapestryElement

    /** Only with [draw]: sample content for the editor while the element is not [visible]. [size] has to fit it. It draws like [draw]. */
    fun example(draw: Consumer<GuiGraphicsExtractor>): TapestryElement
}
