package net.sbo.tapestry.data

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.HudLayout
import net.sbo.tapestry.api.StyleKind
import net.sbo.tapestry.api.StyleProp
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** A portable layout without the account identifier, profile collection or island assignments. */
internal data class HudTemplate(val version: Int, val editor: EditorSettings?, val elements: Map<String, HudLayout>) {
    fun ids() = elements.keys + editor?.styles.orEmpty().keys + editor?.frames.orEmpty()

    fun subset(ids: Set<String>, styles: Boolean, settings: Boolean): HudTemplate {
        val prefs = editor
        val selected = prefs?.styles.orEmpty().filterKeys { styles && it in ids }
        val frames = prefs?.frames.orEmpty().filter { it in ids }
        val groups = prefs?.groups.orEmpty().mapValues { (_, groups) ->
            groups.map { members -> members.filter { it in ids } }.filter { it.size > 1 }
        }
        val base = if (settings) prefs else null
        return HudTemplate(VERSION, (base ?: EditorSettings()).copy(styles = selected, frames = frames, groups = groups),
            elements.filterKeys { it in ids })
    }

    fun merge(base: SavedProfile, settings: Boolean, styles: Boolean, complete: Boolean): SavedProfile {
        val prefs = requireNotNull(editor)
        val current = base.editor
        val next = if (settings) prefs else current
        val layouts = if (complete) elements else base.elements + elements
        val merged = when {
            !styles -> current.styles
            complete -> prefs.styles
            else -> current.styles - ids() + prefs.styles
        }
        return SavedProfile(next.copy(
            frames = if (complete) prefs.frames else (current.frames + prefs.frames).distinct(),
            styles = merged
        ), layouts)
    }

    fun images(): Set<String> = buildSet {
        for (parts in editor?.styles.orEmpty().values) for (values in parts.values) {
            for ((key, name) in values) if (key in imageKeys && validImage(name)) add(name)
        }
    }

    fun renameImages(names: Map<String, String>): HudTemplate {
        val prefs = editor ?: return this
        if (names.isEmpty()) return this
        val styles = prefs.styles.mapValues { (_, parts) ->
            parts.mapValues { (_, values) ->
                values.mapValues { (key, value) -> if (key in imageKeys) names[value] ?: value else value }
            }
        }
        return copy(editor = prefs.copy(styles = styles))
    }

    private fun bytes(): ByteArray = gson.toJson(this).toByteArray().also { require(it.size <= MAX_LAYOUT) }

    fun code(): String {
        val buffer = ByteArrayOutputStream()
        GZIPOutputStream(buffer).use { it.write(bytes()) }
        return PREFIX + Base64.getEncoder().encodeToString(buffer.toByteArray())
    }

    fun export(directory: Path, textures: Path): Path {
        Files.createDirectories(directory)
        val file = Files.createTempFile(directory, "Tapestry-", ".zip")
        try {
            ZipOutputStream(Files.newOutputStream(file)).use { zip ->
                zip.putNextEntry(ZipEntry(LAYOUT))
                zip.write(bytes())
                zip.closeEntry()
                var remaining = MAX_IMAGES
                for (name in images()) {
                    val path = textures.resolve(name)
                    if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) continue
                    val data = Files.newInputStream(path).use { it.bounded(minOf(remaining, MAX_IMAGE)) }
                    remaining -= data.size
                    zip.putNextEntry(ZipEntry("textures/$name"))
                    zip.write(data)
                    zip.closeEntry()
                }
            }
            return file
        } catch (error: Exception) {
            Files.deleteIfExists(file)
            throw error
        }
    }

    companion object {
        const val VERSION = 1
        private const val PREFIX = "TAP1:"
        private const val LAYOUT = "layout.json"
        private const val MAX_LAYOUT = 1024 * 1024
        private const val MAX_IMAGE = 32 * MAX_LAYOUT
        private const val MAX_IMAGES = 64 * MAX_LAYOUT
        private val gson = Gson()
        private val imageKeys = StyleProp.entries.filter { it.kind == StyleKind.IMAGE }.map { it.key }.toSet()
        private val extensions = setOf("png", "jpg", "jpeg", "gif", "webp", "svg", "tga", "bmp", "apng")

        private fun validImage(name: String) = name.length in 1..96 && !name.startsWith('.') &&
            name.substringAfterLast('.', "").lowercase() in extensions &&
            name.all { it.isLetterOrDigit() || it in " .-_" }

        private fun InputStream.bounded(max: Int) = readNBytes(max + 1).also { require(it.size <= max) }

        fun decode(text: String): HudTemplate {
            require(text.startsWith(PREFIX) && text.length <= MAX_LAYOUT * 2)
            val bytes = Base64.getDecoder().decode(text.substring(PREFIX.length))
            return GZIPInputStream(ByteArrayInputStream(bytes)).use { parse(it.bounded(MAX_LAYOUT)) }
        }

        fun archive(file: Path): Pair<HudTemplate, Map<String, ByteArray>> {
            require(Files.size(file) <= MAX_IMAGES + 2 * MAX_LAYOUT)
            val images = linkedMapOf<String, ByteArray>()
            var template: HudTemplate? = null
            var remaining = MAX_IMAGES
            ZipInputStream(Files.newInputStream(file).buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.name == LAYOUT) {
                        require(template == null)
                        template = parse(zip.bounded(MAX_LAYOUT))
                    } else {
                        val name = entry.name.removePrefix("textures/")
                        require(entry.name == "textures/$name" && validImage(name) && name !in images && images.size < 256)
                        val data = zip.bounded(minOf(remaining, MAX_IMAGE))
                        remaining -= data.size
                        images[name] = data
                    }
                    zip.closeEntry()
                }
            }
            val result = requireNotNull(template)
            require(result.images().containsAll(images.keys))
            return result to images
        }

        private fun checkTree(node: JsonElement, depth: Int) {
            require(depth <= 16 && !node.isJsonNull)
            when {
                node.isJsonObject -> for ((key, child) in node.asJsonObject.entrySet()) {
                    require(key.length <= 256)
                    checkTree(child, depth + 1)
                }
                node.isJsonArray -> node.asJsonArray.forEach { checkTree(it, depth + 1) }
                else -> require(node.asString.length <= 512)
            }
        }

        private fun validate(layout: HudLayout) {
            requireNotNull(layout.anchor)
            require(layout.offsetX.isFinite() && layout.offsetY.isFinite())
            require(layout.scale in 0.5f..5f && layout.opacity in 0f..1f)
            layout.overrides.values.forEach(::validate)
        }

        private fun parse(bytes: ByteArray): HudTemplate {
            val root = JsonParser.parseString(bytes.decodeToString(throwOnInvalidSequence = true))
            checkTree(root, 0)
            val template = gson.fromJson(root, HudTemplate::class.java)
            require(template.version == VERSION)
            val editor = requireNotNull(template.editor)
            requireNotNull(editor.context)
            require(editor.panelX.isFinite() && editor.panelY.isFinite())
            require(editor.frames.size <= 128 && editor.frames.distinct().size == editor.frames.size)
            require(editor.frames.all { it.matches(Regex("""tapestry:frame-[1-9]\d{0,8}""")) })
            require(template.elements.size <= 4096 && editor.styles.size <= 4096)
            template.elements.values.forEach(::validate)
            return template
        }
    }
}
