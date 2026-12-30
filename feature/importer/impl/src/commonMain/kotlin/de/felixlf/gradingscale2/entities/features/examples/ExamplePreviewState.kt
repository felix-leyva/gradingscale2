package de.felixlf.gradingscale2.entities.features.examples

import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.usecases.rubric.ImportExampleError

internal data class ExamplePreviewState(
    val example: ExampleRubric,
    val scale: ExampleScaleState,
    val isImporting: Boolean = false,
    val error: ImportExampleError? = null,
) {
    val canImport: Boolean = scale is ExampleScaleState.Chosen && !isImporting
}
