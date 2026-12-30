package de.felixlf.gradingscale2.entities.features.examples

internal sealed interface ExampleRubricsEvent {
    data class Imported(val rubricId: String) : ExampleRubricsEvent
}
