package net.sbo.tapestry.twitch.frame

import net.sbo.tapestry.twitch.message.TwitchMessage
import net.sbo.tapestry.twitch.message.TwitchPart
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TwitchScrollTest {
    private fun message(id: String) = TwitchMessage(id, "", "name", 0, emptyList(), listOf(TwitchPart(id))).also { Thread.sleep(2) }

    @Test
    fun holdsTheChatWhileScrolledBack() {
        val scroll = TwitchScroll()
        val all = mutableListOf(message("a"), message("b"))
        assertTrue(scroll.move(30f, 50f, all.last().at))
        assertTrue(scroll.move(30f, 50f, all.last().at))
        assertEquals(50f, scroll.back)
        assertFalse(scroll.move(30f, 50f, all.last().at))
        all += message("c")
        assertTrue(scroll.move(-20f, 50f, all.last().at))
        assertEquals(listOf("a", "b"), scroll.shown(all).map { it.id })
        assertEquals(1, scroll.waiting)
        assertTrue(scroll.move(-99f, 50f, all.last().at))
        assertFalse(scroll.held)
        assertEquals(3, scroll.shown(all).size)
        assertEquals(0, scroll.waiting)
    }

    @Test
    fun runsOnWhenEveryHeldMessageIsGone() {
        val scroll = TwitchScroll()
        val all = mutableListOf(message("a"))
        scroll.move(10f, 50f, all.last().at)
        all += message("b")
        all.removeAt(0)
        assertEquals(listOf("b"), scroll.shown(all).map { it.id })
        assertFalse(scroll.held)
    }

    @Test
    fun staysAtTheBottomWhenEverythingFits() {
        assertFalse(TwitchScroll().move(10f, -20f, 1L))
    }
}
