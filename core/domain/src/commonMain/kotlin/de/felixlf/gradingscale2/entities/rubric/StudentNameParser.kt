package de.felixlf.gradingscale2.entities.rubric

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Turns the add field or a pasted class list into student names (OQ-11). */
object StudentNameParser {
    /**
     * One name per line (\n, \r\n, \r), trimmed, blank lines dropped, duplicates kept (two "Anna"s exist, OQ-11).
     * Commas are not separators: "Becker, Anna" is one name.
     */
    fun parse(text: String): ImmutableList<String> = text.lines()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .toImmutableList()
}
