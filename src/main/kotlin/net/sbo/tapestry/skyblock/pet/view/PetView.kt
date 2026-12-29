package net.sbo.tapestry.skyblock.pet.view

import java.util.Locale
import kotlin.math.roundToInt
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.skyblock.ServerIcons.tinted
import net.sbo.tapestry.skyblock.pet.data.Pet
import net.sbo.tapestry.skyblock.pet.data.PetCatalog
import net.sbo.tapestry.skyblock.pet.data.PetTier
import net.sbo.tapestry.skyblock.pet.read.PetStacks
import net.sbo.tapestry.skyblock.statbars.view.StatTrack
import net.sbo.tapestry.skyblock.tablist.content.TabLine
import net.sbo.tapestry.skyblock.text.ColorCodes
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.IconStyle
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.item
import net.sbo.weaveui.core.dsl.span

/** Builds the document of the pet element. */
internal class PetView(private val look: ElementLook) {
    private var ring = PetRing(0f)
    private var ringKey = -1

    private fun on(part: String, prop: StyleProp = StyleProp.MUSIC_LINE, default: Boolean = true) = look.value(part, prop)?.let { it == "true" } ?: default

    private val endless get() = PetLooks.overflowLevels(look.source)
    private val overflow get() = on(PetLooks.XP, StyleProp.PET_OVERFLOW, false)
    val wantsOverflow get() = endless || overflow
    val glides get() = on(Looks.DISPLAY, StyleProp.PET_GLIDE)
    val hints get() = on(Looks.DISPLAY, StyleProp.PET_HINT)
    val shares get() = on(PetLooks.SHARED, default = false)
    val idle get() = on(PetLooks.SHARED, StyleProp.PET_IDLE, false)

    /** @param hint A line that tells what the player has to turn on, or null. */
    fun build(element: WeaveUIElement, pet: Pet, shared: List<Pet>, hint: String?) {
        val place = look.value(PetLooks.ICON, StyleProp.COVER_PLACE) ?: "left"
        val align = look.value(Looks.FRAME, StyleProp.ALIGN) ?: "left"
        val gap = look.length(Looks.FRAME, StyleProp.GAP) ?: PetLooks.GAP
        val now = PetProgress(pet, endless)
        val bar = on(Looks.BAR)
        look.track = look.length(Looks.BAR, StyleProp.WIDTH) ?: PetLooks.BAR_WIDTH
        element.update {
            div(className = "pet-hud pet-$align", style = look.css(Looks.FRAME), key = look.revision) {
                div(className = "pet-body", style = "flex-direction: ${Looks.direction(place)}; gap: ${gap}px;") {
                    if (place != "off") icon(pet, now, look.length(PetLooks.ICON, StyleProp.COVER_SIZE) ?: PetLooks.ICON_SIZE, on(PetLooks.ICON, StyleProp.PET_BADGE, false))
                    div(className = "pet-text", style = if (look.value(Looks.FRAME, StyleProp.FRAME_WIDTH) == null) null else "flex-grow: 1; min-width: 0;") {
                        name(pet, now)
                        if (bar) bar(pet, now)
                        if (on(PetLooks.ITEM)) held(pet)
                        if (on(PetLooks.XP)) progress(pet, now)
                    }
                }
                if (shared.isNotEmpty()) div(className = "pet-shared") {
                    val size = look.length(PetLooks.SHARED, StyleProp.ICON_SIZE) ?: PetLooks.SHARED_SIZE
                    for (other in shared) icon(other, PetProgress(other, endless), size, false)
                }
                if (hint != null) div(className = "pet-hint") { +hint }
            }
        }
    }

    /** A bare head by default. The optional ring and circle need some room around it. */
    private fun NodeBuilder.icon(pet: Pet, now: PetProgress, size: Int, badge: Boolean) {
        val tier = pet.shownTier
        val circle = on(PetLooks.ICON, StyleProp.PET_DISC, false)
        val rim = on(PetLooks.RING, default = false)
        val disc = if (circle) "background-color: ${StyleProp.rgba(look.color(PetLooks.ICON, StyleProp.PET_DISC_COLOR) ?: PetLooks.disc(tier))};" else ""
        div(className = "pet-icon", style = "width: ${size}px; height: ${size}px; $disc") {
            if (rim) ring(pet, now, size)
            val head = if (circle || rim) (size * HEAD).roundToInt() else size
            val texture = pet.icon ?: pet.kind.icon(tier)
            if (texture != null) item(PetStacks.head(texture), style = "width: ${head}px; height: ${head}px;")
            else img(PAW, className = "pet-paw", style = "color: ${StyleProp.rgba(tier.color)};", alt = "")
            val held = if (badge) pet.item?.let(PetCatalog::item)?.let(PetStacks::item) else null
            if (held != null) {
                val small = (size * BADGE).roundToInt()
                div(className = "pet-badge", style = "width: ${small}px; height: ${small}px;") { item(held, style = "width: ${small - 2}px; height: ${small - 2}px;") }
            }
        }
    }

    private fun NodeBuilder.ring(pet: Pet, now: PetProgress, size: Int) {
        val width = (look.length(PetLooks.RING, StyleProp.RING_WIDTH) ?: PetLooks.THICKNESS).coerceAtLeast(1)
        if (ringKey != width * MAX_SIZE + size) {
            ringKey = width * MAX_SIZE + size
            ring = PetRing(minOf(width * PetRing.SIZE / size, PetRing.SIZE / 4))
        }
        img(ring.src(100), className = "pet-ring", style = "color: ${StyleProp.rgba(look.color(PetLooks.RING, StyleProp.BACKGROUND) ?: PetLooks.EMPTY)};", alt = "")
        val level = now.percent.toInt()
        val color = StyleProp.rgba(look.color(PetLooks.RING, StyleProp.FILL) ?: pet.shownTier.color)
        if (level > 0) img(ring.src(level), className = "pet-ring", style = "color: $color;", alt = "")
    }

