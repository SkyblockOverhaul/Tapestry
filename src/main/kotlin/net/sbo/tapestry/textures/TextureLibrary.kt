package net.sbo.tapestry.textures

//#if MC > 26.2
//$$ import com.mojang.blaze3d.Blaze3D
//#else
import net.minecraft.util.Util
//#endif
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.sbo.weaveui.fabric.image.Images
//#if MC > 26.2
//$$ import org.lwjgl.sdl.SDLDialog
//$$ import org.lwjgl.sdl.SDL_DialogFileCallback
//$$ import org.lwjgl.sdl.SDL_DialogFileFilter
//$$ import org.lwjgl.system.MemoryUtil
//$$ import org.lwjgl.system.Pointer
//#else
import org.lwjgl.system.MemoryStack
import org.lwjgl.util.tinyfd.TinyFileDialogs
//#endif
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardWatchEventKinds

/**
 * The shared image folder `config/tapestry/textures`. Every part that takes an image picks a file from here.
 * Files come in three ways. The Import button opens the system file dialog. Files dropped onto the editor are imported.
 * Files copied into the folder by hand show up too.
 * A watcher thread notices changes in the folder. The list is read again and a changed file loads again on its next draw.
 * An import copies through a hidden temp file and an atomic move, so a half written file never shows up.
 * Styles store the file name only. A missing file draws nothing.
 * Per frame cost: none. Drawing goes through the WeaveUI texture cache.
 */
internal object TextureLibrary {
    /** The WeaveUI folder name. Sources are `file:tapestry/<name>`. */
    const val FOLDER = "tapestry"

    /** Files above this size get a warning in the picker. Big images cost a lot of texture memory. */
    const val LARGE_BYTES = 4L * 1024 * 1024

    private const val MAX_NAME = 96
    private const val SETTLE_MS = 150L
    private val logger = System.getLogger("Tapestry")

    val dir: Path by lazy { FabricLoader.getInstance().configDir.resolve("tapestry/textures") }

    class Texture(val name: String, val bytes: Long) {
        val large get() = bytes > LARGE_BYTES
    }

    /** The image files of the folder, sorted by name. Read on the client thread after every change. */
    var files: List<Texture> = emptyList()
        private set

    /** Changes with every change in the folder. Views key on it so they show the new list and redraw changed images. */
    var revision = 0
        private set

    private val listeners = ArrayList<() -> Unit>()
    private var watcher: Thread? = null

    @Volatile
    private var picking = false

    /** Runs [listener] on the client thread after every change in the folder. */
    fun onChange(listener: () -> Unit) {
        listeners += listener
    }

    fun install() {
        if (watcher != null) return
        try {
            Files.createDirectories(dir)
        } catch (error: IOException) {
            logger.log(System.Logger.Level.ERROR, "Cannot create the Tapestry texture folder", error)
        }
        Images.addFolder(FOLDER, dir)
        scan()
        watcher = Thread.ofPlatform().daemon().name("Tapestry textures").start(::watch)
    }

    fun close() {
        watcher?.interrupt()
        watcher = null
    }

    fun src(name: String) = Images.fileSrc(FOLDER, name)

    fun exists(name: String) = files.any { it.name == name }

    private fun supported(name: String) = name.substringAfterLast('.', "").lowercase() in Images.EXTENSIONS

    /** Names that are safe inside a CSS `url('...')`: letters, digits, space, dot, dash and underscore. Hidden files are skipped. */
    fun safe(name: String) = name.isNotEmpty() && name.length <= MAX_NAME && !name.startsWith('.') &&
        name.all { it.isLetterOrDigit() || it == ' ' || it == '.' || it == '-' || it == '_' }

    private fun scan() {
        files = try {
            Files.list(dir).use { stream ->
                stream.toList().mapNotNull { path ->
                    val name = path.fileName.toString()
                    if (!supported(name) || !safe(name) || !Files.isRegularFile(path)) null
                    else Texture(name, runCatching { Files.size(path) }.getOrDefault(0L))
                }.sortedBy { it.name.lowercase() }
            }
        } catch (error: IOException) {
            logger.log(System.Logger.Level.WARNING, "Cannot list the Tapestry texture folder", error)
            emptyList()
        }
    }

