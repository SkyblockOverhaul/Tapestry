package net.sbo.tapestry.skyblock.area

import net.minecraft.client.Minecraft
import net.sbo.tapestry.api.editor.AreaRule
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.keys.HudKeys
import net.sbo.tapestry.skyblock.HypixelLocation
import net.sbo.tapestry.skyblock.scoreboard.LineFormat

/**
 * Knows the current area and which elements it hides. The Hypixel location packet decides. Without one, or with a mode this version
 * does not know, the `Area:` line of the player list does.
 */
internal object AreaRules {
    var current: Area? = null
        private set
    private var rules: Map<String, AreaRule> = emptyMap()
    private var hidden: Set<String> = emptySet()
    private var held: Set<String> = emptySet()
    private var mode: String? = null
    private var wasInSkyBlock = false
    private var tabChanged = true

    fun configure(next: Map<String, AreaRule>) {
        if (rules == next) return
        rules = next
        apply()
    }

    fun invalidateTab() {
        tabChanged = true
    }

    /** Runs once per tick and only compares the last mode unless something changed. */
    fun refresh(inSkyBlock: Boolean) {
        val next = if (inSkyBlock) HypixelLocation.island else null
        if (next == mode && inSkyBlock == wasInSkyBlock && !tabChanged) return
        mode = next
        wasInSkyBlock = inSkyBlock
        tabChanged = false
        val area = if (!inSkyBlock) null else next?.let(Area::ofMode) ?: fromTab()
        if (area == current) return
        current = area
        apply()
    }

    private fun fromTab(): Area? {
        for (player in Minecraft.getInstance().connection?.listedOnlinePlayers ?: return null) {
            val line = player.tabListDisplayName?.string ?: continue
            Area.ofTabLine(LineFormat.stripFormatting(line))?.let { return it }
        }
        return null
    }

    private fun apply() {
        val area = current?.name
        hidden = rules.filterValues { !it.shows(area) }.keys
        held = rules.filterValues { it.held }.keys
    }

    /** Without rules this is one check, so it may run per frame. The editor still shows a hidden element as inactive. */
    fun hides(id: String): Boolean = hidden.isNotEmpty() && id in hidden || held.isNotEmpty() && id in held && !peeking()

    /** Without a key nothing could ever show them, and the editor has to show them too. */
    private fun peeking() = HudKeys.peek.isDown || HudKeys.peek.isUnbound || Minecraft.getInstance().gui.screen() is HudEditorScreen
}
