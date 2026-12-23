package net.sbo.tapestry.api

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.sbo.tapestry.editor.EditHistory
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.EditorOutline
import net.sbo.tapestry.editor.GroupMove
import net.sbo.tapestry.editor.StatShow
import net.sbo.tapestry.editor.StyleCopy
import net.sbo.tapestry.skyblock.statbars.Stat
import net.sbo.tapestry.skyblock.statbars.StatMode
import net.sbo.tapestry.editor.Groups
import net.sbo.tapestry.editor.detach
import net.sbo.tapestry.editor.join
import net.sbo.tapestry.editor.members
import net.sbo.tapestry.editor.SnapAxis
import net.sbo.tapestry.skyblock.SkyBlockElement
import net.sbo.tapestry.skyblock.CustomFrames
import net.sbo.tapestry.skyblock.TabWidgets
import net.sbo.tapestry.textures.FontLibrary
import net.sbo.tapestry.textures.TextureLibrary
import net.sbo.tapestry.vanilla.ScreenCenter
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.VanillaLayer
import net.sbo.weaveui.fabric.WeaveUIScreen
//#if MC < 26.3
import org.lwjgl.glfw.GLFW
//#endif
import java.nio.file.Path
import kotlin.math.roundToInt

/**
 * Shared editor. Reuses preview lists and snap buffers. The host supplies its own draw pass and legacy storage.
 * The look is fixed. Hosts cannot add style sheets or themes, so Tapestry looks the same next to every mod.
 */
