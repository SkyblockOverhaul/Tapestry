package net.sbo.tapestry.data

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PresetTest {
    @Test
    fun everyPresetIsAValidLayoutWithoutPictures() {
        for (preset in Preset.entries) {
            val file = checkNotNull(javaClass.getResourceAsStream("/assets/tapestry/presets/${preset.name.lowercase()}.json"))
            val template = HudTemplate.read(file.use { it.readAllBytes() })
            assertTrue(template.elements.isNotEmpty())
            assertTrue(template.images().isEmpty())
            assertFalse(template.elements.values.any { it.locked })
        }
    }
}
