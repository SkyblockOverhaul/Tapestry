package net.sbo.tapestry.skyblock.tablist.view

import net.minecraft.client.Minecraft
import net.minecraft.util.FormattedCharSequence
import net.sbo.tapestry.skyblock.ServerIcons.serverText
import net.sbo.tapestry.skyblock.tablist.content.TextPart
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.Ref
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.span

/**
 * Adds the pieces of a line. Characters of another Minecraft font become a gap of their width that [overlay] draws over.
 * A null [override] keeps the server colors. A moving copy of a line has no overlay because the list already draws those characters.
 */
@Suppress("CanBeNonNullable")
internal fun NodeBuilder.runs(parts: List<TextPart>, override: String?, icons: TabIcons, overlay: TabOverlay?) {
    for (part in parts) {
        if (part.native != null) {
            val text = FormattedCharSequence.forward(part.text, part.native)
            val node = Ref<Element?>(null)
            overlay?.addGlyphs(text, node, icons.shadow)
            span(className = "chat-gap", style = "width: ${Minecraft.getInstance().font.width(text)}px;", ref = node)
            continue
        }
        val css = part.css(override)
        if (css.isEmpty()) serverText(part.text, icons.smooth, icons.shadow)
        else span(style = css) { serverText(part.text, icons.smooth, icons.shadow) }
    }
}
