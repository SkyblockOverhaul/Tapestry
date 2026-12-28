package net.sbo.tapestry.mixin.chat;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** What an input box shows right now. Editing stays in Minecraft. */
@Mixin(EditBox.class)
public interface EditBoxAccessor {
    @Accessor("displayPos")
    int tapestry$displayPos();

    @Accessor("highlightPos")
    int tapestry$highlightPos();

    @Accessor("suggestion")
    String tapestry$suggestion();

    @Accessor("textX")
    int tapestry$textX();

    @Accessor("textY")
    int tapestry$textY();

    @Invoker("applyFormat")
    FormattedCharSequence tapestry$format(String text, int offset);
}
