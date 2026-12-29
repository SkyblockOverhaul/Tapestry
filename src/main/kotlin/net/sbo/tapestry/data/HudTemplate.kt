package net.sbo.tapestry.data

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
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
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.StyleKind
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.keys.HudKeys
import net.sbo.tapestry.library.LibraryFiles
import net.sbo.tapestry.style.HiddenColors

/**
 * A portable layout without the account identifier, profile collection or island assignments. It travels as a text code or as a ZIP with the
 * images. Everything that comes in is checked for size and content first, and a bad file throws. Reading and writing is slow, so run it
 * outside the client thread.
 * @property editor Never null after [decode] or [archive].
 */
internal data class HudTemplate(val version: Int, val editor: EditorSettings?, val elements: Map<String, HudLayout>) {
    fun ids() = elements.keys + editor?.styles.orEmpty().keys + editor?.frames.orEmpty() + editor?.texts.orEmpty() +
        editor?.areas.orEmpty().keys

    fun subset(ids: Set<String>, styles: Boolean, settings: Boolean): HudTemplate {
        val prefs = editor
        val selected = prefs?.styles.orEmpty().filterKeys { styles && it in ids }
        val frames = prefs?.frames.orEmpty().filter { it in ids }
        val texts = prefs?.texts.orEmpty().filter { it in ids }
        val areas = prefs?.areas.orEmpty().filterKeys { it in ids }
        val groups = prefs?.groups.orEmpty().mapValues { (_, groups) ->
            groups.map { members -> members.filter { it in ids } }.filter { it.size > 1 }
        }
        val hidden = HiddenColors.filter(prefs?.hiddenColors.orEmpty()) { styles && it in ids }
        val base = if (settings) prefs else null
        return HudTemplate(VERSION, (base ?: EditorSettings()).copy(styles = selected, hiddenColors = hidden, frames = frames, texts = texts, areas = areas, groups = groups),
            elements.filterKeys { it in ids })
    }

    /**
     * Applies the template to a copy of a profile.
     * @param settings True takes the settings of the template, false keeps those of [base].
     * @param styles True takes the styles of the template, false keeps those of [base].
     * @param complete True replaces all places, frames and styles. False only changes the elements of the template and adds its frames and groups.
     */
    fun merge(base: SavedProfile, settings: Boolean, styles: Boolean, complete: Boolean): SavedProfile =
        if (complete) apply(base, settings, styles, true) else besides(base).apply(base, settings, styles, false)

    /** Every layout starts to count its frames and texts at 1. Those that [base] already has get the next free number here, so both stay. */
    private fun besides(base: SavedProfile): HudTemplate {
        val prefs = requireNotNull(editor)
        val own = base.editor.frames + base.editor.texts
        val names = HashMap<String, String>()
        val used = HashSet(own + prefs.frames + prefs.texts)
        for (id in prefs.frames + prefs.texts) {
            if (id !in own || elements[id] == base.elements[id] && prefs.styles[id] == base.editor.styles[id]) continue
            val prefix = id.dropLastWhile { it.isDigit() }
            names[id] = generateSequence(1) { it + 1 }.map { prefix + it }.first(used::add)
        }
        if (names.isEmpty()) return this
        fun name(id: String) = names[id] ?: id
        return copy(elements = elements.mapKeys { name(it.key) }, editor = prefs.copy(
            frames = prefs.frames.map(::name), texts = prefs.texts.map(::name),
            styles = prefs.styles.mapKeys { name(it.key) }, hiddenColors = HiddenColors.rename(prefs.hiddenColors, ::name), areas = prefs.areas.mapKeys { name(it.key) },
            groups = prefs.groups.mapValues { (_, groups) -> groups.map { it.map(::name) } }
        ))
    }

    private fun apply(base: SavedProfile, settings: Boolean, styles: Boolean, complete: Boolean): SavedProfile {
        val prefs = requireNotNull(editor)
        val current = base.editor
        val next = if (settings) prefs else current
        val layouts = if (complete) elements else base.elements + elements
        val ids = ids()
        val merged = when {
            !styles -> current.styles
            complete -> prefs.styles
            else -> current.styles - ids + prefs.styles
        }
        val hidden = when {
            !styles -> current.hiddenColors
            complete -> prefs.hiddenColors
            else -> HiddenColors.filter(current.hiddenColors) { it !in ids } + prefs.hiddenColors
        }
        return SavedProfile(next.copy(
            frames = if (complete) prefs.frames else (current.frames + prefs.frames).distinct(),
            texts = if (complete) prefs.texts else (current.texts + prefs.texts).distinct(),
            areas = if (complete) prefs.areas else current.areas - ids + prefs.areas,
            styles = merged,
            hiddenColors = hidden,
            groups = if (complete) prefs.groups else joined(current.groups, prefs.groups)
        ), layouts)
    }

