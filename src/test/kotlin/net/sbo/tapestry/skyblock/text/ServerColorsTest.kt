package net.sbo.tapestry.skyblock.text

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Style
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ServerColorsTest {
    @Test
    fun everyColorOfMinecraftHasItsCode() {
        for (code in ServerColors.CODES) {
            val color = requireNotNull(Style.EMPTY.withColor(ChatFormatting.getByCode(code)).color).value
            assertEquals(code, ServerColors.exact(color))
            assertEquals(code, ServerColors.nearest(color))
        }
    }

    @Test
    fun otherColorsTakeTheNearestOne() {
        assertNull(ServerColors.exact(0xFFAA01))
        assertEquals('6', ServerColors.nearest(0xFFAA01))
        assertEquals('f', ServerColors.nearest(0xF0F0F0))
        assertEquals('0', ServerColors.nearest(0x000055))
    }
}
