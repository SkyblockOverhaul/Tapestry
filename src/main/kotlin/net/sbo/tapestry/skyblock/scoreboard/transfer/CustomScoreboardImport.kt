package net.sbo.tapestry.skyblock.scoreboard.transfer

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import java.io.StringReader
import java.nio.file.Files
import java.nio.file.Path
import net.fabricmc.loader.api.FabricLoader
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.library.LibraryFiles
import net.sbo.tapestry.library.TextureLibrary
import net.sbo.tapestry.skyblock.scoreboard.EventKind
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.scoreboard.Sidebar
import net.sbo.tapestry.style.HiddenColors
import net.sbo.tapestry.style.Looks

/**
 * Turns the settings of the mod Custom Scoreboard into the ones of this scoreboard. It only reads the file of that mod.
 * The look, the order and every option are replaced, so the board starts from the defaults and not from what it was before.
 */
internal object CustomScoreboardImport {
    /** Its size does not matter, the edge the user chose stays in place when the real one is known. */
    private const val DRAFT = 100f
    private const val WHITE = "#ffffffff"
    private const val PREFIXES = "Prefix"
    private const val WIDGET = "TABLIST_"

    /** The title of that mod while it shows neither the one of Hypixel nor an own one. */
    private const val PLAIN_TITLE = "&e&lSkyBlock"
    private val corners = linkedMapOf(
        StyleProp.BORDER_TOP_LEFT to "TopLeft", StyleProp.BORDER_TOP_RIGHT to "TopRight", StyleProp.BORDER_BOTTOM_LEFT to "BottomLeft", StyleProp.BORDER_BOTTOM_RIGHT to "BottomRight"
    )
    private val file: Path get() = FabricLoader.getInstance().configDir.resolve("customscoreboard/config.jsonc")
    val present get() = Files.isRegularFile(file)

    /** @property missing What this scoreboard cannot do, in words for the user. */
    class Result(val settings: EditorSettings, val place: HudLayout, val missing: List<String>)

    private val sections = mapOf(
        "EVENTS" to Section.EVENT, "IRL_TIME" to Section.CLOCK, "PLAYER_COUNT" to Section.PLAYERS, "SKYBLOCK_LEVEL" to Section.LEVEL,
        "COOKIE_BUFF" to Section.COOKIE, "CHUNKED_STATS" to Section.STATS, "MAXWELL_POWER" to Section.POWER, "MAXWELL_TUNINGS" to Section.TUNINGS,
        "UNKNOWN_LINE" to Section.OTHER, "COPPER" to Section.BRASS
    )

    /** The names of the labels there, without their ending, and the sections here. */
    private val labels = mapOf(
        "purse" to Section.PURSE, "bank" to Section.BANK, "motes" to Section.MOTES, "bits" to Section.BITS, "brass" to Section.BRASS, "sowdust" to Section.SOWDUST,
        "kernels" to Section.KERNELS, "heat" to Section.HEAT, "cold" to Section.COLD, "northStars" to Section.NORTH_STARS, "soulflow" to Section.SOULFLOW,
        "gems" to Section.GEMS, "cookieBuff" to Section.COOKIE, "pet" to Section.PET, "godPotion" to Section.GOD_POTION, "maxwellPower" to Section.POWER,
        "maxwellTuning" to Section.TUNINGS, "playerCount" to Section.PLAYERS
    )

