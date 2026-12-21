package net.sbo.tapestry.skyblock.scoreboard

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.world.inventory.AbstractContainerMenu

/**
 * Caches the SkyBlock bank balance from the Bank or Personal Bank menu, deposit/withdraw chat and Tab list.
 * Scans container slots only when a Bank menu opens or its stateId changes, with zero work during normal rendering.
 */
internal object BankTracker {
    private enum class Account { PERSONAL, COOP, SOLO }

    private val balanceLine = Regex("""(?:Current\s+)?Balance:\s*([\d,.]+[kKmMbBtT]?)""", RegexOption.IGNORE_CASE)
    private val chatBalance = Regex(
        """(?:There's now|You now have)\s+([\d,.]+[kKmMbBtT]?)\s+coins in (?:the|your) account""",
        RegexOption.IGNORE_CASE
    )

    private var personal: String? = null
    private var coop: String? = null
    private var solo: String? = null
    private var tab: String? = null
    private var lastAccount: Account? = null
    private var lastMenu: AbstractContainerMenu? = null
    private var lastState = -1
    private var lastLine: String? = null

    fun line(): String? = when {
        coop != null && personal != null -> "Bank: $coop / $personal"
        coop != null -> "Bank: $coop"
        personal != null -> "Bank: $personal"
        solo != null -> "Bank: $solo"
        tab != null -> tab
        else -> null
    }

    fun fromTab(value: String): Boolean {
        if (tab == value) return false
        tab = value
        return changed()
    }

    fun onChat(raw: String): Boolean {
        if ("in the account" !in raw && "in your account" !in raw) return false
        val clean = LineFormat.stripFormatting(raw)
        val amount = chatBalance.find(clean)?.groupValues?.get(1) ?: return false
        when (lastAccount) {
            Account.PERSONAL -> {
                personal = amount
                solo = null
            }
            Account.COOP -> {
                coop = amount
                solo = null
            }
            Account.SOLO -> {
                solo = amount
                coop = null
                personal = null
            }
            null -> when {
                personal != null && coop == null -> personal = amount
                coop != null && personal == null -> coop = amount
                else -> solo = amount
            }
        }
        return changed()
    }

    fun onTick(mc: Minecraft): Boolean {
        val screen = mc.gui.screen() as? AbstractContainerScreen<*>
        if (screen == null) {
            lastMenu = null
            lastState = -1
            return false
        }
        val menu = screen.menu
        if (menu === lastMenu && menu.stateId == lastState) return false
        val rawTitle = screen.title.string
        if (!rawTitle.contains("Bank", true)) {
            lastMenu = menu
            lastState = menu.stateId
            return false
        }
        val title = LineFormat.stripFormatting(rawTitle)
        lastMenu = menu
        lastState = menu.stateId
        if (title.contains("Personal", true)) lastAccount = Account.PERSONAL
        else if (title.contains("Co-op", true)) lastAccount = Account.COOP
        val limit = (menu.slots.size - 36).coerceAtLeast(0)
        for (i in 0 until limit) {
            val stack = menu.slots[i].item
            if (stack.isEmpty) continue
            val lore = stack.get(DataComponents.LORE)?.lines ?: continue
            val name = LineFormat.stripFormatting(stack.hoverName.string)
            for (j in lore.indices) {
                val clean = LineFormat.stripFormatting(lore[j].string)
                val amount = balanceLine.find(clean)?.groupValues?.get(1) ?: continue
                when {
                    name.contains("Personal", true) || title.contains("Personal", true) -> {
                        personal = amount
                        solo = null
                    }
                    name.contains("Co-op", true) || title.contains("Co-op", true) -> {
                        coop = amount
                        solo = null
                    }
                    else -> {
                        solo = amount
                        coop = null
                        personal = null
                        lastAccount = Account.SOLO
                    }
                }
            }
        }
        return changed()
    }

    fun reset() {
        personal = null
        coop = null
        solo = null
        tab = null
        lastAccount = null
        lastMenu = null
        lastState = -1
        lastLine = null
    }

    private fun changed(): Boolean {
        val next = line()
        if (next == lastLine) return false
        lastLine = next
        return true
    }
}
