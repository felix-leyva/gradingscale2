package de.felixlf.gradingscale2.entities.features.dataexport

import kotlinx.collections.immutable.ImmutableList

internal sealed interface ExportStep {
    data object Form : ExportStep

    /** At least one file is there. [notSaved] is what the teacher then cancelled. */
    data class Saved(
        val saved: SavedFiles,
        val notSaved: ImmutableList<ExportKind>,
    ) : ExportStep

    /** [notSaved] names every chosen file which is missing, also those the export never came to. */
    data class Failed(
        val reason: ExportFailure,
        val notSaved: ImmutableList<ExportKind>,
        val saved: SavedFiles,
        val isOlderFileIncomplete: Boolean = false,
    ) : ExportStep
}
