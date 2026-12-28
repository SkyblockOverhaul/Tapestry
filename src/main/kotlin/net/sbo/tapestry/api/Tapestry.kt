package net.sbo.tapestry.api

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.hud.HudSource
import net.sbo.tapestry.command.TapestryCommand
import net.sbo.tapestry.data.AccountLayout
import net.sbo.tapestry.data.LayoutStore
import net.sbo.tapestry.data.MasterToggle
import net.sbo.tapestry.data.ProfileIndex
import net.sbo.tapestry.data.SavedProfile
import net.sbo.tapestry.data.StandaloneSwitch
import net.sbo.tapestry.data.fitted
import net.sbo.tapestry.editor.screens.BrokenScreen
import net.sbo.tapestry.editor.screens.EnableScreen
import net.sbo.tapestry.editor.screens.NoticeScreen
import net.sbo.tapestry.library.FontLibrary
import net.sbo.tapestry.library.TextureLibrary
import net.sbo.tapestry.mods.ModHud
import net.sbo.tapestry.skyblock.HypixelLocation
import net.sbo.tapestry.skyblock.SkyBlockCheck
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.area.AreaRules
import net.sbo.tapestry.sound.SoundHandler
import net.sbo.tapestry.spotify.SpotifyHud
import net.sbo.tapestry.twitch.TwitchChat
import net.sbo.tapestry.vanilla.VanillaHud
import org.joml.Matrix3x2fc

/**
 * The entry point of Tapestry for the mod itself and for a host mod. It holds the active layout of the account and turns everything on and
 * off.
 *
 * Without a host Tapestry owns its master switch and starts on join once the user turned it on. A host mod calls [attach] during client
 * initialization. Then the host owns the master switch and calls [init].
 *
 * ```kotlin
 * Tapestry.attach(MyHost)
 * Tapestry.init(uuid)
 * ```
 *
 * Everything here belongs to the client thread. Mods that only want to show elements use a [net.sbo.tapestry.api.plugin.TapestryPlugin].
 */
object Tapestry {
    private const val LOADING = "Tapestry is still loading."
    private var installed = false

    internal var host: TapestryHost? = null
        private set
    internal val sourceLabel get() = host?.sourceLabel
    private var opened = false
    private var account = ""

    /** True until the first join and after every disconnect. A proxy like the one of Hypixel sends a new login for every island without one. */
    private var left = true
    private var active: AccountLayout? = null
    private val sources = linkedMapOf<String, HudSource>()
    private var openWhenReady = false
    private var previousIsland: String? = null

    /** Call it once during client initialization, before Fabric closes the HUD registry. Later calls do nothing. */
    fun install() {
        if (installed) return
        installed = true
        SkyBlockCheck.install()
        VanillaHud.install(SkyBlockCheck::current)
        SkyBlockHud.install()
        TwitchChat.install()
        SpotifyHud.install()
        ClientTickEvents.END_CLIENT_TICK.register(::checkIsland)
        TapestryCommand.register()
        TextureLibrary.install()
        FontLibrary.install()
        SoundHandler.init()
        val refresh = { (Minecraft.getInstance().gui.screen() as? HudEditorScreen)?.refreshMenu() ?: Unit }
        TextureLibrary.onChange(refresh)
        FontLibrary.onChange(refresh)
        ClientPlayConnectionEvents.JOIN.register { _, _, mc ->
            if (host == null) joined(LayoutStore.accountOf(mc))
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            left = true
            openWhenReady = false
        }
        ClientLifecycleEvents.CLIENT_STOPPING.register { if (host == null) close() }
    }

    private fun joined(own: String) {
        val stays = !left && enabled && account == own
        left = false
        if (!stays) init(own, StandaloneSwitch.enabled)
    }

    /**
     * Hands the master switch, migration and overlays to a host mod. Call it during client initialization, it also installs Tapestry.
     * There is only one host, a second call replaces the first.
     */
    fun attach(integration: TapestryHost) {
        install()
        host = integration
    }

