package de.felixlf.gradingscale2.entities.features.examples

import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import kotlinx.collections.immutable.ImmutableList

internal sealed interface ExampleListState {
    data object Loading : ExampleListState

    /** The server answered that it has none in this language. That is no fault, so it does not read like one. */
    data object Empty : ExampleListState

    data object Failed : ExampleListState

    data class Loaded(val examples: ImmutableList<ExampleRubric>) : ExampleListState
}
