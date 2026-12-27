package de.felixlf.gradingscale2.entities.features.dataexport

import de.felixlf.gradingscale2.entities.features.export.ExportSummary
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet

/** File names and counts only: the content of the files holds pupil names and never gets here. */
internal data class ExportUIState(
    /** Null until it is read, or if it cannot be. The form then shows no numbers. */
    val summary: ExportSummary? = null,
    val selected: ImmutableSet<ExportKind> = ExportKind.entries.toImmutableSet(),
    val step: ExportStep = ExportStep.Form,
    val isBusy: Boolean = false,
) {
    val canExport: Boolean = selected.isNotEmpty() && !isBusy && step !is ExportStep.Saved
}
