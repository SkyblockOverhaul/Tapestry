package net.sbo.tapestry.skyblock.text

/** The codes the editor offers for own texts, shown in their own look. */
internal enum class CodeChoice(letter: Char, title: String) {
    RED('c', "Red"),
    GOLD('6', "Gold"),
    YELLOW('e', "Yellow"),
    GREEN('a', "Green"),
    DARK_GREEN('2', "Dark green"),
    AQUA('b', "Aqua"),
    DARK_AQUA('3', "Dark aqua"),
    BLUE('9', "Blue"),
    DARK_BLUE('1', "Dark blue"),
    PINK('d', "Pink"),
    PURPLE('5', "Purple"),
    DARK_RED('4', "Dark red"),
    WHITE('f', "White"),
    GRAY('7', "Gray"),
    DARK_GRAY('8', "Dark gray"),
    BLACK('0', "Black"),
    BOLD('l', "Bold"),
    ITALIC('o', "Italic"),
    UNDERLINE('n', "Underlined"),
    STRIKE('m', "Crossed out"),
    RESET('r', "Normal");

    val code = "&$letter"
    val label = ColorCodes.SIGN.toString() + letter + title + ColorCodes.SIGN + "r $code"
}
