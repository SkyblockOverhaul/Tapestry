package net.sbo.tapestry.api

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.sbo.tapestry.command.TapestryCommand
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.data.AccountLayout
import net.sbo.tapestry.data.LayoutStore
import net.sbo.tapestry.data.MasterToggle
import net.sbo.tapestry.data.ProfileIndex
import net.sbo.tapestry.data.SavedProfile
import net.sbo.tapestry.data.StandaloneSwitch
import net.sbo.tapestry.editor.BrokenScreen
import net.sbo.tapestry.editor.EnableScreen
import net.sbo.tapestry.textures.FontLibrary
import net.sbo.tapestry.textures.TextureLibrary

/**
 * The host supplies migration data only on first use. Gameplay reads one cached flag per HUD pass.
 * Tapestry runs standalone or bundled. Without a host it owns its master switch and starts on join once the user turned it on.
 * A host mod calls [attach] during client initialization. Then the host owns the master switch and calls [init].
 */
object Tapestry {
    private var installed = false

    /**
     * Install once during client initialization before Fabric closes the HUD registry. Later calls do nothing.
     * SkyBlock is detected automatically, see [SkyBlockCheck].
     */
    fun install() {
        if (installed) return
        installed = true
        SkyBlockCheck.install()
        VanillaHud.install(SkyBlockCheck::current)
        SkyBlockHud.install()
        ClientTickEvents.END_CLIENT_TICK.register(::checkIsland)
        TapestryCommand.register()
        TextureLibrary.install()
        TextureLibrary.onChange { (Minecraft.getInstance().gui.screen() as? HudEditorScreen)?.refreshMenu() }
        FontLibrary.install()
        FontLibrary.onChange { (Minecraft.getInstance().gui.screen() as? HudEditorScreen)?.refreshMenu() }
        ClientPlayConnectionEvents.JOIN.register { _, _, mc ->
            if (host == null) init(mc.user.profileId.toString().replace("-", ""), StandaloneSwitch.enabled)
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> openWhenReady = false }
        ClientLifecycleEvents.CLIENT_STOPPING.register { if (host == null) close() }
    }

    /** Hand the master switch, migration and overlays to a host mod. Call it during client initialization. */
    fun attach(integration: TapestryHost) {
        install()
        host = integration
    }

    internal var host: TapestryHost? = null
        private set
    internal val sourceLabel get() = host?.sourceLabel

    @JvmStatic
    fun recordBounds(bounds: ScreenRectangle) {
        VanillaHud.measuring?.include(bounds)
    }

    private var opened = false
    private var account = ""
    private var active: AccountLayout? = null
    private val sources = linkedMapOf<String, HudSource>()
    val enabled: Boolean get() = MasterToggle.enabled

    /** True when the user turned Tapestry on. The layout may still be loading. */
    val wanted: Boolean get() = host?.enabled ?: StandaloneSwitch.enabled
    private var openWhenReady = false

    /** True when the layout file could not be read. Tapestry stays inactive until the next start. */
    internal var broken = false
        private set

    /** Puts the layout backup back and loads it. The editor opens once it is ready. [done] gets false when nothing was restored. */
    internal fun restoreBackup(done: (Boolean) -> Unit) {
        LayoutStore.restore { restored ->
            if (restored) {
                openWhenReady = true
                init(account, wanted)
            }
            done(restored)
        }
    }

    /** Why the host cannot turn Tapestry on right now, or null. */
    internal val blocked: String? get() = host?.blockedReason
    val editor: EditorSettings? get() = active?.editor
    val registered: Collection<HudSource> get() = sources.values

    fun init(accountId: String, enabled: Boolean = wanted) {
        if (this.enabled) {
            VanillaHud.save()
            SkyBlockHud.save()
        }
        MasterToggle.reset()
        SkyBlockHud.clear()
        VanillaHud.clear()
        sources.clear()
        active = null
        previousIsland = null
        account = accountId
        broken = false
        if (!enabled) return
        opened = true
        val generation = MasterToggle.generation
        LayoutStore.load(accountId, { if (generation == MasterToggle.generation) broken = true }) { saved ->
            if (generation != MasterToggle.generation) return@load
            val activate = {
                if (generation == MasterToggle.generation) {
                    active = saved ?: run {
                        val (editor, elements) = host?.migrate() ?: EditorSettings(sbo = false, vanilla = true) to emptyMap()
                        AccountLayout(editor.copy(simple = true), elements).also { LayoutStore.save(accountId, it) }
                    }
                    MasterToggle.activate()
                    VanillaHud.activate()
                    val prefs = checkNotNull(editor)
                    SkyBlockHud.configure(prefs)
                    host?.activate()
                    if (openWhenReady) {
                        openWhenReady = false
                        val current = Minecraft.getInstance().gui.screen()
                        if (current == null || current is EnableScreen || current is BrokenScreen) openEditor()
                    }
                }
                Unit
            }
            host?.whenReady(activate) ?: activate()
        }
    }

