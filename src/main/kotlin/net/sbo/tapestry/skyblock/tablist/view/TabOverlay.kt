package net.sbo.tapestry.skyblock.tablist.view

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.util.FormattedCharSequence
import net.sbo.tapestry.element.free.LiveTexts
import net.sbo.tapestry.skyblock.tablist.content.TabContent
import net.sbo.tapestry.skyblock.tablist.content.TabLine
import net.sbo.tapestry.time.GameClock
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.Ref
import net.sbo.weaveui.core.dsl.div

/**
 * Draws what the cached document of the tab list only keeps the place for: names a host moves and characters of other fonts.
 * [TabView] fills it while it builds the document. Without such texts a frame costs nothing here.
 */
internal class TabOverlay {
    private val live = LiveTexts()

    private class Moving(val line: TabLine, val node: Ref<Element?>, val style: String, val names: String?, val icons: TabIcons, val levels: Boolean) {
        var now = line
        var at = Long.MIN_VALUE
    }

    /** Characters only Minecraft can draw. The document keeps a gap for them. */
    private class Glyphs(val text: FormattedCharSequence, val node: Ref<Element?>, val shadow: Boolean)

    private val moving = ArrayList<Moving>()
    private val glyphs = ArrayList<Glyphs>()

    /** [node] is the invisible copy in the document that says where the name goes. A null [names] keeps the server colors. */
    fun addMoving(line: TabLine, node: Ref<Element?>, style: String, names: String?, icons: TabIcons, levels: Boolean) {
        moving += Moving(line, node, style, names, icons, levels)
    }

    /** [node] is the gap the document keeps for the characters. */
    fun addGlyphs(text: FormattedCharSequence, node: Ref<Element?>, shadow: Boolean) {
        glyphs += Glyphs(text, node, shadow)
    }

    /** Runs once per frame while the list is open. The pose starts at the top left corner of the list and already has [scale]. */
    fun draw(ctx: GuiGraphicsExtractor, mc: Minecraft, scale: Float, fit: Float) {
        val pose = ctx.pose()
        val now = GameClock.now()
        live.begin()
        for (name in moving) {
            val place = name.node.current?.getBoundingClientRect() ?: continue
            val info = name.line.moving ?: continue
            if (now - name.at !in 0 until MOVE_MS) {
                name.at = now
                val next = TabLine.of(mc.gui.hud.tabList.getNameForDisplay(info), name.line.profile, info)
                if (next.raw == name.line.raw) name.now = next
            }
            val line = name.now
            live.draw(ctx, place.x * fit, place.y * fit, fit, scale, line, name) {
                div(className = "tab-live", style = name.style) {
                    runs(line.cut(if (name.levels) 0 else TabContent.levelEnd(line)), name.names, name.icons, overlay = null)
                }
            }
        }
        live.end()
        for (glyph in glyphs) {
            val place = glyph.node.current?.getBoundingClientRect() ?: continue
            pose.pushMatrix()
            pose.translate(place.x * fit, place.bottom * fit)
            pose.scale(fit, fit)
            ctx.text(mc.font, glyph.text, 0, -ASCENT, -1, glyph.shadow)
            pose.popMatrix()
        }
    }

    fun clear() {
        moving.clear()
        glyphs.clear()
    }

    fun release() {
        live.release()
        clear()
    }

    private companion object {
        const val MOVE_MS = 25L
        const val ASCENT = 7
    }
}
