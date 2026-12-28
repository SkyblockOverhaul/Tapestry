package net.sbo.tapestry.editor.menu.style

import java.lang.reflect.Proxy
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.pet.view.PetLooks
import net.sbo.tapestry.style.Looks
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StyleChangesTest {
    private val target = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(EditorTarget::class.java)) { _, _, _ -> null } as EditorTarget

    private fun changed(part: String, prop: StyleProp, value: String, vararg more: Pair<String, Map<String, String>>) =
        StyleChanges.changed(target, PetLooks.parts.first { it.key == part }, prop, mapOf(part to mapOf(prop.key to value), *more))

    @Test
    fun aDefaultChosenByHandIsNoChange() {
        assertFalse(changed(PetLooks.SHARED, StyleProp.MUSIC_LINE, "false"))
        assertTrue(changed(PetLooks.SHARED, StyleProp.MUSIC_LINE, "true"))
        assertFalse(changed(PetLooks.XP, StyleProp.COLOR, "#D7DBE2FF"))
    }

    @Test
    fun anOwnBarWidthAlwaysCounts() {
        assertTrue(changed(Looks.BAR, StyleProp.WIDTH, PetLooks.BAR_WIDTH.toString()))
    }

    @Test
    fun turningLevelsOffCountsWhileOverflowXpTurnsThemOn() {
        assertFalse(changed(PetLooks.LEVEL, StyleProp.PET_ENDLESS, "false"))
        assertTrue(changed(PetLooks.LEVEL, StyleProp.PET_ENDLESS, "false", PetLooks.XP to mapOf(StyleProp.PET_OVERFLOW.key to "true")))
    }

    @Test
    fun theLevelOfThePetFollowsItsName() {
        val name = PetLooks.NAME to mapOf("shadow" to "outline", "size" to "12")
        assertFalse(changed(PetLooks.LEVEL, StyleProp.SHADOW, "outline", name))
        assertFalse(changed(PetLooks.LEVEL, StyleProp.SIZE, "11", name))
        assertTrue(changed(PetLooks.LEVEL, StyleProp.SHADOW, "true", name))
    }
}
