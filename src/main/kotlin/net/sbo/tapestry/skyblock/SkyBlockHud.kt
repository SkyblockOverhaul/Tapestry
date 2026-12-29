package net.sbo.tapestry.skyblock

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.data.LayoutStore
import net.sbo.tapestry.editor.currentEditor
import net.sbo.tapestry.element.HudOrder
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.element.draw
import net.sbo.tapestry.element.free.CustomTexts
import net.sbo.tapestry.element.free.FreeLayers
import net.sbo.tapestry.element.layered
import net.sbo.tapestry.element.save
import net.sbo.tapestry.keys.HudKeys
import net.sbo.tapestry.mods.ModHud
import net.sbo.tapestry.skyblock.area.Area
import net.sbo.tapestry.skyblock.area.AreaRules
import net.sbo.tapestry.skyblock.debug.HudDebug
import net.sbo.tapestry.skyblock.gear.Gear
import net.sbo.tapestry.skyblock.gear.GearHuds
import net.sbo.tapestry.skyblock.pet.PetFeed
import net.sbo.tapestry.skyblock.scoreboard.BankTracker
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.scoreboard.Sidebar
import net.sbo.tapestry.skyblock.scoreboard.SidebarHints
import net.sbo.tapestry.skyblock.scoreboard.TabSections
import net.sbo.tapestry.skyblock.scoreboard.source.BoardStore
import net.sbo.tapestry.skyblock.scoreboard.source.Party
import net.sbo.tapestry.skyblock.statbars.StatHud
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.skyblock.tablist.TabWidgets
import net.sbo.tapestry.skyblock.text.LiveValues
import net.sbo.tapestry.skyblock.text.TabEffects
import net.sbo.tapestry.spotify.SpotifyHud
import net.sbo.tapestry.twitch.frame.TwitchFrame
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.chat.ChatLook
import net.sbo.tapestry.vanilla.chat.hide.ChatHider
import net.sbo.tapestry.vanilla.chat.input.ChatSearch
import net.sbo.tapestry.vanilla.chat.input.onChatClick

/**
 * The entry point of every SkyBlock element. It creates them when the user turns them on, feeds them once per tick and draws them.
 * [configure] and [save] also pass on to the frames, mod elements, Twitch chat and Spotify.
 * Outside SkyBlock nothing of it draws, only the scoreboard can stay on everywhere. The editor then lists these elements as inactive and shows
 * them with sample content.
 */
object SkyBlockHud {
    private var inSession = false
    private var level: ClientLevel? = null
    private val statHud = StatHud()
    private val gear = GearHuds()
    private var sidebar: Sidebar? = null

    /** The scoreboard was hidden with its key. It comes back with the next start of the game. */
    internal var boardOff = false
        private set
    internal val inventory get() = gear[Gear.INVENTORY]?.element
    internal val armor get() = gear[Gear.ARMOR]?.element
    internal val equipment get() = gear[Gear.EQUIPMENT]?.element
    internal val pet get() = gear[Gear.PET]?.element
    internal val board get() = sidebar?.element
    internal val stats get() = statHud.elements
    internal val mergedOverflow get() = statHud.mergedOverflow

    /** True while the editor shows elements outside SkyBlock, where they only have sample content. */
    private var staged = false

    /** Whether the custom scoreboard takes the place of the vanilla one. Outside SkyBlock it only does while the editor shows it in full. */
    internal val replacingSidebar get() = sidebar?.let { it.replacing && (sidebarActive || currentEditor?.showsInFull(it.element) == true) } == true
    internal val sidebarActive get() = VanillaHud.inSkyBlock() || sidebar?.outsideSkyBlock == true

    internal fun statFor(target: EditorTarget) = statHud.statFor(target)

    internal fun reading(target: EditorTarget) = statHud.reading(target)

