package de.felixlf.gradingscale2.entities.features.examples

import de.felixlf.gradingscale2.entities.examples.ExampleRubric

internal sealed interface ExampleRubricsCommand {
    data object Retry : ExampleRubricsCommand

    data class Open(val example: ExampleRubric) : ExampleRubricsCommand

    /** Copies the example of the preview on the scale which the preview names. */
    data object Import : ExampleRubricsCommand

    data object Close : ExampleRubricsCommand
}
