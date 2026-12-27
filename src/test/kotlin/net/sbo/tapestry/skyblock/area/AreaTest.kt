package net.sbo.tapestry.skyblock.area

import net.sbo.tapestry.api.editor.AreaRule
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AreaTest {
    @Test
    fun findsAreas() {
        assertEquals(Area.DUNGEONS, Area.ofMode("dungeon"))
        assertEquals(Area.KUUDRA, Area.ofMode("instanced"))
        assertNull(Area.ofMode("something_new"))
        assertEquals(Area.DUNGEONS, Area.ofTabLine("Dungeon: Catacombs"))
        assertEquals(Area.CRYSTAL_HOLLOWS, Area.ofTabLine(" Area: Crystal Hollows"))
        assertNull(Area.ofTabLine("Profile: Apple"))
        val modes = Area.entries.flatMap { it.modes.toList() }
        assertEquals(modes.size, modes.distinct().size)
    }

    @Test
    fun rulesShowAndHide() {
        val only = AreaRule(true, setOf("DUNGEONS"))
        assertTrue(only.shows("DUNGEONS"))
        assertFalse(only.shows("HUB"))
        assertFalse(only.shows(null))
        val except = AreaRule(false, setOf("DUNGEONS"))
        assertFalse(except.shows("DUNGEONS"))
        assertTrue(except.shows("HUB"))
        assertTrue(except.shows(null))
        assertTrue(AreaRule(true).shows("HUB"))
        assertTrue(AreaRule(false).shows(null))
    }

    @Test
    fun hidesOnlyWithARule() {
        AreaRules.configure(mapOf("tapestry:health" to AreaRule(true, setOf("DUNGEONS"))))
        assertTrue(AreaRules.hides("tapestry:health"))
        assertFalse(AreaRules.hides("tapestry:mana"))
        AreaRules.configure(emptyMap())
        assertFalse(AreaRules.hides("tapestry:health"))
    }
}
