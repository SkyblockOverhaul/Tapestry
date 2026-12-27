package net.sbo.tapestry.mods

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ModSpecTest {
    private fun spec(id: String = "timer") = ModSpec(ModSource("example", "Example"), id, "Timer")

    @Test
    fun namesWhatIsMissing() {
        assertNotNull(spec().problem())
        assertNotNull(spec().size({ 10 }, { 10 }).problem())
        assertNotNull(spec("Wrong Id").size({ 10 }, { 10 }).draw { }.problem())
        assertNotNull(spec().size({ 10 }, { 10 }).draw { }.position({ 0.0 }, { 0.0 }, { 1.0 }, { _, _, _ -> }).problem())
        assertNotNull(spec().size({ 10 }, { 10 }).draw { }.hideable({ false }, { }).problem())
        assertNull(spec().size({ 10 }, { 10 }).draw { }.managed { }.problem())
        assertNull(spec().size({ 10 }, { 10 }).position({ 0.0 }, { 0.0 }, { 1.0 }, { _, _, _ -> }).problem())
    }

    @Test
    fun anErrorDropsOnlyThisElementAndGivesItBack() {
        var managed = true
        val spec = spec().size({ error("on purpose") }, { 10 }).draw { }.managed { managed = it }
        assertEquals(0, spec.width())
        assertTrue(spec.broken)
        assertFalse(spec.visible())
        spec.managed(false)
        assertFalse(managed)
    }

    @Test
    fun strangeNumbersStayUsable() {
        val spec = spec().size({ -5 }, { 10 }).start({ Double.NaN }, { 4.0 }, { 0.0 })
        assertEquals(0, spec.width())
        assertEquals(0f, spec.x())
        assertEquals(4f, spec.y())
        assertEquals(0.1f, spec.scale())
        assertFalse(spec.visible())
    }
}
