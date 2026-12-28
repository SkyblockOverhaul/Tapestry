package net.sbo.tapestry.skyblock.scoreboard

import net.minecraft.client.Minecraft
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dom.Element

/** Clicks on the scoreboard while the chat is open. A click opens the menu of the line. With shift it copies the text. */
internal object SidebarClicks {
    /** [rows] has one entry per child of the box. Returns true when the click did something, so the chat must not use it too. */
    fun handle(element: WeaveUIElement, rows: List<Pair<Section, String>>, mouseX: Double, mouseY: Double, shift: Boolean): Boolean {
        val display = element.look.source[Looks.DISPLAY]
        if (display?.get(StyleProp.CLICK_ACTIONS.key) == "false" || display?.get(StyleProp.HIDE_CHAT.key) == "true") return false
        val rx = element.renderX
        val ry = element.renderY
        if (mouseX < rx || mouseX > rx + element.drawnWidth || mouseY < ry || mouseY > ry + element.drawnHeight) return false
        val box = element.editorBox ?: return false
        val index = childAt(box, ((mouseY - ry) / element.scale).toFloat())
        if (index !in rows.indices) return false
        val (section, text) = rows[index]
        if (text.isEmpty()) return false
        val mc = Minecraft.getInstance()
        if (shift) {
            mc.keyboardHandler.clipboard = LineFormat.stripFormatting(text)
            return true
        }
        val command = command(section) ?: return false
        mc.player?.connection?.sendCommand(command)
        return true
    }

    private fun childAt(box: Element, y: Float): Int {
        val children = box.children
        for (i in children.indices) {
            val child = children[i] as? Element ?: continue
            val rect = child.getBoundingClientRect()
            if (y >= rect.y && y <= rect.bottom) return i
        }
        return -1
    }

    private fun command(section: Section) = when (section) {
        Section.PET -> "pets"
        Section.BANK -> "bank"
        Section.SLAYER, Section.SLAYER_LEVEL -> "slayer"
        Section.EVENT, Section.MAYOR, Section.MINISTER -> "calendar"
        Section.PARTY -> "pl"
        Section.PROFILE -> "profiles"
        Section.PURSE -> "bz"
        Section.BITS, Section.BITS_AVAILABLE -> "sbmenu"
        Section.AREA -> "warp"
        Section.OBJECTIVE -> "quests"
        else -> null
    }
}
