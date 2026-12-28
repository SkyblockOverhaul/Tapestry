package net.sbo.tapestry.vanilla.chat.input

import com.mojang.blaze3d.platform.InputConstants
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.input.MouseButtonEvent

/** Hands every left click in the open chat to [use]. When that returns true the chat does not get the click. */
internal fun onChatClick(use: (click: MouseButtonEvent) -> Boolean) = ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
    if (screen is ChatScreen) ScreenMouseEvents.allowMouseClick(screen).register { _, click ->
        click.button() != InputConstants.MOUSE_BUTTON_LEFT || !use(click)
    }
}

/** The same for the mouse wheel. The amount is positive for up. */
internal fun onChatScroll(use: (x: Double, y: Double, amount: Double) -> Boolean) = ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
    if (screen is ChatScreen) ScreenMouseEvents.allowMouseScroll(screen).register { _, x, y, _, amount -> !use(x, y, amount) }
}

/** Tells when the left button goes up. Minecraft itself does not remember a held button while a screen is open. */
internal fun onChatRelease(use: () -> Unit) = ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
    if (screen is ChatScreen) ScreenMouseEvents.allowMouseRelease(screen).register { _, click ->
        if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) use()
        true
    }
}
