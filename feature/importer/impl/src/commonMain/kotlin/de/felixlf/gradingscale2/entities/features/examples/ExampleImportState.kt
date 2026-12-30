package de.felixlf.gradingscale2.entities.features.examples

import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.usecases.rubric.ImportExampleError

internal sealed interface ExampleImportState {
    data object Idle : ExampleImportState

    data object Running : ExampleImportState

    /** Names its [example], so that the message does not show with another one. */
    data class Failed(val example: ExampleRubric, val error: ImportExampleError) : ExampleImportState
}
