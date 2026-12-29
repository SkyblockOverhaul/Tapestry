package net.sbo.tapestry.data

import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class ProfileFileTest {
    class Box {
        var amount = 0
    }

    @TempDir
    lateinit var folder: Path

    private fun open(file: Path, seen: MutableList<String> = ArrayList()) = ProfileFile(file, Box::class.java, ::Box, { seen += it.get("extra").asString }) { require(it.amount >= 0) }

    @Test
    fun readsEveryProfileAndWhatStandsBeside() {
        val file = Files.writeString(folder.resolve("a.json"), """{"profile": "Apple", "profiles": {"Apple": {"amount": 3}, "Pear": {"amount": 5}}, "extra": "x"}""")
        val seen = ArrayList<String>()
        val values = open(file, seen)
        assertEquals(listOf("Apple", "3", "x"), listOf(values.profile, values.value.amount.toString(), seen.single()))
        assertTrue(values.use("Pear"))
        assertEquals(5, values.value.amount)
        assertFalse(values.use("Pear"))
    }

    @Test
    fun aBrokenFileIsKeptAndGivesNothing() {
        val file = Files.writeString(folder.resolve("b.json"), """{"profile": "Apple", "profiles": {"Apple": {"amount": 3}, "Pear": {"amount": -1}}, "extra": "x"}""")
        assertEquals(0, open(file).value.amount)
        assertFalse(Files.exists(file))
        assertTrue(Files.exists(folder.resolve("b.json.broken")))
    }

    @Test
    fun theFirstNameTakesWhatWasSeenBefore() {
        val values = open(folder.resolve("none.json"))
        values.value.amount = 7
        assertTrue(values.use("Apple"))
        assertEquals(7, values.value.amount)
    }
}
