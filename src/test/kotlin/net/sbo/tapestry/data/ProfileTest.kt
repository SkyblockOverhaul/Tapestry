package net.sbo.tapestry.data

import com.google.gson.Gson
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.hud.HudLayout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class ProfileTest {
    private val initial = AccountLayout(EditorSettings(), mapOf("example" to HudLayout(offsetX = 12f)))

    @Test
    fun loadsLegacyDataAndKeepsIndependentProfiles() {
        val gson = Gson()
        val legacy = gson.fromJson(gson.toJson(initial), AccountLayout::class.java)
        assertEquals("Default", legacy.index.current)
        val copy = legacy.switch("Mining", create = true).copy(editor = EditorSettings(grid = true), elements = emptyMap())
        val original = gson.fromJson(gson.toJson(copy), AccountLayout::class.java).switch("Default")
        assertEquals(initial.elements, original.elements)
        assertEquals(false, original.editor.grid)
        val mine = original.switch("Mining", automatic = true)
        assertEquals(true, mine.editor.grid)
        assertEquals("Default", mine.index.fallback)
        assertEquals(emptyMap<String, HudLayout>(), mine.elements)
    }

    @Test
    fun cannotReplaceAnExistingProfileByCopying() {
        val copy = initial.switch("Hub", create = true)
        assertThrows(IllegalArgumentException::class.java) { copy.switch("Default", create = true) }
        assertThrows(IllegalArgumentException::class.java) { copy.switch("  ", create = true) }
    }

    @Test
    fun renamesAndDeletesProfilesWithTheirIslands() {
        val layout = initial.switch("Hub", create = true).switch("Mining", create = true)
        val bound = layout.index.copy(islands = mapOf("hub" to "Hub", "mining_1" to "Mining"))
        val renamed = bound.rename("Hub", "Diana").rename("Mining", "Gold")
        assertEquals("Gold", renamed.current)
        assertEquals("Gold", renamed.fallback)
        assertEquals(listOf("Default", "Diana", "Gold"), renamed.names)
        assertEquals(mapOf("hub" to "Diana", "mining_1" to "Gold"), renamed.islands)
        val removed = renamed.copy(fallback = "Diana").remove("Diana")
        assertEquals(listOf("Default", "Gold"), removed.names)
        assertEquals("Gold", removed.fallback)
        assertEquals(mapOf("mining_1" to "Gold"), removed.islands)
        assertThrows(IllegalArgumentException::class.java) { removed.remove("Gold") }
        assertThrows(IllegalArgumentException::class.java) { removed.rename("Gold", "Default") }
        assertEquals("Profile 3", removed.freeName())
    }

    @Test
    fun blankProfileKeepsOnlyTheEditorSetup() {
        val editor = EditorSettings(grid = true, panelWidth = 300, statBars = true, frames = listOf("tapestry:frame-1"), styles = mapOf("a" to mapOf("b" to mapOf("c" to "d"))))
        val blank = SavedProfile.blank(editor)
        assertEquals(EditorSettings(grid = true, panelWidth = 300), blank.editor)
        assertEquals(emptyMap<String, HudLayout>(), blank.elements)
    }
}
