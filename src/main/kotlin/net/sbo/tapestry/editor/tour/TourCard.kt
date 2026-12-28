package net.sbo.tapestry.editor.tour

import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.io.Links
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span

private const val WIDTH = 250

internal fun NodeBuilder.tourCard(panel: EditorPanel, step: TourStep) {
    val tour = panel.tour
    val last = step == TourStep.entries.last()
    div(className = "tour", id = "tour", style = "left: ${panel.frame.beside(WIDTH) - WIDTH / 2}px;") {
        div(className = "tour-title") { +step.title }
        div(className = "help-detail tour-text") { +step.text }
        div(className = "tour-actions") {
            span(className = "tour-count") { +"${step.ordinal + 1} / ${TourStep.entries.size}" }
            if (last) chip("Open guide", false, "Opens the guide in your browser") { Links.open(Links.GUIDE) }
            else chip("Skip") { tour.stop() }
            if (step.ordinal > 0) chip("Back") { tour.move(-1) }
            button(className = "help-close", onClick = { tour.move(1) }) { +if (last) "Start" else "Next" }
        }
    }
}