    /** The colors of Minecraft the values have there. */
    private val colors = mapOf(
        Section.PURSE to "#ffaa00ff", Section.BANK to "#ffaa00ff", Section.MOTES to "#ff55ffff", Section.BITS to "#55ffffff", Section.BRASS to "#ff5555ff",
        Section.SOWDUST to "#00aa00ff", Section.GEMS to "#55ff55ff", Section.KERNELS to "#ffff55ff", Section.NORTH_STARS to "#ff55ffff", Section.HEAT to "#ff5555ff",
        Section.COLD to "#55ffffff", Section.SOULFLOW to "#00aaaaff", Section.COOKIE to "#ff55ffff", Section.GOD_POTION to "#ff5555ff", Section.PLAYERS to "#5555ffff",
        Section.POWER to "#55ff55ff", Section.LOBBY to "#aaaaaaff", Section.TIME to "#aaaaaaff", Section.CLOCK to "#aaaaaaff", Section.DATE to WHITE,
        Section.ISLAND to "#55ff55ff", Section.AREA to "#55ffffff", Section.FOOTER to "#ffff55ff", Section.TITLE to "#ffaa00ff", Section.OBJECTIVE to WHITE,
        Section.SLAYER to WHITE, Section.EVENT to WHITE, Section.OTHER to WHITE, Section.SLAYER_STATS to WHITE, Section.LEVEL to "#55ffffff", Section.STATS to WHITE,
        Section.WIDGETS to WHITE, Section.WIDGETS_2 to WHITE, Section.WIDGETS_3 to WHITE, Section.WIDGETS_4 to WHITE,
        Section.PARTY to WHITE, Section.TUNINGS to WHITE, Section.QUIVER to WHITE, Section.POWDER to "#55ffffff", Section.PROFILE to "#ffff55ff",
        Section.PET to "#ffaa00ff", Section.MAYOR to "#ffff55ff", Section.MINISTER to "#ffff55ff"
    )

    private val dates = mapOf(
        "ISO_YYYYMMDD" to "iso", "YEAR_MONTH_DAY" to "ymd", "US_SLASH_MMDDYYYY" to "us", "US_DASH_MMDDYYYY" to "us-dash", "UK_DDMMYYYY" to "uk",
        "UK_DASH_DDMMYYYY" to "uk-dash", "DAY_MONTH_YEAR" to "long", "DAY_MONTH_YEAR_SHORT" to "short", "FULL_MONTH_DAY_YEAR" to "us-long", "SHORT_MONTH_DAY_YEAR" to "us-short"
    )

    /** Throws when the file is missing or no settings of that mod. */
    fun load(own: EditorSettings) = convert(Files.readString(file), own, ::copyPicture)

    /** Without a chosen file that mod takes one of two names from its own folder. Returns the name in the image folder of Tapestry, or null. */
    private fun copyPicture(path: String): String? = try {
        val source = listOfNotNull(path.ifEmpty { null }?.let(Path::of), file.resolveSibling("scoreboard.gif"), file.resolveSibling("scoreboard.png")).firstOrNull { Files.isRegularFile(it) }
        source?.takeIf { TextureLibrary.accepts(it) }?.let { LibraryFiles.copyInto(TextureLibrary.dir, it, it.fileName.toString()) }
    } catch (error: Exception) {
        logger.warn("Cannot copy the background of Custom Scoreboard", error)
        null
    }

    /** @param picture Takes over an image file and returns its new name, or null when that is not possible. */
    fun convert(text: String, own: EditorSettings, picture: (path: String) -> String? = { null }): Result {
        val root = JsonParser.parseReader(JsonReader(StringReader(text)).apply { strictness = Strictness.LENIENT }).asJsonObject
        return Import(root, own, picture).run()
    }

    /** One run. It collects the style values and the names of what it could not take over. */
    private class Import(private val root: JsonObject, private val own: EditorSettings, private val picture: (path: String) -> String?) {
        /** Older files have these settings outside of their group. */
        private val layout = root.part("customization").takeIf { it.has(LINES) } ?: root
        private val lines = root.part("line_modification")
        private val back = root.part("Background")
        private val styles = LinkedHashMap<String, LinkedHashMap<String, String>>()
        private val missing = ArrayList<String>()
        private val widgets = ArrayList<String>()

        private fun put(part: String, prop: StyleProp, value: String) {
            styles.getOrPut(part) { LinkedHashMap() }[prop.key] = value
        }

        private fun put(section: Section, prop: StyleProp, value: String) = put(section.part, prop, value)

        private fun copy(from: JsonObject, key: String, section: Section, prop: StyleProp, turned: Boolean = false) {
            val value = from.flag(key) ?: return
            put(section, prop, (value != turned).toString())
        }

