package net.sbo.tapestry.skyblock.tablist

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.currentEditor
import net.sbo.tapestry.skyblock.area.AreaRules
import net.sbo.tapestry.skyblock.tablist.content.TabSource
import net.sbo.tapestry.skyblock.tablist.view.TabFit
import net.sbo.tapestry.skyblock.tablist.view.TabOverlay
import net.sbo.tapestry.skyblock.tablist.view.TabView
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.vanilla.DocumentLayer
import net.sbo.tapestry.vanilla.VanillaHud

/**
 * The custom tab list. People and every info widget become own cards in columns.
 * [TabSource] reads the entries, [TabView] builds the document, [TabFit] shrinks it and [TabOverlay] draws what the document cannot.
 *
 * Closed it costs one key check per frame. Open it reads the entries at most once per tick after a packet and once per second,
 * because other mods can change names without one.
 * The editor shows it only while it is selected or with Draw all, so it never covers the other elements.
 */
internal object TabList : DocumentLayer() {
    const val WIDGETS = TabListStyle.WIDGETS
    private const val RECHECK_TICKS = 20
    override val parts = TabListStyle.parts

    var open = false
        private set

    /** [open] alone may be old, because a hidden list or one of another area is not asked for its key anymore. */
    val showing get() = open && enabled && VanillaHud.inSkyBlock() && !VanillaHud.playerList.hidden &&
        !AreaRules.hides(VanillaHud.playerList.id)

    override val layer get() = VanillaHud.playerList
    private val source = TabSource()
    private val overlay = TabOverlay()
    private val view = TabView(look, source, overlay)
    private val fit = TabFit()
    private var keyDown = false
    private var shown = false
    private var checkedAt = Int.MIN_VALUE

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customTabList = on)

    override fun switched(settings: EditorSettings) = settings.customTabList

    override fun restyle(settings: EditorSettings): Boolean {
        val restyled = super.restyle(settings)
        return view.arrange(settings.tabOrder, settings.hiddenTabWidgets) || restyled
    }

    override fun release() {
        super.release()
        overlay.release()
        fit.reset()
        open = false
        keyDown = false
        source.release()
    }

    fun invalidate() {
        source.dirty = true
    }

    val people get() = TabListStyle.people

    fun part(key: String) = TabListStyle.part(key)

    fun keyOf(part: String) = TabListStyle.keyOf(part)

    fun isWidget(part: String) = TabListStyle.isWidget(part)

    fun widgetPart(key: String?, all: Map<String, String>) = TabListStyle.widgetPart(key, all) { serverColor(key, it) }

    /** The style part behind the [name] it is stored under. */
    fun partOf(name: String, all: Map<String, String>) = widgetPart(TabListStyle.keyOf(name), all)

    fun serverColor(key: String?, prop: StyleProp): String {
        ensureRead()
        return source.serverColor(key, prop)
    }

    fun rows(settings: EditorSettings): List<String> {
        ensureRead()
        return source.keys(settings)
    }

    private fun ensureRead() {
        if (!source.empty) return
        ServerPalette.reload()
        if (source.read(Minecraft.getInstance(), true)) built = false
    }

    private fun previewed(editor: HudEditorScreen) =
        editor.selected === VanillaHud.playerList || editor.settings.showInactive && editor.settings.drawInactive

    /** With the Keep open option every press switches the list on or off. */
    private fun pressed(mc: Minecraft): Boolean {
        val down = mc.options.keyPlayerList.isDown
        if (look.value(Looks.DISPLAY, StyleProp.TAB_KEEP) != "true") open = down
        else if (down && !keyDown) open = !open
        keyDown = down
        return open
    }

    /** Runs once per frame. The pose already has the place and the scale of the player list layer. */
    override fun render(ctx: GuiGraphicsExtractor) {
        val mc = Minecraft.getInstance()
        val editor = currentEditor
        val show = if (editor != null) previewed(editor) else pressed(mc)
        mc.gui.hud.tabList.setVisible(show && editor == null)
        if (!show) {
            shown = false
            return
        }
        if (!shown) {
            shown = true
            if (ServerPalette.reload()) source.dirty = true
        }
        if (look.advance()) built = false
        val tick = mc.gui.hud.guiTicks
        if (!built || tick != checkedAt && (source.dirty || tick - checkedAt !in 0 until RECHECK_TICKS)) {
            checkedAt = tick
            if (source.read(mc, editor != null)) built = false
        }
        val document = document()
        if (!built) {
            built = true
            overlay.clear()
            document.render { with(view) { list(mc.user.name) } }
            fit.reset()
        }
        val scale = layer.scale
        val shrink = fit.measure(document, ctx, scale)
        if (document.width <= 0f || document.height <= 0f) return
        ctx.nextStratum()
        val width = fit.width * shrink
        val height = fit.height * shrink
        var left = (ctx.guiWidth() / 2f - width / 2f).toInt().toFloat()
        var top = TabFit.TOP
        if (editor == null) {
            left += inside(layer.screenX(left), width * scale, ctx.guiWidth()) / scale
            top += inside(layer.screenY(top), height * scale, ctx.guiHeight()) / scale
        }
        VanillaHud.cover(ctx, left, top, width, height)
        val pose = ctx.pose()
        pose.pushMatrix()
        pose.translate(left, top)
        try {
            effects.around(ctx, 0f, 0f, document, shrink) {
                pose.pushMatrix()
                pose.scale(1f / scale, 1f / scale)
                document.draw(ctx, 0f, 0f, shrink * scale)
                pose.popMatrix()
            }
            overlay.draw(ctx, mc, scale, shrink)
        } finally {
            pose.popMatrix()
        }
    }

    private fun inside(start: Float, size: Float, screen: Int) = start.coerceAtMost(screen - size).coerceAtLeast(0f) - start
}
