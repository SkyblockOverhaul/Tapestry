package net.sbo.tapestry.vanilla

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements as Layers
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.resources.Identifier
import net.sbo.tapestry.api.Anchor
import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.SkyBlockHud
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.vanilla.chat.ChatLook
import kotlin.math.ceil
import kotlin.math.floor

/** One permanent Fabric wrapper per layer. Disabled wrappers delegate before reading screen or layout state. */
internal object VanillaHud {
    private lateinit var skyBlock: () -> Boolean
    val layers = ArrayList<VanillaLayer>()
    @JvmField
    var measuring: VanillaLayer? = null
    lateinit var actionBar: VanillaLayer
        private set
    lateinit var scoreboard: VanillaLayer
        private set
    lateinit var chat: VanillaLayer
        private set
    lateinit var crosshair: VanillaLayer
        private set
    lateinit var hotbar: VanillaLayer
        private set
    lateinit var experienceBar: VanillaLayer
        private set
    lateinit var experienceLevel: VanillaLayer
        private set
    lateinit var playerList: VanillaLayer
        private set
    lateinit var heldItem: VanillaLayer
        private set

    fun inSkyBlock() = skyBlock()

    fun install(inSkyBlock: () -> Boolean) {
        skyBlock = inSkyBlock
        add(Layers.MISC_OVERLAYS, "Screen effects", Anchor.TOP_LEFT, 0, 0, 0, 0)
        crosshair = add(Layers.CROSSHAIR, "Crosshair", Anchor.CENTER, -7, -7, 15, 15).also { it.replacement = Crosshair }
        add(Layers.SPECTATOR_MENU, "Spectator menu", Anchor.BOTTOM, -91, -22, 182, 22)
        hotbar = add(Layers.HOTBAR, "Hotbar", Anchor.BOTTOM, -91, -22, 182, 22).also { it.replacement = Hotbar }
        add(Layers.ARMOR_BAR, "Armor", Anchor.BOTTOM, -91, -49, 81, 9)
        add(Layers.HEALTH_BAR, "Health", Anchor.BOTTOM, -91, -39, 81, 9)
        add(Layers.FOOD_BAR, "Food", Anchor.BOTTOM, 10, -39, 81, 9)
        add(Layers.AIR_BAR, "Air", Anchor.BOTTOM, 10, -49, 81, 9)
        add(Layers.MOUNT_HEALTH, "Mount health", Anchor.BOTTOM, 10, -39, 81, 9)
        experienceBar = add(Layers.INFO_BAR, "Experience bar", Anchor.BOTTOM, -91, -29, 182, 5).also { it.replacement = ExperienceBar }
        //#if MC > 26.2
        //$$ wrap(Layers.INFO_BAR_FOREGROUND, experienceBar)
        //#endif
        experienceLevel = add(Layers.EXPERIENCE_LEVEL, "Experience level", Anchor.BOTTOM, -10, -35, 20, 9).also { it.replacement = ExperienceLevel }
        heldItem = add(Layers.HELD_ITEM_TOOLTIP, "Held item", Anchor.BOTTOM, -60, -59, 120, 10).also { it.replacement = HeldItemName }
        add(Layers.SPECTATOR_TOOLTIP, "Spectator tooltip", Anchor.BOTTOM, -60, -35, 120, 10)
        add(Layers.MOB_EFFECTS, "Effects", Anchor.TOP_RIGHT, -76, 1, 75, 24)
        add(Layers.BOSS_BAR, "Boss bar", Anchor.TOP, -91, 2, 182, 18)
        add(Layers.SLEEP, "Sleep", Anchor.TOP_LEFT, 0, 0, 0, 0)
        add(Layers.DEMO_TIMER, "Demo timer", Anchor.TOP_RIGHT, -110, 5, 108, 10)
        scoreboard = add(Layers.SCOREBOARD, "Scoreboard", Anchor.RIGHT, -122, -60, 120, 110)
        actionBar = add(Layers.OVERLAY_MESSAGE, "Action bar", Anchor.BOTTOM, -80, -72, 160, 10).also { it.replacement = ActionBarText }
        add(Layers.TITLE_AND_SUBTITLE, "Title and subtitle", Anchor.CENTER, -90, -30, 180, 60)
        chat = add(Layers.CHAT, "Chat", Anchor.BOTTOM_LEFT, 0, -130, 320, 90).also { it.replacement = ChatLook }
        playerList = add(Layers.PLAYER_LIST, "Tab list", Anchor.TOP, -120, 10, 240, 150).also { it.replacement = TabList }
        add(Layers.SUBTITLES, "Subtitles", Anchor.BOTTOM_RIGHT, -120, -65, 118, 55)
    }

    private fun add(id: Identifier, name: String, anchor: Anchor, x: Int, y: Int, width: Int, height: Int): VanillaLayer {
        val layer = VanillaLayer(id.toString(), name, anchor, x, y, width, height)
        layers.add(layer)
        wrap(id, layer)
        return layer
    }

    private fun wrap(id: Identifier, layer: VanillaLayer) {
        val sidebar = id == Layers.SCOREBOARD
        val actionBar = id == Layers.OVERLAY_MESSAGE
        //#if MC > 26.2
        //$$ val infoForeground = id == Layers.INFO_BAR_FOREGROUND
        //#endif
        HudElementRegistry.replaceElement(id) { original ->
            net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement { ctx, delta ->
                if (!Tapestry.enabled) original.extractRenderState(ctx, delta)
                //#if MC > 26.2
                //$$ else if (infoForeground && ExperienceBar.enabled && (inSkyBlock() || Minecraft.getInstance().gui.screen() is HudEditorScreen)) Unit
                //#endif
                else if (!sidebar || !SkyBlockHud.drawSidebar(ctx)) {
                    layer.extract(original, ctx, delta)
                    if (actionBar) SkyBlockHud.drawStats(ctx)
                }
            }
        }
    }

    /** Hands the settings to every custom layer. */
    fun configure(settings: EditorSettings) {
        for (layer in layers) layer.replacement?.configure(settings)
    }

    /**
     * Reports the box of a custom layer in the editor. WeaveUI submits its quads past the vanilla path the mixin watches,
     * so without this only items, heads and fallback icons would count.
     */
    fun cover(ctx: GuiGraphicsExtractor, x: Float, y: Float, width: Float, height: Float) {
        val layer = measuring ?: return
        if (width <= 0f || height <= 0f) return
        val left = floor(x).toInt()
        val top = floor(y).toInt()
        layer.include(ScreenRectangle(left, top, ceil(x + width).toInt() - left, ceil(y + height).toInt() - top).transformMaxBounds(ctx.pose()))
    }

    /** Runs [action] without counting what it draws for the editor box of the current layer. */
    inline fun unmeasured(action: () -> Unit) {
        val layer = measuring
        measuring = null
        try {
            action()
        } finally {
            measuring = layer
        }
    }

    fun activate() {
        layers.forEach {
            it.load()
            Tapestry.register(it)
        }
    }

    fun clear() {
        measuring = null
        for (layer in layers) layer.replacement?.release()
        layers.forEach { it.clear() }
    }

    fun save() {
        val changed = layers.filter { it.dirty }
        if (changed.isEmpty()) return
        Tapestry.save(changed.associate { it.id to it.base })
        changed.forEach { it.dirty = false }
    }
}
