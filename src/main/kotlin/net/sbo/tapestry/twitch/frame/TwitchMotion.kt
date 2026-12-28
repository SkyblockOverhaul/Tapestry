package net.sbo.tapestry.twitch.frame

import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.style.ElementLook

/** How messages come and go in the Twitch frame. It only picks CSS animations of skyblock.css, WeaveUI plays them. */
internal class TwitchMotion {
    private var coming: String? = null
    private var going = OFF
    private var fade = DEFAULT_FADE

    var stay: Long? = null
        private set

    private var example = ""
    private var exampleRevision = -1

    fun read(look: ElementLook, part: String) {
        val nextComing = look.value(part, StyleProp.TWITCH_IN) ?: DEFAULT_IN
        val nextGoing = look.value(part, StyleProp.TWITCH_OUT) ?: DEFAULT_OUT
        val nextFade = look.length(part, StyleProp.TWITCH_OUT_TIME) ?: DEFAULT_FADE
        val before = coming
        val changed = when {
            before == null -> null
            nextComing != before -> comes(nextComing)
            nextGoing != going || nextFade != fade -> goes(nextGoing, nextFade * 1000L, false)
            else -> null
        }
        if (changed != null) {
            example = changed
            exampleRevision = look.revision
        }
        coming = nextComing
        going = nextGoing
        fade = nextFade
        stay = (look.value(part, StyleProp.TWITCH_FADE) ?: DEFAULT_STAY).toLongOrNull()?.times(1000L)?.takeIf { it > 0L }
    }

    private fun fading(stay: Long) = if (going == OFF) 0L else minOf(fade * 1000L, stay / 2)

    /** When a message that arrived [at] changes next: the start or the end of its way out, or the end of time when it stays forever. */
    fun nextChange(at: Long, now: Long): Long {
        val stay = stay ?: return Long.MAX_VALUE
        val leaves = at + stay - fading(stay)
        return if (now < leaves) leaves else at + stay
    }

    private fun out(kind: String, at: Long, now: Long): String {
        val stay = stay ?: return ""
        val fading = fading(stay)
        return if (now < at + stay - fading) "" else goes(kind, fading, true)
    }

    /** The animation of one message. With [still] no message goes away, like in the open chat. */
    fun css(at: Long, now: Long, still: Boolean): String {
        val out = if (still) "" else out(going, at, now)
        return out.ifEmpty { if (now - at < FRESH_MS) comes(coming ?: OFF) else "" }
    }

    fun frame(at: Long, now: Long): String = if (going == OFF) "" else out("fade", at, now)

    fun example(look: ElementLook): String = if (look.revision == exampleRevision) example else ""

    private fun comes(kind: String) = if (kind == OFF) "" else "animation: tapestry-in-$kind 0.25s ease-out;"

    private fun goes(kind: String, millis: Long, stays: Boolean) =
        if (kind == OFF) "" else "animation: tapestry-out-$kind ${millis}ms ease-in${if (stays) " forwards" else ""};"

    companion object {
        const val DEFAULT_IN = "rise"
        const val DEFAULT_OUT = "fade"
        const val DEFAULT_STAY = "30"
        const val DEFAULT_FADE = 3
        private const val OFF = "off"
        private const val FRESH_MS = 1000L
    }
}
