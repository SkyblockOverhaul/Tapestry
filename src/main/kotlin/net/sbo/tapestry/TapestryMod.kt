package net.sbo.tapestry

import net.fabricmc.api.ClientModInitializer
import net.sbo.tapestry.api.Tapestry

/** Standalone entry. A host mod attaches later through [Tapestry.attach]. Both orders work. */
object TapestryMod : ClientModInitializer {
    override fun onInitializeClient() = Tapestry.install()
}
