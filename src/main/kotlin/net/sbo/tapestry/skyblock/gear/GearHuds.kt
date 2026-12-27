package net.sbo.tapestry.skyblock.gear

import net.minecraft.client.Minecraft
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.element.WeaveUIElement

internal class GearHuds {
    private val kinds = Gear.entries
    private val huds = arrayOfNulls<GearHud>(kinds.size)
    var elements: List<WeaveUIElement> = emptyList()
        private set
    val empty get() = elements.isEmpty()

    operator fun get(gear: Gear) = huds[gear.ordinal]

    /** [save] runs right before a HUD goes away, so its last place is not lost. */
    fun configure(settings: EditorSettings, save: () -> Unit) {
        for (i in huds.indices) {
            val existing = huds[i]
            if (kinds[i].enabled(settings)) {
                val current = existing ?: kinds[i].create().also {
                    huds[i] = it
                    it.element.load()
                }
                current.configure(settings.styles[current.element.id].orEmpty())
            } else if (existing != null) {
                save()
                existing.element.remove()
                huds[i] = null
            }
        }
        elements = huds.mapNotNull { it?.element }
    }

    fun clear() {
        for (hud in huds) hud?.clear()
    }

    fun clearLevel() {
        for (i in huds.indices) if (kinds[i].live) huds[i]?.clear()
    }

    fun refresh(mc: Minecraft) {
        for (hud in huds) hud?.refresh(mc)
    }

    fun release() {
        huds.fill(null)
        elements = emptyList()
    }
}
