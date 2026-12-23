package net.sbo.tapestry.api

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.weaveui.core.dom.Element

/** Reused by the source. Read the unscaled dimensions before asking for bounds again. */
class HudBounds {
    var width = 0
    var height = 0
}

/** A logical HUD element. Implementations reuse bounds and never allocate a layout during rendering. */
interface HudSource {
    val id: String
    val displayName: String
    val ownsPosition: Boolean
    fun bounds(): HudBounds?
    fun render(ctx: GuiGraphicsExtractor, layout: HudLayout, mouseX: Double, mouseY: Double)
}

/** The editor flags are saved per account. */
data class EditorSettings(
    val grid: Boolean = false,
    val snap: Boolean = true,
    val link: Boolean = true,
    val blur: Boolean = true,
    val sbo: Boolean = true,
    val vanilla: Boolean = false,
    val showInactive: Boolean = false,
    /** With [showInactive] every inactive element draws in full instead of as an outline. */
    val drawInactive: Boolean = false,
    /** The element menus show only the most important rows. */
    val simple: Boolean = false,
    val context: HudContext = HudContext.GAME,
    val panelX: Float = 1f,
    val panelY: Float = 0f,
    val panelWidth: Int = 252,
    val panelHeight: Int = 430,
    val statBars: Boolean = false,
    val inventoryHud: Boolean = false,
    val armorHud: Boolean = false,
    val equipmentHud: Boolean = false,
    val combineMana: Boolean = false,
    val statFormats: Map<String, String> = emptyMap(),
    val hiddenStatNames: Set<String> = emptySet(),
    val customScoreboard: Boolean = false,
    val customCrosshair: Boolean = false,
    val customHotbar: Boolean = false,
    val customExperienceBar: Boolean = false,
    val customExperienceLevel: Boolean = false,
    val customTabList: Boolean = false,
    val customChat: Boolean = false,
    val customHeldItem: Boolean = false,
    val customActionBar: Boolean = false,
    /** Keys of the tab list cards in the order of the user. Others follow in the order of the server. */
    val tabOrder: List<String> = emptyList(),
    val hiddenTabWidgets: Set<String> = emptySet(),
    /** Ids of the free frames, in creation order. */
    val frames: List<String> = emptyList(),
    val scoreOrder: List<String> = emptyList(),
    val hiddenSections: Set<String> = emptySet(),
    val tabSections: Set<String> = emptySet(),
    val tabWidgets: Set<String> = emptySet(),
    val showCoinGains: Boolean = false,
    val groups: Map<String, List<List<String>>> = emptyMap(),
    val styles: Map<String, ElementStyle> = emptyMap()
)

enum class HudContext { GAME, CHAT, INVENTORY }

/** Position and size of the preview in GUI pixels. The host keeps transient pushes out of stored coordinates. */
interface EditorTarget {
    val editorBox: Element? get() = null
    val styleParts: List<StylePart> get() = emptyList()
    val editorId: String
    val label: String
    val renderX: Float
    val renderY: Float
    val drawnWidth: Float
    val drawnHeight: Float
    val scale: Float
    val hidden: Boolean
    val locked: Boolean

    /**
     * True while the element exists but does not show in the game right now, for example outside its island.
     * Show inactive lists such elements of every active source. They draw as an outline until selected.
     */
    val inactive: Boolean get() = false

    /** True when an inactive element can still draw its real content, like an example. Draw all only draws such elements. */
    val livePreview: Boolean get() = true
    fun available(context: HudContext): Boolean = true
    fun snapshot(): HudLayout
    fun restore(saved: HudLayout)
    fun moveTo(x: Float, y: Float)
    fun commitPosition()
    fun scaleTo(value: Float)
    fun reset()
    fun visibility(hidden: Boolean)
    fun lock(locked: Boolean)
}

