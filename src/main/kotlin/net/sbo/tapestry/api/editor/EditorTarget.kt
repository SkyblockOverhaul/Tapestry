package net.sbo.tapestry.api.editor

import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.StylePart
import net.sbo.weaveui.core.dom.Element

/**
 * One element the user can select, move and style in the editor. A host implements it for its overlays and hands them to the editor in
 * [HudEditorScreen.renderHost].
 *
 * Positions and sizes are in GUI pixels. An overlay that only moved aside for something else must not store that place.
 * Every getter is read several times per frame. It must be cheap and must not allocate.
 */
interface EditorTarget {
    /** The WeaveUI box of the element, so the outline in the editor follows its border and corners. Null draws a plain rectangle. */
    val editorBox: Element? get() = null

    /** The parts of the element the user can style. The menu shows one tab per part. Empty when nothing can be styled. */
    val styleParts: List<StylePart> get() = emptyList()

    /** The key the layout is stored under, like `sbo:pet`. It has to be unique and must never change. */
    val editorId: String

    val label: String
    val renderX: Float
    val renderY: Float

    /** As it is drawn, so [scale] is already part of it. */
    val drawnWidth: Float

    val drawnHeight: Float
    val scale: Float

    /** True when the user hid the element. It then only shows in the list. */
    val hidden: Boolean

    val locked: Boolean

    /** True while the element exists but does not show in the game right now, for example outside its island. */
    val inactive: Boolean get() = false

    /** True when an inactive element can still draw its real content, like an example. Draw all only draws such elements. */
    val livePreview: Boolean get() = true

    val hideable: Boolean get() = true

    fun available(context: HudContext): Boolean = true

    /** The stored layout with the places of every context. Undo keeps it, so it must not change later. */
    fun snapshot(): HudLayout

    /** Takes over a complete layout from [snapshot], for undo, redo and changes that touch several contexts. */
    fun restore(saved: HudLayout)

    /** Moves the left and upper edge while the element is being dragged. Runs for every step of the drag, so do not save here. */
    fun moveTo(x: Float, y: Float)

    /** The drag ended. The place of the last [moveTo] becomes the stored one of the current context. */
    fun commitPosition()

    /** Changes the scale and stores it with the place for the current context. The editor passes 0.5 to 5. */
    fun scaleTo(value: Float)

    /** Returns to the default place and scale. Only called in the Game context, the others return to the place in Game with [restore]. */
    fun reset()

    fun visibility(hidden: Boolean)

    fun lock(locked: Boolean)
}
