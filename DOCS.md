# Tapestry Developer Documentation

This document has two parts. The first one is for authors of other mods who want their HUD elements in the Tapestry editor. The second one covers the inside of Tapestry for contributors.

---

## Table of Contents

- [Show Your HUD Elements in Tapestry](#show-your-hud-elements-in-tapestry)
  - [Entry Point](#entry-point)
  - [Dependency](#dependency)
  - [Your Mod Keeps Drawing: position](#your-mod-keeps-drawing-position)
  - [Tapestry Places It: draw](#tapestry-places-it-draw)
  - [Kotlin](#kotlin)
  - [Reference](#reference)
  - [Good to Know](#good-to-know)
- [Host Integration](#host-integration)
- [Building](#building)
- [Project Structure](#project-structure)
- [Minecraft Versions](#minecraft-versions)
- [How the HUD Works](#how-the-hud-works)
- [Styles](#styles)
- [Files](#files)
- [Tests and Checks](#tests-and-checks)
- [Releases](#releases)

---

## Show Your HUD Elements in Tapestry

Your mod does not need WeaveUI, Kotlin, mixins or a check whether Tapestry is installed. You add one class and one line in `fabric.mod.json`.

### Entry Point

```json
"entrypoints": {
  "tapestry": ["com.example.ExampleTapestry"]
}
```

Only Tapestry loads this entry point. Without Tapestry the class is never touched.

### Dependency

Tapestry is a mod of its own on Modrinth, like Fabric Language Kotlin. Let players install it instead of bundling it, then everyone has only one version. Compile against the Modrinth release:

```gradle
repositories {
    exclusiveContent {
        forRepository { maven { url = "https://api.modrinth.com/maven" } }
        filter { includeGroup "maven.modrinth" }
    }
}

dependencies {
    compileOnly "maven.modrinth:tapestry-skyblockoverhaul:<version>"
}
```

A version number has the Minecraft version at its end, like `0.1.0-26.3`. The one for 26.4 and 26.4.1 ends with `-26.4.x`.

Name Tapestry in `fabric.mod.json`, so launchers can offer it. Your mod still runs without it:

```json
"suggests": {
  "tapestry": "*"
}
```

There are two ways to add an element. Use one per element.

### Your Mod Keeps Drawing: position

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

### Tapestry Places It: draw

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

### Reference

Everything is in `net.sbo.tapestry.api.plugin`.

| `TapestryHud` | Description |
|---------------|-------------|
| `active` | True while Tapestry is on |
| `element(id, name)` | Adds an element. The id may have `a-z`, `0-9`, `_`, `-`, `.` and `/`. The same id replaces the old element |
| `remove(id)` | Takes the element off the HUD. Its place stays stored |
| `openEditor()` | Opens the editor, for a button in your settings |

| `TapestryElement` | With | Description |
|-------------------|------|-------------|
| `size(width, height)` | both | The size in GUI pixels at scale 1. Zero while there is nothing to show. Required |
| `position(x, y, scale, move)` | `position` | Reads your position and hands you a new one |
| `hideable(hidden, hide)` | `position` | Lets the user hide the element in Tapestry |
| `draw(draw)` | `draw` | Draws the content at 0, 0. The pose is already moved and scaled |
| `start(x, y, scale)` | `draw` | Where the element starts before the user moves it. Without it that is 10, 10 |
| `managed(managed)` | `draw` | Gets true once Tapestry draws the element and false when it stops |
| `example(draw)` | `draw` | Sample content for the editor while the element is not visible |
| `visible(visible)` | both | False while the element does not show in the game. Without it a size above zero decides |

### Good to Know

- The layout is stored under `<mod id>:<element id>`. Never change an id after a release.
- You may keep the `TapestryHud` and call `element` or `remove` later. Use the client thread.
- Suppliers are asked every frame, so let them only read a field.
- An element that throws or misses something is dropped alone. The log names the element and the reason.

---

## Host Integration

SBO goes one step further than a plugin: its overlays are part of the editor, it owns the switch that turns Tapestry on, and it can hand over old positions. That is what `TapestryHost` in `net.sbo.tapestry.api` is for. There is only one host at a time, so a normal mod should use a plugin.

```kotlin
object MyHost : TapestryHost {
    override val sourceLabel = "My mod"
    override fun createEditor() = MyEditorScreen()
    override fun activate() = overlays.forEach(Tapestry::register)
}

// During client initialization
Tapestry.attach(MyHost)

// Once the account is known
Tapestry.init(uuid)
```

| Class | Role |
|-------|------|
| `Tapestry` | Attaching a host, turning Tapestry on and off, reading and saving layouts |
| `TapestryHost` | What a host can change. Every member has a default |
| `HudEditorScreen` | The editor. A host extends it and draws its overlays in `renderHost` |
| `EditorTarget` | One element the user can select, move and style |
| `HudSource` | An element with a stored layout |
| `StylePart`, `StyleProp` | The settings an element offers in its menu |

The API needs WeaveUI on the compile classpath, because the editor is a WeaveUI screen. Call everything on the client thread.

---

## Building

You need JDK 25.

```
./gradlew build                                           build all versions and run the tests
./gradlew :26.3-fabric:build                              build one version
./gradlew :26.3-fabric:runClient                          start the game
```

The jars land in `build/versions/`.

[WeaveUI](https://github.com/SkyblockOverhaul/SBO-WeaveUI) comes from the SkyblockOverhaul Maven repository. A checkout at `../SBO-WeaveUI` (or `-Pweaveui.dir=...`) is built from source instead.

---

## Project Structure

Everything is below `src/main/kotlin/net/sbo/tapestry`. The mixins are in `src/main/java`.

| Package | Content |
|---------|---------|
| `api` | What other mods may use. Everything outside of it can change at any time |
| `editor` | The editor: panel, element menu, settings, dragging, snapping and undo |
| `element` | Base classes of the elements Tapestry draws, free frames and free texts |
| `style` | From stored style values to CSS |
| `skyblock` | Stats, scoreboard, tab list, equipment and the islands |
| `vanilla` | The Minecraft HUD layers and their replacements, like chat, hotbar or crosshair |
| `mods` | The elements of plugins |
| `spotify`, `twitch` | The Spotify widget and the Twitch chat |
| `data`, `library`, `io` | Layouts, profiles and sharing, own images, fonts and sounds, file access |
| `compat` | Mod Menu |

All user interface is written with WeaveUI. The styles are in `src/main/resources/assets/tapestry/*.css`.

---

## Minecraft Versions

There is one source tree for all versions. The code is written for 26.2, and the ReplayMod preprocessor swaps the lines that differ:

```kotlin
//#if MC >= 26.4
//$$ super.extractBackground(ctx)
//#else
super.extractBackground(ctx, -1, -1, 0f)
//#endif
```

The jar for 26.4.1 also runs on 26.4.

---

## How the HUD Works

- **Vanilla layers**: Tapestry wraps the HUD layers of Fabric API. A layer is moved and scaled around its original drawing, or replaced by a custom one.
- **Own elements**: Every element is a WeaveUI document. It is built again only when its content or its style changed. A frame without a change only draws it.
- **Layers**: Without a layer besides 0 every part draws in its own turn. With one they only get in line, and `HudOrder` draws them sorted after the player list.
- **Stats**: They come from the action bar message in the packet, before another mod can change or remove it. The parts Tapestry shows itself are cut from the text on screen.
- **Tab list and scoreboard**: They are read again after a packet that changed them, at most once per tick.
- **Blur**: `WorldBlur` takes one copy of the world with a quarter of the width and height right before the GUI draws. All frames share it, and without a frame that wants it nothing runs.
- **SkyBlock**: The location packet of the Hypixel Mod API decides whether the player is in SkyBlock and on which island. Without it the title of the scoreboard does.

Keep work out of the frame. Cache what does not change, compare references first and do not allocate while drawing.

---

## Styles

A `StyleProp` is one setting, like `RADIUS` or `BACKGROUND`. A `StylePart` is one tab in the menu of an element and lists its properties with their defaults:

```kotlin
StylePart("frame", "Frame", linkedMapOf(StyleProp.PADDING to "4", StyleProp.BACKGROUND to "#0e0e10c7"))
```

Only changed values are stored, as text per element, part and property. Lengths are GUI pixels, colors are `#rrggbbaa` or `~rrggbbaa` for moving RGB. The keys are saved in the layouts of the users, so never rename one.

---

## Files

| Path | Content |
|------|---------|
| `config/tapestry/layout.json` | The layouts of all accounts. `layout.json.bak` is the last one that was read fine |
| `config/tapestry/settings.json` | Whether Tapestry is on |
| `config/tapestry/twitch.json` | The Twitch channel and its options |
| `config/tapestry/hidden-messages.json` | The hidden chat messages |
| `config/tapestry/equipment/` | The equipment seen last, per account |
| `config/tapestry/textures/`, `fonts/`, `sounds/` | Own files of the user |
| `config/tapestry/templates/` | Saved layouts for sharing |
| `.cache/tapestry/` | Downloaded emotes and covers |

A file that cannot be read is never overwritten.

---

## Tests and Checks

```
./gradlew :26.2-fabric:test                               run the tests of one version
./gradlew detektMain detektTest -PenableDetekt=true       static analysis for Kotlin
./gradlew build -PenableErrorprone=true                   Error Prone for the mixins
```

`MixinTest` applies every mixin in all versions, so a changed Minecraft method fails the build. GitHub runs all of this for every push and pull request.

---

## Releases

`dev` is the default branch. `stable` only gets full releases.

1. Set `mod.version` in `gradle.properties`.
2. For a full release, merge `dev` into `stable`.
3. Write the changelog to a file and sign the tag with it: `git tag -s -F changelog.md 0.1.0`
4. Push the tag. GitHub builds all versions and uploads them to Modrinth.

A tag with `-beta` in its name, like `0.2.0-beta.1`, becomes a beta version and can come from any branch. A full release has to be on `stable` and also gets a GitHub release with the jars.

The workflow needs the repository variables `MODRINTH_PROJECT_ID` and `RELEASE_SIGNERS` and the secret `MODRINTH_TOKEN`.
