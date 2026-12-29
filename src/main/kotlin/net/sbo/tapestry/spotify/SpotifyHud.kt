package net.sbo.tapestry.spotify

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ChatScreen
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.currentEditor
import net.sbo.tapestry.element.ServerWideElement
import net.sbo.tapestry.keys.HudKeys
import net.sbo.tapestry.spotify.debug.SpotifyDebug
import net.sbo.tapestry.spotify.player.Playback
import net.sbo.tapestry.spotify.player.SpotifyAction
import net.sbo.tapestry.spotify.view.SpotifyCovers
import net.sbo.tapestry.spotify.view.SpotifyLooks
import net.sbo.tapestry.spotify.view.SpotifyView
import net.sbo.tapestry.spotify.volume.SpotifyVolume
import net.sbo.tapestry.spotify.volume.VolumeGrip
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.time.GameClock
import net.sbo.tapestry.vanilla.chat.input.onChatClick
import net.sbo.tapestry.vanilla.chat.input.onChatRelease
import net.sbo.tapestry.vanilla.chat.input.onChatScroll
import net.sbo.weaveui.fabric.image.Images

/**
 * The song Spotify plays as an element of the HUD, with keybinds to control it. It shows on every server.
 * The document is built again for a new song and once per second while the bar or the time shows.
 */
internal object SpotifyHud {
    const val ID = "tapestry:spotify"
    private const val EXAMPLE_VOLUME = 60

    private val slot = ServerWideElement(ID, "Spotify", HudLayout(Anchor.TOP_LEFT, 4f, 4f), SpotifyLooks.parts)
    val element get() = slot.element
    private val view = SpotifyView()
    private val presence = SpotifyPresence()
    private val volume = SpotifyVolume(SpotifyLink::setVolume)
    private val grip = VolumeGrip(volume, view)
    private var shownVolume: Int? = null
    private var numbered = false
    private var last: Playback? = null
    private var second = -1L
    private var editing = false
    private var chatOpen = false
    private var dirty = true
    private var coversReady = false
    private var told = ""

    val status get() = when {
        !SpotifyLink.supported -> "This works on Windows and Linux only."
        SpotifyLink.failed -> "The system does not answer. Trying again."
        else -> SpotifyLink.playback?.let { (if (it.playing) "Playing " else "Paused: ") + it.track.title } ?: "Play a song in the Spotify app."
    }

    /** Runs once before Fabric closes the HUD registry. */
    fun install() {
        slot.install()
        onChatClick { clicked(it.x, it.y) }
        onChatScroll(::scrolled)
        onChatRelease {
            val now = GameClock.now()
            element?.let { grip.drag(it, Minecraft.getInstance(), now) }
            grip.drop(now)
        }
        ClientTickEvents.END_CLIENT_TICK.register { tick() }
        ClientLifecycleEvents.CLIENT_STOPPING.register { SpotifyLink.close() }
    }

    private fun tick() {
        val on = element != null && Tapestry.enabled
        for (i in HudKeys.spotify.indices) while (HudKeys.spotify[i].consumeClick()) if (on) use(SpotifyAction.entries[i])
        if (!on && !SpotifyDebug.on) return SpotifyLink.stop()
        if (!coversReady) {
            coversReady = true
            Images.addFolder(SpotifyView.FOLDER, SpotifyCovers.dir)
        }
        SpotifyLink.start()
        val editor = currentEditor
        refresh(editor != null)
        if (editor != null && told != status) {
            told = status
            editor.refreshMenu()
        }
    }

    private fun use(action: SpotifyAction) {
        val now = GameClock.now()
        SpotifyDebug.note { "Pressed " + action.title }
        when (action) {
            SpotifyAction.LOUDER -> volume.step(now, SpotifyVolume.STEP)
            SpotifyAction.QUIETER -> volume.step(now, -SpotifyVolume.STEP)
            SpotifyAction.MUTE -> volume.mute(now)
            else -> SpotifyLink.send(action)
        }
        if (action.changesVolume) SpotifyDebug.result(action.title, if (volume.level == null) "no volume to change" else "shows ${volume.level}")
        presence.wake(now)
    }

