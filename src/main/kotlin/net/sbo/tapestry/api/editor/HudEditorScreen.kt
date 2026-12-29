package net.sbo.tapestry.api.editor

import com.mojang.blaze3d.platform.InputConstants
import java.nio.file.Path
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.TapestryHost
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.EditorElements
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.EditorWindow
import net.sbo.tapestry.editor.ElementSources
import net.sbo.tapestry.editor.canvas.EditorColors
import net.sbo.tapestry.editor.canvas.EditorGrid
import net.sbo.tapestry.editor.canvas.ElementOutlines
import net.sbo.tapestry.editor.canvas.InventoryBackdrop
import net.sbo.tapestry.editor.canvas.PixelLines
import net.sbo.tapestry.editor.canvas.SnapGuides
import net.sbo.tapestry.editor.history.EditHistory
import net.sbo.tapestry.editor.history.LayoutEdits
import net.sbo.tapestry.editor.history.StyleEdits
import net.sbo.tapestry.editor.input.EditorKeys
import net.sbo.tapestry.editor.input.EditorMouse
import net.sbo.tapestry.editor.input.FileDrops
import net.sbo.tapestry.editor.input.PointerHits
import net.sbo.tapestry.editor.move.AreaSelect
import net.sbo.tapestry.editor.move.ElementDrag
import net.sbo.tapestry.editor.move.Groups
import net.sbo.tapestry.editor.move.members
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.twitch.TwitchChat
import net.sbo.tapestry.twitch.TwitchPlace
import net.sbo.tapestry.twitch.TwitchSettings
import net.sbo.tapestry.twitch.frame.TwitchFrame
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.weaveui.fabric.WeaveUIScreen

/**
 * The HUD editor. Its look is fixed, so Tapestry looks the same next to every mod.
 *
 * A host extends this class and returns its version from [TapestryHost.createEditor]. It draws its overlays in [renderHost] and hands
 * each of them to [preview] or [listHidden] there. All other hooks are optional.
 *
 * @param initial The settings the editor starts with, usually [Tapestry.editor].
 */
