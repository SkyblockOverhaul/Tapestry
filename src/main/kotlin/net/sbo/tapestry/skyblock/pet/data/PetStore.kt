package net.sbo.tapestry.skyblock.pet.data

import java.nio.file.Path
import net.sbo.tapestry.data.ProfileFile
import net.sbo.tapestry.io.TapestryFiles

/** The pets of one account in `config/tapestry/pets/<account>.json`, one [PetBox] per SkyBlock profile. */
internal class PetStore(file: Path) {
    private val boxes = ProfileFile(file, PetBox::class.java, ::PetBox, check = ::fill)
    val profile get() = boxes.profile
    val box get() = boxes.value

    /** A file edited by hand can miss fields that are never null in the code. */
    @Suppress("SENSELESS_COMPARISON")
    private fun fill(box: PetBox) {
        requireNotNull(box.shared)
        requireNotNull(box.shards)
        box.loose.values.removeIf { it.id == null || it.tier == null }
        box.pets.values.removeIf { it.id == null || it.tier == null }
    }

    fun use(name: String) = boxes.use(name)

    fun save() = boxes.save()

    companion object {
        fun of(account: String) = PetStore(TapestryFiles.config("pets/$account.json"))
    }
}
