package net.sbo.tapestry.library.font

import com.google.gson.JsonObject
import com.mojang.blaze3d.font.GlyphProvider
import java.nio.file.Files
import java.util.function.Consumer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.font.glyphs.EffectGlyph
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.network.chat.FontDescription
import net.minecraft.util.FormattedCharSequence
import net.minecraft.util.Mth
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.data.LayoutStore
import net.sbo.tapestry.editor.currentEditor
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.library.BoldFile
import net.sbo.tapestry.library.FontLibrary
import net.sbo.tapestry.mixin.hud.CachedFontAccessor
import net.sbo.tapestry.mixin.hud.FontAccessor
import net.sbo.weaveui.fabric.font.FontManager
import net.sbo.weaveui.fabric.font.TextAim
import net.sbo.weaveui.fabric.font.VanillaFont
import org.joml.Matrix3x2fc

/** The default font follows this installation across accounts, servers and layout profiles. */
internal object GameFont {
    const val DEFAULT = "minecraft"
    const val INTER = "inter"
    private val file by lazy { TapestryFiles.config("game-font.json") }
    private var base: Consumer<GlyphProvider?>? = null
    private var originals = emptyList<GlyphProvider.Conditional>()
    private val extras = ArrayList<ModFont>()
    private var pending = false
    private var current: GameGlyphs? = null
    private var enabled = false

    @JvmStatic
    val replaced get() = current != null

    var choice = DEFAULT
        private set
    var includeMods = false
        private set
    var notice: String? = null
        private set

    fun install() {
        TapestryFiles.read(file) { saved ->
            choice = saved.get("font").asString
            includeMods = saved.get("includeMods")?.asBoolean == true
        }
        ClientLifecycleEvents.CLIENT_STARTED.register { enable(Tapestry.wanted) }
        ClientTickEvents.START_CLIENT_TICK.register { mc ->
            val font = current
            font?.scales?.next()
            if (base != null && (pending || font != null && (font.scale != scale(mc) || worn(font, mc)))) refresh(mc)
        }
    }

    /** A new font wraps the chat again, which would scroll an open one down. */
    private fun worn(font: GameGlyphs, mc: Minecraft) = font.scales.stale && mc.gui.screen() !is ChatScreen

    fun enable(on: Boolean) {
        if (on == enabled) return
        enabled = on
        pending = true
    }

    fun choose(name: String) {
        if (name == choice) return
        choice = name
        save()
    }

    fun toggleMods() {
        includeMods = !includeMods
        save()
    }

    private fun save() {
        LayoutStore.write(file, JsonObject().apply {
            addProperty("font", choice)
            addProperty("includeMods", includeMods)
        })
        pending = true
    }

    fun changed(names: Set<String>?) {
        if (choice != INTER && choice != DEFAULT && (names == null || choice in names || BoldFile.of(choice, names) != null)) pending = true
    }

    /** Each resource reload replaces all font sets. Never reload a set after Minecraft closed it. */
    @JvmStatic
    fun detach() {
        base = null
        originals = emptyList()
        extras.clear()
    }

    @JvmStatic
    fun attach(modPath: String?, providers: List<GlyphProvider.Conditional>, apply: Consumer<GlyphProvider?>) {
        if (modPath == null) {
            base = apply
            originals = providers
            current?.let {
                it.forgetIcons()
                apply.accept(IconProvider(it, providers))
            }
        } else {
            val extra = ModFont(modPath, providers, apply)
            extras.add(extra)
            if (includeMods) current?.let { extra.replace(it) }
        }
    }

    @JvmStatic
    fun close() {
        detach()
        current?.close()
        current = null
    }

