package net.sbo.tapestry.skyblock.tablist

import net.sbo.tapestry.skyblock.tablist.view.TabLayout
import net.sbo.tapestry.skyblock.tablist.view.TabLayout.Fill
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TabFillTest {
    @Test
    fun onlyCloseColumnsFillUp() {
        assertEquals(Fill.SPREAD, TabLayout.fill(4f, 3))
        assertEquals(Fill.SPREAD, TabLayout.fill(0f, 4))
        assertEquals(Fill.GROW, TabLayout.fill(4f, 1))
        assertEquals(Fill.GROW, TabLayout.fill(25f, 2))
        assertEquals(Fill.SHORT, TabLayout.fill(110f, 2))
    }
}
