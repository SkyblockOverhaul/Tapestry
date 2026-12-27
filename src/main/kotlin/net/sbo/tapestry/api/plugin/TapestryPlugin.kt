package net.sbo.tapestry.api.plugin

/**
 * The way for other mods to show their HUD elements in the Tapestry editor. No WeaveUI and no Kotlin needed.
 * Name the class in `fabric.mod.json` under the entry point `tapestry`. Only Tapestry loads that entry point, so the class never runs
 * without Tapestry and the mod needs no check for it.
 *
 * ```json
 * "entrypoints": {
 *   "tapestry": ["com.example.ExampleTapestry"]
 * }
 * ```
 *
 * One element that Tapestry places and the mod draws, in Kotlin:
 *
 * ```kotlin
 * class ExampleTapestry : TapestryPlugin {
 *     override fun register(hud: TapestryHud) {
 *         hud.element("timer", "Timer")
 *             .size({ Timer.width }, { 12 })
 *             .draw { ctx -> Timer.draw(ctx) }
 *             .managed { on -> Timer.drawnByTapestry = on }
 *     }
 * }
 * ```
 *
 * The same for a mod that keeps its own drawing and its own config, in Java:
 *
 * ```java
 * public final class ExampleTapestry implements TapestryPlugin {
 *     @Override
 *     public void register(TapestryHud hud) {
 *         hud.element("timer", "Timer")
 *             .size(() -> Timer.width, () -> 12)
 *             .position(() -> Config.x, () -> Config.y, () -> Config.scale, Config::move);
 *     }
 * }
 * ```
 *
 * An exception in here is logged with the name of the mod and the game goes on. Elements described before it stay.
 */
fun interface TapestryPlugin {
    /** Runs once on the client thread after every mod started, also while Tapestry is turned off. Keep [hud] to add or remove elements later. */
    fun register(hud: TapestryHud)
}
