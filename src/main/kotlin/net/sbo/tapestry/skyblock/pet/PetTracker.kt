package net.sbo.tapestry.skyblock.pet

import kotlin.math.abs
import net.sbo.tapestry.skyblock.pet.data.Pet
import net.sbo.tapestry.skyblock.pet.data.PetBox
import net.sbo.tapestry.skyblock.pet.data.PetCatalog
import net.sbo.tapestry.skyblock.pet.data.Shard
import net.sbo.tapestry.skyblock.pet.read.PetRead
import net.sbo.tapestry.skyblock.pet.read.PetTexts
import net.sbo.tapestry.skyblock.pet.read.Tinted
import net.sbo.tapestry.skyblock.pet.xp.PetBoosts
import net.sbo.tapestry.skyblock.pet.xp.PetXp
import net.sbo.tapestry.skyblock.pet.xp.RecentGains
import net.sbo.tapestry.skyblock.pet.xp.SkillGain
import net.sbo.tapestry.skyblock.pet.xp.SkillGains

/**
 * Knows the active pet and its XP. Menus tell everything exactly, the player list and the chat only a part. Between two reads the XP grows
 * with the skill XP from the action bar.
 */
internal class PetTracker(private val now: () -> Long) {
    var box = PetBox()
        private set
    var current: Pet? = null
        private set

    /** Changes with everything the element could show. */
    var revision = 0
        private set
    var mayorBuff = false
    var mayorCaring = false
    private val gains = SkillGains(now)

    /** The player list hangs behind a swap, so it does not count until this time. */
    private var tabFrom = 0L
    private var clickedAt = -HOLD_MS

    /** The pet before the last one from Autopet, while the player list may still show it. */
    private var swap: Swap? = null

    /** @property arrivedAt When the player list showed the new pet for the first time, or 0. */
    private class Swap(val from: Pet?, var arrivedAt: Long = 0L)

    private val recent = RecentGains(now)
    private var lastSkill: String? = null
    private var levelUp: LevelUp? = null
    private var spawn: SpawnSwap? = null

    /** A level that came before the XP for it. */
    private class LevelUp(val before: Double, val start: Double, val until: Long)

    /** Autopet changed the pet because of a mob spawn. XP of the mob before that still belongs to the old pet. */
    private class SpawnSwap(val from: String, val to: String?, val until: Long)

    val tabCounts get() = now() >= tabFrom
    private val clicked get() = now() - clickedAt < HOLD_MS

    /** The pets that get a share of the XP right now. */
    val shared get() = box.shared.take(if (mayorCaring) box.shared.size else 1).mapNotNull(box.pets::get)

    private val boosts get() = PetBoosts(box.taming, box.crest, box.shard(BATTLE), box.shard(WHY_NOT_MORE), mayorBuff, mayorCaring)

    fun load(next: PetBox) {
        box = next
        current = next.current?.let(next.pets::get)
        endSession()
        gains.forget()
        revision++
    }

    fun endSession() {
        tabFrom = 0L
        swap = null
        clickedAt = -HOLD_MS
        recent.clear()
        levelUp = null
        spawn = null
    }

    fun changed() {
        revision++
    }

    private fun show(pet: Pet?) {
        if (pet == current) return
        current = pet
        box.current = pet?.uuid
        if (pet?.uuid != null) box.pets[pet.uuid] = pet
        else if (pet != null && box.isLoose(pet)) box.putLoose(pet)
        revision++
    }

    private fun hold() {
        tabFrom = now() + HOLD_MS
        swap = null
    }

    /**
     * After Autopet the player list counts as soon as it names the new pet. Its lines can change one after another, so it has to do so for
     * a moment. A swap between two pets of one name waits for the whole time.
     */
    private fun arrived(read: PetRead): Boolean {
        val swap = swap ?: return false
        val pet = current ?: return false
        if (!PetCatalog.matches(pet.kind, read.name) || swap.from?.let { PetCatalog.matches(it.kind, read.name) } == true) return false
        if (swap.arrivedAt == 0L) swap.arrivedAt = now()
        if (now() - swap.arrivedAt < ARRIVE_MS) return false
        tabFrom = 0L
        return true
    }

    private fun keep(pet: Pet) {
        val uuid = pet.uuid ?: return
        if (box.pets.put(uuid, pet) == pet) return
        if (uuid == current?.uuid) current = pet
        revision++
    }

    fun taming(level: Int) {
        box.taming = level
    }

    /** The best crest counts, also one in the accessory bag. */
    fun crest(factor: Double) {
        box.crest = maxOf(box.crest, factor)
    }

    fun attribute(name: String, level: Int? = null, on: Boolean? = null) {
        if (!knows(name)) return
        val known = box.shards[name] ?: Shard(0)
        box.shards[name] = Shard(level ?: known.level, on ?: known.on)
    }

