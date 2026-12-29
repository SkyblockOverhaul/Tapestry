package net.sbo.tapestry.mixin.hud;

import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BakedSheetGlyph.class)
public interface SheetGlyphAccessor {
    @Accessor("u0")
    float tapestry$u0();

    @Accessor("u1")
    float tapestry$u1();

    @Accessor("v0")
    float tapestry$v0();

    @Accessor("v1")
    float tapestry$v1();

    @Mutable
    @Accessor("u0")
    void tapestry$u0(float value);

    @Mutable
    @Accessor("u1")
    void tapestry$u1(float value);

    @Mutable
    @Accessor("v0")
    void tapestry$v0(float value);

    @Mutable
    @Accessor("v1")
    void tapestry$v1(float value);
}