        fun run(): Result {
            require(layout.has(LINES)) { "No lines in the settings of Custom Scoreboard" }
            val shown = order()
            look()
            texts()
            options()
            background()
            val settings = own.copy(
                customScoreboard = true, scoreOrder = Section.ordered(shown.map { it.name }).map { it.name },
                hiddenSections = Section.entries.filter { !it.optional && it !in shown && it != Section.CUSTOM }.mapTo(LinkedHashSet()) { it.name },
                tabSections = shown.filter { it.optional }.mapTo(LinkedHashSet()) { it.name },
                showCoinGains = lines.flag("showCurrencyGain") ?: true,
                eventOrder = layout.names("events").filter { name -> EventKind.entries.any { it.name == name } },
                hiddenEvents = if (layout.has("events")) EventKind.entries.map { it.name }.toSet() - layout.names("events").toSet() - EventKind.OTHER.name else emptySet(),
                boardStats = layout.names("chunkedStats"),
                boardWidgets = widgets.distinct(),
                styles = own.styles + (Sidebar.ID to styles),
                hiddenColors = HiddenColors.filter(own.hiddenColors) { it != Sidebar.ID }
            )
            return Result(settings, place(), missing.distinct())
        }

        /** The sections in their order. A separator there becomes a blank line above the next section. */
        private fun order(): List<Section> {
            val result = ArrayList<Section>()
            var gap = false
            for (name in layout.names(LINES).map { it.uppercase() }) {
                if (name.startsWith("SEPARATOR")) {
                    gap = true
                    continue
                }
                val section = if (name.startsWith(WIDGET)) widget(name, result, gap) else sections[name] ?: Section.entries.firstOrNull { it.name == name }
                if (section == null) {
                    missing += name.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase)
                    continue
                }
                if (section in result) continue
                result += section
                if (section == Section.MAYOR && lines.word("ministerDisplay") == "FULL") result += Section.MINISTER
                if (gap) put(section, StyleProp.GAP_ABOVE, "true")
                gap = false
            }
            return result
        }

        /** Widgets right below each other share one section, others get their own place. */
        private fun widget(name: String, before: List<Section>, gap: Boolean): Section {
            val used = before.count { it in Section.widgets }
            val section = before.lastOrNull()?.takeIf { it in Section.widgets && !gap } ?: Section.widgets.getOrNull(used) ?: Section.widgets.last()
            widgets += section.widgetPlace + name.removePrefix(WIDGET).lowercase().replace('_', '-')
            return section
        }

        private fun look() {
            val rows = Looks.ROWS
            put(rows, StyleProp.FONT, "minecraft")
            put(rows, StyleProp.SIZE, "8")
            put(rows, StyleProp.SHADOW, (root.flag("text_shadow") ?: true).toString())
            side(layout.word("defaultTextAlignment"))?.let { put(rows, StyleProp.ALIGN, it) }
            val format = lines.word("number_display_format") ?: "TEXT_COLOR_NUMBER"
            if (format.startsWith("COLOR_NUMBER")) put(rows, StyleProp.BOARD_LABEL, "after")
            if (format == "TEXT_COLOR_NUMBER" || format == "COLOR_NUMBER_RESET_TEXT") put(rows, StyleProp.LABEL_COLOR, WHITE)
            for ((section, color) in colors) put(section, StyleProp.COLOR, color)
            val display = Looks.DISPLAY
            put(display, StyleProp.SEPARATORS, "off")
            put(display, StyleProp.SERVER_COLORS, "true")
            put(Section.KERNELS, StyleProp.KEEP_VALUE, "true")
            put(display, StyleProp.COMPACT, (lines.word("number_format") == "SHORT").toString())
            root.flag("hideWhenTab")?.let { put(display, StyleProp.HIDE_TAB, it.toString()) }
            root.flag("hideWhenChat")?.let { put(display, StyleProp.HIDE_CHAT, it.toString()) }
            root.flag("hideWhenF3")?.let { put(display, StyleProp.HIDE_DEBUG, it.toString()) }
            root.flag("outsideSkyBlock")?.let { put(display, StyleProp.OUTSIDE_SKYBLOCK, it.toString()) }
            root.flag("updateEveryTick")?.let { put(display, StyleProp.EVERY_TICK, it.toString()) }
            root.flag("actions")?.let { put(display, StyleProp.CLICK_ACTIONS, it.toString()) }
            lines.flag("showActiveOnly")?.let { put(display, StyleProp.HIDE_ZERO, it.toString()) }
        }

