package net.sbo.tapestry.spotify.windows

import kotlin.math.roundToInt
import net.sbo.tapestry.spotify.player.MusicMixer

/**
 * The entry of one app in the Windows volume mixer. Spotify does not offer its own slider to other programs, so that one stays where it is.
 *
 * @param app A part of the file name of the program.
 */
internal class WindowsMixer(private val app: String) : MusicMixer {
    override fun read(): Int? {
        var level: Int? = null
        volumes { level = maxOf(level ?: 0, if (it.int(IS_MUTED) != 0) 0 else (it.float(VOLUME) * 100f).roundToInt()) }
        return level
    }

    override fun set(level: Int) = volumes {
        it.set(SET_VOLUME, level / 100f, null)
        if (level > 0) it.set(MUTE, 0, null)
    }

    /** An app can play on another device than the default one, and more than once on the same. */
    private fun volumes(use: (ComObject) -> Unit) = WinRt.create(DEVICES_CLASS, DEVICES).use { devices ->
        devices.get(ACTIVE_DEVICES, OUTPUTS, ACTIVE).use { list ->
            for (i in 0 until list.int(DEVICE_COUNT)) list.get(DEVICE, i).use { device ->
                device.get(ACTIVATE, WinRt.guid(SESSIONS), WinRt.ANY_CONTEXT, null).use { manager -> sessions(manager, use) }
            }
        }
    }

    private fun sessions(manager: ComObject, use: (ComObject) -> Unit) = manager.get(SESSION_LIST).use { list ->
        for (i in 0 until list.int(SESSION_COUNT)) list.get(SESSION, i).use { session ->
            val program = session.cast(CONTROL).use { it.words(PROGRAM) }.substringBefore("%b").substringAfterLast('\\')
            if (program.contains(app, true)) session.cast(SIMPLE_VOLUME).use(use)
        }
    }

    /** From `mmdeviceapi.h` and `audiopolicy.h` of the Windows SDK. */
    private companion object {
        const val DEVICES_CLASS = "bcde0395-e52f-467c-8e3d-c4579291692e"
        const val DEVICES = "a95664d2-9614-4f35-a746-de8db63617e6"
        const val SESSIONS = "77aa99a0-1bd6-484f-8bc7-2c654c9a9b6f"
        const val CONTROL = "bfb7ff88-7239-4fc9-8fa2-07c950be9c6d"
        const val SIMPLE_VOLUME = "87ce5498-68d6-44e5-9215-6da47ef883d8"

        const val ACTIVE_DEVICES = 3
        const val OUTPUTS = 0
        const val ACTIVE = 1
        const val DEVICE_COUNT = 3
        const val DEVICE = 4
        const val ACTIVATE = 3

        const val SESSION_LIST = 5
        const val SESSION_COUNT = 3
        const val SESSION = 4
        const val PROGRAM = 12

        const val SET_VOLUME = 3
        const val VOLUME = 4
        const val MUTE = 5
        const val IS_MUTED = 6
    }
}
