package net.sbo.tapestry.library

import java.nio.file.FileSystems
import java.nio.file.Path
import java.nio.file.StandardWatchEventKinds
import net.minecraft.client.Minecraft
import net.sbo.tapestry.io.logger

/**
 * Notices changes in a folder on its own thread.
 * @param changed Runs on the client thread with the names of the changed files. Null means everything may have changed. Hidden files, like the
 * temp file of an import, do not count.
 */
internal class FolderWatch(private val dir: Path, private val changed: (Set<String>?) -> Unit) {
    private var thread: Thread? = null

    fun start() {
        if (thread == null) thread = Thread.ofPlatform().daemon().name("Tapestry ${dir.fileName}").start(::watch)
    }

    fun stop() {
        thread?.interrupt()
        thread = null
    }

    private fun watch() {
        try {
            FileSystems.getDefault().newWatchService().use { service ->
                dir.register(service, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY)
                while (!Thread.currentThread().isInterrupted) {
                    val key = service.take()
                    Thread.sleep(SETTLE_MS)
                    val names = key.pollEvents().map { (it.context() as? Path)?.toString() }
                    key.reset()
                    val known = names.filterNotNull().toSet().takeIf { null !in names }
                    if (known == null || known.any { !it.startsWith('.') }) Minecraft.getInstance().execute { changed(known) }
                }
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (error: Exception) {
            logger.warn("Tapestry stopped watching $dir", error)
        }
    }

    private companion object {
        /** How long it waits after the first event, so a copy in progress counts as one change. */
        const val SETTLE_MS = 150L
    }
}
