package de.felixlf.gradingscale2.export

import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop

/** Why the file was not saved, and whether an older one at its place may have suffered. */
internal data class SaveFailure(
    val stop: ExportSaveStop,
    val isOlderFileIncomplete: Boolean = false,
)
