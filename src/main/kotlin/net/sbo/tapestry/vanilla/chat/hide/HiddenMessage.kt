package net.sbo.tapestry.vanilla.chat.hide

import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

/**
 * One rule of the chat hider. A simple text has to match the whole message, where `*` stands for anything and `#` for any number. A regex
 * only has to be found somewhere in it. Upper and lower case are the same for both.
 */
internal data class HiddenMessage(val text: String, val regex: Boolean = false, val on: Boolean = true) {
    private val pattern: Pattern? = try {
        Pattern.compile(if (regex) text else simple(text), Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE or Pattern.DOTALL)
    } catch (_: PatternSyntaxException) {
        null
    }

    private var strikes = 0

    val valid get() = pattern != null

    /** A regex that ran out of steps several times is no longer asked, else each new wrap of the chat would take seconds. */
    val slow get() = strikes >= MAX_STRIKES

    /** True for a rule that would leave an empty chat, like a single `*`. */
    val everything get() = matches("") || matches("~")

    fun matches(message: String): Boolean {
        if (slow) return false
        val matcher = pattern?.matcher(Limited(message)) ?: return false
        return try {
            if (regex) matcher.find() else matcher.matches()
        } catch (_: TooSlowException) {
            strikes++
            false
        } catch (_: StackOverflowError) {
            strikes++
            false
        }
    }

    /** A regex can need longer than the universe exists for one line. It stops after a while, so a bad one never freezes the game. */
    private class Limited(private val text: String, private val budget: IntArray = intArrayOf(MAX_STEPS)) : CharSequence {
        override val length get() = text.length

        override fun get(index: Int): Char {
            if (--budget[0] < 0) throw TooSlowException()
            return text[index]
        }

        override fun subSequence(startIndex: Int, endIndex: Int) = Limited(text.substring(startIndex, endIndex), budget)
        override fun toString() = text
    }

    private class TooSlowException : RuntimeException(null, null, false, false)

    companion object {
        const val MAX_LENGTH = 300
        private const val MAX_STEPS = 200_000
        private const val MAX_STRIKES = 3
        private const val NUMBER = """(?:#|\d[\d.,]*[kmb]?)"""
        private const val SPECIAL = "\\.[]{}()+?^$|"
        private val signs = Regex("(?<=[*#])|(?=[*#])")
        private val word = Regex("""\w+""")
        private val number = Regex("""\d(?:[\d.,]*\d)?""")

        private fun simple(text: String) = buildString {
            for (part in text.split(signs)) append(when (part) {
                "*" -> ".*"
                "#" -> NUMBER
                else -> Pattern.quote(part)
            })
        }

        /** The regex that does the same as a simple text, as a start for own changes. */
        fun toRegex(text: String) = buildString {
            append('^')
            for (char in text) append(when (char) {
                '*' -> ".*"
                '#' -> """[\d.,]+[kmb]?"""
                in SPECIAL -> "\\" + char
                else -> char.toString()
            })
            append('$')
        }

        /** The simple text for all messages like this one, whatever numbers and player [names] they have. */
        fun suggest(message: String, names: Collection<String>): String {
            val words = names.filterTo(HashSet()) { it.length >= 3 }
            val open = word.replace(message) { if (it.value in words) "*" else it.value }
            val text = number.replace(open, "#")
            return if (text.length > MAX_LENGTH) text.take(MAX_LENGTH - 1) + "*" else text
        }
    }
}
