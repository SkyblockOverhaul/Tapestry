package net.sbo.tapestry.twitch.emote

import com.google.gson.JsonParser
import net.sbo.tapestry.twitch.message.TwitchPart
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class SevenTvEmoteTest {
    private val clap = SevenTvEmote("Clap", "7tv-A-2x", false, 1)
    private val pet = SevenTvEmote("PETPET", "7tv-B-2x", true, 1)
    private val known = listOf(clap, pet).associateBy { it.name }

    private fun split(vararg parts: TwitchPart, from: Int = 0) = SevenTvEmote.split(parts.toList(), from, known)

    @Test
    fun replacesWholeWords() {
        assertEquals(listOf(TwitchPart("nice "), TwitchPart("Clap", clap.key), TwitchPart(" Clapper clap")), split(TwitchPart("nice Clap Clapper clap")))
        val parts = listOf(TwitchPart("nothing here"), TwitchPart("Kappa", "25"))
        assertSame(parts, SevenTvEmote.split(parts, 0, known))
        assertEquals(listOf(TwitchPart("Clap subscribed"), TwitchPart(" "), TwitchPart("Clap", clap.key)),
            split(TwitchPart("Clap subscribed"), TwitchPart(" Clap"), from = 1))
    }

    @Test
    fun stacksOverlays() {
        assertEquals(listOf(TwitchPart("Clap", clap.key), TwitchPart("PETPET", pet.key, true), TwitchPart(" hi")), split(TwitchPart("Clap  PETPET hi")))
        assertEquals(listOf(TwitchPart("Kappa", "25"), TwitchPart("PETPET", pet.key, true)), split(TwitchPart("Kappa", "25"), TwitchPart(" PETPET")))
        assertEquals(listOf(TwitchPart("hi "), TwitchPart("PETPET", pet.key)), split(TwitchPart("hi PETPET")))
    }

    @Test
    fun picksASizeThatFits() {
        fun entry(id: String, frames: Int) = """{"name":"$id","flags":1,"data":{"id":"$id","host":{"files":[
            {"name":"1x.webp","width":32,"height":32,"frame_count":$frames},{"name":"2x.webp","width":64,"height":64,"frame_count":$frames}]}}}"""
        val json = """{"emotes":[${entry("a", 1)},${entry("b", 200)},${entry("c", 900)},${entry("../d", 1)},{"name":"broken"}]}"""
        val list = SevenTvEmote.list(JsonParser.parseString(json).asJsonObject)
        assertEquals(listOf("7tv-a-2x", "7tv-b-1x", "7tv-c-2x_static"), list.map { it.key })
        assertEquals("https://cdn.7tv.app/emote/c/2x_static.webp", SevenTvEmote.link(list[2].key))
        assertEquals(emptyList<SevenTvEmote>(), SevenTvEmote.list(null))
    }
}
