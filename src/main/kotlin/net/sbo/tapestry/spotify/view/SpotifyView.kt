package net.sbo.tapestry.spotify.view

import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.skyblock.ServerIcons.tinted
import net.sbo.tapestry.skyblock.statbars.view.StatTrack
import net.sbo.tapestry.skyblock.text.ColorCodes
import net.sbo.tapestry.spotify.SpotifyPresence
import net.sbo.tapestry.spotify.player.Playback
import net.sbo.tapestry.spotify.player.SpotifyAction
import net.sbo.tapestry.spotify.player.Track
import net.sbo.tapestry.spotify.volume.SpeakerParts
import net.sbo.tapestry.spotify.volume.VolumeRing
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.span
import net.sbo.weaveui.fabric.image.Images

/** Builds the document of the Spotify element. A text that is too long scrolls only after it was measured once. */
internal class SpotifyView {
    private val wide = HashMap<String, Float>()
    private var track: Track? = null
    private var revision = -1
    private var swap: String? = null
    private var sample = -1

    /** Whether the element changes with the time of the song. */
    fun timed(look: ElementLook) = on(look, Looks.BAR) || time(look) != "off"

    private fun time(look: ElementLook) = look.value(SpotifyLooks.TIME, StyleProp.MUSIC_TIME) ?: "off"

    private fun on(look: ElementLook, part: String) = look.value(part, StyleProp.MUSIC_LINE) != "false"

    private fun scrolls(look: ElementLook, part: String) = look.value(part, StyleProp.MUSIC_LONG) == "scroll"

    /** True when a text turned out to be wider than its line, then the element has to build again. */
    fun overflows(element: WeaveUIElement): Boolean {
        if (element.drawnWidth <= 0f) return false
        var found = false
        for (part in TEXTS) if (part !in wide && scrolls(element.look, part)) {
            val line = element.editorBox?.querySelector(".music-$part") ?: continue
            val text = line.querySelector(".music-run") ?: continue
            val width = text.getBoundingClientRect().width
            if (width <= 0f) continue
            wide[part] = if (width > line.getBoundingClientRect().width + 0.5f) width else 0f
            if (width > line.getBoundingClientRect().width + 0.5f) found = true
        }
        return found
    }

    /** The button of the element below the mouse, or null. */
    fun buttonAt(element: WeaveUIElement, x: Double, y: Double): SpotifyAction? =
        BUTTONS.firstOrNull { over(element, "music-" + it.key, x, y) }

    /** Whether the mouse is on the part with a CSS class, with a little room around it. */
    fun over(element: WeaveUIElement, part: String, x: Double, y: Double): Boolean {
        val rect = element.editorBox?.querySelector(".$part")?.getBoundingClientRect() ?: return false
        val left = ((x - element.renderX) / element.scale).toFloat()
        val top = ((y - element.renderY) / element.scale).toFloat()
        return left >= rect.x - 1f && left < rect.right + 1f && top >= rect.y - 2f && top < rect.bottom + 2f
    }

    /** How far the mouse is along a part, from 0 to 1. */
    fun along(element: WeaveUIElement, part: String, x: Double): Float {
        val rect = element.editorBox?.querySelector(".$part")?.getBoundingClientRect() ?: return 0f
        return (((x - element.renderX) / element.scale - rect.x) / rect.width).toFloat().coerceIn(0f, 1f)
    }

    /**
     * @param phase Null in the editor, where the element neither comes nor goes.
     * @param volume Null hides it.
     * @param number True while the volume changes. Then it also shows as a number.
     */
    fun build(element: WeaveUIElement, playback: Playback, now: Long, phase: SpotifyPresence.Phase?, chat: Boolean, volume: Int?, number: Boolean) {
        val look = element.look
        val next = playback.track
        if (!next.same(track) || look.revision != revision) wide.clear()
        val chosen = look.value(Looks.DISPLAY, StyleProp.MUSIC_SWAP) ?: "fade"
        val before = swap
        if (before != null && chosen != before) sample = look.revision
        swap = chosen
        track = next
        revision = look.revision
        val changes = if (phase != null || sample == look.revision) motion("in", chosen, 400L) else ""
        val dim = if (!playback.playing && phase != null && look.value(Looks.DISPLAY, StyleProp.MUSIC_PAUSED) == "dim") "opacity: 0.5; " else ""
        val place = look.value(SpotifyLooks.COVER, StyleProp.COVER_PLACE) ?: "left"
        val direction = when (place) { "right" -> "row-reverse"; "top" -> "column"; else -> "row" }
        val align = look.value(Looks.FRAME, StyleProp.ALIGN) ?: "left"
        val upright = if (place == "top") "align-items: ${when (align) { "right" -> "flex-end"; "center" -> "center"; else -> "flex-start" }}; " else ""
        val gap = look.length(Looks.FRAME, StyleProp.GAP) ?: SpotifyLooks.GAP
        element.update {
            div(className = "music music-$align", style = look.css(Looks.FRAME) + moves(look, phase), key = look.revision) {
                if (look.value(Looks.FRAME, StyleProp.COVER_GROUND) == "true" && next.cover != null) img(src(next.cover), className = "music-ground", alt = "")
                div(className = "music-body cover-$place", style = "${dim}flex-direction: $direction; gap: ${gap}px; $upright$changes", key = next.title + next.artist) {
                    if (place != "off") cover(look, next)
                    div(className = "music-text") {
                        head(look, playback, chat || phase == null, volume, number)
                        line(look, SpotifyLooks.SONG, next.title)
                        if (on(look, SpotifyLooks.ARTIST)) line(look, SpotifyLooks.ARTIST, artist(look, next))
                        progress(look, playback, now)
                    }
                }
            }
        }
    }

