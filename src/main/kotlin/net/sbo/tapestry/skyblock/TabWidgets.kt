package net.sbo.tapestry.skyblock

import net.sbo.tapestry.api.Anchor
import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.EditorTarget
import net.sbo.tapestry.api.HudLayout
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.skyblock.ServerIcons.serverText
import net.sbo.tapestry.skyblock.scoreboard.BankTracker
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.scoreboard.TabSections
import net.sbo.weaveui.core.dsl.div

/** Separate draggable tab sections. Only packet changes and edits rebuild content. Drawing uses the mounted elements. */
internal object TabWidgets {
    val choices = Section.entries.filter { it.tab || it == Section.BANK || it == Section.GEMS || it == Section.BITS_AVAILABLE }
    val elements = ArrayList<SkyBlockElement>()
    private val sections = ArrayList<Section>()
    private val previous = HashMap<Section, List<String>>()
    private var editing = false
    var dirty = true

    fun section(target: EditorTarget): Section? {
        val index = elements.indexOf(target)
        return sections.getOrNull(index)
    }

    fun configure(settings: EditorSettings) {
        for (index in sections.indices.reversed()) {
            if (sections[index].name in settings.tabWidgets) continue
            val removed = elements.removeAt(index)
            previous.remove(sections.removeAt(index))
            Tapestry.unregister(removed)
            removed.clear()
        }
        for (section in choices) {
            if (section.name !in settings.tabWidgets || section in sections) continue
            val place = HudLayout(Anchor.TOP_LEFT, 8f, 8f + elements.size * 21f)
            val element = SkyBlockElement("tapestry:tab-" + section.name.lowercase(), section.title, place, Looks.extra)
            element.load()
            elements.add(element)
            sections.add(section)
            dirty = true
        }
        for (index in elements.indices) {
            val element = elements[index]
            if (element.look.update(settings.styles[element.id].orEmpty())) {
                previous.remove(sections[index])
                dirty = true
            }
        }
    }

    fun refresh(editor: Boolean) {
        if (elements.isEmpty() || !dirty && editing == editor) return
        editing = editor
        dirty = false
        val rows = TabSections.read()
        for (index in elements.indices) {
            val section = sections[index]
            val element = elements[index]
            val tabLines = rows[section]
            if (section == Section.BANK && !tabLines.isNullOrEmpty()) BankTracker.fromTab(tabLines.first())
            val resolved = if (section == Section.BANK) BankTracker.line()?.let(::listOf) else tabLines
            val lines = resolved ?: if (editor) listOf(section.title + " (Tab)") else emptyList()
            if (previous[section] == lines) continue
            previous[section] = lines
            if (lines.isEmpty()) {
                element.clear()
                continue
            }
            val look = element.look
            val text = look.css(Looks.TEXT)
            val smooth = ServerIcons.smooth(null, look.value(Looks.TEXT, StyleProp.FONT))
            val shadow = look.value(Looks.TEXT, StyleProp.SHADOW) == "true"
            element.update {
                div(className = "extra tab-widget", style = look.css(Looks.FRAME), key = look.revision) {
                    for (line in lines) div(style = text) { serverText(line, smooth, shadow) }
                }
            }
        }
    }

    fun reset() {
        TabSections.invalidate()
        previous.clear()
        for (element in elements) element.clear()
        dirty = true
    }

    fun clear() {
        reset()
        for (element in elements) Tapestry.unregister(element)
        elements.clear()
        sections.clear()
    }
}
