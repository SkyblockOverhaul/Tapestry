package net.sbo.tapestry.editor.tour

import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.editor.EditorPanel

/** The short tour that opens by itself the first time and again from the help. The editor below it keeps working. */
internal class Tour(private val panel: EditorPanel) {
    private var step: TourStep? = null
    private var asked = false

    /** The page that shows, or null while no tour runs. */
    val current: TourStep?
        get() {
            if (!asked) {
                asked = true
                if (Tapestry.enabled && !panel.screen.settings.toured) step = TourStep.WELCOME
            }
            return step
        }

    val mark get() = step?.mark?.let { " $it" }.orEmpty()

    fun start() {
        asked = true
        step = TourStep.WELCOME
        panel.closeCover()
        panel.options(null)
        panel.collapse(false)
    }

    fun move(by: Int) {
        val next = TourStep.entries.getOrNull((step?.ordinal ?: return) + by) ?: return end()
        step = next
        panel.changed()
    }

    /** False when no tour runs. */
    fun stop(): Boolean {
        if (step == null) return false
        end()
        return true
    }

    private fun end() {
        step = null
        val settings = panel.screen.settings
        if (settings.toured) panel.changed() else panel.screen.configure(settings.copy(toured = true))
    }

    fun covers(x: Int, y: Int) = step != null &&
        panel.screen.root.document.body.querySelector("#tour")?.getBoundingClientRect()?.contains(x.toFloat(), y.toFloat()) == true
}
