package net.sbo.tapestry.twitch

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.time.GameClock
import net.sbo.tapestry.twitch.emote.SevenTv
import net.sbo.tapestry.twitch.frame.TwitchFrame
import net.sbo.tapestry.twitch.frame.TwitchLines
import net.sbo.tapestry.twitch.message.Badge
import net.sbo.tapestry.twitch.message.TwitchEvent
import net.sbo.tapestry.twitch.message.TwitchMessage
import net.sbo.tapestry.twitch.message.TwitchParser
import net.sbo.tapestry.twitch.message.TwitchPart

/**
 * The Twitch chat of one channel, either as lines in the Minecraft chat or in its own frame. Everything here runs in the client tick.
 * Nothing connects before the user set a channel and chose a place. It stays connected between worlds. Lines for the Minecraft chat wait until
 * there is one, so a lobby change misses nothing.
 */
internal object TwitchChat {
    private const val HISTORY = 100
    private const val HELD_HISTORY = 500

    /** Twitch never answers for an unknown channel, a known one answers within a second. */
    private const val JOIN_MS = 10_000L

    private const val SILENT_MS = 60_000L
    private const val DEAD_MS = 80_000L
    private const val RETRY_MS = 2_000L
    private const val MAX_RETRY_STEPS = 5
    private const val LINES_PER_TICK = 4
    private const val EVENTS_PER_TICK = 50
    private const val GUEST_MS = 1500L

    /** [MISSING] means the server never answered for the channel. [RETRY] waits for the next try after a lost connection. */
    private enum class State { OFF, CONNECTING, ONLINE, MISSING, RETRY }

    var settings = TwitchSettings()
        private set
    private var state = State.OFF
    private var channel: String? = null
    private var link: TwitchLink? = null
    private var room: String? = null
    private var retryAt = 0L
    private var failures = 0
    private var asked = false

    /** Set once the user knows that this channel works or does not, so a reconnect stays quiet. */
    private var announced = false

    private var notice: String? = null
    private var held: TwitchMessage? = null
    private var heldUntil = 0L
    private val greeted = HashSet<String>()
    private val goneIds = HashSet<String>()
    private val goneUsers = HashSet<String>()
    private var goneAll = false
    val messages = ArrayDeque<TwitchMessage>()

    val status get() = notice ?: when (state) {
        State.OFF -> if (settings.channel.isEmpty()) "Enter a channel to start." else "Not connected."
        State.CONNECTING -> "Connecting to ${settings.channel}..."
        State.ONLINE -> "Connected to ${settings.channel}."
        State.MISSING -> "No chat found for ${settings.channel}. Check the name."
        State.RETRY -> "No connection to Twitch. Trying again."
    }

    fun install() {
        settings = TwitchSettings.read()
        TwitchFrame.install()
        ClientTickEvents.END_CLIENT_TICK.register(::tick)
        ClientLifecycleEvents.CLIENT_STOPPING.register { link?.close() }
    }

    fun apply(next: TwitchSettings) {
        if (next == settings) return
        settings = next
        TwitchSettings.write(next)
        messages.removeAll { !next.shows(it) }
        TwitchFrame.dirty = true
        Tapestry.editor?.let(TwitchFrame::configure)
        changed()
    }

    private fun changed() {
        (Minecraft.getInstance().gui.screen() as? HudEditorScreen)?.refreshMenu()
    }

    private fun enter(next: State) {
        if (state == next) return
        state = next
        changed()
    }

    /** The first connection waits for a world. */
    private fun tick(mc: Minecraft) {
        val active = settings.place != TwitchPlace.OFF && settings.channel.isNotEmpty() && Tapestry.wanted
        if (active || channel != null) follow(mc, if (active && (channel != null || mc.level != null)) settings.channel else null)
        if (active && TwitchFrame.sevenTv) room?.let(SevenTv::follow)
        TwitchFrame.refresh(mc.gui.screen() is HudEditorScreen)
    }

