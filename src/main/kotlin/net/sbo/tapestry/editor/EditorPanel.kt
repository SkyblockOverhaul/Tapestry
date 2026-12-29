package net.sbo.tapestry.editor

import com.mojang.blaze3d.platform.InputConstants
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.editor.menu.OptionsWindow
import net.sbo.tapestry.editor.menu.elementOptions
import net.sbo.tapestry.editor.panel.PanelFrame
import net.sbo.tapestry.editor.panel.PanelScroll
import net.sbo.tapestry.editor.panel.PanelSearch
import net.sbo.tapestry.editor.panel.panelBody
import net.sbo.tapestry.editor.settings.SettingsTab
import net.sbo.tapestry.editor.settings.editorPreferences
import net.sbo.tapestry.editor.settings.hiderWindow
import net.sbo.tapestry.editor.settings.keybindWindow
import net.sbo.tapestry.editor.settings.twitchWindow
import net.sbo.tapestry.editor.tour.Tour
import net.sbo.tapestry.editor.tour.tourCard
import net.sbo.tapestry.keys.HudKey
import net.sbo.tapestry.keys.HudKeys
import net.sbo.tapestry.library.SoundLibrary
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.statbars.stat.Reading
import net.sbo.weaveui.core.dom.VComponent
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div

/**
 * All windows of the editor: the panel with the list, the menu of one element, the help, the settings and the small windows of some features. They are
 * built again only when something they show changed.
 *
 * [PanelFrame] holds the place of the panel, [PanelSearch] the search, [PanelScroll] the scroll position and [OptionsWindow] the element
 * menu.
 */
internal class EditorPanel {
    /** Set by the screen itself before the first frame. */
    lateinit var screen: HudEditorScreen
    private var refresh: (() -> Unit)? = null
    private var refreshHover: (() -> Unit)? = null
    val frame = PanelFrame(this)
    val finder = PanelSearch()
    val listScroll = PanelScroll(this)
    val menu = OptionsWindow()
    val tour = Tour(this)
    val menuOpen get() = menu.target != null

    private var returnToSettings = false
    var settingsTab = SettingsTab.PROFILES
        private set
    var window: EditorWindow? = null
        private set

    /** The keybind that waits for a key, or null. */
    var binding: HudKey? = null
        private set

    val covered get() = window != null
    val rows = ArrayList<EditorTarget>()

    var dragging = false
        private set

    var lastX = 0
        private set
    var lastY = 0
        private set
    var lastScale = 1f
        private set

    private var menuReading: Reading? = null
    private var hovered: EditorTarget? = null
    private var hoverStyle = ""

    /**
     * Opens the menu of an element and selects it, or closes the menu with null. [x] and [y] are the place of a click if there was one.
     * The list scrolls to the element unless the click was on a window of the editor.
     */
    fun options(target: EditorTarget?, x: Int? = null, y: Int? = null) {
        screen.finishStyle()
        screen.root.document.focusedElement?.blur()
        binding = null
        menu.open(screen, target)
        if (target != null) {
            screen.select(target)
            if (x == null || y == null || !covers(x, y)) reveal(target)
        }
        changed()
    }

    /** Opens the menu of an element at the tab of a style part. [row] is the row to select there and to scroll to. */
    fun jump(target: EditorTarget, part: String, row: String? = null) {
        options(target)
        menu.choose(screen, part)
        if (row != null) {
            menu.section = row
            listScroll.revealRow = true
        }
        changed()
    }

    /** Opens a window in place of the current one. An open one closes. */
    fun toggle(next: EditorWindow) {
        if (frame.gripped || screen.draggingElement) return
        if (window != next) {
            screen.root.document.focusedElement?.blur()
            if (next != EditorWindow.HELP && next != EditorWindow.SETTINGS) options(null)
            if (next == EditorWindow.TWITCH) SoundLibrary.scan()
        }
        returnToSettings = next == EditorWindow.KEYBINDS && window == EditorWindow.SETTINGS
        binding = null
        window = if (window == next) null else next
        changed()
    }

    fun settings(tab: SettingsTab) {
        settingsTab = tab
        show(EditorWindow.SETTINGS)
    }

    fun show(next: EditorWindow) = if (window == next) changed() else toggle(next)

    fun bind(mapping: HudKey?) {
        screen.root.document.focusedElement?.blur()
        binding = mapping
        changed()
    }

