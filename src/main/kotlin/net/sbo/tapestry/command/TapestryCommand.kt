package net.sbo.tapestry.command

import com.mojang.brigadier.arguments.StringArgumentType
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.Tapestry

/**
 * `/tapestry` opens the editor, or a window that turns Tapestry on while it is off.
 * `/tapestry profile use <name>` switches to a profile and `/tapestry profile new <name>` creates one.
 */
internal object TapestryCommand {
    fun register() {
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            val profile = ClientCommands.literal("profile")
            for (action in listOf("use", "new")) {
                profile.then(ClientCommands.literal(action).then(ClientCommands.argument("name", StringArgumentType.greedyString()).executes {
                    val name = StringArgumentType.getString(it, "name").trim()
                    val changed = Tapestry.switchProfile(name, create = action == "new")
                    val text = if (changed) "Tapestry profile: $name" else "Cannot switch profile. Check the name and that Tapestry is enabled."
                    it.source.sendFeedback(Component.literal(text))
                    if (changed) 1 else 0
                }))
            }
            dispatcher.register(ClientCommands.literal("tapestry").then(profile).executes {
                Minecraft.getInstance().schedule(Tapestry::show)
                1
            })
        }
    }
}