    /** Called on the client thread. [changed] holds file names. Null means everything may have changed. */
    private fun refresh(changed: Set<String>?) {
        if (changed == null) Images.invalidateFolder(FOLDER) else changed.forEach { Images.invalidate(src(it)) }
        scan()
        revision++
        listeners.forEach { it() }
    }

    /** Waits for folder events. Events of a short moment are gathered, so a copy in progress reloads once. */
    private fun watch() {
        try {
            FileSystems.getDefault().newWatchService().use { service ->
                dir.register(service, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY)
                while (!Thread.currentThread().isInterrupted) {
                    val key = service.take()
                    Thread.sleep(SETTLE_MS)
                    var changed: HashSet<String>? = HashSet()
                    for (event in key.pollEvents()) {
                        val name = (event.context() as? Path)?.toString()
                        if (event.kind() == StandardWatchEventKinds.OVERFLOW || name == null) changed = null
                        else changed?.add(name)
                    }
                    key.reset()
                    val names = changed
                    if (names == null || names.any { !it.startsWith('.') }) Minecraft.getInstance().execute { refresh(names) }
                }
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (error: Exception) {
            logger.log(System.Logger.Level.WARNING, "Tapestry stopped watching the texture folder", error)
        }
    }

    /**
     * Copies [paths] into the folder off the client thread. [done] runs on the client thread with the stored names and the refused files.
     * A file that is already in the folder is used as it is. An equal file with the same name is reused instead of copied again.
     */
    fun import(paths: List<Path>, done: (added: List<String>, refused: List<String>) -> Unit) {
        if (paths.isEmpty()) return
        Thread.ofVirtual().name("Tapestry import").start {
            val added = ArrayList<String>()
            val refused = ArrayList<String>()
            for (path in paths) {
                val name = path.fileName?.toString() ?: continue
                try {
                    when {
                        !supported(name) -> refused += "$name (format not supported)"
                        Files.size(path) > Images.MAX_FILE_BYTES -> refused += "$name (larger than ${Images.MAX_FILE_BYTES / 1024 / 1024} MB)"
                        path.toAbsolutePath().normalize().parent == dir.toAbsolutePath().normalize() && safe(name) -> added += name
                        else -> added += copy(path, name)
                    }
                } catch (error: IOException) {
                    logger.log(System.Logger.Level.WARNING, "Cannot import $path", error)
                    refused += name
                }
            }
            Minecraft.getInstance().execute {
                refresh(added.toSet())
                done(added, refused)
            }
        }
    }

    /**
     * Removes [name] from the folder off the client thread. It goes to the system trash where the desktop supports it, so a
     * mistake can be undone there. Otherwise the file is deleted. Styles that still name it draw nothing and the picker marks
     * them as missing. [done] runs on the client thread with true when the file is gone.
     */
    fun delete(name: String, done: (Boolean) -> Unit) {
        val file = dir.resolve(name).normalize()
        if (!safe(name) || file.parent != dir.normalize()) return done(false)
        Thread.ofVirtual().name("Tapestry delete").start {
            val removed = try {
                trash(file) || Files.deleteIfExists(file)
            } catch (error: Exception) {
                logger.log(System.Logger.Level.WARNING, "Cannot delete $file", error)
                false
            }
            Minecraft.getInstance().execute {
                refresh(setOf(name))
                done(removed)
            }
        }
    }

    private fun trash(file: Path): Boolean = try {
        java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().let { desktop ->
            desktop.isSupported(java.awt.Desktop.Action.MOVE_TO_TRASH) && desktop.moveToTrash(file.toFile())
        }
    } catch (_: Exception) {
        false
    }

    private fun copy(from: Path, original: String) = copyInto(dir, from, original)

    /**
     * Copies [from] into [folder] under a clean form of [original] through a hidden temp file and an atomic move.
     * An equal file with the same name is reused. Another file with the same name gets a number. Returns the stored name.
     */
    fun copyInto(folder: Path, from: Path, original: String): String {
        val name = clean(original)
        var candidate = name
        var n = 2
        while (true) {
            val target = folder.resolve(candidate)
            if (Files.notExists(target)) break
            if (Files.size(target) == Files.size(from) && Files.mismatch(target, from) == -1L) return candidate
            candidate = name.substringBeforeLast('.') + "-" + n++ + "." + name.substringAfterLast('.')
        }
        Files.createDirectories(folder)
        val temp = Files.createTempFile(folder, ".tapestry-", ".tmp")
        try {
            Files.copy(from, temp, StandardCopyOption.REPLACE_EXISTING)
            val destination = folder.resolve(candidate)
            try {
                Files.move(temp, destination, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp, destination, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temp)
        }
        return candidate
    }

    /** A safe file name: other characters become underscores and the extension is lower case. */
    private fun clean(name: String): String {
        val dot = name.lastIndexOf('.')
        val ext = if (dot in 1 until name.lastIndex) name.substring(dot + 1).lowercase().take(16) else "png"
        val raw = if (dot > 0) name.substring(0, dot) else name
        val limit = (MAX_NAME - ext.length - 1).coerceAtLeast(1)
        val base = raw.map { if (it.isLetterOrDigit() || it == '-' || it == '_' || it == ' ') it else '_' }
            .joinToString("").trim().trimStart('.').take(limit).ifEmpty { "texture" }
        return "$base.$ext"
    }

    /**
     * Opens the system file dialog and imports the chosen files. The game keeps drawing meanwhile.
     * Up to 26.2 it is tinyfd on its own thread. Minecraft 26.3 ships SDL3 instead of tinyfd.
     * There the SDL dialog opens on the client thread and answers through a callback.
     * The filter strings and the callback stay allocated until that answer and are freed then.
     */
    fun pick(done: (added: List<String>, refused: List<String>) -> Unit) {
        if (picking) return
        picking = true
        //#if MC > 26.2
        //$$ Minecraft.getInstance().execute {
        //$$     try {
        //$$         val name = MemoryUtil.memUTF8("Images")
        //$$         val pattern = MemoryUtil.memUTF8(Images.EXTENSIONS.joinToString(";"))
        //$$         val filters = SDL_DialogFileFilter.calloc(1)
        //$$         filters[0].name(name).pattern(pattern)
        //$$         var callback: SDL_DialogFileCallback? = null
        //$$         callback = SDL_DialogFileCallback.create { _, list, _ ->
        //$$             val paths = ArrayList<Path>()
        //$$             if (list != 0L) {
        //$$                 var i = 0L
        //$$                 while (true) {
        //$$                     val entry = MemoryUtil.memGetAddress(list + i * Pointer.POINTER_SIZE)
        //$$                     if (entry == 0L) break
        //$$                     MemoryUtil.memUTF8Safe(entry)?.let { paths.add(Path.of(it)) }
        //$$                     i++
        //$$                 }
        //$$             }
        //$$             Minecraft.getInstance().execute {
        //$$                 filters.free()
        //$$                 MemoryUtil.memFree(name)
        //$$                 MemoryUtil.memFree(pattern)
        //$$                 callback?.free()
        //$$                 picking = false
        //$$                 import(paths, done)
        //$$             }
        //$$         }
        //$$         SDLDialog.SDL_ShowOpenFileDialog(callback, 0L, Minecraft.getInstance().window.handle(), filters, null as CharSequence?, true)
        //$$     } catch (error: Exception) {
        //$$         logger.log(System.Logger.Level.WARNING, "Cannot open the file dialog", error)
        //$$         picking = false
        //$$     }
        //$$ }
        //#else
        Thread.ofPlatform().daemon().name("Tapestry file dialog").start {
            try {
                val chosen = MemoryStack.stackPush().use { stack ->
                    val extensions = Images.EXTENSIONS
                    val patterns = stack.mallocPointer(extensions.size)
                    extensions.forEach { patterns.put(stack.UTF8("*.$it")) }
                    patterns.flip()
                    TinyFileDialogs.tinyfd_openFileDialog("Import textures", "", patterns, "Images", true)
                }
                if (chosen != null) import(chosen.split('|').filter { it.isNotBlank() }.map { Path.of(it) }, done)
            } catch (error: Exception) {
                logger.log(System.Logger.Level.WARNING, "Cannot open the file dialog", error)
            } finally {
                picking = false
            }
        }
        //#endif
    }

    fun openFolder() = open(dir)

    /** Shows [folder] in the system file manager. Creates it first when it is missing. */
    fun open(folder: Path) {
        try {
            Files.createDirectories(folder)
        } catch (_: IOException) {
            return
        }
        //#if MC > 26.2
        //$$ Blaze3D.openPath(folder)
        //#else
        Util.getPlatform().openPath(folder)
        //#endif
    }
}
