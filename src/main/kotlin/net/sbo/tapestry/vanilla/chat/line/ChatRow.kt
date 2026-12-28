package net.sbo.tapestry.vanilla.chat.line

/** One visible line as Minecraft placed it, in GUI pixels before the chat scale. Rows are filled again instead of being created every frame. */
internal class ChatRow {
    var top = 0
    var bottom = 0
    var textY = 0
    var alpha = 0f
    var line: ChatLine? = null
}
