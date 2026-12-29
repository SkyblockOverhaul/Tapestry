package net.sbo.tapestry.data

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BoardUpgradeTest {
    private fun read(text: String): JsonObject = JsonParser.parseString(text).asJsonObject

    private fun names(editor: JsonObject, key: String) = editor.getAsJsonArray(key).map { it.asString }

    @Test
    fun hiddenLinesStayHidden() {
        val entry = read("""{"editor": {"hiddenSections": ["DATE", "OTHER"], "scoreOrder": ["PURSE", "DATE"]}, "profiles": {"others": {"B": {"editor": {"hiddenSections": ["BITS"], "scoreOrder": []}}}}}""")
        BoardUpgrade.account(entry)
        val editor = entry.getAsJsonObject("editor")
        assertEquals(listOf("PURSE", "LOBBY", "DATE"), names(editor, "scoreOrder"))
        assertEquals(setOf("DATE", "OTHER", "LOBBY", "MOTES", "BRASS", "SOWDUST", "KERNELS", "NORTH_STARS", "HEAT", "COLD"), names(editor, "hiddenSections").toSet())
        val other = entry.getAsJsonObject("profiles").getAsJsonObject("others").getAsJsonObject("B").getAsJsonObject("editor")
        assertEquals(listOf("BITS"), names(other, "hiddenSections"))
        val before = editor.toString()
        BoardUpgrade.account(entry)
        assertEquals(before, editor.toString())
    }

    @Test
    fun theLobbyKeepsTheLookOfTheDate() {
        val editor = read("""{"styles": {"tapestry:scoreboard": {"section.DATE": {"color": "#ffffffff"}}}}""")
        BoardUpgrade.apply(editor)
        assertEquals("#ffffffff", editor.getAsJsonObject("styles").getAsJsonObject("tapestry:scoreboard").getAsJsonObject("section.LOBBY").get("color").asString)
    }

    private fun hidden(vararg sections: String): Pair<List<String>, Set<String>> {
        val editor = JsonObject().apply { add("hiddenSections", JsonArray().apply { sections.forEach(::add) }) }
        BoardUpgrade.apply(editor)
        return names(editor, "hiddenSections") to editor.getAsJsonArray("hiddenEvents")?.map { it.asString }.orEmpty().toSet()
    }

    @Test
    fun eventsFromTheOtherLinesStayAsTheyWere() {
        val (_, withOther) = hidden("OTHER")
        assertTrue("DUNGEONS" in withOther && "SPOOKY" !in withOther)
        val (sections, withEvents) = hidden("EVENT")
        assertTrue("EVENT" !in sections && "DUNGEONS" !in withEvents && "SPOOKY" in withEvents)
        val (both, none) = hidden("EVENT", "OTHER")
        assertTrue("EVENT" in both && none.isEmpty())
    }
}
