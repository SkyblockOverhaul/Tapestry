package net.sbo.tapestry.twitch

import java.net.URI
import java.net.http.WebSocket
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import net.sbo.tapestry.io.Web
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.time.GameClock
import net.sbo.tapestry.twitch.message.TwitchEvent
import net.sbo.tapestry.twitch.message.TwitchParser

/**
 * One connection to the chat of [channel]. It logs in as the anonymous reader every Twitch chat accepts, so it needs no account and no token
 * and can never write a message.
 * Lines are read on the network thread and wait in [inbox] for the client tick. A link is used once. When it [ended], the owner opens a new
 * one.
 */
internal class TwitchLink(val channel: String) : WebSocket.Listener {
    private val inbox = ConcurrentLinkedQueue<TwitchEvent>()

    /** The size of [inbox], because the queue would have to count its events each time. */
    private val waiting = AtomicInteger()

    private val buffer = StringBuilder()
    private var socket: WebSocket? = null
    private var sending: CompletableFuture<*> = CompletableFuture.completedFuture(null)

    @Volatile
    var ended = false
        private set

    @Volatile
    var askedAt = 0L
        private set

    @Volatile
    var heardAt = GameClock.now()
        private set

    /** Starts to connect without blocking. The first connection also loads the certificates, which takes a moment. */
    fun open() {
        Thread.ofVirtual().name("Tapestry Twitch").start {
            try {
                Web.client.newWebSocketBuilder().connectTimeout(Web.TIMEOUT).buildAsync(SERVER, this).join()
            } catch (error: Exception) {
                logger.debug("Cannot reach the Twitch chat", error)
                ended = true
            }
        }
    }

    /** Also works while the connection still opens. */
    @Synchronized
    fun close() {
        ended = true
        socket?.abort()
        socket = null
    }

    fun poll(): TwitchEvent? = inbox.poll()?.also { waiting.decrementAndGet() }

    /** Sends one command without a line break. A text can only go out after the one before it. Without an open connection it does nothing. */
    @Synchronized
    fun send(text: String) {
        val open = socket ?: return
        sending = sending.handle { _, _ -> }.thenCompose { open.sendText(text, true) }
    }

    /** The first text is requested here, each further one in [onText]. */
    override fun onOpen(opened: WebSocket) {
        synchronized(this) {
            if (ended) return opened.abort()
            socket = opened
        }
        heardAt = GameClock.now()
        askedAt = heardAt
        send("CAP REQ :twitch.tv/tags twitch.tv/commands")
        send("NICK justinfan${Random.nextInt(10000, 99999)}")
        send("JOIN #$channel")
        opened.request(1)
    }

    override fun onText(from: WebSocket, data: CharSequence, last: Boolean): CompletionStage<*>? {
        heardAt = GameClock.now()
        if (buffer.length + data.length > MAX_TEXT) buffer.clear() else buffer.append(data)
        if (last) {
            for (line in buffer.lines()) if (line.isNotEmpty()) read(line)
            buffer.clear()
        }
        from.request(1)
        return null
    }

    /** Answers a ping at once, so a long loading screen never drops the connection. A full inbox drops its oldest message. */
    private fun read(line: String) {
        val event = try {
            TwitchParser.parse(line)
        } catch (error: RuntimeException) {
            logger.debug("Cannot read a line of the Twitch chat", error)
            null
        } ?: return
        if (event is TwitchEvent.Ping) return send("PONG :" + event.payload)
        if (event is TwitchEvent.Said && waiting.get() >= MAX_WAITING) dropOldest()
        waiting.incrementAndGet()
        inbox += event
    }

    /** Keeps everything else in order, so a cleared chat never clears newer messages. */
    private fun dropOldest() {
        val events = inbox.iterator()
        while (events.hasNext()) if (events.next() is TwitchEvent.Said) {
            events.remove()
            waiting.decrementAndGet()
            return
        }
    }

    override fun onClose(from: WebSocket, code: Int, reason: String): CompletionStage<*>? {
        ended = true
        return null
    }

    override fun onError(from: WebSocket, error: Throwable) {
        ended = true
    }

    private companion object {
        val SERVER: URI = URI.create("wss://irc-ws.chat.twitch.tv:443")

        const val MAX_TEXT = 256 * 1024
        const val MAX_WAITING = 150
    }
}