    /** Keeps the connection to [next] alive and tries again after it was lost. Null disconnects. */
    private fun follow(mc: Minecraft, next: String?) {
        val now = GameClock.now()
        if (next != channel) {
            channel = next
            link?.close()
            link = null
            retryAt = 0L
            failures = 0
            announced = false
            notice = null
            room = null
            messages.clear()
            held = null
            greeted.clear()
            TwitchLines.forget()
            TwitchFrame.dirty = true
            enter(State.OFF)
        }
        val name = next ?: return
        val current = link ?: run {
            if (now < retryAt) return
            asked = false
            enter(State.CONNECTING)
            TwitchLink(name).also {
                link = it
                it.open()
            }
        }
        val ready = settings.place != TwitchPlace.CHAT || mc.level != null && Tapestry.enabled
        if (ready) {
            drain(mc, current)
            removeCollected(mc)
        }
        if (link !== current) return
        val silent = now - current.heardAt
        when {
            current.ended || silent > DEAD_MS -> drop(now)
            silent > SILENT_MS -> if (!asked) {
                asked = true
                current.send("PING :tapestry")
            }
            else -> asked = false
        }
        if (ready && state == State.CONNECTING && current.askedAt != 0L && now - current.askedAt > JOIN_MS) {
            enter(State.MISSING)
            announce(mc)
        }
    }

    private fun drop(now: Long) {
        link?.close()
        link = null
        retryAt = now + (RETRY_MS shl failures.coerceAtMost(MAX_RETRY_STEPS))
        failures++
        notice = null
        enter(State.RETRY)
    }

    /** A line in the Minecraft chat never changes later, so the first one of a guest waits a moment for the name of the channel. */
    private fun waits(message: TwitchMessage): Boolean {
        val guest = message.guest ?: return false
        if (settings.place != TwitchPlace.CHAT || !settings.shows(message) || guest in greeted || TwitchGuests.of(guest) != null) return false
        greeted += guest
        held = message
        heldUntil = GameClock.now() + GUEST_MS
        return true
    }

    private fun drain(mc: Minecraft, from: TwitchLink) {
        var lines = 0
        held?.let { message ->
            if (message.guest?.let(TwitchGuests::of) == null && GameClock.now() < heldUntil) return
            held = null
            if (said(mc, message)) lines++
        }
        repeat(EVENTS_PER_TICK) {
            if (lines >= LINES_PER_TICK) return
            when (val event = from.poll() ?: return) {
                is TwitchEvent.Said -> if (waits(event.message)) return else if (said(mc, event.message)) lines++
                is TwitchEvent.Deleted -> goneIds += event.id
                is TwitchEvent.Cleared -> event.userId?.let(goneUsers::add) ?: run { goneAll = true }
                is TwitchEvent.Notice -> if (state != State.ONLINE && event.text.isNotEmpty()) {
                    notice = event.text
                    changed()
                }
                is TwitchEvent.Joined -> {
                    room = event.room.takeIf(TwitchParser::room)
                    failures = 0
                    notice = null
                    enter(State.ONLINE)
                    announce(mc)
                }
                TwitchEvent.Reconnect -> return drop(GameClock.now())
                is TwitchEvent.Ping -> Unit
            }
        }
    }

    private fun said(mc: Minecraft, message: TwitchMessage): Boolean {
        if (goneAll || message.userId in goneUsers) removeCollected(mc)
        if (!settings.shows(message)) return false
        keep(message)
        if (Badge.BROADCASTER !in message.badges) TwitchSound.play()
        if (settings.place != TwitchPlace.CHAT) return false
        TwitchLines.add(mc.gui.hud.chat, message)
        return true
    }

    private fun keep(message: TwitchMessage) {
        messages += message
        val limit = if (TwitchFrame.held) HELD_HISTORY else HISTORY
        while (messages.size > limit) messages.removeFirst()
        TwitchFrame.dirty = true
    }

    private fun announce(mc: Minecraft) {
        if (announced) return
        announced = true
        if (settings.place == TwitchPlace.CHAT) TwitchLines.note(mc.gui.hud.chat, status)
        else keep(TwitchMessage("", "", "", TwitchLines.PURPLE, emptyList(), listOf(TwitchPart(status)), event = true))
    }

    /** Banning many viewers at once arrives as many events, so the chat is cleaned once per tick. */
    private fun removeCollected(mc: Minecraft) {
        if (!goneAll && goneIds.isEmpty() && goneUsers.isEmpty()) return
        val gone = { id: String, userId: String -> goneAll || id in goneIds || userId in goneUsers }
        if (messages.removeAll { gone(it.id, it.userId) }) TwitchFrame.dirty = true
        TwitchLines.remove(mc.gui.hud.chat, gone)
        goneAll = false
        goneIds.clear()
        goneUsers.clear()
    }
}
