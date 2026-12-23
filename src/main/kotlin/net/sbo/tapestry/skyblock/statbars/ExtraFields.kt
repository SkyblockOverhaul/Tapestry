package net.sbo.tapestry.skyblock.statbars

import net.sbo.tapestry.api.Anchor
import net.sbo.tapestry.api.HudLayout
import net.sbo.tapestry.api.ElementStyle
import net.sbo.tapestry.skyblock.Looks
import net.sbo.tapestry.skyblock.SkyBlockElement
import net.sbo.weaveui.core.dsl.div
import java.util.regex.Pattern

/**
 * Known action bar parts besides the five stats. Everything else stays on the vanilla action bar.
 * [marker] is a character of every match, a cheap check before [pattern] runs. Hypixel sends the Rift clock with the old or the new icon.
 */
internal enum class Extra(val key: String, val title: String, val marker: Char, val pattern: Pattern, val layout: HudLayout) {
    SKILL(
        "skill_xp", "Skill XP", '+',
        Regex("""\+[\d.,]+\h+[A-Za-z][A-Za-z ]*?\h+\((?:[\d.,]+%|[\d.,]+/[\d.,]+[kmbKMB]?)\)""").toPattern(),
        HudLayout(Anchor.BOTTOM, -45f, -124f)
    ),
    RIFT_TIME(
        "rift_time", "Rift Time", 'L',
        Regex("""(?:[\d,]+m\h*)?\d{1,2}s\h*[\x{0444}\x{E020}]\h+Left""").toPattern(),
        HudLayout(Anchor.BOTTOM, -139f, -124f)
    )
}

/**
 * One fixed target per [Extra], created when the part first appears. Text only.
 * Per frame cost is zero. Targets rebuild only when their text or the preview state changes.
 */
internal class ExtraFields(private val elements: MutableList<SkyBlockElement>?) {
    val observing get() = elements == null

    private class Slot(val target: SkyBlockElement) {
        var current: String? = null
        var displayed: String? = null
        var sample: String? = null
    }

    private val slots = arrayOfNulls<Slot>(Extra.entries.size)

    fun begin() {
        for (slot in slots) slot?.current = null
    }

    fun accept(kind: Extra, text: String) {
        val list = elements ?: return
        val slot = slots[kind.ordinal] ?: run {
            val target = SkyBlockElement("tapestry:" + kind.key, kind.title, kind.layout, Looks.extra)
            target.load()
            list.add(target)
            Slot(target).also { slots[kind.ordinal] = it }
        }
        val display = if (kind == Extra.SKILL && text.endsWith("/0)")) text.removeSuffix("/0)") + ")" else text
        slot.current = display
        slot.sample = display
    }

    fun refresh(fresh: Boolean, preview: Boolean, styles: Map<String, ElementStyle>) {
        for (slot in slots) {
            if (slot == null) continue
            val look = slot.target.look
            val restyled = look.update(styles[slot.target.id].orEmpty())
            val text = (if (fresh) slot.current else null) ?: if (preview) slot.sample else null
            if (text == slot.displayed && !restyled) continue
            slot.displayed = text
            if (text == null) slot.target.clear()
            else slot.target.update { div(className = "extra", style = look.css(Looks.FRAME) + look.css(Looks.TEXT), key = look.revision) { +text } }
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
