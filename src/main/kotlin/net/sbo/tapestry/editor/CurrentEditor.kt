package net.sbo.tapestry.editor

import net.minecraft.client.Minecraft
import net.sbo.tapestry.api.editor.HudEditorScreen

/** The open editor, or null while another screen or none is open. */
internal val currentEditor get() = Minecraft.getInstance().gui.screen() as? HudEditorScreen
