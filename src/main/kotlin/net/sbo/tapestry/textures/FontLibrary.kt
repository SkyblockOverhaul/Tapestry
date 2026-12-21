package net.sbo.tapestry.textures

import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.sbo.weaveui.fabric.font.FontManager
import java.io.IOException
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardWatchEventKinds

/**
 * The font folder `config/tapestry/fonts`. Every TTF or OTF file in it becomes a font choice for text parts.
 * Files come in by hand or by dropping them onto the editor. A watcher thread notices changes like for textures.
 * Each file is one WeaveUI family named after the file, so styles store the file name and survive a restart.
 * Fonts load on their first use. Per frame cost: none.
 */
internal object FontLibrary {
    private const val SETTLE_MS = 150L
    private const val PREFIX = "tapestry-"
    private val EXTENSIONS = setOf("ttf", "otf")
    private val logger = System.getLogger("Tapestry")

    val dir: Path by lazy { FabricLoader.getInstance().configDir.resolve("tapestry/fonts") }

    /** The font files of the folder, sorted by name. */
    var fonts: List<String> = emptyList()
        private set

    private val listeners = ArrayList<() -> Unit>()
    private var watcher: Thread? = null

    fun onChange(listener: () -> Unit) {
        listeners += listener
    }

    fun supported(name: String) = name.substringAfterLast('.', "").lowercase() in EXTENSIONS

    fun exists(name: String) = name in fonts

    /** The WeaveUI family of a font file. Only letters, digits and dashes, so it needs no quotes in CSS. */
    fun family(name: String) = PREFIX + name.lowercase().map { if (it.isLetterOrDigit()) it else '-' }.joinToString("")

    /** The shown name: the file name without its extension. */
    fun title(name: String) = name.substringBeforeLast('.')

    fun install() {
        if (watcher != null) return
        try {
            Files.createDirectories(dir)
        } catch (error: IOException) {
            logger.log(System.Logger.Level.ERROR, "Cannot create the Tapestry font folder", error)
        }
        refresh()
        watcher = Thread.ofPlatform().daemon().name("Tapestry fonts").start(::watch)
    }

    fun close() {
        watcher?.interrupt()
        watcher = null
    }

    private fun scan(): List<String> = try {
        Files.list(dir).use { stream ->
            stream.toList().mapNotNull { path ->
                val name = path.fileName.toString()
                if (supported(name) && TextureLibrary.safe(name) && Files.isRegularFile(path)) name else null
            }.sortedBy { it.lowercase() }
        }
    } catch (error: IOException) {
        logger.log(System.Logger.Level.WARNING, "Cannot list the Tapestry font folder", error)
        emptyList()
    }

    /** Called on the client thread. Every family is registered again, so a replaced file loads again. */
    private fun refresh() {
        val next = scan()
        for (name in fonts) if (name !in next) FontManager.unregister(family(name))
        for (name in next) FontManager.registerFile(family(name), dir.resolve(name))
        fonts = next
        listeners.forEach { it() }
    }

    private fun watch() {
        try {
            FileSystems.getDefault().newWatchService().use { service ->
                dir.register(service, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY)
                while (!Thread.currentThread().isInterrupted) {
                    val key = service.take()
                    Thread.sleep(SETTLE_MS)
                    val relevant = key.pollEvents().any { (it.context() as? Path)?.toString()?.startsWith('.') != true }
                    key.reset()
                    if (relevant) Minecraft.getInstance().execute(::refresh)
                }
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (error: Exception) {
            logger.log(System.Logger.Level.WARNING, "Tapestry stopped watching the font folder", error)
        }
    }

    /** Copies dropped font files into the folder off the client thread. [done] gets the stored and the refused names. */
    fun import(paths: List<Path>, done: (added: List<String>, refused: List<String>) -> Unit) {
        if (paths.isEmpty()) return
        Thread.ofVirtual().name("Tapestry font import").start {
            val added = ArrayList<String>()
            val refused = ArrayList<String>()
            for (path in paths) {
                val name = path.fileName?.toString() ?: continue
                try {
                    if (Files.size(path) > FontManager.MAX_FILE_BYTES) refused += "$name (larger than ${FontManager.MAX_FILE_BYTES / 1024 / 1024} MB)"
                    else added += TextureLibrary.copyInto(dir, path, name)
                } catch (error: IOException) {
                    logger.log(System.Logger.Level.WARNING, "Cannot import $path", error)
                    refused += name
                }
            }
            Minecraft.getInstance().execute {
                refresh()
                done(added, refused)
            }
        }
    }
}