    internal fun install() {
        HudKeys.install()
        FreeLayers.install()
        HudOrder.install()
        ModHud.install()
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> endSession() }
        ClientReceiveMessageEvents.ALLOW_GAME.register { message, overlay ->
            if (!overlay && Tapestry.enabled && (HypixelLocation.skyBlock != null || VanillaHud.inSkyBlock())) chat(message)
            true
        }
        SidebarHints { x, y -> sidebar?.takeIf { Tapestry.enabled }?.hovered(x, y) }.install()
        ChatHider.install()
        ChatSearch.install()
        onChatClick { Tapestry.enabled && sidebar?.handleClick(it.x, it.y, it.hasShiftDown()) == true }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            while (HudKeys.board.consumeClick()) if (sidebar != null) boardOff = !boardOff
            if (Tapestry.enabled) {
                AreaRules.refresh(VanillaHud.inSkyBlock())
                CustomTexts.refresh(currentEditor != null)
                tick(mc)
            }
            HudDebug.tick(mc)
            ChatLook.follow(mc)
        }
    }

    /** Runs on the whole of Hypixel, because a party also changes in lobbies. */
    private fun chat(message: Component) {
        val line = LineFormat.stripFormatting(message.string)
        followAccount(Minecraft.getInstance())
        SkyBlockProfile.chat(line)
        sidebar?.let { if (Party.chat(line)) it.dirty = true }
        if (!VanillaHud.inSkyBlock()) return
        followBank()
        if (BankTracker.onChat(message.string)) bankChanged()
        if (pet != null) PetFeed.chat(message)
        if (sidebar != null) BoardStore.chat(line)
    }

    private fun followAccount(mc: Minecraft) {
        if (SkyBlockProfile.follow(LayoutStore.accountOf(mc))) Party.clear()
    }

    private fun followBank() {
        if (BankTracker.follow(SkyBlockProfile.name)) bankChanged()
    }

    /** Runs when the layout is loaded and after every change in the editor. An element that goes away saves its place first. */
    internal fun configure(settings: EditorSettings) {
        Tapestry.host?.onStyles(settings.styles)
        VanillaHud.configure(settings)
        AreaRules.configure(settings.areas)
        FreeLayers.configure(settings)
        ModHud.configure(settings.styles)
        TwitchFrame.configure(settings)
        SpotifyHud.configure(settings)
        TabWidgets.configure(settings)
        gear.configure(settings, ::save)
        configureSidebar(settings)
        statHud.configure(settings, ::save)
        val mc = Minecraft.getInstance()
        if (currentEditor != null) tick(mc)
    }

    private fun configureSidebar(settings: EditorSettings) {
        val existing = sidebar
        if (settings.customScoreboard) {
            val current = existing ?: Sidebar().also {
                sidebar = it
                it.element.load()
            }
            current.configure(settings)
        } else if (existing != null) {
            save()
            existing.element.remove()
            sidebar = null
        }
    }

    internal fun save() {
        FreeLayers.save()
        ModHud.save()
        TwitchFrame.save()
        SpotifyHud.save()
        val changes = stats + TabWidgets.elements + gear.elements + listOfNotNull(board)
        changes.save()
    }

    /** Ends the session and drops every element without saving. Runs when Tapestry stops or loads another account. */
    internal fun clear() {
        endSession()
        releaseElements()
    }

    /** Drops mounted elements for a profile switch without losing session caches like bank or equipment. */
    internal fun reload() {
        clearContent()
        releaseElements()
    }

    private fun endSession() {
        inSession = false
        statHud.endSession()
        level = null
        TabWidgets.reset()
        BankTracker.reset()
        PetFeed.endSession()
        BoardStore.endSession()
        clearContent()
    }

    private fun clearContent() {
        gear.clear()
        sidebar?.clear()
        statHud.clear()
    }

    private fun releaseElements() {
        HudKeys.reset()
        FreeLayers.clear()
        ModHud.clear()
        TwitchFrame.clear()
        SpotifyHud.clear()
        TabWidgets.clear()
        gear.release()
        sidebar = null
        statHud.release()
    }

    /** Runs once per tick and after a change in the editor. A new level clears the content of the old one. */
    private fun tick(mc: Minecraft) {
        val idle = !statHud.on && sidebar == null && gear.empty && TabWidgets.elements.isEmpty() && CustomTexts.elements.isEmpty()
        if (!inSession && idle) return
        val skyBlock = VanillaHud.inSkyBlock()
        if (!skyBlock && inSession) endSession()
        if (idle) return
        val current = if (skyBlock) mc.level else null
        val boardLevel = if (skyBlock || sidebar?.outsideSkyBlock == true) mc.level else null
        if (level !== current) {
            TabWidgets.reset()
            gear.clearLevel()
            if (current == null) {
                BankTracker.reset()
                gear[Gear.EQUIPMENT]?.clear()
                gear[Gear.PET]?.clear()
                statHud.clear()
            }
            if (boardLevel == null) sidebar?.clear()
            level = current
        }
        val editing = currentEditor != null
        board?.offstage = boardLevel == null
        stage(stats, current == null)
        stage(gear.elements, current == null)
        stage(TabWidgets.elements, current == null)
        if (current != null) {
            followAccount(mc)
            TabSections.read()[Section.PROFILE]?.firstOrNull()?.let { SkyBlockProfile.tab(it.substringAfter(':')) }
            followBank()
            if (sidebar != null) BoardStore.tick(mc)
        }
        if (boardLevel != null || editing) sidebar?.refresh(boardLevel, editing) else sidebar?.clear()
        if (current != null) {
            if (BankTracker.onTick(mc)) bankChanged()
            statHud.follow(AreaRules.current == Area.RIFT, mc.player)
            statHud.watch(mc.gui.hud.guiTicks)
        }
        if (current != null || editing) {
            staged = current == null
            statHud.refresh(mc.gui.hud.guiTicks, editing)
            gear.refresh(mc)
            TabWidgets.refresh(editing)
        } else if (staged) {
            staged = false
            statHud.clear()
            gear.clear()
            TabWidgets.reset()
        }
    }

    private fun stage(elements: List<WeaveUIElement>, away: Boolean) {
        for (i in elements.indices) elements[i].offstage = away
    }

    private fun bankChanged() {
        sidebar?.dirty = true
        TabWidgets.dirty = true
    }

    /** Called by the mixin for every action bar message of the server, before another mod can change or remove it. */
    @JvmStatic
    fun receive(message: Component) {
        HudDebug.actionBar(message)
        if (!Tapestry.enabled || !VanillaHud.inSkyBlock()) return
        inSession = true
        if (pet != null) PetFeed.actionBar(message)
        if (!statHud.on) return statHud.observe(message)
        followLevel()
        val mc = Minecraft.getInstance()
        statHud.receive(message, mc.gui.hud.guiTicks, currentEditor != null)
    }

    /** Called by the mixin for every text that reaches the action bar. Null means the action bar was emptied. */
    @JvmStatic
    fun show(message: Component?) {
        if (!Tapestry.enabled || !VanillaHud.inSkyBlock()) return
        inSession = true
        if (!statHud.on) return statHud.observe(message)
        if (message != null) followLevel()
        val mc = Minecraft.getInstance()
        statHud.show(message, mc.gui.hud.guiTicks, currentEditor != null)
    }

    /** The first message of a new level can come before its first tick. */
    private fun followLevel() {
        val mc = Minecraft.getInstance()
        if (level !== mc.level) {
            val fresh = level == null
            TabWidgets.reset()
            gear.clearLevel()
            if (fresh) statHud.clear()
            level = mc.level
        }
    }

    /** What the action bar still draws once the stats have their own elements. Runs per frame and only compares objects. */
    @JvmStatic
    fun remainingText(original: Component?): Component? {
        if (!statHud.on || level == null || level !== Minecraft.getInstance().level || !VanillaHud.inSkyBlock()) return original
        return statHud.filter(original)
    }

    @JvmStatic
    fun invalidateTab() {
        AreaRules.invalidateTab()
        TabSections.invalidate()
        TabEffects.invalidate()
        PetFeed.invalidateTab()
        TabList.invalidate()
        TabWidgets.dirty = true
        sidebar?.invalidateTab()
    }

    /** Called by the mixin for every click on a slot of a menu, before the server knows of it. */
    @JvmStatic
    fun click(slot: Int, button: Int) {
        if (pet != null && Tapestry.enabled && VanillaHud.inSkyBlock()) PetFeed.click(slot, button)
    }

    @JvmStatic
    fun invalidateSidebar() {
        LiveValues.invalidateSidebar()
        sidebar?.dirty = true
    }

    internal fun endPreview() {
        if (level != null) TabWidgets.refresh(false)
        val mc = Minecraft.getInstance()
        sidebar?.refresh(if (sidebarActive) mc.level else null, false)
        statHud.refresh(mc.gui.hud.guiTicks, false)
    }

    /** Returns true when the vanilla scoreboard must not draw. That is also the case while a display option hides the custom one. */
    internal fun drawSidebar(ctx: GuiGraphicsExtractor): Boolean {
        val active = sidebar ?: return false
        if (!active.replacing) return false
        val mc = Minecraft.getInstance()
        if (mc.level == null) return false
        active.draw(ctx, mc)
        return replacingSidebar
    }

    internal fun layered() = gear.elements.layered() || stats.layered() || TabWidgets.elements.layered()

    internal fun drawStats(ctx: GuiGraphicsExtractor) {
        if (!statHud.on && gear.empty && TabWidgets.elements.isEmpty()) return
        val mc = Minecraft.getInstance()
        if (!staged && (level == null || level !== mc.level || !VanillaHud.inSkyBlock())) return
        val context = HudContext.of(mc.gui.screen())
        val width = mc.window.guiScaledWidth
        val height = mc.window.guiScaledHeight
        gear.elements.draw(ctx, context, width, height)
        TabWidgets.elements.draw(ctx, context, width, height)
        stats.draw(ctx, context, width, height)
    }
}
