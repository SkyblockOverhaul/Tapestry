package net.sbo.tapestry.skyblock.gear

import net.sbo.tapestry.skyblock.area.Area
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class EquipmentPlaceTest {
    @Test
    fun onlyTheRiftAndTheSafariHaveOwnEquipment() {
        assertEquals(EquipmentPlace.RIFT, EquipmentPlace.of(Area.RIFT))
        assertEquals(EquipmentPlace.SAFARI, EquipmentPlace.of(Area.SAFARI))
        for (area in Area.entries - Area.RIFT - Area.SAFARI + null) assertEquals(EquipmentPlace.USUAL, EquipmentPlace.of(area))
    }

    @Test
    fun oldFilesStillCount() {
        assertEquals("2", EquipmentPlace.USUAL.key(2))
        assertEquals(12, EquipmentPlace.entries.flatMap { place -> List(4, place::key) }.distinct().size)
    }
}