    /** Gives the key to the keybind that waits for one. False when none does. */
    fun bound(key: InputConstants.Key): Boolean {
        val action = binding ?: return false
        binding = null
        val name = if (key == InputConstants.UNKNOWN) "" else key.name
        if (action.element) {
            val settings = screen.settings
            val rule = settings.areas[action.id]
            if (rule == null) changed() else screen.configure(settings.copy(areas = settings.areas + (action.id to rule.copy(key = name))))
        } else {
            HudKeys.bind(action, name)
            changed()
        }
        return true
    }

    fun closeCover() {
        if (window == EditorWindow.KEYBINDS && returnToSettings) show(EditorWindow.SETTINGS)
        else window?.let(::toggle)
    }

    fun collapse(on: Boolean) {
        frame.collapsed = on
        changed()
    }

    fun changed() {
        refresh?.invoke()
        if (hovered != null) relabel()
    }

    /**
     * True when a point belongs to a window of the editor, so elements below it do not react. Every point counts while a window is dragged
     * or covers the editor.
     */
    fun covers(x: Int, y: Int): Boolean {
        if (covered || menu.dragging || menu.contains(x, y) || frame.gripped) return true
        if (tour.covers(x, y)) return true
        if (menu.copying) return false
        return frame.contains(x, y)
    }

    /** Shows the name of an element next to the pointer, or nothing for null. Runs every frame and does nothing while the element stays the same. */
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

    fun relabel() {
        refreshHover?.invoke()
    }

    private val hoverName = component("TapestryHover") {
        val revision = useState(0)
        refreshHover = { revision.update { it + 1 } }
        hovered?.let { target ->
            div(className = "hover-name", style = hoverStyle) { +if (menu.copying) menu.pickLabel(screen, target) else target.label }
        }
    }

    fun grab(x: Double, y: Double) = frame.grab(x, y)

    fun drag(x: Double, y: Double) = frame.drag(x, y)

    fun release() = frame.release()

    /**
     * Compares this frame with the last one and builds the windows again only when something they show changed. Runs every frame before
     * WeaveUI draws.
     */
    fun sync(items: List<EditorTarget>, selected: EditorTarget?, moving: Boolean) {
        menu.settle(screen)
        if (frame.outdated) {
            menu.release()
            menu.fit(screen, resized = true)
            frame.fit()
            changed()
        }
        if (dragging != moving) {
            dragging = moving
            if (!moving && selected != null) listScroll.revealSelector = ".selected"
            changed()
        }
        if (moving) return
        if (selected != null && (lastX != selected.renderX.toInt() || lastY != selected.renderY.toInt() || lastScale != selected.scale)) {
            lastX = selected.renderX.toInt()
            lastY = selected.renderY.toInt()
            lastScale = selected.scale
            changed()
        }
        if (finder.settle()) changed()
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

    /** Scrolls the list to the selected element. A search that hides it is cleared. */
    fun reveal(target: EditorTarget) {
        if (finder.hides(target.label)) finder.clear()
        listScroll.revealSelector = ".selected"
        changed()
    }

    fun afterLayout() = listScroll.afterLayout()

    private val appearance = component<Boolean>("TapestryTheme") { blur -> useBackgroundBlur(blur) }

    private val app = component("Tapestry") {
        val revision = useState(0)
        refresh = { revision.update { it + 1 } }
        val prefs = screen.settings
        appearance(prefs.blur)
        val enabled = Tapestry.enabled
        if (enabled && prefs.context == HudContext.CHAT) {
            div(className = "chat-guide") { +"Chat input" }
        }
        val away = dragging || menu.copying
        val step = tour.current.takeIf { window == null && !away }
        if (frame.collapsed) {
            button(className = "expand", id = "panel", style = if (away) "display: none;" else frame.position, onClick = { collapse(false) }) { +"HUD" }
        } else {
            div(className = "panel" + if (step == null) "" else tour.mark, id = "panel", style = if (away) "display: none;" else frame.style) { panelBody(this@EditorPanel) }
        }
        hoverName()
        step?.let { tourCard(this@EditorPanel, it) }
        menu.target?.let { target -> elementOptions(screen, target, this@EditorPanel) }
        val close = ::closeCover
        when (window) {
            EditorWindow.HELP -> editorHelp(enabled, close, tour::start)
            EditorWindow.SETTINGS -> editorPreferences(this@EditorPanel, close)
            EditorWindow.TWITCH -> twitchWindow(screen, this@EditorPanel, close)
            EditorWindow.KEYBINDS -> keybindWindow(this@EditorPanel, close)
            EditorWindow.HIDDEN_MESSAGES -> hiderWindow("", close)
            null -> Unit
        }
    }

    val content = VComponent(app, Unit, null)
}
