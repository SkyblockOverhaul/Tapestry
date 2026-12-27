package net.sbo.tapestry.spotify.linux

import java.io.ByteArrayOutputStream

/** Writes values the way D-Bus wants them: little endian, and each number starts at a multiple of its own size. */
internal class DBusWriter {
    private val out = ByteArrayOutputStream()

    fun align(size: Int) {
        while (out.size() % size != 0) out.write(0)
    }

    fun byte(value: Int) = out.write(value)

    fun int(value: Int) {
        align(4)
        for (shift in 0..24 step 8) out.write(value ushr shift)
    }

    fun long(value: Long) {
        align(8)
        for (shift in 0..56 step 8) out.write((value ushr shift).toInt())
    }

    fun text(value: String) {
        val bytes = value.toByteArray()
        int(bytes.size)
        raw(bytes)
        out.write(0)
    }

    fun signature(value: String) {
        out.write(value.length)
        raw(value.toByteArray())
        out.write(0)
    }

    fun raw(bytes: ByteArray) = out.write(bytes, 0, bytes.size)

    fun bytes(): ByteArray = out.toByteArray()
}
