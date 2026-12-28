package net.sbo.tapestry.vanilla.chat.line

import net.minecraft.network.chat.FontDescription
import net.minecraft.network.chat.Style
import net.minecraft.util.FormattedCharSequence
import net.sbo.tapestry.api.Tapestry
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.Ref

/** Characters of one style. A run in another Minecraft font, like a logo font, is [native] and drawn by Minecraft. */
internal class ChatRun(val style: Style, val text: String) {
    val drop = if (style.font == FontDescription.DEFAULT) 0 else Tapestry.host?.dropOf(style) ?: 0
    val native = style.font != FontDescription.DEFAULT && drop == 0
    val sequence: FormattedCharSequence by lazy { FormattedCharSequence.forward(text, style) }
    val node = Ref<Element?>(null)
    var x = 0f
}
