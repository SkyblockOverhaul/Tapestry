package net.sbo.tapestry.library

import java.awt.Desktop
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import net.minecraft.client.Minecraft
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger
import net.sbo.weaveui.fabric.image.Images
//#if MC > 26.2
//$$ import com.mojang.blaze3d.Blaze3D
//#else
import net.minecraft.util.Util
//#endif

/**
 * The shared image folder `config/tapestry/textures`. Every part that takes an image picks a file from here.
 * After a change in the folder the list is read again and a changed file loads again on its next draw. Styles store the file name only. A missing file draws nothing.
 */
internal object TextureLibrary {
    const val FOLDER = "tapestry"
    const val LARGE_BYTES = 4L * 1024 * 1024

    val dir: Path by lazy { TapestryFiles.config("textures") }

    class Texture(val name: String, val bytes: Long) {
        val large get() = bytes > LARGE_BYTES
    }

    var files: List<Texture> = emptyList()
        private set

    var revision = 0
        private set

    private val listeners = ArrayList<() -> Unit>()
    private val watch = FolderWatch(dir, ::refresh)

    fun install() {
        LibraryFiles.create(dir)
        Images.addFolder(FOLDER, dir)
        scan()
        watch.start()
    }

    fun close() = watch.stop()

    fun onChange(listener: () -> Unit) {
        listeners += listener
    }

    fun src(name: String) = Images.fileSrc(FOLDER, name)

    fun exists(name: String) = files.any { it.name == name }

    fun pick(done: (added: List<String>, refused: List<String>) -> Unit) =
        FileDialog.open("Images", Images.EXTENSIONS) { import(it, done) }

    /**
     * Copies images into the folder off the client thread. A file that is already in the folder is used as it is.
     * @param done Runs on the client thread, but not for an empty list. A refused file comes with the reason when it has the wrong format or
     * is too large.
     */
    fun import(paths: List<Path>, done: (added: List<String>, refused: List<String>) -> Unit) = LibraryFiles.import(dir, paths, { name, file ->
        if (!supported(name)) "format not supported" else LibraryFiles.tooLarge(file, Images.MAX_FILE_BYTES)
    }) { added, refused ->
        refresh(added.toSet())
        done(added, refused)
    }

    /**
     * Removes an image from the folder off the client thread. It goes to the system trash where the desktop supports it, so a mistake can be
     * undone there. Styles that still name it draw nothing and the picker marks them as missing.
     * @param done Runs on the client thread with true when the file was removed. For an unsafe name it runs right away with false.
     */
    fun delete(name: String, done: (Boolean) -> Unit) {
        val file = dir.resolve(name).normalize()
        if (!LibraryFiles.safe(name) || file.parent != dir.normalize()) return done(false)
        Thread.ofVirtual().name("Tapestry delete").start {
            val removed = try {
                trash(file) || Files.deleteIfExists(file)
            } catch (error: Exception) {
                logger.warn("Cannot delete $file", error)
                false
            }
            Minecraft.getInstance().execute {
                refresh(setOf(name))
                done(removed)
            }
        }
    }

    fun openFolder() = open(dir)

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

    fun accepts(file: Path) = supported(file.fileName.toString()) && LibraryFiles.tooLarge(file, Images.MAX_FILE_BYTES) == null

    private fun supported(name: String) = LibraryFiles.extension(name) in Images.EXTENSIONS

    private fun scan() {
        files = LibraryFiles.list(dir, ::supported).map { Texture(it.fileName.toString(), runCatching { Files.size(it) }.getOrDefault(0L)) }
    }

    /** Called on the client thread. [changed] holds file names. Null means everything may have changed. */
    private fun refresh(changed: Set<String>?) {
        if (changed == null) Images.invalidateFolder(FOLDER) else changed.forEach { Images.invalidate(src(it)) }
        scan()
        revision++
        listeners.forEach { it() }
    }

    private fun trash(file: Path): Boolean = try {
        Desktop.isDesktopSupported() && Desktop.getDesktop().let { desktop ->
            desktop.isSupported(Desktop.Action.MOVE_TO_TRASH) && desktop.moveToTrash(file.toFile())
        }
    } catch (_: Exception) {
        false
    }
}
