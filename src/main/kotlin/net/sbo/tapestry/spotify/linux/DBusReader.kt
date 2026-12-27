package net.sbo.tapestry.spotify.linux

import java.nio.ByteBuffer

/**
 * Reads values by their D-Bus signature. Lists become a [List], dictionaries a [Map] and a variant becomes the value inside it. A broken
 * message throws a [RuntimeException].
 */
internal class DBusReader(private val data: ByteBuffer) {
    fun align(size: Int) {
        data.position((data.position() + size - 1) / size * size)
    }

    fun values(signature: String): List<Any?> {
        val types = Types(signature)
        return buildList { while (types.more) add(value(types)) }
    }

    private fun value(types: Types): Any? = when (val type = types.next()) {
        'y' -> data.get().toInt() and 0xFF
        'b' -> int() != 0
        'n', 'q' -> { align(2); data.short.toInt() }
        'i', 'u', 'h' -> int()
        'x', 't' -> { align(8); data.long }
        'd' -> { align(8); data.double }
        's', 'o' -> text(int())
        'g' -> text(data.get().toInt() and 0xFF)
        'v' -> value(Types(text(data.get().toInt() and 0xFF)))
        'a' -> if (types.peek() == '{') map(types) else list(types)
        '(' -> {
            align(8)
            buildList { while (types.peek() != ')') add(value(types)) }.also { types.next() }
        }
        else -> throw IllegalArgumentException("Unknown D-Bus type $type")
    }

    private fun int(): Int {
        align(4)
        return data.int
    }

    private fun text(length: Int): String {
        require(length in 0 until data.remaining()) { "A D-Bus text is longer than its message" }
        val bytes = ByteArray(length)
        data.get(bytes)
        data.get()
        return String(bytes)
    }

    private fun list(types: Types): List<Any?> {
        val end = end(types.peek())
        val start = types.at
        val found = ArrayList<Any?>()
        while (data.position() < end) {
            types.at = start
            found += value(types)
        }
        types.at = start
        types.skip()
        return found
    }

    private fun map(types: Types): Map<Any?, Any?> {
        val end = end('{')
        types.next()
        val start = types.at
        val found = HashMap<Any?, Any?>()
        while (data.position() < end) {
            align(8)
            types.at = start
            val key = value(types)
            found[key] = value(types)
        }
        types.at = start
        types.skip()
        types.skip()
        types.next()
        return found
    }

    /** The length of an array does not count the gap in front of its first value. */
    private fun end(type: Char): Int {
        val length = int()
        if (type in "xtd({") align(8)
        require(length in 0..data.remaining()) { "A D-Bus list is longer than its message" }
        return data.position() + length
    }

    private class Types(private val text: String) {
        var at = 0
        val more get() = at < text.length

        fun next() = text[at++]

        fun peek() = text[at]

        /** Goes over one whole type without reading a value, for lists that can be empty. */
        fun skip() {
            when (next()) {
                'a' -> skip()
                '(' -> { while (peek() != ')') skip(); next() }
                '{' -> { skip(); skip(); next() }
            }
        }
    }
}
