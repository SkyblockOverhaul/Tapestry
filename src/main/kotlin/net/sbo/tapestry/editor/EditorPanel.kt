package net.sbo.tapestry.editor

import net.sbo.tapestry.skyblock.CustomFrames
import net.sbo.tapestry.api.EditorTarget
import net.sbo.tapestry.api.HudContext
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.SkyBlockHud
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.skyblock.statbars.Reading
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.VComponent
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.input
import net.sbo.weaveui.core.dsl.scroll
import net.sbo.weaveui.core.dsl.span

/** Reconcile only on a changed list or an input action. Search waits for a pause in typing. */
internal class EditorPanel {
    lateinit var screen: HudEditorScreen
    private var refresh: (() -> Unit)? = null
    private var query = ""
    private var search = ""
    private var searchAt = 0L
    private var collapsed = false
    var help = false
        private set
    var preferences = false
        private set

    /** Help or settings cover the editor. Clicks and keys then belong to that window. */
    val covered get() = help || preferences

    private var menuReading: Reading? = null
    val menu = OptionsWindow()
    val menuOpen get() = menu.target != null

    fun options(target: EditorTarget?, x: Int? = null, y: Int? = null) {
        screen.finishStyle()
        screen.root.document.focusedElement?.blur()
        menu.open(screen, target)
        if (target != null) {
            screen.select(target)
            if (x == null || y == null || !covers(x, y)) reveal(target)
        }
        changed()
    }

    fun toggleHelp() {
        if (grip != null || screen.draggingElement) return
        if (!help) screen.root.document.focusedElement?.blur()
        help = !help
        changed()
    }

    fun togglePreferences() {
        if (grip != null || screen.draggingElement) return
        if (!preferences) screen.root.document.focusedElement?.blur()
        preferences = !preferences
        changed()
    }

    /** Closes help or settings. Returns false when neither is open. */
    fun closeCover(): Boolean {
        if (help) toggleHelp() else if (preferences) togglePreferences() else return false
        return true
    }
    private val rows = ArrayList<EditorTarget>()

    fun changed() {
        refresh?.invoke()
        if (hovered != null) relabel()
    }

    private var grip: Element? = null
    private var gripX = 0.0
    private var gripY = 0.0
    private var left = 0
    private var top = 0
    private var viewportWidth = 0
    private var viewportHeight = 0
    private var panelWidth = 0
    private var panelHeight = 0
    private var resizeX = 0
    private var resizeY = 0
    private val minWidth get() = minOf(222, screen.width - 12)
    private val minHeight get() = minOf(224, screen.height - 12)
    private val rangeX get() = (screen.width - panelWidth - 12).coerceAtLeast(0)
    private val rangeY get() = (screen.height - panelHeight - 12).coerceAtLeast(0)
    private val position get() = "left: ${left}px; top: ${top}px;"
    private val style get() = "${position} width: ${panelWidth}px; height: ${panelHeight}px;"

    private var hovered: EditorTarget? = null
    private var hoverStyle = ""

    fun covers(x: Int, y: Int): Boolean {
        if (covered || menu.dragging || menu.contains(x, y) || grip != null) return true
        if (menu.copying) return false
        val w = if (collapsed) 34 else panelWidth
        val h = if (collapsed) 20 else panelHeight
        return x >= left && x < left + w && y >= top && y < top + h
    }

    fun hover(target: EditorTarget?, x: Int, y: Int) {
        if (target === hovered) return
        hovered = target
        if (target != null) {
            val horizontal = if (x < screen.width / 2) "left: ${x + 8}px;" else "right: ${screen.width - x + 8}px;"
            val vertical = if (y < 24) "top: ${y + 10}px;" else "bottom: ${screen.height - y + 6}px;"
            hoverStyle = "$horizontal $vertical"
        }
        refreshHover?.invoke()
    }

    /** Draws the hover label again when its text changed under a resting pointer. */
    fun relabel() {
        refreshHover?.invoke()
    }

    private var refreshHover: (() -> Unit)? = null
    private val hoverName = component("TapestryHover") {
        val revision = useState(0)
        refreshHover = { revision.update { it + 1 } }
        hovered?.let { target ->
            div(className = "hover-name", style = hoverStyle) { +if (menu.copying) menu.pickLabel(screen, target) else target.label }
        }
    }

