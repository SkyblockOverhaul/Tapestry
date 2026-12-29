package net.sbo.tapestry.editor.settings

import java.nio.file.Files
import net.minecraft.client.Minecraft
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.data.HudTemplate
import net.sbo.tapestry.data.LayoutStore
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.menu.limited
import net.sbo.tapestry.library.LibraryFiles
import net.sbo.tapestry.library.TextureLibrary
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.input
import net.sbo.weaveui.core.dsl.select
import net.sbo.weaveui.core.dsl.useClipboard

internal val templateControls = component<HudEditorScreen>("HudTemplates") { screen ->
    val clipboard = useClipboard()
    val drop = screen.templateDrop
    var expanded by useState(drop != null)
    var preview by useState<HudTemplate?>(null)
    var images by useState<Map<String, ByteArray>>(emptyMap())
    var name by useState("Imported")
    var scope by useState("")
    var styles by useState(true)
    var settings by useState(true)
    var busy by useState(false)
    var message by useState("")
    val mc = Minecraft.getInstance()

    fun <T> work(action: () -> T, done: (T) -> Unit) {
        if (busy) return
        busy = true
        message = "Working..."
        Thread.ofVirtual().name("Tapestry templates").start {
            val result = runCatching(action)
            mc.execute {
                if (mc.gui.screen() === screen) {
                    busy = false
                    message = ""
                    result.onSuccess(done).onFailure { message = "Could not read or write the template. Check the file or code." }
                }
            }
        }
    }

    fun show(data: Pair<HudTemplate, Map<String, ByteArray>>) {
        preview = data.first
        images = data.second
        scope = ""
        val index = Tapestry.profiles
        name = generateSequence(1) { it + 1 }.map { if (it == 1) "Imported" else "Imported $it" }
            .first(index::free)
    }

    setting("Share or import", "Send your HUD to a friend as a code or ZIP, or add theirs as a profile.") {
        button(className = "help-close", onClick = {
            expanded = !expanded
            if (expanded) screen.revealTemplate()
        }) { +if (expanded) "Close" else "Open" }
    }
    if (!expanded) return@component
    val current = Tapestry.snapshot()
    val incoming = preview
    val source = incoming ?: HudTemplate(HudTemplate.VERSION, screen.settings, current.elements)
    val ids = source.ids()
    val chosen = if (scope.isEmpty()) ids else ids.filterTo(mutableSetOf()) { it == scope || scope.endsWith(':') && it.startsWith(scope) }
    val complete = scope.isEmpty()
    val withSettings = settings && complete
    val directory = LayoutStore.folder.resolve("templates")
    div(className = "template-controls") {
        select(value = scope, className = "template-select", searchable = ids.size > 6, onChange = { scope = it.value }) {
            option("", "Whole layout")
            for (key in ids.asSequence().map { it.substringBefore(':') }.distinct().sorted()) option("$key:", "All $key")
            for (id in ids.sorted()) option(id, id, title = id)
        }
        div(className = "profile-actions") {
            chip("Styles", styles, "Includes colors, fonts and sizes. Off takes only the places") { styles = !styles }
            if (complete) chip("Settings", settings, "Includes which features are on and how they are set") { settings = !settings }
            div(className = "help-detail") { +"${chosen.size} elements" }
        }
        if (incoming == null) {
            div(className = "profile-actions") {
                button(className = "help-close", title = "Copies the layout as text, for a chat message. Images are not included", disabled = busy, onClick = {
                    val template = source.subset(chosen, styles, withSettings)
                    work({ template.code() }) { clipboard.set(it); message = "Code copied" }
                }) { +"Copy code" }
                button(className = "help-close", title = "Reads a layout you copied. You see it before anything changes", disabled = busy, onClick = {
                    val code = clipboard.get().trim()
                    work({ HudTemplate.decode(code) to emptyMap<String, ByteArray>() }, ::show)
                }) { +"Paste code" }
                button(className = "help-close", title = "Saves the layout with its images as a file", disabled = busy, onClick = {
                    val template = source.subset(chosen, styles, withSettings)
                    work({ template.export(directory, TextureLibrary.dir) }) { message = "Saved " + it.fileName }
                }) { +"Save ZIP" }
                chip("Folder", hint = "Opens the folder with your saved layouts") { TextureLibrary.open(directory) }
            }
            if (drop != null) button(className = "help-close", disabled = busy, onClick = {
                work({ HudTemplate.archive(drop) }, ::show)
            }) { +("Preview " + drop.fileName.toString().take(32)) }
        } else {
            val index = Tapestry.profiles
            val target = name.trim()
            val valid = index.free(target)
            val missing = chosen.asSequence().map { it.substringBefore(':') }.distinct().filter { key ->
                key != "minecraft" && key != "tapestry" && Tapestry.registered.none { it.id.startsWith("$key:") }
            }.toList()
            val changed = chosen.count { incoming.elements[it] != current.elements[it] || styles && incoming.editor?.styles?.get(it) != current.editor.styles[it] }
            div(className = "help-detail") { +"$changed changed elements. ${images.size} included images. It becomes a new profile, your current one stays." }
            if (missing.isNotEmpty()) div(className = "help-detail") { +("Needs " + missing.joinToString()) }
            input(value = name, className = "search", placeholder = "New profile name", onInput = { name = it.value.limited(32) })
            div(className = "profile-actions") {
                button(className = "help-close", title = "Your current layout stays as its own profile", disabled = busy || !valid, onClick = {
                    val selected = incoming.subset(chosen, styles, withSettings)
                    val files = images
                    val includeStyles = styles
                    work({ installImages(selected, files) }) {
                        val layout = it.merge(current, withSettings, includeStyles, complete).inEditorOf(screen.settings)
                        Tapestry.switchProfile(target, create = true, imported = layout)
                    }
                }) { +"Add as profile" }
                chip("Cancel", disabled = busy) {
                    preview = null
                    images = emptyMap()
                    scope = ""
                }
                if (!valid) div(className = "help-detail") { +"Choose an unused name" }
            }
        }
        if (message.isNotEmpty()) div(className = "help-detail") { +message }
    }
}

/**
 * Copies the images of an imported template into the texture folder. Returns the template with the names the files got, because a name can
 * be taken already.
 */
private fun installImages(template: HudTemplate, images: Map<String, ByteArray>): HudTemplate {
    val names = mutableMapOf<String, String>()
    for (name in template.images()) {
        val data = images[name] ?: continue
        val temporary = Files.createTempFile(TextureLibrary.dir, ".template-", ".tmp")
        try {
            Files.write(temporary, data)
            names[name] = LibraryFiles.copyInto(TextureLibrary.dir, temporary, name)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }
    return template.renameImages(names)
}
