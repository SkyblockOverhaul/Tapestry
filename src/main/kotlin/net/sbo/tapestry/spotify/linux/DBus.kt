package net.sbo.tapestry.spotify.linux

import java.net.StandardProtocolFamily
import java.net.URLDecoder
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.SelectionKey
import java.nio.channels.Selector
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.nio.file.Path
import net.sbo.tapestry.spotify.debug.SpotifyDebug

/**
 * A connection to the session bus, the way desktop programs talk to each other on Linux. It only calls functions of other programs and
 * waits for each answer, so signals are skipped. It belongs to one thread.
 */
internal class DBus : AutoCloseable {
    private val channel = SocketChannel.open(StandardProtocolFamily.UNIX)
    private val selector = Selector.open()
    private val key: SelectionKey
    private var serial = 0

    init {
        try {
            val address = address()
            SpotifyDebug.note { "Session bus: $address, exists ${Files.exists(address)}" }
            channel.connect(UnixDomainSocketAddress.of(address))
            channel.configureBlocking(false)
            key = channel.register(selector, SelectionKey.OP_READ)
            login()
            call(BUS, "/org/freedesktop/DBus", BUS, "Hello")
        } catch (error: Exception) {
            close()
            throw error
        }
    }

    /** The bus knows the user from the socket already, but it wants to hear the same number. */
    private fun login() {
        val user = Files.getAttribute(Path.of("/proc/self"), "unix:uid").toString()
        write(byteArrayOf(0) + "AUTH EXTERNAL ${user.toByteArray().toHexString()}\r\n".toByteArray())
        val answer = StringBuilder()
        while (!answer.endsWith("\r\n")) {
            if (answer.length > MAX_LINE) throw DBusException("The session bus does not speak D-Bus")
            answer.append(read(1).get().toInt().toChar())
        }
        if (!answer.startsWith("OK")) throw DBusException("The session bus refused the login")
        write("BEGIN\r\n".toByteArray())
    }

    /**
     * Calls a function of another program and returns the values of its answer.
     * @param signature The D-Bus types of what [body] writes.
     * @throws DBusException When the other program answers with an error or not at all.
     */
    fun call(target: String, path: String, type: String, name: String, signature: String = "", body: DBusWriter.() -> Unit = {}): List<Any?> {
        val content = DBusWriter().apply(body).bytes()
        val own = ++serial
        write(DBusWriter().apply {
            byte('l'.code)
            byte(CALL)
            byte(0)
            byte(VERSION)
            int(content.size)
            int(own)
            val fields = DBusWriter().apply {
                field(PATH, "o") { text(path) }
                field(INTERFACE, "s") { text(type) }
                field(MEMBER, "s") { text(name) }
                field(DESTINATION, "s") { text(target) }
                if (signature.isNotEmpty()) field(SIGNATURE, "g") { signature(signature) }
            }.bytes()
            int(fields.size)
            raw(fields)
            align(8)
            raw(content)
        }.bytes())
        while (true) answer(own)?.let { return it }
    }

    private fun DBusWriter.field(code: Int, type: String, value: DBusWriter.() -> Unit) {
        align(8)
        byte(code)
        signature(type)
        value()
    }

    /** Reads one message. Null when it is not the answer to the call [own]. */
    private fun answer(own: Int): List<Any?>? {
        val start = read(HEADER)
        val order = if (start.get(0) == 'l'.code.toByte()) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN
        start.order(order)
        val kind = start.get(1).toInt()
        val bodySize = start.getInt(4)
        val fieldsSize = start.getInt(12)
        if (bodySize !in 0..MAX_MESSAGE || fieldsSize !in 0..MAX_MESSAGE) throw DBusException("The session bus sent a message that is too big")
        val padded = (fieldsSize + 7) / 8 * 8
        val rest = read(padded + bodySize)
        if (kind != RETURN && kind != ERROR) return null
        val head = ByteBuffer.allocate(HEADER + fieldsSize).order(order).put(start.array()).put(rest.array(), 0, fieldsSize).position(HEADER - 4)
        val fields = (DBusReader(head).values("a(yv)").single() as List<*>).associate { (it as List<*>)[0] to it[1] }
        if (fields[REPLY_TO] != own) return null
        val body = DBusReader(ByteBuffer.wrap(rest.array(), padded, bodySize).slice().order(order)).values((fields[SIGNATURE] as? String).orEmpty())
        if (kind == ERROR) throw DBusException(fields[ERROR_NAME].toString() + ": " + body.firstOrNull())
        return body
    }

    private fun write(bytes: ByteArray) {
        val data = ByteBuffer.wrap(bytes)
        while (data.hasRemaining()) if (channel.write(data) == 0) await(SelectionKey.OP_WRITE)
    }

    private fun read(size: Int): ByteBuffer {
        val data = ByteBuffer.allocate(size)
        while (data.hasRemaining()) {
            val count = channel.read(data)
            if (count < 0) throw DBusException("The session bus closed the connection")
            if (count == 0) await(SelectionKey.OP_READ)
        }
        return data.flip()
    }

    private fun await(action: Int) {
        key.interestOps(action)
        val ready = selector.select(TIMEOUT_MS)
        selector.selectedKeys().clear()
        if (ready == 0) throw DBusException("No answer from the session bus")
    }

    override fun close() {
        selector.close()
        channel.close()
    }

    companion object {
        const val BUS = "org.freedesktop.DBus"
        private const val VERSION = 1
        private const val CALL = 1
        private const val RETURN = 2
        private const val ERROR = 3
        private const val PATH = 1
        private const val INTERFACE = 2
        private const val MEMBER = 3
        private const val ERROR_NAME = 4
        private const val REPLY_TO = 5
        private const val DESTINATION = 6
        private const val SIGNATURE = 8
        private const val HEADER = 16
        private const val MAX_LINE = 1024
        private const val MAX_MESSAGE = 4 * 1024 * 1024
        private const val TIMEOUT_MS = 3000L

        /** Java cannot open abstract sockets, which old systems use. Those mostly have the normal one in the runtime folder too. */
        private fun address(): Path = address(System.getenv("DBUS_SESSION_BUS_ADDRESS"), System.getenv("XDG_RUNTIME_DIR"))
            ?: Path.of("/run/user/" + Files.getAttribute(Path.of("/proc/self"), "unix:uid") + "/bus")

        fun address(bus: String?, runtime: String?): Path? {
            val path = bus.orEmpty().split(';').firstNotNullOfOrNull { entry ->
                if (!entry.startsWith("unix:")) null
                else entry.removePrefix("unix:").split(',').firstOrNull { it.startsWith("path=") }?.removePrefix("path=")
            }
            return if (path != null) Path.of(URLDecoder.decode(path.replace("+", "%2B"), Charsets.UTF_8)) else runtime?.let { Path.of(it, "bus") }
        }
    }
}
