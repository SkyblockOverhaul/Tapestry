package net.sbo.tapestry.skyblock

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.resources.Identifier
import net.sbo.tapestry.api.Anchor
import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.EditorTarget
import net.sbo.tapestry.api.HudContext
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.HudLayout
import net.sbo.tapestry.api.StylePart
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.weaveui.core.dsl.div

/**
 * Free frames the user adds in the editor, like a dark strip behind the hotbar. Each one is a styled box without content.
 * They draw right after the screen effects, so every other element lies on top of them.
 * Elements move together with a frame through a group, so frames need no own parent link.
 * The ids live in [EditorSettings.frames], positions and styles like those of every other element.
 * A frame document is built again only when its style changes.
 */
internal object CustomFrames {
    private const val PREFIX = "tapestry:frame-"
    private const val DEFAULT_WIDTH = 120
    private const val DEFAULT_HEIGHT = 40

    val parts = listOf(StylePart(Looks.FRAME, "Frame", linkedMapOf(
        StyleProp.BOX_WIDTH to DEFAULT_WIDTH.toString(), StyleProp.BOX_HEIGHT to DEFAULT_HEIGHT.toString(), StyleProp.RADIUS to "4",
        StyleProp.BACKGROUND to "#0e0e10c7", StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to "#ffffff59",
        StyleProp.IMAGE to "", StyleProp.IMAGE_MODE to "stretch", StyleProp.IMAGE_X to StyleProp.CENTER.toString(),
        StyleProp.IMAGE_Y to StyleProp.CENTER.toString(), StyleProp.SLICE to StyleProp.DEFAULT_SLICE.toString(),
        StyleProp.EDGE to "", StyleProp.SLICE_FILL to "true", StyleProp.SMOOTH to "false"
    )))

    /** The frames in creation order. Read by the editor every frame, so it is a plain list. */
    val elements = ArrayList<SkyBlockElement>()
    private var ids: List<String> = emptyList()
    private var installed = false

    fun install() {
        if (installed) return
        installed = true
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Identifier.parse("tapestry:frames"), HudElement { ctx, _ ->
            if (elements.isEmpty() || !Tapestry.enabled) return@HudElement
            val mc = Minecraft.getInstance()
            val screen = mc.gui.screen()
            if (screen !is HudEditorScreen && !VanillaHud.inSkyBlock()) return@HudElement
            val context = when (screen) {
                is HudEditorScreen -> screen.context
                is ChatScreen -> HudContext.CHAT
                is InventoryScreen -> HudContext.INVENTORY
                else -> HudContext.GAME
            }
            val window = mc.window
            for (i in elements.indices) {
                val frame = elements[i]
                frame.resolve(context, window.guiScaledWidth, window.guiScaledHeight)
                frame.draw(ctx)
            }
        })
    }

    fun isFrame(target: EditorTarget) = target is SkyBlockElement && target.id.startsWith(PREFIX)

    /** A new id that no frame of [settings] uses. */
    fun nextId(settings: EditorSettings): String {
        var n = 1
        while ("$PREFIX$n" in settings.frames) n++
        return "$PREFIX$n"
    }

    fun configure(settings: EditorSettings) {
        if (settings.frames != ids) {
            for (frame in elements.toList()) if (frame.id !in settings.frames) {
                Tapestry.unregister(frame)
                frame.clear()
                elements.remove(frame)
            }
            for (id in settings.frames) if (elements.none { it.id == id }) {
                val label = "Frame " + id.removePrefix(PREFIX)
                elements += SkyBlockElement(id, label, HudLayout(Anchor.CENTER, -DEFAULT_WIDTH / 2f, -DEFAULT_HEIGHT / 2f), parts).apply { load() }
            }
            ids = settings.frames
        }
        for (frame in elements) {
            if (frame.look.update(settings.styles[frame.id].orEmpty()) || !frame.present) {
                val css = frame.look.css(Looks.FRAME)
                frame.update { div(style = "width: ${DEFAULT_WIDTH}px; height: ${DEFAULT_HEIGHT}px; $css", key = frame.look.revision) }
            }
        }
    }

    fun save() {
        val changes = elements.filter { it.dirty }
        if (changes.isEmpty()) return
        Tapestry.save(changes.associate { it.id to it.snapshot() })
        changes.forEach { it.saved() }
    }

    fun clear() {
        for (frame in elements) {
            Tapestry.unregister(frame)
            frame.clear()
        }
        elements.clear()
        ids = emptyList()
    }
}
