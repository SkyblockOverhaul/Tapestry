package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.menu.limited
import net.sbo.tapestry.editor.menuIcon
import net.sbo.tapestry.editor.switch
import net.sbo.tapestry.vanilla.chat.hide.ChatHider
import net.sbo.tapestry.vanilla.chat.hide.HiddenMessage
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.input
import net.sbo.weaveui.core.dsl.span

private const val EXAMPLES = 3

/** The click finds a line only in the custom chat. The rules work in both. */
private val HIDE_HINT get() = if (Tapestry.editor?.customChat == true) "Shift + right click a line in the open chat to hide messages like it."
    else "Turn on the Chat feature to hide a line with Shift + right click."

private class HiderProps(val start: String, val close: () -> Unit)

/** @param start The text the input begins with. Then hiding it also closes the window. Empty for only the list. */
internal fun NodeBuilder.hiderWindow(start: String, close: () -> Unit) {
    settingsWindow("Hidden messages", close) { hiderControls(HiderProps(start, close)) }
}

private val hiderControls = component<HiderProps>("HiddenMessages") { props ->
    var simple by useState(props.start)
    var pattern by useState("")
    var regex by useState(false)
    val changes = useState(0)
    val recent = ChatHider.recent()
    val rule = HiddenMessage((if (regex) pattern else simple).trim(), regex)
    val blank = rule.text.isEmpty()
    val good = !blank && rule.valid && !rule.everything
    val found = if (good) recent.filter(rule::matches) else emptyList()
    val slow = rule.slow
    val usable = good && !slow

    fun hide() {
        if (!usable) return
        ChatHider.add(rule)
        if (props.start.isNotEmpty()) return props.close()
        simple = ""
        pattern = ""
        changes.update { it + 1 }
    }
    div(className = "help-section") {
        input(className = "search", value = if (regex) pattern else simple, placeholder = if (regex) "Regular expression" else "Message to hide",
            maxLength = HiddenMessage.MAX_LENGTH, autoFocus = true, onInput = { event ->
                val text = event.value.limited(HiddenMessage.MAX_LENGTH)
                if (regex) pattern = text else simple = text
            }, onKeyDown = { if (it.key == "Enter") hide() })
        div(className = "hide-line") {
            div(className = "menu-chips hide-kind") {
                chip("Simple", !regex, "* is anything, # is any number") { regex = false }
                chip("Regex", regex, "For those who know regular expressions") {
                    if (!regex && simple.isNotBlank()) pattern = HiddenMessage.toRegex(simple.trim())
                    regex = true
                }
            }
            div(className = "help-detail hide-note") {
                +when {
                    blank && regex -> "Hides every message it is found in."
                    blank -> "* is anything, # is any number."
                    !rule.valid -> "This regex has a mistake."
                    slow -> "This regex takes too long."
                    rule.everything -> "This would hide the whole chat."
                    else -> "Hides ${found.size} of the last ${recent.size} messages."
                }
            }
            button(className = "help-close", disabled = !usable, onClick = { hide() }) { +"Hide" }
        }
        for (text in found.distinct().take(EXAMPLES)) div(className = "hide-example", title = text) { +text }
    }
    if (ChatHider.rules.isEmpty() && props.start.isEmpty()) div(className = "help-detail") { +HIDE_HINT }
    if (ChatHider.rules.isNotEmpty()) div(className = "help-section") {
        for (entry in ChatHider.rules) div(className = "hide-rule" + if (entry.on) "" else " off", key = "${entry.regex}/${entry.text}") {
            span(className = "hide-text", title = entry.text) { +entry.text }
            if (entry.regex) span(className = "hide-tag") { +"Regex" }
            switch(entry.on, if (entry.on) "Show these messages again" else "Hide these messages") {
                ChatHider.toggle(entry)
                changes.update { it + 1 }
            }
            menuIcon("delete", "Delete") {
                ChatHider.remove(entry)
                changes.update { it + 1 }
            }
        }
    }
}