        private fun texts() {
            for ((name, section) in listOf("title" to Section.TITLE, "footer" to Section.FOOTER)) {
                side(layout.word(name + "Alignment"))?.let { put(section, StyleProp.ALIGN, it) }
                val own = layout.flag(name + "UseCustomText") == true
                if (section == Section.TITLE && layout.flag("useHypixelTitle") == true) continue
                val plain = if (section == Section.TITLE && layout.flag("useHypixelTitle") == false) PLAIN_TITLE else ""
                (if (own) text(name) else "").ifEmpty { plain }.ifEmpty { null }?.let { put(section, StyleProp.CUSTOM_TEXT, it) }
            }
            if (layout.flag("footerUseCustomText") == true) text("alphaFooter").ifEmpty { null }?.let { put(Section.FOOTER, StyleProp.ALPHA_TEXT, it) }
            put(Section.TITLE, StyleProp.TITLE_OUTSIDE, (layout.flag("useCustomTitleOutsideSkyBlock") == true).toString())
            if (layout.flag("enableCustomPrefixes") == true) for ((name, section) in labels) {
                written(name + PREFIXES).firstOrNull()?.trim()?.ifEmpty { null }?.let { put(section, StyleProp.PREFIX, it) }
            }
        }

        private fun text(name: String) = written(name + "Text").dropLastWhile { it.isBlank() }.joinToString(" | ").trim()

        /** The lines of an own text. An older file has one text with line breaks and color codes. */
        private fun written(key: String) =
            if (layout.get(key) is JsonArray) layout.names(key).map { TagText.convert(it) { missing += "Color gradients" } } else layout.word(key)?.lines()?.map(TagText::codes).orEmpty()

