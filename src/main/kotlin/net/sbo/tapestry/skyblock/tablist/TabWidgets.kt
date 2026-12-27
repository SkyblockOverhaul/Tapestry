package net.sbo.tapestry.skyblock.tablist

import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.skyblock.scoreboard.BankTracker
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.scoreboard.TabSections
import net.sbo.tapestry.style.Looks

/** Single sections of the player list as own draggable elements. The custom tab list does not have to be on for them. */
internal object TabWidgets {
    val choices = Section.entries.filter { it.tab || it in Section.balances }
    val elements = ArrayList<WeaveUIElement>()
    private val sections = ArrayList<Section>()
    private val previous = HashMap<Section, List<String>>()
    private var editing = false
    var dirty = true

    fun section(target: EditorTarget): Section? = sections.getOrNull(elements.indexOf(target))

    fun configure(settings: EditorSettings) {
        for (index in sections.indices.reversed()) {
            if (sections[index].name in settings.tabWidgets) continue
            val removed = elements.removeAt(index)
            previous.remove(sections.removeAt(index))
            removed.remove()
        }
        for (section in choices) {
            if (section.name !in settings.tabWidgets || section in sections) continue
            val place = HudLayout(Anchor.TOP_LEFT, 8f, 8f + elements.size * 21f)
            val element = WeaveUIElement("tapestry:tab-" + section.name.lowercase(), section.title, place, Looks.extra)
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

    /** Runs once per tick inside SkyBlock. In the editor a section without lines shows its name. */
    fun refresh(editor: Boolean) {
        for (index in elements.indices) if (elements[index].look.advance()) {
            previous.remove(sections[index])
            dirty = true
        }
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
            element.lines(lines)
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
        elements.forEach { it.remove() }
        elements.clear()
        sections.clear()
    }
}
