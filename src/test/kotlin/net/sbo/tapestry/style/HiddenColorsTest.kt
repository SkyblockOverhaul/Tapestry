package net.sbo.tapestry.style

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class HiddenColorsTest {
    private val hidden = setOf(HiddenColors.id("tapestry:frame-1", "frame", "background"), "tapestry:frame-10|frame|background", "broken", "")

    @Test
    fun keepsTheEntriesOfAnElement() {
        assertEquals(setOf("tapestry:frame-1|frame|background"), HiddenColors.filter(hidden) { it == "tapestry:frame-1" })
        assertEquals(hidden - "tapestry:frame-1|frame|background", HiddenColors.filter(hidden) { it != "tapestry:frame-1" })
    }

    @Test
    fun renamesOnlyTheElement() {
        val renamed = HiddenColors.rename(hidden) { if (it == "tapestry:frame-1") "tapestry:frame-2" else it }
        assertEquals(setOf("tapestry:frame-2|frame|background", "tapestry:frame-10|frame|background", "broken", ""), renamed)
    }
}
