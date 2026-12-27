package net.sbo.tapestry.editor

/** Without [entry] when it is in, else with it. */
internal fun Set<String>.toggled(entry: String) = if (entry in this) this - entry else this + entry
