package net.sbo.tapestry.skyblock.statbars

import kotlin.math.ceil
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.LivingEntity
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.skyblock.statbars.stat.ActionStats
import net.sbo.tapestry.skyblock.statbars.stat.EffectiveHealth
import net.sbo.tapestry.skyblock.statbars.stat.Extra
import net.sbo.tapestry.skyblock.statbars.stat.ManaMerge
import net.sbo.tapestry.skyblock.statbars.stat.Reading
import net.sbo.tapestry.skyblock.statbars.stat.SessionPeaks
import net.sbo.tapestry.skyblock.statbars.stat.Stat
import net.sbo.tapestry.skyblock.statbars.view.Hearts
import net.sbo.tapestry.skyblock.statbars.view.StatMode
import net.sbo.tapestry.skyblock.statbars.view.statView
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
            Stat.DEFENSE -> Looks.number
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

    var effectiveHealth = false
        set(value) {
            if (field != value) {
                changed = true
                modes.fill(null)
            }
            field = value
        }

    var mergedOverflow: WeaveUIElement? = null
        private set
    private val manaMerge = ManaMerge(peaks)
    private val effective = EffectiveHealth()
    private val extras = ExtraFields(elements)
    private val parser = ActionStats(peaks, extras)

    /** Cuts the stats another mod left in its version of the message. The values already came with the original one. */
    private val cutter = ActionStats(SessionPeaks(), cuts = true)
    private val last = arrayOfNulls<Reading>(elements.size)
    private val modes = arrayOfNulls<StatMode>(elements.size)
    private var original: Component? = null
    private var remainder: Component? = null
    private var shown: Component? = null
    private var shownRemainder: Component? = null
    private var heard = NEVER
    private var expires = 0

    /** The tick of the last message with a stat, or null. */
    var foundAt: Int? = null
        private set
    private var changed = true
    private var inRift = false
    private var own: Reading? = null
    private var previewing = false
    private var liveData = false
    private var previousFormats: Map<String, String> = emptyMap()
    private var previousNameless: Set<String> = emptySet()
    private var previousStyles: Map<String, ElementStyle> = emptyMap()

    /**
     * In the Rift the action bar has no health, so the hearts of the [player] count there. There is also no Overflow Mana to merge. The values from before the change of the
     * area must not stay. Runs once per tick.
     */
    fun follow(rift: Boolean, player: LivingEntity?) {
        if (rift != inRift) {
            inRift = rift
            parser.reset()
            original = null
            own = null
            changed = true
        }
        if (!rift || player == null) return
        val current = ceil(player.health + player.absorptionAmount)
        val maximum = ceil(player.maxHealth)
        if (own?.current == current && own?.maximum == maximum) return
        own = Reading("${current.toInt()}/${maximum.toInt()}", current, maximum)
        changed = true
    }

    /** The Rift has hearts and no Defense, so the hearts stay as they are there. */
    private fun live(stat: Stat): Reading? {
        val reading = parser.readings[stat.ordinal]
        if (stat != Stat.HEALTH) return reading
        if (reading == null || inRift || !effectiveHealth) return reading ?: own
        return effective.of(reading, parser.readings[Stat.DEFENSE.ordinal]?.current ?: 0f)
    }

    private fun sample(stat: Stat) = if (stat == Stat.HEALTH && effectiveHealth) effectiveSample else samples[stat.ordinal]

    private fun title(stat: Stat) = if (stat == Stat.HEALTH && effectiveHealth && !inRift) "Effective Health" else stat.title

    fun reading(stat: Stat) = last[stat.ordinal] ?: sample(stat)

    /** Takes a message as the server sent it. The [Extra] parts stay for 60 ticks from [tick]. An equal message is not parsed again. */
    fun receive(message: Component, tick: Int) {
        heard = tick
        read(message, tick)
    }

    /** Takes the text that reaches the action bar. When no message of the server came before it, the stats are read from here. */
    fun show(message: Component?, tick: Int) {
        val served = heard != NEVER && tick - heard in 0..SERVED_TICKS
        if (message == null && !served) return clear()
        if (message != null && !served) read(message, tick)
        shownRemainder = when {
            message == null -> null
            message == original -> if (remainder === original) message else remainder
            message == shown -> if (shownRemainder === shown) message else shownRemainder
            else -> cutter.parse(message)
        }
        shown = message
    }

    private fun read(message: Component, tick: Int) {
        if (message != original) {
            remainder = parser.parse(message)
            changed = true
        } else if (remainder === original) remainder = message
        original = message
        if (remainder !== message) expires = tick + 60
        if (parser.hit) foundAt = tick
    }

    /** What the vanilla action bar shows in place of [message], or null for nothing. Only the very object of the last [show] is replaced. */
    fun filter(message: Component?): Component? = if (message === shown) shownRemainder else message

    fun clear() {
        original = null
        remainder = null
        shown = null
        shownRemainder = null
        heard = NEVER
        foundAt = null
        expires = 0
        changed = true
        mergedOverflow = null
        manaMerge.clear()
        effective.clear()
        extras.clear()
        parser.reset()
        own = null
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
        val merge = combineMana && !inRift && mana?.maximum ?: 0f > 0f && StatMode.of(Stat.MANA, formats) != StatMode.TEXT
        mergedOverflow = if (merge) elements[Stat.OVERFLOW.ordinal] else null
        val overflow = parser.readings[Stat.OVERFLOW.ordinal]?.current ?: if (preview) samples[Stat.OVERFLOW.ordinal].current else 0f
        for (i in Stat.entries.indices) {
            val stat = Stat.entries[i]
            val element = elements[i]
            val live = live(stat)
            val reading = when {
                merge && stat == Stat.MANA -> manaMerge.combine(checkNotNull(mana), overflow)
                merge && stat == Stat.OVERFLOW -> null
                live != null -> live
                preview -> sample(stat)
                else -> null
            }
            val mode = StatMode.of(stat, formats)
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
            val label = if (stat.name in nameless) null else title(stat)
            element.update { statView(stat, reading, mode, label, look) }
        }
    }

    private companion object {
        const val NEVER = Int.MIN_VALUE

        /** Hypixel sends the action bar at least every few seconds. */
        const val SERVED_TICKS = 100
        val effectiveSample = Reading("4,420/5,200", 4420f, 5200f)
        val samples = listOf(
            Reading("850/1,000", 850f, 1000f), Reading("420", 420f, 600f),
            Reading("600/1,000", 600f, 1000f), Reading("120", 120f, 200f), Reading("95/124", 95f, 124f)
        )
    }
}
