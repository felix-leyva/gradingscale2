package de.felixlf.gradingscale2.entities.features.examples

import de.felixlf.gradingscale2.entities.examples.ExampleRubric

internal data class ExampleRubricsUIState(
    val list: ExampleListState = ExampleListState.Loading,
    val preview: ExamplePreviewState? = null,
) {
    companion object {
        fun of(
            list: ExampleListState,
            opened: ExampleRubric?,
            scale: ExampleScaleState,
            importState: ExampleImportState,
        ): ExampleRubricsUIState = ExampleRubricsUIState(
            list = list,
            preview = opened?.let { example ->
                ExamplePreviewState(
                    example = example,
                    scale = scale,
                    isImporting = importState == ExampleImportState.Running,
                    error = (importState as? ExampleImportState.Failed)?.takeIf { it.example == example }?.error,
                )
            },
        )
    }
}
