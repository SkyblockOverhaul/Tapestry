import com.replaymod.gradle.preprocess.PreprocessTask
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

plugins {
    java
    `maven-publish`
    kotlin("jvm")
    alias(libs.plugins.loom)
    id("com.replaymod.preprocess")
    id("dev.detekt") apply false
}

// Without mappings preprocessCode skips Kotlin analysis and finishes almost instantly (all targets are 26.1+, unobfuscated).
afterEvaluate {
    tasks.withType<PreprocessTask>().configureEach {
        sourceMappings = null
        destinationMappings = null
    }
}

// The preprocessor resolves the classpath of the linked version. Without mappings it never reads it, and the Minecraft
// jar of an included WeaveUI build is only visible inside that build, so leave Minecraft out of that resolution.
configurations.matching { it.name.startsWith("preprocess-") }.configureEach {
    exclude(group = "net.minecraft")
}

tasks.matching { it.name == "generateIdentityMappingsFromSourceMinecraftJars" || it.name == "generateIdentityMappingsFromDestinationMinecraftJars" }.configureEach {
    outputs.cacheIf { true }
}

private val weaveUiFromMavenLocal = gradle.extra.has("weaveUiMavenLocalVersion")

repositories {
    exclusiveContent {
        forRepository { maven("https://jitpack.io") }
        filter { includeGroup("com.github.replaymod") }
    }
    exclusiveContent {
        forRepository { maven("https://pkgs.dev.azure.com/djtheredstoner/DevAuth/_packaging/public/maven/v1") }
        filter { includeGroup("me.djtheredstoner") }
    }
    exclusiveContent {
        val sbo = mutableListOf<ArtifactRepository>()
        if (weaveUiFromMavenLocal) sbo.add(mavenLocal())
        sbo.add(maven("https://skyblockoverhaul.github.io/maven"))
        forRepositories(*sbo.toTypedArray())
        filter { includeGroup("net.sbo") }
    }
}

version = project.property("mod.version").toString()
// A group of its own keeps composite builds from mixing this build up with WeaveUI (both have :26.x-fabric projects).
// The Maven coordinates stay net.sbo:tapestry-<mc>, see the publication.
group = "net.sbo.tapestry"

private val mcProject: String = project.name
private val mcVersion: String = mcProject.replace("-fabric", "")
private val weaveUiVersion: String =
    (if (weaveUiFromMavenLocal) gradle.extra["weaveUiMavenLocalVersion"] else project.property("weaveui.version")).toString()

private val fabricLoaderVersion: String =
    (project.findProperty("fabricloader.version.$mcVersion") ?: project.property("fabricloader.version")).toString()

private fun versionedProperty(name: String): String =
    project.property("$name.$mcVersion")?.toString() ?: throw AssertionError("build.gradle.kts needs updating for $mcProject")

loom {
    runs.configureEach {
        generateRunConfig.set(true)
        preferGradleTask = true
    }

    mods {
        create("tapestry") { sourceSet(sourceSets.main.get()) }
    }
}

java {
    withSourcesJar()
}

tasks.withType<JavaCompile> {
    options.release = Integer.parseInt(versionedProperty("java.version"))
}

tasks.withType<KotlinJvmCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.fromTarget(versionedProperty("java.version")))
        moduleName.set("tapestry-$mcVersion")
    }
}

val runDirectory = rootProject.file("run")
runDirectory.mkdirs()

tasks.withType<Test> {
    useJUnitPlatform()
    testLogging {
        exceptionFormat = TestExceptionFormat.FULL
    }
    javaLauncher.set(javaToolchains.launcherFor(java.toolchain))
    workingDir(runDirectory)
}

val archiveName = "tapestry-$mcProject"

afterEvaluate {
    tasks.named<Jar>("jar") {
        destinationDirectory.set(rootProject.layout.buildDirectory.asFile.get().resolve("versions"))
        archiveBaseName.set(archiveName)
    }
}

tasks.named<ProcessResources>("processResources") {
    val props = mapOf(
        "mod_name" to project.property("mod.name"),
        "mod_description" to project.property("mod.description"),
        "mod_id" to project.property("mod.id"),
        "mod_version" to project.property("mod.version"),
        "mc_version_constraint" to (project.findProperty("mc$mcVersion.constraint")?.toString() ?: "~$mcVersion"),
        "fabric_loader_constraint" to project.property("fabricloader.constraint"),
        "fabric_api_constraint" to versionedProperty("fabricapi.version.constraint"),
        "fabric_language_kotlin_version" to project.property("fabriclanguagekotlin.version"),
        "weaveui_version" to weaveUiVersion,
        "java_version_major" to versionedProperty("java.version"),
    )
    props.forEach { (k, v) -> inputs.property(k, v) }
    filesMatching(listOf("fabric.mod.json", "tapestry.mixins.json")) { expand(props) }
}

dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")

    implementation("net.fabricmc:fabric-loader:$fabricLoaderVersion")
    implementation("net.fabricmc.fabric-api:fabric-api:${versionedProperty("fabricapi.version")}")
    implementation("net.fabricmc:fabric-language-kotlin:${property("fabriclanguagekotlin.version")}")

    implementation(include("net.sbo:weaveui-$mcProject:$weaveUiVersion")!!)

    runtimeOnly("me.djtheredstoner:DevAuth-fabric:${property("devauth.version")}")

    testImplementation(libs.junit)
    testRuntimeOnly(libs.junit.launcher)
}

tasks.named<Jar>("jar") {
    // The license requires its text to ship with every copy of a release.
    from(rootProject.file("LICENSE")) { rename { "LICENSE_tapestry" } }
}

// Opt-in static analysis: ./gradlew detekt -PenableDetekt=true
if (providers.gradleProperty("enableDetekt").map { it.equals("true", ignoreCase = true) }.getOrElse(false)) {
    apply(plugin = "dev.detekt")
    extensions.configure<dev.detekt.gradle.extensions.DetektExtension> {
        parallel.set(false)
        buildUponDefaultConfig.set(true)
        basePath.set(rootProject.projectDir)
        config.setFrom(rootProject.file("detekt.yml"))
    }
}

publishing {
    publications {
        create<MavenPublication>("mod") {
            groupId = "net.sbo"
            artifactId = archiveName
            from(components["java"])
            pom {
                name.set("Tapestry ($mcProject)")
                description.set(project.property("mod.description").toString())
                url.set("https://github.com/SkyblockOverhaul/Tapestry")
                licenses {
                    license {
                        name.set("Tapestry License")
                        url.set("https://github.com/SkyblockOverhaul/Tapestry/blob/main/LICENSE")
                    }
                }
                developers {
                    developer {
                        id.set("Saotzuri")
                        name.set("Saotzuri")
                    }
                }
                scm { url.set("https://github.com/SkyblockOverhaul/Tapestry") }
            }
        }
    }
    repositories {
        // Static Maven repository (a checkout of SkyblockOverhaul/maven, served by GitHub Pages).
        // Local test: ./gradlew publishAllPublicationsToStaticRepository -Ptapestry.maven.dir=../maven
        maven {
            name = "static"
            url = uri(project.findProperty("tapestry.maven.dir")?.toString() ?: rootProject.layout.buildDirectory.dir("maven-repo").get().asFile.path)
        }
    }
}
