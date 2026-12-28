package net.sbo.tapestry.skyblock.pet.data

/**
 * An item a pet can hold.
 * @property name With its color code in front.
 * @property old The name before Hypixel changed it. Some texts can still have it.
 * @property icon The texture of a head. Any other item has a [model].
 */
internal class PetItem(val name: String, val icon: String?, val model: String?, val old: String? = null)
