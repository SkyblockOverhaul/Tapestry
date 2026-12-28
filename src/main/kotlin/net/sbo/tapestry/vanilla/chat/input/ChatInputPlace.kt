package net.sbo.tapestry.vanilla.chat.input

import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudBounds
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.element.KeyedDocument
import net.sbo.tapestry.element.PlacedElement
import net.sbo.tapestry.vanilla.chat.ChatStyle
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.span

/**
 * The place of the custom chat input with its search button. The real input box of Minecraft moves along, so clicks and the text cursor fit.
 * It has no scale because the box cannot have one, and it cannot be hidden because nobody could see what they type.
 */
internal object ChatInputPlace : PlacedElement("tapestry:chat-input", "Chat input", HudLayout(Anchor.BOTTOM_LEFT, 0f, -14f)) {
    private const val USAGE = 27
    private const val ROW = 12
    private const val LIST_GAP = 3

    /** The distance between the upper edge of the vanilla input and the end of the screen. */
    private const val VANILLA = 14
    private val preview = KeyedDocument()

    val left get() = renderX.roundToInt()
    val top get() = renderY.roundToInt()
    override val hideable get() = false

    fun place(context: HudContext = HudContext.CHAT) {
        val window = Minecraft.getInstance().window
        resolve(context, window.guiScaledWidth, window.guiScaledHeight)
        measured(ChatSearch.span(window.guiScaledWidth).toFloat(), ChatInput.HEIGHT.toFloat())
    }

    /** Moves the box from where Minecraft put it. Returns true when it went sideways. */
    fun move(box: EditBox, height: Int): Boolean {
        place()
        box.x += left
        box.y += top - (height - VANILLA)
        return left != 0
    }

    /** Where the list of suggestions with this many [rows] starts, in the numbers of Minecraft. It goes below the input when there is no room above. */
    fun listBase(rows: Int): Int {
        val room = LIST_GAP + rows * ROW
        val base = top + VANILLA - ROW
        return if (base >= room) base else top + ChatInput.HEIGHT + 1 + room
    }

    /** The same for the lines that explain a command, as the height of the screen they count from. */
    fun usageBase(rows: Int): Int {
        val room = USAGE + (rows - 1) * ROW
        val base = top + VANILLA
        return if (base >= room) base else top + ChatInput.HEIGHT + 1 + room
    }

    override fun scaleTo(value: Float) = Unit

    override fun bounds(): HudBounds = size

    /** The empty input for the editor. */
    override fun render(ctx: GuiGraphicsExtractor, layout: HudLayout, mouseX: Double, mouseY: Double) {
        val screen = Minecraft.getInstance().window.guiScaledWidth
        val from = ChatSearch.inputLeft()
        val to = ChatSearch.inputRight(screen)
        val button = ChatSearch.enabled()
        preview.get(listOf(ChatStyle.revision, ChatStyle.phase, from, to, button)) {
            div(style = "display: flex; flex-direction: row; gap: ${ChatSearch.GAP}px;", key = ChatStyle.revision) {
                div(className = "chat-input", style = ChatStyle.css(ChatStyle.INPUT) + "width: ${to - from}px; height: ${ChatInput.HEIGHT}px;") {
                    div(className = "chat-input-text", style = ChatStyle.textCss(ChatStyle.INPUT) + "font-size: ${ChatStyle.size(ChatStyle.INPUT)}px; margin-left: 4px;") {
                        span(style = ChatInput.GRAY) { +"Message" }
                    }
                }
                if (button) div(className = "chat-input chat-search", style = ChatStyle.css(ChatStyle.INPUT) + "width: ${ChatSearch.BUTTON}px; height: ${ChatInput.HEIGHT}px;") {
                    img("tapestry:icons/glyph/tracking.svg", className = "chat-search-icon")
                }
            }
        }.draw(ctx, renderX + from, renderY)
    }

    fun save() {
        if (!dirty) return
        Tapestry.save(mapOf(id to snapshot()))
        saved()
    }

    fun clear() {
        preview.release()
        forgetSize()
    }
}
