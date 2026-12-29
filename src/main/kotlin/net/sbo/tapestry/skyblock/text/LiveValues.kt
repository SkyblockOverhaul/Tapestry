package net.sbo.tapestry.skyblock.text

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import net.minecraft.client.Minecraft
import net.minecraft.world.scores.DisplaySlot
import net.sbo.tapestry.skyblock.area.AreaRules
import net.sbo.tapestry.skyblock.scoreboard.BankTracker
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.scoreboard.SectionRules
import net.sbo.tapestry.skyblock.scoreboard.SidebarLines
import net.sbo.tapestry.skyblock.scoreboard.TabSections
import net.sbo.tapestry.vanilla.server.ServerPing
import net.sbo.tapestry.vanilla.server.ServerTps

/** The current value of every [Placeholder]. The sidebar is read again only after a change and only when a text asks for it. */
internal object LiveValues {
    val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    /** Hypixel puts this letter in front of the areas of the Rift. */
    private const val RIFT_MARK = 'ф'

    /** The effect of a Re-heated Gummy Polar Bear. */
    private const val GUMMY = "Smoldering Polarization"
    private val lines = HashMap<Section, String>()
    private var changed = true

    fun invalidateSidebar() {
        changed = true
    }

    /** Fills an own text of the user. Its color codes become real ones first, so a value never adds one. */
    fun fill(text: String, editing: Boolean): String = Placeholder.fill(ColorCodes.paint(text)) { value, detail ->
        read(value, detail) ?: if (editing) value.sample else ""
    }

    /** True for a line with values when each of them is missing or 0. */
    fun empty(line: String): Boolean {
        if (!Placeholder.isLive(line)) return false
        var any = false
        Placeholder.fill(line) { value, detail ->
            val text = read(value, detail)?.let(LineFormat::stripFormatting)?.trim()
            if (text != null && !LineFormat.nothing(text)) any = true
            ""
        }
        return !any
    }

    private fun read(value: Placeholder, detail: String): String? {
        val mc = Minecraft.getInstance()
        return when (value) {
            Placeholder.PURSE -> sidebar(Section.PURSE)
            Placeholder.BITS -> sidebar(Section.BITS)
            Placeholder.AREA -> sidebar(Section.AREA)
            Placeholder.TIME -> sidebar(Section.TIME)
            Placeholder.DATE -> sidebar(Section.DATE)
            Placeholder.GEMS -> sidebar(Section.GEMS) ?: tab(Section.GEMS)
            Placeholder.BANK -> BankTracker.line()?.substringAfter(':')?.trim() ?: tab(Section.BANK)
            Placeholder.PROFILE -> tab(Section.PROFILE)
            Placeholder.PET -> tab(Section.PET)
            Placeholder.POWER -> tab(Section.POWER)
            Placeholder.MAYOR -> tab(Section.MAYOR)
            Placeholder.GUMMY -> TabEffects.time(GUMMY)
            Placeholder.GOD_POTION -> TabEffects.time("God Potion")
            Placeholder.EFFECT -> TabEffects.time(detail)
            Placeholder.ISLAND -> AreaRules.current?.title
            Placeholder.PLAYER -> mc.user.name
            Placeholder.CLOCK -> LocalTime.now().format(clock)
            Placeholder.FPS -> mc.fps.toString()
            Placeholder.PING -> ServerPing.read()?.toString()
            Placeholder.TPS -> ServerTps.read()
            Placeholder.X -> mc.player?.blockX?.toString()
            Placeholder.Y -> mc.player?.blockY?.toString()
            Placeholder.Z -> mc.player?.blockZ?.toString()
        }
    }

    private fun tab(section: Section): String? = TabSections.read()[section]?.firstOrNull()?.substringAfter(':')?.trim()?.ifEmpty { null }

    private fun sidebar(section: Section): String? {
        if (changed) readSidebar()
        return lines[section]
    }

    private fun readSidebar() {
        changed = false
        lines.clear()
        val board = Minecraft.getInstance().level?.scoreboard ?: return
        val objective = board.getDisplayObjective(DisplaySlot.SIDEBAR) ?: return
        lines += values(SidebarLines.read(board, objective))
    }

    /** The first line of every section. The name of the Rift is no location. */
    fun values(source: List<String>): Map<Section, String> {
        val result = HashMap<Section, String>()
        SectionRules.each(source) { section, line ->
            if (section == null || line.trim() == SectionRules.RIFT) return@each
            val text = when (section) {
                Section.PURSE, Section.BITS, Section.GEMS -> LineFormat.withoutGain(line.substringAfter(':')).trim()
                Section.AREA -> line.dropWhile { !it.isLetterOrDigit() || it == RIFT_MARK || it in ''..'' }
                Section.TIME -> line.dropLastWhile { !it.isLetterOrDigit() }
                else -> line
            }
            result.putIfAbsent(section, text)
        }
        return result
    }
}