    /** The reload closes the texture of the glyph that Minecraft keeps for underlines, so that one is forgotten too. */
    private fun apply(font: GameGlyphs?) {
        base?.accept(font?.let { IconProvider(it, originals) })
        for (extra in extras) extra.replace(if (includeMods) font else null)
        val mc = Minecraft.getInstance()
        for (user in arrayOf(mc.font, mc.fontFilterFishy)) {
            ((user as FontAccessor).`tapestry$provider`() as? CachedFontAccessor)?.`tapestry$invalidate`()
        }
    }

    /** Minecraft prepares each GUI text on its own. Until [aimAtWorld] its letters are drawn for the size of this one. */
    @JvmStatic
    fun aimAtGui(pose: Matrix3x2fc) {
        val font = current ?: return
        font.aim.gui(pose, Minecraft.getInstance().window.guiScale, font.scales)
    }

    /** WeaveUI prepares its text in the Minecraft font itself, for example the one of the scoreboard. */
    private val textAim = object : TextAim {
        override fun begin(pose: Matrix3x2fc) = aimAtGui(pose)

        override fun end() = (current?.aim?.exact != false).also { aimAtWorld() }
    }

    @JvmStatic
    fun aimAtWorld() {
        current?.aim?.world()
    }

    @JvmStatic
    fun effect(original: EffectGlyph): EffectGlyph {
        val font = current ?: return original
        return if (font.aim.slot == GlyphAim.WORLD) font.box ?: original else original
    }

    /** The width in the font of the resource pack. Servers count with it when they center a text by hand. */
    fun packWidth(text: FormattedCharSequence): Int {
        val font = Minecraft.getInstance().font
        if (current == null) return font.width(text)
        var width = 0f
        text.accept { _, style, code ->
            val glyph = if (style.font == FontDescription.DEFAULT) originals.firstNotNullOfOrNull { it.provider().getGlyph(code) } else null
            width += glyph?.info()?.getAdvance(style.isBold) ?: font.splitter.stringWidth(FormattedCharSequence.codepoint(code, style))
            true
        }
        return Mth.ceil(width)
    }

    /** One texture pixel per screen pixel keeps thin strokes even at small GUI scales. */
    private fun scale(mc: Minecraft) = mc.window.guiScale.coerceIn(1, 8)

    private fun refresh(mc: Minecraft) {
        pending = false
        val name = if (enabled) choice else DEFAULT
        notice = null
        var next: GameGlyphs? = null
        try {
            if (name != DEFAULT) next = GameGlyphs.open(bytes(name), heavy(name), scale(mc))
            if (next != null || current != null) apply(next)
        } catch (error: Exception) {
            logger.warn("Cannot use Minecraft font {}", name, error)
            notice = "Cannot load this font. Using the Minecraft default."
            if (next != null || current != null) apply(null)
            next?.close()
            next = null
        }
        val previous = current
        current = next
        previous?.close()
        if (previous != null || current != null) {
            VanillaFont.aim = textAim.takeIf { current != null }
            FontManager.clearCaches()
            if (mc.level != null) mc.gui.hud.chat.rescaleChat()
        }
        currentEditor?.refreshMenu()
    }

    /** The bold file of a font, or null. A broken one is no reason to refuse the font. */
    private fun heavy(name: String): ByteArray? = try {
        if (name == INTER) bytes(INTER, "bold") else FontLibrary.bold(name)?.let { bytes(it) }
    } catch (error: Exception) {
        logger.warn("Cannot read the bold file of {}", name, error)
        null
    }

    private fun bytes(name: String, weight: String = "medium"): ByteArray {
        val limit = FontManager.MAX_FILE_BYTES.toInt()
        val bytes = if (name == INTER) {
            requireNotNull(FontManager::class.java.getResourceAsStream("/assets/weaveui/fonts/inter-$weight.ttf")).use {
                it.readNBytes(limit + 1)
            }
        } else {
            require(FontLibrary.exists(name))
            Files.newInputStream(FontLibrary.dir.resolve(name)).use { it.readNBytes(limit + 1) }
        }
        require(bytes.size <= limit)
        return bytes
    }
}
