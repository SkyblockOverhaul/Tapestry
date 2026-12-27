package net.sbo.tapestry.library

import java.nio.file.Path
import net.sbo.tapestry.io.logger
//#if MC > 26.2
//$$ import net.minecraft.client.Minecraft
//$$ import org.lwjgl.sdl.SDLDialog
//$$ import org.lwjgl.sdl.SDL_DialogFileCallback
//$$ import org.lwjgl.sdl.SDL_DialogFileFilter
//$$ import org.lwjgl.system.MemoryUtil
//$$ import org.lwjgl.system.Pointer
//#else
import org.lwjgl.system.MemoryStack
import org.lwjgl.util.tinyfd.TinyFileDialogs
//#endif

/**
 * The system dialog that lets the user choose files. The game keeps drawing meanwhile. Only one dialog is open at a time.
 * Up to 26.2 it is tinyfd on its own thread. Minecraft 26.3 ships SDL3 instead, whose dialog opens on the client thread and answers through a
 * callback.
 */
internal object FileDialog {

    @Volatile
    private var picking = false

    /**
     * For SDL the filter strings and the callback stay allocated until the answer and are freed then.
     * @param label What the files are, like Images.
     * @param chosen Up to 26.2 it runs on the thread of the dialog and not at all when the user cancels. Since 26.3 it runs on the client
     * thread and gets an empty list then.
     */
    fun open(label: String, extensions: Set<String>, chosen: (List<Path>) -> Unit) {
        if (picking) return
        picking = true
        //#if MC > 26.2
        //$$ Minecraft.getInstance().execute {
        //$$     try {
        //$$         val name = MemoryUtil.memUTF8(label)
        //$$         val pattern = MemoryUtil.memUTF8(extensions.joinToString(";"))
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
        //$$                 chosen(paths)
        //$$             }
        //$$         }
        //$$         SDLDialog.SDL_ShowOpenFileDialog(callback, 0L, Minecraft.getInstance().window.handle(), filters, null as CharSequence?, true)
        //$$     } catch (error: Exception) {
        //$$         logger.warn("Cannot open the file dialog", error)
        //$$         picking = false
        //$$     }
        //$$ }
        //#else
        Thread.ofPlatform().daemon().name("Tapestry file dialog").start {
            try {
                val files = MemoryStack.stackPush().use { stack ->
                    val patterns = stack.mallocPointer(extensions.size)
                    extensions.forEach { patterns.put(stack.UTF8("*.$it")) }
                    patterns.flip()
                    TinyFileDialogs.tinyfd_openFileDialog("Import " + label.lowercase(), "", patterns, label, true)
                }
                if (files != null) chosen(files.split('|').filter { it.isNotBlank() }.map { Path.of(it) })
            } catch (error: Exception) {
                logger.warn("Cannot open the file dialog", error)
            } finally {
                picking = false
            }
        }
        //#endif
    }
}
