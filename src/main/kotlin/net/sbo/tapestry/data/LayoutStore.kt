package net.sbo.tapestry.data

import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Executors
import net.minecraft.client.Minecraft
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.keys.HudKeys
import net.sbo.tapestry.skyblock.scoreboard.Sidebar

/**
 * Reads and writes `config/tapestry/layout.json`, which holds one [AccountLayout] per account. One worker thread keeps all saves in order,
 * also across account switches.
 * A file that cannot be read is never written over. After every good read the file is kept as `layout.json.bak`, see [restore].
 */
internal object LayoutStore {
    private const val VERSION = 1
    private const val OLD_TITLE = "title"
    private const val TITLE_SECTION = "section.TITLE"
    private val worker = Executors.newSingleThreadExecutor(Thread.ofVirtual().name("Tapestry IO").factory())
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val file = TapestryFiles.config("layout.json")
    private val backup = file.resolveSibling("layout.json.bak")
    val folder: Path get() = file.parent

    private var lastId: UUID? = null
    private var lastAccount = ""

    /** The UUID of the player without dashes. All files of an account go by it. Some elements ask every tick, so the text is kept. */
    fun accountOf(mc: Minecraft): String {
        val id = mc.user.profileId
        if (id != lastId) {
            lastId = id
            lastAccount = id.toString().replace("-", "")
        }
        return lastAccount
    }

    fun close() = worker.close()

    private fun accounts(): JsonObject = if (Files.notExists(file)) JsonObject() else accountsOf(file)

    private fun accountsOf(source: Path): JsonObject {
        val root = JsonParser.parseString(Files.readString(source)).asJsonObject
        require(root.get("version").asInt == VERSION) { "Unsupported Tapestry layout version" }
        return requireNotNull(root.getAsJsonObject("accounts"))
    }

    /** Brings old style values of all profiles to their new names. The next save writes the result. */
    private fun upgrade(layout: AccountLayout): AccountLayout {
        fun EditorSettings.upgraded() = copy(
            styles = StyleUpgrade.of(styles),
            areas = HudKeys.adopt(areas)
        )
        val others = layout.profiles?.let { state -> state.copy(others = state.others.mapValues { it.value.copy(editor = it.value.editor.upgraded()) }) }
        return titled(layout.copy(editor = layout.editor.upgraded(), profiles = others))
    }

    /** The scoreboard Title part became the title section. Its values move there unless the section sets its own. */
    private fun titled(layout: AccountLayout): AccountLayout {
        val styles = layout.editor.styles
        val board = styles[Sidebar.ID] ?: return layout
        val title = board[OLD_TITLE] ?: return layout
        val next = board - OLD_TITLE + (TITLE_SECTION to title + board[TITLE_SECTION].orEmpty())
        return layout.copy(editor = layout.editor.copy(styles = styles + (Sidebar.ID to next)))
    }

    /** Tapestry never writes null. A file edited by hand can hold one, and every list or map read from it would fail much later. */
    private fun checkFilled(node: JsonElement) {
        require(!node.isJsonNull) { "The layout holds an empty value" }
        if (node.isJsonObject) for ((_, child) in node.asJsonObject.entrySet()) checkFilled(child)
        else if (node.isJsonArray) node.asJsonArray.forEach(::checkFilled)
    }

    /**
     * Reads the layout of one account on the worker. Both callbacks run on the client thread.
     * @param account See [accountOf].
     * @param ready Gets null when the account has no layout yet.
     */
    fun load(account: String, failed: () -> Unit, ready: (AccountLayout?) -> Unit) {
        run {
            try {
                val entry = accounts().get(account)
                if (entry != null) {
                    checkFilled(entry)
                    BoardUpgrade.account(entry.asJsonObject)
                }
                val saved = if (entry == null) null else upgrade(requireNotNull(gson.fromJson(entry, AccountLayout::class.java)))
                if (saved != null) {
                    check(saved.editor, saved.elements)
                    val state = saved.index
                    val names = state.others.keys + state.current
                    require(state.current !in state.others && names.all(ProfileIndex::valid))
                    require(state.fallback in names && state.islands.values.all { it in names })
                    for (profile in state.others.values) check(profile.editor, profile.elements)
                }
                keepBackup()
                Minecraft.getInstance().execute { ready(saved) }
            } catch (error: Exception) {
                logger.error("Cannot read Tapestry layout. Keeping SBO positions.", error)
                Minecraft.getInstance().execute { failed() }
            }
        }
    }

    private fun check(editor: EditorSettings, elements: Map<String, HudLayout>) {
        requireNotNull(editor.context)
        elements.values.forEach(HudLayout::check)
    }

    /** Writes the layout of one account on the worker and keeps the other accounts. The [snapshot] must not change after the call. */
    fun save(account: String, snapshot: AccountLayout) {
        run {
            try {
                val accounts = accounts()
                accounts.add(account, gson.toJsonTree(snapshot))
                val root = JsonObject()
                root.addProperty("version", VERSION)
                root.add("accounts", accounts)
                replace(file, root)
            } catch (error: Exception) {
                logger.error("Cannot save Tapestry layout", error)
            }
        }
    }

    /** Runs other file work of Tapestry after everything queued before it. The task handles its own errors and must not touch the game. */
    fun run(task: () -> Unit) {
        if (!worker.isShutdown) worker.execute(task)
    }

    /** Writes a small JSON file on the same worker so it never races a layout save. The [json] must not change after the call. */
    fun write(target: Path, json: JsonObject) {
        run {
            try {
                replace(target, json)
            } catch (error: Exception) {
                logger.error("Cannot save " + target.fileName, error)
            }
        }
    }

    /** Runs after a good read. An equal backup is left alone. */
    private fun keepBackup() {
        try {
            if (Files.notExists(file)) return
            if (Files.exists(backup) && Files.mismatch(file, backup) == -1L) return
            TapestryFiles.copy(file, backup)
        } catch (error: Exception) {
            logger.warn("Cannot keep a backup of the Tapestry layout", error)
        }
    }

    fun hasBackup() = Files.isRegularFile(backup)

    /**
     * Puts the backup back in place of a broken layout. The backup has to parse first. The broken file is kept as `layout.json.broken-<time>`.
     * @param done Runs on the client thread. True means the backup is in place.
     */
    fun restore(done: (Boolean) -> Unit) {
        run {
            val restored = try {
                accountsOf(backup)
                if (Files.exists(file)) Files.copy(file, file.resolveSibling("layout.json.broken-" + Instant.now().toEpochMilli()))
                TapestryFiles.copy(backup, file)
                true
            } catch (error: Exception) {
                logger.error("Cannot restore the Tapestry layout backup", error)
                false
            }
            Minecraft.getInstance().execute { done(restored) }
        }
    }

    /** A broken character becomes a question mark and never stops a save. */
    private fun replace(target: Path, json: JsonObject) = TapestryFiles.replace(target) { Files.write(it, gson.toJson(json).toByteArray()) }
}
