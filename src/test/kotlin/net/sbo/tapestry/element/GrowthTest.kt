package net.sbo.tapestry.element

import net.sbo.tapestry.skyblock.gear.EquipmentMenus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GrowthTest {
    @Test
    fun growsAwayFromTheCloserSide() {
        assertEquals(10f, Growth.left(10f, 100f, 140f, 640))
        assertEquals(490f, Growth.left(530f, 100f, 140f, 640))
        assertEquals(560f, Growth.left(530f, 100f, 70f, 640))
        assertEquals(250f, Growth.left(270f, 100f, 140f, 640))
        assertTrue(Growth.toLeft(530f, 100f, 640))
        assertFalse(Growth.toLeft(10f, 100f, 640) || Growth.toLeft(270f, 100f, 640))
    }

    @Test
    fun onlyTheLowerThirdGrowsUpwards() {
        assertEquals(100f, Growth.top(100f, 120f, 150f, 360))
        assertEquals(270f, Growth.top(300f, 40f, 70f, 360))
    }

    @Test
    fun keepsTheChosenSide() {
        assertEquals(530f, Growth.left(530f, 100f, 140f, 640, "left"))
        assertEquals(-30f, Growth.left(10f, 100f, 140f, 640, "right"))
        assertEquals(510f, Growth.left(530f, 100f, 140f, 640, "center"))
        assertEquals(490f, Growth.left(530f, 100f, 140f, 640, "auto"))
        assertEquals(300f, Growth.top(300f, 40f, 70f, 360, "top"))
        assertEquals(70f, Growth.top(100f, 40f, 70f, 360, "bottom"))
        assertTrue(Growth.toLeft(10f, 100f, 640, "right"))
        assertFalse(Growth.toLeft(530f, 100f, 640, "left"))
    }

    @Test
    fun staysWithoutAKnownSize() {
        assertEquals(530f, Growth.left(530f, 0f, 140f, 640))
        assertEquals(530f, Growth.left(530f, 100f, 0f, 640))
        assertEquals(300f, Growth.top(300f, 0f, 70f, 360))
    }

    @Test
    fun knowsTheEquipmentMenus() {
        assertTrue(EquipmentMenus.isSets("(1/3) Equipment Sets"))
        assertFalse(EquipmentMenus.isSets("(1/3) Armor Sets"))
        assertTrue(EquipmentMenus.isStats("Your Equipment and Stats"))
        assertTrue(EquipmentMenus.isStats("Stats & Equipment"))
        assertFalse(EquipmentMenus.isStats("Equipment Sets"))
    }

    @Test
    fun findsTheWornSet() {
        val dyes = List(36) { "air" } + listOf("pink_dye", "gray_dye", "lime_dye") + List(6) { "red_dye" }
        assertEquals(2, EquipmentMenus.wornSet(dyes::get))
        assertEquals(listOf(2, 11, 20, 29), EquipmentMenus.setSlots(2).toList())
        val other = dyes.map { if (it == "lime_dye") "pink_dye" else it }
        assertEquals(-1, EquipmentMenus.wornSet(other::get))
        assertTrue(EquipmentMenus.loaded(other::get))
        assertFalse(EquipmentMenus.loaded(List(45) { "air" }::get))
        assertTrue(EquipmentMenus.placeholder("black_stained_glass_pane", "Slot 2 Necklace"))
        assertFalse(EquipmentMenus.placeholder("player_head", "Molten Necklace"))
    }
}
