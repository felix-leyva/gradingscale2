package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedError

internal sealed interface ImportProgress {
    val id: ShareId

    data class Running(override val id: ShareId) : ImportProgress

    data class Failed(override val id: ShareId, val error: ImportSharedError) : ImportProgress
}
