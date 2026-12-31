package de.felixlf.gradingscale2.entities.features.examples

import de.felixlf.gradingscale2.entities.features.shared.searchWords
import de.felixlf.gradingscale2.entities.sharing.SearchKey
import kotlinx.collections.immutable.toImmutableList

/** Every word of [query] is somewhere in the name. None left is [ExampleListState.Empty], so that no empty heading shows. */
internal fun ExampleListState.matching(query: String): ExampleListState {
    if (this !is ExampleListState.Loaded) return this
    val words = searchWords(query)
    val found = examples.filter { example -> SearchKey.of(example.name).let { name -> words.all { it in name } } }
    return if (found.isEmpty()) ExampleListState.Empty else ExampleListState.Loaded(found.toImmutableList())
}
