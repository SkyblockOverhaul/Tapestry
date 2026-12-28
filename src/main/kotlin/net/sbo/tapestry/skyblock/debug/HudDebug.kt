package net.sbo.tapestry.skyblock.debug

import java.io.IOException
import java.nio.file.Files
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.world.scores.DisplaySlot
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.mixin.hud.TabOverlayAccessor
import net.sbo.tapestry.skyblock.HypixelLocation
import net.sbo.tapestry.skyblock.area.AreaRules
import net.sbo.tapestry.skyblock.pet.PetFeed
import net.sbo.tapestry.skyblock.scoreboard.SidebarLines
import net.sbo.tapestry.skyblock.scoreboard.TabSections
import net.sbo.tapestry.skyblock.text.ColorCodes
import net.sbo.tapestry.vanilla.text.forEachStyled

/** Records what the server sends for `/tapestry debug hud`. While it is off nothing is kept. The lines of other players are left out. */
internal object HudDebug {
    private const val FILE = "hud-debug.txt"
    private const val MAX = 300
    private val digits = Regex("""\d+""")
    private val person = Regex("""\s*\[\d+].*""")

    private var on = false

    /** The first and the last text of every kind. Two texts that differ only in their numbers are the same kind. */
    private val bars = LinkedHashMap<String, Pair<String, String>>()
    private val health = LinkedHashSet<String>()

    fun actionBar(message: Component) {
        if (!on || bars.size >= MAX) return
        val text = coded(message)
        bars.merge(area() + " | " + text.replace(digits, "#"), text to text) { old, new -> old.first to new.second }
    }

    fun tick(mc: Minecraft) {
        val player = mc.player
        if (on && player != null && health.size < MAX) health += area() + " | " + player.health + "/" + player.maxHealth + " +" + player.absorptionAmount
    }

    fun toggle(): String {
        if (!on) {
            bars.clear()
            health.clear()
            on = true
            return "HUD debug is on. Play for a moment, lose some health if you can, then run /tapestry debug hud again."
        }
        on = false
        val text = report(Minecraft.getInstance())
        return try {
            TapestryFiles.replace(TapestryFiles.config(FILE)) { Files.writeString(it, text) }
            "HUD report saved in config/tapestry/$FILE."
        } catch (error: IOException) {
            logger.warn("Cannot save the HUD report", error)
            "Cannot save the HUD report. The reason is in the log."
        }
    }

    private fun report(mc: Minecraft) = buildString {
        fun part(title: String, lines: Collection<String>) {
            append("\n== ").append(title).append('\n')
            lines.forEach { append(it).append('\n') }
        }
        append("Area ").append(area()).append('\n')
        part("Action bar", bars.map { (kind, texts) -> kind.substringBefore(" | ") + " | " + texts.first + "\n    last: " + texts.second })
        part("Health", health)
        val tab = mc.gui.hud.tabList as TabOverlayAccessor
        part("Tab", TabSections.entries(mc).asSequence().mapNotNull { it.tabListDisplayName }.filterNot { person.matches(it.string) }.map(::coded).toList())
        part("Tab header", listOfNotNull(tab.`tapestry$header`()?.let(::coded)))
        part("Tab footer", listOfNotNull(tab.`tapestry$footer`()?.let(::coded)))
        val board = mc.level?.scoreboard
        part("Scoreboard", board?.getDisplayObjective(DisplaySlot.SIDEBAR)?.let { SidebarLines.read(board, it) }.orEmpty())
        part("Pet", listOf(PetFeed.tracker.current.toString()))
    }

    private fun area() = "${HypixelLocation.island}/${AreaRules.current}"

    private fun coded(message: Component) = buildString {
        message.forEachStyled { style, text ->
            style.color?.let { append(ColorCodes.SIGN).append('{').append(it.serialize()).append('}') }
            append(text)
        }
    }
}
