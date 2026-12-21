package net.sbo.tapestry.skyblock.scoreboard

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.PlayerScoreEntry
import net.minecraft.world.scores.PlayerTeam
import net.sbo.tapestry.api.Anchor
import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.HudLayout
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.skyblock.Looks
import net.sbo.tapestry.skyblock.SkyBlockElement
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dsl.div

/** [color] mirrors skyblock.css and is the default shown in the Colors tab. */
internal enum class Section(val title: String, val color: String, val tab: Boolean = false) {
    TITLE("Title", "#ffda61ff"), DATE("Date and lobby", "#a7abb2ff"), TIME("Time", "#dbdee1ff"),
    AREA("Location", "#78d6edff"), PURSE("Purse", "#ffc966ff"), BITS("Bits", "#78d6edff"), BANK("Bank", "#dbdee1ff"),
    GEMS("Gems", "#78d6edff"), BITS_AVAILABLE("Bits available", "#78d6edff"),
    OBJECTIVE("Objective", "#dbdee1ff"), SLAYER("Slayer", "#dbdee1ff"), EVENT("Events", "#dbdee1ff"),
    PROFILE("Profile", "#78d6edff", true), PET("Pet", "#ffc966ff", true), POWER("Accessory Power", "#dbdee1ff", true),
    POWDER("Powder", "#78d6edff", true), MAYOR("Mayor", "#ffda61ff", true), MINISTER("Minister", "#ffda61ff", true),
    PARTY("Party", "#dbdee1ff", true), SLAYER_LEVEL("Slayer level", "#dbdee1ff", true),
    OTHER("Other lines", "#dbdee1ff"), CUSTOM("Custom lines", "#dbdee1ff"), FOOTER("Footer", "#ffc966ff");

    val part = "section." + name
    val hasLabel get() = when (this) {
        PURSE, BITS, BANK, GEMS, BITS_AVAILABLE, PROFILE, PET, PARTY, MAYOR, MINISTER, POWER, SLAYER_LEVEL -> true
        else -> false
    }

    companion object {
        fun ordered(keys: List<String>) = (keys.mapNotNull { key -> entries.find { it.name == key } } + entries).distinct()
    }
}

/**
 * Collect packet changes once per tick and rebuild the document only when visible lines change.
 * A fixed frame width cuts long lines with an ellipsis, so the board never changes its size.
 * The All sections style applies to every line. A section style wins over it. The title stays centered unless it sets its own alignment.
 */
internal class Sidebar {
    val element = SkyBlockElement("tapestry:scoreboard", "SkyBlock Scoreboard", HudLayout(Anchor.RIGHT, -150f, -80f), Looks.board)
    var replacing = false
        private set
    val outsideSkyBlock get() = element.look.value(Looks.DISPLAY, StyleProp.OUTSIDE_SKYBLOCK) == "true"
    var dirty = true
    private var preview = false
    private var keys = emptyList<String>()
    private var order = Section.entries.toList()
    private var hidden = emptySet<String>()
    private var previous: List<Pair<Section, String>>? = null
    private var gains = false
    private var enabledTab = emptySet<String>()

    fun invalidateTab() {
        if (enabledTab.isNotEmpty()) dirty = true
    }

    fun configure(settings: EditorSettings) {
        if (element.look.update(settings.styles[element.id].orEmpty())) {
            rebuild()
        }
        if (gains != settings.showCoinGains) {
            gains = settings.showCoinGains
            rebuild()
        }
        val balances = tabBalances.filter { element.look.value(it.part, StyleProp.TAB_BALANCE) != "false" }
        val nextTab = if (balances.isEmpty()) settings.tabSections else settings.tabSections + balances.map { it.name }
        if (enabledTab != nextTab) {
            enabledTab = nextTab
            invalidateTab()
            rebuild()
        }
        if (keys == settings.scoreOrder && hidden == settings.hiddenSections) return
        keys = settings.scoreOrder
        order = Section.ordered(keys)
        hidden = settings.hiddenSections
        rebuild()
    }

    private fun rebuild() {
        previous = null
        dirty = true
    }

    fun clear() {
        replacing = false
        element.clear()
        rebuild()
    }

