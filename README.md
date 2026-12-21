# Tapestry

A central HUD editor for Minecraft (Fabric). Move, scale, group and style every HUD element: vanilla parts, the
SkyBlock stats and scoreboard, and elements of mods that integrate with it. All UI is built with
[WeaveUI](https://github.com/SkyblockOverhaul/SBO-WeaveUI).

Open the editor with `/tapestry`.

## Standalone or bundled

Tapestry runs as its own mod. Other mods can also bundle it (jar-in-jar). When both are installed, Fabric Loader
keeps the newest version. A host mod calls `Tapestry.attach(host)` during client initialization and then owns the
master switch, the migration of its old positions and its own overlays.

## Building

```
./gradlew build
```

Targets: Minecraft 26.2 and 26.3 (Fabric), one source tree with the replaymod preprocessor (`//#if MC >= 26.3`).
Jars land in `build/versions/`. A WeaveUI checkout at `../SBO-WeaveUI` (or `-Pweaveui.dir=...`) is built from
source, otherwise WeaveUI comes from the SkyblockOverhaul Maven repository. Static analysis is opt-in:
`./gradlew detekt -PenableDetekt=true`.

## License

Source available under the [Tapestry License](LICENSE). Use it, bundle the unmodified release, change it for
yourself and contribute. Do not publish changed or self-built versions.
