package net.sbo.tapestry.api

import net.minecraft.util.FormattedCharSequence

/** Optional integration. A host can contribute overlays and optionally override the master switch. */
interface TapestryHost {
    val sourceLabel: String? get() = null
    val enabled: Boolean? get() = null

    /** A host setting that keeps Tapestry off right now, or null. The enable controls show it and stay disabled. */
    val blockedReason: String? get() = null

    /**
     * Optional override to store the master switch in host settings.
     * Return false to let Tapestry persist the switch in its own settings file.
     */
    fun switchTo(on: Boolean): Boolean = false

    /** Called before Tapestry switches on or off when Tapestry owns the switch. */
    fun onSwitch(on: Boolean) = Unit
    fun createEditor(): HudEditorScreen = HudEditorScreen(checkNotNull(Tapestry.editor))
    fun migrate(): Pair<EditorSettings, Map<String, HudLayout>> = EditorSettings(vanilla = true) to emptyMap()
    fun whenReady(activate: () -> Unit) = activate()
    fun activate() = Unit

    /**
     * Styles of every element by editor id. Runs before [activate] and after every style change, live while a slider moves.
     * A host reads the entries of its own [EditorTarget.styleParts] here and keeps the result, so drawing never looks them up.
     */
    fun onStyles(styles: Map<String, ElementStyle>) = Unit

    /** Hand over moved positions now, because the layout is about to be shared. */
    fun flush() = Unit

    /**
     * The current colors of a chat line the host animates, or null for every other line. Asked ten times per second for the
     * visible lines of the custom chat, because that one does not draw through the Minecraft font. The text must stay the same.
     */
    fun animatedText(text: FormattedCharSequence): FormattedCharSequence? = null
}
