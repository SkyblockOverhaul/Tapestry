package net.sbo.tapestry.skyblock.pet

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.data.LayoutStore
import net.sbo.tapestry.skyblock.MenuWatch
import net.sbo.tapestry.skyblock.pet.data.Pet
import net.sbo.tapestry.skyblock.pet.data.PetCatalog
import net.sbo.tapestry.skyblock.pet.data.PetStore
import net.sbo.tapestry.skyblock.pet.read.PetMenus
import net.sbo.tapestry.skyblock.pet.read.PetStacks
import net.sbo.tapestry.skyblock.pet.read.PetTab
import net.sbo.tapestry.skyblock.pet.read.PetTexts
import net.sbo.tapestry.skyblock.pet.read.PetWidget
import net.sbo.tapestry.skyblock.pet.read.Tinted
import net.sbo.tapestry.skyblock.pet.xp.MayorPerks
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.scoreboard.TabSections
import net.sbo.tapestry.time.GameClock
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.text.forEachStyled

/** Hands everything the game shows to the [PetTracker]. It only runs while the pet element is on. */
internal object PetFeed {
    private const val SAVE_MS = 30_000L
    private const val TAB_MS = 250L
    private const val MISSING_MS = 3000L
    private const val BLOOM_MS = 5000L
    private const val CREST_MS = 10_000L

    val tracker = PetTracker(GameClock::now)
    private val menus = PetMenus(tracker)
    private val tab = PetTab(tracker)
    private val watch = MenuWatch()
    private val mayor = MayorPerks { perks ->
        tracker.mayorBuff = MayorPerks.BUFFS.any(perks::contains)
        tracker.mayorCaring = MayorPerks.CARING in perks
        tracker.changed()
    }
    private var store: PetStore? = null
    private var account = ""
    private var savedRevision = 0
    private var saveAt = 0L
    private var tabDirty = true
    private var tabAt = 0L
    private var missingSince = 0L
    private var bloomUntil = 0L
    private var crestAt = 0L
    private var hand: ItemStack? = null
    private var handPet: Pet? = null

    var widget = PetWidget.UNKNOWN
        private set

    fun invalidateTab() {
        tabDirty = true
    }

    /** Also outside SkyBlock the last pet is there, for the editor. */
    fun tick(mc: Minecraft) {
        val now = GameClock.now()
        val own = LayoutStore.accountOf(mc)
        if (account != own) {
            save()
            account = own
            store = PetStore.of(own).also { load(it) }
        }
        if (!VanillaHud.inSkyBlock()) return
        mayor.refresh()
        readTab(mc, now)
        watch.next(mc)?.let { menus.read(LineFormat.stripFormatting(it.title.string), it.menu) }
        val player = mc.player ?: return
        if (player.mainHandItem !== hand) {
            hand = player.mainHandItem
            PetStacks.pet(player.mainHandItem)?.let { handPet = it }
        }
        if (now >= crestAt) {
            crestAt = now + CREST_MS
            for (i in 0 until player.inventory.containerSize) menus.crest(player.inventory.getItem(i))
        }
        if (now >= saveAt) {
            saveAt = now + SAVE_MS
            save()
        }
    }

    private fun load(from: PetStore) {
        tracker.load(from.box)
        savedRevision = tracker.revision
    }

    private fun save() {
        if (savedRevision == tracker.revision) return
        savedRevision = tracker.revision
        store?.save()
    }

    /** A list that was not read because of a swap, or that still hangs behind the last gains, stays dirty until it counts. */
    private fun readTab(mc: Minecraft, now: Long) {
        if (!tabDirty || now < tabAt) return
        tabAt = now + TAB_MS
        tabDirty = !tracker.tabCounts
        TabSections.read()[Section.PROFILE]?.firstOrNull()?.let { use(it.substringAfter(':')) }
        val lines = TabSections.entries(mc).mapNotNull { it.tabListDisplayName }.map(Tinted::of)
        val next = tab.read(lines)
        if (tab.late) tabDirty = true
        if (next != PetWidget.MISSING) {
            widget = next
            missingSince = 0L
        } else if (lines.any { it.text.startsWith("Area:") }) {
            if (missingSince == 0L) missingSince = now
            if (now - missingSince >= MISSING_MS) widget = next else tabDirty = true
        }
    }

    private fun use(name: String) {
        val store = store ?: return
        val before = tracker.box
        if (!store.use(name.trim().takeWhile { it.isLetter() })) return
        if (store.box === before) tracker.changed() else load(store)
    }

    fun chat(message: Component) {
        val line = Tinted.of(message).trimmed()
        val text = line.text
        tracker.chat(line) { hover(message) }
        if ('X' in text || "SKILL" in text) {
            PetTexts.bonus(text)?.let { tracker.bonus(it.skill, it.amount) }
            if (text.startsWith("SKILL LEVEL UP")) PetTexts.taming(text.removePrefix("SKILL LEVEL UP"))?.let(tracker::taming)
        }
        if (text.startsWith("LIL") && text.endsWith("SPLOSION!")) bloomUntil = GameClock.now() + BLOOM_MS
        else if (GameClock.now() < bloomUntil) PetTexts.bloom(text)?.let { tracker.bonus(it.skill, it.amount) }
        PetTexts.upgraded(text)?.let { (name, level) -> tracker.attribute(name, level) }
        PetTexts.switched(text)?.let { (name, on) -> tracker.attribute(name, on = on) }
        PetTexts.added(line)?.let { name -> handPet?.takeIf { PetCatalog.matches(it.kind, name) }?.let(tracker::add) }
        for (start in listOf("You are playing on profile:", "Your profile was changed to:")) if (text.startsWith(start)) use(text.removePrefix(start))
    }

    private fun hover(message: Component): List<Tinted> {
        val found = LinkedHashSet<Component>()
        message.forEachStyled { style, _ -> (style.hoverEvent as? HoverEvent.ShowText)?.let { found += it.value() } }
        return found.flatMap { Tinted.of(it).lines() }
    }

    fun actionBar(message: Component) = tracker.actionBar(message.string)

    /** A click in a menu, before the server answers it. */
    fun click(slot: Int, button: Int) {
        val screen = watch.screen(Minecraft.getInstance()) ?: return
        if (button > 1 || !PetMenus.isPetSlot(slot) || !PetMenus.isPets(LineFormat.stripFormatting(screen.title.string))) return
        tracker.click(PetStacks.pet(screen.menu.slots[slot].item) ?: return, button == 1)
    }

    fun endSession() {
        save()
        widget = PetWidget.UNKNOWN
        missingSince = 0L
        tabDirty = true
        hand = null
        handPet = null
        watch.forget()
        tracker.endSession()
    }
}