    fun add(pet: Pet) = keep(pet)

    /** A pet from a menu with everything known. Only the star can be missing there, so a known one stays while the skin is the same. */
    fun exact(seen: Pet, active: Boolean) {
        val before = seen.uuid?.let(box.pets::get)
        val icon = seen.icon ?: before?.icon
        val pet = seen.copy(icon = icon, mark = seen.mark ?: before?.mark?.takeIf { icon == before.icon })
        recent.forget(pet)
        box.dropLoose(pet)
        keep(pet)
        if (!active || clicked && pet.uuid != current?.uuid) return
        if (before != null) correct(before, pet.xp)
        show(pet)
        hold()
    }

    fun share(uuids: List<String>) {
        if (uuids == box.shared) return
        box.shared = uuids
        revision++
    }

    /** A click on a pet in the menu. The right button takes the pet out of the menu. */
    fun click(pet: Pet, right: Boolean) {
        val uuid = pet.uuid
        if (right) {
            if (uuid == null) return
            box.pets.remove(uuid)
            box.shared = box.shared.map { if (it == uuid) "" else it }
            if (current?.uuid == uuid) show(null)
            return
        }
        clickedAt = now()
        hold()
        show(if (uuid != null && uuid == current?.uuid) null else pet)
    }

    /** The pet a menu names as active, in a text without its uuid. */
    fun selected(read: PetRead, xp: String?, fromLevel: Boolean) {
        if (clicked) return
        seen(read, null, xp, fromLevel, markKnown = true)
        hold()
    }

    fun none() {
        if (!clicked) show(null)
    }

    /** True when the list still hangs behind the last gains, so it has to be read again. */
    fun tab(read: PetRead, item: String?, xp: String?) = (tabCounts || arrived(read)) && seen(read, item, xp, true, markKnown = false)

    /**
     * Finds the pet behind a text and takes over its XP. When several pets fit and none of them is active, it shows as a new one without a
     * uuid. Right after a level up the text can still have the level before. True when the XP of the text is older than the last gains.
     */
    private fun seen(read: PetRead, item: String?, xp: String?, fromLevel: Boolean, markKnown: Boolean): Boolean {
        val tier = read.tier ?: current?.takeIf { PetCatalog.matches(it.kind, read.name) }?.shownTier ?: return false
        val fresh = Pet.seen(read.id, tier, 0.0, item, read.mark)
        val start = read.level?.let { fresh.kind.start(tier, it).toDouble() } ?: 0.0
        val total = xp?.let(PetTexts::number)?.let { if (fromLevel) start + it else it }
        val marked = markKnown || read.mark != null
        val known = box.find(read, item, markKnown = marked, xp = total) ?: current?.takeIf { pet ->
            PetCatalog.matches(pet.kind, read.name) && pet.shownTier.code == tier.code && (read.level == null || pet.level <= read.level + 1) &&
                (read.mark == null || pet.mark == read.mark || read.level != null && abs(pet.level - read.level) <= 1 && !box.starred(read)) && (item == null || pet.item == null || pet.item == item)
        } ?: box.behind(read, item, item != null, marked) ?: box.findLoose(read, item, item != null)
        if (known == null) {
            val next = fresh.copy(xp = total ?: start, icon = box.icon(read))
            if (total != null) box.putLoose(next)
            show(next)
            return false
        }
        val amount = if (total == null) known.xp else settled(known, total, xp)
        recent.shift(known, amount - known.xp)
        val next = known.copy(xp = amount.coerceAtLeast(start), item = item ?: known.item, mark = known.mark ?: read.mark)
        if (next.uuid == null && total != null) box.putLoose(next)
        show(next)
        return total != null && total + tolerance(xp) < amount
    }

    /**
     * The XP to go on with after a text named [total]. A text between the XP before the last gains and the XP now is only late. Below that
     * the guess was too high, then the last gains count on top of the text.
     */
    private fun settled(pet: Pet, total: Double, text: String): Double {
        val exact = PetTexts.exact(text)
        if (if (exact) pet.xp.toLong().toDouble() == total else abs(total - pet.xp) <= tolerance(text)) return pet.xp
        val low = recent.low(pet)
        if (total < pet.xp && low < pet.xp && total + tolerance(text) >= low) return pet.xp
        val next = if (total >= pet.xp) total else total + pet.xp - low
        if (exact) correct(pet, next)
        return next
    }

    private fun tolerance(text: String) = if (PetTexts.exact(text)) 1.0 else PetTexts.precision(text)

