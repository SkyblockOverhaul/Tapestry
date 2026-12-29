package net.sbo.tapestry.editor.move

import java.lang.reflect.Proxy
import net.sbo.tapestry.api.editor.EditorTarget
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AreaSelectTest {
    private fun target(x: Float, y: Float, width: Float, height: Float) =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(EditorTarget::class.java)) { self, method, args ->
            when (method.name) {
                "getRenderX" -> x
                "getRenderY" -> y
                "getDrawnWidth" -> width
                "getDrawnHeight" -> height
                "equals" -> self === args[0]
                "hashCode" -> System.identityHashCode(self)
                else -> null
            }
        } as EditorTarget

    private val near = target(10f, 10f, 10f, 10f)
    private val far = target(100f, 100f, 10f, 10f)
    private val frame = target(0f, 0f, 200f, 200f)

    @Test
    fun takesWhatTheAreaTouchesInEveryDirection() {
        val area = AreaSelect()
        area.press(50.0, 50.0)
        assertTrue(area.drag(15.0, 15.0, listOf(near, far)) { true })
        assertEquals(listOf(near), area.targets)
        area.drag(105.0, 105.0, listOf(near, far)) { true }
        assertEquals(listOf(far), area.targets)
        assertTrue(area.release())
        assertEquals(listOf(far), area.targets)
    }

    @Test
    fun aFrameAroundTheStartStaysOut() {
        val area = AreaSelect()
        area.press(5.0, 5.0)
        area.drag(150.0, 150.0, listOf(frame, near, far)) { it !== far }
        assertEquals(listOf(near), area.targets)
    }

    @Test
    fun aClickSelectsNoArea() {
        val area = AreaSelect()
        assertFalse(area.drag(5.0, 5.0, listOf(near)) { true })
        area.press(9.0, 9.0)
        area.drag(11.0, 11.0, listOf(near)) { true }
        assertFalse(area.release())
        assertTrue(area.targets.isEmpty())
    }
}
