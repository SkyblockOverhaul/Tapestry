package net.sbo.tapestry.skyblock

import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.nbt.NbtOps
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.api.Anchor
import net.sbo.tapestry.api.ElementStyle
import net.sbo.tapestry.api.HudLayout
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.item
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Displays the four SkyBlock equipment slots (necklace, cloak, belt, gloves).
 * Caches item stacks when the player opens the Equipment menu and persists them per account as NBT across restarts.
 * Unchanged ticks and frames do zero allocations.
 */
internal class EquipmentHud {
    val element = SkyBlockElement("tapestry:equipment", "Equipment HUD", HudLayout(Anchor.LEFT, 36f, -44f), Looks.gear)
    private var lastMenu: AbstractContainerMenu? = null
    private var lastState = -1
    private var dirty = true

    fun configure(style: ElementStyle) {
        if (element.look.update(style)) dirty = true
    }

    fun clear() {
        lastMenu = null
        lastState = -1
        dirty = true
        element.clear()
    }

    fun refresh(mc: Minecraft) {
        val player = mc.player
        if (player == null || player.isSpectator) {
            if (element.present) clear()
            return
        }
        if (ensureLoaded(mc)) dirty = true
        scanMenu(mc)
        if (!dirty) return
        dirty = false
        val look = element.look
        val horizontal = look.value(Looks.FRAME, StyleProp.DIRECTION) == "horizontal"
        val direction = if (horizontal) "row" else "column"
        val size = look.value("slots", StyleProp.SLOT_SIZE)?.toIntOrNull()?.coerceIn(StyleProp.SLOT_SIZE.min, StyleProp.SLOT_SIZE.max) ?: 20
        val gap = look.value(Looks.FRAME, StyleProp.GAP)?.toIntOrNull()?.coerceIn(0, StyleProp.GAP.max) ?: 1
        val frameCss = "display: flex; flex-direction: $direction; gap: ${gap}px; " + look.css(Looks.FRAME)
        val slotCss = "width: ${size}px; height: ${size}px; " + look.css("slots")
        val itemCss = "width: ${size - 4}px; height: ${size - 4}px;"
        element.update {
            div(className = "inventory-hud", style = frameCss, key = look.revision) {
                for (i in MENU_SLOTS.indices) {
                    div(className = "inventory-slot", style = slotCss, key = i) {
                        cached[i]?.let { item(it, style = itemCss) }
                    }
                }
            }
        }
    }

    /**
     * Reads the four slots of `/equipment` and `/stats`. Hypixel fills a free slot with a named placeholder.
     * A menu without any item in them has not received its content yet, so it never clears the saved pieces.
     */
    private fun scanMenu(mc: Minecraft) {
        val screen = mc.gui.screen() as? AbstractContainerScreen<*>
        if (screen == null) {
            lastMenu = null
            lastState = -1
            return
        }
        val menu = screen.menu
        if (menu === lastMenu && menu.stateId == lastState) return
        lastMenu = menu
        lastState = menu.stateId
        val title = LineFormat.stripFormatting(screen.title.string)
        if (TITLES.none { title.startsWith(it) }) return
        if (menu.slots.size <= MENU_SLOTS[MENU_SLOTS.lastIndex]) return
        if (MENU_SLOTS.all { menu.slots[it].item.isEmpty }) {
            lastMenu = null
            return
        }
        var changed = false
        for (i in MENU_SLOTS.indices) {
            val stack = menu.slots[MENU_SLOTS[i]].item
            val emptyPlaceholder = stack.isEmpty || stack.hoverName.string.contains("Empty Equipment", true)
            val next = if (emptyPlaceholder) null else stack.copy()
            val prev = cached[i]
            val same = prev == null && next == null || prev != null && next != null && ItemStack.matches(prev, next)
            if (!same) {
                cached[i] = next
                changed = true
            }
        }
        if (changed) {
            dirty = true
            save(mc)
        }
    }

    companion object {
        private const val MAX_FILE_BYTES = 2L * 1024L * 1024L
        private val MENU_SLOTS = intArrayOf(10, 19, 28, 37)
        private val TITLES = listOf("Your Equipment", "Stats & Equipment")
        private val logger = System.getLogger("Tapestry")
        private val cached = arrayOfNulls<ItemStack>(MENU_SLOTS.size)
        private var loadedAccount: String? = null
        private val dir: Path by lazy { FabricLoader.getInstance().configDir.resolve("tapestry").resolve("equipment") }

        private fun accountId(mc: Minecraft) = mc.user.profileId.toString().replace("-", "")

        private fun fileFor(account: String) = dir.resolve("$account.nbt")

        private fun ensureLoaded(mc: Minecraft): Boolean {
            val level = mc.level ?: return false
            val account = accountId(mc)
            if (loadedAccount == account) return false
            loadedAccount = account
            cached.fill(null)
            val file = fileFor(account)
            if (!Files.isRegularFile(file)) return false
            val root = runCatching { NbtIo.readCompressed(file, NbtAccounter.create(MAX_FILE_BYTES)) }
                .onFailure { logger.log(System.Logger.Level.WARNING, "Cannot read the saved equipment", it) }.getOrNull() ?: return false
            val ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE)
            var any = false
            for (i in MENU_SLOTS.indices) {
                val tag = root.get(i.toString()) ?: continue
                val stack = ItemStack.CODEC.parse(ops, tag).result().orElse(null) ?: continue
                if (!stack.isEmpty) {
                    cached[i] = stack
                    any = true
                }
            }
            return any
        }

        private fun save(mc: Minecraft) {
            val level = mc.level ?: return
            val account = accountId(mc)
            loadedAccount = account
            val ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE)
            val root = CompoundTag()
            for (i in MENU_SLOTS.indices) {
                val stack = cached[i] ?: continue
                if (stack.isEmpty) continue
                ItemStack.CODEC.encodeStart(ops, stack).result().ifPresent { root.put(i.toString(), it) }
            }
            try {
                Files.createDirectories(dir)
                val target = fileFor(account)
                val temp = dir.resolve(".$account.nbt.tmp")
                NbtIo.writeCompressed(root, temp)
                try {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING)
                }
            } catch (error: IOException) {
                logger.log(System.Logger.Level.WARNING, "Cannot save the equipment", error)
            }
        }
    }
}
