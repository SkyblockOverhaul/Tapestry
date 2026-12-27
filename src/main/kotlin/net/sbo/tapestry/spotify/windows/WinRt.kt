package net.sbo.tapestry.spotify.windows

import com.sun.jna.Memory
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import java.util.UUID

/**
 * The few functions of the Windows Runtime that Tapestry needs. They run through JNA, which Minecraft ships, so there is no own native
 * library and no other process.
 */
internal object WinRt {
    private const val MULTI_THREADED = 1

    /** Windows chooses how an object of [create] runs. */
    const val ANY_CONTEXT = 23
    private val combase: NativeLibrary by lazy { NativeLibrary.getInstance("combase") }

    private fun call(name: String, vararg args: Any?) = combase.getFunction(name).invokeInt(args)

    /** Every thread has to call it once before it uses anything else here. */
    fun enter() = check(call("RoInitialize", MULTI_THREADED), "RoInitialize")

    fun leave() {
        combase.getFunction("RoUninitialize").invokeVoid(emptyArray<Any>())
    }

    /** The static functions of a class, like its constructor or its `RequestAsync`. */
    fun factory(type: String, id: String): ComObject {
        val name = PointerByReference()
        check(call("WindowsCreateString", WString(type), type.length, name), type)
        try {
            val result = PointerByReference()
            check(call("RoGetActivationFactory", name.value, guid(id), result), type)
            return ComObject(result.value)
        } finally {
            call("WindowsDeleteString", name.value)
        }
    }

    /** A new object of an older class, which has an id in place of a name. */
    fun create(type: String, id: String): ComObject {
        val result = PointerByReference()
        check(call("CoCreateInstance", guid(type), null, ANY_CONTEXT, guid(id), result), type)
        return ComObject(result.value)
    }

    fun takeWords(text: Pointer?): String {
        if (text == null) return ""
        try {
            return text.getWideString(0)
        } finally {
            combase.getFunction("CoTaskMemFree").invokeVoid(arrayOf(text))
        }
    }

    /** Reads a string and frees it. Windows gives null for an empty one. */
    fun take(text: Pointer?): String {
        if (text == null) return ""
        try {
            val length = IntByReference()
            val chars = combase.getFunction("WindowsGetStringRawBuffer").invokePointer(arrayOf(text, length))
            return String(chars.getCharArray(0, length.value))
        } finally {
            call("WindowsDeleteString", text)
        }
    }

    fun guid(text: String): Memory {
        val id = UUID.fromString(text)
        val high = id.mostSignificantBits
        return Memory(16).apply {
            setInt(0, (high ushr 32).toInt())
            setShort(4, (high ushr 16).toShort())
            setShort(6, high.toShort())
            setLong(8, java.lang.Long.reverseBytes(id.leastSignificantBits))
        }
    }

    fun check(result: Int, step: String) {
        if (result < 0) throw WinRtException("$step failed with 0x${Integer.toHexString(result)}")
    }
}