    fun grab(x: Double, y: Double): Boolean {
        val body = screen.root.document.body
        if (collapsed || !covers(x.toInt(), y.toInt())) return false
        resizeX = edge(x - left, panelWidth)
        resizeY = edge(y - top, panelHeight)
        if (resizeX == 0 || resizeY == 0) {
            resizeX = 0
            resizeY = 0
            val title = body.querySelector("#grip") ?: return false
            if (!title.getBoundingClientRect().contains(x.toFloat(), y.toFloat())) return false
        }
        grip = body.querySelector("#panel") ?: return false
        gripX = x - left - if (resizeX > 0) panelWidth else 0
        gripY = y - top - if (resizeY > 0) panelHeight else 0
        return true
    }

    private fun edge(offset: Double, size: Int) = when {
        offset < 11 -> -1
        offset >= size - 11 -> 1
        else -> 0
    }

    private fun resize(node: Element, x: Int, y: Int) {
        val right = left + panelWidth
        val bottom = top + panelHeight
        val w = if (resizeX < 0) right - x.coerceIn(6, right - minWidth)
        else (x - left).coerceIn(minWidth, screen.width - left - 6)
        val h = if (resizeY < 0) bottom - y.coerceIn(6, bottom - minHeight)
        else (y - top).coerceIn(minHeight, screen.height - top - 6)
        if (w == panelWidth && h == panelHeight) return
        if (resizeX < 0) left = right - w
        if (resizeY < 0) top = bottom - h
        panelWidth = w
        panelHeight = h
        node.inlineStyle = style
    }

    fun drag(x: Double, y: Double): Boolean {
        val node = grip ?: return false
        if (resizeX != 0) {
            resize(node, (x - gripX).toInt(), (y - gripY).toInt())
            return true
        }
        val nextX = (x - gripX).toInt().coerceIn(6, rangeX + 6)
        val nextY = (y - gripY).toInt().coerceIn(6, rangeY + 6)
        if (nextX != left || nextY != top) {
            left = nextX
            top = nextY
            node.inlineStyle = style
        }
        return true
    }

    fun release(): Boolean {
        if (grip == null) return false
        grip = null
        val prefs = screen.settings
        screen.configure(prefs.copy(
            panelWidth = if (resizeX == 0) prefs.panelWidth else panelWidth,
            panelHeight = if (resizeY == 0) prefs.panelHeight else panelHeight,
            panelX = if (rangeX == 0) prefs.panelX else (left - 6f) / rangeX,
            panelY = if (rangeY == 0) prefs.panelY else (top - 6f) / rangeY
        ))
        return true
    }

    private var lastX = 0
    private var lastY = 0
    private var lastScale = 1f
    private var dragging = false

    fun sync(items: List<EditorTarget>, selected: EditorTarget?, moving: Boolean) {
        menu.settle(screen)
        if (viewportWidth != screen.width || viewportHeight != screen.height) {
            menu.release()
            menu.fit(screen, resized = true)
            viewportWidth = screen.width
            viewportHeight = screen.height
            grip = null
            panelWidth = screen.settings.panelWidth.coerceIn(minWidth, screen.width - 12)
            panelHeight = screen.settings.panelHeight.coerceIn(minHeight, screen.height - 12)
            left = 6 + (rangeX * screen.settings.panelX.coerceIn(0f, 1f)).toInt()
            top = 6 + (rangeY * screen.settings.panelY.coerceIn(0f, 1f)).toInt()
            changed()
        }
        if (dragging != moving) {
            dragging = moving
            if (!moving && selected != null) revealSelector = ".selected"
            changed()
        }
        if (moving) return
        if (selected != null && (lastX != selected.renderX.toInt() || lastY != selected.renderY.toInt() || lastScale != selected.scale)) {
            lastX = selected.renderX.toInt()
            lastY = selected.renderY.toInt()
            lastScale = selected.scale
            changed()
        }
        if (searchAt != 0L && System.nanoTime() >= searchAt) {
            search = query.trim()
            searchAt = 0L
            changed()
        }
        val reading = menu.target?.let { SkyBlockHud.reading(it) }
        if (menuReading !== reading) {
            menuReading = reading
            changed()
        }
        if (rows == items) return
        menu.target?.let { if (it !in items) options(null) }
        rows.clear()
        rows.addAll(items)
        changed()
    }

