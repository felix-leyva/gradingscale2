package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Option
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType

/** Leaves one shared item out on this device. Nothing is sent. */
fun interface HideShareUseCase {
    suspend operator fun invoke(id: ShareId, type: SharedType, name: String): Option<Unit>
}
