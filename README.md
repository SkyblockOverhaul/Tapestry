# Tapestry

A central HUD editor for Minecraft (Fabric). Move, scale, group and style every HUD element: vanilla parts, the
SkyBlock stats and scoreboard, and elements of mods that integrate with it. All UI is built with
[WeaveUI](https://github.com/SkyblockOverhaul/SBO-WeaveUI).

Open the editor with `/tapestry`.

## A mod of its own

Tapestry is a standalone mod on Modrinth, not a library. Mods that work with it name it as a dependency, like Fabric Language
Kotlin, and never bundle it.

## For other mods

Show your HUD elements in the Tapestry editor with one class and one entry point, in Java or Kotlin and without WeaveUI.
See [docs/MODS.md](docs/MODS.md).

## Building

```
./gradlew build
```

The build is set up like SBO. Targets: Minecraft 26.2, 26.3 and 26.4.1 (Fabric, the last one also runs on 26.4), one source tree with the replaymod preprocessor
(`//#if MC >= 26.3`). Jars land in `build/versions/`. A WeaveUI checkout at `../SBO-WeaveUI` (or `-Pweaveui.dir=...`) is built from
source, otherwise WeaveUI comes from the SkyblockOverhaul Maven repository.

```
./gradlew :26.2-fabric:test                               run the tests
./gradlew detektMain detektTest -PenableDetekt=true       static analysis with the rules of SBO
./gradlew build -PenableErrorprone=true                   Error Prone for the mixins
```

## License

Source available under the [Tapestry License](LICENSE). Use it, bundle the unmodified release, change it for
yourself and contribute. Do not publish changed or self-built versions.