    fun refresh(level: ClientLevel?, editing: Boolean) {
        val everyTick = element.look.value(Looks.DISPLAY, StyleProp.EVERY_TICK) == "true"
        if (!dirty && !everyTick && preview == editing) return
        dirty = false
        preview = editing
        val board = level?.scoreboard
        val objective = board?.getDisplayObjective(DisplaySlot.SIDEBAR)
        replacing = objective != null || editing
        val display = element.look.source[Looks.DISPLAY].orEmpty()
        val separators = display[StyleProp.SEPARATORS.key]
        val rows = mutableMapOf<Section, MutableList<String>>()
        if (board != null && objective != null) {
            rows[Section.TITLE] = mutableListOf(clean(objective.displayName.string))
            var group = Section.OTHER
            var blanks = 0
            var last = Section.TITLE
            for (entry in board.listPlayerScores(objective).asSequence().filter { !it.isHidden }.sortedWith(comparator).take(15)) {
                val team = board.getPlayersTeam(entry.owner())
                val line = clean(PlayerTeam.formatNameForTeam(team, entry.ownerName()).string)
                if (line.isBlank()) {
                    if (separators == "all" || separators == "one" && blanks == 0) blanks++
                    group = Section.OTHER
                    continue
                }
                val section = classify(line, group)
                group = if (section == Section.OBJECTIVE || section == Section.SLAYER || section == Section.EVENT) section else Section.OTHER
                val text = if (!gains && (section == Section.PURSE || section == Section.BITS)) gain.replace(line, "") else line
                val lines = rows.getOrPut(section) { mutableListOf() }
                repeat(blanks) { lines.add("") }
                blanks = 0
                lines.add(text)
                last = section
            }
            if (blanks > 0) {
                val tail = rows.getValue(last)
                repeat(blanks) { tail.add("") }
            }
        } else if (editing) {
            rows[Section.TITLE] = mutableListOf("SKYBLOCK")
            rows[Section.AREA] = mutableListOf("Your Island")
            rows[Section.PURSE] = mutableListOf("Purse: 12,345")
            rows[Section.BITS] = mutableListOf("Bits: 500")
        }
        if (enabledTab.isNotEmpty() && level != null) {
            for ((section, lines) in TabSections.read()) {
                if (section == Section.BANK && lines.isNotEmpty()) {
                    BankTracker.fromTab(lines.first())
                    continue
                }
                if (section.name in enabledTab && section !in rows) rows[section] = lines.toMutableList()
            }
        }
        if (Section.BANK !in rows && level != null && element.look.value(Section.BANK.part, StyleProp.TAB_BALANCE) != "false") {
            BankTracker.line()?.let { rows[Section.BANK] = mutableListOf(it) }
        }
        val look = element.look
        for (section in customHeadTail) {
            val text = look.value(section.part, StyleProp.CUSTOM_TEXT)?.take(80)?.trim()
            if (!text.isNullOrEmpty()) {
                val lines = rows.getOrPut(section) { mutableListOf() }
                val start = lines.indexOfFirst { it.isNotEmpty() }
                if (start < 0) lines.add(text) else lines[start] = text
            }
        }
        val custom = look.value(Section.CUSTOM.part, StyleProp.CUSTOM_TEXT)?.take(240)?.trim()
        if (!custom.isNullOrEmpty()) {
            val parts = custom.split('|').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.isNotEmpty()) rows[Section.CUSTOM] = parts.toMutableList()
        }
        if (look.value(Section.PURSE.part, StyleProp.HIDE_DUNGEON) == "true" &&
            rows.values.any { lines -> lines.any(LineFormat::inDungeon) }
        ) rows.remove(Section.PURSE)
        if (look.value(Section.SLAYER.part, StyleProp.HIDE_OUTSIDE_SLAYER) == "true" &&
            rows[Section.AREA]?.none(LineFormat::inSlayerArea) == true
        ) rows.remove(Section.SLAYER)
        if (look.value(Section.EVENT.part, StyleProp.SORT_EVENTS) != "false") {
            rows[Section.EVENT]?.takeIf { it.size > 1 }?.sortBy(LineFormat::eventPriority)
        }
        val globalCompact = display[StyleProp.COMPACT.key] == "true"
        val ordered = order.flatMap { section ->
            val values = look.source[section.part]
            if (section.name in hidden) emptyList() else rows[section].orEmpty().mapNotNull { line ->
                if (values?.get(StyleProp.PERKS.key) == "false" && LineFormat.perk(line)) return@mapNotNull null
                if (values?.get(StyleProp.SHOW_LEADER.key) == "false" && line.startsWith("Party Leader:", true)) return@mapNotNull null
                val compact = when (values?.get(StyleProp.COMPACT.key)) {
                    "true" -> true
                    "false" -> false
                    else -> globalCompact && section in compactable
                }
                val formatted = when {
                    section == Section.TIME && values?.get(StyleProp.CLOCK_24.key) == "true" -> LineFormat.clock(line)
                    section == Section.DATE && values != null -> LineFormat.date(line, values[StyleProp.DATE_ORDER.key])
                    section == Section.PET && values?.get(StyleProp.SHOW_LEVEL.key) == "false" -> LineFormat.withoutLevel(line)
                    section == Section.OTHER && values?.get(StyleProp.MARK_UNKNOWN.key) == "true" && line.isNotEmpty() -> "[?] $line"
                    compact -> LineFormat.compact(line)
                    else -> line
                }
                val label = values?.get(StyleProp.PREFIX.key)?.trim()?.take(40).orEmpty()
                val rename = if (section == Section.PURSE && formatted.startsWith("Piggy:") &&
                    values?.get(StyleProp.PIGGY_LABEL.key) == "purse" && label.isEmpty()
                ) "Purse" else label
                section to if (section.hasLabel) LineFormat.label(formatted, rename) else formatted
            }
        }
        val visible = if (separators == "one" || separators == "all") {
            val trim = display[StyleProp.TRIM_EDGES.key] != "false"
            val result = ArrayList<Pair<Section, String>>()
            for (row in ordered) {
                if (row.second.isEmpty() && (trim && result.isEmpty() || separators == "one" && result.lastOrNull()?.second == "")) continue
                result.add(row)
            }
            if (trim) while (result.lastOrNull()?.second == "") result.removeAt(result.lastIndex)
            result
        } else ordered
        if (visible == previous) return
        previous = visible
        if (visible.isEmpty()) return element.clear()
        val shared = look.css(Looks.ROWS)
        val title = shared + "text-align: center;"
        element.update {
            div(className = "sidebar", style = look.css(Looks.FRAME), key = look.revision) {
                for ((section, text) in visible) {
                    if (text.isEmpty()) {
                        div(style = "height: 5px; flex-shrink: 0;") {}
                        continue
                    }
                    val base = if (section == Section.TITLE) title else shared
                    val season = if (section == Section.DATE && look.value(section.part, StyleProp.COLORED_MONTH) == "true") {
                        LineFormat.season(text)
                    } else ""
                    div(className = section.name.lowercase(), style = base + look.css(section.part) + season) { +text }
                }
            }
        }
    }

    fun handleClick(mouseX: Double, mouseY: Double, shift: Boolean): Boolean {
        if (!replacing || element.hidden || !element.present) return false
        val display = element.look.source[Looks.DISPLAY]
        if (display?.get(StyleProp.CLICK_ACTIONS.key) == "false" || display?.get(StyleProp.HIDE_CHAT.key) == "true") return false
        val rows = previous ?: return false
        val rx = element.renderX
        val ry = element.renderY
        if (mouseX < rx || mouseX > rx + element.drawnWidth || mouseY < ry || mouseY > ry + element.drawnHeight) return false
        val box = element.editorBox ?: return false
        val children = box.children
        val localY = ((mouseY - ry) / element.scale).toFloat()
        var index = -1
        for (i in children.indices) {
            val child = children[i] as? Element ?: continue
            val rect = child.getBoundingClientRect()
            if (localY >= rect.y && localY <= rect.bottom) {
                index = i
                break
            }
        }
        if (index !in rows.indices) return false
        val (section, text) = rows[index]
        if (text.isEmpty()) return false
        val mc = Minecraft.getInstance()
        if (shift) {
            mc.keyboardHandler.clipboard = text
            return true
        }
        val command = clickCommand(section) ?: return false
        mc.player?.connection?.sendCommand(command)
        return true
    }

    private fun clickCommand(section: Section) = when (section) {
        Section.PET -> "pets"
        Section.BANK -> "bank"
        Section.SLAYER, Section.SLAYER_LEVEL -> "slayer"
        Section.EVENT, Section.MAYOR, Section.MINISTER -> "calendar"
        Section.PARTY -> "pl"
        Section.PROFILE -> "profiles"
        Section.PURSE -> "bz"
        Section.BITS, Section.BITS_AVAILABLE -> "sbmenu"
        Section.AREA -> "warp"
        Section.OBJECTIVE -> "quests"
        else -> null
    }

    private fun classify(line: String, group: Section) = when {
        line.contains("hypixel.net", true) -> Section.FOOTER
        line.startsWith("Purse:") || line.startsWith("Piggy:") -> Section.PURSE
        line.startsWith("Bits Available:", true) -> Section.BITS_AVAILABLE
        line.startsWith("Gems:") -> Section.GEMS
        line.startsWith("Bits:") -> Section.BITS
        line.startsWith("Bank:") -> Section.BANK
        line.startsWith("Objective", true) -> Section.OBJECTIVE
        line.contains("Slayer Quest", true) -> Section.SLAYER
        LineFormat.isEvent(line) -> Section.EVENT
        line.startsWith('\u23e3') || line.startsWith('\u0444') -> Section.AREA
        date.containsMatchIn(line) -> Section.DATE
        time.containsMatchIn(line) -> Section.TIME
        else -> group
    }

    private companion object {
        val tabBalances = listOf(Section.BANK, Section.GEMS, Section.BITS_AVAILABLE)
        val compactable = setOf(Section.PURSE, Section.BANK, Section.GEMS, Section.BITS, Section.BITS_AVAILABLE, Section.POWDER)
        val customHeadTail = listOf(Section.TITLE, Section.FOOTER)
        val comparator = compareByDescending<PlayerScoreEntry> { it.value() }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.owner() }
        val date = Regex("""\d+/\d+/\d+|Spring|Summer|Autumn|Winter""")
        val gain = Regex("""\h*\(\+[\d,.]+[kKmMbB]?\)""")
        val time = Regex("""\d+:\d+(?:am|pm)""", RegexOption.IGNORE_CASE)
        fun clean(value: String) = LineFormat.stripFormatting(value).trim()
    }
}