        private fun options() {
            dates[lines.word("dateFormat")]?.let { put(Section.LOBBY, StyleProp.DATE_ORDER, it) }
            copy(lines, "dateInLobbyCode", Section.LOBBY, StyleProp.LOBBY_DATE)
            copy(lines, "time24hFormat", Section.TIME, StyleProp.CLOCK_24)
            copy(lines, "time24hFormat", Section.CLOCK, StyleProp.CLOCK_24)
            copy(lines, "includeMinutes", Section.TIME, StyleProp.TIME_MINUTES)
            copy(lines, "smoothTime", Section.TIME, StyleProp.SMOOTH_TIME)
            copy(lines, "colored_month", Section.DATE, StyleProp.COLORED_MONTH)
            for (section in listOf(Section.DATE, Section.TIME, Section.CLOCK, Section.ISLAND, Section.AREA, Section.PROFILE)) copy(lines, "indentLocationTimeLines", section, StyleProp.INDENT)
            copy(lines, "bits_available", Section.BITS, StyleProp.BITS_TOTAL)
            copy(lines, "gemsAlwaysCompact", Section.GEMS, StyleProp.COMPACT)
            copy(lines, "bankAlwaysCompact", Section.BANK, StyleProp.COMPACT)
            put(Section.BANK, StyleProp.BANK_LAYOUT, when (lines.word("coopBankLayout")) { "PERSONAL_COOP" -> "personal"; "COMBINED" -> "sum"; else -> "coop" })
            put(Section.PURSE, StyleProp.PIGGY_LABEL, if (lines.flag("piggy") == true) "server" else "purse")
            copy(lines, "gemsCommunityCenter", Section.GEMS, StyleProp.GEMS_AREA)
            copy(lines, "hidePurseInDungeons", Section.PURSE, StyleProp.HIDE_DUNGEON)
            copy(lines, "hidePurseInDungeons", Section.BANK, StyleProp.HIDE_DUNGEON)
            copy(lines, "slayerLevel", Section.SLAYER_STATS, StyleProp.SLAYER_SHOW_LEVEL)
            copy(lines, "hideSlayerOutsideSlayerAreas", Section.SLAYER, StyleProp.HIDE_OUTSIDE_SLAYER)
            copy(lines, "magicalPower", Section.POWER, StyleProp.SHOW_MP)
            copy(lines, "color_arrow", Section.QUIVER, StyleProp.ARROW_COLOR)
            put(Section.QUIVER, StyleProp.ARROW_PERCENT, (lines.word("arrow_display") == "PERCENTAGE").toString())
            put(Section.POWDER, StyleProp.POWDER_SHOW, lines.word("powderDisplay")?.lowercase() ?: "current")
            copy(lines, "party_everywhere", Section.PARTY, StyleProp.PARTY_EVERYWHERE)
            copy(lines, "party_leader", Section.PARTY, StyleProp.SHOW_LEADER)
            lines.number("max_party")?.let { put(Section.PARTY, StyleProp.PARTY_MAX, it.toString()) }
            put(Section.PROFILE, StyleProp.BOARD_LABEL, "off")
            put(Section.PET, StyleProp.PET_DETAIL, "true")
            if (lines.flag("petPrefix") == false) put(Section.PET, StyleProp.BOARD_LABEL, "off")
            mayor()
            copy(lines, "all_events", Section.EVENT, StyleProp.ALL_EVENTS)
            copy(lines, "separatorBetweenEvents", Section.EVENT, StyleProp.EVENT_GAPS)
            copy(lines, "showEventPrefix", Section.EVENT, StyleProp.EVENT_PREFIX)
            copy(lines, "tablistEventsInDungeon", Section.EVENT, StyleProp.EVENT_DUNGEON)
            copy(lines, "hypixel_powder", Section.EVENT, StyleProp.EVENT_POWDER)
            copy(lines, "addBetterTogetherTitle", Section.EVENT, StyleProp.TOGETHER)
            put(Section.EVENT, StyleProp.FLIGHT_LETTERS, (lines.word("flightDurationFormat") == "LETTERS").toString())
            put(Section.EVENT, StyleProp.EVENT_TAB, "true")
            put(Section.EVENT, StyleProp.EVENT_VOTES, "false")
            layout.number("statsPerLine")?.let { put(Section.STATS, StyleProp.STATS_ROW, it.toString()) }
            layout.number("lineSpacing")?.let { put(Looks.FRAME, StyleProp.GAP, it.toString()) }
        }

        private fun mayor() {
            val perks = lines.word("mayorPerksDisplay") ?: "ALL"
            for (section in listOf(Section.MAYOR, Section.MINISTER)) {
                put(section, StyleProp.PERKS, (perks == "ALL").toString())
                put(section, StyleProp.BOARD_LABEL, "off")
                copy(lines, "showFoxyEvent", section, StyleProp.FOXY_EVENT)
            }
            put(Section.MAYOR, StyleProp.PERK_COUNT, (perks == "COUNT").toString())
            put(Section.MAYOR, StyleProp.MAYOR_BOTH, (lines.word("ministerDisplay") == "COMPACT").toString())
            copy(lines, "mayor_time", Section.MAYOR, StyleProp.MAYOR_TIME)
            copy(lines, "showJerryInMinister", Section.MAYOR, StyleProp.JERRY_GUEST)
        }

