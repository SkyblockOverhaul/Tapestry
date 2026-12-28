package net.sbo.tapestry.skyblock.statbars

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.LivingEntity
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.skyblock.statbars.stat.ActionStats
import net.sbo.tapestry.skyblock.statbars.stat.SessionPeaks
import net.sbo.tapestry.skyblock.statbars.stat.Stat
import net.sbo.tapestry.skyblock.statbars.view.StatAlarm

/**
 * Creates [StatBars] when the user turns them on and holds the settings for them.
 * While they are off it only follows the highest values, so an estimated maximum is right when they come on later.
 */
internal class StatHud {
    private val peaks = SessionPeaks()
    private val alarm = StatAlarm()
    private var bars: StatBars? = null
    private var observing: ActionStats? = null
    private var lastObserved: Component? = null
    private var formats: Map<String, String> = emptyMap()
    private var nameless: Set<String> = emptySet()
    private var styles: Map<String, ElementStyle> = emptyMap()
    val on get() = bars != null
    val elements get() = bars?.elements.orEmpty()
    val mergedOverflow get() = bars?.mergedOverflow

    fun statFor(target: EditorTarget): Stat? {
        val elements = bars?.elements ?: return null
        for (i in Stat.entries.indices) if (elements[i] === target) return Stat.entries[i]
        return null
    }

    fun reading(target: EditorTarget) = statFor(target)?.let { bars?.reading(it) }

    /** [save] runs right before the elements go away, so their last places are not lost. */
    fun configure(settings: EditorSettings, save: () -> Unit) {
        formats = settings.statFormats
        nameless = settings.hiddenStatNames
        styles = settings.styles
        val existing = bars
        if (!settings.statBars && existing != null) {
            save()
            for (element in elements) Tapestry.unregister(element)
            existing.clear()
            alarm.reset()
            bars = null
        } else if (settings.statBars && existing == null) {
            observing = null
            lastObserved = null
            val next = StatBars(peaks)
            bars = next
            for (element in next.elements) element.load()
        }
        bars?.combineMana = settings.combineMana
        bars?.effectiveHealth = settings.effectiveHealth
    }

    fun observe(message: Component?) {
        if (message != null && message != lastObserved) {
            val parser = observing ?: ActionStats(peaks).also { observing = it }
            parser.parse(message)
        }
        lastObserved = message
    }

    fun receive(message: Component, tick: Int, preview: Boolean) {
        bars?.receive(message, tick)
        refresh(tick, preview)
    }

    fun show(message: Component?, tick: Int, preview: Boolean) {
        bars?.show(message, tick)
        refresh(tick, preview)
    }

    /** Runs once per tick inside SkyBlock and tells the user when no stats arrive. */
    fun watch(tick: Int) {
        val active = bars ?: return
        if (alarm.due(tick, active.foundAt)) Minecraft.getInstance().gui.hud.chat.addClientSystemMessage(Component.literal(StatAlarm.TEXT))
    }

    /** Runs once per tick inside SkyBlock, before [refresh]. */
    fun follow(rift: Boolean, player: LivingEntity?) {
        bars?.follow(rift, player)
    }

    /** Runs once per tick and after a message. */
    fun refresh(tick: Int, preview: Boolean) {
        bars?.refresh(tick, preview, formats, nameless, styles)
    }

    fun filter(original: Component?): Component? {
        val active = bars ?: return original
        return active.filter(original)
    }

    fun clear() {
        alarm.reset()
        bars?.clear()
    }

    fun endSession() {
        peaks.reset()
        observing = null
        lastObserved = null
    }

    fun release() {
        bars = null
        formats = emptyMap()
        nameless = emptySet()
        styles = emptyMap()
    }
}
