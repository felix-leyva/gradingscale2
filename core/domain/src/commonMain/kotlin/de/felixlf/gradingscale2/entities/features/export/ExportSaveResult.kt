package de.felixlf.gradingscale2.entities.features.export

/** No message or throwable: they can quote paths or content. */
sealed interface ExportSaveResult {
    data class Saved(val place: SavedPlace) : ExportSaveResult

    data class Stopped(
        val stop: ExportSaveStop,
        /** An older file with content was to be replaced. It was not deleted, and may be incomplete now. */
        val isOlderFileIncomplete: Boolean = false,
    ) : ExportSaveResult
}
