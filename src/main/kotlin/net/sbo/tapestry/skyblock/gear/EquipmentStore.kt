package net.sbo.tapestry.skyblock.gear

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import net.minecraft.client.Minecraft
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.nbt.NbtOps
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.data.LayoutStore
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.skyblock.area.Area

/**
 * The last known equipment pieces per account, kept as `config/tapestry/equipment/<account>.nbt`.
 * Hypixel sends them only while one of its menus is open. Every [EquipmentPlace] has its own pieces.
 */
internal object EquipmentStore {
    private const val MAX_FILE_BYTES = 2L * 1024L * 1024L
    private const val PIECES = 4

    private val dir: Path by lazy { TapestryFiles.config("equipment") }
    private var loadedAccount: String? = null
    private val sets = EquipmentPlace.entries.map { arrayOfNulls<ItemStack>(PIECES) }
    private var place = EquipmentPlace.USUAL

    /** The pieces of the current place. */
    val pieces get() = sets[place.ordinal]

    /** Returns true when other pieces count now. */
    fun enter(area: Area?): Boolean {
        val next = EquipmentPlace.of(area)
        if (next == place) return false
        place = next
        return true
    }

    /** Reads the file of the current account once. Returns true when at least one piece was read. */
    fun ensureLoaded(mc: Minecraft): Boolean {
        val level = mc.level ?: return false
        val account = LayoutStore.accountOf(mc)
        if (loadedAccount == account) return false
        loadedAccount = account
        for (set in sets) set.fill(null)
        val file = fileFor(account)
        if (!Files.isRegularFile(file)) return false
        val root = runCatching { NbtIo.readCompressed(file, NbtAccounter.create(MAX_FILE_BYTES)) }.onFailure {
            logger.warn("Cannot read the saved equipment, the file is kept as {}.broken", file.fileName, it)
            TapestryFiles.keepBroken(file)
        }.getOrNull() ?: return false
        val ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE)
        var any = false
        for (from in EquipmentPlace.entries) for (i in 0 until PIECES) {
            val tag = root.get(from.key(i)) ?: continue
            val stack = ItemStack.CODEC.parse(ops, tag).result().orElse(null) ?: continue
            if (!stack.isEmpty) {
                sets[from.ordinal][i] = stack
                any = true
            }
        }
        return any
    }

    fun save(mc: Minecraft) {
        val level = mc.level ?: return
        val account = LayoutStore.accountOf(mc)
        loadedAccount = account
        val ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE)
        val root = CompoundTag()
        for (from in EquipmentPlace.entries) for (i in 0 until PIECES) {
            val stack = sets[from.ordinal][i] ?: continue
            if (stack.isEmpty) continue
            ItemStack.CODEC.encodeStart(ops, stack).result().ifPresent { root.put(from.key(i), it) }
        }
        LayoutStore.run { write(root, account) }
    }

    private fun write(root: CompoundTag, account: String) {
        try {
            TapestryFiles.replace(fileFor(account)) { NbtIo.writeCompressed(root, it) }
        } catch (error: IOException) {
            logger.warn("Cannot save the equipment", error)
        }
    }

    private fun fileFor(account: String) = dir.resolve("$account.nbt")
}
