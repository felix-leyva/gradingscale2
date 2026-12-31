package de.felixlf.gradingscale2.features.import.shared

import de.felixlf.gradingscale2.entities.features.examples.ExampleListState
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIState
import de.felixlf.gradingscale2.feature.importer.api.ImportPart

/** All that the screen shows. [country] is a code, the chosen one or else the one of the device. */
internal data class SharedScreenState(
    val part: ImportPart,
    val country: String?,
    val shared: SharedImportUIState,
    val official: OfficialListState = OfficialListState(),
    /** Those which match the search. */
    val examples: ExampleListState = ExampleListState.Empty,
) {
    /** What the app offers itself in this part has a match, or may have one: it still loads or could not be read. */
    val mayHaveOwnOffer: Boolean = when (part) {
        ImportPart.GradeScales -> official.scales.isNotEmpty() || official.isLoading || official.error != null
        ImportPart.Rubrics -> examples != ExampleListState.Empty
    }
}
