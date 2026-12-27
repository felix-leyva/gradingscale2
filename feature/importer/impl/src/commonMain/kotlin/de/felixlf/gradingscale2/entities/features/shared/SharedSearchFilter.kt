package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.SearchKey
import de.felixlf.gradingscale2.entities.sharing.SharedEntry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private val spaces = Regex("\\s+")

/** Every word of [query] is somewhere in the name, the city or the subject. */
internal fun ImmutableList<SharedEntry>.matching(query: String): ImmutableList<SharedEntry> {
    val words = SearchKey.of(query).split(spaces).filter(String::isNotEmpty)
    return filter { entry ->
        words.all { word ->
            word in entry.nameKey || entry.cityKey?.contains(word) == true || entry.subjectKey?.contains(word) == true
        }
    }.toImmutableList()
}
