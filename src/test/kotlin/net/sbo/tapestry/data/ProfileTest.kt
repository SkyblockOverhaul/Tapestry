package net.sbo.tapestry.data

import com.google.gson.Gson
import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.HudLayout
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
}