    private fun clicked(x: Double, y: Double): Boolean {
        val element = element?.takeIf { slot.hit(x, y) } ?: return false
        if (shownVolume != null && grip.press(element, x, y, GameClock.now())) return true
        val action = view.buttonAt(element, x, y) ?: return false
        use(action)
        return true
    }

    /** The wheel changes the volume anywhere on the element. With Shift it goes in small steps. */
    private fun scrolled(x: Double, y: Double, amount: Double): Boolean {
        if (shownVolume == null || !slot.hit(x, y)) return false
        grip.scroll(amount, if (Minecraft.getInstance().hasShiftDown()) 1 else SpotifyVolume.STEP, GameClock.now())
        return true
    }

    fun configure(settings: EditorSettings) {
        if (!settings.spotifyHud) {
            save()
            return clear()
        }
        if (slot.update(settings)) dirty = true
        if (currentEditor != null) refresh(true)
    }

    fun save() = slot.save()

    fun describe() = element?.let { "hidden ${it.hidden}, inactive ${it.inactive}, present ${it.present}, ${presence.phase}, style ${it.look.source}" } ?: "off"

    fun clear() {
        presence.reset()
        grip.release()
        slot.clear()
    }

    /** Without news it only compares a few values. In the [editor] the element always shows, with an example while nothing plays. */
    private fun refresh(editor: Boolean) {
        val element = element ?: return
        val now = GameClock.now()
        val look = element.look
        val open = !editor && Minecraft.getInstance().gui.screen() is ChatScreen
        if (editor != editing || open != chatOpen) {
            editing = editor
            chatOpen = open
            dirty = true
        }
        follow(now)
        if (open) grip.drag(element, Minecraft.getInstance(), now) else grip.release()
        followVolume(look, now, open, editor)
        val playback = last
        val display = Looks.DISPLAY
        val hides = look.value(display, StyleProp.MUSIC_PAUSED) == "hide"
        val wanted = SpotifyLink.playback?.let { it.playing || !hides || open } == true
        val stay = look.value(display, StyleProp.MUSIC_STAY)?.toLongOrNull()?.times(1000L)?.takeIf { it > 0L }
        if (presence.update(now, wanted, stay, open, look.value(display, StyleProp.MUSIC_OUT) != "off")) dirty = true
        if (!editor && (playback == null || presence.phase == SpotifyPresence.Phase.GONE)) {
            if (element.present) element.clear()
            dirty = true
            return
        }
        if (!editor && (element.hidden || element.inactive)) return
        if (look.advance() || view.overflows(element)) dirty = true
        val shown = playback ?: SpotifyView.example
        val current = if (view.timed(look)) shown.position(now) / 1000L else 0L
        if (current != second) {
            second = current
            dirty = true
        }
        if (!dirty) return
        dirty = false
        view.build(element, shown, now, if (editor) null else presence.phase, open, shownVolume, numbered)
    }

    /** In the editor an example shows while Spotify is closed. */
    private fun followVolume(look: ElementLook, now: Long, open: Boolean, editor: Boolean) {
        volume.follow(now, SpotifyLink.volume)
        val fresh = volume.fresh(now)
        val shows = when (look.value(SpotifyLooks.VOLUME, StyleProp.MUSIC_VOLUME) ?: "chat") {
            "off" -> false
            "always" -> true
            else -> open || editor || fresh
        }
        val next = if (shows) volume.level ?: if (editor) EXAMPLE_VOLUME else null else null
        if (next == shownVolume && fresh == numbered) return
        shownVolume = next
        numbered = fresh
        dirty = true
    }

    /** Takes over what [SpotifyLink] saw. The last song stays until the element is gone. */
    private fun follow(now: Long) {
        val next = SpotifyLink.playback ?: return
        val before = last
        if (next === before) return
        last = next
        if (next.track != before?.track || next.playing != before.playing) dirty = true
        if (!next.track.same(before?.track) || next.playing != before?.playing) presence.wake(now)
        val old = before?.track?.cover ?: return
        if (old != next.track.cover) Images.invalidate(SpotifyView.src(old))
    }
}
