package net.sbo.tapestry.editor.input

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.input.KeyEvent
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.EditorWindow
import net.sbo.tapestry.editor.move.ElementDrag
//#if MC < 26.3
import org.lwjgl.glfw.GLFW
//#endif

/**
 * The keys of the editor. The arrows move the selected element, + and - scale it and Delete hides it. Ctrl with Z or Y undoes and
 * redoes. G, S, L, B and H switch the grid, snapping, linking, the blur and the help. Escape goes one step back.
 *
 * Both public functions return null when WeaveUI should handle the key, else the result for Minecraft.
 */
internal class EditorKeys(private val screen: HudEditorScreen, private val panel: EditorPanel) {
    /** The switch key that is held down, or -1. The switch acts on the release, so a held key does not repeat it. */
    private var heldKey = -1

    /** Whether the last history key was a redo. */
    private var forward = false

    private val settings get() = screen.settings

    /** An open menu or window gets the key first. Keys for a focused control never reach the elements. */
    fun pressed(keyInput: KeyEvent): Boolean? {
        val key = keyInput.key
        if (panel.binding != null) return panel.bound(if (key == InputConstants.KEY_ESCAPE) InputConstants.UNKNOWN else InputConstants.getKey(keyInput))
        if (key == InputConstants.KEY_ESCAPE && !panel.menuOpen && !panel.covered && panel.tour.stop()) return true
        if (panel.menuOpen) {
            if (panel.menu.copying && historyKey(keyInput)) {
                panel.menu.stepped(forward)
                panel.relabel()
                return true
            }
            if (!panel.menu.copying && switchKey(keyInput)) return true
            if (key != InputConstants.KEY_ESCAPE || selecting) return if (typing) null else elementKey(keyInput)
            if (panel.menu.copying) {
                panel.menu.copying(screen, false)
                panel.changed()
            } else panel.options(null)
            return true
        }
        if (panel.covered) {
            if (key == InputConstants.KEY_ESCAPE && !selecting) panel.closeCover()
            else if (!switchKey(keyInput)) return null
            return true
        }
        if (writing) return null
        if (historyKey(keyInput) || switchKey(keyInput)) return true
        if (key == InputConstants.KEY_ESCAPE && (screen.selected != null || screen.area.targets.isNotEmpty())) {
            screen.select(null)
            return true
        }
        return elementKey(keyInput)
    }

    private val selecting get() = screen.root.document.body.querySelector(".weaveui-select-menu") != null
    private val typing get() = selecting || screen.root.document.focusedElement.let { it != null && it.tagName != "button" }

    private val writing get() = selecting || screen.root.document.focusedElement?.tagName == "input"

    /** Holds a switch key until its release. It also works next to an open menu. Below a window only the key of the help closes it again. */
    private fun switchKey(keyInput: KeyEvent): Boolean {
        val key = keyInput.key
        if (writing || keyInput.hasControlDown() || key !in TOGGLES) return false
        if (panel.covered && (key != InputConstants.KEY_H || panel.window != EditorWindow.HELP)) return false
        heldKey = key
        return true
    }

    private fun elementKey(keyInput: KeyEvent): Boolean? {
        val key = keyInput.key
        if (historyKey(keyInput)) return true
        val area = screen.area.targets
        val target = screen.selected ?: area.firstOrNull() ?: return null
        if (target.locked || target.hidden) return null
        if (key == InputConstants.KEY_DELETE && Tapestry.enabled) {
            if (area.size > 1) screen.edits.hide(area.toList()) else screen.hide(target)
            return true
        }
        if (screen.selected == null && key !in ARROWS) return null
        val drag = screen.drag
        val amount = ElementDrag.step(keyInput.hasControlDown(), keyInput.hasShiftDown())
        when (key) {
            InputConstants.KEY_LEFT -> drag.move(target, target.renderX - 1, target.renderY)
            InputConstants.KEY_RIGHT -> drag.move(target, target.renderX + 1, target.renderY)
            InputConstants.KEY_UP -> drag.move(target, target.renderX, target.renderY - 1)
            InputConstants.KEY_DOWN -> drag.move(target, target.renderX, target.renderY + 1)
            InputConstants.KEY_EQUALS, InputConstants.KEY_ADD -> drag.resize(target, amount)
            //#if MC >= 26.3
            //$$ InputConstants.KEY_MINUS, org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_KP_MINUS -> drag.resize(target, -amount)
            //#else
            InputConstants.KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> drag.resize(target, -amount)
            //#endif
            else -> return null
        }
        if (!drag.draggingElement) screen.edits.finish(nudge = true)
        return true
    }

    /** Undo and redo by the letter on the key, on a Mac also with Cmd. A layout without Latin letters, like a Russian one, takes the place of the key instead. */
    private fun historyKey(keyInput: KeyEvent): Boolean {
        val key = keyInput.key
        if (!keyInput.hasControlDown() && !keyInput.hasControlDownWithQuirk()) return false
        //#if MC >= 26.3
        //$$ val named = org.lwjgl.sdl.SDLKeyboard.SDL_GetKeyFromScancode(key, 0, false)
        //#else
        val named = GLFW.glfwGetKeyName(key, 0)?.singleOrNull()?.lowercaseChar()?.code ?: 0
        //#endif
        val letter = when {
            named in 'a'.code..'z'.code -> named.toChar()
            key in InputConstants.KEY_A..InputConstants.KEY_Z -> 'a' + (key - InputConstants.KEY_A)
            else -> return false
        }
        if (letter != 'z' && letter != 'y') return false
        forward = letter == 'y' || keyInput.hasShiftDown()
        screen.undo(forward)
        return true
    }

    fun released(keyInput: KeyEvent): Boolean? {
        if (keyInput.key != heldKey) return null
        heldKey = -1
        when (keyInput.key) {
            InputConstants.KEY_G -> screen.configure(settings.copy(grid = !settings.grid))
            InputConstants.KEY_S -> screen.configure(settings.copy(snap = !settings.snap))
            InputConstants.KEY_L -> if (Tapestry.enabled) screen.configure(settings.copy(link = !settings.link))
            InputConstants.KEY_B -> screen.configure(settings.copy(blur = !settings.blur))
            InputConstants.KEY_H -> panel.toggle(EditorWindow.HELP)
        }
        return true
    }

    private companion object {
        val ARROWS = intArrayOf(InputConstants.KEY_LEFT, InputConstants.KEY_RIGHT, InputConstants.KEY_UP, InputConstants.KEY_DOWN)
        val TOGGLES = intArrayOf(InputConstants.KEY_G, InputConstants.KEY_S, InputConstants.KEY_L, InputConstants.KEY_B, InputConstants.KEY_H)
    }
}
