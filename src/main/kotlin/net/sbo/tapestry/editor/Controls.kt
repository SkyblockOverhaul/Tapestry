package net.sbo.tapestry.editor

import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.span

internal fun NodeBuilder.glyph(icon: String, hint: String) = img("tapestry:icons/$icon.svg", className = "glyph", alt = hint)

internal fun NodeBuilder.iconButton(icon: String, hint: String, state: String = "", disabled: Boolean = false, action: () -> Unit) =
    button(className = "icon $state", title = hint, disabled = disabled, onClick = { action() }) { glyph(icon, hint) }

/** The smaller icon button of the menus and windows. */
internal fun NodeBuilder.menuIcon(icon: String, hint: String, state: String = "", disabled: Boolean = false, action: () -> Unit) =
    button(className = "menu-icon $state", title = hint, disabled = disabled, onClick = { action() }) { glyph(icon, hint) }

/** A flat button. In a row of them the one that is [on] stands out. [style] is one more CSS class. */
internal fun NodeBuilder.chip(
    label: String, on: Boolean = false, hint: String? = null, disabled: Boolean = false, style: String = "", key: Any? = null, action: () -> Unit
) = button(className = "menu-chip $style" + if (on) " on" else "", title = hint, disabled = disabled, key = key, onClick = { action() }) { +label }

/** A button of the panel strips that stays lit while it is [on]. */
internal fun NodeBuilder.stripButton(
    label: String, on: Boolean, hint: String, disabled: Boolean = false, key: Any? = null, action: () -> Unit
) = button(className = if (on) "on" else "", title = hint, disabled = disabled, key = key, onClick = { action() }) { +label }

internal fun NodeBuilder.check(label: String, on: Boolean, hint: String, style: String = "", action: () -> Unit) =
    button(className = "menu-check $style" + if (on) " on" else "", title = hint, onClick = { action() }) {
        span(className = "menu-box") { if (on) +"x" }
        span { +label }
    }

internal fun NodeBuilder.switch(on: Boolean, hint: String, action: () -> Unit) =
    button(className = "switch" + if (on) " on" else "", title = hint, onClick = { action() }) { span(className = "knob") {} }
