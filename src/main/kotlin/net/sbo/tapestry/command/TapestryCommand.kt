package net.sbo.tapestry.command

import com.mojang.brigadier.arguments.StringArgumentType
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.editor.BrokenScreen
import net.sbo.tapestry.editor.EnableScreen

/** Opens the editor. While Tapestry is off it opens a window that turns it on. */
internal object TapestryCommand {
    fun register() {
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            val profile = ClientCommands.literal("profile")
            for (action in listOf("use", "copy")) {
                profile.then(ClientCommands.literal(action).then(ClientCommands.argument("name", StringArgumentType.greedyString()).executes {
                    val name = StringArgumentType.getString(it, "name").trim()
                    val changed = Tapestry.switchProfile(name, create = action == "copy")
                    val text = if (changed) "Tapestry profile: $name" else "Cannot switch profile. Check the name and that Tapestry is enabled."
                    it.source.sendFeedback(Component.literal(text))
                    if (changed) 1 else 0
                }))
            }
            dispatcher.register(ClientCommands.literal("tapestry").then(profile).executes {
                val mc = Minecraft.getInstance()
                mc.schedule {
                    when {
                        Tapestry.enabled && Tapestry.editor != null -> Tapestry.openEditor()
                        Tapestry.wanted && Tapestry.broken -> mc.gui.setScreen(BrokenScreen())
                        Tapestry.wanted -> mc.gui.hud.chat.addClientSystemMessage(Component.literal("Tapestry is still loading."))
                        else -> mc.gui.setScreen(EnableScreen())
                    }
                }
                1
            })
        }
    }
}
