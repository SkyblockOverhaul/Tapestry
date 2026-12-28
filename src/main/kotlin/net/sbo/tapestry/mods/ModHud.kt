package net.sbo.tapestry.mods

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.plugin.TapestryElement
import net.sbo.tapestry.api.plugin.TapestryHud
import net.sbo.tapestry.api.plugin.TapestryPlugin
import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.element.HudOrder
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.vanilla.hudElement

/**
 * The elements other mods registered through [TapestryPlugin]. A game without such mods pays one check per frame.
 * Elements exist only while Tapestry is on. The specs stay for the whole session.
 */
internal object ModHud {
    private const val ENTRYPOINT = "tapestry"
    private const val START = 10f
    private val specs = LinkedHashMap<String, ModSpec>()

    /** Added since the last frame. They wait for it because the mod still describes them after [TapestryHud.element] returned. */
    private val waiting = ArrayList<ModSpec>()

    val elements = ArrayList<ModTarget>()

    var mods: List<ModSource> = emptyList()
        private set
    private var styles: Map<String, ElementStyle> = emptyMap()
    private var active = false

    /** Call it once during client initialization. The plugins are asked once every mod started. */
    fun install() {
        HudElementRegistry.addLast(Identifier.parse("tapestry:mods"), hudElement { ctx, _ ->
            if (!HudOrder.drawn) {
                draw(ctx)
                dropBroken()
            }
        })
        ClientLifecycleEvents.CLIENT_STARTED.register { load() }
    }

    /** A plugin that fails is logged and does not stop the others. */
    private fun load() {
        for (container in FabricLoader.getInstance().getEntrypointContainers(ENTRYPOINT, TapestryPlugin::class.java)) {
            val meta = container.provider.metadata
            try {
                container.entrypoint.register(Registry(ModSource(meta.id, meta.name)))
            } catch (error: Exception) {
                logger.error("The Tapestry plugin of {} failed", meta.name, error)
            } catch (error: LinkageError) {
                logger.error("The Tapestry plugin of {} does not fit this version", meta.name, error)
            }
        }
    }

    private class Registry(private val mod: ModSource) : TapestryHud {
        override val active get() = Tapestry.enabled

        override fun element(id: String, name: String): TapestryElement {
            val spec = ModSpec(mod, id, name)
            drop(spec.id)
            specs[spec.id] = spec
            waiting += spec
            return spec
        }

        override fun remove(id: String) = drop(mod.id + ":" + id)
        override fun openEditor() = Tapestry.show()
    }

    private fun drop(id: String) {
        val spec = specs.remove(id) ?: return
        waiting.remove(spec)
        elements.firstOrNull { it.spec === spec }?.let(::release)
    }

    private fun release(element: ModTarget) {
        elements.remove(element)
        Tapestry.unregister(element)
        if (element is DrawnElement) {
            element.release()
            element.spec.managed(false)
        }
        mods = elements.map { it.spec.mod }.distinct()
    }

    /**
     * Creates every element. With [restore] linked elements move to where the layout has them, for a profile switch. On a normal start the
     * mod knows its places best.
     */
    fun activate(restore: Boolean) {
        active = true
        waiting.clear()
        for (spec in specs.values.toList()) if (specs[spec.id] === spec) add(spec, restore)
    }

    private fun add(spec: ModSpec, restore: Boolean) {
        if (spec.broken) return
        spec.problem()?.let { return spec.reject(it) }
        elements += if (spec.linked) link(spec, restore) else place(spec)
        mods = elements.map { it.spec.mod }.distinct()
        if (!spec.linked) spec.managed(true)
    }

    private fun link(spec: ModSpec, restore: Boolean): LinkedElement {
        val element = LinkedElement(spec)
        if (restore) Tapestry.layout(spec.id)?.let(element::restore)
        Tapestry.register(element)
        return element
    }

    private fun place(spec: ModSpec): DrawnElement {
        val start = if (spec.hasStart) spec.place() else HudLayout(offsetX = START, offsetY = START)
        val element = DrawnElement(spec, start)
        element.load()
        element.restyle(styles[spec.id].orEmpty())
        return element
    }

    fun configure(styles: Map<String, ElementStyle>) {
        this.styles = styles
        for (element in elements) if (element is DrawnElement) element.restyle(styles[element.id].orEmpty())
    }

    /**
     * Stores every changed place.
     * The places of linked elements belong to their mods, so this compares them with the layout instead of waiting for an edit.
     */
    fun save() {
        val changes = LinkedHashMap<String, HudLayout>()
        for (element in elements.toList()) when (element) {
            is DrawnElement -> if (element.dirty) {
                changes[element.id] = element.snapshot()
                element.saved()
            }
            is LinkedElement -> {
                val now = element.snapshot()
                if (!element.spec.broken && now != Tapestry.layout(element.id)) changes[element.id] = now
            }
        }
        if (changes.isNotEmpty()) Tapestry.save(changes)
    }

    /** Takes every element off the HUD without saving. The specs stay for the next [activate]. */
    fun clear() {
        active = false
        for (element in elements.toList()) release(element)
        styles = emptyMap()
    }

    /** A mod can add and remove elements while its own one draws, so the size counts new in every step. */
    fun draw(ctx: GuiGraphicsExtractor) {
        if (!active) return
        if (waiting.isNotEmpty()) {
            val added = waiting.toList()
            waiting.clear()
            for (spec in added) add(spec, restore = false)
        }
        var i = 0
        while (i < elements.size) (elements[i++] as? DrawnElement)?.let { HudOrder.show(ctx, it) }
    }

    fun frame(ctx: GuiGraphicsExtractor, element: DrawnElement) {
        val mc = Minecraft.getInstance()
        val screen = mc.gui.screen()
        element.frame(ctx, HudContext.of(screen), mc.window.guiScaledWidth, mc.window.guiScaledHeight, screen as? HudEditorScreen)
    }

    /** Takes elements off the HUD whose mod failed. Runs once per frame after drawing. */
    fun dropBroken() {
        var i = 0
        while (i < elements.size) if (elements[i].spec.broken) release(elements[i]) else i++
    }
}
