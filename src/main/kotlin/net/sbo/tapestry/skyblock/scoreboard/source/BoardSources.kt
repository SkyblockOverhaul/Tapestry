package net.sbo.tapestry.skyblock.scoreboard.source

import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.Election
import net.sbo.tapestry.skyblock.area.Area
import net.sbo.tapestry.skyblock.area.AreaRules
import net.sbo.tapestry.skyblock.pet.read.PetTexts
import net.sbo.tapestry.skyblock.scoreboard.BoardStyle
import net.sbo.tapestry.skyblock.scoreboard.EventKind
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.text.LiveValues

/** The lines the server does not send as a part of the scoreboard. They come from the player list, menus, the chat and the API. */
internal object BoardSources {
    private const val FULL_QUIVER = 2880
    private const val TUNINGS_PER_LINE = 3
    private const val BARS = 10
    private val clock12 = DateTimeFormatter.ofPattern("h:mma", Locale.US)

    private val samples = mapOf(
        Section.PLAYERS to "Players: 17/26", Section.SOULFLOW to "Soulflow: 1,234", Section.LEVEL to "SB Level: [100] 45/100 XP", Section.COOKIE to "Cookie Buff: 3d 4h",
        Section.GOD_POTION to "God Potion: 1d 4h", Section.SLAYER_STATS to "Slayer Stats (7)", Section.QUIVER to "Flint Arrow: 1,440",
        Section.TUNINGS to "Tunings: 10❁", Section.ISLAND to "Hub", Section.PARTY to "Party: 2", Section.MAYOR to "Mayor: Diana",
        Section.MINISTER to "Minister: Cole", Section.POWER to "Power: Silky", Section.WIDGETS to "Tab widgets"
    )

    /** Adds the lines of every section in [wanted] to [rows]. While [editing], a section without a value shows a sample. */
    fun fill(rows: MutableMap<Section, MutableList<String>>, wanted: Set<Section>, style: BoardStyle, widgets: List<String>, editing: Boolean) {
        BoardStore.quest(rows[Section.SLAYER].orEmpty())
        for (section in wanted) {
            val lines = lines(section, rows, style, widgets)
            if (lines != null) if (lines.isEmpty()) rows.remove(section) else rows[section] = lines.toMutableList()
            if (editing && section !in rows) samples[section]?.let { rows[section] = mutableListOf(it) }
        }
        if (!editing && AreaRules.current == Area.RIFT) notInRift.forEach(rows::remove)
    }

    /** These have no meaning in the Rift, but their last value would stay. */
    private val notInRift = listOf(
        Section.BANK, Section.GEMS, Section.BITS_AVAILABLE, Section.SOULFLOW, Section.COOKIE, Section.GOD_POTION, Section.MAYOR, Section.MINISTER, Section.PET
    )

    fun soulflow() = if (AreaRules.current == Area.RIFT) null else BoardTab.value("Soulflow")?.let { "Soulflow: $it" }

    /** Null when the section keeps what [rows] already has. */
    private fun lines(section: Section, rows: Map<Section, List<String>>, style: BoardStyle, widgets: List<String>): List<String>? {
        val memory = BoardStore.memory
        return when (section) {
            Section.CLOCK -> listOf(LocalTime.now().let { if (style.on(section, StyleProp.CLOCK_24, true)) it.format(LiveValues.clock) else it.format(clock12).lowercase() })
            Section.ISLAND -> listOfNotNull(AreaRules.current?.title)
            Section.PLAYERS -> listOfNotNull(BoardTab.players()?.let { "Players: $it" })
            Section.SOULFLOW -> listOfNotNull(soulflow())
            Section.LEVEL -> listOfNotNull(BoardTab.value("SB Level")?.let { "SB Level: $it" })
            Section.COOKIE -> listOfNotNull(BoardTab.cookie()?.let { "Cookie Buff: $it" })
            Section.GOD_POTION -> listOfNotNull(BoardTab.godPotion()?.let { "God Potion: $it" })
            Section.POWER -> power(memory, rows[section], style)
            Section.TUNINGS -> tunings(memory)
            Section.QUIVER -> listOfNotNull(quiver(memory, style))
            Section.POWDER -> powder(memory, rows[section], style)
            Section.SLAYER_STATS -> slayer(rows[Section.SLAYER].orEmpty(), memory, style)
            Section.MAYOR -> mayor(style)
            Section.MINISTER -> minister(style)
            Section.PARTY -> party(style)
            in Section.widgets -> widgetLines(Section.widgetsAt(section.widgetPlace, widgets), BoardTab.widgets())
            else -> null
        }
    }

    /** Custom Scoreboard names a widget without the ending of `Agatha's` and `Fire Sales`. */
    fun widgetLines(chosen: List<String>, known: Map<String, List<String>>) = chosen.flatMap { key ->
        val short = key.replace("-s-", "-")
        known[key] ?: known.entries.firstOrNull { (name) -> name.replace("-s-", "-").let { it == short || it == short + "s" } }?.value.orEmpty()
    }

