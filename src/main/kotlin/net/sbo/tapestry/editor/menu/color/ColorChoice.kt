package net.sbo.tapestry.editor.menu.color

import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.style.Rainbow
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.span

internal data class ColorChoice(
    val color: String,
    val automatic: Int,
    val className: String,
    val disabled: Boolean,
    val spread: ColorSpread?,
    val onPick: (String, Boolean) -> Unit
) {
    val rgb get() = Rainbow.isRainbow(color)
    val argb get() = StyleProp.argb(Rainbow.plain(color)) ?: automatic
}

/**
 * A swatch that opens the color picker with the RGB switch below it. RGB is the [Rainbow] of the picked color.
 *
 * @param color The stored value, empty while there is none.
 * @param automatic The ARGB color to show while [color] does not parse.
 * @param spread Lets the user change the color in every place that has it.
 * @param onPick Gets the new stored value. Its second argument is false while the color is still being dragged.
 */
internal fun NodeBuilder.colorChoice(
    color: String,
    automatic: Int = -1,
    className: String = "",
    disabled: Boolean = false,
    spread: ColorSpread? = null,
    onPick: (String, Boolean) -> Unit
) = swatch(ColorChoice(color, automatic, className, disabled, spread, onPick))

private val swatch = component<ColorChoice>("ColorChoice") { choice ->
    var open by useState(false)
    val ref = useElementRef()
    val hex = StyleProp.color(choice.argb)
    button(className = "weaveui-color-input style-color " + choice.className, ref = ref, disabled = choice.disabled, onClick = { open = !open }) {
        span(className = "weaveui-color-swatch" + if (choice.rgb) " rgb" else "", style = if (choice.rgb) null else "background-color: $hex")
        span(className = "weaveui-color-hex") { +if (choice.rgb) "RGB" else hex }
    }
    if (open && !choice.disabled) colorPopover(ColorPopover(choice, ref) { open = false })
}
