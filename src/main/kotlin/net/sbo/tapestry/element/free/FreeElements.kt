package net.sbo.tapestry.element.free

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.HudOrder
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.style.Looks

/**
 * One kind of element the user can add as often as wanted, like a frame or a text. Its ids live in the settings, positions and styles are
 * stored like those of every other element.
 *
 * @param prefix What every id of this kind starts with. A number follows it.
 * @param width Together with [height] the size the first position is centered for, in GUI pixels.
 */
internal abstract class FreeElements(
    private val prefix: String,
    private val name: String,
    private val width: Int,
    private val height: Int,
    val parts: List<StylePart>
) {
    val elements = ArrayList<WeaveUIElement>()
    private var ids: List<String> = emptyList()

    abstract fun ids(settings: EditorSettings): List<String>

    abstract fun with(settings: EditorSettings, ids: List<String>): EditorSettings

    protected abstract fun build(element: WeaveUIElement)

    fun defaultName(target: EditorTarget) = "$name ${target.editorId.removePrefix(prefix)}"

    fun owns(target: EditorTarget): Boolean = target is WeaveUIElement && target.id.startsWith(prefix)

    fun nextId(settings: EditorSettings): String {
        val used = ids(settings)
        var number = 1
        while ("$prefix$number" in used) number++
        return "$prefix$number"
    }

    fun configure(settings: EditorSettings) {
        val next = ids(settings)
        if (next != ids) {
            for (element in elements.toList()) if (element.id !in next) {
                element.remove()
                elements.remove(element)
            }
            for (id in next) if (elements.none { it.id == id }) add(id)
            ids = next
        }
        for (element in elements) {
            if (!element.look.update(settings.styles[element.id].orEmpty()) && element.present) continue
            element.alias = element.look.value(Looks.FRAME, StyleProp.ELEMENT_NAME)?.trim()?.take(MAX_NAME)?.ifEmpty { null }
            build(element)
        }
    }

    /** New elements start a bit beside each other, so a second one is not hidden behind the first. */
    private fun add(id: String) {
        val number = id.removePrefix(prefix)
        val shift = ((number.toIntOrNull() ?: 1) - 1) % STAGGER * STEP
        elements += WeaveUIElement(id, "$name $number", HudLayout(Anchor.CENTER, shift - width / 2f, shift - height / 2f), parts).apply { load() }
    }

    /** Runs per frame and builds an element again only while a color of it moves. */
    fun draw(ctx: GuiGraphicsExtractor, context: HudContext, width: Int, height: Int) {
        for (i in elements.indices) {
            val element = elements[i]
            element.resolve(context, width, height)
            if (element.look.advance()) build(element)
            HudOrder.show(ctx, element)
        }
    }

    fun clear() {
        elements.forEach { it.remove() }
        elements.clear()
        ids = emptyList()
    }

    companion object {
        const val MAX_NAME = 40
        private const val STAGGER = 8
        private const val STEP = 10f
    }
}
