package net.sbo.tapestry.skyblock.gear

import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.skyblock.pet.view.PetHud

/**
 * The item HUDs in the order in which they are configured, saved and drawn.
 *
 * @property live True when the items come straight from the player. They belong to one level, so a new level clears them.
 */
internal enum class Gear(val create: () -> GearHud, val enabled: (EditorSettings) -> Boolean, val live: Boolean) {
    INVENTORY(::InventoryHud, EditorSettings::inventoryHud, true),
    ARMOR(::ArmorHud, EditorSettings::armorHud, true),
    EQUIPMENT(::EquipmentHud, EditorSettings::equipmentHud, false),
    PET(::PetHud, EditorSettings::petHud, false)
}
