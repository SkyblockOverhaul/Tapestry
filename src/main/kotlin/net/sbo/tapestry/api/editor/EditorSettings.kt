package net.sbo.tapestry.api.editor

import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.style.ElementStyle

/**
 * Everything the user set in the editor besides the places of the elements. It is stored per account and every profile has its own copy.
 *
 * The class is immutable. A host creates its start settings with [of]. Only Tapestry itself uses the constructor and [copy], because their
 * signatures change with every new setting. A host that calls them breaks with the next version.
 */
data class EditorSettings(
    val grid: Boolean = false,
    val snap: Boolean = true,
    val link: Boolean = true,
    val blur: Boolean = true,
    val sbo: Boolean = true,
    val vanilla: Boolean = false,
    val showInactive: Boolean = false,
    val drawInactive: Boolean = false,
    val simple: Boolean = false,
    val elementList: Boolean = false,
    /** True once the user saw the tour or skipped it. */
    val toured: Boolean = false,
    val context: HudContext = HudContext.GAME,
    /** Where the panel lies in the free room of the screen. 0 is the left edge, 1 the right edge. */
    val panelX: Float = 1f,
    val panelY: Float = 0f,
    val panelWidth: Int = 252,
    val panelHeight: Int = 430,
    val statBars: Boolean = false,
    val inventoryHud: Boolean = false,
    val armorHud: Boolean = false,
    val equipmentHud: Boolean = false,
    val petHud: Boolean = false,
    val spotifyHud: Boolean = false,
    val combineMana: Boolean = false,
    /** Health shows the damage the player can take, with Defense counted in. */
    val effectiveHealth: Boolean = false,
    /** What every stat shows, as the name of the stat to the name of its mode, like `HEALTH` to `BOTH`. Without an entry only the value. */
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
    val tabOrder: List<String> = emptyList(),
    val hiddenTabWidgets: Set<String> = emptySet(),
    val hiddenMods: Set<String> = emptySet(),
    val frames: List<String> = emptyList(),
    val texts: List<String> = emptyList(),
    val areas: Map<String, AreaRule> = emptyMap(),
    val scoreOrder: List<String> = emptyList(),
    val hiddenSections: Set<String> = emptySet(),
    val tabSections: Set<String> = emptySet(),
    val tabWidgets: Set<String> = emptySet(),
    val showCoinGains: Boolean = false,
    /** The order of the event kinds on the scoreboard. Without one the events sort by what comes next. */
    val eventOrder: List<String> = emptyList(),
    val hiddenEvents: Set<String> = emptySet(),
    /** The values the scoreboard can show together in one line. */
    val boardStats: List<String> = emptyList(),
    /** The widgets of the player list that show on the scoreboard, by their key. */
    val boardWidgets: List<String> = emptyList(),
    /** Single places whose color is left out of the list of all colors and never changes together with others. */
    val hiddenColors: Set<String> = emptySet(),
    /** The groups per context, as the name of the [HudContext] to a list of groups. A group is a list of element ids. */
    val groups: Map<String, List<List<String>>> = emptyMap(),
    val styles: Map<String, ElementStyle> = emptyMap()
) {
    internal fun withEditorOf(other: EditorSettings) = copy(
        grid = other.grid, snap = other.snap, link = other.link, blur = other.blur, sbo = other.sbo, vanilla = other.vanilla,
        showInactive = other.showInactive, drawInactive = other.drawInactive, simple = other.simple, elementList = other.elementList, toured = other.toured,
        hiddenMods = other.hiddenMods, context = other.context,
        panelX = other.panelX, panelY = other.panelY, panelWidth = other.panelWidth, panelHeight = other.panelHeight
    )

    companion object {
        /** The start settings of a host. Use this instead of the constructor, whose signature changes with every new setting. */
        @JvmStatic
        fun of(grid: Boolean, snap: Boolean, blur: Boolean) = EditorSettings(grid = grid, snap = snap, blur = blur)
    }
}
