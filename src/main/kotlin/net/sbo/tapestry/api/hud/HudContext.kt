package net.sbo.tapestry.api.hud

import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.sbo.tapestry.api.editor.HudEditorScreen

/**
 * The situations with an own layout. [CHAT] is the open chat and [INVENTORY] the open player inventory. They follow [GAME] until the user
 * moves an element there. Every other screen counts as [GAME].
 *
 * The names are stored in the layout, see [HudLayout.overrides].
 */
enum class HudContext {
    GAME, CHAT, INVENTORY;

    internal companion object {
        /** The editor counts as the context it edits. */
        fun of(screen: Screen?) = when (screen) {
            is HudEditorScreen -> screen.context
            is ChatScreen -> CHAT
            is InventoryScreen -> INVENTORY
            else -> GAME
        }
    }
}
