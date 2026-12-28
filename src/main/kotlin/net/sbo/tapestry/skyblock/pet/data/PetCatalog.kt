package net.sbo.tapestry.skyblock.pet.data

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.sbo.tapestry.skyblock.scoreboard.LineFormat

/** All pets and pet items Tapestry knows, from `pets.json`. A newer pet still works with the usual levels, only without its icon. */
internal object PetCatalog {
    const val TIER_BOOST = "PET_ITEM_TIER_BOOST"
    const val EXP_SHARE = "PET_ITEM_EXP_SHARE"
    private const val EGG = " Egg"

    private val root by lazy {
        val file = checkNotNull(PetCatalog::class.java.getResourceAsStream("/assets/tapestry/pets.json"))
        file.bufferedReader().use { JsonParser.parseReader(it).asJsonObject }
    }
    private val steps by lazy { root.getAsJsonArray("steps").numbers() }
    private val offsets by lazy { root.getAsJsonArray("offsets").numbers() }
    private val kinds by lazy { root.getAsJsonObject("pets").entrySet().associateTo(HashMap()) { (id, pet) -> id to kind(pet.asJsonObject) } }
    private val ids by lazy { kinds.entries.associate { (id, kind) -> kind.name.lowercase() to id } }

    private val items by lazy {
        root.getAsJsonObject("items").entrySet().associate { (id, value) ->
            val item = value.asJsonObject
            id to PetItem(item.text("name").orEmpty(), item.text("icon"), item.text("model"), item.text("old"))
        }
    }
    private val itemIds by lazy { items.entries.flatMap { (id, item) -> listOfNotNull(item.name to id, item.old?.to(id)) }.toMap() }
    private val plainItemIds by lazy { itemIds.mapKeys { (name, _) -> LineFormat.stripFormatting(name) } }

    fun kind(id: String): PetKind = kinds.getOrPut(id) { kind(JsonObject().apply { addProperty("name", title(id)) }) }

    fun idOf(name: String): String {
        val key = name.trim().lowercase()
        return ids[key] ?: ids[key.removeSuffix(EGG.lowercase())] ?: name.trim().uppercase().replace(' ', '_')
    }

    fun item(id: String) = items[id]

    /** Boosts of different rarities have the same name, so the color code in front counts first. */
    fun itemId(name: String): String? = itemIds[name] ?: plainItemIds[LineFormat.stripFormatting(name)]

    fun nameOf(kind: PetKind, level: Int) = if (kind.hatches && level < PetKind.HATCHED) kind.name + EGG else kind.name

    fun matches(kind: PetKind, name: String) = kind.name.equals(name.trim().removeSuffix(EGG), true) || kind.name.equals(name.trim(), true)

    private fun title(id: String) = id.lowercase().split('_').joinToString(" ") { word -> word.replaceFirstChar(Char::uppercase) }

    private fun kind(pet: JsonObject): PetKind {
        val extra = pet.getAsJsonArray("steps")?.flatMap { part -> List(part.asJsonArray[1].asInt) { part.asJsonArray[0].asInt } }.orEmpty()
        val levels = pet.get("level")?.asInt ?: PetKind.HATCHED
        val totals = PetTier.entries.map { tier ->
            val offset = pet.get("offset")?.asInt ?: offsets[tier.ordinal]
            val usual = steps.subList(offset, minOf(offset + PetKind.HATCHED - 1, steps.size))
            (usual + extra).take(levels - 1).runningFold(0L) { sum, step -> sum + step }.toLongArray()
        }
        val icons = pet.getAsJsonObject("icons")?.entrySet()?.associate { (tier, icon) -> tier.toInt() to icon.asString }.orEmpty()
        val growth = pet.getAsJsonArray("growth")?.let { it[0].asDouble to it[1].asDouble }
        return PetKind(pet.text("name").orEmpty(), pet.text("skill"), growth, pet.text("icon"), icons, totals)
    }

    private fun JsonArray.numbers() = map { it.asInt }

    private fun JsonObject.text(key: String) = get(key)?.asString
}