    private fun power(memory: BoardMemory, listed: List<String>?, style: BoardStyle): List<String>? {
        val name = listed?.firstOrNull()?.substringAfter(':')?.trim() ?: memory.power?.let(PowerStones::power) ?: return null
        val amount = memory.accessoryPower?.takeIf { style.on(Section.POWER, StyleProp.SHOW_MP, true) && '(' !in name }
        return listOf("Power: $name" + amount?.let { " ($it)" }.orEmpty())
    }

    private fun tunings(memory: BoardMemory) = memory.tunings.chunked(TUNINGS_PER_LINE).mapIndexed { i, part -> (if (i == 0) "Tunings: " else " ") + part.joinToString(", ") }

    private fun quiver(memory: BoardMemory, style: BoardStyle): String? {
        val arrow = memory.arrow ?: return null
        val share = memory.arrows * 100 / FULL_QUIVER
        val amount = if (style.on(Section.QUIVER, StyleProp.ARROW_PERCENT, false)) "$share%" else "%,d".format(Locale.US, memory.arrows)
        if (!style.on(Section.QUIVER, StyleProp.ARROW_COLOR, true)) return "$arrow: $amount"
        val color = when { share <= 10 -> 'c'; share <= 25 -> '6'; share <= 50 -> 'e'; share <= 75 -> '2'; else -> 'a' }
        return "$arrow: §$color$amount"
    }

    /** The current amounts stand in the player list, what was spent only in the menu of the skill tree. */
    private fun powder(memory: BoardMemory, listed: List<String>?, style: BoardStyle): List<String>? {
        val lines = listed ?: BoardTab.powders(BoardTab.widgets()).ifEmpty { return null }
        val show = style.text(Section.POWDER, StyleProp.POWDER_SHOW, "current")
        if (show == "current") return lines
        return lines.map { line ->
            val name = line.substringBefore(':').trim()
            val now = PetTexts.number(line.substringAfter(':').trim()) ?: return@map line
            val spent = memory.spent[name.substringBefore(' ')] ?: return@map line
            val total = "%,d".format(Locale.US, now.toLong() + spent)
            if (show == "total") "$name: $total" else line.trimEnd() + "/" + total
        }
    }

    private fun slayer(quest: List<String>, memory: BoardMemory, style: BoardStyle): List<String> {
        val kind = quest.firstNotNullOfOrNull(SlayerKind::ofBoss) ?: return emptyList()
        val xp = memory.slayerXp[kind.name]
        val level = if (xp != null && style.on(Section.SLAYER_STATS, StyleProp.SLAYER_SHOW_LEVEL, true)) " (${kind.level(xp)})" else ""
        return listOfNotNull("Slayer Stats$level", xp?.let { " XP: %,d".format(Locale.US, it) }, memory.slayerMeter[kind.name]?.let { " Meter: %,d".format(Locale.US, it) })
    }

    private fun perks(person: Election.Person, section: Section, style: BoardStyle) = if (!style.on(section, StyleProp.PERKS, true)) emptyList() else person.perks.map { perk ->
        "- " + perk.name + perk.event?.takeIf { style.on(section, StyleProp.FOXY_EVENT, true) }?.let { " ($it)" }.orEmpty()
    }

    /** Jerry has no minister, his current guest takes that place. */
    private fun second(result: Election.Result, style: BoardStyle) = result.minister ?: if (guest(result, style)) BoardStore.guests.current(now()) else null

    private fun guest(result: Election.Result, style: BoardStyle) = result.minister == null && result.mayor?.name == "Jerry" && style.on(Section.MAYOR, StyleProp.JERRY_GUEST, true)

    private fun now() = Instant.now().toEpochMilli()

    private fun mayor(style: BoardStyle): List<String>? {
        val result = Election.result ?: return null
        val mayor = result.mayor ?: return null
        val both = second(result, style)?.takeIf { style.on(Section.MAYOR, StyleProp.MAYOR_BOTH, false) }
        val count = if (style.on(Section.MAYOR, StyleProp.PERK_COUNT, false)) " (${mayor.perks.size})" else ""
        val next = if (both != null && guest(result, style)) ", " + SkyBlockTime.span(BoardStore.guests.left(now())) else ""
        val time = if (style.on(Section.MAYOR, StyleProp.MAYOR_TIME, true)) " (" + SkyBlockTime.span(SkyBlockTime.untilMayor(now())) + next + ")" else ""
        return listOf("Mayor: " + mayor.name + count + both?.let { ", " + it.name }.orEmpty() + time) + perks(mayor, Section.MAYOR, style) +
            both?.let { perks(it, Section.MAYOR, style) }.orEmpty()
    }

