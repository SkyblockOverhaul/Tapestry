package net.sbo.tapestry.skyblock.scoreboard.source

import com.google.gson.Gson
import com.google.gson.JsonObject
import java.time.Instant
import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.data.LayoutStore
import net.sbo.tapestry.data.ProfileFile
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.skyblock.MenuWatch
import net.sbo.tapestry.skyblock.SkyBlockProfile
import net.sbo.tapestry.skyblock.ownSlots
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.tapestry.skyblock.scoreboard.transfer.StoredValues
import net.sbo.tapestry.time.GameClock

/**
 * Reads menus, the arrow in the hotbar and the chat into the [BoardMemory] of the current profile and keeps it in
 * `config/tapestry/board/<account>.json`.
 */
internal object BoardStore {
    private const val GUESTS = "jerryGuests"
    private const val ADOPT = "adopt"
    private const val SAVE_MS = 30_000L
    private val gson = Gson()
    private val watch = MenuWatch()
    private val reader = BoardReader()
    private var values: ProfileFile<BoardMemory>? = null

    /** Takes what comes before the account is known. */
    private val unknown = BoardMemory()

    /** The same for every profile. */
    var guests = JerryGuests()
        private set
    private var account = ""
    val profile get() = values?.profile.orEmpty()
    private var saveAt = 0L

    /** The items of the last tick. The same one is not read again, because that copies all of its data. */
    private val hotbar = arrayOfNulls<ItemStack>(HOTBAR)

    /** True after a value changed that no board shows yet. */
    var dirty = false
    private var unsaved = false

    /** Stands in the file too, because the game can close before the profile is known. */
    private var adopting = false

    val memory get() = values?.value ?: unknown

    fun tick(mc: Minecraft) {
        followAccount(mc)
        use(SkyBlockProfile.name)
        if (adopting && SkyBlockProfile.name.isNotEmpty()) {
            adopting = false
            StoredValues.fill(memory, account, profile)
            took(true)
        }
        watch.next(mc)?.let { screen ->
            val menu = screen.menu
            val title = LineFormat.stripFormatting(screen.title.string)
            if (reader.reads(title)) {
                val items = (0 until menu.ownSlots).map { menu.slots[it].item }.filterNot { it.isEmpty }
                took(reader.menu(memory, title, items.map { name(it) to lore(it) }))
            } else if (title == JerryGuests.MENU) {
                val jerry = menu.slots.firstOrNull { !it.item.isEmpty && name(it.item) == JerryGuests.ITEM }
                if (jerry != null) took(guests.read(lore(jerry.item), Instant.now().toEpochMilli()))
            }
        }
        val player = mc.player ?: return
        for (i in 0 until HOTBAR) {
            val stack = player.inventory.getItem(i)
            if (stack === hotbar[i]) continue
            hotbar[i] = stack
            if (stack.isEmpty || stack.get(DataComponents.CUSTOM_DATA)?.copyTag()?.contains(ARROW) != true) continue
            took(reader.arrow(memory, name(stack), lore(stack)))
        }
        if (unsaved && GameClock.now() >= saveAt) save()
    }

    private const val HOTBAR = 9
    private const val ARROW = "quiver_arrow"

    private fun name(stack: ItemStack) = LineFormat.stripFormatting(stack.hoverName.string).trim()

    private fun lore(stack: ItemStack) = stack.get(DataComponents.LORE)?.lines.orEmpty().map { LineFormat.stripFormatting(it.string) }

    /** @param lines The slayer lines of the scoreboard. They name the tier, which the chat leaves out. */
    fun quest(lines: List<String>) {
        lines.firstOrNull { SlayerKind.ofBoss(it) != null }?.let { reader.quest = it }
    }

    /** Takes over what another mod saved, once the profile is known. */
    fun adopt() {
        followAccount(Minecraft.getInstance())
        adopting = true
        unsaved = true
        save()
    }

    /** @param lines The kernel lines of the scoreboard. */
    fun kernels(lines: List<String>) {
        val now = lines.firstOrNull()?.substringAfter(':')?.filter(Char::isDigit)?.toLongOrNull() ?: return
        if (now == memory.kernels) return
        memory.kernels = now
        unsaved = true
    }

    fun chat(line: String) = took(reader.chat(memory, line))

    private fun took(changed: Boolean) {
        if (!changed) return
        dirty = true
        unsaved = true
    }

    private fun use(name: String) {
        if (values?.use(name) != true) return
        hotbar.fill(null)
        dirty = true
        unsaved = true
    }

    private fun followAccount(mc: Minecraft) {
        val own = LayoutStore.accountOf(mc)
        if (account == own) return
        save()
        account = own
        guests = JerryGuests()
        adopting = false
        values = ProfileFile(TapestryFiles.config("board/$own.json"), BoardMemory::class.java, ::BoardMemory, ::readExtra, ::check)
    }

    private fun readExtra(root: JsonObject) {
        adopting = root.get(ADOPT)?.asBoolean == true
        val read = root.get(GUESTS)?.let { gson.fromJson(it, JerryGuests::class.java) } ?: return
        requireNotNull(read.seen)
        guests = read
    }

    /** A file edited by hand can miss fields that are never null in the code. */
    private fun check(memory: BoardMemory) {
        requireNotNull(memory.tunings)
        requireNotNull(memory.slayerXp)
        requireNotNull(memory.slayerMeter)
        requireNotNull(memory.spent)
    }

    fun save() {
        val values = values ?: return
        if (!unsaved) return
        unsaved = false
        saveAt = GameClock.now() + SAVE_MS
        values.save { root ->
            if (guests.seen.isNotEmpty()) root.add(GUESTS, gson.toJsonTree(guests))
            if (adopting) root.addProperty(ADOPT, true)
        }
    }

    fun endSession() {
        save()
        watch.forget()
        hotbar.fill(null)
    }
}
