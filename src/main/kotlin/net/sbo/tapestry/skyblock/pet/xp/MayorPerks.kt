package net.sbo.tapestry.skyblock.pet.xp

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.minecraft.client.Minecraft
import net.sbo.tapestry.io.Web
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.time.GameClock

/** Asks the public API of Hypixel which perks the mayor and the minister have, because two of them change the XP of pets. It needs no key. */
internal class MayorPerks(private val changed: (Set<String>) -> Unit) {
    private var next = 0L

    fun refresh() {
        val now = GameClock.now()
        if (now < next) return
        next = now + EVERY_MS
        Thread.startVirtualThread {
            try {
                val answer = Web.text(LINK)
                check(answer.statusCode() == OK) { "Status ${answer.statusCode()}" }
                val perks = parse(answer.body())
                Minecraft.getInstance().execute { changed(perks) }
            } catch (error: Exception) {
                logger.debug("Cannot read the mayor", error)
                Minecraft.getInstance().execute { next = GameClock.now() + RETRY_MS }
            }
        }
    }

    companion object {
        /** Hypixel renamed the perk, so both names count. */
        val BUFFS = setOf("Pet XP Buff", "Frenzied Growth")
        const val CARING = "Sharing is Caring"
        private const val LINK = "https://api.hypixel.net/v2/resources/skyblock/election"
        private const val OK = 200
        private const val EVERY_MS = 1_200_000L
        private const val RETRY_MS = 60_000L

        fun parse(text: String): Set<String> {
            val mayor = JsonParser.parseString(text).asJsonObject.getAsJsonObject("mayor") ?: return emptySet()
            val own = mayor.getAsJsonArray("perks")?.map { it.asJsonObject.name() }.orEmpty()
            return (own + listOfNotNull(mayor.getAsJsonObject("minister")?.getAsJsonObject("perk")?.name())).toSet()
        }

        private fun JsonObject.name() = get("name").asString
    }
}