    private fun minister(style: BoardStyle): List<String>? {
        val result = Election.result ?: return null
        val minister = second(result, style)?.takeUnless { style.on(Section.MAYOR, StyleProp.MAYOR_BOTH, false) } ?: return emptyList()
        if (guest(result, style)) {
            val time = if (style.on(Section.MAYOR, StyleProp.MAYOR_TIME, true)) " (" + SkyBlockTime.span(BoardStore.guests.left(now())) + ")" else ""
            return listOf("With Jerry: " + minister.name + time) + perks(minister, Section.MINISTER, style)
        }
        return listOf("Minister: " + minister.name) + perks(minister, Section.MINISTER, style)
    }

    private fun party(style: BoardStyle): List<String>? {
        val members = Party.members.ifEmpty { return null }
        if (AreaRules.current == Area.DUNGEONS) return emptyList()
        if (!style.on(Section.PARTY, StyleProp.PARTY_EVERYWHERE, true) && AreaRules.current !in partyAreas) return emptyList()
        val lead = style.on(Section.PARTY, StyleProp.SHOW_LEADER, true)
        val shown = if (lead) members.sortedByDescending { it.name == Party.leader } else members
        return listOf("Party: ${members.size}") + shown.take(style.number(Section.PARTY, StyleProp.PARTY_MAX, MAX_PARTY)).map { member ->
            "- " + member.name + (if (lead && member.name == Party.leader) " ♚" else "") + if (member.offline) " §c●" else ""
        }
    }

    private const val MAX_PARTY = 5
    private val partyAreas = setOf(Area.DUNGEON_HUB, Area.CRIMSON_ISLE, Area.DWARVEN_MINES)

    /** The scoreboard has own lines for these. */
    private val alsoOnBoard = listOf("Spooky Festival", "Carnival", "New Year", "Anniversary")

    /** Adds the events that only the player list or the API know. Returns true when there was one. */
    fun events(events: MutableMap<EventKind, MutableList<String>>, style: BoardStyle): Boolean {
        val before = events.size
        addEvents(events, style)
        return events.size > before
    }

    private fun addEvents(events: MutableMap<EventKind, MutableList<String>>, style: BoardStyle) {
        if (AreaRules.current == Area.SPIDERS_DEN && EventKind.BROODMOTHER !in events) {
            BoardTab.value("Broodmother")?.let { events[EventKind.BROODMOTHER] = mutableListOf("Broodmother: $it") }
        }
        if (AreaRules.current == Area.HUB && style.on(Section.EVENT, StyleProp.EVENT_VOTES, false)) voting()?.let { events.putIfAbsent(EventKind.VOTING, it.toMutableList()) }
        if (!style.on(Section.EVENT, StyleProp.EVENT_TAB, false)) return
        val dungeon = AreaRules.current == Area.DUNGEONS || AreaRules.current == Area.KUUDRA
        if (dungeon && style.on(Section.EVENT, StyleProp.EVENT_DUNGEON, true)) return
        val (kind, lines) = listed(BoardTab.widgets()["event"] ?: return, style.on(Section.EVENT, StyleProp.EVENT_PREFIX, true)) ?: return
        events[kind] = lines.toMutableList()
    }

    /** The event of the player list, or null when it has none that the scoreboard does not show already. */
    fun listed(widget: List<String>, prefix: Boolean): Pair<EventKind, List<String>>? {
        val time = widget.drop(1).firstOrNull { "Ends In" in it || "Starts In" in it } ?: return null
        val name = widget.first().substringAfter(':').trim()
        val kind = if ("Starts" in time) EventKind.STARTING_SOON_TABLIST else EventKind.ACTIVE_TABLIST
        if (kind == EventKind.ACTIVE_TABLIST && alsoOnBoard.any { it in name }) return null
        return kind to listOf(if (prefix) widget.first() else name, time)
    }

    private fun voting(): List<String>? {
        val candidates = Election.result?.candidates?.filter { it.votes > 0 }?.ifEmpty { null } ?: return null
        val all = candidates.sumOf { it.votes }
        return listOf("Election: " + SkyBlockTime.span(SkyBlockTime.untilMayor(now()))) + candidates.sortedByDescending { it.votes }.map { person ->
            val share = (person.votes * 100 / all).toInt()
            val filled = share * BARS / 100
            "${person.name} (${person.perks.size}): §e" + "|".repeat(filled) + "§7" + "|".repeat(BARS - filled) + "§r ($share%)"
        }
    }

    /** Whether any of these sections needs the API of Hypixel. */
    fun asks(wanted: Set<Section>, style: BoardStyle) =
        Section.MAYOR in wanted || Section.MINISTER in wanted || AreaRules.current == Area.HUB && style.on(Section.EVENT, StyleProp.EVENT_VOTES, false)
}
