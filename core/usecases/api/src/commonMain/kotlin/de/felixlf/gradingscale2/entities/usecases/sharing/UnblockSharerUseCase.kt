package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Option
import de.felixlf.gradingscale2.entities.sharing.SharerCode

/** Takes back [BlockSharerUseCase]. */
fun interface UnblockSharerUseCase {
    suspend operator fun invoke(code: SharerCode): Option<Unit>
}