    private var revealSelector: String? = null
    private var anchor: String? = null
    private var anchorY = 0f

    private fun row(list: Element, id: String): Element? {
        val children = list.children
        for (i in children.indices) {
            val child = children[i] as? Element ?: continue
            if (child.id == id) return child
        }
        return null
    }

    private fun toggleVisibility(target: EditorTarget) {
        val list = screen.root.document.body.querySelector("#elements")
        val item = list?.let { row(it, target.editorId) }
        if (item != null) {
            anchor = target.editorId
            anchorY = item.getBoundingClientRect().y
            revealSelector = null
        }
        screen.hide(target)
    }

    fun reveal(target: EditorTarget) {
        if (!target.label.contains(query.trim(), ignoreCase = true) || !target.label.contains(search, ignoreCase = true)) {
            clearSearch()
        }
        revealSelector = ".selected"
        changed()
    }

    private fun clearSearch() {
        query = ""
        search = ""
        searchAt = 0L
        searchVersion++
    }

    /** Changes when the search is cleared from outside. The search box is keyed on it and starts empty again. */
    private var searchVersion = 0

    /**
     * The search box keeps its own text state. It re-renders alone on every key, so typing never waits.
     * The list filters only after a short pause, see [sync].
     */
    private val searchBox = component("TapestrySearch") {
        var text by useState(query)
        input(className = "search", placeholder = "Find an element", value = text, onInput = {
            text = it.value
            query = it.value
            searchAt = System.nanoTime() + 100_000_000L
        })
    }

    /** Wait for the selected row to have its final box. Manual scrolling stays independent after that. */
    fun afterLayout() {
        if (collapsed || dragging || anchor == null && revealSelector == null) return
        val list = screen.root.document.body.querySelector("#elements") ?: return
        val id = anchor
        if (id != null) {
            anchor = null
            val item = row(list, id) ?: return
            list.scrollTop += item.getBoundingClientRect().y - anchorY
            return
        }
        val selector = revealSelector ?: return
        revealSelector = null
        val row = list.querySelector(selector) ?: return
        val view = list.getBoundingClientRect()
        val bounds = row.getBoundingClientRect()
        if (bounds.y >= view.y && bounds.bottom <= view.bottom) return
        val delta = bounds.y - view.y - (view.height - bounds.height) * 0.5f
        list.scrollTop = (list.scrollTop + delta).coerceIn(0f, list.maxScrollTop)
    }

    private fun NodeBuilder.iconButton(icon: String, hint: String, state: String = "", disabled: Boolean = false, action: () -> Unit) {
        button(className = "icon $state", title = hint, disabled = disabled, onClick = { action() }) {
            img("tapestry:icons/$icon.svg", className = "glyph", alt = hint)
        }
    }

    private fun contextName(mode: HudContext) = mode.name.lowercase().replaceFirstChar(Char::uppercaseChar)

    private fun NodeBuilder.entry(target: EditorTarget, enabled: Boolean, inactive: Boolean) {
        val selected = screen.selected === target
        val state = if (selected) " selected" else ""
        val status = if (inactive) " missing" else if (target.hidden) " hidden-row" else ""
        div(className = "row$state$status", key = target.editorId, id = target.editorId,
            onContextMenu = { if (enabled) options(target, it.clientX.toInt(), it.clientY.toInt()) }) {
            val name = if (screen.grouped(target)) "+ ${target.label}" else target.label
            button(className = "name", title = if (inactive) "Select to preview ${target.label}" else target.label,
                onClick = { screen.select(target) }) { +name }
            if (inactive) span(className = "badge") { +"Inactive" }
            else if (enabled && screen.ownIn(target, screen.settings.context)) {
                span(className = "badge own", title = "Own position in " + contextName(screen.settings.context)) { +"Own" }
            }
            if (enabled) {
                if (target.hidden) iconButton("eye-off", "Show ${target.label}", "marked") { toggleVisibility(target) }
                else iconButton("eye", "Hide ${target.label}") { toggleVisibility(target) }
                if (target.locked) iconButton("lock", "Unlock ${target.label}", "marked") { screen.lock(target) }
                else iconButton("unlock", "Lock ${target.label}") { screen.lock(target) }
            }
            iconButton("reset", "Reset ${target.label}") { screen.reset(target) }
        }
    }

