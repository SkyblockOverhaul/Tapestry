package net.sbo.tapestry.editor.history

import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.menu.color.StyleColors
import net.sbo.tapestry.editor.menu.style.StyleCopy
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.statbars.stat.Stat
import net.sbo.tapestry.skyblock.statbars.view.StatMode

/**
 * Changes the look of elements and what the stats show. All changes of one slider or color while it moves are one gesture: the HUD
 * follows live, but the save and the undo step come once at the end.
 */
internal class StyleEdits(private val screen: HudEditorScreen, private val panel: EditorPanel, private val history: EditHistory) {
    private var styleGesture: String? = null
    private val settings get() = screen.settings
    private val context get() = screen.context
    private val groups get() = screen.groups

    /**
     * Changes one style property. Changes of the same property join one gesture.
     *
     * @param part The key of the style part. An empty text resets the whole element.
     * @param prop The property to change, or null to reset the whole part.
     * @param value The text to store in the format of [StyleProp], or null to return to the default.
     * @param commit True ends the gesture, saves and adds the undo step. False updates the HUD live and writes nothing to disk.
     */
    fun restyle(target: EditorTarget, part: String, prop: StyleProp?, value: String?, commit: Boolean) {
        val id = target.editorId
        val gesture = id + "/" + part + "/" + prop?.key
        if (styleGesture != gesture) {
            finishStyle()
            history.beginStyle(context, groups, settings.styles)
            styleGesture = gesture
        }
        val current = settings.styles
        val element = current[id].orEmpty()
        val nextElement = when {
            part.isEmpty() -> emptyMap()
            prop == null -> element - part
            else -> {
                val values = element[part].orEmpty()
                val next = if (value == null) values - prop.key else values + (prop.key to value)
                if (next.isEmpty()) element - part else element + (part to next)
            }
        }
        if (nextElement != element) {
            val next = if (nextElement.isEmpty()) current - id else current + (id to nextElement)
            screen.configure(settings.copy(styles = next), persist = commit)
        }
        if (commit) finishStyle()
    }

    private class Recolor(val base: Styles, val tone: String) {
        var last = tone
    }

    private var recolor: Recolor? = null

    /**
     * Changes a color in every place that has it. While it moves the start of the gesture stays the base, so running over another used color does not
     * catch that one too.
     *
     * @param from The color as the picker shows it now.
     * @param place Where the user picked it, or null outside of an element.
     * @param fresh True for the first change of a gesture.
     */
    fun recolor(from: String, to: String, place: StyleColors.Place?, fresh: Boolean, commit: Boolean) {
        val tone = StyleColors.tone(from) ?: return
        val next = StyleColors.tone(to) ?: return
        val running = recolor?.takeIf { !fresh && styleGesture == RECOLOR && it.last == tone }
        val step = running ?: Recolor(settings.styles, tone).also {
            finishStyle()
            history.beginStyle(context, groups, settings.styles)
            styleGesture = RECOLOR
            recolor = it
        }
        step.last = next
        val styles = StyleColors.swap(step.base, step.tone, to, place, settings.hiddenColors)
        if (styles != settings.styles) screen.configure(settings.copy(styles = styles), persist = commit)
        if (commit) finishStyle()
    }

    fun finishStyle() {
        if (styleGesture == null) return
        styleGesture = null
        recolor = null
        history.finish(groups, settings.styles)
        if (Tapestry.enabled && settings != Tapestry.editor) Tapestry.save(settings = settings)
        panel.changed()
    }

    fun dropGesture() {
        styleGesture = null
    }

    fun statShow(stat: String) = StatShow(stat, settings.statFormats[stat], stat in settings.hiddenStatNames)

    fun copyable(source: EditorTarget, target: EditorTarget) =
        source.editorId != target.editorId && screen.active(source) && screen.active(target) && StyleCopy.possible(source.styleParts, target.styleParts)

    /**
     * Copies the look as one undo step. Between two stats with a bar it also copies what they show. Hearts become a bar outside of
     * Health. With [colors] it also copies the text and bar colors that tell elements apart.
     */
    fun copyStyle(source: EditorTarget, target: EditorTarget, colors: Boolean) {
        if (!copyable(source, target)) return
        finishStyle()
        val styles = settings.styles
        val merged = StyleCopy.merge(source.styleParts, styles[source.editorId].orEmpty(), target.styleParts, styles[target.editorId].orEmpty(), colors)
        var next = settings.copy(styles = if (merged.isEmpty()) styles - target.editorId else styles + (target.editorId to merged))
        val from = SkyBlockHud.statFor(source)
        val to = SkyBlockHud.statFor(target)
        if (from != null && to != null) {
            val mode = StatMode.of(if (from.hasBar) from else to, settings.statFormats)
            val shown = if (mode.hearts && to != Stat.HEALTH) StatMode.of(mode.value, bar = true, hearts = false) else mode
            val names = settings.hiddenStatNames
            next = next.copy(
                statFormats = settings.statFormats + (to.name to shown.name),
                hiddenStatNames = if (from.name in names) names + to.name else names - to.name
            )
        }
        val stat = to?.name?.takeIf { from != null }
        history.beginStyle(context, groups, styles, stat?.let(::statShow))
        screen.configure(next)
        history.finish(groups, settings.styles, stat?.let(::statShow))
        panel.changed()
    }

    fun showStat(stat: String, change: (EditorSettings) -> EditorSettings) {
        finishStyle()
        history.beginStyle(context, groups, settings.styles, statShow(stat))
        screen.configure(change(settings))
        history.finish(groups, settings.styles, statShow(stat))
        panel.changed()
    }

    private companion object {
        const val RECOLOR = "recolor"
    }
}
