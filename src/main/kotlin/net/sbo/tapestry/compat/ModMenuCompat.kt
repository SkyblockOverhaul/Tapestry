package net.sbo.tapestry.compat

import com.terraformersmc.modmenu.api.ConfigScreenFactory
import com.terraformersmc.modmenu.api.ModMenuApi
import net.sbo.tapestry.api.Tapestry

/** Mod Menu also creates a screen just to see if there is one, so creating it must not change anything. */
internal object ModMenuCompat : ModMenuApi {
    override fun getModConfigScreenFactory(): ConfigScreenFactory<*> = ConfigScreenFactory(Tapestry::menuScreen)
}