    /** The mixins report every rectangle Minecraft draws, so a vanilla layer knows its box. Outside of a measured layer it checks one field. */
    @JvmStatic
    fun recordBounds(bounds: ScreenRectangle) {
        VanillaHud.measuring?.include(bounds)
    }

    /** Like [recordBounds] before Minecraft rounds to whole GUI pixels. [rect] is in the coordinates of [pose]. */
    @JvmStatic
    fun recordExact(rect: ScreenRectangle, pose: Matrix3x2fc) {
        VanillaHud.measuring?.exact(rect, pose)
    }

    val enabled: Boolean get() = MasterToggle.enabled
    val wanted: Boolean get() = host?.enabled ?: StandaloneSwitch.enabled

    internal var broken = false
        private set

    /** Puts the layout backup back and loads it, then the editor opens. [done] gets false when nothing was restored. */
    internal fun restoreBackup(done: (Boolean) -> Unit) {
        LayoutStore.restore { restored ->
            if (restored) {
                openWhenReady = true
                init(account, wanted)
            }
            done(restored)
        }
    }

    internal val blocked: String? get() = host?.blockedReason

    /** The settings of the active profile, or null until the layout is loaded. An open editor can be ahead of them. */
    val editor: EditorSettings? get() = active?.editor

    val registered: Collection<HudSource> get() = sources.values

    /**
     * Loads the layout of an account on another thread and turns Tapestry on when it is ready. What was active before is saved first.
     * A host calls it when the account is known and after its master switch changed.
     *
     * @param accountId The UUID of the player without dashes.
     * @param enabled False only turns everything off.
     */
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
        LayoutStore.load(accountId, {
            if (generation == MasterToggle.generation) {
                broken = true
                openWhenReady = false
                val gui = Minecraft.getInstance().gui
                if (gui.screen() is EnableScreen) gui.setScreen(BrokenScreen())
            }
        }) { saved ->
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
                    ModHud.activate(restore = false)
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
     * Turns Tapestry on or off. When no host overrides [TapestryHost.switchTo], Tapestry stores the choice itself.
     *
     * @param open Opens the editor as soon as the layout is ready. It only counts together with [on].
     */
    fun switch(on: Boolean, open: Boolean = false) {
        openWhenReady = on && open
        val integration = host
        if (integration != null && integration.switchTo(on)) return
        StandaloneSwitch.set(on)
        integration?.onSwitch(on)
        init(account, on)
    }

    internal fun snapshot(): SavedProfile {
        VanillaHud.save()
        SkyBlockHud.save()
        host?.flush()
        val layout = checkNotNull(active)
        return SavedProfile(layout.editor, layout.elements)
    }

    internal val profiles get() = active?.index ?: ProfileIndex()

    /** Loads the profile bound to the island the player is on. Runs every tick and stops at once when no island has a profile. */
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

    /** [mode] is the name of the island in the Hypixel location packet. A null [name] removes the binding. */
    internal fun bindIsland(mode: String, name: String?) {
        val current = active ?: return
        val state = current.index
        val bindings = if (name == null) state.islands - mode else state.islands + (mode to name)
        val next = current.copy(profiles = state.copy(islands = bindings))
        previousIsland = mode
        active = next
        LayoutStore.save(account, next)
    }

    /**
     * Loads another profile. An open editor closes first and opens again with the new layout.
     *
     * @param create True makes a new profile from the current layout or from [imported].
     * @param automatic True when an island asked for it. The profile the user chose last then stays the one for all other islands.
     * @return False when nothing changed, because the name does not fit, the profile is active already, an element is being dragged or no
     *   layout is loaded.
     */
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
        ModHud.activate(restore = true)
        host?.activate()
        LayoutStore.save(account, next)
        if (screen != null) openEditor(preferences)
        return true
    }

    internal fun renameProfile(name: String, to: String) = updateProfiles { it.rename(name, to) }

