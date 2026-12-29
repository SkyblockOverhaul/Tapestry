package net.sbo.tapestry.skyblock

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.inventory.AbstractContainerMenu

private const val INVENTORY = 36

/** How many slots come before those of the player. */
internal val AbstractContainerMenu.ownSlots get() = (slots.size - INVENTORY).coerceAtLeast(0)

/** Notices when the open container menu is another one or got new content, so a menu is read only then. */
internal class MenuWatch {
    private var menu: AbstractContainerMenu? = null
    private var state = -1

    /** True when the screen from the last [next] shows another menu than before. */
    var opened = false
        private set

    /** The screen of the menu when it has something new to read, else null. Runs once per tick. */
    fun next(mc: Minecraft): AbstractContainerScreen<*>? {
        val screen = screen(mc)
        if (screen == null) {
            forget()
            return null
        }
        val current = screen.menu
        opened = current !== menu
        if (!opened && current.stateId == state) return null
        menu = current
        state = current.stateId
        return screen
    }

    fun screen(mc: Minecraft) = mc.gui.screen() as? AbstractContainerScreen<*>

    /** The open menu counts as a new one again. */
    fun forget() {
        menu = null
        state = -1
    }
}
