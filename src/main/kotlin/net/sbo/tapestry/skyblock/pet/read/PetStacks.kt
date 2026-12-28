package net.sbo.tapestry.skyblock.pet.read

import com.google.common.collect.ImmutableMultimap
import com.google.gson.JsonParser
import com.mojang.authlib.GameProfile
import com.mojang.authlib.properties.Property
import com.mojang.authlib.properties.PropertyMap
import java.util.Base64
import java.util.UUID
import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.ResolvableProfile
import net.sbo.tapestry.skyblock.pet.data.Pet
import net.sbo.tapestry.skyblock.pet.data.PetItem
import net.sbo.tapestry.skyblock.pet.data.PetTier

/** Turns the items of Hypixel into pets, and pets into items to draw. */
internal object PetStacks {
    private const val TEXTURES = "textures"
    private const val VANILLA = "minecraft"
    private val skin = Regex("""/texture/([0-9a-fA-F]+)""")
    private val heads = HashMap<String, ItemStack>()
    private val models = HashMap<String, ItemStack>()

    fun lore(stack: ItemStack): List<Tinted> = stack.get(DataComponents.LORE)?.lines.orEmpty().map(Tinted::of)

    fun id(stack: ItemStack): String = stack.get(DataComponents.CUSTOM_DATA)?.copyTag()?.getStringOr("id", "").orEmpty()

    /** Null for anything that is no pet the player owns, like the preview of an upgrade. */
    fun pet(stack: ItemStack): Pet? {
        val info = stack.get(DataComponents.CUSTOM_DATA)?.copyTag()?.getStringOr("petInfo", "")?.ifEmpty { null } ?: return null
        val name = Tinted.of(stack.hoverName)
        if ('→' in name.text || "{LVL}" in name.text) return null
        return try {
            val root = JsonParser.parseString(info).asJsonObject
            fun text(key: String) = root.get(key)?.takeUnless { it.isJsonNull }?.asString?.ifEmpty { null }
            val tier = PetTier.entries.firstOrNull { it.name == text("tier") } ?: return null
            Pet(text("type") ?: return null, tier, root.get("exp")?.asDouble ?: 0.0, text("heldItem"), PetTexts.listed(name)?.mark, texture(stack),
                text("uniqueId") ?: text("uuid"))
        } catch (_: RuntimeException) {
            null
        }
    }

    private fun texture(stack: ItemStack): String? {
        val value = stack.get(DataComponents.PROFILE)?.partialProfile()?.properties()?.get(TEXTURES)?.firstOrNull()?.value ?: return null
        return skin.find(String(Base64.getDecoder().decode(value)))?.groupValues?.get(1)
    }

    /** The same stack for the same texture every time, so Minecraft loads the skin once. */
    fun head(texture: String): ItemStack = heads.getOrPut(texture) {
        val link = """{"textures":{"SKIN":{"url":"http://textures.minecraft.net/texture/$texture"}}}"""
        val value = Base64.getEncoder().encodeToString(link.toByteArray())
        val profile = GameProfile(UUID.nameUUIDFromBytes(texture.toByteArray()), "pet", PropertyMap(ImmutableMultimap.of(TEXTURES, Property(TEXTURES, value))))
        ItemStack(Items.PLAYER_HEAD).apply { set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile)) }
    }

    /** Null when only the resource pack of Hypixel could draw the item and it is not there. */
    fun item(item: PetItem): ItemStack? {
        if (item.icon != null) return head(item.icon)
        val id = Identifier.tryParse(item.model ?: return null) ?: return null
        if (id.namespace == VANILLA) return models.getOrPut(item.model) { ItemStack(BuiltInRegistries.ITEM.getValue(id)) }.takeUnless { it.isEmpty }
        if (Minecraft.getInstance().resourceManager.getResource(id.withPath { "items/$it.json" }).isEmpty) return null
        return models.getOrPut(item.model) { ItemStack(Items.PAPER).apply { set(DataComponents.ITEM_MODEL, id) } }
    }
}
