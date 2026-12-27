package net.sbo.tapestry.skyblock.statbars

import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.style.Looks

/**
 * The elements of the five stats and the [Extra] parts. Each element is built again only when its own value, mode or style changed.
 * [peaks] outlives this object, so turning the bars off and on keeps the highest values.
 */
internal class StatBars(peaks: SessionPeaks) {
    val elements = Stat.entries.mapIndexedTo(ArrayList()) { index, stat ->
        val x = (index - 2) * 94f - 45f
        WeaveUIElement("tapestry:" + stat.name.lowercase(), stat.title, HudLayout(Anchor.BOTTOM, x, -98f), when (stat) {
            Stat.MANA -> Looks.mana
            Stat.HEALTH -> Looks.health
            else -> Looks.stat
        })
    }

    init {
        elements[Stat.HEALTH.ordinal].hiddenPart = Looks.HEARTS
    }

    var combineMana = false
        set(value) {
            if (field != value) changed = true
            field = value
        }

    var mergedOverflow: WeaveUIElement? = null
        private set
    private val manaMerge = ManaMerge(peaks)
    private val extras = ExtraFields(elements)
    private val parser = ActionStats(peaks, extras)
    private val last = arrayOfNulls<Reading>(elements.size)
    private val modes = arrayOfNulls<StatMode>(elements.size)
    private var original: Component? = null
    private var remainder: Component? = null
    private var expires = 0
    private var changed = true
    private var previewing = false
    private var liveData = false
    private var previousFormats: Map<String, String> = emptyMap()
    private var previousNameless: Set<String> = emptySet()
    private var previousStyles: Map<String, ElementStyle> = emptyMap()

    fun reading(stat: Stat) = last[stat.ordinal] ?: samples[stat.ordinal]

    /** The [Extra] parts of a message stay for 60 ticks from [tick]. An equal message is not parsed again. */
    fun receive(message: Component, tick: Int) {
        if (message != original) {
            remainder = parser.parse(message)
            changed = true
        } else if (remainder === original) remainder = message
        original = message
        if (remainder !== message) expires = tick + 60
    }

    /** What the vanilla action bar shows in place of [message], or null for nothing. Only the very object of the last [receive] is replaced. */
    fun filter(message: Component?): Component? = if (message === original) remainder else message

    fun clear() {
        original = null
        remainder = null
        expires = 0
        changed = true
        mergedOverflow = null
        manaMerge.clear()
        extras.clear()
        parser.reset()
        Hearts.reset()
        last.fill(null)
        modes.fill(null)
        for (element in elements) element.clear()
    }

    /**
     * Runs once per tick and after a message. Without a change it only compares a few fields.
     * The maps count as changed only when they are other objects.
     *
     * @param formats The stored [StatMode] by the name of the stat.
     * @param nameless The names of the stats that hide their label.
     */
    fun refresh(
        tick: Int,
        preview: Boolean,
        formats: Map<String, String>,
        nameless: Set<String>,
        styles: Map<String, ElementStyle>
    ) {
        val fresh = tick < expires
        val names = nameless !== previousNameless
        val restyled = styles !== previousStyles
        val moving = elements.any { it.look.moving }
        if (!changed && !names && !restyled && !moving && preview == previewing && fresh == liveData && formats === previousFormats) return
        previousStyles = styles
        if (names) modes.fill(null)
        previousNameless = nameless
        previewing = preview
        liveData = fresh
        previousFormats = formats
        changed = false
        extras.refresh(fresh, preview, styles)
        val liveMana = parser.readings[Stat.MANA.ordinal]
        val mana = liveMana ?: if (preview) samples[Stat.MANA.ordinal] else null
        val merge = combineMana && mana?.maximum ?: 0f > 0f && StatMode.from(formats[Stat.MANA.name]) != StatMode.TEXT
        mergedOverflow = if (merge) elements[Stat.OVERFLOW.ordinal] else null
        val overflow = parser.readings[Stat.OVERFLOW.ordinal]?.current ?: if (preview) samples[Stat.OVERFLOW.ordinal].current else 0f
        for (i in Stat.entries.indices) {
            val stat = Stat.entries[i]
            val element = elements[i]
            val live = parser.readings[i]
            val reading = when {
                merge && stat == Stat.MANA -> manaMerge.combine(checkNotNull(mana), overflow)
                merge && stat == Stat.OVERFLOW -> null
                live != null -> live
                preview -> samples[i]
                else -> null
            }
            val mode = StatMode.from(formats[stat.name])
            val look = element.look
            val styleChanged = look.update(styles[element.id].orEmpty()) or look.advance()
            if (reading == last[i] && mode == modes[i] && !styleChanged) continue
            last[i] = reading
            modes[i] = mode
            if (reading == null) {
                element.clear()
                continue
            }
            if (stat == Stat.HEALTH) element.hiddenPart = if (mode.hearts) Looks.BAR else Looks.HEARTS
            val label = if (stat.name in nameless) null else stat.title
            element.update { statView(stat, reading, mode, label, look) }
        }
    }

    private companion object {
        val samples = listOf(
            Reading("850/1,000", 850f, 1000f), Reading("420", 420f, 600f),
            Reading("600/1,000", 600f, 1000f), Reading("120", 120f, 200f), Reading("95/124", 95f, 124f)
        )
    }
}
