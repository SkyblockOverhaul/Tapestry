package net.sbo.tapestry.skyblock.scoreboard.transfer

import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.scoreboard.Sidebar
import net.sbo.tapestry.skyblock.scoreboard.source.BoardMemory
import net.sbo.tapestry.skyblock.scoreboard.source.BoardSources
import net.sbo.tapestry.skyblock.scoreboard.source.PowerStones
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CustomScoreboardImportTest {
    private val text = """{
        // A comment
        "text_shadow": true, "hideWhenTab": true,
        "customization": {
            "appearance": ["TITLE", "LOBBY", "SEPARATOR", "PURSE", "BANK", "PLAYER_COUNT", "SOULFLOW", "SEPARATOR_1", "MAYOR", "PARTY", "TABLIST_FIRE_SALE", "unknown_line", "SOMETHING_NEW"],
            "events": ["SPOOKY", "MINING"], "tablistLines": ["FIRE_SALE"], "chunkedStats": ["PURSE", "BITS"], "statsPerLine": 2,
            "titleUseCustomText": true, "titleText": ["<light_purple>My board</light_purple>"], "enableCustomPrefixes": true, "pursePrefix": ["<gold>Coins:"],
            "defaultTextAlignment": "END", "vertical_alignment": "CENTER", "horizontal_alignment": "RIGHT", "scale": 1.0, "position": {"x": -5, "y": 3, "scale": 1.0}
        },
        "Background": {"enabled": true, "color": 1426063360, "padding": 5, "radius": 5, "borderEnabled": true, "borderSize": 1, "borderColorTopLeft": -14474461, "borderColorTopRight": -1, "blurEnabled": true},
        "line_modification": {"time24hFormat": true, "number_display_format": "TEXT_COLOR_NUMBER", "showCurrencyGain": true, "ministerDisplay": "FULL", "mayorPerksDisplay": "ALL", "dateFormat": "UK_DDMMYYYY"}
    }"""

    @Test
    fun takesOverTheLines() {
        val settings = CustomScoreboardImport.convert(text, EditorSettings()).settings
        val order = settings.scoreOrder
        assertTrue(order.indexOf("PURSE") < order.indexOf("BANK") && order.indexOf("BANK") < order.indexOf("PLAYERS") && order.indexOf("PLAYERS") < order.indexOf("MAYOR"))
        assertEquals(setOf("PLAYERS", "SOULFLOW", "MAYOR", "MINISTER", "PARTY", "WIDGETS"), settings.tabSections)
        assertTrue(settings.customScoreboard && settings.showCoinGains)
        assertTrue("BITS" in settings.hiddenSections && "PURSE" !in settings.hiddenSections && "OTHER" !in settings.hiddenSections)
        assertEquals(listOf("SPOOKY", "MINING"), settings.eventOrder)
        assertTrue("RIFT" in settings.hiddenEvents && "MINING" !in settings.hiddenEvents)
        assertEquals(listOf("fire-sale"), settings.boardWidgets)
    }

    @Test
    fun takesOverTheLook() {
        val result = CustomScoreboardImport.convert(text, EditorSettings())
        val style = result.settings.styles.getValue(Sidebar.ID)
        assertEquals("&dMy board", style.getValue(Section.TITLE.part)["customText"])
        assertEquals("&6Coins:", style.getValue(Section.PURSE.part)["prefix"])
        assertEquals("true", style.getValue(Section.PURSE.part)["gapAbove"])
        assertEquals("#00000055", style.getValue("frame")["background"])
        assertEquals("right" to "center", style.getValue("frame").let { it["growX"] to it["growY"] })
        assertEquals("uk", style.getValue(Section.LOBBY.part)["dateOrder"])
        assertEquals(Anchor.RIGHT, result.place.anchor)
        assertEquals(listOf("Something new"), result.missing)
        assertEquals(listOf("true", "corners", "#232323ff", "#ffffffff"), listOf("blur", "borderSides", "borderTopLeft", "borderTopRight").map { style.getValue("frame")[it] })
    }

    @Test
    fun forgetsTheHiddenColorsOfTheOldLook() {
        val chat = "minecraft:chat|frame|background"
        val own = EditorSettings(hiddenColors = setOf("${Sidebar.ID}|rows|color", chat))
        assertEquals(setOf(chat), CustomScoreboardImport.convert(text, own).settings.hiddenColors)
    }

    private fun style(text: String, picture: (String) -> String? = { null }) =
        CustomScoreboardImport.convert(text, EditorSettings(), picture).settings.styles.getValue(Sidebar.ID)

    @Test
    fun takesOverTitlesAndPictures() {
        val style = style("""{
            "customization": {"appearance": ["TITLE"], "useHypixelTitle": false, "titleUseCustomText": true, "titleText": ["<light_purple>One</light_purple>", "Two"], "useCustomTitleOutsideSkyBlock": true,
                "footerUseCustomText": true, "footerText": ["Main"], "alphaFooterText": ["Test", "server"]},
            "Background": {"imageBackground": true, "imageBackgroundTransparency": 90, "customImageFile": "C:/moving.gif"},
            "line_modification": {"showJerryInMinister": false}
        }""") { it.substringAfterLast('/') }
        assertEquals("&dOne | Two" to "true", style.getValue(Section.TITLE.part).let { it["customText"] to it["titleOutside"] })
        assertEquals("Main" to "Test | server", style.getValue(Section.FOOTER.part).let { it["customText"] to it["alphaText"] })
        assertEquals("moving.gif" to "90", style.getValue("frame").let { it["image"] to it["imageAlpha"] })
        assertEquals("false", style.getValue(Section.MAYOR.part)["jerryGuest"])
    }

    @Test
    fun theTitleOfHypixelWins() {
        assertEquals(null, style("""{"customization": {"appearance": ["TITLE"], "useHypixelTitle": true, "titleUseCustomText": true, "titleText": ["Mine"]}}""").getValue(Section.TITLE.part)["customText"])
        assertEquals("&e&lSkyBlock", style("""{"customization": {"appearance": ["TITLE"], "useHypixelTitle": false, "titleText": ["Unused"]}}""").getValue(Section.TITLE.part)["customText"])
    }

    @Test
    fun aFileWithoutLinesIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { CustomScoreboardImport.convert("{}", EditorSettings()) }
    }

    @Test
    fun readsOldFiles() {
        val result = CustomScoreboardImport.convert("""{"appearance": ["TITLE", "PURSE"], "titleUseCustomText": true, "titleText": "&&6One\nTwo", "scale": 2.0}""", EditorSettings())
        assertFalse("PURSE" in result.settings.hiddenSections)
        assertTrue("BANK" in result.settings.hiddenSections && result.settings.hiddenEvents.isEmpty())
        assertEquals("&6One | Two", result.settings.styles.getValue(Sidebar.ID).getValue(Section.TITLE.part)["customText"])
        assertEquals(2f, result.place.scale)
    }

    @Test
    fun putsTheWidgetsInTheirPlace() {
        val result = CustomScoreboardImport.convert("""{"customization": {"appearance": ["TITLE", "TABLIST_FIRE_SALE", "FOOTER"]}}""", EditorSettings())
        val order = result.settings.scoreOrder
        assertTrue(order.indexOf("WIDGETS") < order.indexOf("FOOTER") && result.missing.isEmpty())
        assertEquals(listOf("fire-sale"), result.settings.boardWidgets)
        val known = mapOf("fire-sales" to listOf("Fire Sales: 1"), "agatha-s-contest" to listOf("Agatha's Contest"))
        assertEquals(listOf("Agatha's Contest", "Fire Sales: 1"), BoardSources.widgetLines(listOf("agatha-contest", "fire-sale", "pet"), known))
    }

    @Test
    fun turnsTagsIntoCodes() {
        var unknown = 0
        fun convert(text: String) = TagText.convert(text) { unknown++ }
        assertEquals("&6My &lboard", convert("<gold>My <bold>board</bold></gold>"))
        assertEquals("&lA &c&lB&r&l C", convert("<bold>A <red>B</red> C</bold>"))
        assertEquals("&6x&r y", convert("<color #ff8800>x</color> y"))
        assertEquals(0, unknown)
        assertEquals("Fade", convert("<gradient #ff0000 #00ff00>Fade</gradient>"))
        assertEquals(1, unknown)
        assertEquals("1 < 2 &aR&D", convert("1 < 2 <green>R&D"))
    }

    @Test
    fun widgetsKeepTheirOwnPlaces() {
        val result = CustomScoreboardImport.convert(
            """{"customization": {"appearance": ["TABLIST_EVENT", "TABLIST_FORGES", "SEPARATOR", "MAYOR", "TABLIST_ELECTION"]}}""", EditorSettings()
        ).settings
        assertEquals(listOf("event", "forges", "2:election"), result.boardWidgets)
        assertEquals(setOf("WIDGETS", "MAYOR", "WIDGETS_2"), result.tabSections)
        assertTrue(result.scoreOrder.indexOf("MAYOR") < result.scoreOrder.indexOf("WIDGETS_2"))
        assertEquals(listOf("election"), Section.widgetsAt(Section.WIDGETS_2.widgetPlace, result.boardWidgets))
    }

    @Test
    fun takesOverSavedValues() {
        val text = """{"@skyblockapi:data": {"aa-bb": {"Peach": {"power": "MAGMA_URCHIN", "accessory_power": 2181,
            "tunings": [{"stat": "CRIT_DAMAGE", "value": 224.0}, {"stat": "SPEED", "value": 13.5}]}}}}"""
        val memory = BoardMemory()
        StoredValues.accessories(memory, requireNotNull(StoredValues.find(text, "aabb", "Peach")))
        assertEquals(listOf("Hurtful", "2,181"), listOf(memory.power, memory.accessoryPower))
        assertEquals(listOf("224\uE007", "13.5\uE022"), memory.tunings)
        assertEquals(null, StoredValues.find(text, "aabb", "Apple"))
        val other = BoardMemory()
        StoredValues.accessories(other, requireNotNull(StoredValues.find("""{"@skyblockapi:data": {"a": {"P": {"tunings": {"CRIT_DAMAGE": 323}}}}}""", "a", "P")))
        assertEquals(listOf("323\uE007"), other.tunings)
        assertEquals(listOf("Hurtful", "Silky"), listOf("Magma Urchin", "Silky").map(PowerStones::power))
    }
}
