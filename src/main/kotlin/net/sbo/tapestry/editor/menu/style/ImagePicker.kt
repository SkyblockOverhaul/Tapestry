package net.sbo.tapestry.editor.menu.style

import java.util.Locale
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.library.TextureLibrary
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img

/**
 * The image list of one image row. The first click on the delete button of a tile arms it, the second removes the file from the folder.
 * Big files are marked because they cost a lot of texture memory.
 */
internal fun NodeBuilder.picker(screen: HudEditorScreen, target: EditorTarget, part: String, prop: StyleProp, current: String?) {
    val menu = screen.menu
    div(className = "image-picker", key = part + "/" + prop.key + "/picker") {
        div(className = "image-grid") {
            button(className = "image-tile none" + if (current == null) " on" else "", title = "No image",
                onClick = { screen.restyle(target, part, prop, null, true) }) { +"None" }
            for (file in TextureLibrary.files) {
                val state = (if (file.name == current) " on" else "") + if (file.large) " large" else ""
                val title = file.name + " (" + kilobytes(file.bytes) + ")" + if (file.large) ". Large file, uses a lot of memory" else ""
                val armed = menu.deleting == file.name
                div(className = "image-cell" + if (armed) " armed" else "", key = file.name) {
                    button(className = "image-tile$state", title = title, onClick = {
                        menu.deleting = null
                        screen.restyle(target, part, prop, file.name, true)
                    }) {
                        img(TextureLibrary.src(file.name), className = "image-thumb", alt = file.name)
                    }
                    button(className = "image-delete", title = if (armed) "Click again to delete ${file.name}" else "Delete ${file.name}", onClick = {
                        if (!armed) {
                            menu.deleting = file.name
                            screen.refreshMenu()
                        } else {
                            menu.deleting = null
                            TextureLibrary.delete(file.name) { removed ->
                                if (!removed) menu.notice = "Could not delete ${file.name}."
                                else if (current == file.name) screen.restyle(target, part, prop, null, true)
                                screen.refreshMenu()
                            }
                        }
                    }) { +if (armed) "?" else "x" }
                }
            }
        }
        if (TextureLibrary.files.isEmpty()) div(className = "image-hint") { +"Drop images onto the editor or import them. PNG, APNG, GIF, JPEG, BMP, TGA and SVG." }
        if (current != null && !TextureLibrary.exists(current)) div(className = "image-hint warn") { +"$current is missing from the texture folder." }
        menu.notice?.let { div(className = "image-hint warn") { +it } }
        div(className = "menu-footer") {
            button(className = "menu-link", title = "Choose an image from your computer", onClick = { TextureLibrary.pick { added, refused -> screen.imported(added, refused) } }) { +"Import..." }
            button(className = "menu-link", title = "Opens the folder with your images", onClick = { TextureLibrary.openFolder() }) { +"Open folder" }
        }
    }
}

private fun kilobytes(bytes: Long) = if (bytes >= 1024 * 1024) "%.1f MB".format(Locale.ROOT, bytes / 1024f / 1024f) else "${(bytes + 1023) / 1024} KB"
