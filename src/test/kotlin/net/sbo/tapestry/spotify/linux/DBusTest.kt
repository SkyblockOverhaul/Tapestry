package net.sbo.tapestry.spotify.linux

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class DBusTest {
    private fun read(signature: String, write: DBusWriter.() -> Unit) =
        DBusReader(ByteBuffer.wrap(DBusWriter().apply(write).bytes()).order(ByteOrder.LITTLE_ENDIAN)).values(signature)

    @Test
    fun readsWhatItWrites() {
        assertEquals(listOf("Song \u00e4", 5_000_000_000L, 7), read("sxi") { text("Song \u00e4"); long(5_000_000_000L); int(7) })
        assertEquals(listOf(true, "x"), read("vs") { signature("b"); int(1); text("x") })
    }

    @Test
    fun readsListsAndMaps() {
        assertEquals(listOf(listOf(1, 2), "end"), read("ais") { int(8); int(1); int(2); text("end") })
        assertEquals(listOf(emptyList<Any>(), emptyMap<Any, Any>(), "end"), read("a(yv)a{sv}s") { int(0); align(8); int(0); align(8); text("end") })
        assertEquals(listOf(mapOf("a" to 3)), read("a{sv}") { int(14); align(8); text("a"); signature("i"); int(3) })
    }

    @Test
    fun refusesBrokenLengths() {
        assertThrows(RuntimeException::class.java) { read("s") { int(900) } }
        assertThrows(RuntimeException::class.java) { read("ai") { int(900) } }
    }

    @Test
    fun findsTheSocket() {
        assertEquals(Path.of("/run/user/1000/bus"), DBus.address("unix:path=/run/user/1000/bus,guid=ab", null))
        assertEquals(Path.of("/tmp/a b"), DBus.address("unix:abstract=/tmp/x;unix:path=/tmp/a%20b", "/run/user/1"))
        assertEquals(Path.of("/run/user/1/bus"), DBus.address("unix:abstract=/tmp/x", "/run/user/1"))
        assertNull(DBus.address(null, null))
    }

    @Test
    fun onlyLoadsPicturesOfSpotify() {
        assertEquals("https://i.scdn.co/image/ab67616d0000b273", MprisPlayer.pictureLink("https://open.spotify.com/image/ab67616d0000b273"))
        assertNull(MprisPlayer.pictureLink("http://127.0.0.1/image/ab67616d0000b273"))
        assertNull(MprisPlayer.pictureLink("https://i.scdn.co/image/../ab67616d0000b273"))
        assertNull(MprisPlayer.pictureLink("file:///home/me/cover.png"))
    }
}
