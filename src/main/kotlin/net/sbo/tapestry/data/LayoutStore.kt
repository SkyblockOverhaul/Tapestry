package net.sbo.tapestry.data

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.HudLayout
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executors

internal data class SavedProfile(val editor: EditorSettings, val elements: Map<String, HudLayout>) {
    companion object {
        /** A profile with the default HUD. It keeps only how the editor itself is set up in [editor]. */
        fun blank(editor: EditorSettings) = SavedProfile(
            EditorSettings(
                grid = editor.grid, snap = editor.snap, link = editor.link, blur = editor.blur, sbo = editor.sbo, vanilla = editor.vanilla,
                showInactive = editor.showInactive, drawInactive = editor.drawInactive, simple = editor.simple, context = editor.context,
                panelX = editor.panelX, panelY = editor.panelY, panelWidth = editor.panelWidth, panelHeight = editor.panelHeight
            ),
            emptyMap()
        )
    }
}

/** The current profile stays in the original fields so existing accounts need no conversion. */
internal data class AccountLayout(
    val editor: EditorSettings,
    val elements: Map<String, HudLayout>,
    val profiles: ProfileIndex? = null
) {
    val index get() = profiles ?: ProfileIndex()

    fun switch(name: String, create: Boolean = false, automatic: Boolean = false): AccountLayout {
        val state = index
        if (name == state.current) return this
        require(ProfileIndex.valid(name))
        val current = SavedProfile(editor, elements)
        val target = if (create) {
            require(name !in state.others)
            current
        } else state.others.getValue(name)
        val next = state.copy(
            current = name,
            fallback = if (automatic) state.fallback else name,
            others = state.others - name + (state.current to current)
        )
        return AccountLayout(target.editor, target.elements, next)
    }
}

internal data class ProfileIndex(
    val current: String = "Default",
    val fallback: String = "Default",
    val others: Map<String, SavedProfile> = emptyMap(),
    val islands: Map<String, String> = emptyMap()
) {
    /** Every profile name, sorted for lists. */
    val names get() = (others.keys + current).sortedBy { it.lowercase() }

    /** The first unused name of the form `Profile 2`. */
    fun freeName() = generateSequence(others.size + 2) { it + 1 }.map { "Profile $it" }.first { it != current && it !in others }

    /** Renames [name] everywhere, also in the island bindings. */
    fun rename(name: String, to: String): ProfileIndex {
        require(valid(to) && to != current && to !in others)
        fun next(value: String) = if (value == name) to else value
        return ProfileIndex(next(current), next(fallback), others.mapKeys { next(it.key) }, islands.mapValues { next(it.value) })
    }

    /** Removes [name], which must not be the active profile. Islands bound to it follow the active choice again. */
    fun remove(name: String): ProfileIndex {
        require(name in others)
        return copy(fallback = if (fallback == name) current else fallback, others = others - name, islands = islands.filterValues { it != name })
    }

    companion object {
        fun valid(name: String) = name.length in 1..32 && name == name.trim() && name.none { it.isISOControl() }
    }
}

/**
 * One serial worker orders saves across account switches. No file or JSON work runs in render.
 * Every write goes through a temp file and an atomic move. A file that cannot be read is never written over.
 * After every good read the file is kept as `layout.json.bak`. [restore] puts it back and keeps the broken file next to it.
 */
internal object LayoutStore {
    private const val VERSION = 1
    private const val BOARD = "tapestry:scoreboard"
    private const val OLD_TITLE = "title"
    private const val TITLE_SECTION = "section.TITLE"
    private val worker = Executors.newSingleThreadExecutor(Thread.ofVirtual().name("Tapestry IO").factory())
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val file = FabricLoader.getInstance().configDir.resolve("tapestry/layout.json")
    private val backup = file.resolveSibling("layout.json.bak")

    /** The folder of the layout file, for the Open folder button. */
    val folder: java.nio.file.Path get() = file.parent
    private val logger = System.getLogger("Tapestry")

    fun close() = worker.close()

    private fun accounts(): JsonObject {
        if (Files.notExists(file)) return JsonObject()
        val root = JsonParser.parseString(Files.readString(file)).asJsonObject
        require(root.get("version").asInt == VERSION) { "Unsupported Tapestry layout version" }
        return requireNotNull(root.getAsJsonObject("accounts"))
    }

    /**
     * The scoreboard Title part became the title section. Its values move there unless the section sets its own.
     * The next save writes the result.
     */
    private fun upgrade(layout: AccountLayout): AccountLayout {
        val styles = layout.editor.styles
        val board = styles[BOARD] ?: return layout
        val title = board[OLD_TITLE] ?: return layout
        val next = board - OLD_TITLE + (TITLE_SECTION to title + board[TITLE_SECTION].orEmpty())
        return layout.copy(editor = layout.editor.copy(styles = styles + (BOARD to next)))
    }