open class HudEditorScreen private constructor(
    initial: EditorSettings,
    private val panel: EditorPanel
) : WeaveUIScreen(Component.literal("HUD Editor"), panel.content, listOf("tapestry:editor.css", "tapestry:skyblock.css"), blurBackground = initial.blur) {
    constructor(initial: EditorSettings) : this(initial, EditorPanel())

    init {
        panel.screen = this
    }

    var settings = initial
        private set
    val context get() = settings.context
    var selected: EditorTarget? = null
        private set
    var draggingElement = false
        private set
    var inventoryPreview: InventoryScreen? = null
        private set
    private val previews = ArrayList<EditorTarget>()
    private val items = ArrayList<EditorTarget>()
    private val outlines = java.util.IdentityHashMap<EditorTarget, EditorOutline>()
    private val history = EditHistory()
    private val movement = GroupMove()
    private val candidates = ArrayList<EditorTarget>()
    private val groups get() = settings.groups[context.name].orEmpty()
    private var contact: EditorTarget? = null
    private var separating = false
    internal var blocked = false
        private set
    internal val canUndo get() = history.canUndo
    internal val canRedo get() = history.canRedo
    private val horizontal = SnapAxis()
    private val vertical = SnapAxis()
    private var grabX = 0.0
    private var grabY = 0.0
    private var lastMouseX = 0.0
    private var lastMouseY = 0.0
    private var lastFree = false
    private var lastGridOnly = false
    private var heldKey = -1

    /** The element under a left press. Releasing within [CLICK_SLOP] opens its menu. Locked elements count too. */
    private var pressed: EditorTarget? = null
    private var pressX = 0.0
    private var pressY = 0.0
    private var moved = false
    private var styleGesture: String? = null

    protected open fun renderHost(ctx: GuiGraphicsExtractor) = Unit
    protected open fun primary(click: MouseButtonEvent) = click.button() == InputConstants.MOUSE_BUTTON_LEFT
    protected open fun saveLegacy(settings: EditorSettings) = Unit
    protected open fun pinned(target: EditorTarget) = false
    protected open fun onEdit(target: EditorTarget, pin: Boolean = true) = Unit
    protected open fun onContextChanged() = Unit

    internal fun active(target: EditorTarget) =
        when (target) {
            is VanillaLayer, is SkyBlockElement -> settings.vanilla
            else -> settings.sbo && target.available(context)
        }

    internal fun inactive(target: EditorTarget) = target.inactive

    /**
     * An inactive element draws in full while selected, or with Draw all when it can show real content.
     * Otherwise it is an outline. A host asks the same.
     */
    fun showsInFull(target: EditorTarget) =
        !target.inactive || selected === target || settings.showInactive && settings.drawInactive && target.livePreview

    internal fun grouped(target: EditorTarget) = groups.members(target.editorId) != null

    private fun updateGroups(value: Groups) {
        if (value == groups) return
        settings = settings.copy(groups = settings.groups + (context.name to value))
        panel.changed()
    }

    private fun finish() {
        history.finish(groups, settings.styles)
        panel.changed()
    }

    /** A layout gesture ends an open style gesture first so both get their own undo step. */
    private fun beginEdit(targets: List<EditorTarget>, pinned: (EditorTarget) -> Boolean) {
        finishStyle()
        history.begin(context, groups, targets, pinned)
    }

    /**
     * Change one style property of [target]. A null [prop] resets the whole [part]. An empty [part] resets the element.
     * Changes of the same property join one gesture. [commit] ends it, saves and adds the undo step.
     * Without [commit] the HUD updates live and nothing is written to disk.
     */
    internal fun restyle(target: EditorTarget, part: String, prop: StyleProp?, value: String?, commit: Boolean) {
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
            configure(settings.copy(styles = next), persist = commit)
        }
        if (commit) finishStyle()
    }

    /** Close the open style gesture. Saves once when the live preview changed anything. */
    internal fun finishStyle() {
        if (styleGesture == null) return
        styleGesture = null
        history.finish(groups, settings.styles)
        if (Tapestry.enabled && settings != Tapestry.editor) Tapestry.save(settings = settings)
        panel.changed()
    }

    private fun statShow(stat: String) = StatShow(stat, settings.statFormats[stat], stat in settings.hiddenStatNames)

    /** True when [source] and [target] share at least one style row. */
    internal fun copyable(source: EditorTarget, target: EditorTarget) =
        source.editorId != target.editorId && active(source) && active(target) && StyleCopy.possible(source.styleParts, target.styleParts)

    /** Copies the look as one undo step. Between two stats it also copies what they show. Hearts become a bar outside Health. */
    internal fun copyStyle(source: EditorTarget, target: EditorTarget, colors: Boolean) {
        if (!copyable(source, target)) return
        finishStyle()
        val styles = settings.styles
        val merged = StyleCopy.merge(source.styleParts, styles[source.editorId].orEmpty(), target.styleParts, styles[target.editorId].orEmpty(), colors)
        var next = settings.copy(styles = if (merged.isEmpty()) styles - target.editorId else styles + (target.editorId to merged))
        val from = SkyBlockHud.statFor(source)
        val to = SkyBlockHud.statFor(target)
        if (from != null && to != null) {
            val mode = StatMode.from(settings.statFormats[from.name])
            val shown = if (mode.hearts && to != Stat.HEALTH) StatMode.of(mode.value, bar = true, hearts = false) else mode
            val names = settings.hiddenStatNames
            next = next.copy(
                statFormats = settings.statFormats + (to.name to shown.name),
                hiddenStatNames = if (from.name in names) names + to.name else names - to.name
            )
        }
        val stat = to?.name?.takeIf { from != null }
        history.beginStyle(context, groups, styles, stat?.let(::statShow))
        configure(next)
        history.finish(groups, settings.styles, stat?.let(::statShow))
        panel.changed()
    }

    internal fun undo(forward: Boolean) {
        if (draggingElement) endDrag()
        finishStyle()
        val restored = history.apply(forward, { mode ->
            if (context != mode) configure(settings.copy(context = mode))
            groups
        }, ::pinned, ::onEdit, { settings.styles }, ::statShow, { styles, show ->
            val next = settings.copy(styles = styles)
            configure(if (show == null) next else next.copy(
                statFormats = if (show.format == null) next.statFormats - show.stat else next.statFormats + (show.stat to show.format),
                hiddenStatNames = if (show.nameless) next.hiddenStatNames + show.stat else next.hiddenStatNames - show.stat
            ))
        }) ?: return
        blocked = false
        if (selected?.hidden == true) select(null)
        updateGroups(restored)
        panel.changed()
    }

    internal fun detach(target: EditorTarget) {
        beginEdit(listOf(target), ::pinned)
        updateGroups(groups.detach(target.editorId))
        finish()
    }

    protected fun preview(target: EditorTarget) {
        previews.add(target)
        items.add(target)
    }

    protected fun listHidden(target: EditorTarget) {
        items.add(target)
    }

    internal fun configure(value: EditorSettings, persist: Boolean = true) {
        val previous = settings
        val focus = selected
        if (previous.statBars && !value.statBars || previous.customScoreboard && !value.customScoreboard ||
            previous.inventoryHud && !value.inventoryHud || previous.armorHud && !value.armorHud ||
            previous.equipmentHud && !value.equipmentHud || previous.frames.size > value.frames.size ||
            previous.tabWidgets.size > value.tabWidgets.size
        ) {
            history.clear()
            styleGesture = null
        }
        val sourceDisabled = when (focus) {
            null -> false
            is VanillaLayer -> !value.vanilla
            is SkyBlockElement -> !value.vanilla || when {
                CustomFrames.isFrame(focus) -> focus.id !in value.frames
                focus === SkyBlockHud.board -> !value.customScoreboard
                focus === SkyBlockHud.inventory -> !value.inventoryHud
                focus === SkyBlockHud.armor -> !value.armorHud
                focus === SkyBlockHud.equipment -> !value.equipmentHud
                TabWidgets.section(focus) != null -> TabWidgets.section(focus)?.name !in value.tabWidgets
                else -> !value.statBars
            }
            else -> !value.sbo
        }
        if (previous.context != value.context || sourceDisabled) select(null)
        settings = value
        root.document.backgroundBlur = value.blur
        if (previous.context != value.context) {
            inventoryPreview = null
            onContextChanged()
        }
        when {
            !Tapestry.enabled -> saveLegacy(value)
            persist -> Tapestry.save(settings = value)
            else -> SkyBlockHud.configure(value)
        }
        panel.changed()
    }

    internal fun select(target: EditorTarget?) {
        if (draggingElement) endDrag()
        selected = target
        blocked = false
        draggingElement = false
        moved = false
        panel.changed()
    }

    internal fun hide(target: EditorTarget) {
        beginEdit(listOf(target), ::pinned)
        target.visibility(!target.hidden)
        finish()
        if (selected === target) select(null)
    }

    internal fun lock(target: EditorTarget) {
        beginEdit(listOf(target), ::pinned)
        target.lock(!target.locked)
        finish()
        if (selected === target) select(null)
    }

    /** True when [target] has its own placement in [mode]. Game is the base and never counts. */
    internal fun ownIn(target: EditorTarget, mode: HudContext) = mode != HudContext.GAME && mode.name in target.snapshot().overrides

    /** The target and the members of its group that are listed. */
    private fun withGroup(target: EditorTarget): List<EditorTarget> {
        val members = groups.members(target.editorId) ?: return listOf(target)
        return items.filter { it.editorId in members }.ifEmpty { listOf(target) }
    }

    /** Drops the own placement of the current context, so the targets follow Game again. One undo step. */
    internal fun followGame(targets: List<EditorTarget>) {
        val mode = context.name
        relayout(targets.filter { ownIn(it, context) }) { it.copy(overrides = it.overrides - mode) }
    }

    /** The placement of the current context becomes the one of every context, for [target] and its group. */
    internal fun useEverywhere(target: EditorTarget) {
        val mode = context
        relayout(withGroup(target)) { it.inContext(mode).copy(overrides = emptyMap()) }
    }

    private fun relayout(targets: List<EditorTarget>, change: (HudLayout) -> HudLayout) {
        if (targets.isEmpty()) return
        beginEdit(targets, ::pinned)
        for (target in targets) {
            onEdit(target)
            target.restore(change(target.snapshot()))
        }
        finish()
    }

    /** In Chat and Inventory a reset returns to the Game placement. Only in Game it restores the default. */
    internal fun reset(target: EditorTarget) {
        if (context != HudContext.GAME) return followGame(withGroup(target))
        beginEdit(listOf(target), ::pinned)
        updateGroups(groups.detach(target.editorId))
        onEdit(target)
        target.reset()
        finish()
        select(null)
    }

    /** The preview never becomes the active screen and receives no inventory input. */
    private fun drawInventory(ctx: GuiGraphicsExtractor, delta: Float) {
        val player = minecraft.player ?: return
        if (player.hasInfiniteMaterials()) return
        val preview = inventoryPreview ?: object : InventoryScreen(player) {
            override fun extractTransparentBackground(ctx: GuiGraphicsExtractor) = Unit
        }.also {
            it.init(width, height)
            inventoryPreview = it
        }
        if (preview.width != width || preview.height != height) preview.init(width, height)
        ctx.nextStratum()
        preview.extractBackground(ctx, -1, -1, delta)
        preview.extractRenderState(ctx, -1, -1, delta)
        ctx.nextStratum()
    }

    override fun extractRenderState(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        updateDrag()
        if (Tapestry.enabled && context == HudContext.INVENTORY) drawInventory(ctx, delta)
        drawGrid(ctx)
        previews.clear()
        items.clear()
        if (Tapestry.enabled) {
            val vanilla = VanillaHud.layers
            for (i in vanilla.indices) {
                val layer = vanilla[i]
                if (layer === VanillaHud.scoreboard && SkyBlockHud.replacingSidebar) continue
                val wasVisible = layer.visible
                layer.preview(context, width, height)
                if (wasVisible != layer.visible) panel.changed()
                when {
                    layer.hidden -> listHidden(layer)
                    layer.visible -> preview(layer)
                    !layer.inactive && active(layer) -> {
                        layer.render(ctx, layer.layout, mouseX.toDouble(), mouseY.toDouble())
                        preview(layer)
                    }
                    (settings.showInactive || selected === layer) && active(layer) -> {
                        if (showsInFull(layer)) layer.render(ctx, layer.layout, mouseX.toDouble(), mouseY.toDouble())
                        preview(layer)
                    }
                    else -> items.add(layer)
                }
            }
        }
        if (SkyBlockHud.sidebarActive) SkyBlockHud.board?.let { board ->
            board.resolve(context, width, height)
            if (board.hidden || !board.present) listHidden(board) else preview(board)
        }
        if (VanillaHud.inSkyBlock()) {
            SkyBlockHud.inventory?.let { inventory ->
                inventory.resolve(context, width, height)
                if (inventory.hidden) listHidden(inventory) else if (inventory.present) preview(inventory)
            }
            SkyBlockHud.armor?.let { armor ->
                armor.resolve(context, width, height)
                if (armor.hidden) listHidden(armor) else if (armor.present) preview(armor)
            }
            SkyBlockHud.equipment?.let { equipment ->
                equipment.resolve(context, width, height)
                if (equipment.hidden) listHidden(equipment) else if (equipment.present) preview(equipment)
            }
        }
        val stats = SkyBlockHud.stats
        for (i in stats.indices) {
            val stat = stats[i]
            if (stat === SkyBlockHud.mergedOverflow) continue
            stat.resolve(context, width, height)
            if (stat.hidden) listHidden(stat) else if (stat.present) preview(stat)
        }
        val widgets = TabWidgets.elements
        if (VanillaHud.inSkyBlock()) for (i in widgets.indices) {
            val widget = widgets[i]
            widget.resolve(context, width, height)
            if (widget.hidden) listHidden(widget) else if (widget.present) preview(widget)
        }
        val frames = CustomFrames.elements
        for (i in frames.indices) {
            val frame = frames[i]
            frame.resolve(context, width, height)
            if (frame.hidden) listHidden(frame) else if (frame.present) preview(frame)
        }
        if (settings.sbo) renderHost(ctx)
        selected?.let { if (it !in items) select(null) }
        val copying = panel.menu.copying
        val hovered = when {
            draggingElement || panel.covers(mouseX, mouseY) -> null
            copying -> pickAt(mouseX.toDouble(), mouseY.toDouble())
            else -> targetAt(mouseX.toDouble(), mouseY.toDouble(), true)
        }
        panel.hover(hovered?.takeUnless { it === selected }, mouseX, mouseY)
        val selectedGroup = selected?.let { groups.members(it.editorId) }
        val styling = panel.menu.target?.takeIf { panel.menu.part != null && !draggingElement && !copying }
        for (i in previews.indices) {
            val target = previews[i]
            val x = target.renderX.roundToInt()
            val y = target.renderY.roundToInt()
            val right = (target.renderX + target.drawnWidth).roundToInt()
            val bottom = (target.renderY + target.drawnHeight).roundToInt()
            if (!active(target)) {
                if (target !is VanillaLayer || !target.fullScreen) ctx.fill(x, y, right, bottom, 0x66070e17)
                continue
            }
            if (!showsInFull(target)) {
                if (target is VanillaLayer && target.fullScreen) continue
                ctx.fill(x, y, right, bottom, if (target === hovered) INACTIVE_HOVER else INACTIVE_FILL)
                ctx.outline(x, y, right - x, bottom - y, INACTIVE_LINE)
                continue
            }
            if (copying && target is VanillaLayer && target.fullScreen) continue
            val usable = copying && target !== selected && panel.menu.matches(this, target)
            val color = when {
                selected === target -> 0xccff584d.toInt()
                copying && target in panel.menu.copied -> LINK
                copying -> if (usable) GUIDE else 0
                contact === target -> LINK
                selectedGroup != null && target.editorId in selectedGroup -> GUIDE
                else -> 0x42ffffff
            }
            if (target === styling && target !== hovered) continue
            val box = target.editorBox
            val fill = when {
                copying -> if (target === selected) 0 else if (!usable) PICK_OFF else if (target === hovered) PICK_HOVER else 0
                target === hovered -> 0x64000000
                else -> 0
            }
            if (box != null) {
                val outline = outlines.getOrPut(target) { EditorOutline() }
                outline.draw(ctx, target, box, color, fill)
            } else {
                if (fill != 0) ctx.fill(x, y, right, bottom, fill)
                ctx.outline(x, y, right - x, bottom - y, color)
            }
        }
        val target = selected
        if (draggingElement && moved && target != null) {
            if (horizontal.aligned(target.renderX, target.drawnWidth)) {
                val x = SnapAxis.column(horizontal.guide, width)
                if (horizontal.centered) centerColumn(ctx, GUIDE) else ctx.fill(x, 0, x + 1, height, GUIDE)
            }
            if (vertical.aligned(target.renderY, target.drawnHeight)) {
                val y = SnapAxis.column(vertical.guide, height)
                if (vertical.centered) centerRow(ctx, GUIDE) else ctx.fill(0, y, width, y + 1, GUIDE)
            }
            if (horizontal.spaced) {
                val y = (target.renderY + target.drawnHeight * 0.5f).roundToInt()
                gap(ctx, horizontal.gapStart, horizontal.gapEnd, y, true)
                gap(ctx, horizontal.nextStart, horizontal.nextEnd, y, true)
            }
            if (vertical.spaced) {
                val x = (target.renderX + target.drawnWidth * 0.5f).roundToInt()
                gap(ctx, vertical.gapStart, vertical.gapEnd, x, false)
                gap(ctx, vertical.nextStart, vertical.nextEnd, x, false)
            }
        }
        panel.sync(items, selected, draggingElement && moved)
        super.extractRenderState(ctx, mouseX, mouseY, delta)
        panel.afterLayout()
    }

    /** One measured gap of an equal spacing match: a line across the gap with a short tick at both ends. */
    private fun gap(ctx: GuiGraphicsExtractor, from: Float, to: Float, at: Int, horizontal: Boolean) {
        val a = from.roundToInt()
        val b = to.roundToInt()
        if (b <= a) return
        if (horizontal) {
            ctx.fill(a, at, b, at + 1, SPACING)
            ctx.fill(a, at - 2, a + 1, at + 3, SPACING)
            ctx.fill(b - 1, at - 2, b, at + 3, SPACING)
        } else {
            ctx.fill(at, a, at + 1, b, SPACING)
            ctx.fill(at - 2, a, at + 3, a + 1, SPACING)
            ctx.fill(at - 2, b - 1, at + 3, b, SPACING)
        }
    }

    /** One GUI pixel wide around the exact middle of the screen, where the camera aims. */
    private fun centerColumn(ctx: GuiGraphicsExtractor, color: Int) {
        ctx.pose().pushMatrix()
        ctx.pose().translate(ScreenCenter.snap(ScreenCenter.x - 0.5f), 0f)
        ctx.fill(0, 0, 1, height, color)
        ctx.pose().popMatrix()
    }

    private fun centerRow(ctx: GuiGraphicsExtractor, color: Int) {
        ctx.pose().pushMatrix()
        ctx.pose().translate(0f, ScreenCenter.snap(ScreenCenter.y - 0.5f))
        ctx.fill(0, 0, width, 1, color)
        ctx.pose().popMatrix()
    }

    /** The center lines mark the exact middle, the grid counts from its pixel. See [SnapAxis.center]. */
    private fun drawGrid(ctx: GuiGraphicsExtractor) {
        val middleX = SnapAxis.center(width)
        val middleY = SnapAxis.center(height)
        if (settings.grid || draggingElement && lastGridOnly) {
            for (x in middleX % SnapAxis.GRID until width step SnapAxis.GRID) if (x != middleX) ctx.fill(x, 0, x + 1, height, 0x14ffffff)
            for (y in middleY % SnapAxis.GRID until height step SnapAxis.GRID) if (y != middleY) ctx.fill(0, y, width, y + 1, 0x14ffffff)
        }
        centerColumn(ctx, 0x40ffffff)
        centerRow(ctx, 0x40ffffff)
    }

    private fun overPanel(x: Double, y: Double) = !panel.menu.copying &&
        root.document.body.querySelector("#panel")?.getBoundingClientRect()?.contains(x.toFloat(), y.toFloat()) == true

    /** Content that overflows the menu box still belongs to the menu. */
    private fun overMenu(x: Double, y: Double): Boolean {
        val window = panel.menu.node.current ?: return false
        return window.contains(root.painter.hitTest(x.toFloat(), y.toFloat()))
    }

    /** Popovers belong to the menu even when WeaveUI places them outside its bounds. */
    private fun overPopover(x: Double, y: Double) =
        root.document.body.querySelector(".weaveui-color-popover")?.getBoundingClientRect()?.contains(x.toFloat(), y.toFloat()) == true ||
            root.document.body.querySelector(".weaveui-select-menu")?.getBoundingClientRect()?.contains(x.toFloat(), y.toFloat()) == true

    override fun mouseClicked(click: MouseButtonEvent, doubled: Boolean): Boolean {
        if (panel.covered) return super.mouseClicked(click, doubled)
        if (panel.menuOpen) {
            if (overPopover(click.x, click.y)) return super.mouseClicked(click, doubled)
            if (panel.menu.contains(click.x.toInt(), click.y.toInt()) || overMenu(click.x, click.y)) {
                if (primary(click) && panel.menu.grab(this, click.x, click.y)) {
                    panel.changed()
                    return true
                }
                return super.mouseClicked(click, doubled)
            }
            if (panel.menu.copying) {
                pressed = null
                if (primary(click)) pickAt(click.x, click.y)?.let { panel.menu.pick(this, it) } else panel.menu.copying(this, false)
                panel.changed()
                panel.relabel()
                return true
            }
            val hit = if (Tapestry.enabled && !overPanel(click.x, click.y)) targetAt(click.x, click.y, true) else null
            if (hit == null) panel.options(null) else if (hit !== panel.menu.target) panel.options(hit)
        }
        if (Tapestry.enabled && click.button() == InputConstants.MOUSE_BUTTON_RIGHT && !overPanel(click.x, click.y)) {
            val target = targetAt(click.x, click.y, true) ?: return false
            panel.options(target, click.x.toInt(), click.y.toInt())
            return true
        }
        if (primary(click) && panel.grab(click.x, click.y)) {
            root.document.focusedElement?.blur()
            return true
        }
        if (!primary(click) || overPanel(click.x, click.y)) return super.mouseClicked(click, doubled)
        root.document.focusedElement?.blur()
        pressed = if (Tapestry.enabled) targetAt(click.x, click.y, true) else null
        pressX = click.x
        pressY = click.y
        val target = targetAt(click.x, click.y, false)
        select(target)
        if (target == null) return true
        panel.reveal(target)
        separating = minecraft.hasAltDown()
        if (!prepareMove(target, separating)) return true
        draggingElement = true
        grabX = click.x - target.renderX
        grabY = click.y - target.renderY
        candidates.clear()
        val unit = 1f / minecraft.window.guiScale.toFloat()
        horizontal.begin(width, previews.size, unit, ScreenCenter.x)
        vertical.begin(height, previews.size, unit, ScreenCenter.y)
        for (i in previews.indices) {
            val other = previews[i]
            if (other in movement.targets || !active(other) || inactive(other) || other is VanillaLayer && other.fullScreen) continue
            candidates.add(other)
            horizontal.add(other.renderX, other.drawnWidth)
            vertical.add(other.renderY, other.drawnHeight)
        }
        return true
    }

    private fun targetAt(x: Double, y: Double, includeLocked: Boolean): EditorTarget? {
        val focus = selected
        if (focus != null && !focus.hidden && !focus.locked && active(focus) &&
            (inactive(focus) || focus is VanillaLayer && focus.fullScreen) && hit(focus, x, y)
        ) return focus
        for (i in previews.indices.reversed()) {
            val item = previews[i]
            if (!includeLocked && item.locked || item is VanillaLayer && item.fullScreen) continue
            if (active(item) && hit(item, x, y)) return item
        }
        return null
    }

    /**
     * The element Copy style picks at this point. The smallest matching one wins, so an element on a frame stays reachable.
     * Without a match it is the topmost element, which only names itself.
     */
    private fun pickAt(x: Double, y: Double): EditorTarget? {
        var best: EditorTarget? = null
        for (i in previews.indices.reversed()) {
            val item = previews[i]
            if (item === selected || item is VanillaLayer && item.fullScreen || !active(item) || !hit(item, x, y)) continue
            if (!panel.menu.matches(this, item)) continue
            if (best == null || item.drawnWidth * item.drawnHeight < best.drawnWidth * best.drawnHeight) best = item
        }
        return best ?: targetAt(x, y, true)
    }

    private fun hit(target: EditorTarget, x: Double, y: Double) =
        x >= target.renderX.roundToInt() && x < (target.renderX + target.drawnWidth).roundToInt() &&
            y >= target.renderY.roundToInt() && y < (target.renderY + target.drawnHeight).roundToInt()

    private fun prepareMove(target: EditorTarget, free: Boolean): Boolean {
        val members = if (free) null else groups.members(target.editorId)
        blocked = !movement.begin(target, members, items, width, height) || !movement.targets.all(::active)
        if (blocked) {
            panel.changed()
            return false
        }
        beginEdit(movement.targets, ::pinned)
        return true
    }

    override fun mouseDragged(click: MouseButtonEvent, deltaX: Double, deltaY: Double): Boolean {
        if (panel.menu.drag(this, click.x, click.y) || panel.drag(click.x, click.y)) return true
        val target = selected
        if (!draggingElement || target == null) return super.mouseDragged(click, deltaX, deltaY)
        if (!moved && pressed != null && near(click)) return true
        drag(target, click.x, click.y)
        return true
    }

    internal fun updateDrag() {
        val target = selected ?: return
        if (!draggingElement || !moved) return
        val mouse = minecraft.mouseHandler
        drag(target, mouse.getScaledXPos(minecraft.window), mouse.getScaledYPos(minecraft.window))
    }

    private fun drag(target: EditorTarget, mouseX: Double, mouseY: Double) {
        val free = separating || minecraft.hasAltDown()
        if (!moved && free && !separating) {
            separating = true
            movement.begin(target, null, items, width, height)
        }
        val gridOnly = !free && minecraft.hasShiftDown()
        if (moved && lastMouseX == mouseX && lastMouseY == mouseY && lastFree == free && lastGridOnly == gridOnly) return
        lastGridOnly = gridOnly
        lastMouseX = mouseX
        lastMouseY = mouseY
        lastFree = free
        val snap = settings.snap && !free && !gridOnly
        val grid = gridOnly || settings.grid && !free
        val rawX = (mouseX - grabX).toFloat()
        val rawY = (mouseY - grabY).toFloat()
        val x = horizontal.resolve(rawX, target.drawnWidth, rawY, target.drawnHeight, vertical, snap || gridOnly, grid, gridOnly)
        val y = vertical.resolve(rawY, target.drawnHeight, x, target.drawnWidth, horizontal, snap || gridOnly, grid, gridOnly)
        if (!moved) for (i in movement.targets.indices) onEdit(movement.targets[i])
        moved = true
        movement.move(x, y)
        contact = if (Tapestry.enabled && snap && settings.link && !separating) movement.contact(candidates, horizontal, vertical) else null
    }

    private fun move(target: EditorTarget, x: Float, y: Float) {
        if (!draggingElement && !prepareMove(target, false)) return
        for (i in movement.targets.indices) onEdit(movement.targets[i])
        movement.move(x, y)
        if (draggingElement) moved = true else movement.commit()
    }

    private fun endDrag() {
        val target = selected
        if (moved && target != null) {
            movement.commit()
            val other = contact
            if (separating) updateGroups(groups.detach(target.editorId))
            else if (other != null) updateGroups(groups.join(target.editorId, other.editorId))
        }
        finish()
        contact = null
        draggingElement = false
        moved = false
    }

    override fun mouseReleased(click: MouseButtonEvent): Boolean {
        if (primary(click) && panel.menu.drag(this, click.x, click.y)) {
            if (panel.menu.release()) panel.changed()
            return true
        }
        if (primary(click) && panel.drag(click.x, click.y)) return panel.release()
        val clicked = pressed?.takeIf { primary(click) && !moved && near(click) }
        if (primary(click)) pressed = null
        val dragged = draggingElement && primary(click)
        if (dragged) {
            if (moved) selected?.let { drag(it, click.x, click.y) }
            endDrag()
        }
        if (clicked != null && clicked !== panel.menu.target) panel.options(clicked, click.x.toInt(), click.y.toInt())
        return if (dragged || clicked != null) true else super.mouseReleased(click)
    }

    /** A press that moved less than [CLICK_SLOP] GUI pixels is a click. It opens the menu and moves nothing. */
    private fun near(click: MouseButtonEvent) =
        kotlin.math.abs(click.x - pressX) < CLICK_SLOP && kotlin.math.abs(click.y - pressY) < CLICK_SLOP

    internal fun adjustScale(target: EditorTarget, delta: Float) {
        if (target.locked || target.hidden) return
        resize(target, delta)
        finish()
    }

    private fun resize(target: EditorTarget, delta: Float) {
        val old = target.scale
        val next = (old + delta).coerceIn(0.5f, 5f)
        if (old == next) return
        if (draggingElement && moved) movement.commit()
        if (!draggingElement) beginEdit(listOf(target), ::pinned)
        val factor = next / old
        target.scaleTo(next)
        if (draggingElement) {
            contact = null
            grabX *= factor
            grabY *= factor
        }
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, horizontal: Double, vertical: Double): Boolean {
        if (panel.menu.copying) return true
        val target = selected
        if (panel.covered || panel.menuOpen && (overPopover(mouseX, mouseY) || overMenu(mouseX, mouseY)) ||
            panel.menu.contains(mouseX.toInt(), mouseY.toInt()) || target == null || target.locked || target.hidden || overPanel(mouseX, mouseY)
        ) {
            return super.mouseScrolled(mouseX, mouseY, horizontal, vertical)
        }
        val before = target.scale
        val x = target.renderX
        val y = target.renderY
        val inside = mouseX >= x && mouseX < x + target.drawnWidth && mouseY >= y && mouseY < y + target.drawnHeight
        resize(target, vertical.toFloat() * step(minecraft.hasControlDown(), minecraft.hasShiftDown()))
        if (inside && before != target.scale && !grouped(target)) {
            val factor = target.scale / before
            move(target, (mouseX - (mouseX - x) * factor).toFloat(), (mouseY - (mouseY - y) * factor).toFloat())
        }
        if (!draggingElement) finish()
        return true
    }

    override fun keyPressed(keyInput: KeyEvent): Boolean {
        val key = keyInput.key
        if (panel.menuOpen) {
            if (panel.menu.copying && historyKey(keyInput)) {
                panel.menu.copied.removeLastOrNull()
                panel.relabel()
                return true
            }
            if (key != InputConstants.KEY_ESCAPE || root.document.body.querySelector(".weaveui-select-menu") != null) {
                return super.keyPressed(keyInput)
            }
            if (panel.menu.copying) {
                panel.menu.copying(this, false)
                panel.changed()
            } else panel.options(null)
            return true
        }
        if (panel.covered) {
            if (key == InputConstants.KEY_ESCAPE) panel.closeCover()
            else if (key == InputConstants.KEY_H && panel.help) heldKey = key
            else return super.keyPressed(keyInput)
            return true
        }
        if (root.document.focusedElement?.tagName == "input") return super.keyPressed(keyInput)
        if (historyKey(keyInput)) return true
        if (!keyInput.hasControlDown() && key in TOGGLES) {
            heldKey = key
            return true
        }
        val target = selected ?: return super.keyPressed(keyInput)
        if (key == InputConstants.KEY_ESCAPE) {
            select(null)
            return true
        }
        if (target.locked || target.hidden) return super.keyPressed(keyInput)
        if (key == InputConstants.KEY_DELETE && Tapestry.enabled) {
            hide(target)
            return true
        }
        val amount = step(keyInput.hasControlDown(), keyInput.hasShiftDown())
        when (key) {
            InputConstants.KEY_LEFT -> move(target, target.renderX - 1, target.renderY)
            InputConstants.KEY_RIGHT -> move(target, target.renderX + 1, target.renderY)
            InputConstants.KEY_UP -> move(target, target.renderX, target.renderY - 1)
            InputConstants.KEY_DOWN -> move(target, target.renderX, target.renderY + 1)
            InputConstants.KEY_EQUALS, InputConstants.KEY_ADD -> resize(target, amount)
            //#if MC >= 26.3
            //$$ InputConstants.KEY_MINUS, org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_KP_MINUS -> resize(target, -amount)
            //#else
            InputConstants.KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> resize(target, -amount)
            //#endif
            else -> return super.keyPressed(keyInput)
        }
        if (!draggingElement) finish()
        return true
    }

    /** Undo and redo by the letter on the key, so it works on every keyboard layout. */
    private fun historyKey(keyInput: KeyEvent): Boolean {
        val key = keyInput.key
        if (!keyInput.hasControlDown() || key !in InputConstants.KEY_A..InputConstants.KEY_Z) return false
        //#if MC >= 26.3
        //$$ val letter = org.lwjgl.sdl.SDLKeyboard.SDL_GetKeyFromScancode(key, 0, false).toChar().uppercaseChar()
        //#else
        val letter = GLFW.glfwGetKeyName(key, 0)?.singleOrNull()?.uppercaseChar() ?: key.toChar()
        //#endif
        if (letter != 'Z' && letter != 'Y') return false
        undo(letter == 'Y' || keyInput.hasShiftDown())
        return true
    }

    override fun keyReleased(keyInput: KeyEvent): Boolean {
        if (keyInput.key != heldKey) return super.keyReleased(keyInput)
        heldKey = -1
        when (keyInput.key) {
            InputConstants.KEY_G -> configure(settings.copy(grid = !settings.grid))
            InputConstants.KEY_S -> configure(settings.copy(snap = !settings.snap))
            InputConstants.KEY_L -> if (Tapestry.enabled) configure(settings.copy(link = !settings.link))
            InputConstants.KEY_B -> configure(settings.copy(blur = !settings.blur))
            InputConstants.KEY_H -> panel.toggleHelp()
        }
        return true
    }

    /** The element menu, for the style rows. */
    internal val menu get() = panel.menu

    internal fun refreshMenu() = panel.changed()

    internal val preferencesOpen get() = panel.preferences

    internal fun openPreferences() {
        if (!panel.preferences) panel.togglePreferences()
    }

    /** The last template ZIP dropped onto the editor. The settings window offers it for a preview. */
    internal var templateDrop: Path? = null

    /**
     * Template archives open in the settings window. Font files go to the font folder, everything else to the texture folder.
     * With an image picker open the first image is set on its row. Refused files show under the picker.
     */
    override fun onFilesDrop(paths: List<Path>) {
        val (archives, files) = paths.partition { it.fileName?.toString()?.endsWith(".zip", true) == true }
        if (archives.isNotEmpty()) {
            templateDrop = archives.first()
            panel.options(null)
            if (panel.help) panel.toggleHelp()
            if (!panel.preferences) panel.togglePreferences() else panel.changed()
        }
        val (fonts, images) = files.partition { FontLibrary.supported(it.fileName?.toString().orEmpty()) }
        if (fonts.isNotEmpty()) FontLibrary.import(fonts) { _, refused -> imported(emptyList(), refused) }
        if (images.isNotEmpty()) TextureLibrary.import(images, ::imported)
    }

    /** Called after an import on the client thread. Sets the first file on the open picker row and notes refused files. */
    internal fun imported(added: List<String>, refused: List<String>) {
        val window = panel.menu
        window.notice = if (refused.isEmpty()) null else "Not imported: " + refused.joinToString(", ")
        val open = window.picker
        val target = window.target
        if (open != null && target != null && added.isNotEmpty()) {
            val prop = StyleProp.entries.firstOrNull { it.key == open.substringAfter('/') && it.kind == StyleKind.IMAGE }
            if (prop != null) restyle(target, open.substringBefore('/'), prop, added.first(), true)
        }
        panel.changed()
    }

    override fun removed() {
        finishStyle()
        select(null)
        if (Tapestry.enabled) {
            if (settings != Tapestry.editor) Tapestry.save(settings = settings)
            VanillaHud.save()
            SkyBlockHud.save()
            SkyBlockHud.endPreview()
            VanillaHud.layers.forEach { it.releasePreview() }
        }
        inventoryPreview = null
        outlines.clear()
        history.clear()
        candidates.clear()
        items.clear()
        previews.clear()
        super.removed()
    }

    private companion object {
        const val CLICK_SLOP = 3.0
        val LINK = 0xff70eba1.toInt()
        val GUIDE = 0xdc55ffdc.toInt()
        val SPACING = 0xf0ff5c8a.toInt()
        val INACTIVE_LINE = 0x99b6e8ed.toInt()
        const val PICK_HOVER = 0x6655ffdc
        const val PICK_OFF = 0x66070e17
        const val INACTIVE_FILL = 0x2214283a
        const val INACTIVE_HOVER = 0x4414283a
        val TOGGLES = intArrayOf(InputConstants.KEY_G, InputConstants.KEY_S, InputConstants.KEY_L, InputConstants.KEY_B, InputConstants.KEY_H)

        fun step(ctrl: Boolean, shift: Boolean): Float = when {
            ctrl && shift -> 0.05f
            ctrl -> 0.5f
            shift -> 0.01f
            else -> 0.1f
        }
    }
}
