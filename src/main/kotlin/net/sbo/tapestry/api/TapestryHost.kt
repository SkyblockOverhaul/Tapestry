package net.sbo.tapestry.api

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
}
