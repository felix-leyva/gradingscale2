package de.felixlf.gradingscale2.features.import.shared

import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIState
import de.felixlf.gradingscale2.feature.importer.api.ImportPart

/** All that the screen shows. [country] is a code, the chosen one or else the one of the device. */
internal data class SharedScreenState(
    val part: ImportPart,
    val country: String?,
    val shared: SharedImportUIState,
    val official: OfficialListState = OfficialListState(),
)
