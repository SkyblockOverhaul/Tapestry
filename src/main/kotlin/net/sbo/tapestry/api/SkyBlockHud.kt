package net.sbo.tapestry.api

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.chat.Component
import net.sbo.tapestry.skyblock.ArmorHud
import net.sbo.tapestry.skyblock.CustomFrames
import net.sbo.tapestry.skyblock.EquipmentHud
import net.sbo.tapestry.skyblock.InventoryHud
import net.sbo.tapestry.skyblock.Looks
import net.sbo.tapestry.skyblock.SkyBlockElement
import net.sbo.tapestry.skyblock.TabWidgets
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.skyblock.scoreboard.BankTracker
import net.sbo.tapestry.skyblock.scoreboard.Sidebar
import net.sbo.tapestry.skyblock.scoreboard.TabSections
import net.sbo.tapestry.skyblock.statbars.ActionStats
import net.sbo.tapestry.skyblock.statbars.SessionPeaks
import net.sbo.tapestry.skyblock.statbars.Stat
import net.sbo.tapestry.skyblock.statbars.StatBars
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.chat.ChatLook
import net.sbo.tapestry.vanilla.chat.ChatSearch

/**
 * The action bar mixin hands over messages. The HUD wrapper only reads prepared content.
 * Everything here works only inside SkyBlock. Outside SkyBlock the editor shows the vanilla elements instead.
 */
object SkyBlockHud {
    private val peaks = SessionPeaks()
    private var observing: ActionStats? = null
    private var lastObserved: Component? = null
    private var inSession = false
    private var level: ClientLevel? = null
    private var bars: StatBars? = null
    private var sidebar: Sidebar? = null
    private var inventoryHud: InventoryHud? = null
    private var armorHud: ArmorHud? = null
    private var equipmentHud: EquipmentHud? = null
    internal val inventory get() = inventoryHud?.element
    internal val armor get() = armorHud?.element
    internal val equipment get() = equipmentHud?.element
    internal val replacingSidebar get() = sidebar?.replacing == true
    internal val sidebarActive get() = VanillaHud.inSkyBlock() || sidebar?.outsideSkyBlock == true
    internal val board get() = sidebar?.element
    private var formats: Map<String, String> = emptyMap()
    private var nameless: Set<String> = emptySet()
    private var styles: Map<String, ElementStyle> = emptyMap()
    internal val mergedOverflow get() = bars?.mergedOverflow
    internal val stats get() = bars?.elements.orEmpty()

    internal fun statFor(target: EditorTarget): Stat? {
        val elements = bars?.elements ?: return null
        for (i in Stat.entries.indices) if (elements[i] === target) return Stat.entries[i]
        return null
    }

    internal fun reading(target: EditorTarget) = statFor(target)?.let { bars?.reading(it) }