open class HudEditorScreen private constructor(
    initial: EditorSettings,
    private val panel: EditorPanel
) : WeaveUIScreen(Component.literal("HUD Editor"), panel.content, listOf("tapestry:editor.css", "tapestry:skyblock.css"), blurBackground = initial.blur) {
    constructor(initial: EditorSettings) : this(initial, EditorPanel())

    init {
        panel.screen = this
    }

    /** The settings as the user sees them right now. While a slider or color moves they are ahead of the saved ones. */
    var settings = initial
        private set

    val context get() = settings.context

    var selected: EditorTarget? = null
        private set

    val draggingElement: Boolean get() = drag.draggingElement
    val inventoryPreview: InventoryScreen? get() = backdrop.preview
    private val history = EditHistory()
    internal val elements = EditorElements(this, panel)
    internal val styleEdits = StyleEdits(this, panel, history)
    internal val edits = LayoutEdits(this, panel, history)
    internal val area = AreaSelect()
    internal val drag = ElementDrag(this, panel)
    internal val hits = PointerHits(this, panel)
    private val mouse = EditorMouse(this, panel)
    private val keys = EditorKeys(this, panel)
    private val drops = FileDrops(this, panel)
    private val backdrop = InventoryBackdrop(this)
    private val grid = EditorGrid(this)
    private val outlines = ElementOutlines(this, panel)
    private val guides = SnapGuides(this)
    internal val groups get() = settings.groups[context.name].orEmpty()
    internal val blocked get() = drag.blocked
    internal val canUndo get() = history.canUndo
    internal val canRedo get() = history.canRedo

    /** Draws the overlays of the host every frame while its source is turned on. Hand each of them to [preview] or [listHidden] here. */
    protected open fun renderHost(ctx: GuiGraphicsExtractor) = Unit

    protected open fun primary(click: MouseButtonEvent) = click.button() == InputConstants.MOUSE_BUTTON_LEFT

    /** Stores the editor flags of the host. Runs on every change of the settings while Tapestry is off, because it saves nothing then. */
    protected open fun saveLegacy(settings: EditorSettings) = Unit

    /** True when the host marked an element as edited. An undo step remembers the answer and hands it back to [onEdit]. */
    protected open fun pinned(target: EditorTarget) = false

    /**
     * Runs right before an edit moves or resets an element and after an undo or redo restored it. Scale, lock and visibility do not call it.
     *
     * @param pin True for an edit. An undo or redo passes what [pinned] said when the restored state was current.
     */
    protected open fun onEdit(target: EditorTarget, pin: Boolean = true) = Unit

    protected open fun onContextChanged() = Unit

    internal fun isPrimary(click: MouseButtonEvent) = primary(click)

    internal fun isPinned(target: EditorTarget) = pinned(target)

    internal fun notifyEdit(target: EditorTarget, pin: Boolean = true) = onEdit(target, pin)

    internal fun active(target: EditorTarget) = ElementSources.active(target, settings)

    internal fun inactive(target: EditorTarget) = target.inactive

    /** False when an inactive element is only an outline, so a host needs just its size. Selected or with Draw all it shows in full. */
    fun showsInFull(target: EditorTarget) =
        !target.inactive || selected === target || settings.showInactive && settings.drawInactive && target.livePreview

    internal fun grouped(target: EditorTarget) = groups.members(target.editorId) != null

    /** Nothing is written to disk before the next save. */
    internal fun updateGroups(value: Groups) {
        if (value == groups) return
        settings = settings.copy(groups = settings.groups + (context.name to value))
        panel.changed()
    }

    /**
     * Adds an element that shows on the screen. It can be clicked and dragged, and other elements snap to it.
     * Call it from [renderHost] in every frame, from the lowest element to the topmost.
     */
    protected fun preview(target: EditorTarget) = elements.preview(target)

    /** Adds an element that only shows in the list of the panel, like a hidden one. Call it from [renderHost] in every frame. */
    protected fun listHidden(target: EditorTarget) = elements.listHidden(target)

    /** A file dialog can answer after the editor closed. Then another profile may be active and nothing changes. */
    internal fun restyle(target: EditorTarget, part: String, prop: StyleProp?, value: String?, commit: Boolean) {
        if (Minecraft.getInstance().gui.screen() === this) styleEdits.restyle(target, part, prop, value, commit)
    }

    /** Stores what the editor did not save yet. Minecraft stops before it removes the screen. */
    internal fun flush() {
        finishStyle()
        if (settings != Tapestry.editor) Tapestry.save(settings = settings)
    }

    internal fun finishStyle() = styleEdits.finishStyle()

    internal fun copyable(source: EditorTarget, target: EditorTarget) = styleEdits.copyable(source, target)

    internal fun copyStyle(source: EditorTarget, target: EditorTarget, colors: Boolean) = styleEdits.copyStyle(source, target, colors)

    internal fun showStat(stat: String, change: (EditorSettings) -> EditorSettings) = styleEdits.showStat(stat, change)

    internal fun undo(forward: Boolean) = edits.undo(forward)

    internal fun detach(target: EditorTarget) = edits.detach(target)

    internal fun hide(target: EditorTarget) = edits.hide(target)

    internal fun lock(target: EditorTarget) = edits.lock(target)

    internal fun layer(target: EditorTarget, value: Int) = edits.layer(target, value)

    internal fun ownIn(target: EditorTarget, mode: HudContext) = edits.ownIn(target, mode)

    internal fun followGame(targets: List<EditorTarget>) = edits.followGame(targets)

    internal fun useEverywhere(target: EditorTarget) = edits.useEverywhere(target)

    internal fun reset(target: EditorTarget) = edits.reset(target)

    internal fun adjustScale(target: EditorTarget, delta: Float) = drag.adjustScale(target, delta)

    internal fun updateDrag() = drag.updateDrag()

    /**
     * Applies changed settings to the running HUD. When elements go away the undo steps go too, because they would point at them.
     *
     * @param persist False writes nothing to disk, for a slider or color that still moves.
     */
    internal fun configure(value: EditorSettings, persist: Boolean = true) {
        val previous = settings
        val focus = selected
        if (previous.statBars && !value.statBars || previous.customScoreboard && !value.customScoreboard ||
            previous.inventoryHud && !value.inventoryHud || previous.armorHud && !value.armorHud ||
            previous.spotifyHud && !value.spotifyHud || previous.equipmentHud && !value.equipmentHud || previous.petHud && !value.petHud ||
            previous.frames.size > value.frames.size || previous.texts.size > value.texts.size ||
            previous.tabWidgets.size > value.tabWidgets.size
        ) {
            history.clear()
            styleEdits.dropGesture()
        }
        val sourceDisabled = ElementSources.disabled(focus, value)
        if (previous.context != value.context || sourceDisabled) select(null)
        settings = value
        root.document.backgroundBlur = value.blur
        if (previous.context != value.context) {
            backdrop.clear()
            onContextChanged()
        }
        when {
            !Tapestry.enabled -> saveLegacy(value)
            persist -> Tapestry.save(settings = value)
            else -> SkyBlockHud.configure(value)
        }
        panel.changed()
    }

    /** For an import that changes everything at once. The older undo steps would bring back parts of the look before it. */
    internal fun replaceSettings(value: EditorSettings) {
        finishStyle()
        history.clear()
        configure(value)
    }

    /** These settings are no part of [settings]. The frame counts as a Vanilla source element, so choosing it turns that source on. */
    internal fun twitch(value: TwitchSettings) {
        finishStyle()
        SkyBlockHud.save()
        val frame = TwitchFrame.element
        val own = value.place == TwitchPlace.FRAME
        if (frame != null && !own) {
            history.clear()
            if (panel.menu.target === frame) panel.options(null)
            if (selected === frame) select(null)
        }
        TwitchChat.apply(value)
        if (own && !settings.vanilla) configure(settings.copy(vanilla = true)) else panel.changed()
    }

    /** The elements of a drawn area stay together while one of them is selected. */
    internal fun select(target: EditorTarget?) {
        if (draggingElement) drag.endDrag()
        if (target == null || target !in area.targets) area.clear()
        selected = target
        drag.forget()
        panel.changed()
    }

    private var backdropDrawn = false

    /**
     * Blurs and darkens the world before the HUD draws, so its elements stay sharp. Later the blur would cover them too. While the Vanilla
     * source is off they cannot be edited and stay behind the blur.
     */
    internal fun drawBackdrop(ctx: GuiGraphicsExtractor) {
        if (!settings.vanilla) return
        //#if MC >= 26.4
        //$$ super.extractBackground(ctx)
        //#else
        super.extractBackground(ctx, -1, -1, 0f)
        //#endif
        backdropDrawn = true
    }

    /** Minecraft allows one blur per frame. With F1 there is no HUD, then the backdrop draws here. */
    //#if MC >= 26.4
    //$$ override fun extractBackground(ctx: GuiGraphicsExtractor) {
    //$$     if (!backdropDrawn) super.extractBackground(ctx)
    //$$     backdropDrawn = false
    //$$ }
    //#else
    override fun extractBackground(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        if (!backdropDrawn) super.extractBackground(ctx, mouseX, mouseY, delta)
        backdropDrawn = false
    }
    //#endif

    //#if MC >= 26.4
    //$$ override fun extractRenderState(ctx: GuiGraphicsExtractor) {
    //$$     drawElements(ctx, ctx.mouseX(), ctx.mouseY())
    //$$     super.extractRenderState(ctx)
    //$$     panel.afterLayout()
    //$$ }
    //#else
    override fun extractRenderState(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        drawElements(ctx, mouseX, mouseY)
        super.extractRenderState(ctx, mouseX, mouseY, delta)
        panel.afterLayout()
    }
    //#endif

    private fun drawElements(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        updateDrag()
        if (Tapestry.enabled && context == HudContext.INVENTORY) backdrop.draw(ctx)
        grid.draw(ctx)
        elements.collect(ctx, mouseX, mouseY)
        if (settings.sbo) renderHost(ctx)
        elements.order()
        selected?.let { if (it !in elements.items) select(null) }
        val hovered = hits.hovered(mouseX, mouseY)
        panel.hover(hovered?.takeUnless { it === selected }, mouseX, mouseY)
        outlines.draw(ctx, hovered)
        guides.draw(ctx)
        if (area.drawing) PixelLines.box(ctx, area.left, area.top, area.right, area.bottom, EditorColors.AREA, EditorColors.GUIDE)
        panel.sync(elements.items, selected, area.drawing || draggingElement && drag.moved)
    }

    override fun mouseClicked(click: MouseButtonEvent, doubled: Boolean): Boolean = mouse.clicked(click) ?: super.mouseClicked(click, doubled)

    override fun mouseDragged(click: MouseButtonEvent, deltaX: Double, deltaY: Double): Boolean =
        mouse.dragged(click) ?: super.mouseDragged(click, deltaX, deltaY)

    override fun mouseReleased(click: MouseButtonEvent): Boolean = mouse.released(click) ?: super.mouseReleased(click)

    override fun mouseScrolled(mouseX: Double, mouseY: Double, horizontal: Double, vertical: Double): Boolean =
        mouse.scrolled(mouseX, mouseY, vertical) ?: super.mouseScrolled(mouseX, mouseY, horizontal, vertical)

    override fun keyPressed(keyInput: KeyEvent): Boolean = keys.pressed(keyInput) ?: super.keyPressed(keyInput)

    override fun keyReleased(keyInput: KeyEvent): Boolean = keys.released(keyInput) ?: super.keyReleased(keyInput)

    override fun onFilesDrop(paths: List<Path>) = drops.dropped(paths)

    internal val menu get() = panel.menu

    internal fun refreshMenu() = panel.changed()

    internal val preferencesOpen get() = panel.window == EditorWindow.SETTINGS

    internal fun openPreferences() = panel.show(EditorWindow.SETTINGS)

    internal fun revealTemplate() {
        panel.listScroll.revealTemplate = true
    }

    internal val templateDrop: Path? get() = drops.template
    internal val fontNotice: String? get() = drops.fontNotice

    internal fun imported(added: List<String>, refused: List<String>) = drops.imported(added, refused)

    internal fun soundsAdded(added: List<String>) = drops.soundsAdded(added)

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
        backdrop.clear()
        outlines.clear()
        history.clear()
        drag.clear()
        area.clear()
        elements.clear()
        super.removed()
    }
}
