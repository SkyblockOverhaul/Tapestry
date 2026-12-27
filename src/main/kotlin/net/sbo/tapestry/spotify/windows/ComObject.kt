package net.sbo.tapestry.spotify.windows

import com.sun.jna.Function
import com.sun.jna.Pointer
import com.sun.jna.ptr.ByteByReference
import com.sun.jna.ptr.FloatByReference
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.LongByReference
import com.sun.jna.ptr.PointerByReference

/**
 * One object of Windows. A slot is the place of a function in its interface. The first six belong to every interface of the Windows Runtime,
 * the first three to every older one. The functions follow in the order of the Windows metadata.
 *
 * Each object holds memory of Windows until [close], also the ones other calls return.
 */
internal class ComObject(val raw: Pointer) : AutoCloseable {
    private fun invoke(slot: Int, vararg args: Any?): Int =
        Function.getFunction(raw.getPointer(0).getPointer(slot * Native.POINTER)).invokeInt(arrayOf(raw, *args))

    private fun call(slot: Int, vararg args: Any?) = WinRt.check(invoke(slot, *args), "Slot $slot")

    fun set(slot: Int, vararg args: Any?) = call(slot, *args)

    private fun pointer(slot: Int, vararg args: Any?): Pointer? {
        val result = PointerByReference()
        call(slot, *args, result)
        return result.value
    }

    fun find(slot: Int, vararg args: Any?): ComObject? = pointer(slot, *args)?.let(::ComObject)

    fun get(slot: Int, vararg args: Any?): ComObject = find(slot, *args) ?: throw WinRtException("Slot $slot gave nothing")

    fun text(slot: Int): String = WinRt.take(pointer(slot))

    /** Like [text] for the older interfaces, which use another kind of string. */
    fun words(slot: Int): String = WinRt.takeWords(pointer(slot))

    fun int(slot: Int): Int = IntByReference().also { call(slot, it) }.value

    fun float(slot: Int): Float = FloatByReference().also { call(slot, it) }.value

    fun long(slot: Int): Long = LongByReference().also { call(slot, it) }.value

    fun flag(slot: Int): Boolean = ByteByReference().also { call(slot, it) }.value.toInt() != 0

    fun bytes(slot: Int, size: Int): ByteArray = pointer(slot)?.getByteArray(0, size) ?: ByteArray(0)

    fun cast(id: String): ComObject = get(Native.QUERY, WinRt.guid(id))

    /** Waits until this operation is done. Its result can be read after that. */
    fun await(): ComObject {
        cast(ASYNC_INFO).use { info ->
            val end = System.nanoTime() + TIMEOUT_NS
            while (true) {
                when (val status = info.int(ASYNC_STATUS)) {
                    RUNNING -> if (System.nanoTime() > end) throw WinRtException("No answer from Windows") else Thread.sleep(WAIT_MS)
                    DONE -> return this
                    else -> throw WinRtException("Operation ended with status $status")
                }
            }
        }
    }

    override fun close() {
        invoke(Native.RELEASE)
    }

    private object Native {
        const val POINTER = 8L
        const val QUERY = 0
        const val RELEASE = 2
    }

    private companion object {
        const val ASYNC_INFO = "00000036-0000-0000-c000-000000000046"
        const val ASYNC_STATUS = 7
        const val RUNNING = 0
        const val DONE = 1
        const val WAIT_MS = 5L
        const val TIMEOUT_NS = 3_000_000_000L
    }
}
