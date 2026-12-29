package net.sbo.tapestry.keys

import com.google.gson.Gson
import net.sbo.tapestry.api.editor.AreaRule
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HudKeyTest {
    @Test
    fun holdAndToggleAreIndependentEvenOnTheSameButton() {
        val hold = HudKey("one", "One", element = true)
        val toggle = HudKey("two", "Two", element = true, toggle = true)
        for (key in listOf(hold, toggle)) {
            key.assign("key.mouse.4")
            assertFalse(key.visible)
            key.set(true)
            key.set(true)
            assertTrue(key.visible)
            key.set(false)
        }
        assertFalse(hold.visible)
        assertTrue(toggle.visible)
        toggle.set(true)
        assertFalse(toggle.visible)
        toggle.assign("")
        assertTrue(toggle.visible)
    }

    @Test
    fun rebindAndProfileSwitchForgetPressedState() {
        val key = HudKey("one", "One", element = true, toggle = true)
        key.assign("key.keyboard.q")
        key.set(true)
        key.assign("key.keyboard.r")
        assertFalse(key.visible)
        key.set(true)
        assertTrue(key.visible)
        key.reset()
        assertFalse(key.visible)
    }

    @Test
    fun actionKeepsQuickTapsAndIgnoresRepeat() {
        val key = HudKey("board", "Board")
        key.assign("key.keyboard.b")
        repeat(2) {
            key.set(true)
            key.set(true)
            key.set(false)
        }
        assertTrue(key.consumeClick())
        assertTrue(key.consumeClick())
        assertFalse(key.consumeClick())
    }

    @Test
    fun importsOnlyAssignedTapestryKeys() {
        val values = KeyStore.legacy(sequenceOf(
            "key_key.jump:key.keyboard.space",
            "key_key.tapestry.peek:key.keyboard.p",
            "key_key.tapestry.board:key.keyboard.unknown",
            "key_key.tapestry.spotify.next:key.mouse.5"
        ))
        assertEquals(2, values.size())
        assertEquals("key.keyboard.p", values.get("peek").asString)
        assertEquals("key.mouse.5", values.get("spotify.next").asString)
    }

    @Test
    fun oldLayoutAndClearedKeyRemainDistinct() {
        val gson = Gson()
        val old = gson.fromJson("""{"held":true}""", AreaRule::class.java)
        assertNull(old.key)
        assertTrue(old.only)
        val cleared = old.copy(key = "", toggle = true)
        assertEquals(cleared, gson.fromJson(gson.toJson(cleared), AreaRule::class.java))
        val placed = cleared.copy(key = "key.keyboard.k", areas = setOf("HUB"))
        assertTrue(placed.toggle)
        assertFalse(placed.shows("DUNGEONS"))
        assertEquals(placed, gson.fromJson(gson.toJson(placed), AreaRule::class.java))
    }
}
