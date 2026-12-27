package net.sbo.tapestry.vanilla.text

import java.util.Optional
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import net.minecraft.util.Unit as Done

/**
 * Walks through a text piece by piece. Since Minecraft 26.4 it stops after as many pieces as Minecraft itself reads, so an endless text of the
 * server cannot hang the game.
 */
internal inline fun FormattedText.forEachStyled(crossinline action: (Style, String) -> Unit) {
    val visitor = FormattedText.StyledContentConsumer<Done> { style, text ->
        action(style, text)
        Optional.empty()
    }
    //#if MC >= 26.4
    //$$ visitWithoutResult(visitor, Style.EMPTY)
    //#else
    visit(visitor, Style.EMPTY)
    //#endif
}
