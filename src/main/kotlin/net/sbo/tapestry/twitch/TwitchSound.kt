package net.sbo.tapestry.twitch

import net.sbo.tapestry.sound.SoundHandler
import net.sbo.tapestry.time.GameClock

internal object TwitchSound {
    private const val GAP_MS = 250L
    private var playedAt = -GAP_MS

    fun play() {
        val now = GameClock.now()
        if (!TwitchChat.settings.sound || now - playedAt < GAP_MS) return
        playedAt = now
        preview(TwitchChat.settings)
    }

    fun preview(settings: TwitchSettings) = SoundHandler.playCustomSound(settings.soundFile, settings.volume / 100f)
}
