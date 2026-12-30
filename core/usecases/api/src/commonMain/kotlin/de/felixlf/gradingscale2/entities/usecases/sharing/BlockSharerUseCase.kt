package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Option
import de.felixlf.gradingscale2.entities.sharing.SharerCode

/** Leaves out all that was shared under [SharerCode], also later, on this device. Nothing is sent. Imported copies stay. */
fun interface BlockSharerUseCase {
    suspend operator fun invoke(code: SharerCode, sharedBy: String?, fromItem: String): Option<Unit>
}