    private fun moves(look: ElementLook, phase: SpotifyPresence.Phase?) = when (phase) {
        SpotifyPresence.Phase.COMING -> motion("in", look.value(Looks.DISPLAY, StyleProp.MUSIC_IN) ?: "fade", SpotifyPresence.MOVE_MS)
        SpotifyPresence.Phase.LEAVING -> motion("out", look.value(Looks.DISPLAY, StyleProp.MUSIC_OUT) ?: "fade", SpotifyPresence.MOVE_MS)
        else -> ""
    }

    private fun motion(way: String, kind: String, millis: Long) =
        if (kind == "off") "" else "animation: tapestry-$way-$kind ${millis}ms ease-out" + if (way == "out") " forwards;" else ";"

    private fun artist(look: ElementLook, track: Track) =
        if (look.value(SpotifyLooks.ARTIST, StyleProp.MUSIC_ALBUM) == "true") listOf(track.artist, track.album).filter { it.isNotEmpty() }.joinToString(" - ")
        else track.artist

    private fun NodeBuilder.cover(look: ElementLook, track: Track) {
        val size = look.length(SpotifyLooks.COVER, StyleProp.COVER_SIZE) ?: SpotifyLooks.COVER_SIZE
        val gray = if (look.value(SpotifyLooks.COVER, StyleProp.COVER_GRAY) == "true") " filter: grayscale(1);" else ""
        val style = "width: ${size}px; height: ${size}px; ${look.css(SpotifyLooks.COVER)}$gray"
        if (track.cover != null) img(src(track.cover), className = "music-cover", style = style, alt = track.album)
        else div(className = "music-cover", style = style) { img(ICONS + "note.svg", className = "music-note", alt = "") }
    }

    /** The label and the buttons. The row is as high as the buttons even while they are hidden, so opening the chat moves nothing. */
    private fun NodeBuilder.head(look: ElementLook, playback: Playback, chat: Boolean, volume: Int?, number: Boolean) {
        val label = on(look, SpotifyLooks.LABEL)
        val mode = look.value(SpotifyLooks.BUTTONS, StyleProp.MUSIC_BUTTONS) ?: "chat"
        val empty = mode == "off" && look.value(SpotifyLooks.VOLUME, StyleProp.MUSIC_VOLUME) == "off"
        if (!label && empty) return
        val size = look.length(SpotifyLooks.BUTTONS, StyleProp.ICON_SIZE) ?: SpotifyLooks.BUTTON_SIZE
        div(className = "music-head", style = look.css(SpotifyLooks.LABEL) + if (empty) "" else "min-height: ${size}px;") {
            if (label) {
                if (look.value(SpotifyLooks.LABEL, StyleProp.MUSIC_BARS) != "false") bars(look, playback.playing)
                span(className = "music-label") { tinted(look.value(SpotifyLooks.LABEL, StyleProp.PREFIX)?.ifBlank { null }?.let(ColorCodes::paint) ?: SpotifyLooks.LABEL_TEXT, null) }
            }
            if (volume != null) volume(look, volume, number)
            if (mode == "always" || mode == "chat" && chat) {
                val color = StyleProp.rgba(look.color(SpotifyLooks.BUTTONS, StyleProp.COLOR) ?: SpotifyLooks.FILL)
                div(className = "music-buttons") {
                    for (action in BUTTONS) {
                        val icon = if (action == SpotifyAction.TOGGLE && playback.playing) "pause" else action.key
                        img("$ICONS$icon.svg", className = "music-button music-" + action.key, style = "width: ${size}px; height: ${size}px; color: $color;", alt = action.title)
                    }
                }
            }
        }
    }

    private fun NodeBuilder.volume(look: ElementLook, volume: Int, number: Boolean) {
        val size = look.length(SpotifyLooks.VOLUME, StyleProp.VOLUME_SIZE) ?: SpotifyLooks.VOLUME_SIZE
        div(className = "music-volume", style = "color: ${icon(look)};") {
            if (number) span(className = "music-number") { +"$volume%" }
            if (look.value(SpotifyLooks.VOLUME, StyleProp.VOLUME_LOOK) != "bar") return@div knob(look, volume, size)
            speaker(volume, look.length(SpotifyLooks.BUTTONS, StyleProp.ICON_SIZE) ?: SpotifyLooks.BUTTON_SIZE)
            div(className = SpeakerParts.BAR, style = "width: ${size * 2}px; background-color: ${empty(look)};") {
                div(style = "width: $volume%; height: 100%; background-color: ${level(look)};")
            }
        }
    }

