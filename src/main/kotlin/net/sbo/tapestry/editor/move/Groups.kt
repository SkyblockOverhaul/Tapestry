package net.sbo.tapestry.editor.move

/** The groups of one context. A group is a list of at least two element ids, and an id is in one group at most. */
internal typealias Groups = List<List<String>>

internal fun Groups.members(id: String): List<String>? {
    for (i in indices) if (id in this[i]) return this[i]
    return null
}

internal fun Groups.detach(id: String): Groups {
    val old = members(id) ?: return this
    val rest = old - id
    return filterNot { it === old } + listOfNotNull(rest.takeIf { it.size > 1 })
}

internal fun Groups.join(a: String, b: String): Groups {
    val first = members(a)
    val second = members(b)
    if (first != null && first === second) return this
    val joined = (first ?: listOf(a)) + (second ?: listOf(b))
    return filterNot { it === first || it === second } + listOf(joined)
}
