package de.felixlf.gradingscale2.entities.features.examples

/** The grade scale which a copy gets. */
internal sealed interface ExampleScaleState {
    data object Loading : ExampleScaleState

    data object Missing : ExampleScaleState

    data class Chosen(val id: String, val name: String) : ExampleScaleState
}
