package net.sbo.tapestry.editor.features

import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.spotify.SpotifyHud
import net.sbo.tapestry.vanilla.LayerReplacement
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.VanillaLayer
import net.sbo.tapestry.vanilla.text.ActionBarText

/**
 * Everything Tapestry can turn on, in the order of the Features tab. The switches, the search and the menus of vanilla elements all read
 * this list, so a new feature shows up everywhere at once.
 *
 * @property words More words the search finds it by.
 * @param element The element the feature is about, or null while it does not exist.
 */
internal enum class Feature(
    val group: Group,
    val title: String,
    val detail: String,
    val words: String,
    private val on: (EditorSettings) -> Boolean,
    private val set: (EditorSettings, Boolean) -> EditorSettings,
    private val element: () -> EditorTarget?
) {
    STATS(Group.SKYBLOCK, "Stats", "Health, Mana and more as bars or numbers", "action bar vitality overflow hearts ehp effective",
        { it.statBars }, { settings, on -> settings.copy(statBars = on) }, { SkyBlockHud.stats.firstOrNull() }),
    SCOREBOARD(Group.SKYBLOCK, "Scoreboard", "Own order, colors and extra lines", "sidebar purse bits",
        { it.customScoreboard }, { settings, on -> settings.copy(customScoreboard = on) }, { SkyBlockHud.board }),
    TAB_LIST(Group.SKYBLOCK, "Tab list", "Players and widgets as cards", "player list",
        { it.customTabList }, { settings, on -> settings.copy(customTabList = on) }, { VanillaHud.playerList }),
    EQUIPMENT(Group.SKYBLOCK, "Equipment", "Necklace, cloak, belt and gloves. Open /equipment once", "gear",
        { it.equipmentHud }, { settings, on -> settings.copy(equipmentHud = on) }, { SkyBlockHud.equipment }),
    PET(Group.SKYBLOCK, "Pet", "Your active pet with its XP and item", "griffin xp level ring exp share autopet",
        { it.petHud }, { settings, on -> settings.copy(petHud = on) }, { SkyBlockHud.pet }),
    HOTBAR(Group.MINECRAFT, "Hotbar", "Own slots, frame and highlight", "items", { VanillaHud.hotbar }),
    EXPERIENCE_BAR(Group.MINECRAFT, "Experience bar", "Own bar with label and icon", "xp", { VanillaHud.experienceBar }),
    EXPERIENCE_LEVEL(Group.MINECRAFT, "Experience level", "The level number in an own font", "xp", { VanillaHud.experienceLevel }),
    CHAT(Group.MINECRAFT, "Chat", "Own font, stacked repeats, search and copy", "messages", { VanillaHud.chat }),
    CROSSHAIR(Group.MINECRAFT, "Crosshair", "Own shape, color and size", "cursor aim", { VanillaHud.crosshair }),
    HELD_ITEM(Group.MINECRAFT, "Held item name", "The name above the hotbar in an own font", "tooltip", { VanillaHud.heldItem }),
    ACTION_BAR(Group.MINECRAFT, "Action bar text", "What the stats leave over, in an own font", "overlay message", { VanillaHud.actionBar }),
    ARMOR(Group.MINECRAFT, "Armor", "The four pieces you wear", "helmet chestplate leggings boots",
        { it.armorHud }, { settings, on -> settings.copy(armorHud = on) }, { SkyBlockHud.armor }),
    INVENTORY(Group.MINECRAFT, "Inventory", "Your inventory rows on the HUD", "items slots",
        { it.inventoryHud }, { settings, on -> settings.copy(inventoryHud = on) }, { SkyBlockHud.inventory }),
    SPOTIFY(Group.MUSIC, "Spotify", "The song you hear with its cover, volume and keybinds", "music song media now playing",
        { it.spotifyHud }, { settings, on -> settings.copy(spotifyHud = on) }, { SpotifyHud.element });

    enum class Group(val title: String) { SKYBLOCK("SkyBlock"), MINECRAFT("Minecraft"), MUSIC("Music") }

    constructor(group: Group, title: String, detail: String, words: String, layer: () -> VanillaLayer) : this(
        group, title, detail, words, { enabled(layer(), it) }, { settings, on -> replacement(layer()).toggle(settings, on) }, { layer() }
    )

    val target get() = element()

    fun on(settings: EditorSettings) = on.invoke(settings)

    fun switch(settings: EditorSettings, on: Boolean) = set(settings, on).let { if (on) it.copy(vanilla = true) else it }

    fun matches(text: String) = title.contains(text, true) || detail.contains(text, true) || words.contains(text, true)

    companion object {
        private fun replacement(layer: VanillaLayer): LayerReplacement = checkNotNull(layer.replacement)

        private fun enabled(layer: VanillaLayer, settings: EditorSettings) = replacement(layer).toggle(settings, true) == settings

        /** The feature that replaces a vanilla element, or null. The action bar also gives null, because it has two features and its own rows. */
        fun of(target: EditorTarget): Feature? = when {
            target === VanillaHud.scoreboard -> SCOREBOARD
            target !is VanillaLayer || target.replacement == null || target.replacement === ActionBarText -> null
            else -> entries.firstOrNull { it.element() === target }
        }
    }
}
