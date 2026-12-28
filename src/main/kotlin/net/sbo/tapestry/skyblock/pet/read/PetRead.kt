package net.sbo.tapestry.skyblock.pet.read

import net.sbo.tapestry.skyblock.pet.data.PetCatalog
import net.sbo.tapestry.skyblock.pet.data.PetTier

/**
 * What a text of the server tells about a pet.
 * @property mark The color code of the star of a skin, or null without one.
 */
internal class PetRead(val name: String, val tier: PetTier?, val level: Int?, val mark: String?) {
    val id get() = PetCatalog.idOf(name)
}
