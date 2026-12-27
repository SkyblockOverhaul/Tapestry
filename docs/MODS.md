# Show your HUD elements in Tapestry

Your mod does not need WeaveUI, Kotlin, mixins or a check whether Tapestry is installed. You add one class and one line in `fabric.mod.json`.

## 1. Entry point

```json
"entrypoints": {
  "tapestry": ["com.example.ExampleTapestry"]
}
```

Only Tapestry loads this entry point. Without Tapestry the class is never touched.

## 2. Dependency

Tapestry is a mod of its own on Modrinth, like Fabric Language Kotlin. Players install it, your mod never bundles it.
Compile against the Modrinth release:

```gradle
repositories {
    exclusiveContent {
        forRepository { maven { url = "https://api.modrinth.com/maven" } }
        filter { includeGroup "maven.modrinth" }
    }
}

dependencies {
    compileOnly "maven.modrinth:tapestry:<version>"
}
```

Name it in `fabric.mod.json` so launchers can offer it. Your mod still runs without it:

```json
"suggests": {
  "tapestry": "*"
}
```

## 3. Elements

There are two ways. Use one per element.

### Your mod keeps drawing: `position`

The quickest way for a mod with its own overlays and its own position config. Tapestry only reads and writes that position. Your drawing code, your config and your own editor stay as they are.

```java
public final class ExampleTapestry implements TapestryPlugin {
    @Override
    public void register(TapestryHud hud) {
        for (Overlay overlay : Overlays.ALL) {
            hud.element(overlay.id, overlay.name)
                .size(() -> overlay.width, () -> overlay.height)
                .position(() -> overlay.x, () -> overlay.y, () -> overlay.scale, overlay::moveTo)
                .hideable(() -> overlay.hidden, hidden -> overlay.hidden = hidden) // optional
                .visible(() -> overlay.isShown());                                 // optional
        }
    }
}
```

`x` and `y` are the top left corner in GUI pixels. `moveTo(float x, float y, float scale)` runs for every step of a drag, so do not write a file there.

### Tapestry places it: `draw`

Your mod only draws the content at 0, 0. Tapestry adds position, scale, hiding, rules for islands and instances, layout profiles, own places for chat and inventory and a frame with background, border and image.

```java
hud.element("timer", "Timer")
    .size(() -> Timer.width(), () -> 12)
    .draw(ctx -> Timer.draw(ctx))
    .start(() -> Config.x, () -> Config.y, () -> Config.scale) // first place, optional
    .managed(on -> Timer.drawnByTapestry = on)                 // skip your own drawing while true
    .example(ctx -> Timer.drawExample(ctx));                   // sample for the editor, optional
```

`managed` turns false when the user turns Tapestry off. Your mod then draws the element itself again.

### Kotlin

```kotlin
class ExampleTapestry : TapestryPlugin {
    override fun register(hud: TapestryHud) {
        hud.element("timer", "Timer")
            .size({ Timer.width }, { 12 })
            .draw { Timer.draw(it) }
            .managed { Timer.drawnByTapestry = it }
    }
}
```

## Good to know

- The layout is stored under `<mod id>:<element id>`. Never change an id after a release.
- You may keep the `TapestryHud` and call `element` or `remove` later. Use the client thread.
- `hud.openEditor()` opens the Tapestry editor, for a button in your settings.
- Without `visible` an element counts as visible while its size is above zero.
- An element that throws or misses something is dropped alone. The log names the element and the reason.
