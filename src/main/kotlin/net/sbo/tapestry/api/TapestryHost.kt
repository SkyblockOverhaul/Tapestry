package net.sbo.tapestry.api

import net.minecraft.client.multiplayer.PlayerInfo
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.util.FormattedCharSequence
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.ElementStyle

/**
 * Optional integration of a mod that bundles Tapestry. Every member has a default, so a host only overrides what it needs.
 *
 * Register it once with [Tapestry.attach]. From then on Tapestry no longer starts on its own: the host calls [Tapestry.init] when the
 * account is known. All methods run on the client thread.
 *
 * ```kotlin
 * object MyHost : TapestryHost {
 *     override val sourceLabel = "My mod"
 *     override fun createEditor() = MyEditorScreen()
 *     override fun activate() = overlays.forEach(Tapestry::register)
 * }
 * ```
 */
interface TapestryHost {
    /** The name of the source button that turns the overlays of the host on and off in the editor. Null shows no button. */
    val sourceLabel: String? get() = null

    /** The master switch when the host stores it, else null. Null lets Tapestry use its own. */
    val enabled: Boolean? get() = null

    /** A host setting that keeps Tapestry off right now, or null. The enable controls show it and stay disabled. */
    val blockedReason: String? get() = null

    /**
     * Lets the host store the master switch in its own settings.
     *
     * @return True when the host took over. It then has to call [Tapestry.init] itself. With false Tapestry stores the switch.
     */
    fun switchTo(on: Boolean): Boolean = false

    /** Called before Tapestry switches on or off when Tapestry owns the switch. */
    fun onSwitch(on: Boolean) = Unit

    fun createEditor(): HudEditorScreen = HudEditorScreen(checkNotNull(Tapestry.editor))

    /**
     * The layout an account starts with when it has none yet. This is the place to hand over the old positions of the host.
     *
     * @return The start settings, see [EditorSettings.of], and the placement of every overlay by its source id.
     */
    fun migrate(): Pair<EditorSettings, Map<String, HudLayout>> = EditorSettings(vanilla = true) to emptyMap()

    /** The layout is loaded. Call [activate] to turn Tapestry on, now or later when the host is in the middle of something. */
    fun whenReady(activate: () -> Unit) = activate()

    /**
     * Tapestry is on and a layout is active. Runs after the start and after every profile switch. All sources are gone by then, so register
     * them again with [Tapestry.register] and read their places with [Tapestry.layout].
     */
    fun activate() = Unit

    /**
     * Hands over the changed styles by editor id, before [activate] and after every change of the settings, live while a slider moves.
     * A host reads the entries of its own [EditorTarget.styleParts] here and keeps the result, so drawing never looks them up.
     */
    fun onStyles(styles: Map<String, ElementStyle>) = Unit

    fun flush() = Unit

    /**
     * A chat line the host animates as it looks right now, or null for every other line. The custom chat asks every frame for its visible
     * lines, because it does not draw through the Minecraft font. The same object as before means nothing moved since.
     */
    fun animatedText(text: FormattedCharSequence): FormattedCharSequence? = null

    /**
     * The custom chat stacks a repeated message. A host that animates [message] has to follow, because the chat now draws [shown], the same
     * text with [counter] behind it.
     */
    fun repeated(message: Component, shown: Component, counter: Component) = Unit

    /** How many pixels lower the characters of a style sit, for hosts that move characters through fonts. 0 for any other style. */
    fun dropOf(style: Style): Int = 0

    /** True while the host moves the colors of a player list entry. The custom tab list then reads its name many times per second. */
    fun animatesTab(info: PlayerInfo): Boolean = false
}
