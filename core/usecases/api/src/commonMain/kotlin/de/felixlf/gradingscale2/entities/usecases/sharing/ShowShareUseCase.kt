package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Option
import de.felixlf.gradingscale2.entities.sharing.ShareId

/** Takes back [HideShareUseCase]. */
fun interface ShowShareUseCase {
    suspend operator fun invoke(id: ShareId): Option<Unit>
}
