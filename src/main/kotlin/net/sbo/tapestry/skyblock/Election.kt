package net.sbo.tapestry.skyblock

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.time.Instant
import net.minecraft.client.Minecraft
import net.sbo.tapestry.io.Web
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.tapestry.skyblock.scoreboard.source.SkyBlockTime
import net.sbo.tapestry.time.GameClock

/** The mayor, the minister and the running election from the public API of Hypixel. It needs no key and is only asked while something shows it. */
internal object Election {
    private const val LINK = "https://api.hypixel.net/v2/resources/skyblock/election"
    private const val OK = 200
    private const val EVERY_MS = 1_200_000L
    private const val RETRY_MS = 60_000L
    private const val SOON_MS = 120_000L
    private const val HOUR_MS = 3_600_000L
    private val events = listOf("Mining Fiesta", "Fishing Festival", "Spooky Festival")

    /** @property text What the perk does. */
    data class Perk(val name: String, val text: String) {
        /** Foxy brings one more event with a perk that names it only in its text. */
        val event get() = if (name == "Extra Event") events.firstOrNull { it in text } else null
    }

    data class Person(val name: String, val perks: List<Perk>, val votes: Long = 0L)

    /** @property candidates Those of the running election, empty while there is none. */
    data class Result(val mayor: Person?, val minister: Person?, val candidates: List<Person>) {
        val perks get() = (mayor?.perks.orEmpty() + minister?.perks.orEmpty()).mapTo(LinkedHashSet()) { it.name }
    }

    var result: Result? = null
        private set
    private var next = 0L

    /** The start of the term whose mayor is known for sure. */
    private var confirmed = 0L

    /** Runs once per tick. Asks again after a while. */
    fun refresh() {
        val now = GameClock.now()
        if (now < next) return
        next = now + EVERY_MS
        Thread.startVirtualThread {
            try {
                val answer = Web.text(LINK)
                check(answer.statusCode() == OK) { "Status ${answer.statusCode()}" }
                val found = parse(answer.body())
                Minecraft.getInstance().execute { take(found) }
            } catch (error: Exception) {
                logger.debug("Cannot read the mayor", error)
                Minecraft.getInstance().execute { next = GameClock.now() + RETRY_MS }
            }
        }
    }

    private fun take(found: Result) {
        val now = Instant.now().toEpochMilli()
        val before = result?.mayor?.name
        if (before != null && found.mayor?.name != before) confirmed = SkyBlockTime.mayorSince(now)
        result = found
        next = GameClock.now() + delay(now, confirmed)
    }

    /** The API names the new mayor a while after the election. Until then it is asked more often, but only in the first hour of a term. */
    fun delay(now: Long, confirmed: Long): Long {
        val start = SkyBlockTime.mayorSince(now)
        if (start != confirmed && now - start < HOUR_MS) return SOON_MS
        return minOf(EVERY_MS, SkyBlockTime.untilMayor(now) + RETRY_MS)
    }

    fun parse(text: String): Result {
        val root = JsonParser.parseString(text).asJsonObject
        val mayor = root.getAsJsonObject("mayor")
        val minister = mayor?.getAsJsonObject("minister")
        return Result(
            mayor?.let { Person(it.text("name"), it.perks()) },
            minister?.let { Person(it.text("name"), listOfNotNull(it.getAsJsonObject("perk")?.perk())) },
            root.getAsJsonObject("current")?.getAsJsonArray("candidates")?.map { entry ->
                entry.asJsonObject.let { Person(it.text("name"), it.perks(), it.get("votes")?.asLong ?: 0L) }
            }.orEmpty()
        )
    }

    private fun JsonObject.perks() = getAsJsonArray("perks")?.map { it.asJsonObject.perk() }.orEmpty()

    private fun JsonObject.perk() = Perk(text("name"), LineFormat.stripFormatting(text("description")))

    private fun JsonObject.text(key: String) = get(key)?.asString.orEmpty()
}
