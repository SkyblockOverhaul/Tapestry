package net.sbo.tapestry.vanilla.text

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.mixin.hud.HudTextAccessor
import net.sbo.tapestry.vanilla.VanillaHud

internal object HeldItemName : TextLayer(Component.literal("Held item name").withStyle(ChatFormatting.GOLD)) {
    private const val FADE_TICKS = 10f

    private var stack: ItemStack? = null
    private var name: Component? = null
    override val layer get() = VanillaHud.heldItem

    override fun switched(settings: EditorSettings) = settings.customHeldItem

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customHeldItem = on)

    /** Builds the name like Minecraft: rarity color and italics for renamed items, both below the own style of the name. */
    override fun read(mc: Minecraft, hud: HudTextAccessor): Component? {
        val item = hud.`tapestry$heldItem`()
        if (hud.`tapestry$heldItemTime`() <= 0 || item.isEmpty) return null
        if (stack !== item) {
            stack = item
            val built = Component.empty().append(item.hoverName).withStyle(item.rarity.color())
            name = if (item.has(DataComponents.CUSTOM_NAME)) built.withStyle(ChatFormatting.ITALIC) else built
        }
        return name
    }

    override fun alpha(hud: HudTextAccessor) = hud.`tapestry$heldItemTime`() / FADE_TICKS

    /** Without health and food bars, like in creative mode, the text sits lower. */
    override fun offset(mc: Minecraft) = if (mc.gameMode?.canHurtPlayer() == false) 45 else 59

    override fun release() {
        super.release()
        stack = null
        name = null
    }
}
