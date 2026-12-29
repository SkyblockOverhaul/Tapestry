package net.sbo.tapestry.editor.canvas

import java.util.IdentityHashMap
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.move.members
import net.sbo.tapestry.vanilla.VanillaLayer

/**
 * Draws a box around every element on the screen. The color tells its state, like selected, in the same group, about to be linked,
 * inactive or not usable while a style is picked.
 */
internal class ElementOutlines(private val screen: HudEditorScreen, private val panel: EditorPanel) {
    private val outlines = IdentityHashMap<EditorTarget, EditorOutline>()

    /** The element whose style menu is open has no outline unless it is hovered, so the user sees its own border. */
    fun draw(ctx: GuiGraphicsExtractor, hovered: EditorTarget?) {
        val selected = screen.selected
        val contact = screen.drag.contact
        val previews = screen.elements.previews
        val copying = panel.menu.copying
        val selectedGroup = selected?.let { screen.groups.members(it.editorId) }
        val styling = panel.menu.target?.takeIf { panel.menu.part != null && !screen.draggingElement && !copying }
        for (i in previews.indices) {
            val target = previews[i]
            if (!screen.active(target)) {
                if (target !is VanillaLayer || !target.fullScreen) PixelLines.box(ctx, target, EditorColors.SOURCE_OFF, 0)
                continue
            }
            if (!screen.showsInFull(target)) {
                if (target is VanillaLayer && target.fullScreen) continue
                PixelLines.box(ctx, target, if (target === hovered) EditorColors.INACTIVE_HOVER else EditorColors.INACTIVE_FILL, EditorColors.INACTIVE_LINE)
                continue
            }
            if (copying && target is VanillaLayer && target.fullScreen) continue
            val usable = copying && target !== selected && panel.menu.matches(screen, target)
            val color = when {
                selected === target || !copying && target in screen.area.targets -> EditorColors.SELECTED
                copying && target in panel.menu.copied -> EditorColors.LINK
                copying -> if (usable) EditorColors.GUIDE else 0
                contact === target -> EditorColors.LINK
                selectedGroup != null && target.editorId in selectedGroup -> EditorColors.GUIDE
                else -> EditorColors.OUTLINE
            }
            if (target === styling && target !== hovered) continue
            val box = target.editorBox
            val fill = when {
                copying -> if (target === selected) 0 else if (!usable) EditorColors.PICK_OFF else if (target === hovered) EditorColors.PICK_HOVER else 0
                target === hovered -> EditorColors.HOVER
                else -> 0
            }
            if (box != null) {
                val outline = outlines.getOrPut(target) { EditorOutline() }
                outline.draw(ctx, target, box, color, fill)
            } else {
                PixelLines.box(ctx, target, fill, color)
            }
        }
    }

    fun clear() = outlines.clear()
}
