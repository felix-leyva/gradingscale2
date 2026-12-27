package de.felixlf.gradingscale2.entities.features.export

/** Carries no text on purpose: messages of failed reads can quote pupil names. */
sealed interface DataExportError {
    data object ReadFailed : DataExportError
}
