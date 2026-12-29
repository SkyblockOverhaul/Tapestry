package net.sbo.tapestry.element.effect

/** The world behind the HUD, once for a blurred frame and once clearer for glass, where a strong blur would hide how the edges bend it. */
internal object WorldBlur {
    val soft = WorldCopy("world_blur", 4)
    val glass = WorldCopy("world_glass", 2)

    /** Runs once per frame between the world and the GUI. */
    @JvmStatic
    fun render() {
        soft.render()
        glass.render()
    }
}
