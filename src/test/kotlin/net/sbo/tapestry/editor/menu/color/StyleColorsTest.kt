package net.sbo.tapestry.editor.menu.color

import net.sbo.tapestry.api.style.StyleProp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class StyleColorsTest {
    private val styles = mapOf(
        "chat" to mapOf("frame" to mapOf("borderColor" to "#8000FFFF", "background" to "#8000ff20", "radius" to "4")),
        "board" to mapOf("rows" to mapOf("color" to "#8000ffff"), "frame" to mapOf("background" to "#8000ff00", "borderColor" to "~8000ffff")),
        "text" to mapOf("text" to mapOf("customText" to "#8000ffff", "color" to "#00ff00ff"))
    )

    private fun place(element: String, part: String) = StyleColors.Place(element, part, StyleProp.COLOR)

    @Test
    fun countsVisiblePlacesOfOneTone() {
        assertEquals(listOf("#8000ff" to 3, "~8000ff" to 1, "#00ff00" to 1), StyleColors.all(styles))
        assertEquals(3, StyleColors.uses(styles, "#8000ff10", place("board", "rows")))
        assertEquals(4, StyleColors.uses(styles, "#8000ffff", place("pet", "name")))
        assertEquals(3, StyleColors.uses(styles, "#8000ffff", place("board", "section.PURSE")))
        assertEquals(0, StyleColors.uses(styles, "", null))
    }

    @Test
    fun namesEveryVisiblePlace() {
        val found = StyleColors.places(styles, "#8000ff").map { Triple(it.element, it.part, it.prop) }
        assertEquals(listOf(Triple("chat", "frame", StyleProp.BORDER_COLOR), Triple("chat", "frame", StyleProp.BACKGROUND), Triple("board", "rows", StyleProp.COLOR)), found)
    }

    @Test
    fun aHiddenPlaceDoesNotCountAndKeepsItsColor() {
        val hidden = setOf(place("board", "rows").id)
        assertEquals(2, StyleColors.all(styles, hidden).toMap()["#8000ff"])
        assertEquals(2, StyleColors.uses(styles, "#8000ffff", null, hidden))
        assertEquals(3, StyleColors.uses(styles, "#8000ffff", place("board", "rows"), hidden))
        val next = StyleColors.swap(styles, "#8000ff", "#11aa22ff", null, hidden)
        assertEquals("#8000ffff", next.getValue("board").getValue("rows")["color"])
        assertEquals("#11aa2220", next.getValue("chat").getValue("frame")["background"])
        assertEquals("#11aa22ff", StyleColors.swap(styles, "#8000ff", "#11aa22ff", place("board", "rows"), hidden).getValue("board").getValue("rows")["color"])
    }

    @Test
    fun everyPlaceKeepsItsOpacity() {
        val green = StyleColors.swap(styles, "#8000ff", "#11aa22ff", null)
        assertEquals(mapOf("borderColor" to "#11aa22FF", "background" to "#11aa2220", "radius" to "4"), green.getValue("chat")["frame"])
        assertEquals(mapOf("background" to "#11aa2200", "borderColor" to "~8000ffff"), green.getValue("board")["frame"])
        assertEquals(styles["text"], green["text"])
        assertEquals("~11aa22ff", StyleColors.swap(styles, "#8000ff", "~11aa22ff", null).getValue("board").getValue("rows")["color"])
    }

    @Test
    fun thePickedPlaceTakesTheWholeColor() {
        val picked = StyleColors.swap(styles, "#8000ff", "#11aa2280", place("board", "rows"))
        assertEquals("#11aa2280", picked.getValue("board").getValue("rows")["color"])
        assertEquals("#11aa2220", picked.getValue("chat").getValue("frame")["background"])
        assertEquals("#11aa2280", StyleColors.swap(styles, "#8000ff", "#11aa2280", place("pet", "name")).getValue("pet").getValue("name")["color"])
        assertEquals(setOf("rows", "frame"), StyleColors.swap(styles, "#8000ff", "#11aa2280", place("board", "section.PURSE")).getValue("board").keys)
    }

    @Test
    fun everywhereRemembersTheOtherPlaces() {
        val rest = ColorRest("red", false)
        assertEquals("red", rest.switch("orange"))
        assertEquals("orange", rest.pick("blue"))
        assertNull(rest.switch("blue"))
        assertNull(rest.pick("green"))
        assertEquals("blue", rest.switch("green"))
        assertEquals("green", rest.pick("white"))
    }

    @Test
    fun anElementWithoutTheColorStaysTheSame() {
        val styles = mapOf("a" to mapOf("text" to mapOf("color" to "#ff0000ff")), "b" to mapOf("text" to mapOf("color" to "#00ff00ff")))
        val next = StyleColors.swap(styles, "#ff0000", "#0000ffff", null)
        assertSame(styles["b"], next["b"])
        assertEquals("#0000ffff", next.getValue("a").getValue("text")["color"])
    }
}
