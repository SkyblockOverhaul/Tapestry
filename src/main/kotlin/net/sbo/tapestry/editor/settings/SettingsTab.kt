package net.sbo.tapestry.editor.settings

internal enum class SettingsTab(val title: String, val hint: String) {
    PROFILES("Profiles", "Your HUDs, ready looks and sharing"),
    LOOK("Fonts & colors", "The font of Minecraft and all the colors you set"),
    GENERAL("General", "Keybinds and turning Tapestry off")
}