    /**
     * Turn Tapestry on or off. When no host overrides [TapestryHost.switchTo], Tapestry stores the choice itself.
     * With [open] the editor opens as soon as the layout is ready.
     */
    fun switch(on: Boolean, open: Boolean = false) {
        openWhenReady = on && open
        val integration = host
        if (integration != null && integration.switchTo(on)) return
        StandaloneSwitch.set(on)
        integration?.onSwitch(on)
        init(account, on)
    }

    /** The layout as it stands, with everything the open editor moved so far. */
    internal fun snapshot(): SavedProfile {
        VanillaHud.save()
        SkyBlockHud.save()
        host?.flush()
        val layout = checkNotNull(active)
        return SavedProfile(layout.editor, layout.elements)
    }

    private var previousIsland: String? = null
    internal val profiles get() = active?.index ?: ProfileIndex()

    private fun checkIsland(mc: Minecraft) {
        val current = active ?: return
        val state = current.profiles ?: return
        if (state.islands.isEmpty() || mc.level == null || mc.gui.screen() is HudEditorScreen) return
        val mode = HypixelLocation.island ?: return
        if (mode == previousIsland) return
        previousIsland = mode
        val name = state.islands[mode] ?: state.fallback
        if (name != state.current) switchProfile(name, automatic = true)
    }

    internal fun bindIsland(mode: String, name: String?) {
        val current = active ?: return
        val state = current.index
        val bindings = if (name == null) state.islands - mode else state.islands + (mode to name)
        val next = current.copy(profiles = state.copy(islands = bindings))
        previousIsland = mode
        active = next
        LayoutStore.save(account, next)
    }

    /** Flush the open editor before changing its sources. Never switch profiles during a drag or a pending load. */
    internal fun switchProfile(name: String, create: Boolean = false, automatic: Boolean = false, imported: SavedProfile? = null): Boolean {
        val current = active ?: return false
        if (!ProfileIndex.valid(name) || name == current.index.current || create == name in current.index.others) return false
        val screen = Minecraft.getInstance().gui.screen() as? HudEditorScreen
        if (screen?.draggingElement == true) return false
        val preferences = screen?.preferencesOpen == true
        screen?.onClose()
        VanillaHud.save()
        SkyBlockHud.save()
        val snapshot = active ?: return false
        val selected = snapshot.switch(name, create, automatic)
        val next = if (imported == null) selected else selected.copy(editor = imported.editor, elements = imported.elements)
        SkyBlockHud.reload()
        VanillaHud.clear()
        sources.clear()
        active = next
        previousIsland = HypixelLocation.island
        VanillaHud.activate()
        SkyBlockHud.configure(next.editor)
        host?.activate()
        LayoutStore.save(account, next)
        if (screen != null) openEditor(preferences)
        return true
    }

    internal fun renameProfile(name: String, to: String) = updateProfiles { it.rename(name, to) }

    /** Deletes an inactive profile. The active one stays, so there is always a layout. */
    internal fun deleteProfile(name: String) = updateProfiles { it.remove(name) }

    private fun updateProfiles(change: (ProfileIndex) -> ProfileIndex) {
        val current = active ?: return
        val next = current.copy(profiles = change(current.index))
        active = next
        LayoutStore.save(account, next)
    }

    /** With [preferences] the settings window opens on top, so a profile switch from there keeps it open. */
    internal fun openEditor(preferences: Boolean = false) {
        val settings = editor ?: return
        val mc = Minecraft.getInstance()
        mc.gui.setScreen(host?.createEditor() ?: HudEditorScreen(settings))
        if (preferences) (mc.gui.screen() as? HudEditorScreen)?.openPreferences()
    }

    /** Apply an integration change through the open editor when present so its next save keeps it. */
    fun updateSettings(update: (EditorSettings) -> EditorSettings) {
        val prefs = editor ?: return
        val screen = Minecraft.getInstance().gui.screen() as? HudEditorScreen
        if (screen != null) screen.configure(update(screen.settings)) else save(settings = update(prefs))
    }

    /** Drain queued writes only at client shutdown. */
    fun close() {
        TextureLibrary.close()
        FontLibrary.close()
        if (this.enabled) {
            VanillaHud.save()
            SkyBlockHud.save()
        }
        MasterToggle.reset()
        SkyBlockHud.clear()
        sources.clear()
        active = null
        if (opened) LayoutStore.close()
    }

    fun register(source: HudSource) {
        check(enabled && sources.putIfAbsent(source.id, source) == null)
    }

    internal fun unregister(source: HudSource) {
        sources.remove(source.id, source)
    }

    fun layout(id: String): HudLayout? = active?.elements?.get(id)

    /** Snapshot only after a completed edit. The worker never sees mutable host data. */
    fun save(changes: Map<String, HudLayout> = emptyMap(), settings: EditorSettings = checkNotNull(editor)) {
        val current = active ?: return
        val elements = current.elements + changes
        val removed = if (current.editor.frames == settings.frames) emptyList() else current.editor.frames - settings.frames.toSet()
        val next = current.copy(editor = settings, elements = if (removed.isEmpty()) elements else elements - removed.toSet())
        active = next
        LayoutStore.save(account, next)
        if (current.editor != settings) SkyBlockHud.configure(settings)
    }
}
