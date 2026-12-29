package net.sbo.tapestry.skyblock.scoreboard

import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.sbo.tapestry.skyblock.MenuWatch
import net.sbo.tapestry.skyblock.ownSlots

/**
 * Caches the bank balance from the bank menus, from the chat after a deposit or withdrawal and from the tab list.
 * Every function that takes a new balance returns true when [line] changed, so the caller rebuilds only then.
 */
internal object BankTracker {
    /** The kinds of bank accounts. A profile alone has one account. A co-op has a shared one and a personal one. */
    private enum class Account { PERSONAL, COOP, SOLO }

    private val balanceLine = Regex("""(?:Current\s+)?Balance:\s*([\d,.]+[kKmMbBtT]?)""", RegexOption.IGNORE_CASE)

    private val chatBalance = Regex(
        """(?:There's now|You now have)\s+([\d,.]+[kKmMbBtT]?)\s+coins in (?:the|your) account""",
        RegexOption.IGNORE_CASE
    )

    /** It stays through [reset]. */
    private var profile: String? = null
    private var personal: String? = null
    private var coop: String? = null
    private var solo: String? = null

    /** The whole line of the tab list. It only counts while no menu and no chat message told the balance. */
    private var tab: String? = null

    /** The account of the last open bank menu. A chat message does not say which account it means. */
    private var lastAccount: Account? = null
    private val watch = MenuWatch()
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

    /** Another SkyBlock profile has another bank. An empty [name] is not known yet. */
    fun follow(name: String): Boolean {
        if (name.isEmpty() || name == profile) return false
        val switched = profile != null
        profile = name
        if (!switched) return false
        reset()
        return true
    }

    /** Messages without a balance end after two cheap searches. */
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

    /**
     * Runs once per tick and reads the open bank menu only when it is new or its content changed. The menus for a deposit or a withdrawal do
     * not say the account, it is the one that was opened before.
     */
    fun onTick(mc: Minecraft): Boolean {
        val screen = watch.next(mc) ?: return false
        if (!screen.title.string.contains("Bank", true)) return false
        val menu = screen.menu
        val title = LineFormat.stripFormatting(screen.title.string)
        if (title.contains("Personal", true)) lastAccount = Account.PERSONAL
        else if (title.contains("Co-op", true)) lastAccount = Account.COOP
        for (i in 0 until menu.ownSlots) {
            val stack = menu.slots[i].item
            if (stack.isEmpty) continue
            val lore = stack.get(DataComponents.LORE)?.lines ?: continue
            val name = LineFormat.stripFormatting(stack.hoverName.string)
            for (j in lore.indices) {
                val clean = LineFormat.stripFormatting(lore[j].string)
                val amount = balanceLine.find(clean)?.groupValues?.get(1) ?: continue
                val known = name + title
                when {
                    known.contains("Personal", true) || !known.contains("Co-op", true) && lastAccount == Account.PERSONAL -> {
                        personal = amount
                        solo = null
                    }
                    known.contains("Co-op", true) || lastAccount == Account.COOP -> {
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
        watch.forget()
        lastLine = null
    }

    private fun changed(): Boolean {
        val next = line()
        if (next == lastLine) return false
        lastLine = next
        return true
    }
}