    private fun correct(pet: Pet, read: Double) {
        val skill = lastSkill ?: return
        val rate = PetXp.rate(pet, skill, boosts)
        if (rate > 0.0 && read != pet.xp) gains.correct(skill, (read - pet.xp) / rate)
    }

    /** @param hover The tooltip of the message. */
    fun chat(line: Tinted, hover: () -> List<Tinted>) {
        val text = line.text
        when {
            text.startsWith("Autopet") -> PetTexts.autopet(line)?.let { autopet(it, hover()) }
            text.startsWith("You summoned") -> PetTexts.summoned(line)?.let(::summoned)
            text.startsWith("You despawned") -> if (PetTexts.despawned(line)) show(null)
            text.startsWith("Your pet is") -> PetTexts.holding(line)?.let(::holding)
            text.startsWith("Your ") -> PetTexts.levelUp(line)?.let(::leveled)
        }
    }

    private fun summoned(read: PetRead) {
        if (clicked && current?.let { PetCatalog.matches(it.kind, read.name) } == true) return
        show(box.find(read, markKnown = true) ?: return)
    }

    private fun autopet(read: PetRead, hover: List<Tinted>) {
        val held = hover.firstOrNull { it.text.trim().startsWith(HELD) }?.trimmed()
        val item = held?.let { PetCatalog.itemId(Tinted.of(ITEM_CODE + it.color(HELD.length) + it.text.removePrefix(HELD)).coded()) }
        val trigger = hover.indexOfFirst { it.text.trim() == "When:" }.takeIf { it >= 0 }?.let { hover.getOrNull(it + 1) }?.text.orEmpty()
        val tier = read.tier ?: return
        val start = PetCatalog.kind(read.id).start(tier, read.level ?: 1).toDouble()
        val itemKnown = item != null || hover.isNotEmpty() && held == null
        val found = box.find(read, item, itemKnown) ?: box.behind(read, item, itemKnown, read.mark != null)
            ?: box.findLoose(read, item, itemKnown) ?: Pet.seen(read.id, tier, start, item, read.mark).copy(icon = box.icon(read))
        val from = current
        val before = from?.uuid
        show(found.copy(xp = found.xp.coerceAtLeast(start), item = item ?: found.item, mark = found.mark ?: read.mark))
        hold()
        swap = Swap(from)
        spawn = if (before != null && "spawn" in trigger.lowercase()) SpawnSwap(before, current?.uuid, now() + HOLD_MS) else null
    }

    private fun holding(item: Tinted) {
        val pet = current ?: return
        show(pet.copy(item = PetCatalog.itemId(item.coded()) ?: return))
    }

    private fun leveled(read: PetRead) {
        val pet = current?.takeIf { PetCatalog.matches(it.kind, read.name) } ?: return
        val start = pet.kind.start(pet.shownTier, read.level ?: return).toDouble()
        if (start <= pet.xp) return
        recent.add(pet)
        levelUp = LevelUp(levelUp?.takeIf { now() < it.until }?.before ?: pet.xp, start, now() + HOLD_MS)
        show(pet.copy(xp = start))
    }

    fun actionBar(text: String) {
        gained(gains.read(text) ?: return)
    }

    /** Skill XP from a chat message, like from a gift. */
    fun bonus(skill: String, amount: Double) {
        gains.add(skill, amount)
        gained(SkillGain(skill, amount))
    }

    private fun gained(gain: SkillGain) {
        val pet = receiver(gain.skill) ?: return
        val boosts = boosts
        val xp = gain.amount * PetXp.rate(pet, gain.skill, boosts)
        if (xp <= 0.0) return
        lastSkill = gain.skill
        recent.add(pet)
        val level = levelUp?.takeIf { pet == current && now() < it.until && pet.xp <= it.start }
        levelUp = null
        val next = pet.copy(xp = if (level == null) pet.xp + xp else maxOf(level.before + xp, level.start))
        if (pet == current) show(next) else keep(next)
        for (other in shared) if (other.uuid != pet.uuid) {
            recent.add(other)
            keep(other.copy(xp = other.xp + xp * PetXp.shared(other, gain.skill, boosts)))
        }
    }

    private fun receiver(skill: String): Pet? {
        val swap = spawn ?: return current
        if (now() >= swap.until) spawn = null
        else if (skill == PetXp.COMBAT && current?.uuid == swap.to) {
            spawn = null
            return box.pets[swap.from] ?: current
        }
        return current
    }

    companion object {
        const val BATTLE = "Battle Experience"
        const val WHY_NOT_MORE = "Why Not More"

        fun knows(attribute: String) = attribute == BATTLE || attribute == WHY_NOT_MORE

        private const val HELD = "Held Item: "
        private const val ITEM_CODE = "§"
        private const val HOLD_MS = 5000L
        private const val ARRIVE_MS = 300L
    }
}