    /** Leaves this editor first so the host saves its own positions. Tapestry then opens its editor when ready. */
    private fun useTapestry() {
        screen.onClose()
        Tapestry.switch(true, open = true)
    }

    private val appearance = component<Boolean>("TapestryTheme") { blur -> useBackgroundBlur(blur) }

    private val app = component("Tapestry") {
        val revision = useState(0)
        refresh = { revision.update { it + 1 } }
        val prefs = screen.settings
        appearance(prefs.blur)
        val enabled = Tapestry.enabled
        val showInactive = prefs.showInactive
        val inactiveCount = rows.count { screen.active(it) && screen.inactive(it) }
        if (enabled && prefs.context == HudContext.CHAT) {
            div(className = "chat-guide") { +"Chat input" }
        }
        val away = dragging || menu.copying
        if (collapsed) {
            button(className = "expand", id = "panel", style = if (away) "display: none;" else position, onClick = { collapsed = false; changed() }) { +"HUD" }
        } else {
            div(className = "panel", id = "panel", style = if (away) "display: none;" else this@EditorPanel.style) {
                div(className = "strip header") {
                    div(className = "brand", id = "grip", title = "Drag to move panel") {
                        +if (enabled) "Tapestry" else "SBO HUD"
                    }
                    iconButton("undo", "Undo (Ctrl+Z)", disabled = !screen.canUndo) { screen.undo(false) }
                    iconButton("redo", "Redo (Ctrl+Y)", disabled = !screen.canRedo) { screen.undo(true) }
                    if (enabled) iconButton("settings", "Tapestry settings") { togglePreferences() }
                    iconButton("collapse", "Collapse panel") { collapsed = true; changed() }
                    button(className = "primary", onClick = { screen.onClose() }) { +"Done" }
                }
                if (enabled) {
                    div(className = "strip wrap") {
                        Tapestry.sourceLabel?.let { label ->
                            button(className = if (prefs.sbo) "on" else "", onClick = { screen.configure(prefs.copy(sbo = !prefs.sbo)) }) { +label }
                        }
                        button(className = if (prefs.vanilla) "on" else "", onClick = { screen.configure(prefs.copy(vanilla = !prefs.vanilla)) }) { +"Vanilla" }
                    }
                    div(className = "strip wrap") {
                        button(title = "Add a free frame, for example a strip behind other elements", onClick = {
                            val id = CustomFrames.nextId(screen.settings)
                            screen.configure(screen.settings.copy(frames = screen.settings.frames + id, vanilla = true))
                            CustomFrames.elements.firstOrNull { it.id == id }?.let { options(it) }
                        }) { +"+ Frame" }
                        button(className = if (showInactive) "on" else "", title = "Show elements of the selected sources that are not on screen right now. Select one to preview it",
                            disabled = inactiveCount == 0 && !showInactive, onClick = {
                                if (!showInactive) clearSearch()
                                else if (screen.selected?.let(screen::inactive) == true) screen.select(null)
                                revealSelector = if (showInactive) null else ".missing"
                                screen.configure(prefs.copy(showInactive = !showInactive))
                            }) { +if (showInactive) "Hide inactive ($inactiveCount)" else "Show inactive ($inactiveCount)" }
                        if (showInactive && rows.any { screen.active(it) && screen.inactive(it) && it.livePreview }) {
                            button(className = if (prefs.drawInactive) "on" else "", title = "Draw inactive elements in full instead of as an outline",
                                onClick = { screen.configure(prefs.copy(drawInactive = !prefs.drawInactive)) }) { +"Draw all" }
                        }
                    }
                    div(className = "strip tabs") {
                        for (mode in HudContext.entries) {
                            val own = if (mode == HudContext.GAME) 0 else rows.count { screen.ownIn(it, mode) }
                            val name = contextName(mode)
                            val hint = when {
                                mode == HudContext.GAME -> "Base positions. Chat and Inventory follow them"
                                own == 0 -> "$name follows Game"
                                else -> "$name has own positions for $own elements"
                            }
                            button(className = (if (mode == prefs.context) "on" else "") + if (own > 0) " custom" else "", title = hint,
                                onClick = { screen.configure(prefs.copy(context = mode)) }) {
                                +name
                                if (own > 0) span(className = "tab-dot") { +"*" }
                            }
                        }
                    }
                    if (prefs.context != HudContext.GAME) {
                        val owned = rows.filter { screen.ownIn(it, prefs.context) }
                        div(className = "strip context-note") {
                            val name = contextName(prefs.context)
                            span(className = "readout") {
                                +if (owned.isEmpty()) "$name uses the Game positions" else "$name: ${owned.size} own positions"
                            }
                            if (owned.isNotEmpty()) {
                                button(title = "Move every element back to its Game position in $name",
                                    onClick = { screen.followGame(owned) }) { +"Use Game" }
                            }
                        }
                    }
                }
                val current = screen.selected
                div(className = "strip info") {
                    val readout = when {
                        screen.blocked -> "Group blocked. Alt-drag to detach."
                        current == null && showInactive -> "Select an inactive row to preview it"
                        current == null && enabled -> "Click an element for settings"
                        current == null -> "Select an element to edit"
                        else -> "X $lastX    Y $lastY    Scale ${kotlin.math.round(lastScale * 100f).toInt()}%"
                    }
                    span(className = "readout") { +readout }
                    if (current != null && screen.grouped(current)) button(onClick = { screen.detach(current) }) { +"Detach" }
                }
                searchBox(key = searchVersion)
                scroll(className = "elements weaveui-autohide", id = "elements", key = "elements") {
                    var count = 0
                    val searching = search.isNotEmpty()
                    for (target in rows) {
                        if (!screen.active(target) || !target.label.contains(search, ignoreCase = true)) continue
                        val inactive = screen.inactive(target)
                        if (!showInactive && !searching && inactive) continue
                        entry(target, enabled, inactive)
                        count++
                    }
                    if (count == 0) div(className = "note") {
                        +if (!prefs.sbo && !prefs.vanilla) "Select a source to edit." else "No matching elements."
                    }
                }
                div(className = "strip") {
                    button(className = if (prefs.grid) "on" else "", onClick = { screen.configure(prefs.copy(grid = !prefs.grid)) }) { +"G Grid" }
                    button(className = if (prefs.snap) "on" else "", onClick = { screen.configure(prefs.copy(snap = !prefs.snap)) }) { +"S Snap" }
                    if (Tapestry.enabled) {
                        button(className = if (prefs.link && prefs.snap) "on" else "", disabled = !prefs.snap,
                            title = "Group elements whose edges snap together",
                            onClick = { screen.configure(prefs.copy(link = !prefs.link)) }) { +"L Link" }
                    }
                    button(className = if (prefs.blur) "on" else "", onClick = { screen.configure(prefs.copy(blur = !prefs.blur)) }) { +"B Blur" }
                    button(title = "Open editor help (H)", onClick = { toggleHelp() }) { +"H Help" }
                    if (!enabled) {
                        val blocked = Tapestry.blocked
                        button(className = "use-tapestry", title = blocked ?: "Switch to Tapestry and edit every HUD element here",
                            disabled = blocked != null, onClick = { useTapestry() }) { +"Use Tapestry" }
                    }
                }
                div(className = "corner nw", title = "Drag to resize")
                div(className = "corner ne", title = "Drag to resize")
                div(className = "corner sw", title = "Drag to resize")
                div(className = "corner se", title = "Drag to resize")
            }
        }
        hoverName()
        menu.target?.let { target -> elementOptions(screen, target, this@EditorPanel) }
        if (help) editorHelp(enabled) { toggleHelp() }
        if (preferences) editorPreferences(screen) { togglePreferences() }
    }

    val content = VComponent(app, Unit, null)
}