    /** An element belongs to one group, so the imported ones leave their own group. */
    private fun joined(own: Map<String, List<List<String>>>, added: Map<String, List<List<String>>>): Map<String, List<List<String>>> {
        val ids = ids()
        return (own.keys + added.keys).associateWith { context ->
            own[context].orEmpty().mapNotNull { group -> (group - ids).takeIf { it.size > 1 } } + added[context].orEmpty()
        }
    }

    fun images(): Set<String> = buildSet {
        for (parts in editor?.styles.orEmpty().values) for (values in parts.values) {
            for ((key, name) in values) if (key in imageKeys && validImage(name)) add(name)
        }
    }

    /** Replaces image names in the styles by [names], from old to new. An import needs it when a file of that name already exists. */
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

    /** The template as text for the clipboard, see [decode]. Images are not part of it. Throws when the layout is too large. */
    fun code(): String {
        val buffer = ByteArrayOutputStream()
        GZIPOutputStream(buffer).use { it.write(bytes()) }
        return PREFIX + Base64.getEncoder().encodeToString(buffer.toByteArray())
    }

    /**
     * Writes the template and its images as a new ZIP into [directory], see [archive]. Images missing in [textures] are skipped. A failure
     * deletes the half written file and throws.
     */
    fun export(directory: Path, textures: Path): Path {
        Files.createDirectories(directory)
        val file = Files.createTempFile(directory, "Tapestry-", ".zip")
        try {
            Files.newOutputStream(file).use { out -> ZipOutputStream(out).use { zip ->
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
            } }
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
        private val frameId = Regex("""tapestry:frame-[1-9]\d{0,8}""")
        private val textId = Regex("""tapestry:text-[1-9]\d{0,8}""")
        private val imageKeys = StyleProp.entries.filter { it.kind == StyleKind.IMAGE }.map { it.key }.toSet()
        private val extensions = setOf("png", "jpg", "jpeg", "gif", "webp", "svg", "tga", "bmp", "apng")

        private fun validImage(name: String) = LibraryFiles.safe(name) && LibraryFiles.extension(name) in extensions

        /** Reads everything but throws above [max] bytes, so a small packed file cannot fill the memory. */
        private fun InputStream.bounded(max: Int) = readNBytes(max + 1).also { require(it.size <= max) }

        /** Reads a text from [code]. Throws when it is anything else. */
        fun decode(text: String): HudTemplate {
            require(text.startsWith(PREFIX) && text.length <= MAX_LAYOUT * 2)
            val bytes = Base64.getDecoder().decode(text.substring(PREFIX.length))
            return GZIPInputStream(ByteArrayInputStream(bytes)).use { read(it.bounded(MAX_LAYOUT)) }
        }

        /**
         * Reads a ZIP from [export] and returns the template with the content of each image by its file name. Throws on any unknown entry, on
         * too much data and on images no style uses.
         */
        fun archive(file: Path): Pair<HudTemplate, Map<String, ByteArray>> {
            require(Files.size(file) <= MAX_IMAGES + 2 * MAX_LAYOUT)
            val images = linkedMapOf<String, ByteArray>()
            var template: HudTemplate? = null
            var remaining = MAX_IMAGES
            Files.newInputStream(file).buffered().use { source -> ZipInputStream(source).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.name == LAYOUT) {
                        require(template == null)
                        template = read(zip.bounded(MAX_LAYOUT))
                    } else {
                        val name = entry.name.removePrefix("textures/")
                        require(entry.name == "textures/$name" && validImage(name) && name !in images && images.size < 256)
                        val data = zip.bounded(minOf(remaining, MAX_IMAGE))
                        remaining -= data.size
                        images[name] = data
                    }
                    zip.closeEntry()
                }
            } }
            val result = requireNotNull(template)
            require(result.images().containsAll(images.keys))
            return result to images
        }

        /** Limits depth, key length and text length and refuses null before Gson builds any object. */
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

        /** Reads the JSON of a layout and checks it before the game uses it. Throws on the first bad value. */
        fun read(bytes: ByteArray): HudTemplate {
            val root = JsonParser.parseString(bytes.decodeToString(throwOnInvalidSequence = true))
            checkTree(root, 0)
            (root.asJsonObject.get("editor") as? JsonObject)?.let(BoardUpgrade::apply)
            val template = gson.fromJson(root, HudTemplate::class.java)
            require(template.version == VERSION)
            val editor = requireNotNull(template.editor)
            requireNotNull(editor.context)
            require(editor.panelX.isFinite() && editor.panelY.isFinite())
            require(editor.frames.size <= 128 && editor.frames.distinct().size == editor.frames.size)
            require(editor.frames.all { frameId.matches(it) })
            require(editor.texts.size <= 128 && editor.texts.distinct().size == editor.texts.size)
            require(editor.texts.all { textId.matches(it) })
            require(editor.areas.size <= 4096)
            require(template.elements.size <= 4096 && editor.styles.size <= 4096)
            template.elements.values.forEach(HudLayout::check)
            return template.copy(editor = editor.copy(styles = StyleUpgrade.of(editor.styles), areas = HudKeys.adopt(editor.areas)))
        }
    }
}