        private fun background() {
            val frame = Looks.FRAME
            val on = back.flag("enabled") ?: true
            put(frame, StyleProp.BACKGROUND, if (on) StyleProp.color(back.number("color") ?: 0x55000000) else "#00000000")
            back.number("padding")?.let { put(frame, StyleProp.PADDING, it.toString()) }
            back.number("radius")?.let { put(frame, StyleProp.RADIUS, it.toString()) }
            back.number("minWidth")?.let { put(frame, StyleProp.MIN_WIDTH, it.coerceAtMost(StyleProp.MIN_WIDTH.max).toString()) }
            back.number("minHeight")?.let { put(frame, StyleProp.MIN_HEIGHT, it.coerceAtMost(StyleProp.MIN_HEIGHT.max).toString()) }
            put(frame, StyleProp.BORDER_WIDTH, (if (on && back.flag("borderEnabled") == true) back.number("borderSize") ?: 1 else 0).toString())
            val found = corners.mapValues { (_, name) -> StyleProp.color(back.number("borderColor$name") ?: -1) }
            put(frame, StyleProp.BORDER_COLOR, found.values.first())
            if (found.values.distinct().size > 1) {
                put(frame, StyleProp.BORDER_SIDES, StyleProp.CORNERS)
                for ((prop, color) in found) put(frame, prop, color)
            }
            put(frame, StyleProp.BLUR, (on && back.flag("blurEnabled") == true).toString())
            if (on && back.flag("imageBackground") == true) image()
        }

        private fun image() {
            val name = picture(back.word("customImageFile").orEmpty())
            if (name == null) {
                missing += "Background image, add it again with Image in the Frame tab"
                return
            }
            put(Looks.FRAME, StyleProp.IMAGE, name)
            back.number("imageBackgroundTransparency")?.let { put(Looks.FRAME, StyleProp.IMAGE_ALPHA, it.coerceIn(StyleProp.IMAGE_ALPHA.min, StyleProp.IMAGE_ALPHA.max).toString()) }
        }

        /** An aligned board gets a draft size, and the edge it is aligned to stays when the real size comes. */
        private fun place(): HudLayout {
            val position = layout.part("position")
            val scale = ((layout.get("scale")?.asFloat ?: 1f) * (position.get("scale")?.asFloat ?: 1f)).coerceIn(0.5f, 5f)
            val border = if (back.flag("enabled") != false && back.flag("borderEnabled") == true) back.number("borderSize") ?: 1 else 0
            val inset = ((back.number("padding") ?: 0) + border) * scale
            val margin = back.number("margin") ?: 0
            val (x, sideX, column) = axis(layout.word("horizontal_alignment") ?: "RIGHT", "LEFT", "RIGHT", position.number("x") ?: 0, inset, margin, "left", "right", scale)
            val (y, sideY, row) = axis(layout.word("vertical_alignment") ?: "CENTER", "TOP", "BOTTOM", position.number("y") ?: 0, inset, margin, "top", "bottom", scale)
            put(Looks.FRAME, StyleProp.GROW_X, sideX)
            put(Looks.FRAME, StyleProp.GROW_Y, sideY)
            val anchor = Anchor.entries.first { it.horizontal == column && it.vertical == row }
            return HudLayout(anchor, x, y, scale, width = DRAFT, height = DRAFT)
        }

        private fun axis(mode: String, first: String, last: String, free: Int, inset: Float, margin: Int, start: String, end: String, scale: Float) = when (mode) {
            first -> Triple(margin.toFloat(), start, 0f)
            last -> Triple(-DRAFT * scale - margin, end, 1f)
            "CENTER" -> Triple(-DRAFT * scale / 2f, "center", 0.5f)
            else -> Triple(free - inset, start, if (free < 0) 1f else 0f)
        }

        private fun side(name: String?) = when (name) { "START" -> "left"; "CENTER" -> "center"; "END" -> "right"; else -> null }
    }

    private const val LINES = "appearance"

    private fun JsonObject.part(key: String): JsonObject = get(key) as? JsonObject ?: JsonObject()

    private fun JsonObject.flag(key: String) = get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean

    private fun JsonObject.word(key: String) = get(key)?.takeIf { it.isJsonPrimitive }?.asString

    private fun JsonObject.number(key: String) = get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt

    private fun JsonObject.names(key: String) = (get(key) as? JsonArray)?.map { it.asString }.orEmpty()
}
