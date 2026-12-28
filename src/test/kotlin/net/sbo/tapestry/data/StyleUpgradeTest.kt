package net.sbo.tapestry.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class StyleUpgradeTest {
    @Test
    fun theLevelOfThePetLeavesItsName() {
        val old = mapOf("tapestry:pet" to mapOf("petName" to mapOf("showLevel" to "false", "petEndless" to "true", "size" to "12"), "bar" to mapOf("height" to "4")))
        val next = StyleUpgrade.of(old)
        assertEquals(mapOf(
            "petName" to mapOf("size" to "12"), "bar" to mapOf("height" to "4"), "petLevel" to mapOf("musicLine" to "false", "petEndless" to "true")
        ), next["tapestry:pet"])
        assertSame(next, StyleUpgrade.of(next))
    }
}
