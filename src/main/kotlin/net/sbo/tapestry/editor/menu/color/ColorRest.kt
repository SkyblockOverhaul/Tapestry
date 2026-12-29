package net.sbo.tapestry.editor.menu.color

/**
 * Remembers the color the other places have while a picker is open. It stays behind when the user turns [everywhere] off and picks another one.
 *
 * @param rest The color at the opening of the picker.
 */
internal class ColorRest(private var rest: String, everywhere: Boolean) {
    var everywhere = everywhere
        private set

    /** The color to replace in all places, or null when only the picked place changes. */
    fun pick(to: String): String? = if (everywhere) rest.also { rest = to } else null

    /** Turns [everywhere] on or off. Returns the color the other places have to give up for [current], or null when they have it. */
    fun switch(current: String): String? {
        everywhere = !everywhere
        return if (everywhere && rest != current) pick(current) else null
    }
}
