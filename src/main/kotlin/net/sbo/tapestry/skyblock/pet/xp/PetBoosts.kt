package net.sbo.tapestry.skyblock.pet.xp

/**
 * Everything besides the pet itself that changes how much XP it gets.
 *
 * @property crest The factor of the Beastmaster Crest.
 * @property battle The level of the Battle Experience attribute.
 * @property share The level of the Why Not More attribute, in percent.
 * @property buff The perk of Diana that gives Pet Growth.
 * @property caring The Sharing is Caring perk of Diana.
 */
internal data class PetBoosts(
    val taming: Int = 0,
    val crest: Double = 1.0,
    val battle: Int = 0,
    val share: Int = 0,
    val buff: Boolean = false,
    val caring: Boolean = false
)
