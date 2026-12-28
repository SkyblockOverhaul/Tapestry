package net.sbo.tapestry.editor

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.element.HudPiece
import net.sbo.tapestry.element.PlacedElement
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.element.free.CustomFrames
import net.sbo.tapestry.element.free.FreeLayers
import net.sbo.tapestry.element.layered
import net.sbo.tapestry.mods.DrawnElement
import net.sbo.tapestry.mods.ModHud
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.tablist.TabWidgets
import net.sbo.tapestry.spotify.SpotifyHud
import net.sbo.tapestry.twitch.frame.TwitchFrame
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.chat.ChatLook
import net.sbo.tapestry.vanilla.chat.input.ChatInputPlace

/**
 * The elements the editor works with in the current frame. [collect] fills both lists again in every frame, then the host adds its own.
 * The lists are reused, so a frame allocates nothing here.
 */
internal class EditorElements(private val screen: HudEditorScreen, private val panel: EditorPanel) {
    val previews = ArrayList<EditorTarget>()
    val items = ArrayList<EditorTarget>()
    private val settings get() = screen.settings
    private val context get() = screen.context
    private val selected get() = screen.selected
    private val width get() = screen.width
    private val height get() = screen.height

    /** Adds an element on top of all that were added before. One that shows only in other areas goes to the list alone until it is wanted here. */
    fun preview(target: EditorTarget) {
        if (target is PlacedElement && target.inactive && !settings.showInactive && selected !== target) return listHidden(target)
        previews.add(target)
        items.add(target)
    }

    fun listHidden(target: EditorTarget) {
        items.add(target)
    }

    /**
     * Collects everything besides the overlays of the host and places it for the current context. A vanilla layer without live content
     * draws its placeholder here. All other elements were already drawn with the HUD.
     */
    fun collect(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        clear()
        if (Tapestry.enabled) {
            collectVanilla(ctx, mouseX, mouseY)
            if (ChatLook.inputLook()) collectInput(ctx, mouseX, mouseY)
        }
        collectSkyBlock()
        collectFree()
        TwitchFrame.element?.let(::place)
        SpotifyHud.element?.let(::place)
        collectMods()
    }

    fun clear() {
        previews.clear()
        items.clear()
    }

    /** The scoreboard is left out while the custom one replaces it. */
    private fun collectVanilla(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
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
                !layer.inactive && screen.active(layer) -> {
                    layer.render(ctx, layer.layout, mouseX.toDouble(), mouseY.toDouble())
                    preview(layer)
                }
                (settings.showInactive || selected === layer) && screen.active(layer) -> {
                    if (screen.showsInFull(layer)) layer.render(ctx, layer.layout, mouseX.toDouble(), mouseY.toDouble())
                    preview(layer)
                }
                else -> items.add(layer)
            }
        }
    }

    /** The input shows only while the chat is open, so beside the Chat context it shows together with the selected chat. */
    private fun collectInput(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val input = ChatInputPlace
        input.place(context)
        val shows = context == HudContext.CHAT || selected === input || selected === VanillaHud.chat
        if (!shows || !screen.active(input)) return listHidden(input)
        input.render(ctx, input.snapshot(), mouseX.toDouble(), mouseY.toDouble())
        preview(input)
    }

    /** Puts the previews in the order they lie on the screen, frames at the bottom. Runs after the host added its own. */
    fun order() {
        if (CustomFrames.elements.isNotEmpty() || previews.layered()) previews.sortWith(depth)
    }

    private fun collectSkyBlock() {
        SkyBlockHud.board?.let { board ->
            board.resolve(context, width, height)
            if (board.hidden || !board.present) listHidden(board) else preview(board)
        }
        SkyBlockHud.inventory?.let(::place)
        SkyBlockHud.armor?.let(::place)
        SkyBlockHud.equipment?.let(::place)
        SkyBlockHud.pet?.let(::place)
        val stats = SkyBlockHud.stats
        for (i in stats.indices) {
            if (stats[i] !== SkyBlockHud.mergedOverflow) place(stats[i])
        }
        val widgets = TabWidgets.elements
        for (i in widgets.indices) place(widgets[i])
    }

    private fun collectFree() {
        val kinds = FreeLayers.kinds
        for (k in kinds.indices) {
            val free = kinds[k].elements
            for (i in free.indices) place(free[i])
        }
    }

    private fun place(element: WeaveUIElement) {
        element.resolve(context, width, height)
        if (element.hidden) listHidden(element) else if (element.present) preview(element)
    }

    /** Asks the mods for their places, and one of them can remove an element while it answers. */
    private fun collectMods() {
        val mods = ModHud.elements
        var i = 0
        while (i < mods.size) {
            val element = mods[i++]
            if (element is DrawnElement) element.resolve(context, width, height)
            when {
                element.hidden -> listHidden(element)
                !element.inactive || settings.showInactive || selected === element -> preview(element)
                else -> items.add(element)
            }
        }
    }

    private companion object {
        val depth = compareBy<EditorTarget>({ (it as? HudPiece)?.layer ?: 0 }, { !CustomFrames.owns(it) })
    }
}
