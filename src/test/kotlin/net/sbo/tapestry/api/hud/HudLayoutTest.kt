package net.sbo.tapestry.api.hud

import kotlin.jvm.internal.DefaultConstructorMarker
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Hosts like SBO are built against an older Tapestry and call the forms from before the layers. */
class HudLayoutTest {
    private val float = Float::class.javaPrimitiveType
    private val flag = Boolean::class.javaPrimitiveType
    private val int = Int::class.javaPrimitiveType
    private val old = arrayOf(Anchor::class.java, float, float, float, float, flag, flag, Map::class.java, float, float)

    @Test
    fun keepsTheFormsOlderHostsCall() {
        val type = HudLayout::class.java
        assertDoesNotThrow { type.getConstructor(*old) }
        assertDoesNotThrow { type.getConstructor(*old, int, DefaultConstructorMarker::class.java) }
        assertDoesNotThrow { type.getMethod("copy\$default", type, *old, int, Any::class.java) }
    }

    @Test
    fun keepsTheLayerInAnOldCopy() {
        val layout = HudLayout(layer = 3)
        val copy = HudLayout::class.java.getMethod("copy", *old).invoke(layout, Anchor.CENTER, 1f, 2f, 1f, 1f, false, false, emptyMap<String, HudLayout>(), 0f, 0f)
        assertEquals(HudLayout(Anchor.CENTER, 1f, 2f, layer = 3), copy)
    }
}