    private fun validate(layout: HudLayout) {
        requireNotNull(layout.anchor)
        require(layout.offsetX.isFinite() && layout.offsetY.isFinite())
        require(layout.scale in 0.5f..5f && layout.opacity in 0f..1f)
        layout.overrides.values.forEach(::validate)
    }

    /** [failed] runs on the client thread when the file cannot be read. Nothing is written then. */
    fun load(account: String, failed: () -> Unit, ready: (AccountLayout?) -> Unit) {
        if (worker.isShutdown) return
        worker.execute {
            try {
                val entry = accounts().get(account)
                val saved = if (entry == null) null else upgrade(requireNotNull(gson.fromJson(entry, AccountLayout::class.java)))
                if (saved != null) {
                    requireNotNull(saved.editor.context)
                    saved.elements.values.forEach(::validate)
                    val state = saved.index
                    val names = state.others.keys + state.current
                    require(state.current !in state.others && names.all(ProfileIndex::valid))
                    require(state.fallback in names && state.islands.values.all { it in names })
                    for (profile in state.others.values) {
                        requireNotNull(profile.editor.context)
                        profile.elements.values.forEach(::validate)
                    }
                }
                keepBackup()
                Minecraft.getInstance().execute { ready(saved) }
            } catch (error: Exception) {
                logger.log(System.Logger.Level.ERROR, "Cannot read Tapestry layout. Keeping SBO positions.", error)
                Minecraft.getInstance().execute { failed() }
            }
        }
    }

    fun save(account: String, snapshot: AccountLayout) {
        if (worker.isShutdown) return
        worker.execute {
            try {
                val accounts = accounts()
                accounts.add(account, gson.toJsonTree(snapshot))
                val root = JsonObject()
                root.addProperty("version", VERSION)
                root.add("accounts", accounts)
                replace(file, root)
            } catch (error: Exception) {
                logger.log(System.Logger.Level.ERROR, "Cannot save Tapestry layout", error)
            }
        }
    }

    /** Writes a small JSON file on the same worker so it never races a layout save. */
    fun write(target: Path, json: JsonObject) {
        if (worker.isShutdown) return
        worker.execute {
            try {
                replace(target, json)
            } catch (error: Exception) {
                logger.log(System.Logger.Level.ERROR, "Cannot save " + target.fileName, error)
            }
        }
    }

    /** The file was read fine, so it becomes the backup. An equal backup is left alone. A failure only logs. */
    private fun keepBackup() {
        try {
            if (Files.notExists(file)) return
            if (Files.exists(backup) && Files.mismatch(file, backup) == -1L) return
            copy(file, backup)
        } catch (error: Exception) {
            logger.log(System.Logger.Level.WARNING, "Cannot keep a backup of the Tapestry layout", error)
        }
    }

    fun hasBackup() = Files.isRegularFile(backup)

    /**
     * Puts the backup back in place of a broken layout. The backup has to parse first.
     * The broken file is kept as `layout.json.broken-<time>` and never replaced. [done] runs on the client thread.
     */
    fun restore(done: (Boolean) -> Unit) {
        if (worker.isShutdown) return
        worker.execute {
            val restored = try {
                val root = JsonParser.parseString(Files.readString(backup)).asJsonObject
                require(root.get("version").asInt == VERSION) { "Unsupported Tapestry layout version" }
                requireNotNull(root.getAsJsonObject("accounts"))
                if (Files.exists(file)) Files.copy(file, file.resolveSibling("layout.json.broken-" + System.currentTimeMillis()))
                copy(backup, file)
                true
            } catch (error: Exception) {
                logger.log(System.Logger.Level.ERROR, "Cannot restore the Tapestry layout backup", error)
                false
            }
            Minecraft.getInstance().execute { done(restored) }
        }
    }

    private fun move(temp: Path, target: Path) {
        try {
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun copy(from: Path, to: Path) {
        val temp = Files.createTempFile(to.parent, "tapestry-", ".tmp")
        try {
            Files.copy(from, temp, StandardCopyOption.REPLACE_EXISTING)
            move(temp, to)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    private fun replace(target: Path, json: JsonObject) {
        Files.createDirectories(target.parent)
        val temp = Files.createTempFile(target.parent, "tapestry-", ".tmp")
        try {
            Files.writeString(temp, gson.toJson(json))
            move(temp, target)
        } finally {
            Files.deleteIfExists(temp)
        }
    }
}
