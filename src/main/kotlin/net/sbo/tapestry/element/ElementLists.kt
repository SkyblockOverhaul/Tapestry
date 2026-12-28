package net.sbo.tapestry.element

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.hud.HudContext

/** Runs every frame. An element without content or a hidden one only pays a few comparisons. */
internal fun List<WeaveUIElement>.draw(ctx: GuiGraphicsExtractor, context: HudContext, width: Int, height: Int) {
    for (i in indices) {
        val element = this[i]
        if (!element.present) continue
        element.resolve(context, width, height)
        HudOrder.show(ctx, element)
    }
}

/** Stores the places that changed since the last time. */
internal fun List<WeaveUIElement>.save() {
    val changes = filter { it.dirty }
    if (changes.isEmpty()) return
    Tapestry.save(changes.associate { it.id to it.snapshot() })
    changes.forEach { it.saved() }
}
