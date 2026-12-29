package net.sbo.tapestry.data

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import net.sbo.tapestry.skyblock.scoreboard.EventKind
import net.sbo.tapestry.skyblock.scoreboard.Sidebar

/**
 * Older layouts had the lobby in one section with the date and most currencies among the other lines. Whoever hid one of those does not
 * see its parts now either. It works on the JSON, because only there a missing setting tells how old the layout is.
 */
internal object BoardUpgrade {
    private const val MARK = "eventOrder"
    private const val HIDDEN = "hiddenSections"
    private const val HIDDEN_EVENTS = "hiddenEvents"
    private const val ORDER = "scoreOrder"
    private val formerOther = listOf("MOTES", "BRASS", "SOWDUST", "KERNELS", "NORTH_STARS", "HEAT", "COLD")
    private val formerlyOther = setOf(
        EventKind.DUNGEONS, EventKind.DOJO, EventKind.ESSENCE, EventKind.TRAPPER, EventKind.GARDEN, EventKind.FLIGHT_DURATION, EventKind.REDSTONE,
        EventKind.JACOB_MEDALS, EventKind.FORAGING, EventKind.RIFT, EventKind.ANNIVERSARY, EventKind.QUEUE, EventKind.SERVER_RESTART
    )

    /** Changes the settings of one profile, [editor]. */
    fun apply(editor: JsonObject) {
        if (editor.has(MARK)) return
        editor.add(MARK, JsonArray())
        val hidden = editor.getAsJsonArray(HIDDEN)
        val names = hidden?.map { it.asString }.orEmpty()
        if ("DATE" in names) hidden.add("LOBBY")
        if ("OTHER" in names) formerOther.forEach(hidden::add)
        if ("OTHER" in names != "EVENT" in names) hideEvents(editor, hidden, "OTHER" in names)
        val order = editor.getAsJsonArray(ORDER)?.map { it.asString }.orEmpty()
        if (order.isNotEmpty() && "LOBBY" !in order) editor.add(ORDER, JsonArray().apply {
            for (name in order) {
                if (name == "DATE") add("LOBBY")
                add(name)
            }
        })
        val board = editor.getAsJsonObject("styles")?.getAsJsonObject(Sidebar.ID) ?: return
        board.getAsJsonObject("section.DATE")?.let { if (!board.has("section.LOBBY")) board.add("section.LOBBY", it.deepCopy()) }
    }

    /** Some events were among the other lines. They stay hidden or visible like before, whatever happens with the rest of the events. */
    private fun hideEvents(editor: JsonObject, hidden: JsonArray, moved: Boolean) {
        if (!moved) hidden.removeAll { it.asString == "EVENT" }
        val names = EventKind.entries.filter { it in formerlyOther == moved }
        editor.add(HIDDEN_EVENTS, JsonArray().apply { names.forEach { add(it.name) } })
    }

    /** All profiles of one account. */
    fun account(entry: JsonObject) {
        entry.getAsJsonObject("editor")?.let(::apply)
        entry.getAsJsonObject("profiles")?.getAsJsonObject("others")?.entrySet()?.forEach { (_, profile) ->
            (profile as? JsonObject)?.getAsJsonObject("editor")?.let(::apply)
        }
    }
}
