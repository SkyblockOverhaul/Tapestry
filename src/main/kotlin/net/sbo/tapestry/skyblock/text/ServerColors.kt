package net.sbo.tapestry.skyblock.text

/** The 16 text colors of Minecraft. */
internal object ServerColors {
    const val CODES = "0123456789abcdef"

    /** In the order of [CODES]. */
    private val values = intArrayOf(
        0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
    )

    /** The code of exactly this color, or null. */
    fun exact(rgb: Int): Char? = values.indexOf(rgb).takeIf { it >= 0 }?.let(CODES::get)

    fun nearest(rgb: Int): Char = exact(rgb) ?: CODES[values.indices.minBy { distance(values[it], rgb) }]

    private fun distance(a: Int, b: Int) = square(a, b, 16) + square(a, b, 8) + square(a, b, 0)

    private fun square(a: Int, b: Int, shift: Int): Int {
        val step = (a shr shift and 255) - (b shr shift and 255)
        return step * step
    }
}
