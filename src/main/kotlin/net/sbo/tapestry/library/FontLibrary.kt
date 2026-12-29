package net.sbo.tapestry.library

import java.nio.file.Path
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.library.font.GameFont
import net.sbo.weaveui.fabric.font.FontManager

/**
 * The font folder `config/tapestry/fonts`. Every TTF or OTF file in it becomes a font choice for text parts.
 * Each file is one WeaveUI family named after the file, so styles store the file name and survive a restart. Fonts load on their first use.
 */
internal object FontLibrary {
    /** Starts every family name, so a file never replaces a font of another mod. */
    private const val PREFIX = "tapestry-"
    private val EXTENSIONS = setOf("ttf", "otf")
    private const val BOLD = 600
    private const val HEAVIEST = 1000
    val dir: Path by lazy { TapestryFiles.config("fonts") }

    var fonts: List<String> = emptyList()
        private set

    private val listeners = ArrayList<() -> Unit>()
    private val watch = FolderWatch(dir) { names ->
        refresh()
        GameFont.changed(names)
    }

    fun onChange(listener: () -> Unit) {
        listeners += listener
    }

    fun supported(name: String) = LibraryFiles.extension(name) in EXTENSIONS

    fun exists(name: String) = name in fonts

    /**
     * The WeaveUI family of a font file. Only letters, digits and dashes, so it needs no quotes in CSS. The hash keeps names apart that only
     * differ in other characters, or in upper and lower case on Linux.
     */
    fun family(name: String): String {
        val key = name.lowercase()
        return PREFIX + key.map { if (it.isLetterOrDigit()) it else '-' }.joinToString("") + "-" + Integer.toHexString(name.hashCode())
    }

    fun bold(name: String) = BoldFile.of(name, fonts)

    fun title(name: String) = name.substringBeforeLast('.')

    fun install() {
        LibraryFiles.create(dir)
        refresh()
        watch.start()
    }

    fun close() = watch.stop()

    /** Called on the client thread. Every family is registered again, so a replaced file loads again. */
    private fun refresh() {
        val next = LibraryFiles.list(dir, ::supported).map { it.fileName.toString() }
        for (name in fonts) if (name !in next) FontManager.unregister(family(name))
        for (name in next) {
            val bold = BoldFile.of(name, next)
            FontManager.registerFile(family(name), dir.resolve(name), maxWeight = if (bold == null) HEAVIEST else BOLD - 1)
            if (bold != null) FontManager.registerFile(family(name), dir.resolve(bold), minWeight = BOLD)
        }
        fonts = next
        listeners.forEach { it() }
    }

    /**
     * Copies dropped font files into the folder off the client thread. The caller checks the format with [supported].
     * @param done Runs on the client thread, but not for an empty list. A file that is too large comes with the reason.
     */
    fun import(paths: List<Path>, done: (added: List<String>, refused: List<String>) -> Unit) =
        LibraryFiles.import(dir, paths, { _, file -> LibraryFiles.tooLarge(file, FontManager.MAX_FILE_BYTES) }) { added, refused ->
            refresh()
            done(added, refused)
        }
}