    private fun NodeBuilder.name(pet: Pet, now: PetProgress) {
        val color = StyleProp.rgba(pet.shownTier.color)
        div(className = "pet-line pet-name", style = "color: $color; " + look.css(PetLooks.NAME)) {
            val place = if (on(PetLooks.LEVEL)) look.value(PetLooks.LEVEL, StyleProp.PET_LEVEL_PLACE) ?: "right" else "off"
            if (place == "front") level(now.level, place)
            span { tinted(pet.name, look.value(PetLooks.NAME, StyleProp.COLOR)) }
            if (pet.mark != null && on(PetLooks.NAME, StyleProp.PET_STAR)) star(pet.mark)
            if (place == "name" || place == "right") level(now.level, place)
        }
    }

    private fun NodeBuilder.level(level: Int, place: String) {
        val text = when (look.value(PetLooks.LEVEL, StyleProp.PET_LEVEL_TEXT)) {
            "long" -> "Level $level"
            "brackets" -> "[Lvl $level]"
            "number" -> level.toString()
            else -> "Lv. $level"
        }
        span(className = "pet-level pet-level-$place", style = PetLooks.levelCss(look.source)) { tinted(text, look.value(PetLooks.LEVEL, StyleProp.COLOR)) }
    }

    /** The pixel star of Minecraft only fits the font of Minecraft. Any other font gets a smooth one with the same shadow or outline. */
    private fun NodeBuilder.star(mark: String) {
        val text = "${ColorCodes.SIGN}$mark\u2726"
        if (look.value(PetLooks.NAME, StyleProp.FONT) == "minecraft") {
            span { tinted(text, null) }
            return
        }
        val shadow = look.value(PetLooks.NAME, StyleProp.SHADOW) ?: "true"
        div(className = "pet-star") {
            if (shadow == "outline") {
                val edge = look.color(PetLooks.NAME, StyleProp.TEXT_EDGE) ?: StyleProp.EDGE_COLOR
                img(STAR_EDGE, className = "pet-star-edge", style = "color: ${StyleProp.rgba(edge)};", alt = "")
            }
            val tint = TabLine.of(Component.literal(text)).parts.first().css(null)
            img(STAR, className = "pet-star-face", style = tint + if (shadow == "true") IconStyle.SHADOW else "", alt = "")
        }
    }

    private fun NodeBuilder.held(pet: Pet) {
        val name = PetLooks.held(pet.item, on(PetLooks.ITEM, StyleProp.PET_NO_ITEM, false)) ?: return
        val color = look.value(PetLooks.ITEM, StyleProp.COLOR)
        val tint = if (color != "") null else if (pet.item == null) PetLooks.MUTED else PetTier.of(name[1])?.color
        val css = tint?.let { "color: ${StyleProp.rgba(it)}; " }.orEmpty() + look.css(PetLooks.ITEM)
        div(className = "pet-line pet-item", style = css) { tinted(name.drop(2), color) }
    }

    private fun NodeBuilder.progress(pet: Pet, now: PetProgress) {
        val numbers = PetNumbers(look.value(PetLooks.XP, StyleProp.PET_NUMBERS) ?: "auto")
        val unknown = pet.maxed && pet.progress < 1.0
        val percent = if (now.needed > 0L && !unknown && on(PetLooks.XP, StyleProp.PET_PERCENT)) String.format(Locale.ROOT, "%.1f%%", now.percent) else null
        val text = when {
            unknown -> "Max level"
            overflow && pet.maxed -> "+" + numbers.amount(pet.progress) + " XP"
            now.needed > 0L -> numbers.pair(now.xp, now.needed) + " XP"
            else -> "Max level"
        }
        xp(text, percent)
        if (on(PetLooks.XP, StyleProp.PET_TOTAL, false)) xp("Total " + numbers.amount(pet.xp) + " XP")
    }

    private fun NodeBuilder.xp(text: String, percent: String? = null) {
        val color = look.value(PetLooks.XP, StyleProp.COLOR)
        div(className = "pet-line pet-xp", style = look.css(PetLooks.XP)) {
            span { tinted(text, color) }
            if (percent != null) span(className = "pet-percent") { tinted(percent, color) }
        }
    }

    private fun NodeBuilder.bar(pet: Pet, now: PetProgress) {
        val width = if (look.length(Looks.BAR, StyleProp.WIDTH) == null) "min-width: ${PetLooks.BAR_WIDTH}px; align-self: stretch;" else ""
        div(className = "pet-bar", style = width + StatTrack.plain(look, PetLooks.EMPTY)) {
            val fill = StatTrack.fillColor(null, pet.shownTier.color, look)
            div(className = "pet-fill", style = "width: ${String.format(Locale.ROOT, "%.1f", now.percent)}%; background: $fill;")
        }
    }

    private companion object {
        const val STAR = "tapestry:icons/glyph/skin_star.svg"
        const val STAR_EDGE = "tapestry:icons/glyph/skin_star-edge.svg"
        const val PAW = "tapestry:icons/glyph/pet.svg"
        const val HEAD = 0.62f
        const val BADGE = 0.44f
        const val MAX_SIZE = 1000
    }
}
