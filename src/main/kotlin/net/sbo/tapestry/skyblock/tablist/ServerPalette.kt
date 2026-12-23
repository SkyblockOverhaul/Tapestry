package net.sbo.tapestry.skyblock.tablist

import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import java.io.IOException

/**
 * The SkyBlock resource pack of Hypixel swaps the vanilla chat colors for softer ones inside its text shader.
 * WeaveUI draws its own fonts without that shader, so the same swaps are read from the pack and applied to the text.
 * Without the pack nothing changes. Read when the tab list opens and after a world change, never per frame.
 */
internal object ServerPalette {
    private val file = Identifier.parse("minecraft:shaders/include/modify_vanilla_color.glsl")
    private val swap = Regex("""case\s+0x([0-9A-Fa-f]{6})\s*:\s*return\s+getModifiedNormalColor\(\s*0x([0-9A-Fa-f]{6})""")
    private var colors: Map<Int, Int> = emptyMap()
    private var world: Any? = null

    /** Counts the changes, so a cached document knows when to build again. */
    var revision = 0
        private set

    /** Reads the pack again after a world change. Costs one comparison per frame. */
    fun follow(level: Any?) {
        if (level === world) return
        world = level
        reload()
    }

    /** Returns true when the colors changed. */
    fun reload(): Boolean {
        val next = try {
            Minecraft.getInstance().resourceManager.getResource(file).map { resource -> parse(resource.openAsReader().use { it.readText() }) }.orElse(emptyMap())
        } catch (_: IOException) {
            emptyMap()
        }
        if (next == colors) return false
        colors = next
        revision++
        return true
    }

    fun parse(shader: String): Map<Int, Int> =
        swap.findAll(shader).associate { it.groupValues[1].toInt(16) to it.groupValues[2].toInt(16) }

    fun of(color: Int) = colors[color] ?: color
}
