package net.sbo.tapestry.skyblock.scoreboard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BankTrackerTest {
    @Test
    fun cachesTabAndUpdatesFromBankChat() {
        BankTracker.reset()
        assertNull(BankTracker.line())

        assertTrue(BankTracker.fromTab("Bank: 1.2B"))
        assertFalse(BankTracker.fromTab("Bank: 1.2B"))
        assertEquals("Bank: 1.2B", BankTracker.line())

        assertTrue(BankTracker.onChat("\u00a7aYou have withdrawn \u00a761,000,000 coins\u00a7a! You now have \u00a7649,000,000 coins\u00a7a in your account!"))
        assertEquals("Bank: 49,000,000", BankTracker.line())
        assertFalse(BankTracker.onChat("Unrelated chat line"))

        BankTracker.reset()
        assertNull(BankTracker.line())
    }

    @Test
    fun anotherProfileHasAnotherBank() {
        BankTracker.reset()
        BankTracker.onChat("You are playing on profile: Apple")
        BankTracker.onChat("You now have 5,000 coins in your account!")
        assertEquals("Bank: 5,000", BankTracker.line())
        assertFalse(BankTracker.onChat("You are playing on profile: Apple"))
        assertTrue(BankTracker.onChat("§aYour profile was changed to: §eKiwi"))
        assertNull(BankTracker.line())
        BankTracker.reset()
    }

    @Test
    fun eventsMoveWithTheirLines() {
        assertEquals(
            listOf("", "Jacob's Contest", "Wheat 4m", "", "Dragon spawned", "Health 5M", "", "Next Event: Election"),
            SidebarRows.sortedEvents(listOf("", "Next Event: Election", "", "Dragon spawned", "Health 5M", "", "Jacob's Contest", "Wheat 4m"))
        )
        assertEquals(listOf("Jacob's Contest", "", "Wheat 4m"), SidebarRows.sortedEvents(listOf("Jacob's Contest", "", "Wheat 4m")))
    }
}
