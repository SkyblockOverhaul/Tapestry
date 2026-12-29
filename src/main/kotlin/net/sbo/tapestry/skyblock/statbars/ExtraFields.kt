package net.sbo.tapestry.skyblock.statbars

import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.skyblock.ServerIcons.tinted
import net.sbo.tapestry.skyblock.statbars.stat.Extra
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.div

/** One text element per [Extra], created when the part first appears. Without a list in [elements] it only observes. */
internal class ExtraFields(private val elements: MutableList<WeaveUIElement>?) {
    val observing get() = elements == null

    /** [displayed] is the text in the document and [sample] the last one of this session, which the editor shows. */
    private class Slot(val target: WeaveUIElement) {
        var current: String? = null
        var displayed: String? = null
        var sample: String? = null
    }

    private val slots = arrayOfNulls<Slot>(Extra.entries.size)

    fun begin() {
        for (slot in slots) slot?.current = null
    }

    /** Does nothing while [observing]. At the highest skill level Hypixel sends a next level of 0, which is cut. */
    fun accept(kind: Extra, text: String) {
        val list = elements ?: return
        val slot = slots[kind.ordinal] ?: run {
            val target = WeaveUIElement("tapestry:" + kind.key, kind.title, kind.layout, Looks.extra)
            target.load()
            list.add(target)
            Slot(target).also { slots[kind.ordinal] = it }
        }
        val display = if (kind == Extra.SKILL && text.endsWith("/0)")) text.removeSuffix("/0)") + ")" else text
        slot.current = display
        slot.sample = display
    }

    /** [fresh] is true while Minecraft still shows the last message. After that the parts disappear. */
    fun refresh(fresh: Boolean, preview: Boolean, styles: Map<String, ElementStyle>) {
        for (slot in slots) {
            if (slot == null) continue
            val look = slot.target.look
            val restyled = look.update(styles[slot.target.id].orEmpty()) or look.advance()
            val text = (if (fresh) slot.current else null) ?: if (preview) slot.sample else null
            if (text == slot.displayed && !restyled) continue
            slot.displayed = text
            if (text == null) slot.target.clear()
            else slot.target.update { div(className = "extra", style = look.css(Looks.FRAME) + look.centered("column") + look.css(Looks.TEXT), key = look.revision) { tinted(text, look.value(Looks.TEXT, StyleProp.COLOR)) } }
        }
    }

    fun clear() {
        for (slot in slots) {
            if (slot == null) continue
            slot.current = null
            slot.displayed = null
            slot.sample = null
        }
    }
}
