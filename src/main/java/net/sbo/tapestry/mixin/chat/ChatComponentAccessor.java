package net.sbo.tapestry.mixin.chat;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/**
 * The wrapped lines on display, the scroll position and the message history.
 * Tapestry only takes its own Twitch lines out of the history, when a moderator removed them there.
 */
@Mixin(ChatComponent.class)
public interface ChatComponentAccessor {
    @Accessor("trimmedMessages")
    List<GuiMessage.Line> tapestry$lines();

    @Accessor("allMessages")
    List<GuiMessage> tapestry$messages();

    @Accessor("chatScrollbarPos")
    int tapestry$scroll();
}