    /** A ring that fills up. It never makes its row higher than the buttons do. */
    private fun NodeBuilder.knob(look: ElementLook, volume: Int, size: Int) {
        val row = look.length(SpotifyLooks.BUTTONS, StyleProp.ICON_SIZE) ?: SpotifyLooks.BUTTON_SIZE
        val margin = minOf(0f, (row - size) / 2f)
        div(className = SpeakerParts.KNOB, style = "width: ${size}px; height: ${size}px; margin: ${margin}px 0;") {
            if (volume == 0) return@div speaker(0, minOf(size, row))
            img(VolumeRing.src(100), className = "music-ring", style = "color: ${empty(look)};", alt = "")
            img(VolumeRing.src(volume), className = "music-ring", style = "color: ${level(look)};", alt = "Volume")
        }
    }

    private fun NodeBuilder.speaker(volume: Int, size: Int) = img(ICONS + if (volume > 0) "volume.svg" else "muted.svg",
        className = SpeakerParts.ICON, style = "width: ${size}px; height: ${size}px;", alt = "Volume")

    private fun level(look: ElementLook) = StyleProp.rgba(look.color(SpotifyLooks.VOLUME, StyleProp.FILL) ?: SpotifyLooks.FILL)

    private fun empty(look: ElementLook) = StyleProp.rgba(look.color(SpotifyLooks.VOLUME, StyleProp.BACKGROUND) ?: SpotifyLooks.EMPTY)

    private fun icon(look: ElementLook) = StyleProp.rgba(look.color(SpotifyLooks.VOLUME, StyleProp.COLOR) ?: SpotifyLooks.FILL)

    private fun NodeBuilder.bars(look: ElementLook, playing: Boolean) {
        val color = StyleProp.rgba(look.color(SpotifyLooks.LABEL, StyleProp.COLOR) ?: SpotifyLooks.LABEL_COLOR)
        div(className = "music-bars" + if (playing) " moving" else "") {
            for (i in 1..3) div(className = "music-beat beat-$i", style = "background-color: $color;")
        }
    }

    private fun NodeBuilder.line(look: ElementLook, part: String, text: String) {
        val width = wide[part] ?: 0f
        div(className = "music-line music-$part", style = look.css(part)) {
            if (!scrolls(look, part)) +text
            else if (width <= 0f) span(className = "music-run", key = "still") { +text }
            else div(className = "music-loop", style = "animation-duration: ${((width + LOOP_GAP) / LOOP_SPEED).toInt() + 2}s;", key = "loop") {
                repeat(2) { span(className = "music-copy") { +text } }
            }
        }
    }

    private fun NodeBuilder.progress(look: ElementLook, playback: Playback, now: Long) {
        val bar = on(look, Looks.BAR)
        val time = time(look)
        if (!bar && time == "off") return
        val position = playback.position(now)
        div(className = "music-progress", style = look.css(SpotifyLooks.TIME)) {
            if (time == "both" || time == "played") span { +clock(position) }
            if (bar) div(className = "music-bar", style = StatTrack.plain(look, SpotifyLooks.EMPTY)) {
                val part = if (playback.duration > 0L) position * 1000L / playback.duration else 0L
                div(className = "music-fill", style = "width: ${part / 10}.${part % 10}%; background: ${StatTrack.fillColor(null, SpotifyLooks.FILL, look)};")
            }
            if (time == "both") span { +((if (bar) "" else "/ ") + clock(playback.duration)) }
            if (time == "left") span { +("-" + clock(playback.duration - position)) }
        }
    }

    companion object {
        const val FOLDER = "tapestry-covers"
        private const val ICONS = "tapestry:icons/music/"
        private const val LOOP_SPEED = 18f
        private const val LOOP_GAP = 20f
        private val TEXTS = listOf(SpotifyLooks.SONG, SpotifyLooks.ARTIST)
        private val BUTTONS = listOf(SpotifyAction.PREVIOUS, SpotifyAction.TOGGLE, SpotifyAction.NEXT)

        val example = Playback(Track("Song title", "Artist", "Album"), false, 83_000L, 214_000L, 0L)

        fun src(cover: String) = Images.fileSrc(FOLDER, cover)

        fun clock(millis: Long): String {
            val seconds = millis.coerceAtLeast(0L) / 1000L
            fun two(value: Long) = (value % 60L).toString().padStart(2, '0')
            return if (seconds < 3600L) "${seconds / 60}:${two(seconds)}" else "${seconds / 3600}:${two(seconds / 60)}:${two(seconds)}"
        }
    }
}