    /** [name] must not be the active profile, so there is always a layout. */
    internal fun deleteProfile(name: String) = updateProfiles { it.remove(name) }

    private fun updateProfiles(change: (ProfileIndex) -> ProfileIndex) {
        val current = active ?: return
        val next = current.copy(profiles = change(current.index))
        active = next
        LayoutStore.save(account, next)
    }

    internal fun show() {
        val gui = Minecraft.getInstance().gui
        val next = screen()
        if (next == null) gui.hud.chat.addClientSystemMessage(Component.literal(LOADING)) else gui.setScreen(next)
    }

    /** What Mod Menu opens. The editor needs a world, because every account and its layout only load on join. */
    internal fun menuScreen(parent: Screen?): Screen =
        if (Minecraft.getInstance().level == null) NoticeScreen("Join a world or server first. Then open the editor here or with /tapestry.", parent)
        else screen() ?: NoticeScreen(LOADING, parent)

    /** The editor or the window that says why it cannot open. Null while the layout still loads. */
    private fun screen(): Screen? = when {
        enabled && editor != null -> createEditor()
        wanted && broken -> BrokenScreen()
        wanted -> null
        else -> EnableScreen()
    }

    private fun createEditor() = editor?.let { host?.createEditor() ?: HudEditorScreen(it) }

    internal fun openEditor(preferences: Boolean = false) {
        val mc = Minecraft.getInstance()
        mc.gui.setScreen(createEditor() ?: return)
        if (preferences) (mc.gui.screen() as? HudEditorScreen)?.openPreferences()
    }

    /** Changes the settings through the open editor when there is one, so its next save keeps them. Does nothing while no layout is loaded. */
    fun updateSettings(update: (EditorSettings) -> EditorSettings) {
        val prefs = editor ?: return
        val screen = Minecraft.getInstance().gui.screen() as? HudEditorScreen
        if (screen != null) screen.configure(update(screen.settings)) else save(settings = update(prefs))
    }

    /** Saves everything, turns Tapestry off and waits for the last write. Call it only at client shutdown. */
    fun close() {
        TextureLibrary.close()
        FontLibrary.close()
        if (enabled) {
            (Minecraft.getInstance().gui.screen() as? HudEditorScreen)?.flush()
            VanillaHud.save()
            SkyBlockHud.save()
        }
        MasterToggle.reset()
        SkyBlockHud.clear()
        sources.clear()
        active = null
        if (opened) LayoutStore.close()
    }

    /**
     * Adds an element, so its layout belongs to the active profile. The elements are gone when Tapestry turns off and when the profile changes.
     * A host registers its own again in [TapestryHost.activate].
     *
     * @throws IllegalStateException While Tapestry is off or when the id is taken.
     */
    fun register(source: HudSource) {
        check(enabled && sources.putIfAbsent(source.id, source) == null)
    }

    /** The stored layout stays, so the element returns to its place when it is registered again. */
    internal fun unregister(source: HudSource) {
        sources.remove(source.id, source)
    }

    fun layout(id: String): HudLayout? = active?.elements?.get(id)

    fun shows(id: String): Boolean = !enabled || !AreaRules.hides(id)

    /**
     * Stores the layout after a completed edit. The file is written on another thread. Without a loaded layout nothing happens.
     *
     * @param changes The new placements by element id. All others stay.
     * @param settings The new settings. When they differ from the active ones the HUD takes them over at once.
     */
    fun save(changes: Map<String, HudLayout> = emptyMap(), settings: EditorSettings = checkNotNull(editor)) {
        val current = active ?: return
        val elements = current.elements + changes.mapValues { it.value.fitted() }
        val removed = current.editor.frames - settings.frames.toSet() + (current.editor.texts - settings.texts.toSet())
        val next = current.copy(editor = settings, elements = if (removed.isEmpty()) elements else elements - removed.toSet())
        active = next
        LayoutStore.save(account, next)
        if (current.editor != settings) SkyBlockHud.configure(settings)
    }
}