    internal fun install() {
        CustomFrames.install()
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> endSession() }
        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            if (!overlay && Tapestry.enabled && VanillaHud.inSkyBlock() && BankTracker.onChat(message.string)) {
                sidebar?.dirty = true
                TabWidgets.dirty = true
            }
        }
        ChatSearch.install()
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (screen !is ChatScreen) return@register
            ScreenMouseEvents.allowMouseClick(screen).register { _, click ->
                if (!Tapestry.enabled || click.button() != InputConstants.MOUSE_BUTTON_LEFT) return@register true
                sidebar?.handleClick(click.x, click.y, click.hasShiftDown()) != true
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            if (Tapestry.enabled) tick(mc)
            ChatLook.follow(mc)
        }
    }

    internal fun configure(settings: EditorSettings) {
        Tapestry.host?.onStyles(settings.styles)
        VanillaHud.configure(settings)
        CustomFrames.configure(settings)
        TabWidgets.configure(settings)
        formats = settings.statFormats
        nameless = settings.hiddenStatNames
        styles = settings.styles
        val currentInventory = inventoryHud
        if (settings.inventoryHud) {
            val current = currentInventory ?: InventoryHud().also {
                inventoryHud = it
                it.element.load()
            }
            current.configure(styles[current.element.id].orEmpty())
        } else if (currentInventory != null) {
            save()
            Tapestry.unregister(currentInventory.element)
            currentInventory.clear()
            inventoryHud = null
        }
        val currentArmor = armorHud
        if (settings.armorHud) {
            val current = currentArmor ?: ArmorHud().also {
                armorHud = it
                it.element.load()
            }
            current.configure(styles[current.element.id].orEmpty())
        } else if (currentArmor != null) {
            save()
            Tapestry.unregister(currentArmor.element)
            currentArmor.clear()
            armorHud = null
        }
        val currentEquipment = equipmentHud
        if (settings.equipmentHud) {
            val current = currentEquipment ?: EquipmentHud().also {
                equipmentHud = it
                it.element.load()
            }
            current.configure(styles[current.element.id].orEmpty())
        } else if (currentEquipment != null) {
            save()
            Tapestry.unregister(currentEquipment.element)
            currentEquipment.clear()
            equipmentHud = null
        }
        val currentSidebar = sidebar
        if (settings.customScoreboard) {
            val current = currentSidebar ?: Sidebar().also {
                sidebar = it
                it.element.load()
            }
            current.configure(settings)
        } else if (currentSidebar != null) {
            save()
            Tapestry.unregister(currentSidebar.element)
            currentSidebar.clear()
            sidebar = null
        }
        val currentBars = bars
        if (!settings.statBars && currentBars != null) {
            save()
            for (element in stats) Tapestry.unregister(element)
            currentBars.clear()
            bars = null
        } else if (settings.statBars && currentBars == null) {
            observing = null
            lastObserved = null
            val next = StatBars(peaks)
            bars = next
            for (element in next.elements) element.load()
        }
        bars?.combineMana = settings.combineMana
        val mc = Minecraft.getInstance()
        if (mc.gui.screen() is HudEditorScreen) tick(mc)
    }

    internal fun save() {
        CustomFrames.save()
        val changes = stats.filterTo(ArrayList()) { it.dirty }
        board?.takeIf { it.dirty }?.let { changes.add(it) }
        inventory?.takeIf { it.dirty }?.let { changes.add(it) }
        armor?.takeIf { it.dirty }?.let { changes.add(it) }
        equipment?.takeIf { it.dirty }?.let { changes.add(it) }
        TabWidgets.elements.filterTo(changes) { it.dirty }
        if (changes.isEmpty()) return
        Tapestry.save(changes.associate { it.id to it.snapshot() })
        changes.forEach { it.saved() }
    }

    private fun endSession() {
        inSession = false
        peaks.reset()
        observing = null
        lastObserved = null
        level = null
        TabWidgets.reset()
        BankTracker.reset()
        inventoryHud?.clear()
        armorHud?.clear()
        equipmentHud?.clear()
        sidebar?.clear()
        bars?.clear()
    }

    internal fun clear() {
        endSession()
        releaseElements()
    }

    /** Drops mounted elements for a profile switch without losing session caches like bank or equipment. */
    internal fun reload() {
        inventoryHud?.clear()
        armorHud?.clear()
        equipmentHud?.clear()
        sidebar?.clear()
        bars?.clear()
        releaseElements()
    }

    private fun releaseElements() {
        CustomFrames.clear()
        TabWidgets.clear()
        inventoryHud = null
        armorHud = null
        equipmentHud = null
        sidebar = null
        bars = null
        formats = emptyMap()
        nameless = emptySet()
        styles = emptyMap()
    }

    private fun tick(mc: Minecraft) {
        val idle = bars == null && sidebar == null && inventoryHud == null && armorHud == null && equipmentHud == null && TabWidgets.elements.isEmpty()
        if (!inSession && idle) return
        val skyBlock = VanillaHud.inSkyBlock()
        if (!skyBlock && inSession) endSession()
        if (idle) return
        val current = if (skyBlock) mc.level else null
        val boardLevel = if (skyBlock || sidebar?.outsideSkyBlock == true) mc.level else null
        if (level !== current) {
            TabWidgets.reset()
            inventoryHud?.clear()
            armorHud?.clear()
            if (current == null) {
                BankTracker.reset()
                equipmentHud?.clear()
                bars?.clear()
            }
            if (boardLevel == null) sidebar?.clear()
            level = current
        }
        val editing = mc.gui.screen() is HudEditorScreen
        if (boardLevel != null) sidebar?.refresh(boardLevel, editing) else sidebar?.clear()
        if (current != null) {
            if (BankTracker.onTick(mc)) {
                sidebar?.dirty = true
                TabWidgets.dirty = true
            }
            bars?.refresh(mc.gui.hud.guiTicks, editing, formats, nameless, styles)
            inventoryHud?.refresh(mc)
            armorHud?.refresh(mc)
            equipmentHud?.refresh(mc)
            TabWidgets.refresh(editing)
        }
    }

    @JvmStatic
    fun receive(message: Component?) {
        if (!Tapestry.enabled || !VanillaHud.inSkyBlock()) return
        inSession = true
        val active = bars
        if (active == null) {
            if (message != null && message != lastObserved) {
                val parser = observing ?: ActionStats(peaks).also { observing = it }
                parser.parse(message)
            }
            lastObserved = message
            return
        }
        if (message == null) {
            active.clear()
            return
        }
        val mc = Minecraft.getInstance()
        if (level !== mc.level) {
            val fresh = level == null
            TabWidgets.reset()
            inventoryHud?.clear()
            armorHud?.clear()
            if (fresh) bars?.clear()
            level = mc.level
        }
        active.receive(message, mc.gui.hud.guiTicks)
        active.refresh(mc.gui.hud.guiTicks, mc.gui.screen() is HudEditorScreen, formats, nameless, styles)
    }

    @JvmStatic
    fun remainingText(original: Component?): Component? {
        val active = bars ?: return original
        if (level == null || level !== Minecraft.getInstance().level || !VanillaHud.inSkyBlock()) return original
        return active.filter(original)
    }

    @JvmStatic
    fun invalidateTab() {
        TabSections.invalidate()
        TabList.invalidate()
        TabWidgets.dirty = true
        sidebar?.invalidateTab()
    }

    @JvmStatic
    fun invalidateSidebar() {
        sidebar?.dirty = true
    }

    internal fun endPreview() {
        if (level != null) TabWidgets.refresh(false)
        sidebar?.refresh(level, false)
        bars?.refresh(Minecraft.getInstance().gui.hud.guiTicks, false, formats, nameless, styles)
    }

    internal fun drawSidebar(ctx: GuiGraphicsExtractor): Boolean {
        val element = board ?: return false
        if (!replacingSidebar) return false
        return draw(ctx, element)
    }

    internal fun drawStats(ctx: GuiGraphicsExtractor) {
        if (bars != null || inventoryHud != null || armorHud != null || equipmentHud != null || TabWidgets.elements.isNotEmpty()) draw(ctx, null)
    }

    private fun draw(ctx: GuiGraphicsExtractor, single: SkyBlockElement?): Boolean {
        val mc = Minecraft.getInstance()
        val screen = mc.gui.screen()
        val allowed = if (single != null) mc.level != null && sidebarActive else level != null && level === mc.level && VanillaHud.inSkyBlock()
        if (!allowed) return false
        val context = when (screen) {
            is HudEditorScreen -> screen.context
            is ChatScreen -> HudContext.CHAT
            is InventoryScreen -> HudContext.INVENTORY
            else -> HudContext.GAME
        }
        val window = mc.window
        if (single != null) {
            if (screen !is HudEditorScreen) {
                val display = single.look.source[Looks.DISPLAY]
                if (display != null && (
                    screen is ChatScreen && display[StyleProp.HIDE_CHAT.key] == "true" ||
                        display[StyleProp.HIDE_TAB.key] == "true" && (mc.options.keyPlayerList.isDown || TabList.showing) ||
                        display[StyleProp.HIDE_DEBUG.key] == "true" && mc.debugOverlay.showDebugScreen()
                    )) return true
            }
            single.resolve(context, window.guiScaledWidth, window.guiScaledHeight)
            single.draw(ctx)
            return true
        }
        inventory?.let {
            it.resolve(context, window.guiScaledWidth, window.guiScaledHeight)
            it.draw(ctx)
        }
        armor?.let {
            it.resolve(context, window.guiScaledWidth, window.guiScaledHeight)
            it.draw(ctx)
        }
        equipment?.let {
            it.resolve(context, window.guiScaledWidth, window.guiScaledHeight)
            it.draw(ctx)
        }
        val widgets = TabWidgets.elements
        for (i in widgets.indices) {
            val widget = widgets[i]
            if (!widget.present || widget.hidden) continue
            widget.resolve(context, window.guiScaledWidth, window.guiScaledHeight)
            widget.draw(ctx)
        }
        val elements = bars?.visible ?: return false
        for (i in elements.indices) {
            val element = elements[i]
            element.resolve(context, window.guiScaledWidth, window.guiScaledHeight)
            element.draw(ctx)
        }
        return true
    }
}
