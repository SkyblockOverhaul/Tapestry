package net.sbo.tapestry.vanilla.chat.line

import net.minecraft.network.chat.Style
import net.minecraft.util.FormattedCharSequence
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChatLineTest {
    @Test
    fun findsSeparators() {
        assertTrue(ChatLine.isRule("-".repeat(53)))
        assertTrue(ChatLine.isRule("\u25ac".repeat(64)))
        assertFalse(ChatLine.isRule("-----"))
        assertFalse(ChatLine.isRule("-".repeat(20) + " Shop"))
    }

    @Test
    fun joinsCharactersOfOneStyle() {
        val bold = Style.EMPTY.withBold(true)
        val text = FormattedCharSequence.composite(
            FormattedCharSequence.forward("Party ", Style.EMPTY), FormattedCharSequence.forward("> ", Style.EMPTY), FormattedCharSequence.forward("Alex", bold)
        )
        assertEquals(listOf("Party > ", "Alex"), ChatLine.read(text).map { it.text })
    }

    @Test
    fun theRestOfAWrappedSeparatorIsLeftOut() {
        val rule = "-".repeat(40)
        val lines = listOf("Hi", rule, " ---", "Text", " ---", rule, rule).map { FormattedCharSequence.forward(it, Style.EMPTY) }
        assertEquals(lines.filterIndexed { i, _ -> i != 2 }, ChatLine.withoutRests(lines))
    }
}
