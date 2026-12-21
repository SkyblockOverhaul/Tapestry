pluginManagement {
    val kotlinVersion = providers.gradleProperty("kotlin.version").get()
    val preprocessorVersion = providers.gradleProperty("preprocessor.version").get()
    val detektVersion = providers.gradleProperty("detekt.version").get()

    plugins {
        id("org.jetbrains.kotlin.jvm") version kotlinVersion
        id("com.replaymod.preprocess-root") version preprocessorVersion
        id("dev.detekt") version detektVersion
    }

    repositories {
        gradlePluginPortal()
        mavenCentral()

        exclusiveContent {
            forRepository {
                maven("https://maven.fabricmc.net")
            }

            filter {
                includeGroupByRegex("net\\.fabricmc(\\..*)?")
            }
        }

        exclusiveContent {
            forRepository {
                maven("https://jitpack.io")
            }

            filter {
                includeGroupByRegex("com\\.github\\.replaymod(\\..*)?")
            }
        }
    }

    // Upstream preprocessor (no DGT): it is only published on JitPack, under a different module name.
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.replaymod.preprocess-root") {
                useModule("com.github.replaymod:preprocessor:$preprocessorVersion")
            }
        }
    }
}

rootProject.name = "tapestry"
rootProject.buildFileName = "root.gradle.kts"

listOf(
    "26.2-fabric",
    "26.3-fabric"
).forEach { version ->
    include(":$version")
    project(":$version").apply {
        projectDir = file("versions/$version")
        buildFileName = "../../build.gradle.kts"
    }
}

// WeaveUI normally comes from the SkyblockOverhaul Maven repo. A checkout next to this repo (../SBO-WeaveUI, or the
// path in weaveui.dir) is built from source instead (composite build). Disable with -Pweaveui.local=false.
// IntelliJ sync skips the composite build and uses the checkout version from mavenLocal (run publishToMavenLocal there).
val weaveUiDir = file(providers.gradleProperty("weaveui.dir").orNull ?: "../SBO-WeaveUI")
val weaveUiLocal = weaveUiDir.isDirectory && providers.gradleProperty("weaveui.local").orNull != "false"
val ideSync = providers.systemProperty("idea.sync.active").orNull == "true"
if (weaveUiLocal && ideSync) {
    val props = java.util.Properties()
    weaveUiDir.resolve("gradle.properties").inputStream().use { props.load(it) }
    gradle.extra["weaveUiMavenLocalVersion"] = props.getProperty("mod.version")
} else if (weaveUiLocal) {
    includeBuild(weaveUiDir) {
        dependencySubstitution {
            substitute(module("net.sbo:weaveui-26.2-fabric")).using(project(":26.2-fabric"))
            substitute(module("net.sbo:weaveui-26.3-fabric")).using(project(":26.3-fabric"))
        }
    }
}
