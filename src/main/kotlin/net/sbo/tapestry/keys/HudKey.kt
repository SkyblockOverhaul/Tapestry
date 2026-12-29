package net.sbo.tapestry.keys

/** One action or one element. Repeated key events never count as a second press. */
internal class HudKey(val id: String, val title: String, val element: Boolean = false, val toggle: Boolean = false) {
    var name = ""
        private set
    private var down = false
    private var latched = false
    private var clicks = 0

    val visible get() = name.isEmpty() || if (toggle) latched else down

    fun assign(next: String) {
        name = next
        reset()
    }

    fun reset() {
        down = false
        latched = false
        clicks = 0
    }

    fun set(pressed: Boolean) {
        if (down == pressed) return
        down = pressed
        if (!pressed) return
        if (!element) clicks++ else if (toggle) latched = !latched
    }

    fun consumeClick(): Boolean {
        if (clicks == 0) return false
        clicks--
        return true
    }
}
