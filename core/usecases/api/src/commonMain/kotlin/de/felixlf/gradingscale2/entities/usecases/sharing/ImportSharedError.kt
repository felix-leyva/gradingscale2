package de.felixlf.gradingscale2.entities.usecases.sharing

import de.felixlf.gradingscale2.entities.sharing.SharingError

/** Why an import wrote nothing. */
sealed interface ImportSharedError {
    /** The share could not be read, for example because its sharer stopped sharing it. */
    data class NotRead(val error: SharingError) : ImportSharedError

    data object NotSaved : ImportSharedError
}
