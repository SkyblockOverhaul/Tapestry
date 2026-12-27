package net.sbo.tapestry.library

import java.nio.file.Path
import net.sbo.tapestry.sound.SoundHandler

/** The list of the sound folder for the editor and the import of new files. [SoundHandler] plays them. All state belongs to the client thread. */
internal object SoundLibrary {
    private const val MAX_BYTES = 8L * 1024 * 1024

    var files: List<String> = emptyList()
        private set

    var notice: String? = null
        private set

    fun scan() {
        notice = null
        files = SoundHandler.getAvailableSoundsWithExt()
    }

    fun pick(done: (added: List<String>) -> Unit) = FileDialog.open("Sounds", SoundHandler.SUPPORTED_EXTENSIONS) { import(it, done) }

    /**
     * Copies sounds into the folder off the client thread. The [notice] names the files that were refused.
     * @param done Runs on the client thread with the stored names, but not for an empty list.
     */
    fun import(paths: List<Path>, done: (added: List<String>) -> Unit) = LibraryFiles.import(SoundHandler.dir, paths, { name, file ->
        if (!SoundHandler.supported(name)) "format not supported" else LibraryFiles.tooLarge(file, MAX_BYTES)
    }) { added, refused ->
        scan()
        notice = LibraryFiles.notice(refused)
        done(added)
    }
}
