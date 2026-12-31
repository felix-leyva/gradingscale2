package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.SharedEntry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Every word of [query] is somewhere in the name, the city or the subject. */
internal fun ImmutableList<SharedEntry>.matching(query: String): ImmutableList<SharedEntry> {
    val words = searchWords(query)
    return filter { entry ->
        words.all { word ->
            word in entry.nameKey || entry.cityKey?.contains(word) == true || entry.subjectKey?.contains(word) == true
        }
    }.toImmutableList()
}
