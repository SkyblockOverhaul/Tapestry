package net.sbo.tapestry.io

import java.net.URI
//#if MC > 26.2
//$$ import com.mojang.blaze3d.Blaze3D
//#else
import net.minecraft.util.Util
//#endif

/** The pages of Tapestry a button opens in the browser. */
internal object Links {
    const val GUIDE = "https://github.com/SkyblockOverhaul/Tapestry/blob/HEAD/GUIDE.md"

    fun open(link: String) {
        //#if MC > 26.2
        //$$ Blaze3D.openUri(URI.create(link))
        //#else
        Util.getPlatform().openUri(URI.create(link))
        //#endif
    }
}
